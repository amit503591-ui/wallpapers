package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ImageQuality
import com.example.model.ScreensaverConfig
import com.example.model.StudioSettings
import com.example.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.screensaverDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "screensaver_settings"
)

class ScreensaverPreferences(private val context: Context) {

    private object Keys {
        val INTERVAL_SECONDS = intPreferencesKey("interval_seconds")
        val SHOW_CLOCK = booleanPreferencesKey("show_clock")
        val SHUFFLE = booleanPreferencesKey("shuffle")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val STORAGE_QUOTA_MB = intPreferencesKey("storage_quota_mb")
        val IMAGE_QUALITY = stringPreferencesKey("image_quality")
        val SLIDESHOW_SPEED_SECONDS = intPreferencesKey("slideshow_speed_seconds")
    }

    val configFlow: Flow<ScreensaverConfig> = context.screensaverDataStore.data.map { prefs ->
        ScreensaverConfig(
            intervalSeconds = prefs[Keys.INTERVAL_SECONDS] ?: 20,
            showClock = prefs[Keys.SHOW_CLOCK] ?: true,
            shuffle = prefs[Keys.SHUFFLE] ?: false
        )
    }

    val themeModeFlow: Flow<ThemeMode> = context.screensaverDataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE]
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }

    val studioSettingsFlow: Flow<StudioSettings> = context.screensaverDataStore.data.map { prefs ->
        val quota = prefs[Keys.STORAGE_QUOTA_MB] ?: 250
        val quality = ImageQuality.entries.firstOrNull { it.name == prefs[Keys.IMAGE_QUALITY] }
            ?: ImageQuality.ULTRA_HD
        val speed = prefs[Keys.SLIDESHOW_SPEED_SECONDS] ?: 5
        StudioSettings(
            storageQuotaMb = quota,
            imageQuality = quality,
            slideshowSpeedSeconds = speed
        )
    }

    suspend fun getConfigOnce(): ScreensaverConfig = configFlow.first()

    suspend fun setIntervalSeconds(seconds: Int) {
        context.screensaverDataStore.edit { it[Keys.INTERVAL_SECONDS] = seconds.coerceIn(5, 300) }
    }

    suspend fun setShowClock(show: Boolean) {
        context.screensaverDataStore.edit { it[Keys.SHOW_CLOCK] = show }
    }

    suspend fun setShuffle(shuffle: Boolean) {
        context.screensaverDataStore.edit { it[Keys.SHUFFLE] = shuffle }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.screensaverDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setStorageQuotaMb(quotaMb: Int) {
        context.screensaverDataStore.edit { it[Keys.STORAGE_QUOTA_MB] = quotaMb.coerceIn(50, 500) }
    }

    suspend fun setImageQuality(quality: ImageQuality) {
        context.screensaverDataStore.edit { it[Keys.IMAGE_QUALITY] = quality.name }
    }

    suspend fun setSlideshowSpeedSeconds(seconds: Int) {
        context.screensaverDataStore.edit { it[Keys.SLIDESHOW_SPEED_SECONDS] = seconds.coerceIn(3, 60) }
    }
}
