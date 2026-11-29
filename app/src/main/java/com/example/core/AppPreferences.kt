package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.midadDataStore: DataStore<Preferences> by preferencesDataStore(name = "midad_studio_prefs")

enum class ThemeMode(val labelAr: String, val labelEn: String) {
    DARK("داكن سينمائي", "Cinematic Dark"),
    LIGHT("فاتح نقي", "Studio Light"),
    AUTO("تلقائي (النظام)", "System Auto")
}

enum class AppLanguage(val code: String, val label: String) {
    AR("ar", "العربية"),
    EN("en", "English"),
    SYSTEM("system", "Auto / تلقائي")
}

enum class PreviewQuality(val maxDim: Int, val labelAr: String, val labelEn: String) {
    LOW(540, "سريع (540p)", "Fast (540p)"),
    BALANCED(720, "متوازن (720p)", "Balanced (720p)"),
    HIGH(1080, "فائق (1080p)", "High (1080p)")
}

data class StudioPreferencesState(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val language: AppLanguage = AppLanguage.AR,
    val previewQuality: PreviewQuality = PreviewQuality.BALANCED,
    val defaultResolution: String = "1080p",
    val defaultFps: Int = 30,
    val autoSaveEnabled: Boolean = true,
    val aiCloudConsentAccepted: Boolean = false,
    val dailyQuranReminderEnabled: Boolean = false,
    val dailyQuranReminderHour: Int = 8,
    val cloudSyncEnabled: Boolean = false,
    val activePlanCode: String = "FREE",
    val customAiEndpoint: String = "",
    val musicBackendUrl: String = "",
    val musicProviderId: String = "ELEVENLABS_MUSIC",
    val musicAudioFormat: String = "MP3"
)

class AppPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val PREVIEW_QUALITY = stringPreferencesKey("preview_quality")
        val DEFAULT_RESOLUTION = stringPreferencesKey("default_resolution")
        val DEFAULT_FPS = intPreferencesKey("default_fps")
        val AUTO_SAVE = booleanPreferencesKey("auto_save")
        val AI_CONSENT = booleanPreferencesKey("ai_cloud_consent")
        val QURAN_REMINDER_ENABLED = booleanPreferencesKey("quran_reminder_enabled")
        val QURAN_REMINDER_HOUR = intPreferencesKey("quran_reminder_hour")
        val CLOUD_SYNC_ENABLED = booleanPreferencesKey("cloud_sync_enabled")
        val ACTIVE_PLAN = stringPreferencesKey("active_plan")
        val CUSTOM_AI_ENDPOINT = stringPreferencesKey("custom_ai_endpoint")
        val MUSIC_BACKEND_URL = stringPreferencesKey("music_backend_url")
        val MUSIC_PROVIDER_ID = stringPreferencesKey("music_provider_id")
        val MUSIC_AUDIO_FORMAT = stringPreferencesKey("music_audio_format")
    }

    val stateFlow: Flow<StudioPreferencesState> = context.midadDataStore.data.map { prefs ->
        StudioPreferencesState(
            themeMode = enumValues<ThemeMode>().firstOrNull { it.name == prefs[Keys.THEME_MODE] } ?: ThemeMode.DARK,
            language = enumValues<AppLanguage>().firstOrNull { it.name == prefs[Keys.LANGUAGE] } ?: AppLanguage.AR,
            previewQuality = enumValues<PreviewQuality>().firstOrNull { it.name == prefs[Keys.PREVIEW_QUALITY] } ?: PreviewQuality.BALANCED,
            defaultResolution = prefs[Keys.DEFAULT_RESOLUTION] ?: "1080p",
            defaultFps = prefs[Keys.DEFAULT_FPS] ?: 30,
            autoSaveEnabled = prefs[Keys.AUTO_SAVE] ?: true,
            aiCloudConsentAccepted = prefs[Keys.AI_CONSENT] ?: false,
            dailyQuranReminderEnabled = prefs[Keys.QURAN_REMINDER_ENABLED] ?: false,
            dailyQuranReminderHour = prefs[Keys.QURAN_REMINDER_HOUR] ?: 8,
            cloudSyncEnabled = prefs[Keys.CLOUD_SYNC_ENABLED] ?: false,
            activePlanCode = prefs[Keys.ACTIVE_PLAN] ?: "FREE",
            customAiEndpoint = prefs[Keys.CUSTOM_AI_ENDPOINT] ?: "",
            musicBackendUrl = prefs[Keys.MUSIC_BACKEND_URL] ?: "",
            musicProviderId = prefs[Keys.MUSIC_PROVIDER_ID] ?: "ELEVENLABS_MUSIC",
            musicAudioFormat = prefs[Keys.MUSIC_AUDIO_FORMAT] ?: "MP3"
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.midadDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.midadDataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setPreviewQuality(quality: PreviewQuality) {
        context.midadDataStore.edit { it[Keys.PREVIEW_QUALITY] = quality.name }
    }

    suspend fun setDefaultExport(resolution: String, fps: Int) {
        context.midadDataStore.edit {
            it[Keys.DEFAULT_RESOLUTION] = resolution
            it[Keys.DEFAULT_FPS] = fps
        }
    }

    suspend fun setAutoSave(enabled: Boolean) {
        context.midadDataStore.edit { it[Keys.AUTO_SAVE] = enabled }
    }

    suspend fun setAiCloudConsent(accepted: Boolean) {
        context.midadDataStore.edit { it[Keys.AI_CONSENT] = accepted }
    }

    suspend fun setDailyQuranReminder(enabled: Boolean, hour: Int) {
        context.midadDataStore.edit {
            it[Keys.QURAN_REMINDER_ENABLED] = enabled
            it[Keys.QURAN_REMINDER_HOUR] = hour.coerceIn(0, 23)
        }
    }

    suspend fun setCloudSyncEnabled(enabled: Boolean) {
        context.midadDataStore.edit { it[Keys.CLOUD_SYNC_ENABLED] = enabled }
    }

    suspend fun setCustomAiEndpoint(endpoint: String) {
        context.midadDataStore.edit { it[Keys.CUSTOM_AI_ENDPOINT] = endpoint.trim() }
    }

    suspend fun setMusicBackendSettings(backendUrl: String, providerId: String, audioFormat: String) {
        context.midadDataStore.edit {
            it[Keys.MUSIC_BACKEND_URL] = backendUrl.trim().trimEnd('/')
            it[Keys.MUSIC_PROVIDER_ID] = providerId
            it[Keys.MUSIC_AUDIO_FORMAT] = audioFormat
        }
    }
}
