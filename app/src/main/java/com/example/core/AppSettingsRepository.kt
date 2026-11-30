package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "arun_obd_pro_prefs")

enum class AppLanguage(val code: String, val displayName: String) {
    ENGLISH("en", "English"),
    MALAYALAM("ml", "മലയാളം (Malayalam)")
}

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val liveDataRefreshHz: Int = 4,
    val wifiHost: String = "192.168.0.10",
    val wifiPort: Int = 35000,
    val preferredProtocolCode: String = "0" // 0 = Auto (ATSP0)
)

class AppSettingsRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("app_language")
        val REFRESH_HZ = intPreferencesKey("live_data_refresh_hz")
        val WIFI_HOST = stringPreferencesKey("wifi_host")
        val WIFI_PORT = intPreferencesKey("wifi_port")
        val PROTOCOL_CODE = stringPreferencesKey("preferred_protocol_code")
    }

    val preferences: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        AppPreferences(
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name)
            }.getOrDefault(ThemeMode.DARK),
            language = AppLanguage.entries.firstOrNull {
                it.code == (prefs[Keys.LANGUAGE] ?: AppLanguage.ENGLISH.code)
            } ?: AppLanguage.ENGLISH,
            liveDataRefreshHz = (prefs[Keys.REFRESH_HZ] ?: 4).coerceIn(1, 10),
            wifiHost = prefs[Keys.WIFI_HOST] ?: "192.168.0.10",
            wifiPort = prefs[Keys.WIFI_PORT] ?: 35000,
            preferredProtocolCode = prefs[Keys.PROTOCOL_CODE] ?: "0"
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setLiveDataRefreshHz(hz: Int) {
        context.dataStore.edit { it[Keys.REFRESH_HZ] = hz.coerceIn(1, 10) }
    }

    suspend fun setWifiEndpoint(host: String, port: Int) {
        context.dataStore.edit {
            it[Keys.WIFI_HOST] = host.trim()
            it[Keys.WIFI_PORT] = port.coerceIn(1, 65535)
        }
    }

    suspend fun setPreferredProtocol(code: String) {
        context.dataStore.edit { it[Keys.PROTOCOL_CODE] = code }
    }
}
