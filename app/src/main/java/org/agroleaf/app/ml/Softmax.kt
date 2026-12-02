package org.agroleaf.app.ml

import kotlin.math.exp

/**
 * Numerically stable softmax with temperature scaling (port of `web/src/ai/softmax.ts`):
 * `p_i = exp(x_i / T - max) / sum_j exp(x_j / T - max)`.
 *
 * Works on raw logits or on log-probabilities (at `T = 1` the latter round-trip to the
 * original probabilities). Exponentials and the sum are computed in double precision, the
 * result is stored as Float, matching the reference's Float32Array behaviour.
 *
 * @param logits model outputs in [ModelMeta.classes] order.
 * @param temperature calibration temperature `T`, must be > 0.
 * @return a new array of probabilities summing to 1 (all zeros only for an empty input).
 * @throws IllegalArgumentException if [temperature] is not strictly positive.
 */
fun softmax(logits: FloatArray, temperature: Float = 1.0f): FloatArray {
    require(temperature > 0f) { "Temperature must be strictly positive" }

    val n = logits.size
    val probs = FloatArray(n)
    var max = Float.NEGATIVE_INFINITY
    for (i in 0 until n) {
        val v = logits[i] / temperature
        probs[i] = v
        if (v > max) max = v
    }

    var sum = 0.0
    for (i in 0 until n) {
        val e = exp(probs[i].toDouble() - max.toDouble()) // subtract in double, like the reference
        probs[i] = e.toFloat()
        sum += e
    }

    val invSum = if (sum > 0) 1.0 / sum else 0.0
    for (i in 0 until n) {
        probs[i] = (probs[i] * invSum).toFloat()
    }
    return probs
}
