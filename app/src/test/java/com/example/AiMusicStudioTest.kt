package com.example

import android.content.Context
import android.os.Environment
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.AppPreferences
import com.example.core.MidadMediaUtils
import com.example.data.local.GeneratedMusicEntity
import com.example.data.local.LocalProjectRepository
import com.example.data.local.MidadDatabase
import com.example.domain.AudioClipItem
import com.example.domain.MidadProject
import com.example.domain.ProjectType
import com.example.music.AiMusicPromptAndMediaAnalyzer
import com.example.music.JingleCategory
import com.example.music.MusicAudioFormat
import com.example.music.MusicBackendPayloadMapper
import com.example.music.MusicCatalog
import com.example.music.MusicEditOperation
import com.example.music.MusicGenerationRequest
import com.example.music.MusicGenerationUiState
import com.example.music.MusicInstrument
import com.example.music.MusicMood
import com.example.music.MusicPromptComposer
import com.example.music.MusicProviderType
import com.example.music.MusicProviderUnconfiguredException
import com.example.music.MusicTempoTier
import com.example.music.MusicUsageContext
import com.example.viewmodel.AiMusicViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AiMusicStudioTest {

    private lateinit var context: Context
    private lateinit var db: MidadDatabase
    private lateinit var repo: LocalProjectRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MidadDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = LocalProjectRepository(
            projectDao = db.projectDao(),
            exportDao = db.exportHistoryDao(),
            assetsDao = db.studioAssetsDao(),
            musicDao = db.generatedMusicDao()
        )
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `music catalog contains all 9 Arabic, 8 Turkish, and 19 Global styles with unique IDs`() {
        assertEquals(9, MusicCatalog.arabicStyles.size)
        assertEquals(8, MusicCatalog.turkishStyles.size)
        assertEquals(19, MusicCatalog.globalStyles.size)
        assertEquals(36, MusicCatalog.allStyles.size)
        assertEquals(36, MusicCatalog.allStyles.map { it.id }.distinct().size)
    }

    @Test
    fun `prompt composer builds complete structured prompt with exclusions and jingle specs`() {
        val req = MusicGenerationRequest(
            userPrompt = "موسيقى عربية هادئة بلمسة عود وناي",
            style = MusicCatalog.findStyleById("ar_oud_ney"),
            mood = MusicMood.CALM,
            tempoTier = MusicTempoTier.SLOW,
            bpm = 76,
            durationSec = 30,
            usageContext = MusicUsageContext.INTRO,
            instruments = setOf(MusicInstrument.OUD, MusicInstrument.NEY, MusicInstrument.PIANO),
            instrumentalOnly = true,
            negativePrompt = "heavy distortion drums",
            loopable = true,
            isJingleMode = true,
            jingleCategory = JingleCategory.BRAND_SONIC_LOGO,
            brandName = "Midad Media",
            brandDescription = "Luxury Islamic & Cinema production"
        )
        val built = MusicPromptComposer.buildStructuredPrompt(req)
        assertTrue(built.contains("Oud & Ney Duet"))
        assertTrue(built.contains("76 BPM"))
        assertTrue(built.contains("heavy distortion drums"))
        assertTrue(built.contains("Seamless loopable ending"))
        assertTrue(built.contains("Brand: Midad Media"))
        assertTrue(built.contains("Instrumental only"))
    }

    @Test(expected = MusicProviderUnconfiguredException::class)
    fun `empty backend url throws MusicProviderUnconfiguredException instead of faking audio`() {
        MusicBackendPayloadMapper.validateBackendUrl("   ")
    }

    @Test
    fun `provider payload mapper clamps duration and enforces instrumental capability`() {
        val req = MusicGenerationRequest(
            userPrompt = "Dramatic trailer",
            style = MusicCatalog.findStyleById("gl_epic"),
            mood = MusicMood.EPIC,
            tempoTier = MusicTempoTier.FAST,
            bpm = 130,
            durationSec = 260,
            usageContext = MusicUsageContext.VIDEO,
            instruments = setOf(MusicInstrument.ORCHESTRA),
            instrumentalOnly = false
        )
        val stabilityJson = MusicBackendPayloadMapper.buildGeneratePayloadJson(
            providerType = MusicProviderType.STABILITY_AUDIO,
            request = req,
            finalPrompt = "Epic orchestral score",
            variationIndex = 0
        )
        assertEquals(190, stabilityJson.getInt("durationSec"))
        assertTrue(stabilityJson.getBoolean("instrumentalOnly"))

        val elevenJson = MusicBackendPayloadMapper.buildGeneratePayloadJson(
            providerType = MusicProviderType.ELEVENLABS_MUSIC,
            request = req,
            finalPrompt = "Epic orchestral score",
            variationIndex = 1
        )
        assertEquals(260, elevenJson.getInt("durationSec"))
        assertFalse(elevenJson.getBoolean("instrumentalOnly"))
    }

    @Test
    fun `provider capability gating disables unsupported stem separation`() {
        val caps = MusicCatalog.capabilitiesFor(MusicProviderType.ELEVENLABS_MUSIC)
        assertTrue(MusicEditOperation.EXTEND.isSupportedBy(caps))
        assertTrue(MusicEditOperation.AUDIO_TO_AUDIO_REMIX.isSupportedBy(caps))
        assertTrue(MusicEditOperation.INPAINT_SEGMENT.isSupportedBy(caps))
        assertFalse(MusicEditOperation.STEM_SEPARATION.isSupportedBy(caps))
    }

    @Test
    fun `Room generated music CRUD, favorites, rename, project usage, and deletion`() = runBlocking {
        val tempAudio = File(MidadMediaUtils.getMusicStudioDir(context), "test_track.mp3").apply {
            writeBytes(ByteArray(1024) { 1 })
        }
        val entity = GeneratedMusicEntity(
            id = "mus_001",
            title = "تركية حزينة",
            prompt = "موسيقى تركية حزينة",
            optimizedPrompt = "Emotional Turkish violin and oud",
            styleId = "tr_emotional",
            styleLabelAr = "تركي حزين وعاطفي",
            moodLabelAr = "حزين",
            usageContext = "فيديو",
            durationMs = 30_000L,
            bpm = 78,
            format = MusicAudioFormat.MP3.id,
            providerId = MusicProviderType.ELEVENLABS_MUSIC.id,
            licenseSummary = "Plan license",
            commercialAllowed = true,
            localFilePath = tempAudio.absolutePath
        )

        repo.saveGeneratedMusic(entity)
        var all = repo.generatedMusicTracks.first()
        assertEquals(1, all.size)

        repo.toggleFavoriteMusic("mus_001", currentlyFav = false)
        repo.renameGeneratedMusic("mus_001", "مقطوعة درامية نهائية")
        repo.linkMusicToProject("mus_001", "proj_abc")

        all = repo.generatedMusicTracks.first()
        assertTrue(all.first().isFavorite)
        assertEquals("مقطوعة درامية نهائية", all.first().title)
        assertTrue(all.first().usedInProjectIdsJson.contains("proj_abc"))

        repo.deleteGeneratedMusic(all.first())
        assertFalse(tempAudio.exists())
        assertTrue(repo.generatedMusicTracks.first().isEmpty())
    }

    @Test
    fun `AudioClipItem with AI music metadata and loopEnabled preserves across Room save and reload`() = runBlocking {
        val project = MidadProject(
            id = "proj_music_1",
            title = "مشروع بموسيقى AI",
            type = ProjectType.VIDEO,
            audioClips = listOf(
                AudioClipItem(
                    id = "aud_1",
                    uriString = "file:///tmp/ai_music.mp3",
                    title = "عود وناي",
                    sourceDurationMs = 30_000L,
                    trimStartMs = 0L,
                    trimEndMs = 30_000L,
                    timelineStartMs = 1500L,
                    fadeInMs = 500L,
                    fadeOutMs = 1200L,
                    duckingEnabled = true,
                    loopEnabled = true,
                    musicTrackId = "mus_999"
                )
            )
        )
        repo.saveProject(project)
        val loaded = repo.getProject("proj_music_1")
        assertNotNull(loaded)
        assertEquals(1, loaded!!.audioClips.size)
        val clip = loaded.audioClips.first()
        assertTrue(clip.loopEnabled)
        assertTrue(clip.duckingEnabled)
        assertEquals("mus_999", clip.musicTrackId)
        assertEquals(1500L, clip.timelineStartMs)
    }

    @Test
    fun `legacy MidadProject JSON without loopEnabled deserializes safely`() {
        val legacyJson = """
            {"id":"legacy_1","title":"Legacy","audioClips":[{"id":"a1","uriString":"file:///a.mp3","title":"Legacy Audio"}]}
        """.trimIndent()
        val decoded = Json { ignoreUnknownKeys = true }.decodeFromString<MidadProject>(legacyJson)
        assertEquals(1, decoded.audioClips.size)
        assertFalse(decoded.audioClips.first().loopEnabled)
    }

    @Test
    fun `Midad Studio public folder relative paths and fallback saves work cleanly`() {
        assertEquals("Movies/Midad Studio", MidadMediaUtils.buildPublicRelativePath(Environment.DIRECTORY_MOVIES))
        assertEquals("Music/Midad Studio", MidadMediaUtils.buildPublicRelativePath(Environment.DIRECTORY_MUSIC))
        assertEquals("Pictures/Midad Studio", MidadMediaUtils.buildPublicRelativePath(Environment.DIRECTORY_PICTURES))

        val sampleMp3 = File(context.cacheDir, "sample_export.mp3").apply { writeBytes(ByteArray(512) { 7 }) }
        val savedAudio = MidadMediaUtils.saveAudioToMidadStudioFolder(context, sampleMp3, "sample_export.mp3")
        assertTrue(savedAudio.isSuccess)
    }

    @Test
    fun `AiMusicViewModel transitions to Unconfigured when backend URL is missing`() = runBlocking {
        val vm = AiMusicViewModel(
            appContext = context,
            localRepo = repo,
            preferences = AppPreferences(context),
            aiAnalyzer = AiMusicPromptAndMediaAnalyzer()
        )
        vm.generateMusic(
            MusicGenerationRequest(
                userPrompt = "موسيقى هادئة",
                style = MusicCatalog.arabicStyles.first(),
                mood = MusicMood.CALM,
                tempoTier = MusicTempoTier.SLOW,
                bpm = 75,
                durationSec = 15,
                usageContext = MusicUsageContext.VIDEO,
                instruments = setOf(MusicInstrument.OUD)
            )
        )
        // Wait briefly for coroutine execution
        kotlinx.coroutines.delay(350L)
        assertTrue(vm.uiState.value is MusicGenerationUiState.Unconfigured)
    }
}
