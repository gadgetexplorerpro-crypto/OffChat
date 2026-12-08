package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.offChatDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "offchat_user_preferences"
)

data class AppSettings(
    val onboardingComplete: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val languageCode: String = "en",
    val relayForwardingEnabled: Boolean = true,
    val relayMaxStorageMb: Int = 64,
    val relayMaxHops: Int = 5,
    val relayTtlHours: Int = 72,
    val readReceiptsEnabled: Boolean = true,
    val onlinePresenceEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val enterToSend: Boolean = false,
    val autoDownloadWifiDirectMedia: Boolean = true,
    val compactMessageDensity: Boolean = false,
    val batterySaverScanning: Boolean = true,
    val githubPagesBaseUrl: String = ""
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETE = booleanPreferencesKey("onboarding_complete")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val RELAY_FORWARDING = booleanPreferencesKey("relay_forwarding_enabled")
        val RELAY_MAX_STORAGE_MB = intPreferencesKey("relay_max_storage_mb")
        val RELAY_MAX_HOPS = intPreferencesKey("relay_max_hops")
        val RELAY_TTL_HOURS = intPreferencesKey("relay_ttl_hours")
        val READ_RECEIPTS = booleanPreferencesKey("read_receipts_enabled")
        val ONLINE_PRESENCE = booleanPreferencesKey("online_presence_enabled")
        val NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        val ENTER_TO_SEND = booleanPreferencesKey("enter_to_send")
        val AUTO_DOWNLOAD_WIFI_DIRECT = booleanPreferencesKey("auto_download_wifi_direct")
        val COMPACT_DENSITY = booleanPreferencesKey("compact_density")
        val BATTERY_SAVER_SCAN = booleanPreferencesKey("battery_saver_scan")
        val GITHUB_PAGES_BASE_URL = stringPreferencesKey("github_pages_base_url")
    }

    val settingsFlow: Flow<AppSettings> = context.offChatDataStore.data.map { prefs ->
        AppSettings(
            onboardingComplete = prefs[Keys.ONBOARDING_COMPLETE] ?: false,
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM),
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "en",
            relayForwardingEnabled = prefs[Keys.RELAY_FORWARDING] ?: true,
            relayMaxStorageMb = prefs[Keys.RELAY_MAX_STORAGE_MB] ?: 64,
            relayMaxHops = prefs[Keys.RELAY_MAX_HOPS] ?: 5,
            relayTtlHours = prefs[Keys.RELAY_TTL_HOURS] ?: 72,
            readReceiptsEnabled = prefs[Keys.READ_RECEIPTS] ?: true,
            onlinePresenceEnabled = prefs[Keys.ONLINE_PRESENCE] ?: true,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS] ?: true,
            enterToSend = prefs[Keys.ENTER_TO_SEND] ?: false,
            autoDownloadWifiDirectMedia = prefs[Keys.AUTO_DOWNLOAD_WIFI_DIRECT] ?: true,
            compactMessageDensity = prefs[Keys.COMPACT_DENSITY] ?: false,
            batterySaverScanning = prefs[Keys.BATTERY_SAVER_SCAN] ?: true,
            githubPagesBaseUrl = prefs[Keys.GITHUB_PAGES_BASE_URL] ?: ""
        )
    }

    suspend fun setOnboardingComplete(complete: Boolean) {
        context.offChatDataStore.edit { it[Keys.ONBOARDING_COMPLETE] = complete }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.offChatDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguageCode(code: String) {
        context.offChatDataStore.edit { it[Keys.LANGUAGE_CODE] = code }
    }

    suspend fun setRelayForwardingEnabled(enabled: Boolean) {
        context.offChatDataStore.edit { it[Keys.RELAY_FORWARDING] = enabled }
    }

    suspend fun setRelayMaxStorageMb(mb: Int) {
        context.offChatDataStore.edit { it[Keys.RELAY_MAX_STORAGE_MB] = mb.coerceIn(16, 512) }
    }

    suspend fun setRelayMaxHops(hops: Int) {
        context.offChatDataStore.edit { it[Keys.RELAY_MAX_HOPS] = hops.coerceIn(1, 10) }
    }

    suspend fun setRelayTtlHours(hours: Int) {
        context.offChatDataStore.edit { it[Keys.RELAY_TTL_HOURS] = hours.coerceIn(6, 168) }
    }

    suspend fun setReadReceiptsEnabled(enabled: Boolean) {
        context.offChatDataStore.edit { it[Keys.READ_RECEIPTS] = enabled }
    }

    suspend fun setOnlinePresenceEnabled(enabled: Boolean) {
        context.offChatDataStore.edit { it[Keys.ONLINE_PRESENCE] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.offChatDataStore.edit { it[Keys.NOTIFICATIONS] = enabled }
    }

    suspend fun setEnterToSend(enabled: Boolean) {
        context.offChatDataStore.edit { it[Keys.ENTER_TO_SEND] = enabled }
    }

    suspend fun setAutoDownloadWifiDirect(enabled: Boolean) {
        context.offChatDataStore.edit { it[Keys.AUTO_DOWNLOAD_WIFI_DIRECT] = enabled }
    }

    suspend fun setCompactDensity(enabled: Boolean) {
        context.offChatDataStore.edit { it[Keys.COMPACT_DENSITY] = enabled }
    }

    suspend fun setBatterySaverScanning(enabled: Boolean) {
        context.offChatDataStore.edit { it[Keys.BATTERY_SAVER_SCAN] = enabled }
    }

    suspend fun setGithubPagesBaseUrl(url: String) {
        val clean = url.trim().trimEnd('/')
        context.offChatDataStore.edit { it[Keys.GITHUB_PAGES_BASE_URL] = clean }
    }

    suspend fun resetAllPreferences() {
        context.offChatDataStore.edit { it.clear() }
    }
}
