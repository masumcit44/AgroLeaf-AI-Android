package org.agroleaf.app.ml

import org.agroleaf.app.core.contracts.ClassScore
import org.agroleaf.app.core.contracts.Tier

/**
 * Confidence tier from calibrated probabilities (port of `web/src/ai/decideTier.ts`).
 *
 * Rules, in order:
 *  1. [Tier.NOT_RICE] when p(not_rice) >= [Thresholds.notRice];
 *  2. top-1 is taken among rice classes only (not_rice below its gate is ignored);
 *  3. a `healthy` top-1 needs [Thresholds.healthyHigh] for [Tier.HIGH], else [Tier.MEDIUM] if >= medium;
 *  4. any other top-1 >= [Thresholds.high] is [Tier.HIGH], >= [Thresholds.medium] is [Tier.MEDIUM];
 *  5. otherwise (or with no rice class at all) [Tier.LOW].
 *
 * @param probs calibrated probabilities, any order; ties keep the first entry.
 */
fun decideTier(probs: List<ClassScore>, thresholds: Thresholds): Tier {
    if (notRiceProbability(probs).toDouble() >= thresholds.notRice) return Tier.NOT_RICE

    val top1 = topRiceClass(probs) ?: return Tier.LOW
    val p = top1.probability.toDouble() // float64 comparison, as in the reference
    val highBar = if (top1.classId == HEALTHY_ID) thresholds.healthyHigh else thresholds.high
    return when {
        p >= highBar -> Tier.HIGH
        p >= thresholds.medium -> Tier.MEDIUM
        else -> Tier.LOW
    }
}

/** p(not_rice), or 0 when the model has no not_rice output. */
internal fun notRiceProbability(probs: List<ClassScore>): Float =
    probs.firstOrNull { it.classId == NOT_RICE_ID }?.probability ?: 0f

/** Highest-probability rice class (first one wins ties), or null when none is present. */
internal fun topRiceClass(probs: List<ClassScore>): ClassScore? {
    var best: ClassScore? = null
    for (p in probs) {
        if (p.classId == NOT_RICE_ID) continue
        if (best == null || p.probability > best.probability) best = p
    }
    return best
}
