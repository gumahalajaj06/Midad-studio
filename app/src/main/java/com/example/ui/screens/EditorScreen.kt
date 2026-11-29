package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.core.MidadMediaUtils
import com.example.designsystem.EmeraldPrimaryButton
import com.example.designsystem.GlassCard
import com.example.domain.AspectRatioOption
import com.example.domain.VideoClipItem
import com.example.effects.VideoGlEffectsFactory
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.viewmodel.StudioViewModel
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun EditorScreen(
    studioVm: StudioViewModel,
    onOpenAiMusicForVideo: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val project by studioVm.currentProject.collectAsStateWithLifecycle()
    val selectedVideoId by studioVm.selectedVideoClipId.collectAsStateWithLifecycle()
    val selectedAudioId by studioVm.selectedAudioClipId.collectAsStateWithLifecycle()
    val playheadMs by studioVm.playheadMs.collectAsStateWithLifecycle()
    val canUndo by studioVm.canUndo.collectAsStateWithLifecycle()
    val canRedo by studioVm.canRedo.collectAsStateWithLifecycle()
    val isRecordingVoice by studioVm.isRecordingVoice.collectAsStateWithLifecycle()
    val exportStatus by studioVm.exportStatus.collectAsStateWithLifecycle()
    val capabilities by studioVm.deviceCapabilities.collectAsStateWithLifecycle()

    var isPlaying by remember { mutableStateOf(false) }
    var timelineZoom by remember { mutableFloatStateOf(1f) }
    var selectedToolTab by remember { mutableIntStateOf(0) }
    var showExportDialog by remember { mutableStateOf(false) }
    var relinkTargetClipId by remember { mutableStateOf<String?>(null) }

    val selectedVideoClip = project.videoClips.firstOrNull { it.id == selectedVideoId } ?: project.videoClips.firstOrNull()
    val selectedAudioClip = project.audioClips.firstOrNull { it.id == selectedAudioId } ?: project.audioClips.firstOrNull()

    val mediaPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) studioVm.addMediaUrisToTimeline(uris, trackIndex = 0)
    }

    val relinkPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val cid = relinkTargetClipId
        if (uri != null && cid != null) {
            studioVm.relinkMissingClipUri(cid, uri)
        }
        relinkTargetClipId = null
    }

    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
        }
    }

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

    // Bind active project video clips & live Media3 GL effects into ExoPlayer preview
    LaunchedEffect(project.videoClips, project.colorGrading, project.textOverlays) {
        val mainClips = project.videoClips.filter { it.trackIndex == 0 && !it.isImage }.sortedBy { it.timelineStartMs }
        if (mainClips.isNotEmpty()) {
            val mediaItems = mainClips.map { clip ->
                MediaItem.Builder()
                    .setUri(Uri.parse(clip.uriString))
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
                            .setEndPositionMs(clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 250L))
                            .build()
                    )
                    .build()
            }
            val firstClip = mainClips.first()
            val previewEffects = VideoGlEffectsFactory.buildEffectsForClip(
                clip = firstClip,
                colorGrading = project.colorGrading,
                textOverlays = emptyList()
            )
            runCatching {
                exoPlayer.setVideoEffects(previewEffects)
                exoPlayer.setMediaItems(mediaItems)
                exoPlayer.prepare()
            }
        } else {
            exoPlayer.clearMediaItems()
        }
    }

    // Poll playhead continuously while playing
    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            studioVm.setPlayhead(exoPlayer.currentPosition)
            delay(80L)
        }
    }

    val missingClips = remember(project.videoClips) {
        project.videoClips.filter { !studioVm.isUriAccessible(it.uriString) }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Top Studio Toolbar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        project.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${project.aspectRatio.label} • ${project.fps} FPS",
                        style = MaterialTheme.typography.labelSmall,
                        color = ChampagneGold
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { studioVm.undo() }, enabled = canUndo, modifier = Modifier.testTag("editor_undo")) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "تراجع")
                    }
                    IconButton(onClick = { studioVm.redo() }, enabled = canRedo, modifier = Modifier.testTag("editor_redo")) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "إعادة")
                    }
                    IconButton(onClick = { studioVm.saveNow() }, modifier = Modifier.testTag("editor_save")) {
                        Icon(Icons.Default.Save, contentDescription = "حفظ")
                    }
                    EmeraldPrimaryButton(
                        text = "تصدير",
                        icon = Icons.Default.Upload,
                        onClick = {
                            studioVm.refreshCapabilities()
                            studioVm.exportEngine.resetStatus()
                            showExportDialog = true
                        },
                        testTag = "editor_export_button"
                    )
                }
            }
        }

        // Aspect Ratio Quick Switch
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(AspectRatioOption.entries) { ratio ->
                    FilterChip(
                        selected = project.aspectRatio == ratio,
                        onClick = { studioVm.setAspectRatio(ratio) },
                        label = { Text(ratio.label) }
                    )
                }
            }
        }

        // Missing Media Relink Warning if any source URI became unavailable
        if (missingClips.isNotEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = ErrorCrimson) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = ErrorCrimson)
                            Spacer(Modifier.width(8.dp))
                            Text("ملف غير موجود: ${missingClips.first().displayName}", style = MaterialTheme.typography.bodyMedium)
                        }
                        OutlinedButton(onClick = {
                            relinkTargetClipId = missingClips.first().id
                            relinkPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                        }) {
                            Text("إعادة ربط")
                        }
                    }
                }
            }
        }

        // 2. Real ExoPlayer Preview Monitor + Live Animated Text/Subtitle/Sticker Overlay
        item {
            val aspectFloat = (project.aspectRatio.ratioW.toFloat() / project.aspectRatio.ratioH.toFloat()).coerceIn(0.56f, 1.8f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(ObsidianBlack)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .aspectRatio(aspectFloat, matchHeightConstraintsFirst = true)
                        .background(Color(0xFF0E1317))
                ) {
                    if (project.videoClips.any { !it.isImage }) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    player = exoPlayer
                                    useController = false
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = project.videoClips.firstOrNull()?.displayName ?: "أضف فيديوهات أو صوراً للمعاينة",
                                    color = ChampagneGold,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = {
                                        mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                                    },
                                    modifier = Modifier.testTag("editor_add_media_empty")
                                ) {
                                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("استيراد وسائط")
                                }
                            }
                        }
                    }

                    // Live Text Overlays synced with playheadMs
                    project.textOverlays.filter { playheadMs in it.startMs..it.endMs }.forEach { txt ->
                        val fontFamily = remember(txt.fontId) {
                            studioVm.fontCatalog.resolveFontById(txt.fontId).toComposeFontFamily()
                        }
                        val progress = ((playheadMs - txt.startMs).toFloat() / (txt.endMs - txt.startMs).coerceAtLeast(1L)).coerceIn(0f, 1f)
                        val visibleText = when (txt.animation) {
                            com.example.domain.TextAnimationPreset.TYPEWRITER,
                            com.example.domain.TextAnimationPreset.LETTER_REVEAL ->
                                txt.text.take((txt.text.length * (progress * 1.6f).coerceIn(0f, 1f)).toInt().coerceAtLeast(1))
                            com.example.domain.TextAnimationPreset.WORD_BY_WORD -> {
                                val words = txt.text.split(" ")
                                val count = (words.size * (progress * 1.6f).coerceIn(0f, 1f)).toInt().coerceAtLeast(1)
                                words.take(count).joinToString(" ")
                            }
                            else -> txt.text
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 18.dp, start = 12.dp, end = 12.dp)
                                .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = visibleText,
                                fontFamily = fontFamily,
                                fontSize = (txt.fontSizeSp * 0.55f).sp,
                                color = Color(android.graphics.Color.parseColor(txt.colorHex)),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // Live Subtitles synced with playheadMs
                    project.subtitles.firstOrNull { playheadMs in it.startMs..it.endMs }?.let { sub ->
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 6.dp)
                                .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = sub.translatedText.ifBlank { sub.text },
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // Live Stickers synced with playheadMs
                    project.stickers.filter { playheadMs in it.startMs..it.endMs }.forEach { st ->
                        Text(
                            text = st.symbolCode,
                            fontSize = 26.sp,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                        )
                    }
                }
            }
        }

        // 3. Transport Bar (Play/Pause, Frame-by-Frame +/-33ms, Scrubber, Add Media)
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${MidadMediaUtils.formatDuration(playheadMs)} / ${MidadMediaUtils.formatDuration(project.totalDurationMs)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldPrimary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            val t = (playheadMs - 33L).coerceAtLeast(0L)
                            studioVm.setPlayhead(t)
                            exoPlayer.seekTo(t)
                        }) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = "إطار للخلف")
                        }
                        IconButton(
                            onClick = {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            },
                            modifier = Modifier.testTag("editor_play_pause")
                        ) {
                            Icon(
                                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "تشغيل/إيقاف",
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        IconButton(onClick = {
                            val t = (playheadMs + 33L).coerceAtMost(project.totalDurationMs)
                            studioVm.setPlayhead(t)
                            exoPlayer.seekTo(t)
                        }) {
                            Icon(Icons.Default.SkipNext, contentDescription = "إطار للأمام")
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { timelineZoom = (timelineZoom - 0.25f).coerceAtLeast(0.6f) }) {
                            Icon(Icons.Default.ZoomOut, contentDescription = "تصغير Timeline")
                        }
                        IconButton(onClick = { timelineZoom = (timelineZoom + 0.25f).coerceAtMost(2.5f) }) {
                            Icon(Icons.Default.ZoomIn, contentDescription = "تكبير Timeline")
                        }
                        IconButton(
                            onClick = {
                                mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                            },
                            modifier = Modifier.testTag("editor_pick_media")
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = "إضافة وسائط", tint = ChampagneGold)
                        }
                    }
                }
                Slider(
                    value = playheadMs.toFloat(),
                    onValueChange = { pos ->
                        val ms = pos.toLong()
                        studioVm.setPlayhead(ms)
                        exoPlayer.seekTo(ms)
                    },
                    valueRange = 0f..project.totalDurationMs.coerceAtLeast(1000L).toFloat()
                )
            }
        }

        // 4. Multi-Track Interactive Timeline
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("الخط الزمني متعدد المسارات (Timeline)", style = MaterialTheme.typography.titleMedium)
                    if (selectedVideoClip != null) {
                        Row {
                            IconButton(onClick = { studioVm.moveSelectedClipOrder(-1) }) {
                                Icon(Icons.Default.ArrowBack, contentDescription = "تقديم")
                            }
                            IconButton(onClick = { studioVm.moveSelectedClipOrder(1) }) {
                                Icon(Icons.Default.ArrowForward, contentDescription = "تأخير")
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))

                project.trackStates.forEach { track ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.width(86.dp)) {
                            Text(track.nameAr, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row {
                                IconButton(onClick = { studioVm.toggleTrackLock(track.trackIndex) }, modifier = Modifier.size(28.dp)) {
                                    Icon(if (track.locked) Icons.Default.Lock else Icons.Default.LockOpen, contentDescription = "قفل", modifier = Modifier.size(14.dp))
                                }
                                IconButton(onClick = { studioVm.toggleTrackHidden(track.trackIndex) }, modifier = Modifier.size(28.dp)) {
                                    Icon(if (track.hidden) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = "إخفاء", modifier = Modifier.size(14.dp))
                                }
                                IconButton(onClick = { studioVm.toggleTrackMuted(track.trackIndex) }, modifier = Modifier.size(28.dp)) {
                                    Icon(if (track.muted) Icons.Default.VolumeOff else Icons.Default.VolumeUp, contentDescription = "كتم", modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                        LazyRow(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.65f))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            when (track.trackIndex) {
                                0, 1 -> {
                                    val trackClips = project.videoClips.filter { it.trackIndex == track.trackIndex }
                                    items(trackClips, key = { it.id }) { clip ->
                                        val isSel = clip.id == selectedVideoClip?.id
                                        val chipWidth = ((clip.effectiveDurationMs / 1000f) * 32f * timelineZoom).coerceIn(72f, 220f).dp
                                        Surface(
                                            onClick = { if (!track.locked) studioVm.selectVideoClip(clip.id) },
                                            modifier = Modifier.width(chipWidth).height(38.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isSel) EmeraldPrimary.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant,
                                            border = BorderStroke(1.dp, if (isSel) EmeraldPrimary else ChampagneGold.copy(alpha = 0.3f))
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                                Text(clip.displayName, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                                2 -> {
                                    items(project.audioClips, key = { it.id }) { aClip ->
                                        val isSel = aClip.id == selectedAudioClip?.id
                                        Surface(
                                            onClick = { if (!track.locked) studioVm.selectAudioClip(aClip.id) },
                                            modifier = Modifier.width((130f * timelineZoom).dp).height(38.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isSel) ChampagneGold.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant,
                                            border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.6f))
                                        ) {
                                            Box(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                                                Canvas(modifier = Modifier.fillMaxSize()) {
                                                    val samples = aClip.waveformSamples.ifEmpty { List(24) { 0.4f } }
                                                    val barW = size.width / samples.size
                                                    samples.forEachIndexed { idx, amp ->
                                                        val x = idx * barW
                                                        val h = size.height * amp
                                                        drawLine(
                                                            color = ChampagneGold,
                                                            start = Offset(x, (size.height - h) / 2f),
                                                            end = Offset(x, (size.height + h) / 2f),
                                                            strokeWidth = 2f
                                                        )
                                                    }
                                                }
                                                Text(aClip.title, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                                3 -> {
                                    items(project.textOverlays, key = { it.id }) { tOverlay ->
                                        Surface(
                                            onClick = { studioVm.selectTextOverlay(tOverlay.id) },
                                            modifier = Modifier.width((110f * timelineZoom).dp).height(36.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            color = EmeraldPrimary.copy(alpha = 0.18f),
                                            border = BorderStroke(1.dp, EmeraldPrimary)
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                                Text(tOverlay.text, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Tabbed Professional Editing Panels
        item {
            val tabs = listOf("الفيديو والقص", "المؤثرات والانتقالات", "الألوان", "الصوت", "النصوص والترجمة")
            ScrollableTabRow(selectedTabIndex = selectedToolTab, edgePadding = 0.dp) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedToolTab == idx,
                        onClick = { selectedToolTab = idx },
                        text = { Text(label, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.testTag("editor_tab_$idx")
                    )
                }
            }
        }

        item {
            when (selectedToolTab) {
                0 -> VideoTransformPanel(clip = selectedVideoClip, studioVm = studioVm)
                1 -> EffectsAndTransitionsPanel(clip = selectedVideoClip, studioVm = studioVm)
                2 -> QuickColorGradingPanel(project = project, studioVm = studioVm)
                3 -> AudioStudioPanel(
                    audioClip = selectedAudioClip,
                    isRecording = isRecordingVoice,
                    studioVm = studioVm,
                    onOpenAiMusicForVideo = onOpenAiMusicForVideo
                )
                4 -> TextAndSubtitlesPanel(project = project, studioVm = studioVm)
            }
        }
    }

    if (showExportDialog) {
        ExportProjectDialog(
            project = project,
            capabilities = capabilities,
            exportStatus = exportStatus,
            onDismiss = { showExportDialog = false },
            onStartExport = { cfg -> studioVm.startExport(cfg) },
            onCancelExport = { studioVm.exportEngine.cancelExport() },
            onShareOutput = { path -> studioVm.shareExportedFile(path) }
        )
    }
}
