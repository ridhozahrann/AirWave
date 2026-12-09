package com.airwave.wifianalyzer.data

import android.content.Context
import com.airwave.wifianalyzer.domain.model.ThemeMode

/** Persists app preferences (currently only the theme choice) in SharedPreferences. */
class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadThemeMode(): ThemeMode = when (prefs.getString(KEY_THEME_MODE, null)) {
        ThemeMode.LIGHT.name -> ThemeMode.LIGHT
        ThemeMode.DARK.name -> ThemeMode.DARK
        else -> ThemeMode.SYSTEM
    }

    fun saveThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    /**
     * Auto-refresh scan while the app is visible. Off by default: a periodic
     * scan costs battery and is a deliberate opt-in.
     */
    fun loadAutoRefresh(): Boolean = prefs.getBoolean(KEY_AUTO_REFRESH, false)

    fun saveAutoRefresh(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_REFRESH, enabled).apply()
    }

    private companion object {
        const val PREFS_NAME = "airwave_settings"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_AUTO_REFRESH = "auto_refresh"
    }
}
