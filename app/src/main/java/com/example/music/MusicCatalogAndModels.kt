package com.example.music

import com.example.data.local.GeneratedMusicEntity
import kotlinx.serialization.Serializable

enum class MusicStyleCategory(val labelAr: String, val labelEn: String) {
    ARABIC("عربي وشرقي", "Arabic & Oriental"),
    TURKISH("تركي", "Turkish"),
    GLOBAL("عالمي", "Global & Cinematic")
}

data class MusicStylePreset(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val category: MusicStyleCategory,
    val promptDescriptor: String,
    val defaultBpm: Int,
    val suggestedInstruments: List<MusicInstrument>
)

enum class MusicMood(val labelAr: String, val labelEn: String, val promptHint: String) {
    CALM("هادئ", "Calm", "serene, gentle, warm, relaxing"),
    SAD("حزين", "Sad", "melancholic, soulful, poignant, emotional"),
    ROMANTIC("رومانسي", "Romantic", "intimate, tender, expressive, warm"),
    ENERGETIC("حماسي", "Energetic", "driving, high-energy, punchy, dynamic"),
    EPIC("ملحمي", "Epic", "grand, heroic, sweeping, cinematic brass and percussion"),
    MYSTERIOUS("غامض", "Mysterious", "atmospheric, suspenseful, deep textures"),
    UPLIFTING("ملهم", "Uplifting", "inspiring, hopeful, bright, rising")
}

enum class MusicTempoTier(val labelAr: String, val labelEn: String, val bpmRange: IntRange) {
    SLOW("بطيء", "Slow", 60..86),
    MEDIUM("متوسط", "Medium", 87..118),
    FAST("سريع", "Fast", 119..170)
}

enum class MusicUsageContext(val labelAr: String, val labelEn: String, val promptHint: String) {
    VIDEO("فيديو", "Video", "cinematic video soundtrack with clear dynamic arc"),
    PHOTOS("صور", "Photos", "warm cohesive slideshow music"),
    AD("إعلان", "Commercial Ad", "modern punchy commercial background track"),
    INTRO("مقدمة", "Intro", "crisp memorable opening intro theme"),
    BACKGROUND("خلفية", "Background", "unobtrusive balanced background bed leaving room for voiceover")
}

enum class MusicInstrument(val labelAr: String, val labelEn: String, val promptToken: String) {
    OUD("عود", "Oud", "expressive Arabic Oud"),
    QANUN("قانون", "Qanun", "intricate Qanun"),
    NEY("ناي", "Ney", "breathy wooden Ney flute"),
    VIOLIN("كمان", "Violin", "solo expressive Violin & string section"),
    PIANO("بيانو", "Piano", "resonant acoustic Piano"),
    GUITAR("جيتار", "Guitar", "acoustic and electric Guitar"),
    DRUMS("طبول وإيقاع", "Drums & Percussion", "modern drums & darbuka percussion"),
    ORCHESTRA("أوركسترا", "Orchestra", "full symphonic Orchestra"),
    SYNTH("سينث", "Synth", "analog pads & modern synthesizers")
}

enum class JingleCategory(val labelAr: String, val labelEn: String, val recommendedSec: Int, val promptSpec: String) {
    CHANNEL_INTRO("مقدمة قناة", "Channel Intro", 10, "signature memorable channel opener"),
    YOUTUBE_INTRO("مقدمة يوتيوب", "YouTube Intro", 10, "bright modern YouTube intro hook"),
    REELS_SHORTS("مؤثر ريلز وشورتس", "Reels / Shorts", 15, "fast vertical social media hook with crisp beat drop"),
    COMMERCIAL_AD("موسيقى إعلانية", "Ad Bed", 15, "confident upscale commercial brand bed"),
    SHORT_SFX("مؤثر صوتي قصير", "Short Sound Effect", 5, "clean polished transition sting sound effect"),
    BRAND_SONIC_LOGO("شعار صوتي للعلامة", "Brand Sonic Logo", 6, "distinctive 5-second sonic brand logo mnemonic"),
    VIDEO_OUTRO("موسيقى نهاية الفيديو", "Video Outro", 12, "resolving warm outro cadence for end screens"),
    ALERT_TONE("نغمة تنبيه مبتكرة", "Original Alert Tone", 5, "clean crystalline original alert chime")
}

enum class MusicAudioFormat(val id: String, val ext: String, val mimeType: String, val elevenLabsOutput: String) {
    MP3("MP3", "mp3", "audio/mpeg", "mp3_44100_128"),
    WAV("WAV", "wav", "audio/wav", "pcm_44100"),
    AAC("AAC", "m4a", "audio/mp4", "mp3_44100_192"),
    FLAC("FLAC", "flac", "audio/flac", "pcm_44100")
}

enum class MusicProviderType(
    val id: String,
    val displayNameAr: String,
    val displayNameEn: String,
    val officialEndpointHint: String
) {
    ELEVENLABS_MUSIC(
        id = "ELEVENLABS_MUSIC",
        displayNameAr = "ElevenLabs Music",
        displayNameEn = "ElevenLabs Music",
        officialEndpointHint = "POST /v1/music (music_v2_5 / music_v1)"
    ),
    STABILITY_AUDIO(
        id = "STABILITY_AUDIO",
        displayNameAr = "Stability AI Stable Audio",
        displayNameEn = "Stability AI Stable Audio",
        officialEndpointHint = "POST /v2beta/audio/stable-audio-2/text-to-audio & stable-audio-3"
    ),
    CUSTOM_HTTP(
        id = "CUSTOM_HTTP",
        displayNameAr = "مزود Backend مخصص",
        displayNameEn = "Custom Secure Backend",
        officialEndpointHint = "POST /api/music/generate"
    )
}

@Serializable
data class MusicProviderCapabilities(
    val providerId: String,
    val maxDurationSec: Int,
    val minDurationSec: Int,
    val supportedFormats: List<String>,
    val supportsVocals: Boolean,
    val supportsInstrumentalToggle: Boolean,
    val supportsNegativePrompt: Boolean,
    val supportsVariations: Boolean,
    val supportsAudioToAudio: Boolean,
    val supportsInpaintSegment: Boolean,
    val supportsExtend: Boolean,
    val supportsStemSeparation: Boolean,
    val licenseSummaryAr: String,
    val licenseSummaryEn: String,
    val commercialAllowedDefault: Boolean
)

enum class MusicEditOperation(
    val id: String,
    val labelAr: String,
    val labelEn: String
) {
    EXTEND("extend", "تمديد المقطع", "Extend Track"),
    GENERATE_OUTRO("outro", "توليد نهاية احترافية", "Generate Ending"),
    GENERATE_INTRO("intro", "توليد مقدمة متناسقة", "Generate Intro"),
    INPAINT_SEGMENT("inpaint", "إعادة توليد جزء محدد", "Regenerate Segment"),
    CHANGE_MOOD("change_mood", "تغيير المزاج", "Change Mood"),
    CHANGE_TEMPO("change_tempo", "تغيير الإيقاع", "Change Tempo"),
    VARIATION_CALMER("calmer", "نسخة أهدأ", "Calmer Version"),
    VARIATION_ENERGETIC("energetic", "نسخة أكثر حماساً", "More Energetic"),
    AUDIO_TO_AUDIO_REMIX("remix", "إعادة توزيع Remix", "Audio-to-Audio Remix"),
    LOOPABLE_VARIANT("loop", "نسخة Loop مستمرة", "Loopable Variant"),
    SHORT_BACKGROUND_CUT("short_bg", "نسخة خلفية قصيرة", "Short Background Cut"),
    STEM_SEPARATION("stem_split", "فصل الصوت عن الموسيقى", "Vocal / Stem Separation");

    fun isSupportedBy(caps: MusicProviderCapabilities): Boolean = when (this) {
        EXTEND -> caps.supportsExtend
        INPAINT_SEGMENT -> caps.supportsInpaintSegment
        AUDIO_TO_AUDIO_REMIX, GENERATE_OUTRO, GENERATE_INTRO, CHANGE_MOOD, CHANGE_TEMPO,
        VARIATION_CALMER, VARIATION_ENERGETIC, LOOPABLE_VARIANT, SHORT_BACKGROUND_CUT -> caps.supportsAudioToAudio
        STEM_SEPARATION -> caps.supportsStemSeparation
    }
}

object MusicCatalog {

    val arabicStyles = listOf(
        MusicStylePreset("ar_sharqi", "شرقي عربي", "Arabic Sharqi", MusicStyleCategory.ARABIC, "authentic Middle Eastern Arabic Sharqi arrangement with maqam phrasing", 96, listOf(MusicInstrument.OUD, MusicInstrument.QANUN, MusicInstrument.VIOLIN)),
        MusicStylePreset("ar_tarab", "طرب عربي", "Arabic Tarab", MusicStyleCategory.ARABIC, "classic lush Arabic Tarab ensemble with soulful takht dynamics", 84, listOf(MusicInstrument.OUD, MusicInstrument.QANUN, MusicInstrument.VIOLIN, MusicInstrument.NEY)),
        MusicStylePreset("ar_shami", "موسيقى شامية", "Levantine Shami", MusicStyleCategory.ARABIC, "warm Levantine Shami acoustic melody with expressive string ornaments", 102, listOf(MusicInstrument.OUD, MusicInstrument.NEY, MusicInstrument.DRUMS)),
        MusicStylePreset("ar_khaliji", "موسيقى خليجية", "Khaliji Gulf", MusicStyleCategory.ARABIC, "Gulf Khaliji rhythm with deep mirwas percussion and modern oud", 108, listOf(MusicInstrument.OUD, MusicInstrument.DRUMS)),
        MusicStylePreset("ar_egyptian", "موسيقى مصرية", "Egyptian Cinematic", MusicStyleCategory.ARABIC, "classic Egyptian string orchestra blended with warm tabla and oud", 98, listOf(MusicInstrument.VIOLIN, MusicInstrument.OUD, MusicInstrument.DRUMS)),
        MusicStylePreset("ar_maghrebi", "موسيقى مغاربية", "Maghrebi Andalusi", MusicStyleCategory.ARABIC, "Andalusian Maghrebi melodic motifs with plucked strings and bendir", 104, listOf(MusicInstrument.OUD, MusicInstrument.VIOLIN, MusicInstrument.DRUMS)),
        MusicStylePreset("ar_oud_ney", "موسيقى عود وناي", "Oud & Ney Duet", MusicStyleCategory.ARABIC, "intimate acoustic Arabic Oud and breathy Ney flute duet", 76, listOf(MusicInstrument.OUD, MusicInstrument.NEY)),
        MusicStylePreset("ar_orchestral", "موسيقى أوركسترالية عربية", "Arabic Orchestral", MusicStyleCategory.ARABIC, "grand Arabic symphonic score fusing oriental maqam strings with cinema brass", 92, listOf(MusicInstrument.ORCHESTRA, MusicInstrument.OUD, MusicInstrument.VIOLIN)),
        MusicStylePreset("ar_modern", "موسيقى عربية حديثة", "Modern Arabic Fusion", MusicStyleCategory.ARABIC, "contemporary Arabic fusion combining clean electronic beats with oud and piano", 114, listOf(MusicInstrument.OUD, MusicInstrument.PIANO, MusicInstrument.SYNTH))
    )

    val turkishStyles = listOf(
        MusicStylePreset("tr_emotional", "تركي حزين وعاطفي", "Turkish Emotional", MusicStyleCategory.TURKISH, "deeply emotional Turkish drama score with weeping kemenche violin and baglama", 78, listOf(MusicInstrument.VIOLIN, MusicInstrument.OUD, MusicInstrument.PIANO)),
        MusicStylePreset("tr_romantic", "تركي رومانسي", "Turkish Romantic", MusicStyleCategory.TURKISH, "tender Istanbul romantic soundtrack with acoustic guitar, piano, and solo violin", 86, listOf(MusicInstrument.VIOLIN, MusicInstrument.PIANO, MusicInstrument.GUITAR)),
        MusicStylePreset("tr_cinematic", "تركي سينمائي", "Turkish Cinematic", MusicStyleCategory.TURKISH, "sweeping Turkish cinematic film score with Anatolian strings and deep drums", 94, listOf(MusicInstrument.ORCHESTRA, MusicInstrument.VIOLIN, MusicInstrument.DRUMS)),
        MusicStylePreset("tr_traditional", "تركي تقليدي", "Turkish Traditional", MusicStyleCategory.TURKISH, "authentic Ottoman classical Turkish ensemble with tanbur, kanun, and ney", 88, listOf(MusicInstrument.QANUN, MusicInstrument.NEY, MusicInstrument.OUD)),
        MusicStylePreset("tr_folk", "تركي فلكلوري", "Turkish Folk", MusicStyleCategory.TURKISH, "Anatolian Turkish folk arrangement with expressive baglama saz and darbuka", 106, listOf(MusicInstrument.OUD, MusicInstrument.DRUMS)),
        MusicStylePreset("tr_instrumental", "تركي موسيقي صافي", "Turkish Instrumental", MusicStyleCategory.TURKISH, "pure instrumental Turkish acoustic composition featuring cello and oud", 82, listOf(MusicInstrument.VIOLIN, MusicInstrument.OUD, MusicInstrument.PIANO)),
        MusicStylePreset("tr_dramatic", "تركي درامي", "Turkish Dramatic", MusicStyleCategory.TURKISH, "intense Turkish suspenseful dramatic strings with rising percussion", 100, listOf(MusicInstrument.VIOLIN, MusicInstrument.ORCHESTRA, MusicInstrument.DRUMS)),
        MusicStylePreset("tr_ambient", "تركي هادئ", "Turkish Ambient", MusicStyleCategory.TURKISH, "minimalist Turkish ambient pads blended with distant ney and soft piano", 70, listOf(MusicInstrument.NEY, MusicInstrument.PIANO, MusicInstrument.SYNTH))
    )

    val globalStyles = listOf(
        MusicStylePreset("gl_cinematic", "سينمائي", "Cinematic", MusicStyleCategory.GLOBAL, "widescreen cinematic film soundtrack with rich dynamics", 96, listOf(MusicInstrument.ORCHESTRA, MusicInstrument.PIANO)),
        MusicStylePreset("gl_epic", "ملحمي", "Epic", MusicStyleCategory.GLOBAL, "massive epic trailer score with hybrid orchestral brass and war drums", 124, listOf(MusicInstrument.ORCHESTRA, MusicInstrument.DRUMS)),
        MusicStylePreset("gl_orchestral", "أوركسترالي", "Orchestral", MusicStyleCategory.GLOBAL, "rich symphonic orchestral composition with strings, woodwinds, and brass", 92, listOf(MusicInstrument.ORCHESTRA, MusicInstrument.VIOLIN)),
        MusicStylePreset("gl_ambient", "محيطي هادئ", "Ambient", MusicStyleCategory.GLOBAL, "spacious atmospheric ambient soundscape with warm evolving pads", 68, listOf(MusicInstrument.SYNTH, MusicInstrument.PIANO)),
        MusicStylePreset("gl_electronic", "إلكتروني", "Electronic", MusicStyleCategory.GLOBAL, "crisp modern electronic production with punchy bass and synth arpeggios", 124, listOf(MusicInstrument.SYNTH, MusicInstrument.DRUMS)),
        MusicStylePreset("gl_pop", "بوب حديث", "Pop", MusicStyleCategory.GLOBAL, "bright polished radio-ready pop instrumental with catchy groove", 116, listOf(MusicInstrument.SYNTH, MusicInstrument.GUITAR, MusicInstrument.DRUMS)),
        MusicStylePreset("gl_jazz", "جاز", "Jazz", MusicStyleCategory.GLOBAL, "warm late-night acoustic jazz combo with upright bass and brushed drums", 104, listOf(MusicInstrument.PIANO, MusicInstrument.DRUMS)),
        MusicStylePreset("gl_classical", "كلاسيكي", "Classical", MusicStyleCategory.GLOBAL, "refined classical chamber music with expressive string quartet and piano", 84, listOf(MusicInstrument.VIOLIN, MusicInstrument.PIANO)),
        MusicStylePreset("gl_lofi", "لو فاي Lo-fi", "Lo-fi", MusicStyleCategory.GLOBAL, "warm dusty lo-fi chillhop beats with mellow Rhodes chords", 80, listOf(MusicInstrument.PIANO, MusicInstrument.DRUMS)),
        MusicStylePreset("gl_acoustic", "أكوستيك", "Acoustic", MusicStyleCategory.GLOBAL, "organic warm acoustic ensemble with fingerpicked guitar and light percussion", 98, listOf(MusicInstrument.GUITAR, MusicInstrument.PIANO)),
        MusicStylePreset("gl_piano", "بيانو منفرد", "Piano", MusicStyleCategory.GLOBAL, "expressive solo felt and grand piano composition", 76, listOf(MusicInstrument.PIANO)),
        MusicStylePreset("gl_guitar", "جيتار", "Guitar", MusicStyleCategory.GLOBAL, "clean nylon and steel acoustic guitar solo piece", 92, listOf(MusicInstrument.GUITAR)),
        MusicStylePreset("gl_chill", "مسترخي Chill", "Chill", MusicStyleCategory.GLOBAL, "laid-back chillout electronic groove with lush warm chords", 94, listOf(MusicInstrument.SYNTH, MusicInstrument.PIANO)),
        MusicStylePreset("gl_corporate", "شركات وإعلانات", "Corporate", MusicStyleCategory.GLOBAL, "clean uplifting corporate presentation track with muted guitar and piano", 112, listOf(MusicInstrument.GUITAR, MusicInstrument.PIANO)),
        MusicStylePreset("gl_documentary", "وثائقي", "Documentary", MusicStyleCategory.GLOBAL, "thoughtful investigative documentary underscore with pulsing marimba and strings", 90, listOf(MusicInstrument.PIANO, MusicInstrument.VIOLIN, MusicInstrument.SYNTH)),
        MusicStylePreset("gl_adventure", "مغامرات", "Adventure", MusicStyleCategory.GLOBAL, "sweeping uplifting adventure theme with soaring strings and rhythmic percussion", 118, listOf(MusicInstrument.ORCHESTRA, MusicInstrument.DRUMS)),
        MusicStylePreset("gl_horror", "رعب وتشويق", "Horror", MusicStyleCategory.GLOBAL, "tense eerie horror atmosphere with dissonant strings and deep sub drones", 72, listOf(MusicInstrument.VIOLIN, MusicInstrument.SYNTH)),
        MusicStylePreset("gl_fantasy", "فانتازيا", "Fantasy", MusicStyleCategory.GLOBAL, "magical fantasy orchestral score with harp textures, flutes, and choir-like pads", 96, listOf(MusicInstrument.ORCHESTRA, MusicInstrument.NEY)),
        MusicStylePreset("gl_nature", "طبيعة واسترخاء", "Nature", MusicStyleCategory.GLOBAL, "peaceful organic nature documentary score with acoustic guitar and airy pads", 74, listOf(MusicInstrument.GUITAR, MusicInstrument.PIANO, MusicInstrument.NEY))
    )

    val allStyles: List<MusicStylePreset> = arabicStyles + turkishStyles + globalStyles

    fun findStyleById(id: String): MusicStylePreset = allStyles.firstOrNull { it.id == id } ?: arabicStyles.first()

    fun capabilitiesFor(type: MusicProviderType): MusicProviderCapabilities = when (type) {
        MusicProviderType.ELEVENLABS_MUSIC -> MusicProviderCapabilities(
            providerId = type.id,
            maxDurationSec = 300,
            minDurationSec = 3,
            supportedFormats = listOf("MP3", "WAV", "AAC"),
            supportsVocals = true,
            supportsInstrumentalToggle = true,
            supportsNegativePrompt = true,
            supportsVariations = true,
            supportsAudioToAudio = true,
            supportsInpaintSegment = true,
            supportsExtend = true,
            supportsStemSeparation = false,
            licenseSummaryAr = "يخضع ترخيص الاستخدام التجاري لنوع خطة ElevenLabs المرتبطة بالخادم (راجع شروط خطتك قبل النشر التجاري).",
            licenseSummaryEn = "Commercial usage rights depend on the active ElevenLabs subscription plan configured on your backend.",
            commercialAllowedDefault = true
        )
        MusicProviderType.STABILITY_AUDIO -> MusicProviderCapabilities(
            providerId = type.id,
            maxDurationSec = 190,
            minDurationSec = 5,
            supportedFormats = listOf("MP3", "WAV"),
            supportsVocals = false,
            supportsInstrumentalToggle = true,
            supportsNegativePrompt = true,
            supportsVariations = true,
            supportsAudioToAudio = true,
            supportsInpaintSegment = true,
            supportsExtend = true,
            supportsStemSeparation = false,
            licenseSummaryAr = "يخضع الاستخدام التجاري لترخيص Stability AI Community/Enterprise على الخادم. توليد موسيقى آلية احترافية حتى 190 ثانية.",
            licenseSummaryEn = "Commercial rights follow your Stability AI license tier. Instrumental generation up to 190s.",
            commercialAllowedDefault = true
        )
        MusicProviderType.CUSTOM_HTTP -> MusicProviderCapabilities(
            providerId = type.id,
            maxDurationSec = 180,
            minDurationSec = 5,
            supportedFormats = listOf("MP3", "WAV", "AAC", "FLAC"),
            supportsVocals = true,
            supportsInstrumentalToggle = true,
            supportsNegativePrompt = true,
            supportsVariations = true,
            supportsAudioToAudio = true,
            supportsInpaintSegment = true,
            supportsExtend = true,
            supportsStemSeparation = false,
            licenseSummaryAr = "تعتمد حقوق الاستخدام على مزود الذكاء الاصطناعي المربوط بخادم الـ Backend الخاص بك.",
            licenseSummaryEn = "Licensing depends on the upstream model configured in your custom backend.",
            commercialAllowedDefault = false
        )
    }

    val durationPresetsSec = listOf(10, 15, 30, 60, 90, 120)
}

data class MusicGenerationRequest(
    val userPrompt: String,
    val style: MusicStylePreset,
    val mood: MusicMood,
    val tempoTier: MusicTempoTier,
    val bpm: Int,
    val durationSec: Int,
    val usageContext: MusicUsageContext,
    val instruments: Set<MusicInstrument>,
    val instrumentalOnly: Boolean = true,
    val negativePrompt: String = "",
    val densityLevel: Float = 0.6f,       // 0..1
    val energyLevel: Float = 0.65f,       // 0..1
    val fadeInMs: Long = 500L,
    val fadeOutMs: Long = 1200L,
    val loopable: Boolean = false,
    val variationsCount: Int = 1,
    val seed: Long? = null,
    val format: MusicAudioFormat = MusicAudioFormat.MP3,
    val isJingleMode: Boolean = false,
    val jingleCategory: JingleCategory? = null,
    val brandName: String = "",
    val brandDescription: String = ""
)

data class MediaMusicAnalysisResult(
    val sceneMood: String,
    val visualToneSummary: String,
    val motionPace: String,
    val contentType: String,
    val suggestedStyleId: String,
    val suggestedMood: MusicMood,
    val suggestedBpm: Int,
    val suggestedEnergy: Float,
    val suggestedDurationSec: Int,
    val generatedPrompt: String,
    val rationaleAr: String
)

sealed interface MusicGenerationUiState {
    data object Idle : MusicGenerationUiState
    data class RefiningPrompt(val stageAr: String) : MusicGenerationUiState
    data class Generating(val stageAr: String, val progress: Float) : MusicGenerationUiState
    data class Ready(val tracks: List<GeneratedMusicEntity>) : MusicGenerationUiState
    data class Unconfigured(val reasonAr: String) : MusicGenerationUiState
    data class Failed(val errorMessageAr: String, val canRetry: Boolean = true) : MusicGenerationUiState
}

object MusicPromptComposer {

    fun buildStructuredPrompt(req: MusicGenerationRequest, aiRefinedPrompt: String? = null): String {
        val parts = mutableListOf<String>()
        val core = aiRefinedPrompt?.takeIf { it.isNotBlank() } ?: req.userPrompt.trim()
        if (core.isNotEmpty()) {
            parts += core
        }
        parts += "Style: ${req.style.labelEn} (${req.style.promptDescriptor})"
        parts += "Mood: ${req.mood.labelEn} (${req.mood.promptHint})"
        parts += "Usage context: ${req.usageContext.promptHint}"
        parts += "Tempo: ${req.bpm} BPM (${req.tempoTier.labelEn})"
        if (req.instruments.isNotEmpty()) {
            parts += "Featured instruments: ${req.instruments.joinToString(", ") { it.promptToken }}"
        }
        parts += when {
            req.densityLevel < 0.35f -> "Arrangement density: sparse, minimal, open breathing space"
            req.densityLevel > 0.72f -> "Arrangement density: rich layered orchestration"
            else -> "Arrangement density: balanced mid-density mix"
        }
        parts += when {
            req.energyLevel < 0.35f -> "Energy level: gentle low energy"
            req.energyLevel > 0.72f -> "Energy level: high energetic drive"
            else -> "Energy level: moderate steady energy"
        }
        if (req.instrumentalOnly) {
            parts += "Instrumental only, no vocals, no singing, no spoken lyrics"
        } else {
            parts += "Expressive vocals allowed where musically fitting"
        }
        if (req.loopable) {
            parts += "Seamless loopable ending matching the opening bar"
        }
        if (req.isJingleMode && req.jingleCategory != null) {
            parts += "Jingle/Intro specification: ${req.jingleCategory.promptSpec}"
            if (req.brandName.isNotBlank()) parts += "Brand: ${req.brandName.trim()}"
            if (req.brandDescription.isNotBlank()) parts += "Brand character: ${req.brandDescription.trim()}"
        }
        if (req.negativePrompt.isNotBlank()) {
            parts += "Strictly avoid / exclude: ${req.negativePrompt.trim()}"
        }
        return parts.joinToString(". ")
    }

    fun buildEditInstructionPrompt(
        source: GeneratedMusicEntity,
        operation: MusicEditOperation,
        newMood: MusicMood? = null,
        newBpm: Int? = null,
        segmentNote: String = ""
    ): String {
        val base = source.optimizedPrompt.ifBlank { source.prompt }
        val delta = when (operation) {
            MusicEditOperation.EXTEND -> "Seamlessly extend this musical piece forward maintaining melody, key, and ${source.bpm} BPM."
            MusicEditOperation.GENERATE_OUTRO -> "Create a resolving cinematic ending/outro cadence for this track."
            MusicEditOperation.GENERATE_INTRO -> "Create a clean atmospheric opening intro leading into the main motif."
            MusicEditOperation.INPAINT_SEGMENT -> "Regenerate the middle transition segment smoothly: ${segmentNote.ifBlank { "cleaner melodic bridge" }}."
            MusicEditOperation.CHANGE_MOOD -> "Re-arrange this musical motif with mood: ${newMood?.promptHint ?: "uplifting emotional"}."
            MusicEditOperation.CHANGE_TEMPO -> "Adapt this arrangement cleanly to ${newBpm ?: source.bpm} BPM."
            MusicEditOperation.VARIATION_CALMER -> "Create a softer, calmer acoustic variation with gentler percussion and warm space."
            MusicEditOperation.VARIATION_ENERGETIC -> "Create a higher-energy, punchier dynamic variation with stronger rhythm."
            MusicEditOperation.AUDIO_TO_AUDIO_REMIX -> "Remix and re-orchestrate this track preserving core harmonic progression."
            MusicEditOperation.LOOPABLE_VARIANT -> "Transform into a seamless loopable background bed."
            MusicEditOperation.SHORT_BACKGROUND_CUT -> "Condense into a clean 15-second background cut suitable under voiceover."
            MusicEditOperation.STEM_SEPARATION -> "Separate vocals and instrumental stems."
        }
        return "$delta Original reference: $base"
    }
}
