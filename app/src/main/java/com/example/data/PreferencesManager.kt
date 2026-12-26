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
    val disappearingMessagesHours: Int = 0, // 0 = off, 24 = 24h, 168 = 7d
    val notifyVideoCalls: Boolean = true,
    val notifyVoiceMessages: Boolean = true,
    val notifyTextMessages: Boolean = true,
    val guestModeEnabled: Boolean = false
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
            disappearingMessagesHours = prefs[KEY_DISAPPEARING_HOURS]?.toIntOrNull() ?: 0,
            notifyVideoCalls = prefs[KEY_NOTIFY_VIDEO_CALLS] ?: true,
            notifyVoiceMessages = prefs[KEY_NOTIFY_VOICE_MESSAGES] ?: true,
            notifyTextMessages = prefs[KEY_NOTIFY_TEXT_MESSAGES] ?: true,
            guestModeEnabled = prefs[KEY_GUEST_MODE] ?: false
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

    suspend fun setNotifyVideoCalls(enabled: Boolean) {
        context.aajDataStore.edit { it[KEY_NOTIFY_VIDEO_CALLS] = enabled }
    }

    suspend fun setNotifyVoiceMessages(enabled: Boolean) {
        context.aajDataStore.edit { it[KEY_NOTIFY_VOICE_MESSAGES] = enabled }
    }

    suspend fun setNotifyTextMessages(enabled: Boolean) {
        context.aajDataStore.edit { it[KEY_NOTIFY_TEXT_MESSAGES] = enabled }
    }

    suspend fun setGuestModeEnabled(enabled: Boolean) {
        context.aajDataStore.edit { it[KEY_GUEST_MODE] = enabled }
    }

    companion object {
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_READ_RECEIPTS = booleanPreferencesKey("read_receipts")
        private val KEY_ONLINE_STATUS = booleanPreferencesKey("online_status")
        private val KEY_KEY_WARNINGS = booleanPreferencesKey("key_warnings")
        private val KEY_DISAPPEARING_HOURS = stringPreferencesKey("disappearing_hours")
        private val KEY_NOTIFY_VIDEO_CALLS = booleanPreferencesKey("notify_video_calls")
        private val KEY_NOTIFY_VOICE_MESSAGES = booleanPreferencesKey("notify_voice_messages")
        private val KEY_NOTIFY_TEXT_MESSAGES = booleanPreferencesKey("notify_text_messages")
        private val KEY_GUEST_MODE = booleanPreferencesKey("guest_mode_enabled")
    }
}
