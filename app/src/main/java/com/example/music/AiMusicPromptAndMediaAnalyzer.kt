package com.example.music

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import com.example.core.MidadMediaUtils
import com.example.imageeditor.PhotoEditorEngine
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiMusicPromptAnalyzer"

class AiMusicPromptAndMediaAnalyzer {

    private val promptRefinerModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "englishPrompt" to Schema.string("Rich descriptive English music prompt ready for a music generation model"),
                "suggestedTitleAr" to Schema.string("Short poetic Arabic title for the track")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    private val mediaMusicAdvisorModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "sceneMood" to Schema.string("Detected visual mood in Arabic"),
                "visualToneSummary" to Schema.string("Lighting, colors, and atmosphere summary in Arabic"),
                "motionPace" to Schema.string("Slow, Medium, or Fast motion pace"),
                "contentType" to Schema.string("Type of scene e.g. Nature, Sports, Islamic, Vlog, Ad, Portrait"),
                "suggestedStyleId" to Schema.string("One valid style id from the provided catalog"),
                "suggestedMoodName" to Schema.string("One of: CALM, SAD, ROMANTIC, ENERGETIC, EPIC, MYSTERIOUS, UPLIFTING"),
                "suggestedBpm" to Schema.integer("Recommended BPM between 60 and 165"),
                "suggestedEnergy" to Schema.double("Energy 0.1 to 1.0"),
                "generatedPrompt" to Schema.string("Detailed English music generation prompt tailored to these visuals"),
                "rationaleAr" to Schema.string("Clear Arabic explanation of why this music matches the visuals")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    /**
     * Translates natural Arabic/English descriptions + structured controls into a clean,
     * production music prompt. Falls back cleanly to deterministic composition if Gemini is offline.
     */
    suspend fun refinePrompt(request: MusicGenerationRequest): Pair<String, String> {
        val fallbackPrompt = MusicPromptComposer.buildStructuredPrompt(request)
        val fallbackTitle = request.userPrompt.trim().take(28).ifBlank { request.style.labelAr }

        return try {
            val response = withTimeout(25_000L) {
                promptRefinerModel.generateContent(
                    """
                    You are an expert music producer and prompt engineer for text-to-music AI models.
                    Translate and enrich the user's musical idea into a vivid, coherent English music generation prompt (<= 90 words),
                    incorporating their chosen style, instruments, tempo, mood, usage context, and avoiding excluded elements.
                    Also produce a concise Arabic title.

                    User description: ${request.userPrompt}
                    Style: ${request.style.labelEn} (${request.style.promptDescriptor})
                    Mood: ${request.mood.labelEn}
                    BPM: ${request.bpm} (${request.tempoTier.labelEn})
                    Instruments: ${request.instruments.joinToString { it.labelEn }}
                    Usage: ${request.usageContext.labelEn}
                    Instrumental only: ${request.instrumentalOnly}
                    Exclusions: ${request.negativePrompt}
                    Jingle category: ${request.jingleCategory?.labelEn ?: "None"} | Brand: ${request.brandName}
                    """.trimIndent()
                )
            }
            val raw = response.text ?: return fallbackPrompt to fallbackTitle
            val obj = JSONObject(raw)
            val refined = obj.optString("englishPrompt").takeIf { it.isNotBlank() }
                ?.let { MusicPromptComposer.buildStructuredPrompt(request, aiRefinedPrompt = it) }
                ?: fallbackPrompt
            val title = obj.optString("suggestedTitleAr").takeIf { it.isNotBlank() } ?: fallbackTitle
            refined to title
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Falling back to deterministic prompt composition", e)
            fallbackPrompt to fallbackTitle
        }
    }

    /**
     * Real multimodal visual inspection of selected video/photo URIs.
     * Extracts scaled frames cleanly and queries Gemini 3.8 Flash Vision.
     */
    suspend fun analyzeMediaForMusic(
        context: Context,
        uris: List<Uri>,
        userNotes: String,
        targetDurationOverrideSec: Int? = null
    ): Result<MediaMusicAnalysisResult> = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("اختر فيديو أو صورة واحدة على الأقل للتحليل."))
        }
        val frames = mutableListOf<Bitmap>()
        var totalDurationMs = 0L

        try {
            for (uri in uris.take(4)) {
                val info = MidadMediaUtils.probeMediaUri(context, uri)
                totalDurationMs += info.durationMs
                if (info.mimeType.startsWith("image/")) {
                    val bmp = PhotoEditorEngine.loadBitmapFromUri(context, uri, 512)
                    if (bmp != null) frames.add(bmp)
                } else if (info.mimeType.startsWith("video/")) {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, uri)
                        val dur = info.durationMs.coerceAtLeast(1000L)
                        listOf(dur / 5L, (dur * 3L) / 5L).forEach { timeMs ->
                            if (frames.size < 4) {
                                retriever.getFrameAtTime(timeMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let { raw ->
                                    val scaled = Bitmap.createScaledBitmap(
                                        raw,
                                        384,
                                        (384 * raw.height / raw.width.coerceAtLeast(1)).coerceIn(192, 640),
                                        true
                                    )
                                    frames.add(scaled)
                                    if (scaled !== raw) raw.recycle()
                                }
                            }
                        }
                    } catch (_: Exception) {
                    } finally {
                        try { retriever.release() } catch (_: Exception) {}
                    }
                }
            }

            if (frames.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("تعذر استخراج إطارات صالحة من الوسائط المختارة."))
            }

            val suggestedDurSec = targetDurationOverrideSec
                ?: (totalDurationMs / 1000L).toInt().coerceIn(10, 120)
            val catalogIds = MusicCatalog.allStyles.joinToString(", ") { "${it.id} (${it.labelEn})" }

            val response = withTimeout(45_000L) {
                mediaMusicAdvisorModel.generateContent(
                    content {
                        frames.forEach { bmp -> image(bmp) }
                        text(
                            """
                            Analyze these visual frames from the user's video/photo project and recommend a matching original soundtrack.
                            Total visual duration: ${totalDurationMs / 1000}s.
                            User additional notes: ${userNotes.ifBlank { "None" }}.
                            Available style IDs: $catalogIds.
                            Return exact JSON matching the schema with Arabic scene/tone/rationale and an English music prompt.
                            """.trimIndent()
                        )
                    }
                )
            }

            val raw = response.text ?: throw IllegalStateException("استجابة فارغة من نموذج التحليل البصري.")
            val obj = JSONObject(raw)
            val moodStr = obj.optString("suggestedMoodName", "CALM")
            val mood = enumValues<MusicMood>().firstOrNull { it.name.equals(moodStr, ignoreCase = true) } ?: MusicMood.CALM
            val styleId = obj.optString("suggestedStyleId", "gl_cinematic").let { candidate ->
                if (MusicCatalog.allStyles.any { it.id == candidate }) candidate else "gl_cinematic"
            }

            Result.success(
                MediaMusicAnalysisResult(
                    sceneMood = obj.optString("sceneMood", "مشهد سينمائي متوازن"),
                    visualToneSummary = obj.optString("visualToneSummary", "إضاءة متناسقة"),
                    motionPace = obj.optString("motionPace", "متوسط"),
                    contentType = obj.optString("contentType", "فيديو إبداعي"),
                    suggestedStyleId = styleId,
                    suggestedMood = mood,
                    suggestedBpm = obj.optInt("suggestedBpm", 96).coerceIn(60, 170),
                    suggestedEnergy = obj.optDouble("suggestedEnergy", 0.6).toFloat().coerceIn(0.1f, 1f),
                    suggestedDurationSec = suggestedDurSec,
                    generatedPrompt = obj.optString("generatedPrompt", "Cinematic atmospheric soundtrack"),
                    rationaleAr = obj.optString("rationaleAr", "تم اختيار الإيقاع والآلات بناءً على تحليل الإضاءة والحركة في المشهد.")
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Visual music analysis failed", e)
            Result.failure(e)
        } finally {
            frames.forEach { if (!it.isRecycled) it.recycle() }
        }
    }
}
