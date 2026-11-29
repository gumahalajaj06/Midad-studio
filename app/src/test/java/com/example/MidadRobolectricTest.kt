package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.AppPreferences
import com.example.data.local.ExportHistoryEntity
import com.example.data.local.LocalProjectRepository
import com.example.data.local.MidadDatabase
import com.example.data.local.QuranFavoriteEntity
import com.example.domain.AspectRatioOption
import com.example.domain.MidadProject
import com.example.domain.ProjectType
import com.example.export.MidadExportEngine
import com.example.filters.ColorLabEngine
import com.example.fonts.FontCatalogRepository
import com.example.imageeditor.PhotoEditState
import com.example.imageeditor.PhotoEditorEngine
import com.example.viewmodel.StudioViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MidadRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: MidadDatabase
    private lateinit var localRepo: LocalProjectRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MidadDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        localRepo = LocalProjectRepository(db.projectDao(), db.exportHistoryDao(), db.studioAssetsDao())
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `all 28 bundled arabic and english fonts load as valid typefaces`() {
        val catalog = FontCatalogRepository(context, localRepo)
        assertEquals(28, catalog.bundledFonts.size)
        for (font in catalog.bundledFonts) {
            val tf = font.toAndroidTypeface(context)
            assertNotNull("Failed to load typeface for ${font.id}", tf)
        }
    }

    @Test
    fun `room repository persists projects, archives, export history, and quran favorites`() = runBlocking {
        val project = MidadProject(id = "p1", title = "مشروع تجريبي", type = ProjectType.VIDEO)
        localRepo.saveProject(project)
        val active = localRepo.activeProjects.first()
        assertEquals(1, active.size)
        assertEquals("مشروع تجريبي", active.first().title)

        localRepo.archiveProject("p1", true)
        assertTrue(localRepo.activeProjects.first().isEmpty())
        assertEquals(1, localRepo.archivedProjects.first().size)

        localRepo.recordExport(
            ExportHistoryEntity(
                id = "e1",
                projectId = "p1",
                projectTitle = "مشروع تجريبي",
                outputPath = "/tmp/test.mp4",
                resolution = "1080p",
                fps = 30,
                codec = "H.264",
                container = "MP4",
                fileSizeBytes = 1024L,
                elapsedMs = 500L,
                createdAtMs = 1L
            )
        )
        assertEquals(1, localRepo.exportHistory.first().size)

        val qFav = QuranFavoriteEntity("1:1", 1, "الفاتحة", 1, "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ", "السديس")
        localRepo.toggleQuranFavorite(qFav, false)
        assertEquals(1, localRepo.quranFavorites.first().size)
    }

    @Test
    fun `color lab and photo editor process real bitmaps cleanly`() = runBlocking {
        val src = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(40, 100, 140))
        }
        val autoSettings = ColorLabEngine.analyzeBitmapForSmartColor(src)
        assertEquals("Smart Balanced", autoSettings.presetName)

        val edited = PhotoEditorEngine.renderEditedBitmap(
            src,
            PhotoEditState(
                rotationDeg = 90f,
                flipH = true,
                borderWidthPx = 2f,
                colorSettings = ColorLabEngine.cinematicPresets[1]
            )
        )
        assertEquals(64, edited.width)
        assertEquals(64, edited.height)
    }

    @Test
    fun `studio viewmodel supports undo redo and aspect ratio changes`() {
        val vm = StudioViewModel(
            appContext = context,
            localRepo = localRepo,
            preferences = AppPreferences(context),
            fontCatalog = FontCatalogRepository(context, localRepo),
            exportEngine = MidadExportEngine(context)
        )
        vm.startNewProject("مشروع اختبار", ProjectType.REELS, AspectRatioOption.PORTRAIT_9_16)
        vm.setAspectRatio(AspectRatioOption.LANDSCAPE_16_9)
        assertEquals(AspectRatioOption.LANDSCAPE_16_9, vm.currentProject.value.aspectRatio)
        assertTrue(vm.canUndo.value)
        vm.undo()
        assertEquals(AspectRatioOption.PORTRAIT_9_16, vm.currentProject.value.aspectRatio)
        assertTrue(vm.canRedo.value)
        vm.redo()
        assertEquals(AspectRatioOption.LANDSCAPE_16_9, vm.currentProject.value.aspectRatio)
    }
}
