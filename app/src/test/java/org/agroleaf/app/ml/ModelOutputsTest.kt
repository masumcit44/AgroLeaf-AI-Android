package org.agroleaf.app.ml

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.float
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.agroleaf.app.core.contracts.AbstainReason
import org.agroleaf.app.core.contracts.Tier
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import kotlin.math.exp
import kotlin.math.ln

/** APP-ML-003 part 2: decoding the raw ORT outputs (logits [1, C], cam [1, C, 7, 7]). */
class ModelOutputsTest {

    private val classes = ModelMeta.EXPECTED_CLASSES
    private val sixClasses = classes.dropLast(1)
    private val thresholds = Thresholds(high = 0.65, medium = 0.57, healthyHigh = 0.72, notRice = 0.9471)
    private val green = LeafColorStats(0.85, 0.05, 0.10, 0.65)

    private fun expectReason(reason: ClassifierException.Reason, block: () -> Unit) {
        try {
            block()
            fail("expected ClassifierException($reason)")
        } catch (e: ClassifierException) {
            assertEquals(reason, e.reason)
        }
    }

    // --- camChannelFor -------------------------------------------------------------------------

    @Test
    fun camChannelIsTheIndexOfTheTopRiceClassInModelOrder() {
        assertEquals(0, camChannelFor("healthy", classes))
        assertEquals(1, camChannelFor("blast", classes))
        assertEquals(5, camChannelFor("sheath_blight", classes))
    }

    @Test
    fun camChannelFallsBackToZeroForUnknownClass() {
        assertEquals(0, camChannelFor("wheat_rust", classes))
    }

    @Test
    fun camChannelForSixClassModel() {
        assertEquals(4, camChannelFor("tungro", sixClasses))
    }

    @Test
    fun topRiceClassIgnoresNotRiceEvenWhenLargest() {
        // healthy, blast, brown_spot, leaf_smut, tungro, sheath_blight, not_rice
        val probs = floatArrayOf(0.01f, 0.02f, 0.03f, 0.005f, 0.005f, 0.01f, 0.92f)
        assertEquals("brown_spot", topRiceClassId(probs, classes))
        assertEquals(2, camChannelFor(topRiceClassId(probs, classes), classes))
    }

    @Test
    fun topRiceClassFirstWinsTies() {
        assertEquals("healthy", topRiceClassId(floatArrayOf(0.3f, 0.3f, 0.3f, 0f, 0f, 0f, 0.1f), classes))
    }

    // --- decodeProbabilities --------------------------------------------------------------------

    @Test
    fun softmaxOnLogProbabilitiesRecoversProbabilities() {
        val p = floatArrayOf(0.05f, 0.80f, 0.06f, 0.03f, 0.02f, 0.03f, 0.01f)
        val logits = FloatArray(p.size) { ln(p[it].toDouble()).toFloat() }
        assertArrayEquals(p, decodeProbabilities(logits, classes, 1.0f), 1e-6f)
    }

    @Test
    fun temperatureFromMetaIsApplied() {
        val logits = floatArrayOf(2f, 0f, 0f, 0f, 0f, 0f, 0f)
        val sharp = decodeProbabilities(logits, classes, 1.0f)
        val soft = decodeProbabilities(logits, classes, 2.0f)
        assertTrue(soft[0] < sharp[0])
        assertArrayEquals(softmax(logits, 2.0f), soft, 0f)
    }

    @Test
    fun parityFixtureLogitsAreLogProbabilities() {
        val fixture = Json.parseToJsonElement(File("src/test/resources/fixtures/model_parity.json").readText())
        val cases = fixture.jsonObject.getValue("cases").jsonArray
        assertTrue(cases.isNotEmpty())
        for (c in cases) {
            val logits = c.jsonObject.getValue("logits").jsonArray.map { it.jsonPrimitive.float }.toFloatArray()
            val probs = decodeProbabilities(logits, classes, 1.0f)
            assertEquals(1.0, probs.sumOf { it.toDouble() }, 1e-5)
            for (i in logits.indices) assertEquals(exp(logits[i].toDouble()), probs[i].toDouble(), 1e-4)
        }
    }

    @Test
    fun wrongLogitCountIsBadOutput() {
        expectReason(ClassifierException.Reason.BAD_OUTPUT) { decodeProbabilities(FloatArray(6), classes, 1f) }
    }

    @Test
    fun nonFiniteLogitsAreBadOutput() {
        val logits = FloatArray(7).also { it[3] = Float.NaN }
        expectReason(ClassifierException.Reason.BAD_OUTPUT) { decodeProbabilities(logits, classes, 1f) }
        val inf = FloatArray(7).also { it[0] = Float.POSITIVE_INFINITY }
        expectReason(ClassifierException.Reason.BAD_OUTPUT) { decodeProbabilities(inf, classes, 1f) }
    }

    @Test
    fun sixClassLogitsDecode() {
        val probs = decodeProbabilities(floatArrayOf(0f, 3f, 0f, 0f, 0f, 0f), sixClasses, 1f)
        assertEquals(6, probs.size)
        assertEquals("blast", topRiceClassId(probs, sixClasses))
    }

    // --- decodeCam ----------------------------------------------------------------------------------

    /** cam [1, C, 7, 7] where channel c holds values c*100 + position, as ORT returns it flat. */
    private fun camTensor(channels: Int): FloatArray = FloatArray(channels * 49) { (it / 49) * 100f + (it % 49) }

    @Test
    fun camOfTopRiceChannelIsMinMaxNormalised() {
        val cam = decodeCam(camTensor(7), longArrayOf(1, 7, 7, 7), classes, "brown_spot")
        assertEquals(49, cam.size)
        assertEquals(0f, cam[0], 0f)
        assertEquals(1f, cam[48], 0f)
        assertEquals(24f / 48f, cam[24], 1e-6f)
    }

    @Test
    fun camChannelReallyIsTheTopClassSlice() {
        // channel 3 (leaf_smut) gets a hot spot at position 10; other channels are flat-ish ramps
        val data = camTensor(7)
        data[3 * 49 + 10] = 10_000f
        val cam = decodeCam(data, longArrayOf(1, 7, 7, 7), classes, "leaf_smut")
        assertEquals(1f, cam[10], 0f)
        val other = decodeCam(data, longArrayOf(1, 7, 7, 7), classes, "tungro")
        assertEquals(10f / 48f, other[10], 1e-6f)
    }

    @Test
    fun camForSixClassModel() {
        val cam = decodeCam(camTensor(6), longArrayOf(1, 6, 7, 7), sixClasses, "sheath_blight")
        assertEquals(49, cam.size)
        assertEquals(1f, cam[48], 0f)
    }

    @Test
    fun camWithWrongChannelCountIsBadOutput() {
        expectReason(ClassifierException.Reason.BAD_OUTPUT) {
            decodeCam(camTensor(6), longArrayOf(1, 6, 7, 7), classes, "blast")
        }
    }

    @Test
    fun camWhoseDataDoesNotMatchShapeIsBadOutput() {
        expectReason(ClassifierException.Reason.BAD_OUTPUT) {
            decodeCam(FloatArray(100), longArrayOf(1, 7, 7, 7), classes, "blast")
        }
        expectReason(ClassifierException.Reason.BAD_OUTPUT) {
            decodeCam(camTensor(7), longArrayOf(7, 7, 7), classes, "blast")
        }
    }

    // --- six-class model through the PredictionBuilder ------------------------------------------

    @Test
    fun sixClassModelBuildsPredictionWithoutNotRice() {
        val probs = floatArrayOf(0.02f, 0.03f, 0.03f, 0.02f, 0.88f, 0.02f)
        val pred = PredictionBuilder.build(sixClasses, probs, thresholds, green, null, 3L)
        assertEquals(Tier.HIGH, pred.tier)
        assertEquals("tungro", pred.top1.classId)
        assertEquals(AbstainReason.NONE, pred.abstainReason)
        assertEquals(sixClasses.toSet(), pred.probabilities.keys)
        assertNull(pred.probabilities["not_rice"])
    }
}
