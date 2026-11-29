package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.example.core.AppPreferences
import com.example.core.MidadMediaUtils
import com.example.data.local.ExportHistoryEntity
import com.example.data.local.LocalProjectRepository
import com.example.data.local.QuranFavoriteEntity
import com.example.data.local.QuranHistoryEntity
import com.example.domain.AspectRatioOption
import com.example.export.MidadExportEngine
import com.example.fonts.FontCatalogRepository
import com.example.quran.QuranAyahItem
import com.example.quran.QuranBackgroundChoice
import com.example.quran.QuranChapterDto
import com.example.quran.QuranRepository
import com.example.quran.QuranTemplatePreset
import com.example.quran.VerifiedQuranReciter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar
import java.util.UUID

sealed interface QuranExportState {
    data object Idle : QuranExportState
    data object Rendering : QuranExportState
    data class Success(val file: File) : QuranExportState
    data class Error(val message: String) : QuranExportState
}

@UnstableApi
class QuranViewModel(
    private val appContext: Context,
    private val quranRepo: QuranRepository,
    private val localRepo: LocalProjectRepository,
    private val fontCatalog: FontCatalogRepository,
    private val exportEngine: MidadExportEngine,
    private val preferences: AppPreferences
) : ViewModel() {

    val favorites = localRepo.quranFavorites.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val history = localRepo.quranHistory.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val prefsState = preferences.stateFlow.stateIn(viewModelScope, SharingStarted.Eagerly, com.example.core.StudioPreferencesState())

    private val _chapters = MutableStateFlow<List<QuranChapterDto>>(emptyList())
    val chapters: StateFlow<List<QuranChapterDto>> = _chapters.asStateFlow()

    private val _reciters = MutableStateFlow<List<VerifiedQuranReciter>>(emptyList())
    val reciters: StateFlow<List<VerifiedQuranReciter>> = _reciters.asStateFlow()

    private val _verses = MutableStateFlow<List<QuranAyahItem>>(emptyList())
    val verses: StateFlow<List<QuranAyahItem>> = _verses.asStateFlow()

    private val _selectedChapter = MutableStateFlow<QuranChapterDto?>(null)
    val selectedChapter: StateFlow<QuranChapterDto?> = _selectedChapter.asStateFlow()

    private val _selectedReciter = MutableStateFlow<VerifiedQuranReciter?>(null)
    val selectedReciter: StateFlow<VerifiedQuranReciter?> = _selectedReciter.asStateFlow()

    private val _startAyah = MutableStateFlow(1)
    val startAyah: StateFlow<Int> = _startAyah.asStateFlow()

    private val _endAyah = MutableStateFlow(3)
    val endAyah: StateFlow<Int> = _endAyah.asStateFlow()

    private val _selectedTemplate = MutableStateFlow(QuranTemplatePreset.LUXURY_MUSHAF)
    val selectedTemplate: StateFlow<QuranTemplatePreset> = _selectedTemplate.asStateFlow()

    private val _selectedBackground = MutableStateFlow(QuranBackgroundChoice.KAABA)
    val selectedBackground: StateFlow<QuranBackgroundChoice> = _selectedBackground.asStateFlow()

    private val _selectedAspectRatio = MutableStateFlow(AspectRatioOption.PORTRAIT_9_16)
    val selectedAspectRatio: StateFlow<AspectRatioOption> = _selectedAspectRatio.asStateFlow()

    private val _selectedFontId = MutableStateFlow("amiri")
    val selectedFontId: StateFlow<String> = _selectedFontId.asStateFlow()

    private val _downloadedAudioFile = MutableStateFlow<File?>(null)
    val downloadedAudioFile: StateFlow<File?> = _downloadedAudioFile.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _exportState = MutableStateFlow<QuranExportState>(QuranExportState.Idle)
    val exportState: StateFlow<QuranExportState> = _exportState.asStateFlow()

    private val _dailyAyahSuggestion = MutableStateFlow<Pair<Int, Int>>(1 to 1)
    val dailyAyahSuggestion: StateFlow<Pair<Int, Int>> = _dailyAyahSuggestion.asStateFlow()

    init {
        val dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        val featuredSurahs = listOf(1, 2, 18, 36, 55, 67, 87, 93, 94, 112)
        val surahNum = featuredSurahs[dayOfYear % featuredSurahs.size]
        _dailyAyahSuggestion.value = surahNum to 1
        loadCatalog()
    }

    fun loadCatalog() {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            val chaptersRes = quranRepo.fetchChapters()
            val recitersRes = quranRepo.fetchVerifiedReciters()

            if (chaptersRes.isSuccess) {
                val list = chaptersRes.getOrThrow()
                _chapters.value = list
                if (_selectedChapter.value == null && list.isNotEmpty()) {
                    selectChapter(list.first())
                }
            } else {
                _errorMessage.value = chaptersRes.exceptionOrNull()?.localizedMessage
            }

            if (recitersRes.isSuccess) {
                val rList = recitersRes.getOrThrow()
                _reciters.value = rList
                if (_selectedReciter.value == null && rList.isNotEmpty()) {
                    _selectedReciter.value = rList.first()
                }
            } else if (_errorMessage.value == null) {
                _errorMessage.value = recitersRes.exceptionOrNull()?.localizedMessage
            }
            _isLoading.value = false
        }
    }

    fun selectChapter(chapter: QuranChapterDto) {
        _selectedChapter.value = chapter
        _startAyah.value = 1
        _endAyah.value = chapter.versesCount.coerceAtMost(4).coerceAtLeast(1)
        _downloadedAudioFile.value = null
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            val res = quranRepo.fetchVersesUthmani(chapter.id)
            if (res.isSuccess) {
                _verses.value = res.getOrThrow()
            } else {
                _errorMessage.value = res.exceptionOrNull()?.localizedMessage
            }
            _isLoading.value = false
        }
    }

    fun loadDailyAyahChallenge() {
        val (surahId, ayahNum) = _dailyAyahSuggestion.value
        val ch = _chapters.value.firstOrNull { it.id == surahId }
        if (ch != null) {
            selectChapter(ch)
            _startAyah.value = ayahNum
            _endAyah.value = (ayahNum + 2).coerceAtMost(ch.versesCount)
            selectTemplate(QuranTemplatePreset.DAILY_AYAH)
        }
    }

    fun setAyahRange(start: Int, end: Int) {
        val maxAyah = _selectedChapter.value?.versesCount ?: 7
        val s = start.coerceIn(1, maxAyah)
        val e = end.coerceIn(s, maxAyah)
        _startAyah.value = s
        _endAyah.value = e
    }

    fun selectReciter(reciter: VerifiedQuranReciter) {
        _selectedReciter.value = reciter
        _downloadedAudioFile.value = null
    }

    fun selectTemplate(preset: QuranTemplatePreset) {
        _selectedTemplate.value = preset
        _selectedBackground.value = preset.bgChoice
        _selectedFontId.value = preset.fontId
    }

    fun selectBackground(bg: QuranBackgroundChoice) { _selectedBackground.value = bg }
    fun selectAspectRatio(ratio: AspectRatioOption) { _selectedAspectRatio.value = ratio }
    fun selectFontId(fontId: String) { _selectedFontId.value = fontId }

    fun downloadAndSyncRecitation() {
        val ch = _selectedChapter.value ?: return
        val rec = _selectedReciter.value ?: run {
            _errorMessage.value = "يرجى اختيار قارئ من القائمة أولاً"
            return
        }
        val selectedAyahs = _verses.value.filter { it.ayahNumber in _startAyah.value.._endAyah.value }
        if (selectedAyahs.isEmpty()) {
            _errorMessage.value = "يرجى انتظار تحميل الآيات أولاً"
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            val res = quranRepo.fetchAyahTimingsAndDownloadAudio(rec, ch.id, selectedAyahs)
            if (res.isSuccess) {
                val (file, syncedAyahs) = res.getOrThrow()
                _downloadedAudioFile.value = file
                val updatedMap = syncedAyahs.associateBy { it.ayahNumber }
                _verses.value = _verses.value.map { updatedMap[it.ayahNumber] ?: it }
            } else {
                _errorMessage.value = res.exceptionOrNull()?.localizedMessage
            }
            _isLoading.value = false
        }
    }

    fun updateManualAyahTiming(ayahNumber: Int, startMs: Long, endMs: Long) {
        _verses.value = _verses.value.map { ayah ->
            if (ayah.ayahNumber == ayahNumber) {
                ayah.copy(startMs = startMs.coerceAtLeast(0L), endMs = endMs.coerceAtLeast(startMs + 800L))
            } else ayah
        }
    }

    fun toggleFavoriteAyah(ayah: QuranAyahItem, currentlyFav: Boolean) {
        val ch = _selectedChapter.value ?: return
        val recName = _selectedReciter.value?.arabicName ?: "غير محدد"
        viewModelScope.launch {
            localRepo.toggleQuranFavorite(
                QuranFavoriteEntity(
                    key = "${ch.id}:${ayah.ayahNumber}",
                    surahNumber = ch.id,
                    surahNameAr = ch.nameArabic,
                    ayahNumber = ayah.ayahNumber,
                    ayahTextUthmani = ayah.textUthmani,
                    reciterName = recName
                ),
                currentlyFav
            )
        }
    }

    fun exportQuranVideo() {
        val ch = _selectedChapter.value ?: return
        val recName = _selectedReciter.value?.arabicName ?: "تلاوة بدون صوت"
        val rangeVerses = _verses.value.filter { it.ayahNumber in _startAyah.value.._endAyah.value }
        if (rangeVerses.isEmpty()) {
            _exportState.value = QuranExportState.Error("لم يتم تحميل نص الآيات العثماني بعد.")
            return
        }
        val typeface = fontCatalog.resolveFontById(_selectedFontId.value).toAndroidTypeface(appContext)
        val outFile = File(MidadMediaUtils.getExportsDir(appContext), "quran_s${ch.id}_${System.currentTimeMillis()}.mp4")

        viewModelScope.launch {
            _exportState.value = QuranExportState.Rendering
            val res = quranRepo.exportQuranVideo(
                exportEngine = exportEngine,
                surahNameAr = ch.nameArabic,
                reciterName = recName,
                ayahs = rangeVerses,
                template = _selectedTemplate.value,
                backgroundChoice = _selectedBackground.value,
                typeface = typeface,
                aspectRatio = _selectedAspectRatio.value,
                audioFile = _downloadedAudioFile.value,
                outFile = outFile
            )
            if (res.isSuccess) {
                val exported = res.getOrThrow()
                localRepo.addQuranHistory(
                    QuranHistoryEntity(
                        id = UUID.randomUUID().toString().take(10),
                        surahNumber = ch.id,
                        surahNameAr = ch.nameArabic,
                        startAyah = _startAyah.value,
                        endAyah = _endAyah.value,
                        reciterName = recName,
                        templateName = _selectedTemplate.value.labelAr,
                        exportedPath = exported.absolutePath
                    )
                )
                localRepo.recordExport(
                    ExportHistoryEntity(
                        id = UUID.randomUUID().toString().take(12),
                        projectId = "quran_${ch.id}",
                        projectTitle = "سورة ${ch.nameArabic} (${_startAyah.value}-${_endAyah.value})",
                        outputPath = exported.absolutePath,
                        resolution = "HD Quran",
                        fps = 30,
                        codec = "H.264 AVC",
                        container = "MP4",
                        fileSizeBytes = exported.length(),
                        elapsedMs = 0L,
                        createdAtMs = System.currentTimeMillis()
                    )
                )
                _exportState.value = QuranExportState.Success(exported)
            } else {
                _exportState.value = QuranExportState.Error(res.exceptionOrNull()?.localizedMessage ?: "فشل التصدير")
            }
        }
    }

    fun toggleDailyReminder(enabled: Boolean, hour: Int) {
        viewModelScope.launch {
            preferences.setDailyQuranReminder(enabled, hour)
            quranRepo.scheduleDailyQuranReminder(enabled, hour)
        }
    }

    fun shareFile(file: File) {
        MidadMediaUtils.shareFile(appContext, file, "video/mp4", "مشاركة فيديو قرآني من مِداد ستوديو")
    }

    fun resetExportState() {
        _exportState.value = QuranExportState.Idle
    }
}
