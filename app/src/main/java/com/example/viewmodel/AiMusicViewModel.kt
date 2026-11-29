package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioAnalysisEngine
import com.example.core.AppPreferences
import com.example.core.MidadMediaUtils
import com.example.core.StudioPreferencesState
import com.example.data.local.GeneratedMusicEntity
import com.example.data.local.LocalProjectRepository
import com.example.music.AiMusicPromptAndMediaAnalyzer
import com.example.music.BackendMusicProviderClient
import com.example.music.MediaMusicAnalysisResult
import com.example.music.MusicAudioFormat
import com.example.music.MusicCatalog
import com.example.music.MusicEditOperation
import com.example.music.MusicEditRequest
import com.example.music.MusicGenerationProvider
import com.example.music.MusicGenerationRequest
import com.example.music.MusicGenerationUiState
import com.example.music.MusicMood
import com.example.music.MusicPromptComposer
import com.example.music.MusicProviderCapabilities
import com.example.music.MusicProviderType
import com.example.music.MusicProviderUnconfiguredException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

class AiMusicViewModel(
    private val appContext: Context,
    private val localRepo: LocalProjectRepository,
    val preferences: AppPreferences,
    private val aiAnalyzer: AiMusicPromptAndMediaAnalyzer,
    private val providerFactory: (MusicProviderType) -> MusicGenerationProvider = { type ->
        BackendMusicProviderClient(appContext, type)
    }
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val generationLock = AtomicBoolean(false)
    private var activeGenJob: Job? = null
    private var activeProvider: MusicGenerationProvider? = null

    val prefsState: StateFlow<StudioPreferencesState> =
        preferences.stateFlow.stateIn(viewModelScope, SharingStarted.Eagerly, StudioPreferencesState())

    val libraryTracks: StateFlow<List<GeneratedMusicEntity>> =
        localRepo.generatedMusicTracks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow<MusicGenerationUiState>(MusicGenerationUiState.Idle)
    val uiState: StateFlow<MusicGenerationUiState> = _uiState.asStateFlow()

    private val _capabilities = MutableStateFlow(MusicCatalog.capabilitiesFor(MusicProviderType.ELEVENLABS_MUSIC))
    val capabilities: StateFlow<MusicProviderCapabilities> = _capabilities.asStateFlow()

    private val _selectedTrack = MutableStateFlow<GeneratedMusicEntity?>(null)
    val selectedTrack: StateFlow<GeneratedMusicEntity?> = _selectedTrack.asStateFlow()

    private val _mediaAnalysis = MutableStateFlow<MediaMusicAnalysisResult?>(null)
    val mediaAnalysis: StateFlow<MediaMusicAnalysisResult?> = _mediaAnalysis.asStateFlow()

    private val _isAnalyzingMedia = MutableStateFlow(false)
    val isAnalyzingMedia: StateFlow<Boolean> = _isAnalyzingMedia.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _contextMediaUris = MutableStateFlow<List<Uri>>(emptyList())
    val contextMediaUris: StateFlow<List<Uri>> = _contextMediaUris.asStateFlow()

    private val _contextMediaLabel = MutableStateFlow<String?>(null)
    val contextMediaLabel: StateFlow<String?> = _contextMediaLabel.asStateFlow()

    init {
        viewModelScope.launch {
            prefsState.collect { prefs ->
                val pType = resolveProviderType(prefs.musicProviderId)
                _capabilities.value = MusicCatalog.capabilitiesFor(pType)
            }
        }
    }

    fun resolveProviderType(id: String): MusicProviderType =
        enumValues<MusicProviderType>().firstOrNull { it.id == id } ?: MusicProviderType.ELEVENLABS_MUSIC

    fun clearStatusMessage() { _statusMessage.value = null }

    fun setContextMediaForAnalysis(uris: List<Uri>, label: String) {
        _contextMediaUris.value = uris
        _contextMediaLabel.value = label
        _mediaAnalysis.value = null
    }

    fun acceptAiConsent() {
        viewModelScope.launch { preferences.setAiCloudConsent(true) }
    }

    fun saveProviderSettings(backendUrl: String, providerType: MusicProviderType, format: MusicAudioFormat) {
        viewModelScope.launch {
            preferences.setMusicBackendSettings(backendUrl, providerType.id, format.id)
            val client = providerFactory(providerType)
            val liveCaps = if (backendUrl.isNotBlank()) client.fetchLiveCapabilities(backendUrl) else client.capabilities
            _capabilities.value = liveCaps
            _statusMessage.value = "تم حفظ إعدادات مزود الموسيقى: ${providerType.displayNameAr}"
        }
    }

    fun selectTrack(track: GeneratedMusicEntity?) {
        _selectedTrack.value = track
    }

    fun generateMusic(request: MusicGenerationRequest) {
        if (!generationLock.compareAndSet(false, true)) {
            _statusMessage.value = "يوجد طلب توليد قيد التنفيذ حالياً..."
            return
        }

        val prefs = prefsState.value
        val providerType = resolveProviderType(prefs.musicProviderId)
        val provider = providerFactory(providerType)
        activeProvider = provider
        _capabilities.value = provider.capabilities

        activeGenJob = viewModelScope.launch {
            try {
                if (prefs.musicBackendUrl.isBlank()) {
                    _uiState.value = MusicGenerationUiState.Unconfigured(
                        "لم يتم ربط خادم توليد الموسيقى الآمن بعد. افتح إعدادات المزود وأدخل رابط خادم Backend Proxy."
                    )
                    return@launch
                }

                _uiState.value = MusicGenerationUiState.RefiningPrompt("تحسين الوصف الموسيقي وضبط الآلات والإيقاع...")
                val (finalPrompt, titleAr) = if (prefs.aiCloudConsentAccepted) {
                    aiAnalyzer.refinePrompt(request)
                } else {
                    MusicPromptComposer.buildStructuredPrompt(request) to
                        request.userPrompt.trim().take(28).ifBlank { request.style.labelAr }
                }

                val targetVariations = if (provider.capabilities.supportsVariations) {
                    request.variationsCount.coerceIn(1, 3)
                } else 1

                val generatedEntities = mutableListOf<GeneratedMusicEntity>()
                for (vIdx in 0 until targetVariations) {
                    _uiState.value = MusicGenerationUiState.Generating(
                        stageAr = if (targetVariations > 1) "جاري توليد النسخة ${vIdx + 1} من $targetVariations..." else "جاري تأليف الموسيقى بالذكاء الاصطناعي...",
                        progress = 0.15f + (vIdx * 0.2f)
                    )

                    val result = provider.generateMusic(
                        backendBaseUrl = prefs.musicBackendUrl,
                        request = request,
                        finalPrompt = finalPrompt,
                        variationIndex = vIdx
                    ) { p, label ->
                        _uiState.value = MusicGenerationUiState.Generating(label, p)
                    }

                    if (result.isFailure) {
                        val err = result.exceptionOrNull()
                        if (err is MusicProviderUnconfiguredException) {
                            _uiState.value = MusicGenerationUiState.Unconfigured(err.message ?: "المزود غير مُهيأ")
                        } else {
                            _uiState.value = MusicGenerationUiState.Failed(
                                err?.localizedMessage ?: "تعذر توليد الموسيقى. تحقق من الخادم واتصال الشبكة."
                            )
                        }
                        return@launch
                    }

                    val audioRes = result.getOrThrow()
                    val analysis = AudioAnalysisEngine.analyzeAudioUri(appContext, Uri.fromFile(audioRes.file))
                    val waveform = analysis.waveform.ifEmpty { List(48) { 0.35f } }
                    val finalDur = if (analysis.durationMs > 500L) analysis.durationMs else audioRes.actualDurationMs
                    val suffix = if (targetVariations > 1) " (${vIdx + 1})" else ""

                    val entity = GeneratedMusicEntity(
                        id = UUID.randomUUID().toString().take(12),
                        title = "$titleAr$suffix",
                        prompt = request.userPrompt,
                        optimizedPrompt = finalPrompt,
                        styleId = request.style.id,
                        styleLabelAr = request.style.labelAr,
                        moodLabelAr = request.mood.labelAr,
                        usageContext = request.usageContext.labelAr,
                        durationMs = finalDur,
                        bpm = if (analysis.estimatedBpm in 55..195) analysis.estimatedBpm else request.bpm,
                        format = audioRes.format.id,
                        providerId = audioRes.providerId,
                        licenseSummary = audioRes.licenseSummaryAr,
                        commercialAllowed = audioRes.commercialAllowed,
                        localFilePath = audioRes.file.absolutePath,
                        waveformJson = json.encodeToString(waveform)
                    )
                    localRepo.saveGeneratedMusic(entity)
                    generatedEntities.add(entity)
                }

                if (generatedEntities.isNotEmpty()) {
                    _selectedTrack.value = generatedEntities.first()
                    _uiState.value = MusicGenerationUiState.Ready(generatedEntities)
                    _statusMessage.value = "تم توليد ${generatedEntities.size} مقطع موسيقي بنجاح"
                }
            } catch (ce: CancellationException) {
                _uiState.value = MusicGenerationUiState.Idle
                _statusMessage.value = "تم إلغاء طلب توليد الموسيقى"
            } catch (e: Exception) {
                _uiState.value = MusicGenerationUiState.Failed(e.localizedMessage ?: "خطأ غير متوقع أثناء التوليد")
            } finally {
                activeProvider = null
                generationLock.set(false)
            }
        }
    }

    fun editExistingTrack(
        source: GeneratedMusicEntity,
        operation: MusicEditOperation,
        newMood: MusicMood? = null,
        newBpm: Int? = null,
        segmentNote: String = ""
    ) {
        if (!generationLock.compareAndSet(false, true)) {
            _statusMessage.value = "يوجد طلب معالجة آخر قيد التنفيذ..."
            return
        }
        val prefs = prefsState.value
        val providerType = resolveProviderType(prefs.musicProviderId)
        val provider = providerFactory(providerType)
        activeProvider = provider
        _capabilities.value = provider.capabilities

        activeGenJob = viewModelScope.launch {
            try {
                if (!operation.isSupportedBy(provider.capabilities)) {
                    _statusMessage.value = "الأداة '${operation.labelAr}' غير مدعومة لدى المزود الحالي"
                    return@launch
                }
                if (prefs.musicBackendUrl.isBlank()) {
                    _uiState.value = MusicGenerationUiState.Unconfigured("أدخل رابط Backend URL في إعدادات المزود أولاً.")
                    return@launch
                }

                val targetDuration = when (operation) {
                    MusicEditOperation.EXTEND -> ((source.durationMs / 1000L).toInt() + 20).coerceIn(15, provider.capabilities.maxDurationSec)
                    MusicEditOperation.SHORT_BACKGROUND_CUT -> 15
                    else -> (source.durationMs / 1000L).toInt().coerceIn(10, provider.capabilities.maxDurationSec)
                }

                val instruction = MusicPromptComposer.buildEditInstructionPrompt(
                    source = source,
                    operation = operation,
                    newMood = newMood,
                    newBpm = newBpm,
                    segmentNote = segmentNote
                )

                val fmt = enumValues<MusicAudioFormat>().firstOrNull { it.id == source.format } ?: MusicAudioFormat.MP3
                val editReq = MusicEditRequest(
                    sourceFile = File(source.localFilePath),
                    operation = operation,
                    instructionPrompt = instruction,
                    targetDurationSec = targetDuration,
                    format = fmt
                )

                _uiState.value = MusicGenerationUiState.Generating("جاري تطبيق: ${operation.labelAr}...", 0.35f)
                val res = provider.editMusic(prefs.musicBackendUrl, editReq) { p, msg ->
                    _uiState.value = MusicGenerationUiState.Generating(msg, p)
                }

                if (res.isFailure) {
                    _uiState.value = MusicGenerationUiState.Failed(
                        res.exceptionOrNull()?.localizedMessage ?: "فشل تعديل المقطع الموسيقي"
                    )
                    return@launch
                }

                val out = res.getOrThrow()
                val analysis = AudioAnalysisEngine.analyzeAudioUri(appContext, Uri.fromFile(out.file))
                val entity = GeneratedMusicEntity(
                    id = UUID.randomUUID().toString().take(12),
                    title = "${source.title} • ${operation.labelAr}",
                    prompt = instruction,
                    optimizedPrompt = instruction,
                    styleId = source.styleId,
                    styleLabelAr = source.styleLabelAr,
                    moodLabelAr = newMood?.labelAr ?: source.moodLabelAr,
                    usageContext = source.usageContext,
                    durationMs = if (analysis.durationMs > 500L) analysis.durationMs else out.actualDurationMs,
                    bpm = newBpm ?: analysis.estimatedBpm,
                    format = out.format.id,
                    providerId = out.providerId,
                    licenseSummary = out.licenseSummaryAr,
                    commercialAllowed = out.commercialAllowed,
                    localFilePath = out.file.absolutePath,
                    waveformJson = json.encodeToString(analysis.waveform.ifEmpty { List(48) { 0.4f } })
                )
                localRepo.saveGeneratedMusic(entity)
                _selectedTrack.value = entity
                _uiState.value = MusicGenerationUiState.Ready(listOf(entity))
                _statusMessage.value = "تم إنشاء النسخة المعدلة: ${entity.title}"
            } finally {
                activeProvider = null
                generationLock.set(false)
            }
        }
    }

    fun cancelGeneration() {
        activeProvider?.cancelActiveRequest()
        activeGenJob?.cancel()
        generationLock.set(false)
        _uiState.value = MusicGenerationUiState.Idle
    }

    fun analyzeMediaUrisForMusic(uris: List<Uri>, userNotes: String, targetDurationSec: Int? = null) {
        if (!prefsState.value.aiCloudConsentAccepted) {
            _statusMessage.value = "يرجى الموافقة على إرسال إطارات المعاينة للذكاء الاصطناعي أولاً"
            return
        }
        viewModelScope.launch {
            _isAnalyzingMedia.value = true
            val res = aiAnalyzer.analyzeMediaForMusic(appContext, uris, userNotes, targetDurationSec)
            _isAnalyzingMedia.value = false
            if (res.isSuccess) {
                _mediaAnalysis.value = res.getOrThrow()
                _statusMessage.value = "تم تحليل المشهد واقتراح الموسيقى المناسبة"
            } else {
                _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "فشل تحليل الوسائط"
            }
        }
    }

    fun saveTrackToMidadMusicFolder(track: GeneratedMusicEntity) {
        viewModelScope.launch {
            val file = File(track.localFilePath)
            if (!file.exists()) {
                _statusMessage.value = "الملف المحلي غير موجود"
                return@launch
            }
            val res = MidadMediaUtils.saveAudioToMidadStudioFolder(appContext, file, file.name)
            if (res.isSuccess) {
                val uriStr = res.getOrThrow()
                localRepo.updateGeneratedMusicPublicUri(track.id, uriStr)
                _statusMessage.value = "تم الحفظ في مجلد Music/Midad Studio على الهاتف"
            } else {
                _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "تعذر التصدير إلى مجلد الهاتف"
            }
        }
    }

    fun toggleFavorite(track: GeneratedMusicEntity) {
        viewModelScope.launch { localRepo.toggleFavoriteMusic(track.id, track.isFavorite) }
    }

    fun renameTrack(id: String, newTitle: String) {
        viewModelScope.launch { localRepo.renameGeneratedMusic(id, newTitle) }
    }

    fun deleteTrack(track: GeneratedMusicEntity) {
        viewModelScope.launch {
            localRepo.deleteGeneratedMusic(track)
            if (_selectedTrack.value?.id == track.id) _selectedTrack.value = null
            _statusMessage.value = "تم حذف المقطع الموسيقي"
        }
    }

    fun decodeWaveform(waveformJson: String): List<Float> {
        return runCatching { json.decodeFromString<List<Float>>(waveformJson) }.getOrDefault(emptyList())
    }
}
