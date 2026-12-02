package org.agroleaf.app.ml

import org.agroleaf.app.core.contracts.AbstainReason
import org.agroleaf.app.core.contracts.ClassScore
import org.agroleaf.app.core.contracts.Tier
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** Mirrors steps 4-6 of web/src/ai/engine.ts analyze(). */
class PredictionBuilderTest {

    private val classes = ModelMeta.EXPECTED_CLASSES
    private val thresholds = Thresholds(high = 0.65f, medium = 0.57f, healthyHigh = 0.72f, notRice = 0.9471f)
    private val green = LeafColorStats(0.85, 0.05, 0.10, 0.65)
    private val dead = LeafColorStats(0.10, 0.75, 0.15, 0.40)

    // Order: healthy, blast, brown_spot, leaf_smut, tungro, sheath_blight, not_rice
    private val confidentBlast = floatArrayOf(0.05f, 0.80f, 0.06f, 0.03f, 0.02f, 0.03f, 0.01f)
    private val clearlyNotRice = floatArrayOf(0.01f, 0.01f, 0.01f, 0.005f, 0.005f, 0.01f, 0.96f)

    @Test
    fun confidentDiseaseOnGreenLeaf() {
        val cam = FloatArray(49) { it / 48f }
        val pred = PredictionBuilder.build(classes, confidentBlast, thresholds, green, cam, 42L)

        assertEquals(Tier.HIGH, pred.tier)
        assertEquals(ClassScore("blast", 0.80f), pred.top1)
        assertEquals(ClassScore("brown_spot", 0.06f), pred.top2)
        assertEquals(AbstainReason.NONE, pred.abstainReason)
        assertEquals(classes.toSet(), pred.probabilities.keys)
        assertEquals(0.01f, pred.probabilities.getValue("not_rice"), 0f)
        assertSame(cam, pred.cam7x7)
        assertEquals(42L, pred.inferenceMs)
    }

    @Test
    fun top1IsBestRiceClassEvenWhenNotRiceIsLargest() {
        val pred = PredictionBuilder.build(classes, clearlyNotRice, thresholds, green, null, 1L)
        assertEquals(Tier.NOT_RICE, pred.tier)
        assertEquals(AbstainReason.NOT_RICE, pred.abstainReason)
        assertEquals("healthy", pred.top1.classId) // first of the ties, stable sort
        assertEquals("blast", pred.top2?.classId)
        assertNull(pred.cam7x7)
    }

    @Test
    fun deadLeafForcesNotRiceTier() {
        val pred = PredictionBuilder.build(classes, confidentBlast, thresholds, dead, null, 1L)
        assertEquals(Tier.NOT_RICE, pred.tier)
        assertEquals(AbstainReason.DEAD_LEAF, pred.abstainReason)
        assertEquals("blast", pred.top1.classId)
    }

    @Test
    fun unrelatedCropForcesNotRiceTier() {
        val probs = floatArrayOf(0.10f, 0.12f, 0.08f, 0.05f, 0.03f, 0.02f, 0.60f)
        val pred = PredictionBuilder.build(classes, probs, thresholds, green, null, 1L)
        assertEquals(Tier.NOT_RICE, pred.tier)
        assertEquals(AbstainReason.UNRELATED_CROP, pred.abstainReason)
    }

    @Test
    fun noGreenKeepsTierButAbstainsNotRice() {
        val noLeaf = LeafColorStats(0.02, 0.05, 0.93, 0.05)
        val pred = PredictionBuilder.build(classes, confidentBlast, thresholds, noLeaf, null, 1L)
        // engine.ts only overrides the tier for dead_leaf / unrelated_crop
        assertEquals(Tier.HIGH, pred.tier)
        assertEquals(AbstainReason.NOT_RICE, pred.abstainReason)
    }

    @Test
    fun withoutColorStatsAbstentionIsSkipped() {
        // engine.ts: when pixel extraction fails the standard tier stands and no abstain reason is set
        val pred = PredictionBuilder.build(classes, clearlyNotRice, thresholds, null, null, 1L)
        assertEquals(Tier.NOT_RICE, pred.tier)
        assertEquals(AbstainReason.NONE, pred.abstainReason)
    }

    @Test
    fun healthyBelowHealthyHighIsMedium() {
        val probs = floatArrayOf(0.70f, 0.10f, 0.06f, 0.05f, 0.04f, 0.04f, 0.01f)
        val pred = PredictionBuilder.build(classes, probs, thresholds, green, null, 1L)
        assertEquals(Tier.MEDIUM, pred.tier)
        assertEquals("healthy", pred.top1.classId)
    }

    @Test
    fun buildFromModelMeta() {
        val meta = ModelMeta(
            version = "t", trainedFromScratch = true, classes = classes, inputSize = 224,
            mean = listOf(0f, 0f, 0f), std = listOf(1f, 1f, 1f), temperature = 1f, thresholds = thresholds,
        )
        val pred = PredictionBuilder.build(meta, confidentBlast, green, null, 5L)
        assertEquals(Tier.HIGH, pred.tier)
        assertEquals("blast", pred.top1.classId)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsSizeMismatch() {
        PredictionBuilder.build(classes, FloatArray(3), thresholds, green, null, 1L)
    }

    @Test
    fun normalizeCamMinMax() {
        assertArrayEquals(
            floatArrayOf(0f, 0.5f, 1f),
            PredictionBuilder.normalizeCam(floatArrayOf(2f, 4f, 6f)),
            1e-6f,
        )
        // all-equal map -> zeros
        assertArrayEquals(floatArrayOf(0f, 0f), PredictionBuilder.normalizeCam(floatArrayOf(3f, 3f)), 0f)
    }

    @Test
    fun camChannelSelectsClassSlice() {
        val data = FloatArray(2 * 4) { it.toFloat() }
        assertArrayEquals(floatArrayOf(4f, 5f, 6f, 7f), PredictionBuilder.camChannel(data, 1, 4), 0f)
        // Unknown class index falls back to channel 0
        assertArrayEquals(floatArrayOf(0f, 1f, 2f, 3f), PredictionBuilder.camChannel(data, -1, 4), 0f)
    }
}
