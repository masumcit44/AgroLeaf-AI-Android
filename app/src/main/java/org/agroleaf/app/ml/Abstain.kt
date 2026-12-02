package org.agroleaf.app.ml

import org.agroleaf.app.core.contracts.AbstainReason
import org.agroleaf.app.core.contracts.ClassScore
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/** Where a region comes from: a single-leaf photo or a field-row crop (looser unrelated-crop bar). */
enum class AbstainContext { SINGLE, FIELD }

/** Normalised Shannon entropy (0..1) and top-1 minus top-2 margin over the rice classes. */
data class EntropyMargin(val entropy: Double, val margin: Double)

/**
 * Entropy and margin over the rice classes, excluding not_rice (port of `entropyAndMargin`
 * in `web/src/ai/abstain.ts`). No rice class -> (0, 1); all-zero mass -> (1, 0); a single
 * rice class -> margin equals its probability.
 */
fun entropyAndMargin(probs: List<ClassScore>): EntropyMargin {
    val disease = probs.filter { it.classId != NOT_RICE_ID }
        .map { it.probability.toDouble() }
        .sortedDescending()
    if (disease.isEmpty()) return EntropyMargin(0.0, 1.0)

    val margin = if (disease.size >= 2) max(0.0, disease[0] - disease[1]) else disease[0]
    val total = disease.sumOf { max(0.0, it) }
    if (total <= 0) return EntropyMargin(1.0, 0.0)

    var h = 0.0
    for (p in disease) {
        val q = max(0.0, p) / total
        if (q > ENTROPY_EPS) h -= q * ln(q)
    }
    val k = disease.size
    val maxH = if (k > 1) ln(k.toDouble()) else 1.0
    val norm = if (maxH > 0) min(1.0, max(0.0, h / maxH)) else 0.0
    return EntropyMargin(norm, margin)
}

private const val ENTROPY_EPS = 1e-9

/**
 * Honest abstention for one leaf region (port of `decideAbstention` in `web/src/ai/abstain.ts`,
 * spec `docs/specs/C2_abstention.md`). Strict priority order:
 *  1. [AbstainReason.NOT_RICE] if p(not_rice) >= [Thresholds.notRice];
 *  2. [AbstainReason.DEAD_LEAF] if brown >= 0.45 and green <= 0.20, unless the top rice class is
 *     tungro with p >= [Thresholds.high] and green >= 0.12 (yellowed tungro exception);
 *  3. with green >= 0.12, [AbstainReason.UNRELATED_CROP] on a soft not_rice score or a flat
 *     distribution (field thresholds for [AbstainContext.FIELD]); [AbstainReason.NOT_RICE] instead
 *     when grey >= 0.35;
 *  4. [AbstainReason.NOT_RICE] if green < 0.12 (no leaf);
 *  5. [AbstainReason.NONE] (the reference's `null`): a rice leaf fit for diagnosis.
 */
fun decideAbstention(
    probs: List<ClassScore>,
    color: LeafColorStats,
    thresholds: Thresholds,
    context: AbstainContext = AbstainContext.SINGLE,
): AbstainReason {
    val notRice = notRiceProbability(probs)
    if (notRice.toDouble() >= thresholds.notRice) return AbstainReason.NOT_RICE

    if (isDeadLeaf(probs, color, thresholds)) return AbstainReason.DEAD_LEAF

    if (color.greenRatio >= AbstainThresholds.MIN_GREEN_FOR_LEAF) {
        if (isUnrelated(notRice.toDouble(), entropyAndMargin(probs), context)) {
            return if (color.greyRatio >= AbstainThresholds.BACKGROUND_GREY_MIN) {
                AbstainReason.NOT_RICE
            } else {
                AbstainReason.UNRELATED_CROP
            }
        }
        return AbstainReason.NONE
    }
    return AbstainReason.NOT_RICE
}

private fun isDeadLeaf(probs: List<ClassScore>, color: LeafColorStats, thresholds: Thresholds): Boolean {
    val top = topRiceClass(probs)
    val yellowedTungro = top != null &&
        top.classId == TUNGRO_ID &&
        top.probability.toDouble() >= thresholds.high &&
        color.greenRatio >= AbstainThresholds.TUNGRO_KEEPS_GREEN_MIN
    return !yellowedTungro &&
        color.brownRatio >= AbstainThresholds.DEAD_BROWN_MIN &&
        color.greenRatio <= AbstainThresholds.DEAD_GREEN_MAX
}

private fun isUnrelated(notRice: Double, em: EntropyMargin, context: AbstainContext): Boolean =
    when (context) {
        AbstainContext.FIELD ->
            notRice >= AbstainThresholds.FIELD_UNRELATED_NOT_RICE ||
                (em.entropy >= AbstainThresholds.FIELD_ENTROPY_MIN && em.margin <= AbstainThresholds.FIELD_MARGIN_MAX)
        AbstainContext.SINGLE ->
            notRice >= AbstainThresholds.UNRELATED_NOT_RICE_SOFT ||
                (em.entropy >= AbstainThresholds.UNRELATED_ENTROPY_MIN &&
                    em.margin <= AbstainThresholds.UNRELATED_MARGIN_MAX)
    }
