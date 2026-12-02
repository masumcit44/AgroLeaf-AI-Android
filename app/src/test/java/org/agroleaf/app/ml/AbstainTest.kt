package org.agroleaf.app.ml

import org.agroleaf.app.core.contracts.AbstainReason
import org.agroleaf.app.core.contracts.ClassScore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.min
import kotlin.math.roundToInt

/** Port of web/src/ai/abstain.test.ts plus the C2 hardening cases of engineHardening.test.ts. */
class AbstainTest {

    private val thresholds = Thresholds(high = 0.85f, medium = 0.60f, healthyHigh = 0.85f, notRice = 0.9471f)

    private val baseOrder = listOf("healthy", "blast", "brown_spot", "leaf_smut", "tungro", "sheath_blight", "not_rice")

    private fun makeProbs(vararg overrides: Pair<String, Float>): List<ClassScore> {
        val map = overrides.toMap()
        return baseOrder.map { id -> ClassScore(id, map[id] ?: if (id == "not_rice") 0.01f else 0.1f) }
    }

    private val greenStats = LeafColorStats(0.85, 0.05, 0.10, 0.65)
    private val deadBrownStats = LeafColorStats(0.10, 0.75, 0.15, 0.40)
    private val noLeafStats = LeafColorStats(0.02, 0.05, 0.93, 0.05)

    private val flatProbs = makeProbs(
        "blast" to 0.17f, "healthy" to 0.17f, "brown_spot" to 0.17f, "leaf_smut" to 0.17f,
        "tungro" to 0.16f, "sheath_blight" to 0.16f, "not_rice" to 0.02f,
    )

    // ---- entropyAndMargin -------------------------------------------------------------

    @Test
    fun exportsDocumentedThresholdValues() {
        assertEquals(0.45, AbstainThresholds.DEAD_BROWN_MIN, 0.0)
        assertEquals(0.20, AbstainThresholds.DEAD_GREEN_MAX, 0.0)
        assertEquals(0.12, AbstainThresholds.MIN_GREEN_FOR_LEAF, 0.0)
        assertEquals(0.80, AbstainThresholds.UNRELATED_ENTROPY_MIN, 0.0)
        assertEquals(0.10, AbstainThresholds.UNRELATED_MARGIN_MAX, 0.0)
        assertEquals(0.50, AbstainThresholds.UNRELATED_NOT_RICE_SOFT, 0.0)
        assertEquals(0.12, AbstainThresholds.TUNGRO_KEEPS_GREEN_MIN, 0.0)
        assertEquals(0.70, AbstainThresholds.FIELD_UNRELATED_NOT_RICE, 0.0)
        assertEquals(0.90, AbstainThresholds.FIELD_ENTROPY_MIN, 0.0)
        assertEquals(0.05, AbstainThresholds.FIELD_MARGIN_MAX, 0.0)
        assertEquals(0.35, AbstainThresholds.BACKGROUND_GREY_MIN, 0.0)
    }

    @Test
    fun zeroEntropyAndFullMarginForSinglePeak() {
        val probs = makeProbs(
            "blast" to 1.0f, "healthy" to 0f, "brown_spot" to 0f, "leaf_smut" to 0f, "tungro" to 0f, "sheath_blight" to 0f,
        )
        val em = entropyAndMargin(probs)
        assertEquals(0.0, em.entropy, 0.005)
        assertEquals(1.0, em.margin, 0.005)
    }

    @Test
    fun maxEntropyAndZeroMarginForFlatDistribution() {
        val probs = makeProbs(
            "blast" to 0.16f, "healthy" to 0.16f, "brown_spot" to 0.16f, "leaf_smut" to 0.16f,
            "tungro" to 0.16f, "sheath_blight" to 0.16f,
        )
        val em = entropyAndMargin(probs)
        assertEquals(1.0, em.entropy, 0.05)
        assertEquals(0.0, em.margin, 0.005)
    }

    @Test
    fun entropyEdgeCases() {
        assertEquals(EntropyMargin(0.0, 1.0), entropyAndMargin(listOf(ClassScore("not_rice", 0.9f))))
        assertEquals(
            EntropyMargin(1.0, 0.0),
            entropyAndMargin(listOf(ClassScore("blast", 0f), ClassScore("healthy", 0f))),
        )
        // Single rice class: margin is its own probability
        assertEquals(0.7, entropyAndMargin(listOf(ClassScore("blast", 0.7f))).margin, 1e-6)
    }

    // ---- decideAbstention -------------------------------------------------------------

    @Test
    fun rule1HardNotRiceGate() {
        val probs = makeProbs("not_rice" to 0.96f, "blast" to 0.02f)
        assertEquals(AbstainReason.NOT_RICE, decideAbstention(probs, greenStats, thresholds))
    }

    @Test
    fun rule2DeadLeaf() {
        val probs = makeProbs("blast" to 0.85f, "not_rice" to 0.01f)
        assertEquals(AbstainReason.DEAD_LEAF, decideAbstention(probs, deadBrownStats, thresholds))
    }

    @Test
    fun rule3aUnrelatedCropBySoftNotRice() {
        val probs = makeProbs("not_rice" to 0.60f, "blast" to 0.20f)
        assertEquals(AbstainReason.UNRELATED_CROP, decideAbstention(probs, greenStats, thresholds))
    }

    @Test
    fun rule3bUnrelatedCropByFlatDistribution() {
        assertEquals(AbstainReason.UNRELATED_CROP, decideAbstention(flatProbs, greenStats, thresholds))
    }

    @Test
    fun rule3cGreyBackgroundTurnsUnrelatedIntoNotRice() {
        val sky = LeafColorStats(0.25, 0.10, 0.40, 0.30)
        val soft = makeProbs("not_rice" to 0.55f, "blast" to 0.20f)
        assertEquals(AbstainReason.NOT_RICE, decideAbstention(soft, sky, thresholds))
        assertEquals(AbstainReason.NOT_RICE, decideAbstention(flatProbs, sky, thresholds))
    }

    @Test
    fun rule4NoLeafIsNotRice() {
        val probs = makeProbs("blast" to 0.50f, "not_rice" to 0.10f)
        assertEquals(AbstainReason.NOT_RICE, decideAbstention(probs, noLeafStats, thresholds))
    }

    @Test
    fun rule5ConfidentRiceOnGreenLeafIsNone() {
        val probs = makeProbs("blast" to 0.90f, "not_rice" to 0.01f)
        assertEquals(AbstainReason.NONE, decideAbstention(probs, greenStats, thresholds))
    }

    @Test
    fun orderingNotRiceGateBeatsDeadLeaf() {
        val probs = makeProbs("not_rice" to 0.98f)
        assertEquals(AbstainReason.NOT_RICE, decideAbstention(probs, deadBrownStats, thresholds))
    }

    @Test
    fun rule3dFieldContextCalibration() {
        val leaf = LeafColorStats(0.50, 0.10, 0.10, 0.60)
        val probs = makeProbs(
            "not_rice" to 0.55f, "blast" to 0.18f, "healthy" to 0.10f, "brown_spot" to 0.07f,
            "leaf_smut" to 0.04f, "tungro" to 0.03f, "sheath_blight" to 0.03f,
        )
        val entropy = entropyAndMargin(probs).entropy
        assertTrue(entropy > 0.80)
        assertTrue(entropy < 0.90)

        assertEquals(AbstainReason.UNRELATED_CROP, decideAbstention(probs, leaf, thresholds))
        assertEquals(
            AbstainReason.UNRELATED_CROP,
            decideAbstention(probs, leaf, thresholds, AbstainContext.SINGLE),
        )
        assertEquals(AbstainReason.NONE, decideAbstention(probs, leaf, thresholds, AbstainContext.FIELD))

        val highNotRice = makeProbs("not_rice" to 0.75f, "blast" to 0.10f)
        assertEquals(
            AbstainReason.UNRELATED_CROP,
            decideAbstention(highNotRice, leaf, thresholds, AbstainContext.FIELD),
        )
    }

    // ---- C2 hardening (engineHardening.test.ts) ---------------------------------------

    private val green = intArrayOf(60, 140, 40)
    private val lesion = intArrayOf(140, 85, 40)
    private val soil = intArrayOf(95, 75, 55)
    private val straw = intArrayOf(185, 155, 100)
    private val tungroYellow = intArrayOf(220, 195, 60)

    /** Fills a w x h ARGB buffer pixel by pixel with the given colour shares (same as the TS helper). */
    private fun stripes(w: Int, h: Int, parts: List<Pair<IntArray, Double>>): LeafColorStats {
        val total = w * h
        val data = IntArray(total)
        var i = 0
        for ((rgb, share) in parts) {
            val end = min(total, i + (share * total).roundToInt())
            while (i < end) data[i++] = argb(rgb[0], rgb[1], rgb[2])
        }
        val last = parts.last().first
        while (i < total) data[i++] = argb(last[0], last[1], last[2])
        return computeColorStats(data, w, h)
    }

    private fun confident(classId: String, p: Float = 0.9f): List<ClassScore> {
        val rest = (1 - p) / 6
        return baseOrder.map { ClassScore(it, if (it == classId) p else rest) }
    }

    @Test
    fun lesionLeavesAreScreenedNotAbstained() {
        for (share in listOf(0.25, 0.3, 0.35)) {
            for (d in listOf("blast", "brown_spot", "leaf_smut", "tungro", "sheath_blight")) {
                val color = stripes(100, 100, listOf(lesion to share, soil to 0.05, green to 1 - share - 0.05))
                assertTrue("$d $share", color.brownRatio >= share - 0.02)
                assertEquals("$d $share", AbstainReason.NONE, decideAbstention(confident(d), color, thresholds))
            }
        }
    }

    @Test
    fun yellowedTungroWithSomeGreenIsScreened() {
        val color = stripes(100, 100, listOf(tungroYellow to 0.8, green to 0.15, soil to 0.05))
        assertTrue(color.brownRatio > 0.45)
        assertTrue(color.greenRatio <= 0.2)
        assertEquals(AbstainReason.NONE, decideAbstention(confident("tungro"), color, thresholds))
    }

    @Test
    fun dryLeafIsDeadLeaf() {
        val color = stripes(100, 100, listOf(straw to 0.55, lesion to 0.2, green to 0.1, soil to 0.15))
        assertTrue(color.brownRatio > 0.5)
        assertTrue(color.greenRatio < 0.15)
        assertEquals(AbstainReason.DEAD_LEAF, decideAbstention(confident("blast", 0.92f), color, thresholds))
    }

    @Test
    fun dryLeafCalledTungroWithAlmostNoGreenIsDeadLeaf() {
        val color = stripes(100, 100, listOf(straw to 0.85, green to 0.05, soil to 0.1))
        assertEquals(AbstainReason.DEAD_LEAF, decideAbstention(confident("tungro", 0.95f), color, thresholds))
    }

    @Test
    fun tungroExceptionNeedsHighConfidence() {
        val color = LeafColorStats(0.15, 0.80, 0.05, 0.6)
        assertEquals(AbstainReason.NONE, decideAbstention(confident("tungro", 0.90f), color, thresholds))
        // Below thresholds.high (0.85) the exception does not apply => dead_leaf
        assertEquals(AbstainReason.DEAD_LEAF, decideAbstention(confident("tungro", 0.80f), color, thresholds))
    }
}
