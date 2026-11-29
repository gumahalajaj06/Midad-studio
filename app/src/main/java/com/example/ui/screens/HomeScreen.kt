package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.example.R
import com.example.core.MidadMediaUtils
import com.example.designsystem.EmeraldPrimaryButton
import com.example.designsystem.GlassCard
import com.example.designsystem.GoldAccentBadge
import com.example.designsystem.MidadLogoMark
import com.example.designsystem.SectionHeader
import com.example.domain.AspectRatioOption
import com.example.domain.ProjectType
import com.example.templates.TemplatesAndAssetsCatalog
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ObsidianBlack
import com.example.viewmodel.StudioViewModel

enum class LabDestination {
    AI_STUDIO,
    AI_MUSIC_STUDIO,
    SMART_AUTO_EDIT,
    MOTION_TYPOGRAPHY,
    COLOR_LAB,
    BEAT_SYNC,
    PHOTO_EDITOR,
    TEMPLATES_STORE,
    FONTS_LIBRARY,
    MATERIALS_LIBRARY
}

@OptIn(UnstableApi::class)
@Composable
fun HomeScreen(
    studioVm: StudioViewModel,
    onOpenEditor: () -> Unit,
    onOpenQuranStudio: (Boolean) -> Unit,
    onOpenLab: (LabDestination) -> Unit,
    onOpenProjectsAndSettings: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeProjects by studioVm.activeProjects.collectAsStateWithLifecycle()
    val exportHistory by studioVm.exportHistory.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }
    var showNewProjectDialog by remember { mutableStateOf(false) }

    val filteredProjects = remember(activeProjects, searchQuery) {
        if (searchQuery.isBlank()) activeProjects
        else activeProjects.filter { it.title.contains(searchQuery, ignoreCase = true) }
    }
    val filteredTemplates = remember(searchQuery) {
        if (searchQuery.isBlank()) TemplatesAndAssetsCatalog.builtInTemplates
        else TemplatesAndAssetsCatalog.builtInTemplates.filter {
            it.titleAr.contains(searchQuery, ignoreCase = true) ||
                it.titleEn.contains(searchQuery, ignoreCase = true) ||
                it.category.labelAr.contains(searchQuery, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // 1. Top Studio Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    MidadLogoMark(size = 48.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "مِداد ستوديو",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            GoldAccentBadge(text = "PRO")
                        }
                        Text(
                            text = "اصنع رؤيتك... واترك الإبداع يتحدث",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = { onOpenProjectsAndSettings(4) },
                    modifier = Modifier.testTag("home_settings_button")
                ) {
                    Icon(Icons.Default.Settings, contentDescription = "الإعدادات", tint = ChampagneGold)
                }
            }
        }

        // 2. Global Search across projects, templates, fonts, studios
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_global_search"),
                placeholder = { Text("ابحث في المشاريع، القوالب، الخطوط، استوديو القرآن...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = EmeraldPrimary) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )
        }

        // 3. Cinematic Hero Banner + Primary Create Action
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { showNewProjectDialog = true }
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_studio_hero_1795939647326),
                    contentDescription = "Midad Studio Cinema Banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    ObsidianBlack.copy(alpha = 0.92f),
                                    ObsidianBlack.copy(alpha = 0.65f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    GoldAccentBadge(text = "MIDAD AI CINEMA ENGINE")
                    Column {
                        Text(
                            text = "استوديو المونتاج الاحترافي",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color(0xFFF4F6F7)
                        )
                        Text(
                            text = "تايم لاين متعدد المسارات • تصحيح ألوان LUT • ذكاء اصطناعي",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFD6B66C),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        EmeraldPrimaryButton(
                            text = "مشروع جديد",
                            icon = Icons.Default.Add,
                            onClick = { showNewProjectDialog = true },
                            testTag = "home_new_project_button"
                        )
                    }
                }
            }
        }

        // 4. Primary Studio Launch Grid
        item {
            SectionHeader(title = "أدوات الإنشاء السريع", subtitle = "محركات معالجة حقيقية متكاملة")
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    HomeActionTile(
                        title = "محرر الفيديو",
                        subtitle = "Timeline & FX",
                        icon = Icons.Default.MovieCreation,
                        accent = EmeraldPrimary,
                        testTag = "tile_video_editor",
                        modifier = Modifier.weight(1f)
                    ) { onOpenEditor() }
                    HomeActionTile(
                        title = "محرر الصور",
                        subtitle = "Filters & AI",
                        icon = Icons.Default.PhotoCamera,
                        accent = ChampagneGold,
                        testTag = "tile_photo_editor",
                        modifier = Modifier.weight(1f)
                    ) { onOpenLab(LabDestination.PHOTO_EDITOR) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    HomeActionTile(
                        title = "AI Studio",
                        subtitle = "Gemini & Nano",
                        icon = Icons.Default.AutoAwesome,
                        accent = EmeraldPrimary,
                        testTag = "tile_ai_studio",
                        modifier = Modifier.weight(1f)
                    ) { onOpenLab(LabDestination.AI_STUDIO) }
                    HomeActionTile(
                        title = "استوديو القرآن",
                        subtitle = "رسم عثماني وتلاوات",
                        icon = Icons.Default.MenuBook,
                        accent = ChampagneGold,
                        testTag = "tile_quran_studio",
                        modifier = Modifier.weight(1f)
                    ) { onOpenQuranStudio(false) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    HomeActionTile(
                        title = "مولد الريلز والشورتس",
                        subtitle = "9:16 Reels & Status",
                        icon = Icons.Default.SmartDisplay,
                        accent = EmeraldPrimary,
                        testTag = "tile_reels_maker",
                        modifier = Modifier.weight(1f)
                    ) {
                        studioVm.startNewProject("ريلز سريع 9:16", ProjectType.REELS, AspectRatioOption.PORTRAIT_9_16)
                        onOpenEditor()
                    }
                    HomeActionTile(
                        title = "المونتاج التلقائي",
                        subtitle = "Smart Auto Cut",
                        icon = Icons.Default.AutoFixHigh,
                        accent = ChampagneGold,
                        testTag = "tile_auto_edit",
                        modifier = Modifier.weight(1f)
                    ) { onOpenLab(LabDestination.SMART_AUTO_EDIT) }
                }
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tile_ai_music_studio"),
                    borderColor = ChampagneGold.copy(alpha = 0.55f),
                    onClick = { onOpenLab(LabDestination.AI_MUSIC_STUDIO) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ChampagneGold.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.MusicNote, contentDescription = "AI Music Studio", tint = ChampagneGold, modifier = Modifier.size(24.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("AI Music Studio", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    GoldAccentBadge("جديد")
                                }
                                Text(
                                    "حوّل فكرتك إلى موسيقى تسمعها • عربي، تركي، وعالمي",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Exclusive 5 Studios Showcase
        item {
            SectionHeader(title = "الاستوديوهات الخمسة الحصرية", subtitle = "تقنيات مِداد ستوديو المتقدمة")
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    ExclusiveStudioCard("Smart Auto Edit", "تحليل اللقطات ومزامنة الموسيقى", Icons.Default.AutoFixHigh, "exclusive_auto_edit") {
                        onOpenLab(LabDestination.SMART_AUTO_EDIT)
                    }
                }
                item {
                    ExclusiveStudioCard("Daily Quran Video", "آية اليوم وتصدير MP4 فوري", Icons.Default.MenuBook, "exclusive_daily_quran") {
                        onOpenQuranStudio(true)
                    }
                }
                item {
                    ExclusiveStudioCard("Motion Typography", "نصوص متحركة عربية وتشكيل كامل", Icons.Default.TextFields, "exclusive_motion_type") {
                        onOpenLab(LabDestination.MOTION_TYPOGRAPHY)
                    }
                }
                item {
                    ExclusiveStudioCard("Cinematic Color Lab", "عجلات ألوان وملفات 3D .CUBE", Icons.Default.ColorLens, "exclusive_color_lab") {
                        onOpenLab(LabDestination.COLOR_LAB)
                    }
                }
                item {
                    ExclusiveStudioCard("AI Beat Sync", "اكتشاف نبض الإيقاع والموجة", Icons.Default.GraphicEq, "exclusive_beat_sync") {
                        onOpenLab(LabDestination.BEAT_SYNC)
                    }
                }
            }
        }

        // 6. Libraries & Quick Tools
        item {
            SectionHeader(title = "المكتبات والأدوات")
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item { QuickChipButton("القوالب (13 فئة)", Icons.Default.Style, "chip_templates") { onOpenLab(LabDestination.TEMPLATES_STORE) } }
                item { QuickChipButton("مكتبة الخطوط (28)", Icons.Default.FontDownload, "chip_fonts") { onOpenLab(LabDestination.FONTS_LIBRARY) } }
                item { QuickChipButton("المؤثرات والانتقالات", Icons.Default.Tune, "chip_effects") { onOpenEditor() } }
                item { QuickChipButton("مكتبة المواد والتراخيص", Icons.Default.AutoAwesome, "chip_materials") { onOpenLab(LabDestination.MATERIALS_LIBRARY) } }
                item { QuickChipButton("المشاريع المحفوظة", Icons.Default.MovieCreation, "chip_saved") { onOpenProjectsAndSettings(0) } }
                item { QuickChipButton("سجل التصدير", Icons.Default.Share, "chip_exports") { onOpenProjectsAndSettings(1) } }
            }
        }

        // 7. Templates Strip
        item {
            SectionHeader(
                title = "قوالب جاهزة للتعديل",
                actionLabel = "المتجر الكامل",
                onActionClick = { onOpenLab(LabDestination.TEMPLATES_STORE) }
            )
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(filteredTemplates.take(6), key = { it.id }) { tpl ->
                    GlassCard(
                        modifier = Modifier
                            .width(210.dp)
                            .testTag("home_tpl_${tpl.id}"),
                        onClick = {
                            studioVm.openTemplate(tpl)
                            onOpenEditor()
                        }
                    ) {
                        GoldAccentBadge(text = tpl.category.labelAr)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(tpl.titleAr, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(tpl.descriptionAr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(tpl.aspectRatio.label, style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                    }
                }
            }
        }

        // 8. Recent Projects
        item {
            SectionHeader(
                title = "مشاريعي الأخيرة",
                subtitle = "${filteredProjects.size} مشروع محفوظ محلياً",
                actionLabel = "عرض الكل",
                onActionClick = { onOpenProjectsAndSettings(0) }
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (filteredProjects.isEmpty()) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "لا توجد مشاريع محفوظة بعد. اضغط \"مشروع جديد\" لبدء المونتاج.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    filteredProjects.take(4).forEach { proj ->
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("recent_project_${proj.id}"),
                            onClick = {
                                studioVm.openProject(proj)
                                onOpenEditor()
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(proj.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${proj.type.labelAr} • ${proj.aspectRatio.label} • ${MidadMediaUtils.formatDuration(proj.totalDurationMs)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { studioVm.duplicateProject(proj) }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "تكرار المشروع", tint = ChampagneGold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 9. Recent Export History
        if (exportHistory.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "سجل التصدير الأخير",
                    actionLabel = "السجل",
                    onActionClick = { onOpenProjectsAndSettings(1) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    exportHistory.take(3).forEach { exp ->
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(exp.projectTitle, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${exp.resolution} • ${exp.codec} • ${MidadMediaUtils.formatFileSize(exp.fileSizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldPrimary
                                    )
                                }
                                IconButton(onClick = { studioVm.shareExportedFile(exp.outputPath) }) {
                                    Icon(Icons.Default.Share, contentDescription = "مشاركة الفيديو", tint = EmeraldPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewProjectDialog) {
        NewProjectDialog(
            onDismiss = { showNewProjectDialog = false },
            onCreate = { title, type, ratio ->
                showNewProjectDialog = false
                studioVm.startNewProject(title, type, ratio)
                when (type) {
                    ProjectType.PHOTO -> onOpenLab(LabDestination.PHOTO_EDITOR)
                    ProjectType.QURAN -> onOpenQuranStudio(false)
                    ProjectType.AUTO_EDIT -> onOpenLab(LabDestination.SMART_AUTO_EDIT)
                    else -> onOpenEditor()
                }
            }
        )
    }
}

@Composable
private fun HomeActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = modifier.testTag(testTag),
        borderColor = accent.copy(alpha = 0.45f),
        onClick = onClick
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun ExclusiveStudioCard(
    title: String,
    desc: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = Modifier
            .width(205.dp)
            .testTag(testTag),
        borderColor = ChampagneGold.copy(alpha = 0.5f),
        onClick = onClick
    ) {
        Icon(icon, contentDescription = title, tint = ChampagneGold, modifier = Modifier.size(28.dp))
        Spacer(modifier = Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        Spacer(modifier = Modifier.height(4.dp))
        Text(desc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun QuickChipButton(
    label: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .height(48.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun NewProjectDialog(
    onDismiss: () -> Unit,
    onCreate: (String, ProjectType, AspectRatioOption) -> Unit
) {
    var title by remember { mutableStateOf("مشروع مِداد الجديد") }
    var selectedType by remember { mutableStateOf(ProjectType.VIDEO) }
    var selectedRatio by remember { mutableStateOf(AspectRatioOption.PORTRAIT_9_16) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إنشاء مشروع جديد") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("اسم المشروع") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("نوع الاستوديو", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ProjectType.entries) { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.labelAr) }
                        )
                    }
                }
                Text("نسبة العرض", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AspectRatioOption.entries) { ratio ->
                        FilterChip(
                            selected = selectedRatio == ratio,
                            onClick = { selectedRatio = ratio },
                            label = { Text(ratio.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            EmeraldPrimaryButton(
                text = "ابدأ الآن",
                onClick = { onCreate(title.ifBlank { "مشروع جديد" }, selectedType, selectedRatio) },
                testTag = "confirm_create_project"
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
