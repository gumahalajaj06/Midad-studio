package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.common.util.UnstableApi
import com.example.core.DeviceMediaCapabilities
import com.example.core.MidadMediaUtils
import com.example.designsystem.EmeraldPrimaryButton
import com.example.designsystem.GlassCard
import com.example.designsystem.ProSliderControl
import com.example.domain.AudioClipItem
import com.example.domain.BlendModeType
import com.example.domain.EasingType
import com.example.domain.ExportContainerFormat
import com.example.domain.ExportJobStatus
import com.example.domain.ExportQualityMode
import com.example.domain.ExportRequestConfig
import com.example.domain.ExportResolution
import com.example.domain.MidadProject
import com.example.domain.TextAnimationPreset
import com.example.domain.TransitionType
import com.example.domain.VideoClipItem
import com.example.domain.VideoCodecType
import com.example.domain.VideoEffectType
import com.example.filters.ColorLabEngine
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorCrimson
import com.example.viewmodel.StudioViewModel

@OptIn(UnstableApi::class)
@Composable
fun VideoTransformPanel(
    clip: VideoClipItem?,
    studioVm: StudioViewModel
) {
    val pipPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) studioVm.addMediaUrisToTimeline(listOf(uri), trackIndex = 1)
    }
    if (clip == null) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text("اختر أو أضف مقطع فيديو من الزر أعلاه لتعديل القص، السرعة، التثبيت، الكروما، والـ Keyframes.")
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(onClick = {
                pipPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
            }) {
                Icon(Icons.Default.Layers, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("إضافة طبقة تراكب PiP")
            }
        }
        return
    }

    var selectedEasing by remember { mutableStateOf(EasingType.BEZIER) }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Text("تحرير المقطع: ${clip.displayName}", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                OutlinedButton(
                    onClick = { studioVm.splitSelectedVideoClipAtPlayhead() },
                    modifier = Modifier.testTag("tool_split_clip")
                ) {
                    Icon(Icons.Default.CallSplit, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("تقسيم")
                }
            }
            item {
                OutlinedButton(onClick = { studioVm.duplicateSelectedVideoClip() }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("تكرار")
                }
            }
            item {
                OutlinedButton(onClick = { studioVm.updateSelectedVideoClip { it.copy(rotationDeg = (it.rotationDeg + 90f) % 360f) } }) {
                    Icon(Icons.Default.RotateRight, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("تدوير 90°")
                }
            }
            item {
                OutlinedButton(onClick = { studioVm.updateSelectedVideoClip { it.copy(flipHorizontal = !it.flipHorizontal) } }) {
                    Icon(Icons.Default.Flip, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("قلب أفقي")
                }
            }
            item {
                OutlinedButton(onClick = { studioVm.addFreezeFrameFromPlayhead() }) {
                    Icon(Icons.Default.Pause, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("تجميد إطار")
                }
            }
            item {
                OutlinedButton(onClick = {
                    pipPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                }) {
                    Icon(Icons.Default.Layers, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("إضافة PiP")
                }
            }
            item {
                OutlinedButton(onClick = { studioVm.deleteSelectedVideoClip() }) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = ErrorCrimson)
                    Spacer(Modifier.width(4.dp))
                    Text("حذف", color = ErrorCrimson)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        ProSliderControl(
            label = "بداية القص (Trim Start)",
            value = clip.trimStartMs.toFloat(),
            valueRange = 0f..(clip.sourceDurationMs - 400L).coerceAtLeast(100L).toFloat(),
            onValueChange = { s ->
                studioVm.updateSelectedVideoClip { c -> c.copy(trimStartMs = s.toLong().coerceAtMost(c.trimEndMs - 300L)) }
            },
            formattedValue = MidadMediaUtils.formatDuration(clip.trimStartMs)
        )
        ProSliderControl(
            label = "نهاية القص (Trim End)",
            value = clip.trimEndMs.toFloat(),
            valueRange = (clip.trimStartMs + 300L).toFloat()..clip.sourceDurationMs.coerceAtLeast(500L).toFloat(),
            onValueChange = { e ->
                studioVm.updateSelectedVideoClip { c -> c.copy(trimEndMs = e.toLong().coerceAtLeast(c.trimStartMs + 300L)) }
            },
            formattedValue = MidadMediaUtils.formatDuration(clip.trimEndMs)
        )
        ProSliderControl(
            label = "السرعة (Slow Motion / Speed)",
            value = clip.speed,
            valueRange = 0.25f..4f,
            onValueChange = { sp -> studioVm.updateSelectedVideoClip { it.copy(speed = sp) } },
            formattedValue = String.format("%.2fx", clip.speed)
        )
        ProSliderControl(
            label = "الشفافية (Opacity)",
            value = clip.opacity,
            valueRange = 0.05f..1f,
            onValueChange = { op -> studioVm.updateSelectedVideoClip { it.copy(opacity = op) } },
            formattedValue = "${(clip.opacity * 100).toInt()}%"
        )
        ProSliderControl(
            label = "تثبيت الاهتزاز (Stabilization)",
            value = clip.stabilizationStrength,
            valueRange = 0f..1f,
            onValueChange = { st -> studioVm.updateSelectedVideoClip { it.copy(stabilizationStrength = st) } },
            formattedValue = "${(clip.stabilizationStrength * 100).toInt()}%"
        )
        ProSliderControl(
            label = "القص الهندسي (Crop Zoom)",
            value = clip.cropLeft,
            valueRange = 0f..0.3f,
            onValueChange = { v ->
                studioVm.updateSelectedVideoClip { it.copy(cropLeft = v, cropTop = v, cropRight = 1f - v, cropBottom = 1f - v) }
            },
            formattedValue = "${(clip.cropLeft * 200).toInt()}%"
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("كروما / عزل الشاشة الخضراء", style = MaterialTheme.typography.bodyMedium)
            Switch(
                checked = clip.chromaKeyEnabled,
                onCheckedChange = { enabled -> studioVm.updateSelectedVideoClip { it.copy(chromaKeyEnabled = enabled) } }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("عكس التشغيل (Reverse) / تأطير تلقائي", style = MaterialTheme.typography.bodyMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = clip.isReversed,
                    onCheckedChange = { r -> studioVm.updateSelectedVideoClip { it.copy(isReversed = r) } }
                )
                Text("عكس", style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.width(6.dp))
                Checkbox(
                    checked = clip.autoReframe,
                    onCheckedChange = { ar -> studioVm.updateSelectedVideoClip { it.copy(autoReframe = ar) } }
                )
                Text("Reframe", style = MaterialTheme.typography.labelSmall)
            }
        }

        Text("وضع الدمج (Blend Mode)", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(BlendModeType.entries) { bm ->
                FilterChip(
                    selected = clip.blendMode == bm,
                    onClick = { studioVm.updateSelectedVideoClip { it.copy(blendMode = bm) } },
                    label = { Text(bm.label) }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text("الإطارات المفتاحية (Keyframes: ${clip.keyframes.size})", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(EasingType.entries) { e ->
                FilterChip(
                    selected = selectedEasing == e,
                    onClick = { selectedEasing = e },
                    label = { Text(e.labelAr) }
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        EmeraldPrimaryButton(
            text = "إضافة Keyframe عند موضع التشغيل",
            icon = Icons.Default.BookmarkAdd,
            onClick = {
                studioVm.addKeyframeToSelectedClip(
                    posX = clip.offsetX,
                    posY = clip.offsetY,
                    scale = clip.scaleX,
                    rotationDeg = clip.rotationDeg,
                    opacity = clip.opacity,
                    easing = selectedEasing
                )
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "add_keyframe_button"
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
fun EffectsAndTransitionsPanel(
    clip: VideoClipItem?,
    studioVm: StudioViewModel
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        if (clip == null) {
            Text("أضف مقطع فيديو أولاً لتطبيق المؤثرات البصرية والانتقالات الحقيقية.")
            return@GlassCard
        }
        Text("المؤثرات البصرية (معاينة + تصدير فعلي)", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(VideoEffectType.entries) { eff ->
                FilterChip(
                    selected = clip.effect == eff,
                    onClick = { studioVm.updateSelectedVideoClip { it.copy(effect = eff) } },
                    label = { Text(eff.labelAr) }
                )
            }
        }
        ProSliderControl(
            label = "شدة المؤثر",
            value = clip.effectIntensity,
            valueRange = 0f..1f,
            onValueChange = { v -> studioVm.updateSelectedVideoClip { it.copy(effectIntensity = v) } },
            formattedValue = "${(clip.effectIntensity * 100).toInt()}%"
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text("الانتقالات (Transitions)", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(TransitionType.entries) { tr ->
                FilterChip(
                    selected = clip.transitionIn == tr,
                    onClick = { studioVm.updateSelectedVideoClip { it.copy(transitionIn = tr) } },
                    label = { Text(tr.labelAr) }
                )
            }
        }
        ProSliderControl(
            label = "مدة الانتقال",
            value = clip.transitionDurationMs.toFloat(),
            valueRange = 200f..2000f,
            onValueChange = { d -> studioVm.updateSelectedVideoClip { it.copy(transitionDurationMs = d.toLong()) } },
            formattedValue = "${clip.transitionDurationMs} ms"
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
fun QuickColorGradingPanel(
    project: MidadProject,
    studioVm: StudioViewModel
) {
    val g = project.colorGrading
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("تصحيح الألوان السريع (${g.presetName})", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = { studioVm.runSmartAutoColorBalance() }) {
                Text("تحسين تلقائي")
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ColorLabEngine.cinematicPresets) { preset ->
                FilterChip(
                    selected = g.presetName == preset.presetName,
                    onClick = { studioVm.applyColorPreset(preset) },
                    label = { Text(preset.presetName) }
                )
            }
        }
        ProSliderControl("التعريض Exposure", g.exposure, -1.5f..1.5f, { v -> studioVm.updateColorGrading { it.copy(exposure = v) } }, String.format("%.2f EV", g.exposure))
        ProSliderControl("التباين Contrast", g.contrast, 0.5f..1.7f, { v -> studioVm.updateColorGrading { it.copy(contrast = v) } }, String.format("%.2f", g.contrast))
        ProSliderControl("التشبع Saturation", g.saturation, 0f..1.8f, { v -> studioVm.updateColorGrading { it.copy(saturation = v) } }, String.format("%.2f", g.saturation))
        ProSliderControl("حرارة اللون Temp", g.temperature, -1f..1f, { v -> studioVm.updateColorGrading { it.copy(temperature = v) } }, String.format("%.2f", g.temperature))
        ProSliderControl("الصبغة Tint", g.tint, -1f..1f, { v -> studioVm.updateColorGrading { it.copy(tint = v) } }, String.format("%.2f", g.tint))
        ProSliderControl("الإطار المعتم Vignette", g.vignette, 0f..0.8f, { v -> studioVm.updateColorGrading { it.copy(vignette = v) } }, "${(g.vignette * 100).toInt()}%")
    }
}

@OptIn(UnstableApi::class)
@Composable
fun AudioStudioPanel(
    audioClip: AudioClipItem?,
    isRecording: Boolean,
    studioVm: StudioViewModel,
    onOpenAiMusicForVideo: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) studioVm.addAudioUriToTimeline(uri)
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) studioVm.toggleVoiceRecording()
        else studioVm.showMessage("يرجى منح إذن الميكروفون لتسجيل التعليق الصوتي")
    }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Text("استوديو الصوت والتعليق", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { audioPicker.launch("audio/*") },
                modifier = Modifier.weight(1f).testTag("pick_audio_button")
            ) {
                Icon(Icons.Default.Audiotrack, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("إضافة صوت")
            }
            OutlinedButton(
                onClick = { studioVm.extractAudioFromSelectedVideo() },
                modifier = Modifier.weight(1f).testTag("extract_audio_button")
            ) {
                Icon(Icons.Default.Download, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("استخراج صوت")
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = {
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                if (granted) studioVm.toggleVoiceRecording()
                else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            modifier = Modifier.fillMaxWidth().testTag("voice_record_button"),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isRecording) ErrorCrimson else EmeraldPrimary
            )
        ) {
            Icon(if (isRecording) Icons.Default.Stop else Icons.Default.Mic, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (isRecording) "إيقاف وحفظ التعليق الصوتي" else "تسجيل تعليق صوتي (Voiceover)")
        }

        if (audioClip != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Text("المسار: ${audioClip.title}", style = MaterialTheme.typography.labelLarge, color = ChampagneGold)
            ProSliderControl("مستوى الصوت", audioClip.volume, 0f..2f, { v -> studioVm.updateSelectedAudioClip { it.copy(volume = v) } }, "${(audioClip.volume * 100).toInt()}%")
            ProSliderControl("الدرجة (Pitch)", audioClip.pitchSemitones, -6f..6f, { p -> studioVm.updateSelectedAudioClip { it.copy(pitchSemitones = p) } }, String.format("%+.1f st", audioClip.pitchSemitones))
            ProSliderControl("إزالة الضوضاء (Noise Gate)", audioClip.noiseReduction, 0f..1f, { n -> studioVm.updateSelectedAudioClip { it.copy(noiseReduction = n) } }, "${(audioClip.noiseReduction * 100).toInt()}%")
            ProSliderControl("الصدى والريفيرب (Reverb)", audioClip.reverbMix, 0f..0.6f, { r -> studioVm.updateSelectedAudioClip { it.copy(reverbMix = r) } }, "${(audioClip.reverbMix * 100).toInt()}%")
            ProSliderControl("دخول ناعم (Fade In)", audioClip.fadeInMs.toFloat(), 0f..4000f, { f -> studioVm.updateSelectedAudioClip { it.copy(fadeInMs = f.toLong()) } }, "${audioClip.fadeInMs} ms")
            ProSliderControl("خروج ناعم (Fade Out)", audioClip.fadeOutMs.toFloat(), 0f..4000f, { f -> studioVm.updateSelectedAudioClip { it.copy(fadeOutMs = f.toLong()) } }, "${audioClip.fadeOutMs} ms")

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("ضاغط الصوت (Compressor) & Ducking", style = MaterialTheme.typography.bodyMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = audioClip.compressorEnabled,
                        onCheckedChange = { c -> studioVm.updateSelectedAudioClip { it.copy(compressorEnabled = c) } }
                    )
                    Text("Comp", style = MaterialTheme.typography.labelSmall)
                    Checkbox(
                        checked = audioClip.duckingEnabled,
                        onCheckedChange = { d -> studioVm.updateSelectedAudioClip { it.copy(duckingEnabled = d) } }
                    )
                    Text("Duck", style = MaterialTheme.typography.labelSmall)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("تكرار الموسيقى تلقائياً (Loop)", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = audioClip.loopEnabled,
                    onCheckedChange = { studioVm.toggleSelectedAudioLoop() }
                )
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedButton(onClick = { studioVm.splitSelectedAudioClipAtPlayhead() }) {
                        Icon(Icons.Default.CallSplit, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("تقسيم الصوت")
                    }
                }
                item {
                    OutlinedButton(onClick = { studioVm.shiftSelectedAudioClip(-500L) }) {
                        Text("تقديم 0.5s-")
                    }
                }
                item {
                    OutlinedButton(onClick = { studioVm.shiftSelectedAudioClip(500L) }) {
                        Text("تأخير +0.5s")
                    }
                }
                item {
                    OutlinedButton(onClick = { studioVm.deleteSelectedAudioClip() }) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = ErrorCrimson)
                        Spacer(Modifier.width(4.dp))
                        Text("حذف", color = ErrorCrimson)
                    }
                }
            }
        }
        if (onOpenAiMusicForVideo != null) {
            Spacer(modifier = Modifier.height(10.dp))
            EmeraldPrimaryButton(
                text = "توليد موسيقى بالذكاء الاصطناعي لهذا الفيديو",
                icon = Icons.Default.Audiotrack,
                onClick = onOpenAiMusicForVideo,
                modifier = Modifier.fillMaxWidth(),
                testTag = "audio_panel_open_ai_music"
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun TextAndSubtitlesPanel(
    project: MidadProject,
    studioVm: StudioViewModel
) {
    var headline by remember { mutableStateOf("اصنع رؤيتك مع مِداد") }
    var selectedAnim by remember { mutableStateOf(TextAnimationPreset.CINEMATIC_REVEAL) }
    var selectedFontId by remember { mutableStateOf("cairo") }

    val srtPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) studioVm.importSrtFromUri(uri)
    }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Text("النصوص والملصقات والترجمة (SRT)", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = headline,
            onValueChange = { headline = it },
            label = { Text("نص العنوان (يدعم التشكيل)") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(studioVm.fontCatalog.bundledFonts.take(10)) { f ->
                FilterChip(
                    selected = selectedFontId == f.id,
                    onClick = { selectedFontId = f.id },
                    label = { Text(f.familyName) }
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(TextAnimationPreset.entries) { anim ->
                FilterChip(
                    selected = selectedAnim == anim,
                    onClick = { selectedAnim = anim },
                    label = { Text(anim.labelAr) }
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        EmeraldPrimaryButton(
            text = "إضافة النص إلى Timeline",
            icon = Icons.Default.TextFields,
            onClick = {
                studioVm.addOrUpdateTextOverlay(
                    text = headline,
                    fontId = selectedFontId,
                    fontSizeSp = 32f,
                    letterSpacingSp = 0f,
                    colorHex = "#F4F6F7",
                    outlineColorHex = "#090B0D",
                    glowIntensity = 0.4f,
                    animation = selectedAnim
                )
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "add_text_overlay_button"
        )

        Spacer(modifier = Modifier.height(10.dp))
        Text("ملصقات سريعة", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val stickers = listOf("نجمة ذهبية" to "✦", "إطار سينما" to "🎬", "ميكروفون" to "🎙", "هلال" to "☾", "صوت" to "♫", "لايك" to "★")
            items(stickers) { (label, sym) ->
                FilterChip(
                    selected = false,
                    onClick = { studioVm.addStickerOverlay(label, sym) },
                    label = { Text("$sym $label") }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { srtPicker.launch("*/*") },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Subtitles, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("استيراد SRT")
            }
            OutlinedButton(
                onClick = {
                    val res = studioVm.exportSubtitlesToSrtFile()
                    if (res.isSuccess) studioVm.showMessage("تم حفظ ملف: ${res.getOrThrow().name}")
                    else studioVm.showMessage(res.exceptionOrNull()?.localizedMessage ?: "لا توجد ترجمات")
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Download, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("تصدير SRT (${project.subtitles.size})")
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun ExportProjectDialog(
    project: MidadProject,
    capabilities: DeviceMediaCapabilities,
    exportStatus: ExportJobStatus,
    onDismiss: () -> Unit,
    onStartExport: (ExportRequestConfig) -> Unit,
    onCancelExport: () -> Unit,
    onShareOutput: (String) -> Unit
) {
    var selectedRes by remember { mutableStateOf(ExportResolution.RES_1080P) }
    var selectedFps by remember { mutableIntStateOf(30) }
    var selectedCodec by remember { mutableStateOf(VideoCodecType.H264) }
    var selectedContainer by remember { mutableStateOf(ExportContainerFormat.MP4) }
    var selectedQuality by remember { mutableStateOf(ExportQualityMode.BALANCED) }
    var customBitrate by remember { mutableFloatStateOf(12f) }
    var backgroundMode by remember { mutableStateOf(false) }

    val fpsChoices = listOf(24, 30, 60, 120).filter { it <= capabilities.maxFps }

    AlertDialog(
        onDismissRequest = {
            if (exportStatus !is ExportJobStatus.Running) onDismiss()
        },
        title = { Text("تصدير الفيديو الاحترافي") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (exportStatus) {
                    is ExportJobStatus.Running -> {
                        Text(exportStatus.stageLabel, style = MaterialTheme.typography.titleMedium)
                        LinearProgressIndicator(
                            progress = { exportStatus.progress },
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                            color = EmeraldPrimary
                        )
                        Text(
                            "الوقت المنقضي: ${exportStatus.elapsedMs / 1000}s • المتبقي: ~${exportStatus.estimatedRemainingMs / 1000}s",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    is ExportJobStatus.Completed -> {
                        Text("تم تصدير الفيديو بنجاح!", style = MaterialTheme.typography.titleMedium, color = EmeraldPrimary)
                        Text("الحجم: ${MidadMediaUtils.formatFileSize(exportStatus.fileSizeBytes)}", style = MaterialTheme.typography.bodyMedium)
                        Text(exportStatus.outputFilePath, style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                        EmeraldPrimaryButton(
                            text = "مشاركة الفيديو",
                            icon = Icons.Default.Share,
                            onClick = { onShareOutput(exportStatus.outputFilePath) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "share_exported_video"
                        )
                    }
                    is ExportJobStatus.Failed -> {
                        Text("فشل التصدير: ${exportStatus.errorMessage}", color = ErrorCrimson)
                    }
                    else -> {
                        Text("الدقة المدعومة عتادياً:", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(capabilities.supportedResolutions) { res ->
                                FilterChip(selected = selectedRes == res, onClick = { selectedRes = res }, label = { Text(res.label) })
                            }
                        }
                        Text("معدل الإطارات (FPS):", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(fpsChoices) { fps ->
                                FilterChip(selected = selectedFps == fps, onClick = { selectedFps = fps }, label = { Text("$fps fps") })
                            }
                        }
                        Text("الترميز والصيغة:", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(capabilities.supportedCodecs) { c ->
                                FilterChip(selected = selectedCodec == c, onClick = { selectedCodec = c }, label = { Text(c.label) })
                            }
                            items(ExportContainerFormat.entries) { fmt ->
                                FilterChip(selected = selectedContainer == fmt, onClick = { selectedContainer = fmt }, label = { Text(fmt.label) })
                            }
                        }
                        Text("نمط الجودة:", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ExportQualityMode.entries) { q ->
                                FilterChip(selected = selectedQuality == q, onClick = { selectedQuality = q }, label = { Text(q.labelAr) })
                            }
                        }
                        if (selectedQuality == ExportQualityMode.CUSTOM) {
                            ProSliderControl("Bitrate (Mbps)", customBitrate, 2f..45f, { customBitrate = it }, "${customBitrate.toInt()} Mbps")
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("التصدير في الخلفية (WorkManager)", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = backgroundMode, onCheckedChange = { backgroundMode = it })
                        }
                        if (capabilities.thermalWarning) {
                            Text("تنبيه: حرارة الجهاز مرتفعة، يُفضل 1080p / 30fps.", color = ErrorCrimson, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            when (exportStatus) {
                is ExportJobStatus.Running -> {
                    TextButton(onClick = onCancelExport) { Text("إلغاء التصدير", color = ErrorCrimson) }
                }
                is ExportJobStatus.Completed -> {
                    TextButton(onClick = onDismiss) { Text("تم") }
                }
                else -> {
                    EmeraldPrimaryButton(
                        text = "بدء التصدير",
                        onClick = {
                            onStartExport(
                                ExportRequestConfig(
                                    projectId = project.id,
                                    projectTitle = project.title,
                                    resolution = selectedRes,
                                    fps = selectedFps,
                                    codec = selectedCodec,
                                    container = selectedContainer,
                                    qualityMode = selectedQuality,
                                    customBitrateMbps = customBitrate,
                                    backgroundExport = backgroundMode
                                )
                            )
                        },
                        testTag = "confirm_start_export"
                    )
                }
            }
        },
        dismissButton = {
            if (exportStatus !is ExportJobStatus.Running && exportStatus !is ExportJobStatus.Completed) {
                TextButton(onClick = onDismiss) { Text("إغلاق") }
            }
        }
    )
}
