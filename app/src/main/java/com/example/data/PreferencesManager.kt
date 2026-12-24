package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.aajDataStore: DataStore<Preferences> by preferencesDataStore(name = "aaj_settings")

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

data class PrivacyPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val readReceiptsEnabled: Boolean = true,
    val showOnlineStatus: Boolean = true,
    val verifyKeysWarningEnabled: Boolean = true,
    val disappearingMessagesHours: Int = 0 // 0 = off, 24 = 24h, 168 = 7d
)

class PreferencesManager(private val context: Context) {

    val preferences: Flow<PrivacyPreferences> = context.aajDataStore.data.map { prefs ->
        val themeName = prefs[KEY_THEME_MODE] ?: ThemeMode.SYSTEM.name
        val themeMode = ThemeMode.entries.firstOrNull { it.name == themeName } ?: ThemeMode.SYSTEM
        PrivacyPreferences(
            themeMode = themeMode,
            readReceiptsEnabled = prefs[KEY_READ_RECEIPTS] ?: true,
            showOnlineStatus = prefs[KEY_ONLINE_STATUS] ?: true,
            verifyKeysWarningEnabled = prefs[KEY_KEY_WARNINGS] ?: true,
            disappearingMessagesHours = prefs[KEY_DISAPPEARING_HOURS]?.toIntOrNull() ?: 0
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.aajDataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    suspend fun setReadReceipts(enabled: Boolean) {
        context.aajDataStore.edit { it[KEY_READ_RECEIPTS] = enabled }
    }

    suspend fun setShowOnlineStatus(enabled: Boolean) {
        context.aajDataStore.edit { it[KEY_ONLINE_STATUS] = enabled }
    }

    suspend fun setKeyWarnings(enabled: Boolean) {
        context.aajDataStore.edit { it[KEY_KEY_WARNINGS] = enabled }
    }

    suspend fun setDisappearingHours(hours: Int) {
        context.aajDataStore.edit { it[KEY_DISAPPEARING_HOURS] = hours.toString() }
    }

    companion object {
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_READ_RECEIPTS = booleanPreferencesKey("read_receipts")
        private val KEY_ONLINE_STATUS = booleanPreferencesKey("online_status")
        private val KEY_KEY_WARNINGS = booleanPreferencesKey("key_warnings")
        private val KEY_DISAPPEARING_HOURS = stringPreferencesKey("disappearing_hours")
    }
}
