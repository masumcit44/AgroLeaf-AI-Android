package org.agroleaf.app.ui.onboarding

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.agroleaf.app.core.fakes.FakeImageSource
import org.agroleaf.app.ui.language.InMemoryLanguageStore
import org.agroleaf.app.ui.navigation.AgroLeafRoot
import org.agroleaf.app.ui.navigation.Routes
import org.agroleaf.app.ui.theme.AgroLeafTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** APP-UI-004: 3 pages, accept needs the checkbox, no consent -> onboarding, accept -> Home. */
@RunWith(AndroidJUnit4::class)
class OnboardingTest {

    @get:Rule
    val compose = createComposeRule()

    private fun goToLastPage() {
        repeat(OnboardingPages.size - 1) {
            compose.onNodeWithTag("onb_next").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        }
    }

    @Test
    fun acceptIsDisabledUntilTheConsentBoxIsTicked() {
        var accepted = 0
        compose.setContent { AgroLeafTheme { OnboardingScreen(onAccept = { accepted++ }) } }
        compose.onNodeWithTag("onb_title_0").assertIsDisplayed()
        goToLastPage()
        compose.onNodeWithTag("onb_title_2").assertIsDisplayed()
        compose.onNodeWithTag("onb_accept").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("onb_consent").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("onb_accept").assertIsEnabled().assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(1, accepted)
    }

    @Test
    fun withoutConsentTheAppStartsOnOnboardingAndAcceptLeadsHome() {
        val consent = InMemoryConsentStore(accepted = false)
        compose.setContent {
            AgroLeafRoot(languageStore = InMemoryLanguageStore(), imageSource = FakeImageSource(), consentStore = consent)
        }
        compose.onNodeWithTag("screen_${Routes.ONBOARDING}").assertIsDisplayed()
        compose.onNodeWithTag("home_take_photo").assertDoesNotExist()
        goToLastPage()
        compose.onNodeWithTag("onb_consent").performScrollTo().performClick()
        compose.onNodeWithTag("onb_accept").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("home_take_photo").assertIsDisplayed()
        assertTrue(runBlocking { consent.accepted.first() })
    }

    @Test
    fun withConsentTheAppStartsOnHome() {
        compose.setContent {
            AgroLeafRoot(
                languageStore = InMemoryLanguageStore(),
                imageSource = FakeImageSource(),
                consentStore = InMemoryConsentStore(accepted = true),
            )
        }
        compose.onNodeWithTag("home_take_photo").assertIsDisplayed()
        compose.onNodeWithTag("screen_${Routes.ONBOARDING}").assertDoesNotExist()
    }
}
