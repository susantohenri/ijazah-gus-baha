package com.henrisusanto.creativeislandhub.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** Real SharedPreferences behaviour of the theme preference. */
class SharedPreferencesThemePreferenceStoreTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun clearPreferences() {
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun defaultModeIsSystem() {
        val store = SharedPreferencesThemePreferenceStore(context)

        assertEquals(ThemeMode.SYSTEM, store.themeMode.value)
    }

    @Test
    fun selectedModeIsStoredAndReactive() {
        val store = SharedPreferencesThemePreferenceStore(context)

        store.setThemeMode(ThemeMode.DARK)

        assertEquals(ThemeMode.DARK, store.themeMode.value)
    }

    @Test
    fun storedModeSurvivesANewStoreInstance() {
        SharedPreferencesThemePreferenceStore(context).setThemeMode(ThemeMode.LIGHT)

        val reopened = SharedPreferencesThemePreferenceStore(context)

        assertEquals(ThemeMode.LIGHT, reopened.themeMode.value)
    }

    @Test
    fun unknownStoredValueFallsBackToSystem() {
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("theme_mode", "sepia")
            .commit()

        val store = SharedPreferencesThemePreferenceStore(context)

        assertEquals(ThemeMode.SYSTEM, store.themeMode.value)
    }

    @Test
    fun brokenStoredTypeFallsBackToSystem() {
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt("theme_mode", 42)
            .commit()

        val store = SharedPreferencesThemePreferenceStore(context)

        assertEquals(ThemeMode.SYSTEM, store.themeMode.value)
    }

    private companion object {
        const val PREFERENCES_NAME = "theme_preferences"
    }
}
