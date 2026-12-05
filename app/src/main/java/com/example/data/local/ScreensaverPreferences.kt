package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ScreensaverConfig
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
    }

    val configFlow: Flow<ScreensaverConfig> = context.screensaverDataStore.data.map { prefs ->
        ScreensaverConfig(
            intervalSeconds = prefs[Keys.INTERVAL_SECONDS] ?: 20,
            showClock = prefs[Keys.SHOW_CLOCK] ?: true,
            shuffle = prefs[Keys.SHUFFLE] ?: false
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
}
