package com.example.core

import android.content.Context
import androidx.media3.common.util.UnstableApi
import com.example.ai.AiStudioRepository
import com.example.data.cloud.CloudSyncRepository
import com.example.data.local.LocalProjectRepository
import com.example.data.local.MidadDatabase
import com.example.export.MidadExportEngine
import com.example.fonts.FontCatalogRepository
import com.example.music.AiMusicPromptAndMediaAnalyzer
import com.example.quran.QuranRepository

@UnstableApi
class MidadContainer(context: Context) {
    private val appContext = context.applicationContext

    val preferences = AppPreferences(appContext)
    val database = MidadDatabase.getInstance(appContext)
    val localRepo = LocalProjectRepository(
        projectDao = database.projectDao(),
        exportDao = database.exportHistoryDao(),
        assetsDao = database.studioAssetsDao(),
        musicDao = database.generatedMusicDao()
    )
    val fontCatalog = FontCatalogRepository(appContext, localRepo)
    val exportEngine = MidadExportEngine(appContext)
    val quranRepository = QuranRepository(appContext, localRepo)
    val aiRepository = AiStudioRepository()
    val aiMusicAnalyzer = AiMusicPromptAndMediaAnalyzer()
    val cloudSyncRepository by lazy { CloudSyncRepository(appContext) }
}
