package com.example

import com.example.audio.SrtSubtitleCodec
import com.example.domain.AspectRatioOption
import com.example.domain.ColorGradingSettings
import com.example.domain.MidadProject
import com.example.domain.ProjectType
import com.example.domain.SubtitleItem
import com.example.domain.TransitionType
import com.example.domain.VideoClipItem
import com.example.editor.AnalyzedClipDecision
import com.example.editor.AutoEditMode
import com.example.editor.SmartAutoEditEngine
import com.example.editor.SmartAutoEditPlan
import com.example.filters.ColorLabEngine
import com.example.filters.CubeLutParser
import com.example.templates.TemplateCategory
import com.example.templates.TemplatesAndAssetsCatalog
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class MidadEnginesUnitTest {

    @Test
    fun `cube lut export and parse roundtrip preserves size and samples`() {
        val settings = ColorGradingSettings(
            presetName = "Test Cinema",
            exposure = 0.25f,
            contrast = 1.15f,
            saturation = 1.1f,
            temperature = 0.12f
        )
        val cubeText = CubeLutParser.exportToCubeString(settings, size = 4)
        val parsed = CubeLutParser.parse(ByteArrayInputStream(cubeText.toByteArray()))
        assertNotNull(parsed)
        assertEquals(4, parsed!!.size)
        val sampled = parsed.sample(0.5f, 0.5f, 0.5f)
        assertEquals(3, sampled.size)
        assertTrue(sampled.all { it in 0f..1f })
    }

    @Test
    fun `srt subtitle codec parses and exports bilingual arabic subtitles`() {
        val subs = listOf(
            SubtitleItem(1, 0L, 2500L, "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ", "In the name of Allah"),
            SubtitleItem(2, 2600L, 5400L, "اصنع رؤيتك", "Create your vision")
        )
        val srt = SrtSubtitleCodec.export(subs)
        val parsed = SrtSubtitleCodec.parse(srt)
        assertEquals(2, parsed.size)
        assertEquals(0L, parsed[0].startMs)
        assertEquals(2500L, parsed[0].endMs)
        assertTrue(parsed[0].text.contains("بِسْمِ اللَّهِ"))
    }

    @Test
    fun `smart auto edit plan builds editable timeline excluding duplicates`() {
        val plan = SmartAutoEditPlan(
            mode = AutoEditMode.CINEMATIC,
            decisions = listOf(
                AnalyzedClipDecision("content://a", "Clip A", 6000L, 1000L, 4000L, 0.9f, false, false, true, TransitionType.DISSOLVE, "good"),
                AnalyzedClipDecision("content://b", "Clip B", 6000L, 0L, 3000L, 0.4f, false, true, false, TransitionType.DISSOLVE, "dup"),
                AnalyzedClipDecision("content://c", "Clip C", 8000L, 500L, 3500L, 0.85f, true, false, true, TransitionType.DISSOLVE, "shaky")
            ),
            beatTimestampsMs = listOf(0L, 1500L, 3000L),
            estimatedBpm = 120,
            musicUriString = "content://music",
            recommendedColorPreset = ColorLabEngine.cinematicPresets[1]
        )
        val project = SmartAutoEditEngine.buildEditableProjectFromPlan(plan)
        assertEquals(2, project.videoClips.size)
        assertEquals(1, project.audioClips.size)
        assertEquals(0.65f, project.videoClips[1].stabilizationStrength, 0.01f)
        assertEquals(6000L, project.totalDurationMs)
    }

    @Test
    fun `templates catalog covers all 13 creative categories`() {
        val nonAllCategories = TemplateCategory.entries.filter { it != TemplateCategory.ALL }
        assertEquals(13, nonAllCategories.size)
        for (cat in nonAllCategories) {
            assertTrue("Missing template for $cat", TemplatesAndAssetsCatalog.builtInTemplates.any { it.category == cat })
        }
    }

    @Test
    fun `project serialization and duration calculation remain consistent`() {
        val project = MidadProject(
            id = "proj_test_1",
            title = "اختبار مِداد",
            type = ProjectType.REELS,
            aspectRatio = AspectRatioOption.PORTRAIT_9_16,
            videoClips = listOf(
                VideoClipItem(
                    id = "c1",
                    uriString = "content://video1",
                    displayName = "Clip 1",
                    sourceDurationMs = 10000L,
                    trimStartMs = 1000L,
                    trimEndMs = 7000L,
                    speed = 2f
                )
            )
        )
        assertEquals(3000L, project.videoClips.first().effectiveDurationMs)
        val json = Json { encodeDefaults = true }
        val decoded = json.decodeFromString<MidadProject>(json.encodeToString(project))
        assertEquals(project.title, decoded.title)
        assertEquals(project.videoClips.size, decoded.videoClips.size)
    }
}
