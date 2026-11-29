package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.example.core.MidadMediaUtils
import com.example.data.local.GeneratedMusicEntity
import com.example.designsystem.EmeraldPrimaryButton
import com.example.designsystem.GlassCard
import com.example.designsystem.GoldAccentBadge
import com.example.music.JingleCategory
import com.example.music.MediaMusicAnalysisResult
import com.example.music.MusicCatalog
import com.example.music.MusicEditOperation
import com.example.music.MusicGenerationRequest
import com.example.music.MusicMood
import com.example.music.MusicProviderCapabilities
import com.example.music.MusicStyleCategory
import com.example.music.MusicUsageContext
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorCrimson
import com.example.viewmodel.AiMusicViewModel
import com.example.viewmodel.BeatSyncIntensity
import com.example.viewmodel.StudioViewModel

@OptIn(UnstableApi::class)
@Composable
fun MediaAndJingleMusicTab(
    musicVm: AiMusicViewModel,
    studioVm: StudioViewModel,
    baseRequest: MusicGenerationRequest,
    onApplyRecommendation: (MediaMusicAnalysisResult) -> Unit,
    onGenerateNow: (MusicGenerationRequest) -> Unit
) {
    val prefs by musicVm.prefsState.collectAsStateWithLifecycle()
    val currentProject by studioVm.currentProject.collectAsStateWithLifecycle()
    val mediaAnalysis by musicVm.mediaAnalysis.collectAsStateWithLifecycle()
    val isAnalyzing by musicVm.isAnalyzingMedia.collectAsStateWithLifecycle()
    val contextUris by musicVm.contextMediaUris.collectAsStateWithLifecycle()
    val contextLabel by musicVm.contextMediaLabel.collectAsStateWithLifecycle()

    var userNotes by remember { mutableStateOf("") }
    var showConsentDialog by remember { mutableStateOf(false) }
    var pendingAnalyzeUris by remember { mutableStateOf<List<Uri>>(emptyList()) }

    // Jingle state
    var selectedJingle by remember { mutableStateOf(JingleCategory.CHANNEL_INTRO) }
    var brandName by remember { mutableStateOf("") }
    var brandDesc by remember { mutableStateOf("") }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(5)) { uris ->
        if (uris.isNotEmpty()) {
            musicVm.setContextMediaForAnalysis(uris, "${uris.size} فيديو مختار")
            if (prefs.aiCloudConsentAccepted) {
                musicVm.analyzeMediaUrisForMusic(uris, userNotes)
            } else {
                pendingAnalyzeUris = uris
                showConsentDialog = true
            }
        }
    }

    val photosPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(8)) { uris ->
        if (uris.isNotEmpty()) {
            musicVm.setContextMediaForAnalysis(uris, "${uris.size} صورة مختارة")
            if (prefs.aiCloudConsentAccepted) {
                musicVm.analyzeMediaUrisForMusic(uris, userNotes)
            } else {
                pendingAnalyzeUris = uris
                showConsentDialog = true
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. AI Music for Video & Photos
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text("توليد موسيقى مخصصة للفيديو أو الصور", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "يحلل الذكاء الاصطناعي المشهد الفعلي (الإضاءة، الألوان، سرعة الحركة، والمدة) ويقترح الموسيقى والإيقاع الأنسب.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = userNotes,
                onValueChange = { userNotes = it },
                label = { Text("ملاحظاتك الإضافية على المشهد (اختياري)") },
                placeholder = { Text("مثال: ركّز على اللحظة الأخيرة بأجواء ملهمة") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    },
                    modifier = Modifier.weight(1f).testTag("music_for_video_picker")
                ) {
                    Icon(Icons.Default.Movie, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("توليد موسيقى للفيديو")
                }
                OutlinedButton(
                    onClick = {
                        photosPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f).testTag("music_for_photos_picker")
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("توليد موسيقى للصور")
                }
            }

            if (currentProject.videoClips.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        val projectUris = currentProject.videoClips.map { Uri.parse(it.uriString) }
                        musicVm.setContextMediaForAnalysis(projectUris, "مشروع: ${currentProject.title}")
                        if (prefs.aiCloudConsentAccepted) {
                            musicVm.analyzeMediaUrisForMusic(
                                projectUris,
                                userNotes,
                                targetDurationSec = (currentProject.totalDurationMs / 1000L).toInt().coerceIn(10, 120)
                            )
                        } else {
                            pendingAnalyzeUris = projectUris
                            showConsentDialog = true
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("music_analyze_open_project")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = ChampagneGold)
                    Spacer(Modifier.width(6.dp))
                    Text("تحليل المشروع المفتوح الآن (${currentProject.title})")
                }
            }

            if (contextLabel != null) {
                Spacer(Modifier.height(6.dp))
                Text("الوسائط النشطة: $contextLabel", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
            }

            if (isAnalyzing) {
                Spacer(Modifier.height(8.dp))
                Text("جاري استخراج إطارات المعاينة وتحليلها بالذكاء البصري...", color = EmeraldPrimary)
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = EmeraldPrimary)
            }

            mediaAnalysis?.let { res ->
                Spacer(Modifier.height(10.dp))
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = EmeraldPrimary) {
                    Text("نتيجة التحليل الذكي للمشهد:", style = MaterialTheme.typography.titleMedium, color = EmeraldPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text("نوع المحتوى: ${res.contentType} • المزاج: ${res.sceneMood}", style = MaterialTheme.typography.bodyMedium)
                    Text("الألوان والحركة: ${res.visualToneSummary} • ${res.motionPace}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "التوصية: ${MusicCatalog.findStyleById(res.suggestedStyleId).labelAr} • ${res.suggestedBpm} BPM • ${res.suggestedDurationSec}ث",
                        style = MaterialTheme.typography.labelLarge,
                        color = ChampagneGold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(res.rationaleAr, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    EmeraldPrimaryButton(
                        text = "توليد الموسيقى المقترحة للمشهد",
                        icon = Icons.Default.AutoAwesome,
                        onClick = {
                            onApplyRecommendation(res)
                            val recommendedStyle = MusicCatalog.findStyleById(res.suggestedStyleId)
                            onGenerateNow(
                                baseRequest.copy(
                                    userPrompt = res.generatedPrompt,
                                    style = recommendedStyle,
                                    mood = res.suggestedMood,
                                    bpm = res.suggestedBpm,
                                    energyLevel = res.suggestedEnergy,
                                    durationSec = res.suggestedDurationSec,
                                    usageContext = if (contextUris.size > 1) MusicUsageContext.PHOTOS else MusicUsageContext.VIDEO
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "generate_from_visual_analysis"
                    )
                }
            }
        }

        // 2. AI Jingle & Intro Generator
        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = ChampagneGold.copy(alpha = 0.5f)) {
            Text("مولّد الجينجل والمقدمات (AI Jingle & Intro)", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(JingleCategory.entries) { cat ->
                    FilterChip(
                        selected = selectedJingle == cat,
                        onClick = { selectedJingle = cat },
                        label = { Text("${cat.labelAr} (${cat.recommendedSec}ث)") }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = brandName,
                onValueChange = { brandName = it },
                label = { Text("اسم العلامة / القناة") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = brandDesc,
                onValueChange = { brandDesc = it },
                label = { Text("وصف النشاط أو الطابع الصوتي المطلوب") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            EmeraldPrimaryButton(
                text = "توليد ${selectedJingle.labelAr}",
                icon = Icons.Default.AutoAwesome,
                onClick = {
                    val prompt = buildString {
                        append("Create a ${selectedJingle.labelEn} (${selectedJingle.promptSpec}). ")
                        if (brandName.isNotBlank()) append("Brand name: $brandName. ")
                        if (brandDesc.isNotBlank()) append("Character: $brandDesc.")
                    }
                    onGenerateNow(
                        baseRequest.copy(
                            userPrompt = prompt,
                            durationSec = selectedJingle.recommendedSec,
                            usageContext = MusicUsageContext.INTRO,
                            isJingleMode = true,
                            jingleCategory = selectedJingle,
                            brandName = brandName,
                            brandDescription = brandDesc
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "generate_jingle_button"
            )
        }
    }

    if (showConsentDialog) {
        AlertDialog(
            onDismissRequest = { showConsentDialog = false },
            title = { Text("موافقة الخصوصية للتحليل البصري") },
            text = {
                Text("لتحليل الفيديو أو الصور واقتراح موسيقى مناسبة، سيتم إرسال إطارات مصغّرة من الوسائط إلى خدمة Gemini AI السحابية. هل توافق؟")
            },
            confirmButton = {
                EmeraldPrimaryButton(
                    text = "أوافق وأبدأ التحليل",
                    onClick = {
                        showConsentDialog = false
                        musicVm.acceptAiConsent()
                        if (pendingAnalyzeUris.isNotEmpty()) {
                            musicVm.analyzeMediaUrisForMusic(pendingAnalyzeUris, userNotes)
                        }
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showConsentDialog = false }) { Text("إلغاء") }
            }
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
fun SmartMusicEditAndBeatSyncTab(
    musicVm: AiMusicViewModel,
    studioVm: StudioViewModel,
    selectedTrack: GeneratedMusicEntity?,
    capabilities: MusicProviderCapabilities,
    onOpenVideoEditor: () -> Unit
) {
    var targetMood by remember { mutableStateOf(MusicMood.UPLIFTING) }
    var targetBpmText by remember { mutableStateOf("120") }
    var inpaintNote by remember { mutableStateOf("") }
    var selectedBeatIntensity by remember { mutableStateOf(BeatSyncIntensity.NORMAL) }
    val currentProject by studioVm.currentProject.collectAsStateWithLifecycle()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Provider-Capability-Gated Smart Music Edits
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text("التعديل الذكي على المقطع الموسيقي", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            if (selectedTrack == null) {
                Text("اختر مقطعاً موسيقياً من المكتبة أو أنشئ مقطعاً جديداً أولاً لتفعيل أدوات التعديل الذكي.")
            } else {
                Text("المقطع المحدد: ${selectedTrack.title}", color = ChampagneGold, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MusicMood.entries) { m ->
                        FilterChip(selected = targetMood == m, onClick = { targetMood = m }, label = { Text(m.labelAr) })
                    }
                }
                OutlinedTextField(
                    value = targetBpmText,
                    onValueChange = { targetBpmText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("الإيقاع المستهدف (BPM) لتغيير السرعة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = inpaintNote,
                    onValueChange = { inpaintNote = it },
                    label = { Text("ملاحظة إعادة توليد مقطع محدد (Inpaint)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))

                MusicEditOperation.entries.chunked(2).forEach { rowOps ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                        rowOps.forEach { op ->
                            val supported = op.isSupportedBy(capabilities)
                            OutlinedButton(
                                onClick = {
                                    musicVm.editExistingTrack(
                                        source = selectedTrack,
                                        operation = op,
                                        newMood = targetMood,
                                        newBpm = targetBpmText.toIntOrNull(),
                                        segmentNote = inpaintNote
                                    )
                                },
                                enabled = supported,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    if (supported) op.labelAr else "${op.labelAr} (غير مدعوم بالمزود)",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. AI Beat Sync Direct Connector
        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = EmeraldPrimary.copy(alpha = 0.5f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.GraphicEq, contentDescription = null, tint = EmeraldPrimary)
                Spacer(Modifier.width(8.dp))
                Text("التكامل مع المونتاج والإيقاع (AI Beat Sync)", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "أضف الموسيقى المولّدة لمسار الصوت في «${currentProject.title}» واستخرج نبضات الإيقاع (${currentProject.beatMarkersMs.size} نبضة حالياً) لمزامنة القص والانتقالات تلقائياً.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(BeatSyncIntensity.entries) { intensity ->
                    FilterChip(
                        selected = selectedBeatIntensity == intensity,
                        onClick = { selectedBeatIntensity = intensity },
                        label = { Text(intensity.labelAr) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        if (selectedTrack != null) {
                            studioVm.addGeneratedMusicToTimeline(selectedTrack, loopToMatchProject = true)
                        }
                    },
                    enabled = selectedTrack != null,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("إدراج + كشف النبض")
                }
                EmeraldPrimaryButton(
                    text = "تطبيق Beat Sync",
                    onClick = {
                        studioVm.applyBeatSyncToProject(selectedBeatIntensity, createNewCopy = true)
                        onOpenVideoEditor()
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "music_apply_beat_sync"
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun MusicLibraryAndProviderTab(
    musicVm: AiMusicViewModel,
    studioVm: StudioViewModel,
    tracks: List<GeneratedMusicEntity>,
    selectedTrackId: String?,
    onOpenProviderDialog: () -> Unit,
    onOpenVideoEditor: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var filterMode by remember { mutableIntStateOf(0) } // 0=All, 1=Favorites, 2=Arabic, 3=Turkish, 4=Global
    var renameTarget by remember { mutableStateOf<GeneratedMusicEntity?>(null) }
    var renameText by remember { mutableStateOf("") }

    val filtered = remember(tracks, search, filterMode) {
        tracks.filter { t ->
            val matchQuery = search.isBlank() ||
                t.title.contains(search, ignoreCase = true) ||
                t.prompt.contains(search, ignoreCase = true) ||
                t.styleLabelAr.contains(search, ignoreCase = true)
            val styleCat = MusicCatalog.findStyleById(t.styleId).category
            val matchFilter = when (filterMode) {
                1 -> t.isFavorite
                2 -> styleCat == MusicStyleCategory.ARABIC
                3 -> styleCat == MusicStyleCategory.TURKISH
                4 -> styleCat == MusicStyleCategory.GLOBAL
                else -> true
            }
            matchQuery && matchFilter
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("مكتبة الموسيقى المولّدة", style = MaterialTheme.typography.titleMedium)
                    Text("تُحفظ محلياً وتُصدر إلى مجلد Music/Midad Studio", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                }
                OutlinedButton(onClick = onOpenProviderDialog) {
                    Icon(Icons.Default.Settings, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("المزود")
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("ابحث في مقطوعاتك...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val filters = listOf("الكل", "المفضلة", "عربي", "تركي", "عالمي")
                filters.forEachIndexed { idx, label ->
                    item {
                        FilterChip(
                            selected = filterMode == idx,
                            onClick = { filterMode = idx },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("لا توجد مقاطع موسيقية مطابقة في المكتبة بعد.")
            }
        } else {
            filtered.forEach { item ->
                val isSelected = item.id == selectedTrackId
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (isSelected) EmeraldPrimary else ChampagneGold.copy(alpha = 0.25f),
                    onClick = { musicVm.selectTrack(item) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${item.styleLabelAr} • ${item.moodLabelAr} • ${MidadMediaUtils.formatDuration(item.durationMs)} • ${item.bpm} BPM",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold
                            )
                            Text(item.licenseSummary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row {
                            IconButton(onClick = { musicVm.selectTrack(item) }) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "معاينة", tint = EmeraldPrimary)
                            }
                            IconButton(onClick = { musicVm.toggleFavorite(item) }) {
                                Icon(
                                    if (item.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "تفضيل",
                                    tint = if (item.isFavorite) ChampagneGold else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = {
                            renameTarget = item
                            renameText = item.title
                        }) {
                            Icon(Icons.Default.Edit, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("تسمية")
                        }
                        OutlinedButton(onClick = { musicVm.saveTrackToMidadMusicFolder(item) }) {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("تصدير")
                        }
                        OutlinedButton(onClick = {
                            studioVm.addGeneratedMusicToTimeline(item)
                            onOpenVideoEditor()
                        }) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("للفيديو")
                        }
                        IconButton(onClick = { musicVm.deleteTrack(item) }) {
                            Icon(Icons.Default.Delete, contentDescription = "حذف", tint = ErrorCrimson)
                        }
                    }
                }
            }
        }
    }

    if (renameTarget != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("إعادة تسمية المقطع الموسيقي") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("الاسم الجديد") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                EmeraldPrimaryButton(
                    text = "حفظ",
                    onClick = {
                        musicVm.renameTrack(renameTarget!!.id, renameText)
                        renameTarget = null
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("إلغاء") }
            }
        )
    }
}
