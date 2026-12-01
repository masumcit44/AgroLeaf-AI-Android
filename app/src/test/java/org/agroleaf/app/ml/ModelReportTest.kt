package org.agroleaf.app.ml

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** APP-ML-004: every number shown to users has a label, a test set and (where known) n. */
class ModelReportTest {

    private val report = ModelReport.parse(File("src/main/assets/model/report.json").readText())

    @Test
    fun versionAndDatasetMatchTheBundledModel() {
        assertEquals("v2-blend-p2-p3-scratch-gate", report.modelVersion)
        assertEquals(8863, report.trainImages)
        assertEquals(1902, report.valImages)
        assertEquals(1901, report.testImages)
    }

    @Test
    fun headlineNumbersAreLabelledCorrectly() {
        val six = report.metrics.first { it.labelEn.startsWith("Macro-F1, 6 rice") }
        assertEquals(0.8925, six.value, 0.0005)
        assertEquals(1901, six.n)
        val seven = report.metrics.first { it.labelEn.startsWith("Macro-F1, 7 classes") }
        assertEquals(0.8747, seven.value, 0.0005)
        assertEquals(3390, seven.n)
        val rejected = report.metrics.first { it.labelEn == "Not-rice photos rejected" }
        assertEquals(0.906, rejected.value, 0.001)
        assertEquals(1489, rejected.n)
        val screen = report.metrics.first { it.labelEn.contains("screen") }
        assertEquals(0.65, screen.value, 0.001)
    }

    @Test
    fun everyMetricHasBothLanguagesAndATestSet() {
        assertTrue(report.metrics.size >= 6)
        report.metrics.forEach {
            assertTrue(it.labelEn.isNotBlank() && it.labelBn.isNotBlank())
            assertTrue(it.testSetEn.isNotBlank() && it.testSetBn.isNotBlank())
            assertTrue(it.value in 0.0..1.0)
        }
    }

    @Test
    fun limitationsAreIncludedInBothLanguages() {
        assertTrue(report.limitations.isNotEmpty())
        assertTrue(report.limitations.any { it.en.contains("BD5") })
        report.limitations.forEach { assertTrue(it.en.isNotBlank() && it.bn.isNotBlank()) }
    }
}
