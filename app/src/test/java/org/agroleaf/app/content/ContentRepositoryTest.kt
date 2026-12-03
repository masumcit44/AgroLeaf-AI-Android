package org.agroleaf.app.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ContentRepositoryTest {
    private val cardsText = File("src/main/assets/content/diseases.json").readText()

    @Test
    fun loadsAllExpectedCardsWithBanglaAndEnglishFields() {
        val repository = AssetContentRepository.parse(cardsText)
        val expectedIds = listOf(
            "healthy", "blast", "brown_spot", "leaf_smut", "tungro", "sheath_blight", "not_rice", "not_sure",
        )

        assertEquals(8, repository.cardIds.size)
        assertEquals(expectedIds, repository.cardIds)

        for (id in expectedIds) {
            val bangla = repository.card(id, "bn")
            val english = repository.card(id, "en")
            assertNotNull(bangla)
            assertNotNull(english)
            assertTrue(bangla!!.name.isNotBlank())
            assertTrue(bangla.summary.isNotBlank())
            assertTrue(bangla.whenToCallExpert.isNotBlank())
            assertTrue(bangla.symptoms.isNotEmpty())
            assertTrue(bangla.symptoms.all(String::isNotBlank))
            assertTrue(bangla.causes.isNotEmpty())
            assertTrue(bangla.causes.all(String::isNotBlank))
            assertTrue(bangla.prevention.isNotEmpty())
            assertTrue(bangla.prevention.all(String::isNotBlank))
            assertTrue(bangla.sources.isNotEmpty())
            assertTrue(english!!.name.isNotBlank())
            assertTrue(english.summary.isNotBlank())
            assertTrue(english.whenToCallExpert.isNotBlank())
            assertTrue(english.symptoms.all(String::isNotBlank))
            assertTrue(english.causes.all(String::isNotBlank))
            assertTrue(english.prevention.all(String::isNotBlank))
        }
    }

    @Test
    fun coversEveryModelClassAndFallsBackToEnglishForUnknownLanguage() {
        val repository = AssetContentRepository.parse(cardsText)
        for (id in org.agroleaf.app.ml.ModelMeta.EXPECTED_CLASSES) {
            assertNotNull("Missing card for model class $id", repository.card(id, "bn"))
        }
        assertEquals(repository.card("blast", "en"), repository.card("blast", "fr"))
    }

    @Test
    fun returnsNullForUnknownCardIds() {
        val repository = AssetContentRepository.parse(cardsText)

        assertNull(repository.card("unknown_class", "en"))
    }

    @Test
    fun rejectsMissingEnglishFieldsWithClearError() {
        val withoutEnglishName = cardsText.replaceFirst(
            Regex("""("bn"\s*:\s*"[^"]*"),\s*"en"\s*:\s*"[^"]*""""),
            "$1",
        )

        val error = runCatching { AssetContentRepository.parse(withoutEnglishName) }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message.orEmpty().contains("Invalid disease card content"))
    }

    @Test
    fun rejectsMalformedJsonWithClearError() {
        val error = runCatching { AssetContentRepository.parse("[") }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message.orEmpty().contains("Invalid disease card content"))
    }
}
