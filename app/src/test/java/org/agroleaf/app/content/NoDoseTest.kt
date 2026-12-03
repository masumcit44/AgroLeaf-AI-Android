package org.agroleaf.app.content

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class NoDoseTest {
    @Test
    fun bundledCardsAndStringResourcesContainNoBannedTermsOrDoses() {
        val cardFile = File("src/main/assets/content/diseases.json")
        val stringFiles = File("src/main/res").walkTopDown()
            .filter { it.isFile && it.name.matches(Regex("""strings(_.*)?\.xml""")) }
            .toList()

        assertTrue("Disease card asset is missing", cardFile.isFile)
        assertTrue("strings.xml must be scanned", stringFiles.any { it.name == "strings.xml" })
        val files = listOf(cardFile) + stringFiles
        val violations = files.flatMap { file ->
            bannedPatterns.mapNotNull { pattern ->
                pattern.find(file.readText())?.let { "${file.path}: ${it.value}" }
            }
        }

        assertTrue("Banned content found:\n${violations.joinToString("\n")}", violations.isEmpty())
    }

    @Test
    fun detectsEnglishAndBanglaDoseExamples() {
        val samples = listOf("10 লিটার", "১০ গ্রাম", "৫ মিলি", "2 kg", "20ml")

        for (sample in samples) {
            assertNotNull("Expected a banned match in: $sample", findBannedMatch(sample))
        }
    }

    @Test
    fun detectsBannedPesticideNamesAndDoseLanguage() {
        assertNotNull(findBannedMatch("Use pesticide"))
        assertNotNull(findBannedMatch("প্রস্তাবিত ডোজ"))
        assertNull(findBannedMatch("Use clean seeds and monitor the field regularly"))
    }

    private fun findBannedMatch(text: String): String? =
        bannedPatterns.firstNotNullOfOrNull { pattern -> pattern.find(text)?.value }

    private companion object {
        val bannedPatterns = listOf(
            Regex("carbendazim", RegexOption.IGNORE_CASE),
            Regex("tricyclazole", RegexOption.IGNORE_CASE),
            Regex("mancozeb", RegexOption.IGNORE_CASE),
            Regex("hexaconazole", RegexOption.IGNORE_CASE),
            Regex("propiconazole", RegexOption.IGNORE_CASE),
            Regex("chlorpyrifos", RegexOption.IGNORE_CASE),
            Regex("cartap", RegexOption.IGNORE_CASE),
            Regex("malathion", RegexOption.IGNORE_CASE),
            Regex("fipronil", RegexOption.IGNORE_CASE),
            Regex("cypermethrin", RegexOption.IGNORE_CASE),
            Regex("thiamethoxam", RegexOption.IGNORE_CASE),
            Regex("imidacloprid", RegexOption.IGNORE_CASE),
            Regex("pesticide", RegexOption.IGNORE_CASE),
            Regex("fungicide", RegexOption.IGNORE_CASE),
            Regex("insecticide", RegexOption.IGNORE_CASE),
            Regex("কার্বেনডাজিম"),
            Regex("ট্রাইসাইক্লাজোল"),
            Regex("ম্যানকোজেব"),
            Regex("হেক্সাকোনাজোল"),
            Regex("প্রোপিকোনাজোল"),
            Regex("ক্লোরপাইরিফস"),
            Regex("কারটাপ"),
            Regex("ম্যালাথিয়ন"),
            Regex("ফিপ্রোনিল"),
            Regex("সাইপারমেথ্রিন"),
            Regex("থায়ামেথোক্সাম"),
            Regex("ইমিডাক্লোপ্রিড"),
            Regex("কীটনাশক"),
            Regex("ছত্রাকনাশক"),
            Regex("বালাইনাশক"),
            Regex("""[0-9০-৯]+\s*(?:ml|mL|milli|l|g|gm|gram|kg|লিটার|মিলি|গ্রাম|কেজি)(?![a-zA-Z])""", RegexOption.IGNORE_CASE),
            Regex("ডোজ", RegexOption.IGNORE_CASE),
            Regex("""\bdose\b""", RegexOption.IGNORE_CASE),
        )
    }
}
