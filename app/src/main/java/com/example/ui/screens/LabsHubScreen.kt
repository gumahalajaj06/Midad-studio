package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import com.example.designsystem.GlassCard
import com.example.designsystem.GoldAccentBadge
import com.example.designsystem.SectionHeader
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.EmeraldPrimary
import com.example.viewmodel.AiMusicViewModel
import com.example.viewmodel.AiStudioViewModel
import com.example.viewmodel.PhotoEditorViewModel
import com.example.viewmodel.StudioViewModel

@OptIn(UnstableApi::class)
@Composable
fun LabsHubScreen(
    activeLab: LabDestination?,
    onSelectLab: (LabDestination?) -> Unit,
    onNavigateToVideoEditor: () -> Unit,
    studioVm: StudioViewModel,
    aiVm: AiStudioViewModel,
    musicVm: AiMusicViewModel,
    photoVm: PhotoEditorViewModel,
    modifier: Modifier = Modifier
) {
    if (activeLab != null) {
        BackHandler { onSelectLab(null) }
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onSelectLab(null) },
                    modifier = Modifier.testTag("lab_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع للمختبرات")
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when (activeLab) {
                        LabDestination.AI_STUDIO -> "AI Studio • الذكاء الاصطناعي"
                        LabDestination.AI_MUSIC_STUDIO -> "AI Music Studio • استوديو الموسيقى"
                        LabDestination.SMART_AUTO_EDIT -> "Smart Auto Edit • المونتاج التلقائي"
                        LabDestination.MOTION_TYPOGRAPHY -> "Motion Typography Studio"
                        LabDestination.COLOR_LAB -> "Cinematic Color Lab"
                        LabDestination.BEAT_SYNC -> "AI Beat Sync & Rhythm Editor"
                        LabDestination.PHOTO_EDITOR -> "Photo Editor • استوديو الصور"
                        LabDestination.TEMPLATES_STORE -> "Templates Store • متجر القوالب"
                        LabDestination.FONTS_LIBRARY -> "Google Fonts • مكتبة الخطوط"
                        LabDestination.MATERIALS_LIBRARY -> "Materials Library • مكتبة المواد"
                    },
                    style = MaterialTheme.typography.titleLarge
                )
            }

            when (activeLab) {
                LabDestination.AI_STUDIO -> AiStudioLabScreen(
                    aiVm = aiVm,
                    studioVm = studioVm,
                    photoVm = photoVm,
                    onOpenPhotoEditor = { onSelectLab(LabDestination.PHOTO_EDITOR) },
                    onOpenVideoEditor = onNavigateToVideoEditor
                )
                LabDestination.AI_MUSIC_STUDIO -> AiMusicStudioScreen(
                    musicVm = musicVm,
                    studioVm = studioVm,
                    onOpenVideoEditor = onNavigateToVideoEditor
                )
                LabDestination.SMART_AUTO_EDIT -> SmartAutoEditLabScreen(
                    studioVm = studioVm,
                    onOpenVideoEditor = onNavigateToVideoEditor
                )
                LabDestination.BEAT_SYNC -> BeatSyncLabScreen(
                    studioVm = studioVm,
                    onOpenVideoEditor = onNavigateToVideoEditor
                )
                LabDestination.COLOR_LAB -> ColorLabStudioScreen(studioVm = studioVm)
                LabDestination.MOTION_TYPOGRAPHY -> MotionTypographyStudioScreen(
                    studioVm = studioVm,
                    onOpenVideoEditor = onNavigateToVideoEditor
                )
                LabDestination.PHOTO_EDITOR -> PhotoEditorStudioScreen(
                    photoVm = photoVm,
                    onOpenAiMusicForPhoto = { uri ->
                        if (uri != null) musicVm.setContextMediaForAnalysis(listOf(uri), "صورة من محرر الصور")
                        onSelectLab(LabDestination.AI_MUSIC_STUDIO)
                    }
                )
                LabDestination.TEMPLATES_STORE -> TemplatesStoreScreen(
                    studioVm = studioVm,
                    onOpenVideoEditor = onNavigateToVideoEditor
                )
                LabDestination.FONTS_LIBRARY -> FontsLibraryScreen(studioVm = studioVm)
                LabDestination.MATERIALS_LIBRARY -> MaterialsLibraryScreen(studioVm = studioVm)
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "المختبرات والاستوديوهات الحصرية",
                subtitle = "محركات الذكاء الاصطناعي، الألوان السينمائية، الخطوط، والصور"
            )
        }
        item {
            LabCard("AI Music Studio • استوديو الموسيقى", "حوّل فكرتك إلى موسيقى تسمعها — توليد نصي، موسيقى للفيديو والصور، وJingles", Icons.Default.MusicNote, ChampagneGold, "NEW STUDIO", "lab_card_ai_music") {
                onSelectLab(LabDestination.AI_MUSIC_STUDIO)
            }
        }
        item {
            LabCard("AI Studio (Gemini + Nano Banana)", "مساعد المونتاج، كتابة السيناريو، الترجمة التلقائية، وتوليد الصور المصغرة", Icons.Default.AutoAwesome, EmeraldPrimary, "EXCLUSIVE", "lab_card_ai") {
                onSelectLab(LabDestination.AI_STUDIO)
            }
        }
        item {
            LabCard("Smart Auto Edit Studio", "تحليل جودة الفيديوهات والاهتزاز والتشابه وبناء Timeline قابل للتعديل", Icons.Default.AutoFixHigh, ChampagneGold, "7 MODES", "lab_card_auto_edit") {
                onSelectLab(LabDestination.SMART_AUTO_EDIT)
            }
        }
        item {
            LabCard("Cinematic Color Lab & 3D LUT", "عجلات Lift/Gamma/Gain، مقارنة Before/After، استيراد وتصدير .CUBE", Icons.Default.ColorLens, EmeraldPrimary, "3D LUT", "lab_card_color") {
                onSelectLab(LabDestination.COLOR_LAB)
            }
        }
        item {
            LabCard("Motion Typography Studio", "نصوص عربية متحركة مع دعم التشكيل الكامل و9 حركات سينمائية", Icons.Default.TextFields, ChampagneGold, "RTL + AR", "lab_card_typography") {
                onSelectLab(LabDestination.MOTION_TYPOGRAPHY)
            }
        }
        item {
            LabCard("AI Beat Sync & Rhythm Editor", "تحليل نبض الإيقاع BPM والموجة الصوتية والقص المتزامن غير المدمر", Icons.Default.GraphicEq, EmeraldPrimary, "BPM SYNC", "lab_card_beat") {
                onSelectLab(LabDestination.BEAT_SYNC)
            }
        }
        item {
            LabCard("Photo Editor • محرر الصور الاحترافي", "قص، تدوير، عزل الخلفية، فلاتر، نصوص، تعديل بالذكاء وتصدير PNG/JPG/WEBP", Icons.Default.PhotoCamera, ChampagneGold, "PRO PHOTO", "lab_card_photo") {
                onSelectLab(LabDestination.PHOTO_EDITOR)
            }
        }
        item {
            LabCard("Templates Store • متجر القوالب", "13 فئة جاهزة + قوالبك المحفوظة القابلة للتعديل الكامل", Icons.Default.Style, EmeraldPrimary, "13 CATEGORIES", "lab_card_templates") {
                onSelectLab(LabDestination.TEMPLATES_STORE)
            }
        }
        item {
            LabCard("Google Fonts • مكتبة الخطوط", "28 خطاً عربياً وإنجليزياً مدمجاً دون إنترنت + استيراد TTF/OTF", Icons.Default.FontDownload, ChampagneGold, "28 FONTS", "lab_card_fonts") {
                onSelectLab(LabDestination.FONTS_LIBRARY)
            }
        }
        item {
            LabCard("Materials Library • مكتبة المواد والتراخيص", "خلفيات إسلامية، ملفات LUT، ومصادر التلاوات مع التراخيص", Icons.Default.Inventory2, EmeraldPrimary, "LICENSED", "lab_card_materials") {
                onSelectLab(LabDestination.MATERIALS_LIBRARY)
            }
        }
    }
}

@Composable
private fun LabCard(
    title: String,
    desc: String,
    icon: ImageVector,
    accent: Color,
    badge: String,
    testTag: String,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        borderColor = accent.copy(alpha = 0.45f),
        onClick = onClick
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    GoldAccentBadge(badge)
                }
                Spacer(Modifier.height(4.dp))
                Text(desc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
