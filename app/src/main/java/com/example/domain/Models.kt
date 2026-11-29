package com.example.domain

import kotlinx.serialization.Serializable

@Serializable
enum class ProjectType(val labelAr: String, val labelEn: String) {
    VIDEO("مونتاج فيديو", "Video Edit"),
    PHOTO("تعديل صور", "Photo Edit"),
    QURAN("فيديو قرآني", "Quran Studio"),
    REELS("ريلز وشورتس", "Reels & Shorts"),
    AUTO_EDIT("مونتاج تلقائي", "Smart Auto Edit")
}

@Serializable
enum class AspectRatioOption(val label: String, val ratioW: Int, val ratioH: Int) {
    PORTRAIT_9_16("9:16 Reels / Status", 9, 16),
    SQUARE_1_1("1:1 Post", 1, 1),
    LANDSCAPE_16_9("16:9 YouTube / Cinema", 16, 9),
    PORTRAIT_4_5("4:5 Instagram", 4, 5)
}

@Serializable
enum class EasingType(val labelAr: String) {
    LINEAR("خطي Linear"),
    EASE_IN("دخول ناعم Ease In"),
    EASE_OUT("خروج ناعم Ease Out"),
    BEZIER("منحنى بيزيه Bezier")
}

@Serializable
enum class BlendModeType(val label: String) {
    NORMAL("Normal"),
    SCREEN("Screen"),
    MULTIPLY("Multiply"),
    OVERLAY("Overlay"),
    ADD("Add / Glow")
}

@Serializable
enum class VideoEffectType(val id: String, val labelAr: String, val labelEn: String) {
    NONE("none", "بدون مؤثر", "None"),
    CINEMATIC("cinematic", "سينمائي", "Cinematic"),
    GLITCH("glitch", "غليتش رقمي", "Glitch"),
    VHS("vhs", "شريط VHS", "VHS"),
    FILM_GRAIN("film_grain", "حبوب الفيلم", "Film Grain"),
    GLOW("glow", "توهج ناعم", "Glow"),
    BLUR("blur", "ضبابية", "Blur"),
    MOTION_BLUR("motion_blur", "ضبابية حركة", "Motion Blur"),
    LENS_FLARE("lens_flare", "وهج عدسة", "Lens Flare"),
    LIGHT_LEAK("light_leak", "تسرب ضوئي", "Light Leak"),
    NEON("neon", "نيون", "Neon"),
    RGB_SPLIT("rgb_split", "انقسام ألوان RGB", "RGB Split"),
    VINTAGE("vintage", "كلاسيكي Vintage", "Vintage"),
    RETRO("retro", "ريترو", "Retro"),
    CARTOON("cartoon", "كرتوني", "Cartoon"),
    SKETCH("sketch", "رسم بالقلم", "Sketch"),
    BEAUTY("beauty", "تنعيم وتجميل", "Beauty"),
    PARTICLES("particles", "جزيئات ضوئية", "Particles"),
    DISTORTION("distortion", "تشوه عدسة", "Distortion")
}

@Serializable
enum class TransitionType(val id: String, val labelAr: String, val labelEn: String) {
    NONE("none", "قطع مباشر", "Cut"),
    FADE("fade", "تلاشي", "Fade"),
    DISSOLVE("dissolve", "ذوبان", "Dissolve"),
    ZOOM("zoom", "تقريب سريع", "Zoom"),
    SWIPE("swipe", "سحب جانبي", "Swipe"),
    SLIDE("slide", "انزلاق", "Slide"),
    ROTATE("rotate", "دوران", "Rotate"),
    FLASH("flash", "وميض", "Flash"),
    BLUR("blur", "انتقال ضبابي", "Blur"),
    GLITCH("glitch", "غليتش", "Glitch"),
    TRANSITION_3D("3d", "انتقال ثلاثي الأبعاد", "3D Flip"),
    MASK("mask", "انتقال قناع", "Mask Wipe")
}

@Serializable
data class KeyframePoint(
    val id: String,
    val timeMs: Long,
    val posX: Float = 0f,
    val posY: Float = 0f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
    val audioVolume: Float = 1f,
    val colorExposure: Float = 0f,
    val easing: EasingType = EasingType.BEZIER
)

@Serializable
data class VideoClipItem(
    val id: String,
    val uriString: String,
    val displayName: String,
    val trackIndex: Int = 0, // 0 = Main Video, 1 = PiP/Overlay
    val isImage: Boolean = false,
    val sourceDurationMs: Long = 5000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 5000L,
    val timelineStartMs: Long = 0L,
    val speed: Float = 1f,
    val isReversed: Boolean = false,
    val isFreezeFrame: Boolean = false,
    val rotationDeg: Float = 0f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val opacity: Float = 1f,
    val blendMode: BlendModeType = BlendModeType.NORMAL,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val chromaKeyEnabled: Boolean = false,
    val chromaKeyColorHex: String = "#00FF00",
    val chromaKeyTolerance: Float = 0.25f,
    val stabilizationStrength: Float = 0f,
    val motionTrackTargetX: Float = 0.5f,
    val motionTrackTargetY: Float = 0.5f,
    val autoReframe: Boolean = false,
    val transitionIn: TransitionType = TransitionType.NONE,
    val transitionDurationMs: Long = 600L,
    val effect: VideoEffectType = VideoEffectType.NONE,
    val effectIntensity: Float = 0.7f,
    val keyframes: List<KeyframePoint> = emptyList(),
    val volume: Float = 1f,
    val muted: Boolean = false
) {
    val effectiveDurationMs: Long
        get() = (((trimEndMs - trimStartMs).coerceAtLeast(250L)) / speed.coerceIn(0.25f, 4f)).toLong()
}

@Serializable
data class AudioClipItem(
    val id: String,
    val uriString: String,
    val title: String,
    val trackIndex: Int = 2,
    val sourceDurationMs: Long = 10000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 10000L,
    val timelineStartMs: Long = 0L,
    val volume: Float = 1f,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val pitchSemitones: Float = 0f,
    val speed: Float = 1f,
    val noiseReduction: Float = 0f,
    val duckingEnabled: Boolean = false,
    val compressorEnabled: Boolean = false,
    val reverbMix: Float = 0f,
    val echoDelayMs: Int = 0,
    val eqBandsDb: List<Float> = listOf(0f, 0f, 0f, 0f, 0f),
    val voicePreset: String = "Natural",
    val muted: Boolean = false,
    val waveformSamples: List<Float> = emptyList(),
    val beatTimestampsMs: List<Long> = emptyList(),
    val loopEnabled: Boolean = false,
    val musicTrackId: String? = null
)

@Serializable
enum class TextAnimationPreset(val id: String, val labelAr: String, val labelEn: String) {
    NONE("none", "ثابت", "Static"),
    FADE_UP("fade_up", "ظهور متدرج للأعلى", "Fade Up"),
    TYPEWRITER("typewriter", "آلة كاتبة", "Typewriter"),
    WORD_BY_WORD("word_by_word", "كلمة بكلمة", "Word by Word"),
    LETTER_REVEAL("letter_reveal", "حرف بحرف", "Letter Reveal"),
    CINEMATIC_REVEAL("cinematic", "كتابة سينمائية", "Cinematic"),
    NEON_PULSE("neon_pulse", "نبض نيون", "Neon Pulse"),
    DEPTH_3D("depth_3d", "عمق ثلاثي الأبعاد", "3D Depth"),
    MASK_SWEEP("mask_sweep", "قناع متدرج", "Mask Sweep")
}

@Serializable
data class TextOverlayItem(
    val id: String,
    val text: String,
    val fontId: String = "cairo",
    val fontSizeSp: Float = 32f,
    val letterSpacingSp: Float = 0f,
    val colorHex: String = "#F4F6F7",
    val gradientColorHex: String? = null,
    val outlineColorHex: String = "#090B0D",
    val outlineWidth: Float = 2f,
    val shadowRadius: Float = 6f,
    val glowIntensity: Float = 0f,
    val posX: Float = 0.5f,
    val posY: Float = 0.78f,
    val startMs: Long = 0L,
    val endMs: Long = 4000L,
    val animation: TextAnimationPreset = TextAnimationPreset.CINEMATIC_REVEAL,
    val animationSpeed: Float = 1f,
    val isRtl: Boolean = true
)

@Serializable
data class StickerOverlayItem(
    val id: String,
    val label: String,
    val symbolCode: String,
    val posX: Float = 0.5f,
    val posY: Float = 0.25f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val startMs: Long = 0L,
    val endMs: Long = 4000L
)

@Serializable
data class SubtitleItem(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val translatedText: String = "",
    val fontId: String = "cairo",
    val colorHex: String = "#F4F6F7",
    val fontSizeSp: Float = 20f
)

@Serializable
data class ColorGradingSettings(
    val presetName: String = "Natural",
    val exposure: Float = 0f,       // -2f..2f EV
    val contrast: Float = 1f,       // 0.5f..1.8f
    val saturation: Float = 1f,     // 0f..2f
    val temperature: Float = 0f,    // -1f..1f (cool..warm)
    val tint: Float = 0f,           // -1f..1f (green..magenta)
    val highlights: Float = 0f,     // -1f..1f
    val shadows: Float = 0f,        // -1f..1f
    val whites: Float = 0f,         // -1f..1f
    val blacks: Float = 0f,         // -1f..1f
    val vibrance: Float = 0f,       // -1f..1f
    val hueDeg: Float = 0f,         // -180f..180f
    val sharpen: Float = 0f,        // 0f..1f
    val vignette: Float = 0f,       // 0f..1f
    val grain: Float = 0f,          // 0f..1f
    val liftRgb: List<Float> = listOf(0f, 0f, 0f),   // Shadows wheel
    val gammaRgb: List<Float> = listOf(0f, 0f, 0f),  // Midtones wheel
    val gainRgb: List<Float> = listOf(0f, 0f, 0f),   // Highlights wheel
    val hslHueShift: Float = 0f,
    val hslSatScale: Float = 1f,
    val hslLumShift: Float = 0f,
    val cubeLutPath: String? = null,
    val lutIntensity: Float = 0.85f
)

@Serializable
data class TrackState(
    val trackIndex: Int,
    val nameAr: String,
    val locked: Boolean = false,
    val hidden: Boolean = false,
    val muted: Boolean = false
)

@Serializable
data class MidadProject(
    val id: String,
    val title: String,
    val type: ProjectType = ProjectType.VIDEO,
    val aspectRatio: AspectRatioOption = AspectRatioOption.PORTRAIT_9_16,
    val fps: Int = 30,
    val videoClips: List<VideoClipItem> = emptyList(),
    val audioClips: List<AudioClipItem> = emptyList(),
    val textOverlays: List<TextOverlayItem> = emptyList(),
    val stickers: List<StickerOverlayItem> = emptyList(),
    val subtitles: List<SubtitleItem> = emptyList(),
    val colorGrading: ColorGradingSettings = ColorGradingSettings(),
    val trackStates: List<TrackState> = listOf(
        TrackState(0, "الفيديو الرئيسي"),
        TrackState(1, "تراكب / PiP"),
        TrackState(2, "الصوت والموسيقى"),
        TrackState(3, "النصوص والترجمة")
    ),
    val beatMarkersMs: List<Long> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val archived: Boolean = false
) {
    val totalDurationMs: Long
        get() {
            val vMax = videoClips.maxOfOrNull { it.timelineStartMs + it.effectiveDurationMs } ?: 0L
            val aMax = audioClips.maxOfOrNull { it.timelineStartMs + (it.trimEndMs - it.trimStartMs) } ?: 0L
            val tMax = textOverlays.maxOfOrNull { it.endMs } ?: 0L
            return maxOf(vMax, aMax, tMax, 5000L)
        }
}

@Serializable
enum class ExportResolution(val label: String, val width: Int, val height: Int) {
    RES_480P("480p", 480, 854),
    RES_720P("720p", 720, 1280),
    RES_1080P("1080p", 1080, 1920),
    RES_2K("2K QHD", 1440, 2560),
    RES_4K("4K UHD", 2160, 3840),
    RES_8K("8K Ultra", 4320, 7680)
}

@Serializable
enum class VideoCodecType(val label: String, val mimeType: String) {
    H264("H.264 AVC", "video/avc"),
    H265("H.265 HEVC", "video/hevc"),
    AV1("AV1", "video/av01")
}

@Serializable
enum class ExportContainerFormat(val label: String, val extension: String) {
    MP4("MP4", "mp4"),
    MOV("MOV", "mov"),
    WEBM("WebM", "webm")
}

@Serializable
enum class ExportQualityMode(val labelAr: String, val bitrateMultiplier: Float) {
    FAST("سريع (حجم أصغر)", 0.7f),
    BALANCED("متوازن (موصى به)", 1.0f),
    HIGHEST("أعلى جودة سينمائية", 1.65f),
    CUSTOM("مخصص", 1.25f)
}

data class ExportRequestConfig(
    val projectId: String,
    val projectTitle: String,
    val resolution: ExportResolution = ExportResolution.RES_1080P,
    val fps: Int = 30,
    val codec: VideoCodecType = VideoCodecType.H264,
    val container: ExportContainerFormat = ExportContainerFormat.MP4,
    val qualityMode: ExportQualityMode = ExportQualityMode.BALANCED,
    val customBitrateMbps: Float = 12f,
    val backgroundExport: Boolean = false
)

sealed interface ExportJobStatus {
    data object Idle : ExportJobStatus
    data class Running(
        val progress: Float,
        val elapsedMs: Long,
        val estimatedRemainingMs: Long,
        val estimatedSizeBytes: Long,
        val stageLabel: String
    ) : ExportJobStatus

    data class Completed(
        val outputFilePath: String,
        val fileSizeBytes: Long,
        val elapsedMs: Long
    ) : ExportJobStatus

    data class Failed(val errorMessage: String) : ExportJobStatus
    data object Cancelled : ExportJobStatus
}
