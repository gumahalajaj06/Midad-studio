package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.example.audio.AudioAnalysisEngine
import com.example.audio.VoiceoverRecorder
import com.example.core.AppPreferences
import com.example.core.DeviceMediaCapabilities
import com.example.core.MidadMediaUtils
import com.example.data.local.ExportHistoryEntity
import com.example.data.local.GeneratedMusicEntity
import com.example.data.local.LocalProjectRepository
import com.example.data.local.TypographyPresetEntity
import com.example.data.local.UserTemplateEntity
import com.example.domain.AspectRatioOption
import com.example.domain.AudioClipItem
import com.example.domain.BlendModeType
import com.example.domain.ColorGradingSettings
import com.example.domain.EasingType
import com.example.domain.ExportJobStatus
import com.example.domain.ExportRequestConfig
import com.example.domain.KeyframePoint
import com.example.domain.MidadProject
import com.example.domain.ProjectType
import com.example.domain.StickerOverlayItem
import com.example.domain.SubtitleItem
import com.example.domain.TextAnimationPreset
import com.example.domain.TextOverlayItem
import com.example.domain.TransitionType
import com.example.domain.VideoClipItem
import com.example.domain.VideoEffectType
import com.example.editor.AutoEditMode
import com.example.editor.SmartAutoEditEngine
import com.example.editor.SmartAutoEditPlan
import com.example.export.MidadExportEngine
import com.example.filters.ColorLabEngine
import com.example.filters.CubeLut3D
import com.example.filters.CubeLutParser
import com.example.fonts.FontCatalogRepository
import com.example.fonts.StudioFontItem
import com.example.templates.StudioTemplateItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.abs

enum class BeatSyncIntensity(val labelAr: String, val labelEn: String, val stepStride: Int) {
    SLOW("بطيء سينمائي", "Slow", 4),
    NORMAL("متوسط متوازن", "Normal", 2),
    FAST("سريع حركي", "Fast", 1),
    CINEMATIC("سينمائي درامي", "Cinematic", 3),
    DYNAMIC("تلقائي ديناميكي", "Dynamic", 2)
}

@UnstableApi
class StudioViewModel(
    private val appContext: Context,
    private val localRepo: LocalProjectRepository,
    val preferences: AppPreferences,
    val fontCatalog: FontCatalogRepository,
    val exportEngine: MidadExportEngine
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val voiceRecorder = VoiceoverRecorder(appContext)

    val prefsState = preferences.stateFlow.stateIn(viewModelScope, SharingStarted.Eagerly, com.example.core.StudioPreferencesState())
    val activeProjects = localRepo.activeProjects.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val archivedProjects = localRepo.archivedProjects.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val exportHistory = localRepo.exportHistory.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val favoriteFontIds = localRepo.favoriteFontIds.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())
    val customFonts = localRepo.customFonts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val colorPresets = localRepo.colorPresets.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val typographyPresets = localRepo.typographyPresets.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val userTemplates = localRepo.userTemplates.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val downloadedAssets = localRepo.downloadedAssets.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val exportStatus: StateFlow<ExportJobStatus> = exportEngine.status

    private val _currentProject = MutableStateFlow(createBlankProject("مشروع مِداد الجديد", ProjectType.VIDEO))
    val currentProject: StateFlow<MidadProject> = _currentProject.asStateFlow()

    private val _selectedVideoClipId = MutableStateFlow<String?>(null)
    val selectedVideoClipId: StateFlow<String?> = _selectedVideoClipId.asStateFlow()

    private val _selectedAudioClipId = MutableStateFlow<String?>(null)
    val selectedAudioClipId: StateFlow<String?> = _selectedAudioClipId.asStateFlow()

    private val _selectedTextId = MutableStateFlow<String?>(null)
    val selectedTextId: StateFlow<String?> = _selectedTextId.asStateFlow()

    private val _playheadMs = MutableStateFlow(0L)
    val playheadMs: StateFlow<Long> = _playheadMs.asStateFlow()

    private val _activeLut = MutableStateFlow<CubeLut3D?>(null)
    val activeLut: StateFlow<CubeLut3D?> = _activeLut.asStateFlow()

    private val _previewFrameBitmap = MutableStateFlow<Bitmap?>(null)
    val previewFrameBitmap: StateFlow<Bitmap?> = _previewFrameBitmap.asStateFlow()

    private val _autoEditPlan = MutableStateFlow<SmartAutoEditPlan?>(null)
    val autoEditPlan: StateFlow<SmartAutoEditPlan?> = _autoEditPlan.asStateFlow()

    private val _isAnalyzing = MutableStateFlow(false)
    val isAnalyzing: StateFlow<Boolean> = _isAnalyzing.asStateFlow()

    private val _isRecordingVoice = MutableStateFlow(false)
    val isRecordingVoice: StateFlow<Boolean> = _isRecordingVoice.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _deviceCapabilities = MutableStateFlow(MidadMediaUtils.probeDeviceCapabilities(appContext))
    val deviceCapabilities: StateFlow<DeviceMediaCapabilities> = _deviceCapabilities.asStateFlow()

    private val undoStack = ArrayDeque<MidadProject>()
    private val redoStack = ArrayDeque<MidadProject>()
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()
    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private var autoSaveJob: Job? = null

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun refreshCapabilities() {
        _deviceCapabilities.value = MidadMediaUtils.probeDeviceCapabilities(appContext)
    }

    fun createBlankProject(
        title: String,
        type: ProjectType = ProjectType.VIDEO,
        aspectRatio: AspectRatioOption = AspectRatioOption.PORTRAIT_9_16
    ): MidadProject {
        return MidadProject(
            id = UUID.randomUUID().toString().take(12),
            title = title,
            type = type,
            aspectRatio = aspectRatio
        )
    }

    fun startNewProject(
        title: String,
        type: ProjectType,
        aspectRatio: AspectRatioOption = AspectRatioOption.PORTRAIT_9_16
    ) {
        undoStack.clear()
        redoStack.clear()
        syncUndoFlags()
        val p = createBlankProject(title, type, aspectRatio)
        _currentProject.value = p
        _selectedVideoClipId.value = null
        _selectedAudioClipId.value = null
        _selectedTextId.value = null
        _playheadMs.value = 0L
        _previewFrameBitmap.value = null
        viewModelScope.launch { localRepo.saveProject(p) }
    }

    fun openProject(project: MidadProject) {
        undoStack.clear()
        redoStack.clear()
        syncUndoFlags()
        _currentProject.value = project
        _selectedVideoClipId.value = project.videoClips.firstOrNull()?.id
        _selectedAudioClipId.value = project.audioClips.firstOrNull()?.id
        _selectedTextId.value = project.textOverlays.firstOrNull()?.id
        _playheadMs.value = 0L
        refreshPreviewFrame()
    }

    fun openTemplate(template: StudioTemplateItem) {
        val project = template.instantiateProject()
        openProject(project)
        viewModelScope.launch { localRepo.saveProject(project) }
    }

    fun duplicateProject(project: MidadProject) {
        viewModelScope.launch {
            localRepo.duplicateProject(project)
            _statusMessage.value = "تم تكرار المشروع: ${project.title}"
        }
    }

    fun archiveProject(projectId: String, archived: Boolean) {
        viewModelScope.launch {
            localRepo.archiveProject(projectId, archived)
            _statusMessage.value = if (archived) "تمت أرشفة المشروع" else "تمت استعادة المشروع"
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            localRepo.deleteProject(projectId)
            _statusMessage.value = "تم حذف المشروع نهائياً"
        }
    }

    fun deleteExportRecord(id: String, path: String) {
        viewModelScope.launch {
            runCatching { File(path).delete() }
            localRepo.deleteExport(id)
            _statusMessage.value = "تم حذف ملف التصدير"
        }
    }

    private fun updateProject(recordUndo: Boolean = true, transform: (MidadProject) -> MidadProject) {
        val prev = _currentProject.value
        val next = transform(prev).copy(updatedAtMs = System.currentTimeMillis())
        if (next == prev) return
        if (recordUndo) {
            if (undoStack.size >= 35) undoStack.removeFirst()
            undoStack.addLast(prev)
            redoStack.clear()
            syncUndoFlags()
        }
        _currentProject.value = next
        scheduleAutoSave(next)
    }

    private fun scheduleAutoSave(project: MidadProject) {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(450L)
            if (prefsState.value.autoSaveEnabled) {
                localRepo.saveProject(project)
            }
        }
    }

    fun saveNow() {
        viewModelScope.launch {
            localRepo.saveProject(_currentProject.value)
            _statusMessage.value = "تم حفظ المشروع في قاعدة البيانات المحلية"
        }
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_currentProject.value)
        _currentProject.value = prev
        syncUndoFlags()
        scheduleAutoSave(prev)
        refreshPreviewFrame()
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_currentProject.value)
        _currentProject.value = next
        syncUndoFlags()
        scheduleAutoSave(next)
        refreshPreviewFrame()
    }

    private fun syncUndoFlags() {
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
    }

    fun setPlayhead(ms: Long) {
        _playheadMs.value = ms.coerceIn(0L, _currentProject.value.totalDurationMs.coerceAtLeast(1000L))
    }

    fun renameProject(newTitle: String) {
        if (newTitle.isBlank()) return
        updateProject { it.copy(title = newTitle.trim()) }
    }

    fun setAspectRatio(ratio: AspectRatioOption) {
        updateProject { it.copy(aspectRatio = ratio) }
    }

    fun selectVideoClip(id: String?) { _selectedVideoClipId.value = id }
    fun selectAudioClip(id: String?) { _selectedAudioClipId.value = id }
    fun selectTextOverlay(id: String?) { _selectedTextId.value = id }

    fun addMediaUrisToTimeline(uris: List<Uri>, trackIndex: Int = 0) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val probed = withContext(Dispatchers.IO) {
                uris.map { uri ->
                    runCatching {
                        appContext.contentResolver.takePersistableUriPermission(
                            uri,
                            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                    MidadMediaUtils.probeMediaUri(appContext, uri)
                }
            }
            updateProject { project ->
                var cursor = project.videoClips.filter { it.trackIndex == trackIndex }
                    .maxOfOrNull { it.timelineStartMs + it.effectiveDurationMs } ?: 0L
                val newClips = probed.map { info ->
                    val isImg = info.mimeType.startsWith("image/")
                    val clip = VideoClipItem(
                        id = UUID.randomUUID().toString().take(8),
                        uriString = info.uriString,
                        displayName = info.displayName,
                        trackIndex = trackIndex,
                        isImage = isImg,
                        sourceDurationMs = info.durationMs,
                        trimStartMs = 0L,
                        trimEndMs = info.durationMs,
                        timelineStartMs = cursor,
                        scaleX = if (trackIndex == 1) 0.42f else 1f,
                        scaleY = if (trackIndex == 1) 0.42f else 1f,
                        offsetX = if (trackIndex == 1) 0.25f else 0f,
                        offsetY = if (trackIndex == 1) 0.25f else 0f
                    )
                    cursor += clip.effectiveDurationMs
                    clip
                }
                val combined = project.videoClips + newClips
                if (_selectedVideoClipId.value == null && newClips.isNotEmpty()) {
                    _selectedVideoClipId.value = newClips.first().id
                }
                project.copy(videoClips = combined)
            }
            refreshPreviewFrame()
        }
    }

    fun relinkMissingClipUri(clipId: String, newUri: Uri) {
        viewModelScope.launch {
            val info = withContext(Dispatchers.IO) { MidadMediaUtils.probeMediaUri(appContext, newUri) }
            updateProject { p ->
                p.copy(
                    videoClips = p.videoClips.map { c ->
                        if (c.id == clipId) c.copy(uriString = info.uriString, displayName = info.displayName, sourceDurationMs = info.durationMs) else c
                    }
                )
            }
            _statusMessage.value = "تم إعادة ربط الوسائط بنجاح"
            refreshPreviewFrame()
        }
    }

    fun isUriAccessible(uriString: String): Boolean {
        return try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") {
                File(uri.path.orEmpty()).exists()
            } else {
                appContext.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
            }
        } catch (_: Exception) {
            false
        }
    }

    fun updateSelectedVideoClip(transform: (VideoClipItem) -> VideoClipItem) {
        val targetId = _selectedVideoClipId.value ?: _currentProject.value.videoClips.firstOrNull()?.id ?: return
        updateProject { project ->
            project.copy(
                videoClips = project.videoClips.map { if (it.id == targetId) transform(it) else it }
            )
        }
    }

    fun splitSelectedVideoClipAtPlayhead() {
        val targetId = _selectedVideoClipId.value ?: _currentProject.value.videoClips.firstOrNull()?.id ?: return
        val playMs = _playheadMs.value
        updateProject { project ->
            val target = project.videoClips.firstOrNull { it.id == targetId } ?: return@updateProject project
            val relTimelineMs = playMs - target.timelineStartMs
            val splitSourceOffset = if (relTimelineMs in 300L..(target.effectiveDurationMs - 300L)) {
                (relTimelineMs * target.speed).toLong()
            } else {
                (target.trimEndMs - target.trimStartMs) / 2L
            }
            val splitSourcePoint = (target.trimStartMs + splitSourceOffset).coerceIn(target.trimStartMs + 250L, target.trimEndMs - 250L)
            if (splitSourcePoint <= target.trimStartMs || splitSourcePoint >= target.trimEndMs) return@updateProject project

            val firstHalf = target.copy(trimEndMs = splitSourcePoint)
            val secondHalf = target.copy(
                id = UUID.randomUUID().toString().take(8),
                trimStartMs = splitSourcePoint,
                timelineStartMs = target.timelineStartMs + firstHalf.effectiveDurationMs
            )
            val updated = project.videoClips.flatMap { if (it.id == targetId) listOf(firstHalf, secondHalf) else listOf(it) }
            project.copy(videoClips = updated)
        }
        _statusMessage.value = "تم تقسيم المقطع عند موضع التشغيل"
    }

    fun duplicateSelectedVideoClip() {
        val targetId = _selectedVideoClipId.value ?: return
        updateProject { project ->
            val target = project.videoClips.firstOrNull { it.id == targetId } ?: return@updateProject project
            val copy = target.copy(
                id = UUID.randomUUID().toString().take(8),
                timelineStartMs = target.timelineStartMs + target.effectiveDurationMs
            )
            project.copy(videoClips = project.videoClips + copy)
        }
    }

    fun deleteSelectedVideoClip() {
        val targetId = _selectedVideoClipId.value ?: return
        updateProject { project ->
            val remaining = project.videoClips.filterNot { it.id == targetId }
            _selectedVideoClipId.value = remaining.firstOrNull()?.id
            project.copy(videoClips = remaining)
        }
        refreshPreviewFrame()
    }

    fun moveSelectedClipOrder(delta: Int) {
        val targetId = _selectedVideoClipId.value ?: return
        updateProject { project ->
            val list = project.videoClips.toMutableList()
            val idx = list.indexOfFirst { it.id == targetId }
            val newIdx = (idx + delta).coerceIn(0, list.lastIndex.coerceAtLeast(0))
            if (idx >= 0 && idx != newIdx) {
                val item = list.removeAt(idx)
                list.add(newIdx, item)
                var cursor = 0L
                val reTimed = list.map { c ->
                    if (c.trackIndex == 0) {
                        val updated = c.copy(timelineStartMs = cursor)
                        cursor += updated.effectiveDurationMs
                        updated
                    } else c
                }
                project.copy(videoClips = reTimed)
            } else project
        }
    }

    fun addFreezeFrameFromPlayhead() {
        val targetId = _selectedVideoClipId.value ?: _currentProject.value.videoClips.firstOrNull()?.id ?: return
        updateProject { project ->
            val target = project.videoClips.firstOrNull { it.id == targetId } ?: return@updateProject project
            val freeze = target.copy(
                id = UUID.randomUUID().toString().take(8),
                displayName = "${target.displayName} (تجميد)",
                isFreezeFrame = true,
                speed = 1f,
                trimStartMs = (_playheadMs.value - target.timelineStartMs).coerceIn(0L, target.sourceDurationMs - 500L),
                trimEndMs = ((_playheadMs.value - target.timelineStartMs) + 2500L).coerceAtMost(target.sourceDurationMs),
                timelineStartMs = target.timelineStartMs + target.effectiveDurationMs
            )
            project.copy(videoClips = project.videoClips + freeze)
        }
        _statusMessage.value = "تم إضافة إطار مجمد لمدة 2.5 ثانية"
    }

    fun addKeyframeToSelectedClip(
        posX: Float,
        posY: Float,
        scale: Float,
        rotationDeg: Float,
        opacity: Float,
        easing: EasingType
    ) {
        val targetId = _selectedVideoClipId.value ?: return
        updateProject { project ->
            val clips = project.videoClips.map { clip ->
                if (clip.id == targetId) {
                    val relTime = (_playheadMs.value - clip.timelineStartMs).coerceIn(0L, clip.effectiveDurationMs)
                    val kf = KeyframePoint(
                        id = UUID.randomUUID().toString().take(6),
                        timeMs = relTime,
                        posX = posX,
                        posY = posY,
                        scale = scale,
                        rotationDeg = rotationDeg,
                        opacity = opacity,
                        easing = easing
                    )
                    val merged = (clip.keyframes.filterNot { abs(it.timeMs - relTime) < 120L } + kf).sortedBy { it.timeMs }
                    clip.copy(keyframes = merged)
                } else clip
            }
            project.copy(videoClips = clips)
        }
        _statusMessage.value = "تم تثبيت Keyframe عند ${MidadMediaUtils.formatDuration(_playheadMs.value)}"
    }

    fun toggleTrackLock(trackIndex: Int) {
        updateProject { p ->
            p.copy(trackStates = p.trackStates.map { if (it.trackIndex == trackIndex) it.copy(locked = !it.locked) else it })
        }
    }

    fun toggleTrackHidden(trackIndex: Int) {
        updateProject { p ->
            p.copy(trackStates = p.trackStates.map { if (it.trackIndex == trackIndex) it.copy(hidden = !it.hidden) else it })
        }
    }

    fun toggleTrackMuted(trackIndex: Int) {
        updateProject { p ->
            p.copy(trackStates = p.trackStates.map { if (it.trackIndex == trackIndex) it.copy(muted = !it.muted) else it })
        }
    }

    // --- Audio Studio & Beat Sync ---
    fun addAudioUriToTimeline(uri: Uri) {
        viewModelScope.launch {
            _isAnalyzing.value = true
            runCatching {
                appContext.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val info = withContext(Dispatchers.IO) { MidadMediaUtils.probeMediaUri(appContext, uri) }
            val analysis = AudioAnalysisEngine.analyzeAudioUri(appContext, uri)
            val clip = AudioClipItem(
                id = UUID.randomUUID().toString().take(8),
                uriString = info.uriString,
                title = info.displayName,
                sourceDurationMs = info.durationMs,
                trimStartMs = 0L,
                trimEndMs = info.durationMs,
                timelineStartMs = 0L,
                waveformSamples = analysis.waveform,
                beatTimestampsMs = analysis.beatTimestampsMs
            )
            updateProject { p ->
                p.copy(
                    audioClips = p.audioClips + clip,
                    beatMarkersMs = if (analysis.beatTimestampsMs.isNotEmpty()) analysis.beatTimestampsMs else p.beatMarkersMs
                )
            }
            _selectedAudioClipId.value = clip.id
            _isAnalyzing.value = false
            _statusMessage.value = "تم تحليل الصوت (${analysis.estimatedBpm} BPM • ${analysis.beatTimestampsMs.size} نبضة)"
        }
    }

    fun updateSelectedAudioClip(transform: (AudioClipItem) -> AudioClipItem) {
        val targetId = _selectedAudioClipId.value ?: _currentProject.value.audioClips.firstOrNull()?.id ?: return
        updateProject { p ->
            p.copy(audioClips = p.audioClips.map { if (it.id == targetId) transform(it) else it })
        }
    }

    fun addGeneratedMusicToTimeline(music: GeneratedMusicEntity, loopToMatchProject: Boolean = false) {
        val audioFile = File(music.localFilePath)
        if (!audioFile.exists()) {
            _statusMessage.value = "ملف الموسيقى غير موجود على الجهاز"
            return
        }
        viewModelScope.launch {
            val uri = Uri.fromFile(audioFile)
            val analysis = AudioAnalysisEngine.analyzeAudioUri(appContext, uri)
            val durMs = if (analysis.durationMs > 500L) analysis.durationMs else music.durationMs.coerceAtLeast(3000L)
            val clip = AudioClipItem(
                id = UUID.randomUUID().toString().take(8),
                uriString = uri.toString(),
                title = music.title,
                sourceDurationMs = durMs,
                trimStartMs = 0L,
                trimEndMs = durMs,
                timelineStartMs = 0L,
                fadeInMs = 500L,
                fadeOutMs = 1200L,
                waveformSamples = analysis.waveform,
                beatTimestampsMs = analysis.beatTimestampsMs,
                loopEnabled = loopToMatchProject,
                musicTrackId = music.id
            )
            val projId = _currentProject.value.id
            updateProject { p ->
                p.copy(
                    audioClips = p.audioClips + clip,
                    beatMarkersMs = if (analysis.beatTimestampsMs.isNotEmpty()) analysis.beatTimestampsMs else p.beatMarkersMs
                )
            }
            _selectedAudioClipId.value = clip.id
            localRepo.linkMusicToProject(music.id, projId)
            _statusMessage.value = "تمت إضافة «${music.title}» إلى مسار الصوت (${analysis.estimatedBpm} BPM)"
        }
    }

    fun splitSelectedAudioClipAtPlayhead() {
        val targetId = _selectedAudioClipId.value ?: _currentProject.value.audioClips.firstOrNull()?.id ?: return
        val playMs = _playheadMs.value
        updateProject { project ->
            val target = project.audioClips.firstOrNull { it.id == targetId } ?: return@updateProject project
            val clipDur = (target.trimEndMs - target.trimStartMs).coerceAtLeast(1000L)
            val relMs = playMs - target.timelineStartMs
            val splitOffset = if (relMs in 400L..(clipDur - 400L)) relMs else clipDur / 2L
            val splitPoint = (target.trimStartMs + splitOffset).coerceIn(target.trimStartMs + 300L, target.trimEndMs - 300L)
            if (splitPoint <= target.trimStartMs || splitPoint >= target.trimEndMs) return@updateProject project

            val first = target.copy(trimEndMs = splitPoint)
            val second = target.copy(
                id = UUID.randomUUID().toString().take(8),
                trimStartMs = splitPoint,
                timelineStartMs = target.timelineStartMs + (splitPoint - target.trimStartMs)
            )
            project.copy(audioClips = project.audioClips.flatMap { if (it.id == targetId) listOf(first, second) else listOf(it) })
        }
        _statusMessage.value = "تم تقسيم المقطع الصوتي عند موضع التشغيل"
    }

    fun shiftSelectedAudioClip(deltaMs: Long) {
        updateSelectedAudioClip { clip ->
            clip.copy(timelineStartMs = (clip.timelineStartMs + deltaMs).coerceAtLeast(0L))
        }
    }

    fun toggleSelectedAudioLoop() {
        updateSelectedAudioClip { clip -> clip.copy(loopEnabled = !clip.loopEnabled) }
    }

    fun deleteSelectedAudioClip() {
        val targetId = _selectedAudioClipId.value ?: return
        updateProject { p ->
            val remaining = p.audioClips.filterNot { it.id == targetId }
            _selectedAudioClipId.value = remaining.firstOrNull()?.id
            p.copy(audioClips = remaining)
        }
    }

    fun updateAllVideoClipsVolume(volume: Float) {
        updateProject { p ->
            p.copy(videoClips = p.videoClips.map { it.copy(volume = volume.coerceIn(0f, 1.5f), muted = volume <= 0.01f) })
        }
    }

    fun extractAudioFromSelectedVideo() {
        val videoClip = _currentProject.value.videoClips.firstOrNull { it.id == _selectedVideoClipId.value }
            ?: _currentProject.value.videoClips.firstOrNull()
            ?: run {
                _statusMessage.value = "اختر مقطع فيديو أولاً لاستخراج الصوت"
                return
            }
        viewModelScope.launch {
            val outFile = File(MidadMediaUtils.getAudioCacheDir(appContext), "extracted_${System.currentTimeMillis()}.m4a")
            val res = AudioAnalysisEngine.extractAudioFromVideo(appContext, Uri.parse(videoClip.uriString), outFile)
            if (res.isSuccess) {
                addAudioUriToTimeline(Uri.fromFile(outFile))
                _statusMessage.value = "تم استخراج المسار الصوتي بنجاح وإضافته إلى Timeline"
            } else {
                _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "فشل استخراج الصوت"
            }
        }
    }

    fun toggleVoiceRecording() {
        if (_isRecordingVoice.value) {
            val recorded = voiceRecorder.stopRecording()
            _isRecordingVoice.value = false
            if (recorded != null && recorded.exists() && recorded.length() > 0L) {
                addAudioUriToTimeline(Uri.fromFile(recorded))
                _statusMessage.value = "تم تسجيل التعليق الصوتي وإضافته إلى المسار"
            }
        } else {
            val outFile = File(MidadMediaUtils.getAudioCacheDir(appContext), "voiceover_${System.currentTimeMillis()}.m4a")
            val res = voiceRecorder.startRecording(outFile)
            if (res.isSuccess) {
                _isRecordingVoice.value = true
                _statusMessage.value = "بدأ تسجيل التعليق الصوتي..."
            } else {
                _statusMessage.value = "تعذر بدء التسجيل: ${res.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun addBeatMarkerAtPlayhead() {
        val ms = _playheadMs.value
        updateProject { p ->
            val updated = (p.beatMarkersMs + ms).distinct().sorted()
            p.copy(beatMarkersMs = updated)
        }
    }

    fun removeNearestBeatMarker(ms: Long) {
        updateProject { p ->
            val nearest = p.beatMarkersMs.minByOrNull { abs(it - ms) } ?: return@updateProject p
            p.copy(beatMarkersMs = p.beatMarkersMs.filterNot { it == nearest })
        }
    }

    fun applyBeatSyncToProject(intensity: BeatSyncIntensity, createNewCopy: Boolean = true) {
        val source = _currentProject.value
        val beats = source.beatMarkersMs
        if (beats.size < 2 || source.videoClips.isEmpty()) {
            _statusMessage.value = "أضف صوتاً بنبضات إيقاع ومقاطع فيديو أولاً لتنفيذ المزامنة"
            return
        }
        val stridedBeats = beats.filterIndexed { idx, _ -> idx % intensity.stepStride == 0 }
        if (stridedBeats.size < 2) return

        var cursorMs = 0L
        val syncedClips = source.videoClips.mapIndexed { idx, clip ->
            val beatStart = stridedBeats[idx % (stridedBeats.size - 1)]
            val beatEnd = stridedBeats[(idx % (stridedBeats.size - 1)) + 1]
            val targetDur = (beatEnd - beatStart).coerceIn(750L, clip.sourceDurationMs)
            val newEnd = (clip.trimStartMs + targetDur).coerceAtMost(clip.sourceDurationMs)
            val updated = clip.copy(
                trimEndMs = newEnd.coerceAtLeast(clip.trimStartMs + 400L),
                timelineStartMs = cursorMs,
                transitionIn = if (intensity == BeatSyncIntensity.FAST) TransitionType.ZOOM else TransitionType.FLASH
            )
            cursorMs += updated.effectiveDurationMs
            updated
        }

        if (createNewCopy) {
            val newProject = source.copy(
                id = UUID.randomUUID().toString().take(12),
                title = "${source.title} (Beat Sync)",
                videoClips = syncedClips,
                updatedAtMs = System.currentTimeMillis()
            )
            openProject(newProject)
            viewModelScope.launch { localRepo.saveProject(newProject) }
            _statusMessage.value = "تم إنشاء نسخة متزامنة مع الإيقاع دون تعديل المشروع الأصلي"
        } else {
            updateProject { it.copy(videoClips = syncedClips) }
            _statusMessage.value = "تم تطبيق مزامنة الإيقاع على الخط الزمني"
        }
    }

    // --- Smart Auto Edit ---
    fun runSmartAutoEditAnalysis(videoUris: List<Uri>, musicUri: Uri?, mode: AutoEditMode) {
        if (videoUris.isEmpty()) {
            _statusMessage.value = "يرجى اختيار مقطع فيديو واحد على الأقل"
            return
        }
        viewModelScope.launch {
            _isAnalyzing.value = true
            val plan = SmartAutoEditEngine.analyzeClipsAndBuildPlan(appContext, videoUris, musicUri, mode)
            _autoEditPlan.value = plan
            _isAnalyzing.value = false
        }
    }

    fun toggleAutoEditClipKeep(uriString: String) {
        val current = _autoEditPlan.value ?: return
        _autoEditPlan.value = current.copy(
            decisions = current.decisions.map { d ->
                if (d.uriString == uriString) d.copy(keepInTimeline = !d.keepInTimeline) else d
            }
        )
    }

    fun applySmartAutoEditPlanToNewProject(): MidadProject? {
        val plan = _autoEditPlan.value ?: return null
        val project = SmartAutoEditEngine.buildEditableProjectFromPlan(plan)
        openProject(project)
        viewModelScope.launch { localRepo.saveProject(project) }
        _statusMessage.value = "تم إنشاء مشروع المونتاج التلقائي بنجاح"
        return project
    }

    // --- Text, Motion Typography, Stickers & Subtitles ---
    fun addOrUpdateTextOverlay(
        text: String,
        fontId: String,
        fontSizeSp: Float,
        letterSpacingSp: Float,
        colorHex: String,
        outlineColorHex: String,
        glowIntensity: Float,
        animation: TextAnimationPreset,
        posY: Float = 0.78f
    ) {
        if (text.isBlank()) return
        val newOverlay = TextOverlayItem(
            id = UUID.randomUUID().toString().take(8),
            text = text,
            fontId = fontId,
            fontSizeSp = fontSizeSp,
            letterSpacingSp = letterSpacingSp,
            colorHex = colorHex,
            outlineColorHex = outlineColorHex,
            glowIntensity = glowIntensity,
            posY = posY,
            startMs = _playheadMs.value,
            endMs = (_playheadMs.value + 4000L).coerceAtMost(_currentProject.value.totalDurationMs.coerceAtLeast(_playheadMs.value + 4000L)),
            animation = animation,
            isRtl = text.any { it in '\u0600'..'\u06FF' }
        )
        updateProject { p -> p.copy(textOverlays = p.textOverlays + newOverlay) }
        _selectedTextId.value = newOverlay.id
    }

    fun saveTypographyPreset(name: String, item: TextOverlayItem) {
        viewModelScope.launch {
            localRepo.saveTypographyPreset(
                TypographyPresetEntity(
                    id = UUID.randomUUID().toString().take(10),
                    name = name.ifBlank { "نمط نصي" },
                    fontId = item.fontId,
                    animationId = item.animation.id,
                    colorHex = item.colorHex,
                    gradientColorHex = item.gradientColorHex,
                    outlineColorHex = item.outlineColorHex,
                    glowIntensity = item.glowIntensity
                )
            )
            _statusMessage.value = "تم حفظ نمط Motion Typography في المفضلة"
        }
    }

    fun addStickerOverlay(label: String, symbolCode: String) {
        val item = StickerOverlayItem(
            id = UUID.randomUUID().toString().take(8),
            label = label,
            symbolCode = symbolCode,
            startMs = _playheadMs.value,
            endMs = _playheadMs.value + 3500L
        )
        updateProject { p -> p.copy(stickers = p.stickers + item) }
    }

    fun removeTextOverlay(id: String) {
        updateProject { p -> p.copy(textOverlays = p.textOverlays.filterNot { it.id == id }) }
    }

    fun applySubtitles(items: List<SubtitleItem>) {
        updateProject { p -> p.copy(subtitles = items) }
        _statusMessage.value = "تم تطبيق ${items.size} سطر ترجمة على المشروع"
    }

    fun importSrtFromUri(uri: Uri) {
        viewModelScope.launch {
            val content = withContext(Dispatchers.IO) {
                appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }
            if (content.isNullOrBlank()) {
                _statusMessage.value = "تعذر قراءة ملف SRT"
            } else {
                val parsed = com.example.audio.SrtSubtitleCodec.parse(content)
                applySubtitles(parsed)
            }
        }
    }

    fun exportSubtitlesToSrtFile(): Result<File> {
        val subs = _currentProject.value.subtitles
        if (subs.isEmpty()) return Result.failure(IllegalStateException("لا توجد ترجمات لتصديرها"))
        val outFile = File(MidadMediaUtils.getExportsDir(appContext), "${_currentProject.value.title}_subtitles.srt")
        outFile.writeText(com.example.audio.SrtSubtitleCodec.export(subs))
        return Result.success(outFile)
    }

    // --- Color Lab & 3D LUT ---
    fun updateColorGrading(transform: (ColorGradingSettings) -> ColorGradingSettings) {
        updateProject { p -> p.copy(colorGrading = transform(p.colorGrading)) }
    }

    fun applyColorPreset(preset: ColorGradingSettings) {
        updateProject { it.copy(colorGrading = preset) }
    }

    fun saveCustomColorPreset(name: String) {
        viewModelScope.launch {
            localRepo.saveColorPreset(name, _currentProject.value.colorGrading)
            _statusMessage.value = "تم حفظ نمط الألوان: $name"
        }
    }

    fun importCubeLutFromUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                appContext.contentResolver.openInputStream(uri)?.use { CubeLutParser.parse(it) }
            }
            if (result != null) {
                _activeLut.value = result
                val dest = File(MidadMediaUtils.getLutsDir(appContext), "${result.title.replace(" ", "_")}.cube")
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.use { inp ->
                        FileOutputStream(dest).use { out -> inp.copyTo(out) }
                    }
                }
                updateColorGrading { it.copy(cubeLutPath = dest.absolutePath, presetName = result.title) }
                _statusMessage.value = "تم استيراد 3D LUT: ${result.title} (${result.size}³)"
            } else {
                _statusMessage.value = "ملف .cube غير صالح أو غير مدعوم"
            }
        }
    }

    fun exportCurrentColorToCubeFile(): Result<File> {
        val settings = _currentProject.value.colorGrading
        val cubeText = CubeLutParser.exportToCubeString(settings, size = 17)
        val outFile = File(MidadMediaUtils.getLutsDir(appContext), "midad_${System.currentTimeMillis()}.cube")
        outFile.writeText(cubeText)
        _statusMessage.value = "تم تصدير LUT بصيغة .cube: ${outFile.name}"
        return Result.success(outFile)
    }

    fun runSmartAutoColorBalance() {
        val frame = _previewFrameBitmap.value
        if (frame == null) {
            _statusMessage.value = "أضف مقطع فيديو أو صورة للمعاينة أولاً لتحليل الإضاءة"
            return
        }
        val balanced = ColorLabEngine.analyzeBitmapForSmartColor(frame)
        updateColorGrading { balanced }
        _statusMessage.value = "تم ضبط التعريض والتباين وتوازن اللون الأبيض تلقائياً"
    }

    fun matchClipColorWithReference(refImageUri: Uri) {
        val target = _previewFrameBitmap.value ?: run {
            _statusMessage.value = "افتح مقطعاً في المحرر أولاً لمطابقة ألوانه"
            return
        }
        viewModelScope.launch {
            val refBmp = com.example.imageeditor.PhotoEditorEngine.loadBitmapFromUri(appContext, refImageUri, 512)
            if (refBmp != null) {
                val matched = ColorLabEngine.matchClipColors(target, refBmp, _currentProject.value.colorGrading)
                updateColorGrading { matched }
                _statusMessage.value = "تمت مطابقة ألوان المشهد مع اللقطة المرجعية بنجاح"
            } else {
                _statusMessage.value = "تعذر تحميل الصورة المرجعية"
            }
        }
    }

    fun refreshPreviewFrame() {
        val firstClip = _currentProject.value.videoClips.firstOrNull()
        if (firstClip == null) {
            _previewFrameBitmap.value = null
            return
        }
        viewModelScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                val uri = Uri.parse(firstClip.uriString)
                if (firstClip.isImage) {
                    com.example.imageeditor.PhotoEditorEngine.loadBitmapFromUri(appContext, uri, 720)
                } else {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(appContext, uri)
                        retriever.getFrameAtTime(firstClip.trimStartMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    } catch (_: Exception) {
                        null
                    } finally {
                        try { retriever.release() } catch (_: Exception) {}
                    }
                }
            }
            _previewFrameBitmap.value = bmp
        }
    }

    // --- Fonts & Custom Templates ---
    fun toggleFavoriteFont(fontId: String, currentlyFav: Boolean) {
        viewModelScope.launch { localRepo.toggleFavoriteFont(fontId, currentlyFav) }
    }

    fun importCustomFont(uri: Uri, onDone: (Result<StudioFontItem>) -> Unit = {}) {
        viewModelScope.launch {
            val res = fontCatalog.importFontFromUri(uri)
            _statusMessage.value = if (res.isSuccess) {
                "تم استيراد الخط: ${res.getOrNull()?.displayName}"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "فشل استيراد الخط"
            }
            onDone(res)
        }
    }

    fun saveCurrentProjectAsUserTemplate(title: String, category: String, description: String) {
        viewModelScope.launch {
            val payload = json.encodeToString(_currentProject.value)
            localRepo.saveUserTemplate(
                UserTemplateEntity(
                    id = UUID.randomUUID().toString().take(10),
                    title = title.ifBlank { _currentProject.value.title },
                    category = category,
                    aspectRatio = _currentProject.value.aspectRatio.label,
                    description = description,
                    payloadJson = payload
                )
            )
            _statusMessage.value = "تم حفظ القالب المخصص في متجر القوالب"
        }
    }

    fun openUserTemplate(entity: UserTemplateEntity) {
        val decoded = runCatching { json.decodeFromString<MidadProject>(entity.payloadJson) }.getOrNull()
        if (decoded != null) {
            openProject(decoded.copy(id = UUID.randomUUID().toString().take(12), title = entity.title))
        }
    }

    // --- Real Video Export ---
    fun startExport(config: ExportRequestConfig) {
        val project = _currentProject.value
        if (config.backgroundExport) {
            exportEngine.scheduleBackgroundExport(project, config)
            _statusMessage.value = "تمت جدولة التصدير في الخلفية عبر WorkManager"
            return
        }
        viewModelScope.launch {
            val result = exportEngine.exportProject(project, config)
            if (result.isSuccess) {
                val file = result.getOrThrow()
                localRepo.recordExport(
                    ExportHistoryEntity(
                        id = UUID.randomUUID().toString().take(12),
                        projectId = project.id,
                        projectTitle = project.title,
                        outputPath = file.absolutePath,
                        resolution = config.resolution.label,
                        fps = config.fps,
                        codec = config.codec.label,
                        container = config.container.label,
                        fileSizeBytes = file.length(),
                        elapsedMs = (exportStatus.value as? ExportJobStatus.Completed)?.elapsedMs ?: 0L,
                        createdAtMs = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    fun shareExportedFile(path: String, mimeType: String = "video/mp4") {
        MidadMediaUtils.shareFile(appContext, File(path), mimeType, "مشاركة من مِداد ستوديو")
    }

    fun clearTemporaryCache() {
        viewModelScope.launch(Dispatchers.IO) {
            MidadMediaUtils.getAudioCacheDir(appContext).listFiles()?.forEach { it.delete() }
            _statusMessage.value = "تم تنظيف الملفات المؤقتة بنجاح"
        }
    }
}
