package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.example.core.MidadMediaUtils
import com.example.designsystem.EmeraldPrimaryButton
import com.example.designsystem.GlassCard
import com.example.designsystem.GoldAccentBadge
import com.example.domain.AspectRatioOption
import com.example.fonts.FontCatalogRepository
import com.example.quran.QuranBackgroundChoice
import com.example.quran.QuranTemplatePreset
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.viewmodel.QuranExportState
import com.example.viewmodel.QuranViewModel

@OptIn(UnstableApi::class)
@Composable
fun QuranStudioScreen(
    quranVm: QuranViewModel,
    fontCatalog: FontCatalogRepository,
    openDailyChallengeDirectly: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val chapters by quranVm.chapters.collectAsStateWithLifecycle()
    val reciters by quranVm.reciters.collectAsStateWithLifecycle()
    val verses by quranVm.verses.collectAsStateWithLifecycle()
    val selectedChapter by quranVm.selectedChapter.collectAsStateWithLifecycle()
    val selectedReciter by quranVm.selectedReciter.collectAsStateWithLifecycle()
    val startAyah by quranVm.startAyah.collectAsStateWithLifecycle()
    val endAyah by quranVm.endAyah.collectAsStateWithLifecycle()
    val selectedTemplate by quranVm.selectedTemplate.collectAsStateWithLifecycle()
    val selectedBackground by quranVm.selectedBackground.collectAsStateWithLifecycle()
    val selectedAspectRatio by quranVm.selectedAspectRatio.collectAsStateWithLifecycle()
    val selectedFontId by quranVm.selectedFontId.collectAsStateWithLifecycle()
    val downloadedAudio by quranVm.downloadedAudioFile.collectAsStateWithLifecycle()
    val isLoading by quranVm.isLoading.collectAsStateWithLifecycle()
    val errorMessage by quranVm.errorMessage.collectAsStateWithLifecycle()
    val exportState by quranVm.exportState.collectAsStateWithLifecycle()
    val favorites by quranVm.favorites.collectAsStateWithLifecycle()
    val history by quranVm.history.collectAsStateWithLifecycle()
    val prefsState by quranVm.prefsState.collectAsStateWithLifecycle()
    val dailySuggestion by quranVm.dailyAyahSuggestion.collectAsStateWithLifecycle()

    var activeTab by remember { mutableIntStateOf(if (openDailyChallengeDirectly) 1 else 0) }
    var surahSearch by remember { mutableStateOf("") }
    var isAudioPlaying by remember { mutableStateOf(false) }

    val audioPlayer = remember(context) { ExoPlayer.Builder(context).build() }
    DisposableEffect(audioPlayer) {
        val l = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { isAudioPlaying = isPlaying }
        }
        audioPlayer.addListener(l)
        onDispose { audioPlayer.removeListener(l); audioPlayer.release() }
    }

    LaunchedEffect(downloadedAudio) {
        val file = downloadedAudio
        if (file != null && file.exists()) {
            audioPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            audioPlayer.prepare()
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        quranVm.toggleDailyReminder(granted, prefsState.dailyQuranReminderHour)
    }

    val activeRangeVerses = remember(verses, startAyah, endAyah) {
        verses.filter { it.ayahNumber in startAyah..endAyah }
    }
    val previewFont = remember(selectedFontId) { fontCatalog.resolveFontById(selectedFontId).toComposeFontFamily() }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("استوديو القرآن الكريم", style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.width(8.dp))
                        GoldAccentBadge("رسم عثماني موثوق")
                    }
                    Text(
                        "مصادر رسمية: Quran.com API v4 & MP3Quran API v3",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { quranVm.loadCatalog() }, modifier = Modifier.testTag("quran_refresh_button")) {
                    Icon(Icons.Default.Refresh, contentDescription = "تحديث المصادر", tint = EmeraldPrimary)
                }
            }
        }

        item {
            TabRow(selectedTabIndex = activeTab) {
                Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("الاستوديو") })
                Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("آية اليوم") })
                Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("التزامن") })
                Tab(selected = activeTab == 3, onClick = { activeTab = 3 }, text = { Text("المفضلة") })
            }
        }

        if (isLoading) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = EmeraldPrimary)
                    Spacer(Modifier.width(10.dp))
                    Text("جاري التحميل والتحقق من المصادر القرآنية الرسمية...", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        if (errorMessage != null) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = ErrorCrimson) {
                    Text(errorMessage!!, color = ErrorCrimson, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        when (activeTab) {
            0, 1 -> {
                if (activeTab == 1) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = ChampagneGold) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("توليد فيديو آية اليوم (Daily Quran)", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                                    Text(
                                        "سورة رقم ${dailySuggestion.first} • آية ${dailySuggestion.second} — تصدير بضغطة واحدة لـ Reels / WhatsApp",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                EmeraldPrimaryButton(
                                    text = "تجهيز آية اليوم",
                                    icon = Icons.Default.Today,
                                    onClick = { quranVm.loadDailyAyahChallenge() },
                                    testTag = "quran_load_daily_button"
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("تذكير يومي بإنشاء فيديو قرآني", style = MaterialTheme.typography.bodyMedium)
                                Switch(
                                    checked = prefsState.dailyQuranReminderEnabled,
                                    onCheckedChange = { enable ->
                                        if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            quranVm.toggleDailyReminder(enable, prefsState.dailyQuranReminderHour)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                // Luxury Live Preview Canvas
                item {
                    val ratio = (selectedAspectRatio.ratioW.toFloat() / selectedAspectRatio.ratioH.toFloat()).coerceIn(0.56f, 1.8f)
                    val firstAyah = activeRangeVerses.firstOrNull()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(270.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(ObsidianBlack),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .aspectRatio(ratio, matchHeightConstraintsFirst = true)
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.5.dp, ChampagneGold.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                        ) {
                            if (selectedBackground.drawableResId != null) {
                                Image(
                                    painter = painterResource(id = selectedBackground.drawableResId!!),
                                    contentDescription = selectedBackground.labelAr,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.56f))
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color(android.graphics.Color.parseColor(selectedBackground.gradientStartHex)),
                                                    Color(android.graphics.Color.parseColor(selectedBackground.gradientEndHex))
                                                )
                                            )
                                        )
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "سورة ${selectedChapter?.nameArabic ?: "..."} • آية $startAyah - $endAyah",
                                    color = Color(android.graphics.Color.parseColor(selectedTemplate.accentHex)),
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = firstAyah?.let { "﴿ ${it.textUthmani} ﴾" } ?: "جاري جلب النص بالرسم العثماني...",
                                    fontFamily = previewFont,
                                    fontSize = 18.sp,
                                    lineHeight = 30.sp,
                                    color = Color(android.graphics.Color.parseColor(selectedTemplate.textColorHex)),
                                    textAlign = TextAlign.Center,
                                    maxLines = 5,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = selectedReciter?.arabicName ?: "اختر القارئ",
                                        color = ChampagneGold,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "مِداد ستوديو",
                                        color = Color.White.copy(alpha = 0.6f),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }

                // Surah Picker (114 Surahs)
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("اختيار السورة (114 سورة)", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = surahSearch,
                            onValueChange = { surahSearch = it },
                            label = { Text("ابحث باسم السورة أو رقمها") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val shownChapters = chapters.filter {
                            surahSearch.isBlank() || it.nameArabic.contains(surahSearch) || it.id.toString() == surahSearch.trim()
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(shownChapters, key = { it.id }) { ch ->
                                FilterChip(
                                    selected = selectedChapter?.id == ch.id,
                                    onClick = { quranVm.selectChapter(ch) },
                                    label = { Text("${ch.id}. ${ch.nameArabic}") }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        val maxAyah = selectedChapter?.versesCount ?: 7
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(onClick = { quranVm.setAyahRange(startAyah - 1, endAyah) }) { Text("من -") }
                            Text("من آية $startAyah إلى $endAyah (من $maxAyah)", style = MaterialTheme.typography.bodyMedium)
                            OutlinedButton(onClick = { quranVm.setAyahRange(startAyah, endAyah + 1) }) { Text("إلى +") }
                        }
                    }
                }

                // Verified Reciters + Download Audio + Preview
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("القراء المعتمدون (${reciters.size})", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(reciters, key = { it.id }) { rec ->
                                FilterChip(
                                    selected = selectedReciter?.id == rec.id,
                                    onClick = { quranVm.selectReciter(rec) },
                                    label = { Text("${rec.arabicName} (${rec.sourceAttribution})") }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            EmeraldPrimaryButton(
                                text = if (downloadedAudio != null) "التلاوة جاهزة (أعد المزامنة)" else "تنزيل التلاوة والتوقيت",
                                icon = Icons.Default.CloudDownload,
                                onClick = { quranVm.downloadAndSyncRecitation() },
                                modifier = Modifier.weight(1f),
                                testTag = "quran_download_audio"
                            )
                            if (downloadedAudio != null) {
                                OutlinedButton(
                                    onClick = { if (audioPlayer.isPlaying) audioPlayer.pause() else audioPlayer.play() },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(if (isAudioPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "معاينة الصوت")
                                }
                            }
                        }
                    }
                }

                // 9 Luxury Templates & Backgrounds & Quranic Fonts
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("القوالب القرآنية الـ 9 والخلفيات", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(QuranTemplatePreset.entries) { tpl ->
                                FilterChip(
                                    selected = selectedTemplate == tpl,
                                    onClick = { quranVm.selectTemplate(tpl) },
                                    label = { Text(tpl.labelAr) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(QuranBackgroundChoice.entries) { bg ->
                                FilterChip(
                                    selected = selectedBackground == bg,
                                    onClick = { quranVm.selectBackground(bg) },
                                    label = { Text(bg.labelAr) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AspectRatioOption.entries) { ratio ->
                                FilterChip(
                                    selected = selectedAspectRatio == ratio,
                                    onClick = { quranVm.selectAspectRatio(ratio) },
                                    label = { Text(ratio.label) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(fontCatalog.bundledFonts.filter { it.isArabic }) { font ->
                                FilterChip(
                                    selected = selectedFontId == font.id,
                                    onClick = { quranVm.selectFontId(font.id) },
                                    label = { Text(font.familyName) }
                                )
                            }
                        }
                    }
                }

                // Export Quran Video MP4
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = EmeraldPrimary.copy(alpha = 0.6f)) {
                        when (val st = exportState) {
                            is QuranExportState.Rendering -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp), color = EmeraldPrimary)
                                    Spacer(Modifier.width(12.dp))
                                    Text("جاري رندرة الفيديو القرآني بدقة عالية ودمج التلاوة...", style = MaterialTheme.typography.titleMedium)
                                }
                            }
                            is QuranExportState.Success -> {
                                Text("تم إنشاء الفيديو القرآني بنجاح!", style = MaterialTheme.typography.titleMedium, color = EmeraldPrimary)
                                Text("الحجم: ${MidadMediaUtils.formatFileSize(st.file.length())}", style = MaterialTheme.typography.bodyMedium)
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    EmeraldPrimaryButton(
                                        text = "مشاركة الفيديو",
                                        icon = Icons.Default.Share,
                                        onClick = { quranVm.shareFile(st.file) },
                                        testTag = "quran_share_video"
                                    )
                                    OutlinedButton(onClick = { quranVm.resetExportState() }) { Text("تصدير جديد") }
                                }
                            }
                            is QuranExportState.Error -> {
                                Text(st.message, color = ErrorCrimson)
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedButton(onClick = { quranVm.exportQuranVideo() }) { Text("إعادة المحاولة") }
                            }
                            is QuranExportState.Idle -> {
                                EmeraldPrimaryButton(
                                    text = "تصدير الفيديو القرآني MP4",
                                    icon = Icons.Default.MovieCreation,
                                    onClick = { quranVm.exportQuranVideo() },
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "quran_export_mp4_button"
                                )
                            }
                        }
                    }
                }
            }

            2 -> {
                // Manual Ayah Timing Sync Editor
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("محرر التزامن اليدوي للآيات", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "عدّل وقت البداية والنهاية لكل آية بدقة إذا اخترت قارئاً بتلاوة سورة كاملة.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(activeRangeVerses, key = { it.ayahNumber }) { ayah ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("آية ${ayah.ayahNumber}: ${ayah.textUthmani}", style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Timer, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(18.dp))
                            Text("${ayah.startMs / 1000.0}s → ${ayah.endMs / 1000.0}s", style = MaterialTheme.typography.labelLarge, color = EmeraldPrimary)
                            Spacer(Modifier.weight(1f))
                            OutlinedButton(onClick = { quranVm.updateManualAyahTiming(ayah.ayahNumber, ayah.startMs, ayah.endMs + 1000L) }) {
                                Text("+1s")
                            }
                            OutlinedButton(onClick = { quranVm.updateManualAyahTiming(ayah.ayahNumber, ayah.startMs, (ayah.endMs - 1000L).coerceAtLeast(ayah.startMs + 800L)) }) {
                                Text("-1s")
                            }
                        }
                    }
                }
            }

            3 -> {
                // Favorites & History
                item {
                    Text("الآيات المفضلة (${favorites.size})", style = MaterialTheme.typography.titleLarge)
                }
                items(activeRangeVerses.take(5), key = { it.verseKey }) { ayah ->
                    val key = "${selectedChapter?.id ?: 1}:${ayah.ayahNumber}"
                    val isFav = favorites.any { it.key == key }
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(ayah.textUthmani, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            IconButton(onClick = { quranVm.toggleFavoriteAyah(ayah, isFav) }) {
                                Icon(if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder, contentDescription = "مفضلة", tint = ChampagneGold)
                            }
                        }
                    }
                }
                item {
                    Spacer(Modifier.height(6.dp))
                    Text("سجل الفيديوهات القرآنية (${history.size})", style = MaterialTheme.typography.titleLarge)
                }
                items(history, key = { it.id }) { h ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("سورة ${h.surahNameAr} (${h.startAyah}-${h.endAyah}) • ${h.templateName}", style = MaterialTheme.typography.titleMedium)
                        Text("القارئ: ${h.reciterName}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
