package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.example.core.MidadMediaUtils
import com.example.designsystem.EmeraldPrimaryButton
import com.example.designsystem.GlassCard
import com.example.designsystem.GoldAccentBadge
import com.example.editor.AutoEditMode
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorCrimson
import com.example.viewmodel.AiStudioViewModel
import com.example.viewmodel.BeatSyncIntensity
import com.example.viewmodel.PhotoEditorViewModel
import com.example.viewmodel.StudioViewModel

@OptIn(UnstableApi::class)
@Composable
fun AiStudioLabScreen(
    aiVm: AiStudioViewModel,
    studioVm: StudioViewModel,
    photoVm: PhotoEditorViewModel,
    onOpenPhotoEditor: () -> Unit,
    onOpenVideoEditor: () -> Unit
) {
    val prefs by aiVm.prefsState.collectAsStateWithLifecycle()
    val messages by aiVm.messages.collectAsStateWithLifecycle()
    val isBusy by aiVm.isBusy.collectAsStateWithLifecycle()
    val storyboard by aiVm.scriptStoryboard.collectAsStateWithLifecycle()
    val generatedSubs by aiVm.generatedSubtitles.collectAsStateWithLifecycle()
    val generatedBmp by aiVm.generatedBitmap.collectAsStateWithLifecycle()
    val colorSuggestion by aiVm.aiColorSuggestion.collectAsStateWithLifecycle()
    val errorMsg by aiVm.errorMessage.collectAsStateWithLifecycle()
    val project by studioVm.currentProject.collectAsStateWithLifecycle()
    val previewFrame by studioVm.previewFrameBitmap.collectAsStateWithLifecycle()

    var tabIndex by remember { mutableIntStateOf(0) }
    var assistantInput by remember { mutableStateOf("") }
    var scriptTopic by remember { mutableStateOf("") }
    var subtitleTranscript by remember { mutableStateOf("") }
    var subtitleTargetLang by remember { mutableStateOf("العربية") }
    var imagePrompt by remember { mutableStateOf("") }
    var landscapeThumb by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!prefs.aiCloudConsentAccepted) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = ChampagneGold) {
                    Text("إفصاح الذكاء الاصطناعي السحابي (Firebase AI Logic)", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "عند استخدام أدوات AI Studio يتم إرسال النصوص أو الصورة المختارة إلى Gemini AI لمعالجتها بأمان دون الحاجة لإدخال أي مفتاح API يدوياً.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    EmeraldPrimaryButton(
                        text = "موافق — تفعيل أدوات AI Studio",
                        icon = Icons.Default.Check,
                        onClick = { aiVm.acceptAiCloudConsent() },
                        testTag = "ai_accept_consent_button"
                    )
                }
            }
            return@LazyColumn
        }

        item {
            TabRow(selectedTabIndex = tabIndex) {
                Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("المساعد") })
                Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("السيناريو") })
                Tab(selected = tabIndex == 2, onClick = { tabIndex = 2 }, text = { Text("الترجمة") })
                Tab(selected = tabIndex == 3, onClick = { tabIndex = 3 }, text = { Text("الصور والألوان") })
            }
        }

        if (isBusy) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = EmeraldPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text("يعمل Gemini AI على تنفيذ طلبك...", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        if (errorMsg != null) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = ErrorCrimson) {
                    Text(errorMsg!!, color = ErrorCrimson)
                }
            }
        }

        when (tabIndex) {
            0 -> {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("مساعد المونتاج السينمائي (Streaming)", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = assistantInput,
                            onValueChange = { assistantInput = it },
                            label = { Text("اسأل عن أفكار ريلز، تصحيح الألوان، أو ترتيب المشاهد") },
                            modifier = Modifier.fillMaxWidth().testTag("ai_chat_input")
                        )
                        Spacer(Modifier.height(8.dp))
                        EmeraldPrimaryButton(
                            text = "إرسال إلى المساعد",
                            icon = Icons.Default.Send,
                            enabled = !isBusy,
                            onClick = {
                                aiVm.sendAssistantPrompt(assistantInput)
                                assistantInput = ""
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "ai_chat_send_button"
                        )
                    }
                }
                items(messages, key = { it.id }) { msg ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = if (msg.isUser) ChampagneGold.copy(alpha = 0.5f) else EmeraldPrimary.copy(alpha = 0.5f)
                    ) {
                        Text(if (msg.isUser) "أنت" else "Midad AI", style = MaterialTheme.typography.labelSmall, color = if (msg.isUser) ChampagneGold else EmeraldPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            1 -> {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("مولّد السيناريو و Storyboard (JSON)", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = scriptTopic,
                            onValueChange = { scriptTopic = it },
                            label = { Text("موضوع الفيديو (مثلاً: مراجعة كاميرا أو قصة نجاح)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        EmeraldPrimaryButton(
                            text = "توليد السيناريو والمشاهد",
                            icon = Icons.Default.AutoAwesome,
                            enabled = !isBusy,
                            onClick = { aiVm.generateScript(scriptTopic, "Reels & YouTube Shorts", "Arabic") },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "ai_generate_script_button"
                        )
                    }
                }
                storyboard?.let { sb ->
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = ChampagneGold) {
                            Text(sb.title, style = MaterialTheme.typography.titleLarge, color = ChampagneGold)
                            Text("Hook: ${sb.hook}", style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(8.dp))
                            sb.scenes.forEach { s ->
                                Text("• مشهد ${s.sceneNumber} (${s.durationSeconds}s): ${s.voiceoverText}", style = MaterialTheme.typography.bodyMedium)
                                Text("  التصوير: ${s.visualPrompt} • انتقال: ${s.suggestedTransition}", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                                Spacer(Modifier.height(4.dp))
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("وصف النشر: ${sb.socialCaption}", style = MaterialTheme.typography.bodyMedium)
                            Text(sb.hashtags.joinToString(" "), style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                        }
                    }
                }
            }

            2 -> {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("توليد وترجمة الترجمة الزمنية (Subtitles)", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = subtitleTranscript,
                            onValueChange = { subtitleTranscript = it },
                            label = { Text("أدخل النص أو التعليق الصوتي لتقسيمه زمنياً وترجمته") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("العربية", "English", "Français", "Türkçe")) { lang ->
                                FilterChip(selected = subtitleTargetLang == lang, onClick = { subtitleTargetLang = lang }, label = { Text(lang) })
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        EmeraldPrimaryButton(
                            text = "توليد وترجمة السطور",
                            enabled = !isBusy,
                            onClick = { aiVm.generateSubtitles(subtitleTranscript, subtitleTargetLang, project.totalDurationMs) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                if (generatedSubs.isNotEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            generatedSubs.forEach { s ->
                                Text("[${s.startMs / 1000.0}s - ${s.endMs / 1000.0}s] ${s.text}", style = MaterialTheme.typography.bodyMedium)
                                Text("→ ${s.translatedText}", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                                Spacer(Modifier.height(4.dp))
                            }
                            Spacer(Modifier.height(8.dp))
                            EmeraldPrimaryButton(
                                text = "تطبيق الترجمة على المشروع الحالي",
                                onClick = {
                                    studioVm.applySubtitles(generatedSubs)
                                    onOpenVideoEditor()
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            3 -> {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("توليد صور مصغرة وخلفيات (Nano Banana 2.1)", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = imagePrompt,
                            onValueChange = { imagePrompt = it },
                            label = { Text("وصف الصورة المصغرة أو الخلفية السينمائية") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                            FilterChip(selected = landscapeThumb, onClick = { landscapeThumb = true }, label = { Text("16:9 YouTube") })
                            FilterChip(selected = !landscapeThumb, onClick = { landscapeThumb = false }, label = { Text("1:1 مربع") })
                        }
                        EmeraldPrimaryButton(
                            text = "توليد الصورة بالذكاء الاصطناعي",
                            icon = Icons.Default.AutoAwesome,
                            enabled = !isBusy,
                            onClick = { aiVm.generateThumbnailOrArtwork(imagePrompt, landscapeThumb) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "ai_generate_image_button"
                        )
                        generatedBmp?.let { bmp ->
                            Spacer(Modifier.height(10.dp))
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "AI Generated Thumbnail",
                                modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(14.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    photoVm.setBitmapDirect(bmp)
                                    onOpenPhotoEditor()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("فتح الصورة في محرر الصور للتعديل والتصدير")
                            }
                        }
                    }
                }

                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("مستشار الألوان البصري (Vision Frame Advisor)", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = {
                                val bmp = previewFrame
                                if (bmp != null) aiVm.analyzeFrameColor(bmp, "Cinematic Golden Emerald")
                                else studioVm.showMessage("افتح مشروع فيديو يحتوي لقطة واحدة على الأقل أولاً")
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("تحليل إطار المشروع الحالي واقتراح تصحيح لوني")
                        }
                        colorSuggestion?.let { (settings, rationale) ->
                            Spacer(Modifier.height(8.dp))
                            Text(rationale, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(6.dp))
                            EmeraldPrimaryButton(
                                text = "تطبيق ألوان AI (${settings.presetName})",
                                onClick = {
                                    studioVm.applyColorPreset(settings)
                                    onOpenVideoEditor()
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun SmartAutoEditLabScreen(
    studioVm: StudioViewModel,
    onOpenVideoEditor: () -> Unit
) {
    val plan by studioVm.autoEditPlan.collectAsStateWithLifecycle()
    val isAnalyzing by studioVm.isAnalyzing.collectAsStateWithLifecycle()

    var selectedVideos by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var selectedMusic by remember { mutableStateOf<Uri?>(null) }
    var selectedMode by remember { mutableStateOf(AutoEditMode.CINEMATIC) }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(12)) { uris ->
        if (uris.isNotEmpty()) selectedVideos = uris
    }
    val musicPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        selectedMusic = uri
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("1. اختيار اللقطات والموسيقى", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                        modifier = Modifier.weight(1f).testTag("auto_edit_pick_videos")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("الفيديوهات (${selectedVideos.size})")
                    }
                    OutlinedButton(
                        onClick = { musicPicker.launch("audio/*") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Audiotrack, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(if (selectedMusic == null) "موسيقى (اختياري)" else "تم اختيار الصوت")
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("2. نمط المونتاج (7 أنماط ذكية)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AutoEditMode.entries) { mode ->
                        FilterChip(selected = selectedMode == mode, onClick = { selectedMode = mode }, label = { Text(mode.labelAr) })
                    }
                }
                Spacer(Modifier.height(10.dp))
                EmeraldPrimaryButton(
                    text = if (isAnalyzing) "جاري تحليل المشاهد والنبض..." else "تحليل اللقطات وبناء الخطة",
                    icon = Icons.Default.AutoFixHigh,
                    enabled = !isAnalyzing,
                    onClick = { studioVm.runSmartAutoEditAnalysis(selectedVideos, selectedMusic, selectedMode) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "auto_edit_analyze_button"
                )
            }
        }

        plan?.let { p ->
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = ChampagneGold) {
                    Text("خطة المونتاج الذكي • ${p.mode.labelAr}", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                    Text("الإيقاع المكتشف: ${p.estimatedBpm} BPM • اللون المقترح: ${p.recommendedColorPreset.presetName}", style = MaterialTheme.typography.bodyMedium)
                }
            }
            items(p.decisions, key = { it.uriString }) { d ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = d.keepInTimeline,
                            onCheckedChange = { studioVm.toggleAutoEditClipKeep(d.uriString) }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(d.displayName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "الجودة ${(d.qualityScore * 100).toInt()}% • ${MidadMediaUtils.formatDuration(d.recommendedStartMs)} → ${MidadMediaUtils.formatDuration(d.recommendedEndMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPrimary
                            )
                            Text(d.reasonAr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            item {
                EmeraldPrimaryButton(
                    text = "إنشاء مشروع Timeline قابل للتعديل",
                    onClick = {
                        if (studioVm.applySmartAutoEditPlanToNewProject() != null) {
                            onOpenVideoEditor()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "auto_edit_apply_button"
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun BeatSyncLabScreen(
    studioVm: StudioViewModel,
    onOpenVideoEditor: () -> Unit
) {
    val project by studioVm.currentProject.collectAsStateWithLifecycle()
    val playheadMs by studioVm.playheadMs.collectAsStateWithLifecycle()
    val isAnalyzing by studioVm.isAnalyzing.collectAsStateWithLifecycle()
    var selectedIntensity by remember { mutableStateOf(BeatSyncIntensity.NORMAL) }
    var createCopy by remember { mutableStateOf(true) }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) studioVm.addAudioUriToTimeline(uri)
    }

    val firstAudio = project.audioClips.firstOrNull()
    val beats = project.beatMarkersMs

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("محرر الإيقاع والموجة الصوتية", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (firstAudio != null) "${firstAudio.title} • ${beats.size} نبضة إيقاع" else "اختر ملفاً صوتياً لاكتشاف النبض BPM",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChampagneGold
                        )
                    }
                    OutlinedButton(onClick = { audioPicker.launch("audio/*") }, modifier = Modifier.testTag("beat_pick_audio")) {
                        Icon(Icons.Default.Audiotrack, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("اختيار صوت")
                    }
                }

                if (isAnalyzing) {
                    Spacer(Modifier.height(8.dp))
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = EmeraldPrimary)
                }

                Spacer(Modifier.height(12.dp))
                // Real Waveform + Beat Markers Canvas
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF090B0D))
                ) {
                    val samples = firstAudio?.waveformSamples.orEmpty().ifEmpty { List(60) { 0.25f } }
                    val stepW = size.width / samples.size
                    samples.forEachIndexed { idx, amp ->
                        val x = idx * stepW + stepW * 0.5f
                        val h = size.height * amp * 0.85f
                        drawLine(
                            color = EmeraldPrimary,
                            start = Offset(x, (size.height - h) / 2f),
                            end = Offset(x, (size.height + h) / 2f),
                            strokeWidth = (stepW * 0.55f).coerceAtLeast(2f)
                        )
                    }
                    val total = project.totalDurationMs.coerceAtLeast(1000L).toFloat()
                    beats.forEach { bMs ->
                        val bx = ((bMs / total) * size.width).coerceIn(0f, size.width)
                        drawLine(
                            color = ChampagneGold,
                            start = Offset(bx, 0f),
                            end = Offset(bx, size.height),
                            strokeWidth = 3f
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { studioVm.addBeatMarkerAtPlayhead() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("إضافة نبضة يدوياً")
                    }
                    OutlinedButton(
                        onClick = { studioVm.removeNearestBeatMarker(playheadMs) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("حذف أقرب نبضة")
                    }
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("أوضاع التزامن الخمسة", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BeatSyncIntensity.entries) { mode ->
                        FilterChip(selected = selectedIntensity == mode, onClick = { selectedIntensity = mode }, label = { Text(mode.labelAr) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
                    Checkbox(checked = createCopy, onCheckedChange = { createCopy = it })
                    Text("حفظ كنسخة مشروع جديدة (Non-destructive)", style = MaterialTheme.typography.bodyMedium)
                }
                EmeraldPrimaryButton(
                    text = "تنفيذ التزامن مع النبض",
                    icon = Icons.Default.GraphicEq,
                    onClick = {
                        studioVm.applyBeatSyncToProject(selectedIntensity, createCopy)
                        onOpenVideoEditor()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "beat_sync_apply_button"
                )
            }
        }
    }
}
