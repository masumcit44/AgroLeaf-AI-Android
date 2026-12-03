package org.agroleaf.app.e2e

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.agroleaf.app.MainActivity
import org.agroleaf.app.ui.result.TAG_CALL
import org.agroleaf.app.ui.result.TAG_KIND_PREFIX
import org.agroleaf.app.ui.result.TAG_REPORT
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScanFlowE2eTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun consentSampleAnalysisResultFeedbackAndClearHistory() {
        reachHomeThroughConsent()
        compose.onNodeWithTag("home_pick_gallery").performScrollTo().performClick()

        compose.onNodeWithTag("capture_sample_blast").performScrollTo().performClick()
        compose.waitUntil(30_000) { hasTag("quality_continue") }
        compose.onNodeWithTag("quality_continue").performScrollTo().performClick()

        val analysing = "screen_analysing"
        val result = "screen_result"
        compose.waitUntil(10_000) { hasTag(analysing) || hasTag(result) }
        compose.waitUntil(60_000) { hasTag(result) }

        val tiers = listOf("disease", "healthy", "possible", "not_sure", "not_rice")
        assertTrue("a tiered result is displayed", tiers.any { hasTag(TAG_KIND_PREFIX + it) })
        val helplineTag = listOf(TAG_CALL, "card_call_16123").firstOrNull(::hasTag)
            ?: error("the result has no 16123 call button")
        compose.onNodeWithTag(helplineTag).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(TAG_REPORT).performScrollTo().performClick()

        compose.waitUntil(10_000) { hasTag("feedback_save") }
        compose.onNodeWithTag("feedback_choice_brown_spot").performScrollTo().performClick()
        compose.onNodeWithTag("feedback_save").performScrollTo().performClick()
        compose.waitUntil(10_000) { hasTag(result) }

        compose.onNodeWithTag("result_home").performScrollTo().performClick()
        compose.waitUntil(10_000) { hasTag("home_settings") }
        compose.onNodeWithTag("home_settings").performScrollTo().performClick()
        compose.onNodeWithTag("settings_clear_history").performScrollTo().performClick()
        compose.onNodeWithTag("settings_clear_confirm").performClick()
        compose.onNodeWithTag("settings_cleared").assertIsDisplayed()
        compose.onNodeWithTag("settings_back").performScrollTo().performClick()
        compose.onNodeWithTag("home_history").performScrollTo().performClick()
        compose.onNodeWithTag("history_empty").assertIsDisplayed()
    }

    private fun reachHomeThroughConsent() {
        if (!hasTag("screen_onboarding")) {
            compose.waitUntil(10_000) { hasTag("home_settings") }
            compose.onNodeWithTag("home_settings").performScrollTo().performClick()
            compose.onNodeWithTag("settings_show_onboarding").performScrollTo().performClick()
        }
        compose.waitUntil(10_000) { hasTag("onb_next") }
        repeat(2) {
            compose.onNodeWithTag("onb_next").performScrollTo().performClick()
        }
        compose.onNodeWithTag("onb_consent").performScrollTo().performClick()
        compose.onNodeWithTag("onb_accept").performScrollTo().performClick()
        compose.waitUntil(10_000) { hasTag("home_take_photo") }
        compose.onNodeWithTag("home_take_photo").assertIsDisplayed()
    }

    private fun hasTag(tag: String): Boolean =
        compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
}
