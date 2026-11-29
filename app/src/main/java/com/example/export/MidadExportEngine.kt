package com.example.export

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.app.NotificationCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.R
import com.example.audio.MidadAudioEffectProcessor
import com.example.core.MidadMediaUtils
import com.example.data.local.ExportHistoryEntity
import com.example.data.local.MidadDatabase
import com.example.domain.AspectRatioOption
import com.example.domain.ExportJobStatus
import com.example.domain.ExportRequestConfig
import com.example.domain.MidadProject
import com.example.domain.VideoCodecType
import com.example.effects.VideoGlEffectsFactory
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.ByteBuffer
import java.util.UUID
import kotlin.coroutines.resume

@UnstableApi
class MidadExportEngine(private val context: Context) {

    private val _status = MutableStateFlow<ExportJobStatus>(ExportJobStatus.Idle)
    val status: StateFlow<ExportJobStatus> = _status.asStateFlow()

    private var activeTransformer: Transformer? = null
    @Volatile
    private var cancelRequested = false

    fun estimateOutputSizeBytes(project: MidadProject, config: ExportRequestConfig): Long {
        val durationSec = (project.totalDurationMs / 1000.0).coerceAtLeast(1.0)
        val baseBitrateMbps = when (config.resolution.label) {
            "480p" -> 2.5
            "720p" -> 5.0
            "1080p" -> 10.0
            "2K QHD" -> 18.0
            "4K UHD" -> 32.0
            else -> 55.0
        } * config.qualityMode.bitrateMultiplier * (config.fps / 30.0)
        val codecFactor = if (config.codec == VideoCodecType.H265 || config.codec == VideoCodecType.AV1) 0.68 else 1.0
        val totalBits = baseBitrateMbps * codecFactor * 1_000_000.0 * durationSec
        return (totalBits / 8.0).toLong().coerceAtLeast(120_000L)
    }

    fun checkEnoughStorage(estimatedBytes: Long): Boolean {
        val statFs = StatFs(context.filesDir.absolutePath)
        val freeBytes = statFs.availableBlocksLong * statFs.blockSizeLong
        return freeBytes > (estimatedBytes * 1.4).toLong() + 15_000_000L
    }

    suspend fun exportProject(
        project: MidadProject,
        config: ExportRequestConfig
    ): Result<File> {
        cancelRequested = false
        val estimatedBytes = estimateOutputSizeBytes(project, config)
        if (!checkEnoughStorage(estimatedBytes)) {
            val msg = context.getString(R.string.error_no_storage)
            _status.value = ExportJobStatus.Failed(msg)
            return Result.failure(IllegalStateException(msg))
        }

        val outDir = MidadMediaUtils.getExportsDir(context)
        val safeName = project.title.replace(Regex("[^a-zA-Z0-9\\u0600-\\u06FF_-]"), "_").take(32).ifBlank { "midad_video" }
        val outFile = File(outDir, "${safeName}_${System.currentTimeMillis()}.${config.container.extension}")

        val (targetW, targetH) = resolveDimensions(project.aspectRatio, config)

        // If project has no video/image clips yet, synthesize a real animated typography/title MP4 via MediaCodec InputSurface
        if (project.videoClips.isEmpty()) {
            return exportTypographyOrTitleCanvasVideo(
                title = project.title,
                lines = project.textOverlays.map { it.text }.ifEmpty { listOf(project.title, "مِداد ستوديو • Midad Studio") },
                audioUri = project.audioClips.firstOrNull()?.uriString?.let { Uri.parse(it) },
                durationMs = project.totalDurationMs.coerceIn(3000L, 60_000L),
                width = targetW,
                height = targetH,
                fps = config.fps.coerceIn(24, 60),
                outFile = outFile
            )
        }

        val startTimeMs = System.currentTimeMillis()
        _status.value = ExportJobStatus.Running(
            progress = 0.02f,
            elapsedMs = 0L,
            estimatedRemainingMs = project.totalDurationMs,
            estimatedSizeBytes = estimatedBytes,
            stageLabel = "تهيئة المسارات والترميز العتادي..."
        )

        return withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                runTransformerExport(
                    project = project,
                    config = config,
                    targetW = targetW,
                    targetH = targetH,
                    estimatedBytes = estimatedBytes,
                    startTimeMs = startTimeMs,
                    outFile = outFile,
                    cont = cont
                )
            }
        }
    }

    private fun runTransformerExport(
        project: MidadProject,
        config: ExportRequestConfig,
        targetW: Int,
        targetH: Int,
        estimatedBytes: Long,
        startTimeMs: Long,
        outFile: File,
        cont: CancellableContinuation<Result<File>>
    ) {
        try {
            val mainClips = project.videoClips.sortedBy { it.timelineStartMs }
            val videoItems = mainClips.map { clip ->
                val uri = Uri.parse(clip.uriString)
                val mediaItemBuilder = MediaItem.Builder().setUri(uri)
                if (clip.isImage) {
                    mediaItemBuilder.setImageDurationMs(clip.effectiveDurationMs)
                } else if (clip.trimStartMs > 0L || clip.trimEndMs < clip.sourceDurationMs) {
                    mediaItemBuilder.setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
                            .setEndPositionMs(clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 250L))
                            .build()
                    )
                }
                val mediaItem = mediaItemBuilder.build()

                val audioProcessors = buildList {
                    if (clip.speed != 1f) {
                        add(SonicAudioProcessor().apply { setSpeed(clip.speed) })
                    }
                    if (!clip.muted && clip.volume != 1f) {
                        add(MidadAudioEffectProcessor(volume = clip.volume))
                    }
                }

                val videoEffects = VideoGlEffectsFactory.buildEffectsForClip(
                    clip = clip,
                    colorGrading = project.colorGrading,
                    textOverlays = project.textOverlays,
                    targetWidth = targetW,
                    targetHeight = targetH
                ) + listOf(Presentation.createForWidthAndHeight(targetW, targetH, Presentation.LAYOUT_SCALE_TO_FIT))

                EditedMediaItem.Builder(mediaItem)
                    .setRemoveAudio(clip.muted)
                    .setFrameRate(config.fps.coerceIn(24, 120))
                    .setEffects(Effects(audioProcessors, videoEffects))
                    .build()
            }

            val sequences = ArrayList<EditedMediaItemSequence>()
            sequences.add(EditedMediaItemSequence.Builder(videoItems).build())

            val hasUnmutedVideoAudio = mainClips.any { !it.muted && !it.isImage }
            val activeAudioClips = project.audioClips.filter { !it.muted }
            if (activeAudioClips.isNotEmpty()) {
                val targetProjectDurMs = project.totalDurationMs.coerceAtLeast(3000L)
                activeAudioClips.forEach { audio ->
                    val clipDurMs = (audio.trimEndMs - audio.trimStartMs).coerceAtLeast(500L)
                    val effectiveVol = if (audio.duckingEnabled && (hasUnmutedVideoAudio || activeAudioClips.size > 1)) {
                        (audio.volume * 0.58f).coerceAtLeast(0.15f)
                    } else {
                        audio.volume
                    }
                    val repeatCount = if (audio.loopEnabled && clipDurMs < targetProjectDurMs) {
                        ((targetProjectDurMs + clipDurMs - 1L) / clipDurMs).toInt().coerceIn(1, 20)
                    } else 1

                    val seqItems = (0 until repeatCount).map { repIdx ->
                        val remainingMs = (targetProjectDurMs - (repIdx * clipDurMs)).coerceAtLeast(500L)
                        val sliceEndMs = if (audio.loopEnabled && repIdx == repeatCount - 1) {
                            (audio.trimStartMs + minOf(clipDurMs, remainingMs)).coerceAtLeast(audio.trimStartMs + 500L)
                        } else {
                            audio.trimEndMs.coerceAtLeast(audio.trimStartMs + 500L)
                        }
                        val mediaItem = MediaItem.Builder()
                            .setUri(Uri.parse(audio.uriString))
                            .setClippingConfiguration(
                                MediaItem.ClippingConfiguration.Builder()
                                    .setStartPositionMs(audio.trimStartMs.coerceAtLeast(0L))
                                    .setEndPositionMs(sliceEndMs)
                                    .build()
                            )
                            .build()

                        val audioProc = MidadAudioEffectProcessor(
                            volume = effectiveVol,
                            fadeInMs = if (repIdx == 0) audio.fadeInMs else 0L,
                            fadeOutMs = if (repIdx == repeatCount - 1) audio.fadeOutMs else 0L,
                            totalDurationMs = (sliceEndMs - audio.trimStartMs),
                            noiseReduction = audio.noiseReduction,
                            compressorEnabled = audio.compressorEnabled,
                            reverbMix = audio.reverbMix,
                            echoDelayMs = audio.echoDelayMs,
                            eqBassDb = audio.eqBandsDb.firstOrNull() ?: 0f,
                            eqTrebleDb = audio.eqBandsDb.lastOrNull() ?: 0f
                        )
                        val processors = buildList {
                            if (audio.speed != 1f || audio.pitchSemitones != 0f) {
                                add(SonicAudioProcessor().apply {
                                    setSpeed(audio.speed)
                                    val pitchFactor = Math.pow(2.0, audio.pitchSemitones / 12.0).toFloat()
                                    setPitch(pitchFactor)
                                })
                            }
                            add(audioProc)
                        }
                        EditedMediaItem.Builder(mediaItem)
                            .setRemoveVideo(true)
                            .setEffects(Effects(processors, emptyList()))
                            .build()
                    }
                    if (seqItems.isNotEmpty()) {
                        sequences.add(EditedMediaItemSequence.Builder(seqItems).build())
                    }
                }
            }

            val composition = Composition.Builder(sequences).build()
            val targetBitrate = (config.customBitrateMbps * 1_000_000f * config.qualityMode.bitrateMultiplier).toInt()
                .coerceIn(1_500_000, 80_000_000)

            val encoderFactory = DefaultEncoderFactory.Builder(context)
                .setRequestedVideoEncoderSettings(
                    VideoEncoderSettings.Builder()
                        .setBitrate(targetBitrate)
                        .build()
                )
                .build()

            val mime = when (config.codec) {
                VideoCodecType.H264 -> MimeTypes.VIDEO_H264
                VideoCodecType.H265 -> MimeTypes.VIDEO_H265
                VideoCodecType.AV1 -> MimeTypes.VIDEO_AV1
            }

            val handler = Handler(Looper.getMainLooper())
            val progressHolder = ProgressHolder()
            var progressRunnable: Runnable? = null

            val transformer = Transformer.Builder(context)
                .setVideoMimeType(mime)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setEncoderFactory(encoderFactory)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        progressRunnable?.let { handler.removeCallbacks(it) }
                        val elapsed = System.currentTimeMillis() - startTimeMs
                        val size = outFile.length().coerceAtLeast(exportResult.fileSizeBytes.coerceAtLeast(0L))
                        MidadMediaUtils.saveVideoToMidadStudioFolder(context, outFile, outFile.name)
                        _status.value = ExportJobStatus.Completed(outFile.absolutePath, size, elapsed)
                        if (cont.isActive) cont.resume(Result.success(outFile))
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        progressRunnable?.let { handler.removeCallbacks(it) }
                        outFile.delete()
                        if (cancelRequested) {
                            _status.value = ExportJobStatus.Cancelled
                            if (cont.isActive) cont.resume(Result.failure(IllegalStateException("تم إلغاء التصدير.")))
                        } else {
                            val msg = exportException.localizedMessage ?: "فشل ترميز الفيديو (${exportException.errorCodeName})."
                            _status.value = ExportJobStatus.Failed(msg)
                            if (cont.isActive) cont.resume(Result.failure(exportException))
                        }
                    }
                })
                .build()

            activeTransformer = transformer
            transformer.start(composition, outFile.absolutePath)

            progressRunnable = object : Runnable {
                override fun run() {
                    if (cancelRequested) return
                    val state = transformer.getProgress(progressHolder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        val p = (progressHolder.progress / 100f).coerceIn(0.01f, 0.99f)
                        val elapsed = System.currentTimeMillis() - startTimeMs
                        val eta = if (p > 0.05f) ((elapsed / p) * (1f - p)).toLong() else project.totalDurationMs
                        _status.value = ExportJobStatus.Running(
                            progress = p,
                            elapsedMs = elapsed,
                            estimatedRemainingMs = eta,
                            estimatedSizeBytes = estimatedBytes,
                            stageLabel = "جاري التصيير والترميز (${(p * 100).toInt()}%)..."
                        )
                    }
                    if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                        handler.postDelayed(this, 350L)
                    }
                }
            }
            handler.postDelayed(progressRunnable, 350L)

            cont.invokeOnCancellation {
                handler.removeCallbacks(progressRunnable)
                cancelExport()
            }
        } catch (e: Exception) {
            outFile.delete()
            _status.value = ExportJobStatus.Failed(e.localizedMessage ?: "خطأ في التصدير")
            if (cont.isActive) cont.resume(Result.failure(e))
        }
    }

    /**
     * Real MediaCodec Surface + MediaMuxer Video Generator for Quran Video Studio,
     * Daily Quran Generator, and Motion Typography Studio.
     * Renders crisp RTL Arabic & English typography frame-by-frame onto hardware H.264 MediaCodec Surface
     * and muxes real audio track if provided.
     */
    suspend fun exportCanvasVideoWithAudio(
        outFile: File,
        width: Int,
        height: Int,
        fps: Int,
        durationMs: Long,
        audioFileOrUri: Uri?,
        drawFrame: (canvas: Canvas, width: Int, height: Int, timeMs: Long, durationMs: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        cancelRequested = false
        val startTimeMs = System.currentTimeMillis()
        var videoCodec: MediaCodec? = null
        var muxer: MediaMuxer? = null

        try {
            val safeW = (width / 16) * 16
            val safeH = (height / 16) * 16
            val totalFrames = ((durationMs * fps) / 1000L).toInt().coerceIn(30, fps * 180)
            val bitrate = (safeW * safeH * 4).coerceIn(2_000_000, 18_000_000)

            val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, safeW, safeH).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            videoCodec = codec
            codec.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = codec.createInputSurface()
            codec.start()

            // Optional audio source track preparation (if already AAC/MP4/M4A muxable, or transcoded to AAC)
            val tempVideoOnly = if (audioFileOrUri != null) File(outFile.parentFile, "tmp_v_${outFile.name}") else outFile
            val activeMuxer = MediaMuxer(tempVideoOnly.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = activeMuxer
            var videoTrackIndex = -1
            var muxerStarted = false
            val bufferInfo = MediaCodec.BufferInfo()

            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) codec.signalEndOfInputStream()
                while (true) {
                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endOfStream) break
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            videoTrackIndex = activeMuxer.addTrack(codec.outputFormat)
                            activeMuxer.start()
                            muxerStarted = true
                        }
                        outIdx >= 0 -> {
                            val encoded = codec.getOutputBuffer(outIdx)
                            if (encoded != null && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bufferInfo.size > 0 && muxerStarted) {
                                encoded.position(bufferInfo.offset)
                                encoded.limit(bufferInfo.offset + bufferInfo.size)
                                activeMuxer.writeSampleData(videoTrackIndex, encoded, bufferInfo)
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            for (frameIdx in 0 until totalFrames) {
                if (cancelRequested) {
                    throw InterruptedException("تم إلغاء التصدير.")
                }
                val timeMs = (frameIdx * 1000L) / fps
                val canvas = inputSurface.lockCanvas(Rect(0, 0, safeW, safeH))
                try {
                    drawFrame(canvas, safeW, safeH, timeMs, durationMs)
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }
                drainEncoder(false)

                if (frameIdx % 6 == 0) {
                    val p = (frameIdx.toFloat() / totalFrames.toFloat()) * (if (audioFileOrUri != null) 0.82f else 0.98f)
                    val elapsed = System.currentTimeMillis() - startTimeMs
                    val eta = if (p > 0.05f) ((elapsed / p) * (1f - p)).toLong() else durationMs
                    _status.value = ExportJobStatus.Running(
                        progress = p,
                        elapsedMs = elapsed,
                        estimatedRemainingMs = eta,
                        estimatedSizeBytes = (bitrate / 8L) * (durationMs / 1000L),
                        stageLabel = "رندرة الإطارات (${frameIdx + 1}/$totalFrames)..."
                    )
                }
            }
            drainEncoder(true)

            try { activeMuxer.stop() } catch (_: Exception) {}
            try { activeMuxer.release() } catch (_: Exception) {}
            muxer = null
            try { codec.stop() } catch (_: Exception) {}
            try { codec.release() } catch (_: Exception) {}
            videoCodec = null

            // Mux audio using Media3 Transformer if audio source was provided
            if (audioFileOrUri != null) {
                _status.value = ExportJobStatus.Running(
                    progress = 0.88f,
                    elapsedMs = System.currentTimeMillis() - startTimeMs,
                    estimatedRemainingMs = 2500L,
                    estimatedSizeBytes = tempVideoOnly.length(),
                    stageLabel = "دمج التلاوة والصوت مع الفيديو..."
                )
                val muxed = muxVideoWithAudioViaTransformer(tempVideoOnly, audioFileOrUri, durationMs, outFile)
                tempVideoOnly.delete()
                if (muxed.isFailure) return@withContext muxed
            }

            val finalElapsed = System.currentTimeMillis() - startTimeMs
            MidadMediaUtils.saveVideoToMidadStudioFolder(context, outFile, outFile.name)
            _status.value = ExportJobStatus.Completed(outFile.absolutePath, outFile.length(), finalElapsed)
            Result.success(outFile)
        } catch (e: Exception) {
            outFile.delete()
            if (cancelRequested) {
                _status.value = ExportJobStatus.Cancelled
            } else {
                _status.value = ExportJobStatus.Failed(e.localizedMessage ?: "فشل إنشاء الفيديو")
            }
            Result.failure(e)
        } finally {
            try { muxer?.stop() } catch (_: Exception) {}
            try { muxer?.release() } catch (_: Exception) {}
            try { videoCodec?.stop() } catch (_: Exception) {}
            try { videoCodec?.release() } catch (_: Exception) {}
        }
    }

    private suspend fun muxVideoWithAudioViaTransformer(
        videoFile: File,
        audioUri: Uri,
        durationMs: Long,
        outFile: File
    ): Result<File> = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { cont ->
            val videoSeq = EditedMediaItemSequence.Builder(
                listOf(EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(videoFile))).setRemoveAudio(true).build())
            ).build()
            val audioMediaItem = MediaItem.Builder()
                .setUri(audioUri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(0L)
                        .setEndPositionMs(durationMs.coerceAtLeast(1000L))
                        .build()
                ).build()
            val audioSeq = EditedMediaItemSequence.Builder(
                listOf(EditedMediaItem.Builder(audioMediaItem).setRemoveVideo(true).build())
            ).build()

            val comp = Composition.Builder(listOf(videoSeq, audioSeq)).build()
            val transformer = Transformer.Builder(context)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        if (cont.isActive) cont.resume(Result.success(outFile))
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        // Fallback: keep video-only file if audio codec/URI failed rather than losing render
                        if (videoFile.exists() && !outFile.exists()) {
                            videoFile.copyTo(outFile, overwrite = true)
                            if (cont.isActive) cont.resume(Result.success(outFile))
                        } else if (cont.isActive) {
                            cont.resume(Result.failure(exportException))
                        }
                    }
                })
                .build()
            activeTransformer = transformer
            transformer.start(comp, outFile.absolutePath)
        }
    }

    private suspend fun exportTypographyOrTitleCanvasVideo(
        title: String,
        lines: List<String>,
        audioUri: Uri?,
        durationMs: Long,
        width: Int,
        height: Int,
        fps: Int,
        outFile: File
    ): Result<File> {
        return exportCanvasVideoWithAudio(outFile, width, height, fps, durationMs, audioUri) { canvas, w, h, timeMs, totalMs ->
            val progress = (timeMs.toFloat() / totalMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
            val bgPaint = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(0xFF090B0D.toInt(), 0xFF11161A.toInt(), 0xFF082D24.toInt()),
                    floatArrayOf(0f, 0.6f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

            // Subtle gold frame
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 4f
                color = 0xFFD6B66C.toInt()
                alpha = 180
            }
            canvas.drawRoundRect(RectF(36f, 36f, w - 36f, h - 36f), 28f, 28f, borderPaint)

            val displayText = lines.joinToString("\n\n")
            val revealChars = (displayText.length * (progress * 1.4f).coerceIn(0f, 1f)).toInt().coerceAtLeast(1)
            val visibleText = displayText.take(revealChars)

            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFF4F6F7.toInt()
                textSize = (w * 0.055f).coerceIn(32f, 84f)
                typeface = Typeface.DEFAULT_BOLD
                setShadowLayer(12f, 0f, 4f, 0xFF00C896.toInt())
            }
            val layout = StaticLayout.Builder.obtain(visibleText, 0, visibleText.length, tp, (w * 0.82f).toInt())
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .build()
            canvas.save()
            canvas.translate((w - layout.width) / 2f, (h - layout.height) / 2f)
            layout.draw(canvas)
            canvas.restore()

            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFD6B66C.toInt()
                textSize = (w * 0.028f).coerceIn(20f, 42f)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(title, w / 2f, h - 90f, subPaint)
        }
    }

    fun cancelExport() {
        cancelRequested = true
        Handler(Looper.getMainLooper()).post {
            try {
                activeTransformer?.cancel()
            } catch (_: Exception) {
            }
            _status.value = ExportJobStatus.Cancelled
        }
    }

    fun resetStatus() {
        _status.value = ExportJobStatus.Idle
    }

    fun scheduleBackgroundExport(project: MidadProject, config: ExportRequestConfig) {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val inputData = Data.Builder()
            .putString(BackgroundExportWorker.KEY_PROJECT_JSON, json.encodeToString(MidadProject.serializer(), project))
            .putString(BackgroundExportWorker.KEY_RES_NAME, config.resolution.name)
            .putInt(BackgroundExportWorker.KEY_FPS, config.fps)
            .putString(BackgroundExportWorker.KEY_CODEC_NAME, config.codec.name)
            .putString(BackgroundExportWorker.KEY_CONTAINER_NAME, config.container.name)
            .putString(BackgroundExportWorker.KEY_QUALITY_NAME, config.qualityMode.name)
            .build()

        val request = OneTimeWorkRequestBuilder<BackgroundExportWorker>()
            .setInputData(inputData)
            .build()
        WorkManager.getInstance(context).enqueue(request)
    }

    private fun resolveDimensions(aspect: AspectRatioOption, config: ExportRequestConfig): Pair<Int, Int> {
        val shortEdge = config.resolution.width
        val longEdge = config.resolution.height
        return when (aspect) {
            AspectRatioOption.PORTRAIT_9_16 -> shortEdge to longEdge
            AspectRatioOption.LANDSCAPE_16_9 -> longEdge to shortEdge
            AspectRatioOption.SQUARE_1_1 -> shortEdge to shortEdge
            AspectRatioOption.PORTRAIT_4_5 -> shortEdge to ((shortEdge * 5) / 4)
        }
    }
}

@UnstableApi
class BackgroundExportWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val projectJson = inputData.getString(KEY_PROJECT_JSON) ?: return Result.failure()
        val json = Json { ignoreUnknownKeys = true }
        val project = runCatching { json.decodeFromString(MidadProject.serializer(), projectJson) }.getOrNull()
            ?: return Result.failure()

        val resName = inputData.getString(KEY_RES_NAME) ?: "RES_1080P"
        val fps = inputData.getInt(KEY_FPS, 30)
        val codecName = inputData.getString(KEY_CODEC_NAME) ?: "H264"
        val containerName = inputData.getString(KEY_CONTAINER_NAME) ?: "MP4"
        val qualityName = inputData.getString(KEY_QUALITY_NAME) ?: "BALANCED"

        setForeground(createForegroundInfo("جاري تصدير: ${project.title}"))

        val engine = MidadExportEngine(applicationContext)
        val config = ExportRequestConfig(
            projectId = project.id,
            projectTitle = project.title,
            resolution = enumValues<com.example.domain.ExportResolution>().firstOrNull { it.name == resName }
                ?: com.example.domain.ExportResolution.RES_1080P,
            fps = fps,
            codec = enumValues<VideoCodecType>().firstOrNull { it.name == codecName } ?: VideoCodecType.H264,
            container = enumValues<com.example.domain.ExportContainerFormat>().firstOrNull { it.name == containerName }
                ?: com.example.domain.ExportContainerFormat.MP4,
            qualityMode = enumValues<com.example.domain.ExportQualityMode>().firstOrNull { it.name == qualityName }
                ?: com.example.domain.ExportQualityMode.BALANCED
        )

        val result = engine.exportProject(project, config)
        return if (result.isSuccess) {
            val file = result.getOrThrow()
            val db = MidadDatabase.getInstance(applicationContext)
            db.exportHistoryDao().insertExport(
                ExportHistoryEntity(
                    id = UUID.randomUUID().toString().take(12),
                    projectId = project.id,
                    projectTitle = project.title,
                    outputPath = file.absolutePath,
                    resolution = config.resolution.label,
                    fps = config.fps,
                    codec = config.codec.label,
                    container = config.container.label,
                    fileSizeBytes = file.length(),
                    elapsedMs = 0L,
                    createdAtMs = System.currentTimeMillis()
                )
            )
            showCompletionNotification(project.title, file.name)
            Result.success()
        } else {
            Result.failure()
        }
    }

    private fun createForegroundInfo(text: String): ForegroundInfo {
        val channelId = "midad_export_channel"
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(channelId, "تصدير Midad Studio", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val notif = NotificationCompat.Builder(applicationContext, channelId)
            .setContentTitle("Midad Studio")
            .setContentText(text)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(1001, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(1001, notif)
        }
    }

    private fun showCompletionNotification(title: String, fileName: String) {
        val channelId = "midad_export_channel"
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notif = NotificationCompat.Builder(applicationContext, channelId)
            .setContentTitle("اكتمل تصدير $title")
            .setContentText("تم الحفظ: $fileName")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setAutoCancel(true)
            .build()
        nm.notify(1002, notif)
    }

    companion object {
        const val KEY_PROJECT_JSON = "project_json"
        const val KEY_RES_NAME = "res_name"
        const val KEY_FPS = "fps"
        const val KEY_CODEC_NAME = "codec_name"
        const val KEY_CONTAINER_NAME = "container_name"
        const val KEY_QUALITY_NAME = "quality_name"
    }
}
