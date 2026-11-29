package com.example.filters

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import com.example.domain.ColorGradingSettings
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class CubeLut3D(
    val title: String,
    val size: Int,
    val domainMin: FloatArray = floatArrayOf(0f, 0f, 0f),
    val domainMax: FloatArray = floatArrayOf(1f, 1f, 1f),
    val table: FloatArray // size * size * size * 3 (RGB)
) {
    fun sample(rIn: Float, gIn: Float, bIn: Float): FloatArray {
        val rNorm = ((rIn - domainMin[0]) / (domainMax[0] - domainMin[0]).coerceAtLeast(1e-5f)).coerceIn(0f, 1f)
        val gNorm = ((gIn - domainMin[1]) / (domainMax[1] - domainMin[1]).coerceAtLeast(1e-5f)).coerceIn(0f, 1f)
        val bNorm = ((bIn - domainMin[2]) / (domainMax[2] - domainMin[2]).coerceAtLeast(1e-5f)).coerceIn(0f, 1f)

        val maxIdx = (size - 1).toFloat()
        val rf = rNorm * maxIdx
        val gf = gNorm * maxIdx
        val bf = bNorm * maxIdx

        val r0 = rf.toInt().coerceIn(0, size - 1)
        val g0 = gf.toInt().coerceIn(0, size - 1)
        val b0 = bf.toInt().coerceIn(0, size - 1)
        val r1 = (r0 + 1).coerceAtMost(size - 1)
        val g1 = (g0 + 1).coerceAtMost(size - 1)
        val b1 = (b0 + 1).coerceAtMost(size - 1)

        val dr = rf - r0
        val dg = gf - g0
        val db = bf - b0

        fun getAt(ri: Int, gi: Int, bi: Int, c: Int): Float {
            val idx = ((bi * size * size) + (gi * size) + ri) * 3 + c
            return table[idx]
        }

        val out = FloatArray(3)
        for (c in 0..2) {
            val c000 = getAt(r0, g0, b0, c)
            val c100 = getAt(r1, g0, b0, c)
            val c010 = getAt(r0, g1, b0, c)
            val c110 = getAt(r1, g1, b0, c)
            val c001 = getAt(r0, g0, b1, c)
            val c101 = getAt(r1, g0, b1, c)
            val c011 = getAt(r0, g1, b1, c)
            val c111 = getAt(r1, g1, b1, c)

            val c00 = c000 * (1f - dr) + c100 * dr
            val c10 = c010 * (1f - dr) + c110 * dr
            val c01 = c001 * (1f - dr) + c101 * dr
            val c11 = c011 * (1f - dr) + c111 * dr

            val c0 = c00 * (1f - dg) + c10 * dg
            val c1 = c01 * (1f - dg) + c11 * dg

            out[c] = (c0 * (1f - db) + c1 * db).coerceIn(0f, 1f)
        }
        return out
    }
}

object CubeLutParser {

    fun parse(inputStream: InputStream): CubeLut3D? {
        return try {
            var title = "Imported LUT"
            var size = 0
            val domainMin = floatArrayOf(0f, 0f, 0f)
            val domainMax = floatArrayOf(1f, 1f, 1f)
            val entries = ArrayList<Float>()

            BufferedReader(InputStreamReader(inputStream)).use { reader ->
                reader.lineSequence().forEach { rawLine ->
                    val line = rawLine.trim()
                    if (line.isEmpty() || line.startsWith("#")) return@forEach
                    when {
                        line.startsWith("TITLE", ignoreCase = true) -> {
                            title = line.substringAfter(" ").replace("\"", "").trim().ifBlank { title }
                        }
                        line.startsWith("LUT_3D_SIZE", ignoreCase = true) -> {
                            size = line.split(Regex("\\s+")).getOrNull(1)?.toIntOrNull() ?: 0
                        }
                        line.startsWith("DOMAIN_MIN", ignoreCase = true) -> {
                            val parts = line.split(Regex("\\s+"))
                            if (parts.size >= 4) {
                                domainMin[0] = parts[1].toFloatOrNull() ?: 0f
                                domainMin[1] = parts[2].toFloatOrNull() ?: 0f
                                domainMin[2] = parts[3].toFloatOrNull() ?: 0f
                            }
                        }
                        line.startsWith("DOMAIN_MAX", ignoreCase = true) -> {
                            val parts = line.split(Regex("\\s+"))
                            if (parts.size >= 4) {
                                domainMax[0] = parts[1].toFloatOrNull() ?: 1f
                                domainMax[1] = parts[2].toFloatOrNull() ?: 1f
                                domainMax[2] = parts[3].toFloatOrNull() ?: 1f
                            }
                        }
                        else -> {
                            val parts = line.split(Regex("\\s+"))
                            if (parts.size >= 3) {
                                val r = parts[0].toFloatOrNull()
                                val g = parts[1].toFloatOrNull()
                                val b = parts[2].toFloatOrNull()
                                if (r != null && g != null && b != null) {
                                    entries.add(r)
                                    entries.add(g)
                                    entries.add(b)
                                }
                            }
                        }
                    }
                }
            }

            if (size in 2..65 && entries.size >= size * size * size * 3) {
                CubeLut3D(
                    title = title,
                    size = size,
                    domainMin = domainMin,
                    domainMax = domainMax,
                    table = entries.take(size * size * size * 3).toFloatArray()
                )
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun exportToCubeString(settings: ColorGradingSettings, size: Int = 17): String {
        val sb = StringBuilder()
        sb.appendLine("# Exported by Midad Studio Color Lab")
        sb.appendLine("TITLE \"${settings.presetName.ifBlank { "Midad_Custom_Look" }}\"")
        sb.appendLine("LUT_3D_SIZE $size")
        sb.appendLine("DOMAIN_MIN 0.0 0.0 0.0")
        sb.appendLine("DOMAIN_MAX 1.0 1.0 1.0")
        val maxIdx = (size - 1).toFloat()
        for (bi in 0 until size) {
            val b = bi / maxIdx
            for (gi in 0 until size) {
                val g = gi / maxIdx
                for (ri in 0 until size) {
                    val r = ri / maxIdx
                    val out = transformRgbSample(r, g, b, settings)
                    sb.appendLine(String.format("%.6f %.6f %.6f", out[0], out[1], out[2]))
                }
            }
        }
        return sb.toString()
    }

    fun transformRgbSample(rIn: Float, gIn: Float, bIn: Float, s: ColorGradingSettings): FloatArray {
        val expMul = 2.0f.pow(s.exposure)
        var r = rIn * expMul
        var g = gIn * expMul
        var b = bIn * expMul

        // Temperature & Tint
        r += s.temperature * 0.14f + s.tint * 0.05f
        g -= s.tint * 0.08f
        b -= s.temperature * 0.14f - s.tint * 0.05f

        // Blacks & Whites
        val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
        if (luma < 0.35f) {
            val shadowWeight = (1f - luma / 0.35f)
            val adj = s.shadows * 0.18f + s.blacks * 0.12f
            r += adj * shadowWeight
            g += adj * shadowWeight
            b += adj * shadowWeight
        }
        if (luma > 0.60f) {
            val hiWeight = ((luma - 0.60f) / 0.40f).coerceIn(0f, 1f)
            val adj = s.highlights * 0.18f + s.whites * 0.12f
            r += adj * hiWeight
            g += adj * hiWeight
            b += adj * hiWeight
        }

        // Lift / Gamma / Gain Color Wheels
        val liftW = (1f - luma).coerceIn(0f, 1f)
        val gainW = luma.coerceIn(0f, 1f)
        val gammaW = (1f - abs(luma - 0.5f) * 2f).coerceIn(0f, 1f)
        r += (s.liftRgb.getOrElse(0) { 0f } * liftW + s.gammaRgb.getOrElse(0) { 0f } * gammaW + s.gainRgb.getOrElse(0) { 0f } * gainW) * 0.25f
        g += (s.liftRgb.getOrElse(1) { 0f } * liftW + s.gammaRgb.getOrElse(1) { 0f } * gammaW + s.gainRgb.getOrElse(1) { 0f } * gainW) * 0.25f
        b += (s.liftRgb.getOrElse(2) { 0f } * liftW + s.gammaRgb.getOrElse(2) { 0f } * gammaW + s.gainRgb.getOrElse(2) { 0f } * gainW) * 0.25f

        // Contrast
        r = (r - 0.5f) * s.contrast + 0.5f
        g = (g - 0.5f) * s.contrast + 0.5f
        b = (b - 0.5f) * s.contrast + 0.5f

        // Saturation & Vibrance
        val postLuma = 0.2126f * r + 0.7152f * g + 0.0722f * b
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val satAmt = s.saturation * s.hslSatScale + s.vibrance * (1f - (maxC - minC).coerceIn(0f, 1f)) * 0.5f
        r = postLuma + (r - postLuma) * satAmt
        g = postLuma + (g - postLuma) * satAmt
        b = postLuma + (b - postLuma) * satAmt

        return floatArrayOf(r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f))
    }
}

object ColorLabEngine {

    val cinematicPresets: List<ColorGradingSettings> = listOf(
        ColorGradingSettings(presetName = "Natural"),
        ColorGradingSettings(
            presetName = "Teal and Orange",
            contrast = 1.18f,
            saturation = 1.15f,
            temperature = 0.16f,
            shadows = -0.10f,
            highlights = 0.08f,
            liftRgb = listOf(-0.14f, 0.05f, 0.16f),
            gainRgb = listOf(0.18f, 0.06f, -0.14f),
            vignette = 0.25f
        ),
        ColorGradingSettings(
            presetName = "Film Look",
            exposure = 0.05f,
            contrast = 1.12f,
            saturation = 0.92f,
            blacks = 0.08f,
            shadows = 0.06f,
            grain = 0.22f,
            vignette = 0.20f,
            gammaRgb = listOf(0.02f, 0.01f, -0.02f)
        ),
        ColorGradingSettings(
            presetName = "Vintage Film",
            contrast = 0.95f,
            saturation = 0.80f,
            temperature = 0.24f,
            tint = 0.08f,
            blacks = 0.15f,
            grain = 0.35f,
            vignette = 0.35f
        ),
        ColorGradingSettings(
            presetName = "Warm Cinematic",
            exposure = 0.08f,
            contrast = 1.15f,
            saturation = 1.12f,
            temperature = 0.30f,
            gainRgb = listOf(0.14f, 0.08f, -0.08f),
            vignette = 0.22f
        ),
        ColorGradingSettings(
            presetName = "Cold Cinematic",
            contrast = 1.16f,
            saturation = 0.88f,
            temperature = -0.28f,
            tint = -0.05f,
            liftRgb = listOf(-0.08f, 0.02f, 0.14f),
            vignette = 0.28f
        ),
        ColorGradingSettings(
            presetName = "Moody",
            exposure = -0.18f,
            contrast = 1.26f,
            saturation = 0.72f,
            shadows = -0.18f,
            highlights = -0.12f,
            vignette = 0.42f
        ),
        ColorGradingSettings(
            presetName = "Black and White",
            contrast = 1.28f,
            saturation = 0f,
            sharpen = 0.25f,
            grain = 0.18f,
            vignette = 0.25f
        )
    )

    fun buildColorMatrix(s: ColorGradingSettings): ColorMatrix {
        val cm = ColorMatrix()

        // Saturation
        val sat = (s.saturation * s.hslSatScale).coerceIn(0f, 2.5f)
        val satMatrix = ColorMatrix().apply { setSaturation(sat) }
        cm.postConcat(satMatrix)

        // Exposure, Contrast, Temperature, Tint, Blacks/Whites
        val exp = 2f.pow(s.exposure)
        val c = s.contrast * exp
        val translate = 128f * (1f - s.contrast) + (s.blacks + s.whites) * 28f + s.hslLumShift * 40f

        val rGain = (1f + s.temperature * 0.18f + s.gainRgb.getOrElse(0) { 0f } * 0.2f).coerceIn(0.4f, 1.8f)
        val gGain = (1f - s.tint * 0.12f + s.gammaRgb.getOrElse(1) { 0f } * 0.2f).coerceIn(0.4f, 1.8f)
        val bGain = (1f - s.temperature * 0.18f + s.liftRgb.getOrElse(2) { 0f } * 0.2f).coerceIn(0.4f, 1.8f)

        val scaleMat = ColorMatrix(
            floatArrayOf(
                c * rGain, 0f, 0f, 0f, translate,
                0f, c * gGain, 0f, 0f, translate,
                0f, 0f, c * bGain, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        cm.postConcat(scaleMat)
        return cm
    }

    fun applyColorGradingToBitmap(
        source: Bitmap,
        settings: ColorGradingSettings,
        lut: CubeLut3D? = null
    ): Bitmap {
        val safeSrc = if (source.config == Bitmap.Config.ARGB_8888) source else source.copy(Bitmap.Config.ARGB_8888, false)
        val result = Bitmap.createBitmap(safeSrc.width, safeSrc.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(buildColorMatrix(settings))
        }
        canvas.drawBitmap(safeSrc, 0f, 0f, paint)

        // Apply 3D LUT + Vignette if active
        if (lut != null || settings.vignette > 0.02f) {
            val w = result.width
            val h = result.height
            val pixels = IntArray(w * h)
            result.getPixels(pixels, 0, w, 0, 0, w, h)
            val lutMix = settings.lutIntensity.coerceIn(0f, 1f)
            val vig = settings.vignette.coerceIn(0f, 1f)
            val cx = w * 0.5f
            val cy = h * 0.5f
            val maxDistSq = cx * cx + cy * cy

            for (y in 0 until h) {
                val dy = y - cy
                for (x in 0 until w) {
                    val idx = y * w + x
                    val px = pixels[idx]
                    val a = (px ushr 24) and 0xFF
                    var r = ((px ushr 16) and 0xFF) / 255f
                    var g = ((px ushr 8) and 0xFF) / 255f
                    var b = (px and 0xFF) / 255f

                    if (lut != null) {
                        val mapped = lut.sample(r, g, b)
                        r = r * (1f - lutMix) + mapped[0] * lutMix
                        g = g * (1f - lutMix) + mapped[1] * lutMix
                        b = b * (1f - lutMix) + mapped[2] * lutMix
                    }

                    if (vig > 0.02f) {
                        val dx = x - cx
                        val distRatio = ((dx * dx + dy * dy) / maxDistSq).coerceIn(0f, 1f)
                        val falloff = (1f - vig * 0.72f * distRatio * distRatio).coerceIn(0.15f, 1f)
                        r *= falloff
                        g *= falloff
                        b *= falloff
                    }

                    val ri = (r.coerceIn(0f, 1f) * 255f).roundToInt()
                    val gi = (g.coerceIn(0f, 1f) * 255f).roundToInt()
                    val bi = (b.coerceIn(0f, 1f) * 255f).roundToInt()
                    pixels[idx] = (a shl 24) or (ri shl 16) or (gi shl 8) or bi
                }
            }
            result.setPixels(pixels, 0, w, 0, 0, w, h)
        }
        return result
    }

    fun analyzeBitmapForSmartColor(bitmap: Bitmap): ColorGradingSettings {
        val scaled = Bitmap.createScaledBitmap(bitmap, 64, 64, true)
        val pixels = IntArray(64 * 64)
        scaled.getPixels(pixels, 0, 64, 0, 0, 64, 64)

        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var sumLuma = 0.0
        var sumLumaSq = 0.0

        for (px in pixels) {
            val r = ((px ushr 16) and 0xFF) / 255.0
            val g = ((px ushr 8) and 0xFF) / 255.0
            val b = (px and 0xFF) / 255.0
            val l = 0.2126 * r + 0.7152 * g + 0.0722 * b
            sumR += r; sumG += g; sumB += b
            sumLuma += l; sumLumaSq += l * l
        }

        val n = pixels.size.toDouble()
        val avgR = (sumR / n).toFloat()
        val avgG = (sumG / n).toFloat()
        val avgB = (sumB / n).toFloat()
        val avgL = (sumLuma / n).toFloat()
        val stdL = sqrt((sumLumaSq / n - avgL * avgL).coerceAtLeast(0.0001)).toFloat()

        // Suggest balanced exposure toward 0.48 mean luma, contrast boost if flat, and neutral white balance
        val suggestedExp = ((0.48f - avgL) * 1.4f).coerceIn(-0.8f, 0.8f)
        val suggestedContrast = if (stdL < 0.18f) 1.20f else if (stdL > 0.30f) 0.96f else 1.08f
        val tempCorrection = ((avgB - avgR) * 0.9f).coerceIn(-0.45f, 0.45f)
        val tintCorrection = ((avgG - (avgR + avgB) * 0.5f) * 0.6f).coerceIn(-0.3f, 0.3f)

        return ColorGradingSettings(
            presetName = "Smart Balanced",
            exposure = suggestedExp,
            contrast = suggestedContrast,
            saturation = 1.10f,
            temperature = tempCorrection,
            tint = tintCorrection,
            vibrance = 0.15f,
            shadows = if (avgL < 0.35f) 0.15f else 0f,
            highlights = if (avgL > 0.65f) -0.15f else 0.05f
        )
    }

    fun matchClipColors(targetFrame: Bitmap, referenceFrame: Bitmap, base: ColorGradingSettings): ColorGradingSettings {
        fun stats(bmp: Bitmap): FloatArray {
            val s = Bitmap.createScaledBitmap(bmp, 48, 48, true)
            val px = IntArray(48 * 48)
            s.getPixels(px, 0, 48, 0, 0, 48, 48)
            var r = 0f; var g = 0f; var b = 0f; var l = 0f; var lSq = 0f
            for (p in px) {
                val rf = ((p ushr 16) and 0xFF) / 255f
                val gf = ((p ushr 8) and 0xFF) / 255f
                val bf = (p and 0xFF) / 255f
                val lf = 0.2126f * rf + 0.7152f * gf + 0.0722f * bf
                r += rf; g += gf; b += bf; l += lf; lSq += lf * lf
            }
            val n = px.size.toFloat()
            val meanL = l / n
            val stdL = sqrt((lSq / n - meanL * meanL).coerceAtLeast(0.0001f))
            return floatArrayOf(r / n, g / n, b / n, meanL, stdL)
        }

        val t = stats(targetFrame)
        val r = stats(referenceFrame)
        val expDelta = ((r[3] - t[3]) * 1.8f).coerceIn(-1.0f, 1.0f)
        val contrastRatio = (r[4] / t[4].coerceAtLeast(0.05f)).coerceIn(0.75f, 1.45f)
        val tempDelta = (((r[0] - r[2]) - (t[0] - t[2])) * 1.2f).coerceIn(-0.6f, 0.6f)
        val tintDelta = (((r[1] - (r[0] + r[2]) * 0.5f) - (t[1] - (t[0] + t[2]) * 0.5f)) * 0.8f).coerceIn(-0.4f, 0.4f)

        return base.copy(
            presetName = "Matched Look",
            exposure = expDelta,
            contrast = contrastRatio,
            temperature = tempDelta,
            tint = tintDelta,
            gainRgb = listOf(
                ((r[0] - t[0]) * 0.8f).coerceIn(-0.5f, 0.5f),
                ((r[1] - t[1]) * 0.8f).coerceIn(-0.5f, 0.5f),
                ((r[2] - t[2]) * 0.8f).coerceIn(-0.5f, 0.5f)
            )
        )
    }
}
