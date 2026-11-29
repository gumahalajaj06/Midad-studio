package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.example.core.MidadMediaUtils
import com.example.data.local.GeneratedMusicEntity
import com.example.designsystem.EmeraldPrimaryButton
import com.example.designsystem.GlassCard
import com.example.designsystem.GoldAccentBadge
import com.example.designsystem.ProSliderControl
import com.example.music.MusicAudioFormat
import com.example.music.MusicCatalog
import com.example.music.MusicGenerationRequest
import com.example.music.MusicGenerationUiState
import com.example.music.MusicInstrument
import com.example.music.MusicMood
import com.example.music.MusicProviderType
import com.example.music.MusicStyleCategory
import com.example.music.MusicStylePreset
import com.example.music.MusicTempoTier
import com.example.music.MusicUsageContext
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.viewmodel.AiMusicViewModel
import com.example.viewmodel.StudioViewModel
import kotlinx.coroutines.delay
import java.io.File

@OptIn(UnstableApi::class)
@Composable
fun AiMusicStudioScreen(
    musicVm: AiMusicViewModel,
    studioVm: StudioViewModel,
    onOpenVideoEditor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs by musicVm.prefsState.collectAsStateWithLifecycle()
    val uiState by musicVm.uiState.collectAsStateWithLifecycle()
    val capabilities by musicVm.capabilities.collectAsStateWithLifecycle()
    val selectedTrack by musicVm.selectedTrack.collectAsStateWithLifecycle()
    val libraryTracks by musicVm.libraryTracks.collectAsStateWithLifecycle()
    val statusMsg by musicVm.statusMessage.collectAsStateWithLifecycle()

    var activeSubTab by remember { mutableIntStateOf(0) }
    var showProviderDialog by remember { mutableStateOf(false) }

    // Text-to-Music form state
    var promptText by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(MusicStyleCategory.ARABIC) }
    var selectedStyle by remember { mutableStateOf<MusicStylePreset>(MusicCatalog.arabicStyles.first()) }
    var selectedMood by remember { mutableStateOf(MusicMood.CALM) }
    var selectedTempo by remember { mutableStateOf(MusicTempoTier.MEDIUM) }
    var bpm by remember { mutableFloatStateOf(96f) }
    var durationSec by remember { mutableIntStateOf(30) }
    var selectedUsage by remember { mutableStateOf(MusicUsageContext.VIDEO) }
    var selectedInstruments by remember { mutableStateOf(setOf(MusicInstrument.OUD, MusicInstrument.VIOLIN)) }
    var instrumentalOnly by remember { mutableStateOf(true) }
    var negativePrompt by remember { mutableStateOf("") }
    var densityLevel by remember { mutableFloatStateOf(0.6f) }
    var energyLevel by remember { mutableFloatStateOf(0.65f) }
    var fadeInMs by remember { mutableLongStateOf(500L) }
    var fadeOutMs by remember { mutableLongStateOf(1200L) }
    var loopable by remember { mutableStateOf(false) }
    var variationsCount by remember { mutableIntStateOf(1) }
    var showAdvanced by remember { mutableStateOf(false) }

    // Pro Audio Preview Player
    val exoPlayer = remember(context) { ExoPlayer.Builder(context).build() }
    var isPlaying by remember { mutableStateOf(false) }
    var currentPosMs by remember { mutableLongStateOf(0L) }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(selectedTrack?.id, selectedTrack?.localFilePath) {
        val track = selectedTrack
        if (track != null && File(track.localFilePath).exists()) {
            runCatching {
                exoPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(File(track.localFilePath))))
                exoPlayer.prepare()
                currentPosMs = 0L
            }
        } else {
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            isPlaying = false
        }
    }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            delay(80L)
        }
    }

    val activeFormat = enumValues<MusicAudioFormat>().firstOrNull { it.id == prefs.musicAudioFormat } ?: MusicAudioFormat.MP3
    val currentRequest = MusicGenerationRequest(
        userPrompt = promptText,
        style = selectedStyle,
        mood = selectedMood,
        tempoTier = selectedTempo,
        bpm = bpm.toInt(),
        durationSec = durationSec.coerceIn(capabilities.minDurationSec, capabilities.maxDurationSec),
        usageContext = selectedUsage,
        instruments = selectedInstruments,
        instrumentalOnly = instrumentalOnly,
        negativePrompt = negativePrompt,
        densityLevel = densityLevel,
        energyLevel = energyLevel,
        fadeInMs = fadeInMs,
        fadeOutMs = fadeOutMs,
        loopable = loopable,
        variationsCount = variationsCount,
        format = activeFormat
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Studio Hero Header
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = ChampagneGold.copy(alpha = 0.55f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.MusicNote, contentDescription = null, tint = ChampagneGold)
                            Spacer(Modifier.width(8.dp))
                            Text("AI MUSIC STUDIO", style = MaterialTheme.typography.titleLarge, color = ChampagneGold)
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "«حوّل فكرتك إلى موسيقى تسمعها.»",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            GoldAccentBadge(musicVm.resolveProviderType(prefs.musicProviderId).displayNameEn)
                            GoldAccentBadge(
                                if (prefs.musicBackendUrl.isBlank()) "غير مرتبط بالخادم" else "متصل بالخادم"
                            )
                        }
                    }
                    IconButton(
                        onClick = { showProviderDialog = true },
                        modifier = Modifier.testTag("music_provider_settings_btn")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "إعدادات مزود الموسيقى", tint = ChampagneGold)
                    }
                }
            }
        }

        // Status Feedback Banner
        if (statusMsg != null) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = EmeraldPrimary) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(statusMsg!!, color = EmeraldPrimary, modifier = Modifier.weight(1f))
                        IconButton(onClick = { musicVm.clearStatusMessage() }) {
                            Icon(Icons.Default.Close, contentDescription = "إغلاق")
                        }
                    }
                }
            }
        }

        // 2. Generation State Banner (Refining / Generating / Unconfigured / Failed)
        when (val st = uiState) {
            is MusicGenerationUiState.RefiningPrompt -> item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = EmeraldPrimary) {
                    Text(st.stageAr, style = MaterialTheme.typography.titleMedium, color = EmeraldPrimary)
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = EmeraldPrimary)
                }
            }
            is MusicGenerationUiState.Generating -> item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = EmeraldPrimary) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(st.stageAr, style = MaterialTheme.typography.titleMedium, color = EmeraldPrimary, modifier = Modifier.weight(1f))
                        TextButton(onClick = { musicVm.cancelGeneration() }) {
                            Text("إلغاء", color = ErrorCrimson)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { st.progress.coerceIn(0.05f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                        color = EmeraldPrimary
                    )
                }
            }
            is MusicGenerationUiState.Unconfigured -> item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = ChampagneGold) {
                    Text("يتطلب ربط خادم توليد الموسيقى الآمن", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                    Spacer(Modifier.height(4.dp))
                    Text(st.reasonAr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showProviderDialog = true },
                        modifier = Modifier.testTag("music_open_setup_from_banner")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("إعداد رابط الخادم والمزود")
                    }
                }
            }
            is MusicGenerationUiState.Failed -> item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = ErrorCrimson) {
                    Text("تعذر توليد الموسيقى", style = MaterialTheme.typography.titleMedium, color = ErrorCrimson)
                    Spacer(Modifier.height(4.dp))
                    Text(st.errorMessageAr, style = MaterialTheme.typography.bodyMedium)
                    if (st.canRetry) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { musicVm.generateMusic(currentRequest) }) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("إعادة المحاولة")
                        }
                    }
                }
            }
            else -> Unit
        }

        // 3. Embedded Pro Audio Preview Player + Waveform
        val activeTrack = selectedTrack ?: libraryTracks.firstOrNull()
        if (activeTrack != null) {
            item {
                ProMusicWaveformPlayerCard(
                    track = activeTrack,
                    waveform = remember(activeTrack.id, activeTrack.waveformJson) {
                        musicVm.decodeWaveform(activeTrack.waveformJson).ifEmpty { List(48) { 0.45f } }
                    },
                    isPlaying = isPlaying,
                    currentPosMs = currentPosMs,
                    onTogglePlay = {
                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                    },
                    onSeekMs = { pos ->
                        currentPosMs = pos
                        exoPlayer.seekTo(pos)
                    },
                    onSaveToFolder = { musicVm.saveTrackToMidadMusicFolder(activeTrack) },
                    onAddToTimeline = {
                        studioVm.addGeneratedMusicToTimeline(activeTrack, loopToMatchProject = loopable)
                        onOpenVideoEditor()
                    }
                )
            }
        }

        // 4. Studio Mode Sub-Tabs
        item {
            val subTabs = listOf(
                "توليد نصي (Text-to-Music)",
                "فيديو/صور & Jingle",
                "تعديل ذكي & Beat Sync",
                "المكتبة (${libraryTracks.size})"
            )
            ScrollableTabRow(selectedTabIndex = activeSubTab, edgePadding = 0.dp) {
                subTabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = activeSubTab == idx,
                        onClick = { activeSubTab = idx },
                        text = { Text(label, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.testTag("music_subtab_$idx")
                    )
                }
            }
        }

        when (activeSubTab) {
            0 -> item {
                TextToMusicComposerSection(
                    promptText = promptText,
                    onPromptChange = { promptText = it },
                    selectedCategory = selectedCategory,
                    onCategoryChange = { cat ->
                        selectedCategory = cat
                        val list = when (cat) {
                            MusicStyleCategory.ARABIC -> MusicCatalog.arabicStyles
                            MusicStyleCategory.TURKISH -> MusicCatalog.turkishStyles
                            MusicStyleCategory.GLOBAL -> MusicCatalog.globalStyles
                        }
                        selectedStyle = list.first()
                        bpm = selectedStyle.defaultBpm.toFloat()
                        selectedInstruments = selectedStyle.suggestedInstruments.toSet()
                    },
                    selectedStyle = selectedStyle,
                    onStyleChange = { st ->
                        selectedStyle = st
                        bpm = st.defaultBpm.toFloat()
                        selectedInstruments = st.suggestedInstruments.toSet()
                    },
                    selectedMood = selectedMood,
                    onMoodChange = { selectedMood = it },
                    selectedTempo = selectedTempo,
                    onTempoChange = { t ->
                        selectedTempo = t
                        bpm = ((t.bpmRange.first + t.bpmRange.last) / 2).toFloat()
                    },
                    bpm = bpm,
                    onBpmChange = { bpm = it },
                    durationSec = durationSec,
                    onDurationChange = { durationSec = it },
                    maxDurationSec = capabilities.maxDurationSec,
                    selectedUsage = selectedUsage,
                    onUsageChange = { selectedUsage = it },
                    selectedInstruments = selectedInstruments,
                    onToggleInstrument = { inst ->
                        selectedInstruments = if (inst in selectedInstruments) selectedInstruments - inst else selectedInstruments + inst
                    },
                    showAdvanced = showAdvanced,
                    onToggleAdvanced = { showAdvanced = !showAdvanced },
                    negativePrompt = negativePrompt,
                    onNegativePromptChange = { negativePrompt = it },
                    densityLevel = densityLevel,
                    onDensityChange = { densityLevel = it },
                    energyLevel = energyLevel,
                    onEnergyChange = { energyLevel = it },
                    instrumentalOnly = instrumentalOnly,
                    onInstrumentalOnlyChange = { instrumentalOnly = it },
                    supportsVocals = capabilities.supportsVocals,
                    supportsNegativePrompt = capabilities.supportsNegativePrompt,
                    supportsVariations = capabilities.supportsVariations,
                    fadeInMs = fadeInMs,
                    onFadeInChange = { fadeInMs = it },
                    fadeOutMs = fadeOutMs,
                    onFadeOutChange = { fadeOutMs = it },
                    loopable = loopable,
                    onLoopableChange = { loopable = it },
                    variationsCount = variationsCount,
                    onVariationsChange = { variationsCount = it },
                    isGenerating = uiState is MusicGenerationUiState.Generating || uiState is MusicGenerationUiState.RefiningPrompt,
                    licenseSummary = capabilities.licenseSummaryAr,
                    onGenerate = { musicVm.generateMusic(currentRequest) }
                )
            }

            1 -> item {
                MediaAndJingleMusicTab(
                    musicVm = musicVm,
                    studioVm = studioVm,
                    baseRequest = currentRequest,
                    onApplyRecommendation = { analysis ->
                        promptText = analysis.generatedPrompt
                        selectedStyle = MusicCatalog.findStyleById(analysis.suggestedStyleId)
                        selectedMood = analysis.suggestedMood
                        bpm = analysis.suggestedBpm.toFloat()
                        energyLevel = analysis.suggestedEnergy
                        durationSec = analysis.suggestedDurationSec
                    },
                    onGenerateNow = { req -> musicVm.generateMusic(req) }
                )
            }

            2 -> item {
                SmartMusicEditAndBeatSyncTab(
                    musicVm = musicVm,
                    studioVm = studioVm,
                    selectedTrack = activeTrack,
                    capabilities = capabilities,
                    onOpenVideoEditor = onOpenVideoEditor
                )
            }

            3 -> item {
                MusicLibraryAndProviderTab(
                    musicVm = musicVm,
                    studioVm = studioVm,
                    tracks = libraryTracks,
                    selectedTrackId = activeTrack?.id,
                    onOpenProviderDialog = { showProviderDialog = true },
                    onOpenVideoEditor = onOpenVideoEditor
                )
            }
        }
    }

    if (showProviderDialog) {
        MusicProviderSettingsDialog(
            currentUrl = prefs.musicBackendUrl,
            currentProvider = musicVm.resolveProviderType(prefs.musicProviderId),
            currentFormat = activeFormat,
            onDismiss = { showProviderDialog = false },
            onSave = { url, prov, fmt ->
                musicVm.saveProviderSettings(url, prov, fmt)
                showProviderDialog = false
            }
        )
    }
}

@Composable
private fun ProMusicWaveformPlayerCard(
    track: GeneratedMusicEntity,
    waveform: List<Float>,
    isPlaying: Boolean,
    currentPosMs: Long,
    onTogglePlay: () -> Unit,
    onSeekMs: (Long) -> Unit,
    onSaveToFolder: () -> Unit,
    onAddToTimeline: () -> Unit
) {
    val dur = track.durationMs.coerceAtLeast(1000L)
    val playFraction = (currentPosMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = EmeraldPrimary.copy(alpha = 0.6f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(track.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${track.styleLabelAr} • ${track.moodLabelAr} • ${track.bpm} BPM • ${track.format}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChampagneGold
                )
            }
            IconButton(
                onClick = onTogglePlay,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(EmeraldPrimary)
                    .testTag("music_player_play_pause")
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = "تشغيل أو إيقاف المعاينة",
                    tint = ObsidianBlack
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        // Interactive Live Waveform Visualizer
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianBlack.copy(alpha = 0.7f))
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            val count = waveform.size.coerceAtLeast(1)
            val step = size.width / count
            waveform.forEachIndexed { idx, amp ->
                val frac = idx.toFloat() / count.toFloat()
                val active = frac <= playFraction
                val barH = (size.height * amp.coerceIn(0.12f, 1f))
                val x = idx * step + step * 0.5f
                drawLine(
                    color = if (active) EmeraldPrimary else ChampagneGold.copy(alpha = 0.4f),
                    start = Offset(x, (size.height - barH) / 2f),
                    end = Offset(x, (size.height + barH) / 2f),
                    strokeWidth = (step * 0.55f).coerceIn(2f, 7f)
                )
            }
        }

        Slider(
            value = currentPosMs.toFloat(),
            onValueChange = { onSeekMs(it.toLong()) },
            valueRange = 0f..dur.toFloat()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(MidadMediaUtils.formatDuration(currentPosMs), style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
            Text(MidadMediaUtils.formatDuration(dur), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onSaveToFolder,
                modifier = Modifier.weight(1f).height(48.dp).testTag("music_save_public_folder")
            ) {
                Icon(Icons.Default.Download, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("حفظ في الهاتف")
            }
            EmeraldPrimaryButton(
                text = "إضافة للفيديو",
                icon = Icons.Default.Add,
                onClick = onAddToTimeline,
                modifier = Modifier.weight(1f),
                testTag = "music_add_to_project"
            )
        }
    }
}

@Composable
private fun TextToMusicComposerSection(
    promptText: String,
    onPromptChange: (String) -> Unit,
    selectedCategory: MusicStyleCategory,
    onCategoryChange: (MusicStyleCategory) -> Unit,
    selectedStyle: MusicStylePreset,
    onStyleChange: (MusicStylePreset) -> Unit,
    selectedMood: MusicMood,
    onMoodChange: (MusicMood) -> Unit,
    selectedTempo: MusicTempoTier,
    onTempoChange: (MusicTempoTier) -> Unit,
    bpm: Float,
    onBpmChange: (Float) -> Unit,
    durationSec: Int,
    onDurationChange: (Int) -> Unit,
    maxDurationSec: Int,
    selectedUsage: MusicUsageContext,
    onUsageChange: (MusicUsageContext) -> Unit,
    selectedInstruments: Set<MusicInstrument>,
    onToggleInstrument: (MusicInstrument) -> Unit,
    showAdvanced: Boolean,
    onToggleAdvanced: () -> Unit,
    negativePrompt: String,
    onNegativePromptChange: (String) -> Unit,
    densityLevel: Float,
    onDensityChange: (Float) -> Unit,
    energyLevel: Float,
    onEnergyChange: (Float) -> Unit,
    instrumentalOnly: Boolean,
    onInstrumentalOnlyChange: (Boolean) -> Unit,
    supportsVocals: Boolean,
    supportsNegativePrompt: Boolean,
    supportsVariations: Boolean,
    fadeInMs: Long,
    onFadeInChange: (Long) -> Unit,
    fadeOutMs: Long,
    onFadeOutChange: (Long) -> Unit,
    loopable: Boolean,
    onLoopableChange: (Boolean) -> Unit,
    variationsCount: Int,
    onVariationsChange: (Int) -> Unit,
    isGenerating: Boolean,
    licenseSummary: String,
    onGenerate: () -> Unit
) {
    val promptExamples = listOf(
        "أنشئ موسيقى تركية حزينة بآلات شرقية وكمان وعود، مناسبة لمشهد سينمائي.",
        "أنشئ موسيقى عربية هادئة بلمسة عود وناي وبيانو.",
        "أنشئ موسيقى حماسية لفيديو رياضي.",
        "أنشئ موسيقى سينمائية درامية لمقدمة فيديو.",
        "أنشئ موسيقى خفيفة للخلفية مناسبة لإعلان منتجات."
    )

    val stylesInCat = when (selectedCategory) {
        MusicStyleCategory.ARABIC -> MusicCatalog.arabicStyles
        MusicStyleCategory.TURKISH -> MusicCatalog.turkishStyles
        MusicStyleCategory.GLOBAL -> MusicCatalog.globalStyles
    }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Text("وصف الموسيقى بالذكاء الاصطناعي", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = promptText,
            onValueChange = onPromptChange,
            label = { Text("اكتب فكرتك بالعربية أو الإنجليزية...") },
            placeholder = { Text("مثال: موسيقى عربية هادئة بلمسة عود وناي لمشهد وثائقي...") },
            minLines = 3,
            maxLines = 5,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("music_prompt_input")
        )
        Spacer(Modifier.height(6.dp))
        Text("أمثلة جاهزة:", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(promptExamples) { ex ->
                FilterChip(
                    selected = promptText == ex,
                    onClick = { onPromptChange(ex) },
                    label = { Text(ex.take(36) + "...", maxLines = 1) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Text("الهوية والنوع الموسيقي (${MusicCatalog.allStyles.size} نوعاً)", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MusicStyleCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { onCategoryChange(cat) },
                    label = { Text(cat.labelAr) }
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(stylesInCat, key = { it.id }) { st ->
                FilterChip(
                    selected = selectedStyle.id == st.id,
                    onClick = { onStyleChange(st) },
                    label = { Text(st.labelAr) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Text("المزاج (Mood)", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(MusicMood.entries) { m ->
                FilterChip(
                    selected = selectedMood == m,
                    onClick = { onMoodChange(m) },
                    label = { Text(m.labelAr) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Text("الإيقاع والسرعة (BPM)", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MusicTempoTier.entries.forEach { t ->
                FilterChip(
                    selected = selectedTempo == t,
                    onClick = { onTempoChange(t) },
                    label = { Text(t.labelAr) }
                )
            }
        }
        ProSliderControl("السرعة الدقيقة", bpm, 60f..170f, onBpmChange, "${bpm.toInt()} BPM")

        Spacer(Modifier.height(6.dp))
        Text("مدة المقطع (حتى ${maxDurationSec}s حسب المزود)", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(MusicCatalog.durationPresetsSec.filter { it <= maxDurationSec }) { sec ->
                FilterChip(
                    selected = durationSec == sec,
                    onClick = { onDurationChange(sec) },
                    label = { Text("${sec}ث") }
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Text("استخدام الموسيقى", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(MusicUsageContext.entries) { u ->
                FilterChip(
                    selected = selectedUsage == u,
                    onClick = { onUsageChange(u) },
                    label = { Text(u.labelAr) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Text("الآلات الموسيقية", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(MusicInstrument.entries) { inst ->
                FilterChip(
                    selected = inst in selectedInstruments,
                    onClick = { onToggleInstrument(inst) },
                    label = { Text(inst.labelAr) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onToggleAdvanced)
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Tune, contentDescription = null, tint = ChampagneGold)
                Spacer(Modifier.width(8.dp))
                Text("إعدادات متقدمة (الاستبعادات، الطاقة، التكرار)", style = MaterialTheme.typography.titleMedium)
            }
            Icon(if (showAdvanced) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
        }

        AnimatedVisibility(visible = showAdvanced) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (supportsNegativePrompt) {
                    OutlinedTextField(
                        value = negativePrompt,
                        onValueChange = onNegativePromptChange,
                        label = { Text("الآلات أو الأساليب المستبعدة (Negative)") },
                        placeholder = { Text("مثال: بدون طبول صاخبة، بدون غناء") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                ProSliderControl("كثافة الآلات", densityLevel, 0.1f..1f, onDensityChange, "${(densityLevel * 100).toInt()}%")
                ProSliderControl("مستوى الطاقة", energyLevel, 0.1f..1f, onEnergyChange, "${(energyLevel * 100).toInt()}%")
                ProSliderControl("Fade In", fadeInMs.toFloat(), 0f..3000f, { onFadeInChange(it.toLong()) }, "${fadeInMs} ms")
                ProSliderControl("Fade Out", fadeOutMs.toFloat(), 0f..4000f, { onFadeOutChange(it.toLong()) }, "${fadeOutMs} ms")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (supportsVocals) "موسيقى بدون غناء (Instrumental)" else "موسيقى آلية فقط (المزود الحالي آلي)")
                    Switch(
                        checked = if (supportsVocals) instrumentalOnly else true,
                        enabled = supportsVocals,
                        onCheckedChange = onInstrumentalOnlyChange
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("مقطع قابل للتكرار بسلاسة (Loopable)")
                    Switch(checked = loopable, onCheckedChange = onLoopableChange)
                }
                if (supportsVariations) {
                    Text("عدد النسخ المتنوعة", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1, 2, 3).forEach { count ->
                            FilterChip(
                                selected = variationsCount == count,
                                onClick = { onVariationsChange(count) },
                                label = { Text("$count") }
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(licenseSummary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))

        EmeraldPrimaryButton(
            text = if (isGenerating) "جاري التوليد..." else "توليد الموسيقى بالذكاء الاصطناعي",
            icon = Icons.Default.AutoAwesome,
            onClick = { if (!isGenerating) onGenerate() },
            enabled = !isGenerating && (promptText.isNotBlank() || selectedInstruments.isNotEmpty()),
            modifier = Modifier.fillMaxWidth(),
            testTag = "generate_ai_music_button"
        )
    }
}

@Composable
fun MusicProviderSettingsDialog(
    currentUrl: String,
    currentProvider: MusicProviderType,
    currentFormat: MusicAudioFormat,
    onDismiss: () -> Unit,
    onSave: (String, MusicProviderType, MusicAudioFormat) -> Unit
) {
    var urlInput by remember { mutableStateOf(currentUrl) }
    var selectedProvider by remember { mutableStateOf(currentProvider) }
    var selectedFormat by remember { mutableStateOf(currentFormat) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إعدادات مزود توليد الموسيقى الآمن") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "للحفاظ على أمان المفاتيح ومنع تضمينها في التطبيق، يتصل مِداد بخادم الـ Backend Proxy الآمن الذي يربط ElevenLabs أو Stability Audio.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("رابط الخادم (Backend Proxy URL)") },
                    placeholder = { Text("https://your-music-proxy.run.app") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("music_backend_url_input")
                )
                Text("مزود التوليد:", style = MaterialTheme.typography.labelLarge)
                MusicProviderType.entries.forEach { p ->
                    FilterChip(
                        selected = selectedProvider == p,
                        onClick = { selectedProvider = p },
                        label = { Text("${p.displayNameEn} (${p.officialEndpointHint})") }
                    )
                }
                Text("صيغة الصوت الافتراضية:", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MusicAudioFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = selectedFormat == fmt,
                            onClick = { selectedFormat = fmt },
                            label = { Text(fmt.id) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            EmeraldPrimaryButton(
                text = "حفظ",
                onClick = { onSave(urlInput, selectedProvider, selectedFormat) },
                testTag = "save_music_provider_settings"
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
