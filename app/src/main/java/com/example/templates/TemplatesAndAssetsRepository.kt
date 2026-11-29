package com.example.templates

import com.example.domain.AspectRatioOption
import com.example.domain.ColorGradingSettings
import com.example.domain.MidadProject
import com.example.domain.ProjectType
import com.example.domain.TextAnimationPreset
import com.example.domain.TextOverlayItem
import com.example.filters.ColorLabEngine
import java.util.UUID

enum class TemplateCategory(val labelAr: String, val labelEn: String) {
    ALL("الكل", "All"),
    REELS("ريلز", "Reels"),
    TIKTOK("تيك توك", "TikTok"),
    SHORTS("شورتس", "YouTube Shorts"),
    QURAN("القرآن الكريم", "Quran"),
    ISLAMIC("إسلامي", "Islamic"),
    CINEMATIC("سينمائي", "Cinematic"),
    TRAVEL("سفر", "Travel"),
    WEDDING("أفراح", "Wedding"),
    GAMING("ألعاب", "Gaming"),
    BUSINESS("أعمال", "Business"),
    EDUCATION("تعليم", "Education"),
    STORIES("قصص", "Stories"),
    ADS("إعلانات", "Advertisements")
}

data class StudioTemplateItem(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val category: TemplateCategory,
    val aspectRatio: AspectRatioOption,
    val descriptionAr: String,
    val defaultHeadline: String,
    val fontId: String,
    val colorPresetName: String,
    val textAnimation: TextAnimationPreset,
    val accentHex: String
) {
    fun instantiateProject(): MidadProject {
        val colorPreset = ColorLabEngine.cinematicPresets.firstOrNull { it.presetName == colorPresetName }
            ?: ColorGradingSettings()
        return MidadProject(
            id = UUID.randomUUID().toString().take(12),
            title = titleAr,
            type = if (category == TemplateCategory.QURAN) ProjectType.QURAN else if (aspectRatio == AspectRatioOption.PORTRAIT_9_16) ProjectType.REELS else ProjectType.VIDEO,
            aspectRatio = aspectRatio,
            colorGrading = colorPreset,
            textOverlays = listOf(
                TextOverlayItem(
                    id = UUID.randomUUID().toString().take(8),
                    text = defaultHeadline,
                    fontId = fontId,
                    fontSizeSp = 36f,
                    colorHex = "#F4F6F7",
                    outlineColorHex = "#090B0D",
                    animation = textAnimation,
                    startMs = 0L,
                    endMs = 5000L
                )
            )
        )
    }
}

data class LicensedMaterialAsset(
    val id: String,
    val category: String,
    val titleAr: String,
    val descriptionAr: String,
    val licenseName: String,
    val sourceName: String,
    val metadataTag: String
)

object TemplatesAndAssetsCatalog {

    val builtInTemplates: List<StudioTemplateItem> = listOf(
        StudioTemplateItem("tpl_reels_emerald", "ريلز النبض الزمردي", "Emerald Pulse Reel", TemplateCategory.REELS, AspectRatioOption.PORTRAIT_9_16, "قالب عمودي سريع مع حركة نصية سينمائية", "اصنع رؤيتك في ثوانٍ", "cairo", "Teal and Orange", TextAnimationPreset.CINEMATIC_REVEAL, "#00C896"),
        StudioTemplateItem("tpl_tiktok_beat", "تيك توك متزامن مع الإيقاع", "TikTok Beat Opener", TemplateCategory.TIKTOK, AspectRatioOption.PORTRAIT_9_16, "انتقالات سريعة وتدرج لوني درامي", "أقوى لحظات اليوم", "changa", "Moody", TextAnimationPreset.WORD_BY_WORD, "#D6B66C"),
        StudioTemplateItem("tpl_shorts_tech", "يوتيوب شورتس التقني", "Tech Shorts Hook", TemplateCategory.SHORTS, AspectRatioOption.PORTRAIT_9_16, "عناوين بارزة مناسبة للشروحات السريعة", "3 أسرار لا تعرفها", "ibm_plex_sans_arabic", "Cold Cinematic", TextAnimationPreset.TYPEWRITER, "#00C896"),
        StudioTemplateItem("tpl_quran_mushaf", "قالب المصحف الفاخر", "Luxury Mushaf", TemplateCategory.QURAN, AspectRatioOption.PORTRAIT_9_16, "تصميم قرآني ذهبي بالخط الأميري العثماني", "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ", "amiri", "Moody", TextAnimationPreset.FADE_UP, "#D6B66C"),
        StudioTemplateItem("tpl_islamic_friday", "تذكير الجمعة المباركة", "Islamic Reflection", TemplateCategory.ISLAMIC, AspectRatioOption.PORTRAIT_9_16, "خلفية هادئة مع خط نسخ وتدرج زمردي", "أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ", "scheherazade_new", "Film Look", TextAnimationPreset.CINEMATIC_REVEAL, "#00C896"),
        StudioTemplateItem("tpl_cinema_trailer", "برومو سينمائي عريض", "Cinema Anamorphic", TemplateCategory.CINEMATIC, AspectRatioOption.LANDSCAPE_16_9, "نسبة عرض 16:9 مع ألوان Film Look", "MIDAD CINEMA EDITION", "playfair_display", "Film Look", TextAnimationPreset.CINEMATIC_REVEAL, "#D6B66C"),
        StudioTemplateItem("tpl_travel_vlog", "يوميات السفر الذهبية", "Golden Travel", TemplateCategory.TRAVEL, AspectRatioOption.PORTRAIT_9_16, "ألوان دافئة ولمسة ضوئية ناعمة", "رحلة لا تُنسى", "tajawal", "Warm Cinematic", TextAnimationPreset.FADE_UP, "#D6B66C"),
        StudioTemplateItem("tpl_wedding_elegance", "دعوة وأفراح راقية", "Royal Wedding", TemplateCategory.WEDDING, AspectRatioOption.PORTRAIT_4_5, "تدرج ذهبي ناعم وخط رقعة زخرفي", "أجمل ليالي العمر", "aref_ruqaa", "Warm Cinematic", TextAnimationPreset.LETTER_REVEAL, "#D6B66C"),
        StudioTemplateItem("tpl_gaming_neon", "هايلايت القيمنق النيون", "Neon Gaming Highlight", TemplateCategory.GAMING, AspectRatioOption.LANDSCAPE_16_9, "تأثير نيون وحدّة ألوان عالية", "VICTORY MOMENT", "bebas_neue", "Teal and Orange", TextAnimationPreset.NEON_PULSE, "#00C896"),
        StudioTemplateItem("tpl_business_pitch", "عرض أعمال واحتراف", "Executive Pitch", TemplateCategory.BUSINESS, AspectRatioOption.LANDSCAPE_16_9, "تخطيط نظيف للمنتجات والشركات", "نحو مستقبل رقمي أذكى", "readex_pro", "Natural", TextAnimationPreset.MASK_SWEEP, "#00C896"),
        StudioTemplateItem("tpl_edu_lesson", "درس تعليمي تفاعلي", "Edu Explainer", TemplateCategory.EDUCATION, AspectRatioOption.LANDSCAPE_16_9, "عناوين واضحة وسهلة القراءة", "الدرس الأول: أساسيات الإبداع", "alexandria", "Natural", TextAnimationPreset.WORD_BY_WORD, "#D6B66C"),
        StudioTemplateItem("tpl_story_status", "حالة واتساب احترافية", "Status Story", TemplateCategory.STORIES, AspectRatioOption.PORTRAIT_9_16, "قالب سريع لحالات واتساب وإنستغرام", "لحظة من الإلهام", "el_messiri", "Vintage Film", TextAnimationPreset.FADE_UP, "#D6B66C"),
        StudioTemplateItem("tpl_ads_launch", "إعلان منتج تجاري", "Product Launch Ad", TemplateCategory.ADS, AspectRatioOption.SQUARE_1_1, "نسبة 1:1 مثالية للحملات الإعلانية", "اطلبه الآن • إصدار محدود", "almarai", "Teal and Orange", TextAnimationPreset.DEPTH_3D, "#00C896")
    )

    val licensedMaterials: List<LicensedMaterialAsset> = listOf(
        LicensedMaterialAsset("mat_quran_kaaba", "خلفيات إسلامية", "ساحة الكعبة المشرفة (ليلي)", "خلفية عالية الدقة مدمجة لاستوديو القرآن", "Midad Studio Bundled Asset (Royalty-Free)", "Midad Studio Assets", "9:16 • HD"),
        LicensedMaterialAsset("mat_quran_nabawi", "خلفيات إسلامية", "المسجد النبوي الشريف (الفجر)", "قبة خضراء وإضاءة ذهبية مدمجة", "Midad Studio Bundled Asset (Royalty-Free)", "Midad Studio Assets", "9:16 • HD"),
        LicensedMaterialAsset("mat_quran_nature", "خلفيات طبيعة", "سماء ليلية وهلال وبحر هادئ", "مشهد ليلي سينمائي هادئ", "Midad Studio Bundled Asset (Royalty-Free)", "Midad Studio Assets", "9:16 • HD"),
        LicensedMaterialAsset("mat_lut_teal_orange", "فلاتر وLUTs", "Teal & Orange Cinema .CUBE", "ملف LUT سينمائي ثلاثي الأبعاد قابل للتصدير", "CC0 Public Domain", "Midad Color Lab", "17x17x17 .CUBE"),
        LicensedMaterialAsset("mat_lut_film", "فلاتر وLUTs", "Kodak-Inspired Film Look .CUBE", "تدرج فيلمي دافئ قابل للتصدير والاستيراد", "CC0 Public Domain", "Midad Color Lab", "17x17x17 .CUBE"),
        LicensedMaterialAsset("mat_quran_api", "تلاوات قرآنية", "مكتبة القراء الموثوقة (19+ قارئاً)", "جلب مباشر من واجهات Quran.com وMP3Quran الموثوقة", "Open Quran API Terms", "Quran.com v4 & MP3Quran v3", "MP3 / Timing"),
        LicensedMaterialAsset("mat_fonts_28", "الخطوط", "28 خطاً عربياً وإنجليزياً رسمياً", "خطوط Google Fonts مخزنة محلياً للعمل دون إنترنت", "SIL Open Font License / Apache 2.0", "Google Fonts", "TTF Offline")
    )
}
