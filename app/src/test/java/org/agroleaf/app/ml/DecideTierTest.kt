package org.agroleaf.app.ml

import org.agroleaf.app.core.contracts.ClassScore
import org.agroleaf.app.core.contracts.Tier
import org.junit.Assert.assertEquals
import org.junit.Test

/** Port of web/src/ai/decideTier.test.ts. */
class DecideTierTest {

    private val thresholds = Thresholds(high = 0.85, medium = 0.55, healthyHigh = 0.9, notRice = 0.5)

    private fun probs(vararg pairs: Pair<String, Float>) = pairs.map { ClassScore(it.first, it.second) }

    @Test
    fun notRiceWhenNotRiceProbAtOrAboveThreshold() {
        assertEquals(Tier.NOT_RICE, decideTier(probs("not_rice" to 0.52f, "blast" to 0.48f), thresholds))
    }

    @Test
    fun highWhenTop1AtOrAboveHigh() {
        assertEquals(Tier.HIGH, decideTier(probs("blast" to 0.88f, "brown_spot" to 0.12f), thresholds))
    }

    @Test
    fun mediumWhenTop1BetweenMediumAndHigh() {
        assertEquals(Tier.MEDIUM, decideTier(probs("blast" to 0.7f, "brown_spot" to 0.3f), thresholds))
    }

    @Test
    fun lowOtherwise() {
        assertEquals(
            Tier.LOW,
            decideTier(probs("blast" to 0.45f, "brown_spot" to 0.35f, "tungro" to 0.2f), thresholds),
        )
    }

    @Test
    fun healthyTop1NeedsHealthyHighForHigh() {
        // 0.87 >= high (0.85) but < healthyHigh (0.90) => medium
        assertEquals(Tier.MEDIUM, decideTier(probs("healthy" to 0.87f, "blast" to 0.13f), thresholds))
        assertEquals(Tier.HIGH, decideTier(probs("healthy" to 0.93f, "blast" to 0.07f), thresholds))
        assertEquals(Tier.LOW, decideTier(probs("healthy" to 0.4f, "blast" to 0.3f), thresholds))
    }

    @Test
    fun notRiceBelowThresholdIsIgnoredWhenGrading() {
        val t = thresholds.copy(medium = 0.45, notRice = 0.5)
        assertEquals(
            Tier.LOW,
            decideTier(probs("not_rice" to 0.48f, "blast" to 0.40f, "brown_spot" to 0.12f), t),
        )
        assertEquals(
            Tier.MEDIUM,
            decideTier(probs("not_rice" to 0.48f, "blast" to 0.46f, "brown_spot" to 0.06f), t),
        )
    }

    @Test
    fun lowWhenNoRiceClassPresent() {
        assertEquals(Tier.LOW, decideTier(probs("not_rice" to 0.1f), thresholds))
        assertEquals(Tier.LOW, decideTier(emptyList(), thresholds))
    }

    @Test
    fun thresholdsAreComparedInDoubleLikeTheReference() {
        // JS reads Float32Array probabilities as float64: 0.65f == 0.64999997... < 0.65.
        val t = Thresholds(high = 0.65, medium = 0.57, healthyHigh = 0.72, notRice = 0.9471)
        assertEquals(Tier.MEDIUM, decideTier(probs("blast" to 0.65f, "brown_spot" to 0.35f), t))
        // 0.9471f == 0.94709998... < 0.9471: below the not-rice gate.
        assertEquals(
            Tier.LOW,
            decideTier(probs("not_rice" to 0.9471f, "blast" to 0.0529f), t),
        )
    }

    @Test
    fun sixClassModelWithoutNotRice() {
        val six = probs(
            "healthy" to 0.02f, "blast" to 0.90f, "brown_spot" to 0.03f,
            "leaf_smut" to 0.02f, "tungro" to 0.02f, "sheath_blight" to 0.01f,
        )
        assertEquals(Tier.HIGH, decideTier(six, thresholds))
        assertEquals(0f, notRiceProbability(six), 0f)
        assertEquals("blast", topRiceClass(six)?.classId)
    }
}
