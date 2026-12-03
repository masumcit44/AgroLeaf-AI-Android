package org.agroleaf.app.ui.card

import android.content.Intent
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.agroleaf.app.content.AssetContentRepository
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** APP-DATA-004 Compose UI test for DiseaseCardView with the bundled content. */
@RunWith(AndroidJUnit4::class)
class DiseaseCardViewTest {

    @get:Rule
    val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val repository = AssetContentRepository(context)

    private fun show(lang: String, onPlay: () -> Boolean = { true }, onCall: () -> Boolean = { true }) {
        val card = repository.card("blast", lang)!!
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    DiseaseCardView(card, lang, onPlayAudio = onPlay, onCallHelpline = onCall)
                }
            }
        }
    }

    @Test
    fun showsNameSectionsAndBanglaCallButton() {
        show("bn")
        compose.onNodeWithTag(TAG_NAME).assertTextEquals(repository.card("blast", "bn")!!.name)
        compose.onNodeWithTag(sectionTag(CardSectionType.SYMPTOMS)).assertIsDisplayed()
        compose.onNodeWithTag(sectionTag(CardSectionType.PREVENTION)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("কল করুন (১৬১২৩)").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun callButtonInvokesHelpline() {
        var calls = 0
        show("en", onCall = { calls++; true })
        compose.onNodeWithTag(TAG_CALL).performScrollTo().performClick()
        assertEquals(1, calls)
    }

    @Test
    fun audioButtonTogglesPlayingAndStopped() {
        var plays = 0
        show("en", onPlay = { plays++; true })
        compose.onNodeWithText("Listen in Bangla").performClick()
        compose.onNodeWithText("Stop audio").assertIsDisplayed().performClick()
        compose.onNodeWithText("Listen in Bangla").assertIsDisplayed()
        assertEquals(1, plays)
    }

    @Test
    fun failedAudioShowsTextFallback() {
        show("en", onPlay = { false })
        compose.onNodeWithTag(TAG_AUDIO).performClick()
        compose.onNodeWithTag(TAG_AUDIO_UNAVAILABLE).assertIsDisplayed()
    }

    @Test
    fun missingDialerShowsTextFallback() {
        show("en", onCall = { false })
        compose.onNodeWithTag(TAG_CALL).performScrollTo().performClick()
        compose.onNodeWithTag(TAG_CALL_NO_DIALER).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun sectionsRenderInReferenceOrder() {
        show("en")
        val tops = listOf(
            CardSectionType.SYMPTOMS, CardSectionType.CAUSES, CardSectionType.PREVENTION,
            CardSectionType.WHEN_TO_CALL, CardSectionType.SOURCES,
        ).map { compose.onNodeWithTag(sectionTag(it)).fetchSemanticsNode().positionInRoot.y }
        assertEquals(tops.sorted(), tops)
    }

    @Test
    fun dialIntentUsesActionDialWithTel16123() {
        val intent = Helpline.dialIntent()
        assertEquals(Intent.ACTION_DIAL, intent.action)
        assertEquals("tel:16123", intent.data.toString())
    }
}
