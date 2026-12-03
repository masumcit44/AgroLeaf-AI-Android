package org.agroleaf.app.e2e

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.agroleaf.app.MainActivity
import org.agroleaf.app.ui.result.TAG_CALL
import org.agroleaf.app.ui.result.TAG_HOME
import org.agroleaf.app.ui.result.TAG_KIND_PREFIX
import org.agroleaf.app.ui.result.TAG_REPORT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.agroleaf.app.ui.card.TAG_CALL as CARD_TAG_CALL

/**
 * APP-TEST-002 device flow on the real app (bundled model, Room history, DataStore consent).
 * Selectors are test tags only, so the test passes in English and Bangla.
 * Persistent state is normalised inside the test: consent may already be given (onboarding is
 * reopened from Settings) and history is cleared first, so exactly one new scan is expected.
 */
@RunWith(AndroidJUnit4::class)
class ScanFlowE2eTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun consentSampleAnalysisResultFeedbackAndClearHistory() {
        reachHomeThroughConsent()
        clearHistoryFromHome()

        tap("home_pick_gallery")
        waitFor("capture_sample_blast")
        tap("capture_sample_blast")
        waitFor("quality_continue", 30_000)
        tap("quality_continue")

        compose.waitUntil(10_000) { hasTag("screen_analysing") || hasTag("screen_result") }
        // Real model load + inference on a slow phone.
        waitFor("screen_result", 60_000)

        val tiers = listOf("disease", "healthy", "possible", "not_sure", "not_rice")
        assertTrue("a tiered result is displayed", tiers.any { hasTag(TAG_KIND_PREFIX + it) })
        val helplineTag = listOf(TAG_CALL, CARD_TAG_CALL).firstOrNull(::hasTag)
            ?: error("the result has no 16123 call button")
        scrollTo(helplineTag).assertIsDisplayed()

        // Report wrong is shown once the scan is saved (scan id known).
        waitFor(TAG_REPORT)
        tap(TAG_REPORT)
        waitFor("feedback_choice_brown_spot")
        tap("feedback_choice_brown_spot")
        tap("feedback_save")
        waitFor(TAG_HOME)

        // History holds exactly this one scan, with the feedback persisted.
        tap(TAG_HOME)
        waitFor("home_history")
        tap("home_history")
        compose.waitUntil(10_000) { historyRows().isNotEmpty() }
        val rows = historyRows()
        assertEquals("the scan is saved to history once", 1, rows.size)
        compose.onNodeWithTag(rows.single()).performClick()
        waitFor("history_detail_feedback")
        pressBack()
        waitFor("screen_history")
        pressBack()

        // Settings: clear history, then History is empty.
        clearHistoryFromHome()
        tap("home_history")
        waitFor("history_empty")
        compose.onNodeWithTag("history_empty").assertIsDisplayed()
    }

    private fun reachHomeThroughConsent() {
        // The first frame is blank until DataStore is read; wait for either start screen.
        compose.waitUntil(10_000) { hasTag("screen_onboarding") || hasTag("home_settings") }
        if (!hasTag("screen_onboarding")) {
            tap("home_settings")
            waitFor("settings_show_onboarding")
            tap("settings_show_onboarding")
        }
        waitFor("onb_next")
        repeat(2) { tap("onb_next") }
        tap("onb_consent")
        tap("onb_accept")
        waitFor("home_take_photo")
        compose.onNodeWithTag("home_take_photo").assertIsDisplayed()
    }

    /** Home -> Settings -> clear history (confirmed) -> back to Home. */
    private fun clearHistoryFromHome() {
        waitFor("home_settings")
        tap("home_settings")
        waitFor("settings_clear_history")
        tap("settings_clear_history")
        waitFor("settings_clear_confirm")
        compose.onNodeWithTag("settings_clear_confirm").performClick()
        // Deletion runs on Dispatchers.IO, outside Compose idling.
        waitFor("settings_cleared")
        compose.onNodeWithTag("settings_cleared").assertIsDisplayed()
        tap("settings_back")
        waitFor("home_history")
    }

    private fun historyRows(): List<String> =
        compose.onAllNodes(
            SemanticsMatcher("test tag starts with history_row_") {
                it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("history_row_") == true
            },
        ).fetchSemanticsNodes().mapNotNull { it.config.getOrNull(SemanticsProperties.TestTag) }

    private fun pressBack() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun waitFor(tag: String, timeoutMs: Long = 10_000) {
        compose.waitUntil(timeoutMs) { hasTag(tag) }
    }

    /** Scrolls only when the node sits in a scrollable container (performScrollTo throws otherwise). */
    private fun scrollTo(tag: String): SemanticsNodeInteraction {
        val node = compose.onNodeWithTag(tag)
        val scrollable = compose.onAllNodes(hasTestTag(tag) and hasAnyAncestor(hasScrollAction()))
            .fetchSemanticsNodes().isNotEmpty()
        if (scrollable) node.performScrollTo()
        return node
    }

    private fun tap(tag: String) {
        scrollTo(tag).performClick()
    }

    private fun hasTag(tag: String): Boolean =
        compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
}
