package org.agroleaf.app.ui.card

import org.agroleaf.app.content.AssetContentRepository
import org.agroleaf.app.core.contracts.DiseaseCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CardSectionsTest {
    private val repository = AssetContentRepository.parse(
        File("src/main/assets/content/diseases.json").readText(),
    )

    private val sample = DiseaseCard(
        id = "blast",
        name = "Rice Blast",
        summary = "summary",
        symptoms = listOf("s1", "s2"),
        causes = listOf("c1"),
        prevention = listOf("p1", "p2"),
        whenToCallExpert = "Call 16123",
        severity = "act",
        sources = listOf("src"),
    )

    @Test
    fun sectionsFollowFixedOrderSymptomsFirstThenSafeSteps() {
        val types = CardSections.sectionsFor(sample).map { it.type }
        assertEquals(
            listOf(
                CardSectionType.SYMPTOMS,
                CardSectionType.PREVENTION,
                CardSectionType.CAUSES,
                CardSectionType.WHEN_TO_CALL,
                CardSectionType.SOURCES,
            ),
            types,
        )
    }

    @Test
    fun sectionItemsKeepContentOrderAndAddNothing() {
        val sections = CardSections.sectionsFor(sample).associate { it.type to it.items }
        assertEquals(listOf("s1", "s2"), sections[CardSectionType.SYMPTOMS])
        assertEquals(listOf("p1", "p2"), sections[CardSectionType.PREVENTION])
        assertEquals(listOf("c1"), sections[CardSectionType.CAUSES])
        assertEquals(listOf("Call 16123"), sections[CardSectionType.WHEN_TO_CALL])
        assertEquals(listOf("src"), sections[CardSectionType.SOURCES])
    }

    @Test
    fun emptyAndBlankSectionsAreSkipped() {
        val card = sample.copy(causes = emptyList(), sources = listOf("  "), symptoms = listOf("s1", ""))
        val sections = CardSections.sectionsFor(card)
        assertEquals(
            listOf(CardSectionType.SYMPTOMS, CardSectionType.PREVENTION, CardSectionType.WHEN_TO_CALL),
            sections.map { it.type },
        )
        assertEquals(listOf("s1"), sections.first().items)
    }

    @Test
    fun everyBundledCardInBothLanguagesHasOrderedSectionsAndKnownSeverity() {
        for (id in repository.cardIds) {
            for (lang in listOf("bn", "en")) {
                val card = repository.card(id, lang)!!
                val types = CardSections.sectionsFor(card).map { it.type }
                assertEquals("$id/$lang", CardSections.ORDER, types)
                assertTrue("$id/$lang severity", CardSections.severityOf(card) != CardSeverity.UNKNOWN)
            }
        }
    }

    @Test
    fun severityMapping() {
        assertEquals(CardSeverity.NONE, CardSections.severityOf(sample.copy(severity = "none")))
        assertEquals(CardSeverity.WATCH, CardSections.severityOf(sample.copy(severity = "watch")))
        assertEquals(CardSeverity.ACT, CardSections.severityOf(sample.copy(severity = " ACT ")))
        assertEquals(CardSeverity.UNKNOWN, CardSections.severityOf(sample.copy(severity = "??")))
    }

    @Test
    fun audioButtonStateTransitions() {
        assertEquals(AudioButtonState.PLAYING, AudioButtonState.STOPPED.afterPlayAttempt(started = true))
        assertEquals(AudioButtonState.UNAVAILABLE, AudioButtonState.STOPPED.afterPlayAttempt(started = false))
        assertEquals(AudioButtonState.PLAYING, AudioButtonState.UNAVAILABLE.afterPlayAttempt(started = true))
        assertEquals(AudioButtonState.STOPPED, AudioButtonState.PLAYING.afterStop())
        assertEquals(AudioButtonState.UNAVAILABLE, AudioButtonState.UNAVAILABLE.afterStop())
    }

    @Test
    fun helplineDialUriIsTel16123() {
        assertEquals("16123", Helpline.NUMBER)
        assertEquals("tel:16123", Helpline.TEL_URI)
        assertEquals("tel:16123", Helpline.telUri())
    }

    @Test
    fun helplineRejectsNonDigitNumbers() {
        for (bad in listOf("", "16123;", "tel:16123", "১৬১২৩")) {
            val failed = runCatching { Helpline.telUri(bad) }.isFailure
            assertTrue("expected rejection of '$bad'", failed)
        }
        assertFalse(runCatching { Helpline.telUri("333") }.isFailure)
    }
}
