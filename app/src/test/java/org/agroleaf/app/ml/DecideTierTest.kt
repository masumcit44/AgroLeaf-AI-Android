package org.agroleaf.app.ml

import org.agroleaf.app.core.contracts.ClassScore
import org.agroleaf.app.core.contracts.Tier
import org.junit.Assert.assertEquals
import org.junit.Test

/** Port of web/src/ai/decideTier.test.ts. */
class DecideTierTest {

    private val thresholds = Thresholds(high = 0.85f, medium = 0.55f, healthyHigh = 0.9f, notRice = 0.5f)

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
        val t = thresholds.copy(medium = 0.45f, notRice = 0.5f)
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
}
