package org.agroleaf.app.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.agroleaf.app.ui.language.AppLanguage
import org.agroleaf.app.ui.theme.AgroLeafTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** APP-UI-004: language choice, clear history only after confirm, re-show onboarding. */
@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun clearHistoryNeedsConfirmation() {
        var clears = 0
        var welcome = 0
        compose.setContent {
            var lang by remember { mutableStateOf(AppLanguage.BN) }
            AgroLeafTheme {
                SettingsScreen(lang, { lang = it }, { clears++ }, { welcome++ }, {})
            }
        }
        compose.onNodeWithTag("settings_lang_en").assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("settings_lang_en").assertIsSelected()

        compose.onNodeWithTag("settings_clear_history").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("settings_clear_cancel").performClick()
        compose.waitForIdle()
        assertEquals(0, clears)

        compose.onNodeWithTag("settings_clear_history").performScrollTo().performClick()
        compose.onNodeWithTag("settings_clear_confirm").performClick()
        compose.waitForIdle()
        assertEquals(1, clears)
        compose.onNodeWithTag("settings_cleared").performScrollTo().assertIsDisplayed()

        compose.onNodeWithTag("settings_show_onboarding").performScrollTo().performClick()
        assertEquals(1, welcome)
    }
}
