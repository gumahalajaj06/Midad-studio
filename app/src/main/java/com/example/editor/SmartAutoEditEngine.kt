package com.example.editor

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.example.audio.AudioAnalysisEngine
import com.example.core.MidadMediaUtils
import com.example.domain.AspectRatioOption
import com.example.domain.AudioClipItem
import com.example.domain.ColorGradingSettings
import com.example.domain.MidadProject
import com.example.domain.ProjectType
import com.example.domain.TransitionType
import com.example.domain.VideoClipItem
import com.example.domain.VideoEffectType
import com.example.filters.ColorLabEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.abs

enum class AutoEditMode(
    val labelAr: String,
    val labelEn: String,
    val targetCutDurationMs: Long,
    val defaultTransition: TransitionType,
    val defaultEffect: VideoEffectType,
    val colorPresetName: String
) {
    CINEMATIC("مونتاج سينمائي", "Cinematic", 3400L, TransitionType.DISSOLVE, VideoEffectType.CINEMATIC, "Warm Cinematic"),
    FAST("مونتاج سريع", "Fast Cut", 1400L, TransitionType.ZOOM, VideoEffectType.NONE, "Teal and Orange"),
    TRAVEL("مونتاج سفر", "Travel", 2400L, TransitionType.SLIDE, VideoEffectType.LIGHT_LEAK, "Warm Cinematic"),
    VLOG("مونتاج يوميات", "Vlog", 2600L, TransitionType.FADE, VideoEffectType.NONE, "Natural"),
    COMMERCIAL("مونتاج إعلاني", "Commercial", 1700L, TransitionType.FLASH, VideoEffectType.GLOW, "Teal and Orange"),
    STORIES("مونتاج قصص", "Stories", 2200L, TransitionType.SWIPE, VideoEffectType.FILM_GRAIN, "Film Look"),
    ISLAMIC("مونتاج إسلامي", "Islamic", 3800L, TransitionType.DISSOLVE, VideoEffectType.GLOW, "Moody")
}

data class AnalyzedClipDecision(
    val uriString: String,
    val displayName: String,
    val totalDurationMs: Long,
    val recommendedStartMs: Long,
    val recommendedEndMs: Long,
    val qualityScore: Float, // 0..1
    val isShaky: Boolean,
    val isDuplicateSuspected: Boolean,
    val keepInTimeline: Boolean,
    val transition: TransitionType,
    val reasonAr: String
)

data class SmartAutoEditPlan(
    val mode: AutoEditMode,
    val decisions: List<AnalyzedClipDecision>,
    val beatTimestampsMs: List<Long>,
    val estimatedBpm: Int,
    val musicUriString: String?,
    val recommendedColorPreset: ColorGradingSettings
)

object SmartAutoEditEngine {

    suspend fun analyzeClipsAndBuildPlan(
        context: Context,
        videoUris: List<Uri>,
        musicUri: Uri?,
        mode: AutoEditMode
    ): SmartAutoEditPlan = withContext(Dispatchers.IO) {
        val audioResult = if (musicUri != null) {
            AudioAnalysisEngine.analyzeAudioUri(context, musicUri)
        } else null
        val beats = audioResult?.beatTimestampsMs.orEmpty()
        val bpm = audioResult?.estimatedBpm ?: 120

        val decisions = ArrayList<AnalyzedClipDecision>()
        val previousSignatures = ArrayList<FloatArray>()

        videoUris.forEachIndexed { index, uri ->
            val info = MidadMediaUtils.probeMediaUri(context, uri)
            val durationMs = info.durationMs.coerceAtLeast(1500L)
            val retriever = MediaMetadataRetriever()
            var bestWindowStart = 0L
            var bestScore = 0.72f
            var shaky = false
            var duplicate = false

            if (info.hasVideo) {
                try {
                    retriever.setDataSource(context, uri)
                    val sampleCount = 4
                    val step = (durationMs / (sampleCount + 1)).coerceAtLeast(300L)
                    var prevFrame: Bitmap? = null
                    var maxMotionDelta = 0f
                    var bestContrast = 0f
                    val sig = FloatArray(3)

                    for (s in 1..sampleCount) {
                        val tMs = (s * step).coerceAtMost(durationMs - 200L)
                        val frame = retriever.getFrameAtTime(tMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        if (frame != null) {
                            val small = Bitmap.createScaledBitmap(frame, 24, 24, true)
                            val (contrastScore, meanRgb) = computeContrastAndRgb(small)
                            if (contrastScore > bestContrast) {
                                bestContrast = contrastScore
                                bestWindowStart = (tMs - mode.targetCutDurationMs / 3).coerceIn(0L, (durationMs - 1000L).coerceAtLeast(0L))
                            }
                            if (s == 1) {
                                sig[0] = meanRgb[0]; sig[1] = meanRgb[1]; sig[2] = meanRgb[2]
                            }
                            if (prevFrame != null) {
                                val delta = computeFrameDelta(prevFrame, small)
                                if (delta > maxMotionDelta) maxMotionDelta = delta
                            }
                            prevFrame = small
                        }
                    }

                    // High frame-to-frame jump indicates camera shake
                    shaky = maxMotionDelta > 0.34f
                    duplicate = previousSignatures.any { prev ->
                        abs(prev[0] - sig[0]) < 0.04f && abs(prev[1] - sig[1]) < 0.04f && abs(prev[2] - sig[2]) < 0.04f
                    }
                    previousSignatures.add(sig)
                    bestScore = ((bestContrast * 2.5f).coerceIn(0.35f, 0.98f) - if (shaky) 0.25f else 0f).coerceIn(0.15f, 0.99f)
                } catch (_: Exception) {
                } finally {
                    try { retriever.release() } catch (_: Exception) {}
                }
            }

            // Align cut duration with nearest beat interval if music exists
            val beatAlignedLen = if (beats.size > index + 1) {
                (beats[index + 1] - beats[index]).coerceIn(1100L, 4500L)
            } else {
                mode.targetCutDurationMs
            }

            val endMs = (bestWindowStart + beatAlignedLen).coerceAtMost(durationMs)
            val reason = when {
                duplicate -> "تم رصد تشابه بصري مع لقطة سابقة"
                shaky -> "اهتزاز مرتفع نسبياً — يُنصح بتفعيل التثبيت"
                beats.isNotEmpty() -> "مقطع متزن ومتزامن مع نبض الإيقاع ($bpm BPM)"
                else -> "أفضل نافذة إضاءة وتباين في المشهد"
            }

            decisions.add(
                AnalyzedClipDecision(
                    uriString = uri.toString(),
                    displayName = info.displayName,
                    totalDurationMs = durationMs,
                    recommendedStartMs = bestWindowStart,
                    recommendedEndMs = endMs.coerceAtLeast(bestWindowStart + 800L),
                    qualityScore = bestScore,
                    isShaky = shaky,
                    isDuplicateSuspected = duplicate,
                    keepInTimeline = !duplicate,
                    transition = if (index == 0) TransitionType.FADE else mode.defaultTransition,
                    reasonAr = reason
                )
            )
        }

        // Order strongest non-duplicate clips first
        val sortedDecisions = decisions.sortedByDescending { (if (it.keepInTimeline) 1f else 0f) + it.qualityScore }
        val colorPreset = ColorLabEngine.cinematicPresets.firstOrNull { it.presetName == mode.colorPresetName }
            ?: ColorGradingSettings()

        SmartAutoEditPlan(
            mode = mode,
            decisions = sortedDecisions,
            beatTimestampsMs = beats,
            estimatedBpm = bpm,
            musicUriString = musicUri?.toString(),
            recommendedColorPreset = colorPreset
        )
    }

    fun buildEditableProjectFromPlan(
        plan: SmartAutoEditPlan,
        title: String = "مشروع ${plan.mode.labelAr}"
    ): MidadProject {
        var cursorMs = 0L
        val clips = plan.decisions.filter { it.keepInTimeline }.map { d ->
            val clip = VideoClipItem(
                id = UUID.randomUUID().toString().take(8),
                uriString = d.uriString,
                displayName = d.displayName,
                trackIndex = 0,
                sourceDurationMs = d.totalDurationMs,
                trimStartMs = d.recommendedStartMs,
                trimEndMs = d.recommendedEndMs,
                timelineStartMs = cursorMs,
                stabilizationStrength = if (d.isShaky) 0.65f else 0f,
                transitionIn = d.transition,
                effect = plan.mode.defaultEffect,
                effectIntensity = 0.55f
            )
            cursorMs += clip.effectiveDurationMs
            clip
        }

        val audioList = if (plan.musicUriString != null) {
            listOf(
                AudioClipItem(
                    id = UUID.randomUUID().toString().take(8),
                    uriString = plan.musicUriString,
                    title = "الموسيقى الإيقاعية",
                    trimStartMs = 0L,
                    trimEndMs = cursorMs.coerceAtLeast(3000L),
                    timelineStartMs = 0L,
                    fadeInMs = 500L,
                    fadeOutMs = 1000L,
                    beatTimestampsMs = plan.beatTimestampsMs
                )
            )
        } else emptyList()

        return MidadProject(
            id = UUID.randomUUID().toString().take(12),
            title = title,
            type = ProjectType.AUTO_EDIT,
            aspectRatio = AspectRatioOption.PORTRAIT_9_16,
            videoClips = clips,
            audioClips = audioList,
            colorGrading = plan.recommendedColorPreset,
            beatMarkersMs = plan.beatTimestampsMs
        )
    }

    private fun computeContrastAndRgb(bmp: Bitmap): Pair<Float, FloatArray> {
        val px = IntArray(bmp.width * bmp.height)
        bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        var r = 0f; var g = 0f; var b = 0f; var minL = 1f; var maxL = 0f
        for (p in px) {
            val rf = ((p ushr 16) and 0xFF) / 255f
            val gf = ((p ushr 8) and 0xFF) / 255f
            val bf = (p and 0xFF) / 255f
            val l = 0.2126f * rf + 0.7152f * gf + 0.0722f * bf
            r += rf; g += gf; b += bf
            if (l < minL) minL = l
            if (l > maxL) maxL = l
        }
        val n = px.size.toFloat()
        return (maxL - minL) to floatArrayOf(r / n, g / n, b / n)
    }

    private fun computeFrameDelta(a: Bitmap, b: Bitmap): Float {
        val w = minOf(a.width, b.width)
        val h = minOf(a.height, b.height)
        val p1 = IntArray(w * h)
        val p2 = IntArray(w * h)
        a.getPixels(p1, 0, w, 0, 0, w, h)
        b.getPixels(p2, 0, w, 0, 0, w, h)
        var sum = 0f
        for (i in p1.indices) {
            val l1 = (((p1[i] ushr 16) and 0xFF) + ((p1[i] ushr 8) and 0xFF) + (p1[i] and 0xFF)) / (3f * 255f)
            val l2 = (((p2[i] ushr 16) and 0xFF) + ((p2[i] ushr 8) and 0xFF) + (p2[i] and 0xFF)) / (3f * 255f)
            sum += abs(l1 - l2)
        }
        return sum / p1.size
    }
}
