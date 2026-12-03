package org.agroleaf.app.ui.result

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.agroleaf.app.core.contracts.AbstainReason
import org.agroleaf.app.core.contracts.ClassScore
import org.agroleaf.app.core.contracts.DiseaseCard
import org.agroleaf.app.core.contracts.Prediction
import org.agroleaf.app.core.contracts.Tier
import org.agroleaf.app.ui.language.AppLanguage
import org.agroleaf.app.ui.language.LocalizedContent
import org.agroleaf.app.ui.theme.AgroLeafTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** APP-UI-002: each tier renders its layout, the disclaimer and the actions. */
@RunWith(AndroidJUnit4::class)
class ResultScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val card = DiseaseCard(
        id = "blast", name = "Rice Blast", summary = "Spots on leaves.", symptoms = listOf("Spots"),
        causes = listOf("Fungus"), prevention = listOf("Balanced fertilizer"),
        whenToCallExpert = "Call 16123.", severity = "act", sources = emptyList(),
    )

    private fun show(tier: Tier, top1: String = "blast", reason: AbstainReason = AbstainReason.NONE, onReport: () -> Unit = {}, onRetake: () -> Unit = {}) {
        val prediction = Prediction(
            tier, ClassScore(top1, 0.9f), ClassScore("brown_spot", 0.05f), emptyMap(), reason, null, 1L,
        )
        rule.setContent {
            LocalizedContent(AppLanguage.EN) {
                AgroLeafTheme {
                    ResultScreen(
                        state = ResultUiState.from(prediction),
                        cards = mapOf("blast" to card),
                        language = "en",
                        photo = null,
                        heatmap = null,
                        onPlayAudio = { false },
                        onCallHelpline = { true },
                        onRetake = onRetake,
                        onHome = {},
                        onReportWrong = onReport,
                    )
                }
            }
        }
    }

    @Test
    fun highShowsDiseaseLayoutAndReportsWithId() {
        var reports = 0
        show(Tier.HIGH, onReport = { reports++ })
        rule.onNodeWithTag(TAG_KIND_PREFIX + "disease").assertIsDisplayed()
        rule.onNodeWithTag(TAG_DISCLAIMER).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag(TAG_REPORT).performScrollTo().performClick()
        assertEquals(1, reports)
    }

    @Test
    fun healthyHighShowsHealthyLayout() {
        show(Tier.HIGH, top1 = "healthy")
        rule.onNodeWithTag(TAG_KIND_PREFIX + "healthy").assertIsDisplayed()
    }

    @Test
    fun mediumOffersClearerPhoto() {
        var retakes = 0
        show(Tier.MEDIUM, onRetake = { retakes++ })
        rule.onNodeWithTag(TAG_KIND_PREFIX + "possible").assertIsDisplayed()
        rule.onNodeWithTag(TAG_CLEARER).performScrollTo().performClick()
        assertEquals(1, retakes)
    }

    @Test
    fun lowSaysNotSureWithHelpline() {
        show(Tier.LOW)
        rule.onNodeWithTag(TAG_KIND_PREFIX + "not_sure").assertIsDisplayed()
        rule.onNodeWithTag(TAG_CALL).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag(TAG_DISCLAIMER).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun notRiceOffersRetake() {
        show(Tier.NOT_RICE, reason = AbstainReason.NOT_RICE)
        rule.onNodeWithTag(TAG_KIND_PREFIX + "not_rice").assertIsDisplayed()
        rule.onNodeWithTag(TAG_CLEARER).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag(TAG_CALL).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag(TAG_DISCLAIMER).performScrollTo().assertIsDisplayed()
    }
}
