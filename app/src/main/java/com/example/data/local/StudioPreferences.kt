package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ExportResolution
import com.example.ui.theme.StudioThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(name = "maya_studio_prefs")

data class StudioPreferencesState(
    val themeMode: StudioThemeMode = StudioThemeMode.DARK_STUDIO,
    val language: String = "English",
    val defaultResolution: ExportResolution = ExportResolution.RES_1080P,
    val defaultFps: Int = 30,
    val cloudBackupEnabled: Boolean = true,
    val autoSaveDrafts: Boolean = true,
    val externalVideoApiUrl: String = "",
    val hasCompletedOnboarding: Boolean = false
)

class StudioPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val DEFAULT_RESOLUTION = stringPreferencesKey("default_resolution")
        val DEFAULT_FPS = intPreferencesKey("default_fps")
        val CLOUD_BACKUP = booleanPreferencesKey("cloud_backup")
        val AUTO_SAVE_DRAFTS = booleanPreferencesKey("auto_save_drafts")
        val EXTERNAL_VIDEO_API_URL = stringPreferencesKey("external_video_api_url")
        val ONBOARDED = booleanPreferencesKey("has_completed_onboarding")
    }

    val preferencesFlow: Flow<StudioPreferencesState> = context.studioDataStore.data.map { prefs ->
        StudioPreferencesState(
            themeMode = StudioThemeMode.fromKey(prefs[Keys.THEME_MODE] ?: "DARK_STUDIO"),
            language = prefs[Keys.LANGUAGE] ?: "English",
            defaultResolution = ExportResolution.fromLabel(prefs[Keys.DEFAULT_RESOLUTION] ?: "1080p"),
            defaultFps = prefs[Keys.DEFAULT_FPS] ?: 30,
            cloudBackupEnabled = prefs[Keys.CLOUD_BACKUP] ?: true,
            autoSaveDrafts = prefs[Keys.AUTO_SAVE_DRAFTS] ?: true,
            externalVideoApiUrl = prefs[Keys.EXTERNAL_VIDEO_API_URL] ?: "",
            hasCompletedOnboarding = prefs[Keys.ONBOARDED] ?: false
        )
    }

    suspend fun setThemeMode(mode: StudioThemeMode) {
        context.studioDataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setLanguage(language: String) {
        context.studioDataStore.edit { it[Keys.LANGUAGE] = language }
    }

    suspend fun setDefaultExport(resolution: ExportResolution, fps: Int) {
        context.studioDataStore.edit {
            it[Keys.DEFAULT_RESOLUTION] = resolution.label
            it[Keys.DEFAULT_FPS] = fps
        }
    }

    suspend fun setCloudBackupEnabled(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.CLOUD_BACKUP] = enabled }
    }

    suspend fun setAutoSaveDrafts(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.AUTO_SAVE_DRAFTS] = enabled }
    }

    suspend fun setExternalVideoApiUrl(url: String) {
        context.studioDataStore.edit { it[Keys.EXTERNAL_VIDEO_API_URL] = url.trim() }
    }

    suspend fun markOnboarded() {
        context.studioDataStore.edit { it[Keys.ONBOARDED] = true }
    }
}
