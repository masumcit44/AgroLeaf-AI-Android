package org.agroleaf.app.ml

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.ln

/** Port of web/src/ai/softmax.test.ts. */
class SoftmaxTest {

    @Test
    fun outputsSumToOne() {
        val logits = floatArrayOf(2.5f, 1.2f, -0.5f, 0.8f, 3.1f, -1.0f)
        val probs = softmax(logits, 1.0f)

        assertEquals(logits.size, probs.size)
        assertEquals(1.0, probs.sumOf { it.toDouble() }, 1e-5)
        for (p in probs) {
            assertTrue(p >= 0f)
            assertTrue(p <= 1f)
        }
    }

    @Test
    fun higherTemperatureGivesFlatterDistribution() {
        val logits = floatArrayOf(5.0f, 2.0f, 1.0f, 0.0f, -1.0f)
        val maxT1 = softmax(logits, 1.0f).max()
        val maxT2 = softmax(logits, 2.5f).max()
        assertTrue(maxT2 < maxT1)

        // High temperature approaches uniform distribution (toBeCloseTo(x, 2) => |d| < 0.005)
        val uniform = 1.0f / logits.size
        for (p in softmax(logits, 1000.0f)) {
            assertEquals(uniform, p, 0.005f)
        }
    }

    @Test
    fun temperatureOneWithLogProbLogitsReturnsOriginalProbabilities() {
        val orig = doubleArrayOf(0.05, 0.35, 0.10, 0.01, 0.01, 0.01, 0.47)
        val logits = FloatArray(orig.size) { ln(orig[it]).toFloat() }
        val probs = softmax(logits, 1.0f)

        assertEquals(1.0, probs.sumOf { it.toDouble() }, 1e-6)
        for (i in orig.indices) {
            assertEquals(orig[i], probs[i].toDouble(), 1e-6)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonPositiveTemperature() {
        softmax(floatArrayOf(1f, 2f), 0f)
    }

    @Test
    fun isNumericallyStableForLargeLogits() {
        val probs = softmax(floatArrayOf(1000f, 1000f, -1000f))
        assertEquals(0.5f, probs[0], 1e-6f)
        assertEquals(0.5f, probs[1], 1e-6f)
        assertEquals(0f, probs[2], 1e-6f)
    }
}
