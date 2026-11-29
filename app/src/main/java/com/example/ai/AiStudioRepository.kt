package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.domain.ColorGradingSettings
import com.example.domain.SubtitleItem
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiStudioRepository"

data class AiScriptStoryboard(
    val title: String,
    val hook: String,
    val scenes: List<AiStoryboardScene>,
    val socialCaption: String,
    val hashtags: List<String>
)

data class AiStoryboardScene(
    val sceneNumber: Int,
    val durationSeconds: Int,
    val visualPrompt: String,
    val voiceoverText: String,
    val suggestedTransition: String
)

class AiStudioRepository {

    private val defaultModel by lazy {
        Firebase.ai.generativeModel(modelName = "gemini-3.8-flash")
    }

    private val scriptModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Project title"),
                "hook" to Schema.string("Opening 3-second hook"),
                "socialCaption" to Schema.string("Engaging caption for Reels/Shorts"),
                "hashtags" to Schema.array(Schema.string(), "Hashtags"),
                "scenes" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "sceneNumber" to Schema.integer(),
                            "durationSeconds" to Schema.integer(),
                            "visualPrompt" to Schema.string(),
                            "voiceoverText" to Schema.string(),
                            "suggestedTransition" to Schema.string()
                        )
                    )
                )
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

    private val subtitleModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "subtitles" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "startMs" to Schema.integer(),
                            "endMs" to Schema.integer(),
                            "text" to Schema.string(),
                            "translatedText" to Schema.string()
                        )
                    )
                )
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

    private val colorAdvisorModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "presetName" to Schema.string(),
                "exposure" to Schema.double(),
                "contrast" to Schema.double(),
                "saturation" to Schema.double(),
                "temperature" to Schema.double(),
                "tint" to Schema.double(),
                "vignette" to Schema.double(),
                "rationale" to Schema.string()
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

    private val imageModel16x9 by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(AspectRatio.LANDSCAPE_16x9)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        )
    }

    private val imageModel1x1 by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    fun streamAssistant(prompt: String): Flow<String> = flow {
        val sb = StringBuilder()
        withTimeout(60_000L) {
            defaultModel.generateContentStream(
                "أنت مساعد مونتاج سينمائي خبير داخل تطبيق Midad Studio. أجب بوضوح واحترافية وباللغة التي يسأل بها المستخدم:\n$prompt"
            ).collect { chunk ->
                val text = chunk.text.orEmpty()
                if (text.isNotEmpty()) {
                    sb.append(text)
                    emit(sb.toString())
                }
            }
        }
        if (sb.isBlank()) {
            throw IllegalStateException("لم يُرجع النموذج استجابة نصية.")
        }
    }

    suspend fun generateScriptAndStoryboard(topic: String, platform: String, language: String): Result<AiScriptStoryboard> {
        return try {
            val response = withTimeout(60_000L) {
                scriptModel.generateContent(
                    "Create a complete video script and storyboard for '$topic' targeting $platform in $language. Include 4-6 concise scenes with visual direction, voiceover, and transition."
                )
            }
            val raw = response.text ?: throw IllegalStateException("استجابة فارغة من Gemini.")
            val obj = JSONObject(raw)
            val scenesArr = obj.getJSONArray("scenes")
            val scenes = (0 until scenesArr.length()).map { i ->
                val s = scenesArr.getJSONObject(i)
                AiStoryboardScene(
                    sceneNumber = s.optInt("sceneNumber", i + 1),
                    durationSeconds = s.optInt("durationSeconds", 3),
                    visualPrompt = s.optString("visualPrompt"),
                    voiceoverText = s.optString("voiceoverText"),
                    suggestedTransition = s.optString("suggestedTransition", "Fade")
                )
            }
            val tagsArr = obj.optJSONArray("hashtags")
            val tags = if (tagsArr != null) (0 until tagsArr.length()).map { tagsArr.getString(it) } else emptyList()

            Result.success(
                AiScriptStoryboard(
                    title = obj.optString("title", topic),
                    hook = obj.optString("hook"),
                    scenes = scenes,
                    socialCaption = obj.optString("socialCaption"),
                    hashtags = tags
                )
            )
        } catch (e: TimeoutCancellationException) {
            Result.failure(IllegalStateException("انتهت مهلة الطلب (60 ثانية)."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Script generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateAndTranslateSubtitles(
        transcriptOrTopic: String,
        targetLanguage: String,
        totalDurationMs: Long
    ): Result<List<SubtitleItem>> {
        return try {
            val response = withTimeout(60_000L) {
                subtitleModel.generateContent(
                    "Segment and time-align the following transcript over $totalDurationMs ms (never exceed $totalDurationMs ms) and translate each line into $targetLanguage:\n$transcriptOrTopic"
                )
            }
            val raw = response.text ?: throw IllegalStateException("استجابة فارغة للترجمة.")
            val arr = JSONObject(raw).getJSONArray("subtitles")
            val list = (0 until arr.length()).map { i ->
                val item = arr.getJSONObject(i)
                SubtitleItem(
                    index = i + 1,
                    startMs = item.optLong("startMs", i * 2500L),
                    endMs = item.optLong("endMs", (i + 1) * 2500L),
                    text = item.optString("text"),
                    translatedText = item.optString("translatedText")
                )
            }
            Result.success(list)
        } catch (e: TimeoutCancellationException) {
            Result.failure(IllegalStateException("انتهت مهلة توليد الترجمة."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Subtitle generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun analyzeFrameColorWithAi(frameBitmap: Bitmap, moodGoal: String): Result<Pair<ColorGradingSettings, String>> {
        return try {
            val scaled = Bitmap.createScaledBitmap(frameBitmap, 512, (512 * frameBitmap.height / frameBitmap.width.coerceAtLeast(1)).coerceAtLeast(256), true)
            val response = withTimeout(60_000L) {
                colorAdvisorModel.generateContent(
                    content {
                        image(scaled)
                        text("Analyze this video frame's lighting, white balance, and dynamic range. Recommend cinematic color grading parameters (exposure -1..1, contrast 0.7..1.5, saturation 0..1.6, temperature -0.5..0.5, tint -0.4..0.4, vignette 0..0.6) for mood: $moodGoal. Give rationale in Arabic.")
                    }
                )
            }
            val raw = response.text ?: throw IllegalStateException("استجابة فارغة لتحليل الألوان.")
            val obj = JSONObject(raw)
            val settings = ColorGradingSettings(
                presetName = obj.optString("presetName", "AI Grade"),
                exposure = obj.optDouble("exposure", 0.0).toFloat().coerceIn(-1.5f, 1.5f),
                contrast = obj.optDouble("contrast", 1.1).toFloat().coerceIn(0.6f, 1.7f),
                saturation = obj.optDouble("saturation", 1.05).toFloat().coerceIn(0f, 1.8f),
                temperature = obj.optDouble("temperature", 0.0).toFloat().coerceIn(-0.8f, 0.8f),
                tint = obj.optDouble("tint", 0.0).toFloat().coerceIn(-0.6f, 0.6f),
                vignette = obj.optDouble("vignette", 0.15).toFloat().coerceIn(0f, 0.8f)
            )
            val rationale = obj.optString("rationale", "تم تحليل الإضاءة واقتراح معالجة متوازنة.")
            Result.success(settings to rationale)
        } catch (e: TimeoutCancellationException) {
            Result.failure(IllegalStateException("انتهت مهلة تحليل الألوان بالذكاء الاصطناعي."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI color grading failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateImageOrThumbnail(prompt: String, landscape16x9: Boolean): Result<Bitmap> {
        return try {
            val model = if (landscape16x9) imageModel16x9 else imageModel1x1
            val response = withTimeout(60_000L) {
                model.generateContent(prompt)
            }
            val bmp = response.candidates.firstOrNull()?.content?.parts?.filterIsInstance<ImagePart>()?.firstOrNull()?.image
                ?: return Result.failure(IllegalStateException("لم يُعد النموذج صورة. يرجى تعديل الوصف والمحاولة مجدداً."))
            Result.success(bmp)
        } catch (e: TimeoutCancellationException) {
            Result.failure(IllegalStateException("انتهت مهلة توليد الصورة (60 ثانية)."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI image generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun editImageWithAi(source: Bitmap, instruction: String): Result<Bitmap> {
        return try {
            val scaled = Bitmap.createScaledBitmap(source, 768, (768 * source.height / source.width.coerceAtLeast(1)).coerceAtLeast(384), true)
            val response = withTimeout(60_000L) {
                imageModel1x1.generateContent(
                    content {
                        image(scaled)
                        text(instruction)
                    }
                )
            }
            val bmp = response.candidates.firstOrNull()?.content?.parts?.filterIsInstance<ImagePart>()?.firstOrNull()?.image
                ?: return Result.failure(IllegalStateException("لم يتم إرجاع صورة معدلة."))
            Result.success(bmp)
        } catch (e: TimeoutCancellationException) {
            Result.failure(IllegalStateException("انتهت مهلة تعديل الصورة."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI image editing failed", e)
            Result.failure(e)
        }
    }
}
