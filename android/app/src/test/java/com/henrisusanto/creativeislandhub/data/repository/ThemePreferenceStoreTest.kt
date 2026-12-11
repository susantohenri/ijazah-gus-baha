package com.henrisusanto.creativeislandhub.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

/** Stored value mapping of the theme preference, without Android dependencies. */
class ThemePreferenceStoreTest {

    @Test
    fun missingValueFallsBackToSystem() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorage(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorage(""))
    }

    @Test
    fun everyModeRoundTripsThroughItsStoredValue() {
        ThemeMode.entries.forEach { mode ->
            assertEquals(mode, ThemeMode.fromStorage(mode.storageValue))
        }
    }

    @Test
    fun unknownValueFallsBackToSystem() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorage("sepia"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorage("LIGHT"))
    }
}
