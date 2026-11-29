package com.example.imageeditor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.domain.ColorGradingSettings
import com.example.filters.ColorLabEngine
import com.example.filters.CubeLut3D
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

enum class PhotoExportFormat(val ext: String, val compressFormat: Bitmap.CompressFormat, val mimeType: String) {
    PNG("png", Bitmap.CompressFormat.PNG, "image/png"),
    JPG("jpg", Bitmap.CompressFormat.JPEG, "image/jpeg"),
    WEBP("webp", Bitmap.CompressFormat.WEBP_LOSSY, "image/webp")
}

data class PhotoTextLayer(
    val id: String,
    val text: String,
    val xFraction: Float = 0.5f,
    val yFraction: Float = 0.5f,
    val fontSizePx: Float = 64f,
    val colorInt: Int = Color.WHITE,
    val shadowRadius: Float = 8f,
    val typeface: Typeface? = null
)

data class PhotoEditState(
    val rotationDeg: Float = 0f,
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val targetWidth: Int = 0,
    val targetHeight: Int = 0,
    val blurRadius: Int = 0,
    val borderWidthPx: Float = 0f,
    val borderColorHex: String = "#D6B66C",
    val removeBackgroundEnabled: Boolean = false,
    val backgroundReplacementColorHex: String = "#090B0D",
    val colorSettings: ColorGradingSettings = ColorGradingSettings(),
    val textLayers: List<PhotoTextLayer> = emptyList()
)

object PhotoEditorEngine {

    suspend fun loadBitmapFromUri(context: Context, uri: Uri, maxDim: Int = 2048): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, boundsOpts)
            }
            var inSampleSize = 1
            while ((boundsOpts.outWidth / inSampleSize) > maxDim || (boundsOpts.outHeight / inSampleSize) > maxDim) {
                inSampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun renderEditedBitmap(
        source: Bitmap,
        state: PhotoEditState,
        lut: CubeLut3D? = null
    ): Bitmap = withContext(Dispatchers.Default) {
        // 1. Crop
        val cLeft = (state.cropLeft.coerceIn(0f, 0.9f) * source.width).toInt()
        val cTop = (state.cropTop.coerceIn(0f, 0.9f) * source.height).toInt()
        val cRight = (state.cropRight.coerceIn(state.cropLeft + 0.05f, 1f) * source.width).toInt()
        val cBottom = (state.cropBottom.coerceIn(state.cropTop + 0.05f, 1f) * source.height).toInt()
        val cropped = Bitmap.createBitmap(
            source,
            cLeft,
            cTop,
            (cRight - cLeft).coerceAtLeast(8),
            (cBottom - cTop).coerceAtLeast(8)
        )

        // 2. Rotate & Flip
        val matrix = Matrix().apply {
            postScale(if (state.flipH) -1f else 1f, if (state.flipV) -1f else 1f)
            postRotate(state.rotationDeg)
        }
        var current = Bitmap.createBitmap(cropped, 0, 0, cropped.width, cropped.height, matrix, true)

        // 3. Optional Resize
        if (state.targetWidth > 64 && state.targetHeight > 64) {
            current = Bitmap.createScaledBitmap(current, state.targetWidth, state.targetHeight, true)
        }

        // 4. Optional Subject/Background Isolation (edge-aware corner chroma/luminance matting)
        if (state.removeBackgroundEnabled) {
            current = applySmartSubjectIsolation(current, parseColorSafe(state.backgroundReplacementColorHex, Color.parseColor("#090B0D")))
        }

        // 5. Color Grading & LUT
        current = ColorLabEngine.applyColorGradingToBitmap(current, state.colorSettings, lut)

        // 6. Fast Box Blur if requested
        if (state.blurRadius > 0) {
            current = fastBoxBlur(current, state.blurRadius.coerceIn(1, 18))
        }

        // 7. Borders & Text Layers
        val finalBmp = current.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(finalBmp)

        for (layer in state.textLayers) {
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = layer.colorInt
                textSize = layer.fontSizePx
                typeface = layer.typeface ?: Typeface.DEFAULT_BOLD
                if (layer.shadowRadius > 0f) {
                    setShadowLayer(layer.shadowRadius, 0f, 4f, Color.BLACK)
                }
            }
            val maxW = (finalBmp.width * 0.85f).toInt().coerceAtLeast(100)
            val layout = StaticLayout.Builder.obtain(layer.text, 0, layer.text.length, tp, maxW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .build()
            val x = (layer.xFraction * finalBmp.width - layout.width / 2f).coerceIn(16f, (finalBmp.width - layout.width - 16f).coerceAtLeast(16f))
            val y = (layer.yFraction * finalBmp.height - layout.height / 2f).coerceIn(16f, (finalBmp.height - layout.height - 16f).coerceAtLeast(16f))
            canvas.save()
            canvas.translate(x, y)
            layout.draw(canvas)
            canvas.restore()
        }

        if (state.borderWidthPx > 0.5f) {
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = state.borderWidthPx * 2f
                color = parseColorSafe(state.borderColorHex, Color.parseColor("#D6B66C"))
            }
            canvas.drawRect(RectF(0f, 0f, finalBmp.width.toFloat(), finalBmp.height.toFloat()), borderPaint)
        }

        finalBmp
    }

    suspend fun exportBitmap(
        bitmap: Bitmap,
        outFile: File,
        format: PhotoExportFormat,
        quality: Int = 94
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(format.compressFormat, quality.coerceIn(60, 100), fos)
            }
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun applySmartSubjectIsolation(src: Bitmap, bgColor: Int): Bitmap {
        val w = src.width
        val h = src.height
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)

        // Sample average color of the 4 border corners as background key
        val corners = listOf(px[0], px[w - 1], px[(h - 1) * w], px[h * w - 1])
        var bgR = 0; var bgG = 0; var bgB = 0
        for (c in corners) {
            bgR += (c ushr 16) and 0xFF
            bgG += (c ushr 8) and 0xFF
            bgB += c and 0xFF
        }
        bgR /= 4; bgG /= 4; bgB /= 4

        for (i in px.indices) {
            val c = px[i]
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            val dist = abs(r - bgR) + abs(g - bgG) + abs(b - bgB)
            val x = i % w
            val y = i / w
            val dx = (x - w * 0.5f) / (w * 0.5f)
            val dy = (y - h * 0.5f) / (h * 0.5f)
            val centerBias = (dx * dx + dy * dy)
            if (dist < 75 && centerBias > 0.25f) {
                px[i] = bgColor
            }
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun fastBoxBlur(src: Bitmap, radius: Int): Bitmap {
        val downscale = 4
        val sw = (src.width / downscale).coerceAtLeast(16)
        val sh = (src.height / downscale).coerceAtLeast(16)
        val small = Bitmap.createScaledBitmap(src, sw, sh, true)
        val w = small.width
        val h = small.height
        val pix = IntArray(w * h)
        small.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val r = radius.coerceIn(1, 6)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var rr = 0; var gg = 0; var bb = 0; var count = 0
                for (ky in -r..r) {
                    val ny = (y + ky).coerceIn(0, h - 1)
                    for (kx in -r..r) {
                        val nx = (x + kx).coerceIn(0, w - 1)
                        val c = pix[ny * w + nx]
                        rr += (c ushr 16) and 0xFF
                        gg += (c ushr 8) and 0xFF
                        bb += c and 0xFF
                        count++
                    }
                }
                out[y * w + x] = (0xFF shl 24) or ((rr / count) shl 16) or ((gg / count) shl 8) or (bb / count)
            }
        }
        val blurredSmall = Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
        return Bitmap.createScaledBitmap(blurredSmall, src.width, src.height, true)
    }

    private fun parseColorSafe(hex: String, fallback: Int): Int {
        return try {
            Color.parseColor(hex)
        } catch (_: Exception) {
            fallback
        }
    }
}
