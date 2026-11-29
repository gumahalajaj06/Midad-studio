package com.example.quran

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.R
import com.example.core.MidadMediaUtils
import com.example.data.local.DownloadedAssetEntity
import com.example.data.local.LocalProjectRepository
import com.example.domain.AspectRatioOption
import com.example.export.MidadExportEngine
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class QuranChaptersResponse(val chapters: List<QuranChapterDto> = emptyList())

@JsonClass(generateAdapter = true)
data class QuranChapterDto(
    val id: Int,
    @Json(name = "name_arabic") val nameArabic: String = "",
    @Json(name = "name_simple") val nameSimple: String = "",
    @Json(name = "verses_count") val versesCount: Int = 0,
    @Json(name = "revelation_place") val revelationPlace: String = ""
)

@JsonClass(generateAdapter = true)
data class UthmaniVersesResponse(val verses: List<UthmaniVerseDto> = emptyList())

@JsonClass(generateAdapter = true)
data class UthmaniVerseDto(
    val id: Int = 0,
    @Json(name = "verse_key") val verseKey: String = "",
    @Json(name = "text_uthmani") val textUthmani: String = ""
)

@JsonClass(generateAdapter = true)
data class QuranRecitationsResponse(val recitations: List<QuranRecitationDto> = emptyList())

@JsonClass(generateAdapter = true)
data class QuranRecitationDto(
    val id: Int,
    @Json(name = "reciter_name") val reciterName: String = "",
    val style: String? = null,
    @Json(name = "translated_name") val translatedName: TranslatedNameDto? = null
)

@JsonClass(generateAdapter = true)
data class TranslatedNameDto(val name: String = "")

@JsonClass(generateAdapter = true)
data class ChapterAudioResponse(
    @Json(name = "audio_files") val audioFiles: List<VerseAudioFileDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class VerseAudioFileDto(
    @Json(name = "verse_key") val verseKey: String = "",
    val url: String = ""
)

@JsonClass(generateAdapter = true)
data class ChapterRecitationTimingResponse(
    @Json(name = "audio_file") val audioFile: ChapterTimingAudioDto? = null
)

@JsonClass(generateAdapter = true)
data class ChapterTimingAudioDto(
    @Json(name = "audio_url") val audioUrl: String = "",
    val timestamps: List<VerseTimestampDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class VerseTimestampDto(
    @Json(name = "verse_key") val verseKey: String = "",
    @Json(name = "timestamp_from") val timestampFrom: Long = 0L,
    @Json(name = "timestamp_to") val timestampTo: Long = 0L
)

@JsonClass(generateAdapter = true)
data class Mp3QuranRecitersResponse(val reciters: List<Mp3QuranReciterDto> = emptyList())

@JsonClass(generateAdapter = true)
data class Mp3QuranReciterDto(
    val id: Int,
    val name: String = "",
    val moshaf: List<Mp3QuranMoshafDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class Mp3QuranMoshafDto(
    val id: Int,
    val name: String = "",
    val server: String = "",
    @Json(name = "surah_list") val surahList: String = ""
)

interface QuranComApi {
    @GET("chapters?language=ar")
    suspend fun getChapters(): QuranChaptersResponse

    @GET("quran/verses/uthmani")
    suspend fun getUthmaniVerses(@Query("chapter_number") chapterNumber: Int): UthmaniVersesResponse

    @GET("resources/recitations?language=ar")
    suspend fun getRecitations(): QuranRecitationsResponse

    @GET("recitations/{recitation_id}/by_chapter/{chapter_number}")
    suspend fun getVerseAudioByChapter(
        @Path("recitation_id") recitationId: Int,
        @Path("chapter_number") chapterNumber: Int,
        @Query("per_page") perPage: Int = 300
    ): ChapterAudioResponse

    @GET("chapter_recitations/{recitation_id}/{chapter_number}")
    suspend fun getChapterTiming(
        @Path("recitation_id") recitationId: Int,
        @Path("chapter_number") chapterNumber: Int,
        @Query("segments") segments: Boolean = true
    ): ChapterRecitationTimingResponse
}

interface Mp3QuranApi {
    @GET("reciters?language=ar")
    suspend fun getArabicReciters(): Mp3QuranRecitersResponse
}

data class VerifiedQuranReciter(
    val id: String,
    val quranComId: Int?,
    val mp3QuranServer: String?,
    val availableSurahs: Set<Int>,
    val arabicName: String,
    val styleLabel: String,
    val sourceAttribution: String
)

data class QuranAyahItem(
    val verseKey: String,
    val ayahNumber: Int,
    val textUthmani: String,
    val startMs: Long = 0L,
    val endMs: Long = 0L
)

enum class QuranBackgroundChoice(
    val labelAr: String,
    val drawableResId: Int?,
    val gradientStartHex: String,
    val gradientEndHex: String
) {
    KAABA("الكعبة المشرفة", R.drawable.img_quran_kaaba_1795939648454, "#090B0D", "#1E1A10"),
    NABAWI("المسجد النبوي", R.drawable.img_quran_nabawi_1795939648339, "#090B0D", "#083A2E"),
    NIGHT_NATURE("السماء والطبيعة", R.drawable.img_quran_nature_1795939649399, "#090B0D", "#0E2233"),
    EMERALD_PATTERN("الأخضر الإسلامي", null, "#051914", "#087C63"),
    ROYAL_OBSIDIAN("التصميم الليلي الفاخر", null, "#090B0D", "#11161A"),
    GOLDEN_MUSHAF("المصحف الذهبي", null, "#18130A", "#3B2B11")
}

enum class QuranTemplatePreset(
    val id: String,
    val labelAr: String,
    val bgChoice: QuranBackgroundChoice,
    val fontId: String,
    val textColorHex: String,
    val accentHex: String
) {
    LUXURY_MUSHAF("luxury_mushaf", "المصحف الفاخر", QuranBackgroundChoice.GOLDEN_MUSHAF, "amiri", "#F4F6F7", "#D6B66C"),
    GOLDEN_KAABA("golden_kaaba", "الكعبة الذهبية", QuranBackgroundChoice.KAABA, "scheherazade_new", "#FFF9EA", "#D6B66C"),
    NIGHT_DESIGN("night_design", "التصميم الليلي", QuranBackgroundChoice.ROYAL_OBSIDIAN, "noto_naskh_arabic", "#F4F6F7", "#00C896"),
    ISLAMIC_GREEN("islamic_green", "الأخضر الإسلامي", QuranBackgroundChoice.NABAWI, "amiri", "#F4F6F7", "#00C896"),
    SKY_RAIN("sky_rain", "السماء والمطر", QuranBackgroundChoice.NIGHT_NATURE, "lateef", "#F4F6F7", "#7CEAD0"),
    NATURE("nature", "الطبيعة", QuranBackgroundChoice.NIGHT_NATURE, "cairo", "#F4F6F7", "#00C896"),
    ANIMATED_AYAH("animated_ayah", "الآية المتحركة", QuranBackgroundChoice.ROYAL_OBSIDIAN, "aref_ruqaa", "#D6B66C", "#00C896"),
    DAILY_AYAH("daily_ayah", "آية اليوم", QuranBackgroundChoice.KAABA, "amiri", "#F4F6F7", "#D6B66C"),
    CINEMATIC_RECITATION("cinematic_recitation", "التلاوة السينمائية", QuranBackgroundChoice.NABAWI, "scheherazade_new", "#F4F6F7", "#D6B66C")
}

class QuranRepository(
    private val context: Context,
    private val localRepo: LocalProjectRepository
) {
    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val quranComApi: QuranComApi = Retrofit.Builder()
        .baseUrl("https://api.quran.com/api/v4/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(QuranComApi::class.java)

    private val mp3QuranApi: Mp3QuranApi = Retrofit.Builder()
        .baseUrl("https://www.mp3quran.net/api/v3/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(Mp3QuranApi::class.java)

    // Requested reciters Arabic matching keywords so only verified live API reciters are surfaced
    private val targetReciterKeywords = listOf(
        "السديس", "الشريم", "المعيقلي", "العفاسي", "عبد الباسط", "عبدالباسط",
        "الحصري", "المنشاوي", "الدوسري", "فارس عباد", "العجمي", "هزاع البلوشي",
        "بصفر", "إدريس أبكر", "ادريس ابكر", "الشاطري", "علي جابر", "صلاح البدير",
        "القطامي", "بليلة", "خالد الجليل"
    )

    suspend fun fetchChapters(): Result<List<QuranChapterDto>> = withContext(Dispatchers.IO) {
        try {
            val chapters = quranComApi.getChapters().chapters
            if (chapters.size == 114) {
                Result.success(chapters)
            } else if (chapters.isNotEmpty()) {
                Result.success(chapters)
            } else {
                Result.failure(IllegalStateException("لم يتم استلام قائمة السور من المصدر الرسمي."))
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("تعذر جلب السور (تحقق من الاتصال): ${e.localizedMessage}"))
        }
    }

    suspend fun fetchVersesUthmani(chapterNumber: Int): Result<List<QuranAyahItem>> = withContext(Dispatchers.IO) {
        try {
            val response = quranComApi.getUthmaniVerses(chapterNumber)
            val items = response.verses.mapNotNull { dto ->
                val ayahNum = dto.verseKey.substringAfter(":").toIntOrNull() ?: return@mapNotNull null
                if (dto.textUthmani.isBlank()) return@mapNotNull null
                QuranAyahItem(
                    verseKey = dto.verseKey,
                    ayahNumber = ayahNum,
                    textUthmani = dto.textUthmani
                )
            }
            if (items.isEmpty()) {
                Result.failure(IllegalStateException("تعذر التحقق من النص القرآني لهذه السورة."))
            } else {
                Result.success(items)
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("خطأ في جلب الآيات بالرسم العثماني: ${e.localizedMessage}"))
        }
    }

    suspend fun fetchVerifiedReciters(): Result<List<VerifiedQuranReciter>> = withContext(Dispatchers.IO) {
        val verified = ArrayList<VerifiedQuranReciter>()
        try {
            // 1. Fetch from Quran.com official recitations API (provides ayah-by-ayah audio + timing segments)
            val quranComRecs = runCatching { quranComApi.getRecitations().recitations }.getOrDefault(emptyList())
            for (rec in quranComRecs) {
                val arName = rec.translatedName?.name?.takeIf { it.isNotBlank() } ?: rec.reciterName
                if (targetReciterKeywords.any { arName.contains(it) || rec.reciterName.contains(it, ignoreCase = true) }) {
                    verified.add(
                        VerifiedQuranReciter(
                            id = "qc_${rec.id}",
                            quranComId = rec.id,
                            mp3QuranServer = null,
                            availableSurahs = (1..114).toSet(),
                            arabicName = arName,
                            styleLabel = rec.style ?: "مرتل",
                            sourceAttribution = "Quran.com API v4"
                        )
                    )
                }
            }

            // 2. Supplement with MP3Quran API v3 for reciters not returned in Quran.com
            val mp3Recs = runCatching { mp3QuranApi.getArabicReciters().reciters }.getOrDefault(emptyList())
            for (rec in mp3Recs) {
                if (targetReciterKeywords.any { rec.name.contains(it) } &&
                    verified.none { it.arabicName.contains(rec.name.take(8)) }
                ) {
                    val moshaf = rec.moshaf.firstOrNull { it.server.isNotBlank() && it.surahList.isNotBlank() } ?: continue
                    val surahs = moshaf.surahList.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
                    if (surahs.isNotEmpty()) {
                        verified.add(
                            VerifiedQuranReciter(
                                id = "mp3q_${rec.id}_${moshaf.id}",
                                quranComId = null,
                                mp3QuranServer = moshaf.server,
                                availableSurahs = surahs,
                                arabicName = rec.name,
                                styleLabel = moshaf.name,
                                sourceAttribution = "MP3Quran.net API v3"
                            )
                        )
                    }
                }
            }

            if (verified.isEmpty()) {
                Result.failure(IllegalStateException("لا توجد تسجيلات قراء متاحة حالياً من المصادر الموثوقة (تحقق من الاتصال)."))
            } else {
                Result.success(verified.distinctBy { it.arabicName })
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchAyahTimingsAndDownloadAudio(
        reciter: VerifiedQuranReciter,
        surahNumber: Int,
        ayahs: List<QuranAyahItem>
    ): Result<Pair<File, List<QuranAyahItem>>> = withContext(Dispatchers.IO) {
        try {
            val cacheKey = "quran_${reciter.id}_s$surahNumber"
            val cached = localRepo.getDownloadedAsset(cacheKey)
            val cacheFile = File(MidadMediaUtils.getQuranCacheDir(context), "$cacheKey.mp3")

            var audioUrl: String? = null
            var updatedAyahs = ayahs

            if (reciter.quranComId != null) {
                val timingResp = runCatching {
                    quranComApi.getChapterTiming(reciter.quranComId, surahNumber, segments = true)
                }.getOrNull()
                val audioInfo = timingResp?.audioFile
                if (audioInfo != null && audioInfo.audioUrl.isNotBlank()) {
                    audioUrl = normalizeAudioUrl(audioInfo.audioUrl)
                    val timingMap = audioInfo.timestamps.associateBy { it.verseKey }
                    val baseStart = timingMap[ayahs.firstOrNull()?.verseKey]?.timestampFrom ?: 0L
                    updatedAyahs = ayahs.map { ayah ->
                        val t = timingMap[ayah.verseKey]
                        if (t != null && t.timestampTo > t.timestampFrom) {
                            ayah.copy(
                                startMs = (t.timestampFrom - baseStart).coerceAtLeast(0L),
                                endMs = (t.timestampTo - baseStart).coerceAtLeast(1000L)
                            )
                        } else ayah
                    }
                } else {
                    // Fallback: single-verse audio URL from Quran.com if chapter timing isn't provided
                    val verseFiles = runCatching {
                        quranComApi.getVerseAudioByChapter(reciter.quranComId, surahNumber).audioFiles
                    }.getOrDefault(emptyList())
                    val firstVerseUrl = verseFiles.firstOrNull { it.verseKey == ayahs.firstOrNull()?.verseKey }?.url
                    if (!firstVerseUrl.isNullOrBlank()) {
                        audioUrl = normalizeAudioUrl(firstVerseUrl)
                    }
                }
            } else if (reciter.mp3QuranServer != null && surahNumber in reciter.availableSurahs) {
                val server = if (reciter.mp3QuranServer.endsWith("/")) reciter.mp3QuranServer else "${reciter.mp3QuranServer}/"
                audioUrl = "${server}${surahNumber.toString().padStart(3, '0')}.mp3"
            }

            if (cached != null && File(cached.localPath).exists()) {
                return@withContext Result.success(File(cached.localPath) to updatedAyahs)
            }

            if (audioUrl.isNullOrBlank()) {
                return@withContext Result.failure(IllegalStateException("التلاوة الصوتية غير متوفرة لهذا القارئ في هذه السورة."))
            }

            val request = Request.Builder().url(audioUrl).build()
            okHttp.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("فشل تنزيل التلاوة (HTTP ${resp.code})."))
                }
                val body = resp.body ?: return@withContext Result.failure(IllegalStateException("ملف التلاوة فارغ."))
                FileOutputStream(cacheFile).use { fos ->
                    body.byteStream().copyTo(fos)
                }
            }

            localRepo.saveDownloadedAsset(
                DownloadedAssetEntity(
                    assetKey = cacheKey,
                    category = "QURAN_AUDIO",
                    title = "${reciter.arabicName} - سورة $surahNumber",
                    sourceUrl = audioUrl,
                    licenseName = reciter.sourceAttribution,
                    localPath = cacheFile.absolutePath,
                    sizeBytes = cacheFile.length()
                )
            )
            Result.success(cacheFile to updatedAyahs)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun normalizeAudioUrl(raw: String): String {
        return when {
            raw.startsWith("http://") || raw.startsWith("https://") -> raw
            raw.startsWith("//") -> "https:$raw"
            else -> "https://verses.quran.com/$raw"
        }
    }

    suspend fun exportQuranVideo(
        exportEngine: MidadExportEngine,
        surahNameAr: String,
        reciterName: String,
        ayahs: List<QuranAyahItem>,
        template: QuranTemplatePreset,
        backgroundChoice: QuranBackgroundChoice,
        typeface: Typeface,
        aspectRatio: AspectRatioOption,
        audioFile: File?,
        outFile: File
    ): Result<File> {
        // Strict authenticity validation: ensure real non-empty Uthmani verses exist
        if (ayahs.isEmpty() || ayahs.any { it.textUthmani.isBlank() }) {
            return Result.failure(IllegalStateException("لا يمكن تصدير فيديو قرآني بدون التحقق من النص العثماني الأصيل."))
        }

        val (width, height) = when (aspectRatio) {
            AspectRatioOption.PORTRAIT_9_16 -> 720 to 1280
            AspectRatioOption.SQUARE_1_1 -> 1080 to 1080
            AspectRatioOption.LANDSCAPE_16_9 -> 1280 to 720
            AspectRatioOption.PORTRAIT_4_5 -> 864 to 1080
        }

        // Compute duration from real timings or probed audio file, or 6s per ayah
        val audioDurationMs = audioFile?.let {
            MidadMediaUtils.probeMediaUri(context, Uri.fromFile(it)).durationMs
        } ?: 0L

        val timedEnd = ayahs.maxOfOrNull { it.endMs } ?: 0L
        val durationMs = when {
            timedEnd > 1500L -> timedEnd.coerceAtMost(90_000L)
            audioDurationMs in 1500L..90_000L -> audioDurationMs
            else -> (ayahs.size * 5500L).coerceIn(5000L, 60_000L)
        }

        val bgBitmap: Bitmap? = backgroundChoice.drawableResId?.let { resId ->
            BitmapFactory.decodeResource(context.resources, resId)
        }

        val textColor = runCatching { Color.parseColor(template.textColorHex) }.getOrDefault(Color.WHITE)
        val accentColor = runCatching { Color.parseColor(template.accentHex) }.getOrDefault(0xFFD6B66C.toInt())
        val bgStart = runCatching { Color.parseColor(backgroundChoice.gradientStartHex) }.getOrDefault(0xFF090B0D.toInt())
        val bgEnd = runCatching { Color.parseColor(backgroundChoice.gradientEndHex) }.getOrDefault(0xFF11161A.toInt())

        return exportEngine.exportCanvasVideoWithAudio(
            outFile = outFile,
            width = width,
            height = height,
            fps = 30,
            durationMs = durationMs,
            audioFileOrUri = audioFile?.let { Uri.fromFile(it) }
        ) { canvas, w, h, timeMs, totalMs ->
            // 1. Background image or luxury gradient with subtle Ken Burns zoom
            if (bgBitmap != null) {
                val p = (timeMs.toFloat() / totalMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
                val zoom = 1f + p * 0.08f
                canvas.save()
                canvas.scale(zoom, zoom, w / 2f, h / 2f)
                val dest = RectF(0f, 0f, w.toFloat(), h.toFloat())
                canvas.drawBitmap(bgBitmap, null, dest, null)
                canvas.restore()
                // Dark cinematic scrim for text legibility
                val scrim = Paint().apply {
                    shader = LinearGradient(
                        0f, 0f, 0f, h.toFloat(),
                        intArrayOf(0xAA090B0D.toInt(), 0x88090B0D.toInt(), 0xCC090B0D.toInt()),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), scrim)
            } else {
                val bgPaint = Paint().apply {
                    shader = LinearGradient(
                        0f, 0f, w.toFloat(), h.toFloat(),
                        bgStart, bgEnd, Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)
            }

            // 2. Islamic Ornamental Gold Border
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f
                color = accentColor
                alpha = 190
            }
            canvas.drawRoundRect(RectF(28f, 28f, w - 28f, h - 28f), 24f, 24f, borderPaint)
            canvas.drawRoundRect(RectF(40f, 40f, w - 40f, h - 40f), 18f, 18f, borderPaint.apply { alpha = 100; strokeWidth = 1.5f })

            // 3. Determine active ayah based on real timings or equal slice
            val activeAyah = ayahs.firstOrNull { it.endMs > it.startMs && timeMs in it.startMs..it.endMs }
                ?: ayahs[((timeMs * ayahs.size) / totalMs.coerceAtLeast(1L)).toInt().coerceIn(0, ayahs.lastIndex)]

            // 4. Header: Surah Name & Ayah Number
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                textSize = (w * 0.042f).coerceIn(24f, 48f)
                this.typeface = typeface
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("سورة $surahNameAr  •  الآية ${activeAyah.ayahNumber}", w / 2f, h * 0.14f, headerPaint)

            // 5. Main Uthmani Ayah Text with StaticLayout (perfect Arabic RTL & Tashkeel shaping)
            val ayahTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                textSize = (w * 0.056f).coerceIn(28f, 64f)
                this.typeface = typeface
                setShadowLayer(10f, 0f, 3f, Color.BLACK)
            }
            val ayahFormatted = "﴿ ${activeAyah.textUthmani} ﴾"
            val layout = StaticLayout.Builder.obtain(ayahFormatted, 0, ayahFormatted.length, ayahTextPaint, (w * 0.80f).toInt())
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(12f, 1.25f)
                .build()
            canvas.save()
            canvas.translate((w - layout.width) / 2f, ((h - layout.height) / 2f).coerceAtLeast(h * 0.22f))
            layout.draw(canvas)
            canvas.restore()

            // 6. Footer: Reciter Name & Midad Watermark
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFD6B66C.toInt()
                textSize = (w * 0.032f).coerceIn(18f, 36f)
                this.typeface = typeface
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("القارئ: $reciterName", w / 2f, h * 0.87f, footerPaint)
            canvas.drawText("مِداد ستوديو • Midad Studio", w / 2f, h * 0.92f, footerPaint.apply { color = 0xAA89939B.toInt(); textSize *= 0.78f })
        }
    }

    fun scheduleDailyQuranReminder(enabled: Boolean, hour: Int) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork("midad_daily_quran_reminder")
            return
        }
        val request = PeriodicWorkRequestBuilder<DailyQuranReminderWorker>(24, TimeUnit.HOURS)
            .build()
        wm.enqueueUniquePeriodicWork(
            "midad_daily_quran_reminder",
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}

class DailyQuranReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val channelId = "midad_daily_quran_channel"
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(channelId, "تذكير آية اليوم", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val notif = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("آية اليوم في مِداد ستوديو")
            .setContentText("أنشئ فيديو آية اليوم بالخط العثماني وشاركه مع أحبابك.")
            .setAutoCancel(true)
            .build()
        nm.notify(2001, notif)
        return Result.success()
    }
}
