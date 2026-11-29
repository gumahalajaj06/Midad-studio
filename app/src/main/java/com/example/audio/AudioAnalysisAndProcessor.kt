package com.example.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.domain.SubtitleItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class AudioAnalysisResult(
    val durationMs: Long,
    val sampleRate: Int,
    val waveform: List<Float>,
    val beatTimestampsMs: List<Long>,
    val estimatedBpm: Int
)

object AudioAnalysisEngine {

    suspend fun analyzeAudioUri(
        context: Context,
        uri: Uri,
        targetBars: Int = 96
    ): AudioAnalysisResult = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val trackFormat = extractor.getTrackFormat(i)
                val mime = trackFormat.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = trackFormat
                    break
                }
            }
            if (audioTrackIndex < 0 || format == null) {
                return@withContext AudioAnalysisResult(0L, 44100, emptyList(), emptyList(), 120)
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME)!!
            val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                format.getLong(MediaFormat.KEY_DURATION)
            } else 0L
            val durationMs = (durationUs / 1000L).coerceAtLeast(1000L)

            val codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            // Collect RMS energy in 50ms windows for real beat onset detection and waveform bars
            val windowMs = 50L
            val samplesPerWindow = ((sampleRate * channels * windowMs) / 1000L).toInt().coerceAtLeast(1)
            val windowEnergies = ArrayList<Float>()
            var currentWindowSumSq = 0.0
            var currentWindowCount = 0

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            // Cap decoded analysis at 180 seconds of audio so very long files stay fast & bounded in RAM
            val maxWindows = 3600

            while (!outputDone && windowEnergies.size < maxWindows) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && bufferInfo.size > 0) {
                        outBuf.order(ByteOrder.LITTLE_ENDIAN)
                        val shortBuf = outBuf.asShortBuffer()
                        while (shortBuf.hasRemaining() && windowEnergies.size < maxWindows) {
                            val sample = shortBuf.get() / 32768.0
                            currentWindowSumSq += sample * sample
                            currentWindowCount++
                            if (currentWindowCount >= samplesPerWindow) {
                                val rms = sqrt(currentWindowSumSq / currentWindowCount).toFloat()
                                windowEnergies.add(rms)
                                currentWindowSumSq = 0.0
                                currentWindowCount = 0
                            }
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                }
            }

            codec.stop()
            codec.release()

            if (windowEnergies.isEmpty()) {
                return@withContext AudioAnalysisResult(durationMs, sampleRate, List(targetBars) { 0.1f }, emptyList(), 120)
            }

            // Downsample window energies to targetBars waveform
            val maxE = windowEnergies.maxOrNull()?.coerceAtLeast(0.01f) ?: 1f
            val waveform = (0 until targetBars).map { barIdx ->
                val start = (barIdx * windowEnergies.size) / targetBars
                val end = (((barIdx + 1) * windowEnergies.size) / targetBars).coerceAtLeast(start + 1).coerceAtMost(windowEnergies.size)
                var peak = 0f
                for (k in start until end) {
                    peak = max(peak, windowEnergies[k])
                }
                (peak / maxE).coerceIn(0.05f, 1f)
            }

            // Onset / Beat detection via local spectral energy flux
            val beats = ArrayList<Long>()
            val localRadius = 6 // ~300ms each side
            var lastBeatMs = -350L
            for (i in 1 until windowEnergies.size) {
                val from = (i - localRadius).coerceAtLeast(0)
                val to = (i + localRadius).coerceAtMost(windowEnergies.size - 1)
                var sum = 0f
                for (j in from..to) sum += windowEnergies[j]
                val localAvg = sum / (to - from + 1)
                val cur = windowEnergies[i]
                val prev = windowEnergies[i - 1]
                val timeMs = i * windowMs
                if (cur > localAvg * 1.38f && cur > prev * 1.15f && cur > maxE * 0.18f && (timeMs - lastBeatMs) >= 280L) {
                    beats.add(timeMs)
                    lastBeatMs = timeMs
                }
            }

            val estimatedBpm = if (beats.size >= 4) {
                val intervals = (1 until beats.size).map { beats[it] - beats[it - 1] }.filter { it in 280L..1500L }
                if (intervals.isNotEmpty()) {
                    val avgInterval = intervals.average()
                    (60_000.0 / avgInterval).toInt().coerceIn(55, 195)
                } else 120
            } else 120

            AudioAnalysisResult(
                durationMs = durationMs,
                sampleRate = sampleRate,
                waveform = waveform,
                beatTimestampsMs = beats,
                estimatedBpm = estimatedBpm
            )
        } catch (_: Exception) {
            AudioAnalysisResult(0L, 44100, emptyList(), emptyList(), 120)
        } finally {
            try {
                extractor.release()
            } catch (_: Exception) {
            }
        }
    }

    suspend fun extractAudioFromVideo(
        context: Context,
        videoUri: Uri,
        outputFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        try {
            extractor.setDataSource(context, videoUri, null)
            var audioTrack = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrack = i
                    audioFormat = fmt
                    break
                }
            }
            if (audioTrack < 0 || audioFormat == null) {
                return@withContext Result.failure(IllegalStateException("لا يوجد مسار صوتي في هذا الفيديو."))
            }

            extractor.selectTrack(audioTrack)
            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxTrackIdx = muxer.addTrack(audioFormat)
            muxer.start()

            val maxBufSize = if (audioFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                audioFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(65536)
            } else 256 * 1024

            val buffer = ByteBuffer.allocate(maxBufSize)
            val info = MediaCodec.BufferInfo()
            while (true) {
                val size = extractor.readSampleData(buffer, 0)
                if (size < 0) break
                info.offset = 0
                info.size = size
                info.presentationTimeUs = extractor.sampleTime
                info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else 0
                muxer.writeSampleData(muxTrackIdx, buffer, info)
                extractor.advance()
            }
            Result.success(outputFile)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try { muxer?.stop() } catch (_: Exception) {}
            try { muxer?.release() } catch (_: Exception) {}
            try { extractor.release() } catch (_: Exception) {}
        }
    }
}

@UnstableApi
class MidadAudioEffectProcessor(
    private val volume: Float = 1f,
    private val fadeInMs: Long = 0L,
    private val fadeOutMs: Long = 0L,
    private val totalDurationMs: Long = 0L,
    private val noiseReduction: Float = 0f,
    private val compressorEnabled: Boolean = false,
    private val reverbMix: Float = 0f,
    private val echoDelayMs: Int = 0,
    private val eqBassDb: Float = 0f,
    private val eqTrebleDb: Float = 0f
) : BaseAudioProcessor() {

    private var delayBuffer = ShortArray(0)
    private var delayCursor = 0
    private var processedSamples = 0L
    private var prevSample = 0f

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        val delaySamples = ((inputAudioFormat.sampleRate * inputAudioFormat.channelCount * echoDelayMs.coerceAtLeast(80)) / 1000)
            .coerceIn(1024, 96000)
        delayBuffer = ShortArray(delaySamples)
        delayCursor = 0
        processedSamples = 0L
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        val outBuf = replaceOutputBuffer(remaining)
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        val bassGain = Math.pow(10.0, (eqBassDb / 20.0)).toFloat()
        val trebleGain = Math.pow(10.0, (eqTrebleDb / 20.0)).toFloat()
        val wetMix = max(reverbMix, if (echoDelayMs > 0) 0.28f else 0f).coerceIn(0f, 0.65f)

        while (inputBuffer.hasRemaining()) {
            val raw = inputBuffer.short
            var s = raw / 32768f

            // Simple noise gate
            if (noiseReduction > 0.01f && abs(s) < noiseReduction * 0.045f) {
                s *= 0.15f
            }

            // Simple 2-band tone EQ (low-pass vs high-pass split)
            val low = prevSample * 0.82f + s * 0.18f
            val high = s - low
            prevSample = low
            s = low * bassGain + high * trebleGain

            // Soft knee compressor
            if (compressorEnabled && abs(s) > 0.45f) {
                val sign = if (s >= 0f) 1f else -1f
                s = sign * (0.45f + (abs(s) - 0.45f) * 0.45f)
            }

            // Echo / Reverb delay line
            if (wetMix > 0.01f && delayBuffer.isNotEmpty()) {
                val delayed = delayBuffer[delayCursor] / 32768f
                val combined = (s + delayed * wetMix).coerceIn(-1f, 1f)
                delayBuffer[delayCursor] = (combined * 32767f).toInt().toShort()
                delayCursor = (delayCursor + 1) % delayBuffer.size
                s = combined
            }

            // Fade In / Fade Out envelope
            val timeMs = (processedSamples * 1000L) / (sampleRate * channels)
            var env = volume
            if (fadeInMs > 0L && timeMs < fadeInMs) {
                env *= (timeMs.toFloat() / fadeInMs).coerceIn(0f, 1f)
            }
            if (fadeOutMs > 0L && totalDurationMs > fadeOutMs && timeMs > totalDurationMs - fadeOutMs) {
                env *= ((totalDurationMs - timeMs).toFloat() / fadeOutMs).coerceIn(0f, 1f)
            }
            processedSamples++

            val finalSample = (s * env * 32767f).toInt().coerceIn(-32768, 32767).toShort()
            outBuf.putShort(finalSample)
        }
        outBuf.flip()
    }

    override fun onReset() {
        delayBuffer = ShortArray(0)
        delayCursor = 0
        processedSamples = 0L
        prevSample = 0f
    }
}

class VoiceoverRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null

    fun startRecording(file: File): Result<File> {
        return try {
            stopRecording()
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(128_000)
            mr.setAudioSamplingRate(44_100)
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            outputFile = file
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun stopRecording(): File? {
        val file = outputFile
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        outputFile = null
        return file
    }
}

object SrtSubtitleCodec {
    fun parse(srtContent: String): List<SubtitleItem> {
        val blocks = srtContent.trim().split(Regex("\\r?\\n\\r?\\n"))
        val result = ArrayList<SubtitleItem>()
        for (block in blocks) {
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.size >= 3) {
                val idx = lines[0].toIntOrNull() ?: (result.size + 1)
                val timeParts = lines[1].split("-->")
                if (timeParts.size == 2) {
                    val start = parseTimestamp(timeParts[0].trim())
                    val end = parseTimestamp(timeParts[1].trim())
                    val text = lines.drop(2).joinToString("\n")
                    result.add(SubtitleItem(index = idx, startMs = start, endMs = end, text = text))
                }
            }
        }
        return result
    }

    fun export(items: List<SubtitleItem>): String {
        val sb = StringBuilder()
        items.forEachIndexed { idx, item ->
            sb.appendLine(idx + 1)
            sb.appendLine("${formatTimestamp(item.startMs)} --> ${formatTimestamp(item.endMs)}")
            sb.appendLine(item.text)
            if (item.translatedText.isNotBlank()) {
                sb.appendLine(item.translatedText)
            }
            sb.appendLine()
        }
        return sb.toString()
    }

    private fun parseTimestamp(raw: String): Long {
        val cleaned = raw.replace(',', '.')
        val parts = cleaned.split(":")
        if (parts.size != 3) return 0L
        val h = parts[0].toLongOrNull() ?: 0L
        val m = parts[1].toLongOrNull() ?: 0L
        val secParts = parts[2].split(".")
        val s = secParts[0].toLongOrNull() ?: 0L
        val ms = secParts.getOrNull(1)?.padEnd(3, '0')?.take(3)?.toLongOrNull() ?: 0L
        return ((h * 3600) + (m * 60) + s) * 1000L + ms
    }

    private fun formatTimestamp(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val hours = safe / 3_600_000L
        val mins = (safe % 3_600_000L) / 60_000L
        val secs = (safe % 60_000L) / 1000L
        val millis = safe % 1000L
        return String.format("%02d:%02d:%02d,%03d", hours, mins, secs, millis)
    }
}
