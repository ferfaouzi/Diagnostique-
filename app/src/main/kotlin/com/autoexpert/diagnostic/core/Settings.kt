package com.autoexpert.diagnostic.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    /** "system", "fr", "en" or "ar". */
    val language: String = "system",
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val activeVehicleId: Long? = null,
    val simulatorEnabled: Boolean = false,
    val wifiHost: String = "192.168.0.10",
    val wifiPort: Int = 35000,
    val systemVoltage: Int = 12,
)

class SettingsStore(private val context: Context) {
    private object K {
        val lang = stringPreferencesKey("lang")
        val theme = stringPreferencesKey("theme")
        val vehicle = longPreferencesKey("vehicle")
        val sim = booleanPreferencesKey("sim")
        val host = stringPreferencesKey("wifi_host")
        val port = intPreferencesKey("wifi_port")
        val volt = intPreferencesKey("volt")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            language = p[K.lang] ?: "system",
            theme = p[K.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            activeVehicleId = p[K.vehicle]?.takeIf { it > 0 },
            simulatorEnabled = p[K.sim] ?: false,
            wifiHost = p[K.host] ?: "192.168.0.10",
            wifiPort = p[K.port] ?: 35000,
            systemVoltage = p[K.volt] ?: 12,
        )
    }

    suspend fun setLanguage(v: String) = context.dataStore.edit { it[K.lang] = v }
    suspend fun setTheme(v: ThemeMode) = context.dataStore.edit { it[K.theme] = v.name }
    suspend fun setActiveVehicle(id: Long?) = context.dataStore.edit { if (id == null) it.remove(K.vehicle) else it[K.vehicle] = id }
    suspend fun setSimulator(v: Boolean) = context.dataStore.edit { it[K.sim] = v }
    suspend fun setWifi(host: String, port: Int) = context.dataStore.edit { it[K.host] = host; it[K.port] = port }
    suspend fun setSystemVoltage(v: Int) = context.dataStore.edit { it[K.volt] = v }
}
