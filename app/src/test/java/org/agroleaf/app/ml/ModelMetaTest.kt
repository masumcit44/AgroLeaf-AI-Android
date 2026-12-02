package org.agroleaf.app.ml

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** APP-ML-001: the bundled model metadata matches the contract the app is written for. */
class ModelMetaTest {

    // Unit tests run with the app module as working directory.
    private val metaText = File("src/main/assets/model/model_meta.json").readText()

    @Test
    fun parsesBundledMetadata() {
        val meta = ModelMeta.parse(metaText)
        assertEquals("v2-blend-p2-p3-scratch-gate", meta.version)
        assertTrue(meta.trainedFromScratch)
        assertEquals(224, meta.inputSize)
        assertEquals(1.0f, meta.temperature, 0f)
    }

    @Test
    fun classOrderIsTheContract() {
        val meta = ModelMeta.parse(metaText)
        assertEquals(ModelMeta.EXPECTED_CLASSES, meta.classes)
        assertEquals(6, meta.notRiceIndex)
        assertEquals(listOf("healthy", "blast", "brown_spot", "leaf_smut", "tungro", "sheath_blight"), meta.riceClasses)
    }

    @Test
    fun thresholdsMatchReferenceApp() {
        val t = ModelMeta.parse(metaText).thresholds
        // Parsed as Double, exactly the JSON literal (the reference compares in float64).
        assertEquals(0.65, t.high, 0.0)
        assertEquals(0.57, t.medium, 0.0)
        assertEquals(0.72, t.healthyHigh, 0.0)
        assertEquals(0.9471, t.notRice, 0.0)
    }

    @Test
    fun sixClassMetaHasNoNotRiceIndex() {
        val meta = ModelMeta.parse(metaText).copy(classes = ModelMeta.EXPECTED_CLASSES.dropLast(1))
        assertEquals(-1, meta.notRiceIndex)
        assertEquals(meta.classes, meta.riceClasses)
    }

    @Test
    fun imagenetNormalisation() {
        val meta = ModelMeta.parse(metaText)
        assertEquals(listOf(0.485f, 0.456f, 0.406f), meta.mean)
        assertEquals(listOf(0.229f, 0.224f, 0.225f), meta.std)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsWrongClassOrder() {
        ModelMeta.parse(metaText.replace("\"healthy\",", "\"tmp\",").replace("\"blast\",", "\"healthy\",").replace("\"tmp\",", "\"blast\","))
    }
}
