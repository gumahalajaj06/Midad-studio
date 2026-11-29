package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.example.core.MidadMediaUtils
import com.example.designsystem.EmeraldPrimaryButton
import com.example.designsystem.GlassCard
import com.example.designsystem.GoldAccentBadge
import com.example.designsystem.ProSliderControl
import com.example.domain.TextAnimationPreset
import com.example.domain.TextOverlayItem
import com.example.filters.ColorLabEngine
import com.example.fonts.FontCategory
import com.example.imageeditor.PhotoExportFormat
import com.example.templates.TemplateCategory
import com.example.templates.TemplatesAndAssetsCatalog
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ObsidianBlack
import com.example.viewmodel.PhotoEditorViewModel
import com.example.viewmodel.StudioViewModel
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun ColorLabStudioScreen(studioVm: StudioViewModel) {
    val project by studioVm.currentProject.collectAsStateWithLifecycle()
    val previewFrame by studioVm.previewFrameBitmap.collectAsStateWithLifecycle()
    val activeLut by studioVm.activeLut.collectAsStateWithLifecycle()
    val customPresets by studioVm.colorPresets.collectAsStateWithLifecycle()

    val g = project.colorGrading
    var compareSplit by remember { mutableFloatStateOf(0.5f) }
    var showBeforeAfter by remember { mutableStateOf(true) }
    var presetNameInput by remember { mutableStateOf("") }

    val lutPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) studioVm.importCubeLutFromUri(uri)
    }
    val refMatchPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) studioVm.matchClipColorWithReference(uri)
    }

    val gradedBitmap = remember(previewFrame, g, activeLut) {
        previewFrame?.let { ColorLabEngine.applyColorGradingToBitmap(it, g, activeLut) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("مقارنة Before / After الحية", style = MaterialTheme.typography.titleMedium)
                    Switch(checked = showBeforeAfter, onCheckedChange = { showBeforeAfter = it })
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianBlack),
                    contentAlignment = Alignment.Center
                ) {
                    if (gradedBitmap != null && previewFrame != null) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            if (showBeforeAfter) {
                                Box(modifier = Modifier.weight(compareSplit.coerceIn(0.1f, 0.9f)).fillMaxSize()) {
                                    Image(bitmap = previewFrame!!.asImageBitmap(), contentDescription = "Before", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    GoldAccentBadge("Before", modifier = Modifier.align(Alignment.TopStart).padding(8.dp))
                                }
                            }
                            Box(modifier = Modifier.weight((1f - if (showBeforeAfter) compareSplit else 0f).coerceIn(0.1f, 1f)).fillMaxSize()) {
                                Image(bitmap = gradedBitmap.asImageBitmap(), contentDescription = "After", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                GoldAccentBadge("After", modifier = Modifier.align(Alignment.TopEnd).padding(8.dp))
                            }
                        }
                    } else {
                        Text("أضف مقطع فيديو أو صورة في المحرر لعرض مقارنة الألوان هنا", color = ChampagneGold, textAlign = TextAlign.Center, modifier = Modifier.padding(16.dp))
                    }
                }
                if (showBeforeAfter) {
                    Slider(value = compareSplit, onValueChange = { compareSplit = it }, valueRange = 0.15f..0.85f)
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("الأنماط السينمائية الـ 8 وملفات 3D .CUBE", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ColorLabEngine.cinematicPresets) { preset ->
                        FilterChip(selected = g.presetName == preset.presetName, onClick = { studioVm.applyColorPreset(preset) }, label = { Text(preset.presetName) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { lutPicker.launch("*/*") }, modifier = Modifier.weight(1f).testTag("import_cube_lut")) {
                        Icon(Icons.Default.UploadFile, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("استيراد .CUBE")
                    }
                    OutlinedButton(onClick = { studioVm.exportCurrentColorToCubeFile() }, modifier = Modifier.weight(1f).testTag("export_cube_lut")) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("تصدير .CUBE")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { studioVm.runSmartAutoColorBalance() }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("توازن تلقائي")
                    }
                    OutlinedButton(onClick = { refMatchPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Compare, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("مطابقة لقطة")
                    }
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("عجلات الألوان (Lift / Gamma / Gain) والضبط الاحترافي", style = MaterialTheme.typography.titleMedium)
                ProSliderControl("التعريض Exposure", g.exposure, -2f..2f, { v -> studioVm.updateColorGrading { it.copy(exposure = v) } }, String.format("%.2f", g.exposure))
                ProSliderControl("التباين Contrast", g.contrast, 0.5f..1.8f, { v -> studioVm.updateColorGrading { it.copy(contrast = v) } }, String.format("%.2f", g.contrast))
                ProSliderControl("التشبع Saturation", g.saturation, 0f..2f, { v -> studioVm.updateColorGrading { it.copy(saturation = v) } }, String.format("%.2f", g.saturation))
                ProSliderControl("الحيوية Vibrance", g.vibrance, -1f..1f, { v -> studioVm.updateColorGrading { it.copy(vibrance = v) } }, String.format("%.2f", g.vibrance))
                ProSliderControl("الحرارة Temp", g.temperature, -1f..1f, { v -> studioVm.updateColorGrading { it.copy(temperature = v) } }, String.format("%.2f", g.temperature))
                ProSliderControl("الصبغة Tint", g.tint, -1f..1f, { v -> studioVm.updateColorGrading { it.copy(tint = v) } }, String.format("%.2f", g.tint))
                ProSliderControl("الإضاءة Highlights", g.highlights, -1f..1f, { v -> studioVm.updateColorGrading { it.copy(highlights = v) } }, String.format("%.2f", g.highlights))
                ProSliderControl("الظلال Shadows", g.shadows, -1f..1f, { v -> studioVm.updateColorGrading { it.copy(shadows = v) } }, String.format("%.2f", g.shadows))
                ProSliderControl("البياض Whites", g.whites, -1f..1f, { v -> studioVm.updateColorGrading { it.copy(whites = v) } }, String.format("%.2f", g.whites))
                ProSliderControl("السواد Blacks", g.blacks, -1f..1f, { v -> studioVm.updateColorGrading { it.copy(blacks = v) } }, String.format("%.2f", g.blacks))
                ProSliderControl("عجلة الظلال (Lift Blue)", g.liftRgb.getOrElse(2) { 0f }, -0.6f..0.6f, { b -> studioVm.updateColorGrading { it.copy(liftRgb = listOf(it.liftRgb[0], it.liftRgb[1], b)) } }, String.format("%.2f", g.liftRgb.getOrElse(2) { 0f }))
                ProSliderControl("عجلة الأضواء (Gain Red)", g.gainRgb.getOrElse(0) { 0f }, -0.6f..0.6f, { r -> studioVm.updateColorGrading { it.copy(gainRgb = listOf(r, it.gainRgb[1], it.gainRgb[2])) } }, String.format("%.2f", g.gainRgb.getOrElse(0) { 0f }))
                ProSliderControl("الحدة Sharpen", g.sharpen, 0f..1f, { v -> studioVm.updateColorGrading { it.copy(sharpen = v) } }, "${(g.sharpen * 100).toInt()}%")
                ProSliderControl("الحبوب Grain", g.grain, 0f..1f, { v -> studioVm.updateColorGrading { it.copy(grain = v) } }, "${(g.grain * 100).toInt()}%")
                ProSliderControl("Vignette", g.vignette, 0f..1f, { v -> studioVm.updateColorGrading { it.copy(vignette = v) } }, "${(g.vignette * 100).toInt()}%")

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = presetNameInput, onValueChange = { presetNameInput = it }, label = { Text("اسم النمط المخصص") }, modifier = Modifier.weight(1f), singleLine = true)
                    EmeraldPrimaryButton(
                        text = "حفظ (${customPresets.size})",
                        onClick = {
                            if (presetNameInput.isNotBlank()) {
                                studioVm.saveCustomColorPreset(presetNameInput)
                                presetNameInput = ""
                            }
                        }
                    )
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun MotionTypographyStudioScreen(
    studioVm: StudioViewModel,
    onOpenVideoEditor: () -> Unit
) {
    var textInput by remember { mutableStateOf("بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ • اصنع رؤيتك") }
    var selectedFontId by remember { mutableStateOf("cairo") }
    var selectedAnim by remember { mutableStateOf(TextAnimationPreset.CINEMATIC_REVEAL) }
    var fontSizeSp by remember { mutableFloatStateOf(30f) }
    var letterSpacingSp by remember { mutableFloatStateOf(0f) }
    var glowIntensity by remember { mutableFloatStateOf(0.5f) }
    var selectedColorHex by remember { mutableStateOf("#F4F6F7") }
    var animTick by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(selectedAnim, textInput) {
        while (true) {
            animTick = 0f
            for (step in 1..40) {
                animTick = step / 40f
                delay(75L)
            }
            delay(800L)
        }
    }

    val fontFamily = remember(selectedFontId) { studioVm.fontCatalog.resolveFontById(selectedFontId).toComposeFontFamily() }
    val displaySlice = when (selectedAnim) {
        TextAnimationPreset.TYPEWRITER, TextAnimationPreset.LETTER_REVEAL ->
            textInput.take((textInput.length * animTick).toInt().coerceAtLeast(1))
        TextAnimationPreset.WORD_BY_WORD -> {
            val words = textInput.split(" ")
            words.take((words.size * animTick).toInt().coerceAtLeast(1)).joinToString(" ")
        }
        else -> textInput
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(ObsidianBlack)
                    .border(1.dp, ChampagneGold.copy(alpha = 0.5f), RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = displaySlice,
                    fontFamily = fontFamily,
                    fontSize = fontSizeSp.sp,
                    letterSpacing = letterSpacingSp.sp,
                    color = Color(AndroidColor.parseColor(selectedColorHex)),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = textInput,
                    onValueChange = { textInput = it },
                    label = { Text("النص العربي (مع التشكيل) أو الإنجليزي") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text("الحركة (9 أنماط سينمائية)", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TextAnimationPreset.entries) { anim ->
                        FilterChip(selected = selectedAnim == anim, onClick = { selectedAnim = anim }, label = { Text(anim.labelAr) })
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("الخط", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(studioVm.fontCatalog.bundledFonts) { f ->
                        FilterChip(selected = selectedFontId == f.id, onClick = { selectedFontId = f.id }, label = { Text(f.familyName) })
                    }
                }
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("#F4F6F7" to "أبيض نقي", "#D6B66C" to "ذهبي", "#00C896" to "زمردي", "#FF7080" to "قرمزي")) { (hex, label) ->
                        FilterChip(selected = selectedColorHex == hex, onClick = { selectedColorHex = hex }, label = { Text(label) })
                    }
                }
                ProSliderControl("حجم الخط", fontSizeSp, 18f..54f, { fontSizeSp = it }, "${fontSizeSp.toInt()} sp")
                ProSliderControl("تباعد الحروف", letterSpacingSp, 0f..6f, { letterSpacingSp = it }, "${letterSpacingSp.toInt()} sp")
                ProSliderControl("شدة التوهج Glow", glowIntensity, 0f..1f, { glowIntensity = it }, "${(glowIntensity * 100).toInt()}%")

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            studioVm.saveTypographyPreset(
                                "Typography ${selectedAnim.labelAr}",
                                TextOverlayItem("tmp", textInput, selectedFontId, fontSizeSp, letterSpacingSp, selectedColorHex, animation = selectedAnim, glowIntensity = glowIntensity)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.BookmarkAdd, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("حفظ كنمط")
                    }
                    EmeraldPrimaryButton(
                        text = "إدراج في الفيديو",
                        icon = Icons.Default.TextFields,
                        onClick = {
                            studioVm.addOrUpdateTextOverlay(textInput, selectedFontId, fontSizeSp, letterSpacingSp, selectedColorHex, "#090B0D", glowIntensity, selectedAnim)
                            onOpenVideoEditor()
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "motion_type_apply_button"
                    )
                }
            }
        }
    }
}

@Composable
fun PhotoEditorStudioScreen(
    photoVm: PhotoEditorViewModel,
    onOpenAiMusicForPhoto: ((android.net.Uri?) -> Unit)? = null
) {
    val previewBmp by photoVm.previewBitmap.collectAsStateWithLifecycle()
    val currentImageUri by photoVm.currentImageUri.collectAsStateWithLifecycle()
    val state by photoVm.editState.collectAsStateWithLifecycle()
    val isProcessing by photoVm.isProcessing.collectAsStateWithLifecycle()
    val statusMsg by photoVm.statusMessage.collectAsStateWithLifecycle()

    var textLayerInput by remember { mutableStateOf("") }
    var aiEditInstruction by remember { mutableStateOf("") }
    var selectedFormat by remember { mutableStateOf(PhotoExportFormat.PNG) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) photoVm.loadImage(uri)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(ObsidianBlack),
                contentAlignment = Alignment.Center
            ) {
                if (previewBmp != null) {
                    Image(
                        bitmap = previewBmp!!.asImageBitmap(),
                        contentDescription = "Photo Preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    OutlinedButton(
                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.testTag("photo_pick_button")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("اختيار صورة من المعرض")
                    }
                }
                if (isProcessing) {
                    CircularProgressIndicator(color = EmeraldPrimary)
                }
            }
        }

        if (statusMsg != null) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = EmeraldPrimary) {
                    Text(statusMsg!!, color = EmeraldPrimary)
                }
            }
        }

        if (previewBmp != null) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f)) {
                            Text("تغيير الصورة")
                        }
                        OutlinedButton(onClick = { photoVm.updateState { it.copy(rotationDeg = (it.rotationDeg + 90f) % 360f) } }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.RotateRight, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("تدوير 90°")
                        }
                        OutlinedButton(onClick = { photoVm.updateState { it.copy(flipH = !it.flipH) } }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Flip, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("قلب")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    ProSliderControl("قص الأطراف (Crop)", state.cropLeft, 0f..0.28f, { v ->
                        photoVm.updateState { it.copy(cropLeft = v, cropTop = v, cropRight = 1f - v, cropBottom = 1f - v) }
                    }, "${(state.cropLeft * 200).toInt()}%")
                    ProSliderControl("الضبابية (Blur)", state.blurRadius.toFloat(), 0f..14f, { r ->
                        photoVm.updateState { it.copy(blurRadius = r.toInt()) }
                    }, "${state.blurRadius}")
                    ProSliderControl("سمك الإطار (Border)", state.borderWidthPx, 0f..24f, { b ->
                        photoVm.updateState { it.copy(borderWidthPx = b) }
                    }, "${state.borderWidthPx.toInt()} px")
                    ProSliderControl("التعريض Exposure", state.colorSettings.exposure, -1.5f..1.5f, { e ->
                        photoVm.updateState { it.copy(colorSettings = it.colorSettings.copy(exposure = e)) }
                    }, String.format("%.2f", state.colorSettings.exposure))
                    ProSliderControl("التشبع Saturation", state.colorSettings.saturation, 0f..2f, { s ->
                        photoVm.updateState { it.copy(colorSettings = it.colorSettings.copy(saturation = s)) }
                    }, String.format("%.2f", state.colorSettings.saturation))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("عزل الموضوع وإزالة الخلفية", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = state.removeBackgroundEnabled, onCheckedChange = { en -> photoVm.updateState { it.copy(removeBackgroundEnabled = en) } })
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ColorLabEngine.cinematicPresets) { preset ->
                            FilterChip(
                                selected = state.colorSettings.presetName == preset.presetName,
                                onClick = { photoVm.updateState { it.copy(colorSettings = preset) } },
                                label = { Text(preset.presetName) }
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = textLayerInput, onValueChange = { textLayerInput = it }, label = { Text("نص على الصورة") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedButton(onClick = {
                            photoVm.addTextLayer(textLayerInput, AndroidColor.WHITE)
                            textLayerInput = ""
                        }) { Text("إضافة") }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = aiEditInstruction, onValueChange = { aiEditInstruction = it }, label = { Text("تعديل الصورة بالذكاء (مثلاً: أضف إضاءة سينمائية)") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedButton(onClick = { photoVm.editCurrentImageWithAi(aiEditInstruction) }) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null)
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PhotoExportFormat.entries.forEach { fmt ->
                            FilterChip(selected = selectedFormat == fmt, onClick = { selectedFormat = fmt }, label = { Text(fmt.ext.uppercase()) })
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        EmeraldPrimaryButton(
                            text = "حفظ ${selectedFormat.ext.uppercase()}",
                            icon = Icons.Default.Download,
                            onClick = { photoVm.exportPhoto(selectedFormat, shareAfter = false) },
                            modifier = Modifier.weight(1f),
                            testTag = "photo_export_button"
                        )
                        OutlinedButton(
                            onClick = { photoVm.exportPhoto(selectedFormat, shareAfter = true) },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("حفظ ومشاركة")
                        }
                    }
                    if (onOpenAiMusicForPhoto != null) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onOpenAiMusicForPhoto(currentImageUri) },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("photo_open_ai_music")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("توليد موسيقى بالذكاء لهذه الصورة")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun TemplatesStoreScreen(
    studioVm: StudioViewModel,
    onOpenVideoEditor: () -> Unit
) {
    var selectedCat by remember { mutableStateOf(TemplateCategory.ALL) }
    val userTemplates by studioVm.userTemplates.collectAsStateWithLifecycle()
    var customTitle by remember { mutableStateOf("") }

    val shown = remember(selectedCat) {
        if (selectedCat == TemplateCategory.ALL) TemplatesAndAssetsCatalog.builtInTemplates
        else TemplatesAndAssetsCatalog.builtInTemplates.filter { it.category == selectedCat }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(TemplateCategory.entries) { cat ->
                    FilterChip(selected = selectedCat == cat, onClick = { selectedCat = cat }, label = { Text(cat.labelAr) })
                }
            }
        }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = ChampagneGold.copy(alpha = 0.5f)) {
                Text("حفظ مشروعك الحالي كقالب قابل لإعادة الاستخدام", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = customTitle, onValueChange = { customTitle = it }, label = { Text("اسم القالب") }, modifier = Modifier.weight(1f), singleLine = true)
                    EmeraldPrimaryButton(
                        text = "حفظ",
                        onClick = {
                            studioVm.saveCurrentProjectAsUserTemplate(customTitle, selectedCat.labelAr, "قالب مخصص من مِداد ستوديو")
                            customTitle = ""
                        }
                    )
                }
            }
        }
        if (userTemplates.isNotEmpty()) {
            item { Text("قوالبي المحفوظة (${userTemplates.size})", style = MaterialTheme.typography.titleMedium, color = ChampagneGold) }
            items(userTemplates, key = { it.id }) { ut ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        studioVm.openUserTemplate(ut)
                        onOpenVideoEditor()
                    }
                ) {
                    Text(ut.title, style = MaterialTheme.typography.titleMedium)
                    Text("${ut.category} • ${ut.aspectRatio}", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                }
            }
        }
        items(shown, key = { it.id }) { tpl ->
            GlassCard(
                modifier = Modifier.fillMaxWidth().testTag("store_tpl_${tpl.id}"),
                onClick = {
                    studioVm.openTemplate(tpl)
                    onOpenVideoEditor()
                }
            ) {
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    GoldAccentBadge(tpl.category.labelAr)
                    Text(tpl.aspectRatio.label, style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                }
                Spacer(Modifier.height(6.dp))
                Text("${tpl.titleAr} (${tpl.titleEn})", style = MaterialTheme.typography.titleMedium)
                Text(tpl.descriptionAr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun FontsLibraryScreen(studioVm: StudioViewModel) {
    val favoriteIds by studioVm.favoriteFontIds.collectAsStateWithLifecycle()
    val customFonts by studioVm.customFonts.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(FontCategory.ALL) }
    var previewSizeSp by remember { mutableFloatStateOf(20f) }
    var previewSpacingSp by remember { mutableFloatStateOf(0f) }
    var customPreviewText by remember { mutableStateOf("بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ • اصنع رؤيتك") }

    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) studioVm.importCustomFont(uri)
    }

    val allFonts = remember(customFonts) {
        studioVm.fontCatalog.bundledFonts + customFonts.map {
            com.example.fonts.StudioFontItem(it.fontId, it.displayName, it.displayName, it.isArabic, FontCategory.CUSTOM, customFilePath = it.filePath)
        }
    }

    val filtered = remember(allFonts, query, selectedCategory) {
        allFonts.filter { f ->
            (selectedCategory == FontCategory.ALL || f.category == selectedCategory) &&
                (query.isBlank() || f.displayName.contains(query, ignoreCase = true) || f.familyName.contains(query, ignoreCase = true))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("بحث في ${allFonts.size} خطاً...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedButton(onClick = { fontPicker.launch("*/*") }, modifier = Modifier.height(54.dp).testTag("import_font_button")) {
                        Icon(Icons.Default.FontDownload, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("TTF/OTF")
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = customPreviewText, onValueChange = { customPreviewText = it }, label = { Text("نص المعاينة الحي (يدعم التشكيل)") }, modifier = Modifier.fillMaxWidth())
                ProSliderControl("حجم المعاينة", previewSizeSp, 14f..34f, { previewSizeSp = it }, "${previewSizeSp.toInt()} sp")
                ProSliderControl("تباعد الحروف", previewSpacingSp, 0f..5f, { previewSpacingSp = it }, "${previewSpacingSp.toInt()} sp")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(FontCategory.entries) { cat ->
                        FilterChip(selected = selectedCategory == cat, onClick = { selectedCategory = cat }, label = { Text(cat.labelAr) })
                    }
                }
            }
        }
        items(filtered, key = { it.id }) { font ->
            val isFav = font.id in favoriteIds
            val family = remember(font.id, font.customFilePath) { font.toComposeFontFamily() }
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(font.displayName, style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                        Text("${font.category.labelAr} • متوفر دون إنترنت", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                    }
                    IconButton(onClick = { studioVm.toggleFavoriteFont(font.id, isFav) }) {
                        Icon(if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder, contentDescription = "مفضلة", tint = ChampagneGold)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (font.isArabic) customPreviewText else font.sampleEnglish,
                    fontFamily = family,
                    fontSize = previewSizeSp.sp,
                    letterSpacing = previewSpacingSp.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun MaterialsLibraryScreen(studioVm: StudioViewModel) {
    val context = LocalContext.current
    val downloaded by studioVm.downloadedAssets.collectAsStateWithLifecycle()
    val quranCacheSize = remember(downloaded) {
        MidadMediaUtils.computeDirectorySizeBytes(MidadMediaUtils.getQuranCacheDir(context))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = EmeraldPrimary.copy(alpha = 0.5f)) {
                Text("مكتبة المواد والتراخيص الشفافة", style = MaterialTheme.typography.titleMedium)
                Text(
                    "حجم التلاوات والوسائط المخزنة محلياً: ${MidadMediaUtils.formatFileSize(quranCacheSize)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChampagneGold
                )
            }
        }
        items(TemplatesAndAssetsCatalog.licensedMaterials, key = { it.id }) { mat ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    GoldAccentBadge(mat.category)
                    Text(mat.metadataTag, style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                }
                Spacer(Modifier.height(6.dp))
                Text(mat.titleAr, style = MaterialTheme.typography.titleMedium)
                Text(mat.descriptionAr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Text("الترخيص: ${mat.licenseName} • المصدر: ${mat.sourceName}", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
            }
        }
    }
}
