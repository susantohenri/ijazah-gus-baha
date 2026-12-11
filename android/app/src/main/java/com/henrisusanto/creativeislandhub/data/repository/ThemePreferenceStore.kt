package com.henrisusanto.creativeislandhub.data.repository

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * App theme choice.
 *
 * [SYSTEM] follows the device light/dark mode. [LIGHT] and [DARK] force the app
 * color scheme regardless of the device setting.
 */
enum class ThemeMode(val storageValue: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark"),
    ;

    companion object {
        /** Maps a stored value to a mode; missing or unknown values become [SYSTEM]. */
        fun fromStorage(value: String?): ThemeMode =
            entries.firstOrNull { it.storageValue == value } ?: SYSTEM
    }
}

/** Reactive app theme preference. */
interface ThemePreferenceStore {
    val themeMode: StateFlow<ThemeMode>

    fun setThemeMode(mode: ThemeMode)
}

/**
 * Stores the theme choice in app-private [android.content.SharedPreferences].
 *
 * Reads and writes are best-effort: a broken preference must never crash the app.
 */
class SharedPreferencesThemePreferenceStore(context: Context) : ThemePreferenceStore {

    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )

    private val _themeMode = MutableStateFlow(readStoredMode())
    override val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    override fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        runCatching {
            preferences.edit()
                .putString(KEY_THEME_MODE, mode.storageValue)
                .apply()
        }
    }

    private fun readStoredMode(): ThemeMode = ThemeMode.fromStorage(
        runCatching { preferences.getString(KEY_THEME_MODE, null) }.getOrNull(),
    )

    private companion object {
        const val PREFERENCES_NAME = "theme_preferences"
        const val KEY_THEME_MODE = "theme_mode"
    }
}
