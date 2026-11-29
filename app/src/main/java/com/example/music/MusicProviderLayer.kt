package com.example.music

import android.content.Context
import com.example.core.MidadMediaUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit

class MusicProviderUnconfiguredException(message: String) : IllegalStateException(message)

class MusicProviderHttpException(
    val statusCode: Int,
    message: String
) : IllegalStateException(message)

data class GeneratedAudioFileResult(
    val file: File,
    val format: MusicAudioFormat,
    val providerId: String,
    val actualDurationMs: Long,
    val licenseSummaryAr: String,
    val commercialAllowed: Boolean
)

data class MusicEditRequest(
    val sourceFile: File,
    val operation: MusicEditOperation,
    val instructionPrompt: String,
    val targetDurationSec: Int,
    val format: MusicAudioFormat,
    val strength: Float = 0.55f,
    val maskStartSec: Int = 0,
    val maskEndSec: Int = 5
)

interface MusicGenerationProvider {
    val providerType: MusicProviderType
    val capabilities: MusicProviderCapabilities

    suspend fun fetchLiveCapabilities(backendBaseUrl: String): MusicProviderCapabilities

    suspend fun generateMusic(
        backendBaseUrl: String,
        request: MusicGenerationRequest,
        finalPrompt: String,
        variationIndex: Int = 0,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<GeneratedAudioFileResult>

    suspend fun editMusic(
        backendBaseUrl: String,
        editRequest: MusicEditRequest,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<GeneratedAudioFileResult>

    fun cancelActiveRequest()
}

object MusicBackendPayloadMapper {

    fun validateBackendUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isBlank()) {
            throw MusicProviderUnconfiguredException(
                "لم يتم ضبط رابط خادم توليد الموسيقى الآمن (Backend URL). أدخل رابط الخادم في إعدادات المزود لتفعيل التوليد الحقيقي."
            )
        }
        if (!trimmed.startsWith("https://") && !trimmed.startsWith("http://")) {
            throw MusicProviderUnconfiguredException("رابط الخادم غير صالح؛ يجب أن يبدأ بـ https://")
        }
        return trimmed
    }

    fun buildGeneratePayloadJson(
        providerType: MusicProviderType,
        request: MusicGenerationRequest,
        finalPrompt: String,
        variationIndex: Int
    ): JSONObject {
        val caps = MusicCatalog.capabilitiesFor(providerType)
        val clampedDurationSec = request.durationSec.coerceIn(caps.minDurationSec, caps.maxDurationSec)
        val lengthMs = clampedDurationSec * 1000L
        val effectiveSeed = request.seed?.let { it + variationIndex }

        return JSONObject().apply {
            put("provider", providerType.id)
            put("prompt", finalPrompt)
            put("negativePrompt", if (caps.supportsNegativePrompt) request.negativePrompt.trim() else "")
            put("durationSec", clampedDurationSec)
            put("musicLengthMs", lengthMs)
            put("bpm", request.bpm)
            put("styleId", request.style.id)
            put("mood", request.mood.name)
            put("usageContext", request.usageContext.name)
            put("instrumentalOnly", request.instrumentalOnly || !caps.supportsVocals)
            put("loopable", request.loopable)
            put("outputFormat", request.format.id)
            put("elevenLabsOutputFormat", request.format.elevenLabsOutput)
            put("modelId", if (providerType == MusicProviderType.ELEVENLABS_MUSIC) "music_v2_5" else "stable-audio-2.5")
            if (effectiveSeed != null) put("seed", effectiveSeed)
        }
    }
}

class BackendMusicProviderClient(
    private val context: Context,
    override val providerType: MusicProviderType,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()
) : MusicGenerationProvider {

    override val capabilities: MusicProviderCapabilities
        get() = MusicCatalog.capabilitiesFor(providerType)

    @Volatile
    private var activeCall: Call? = null

    override fun cancelActiveRequest() {
        activeCall?.cancel()
        activeCall = null
    }

    override suspend fun fetchLiveCapabilities(backendBaseUrl: String): MusicProviderCapabilities = withContext(Dispatchers.IO) {
        val base = runCatching { MusicBackendPayloadMapper.validateBackendUrl(backendBaseUrl) }.getOrNull()
            ?: return@withContext capabilities
        try {
            val reqBuilder = Request.Builder()
                .url("$base/api/music/capabilities?provider=${providerType.id}")
                .get()
            attachAuthHeaderIfSignedIn(reqBuilder)
            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext capabilities
                val bodyStr = resp.body?.string().orEmpty()
                val obj = JSONObject(bodyStr)
                capabilities.copy(
                    maxDurationSec = obj.optInt("maxDurationSec", capabilities.maxDurationSec),
                    supportsVocals = obj.optBoolean("supportsVocals", capabilities.supportsVocals),
                    supportsStemSeparation = obj.optBoolean("supportsStemSeparation", capabilities.supportsStemSeparation),
                    supportsAudioToAudio = obj.optBoolean("supportsAudioToAudio", capabilities.supportsAudioToAudio),
                    supportsInpaintSegment = obj.optBoolean("supportsInpaintSegment", capabilities.supportsInpaintSegment),
                    supportsExtend = obj.optBoolean("supportsExtend", capabilities.supportsExtend)
                )
            }
        } catch (_: Exception) {
            capabilities
        }
    }

    override suspend fun generateMusic(
        backendBaseUrl: String,
        request: MusicGenerationRequest,
        finalPrompt: String,
        variationIndex: Int,
        onProgress: (Float, String) -> Unit
    ): Result<GeneratedAudioFileResult> = withContext(Dispatchers.IO) {
        try {
            val base = MusicBackendPayloadMapper.validateBackendUrl(backendBaseUrl)
            onProgress(0.25f, "إرسال طلب التوليد إلى خادم ${providerType.displayNameEn}...")

            val payload = MusicBackendPayloadMapper.buildGeneratePayloadJson(
                providerType = providerType,
                request = request,
                finalPrompt = finalPrompt,
                variationIndex = variationIndex
            )
            val reqBuilder = Request.Builder()
                .url("$base/api/music/generate")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            attachAuthHeaderIfSignedIn(reqBuilder)

            val call = httpClient.newCall(reqBuilder.build())
            activeCall = call
            val response = call.execute()

            response.use { resp ->
                if (!resp.isSuccessful) {
                    val errText = resp.body?.string()?.take(300).orEmpty()
                    throw mapHttpFailure(resp.code, errText)
                }

                onProgress(0.70f, "تنزيل المقطع الموسيقي وتجهيزه للخط الزمني...")
                val format = detectFormatFromResponse(resp.header("Content-Type"), request.format)
                val outFile = File(
                    MidadMediaUtils.getMusicStudioDir(context),
                    "midad_music_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.${format.ext}"
                )
                streamBodyToFile(resp, outFile)

                val probed = MidadMediaUtils.probeMediaUri(context, android.net.Uri.fromFile(outFile))
                val durationMs = if (probed.durationMs > 1000L) probed.durationMs else request.durationSec * 1000L
                val licenseOverride = resp.header("X-License-Summary")?.takeIf { it.isNotBlank() } ?: capabilities.licenseSummaryAr

                onProgress(1f, "اكتمل التوليد بنجاح")
                Result.success(
                    GeneratedAudioFileResult(
                        file = outFile,
                        format = format,
                        providerId = providerType.id,
                        actualDurationMs = durationMs,
                        licenseSummaryAr = licenseOverride,
                        commercialAllowed = capabilities.commercialAllowedDefault
                    )
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: MusicProviderUnconfiguredException) {
            Result.failure(e)
        } catch (e: MusicProviderHttpException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("فشل الاتصال بخادم الموسيقى: ${e.localizedMessage ?: "خطأ غير معروف"}"))
        } finally {
            activeCall = null
        }
    }

    override suspend fun editMusic(
        backendBaseUrl: String,
        editRequest: MusicEditRequest,
        onProgress: (Float, String) -> Unit
    ): Result<GeneratedAudioFileResult> = withContext(Dispatchers.IO) {
        try {
            if (!editRequest.operation.isSupportedBy(capabilities)) {
                return@withContext Result.failure(
                    UnsupportedOperationException("العملية '${editRequest.operation.labelAr}' غير مدعومة لدى المزود الحالي (${providerType.displayNameEn}).")
                )
            }
            if (!editRequest.sourceFile.exists() || editRequest.sourceFile.length() == 0L) {
                return@withContext Result.failure(IllegalArgumentException("ملف الصوت الأصلي غير موجود على الجهاز."))
            }

            val base = MusicBackendPayloadMapper.validateBackendUrl(backendBaseUrl)
            onProgress(0.25f, "رفع المقطع وتطبيق '${editRequest.operation.labelAr}'...")

            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("provider", providerType.id)
                .addFormDataPart("operation", editRequest.operation.id)
                .addFormDataPart("prompt", editRequest.instructionPrompt)
                .addFormDataPart("durationSec", editRequest.targetDurationSec.toString())
                .addFormDataPart("outputFormat", editRequest.format.id)
                .addFormDataPart("strength", editRequest.strength.toString())
                .addFormDataPart("maskStartSec", editRequest.maskStartSec.toString())
                .addFormDataPart("maskEndSec", editRequest.maskEndSec.toString())
                .addFormDataPart(
                    "audio",
                    editRequest.sourceFile.name,
                    editRequest.sourceFile.asRequestBody("application/octet-stream".toMediaType())
                )
                .build()

            val reqBuilder = Request.Builder()
                .url("$base/api/music/edit")
                .post(multipart)
            attachAuthHeaderIfSignedIn(reqBuilder)

            val call = httpClient.newCall(reqBuilder.build())
            activeCall = call
            val response = call.execute()
            response.use { resp ->
                if (!resp.isSuccessful) {
                    val errText = resp.body?.string()?.take(300).orEmpty()
                    throw mapHttpFailure(resp.code, errText)
                }
                onProgress(0.75f, "حفظ النسخة المعدلة...")
                val format = detectFormatFromResponse(resp.header("Content-Type"), editRequest.format)
                val outFile = File(
                    MidadMediaUtils.getMusicStudioDir(context),
                    "midad_music_edit_${System.currentTimeMillis()}.${format.ext}"
                )
                streamBodyToFile(resp, outFile)

                val probed = MidadMediaUtils.probeMediaUri(context, android.net.Uri.fromFile(outFile))
                val durationMs = if (probed.durationMs > 1000L) probed.durationMs else editRequest.targetDurationSec * 1000L

                onProgress(1f, "تم التعديل الذكي للموسيقى")
                Result.success(
                    GeneratedAudioFileResult(
                        file = outFile,
                        format = format,
                        providerId = providerType.id,
                        actualDurationMs = durationMs,
                        licenseSummaryAr = capabilities.licenseSummaryAr,
                        commercialAllowed = capabilities.commercialAllowedDefault
                    )
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            activeCall = null
        }
    }

    private suspend fun attachAuthHeaderIfSignedIn(builder: Request.Builder) {
        val token = runCatching {
            Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
        }.getOrNull()
        if (!token.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
    }

    private fun streamBodyToFile(resp: okhttp3.Response, outFile: File) {
        val body = resp.body ?: throw IllegalStateException("استجابة فارغة بدون بيانات صوتية من الخادم.")
        body.byteStream().use { input ->
            FileOutputStream(outFile).use { output ->
                val buffer = ByteArray(16 * 1024)
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    output.write(buffer, 0, read)
                }
                output.flush()
            }
        }
        if (outFile.length() < 256L) {
            outFile.delete()
            throw IllegalStateException("الملف الصوتي المستلم تالف أو فارغ.")
        }
    }

    private fun detectFormatFromResponse(contentType: String?, fallback: MusicAudioFormat): MusicAudioFormat {
        val ct = contentType?.lowercase().orEmpty()
        return when {
            ct.contains("wav") -> MusicAudioFormat.WAV
            ct.contains("flac") -> MusicAudioFormat.FLAC
            ct.contains("aac") || ct.contains("mp4") || ct.contains("m4a") -> MusicAudioFormat.AAC
            ct.contains("mpeg") || ct.contains("mp3") -> MusicAudioFormat.MP3
            else -> fallback
        }
    }

    private fun mapHttpFailure(code: Int, rawBody: String): MusicProviderHttpException {
        val msg = when (code) {
            401, 403 -> "مشكلة في مصادقة الخادم أو صلاحية مفتاح المزود ($code)."
            404 -> "نقطة التوليد غير موجودة على الخادم ($code)."
            429 -> "تم بلوغ حد الطلبات أو الحصة المتاحة لدى مزود الموسيقى (429). حاول بعد قليل."
            in 500..599 -> "خادم توليد الموسيقى مشغول أو غير متاح حالياً ($code)."
            else -> "فشل الطلب برمز HTTP $code"
        }
        val detail = rawBody.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()
        return MusicProviderHttpException(code, "$msg$detail")
    }
}
