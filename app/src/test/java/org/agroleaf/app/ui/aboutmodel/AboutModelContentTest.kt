package org.agroleaf.app.ui.aboutmodel

import org.agroleaf.app.ml.ModelMeta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** APP-DATA-005: the displayed-metrics model never shows a number without test set and n. */
class AboutModelContentTest {

    private val meta = ModelMeta.parse(File("src/main/assets/model/model_meta.json").readText())
    private val content = AboutModelContent.build(meta, File("src/main/assets/model/report.json").readText())

    @Test
    fun everyDisplayedMetricHasTestSetAndN() {
        assertTrue(content.allMetrics.size >= 20)
        content.allMetrics.forEach {
            assertTrue("label missing: $it", it.label.en.isNotBlank() && it.label.bn.isNotBlank())
            assertTrue("test set missing: $it", it.testSet.en.isNotBlank() && it.testSet.bn.isNotBlank())
            assertTrue("n missing: $it", it.n > 0)
            assertTrue("value out of range: $it", it.value in 0.0..1.0)
        }
    }

    @Test
    fun metricsWithoutPublishedNAreLeftOut() {
        // ECE and simulated screen photos have no published n: not shown as numbers.
        assertTrue(content.allMetrics.none { it.label.en.contains("ECE") || it.label.en.contains("screen") })
    }

    @Test
    fun headerFactsComeFromTheBundledFiles() {
        assertEquals("v2-blend-p2-p3-scratch-gate", content.version)
        assertTrue(content.trainedFromScratch)
        assertEquals(ModelMeta.EXPECTED_CLASSES, content.classIds)
        assertEquals(listOf(8863, 1902, 1901), listOf(content.trainImages, content.valImages, content.testImages))
        assertEquals(0.65, content.thresholds.high, 0.0)
    }

    @Test
    fun tiersAreOnTheInternalRiceTestWithWholePhotoCounts() {
        assertEquals(listOf("high", "medium", "low"), content.tiers.map { it.tierId })
        content.tiers.forEach { assertEquals(1901, it.share.n) }
        assertEquals(listOf(1759, 53, 89), content.tiers.map { it.accuracy.n })
        assertEquals(1901, content.tiers.sumOf { it.accuracy.n })
        assertEquals(0.9437, content.tiers.first().accuracy.value, 0.0001)
    }

    @Test
    fun placesIncludeTheHonestSirajganjPabnaWeakness() {
        val sp = content.places.single { it.place.en.startsWith("Sirajganj") }
        assertTrue(sp.isWeakness)
        val values = sp.metrics.associate { it.value to it.n }
        assertEquals(1000, values[0.287])
        assertEquals(1000, values[0.397])
        assertEquals(701, values[0.673])
        assertTrue(sp.note.en.contains("16123") && sp.note.bn.contains("১৬১২৩"))

        val savar = content.places.single { it.place.en == "Savar" }
        assertEquals(2671, savar.metrics.first().n)
        assertEquals(0.371, savar.metrics.first().value, 0.0)
        // Gate-only BD5 number comes from report.json.
        assertEquals(401, savar.metrics.last().n)

        val pooled = content.places.first()
        assertEquals(listOf(0.894, 0.893), pooled.metrics.map { Math.round(it.value * 1000) / 1000.0 })
        assertTrue(pooled.metrics.all { it.n == 1901 })
    }

    @Test
    fun internalTestMacroF1IsShownWithN() {
        val six = content.headline.first { it.label.en.startsWith("Macro-F1, 6 rice") }
        assertEquals(1901, six.n)
        assertEquals("0.893", six.formattedValue(bangla = false))
        assertEquals("০.৮৯৩", six.formattedValue(bangla = true))
    }

    @Test
    fun limitsAreBilingual() {
        assertTrue(content.limits.size >= 5)
        content.limits.forEach { assertTrue(it.en.isNotBlank() && it.bn.isNotBlank()) }
    }

    @Test
    fun everyClassAndTierHasADisplayName() {
        assertEquals(ModelMeta.EXPECTED_CLASSES.toSet(), CLASS_NAMES.keys)
        assertEquals(content.tiers.map { it.tierId }.toSet(), TIER_NAMES.keys)
    }

    @Test
    fun formatting() {
        assertEquals("90.5%", AboutModelFormat.value(0.9050147, true, false))
        assertEquals("0.42%", AboutModelFormat.value(0.0042083, true, false))
        assertEquals("0.0%", AboutModelFormat.value(0.0, true, false))
        assertEquals("৮,৮৬৩", AboutModelFormat.count(8863, true))
        assertEquals("65%", AboutModelFormat.threshold(0.65, false))
    }

    @Test(expected = IllegalArgumentException::class)
    fun shareThatIsNotAWholePhotoCountFails() {
        AboutModelContent.countOf(0.5, 3)
    }
}
