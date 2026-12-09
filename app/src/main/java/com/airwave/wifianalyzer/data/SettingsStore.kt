package com.airwave.wifianalyzer.data

import android.content.Context
import androidx.core.content.edit
import com.airwave.wifianalyzer.domain.model.AppSettings
import com.airwave.wifianalyzer.domain.model.OptimizationSnapshot
import com.airwave.wifianalyzer.domain.model.ThemePreference
import com.airwave.wifianalyzer.domain.model.WifiBand
import org.json.JSONObject

class SettingsStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("airwave_settings", Context.MODE_PRIVATE)

    fun loadSettings(): AppSettings {
        val themeName = prefs.getString(KEY_THEME, ThemePreference.SYSTEM.name)
            ?: ThemePreference.SYSTEM.name
        val theme = runCatching { ThemePreference.valueOf(themeName) }
            .getOrDefault(ThemePreference.SYSTEM)
        val customPingHost = prefs.getString(KEY_CUSTOM_PING_HOST, "") ?: ""
        val hideUnsupported6Ghz = prefs.getBoolean(KEY_HIDE_UNSUPPORTED_6GHZ, true)
        val autoRefreshEnabled = prefs.getBoolean(KEY_AUTO_REFRESH, false)
        return AppSettings(
            theme = theme,
            customPingHost = customPingHost,
            hideUnsupported6Ghz = hideUnsupported6Ghz,
            autoRefreshEnabled = autoRefreshEnabled
        )
    }

    fun saveSettings(settings: AppSettings) {
        prefs.edit {
            putString(KEY_THEME, settings.theme.name)
            putString(KEY_CUSTOM_PING_HOST, settings.customPingHost)
            putBoolean(KEY_HIDE_UNSUPPORTED_6GHZ, settings.hideUnsupported6Ghz)
            putBoolean(KEY_AUTO_REFRESH, settings.autoRefreshEnabled)
        }
    }

    fun loadBeforeSnapshot(): OptimizationSnapshot? {
        val raw = prefs.getString(KEY_BEFORE_SNAPSHOT, null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            OptimizationSnapshot(
                label = obj.optString("label", "Sebelum Optimasi"),
                ssid = obj.optString("ssid"),
                rssiDbm = obj.optInt("rssiDbm"),
                band = runCatching {
                    WifiBand.valueOf(obj.optString("band"))
                }.getOrDefault(WifiBand.UNKNOWN),
                channel = obj.optInt("channel"),
                congestionScore = obj.optInt("congestionScore").takeIf { obj.has("congestionScore") },
                gatewayPingMs = obj.optDouble("gatewayPingMs")
                    .takeIf { obj.has("gatewayPingMs") && !it.isNaN() },
                internetPingMs = obj.optDouble("internetPingMs")
                    .takeIf { obj.has("internetPingMs") && !it.isNaN() },
                internetJitterMs = obj.optDouble("internetJitterMs")
                    .takeIf { obj.has("internetJitterMs") && !it.isNaN() },
                timestampMillis = obj.optLong("timestampMillis")
            )
        }.getOrNull()
    }

    fun saveBeforeSnapshot(snapshot: OptimizationSnapshot?) {
        if (snapshot == null) {
            prefs.edit { remove(KEY_BEFORE_SNAPSHOT) }
            return
        }
        val obj = JSONObject().apply {
            put("label", snapshot.label)
            put("ssid", snapshot.ssid)
            put("rssiDbm", snapshot.rssiDbm)
            put("band", snapshot.band.name)
            put("channel", snapshot.channel)
            snapshot.congestionScore?.let { put("congestionScore", it) }
            snapshot.gatewayPingMs?.let { put("gatewayPingMs", it) }
            snapshot.internetPingMs?.let { put("internetPingMs", it) }
            snapshot.internetJitterMs?.let { put("internetJitterMs", it) }
            put("timestampMillis", snapshot.timestampMillis)
        }
        prefs.edit { putString(KEY_BEFORE_SNAPSHOT, obj.toString()) }
    }

    companion object {
        private const val KEY_THEME = "theme_preference"
        private const val KEY_CUSTOM_PING_HOST = "custom_ping_host"
        private const val KEY_HIDE_UNSUPPORTED_6GHZ = "hide_unsupported_6ghz"
        private const val KEY_BEFORE_SNAPSHOT = "before_snapshot"
        private const val KEY_AUTO_REFRESH = "auto_refresh"
    }
}
