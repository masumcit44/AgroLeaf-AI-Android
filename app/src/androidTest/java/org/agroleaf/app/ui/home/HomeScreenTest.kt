package org.agroleaf.app.ui.home

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.agroleaf.app.ui.language.InMemoryLanguageStore
import org.agroleaf.app.core.fakes.FakeImageSource
import org.agroleaf.app.ui.navigation.AgroLeafRoot
import org.agroleaf.app.ui.navigation.CaptureSource
import org.agroleaf.app.ui.navigation.Routes
import org.agroleaf.app.ui.theme.AgroLeafTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** APP-UI-001: Home buttons call back, are >= 48 dp, and Home -> Capture navigates. */
@RunWith(AndroidJUnit4::class)
class HomeScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun homeButtonsAreLargeAndCallBack() {
        var take = 0
        var gallery = 0
        var toggle = 0
        compose.setContent {
            AgroLeafTheme {
                HomeScreen(
                    onTakePhoto = { take++ },
                    onPickGallery = { gallery++ },
                    onHistory = {},
                    onAbout = {},
                    onSettings = {},
                    onToggleLanguage = { toggle++ },
                )
            }
        }
        compose.onNodeWithTag("home_take_photo").assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("home_pick_gallery").assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("home_lang_toggle").assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("home_safety").performScrollTo().assertIsDisplayed()
        assertEquals(1, take)
        assertEquals(1, gallery)
        assertEquals(1, toggle)
    }

    @Test
    fun homeToCaptureRoute() {
        compose.setContent { AgroLeafRoot(languageStore = InMemoryLanguageStore(), imageSource = FakeImageSource()) }
        compose.onNodeWithTag("home_take_photo").performClick()
        compose.onNodeWithTag("screen_${Routes.capture(CaptureSource.CAMERA)}").assertIsDisplayed()
    }
}
