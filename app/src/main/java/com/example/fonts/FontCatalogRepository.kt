package com.example.fonts

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.core.MidadMediaUtils
import com.example.data.local.CustomFontEntity
import com.example.data.local.LocalProjectRepository
import java.io.File
import java.io.FileOutputStream

enum class FontCategory(val labelAr: String, val labelEn: String) {
    ALL("الكل", "All"),
    ARABIC_QURAN("الخطوط القرآنية والنسخ", "Quranic & Naskh"),
    ARABIC_MODERN("العربية الحديثة", "Arabic Modern"),
    ARABIC_DISPLAY("العناوين والزخرفية", "Arabic Display"),
    ENGLISH_SANS("الإنجليزية الحديثة", "English Sans"),
    ENGLISH_DISPLAY("العناوين الإنجليزية", "English Display"),
    CUSTOM("مستوردة TTF/OTF", "Imported")
}

data class StudioFontItem(
    val id: String,
    val displayName: String,
    val familyName: String,
    val isArabic: Boolean,
    val category: FontCategory,
    val resId: Int? = null,
    val customFilePath: String? = null,
    val sampleArabic: String = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ • اصنع رؤيتك",
    val sampleEnglish: String = "MIDAD STUDIO • Create Your Vision"
) {
    fun toComposeFontFamily(): FontFamily {
        return when {
            resId != null -> FontFamily(Font(resId, FontWeight.Normal))
            customFilePath != null -> {
                val f = File(customFilePath)
                if (f.exists()) FontFamily(Font(f, FontWeight.Normal)) else FontFamily.Default
            }
            else -> FontFamily.Default
        }
    }

    fun toAndroidTypeface(context: Context): Typeface {
        return try {
            when {
                resId != null -> ResourcesCompat.getFont(context, resId) ?: Typeface.DEFAULT
                customFilePath != null -> {
                    val f = File(customFilePath)
                    if (f.exists()) Typeface.createFromFile(f) else Typeface.DEFAULT
                }
                else -> Typeface.DEFAULT
            }
        } catch (_: Exception) {
            Typeface.DEFAULT
        }
    }
}

class FontCatalogRepository(
    private val context: Context,
    private val localRepo: LocalProjectRepository
) {

    val bundledFonts: List<StudioFontItem> = listOf(
        // Arabic Fonts (16 requested Google Fonts bundled offline in res/font/)
        StudioFontItem("amiri", "Amiri • الأميري", "Amiri", true, FontCategory.ARABIC_QURAN, R.font.amiri),
        StudioFontItem("scheherazade_new", "Scheherazade New • شهرزاد", "Scheherazade New", true, FontCategory.ARABIC_QURAN, R.font.scheherazade_new),
        StudioFontItem("noto_naskh_arabic", "Noto Naskh Arabic • نسخ", "Noto Naskh Arabic", true, FontCategory.ARABIC_QURAN, R.font.noto_naskh_arabic),
        StudioFontItem("lateef", "Lateef • لطيف", "Lateef", true, FontCategory.ARABIC_QURAN, R.font.lateef),
        StudioFontItem("aref_ruqaa", "Aref Ruqaa • عارف رقعة", "Aref Ruqaa", true, FontCategory.ARABIC_DISPLAY, R.font.aref_ruqaa),
        StudioFontItem("cairo", "Cairo • كايرو", "Cairo", true, FontCategory.ARABIC_MODERN, R.font.cairo),
        StudioFontItem("tajawal", "Tajawal • تجول", "Tajawal", true, FontCategory.ARABIC_MODERN, R.font.tajawal),
        StudioFontItem("ibm_plex_sans_arabic", "IBM Plex Sans Arabic", "IBM Plex Sans Arabic", true, FontCategory.ARABIC_MODERN, R.font.ibm_plex_sans_arabic),
        StudioFontItem("noto_sans_arabic", "Noto Sans Arabic • نوتو", "Noto Sans Arabic", true, FontCategory.ARABIC_MODERN, R.font.noto_sans_arabic),
        StudioFontItem("readex_pro", "Readex Pro • ريدكس", "Readex Pro", true, FontCategory.ARABIC_MODERN, R.font.readex_pro),
        StudioFontItem("alexandria", "Alexandria • الإسكندرية", "Alexandria", true, FontCategory.ARABIC_MODERN, R.font.alexandria),
        StudioFontItem("almarai", "Almarai • المراعي", "Almarai", true, FontCategory.ARABIC_MODERN, R.font.almarai),
        StudioFontItem("mada", "Mada • مدى", "Mada", true, FontCategory.ARABIC_MODERN, R.font.mada),
        StudioFontItem("changa", "Changa • تشانجا", "Changa", true, FontCategory.ARABIC_DISPLAY, R.font.changa),
        StudioFontItem("el_messiri", "El Messiri • المسيري", "El Messiri", true, FontCategory.ARABIC_DISPLAY, R.font.el_messiri),
        StudioFontItem("rubik", "Rubik • روبيك", "Rubik", true, FontCategory.ARABIC_DISPLAY, R.font.rubik),

        // English Fonts (12 requested Google Fonts bundled offline in res/font/)
        StudioFontItem("inter", "Inter", "Inter", false, FontCategory.ENGLISH_SANS, R.font.inter),
        StudioFontItem("roboto", "Roboto", "Roboto", false, FontCategory.ENGLISH_SANS, R.font.roboto),
        StudioFontItem("poppins", "Poppins", "Poppins", false, FontCategory.ENGLISH_SANS, R.font.poppins),
        StudioFontItem("montserrat", "Montserrat", "Montserrat", false, FontCategory.ENGLISH_SANS, R.font.montserrat),
        StudioFontItem("manrope", "Manrope", "Manrope", false, FontCategory.ENGLISH_SANS, R.font.manrope),
        StudioFontItem("plus_jakarta_sans", "Plus Jakarta Sans", "Plus Jakarta Sans", false, FontCategory.ENGLISH_SANS, R.font.plus_jakarta_sans),
        StudioFontItem("dm_sans", "DM Sans", "DM Sans", false, FontCategory.ENGLISH_SANS, R.font.dm_sans),
        StudioFontItem("lato", "Lato", "Lato", false, FontCategory.ENGLISH_SANS, R.font.lato),
        StudioFontItem("open_sans", "Open Sans", "Open Sans", false, FontCategory.ENGLISH_SANS, R.font.open_sans),
        StudioFontItem("oswald", "Oswald", "Oswald", false, FontCategory.ENGLISH_DISPLAY, R.font.oswald),
        StudioFontItem("bebas_neue", "Bebas Neue", "Bebas Neue", false, FontCategory.ENGLISH_DISPLAY, R.font.bebas_neue),
        StudioFontItem("playfair_display", "Playfair Display", "Playfair Display", false, FontCategory.ENGLISH_DISPLAY, R.font.playfair_display)
    )

    fun resolveFontById(fontId: String, customFonts: List<CustomFontEntity> = emptyList()): StudioFontItem {
        bundledFonts.firstOrNull { it.id == fontId }?.let { return it }
        customFonts.firstOrNull { it.fontId == fontId }?.let { cf ->
            return StudioFontItem(
                id = cf.fontId,
                displayName = cf.displayName,
                familyName = cf.displayName,
                isArabic = cf.isArabic,
                category = FontCategory.CUSTOM,
                customFilePath = cf.filePath
            )
        }
        return bundledFonts.first { it.id == "cairo" }
    }

    suspend fun importFontFromUri(uri: Uri): Result<StudioFontItem> {
        return try {
            var fileName = "custom_font_${System.currentTimeMillis()}.ttf"
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) fileName = c.getString(idx) ?: fileName
                }
            }
            val lower = fileName.lowercase()
            if (!lower.endsWith(".ttf") && !lower.endsWith(".otf")) {
                return Result.failure(IllegalArgumentException("يرجى اختيار ملف خط بصيغة TTF أو OTF."))
            }
            val destFile = File(MidadMediaUtils.getCustomFontsDir(context), fileName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_"))
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output -> input.copyTo(output) }
            } ?: return Result.failure(IllegalStateException("تعذر قراءة ملف الخط."))

            // Validate font parses as Typeface
            val tf = Typeface.createFromFile(destFile)
            if (tf == null) {
                destFile.delete()
                return Result.failure(IllegalStateException("ملف الخط غير صالح."))
            }

            val id = "custom_${destFile.nameWithoutExtension.lowercase()}"
            val cleanName = destFile.nameWithoutExtension.replace('_', ' ')
            localRepo.addCustomFont(
                CustomFontEntity(
                    fontId = id,
                    displayName = cleanName,
                    filePath = destFile.absolutePath,
                    isArabic = true
                )
            )
            Result.success(
                StudioFontItem(
                    id = id,
                    displayName = cleanName,
                    familyName = cleanName,
                    isArabic = true,
                    category = FontCategory.CUSTOM,
                    customFilePath = destFile.absolutePath
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
