package org.agroleaf.app.ui.about

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.agroleaf.app.ui.language.AppLanguage
import org.agroleaf.app.ui.language.LocalizedContent
import org.agroleaf.app.ui.theme.AgroLeafTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** APP-UI-004: About shows version, disclaimer, privacy, credits; buttons call back. */
@RunWith(AndroidJUnit4::class)
class AboutScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aboutShowsAllSectionsAndCallsBack() {
        var model = 0
        var back = 0
        compose.setContent {
            LocalizedContent(AppLanguage.EN) {
                AgroLeafTheme { AboutScreen(versionName = "9.9.9", onAboutModel = { model++ }, onBack = { back++ }) }
            }
        }
        compose.onNodeWithText("Version 9.9.9").assertIsDisplayed()
        listOf("about_disclaimer", "about_privacy", "about_credits").forEach {
            compose.onNodeWithTag(it).performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithTag("about_model_link").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("about_back").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(1, model)
        assertEquals(1, back)
    }

    @Test
    fun versionNameComesFromThePackage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertNotEquals("?", appVersionName(context))
    }
}
