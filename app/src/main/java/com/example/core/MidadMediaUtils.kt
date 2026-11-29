package com.example.core

import android.content.Context
import android.content.Intent
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.StatFs
import androidx.core.content.FileProvider
import com.example.domain.ExportResolution
import com.example.domain.VideoCodecType
import java.io.File

data class DeviceMediaCapabilities(
    val supportedResolutions: List<ExportResolution>,
    val supportedCodecs: List<VideoCodecType>,
    val maxFps: Int,
    val hasHardwareAvcEncoder: Boolean,
    val hasHardwareHevcEncoder: Boolean,
    val hasAv1Encoder: Boolean,
    val availableStorageBytes: Long,
    val thermalWarning: Boolean
)

data class ProbedMediaInfo(
    val uriString: String,
    val displayName: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val hasAudio: Boolean,
    val hasVideo: Boolean,
    val mimeType: String,
    val sizeBytes: Long
)

object MidadMediaUtils {

    fun probeDeviceCapabilities(context: Context): DeviceMediaCapabilities {
        val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        val encoders = codecList.codecInfos.filter { it.isEncoder }

        var maxW = 1920
        var maxH = 1080
        var maxFps = 60
        var hwAvc = false
        var hwHevc = false
        var av1 = false

        for (info in encoders) {
            val isHw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                info.isHardwareAccelerated
            } else {
                !info.name.startsWith("OMX.google.") && !info.name.startsWith("c2.android.")
            }

            if (info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true) }) {
                if (isHw) hwAvc = true
                updateCaps(info, MediaFormat.MIMETYPE_VIDEO_AVC) { w, h, fps ->
                    if (w * h > maxW * maxH) { maxW = w; maxH = h }
                    if (fps > maxFps) maxFps = fps
                }
            }
            if (info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_HEVC, ignoreCase = true) }) {
                if (isHw) hwHevc = true
                updateCaps(info, MediaFormat.MIMETYPE_VIDEO_HEVC) { w, h, fps ->
                    if (w * h > maxW * maxH) { maxW = w; maxH = h }
                    if (fps > maxFps) maxFps = fps
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_AV1, ignoreCase = true) }
            ) {
                av1 = true
            }
        }

        val resolutions = buildList {
            add(ExportResolution.RES_480P)
            add(ExportResolution.RES_720P)
            add(ExportResolution.RES_1080P)
            if (maxW >= 2560 || maxH >= 1440) add(ExportResolution.RES_2K)
            if (maxW >= 3840 || maxH >= 2160) add(ExportResolution.RES_4K)
            if (maxW >= 7680 || maxH >= 4320) add(ExportResolution.RES_8K)
        }

        val codecs = buildList {
            add(VideoCodecType.H264)
            if (hwHevc || encoders.any { it.supportedTypes.contains(MediaFormat.MIMETYPE_VIDEO_HEVC) }) {
                add(VideoCodecType.H265)
            }
            if (av1) add(VideoCodecType.AV1)
        }

        val statFs = StatFs(context.filesDir.absolutePath)
        val availableBytes = statFs.availableBlocksLong * statFs.blockSizeLong

        val thermalWarning = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val status = pm?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE
            status >= PowerManager.THERMAL_STATUS_SEVERE
        } else {
            false
        }

        return DeviceMediaCapabilities(
            supportedResolutions = resolutions,
            supportedCodecs = codecs,
            maxFps = maxFps.coerceIn(30, 120),
            hasHardwareAvcEncoder = hwAvc,
            hasHardwareHevcEncoder = hwHevc,
            hasAv1Encoder = av1,
            availableStorageBytes = availableBytes,
            thermalWarning = thermalWarning
        )
    }

    private inline fun updateCaps(
        info: MediaCodecInfo,
        mime: String,
        onFound: (Int, Int, Int) -> Unit
    ) {
        try {
            val videoCaps = info.getCapabilitiesForType(mime).videoCapabilities ?: return
            val maxW = videoCaps.supportedWidths.upper
            val maxH = videoCaps.supportedHeights.upper
            val maxFps = videoCaps.supportedFrameRates.upper.toInt()
            onFound(maxW, maxH, maxFps)
        } catch (_: Exception) {
        }
    }

    fun probeMediaUri(context: Context, uri: Uri): ProbedMediaInfo {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri) ?: guessMimeFromUri(uri)
        var sizeBytes = 0L
        var displayName = uri.lastPathSegment ?: "media_item"

        resolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
            }
        }

        if (uri.scheme == "file" && uri.path != null) {
            val file = File(uri.path!!)
            if (file.exists()) {
                sizeBytes = file.length()
                displayName = file.name
            }
        }

        var durationMs = 0L
        var width = 1080
        var height = 1920
        var hasAudio = mime.startsWith("audio/")
        var hasVideo = mime.startsWith("video/")

        if (mime.startsWith("video/") || mime.startsWith("audio/")) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: width
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: height
                hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) != null || mime.startsWith("audio/")
                hasVideo = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) != null || mime.startsWith("video/")
            } catch (_: Exception) {
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }
        } else if (mime.startsWith("image/")) {
            durationMs = 5000L
            try {
                resolver.openInputStream(uri)?.use { stream ->
                    val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    android.graphics.BitmapFactory.decodeStream(stream, null, opts)
                    if (opts.outWidth > 0 && opts.outHeight > 0) {
                        width = opts.outWidth
                        height = opts.outHeight
                    }
                }
            } catch (_: Exception) {
            }
        }

        return ProbedMediaInfo(
            uriString = uri.toString(),
            displayName = displayName,
            durationMs = durationMs.coerceAtLeast(if (mime.startsWith("image/")) 5000L else 1000L),
            width = width,
            height = height,
            hasAudio = hasAudio,
            hasVideo = hasVideo,
            mimeType = mime,
            sizeBytes = sizeBytes
        )
    }

    private fun guessMimeFromUri(uri: Uri): String {
        val lower = uri.toString().lowercase()
        return when {
            lower.endsWith(".mp4") || lower.endsWith(".mov") || lower.endsWith(".mkv") || lower.endsWith(".webm") -> "video/mp4"
            lower.endsWith(".mp3") || lower.endsWith(".wav") || lower.endsWith(".aac") || lower.endsWith(".m4a") -> "audio/mpeg"
            lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".webp") -> "image/jpeg"
            else -> "application/octet-stream"
        }
    }

    fun formatDuration(ms: Long): String {
        val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format("%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format("%02d:%02d", minutes, seconds)
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format("%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format("%.1f MB", mb)
        return String.format("%.2f GB", mb / 1024.0)
    }

    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        if (!file.exists()) return
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun getExportsDir(context: Context): File = File(context.filesDir, "exports").apply { mkdirs() }
    fun getAudioCacheDir(context: Context): File = File(context.filesDir, "audio_cache").apply { mkdirs() }
    fun getQuranCacheDir(context: Context): File = File(context.filesDir, "quran_cache").apply { mkdirs() }
    fun getCustomFontsDir(context: Context): File = File(context.filesDir, "custom_fonts").apply { mkdirs() }
    fun getLutsDir(context: Context): File = File(context.filesDir, "luts").apply { mkdirs() }
    fun getMusicStudioDir(context: Context): File = File(context.filesDir, "music_studio").apply { mkdirs() }

    const val MIDAD_PUBLIC_FOLDER_NAME = "Midad Studio"

    fun buildPublicRelativePath(baseDirectory: String): String = "$baseDirectory/$MIDAD_PUBLIC_FOLDER_NAME"

    fun saveVideoToMidadStudioFolder(
        context: Context,
        sourceFile: File,
        displayName: String = sourceFile.name,
        mimeType: String = "video/mp4"
    ): Result<String> = saveFileToPublicMidadFolder(
        context = context,
        sourceFile = sourceFile,
        displayName = displayName,
        mimeType = mimeType,
        mediaCollection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            android.provider.MediaStore.Video.Media.getContentUri(android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else null,
        environmentDir = android.os.Environment.DIRECTORY_MOVIES
    )

    fun saveAudioToMidadStudioFolder(
        context: Context,
        sourceFile: File,
        displayName: String = sourceFile.name,
        mimeType: String = guessAudioMime(sourceFile.name)
    ): Result<String> = saveFileToPublicMidadFolder(
        context = context,
        sourceFile = sourceFile,
        displayName = displayName,
        mimeType = mimeType,
        mediaCollection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            android.provider.MediaStore.Audio.Media.getContentUri(android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else null,
        environmentDir = android.os.Environment.DIRECTORY_MUSIC
    )

    fun saveImageToMidadStudioFolder(
        context: Context,
        sourceFile: File,
        displayName: String = sourceFile.name,
        mimeType: String = "image/png"
    ): Result<String> = saveFileToPublicMidadFolder(
        context = context,
        sourceFile = sourceFile,
        displayName = displayName,
        mimeType = mimeType,
        mediaCollection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            android.provider.MediaStore.Images.Media.getContentUri(android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else null,
        environmentDir = android.os.Environment.DIRECTORY_PICTURES
    )

    private fun guessAudioMime(fileName: String): String {
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".wav") -> "audio/wav"
            lower.endsWith(".aac") || lower.endsWith(".m4a") -> "audio/mp4"
            lower.endsWith(".flac") -> "audio/flac"
            else -> "audio/mpeg"
        }
    }

    private fun saveFileToPublicMidadFolder(
        context: Context,
        sourceFile: File,
        displayName: String,
        mimeType: String,
        mediaCollection: Uri?,
        environmentDir: String
    ): Result<String> {
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            return Result.failure(IllegalArgumentException("Source file does not exist or is empty."))
        }
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && mediaCollection != null) {
                val relativePath = buildPublicRelativePath(environmentDir)
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                    put(android.provider.MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                    put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val itemUri = resolver.insert(mediaCollection, values)
                if (itemUri != null) {
                    try {
                        resolver.openOutputStream(itemUri)?.use { out ->
                            sourceFile.inputStream().use { inp -> inp.copyTo(out) }
                        } ?: throw IllegalStateException("Cannot open MediaStore output stream")
                        values.clear()
                        values.put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0)
                        resolver.update(itemUri, values, null, null)
                        return Result.success(itemUri.toString())
                    } catch (e: Exception) {
                        runCatching { resolver.delete(itemUri, null, null) }
                        throw e
                    }
                }
            }
            // Fallback for API 24-28 or Robolectric environments where MediaStore insert returns null
            val fallbackDir = File(context.getExternalFilesDir(environmentDir) ?: context.filesDir, MIDAD_PUBLIC_FOLDER_NAME).apply { mkdirs() }
            val dest = File(fallbackDir, displayName)
            sourceFile.inputStream().use { inp -> dest.outputStream().use { out -> inp.copyTo(out) } }
            Result.success(dest.absolutePath)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun computeDirectorySizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        dir.walkTopDown().forEach { if (it.isFile) total += it.length() }
        return total
    }
}
