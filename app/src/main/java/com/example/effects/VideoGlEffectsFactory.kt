package com.example.effects

import android.content.Context
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Crop
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbMatrix
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextOverlay
import androidx.media3.effect.TextureOverlay
import com.example.domain.ColorGradingSettings
import com.example.domain.EasingType
import com.example.domain.KeyframePoint
import com.example.domain.TextOverlayItem
import com.example.domain.TransitionType
import com.example.domain.VideoClipItem
import com.example.domain.VideoEffectType
import com.example.filters.ColorLabEngine
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

@UnstableApi
object VideoGlEffectsFactory {

    fun buildEffectsForClip(
        clip: VideoClipItem,
        colorGrading: ColorGradingSettings,
        textOverlays: List<TextOverlayItem>,
        targetWidth: Int? = null,
        targetHeight: Int? = null
    ): List<Effect> {
        val effects = ArrayList<Effect>()

        // 1. Crop (normalized 0..1 -> NDC -1..1)
        if (clip.cropLeft > 0.01f || clip.cropTop > 0.01f || clip.cropRight < 0.99f || clip.cropBottom < 0.99f) {
            val ndcLeft = (clip.cropLeft * 2f - 1f).coerceIn(-1f, 0.8f)
            val ndcRight = (clip.cropRight * 2f - 1f).coerceIn(ndcLeft + 0.1f, 1f)
            val ndcTop = (1f - clip.cropTop * 2f).coerceIn(-0.8f, 1f)
            val ndcBottom = (1f - clip.cropBottom * 2f).coerceIn(-1f, ndcTop - 0.1f)
            effects.add(Crop(ndcLeft, ndcRight, ndcBottom, ndcTop))
        }

        // 2. Base Rotation / Flip / Auto-Reframe / Stabilization zoom
        val baseScaleX = (if (clip.flipHorizontal) -1f else 1f) * clip.scaleX *
            (1f + clip.stabilizationStrength * 0.12f)
        val baseScaleY = (if (clip.flipVertical) -1f else 1f) * clip.scaleY *
            (1f + clip.stabilizationStrength * 0.12f)

        if (clip.rotationDeg != 0f || baseScaleX != 1f || baseScaleY != 1f) {
            effects.add(
                ScaleAndRotateTransformation.Builder()
                    .setRotationDegrees(clip.rotationDeg)
                    .setScale(baseScaleX, baseScaleY)
                    .build()
            )
        }

        // 3. Keyframes & Transition MatrixTransformation (time-animated!)
        if (clip.keyframes.isNotEmpty() || clip.transitionIn != TransitionType.NONE || clip.offsetX != 0f || clip.offsetY != 0f) {
            val transitionMs = clip.transitionDurationMs.coerceAtLeast(300L)
            val keyframes = clip.keyframes.sortedBy { it.timeMs }
            val transition = clip.transitionIn
            val baseX = clip.offsetX
            val baseY = clip.offsetY

            effects.add(
                MatrixTransformation { presentationTimeUs ->
                    val timeMs = presentationTimeUs / 1000L
                    val m = Matrix()
                    var tx = baseX
                    var ty = baseY
                    var sc = 1f
                    var rot = 0f

                    if (keyframes.isNotEmpty()) {
                        val interp = interpolateKeyframes(keyframes, timeMs)
                        tx += interp.posX
                        ty += interp.posY
                        sc *= interp.scale
                        rot += interp.rotationDeg
                    }

                    if (transition != TransitionType.NONE && timeMs < transitionMs) {
                        val p = (timeMs.toFloat() / transitionMs.toFloat()).coerceIn(0f, 1f)
                        val eased = easeOutCubic(p)
                        when (transition) {
                            TransitionType.ZOOM -> sc *= (1.45f - 0.45f * eased)
                            TransitionType.SLIDE, TransitionType.SWIPE -> tx += (1f - eased) * 1.4f
                            TransitionType.ROTATE -> {
                                rot += (1f - eased) * 45f
                                sc *= (0.7f + 0.3f * eased)
                            }
                            TransitionType.TRANSITION_3D -> {
                                m.postScale(0.35f + 0.65f * eased, 1f)
                            }
                            else -> Unit
                        }
                    }

                    if (sc != 1f) m.postScale(sc, sc)
                    if (rot != 0f) m.postRotate(rot)
                    if (tx != 0f || ty != 0f) m.postTranslate(tx, ty)
                    m
                }
            )
        }

        // 4. Target Output Resolution Scaling
        if (targetWidth != null && targetHeight != null && targetWidth > 0 && targetHeight > 0) {
            effects.add(Presentation.createForWidthAndHeight(targetWidth, targetHeight, Presentation.LAYOUT_SCALE_TO_FIT))
        }

        // 5. Color Grading + Video Effects RgbMatrix (applied identically in preview & export!)
        val baseColorMatrix = buildCombinedRgbMatrix4x4(colorGrading, clip.effect, clip.effectIntensity)
        val hasAnimatedEffect = clip.effect in setOf(
            VideoEffectType.GLITCH,
            VideoEffectType.VHS,
            VideoEffectType.RGB_SPLIT,
            VideoEffectType.LIGHT_LEAK,
            VideoEffectType.NEON
        ) || clip.transitionIn in setOf(TransitionType.FADE, TransitionType.DISSOLVE, TransitionType.FLASH, TransitionType.GLITCH)

        if (hasAnimatedEffect || !isIdentityColorGrading(colorGrading) || clip.effect != VideoEffectType.NONE || clip.opacity < 0.99f) {
            val transType = clip.transitionIn
            val transDur = clip.transitionDurationMs.coerceAtLeast(300L)
            val effectType = clip.effect
            val intensity = clip.effectIntensity
            val opacity = clip.opacity

            effects.add(
                RgbMatrix { presentationTimeUs, _ ->
                    val timeMs = presentationTimeUs / 1000L
                    val mat = baseColorMatrix.copyOf()

                    // Fade / Flash / Dissolve transition brightness multiplier
                    if (timeMs < transDur && transType != TransitionType.NONE) {
                        val p = (timeMs.toFloat() / transDur).coerceIn(0f, 1f)
                        when (transType) {
                            TransitionType.FADE, TransitionType.DISSOLVE -> scaleMatrixRgb(mat, p)
                            TransitionType.FLASH -> {
                                val flashBoost = (1f - p) * 1.4f
                                addMatrixOffset(mat, flashBoost)
                            }
                            TransitionType.GLITCH -> {
                                if ((timeMs / 60L) % 2L == 0L) {
                                    mat[0] *= 1.35f
                                    mat[10] *= 0.75f
                                }
                            }
                            else -> Unit
                        }
                    }

                    // Time-animated GL color effects
                    when (effectType) {
                        VideoEffectType.GLITCH -> {
                            val pulse = sin(timeMs * 0.03f)
                            if (pulse > 0.72f) {
                                mat[0] *= (1f + 0.5f * intensity)
                                mat[5] *= (1f - 0.3f * intensity)
                            }
                        }
                        VideoEffectType.VHS -> {
                            val flicker = 0.95f + 0.05f * sin(timeMs * 0.025f)
                            scaleMatrixRgb(mat, flicker)
                        }
                        VideoEffectType.LIGHT_LEAK -> {
                            val warmPulse = (0.5f + 0.5f * sin(timeMs * 0.004f)) * 0.28f * intensity
                            mat[12] += warmPulse
                            mat[13] += warmPulse * 0.55f
                        }
                        VideoEffectType.NEON -> {
                            val glow = 0.5f + 0.5f * cos(timeMs * 0.008f)
                            mat[5] *= (1f + 0.25f * glow * intensity)
                            mat[10] *= (1f + 0.35f * glow * intensity)
                        }
                        else -> Unit
                    }

                    if (opacity < 0.99f) {
                        scaleMatrixRgb(mat, opacity.coerceIn(0.05f, 1f))
                    }
                    mat
                }
            )
        }

        // 6. Text Overlays (rendered directly onto video via Media3 OverlayEffect)
        val activeTexts = textOverlays.filter { it.text.isNotBlank() }
        if (activeTexts.isNotEmpty()) {
            val overlays = ArrayList<TextureOverlay>()
            activeTexts.take(4).forEach { overlayItem ->
                val spannable = SpannableString(overlayItem.text).apply {
                    val colorInt = parseColorSafe(overlayItem.colorHex, Color.WHITE)
                    setSpan(ForegroundColorSpan(colorInt), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    setSpan(StyleSpan(Typeface.BOLD), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    setSpan(RelativeSizeSpan((overlayItem.fontSizeSp / 24f).coerceIn(0.75f, 2.2f)), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                val ndcX = (overlayItem.posX * 2f - 1f).coerceIn(-0.9f, 0.9f)
                val ndcY = (1f - overlayItem.posY * 2f).coerceIn(-0.9f, 0.9f)
                val settings = StaticOverlaySettings.Builder()
                    .setOverlayFrameAnchor(0f, 0f)
                    .setBackgroundFrameAnchor(ndcX, ndcY)
                    .setAlphaScale(1f)
                    .build()
                overlays.add(TextOverlay.createStaticTextOverlay(spannable, settings))
            }
            if (overlays.isNotEmpty()) {
                effects.add(OverlayEffect(overlays))
            }
        }

        return effects
    }

    private fun buildCombinedRgbMatrix4x4(
        s: ColorGradingSettings,
        effect: VideoEffectType,
        intensity: Float
    ): FloatArray {
        val cm = ColorLabEngine.buildColorMatrix(s).array
        // Android ColorMatrix is 5x4 row-major:
        // [ rR, rG, rB, rA, rT,  gR, gG, gB, gA, gT,  bR, bG, bB, bA, bT,  aR, aG, aB, aA, aT ]
        // OpenGL column-major 4x4 matrix:
        val m = floatArrayOf(
            cm[0], cm[5], cm[10], 0f,
            cm[1], cm[6], cm[11], 0f,
            cm[2], cm[7], cm[12], 0f,
            cm[4] / 255f, cm[9] / 255f, cm[14] / 255f, 1f
        )

        val k = intensity.coerceIn(0f, 1f)
        when (effect) {
            VideoEffectType.CINEMATIC -> {
                m[0] *= (1f + 0.12f * k)
                m[10] *= (1f + 0.08f * k)
                m[12] -= 0.03f * k
                m[14] += 0.04f * k
            }
            VideoEffectType.VINTAGE -> {
                m[0] *= 1.12f
                m[5] *= 1.02f
                m[10] *= 0.78f
                m[12] += 0.08f * k
                m[13] += 0.05f * k
            }
            VideoEffectType.RETRO -> {
                m[0] *= 1.18f
                m[5] *= 0.94f
                m[10] *= 1.10f
            }
            VideoEffectType.GLOW, VideoEffectType.BEAUTY -> {
                addMatrixOffset(m, 0.06f * k)
                scaleMatrixRgb(m, 1f + 0.08f * k)
            }
            VideoEffectType.CARTOON -> {
                scaleMatrixRgb(m, 1.25f)
                addMatrixOffset(m, -0.08f)
            }
            VideoEffectType.SKETCH -> {
                // High-contrast monochrome desaturation
                val lumaR = 0.299f; val lumaG = 0.587f; val lumaB = 0.114f
                m[0] = lumaR * 1.35f; m[1] = lumaR * 1.35f; m[2] = lumaR * 1.35f
                m[4] = lumaG * 1.35f; m[5] = lumaG * 1.35f; m[6] = lumaG * 1.35f
                m[8] = lumaB * 1.35f; m[9] = lumaB * 1.35f; m[10] = lumaB * 1.35f
                addMatrixOffset(m, -0.10f)
            }
            VideoEffectType.RGB_SPLIT -> {
                m[0] *= 1.22f
                m[10] *= 1.22f
            }
            else -> Unit
        }
        return m
    }

    private fun scaleMatrixRgb(m: FloatArray, scale: Float) {
        for (col in 0..2) {
            for (row in 0..2) {
                m[col * 4 + row] *= scale
            }
        }
    }

    private fun addMatrixOffset(m: FloatArray, offset: Float) {
        m[12] += offset
        m[13] += offset
        m[14] += offset
    }

    private fun isIdentityColorGrading(s: ColorGradingSettings): Boolean {
        return s.exposure == 0f && s.contrast == 1f && s.saturation == 1f &&
            s.temperature == 0f && s.tint == 0f && s.blacks == 0f && s.whites == 0f &&
            s.vignette == 0f && s.liftRgb.all { it == 0f } && s.gammaRgb.all { it == 0f } && s.gainRgb.all { it == 0f }
    }

    private fun interpolateKeyframes(keyframes: List<KeyframePoint>, timeMs: Long): KeyframePoint {
        if (timeMs <= keyframes.first().timeMs) return keyframes.first()
        if (timeMs >= keyframes.last().timeMs) return keyframes.last()
        val nextIdx = keyframes.indexOfFirst { it.timeMs >= timeMs }.coerceAtLeast(1)
        val a = keyframes[nextIdx - 1]
        val b = keyframes[nextIdx]
        val span = (b.timeMs - a.timeMs).coerceAtLeast(1L).toFloat()
        val rawT = ((timeMs - a.timeMs) / span).coerceIn(0f, 1f)
        val t = when (b.easing) {
            EasingType.LINEAR -> rawT
            EasingType.EASE_IN -> rawT * rawT
            EasingType.EASE_OUT -> easeOutCubic(rawT)
            EasingType.BEZIER -> rawT * rawT * (3f - 2f * rawT)
        }
        return KeyframePoint(
            id = b.id,
            timeMs = timeMs,
            posX = a.posX + (b.posX - a.posX) * t,
            posY = a.posY + (b.posY - a.posY) * t,
            scale = a.scale + (b.scale - a.scale) * t,
            rotationDeg = a.rotationDeg + (b.rotationDeg - a.rotationDeg) * t,
            opacity = a.opacity + (b.opacity - a.opacity) * t,
            audioVolume = a.audioVolume + (b.audioVolume - a.audioVolume) * t,
            colorExposure = a.colorExposure + (b.colorExposure - a.colorExposure) * t,
            easing = b.easing
        )
    }

    private fun easeOutCubic(t: Float): Float = 1f - (1f - t).pow(3)

    private fun parseColorSafe(hex: String, fallback: Int): Int {
        return try {
            Color.parseColor(hex)
        } catch (_: Exception) {
            fallback
        }
    }
}
