package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.domain.ColorGradingSettings
import com.example.domain.MidadProject
import com.example.domain.ProjectType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val projectType: String,
    val aspectRatio: String,
    val durationMs: Long,
    val projectJson: String,
    val archived: Boolean = false,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Entity(tableName = "export_history")
data class ExportHistoryEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val projectTitle: String,
    val outputPath: String,
    val resolution: String,
    val fps: Int,
    val codec: String,
    val container: String,
    val fileSizeBytes: Long,
    val elapsedMs: Long,
    val createdAtMs: Long
)

@Entity(tableName = "favorite_fonts")
data class FavoriteFontEntity(
    @PrimaryKey val fontId: String,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_fonts")
data class CustomFontEntity(
    @PrimaryKey val fontId: String,
    val displayName: String,
    val filePath: String,
    val isArabic: Boolean,
    val importedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "color_presets")
data class ColorPresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val settingsJson: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "typography_presets")
data class TypographyPresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val fontId: String,
    val animationId: String,
    val colorHex: String,
    val gradientColorHex: String?,
    val outlineColorHex: String,
    val glowIntensity: Float,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_templates")
data class UserTemplateEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val aspectRatio: String,
    val description: String,
    val payloadJson: String,
    val isFavorite: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "quran_favorites")
data class QuranFavoriteEntity(
    @PrimaryKey val key: String, // "surah:ayah"
    val surahNumber: Int,
    val surahNameAr: String,
    val ayahNumber: Int,
    val ayahTextUthmani: String,
    val reciterName: String,
    val savedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "quran_history")
data class QuranHistoryEntity(
    @PrimaryKey val id: String,
    val surahNumber: Int,
    val surahNameAr: String,
    val startAyah: Int,
    val endAyah: Int,
    val reciterName: String,
    val templateName: String,
    val exportedPath: String?,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "downloaded_assets")
data class DownloadedAssetEntity(
    @PrimaryKey val assetKey: String,
    val category: String, // QURAN_AUDIO, MUSIC, SFX, LUT
    val title: String,
    val sourceUrl: String,
    val licenseName: String,
    val localPath: String,
    val sizeBytes: Long,
    val downloadedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "generated_music")
data class GeneratedMusicEntity(
    @PrimaryKey val id: String,
    val title: String,
    val prompt: String,
    val optimizedPrompt: String,
    val styleId: String,
    val styleLabelAr: String,
    val moodLabelAr: String,
    val usageContext: String,
    val durationMs: Long,
    val bpm: Int,
    val format: String,
    val providerId: String,
    val licenseSummary: String,
    val commercialAllowed: Boolean,
    val localFilePath: String,
    val publicExportUri: String? = null,
    val isFavorite: Boolean = false,
    val usedInProjectIdsJson: String = "[]",
    val waveformJson: String = "[]",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects WHERE archived = 0 ORDER BY updatedAtMs DESC")
    fun observeActiveProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE archived = 1 ORDER BY updatedAtMs DESC")
    fun observeArchivedProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(entity: ProjectEntity)

    @Query("UPDATE projects SET archived = :archived, updatedAtMs = :updatedAt WHERE id = :id")
    suspend fun setArchived(id: String, archived: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProjectById(id: String)
}

@Dao
interface ExportHistoryDao {
    @Query("SELECT * FROM export_history ORDER BY createdAtMs DESC")
    fun observeExports(): Flow<List<ExportHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExport(entity: ExportHistoryEntity)

    @Query("DELETE FROM export_history WHERE id = :id")
    suspend fun deleteExportById(id: String)
}

@Dao
interface StudioAssetsDao {
    @Query("SELECT * FROM favorite_fonts")
    fun observeFavoriteFontIds(): Flow<List<FavoriteFontEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavoriteFont(entity: FavoriteFontEntity)

    @Query("DELETE FROM favorite_fonts WHERE fontId = :fontId")
    suspend fun removeFavoriteFont(fontId: String)

    @Query("SELECT * FROM custom_fonts ORDER BY importedAtMs DESC")
    fun observeCustomFonts(): Flow<List<CustomFontEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomFont(entity: CustomFontEntity)

    @Query("SELECT * FROM color_presets ORDER BY createdAtMs DESC")
    fun observeColorPresets(): Flow<List<ColorPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertColorPreset(entity: ColorPresetEntity)

    @Query("DELETE FROM color_presets WHERE id = :id")
    suspend fun deleteColorPreset(id: String)

    @Query("SELECT * FROM typography_presets ORDER BY createdAtMs DESC")
    fun observeTypographyPresets(): Flow<List<TypographyPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTypographyPreset(entity: TypographyPresetEntity)

    @Query("SELECT * FROM user_templates ORDER BY createdAtMs DESC")
    fun observeUserTemplates(): Flow<List<UserTemplateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserTemplate(entity: UserTemplateEntity)

    @Query("UPDATE user_templates SET isFavorite = :fav WHERE id = :id")
    suspend fun setTemplateFavorite(id: String, fav: Boolean)

    @Query("SELECT * FROM quran_favorites ORDER BY savedAtMs DESC")
    fun observeQuranFavorites(): Flow<List<QuranFavoriteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuranFavorite(entity: QuranFavoriteEntity)

    @Query("DELETE FROM quran_favorites WHERE `key` = :key")
    suspend fun deleteQuranFavorite(key: String)

    @Query("SELECT * FROM quran_history ORDER BY createdAtMs DESC")
    fun observeQuranHistory(): Flow<List<QuranHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuranHistory(entity: QuranHistoryEntity)

    @Query("SELECT * FROM downloaded_assets ORDER BY downloadedAtMs DESC")
    fun observeDownloadedAssets(): Flow<List<DownloadedAssetEntity>>

    @Query("SELECT * FROM downloaded_assets WHERE assetKey = :key LIMIT 1")
    suspend fun getDownloadedAsset(key: String): DownloadedAssetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDownloadedAsset(entity: DownloadedAssetEntity)
}

@Dao
interface GeneratedMusicDao {
    @Query("SELECT * FROM generated_music ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<GeneratedMusicEntity>>

    @Query("SELECT * FROM generated_music WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): GeneratedMusicEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: GeneratedMusicEntity)

    @Query("UPDATE generated_music SET isFavorite = :fav WHERE id = :id")
    suspend fun setFavorite(id: String, fav: Boolean)

    @Query("UPDATE generated_music SET title = :title WHERE id = :id")
    suspend fun rename(id: String, title: String)

    @Query("UPDATE generated_music SET publicExportUri = :uri WHERE id = :id")
    suspend fun updatePublicUri(id: String, uri: String)

    @Query("UPDATE generated_music SET usedInProjectIdsJson = :projectIdsJson WHERE id = :id")
    suspend fun updateUsedProjects(id: String, projectIdsJson: String)

    @Query("DELETE FROM generated_music WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(
    entities = [
        ProjectEntity::class,
        ExportHistoryEntity::class,
        FavoriteFontEntity::class,
        CustomFontEntity::class,
        ColorPresetEntity::class,
        TypographyPresetEntity::class,
        UserTemplateEntity::class,
        QuranFavoriteEntity::class,
        QuranHistoryEntity::class,
        DownloadedAssetEntity::class,
        GeneratedMusicEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class MidadDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun exportHistoryDao(): ExportHistoryDao
    abstract fun studioAssetsDao(): StudioAssetsDao
    abstract fun generatedMusicDao(): GeneratedMusicDao

    companion object {
        @Volatile
        private var INSTANCE: MidadDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS generated_music (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        prompt TEXT NOT NULL,
                        optimizedPrompt TEXT NOT NULL,
                        styleId TEXT NOT NULL,
                        styleLabelAr TEXT NOT NULL,
                        moodLabelAr TEXT NOT NULL,
                        usageContext TEXT NOT NULL,
                        durationMs INTEGER NOT NULL,
                        bpm INTEGER NOT NULL,
                        format TEXT NOT NULL,
                        providerId TEXT NOT NULL,
                        licenseSummary TEXT NOT NULL,
                        commercialAllowed INTEGER NOT NULL,
                        localFilePath TEXT NOT NULL,
                        publicExportUri TEXT,
                        isFavorite INTEGER NOT NULL,
                        usedInProjectIdsJson TEXT NOT NULL,
                        waveformJson TEXT NOT NULL,
                        createdAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): MidadDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MidadDatabase::class.java,
                    "midad_studio.db"
                ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
            }
        }
    }
}

class LocalProjectRepository(
    private val projectDao: ProjectDao,
    private val exportDao: ExportHistoryDao,
    private val assetsDao: StudioAssetsDao,
    private val musicDao: GeneratedMusicDao? = null
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val activeProjects: Flow<List<MidadProject>> = projectDao.observeActiveProjects().map { list ->
        list.mapNotNull { entity -> runCatching { json.decodeFromString<MidadProject>(entity.projectJson) }.getOrNull() }
    }

    val archivedProjects: Flow<List<MidadProject>> = projectDao.observeArchivedProjects().map { list ->
        list.mapNotNull { entity -> runCatching { json.decodeFromString<MidadProject>(entity.projectJson) }.getOrNull() }
    }

    val exportHistory: Flow<List<ExportHistoryEntity>> = exportDao.observeExports()
    val favoriteFontIds: Flow<Set<String>> = assetsDao.observeFavoriteFontIds().map { list -> list.map { it.fontId }.toSet() }
    val customFonts: Flow<List<CustomFontEntity>> = assetsDao.observeCustomFonts()
    val colorPresets: Flow<List<ColorPresetEntity>> = assetsDao.observeColorPresets()
    val typographyPresets: Flow<List<TypographyPresetEntity>> = assetsDao.observeTypographyPresets()
    val userTemplates: Flow<List<UserTemplateEntity>> = assetsDao.observeUserTemplates()
    val quranFavorites: Flow<List<QuranFavoriteEntity>> = assetsDao.observeQuranFavorites()
    val quranHistory: Flow<List<QuranHistoryEntity>> = assetsDao.observeQuranHistory()
    val downloadedAssets: Flow<List<DownloadedAssetEntity>> = assetsDao.observeDownloadedAssets()

    suspend fun saveProject(project: MidadProject) {
        val updated = project.copy(updatedAtMs = System.currentTimeMillis())
        val encoded = json.encodeToString(updated)
        projectDao.upsertProject(
            ProjectEntity(
                id = updated.id,
                title = updated.title,
                projectType = updated.type.name,
                aspectRatio = updated.aspectRatio.name,
                durationMs = updated.totalDurationMs,
                projectJson = encoded,
                archived = updated.archived,
                createdAtMs = updated.createdAtMs,
                updatedAtMs = updated.updatedAtMs
            )
        )
    }

    suspend fun getProject(id: String): MidadProject? {
        val entity = projectDao.getProjectById(id) ?: return null
        return runCatching { json.decodeFromString<MidadProject>(entity.projectJson) }.getOrNull()
    }

    suspend fun duplicateProject(project: MidadProject): MidadProject {
        val copy = project.copy(
            id = java.util.UUID.randomUUID().toString().take(12),
            title = "${project.title} (نسخة)",
            createdAtMs = System.currentTimeMillis(),
            updatedAtMs = System.currentTimeMillis()
        )
        saveProject(copy)
        return copy
    }

    suspend fun archiveProject(id: String, archived: Boolean) {
        val existing = getProject(id) ?: return
        saveProject(existing.copy(archived = archived))
    }

    suspend fun deleteProject(id: String) = projectDao.deleteProjectById(id)

    suspend fun recordExport(entity: ExportHistoryEntity) = exportDao.insertExport(entity)
    suspend fun deleteExport(id: String) = exportDao.deleteExportById(id)

    suspend fun toggleFavoriteFont(fontId: String, isFav: Boolean) {
        if (isFav) assetsDao.removeFavoriteFont(fontId) else assetsDao.addFavoriteFont(FavoriteFontEntity(fontId))
    }

    suspend fun addCustomFont(entity: CustomFontEntity) = assetsDao.insertCustomFont(entity)

    suspend fun saveColorPreset(name: String, settings: ColorGradingSettings) {
        val id = java.util.UUID.randomUUID().toString().take(10)
        assetsDao.insertColorPreset(
            ColorPresetEntity(
                id = id,
                name = name,
                settingsJson = json.encodeToString(settings.copy(presetName = name))
            )
        )
    }

    suspend fun deleteColorPreset(id: String) = assetsDao.deleteColorPreset(id)

    suspend fun saveTypographyPreset(preset: TypographyPresetEntity) = assetsDao.insertTypographyPreset(preset)

    suspend fun saveUserTemplate(template: UserTemplateEntity) = assetsDao.upsertUserTemplate(template)

    suspend fun toggleQuranFavorite(entity: QuranFavoriteEntity, currentlyFav: Boolean) {
        if (currentlyFav) assetsDao.deleteQuranFavorite(entity.key) else assetsDao.insertQuranFavorite(entity)
    }

    suspend fun addQuranHistory(entity: QuranHistoryEntity) = assetsDao.insertQuranHistory(entity)

    suspend fun getDownloadedAsset(key: String): DownloadedAssetEntity? = assetsDao.getDownloadedAsset(key)
    suspend fun saveDownloadedAsset(entity: DownloadedAssetEntity) = assetsDao.insertDownloadedAsset(entity)

    // --- Generated AI Music Library ---
    val generatedMusicTracks: Flow<List<GeneratedMusicEntity>> =
        musicDao?.observeAll() ?: kotlinx.coroutines.flow.flowOf(emptyList())

    suspend fun saveGeneratedMusic(entity: GeneratedMusicEntity) {
        musicDao?.upsert(entity)
    }

    suspend fun toggleFavoriteMusic(id: String, currentlyFav: Boolean) {
        musicDao?.setFavorite(id, !currentlyFav)
    }

    suspend fun renameGeneratedMusic(id: String, newTitle: String) {
        if (newTitle.isNotBlank()) musicDao?.rename(id, newTitle.trim())
    }

    suspend fun updateGeneratedMusicPublicUri(id: String, uri: String) {
        musicDao?.updatePublicUri(id, uri)
    }

    suspend fun linkMusicToProject(musicId: String, projectId: String) {
        val dao = musicDao ?: return
        val existing = dao.getById(musicId) ?: return
        val currentIds = runCatching {
            json.decodeFromString<List<String>>(existing.usedInProjectIdsJson)
        }.getOrDefault(emptyList())
        if (!currentIds.contains(projectId)) {
            dao.updateUsedProjects(musicId, json.encodeToString(currentIds + projectId))
        }
    }

    suspend fun deleteGeneratedMusic(entity: GeneratedMusicEntity) {
        runCatching { java.io.File(entity.localFilePath).delete() }
        musicDao?.deleteById(entity.id)
    }
}
