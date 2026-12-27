package com.rakibtech.xrbrowser.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rakibtech.xrbrowser.data.model.AppSettings
import com.rakibtech.xrbrowser.data.model.AppThemeMode
import com.rakibtech.xrbrowser.data.model.VeilUrls
import com.rakibtech.xrbrowser.data.model.WebRtcMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.veilDataStore: DataStore<Preferences> by preferencesDataStore(name = "veil_settings")

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_START_URL = stringPreferencesKey("default_start_url")
        val DEFAULT_WEBRTC_MODE = stringPreferencesKey("default_webrtc_mode")
        val DEFAULT_CANVAS_NOISE = booleanPreferencesKey("default_canvas_noise")
        val DEFAULT_AUDIO_NOISE = booleanPreferencesKey("default_audio_noise")
        val CLEAR_CACHE_ON_SWITCH = booleanPreferencesKey("clear_cache_on_switch")
        val BLOCK_POPUPS = booleanPreferencesKey("block_popups")
        val GITHUB_REPO = stringPreferencesKey("github_repo")
    }

    val settingsFlow: Flow<AppSettings> = context.veilDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { AppThemeMode.valueOf(it) }.getOrNull()
            } ?: AppThemeMode.DARK,
            defaultStartUrl = prefs[Keys.DEFAULT_START_URL] ?: VeilUrls.LAB_URL,
            defaultWebRtcMode = prefs[Keys.DEFAULT_WEBRTC_MODE]?.let {
                runCatching { WebRtcMode.valueOf(it) }.getOrNull()
            } ?: WebRtcMode.DISABLED,
            defaultCanvasNoise = prefs[Keys.DEFAULT_CANVAS_NOISE] ?: true,
            defaultAudioNoise = prefs[Keys.DEFAULT_AUDIO_NOISE] ?: true,
            clearCacheOnProfileSwitch = prefs[Keys.CLEAR_CACHE_ON_SWITCH] ?: true,
            blockPopups = prefs[Keys.BLOCK_POPUPS] ?: true,
            githubRepo = prefs[Keys.GITHUB_REPO].orEmpty(),
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.veilDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDefaultStartUrl(url: String) {
        context.veilDataStore.edit { it[Keys.DEFAULT_START_URL] = url.trim().ifBlank { VeilUrls.LAB_URL } }
    }

    suspend fun setDefaultWebRtcMode(mode: WebRtcMode) {
        context.veilDataStore.edit { it[Keys.DEFAULT_WEBRTC_MODE] = mode.name }
    }

    suspend fun setDefaultCanvasNoise(enabled: Boolean) {
        context.veilDataStore.edit { it[Keys.DEFAULT_CANVAS_NOISE] = enabled }
    }

    suspend fun setDefaultAudioNoise(enabled: Boolean) {
        context.veilDataStore.edit { it[Keys.DEFAULT_AUDIO_NOISE] = enabled }
    }

    suspend fun setClearCacheOnSwitch(enabled: Boolean) {
        context.veilDataStore.edit { it[Keys.CLEAR_CACHE_ON_SWITCH] = enabled }
    }

    suspend fun setBlockPopups(enabled: Boolean) {
        context.veilDataStore.edit { it[Keys.BLOCK_POPUPS] = enabled }
    }

    suspend fun setGithubRepo(repoSlug: String) {
        context.veilDataStore.edit { it[Keys.GITHUB_REPO] = repoSlug.trim() }
    }
}
