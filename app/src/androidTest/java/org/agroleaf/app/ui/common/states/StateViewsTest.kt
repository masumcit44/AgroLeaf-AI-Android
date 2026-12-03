package org.agroleaf.app.ui.common.states

import android.content.res.Configuration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.agroleaf.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/**
 * APP-UI-003 Compose UI test: verifies LoadingView Bangla loading text and ErrorView
 * rendering + Retry / Choose Another Photo callbacks for all five AppError types.
 */
@RunWith(AndroidJUnit4::class)
class StateViewsTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun loadingViewDisplaysBanglaLoadingMessage() {
        val baseContext = InstrumentationRegistry.getInstrumentation().targetContext
        val bnConfig = Configuration(baseContext.resources.configuration).apply {
            setLocale(Locale.forLanguageTag("bn"))
        }
        val bnContext = baseContext.createConfigurationContext(bnConfig)
        val expectedTitle = bnContext.getString(R.string.states_loading_title)

        assertTrue(expectedTitle.any { it in '\u0980'..'\u09FF' })

        compose.setContent {
            CompositionLocalProvider(
                LocalContext provides bnContext,
                LocalConfiguration provides bnConfig,
            ) {
                LoadingView()
            }
        }

        compose.onNodeWithTag("states_loading_view").assertIsDisplayed()
        compose.onNodeWithTag("states_loading_text").assertIsDisplayed().assertTextEquals(expectedTitle)
    }

    @Test
    fun offlineViewShowsMessageHelpHintAndContinues() {
        var continued = 0
        compose.setContent { OfflineView(onContinue = { continued++ }) }
        compose.onNodeWithTag("states_offline_title").assertIsDisplayed()
        compose.onNodeWithTag("states_offline_message").assertIsDisplayed()
        compose.onNodeWithTag("states_help_hint").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("states_offline_continue").performScrollTo().performClick()
        assertEquals(1, continued)
    }

    @Test
    fun errorView_modelLoadFailed_rendersAndInvokesCallbacks() =
        assertErrorViewRendersAndInvokesActions(AppError.MODEL_LOAD_FAILED)

    @Test
    fun errorView_imageUnreadable_rendersAndInvokesCallbacks() =
        assertErrorViewRendersAndInvokesActions(AppError.IMAGE_UNREADABLE)

    @Test
    fun errorView_permissionDenied_rendersAndInvokesCallbacks() =
        assertErrorViewRendersAndInvokesActions(AppError.PERMISSION_DENIED)

    @Test
    fun errorView_outOfMemory_rendersAndInvokesCallbacks() =
        assertErrorViewRendersAndInvokesActions(AppError.OUT_OF_MEMORY)

    @Test
    fun errorView_storageFull_rendersAndInvokesCallbacks() =
        assertErrorViewRendersAndInvokesActions(AppError.STORAGE_FULL)

    private fun assertErrorViewRendersAndInvokesActions(error: AppError) {
        val baseContext = InstrumentationRegistry.getInstrumentation().targetContext
        val bnConfig = Configuration(baseContext.resources.configuration).apply {
            setLocale(Locale.forLanguageTag("bn"))
        }
        val bnContext = baseContext.createConfigurationContext(bnConfig)
        val expectedTitle = bnContext.getString(error.titleRes)
        val expectedMessage = bnContext.getString(error.messageRes)

        assertTrue(expectedTitle.any { it in '\u0980'..'\u09FF' })
        assertTrue(expectedMessage.any { it in '\u0980'..'\u09FF' })

        var retryCount = 0
        var choosePhotoCount = 0

        compose.setContent {
            CompositionLocalProvider(
                LocalContext provides bnContext,
                LocalConfiguration provides bnConfig,
            ) {
                ErrorView(
                    error = error,
                    onRetry = { retryCount++ },
                    onChooseAnotherPhoto = { choosePhotoCount++ },
                )
            }
        }

        compose.onNodeWithTag("states_error_view").assertIsDisplayed()
        compose.onNodeWithTag("states_error_title").assertIsDisplayed().assertTextEquals(expectedTitle)
        compose.onNodeWithTag("states_error_message").assertIsDisplayed().assertTextEquals(expectedMessage)
        compose.onNodeWithTag("states_error_retry").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("states_error_choose_photo").performScrollTo().assertIsDisplayed().performClick()

        assertEquals("Retry callback failed for $error", 1, retryCount)
        assertEquals("Choose Another Photo callback failed for $error", 1, choosePhotoCount)
    }
}
