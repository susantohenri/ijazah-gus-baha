package com.henrisusanto.creativeislandhub.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.henrisusanto.creativeislandhub.data.repository.ThemeMode
import com.henrisusanto.creativeislandhub.ui.theme.IjazahGusBahaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Theme picker rendering and selection callback. */
class SettingsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun setSettings(
        initial: ThemeMode = ThemeMode.SYSTEM,
        onChange: (ThemeMode) -> Unit = {},
    ) {
        composeRule.setContent {
            var mode by remember { mutableStateOf(initial) }
            IjazahGusBahaTheme(themeMode = mode) {
                SettingsScreen(
                    themeMode = mode,
                    onThemeModeChange = { picked ->
                        mode = picked
                        onChange(picked)
                    },
                    onBack = {},
                )
            }
        }
    }

    @Test
    fun allThreeOptionsAreShown() {
        setSettings()

        composeRule.onNodeWithText("Pengaturan").assertIsDisplayed()
        composeRule.onNodeWithText("Auto").assertIsDisplayed()
        composeRule.onNodeWithText("Terang").assertIsDisplayed()
        composeRule.onNodeWithText("Gelap").assertIsDisplayed()
    }

    @Test
    fun currentModeIsMarkedAsSelected() {
        setSettings(initial = ThemeMode.LIGHT)

        composeRule.onNodeWithTag("theme_option_light").assertIsSelected()
        composeRule.onNodeWithTag("theme_option_system").assertIsNotSelected()
        composeRule.onNodeWithTag("theme_option_dark").assertIsNotSelected()
    }

    @Test
    fun pickingAModeReportsItAndMovesTheSelection() {
        var picked: ThemeMode? = null
        setSettings(onChange = { picked = it })

        composeRule.onNodeWithTag("theme_option_dark").performClick()

        assertEquals(ThemeMode.DARK, picked)
        composeRule.onNodeWithTag("theme_option_dark").assertIsSelected()

        composeRule.onNodeWithTag("theme_option_system").performClick()

        assertEquals(ThemeMode.SYSTEM, picked)
        composeRule.onNodeWithTag("theme_option_system").assertIsSelected()
    }
}
