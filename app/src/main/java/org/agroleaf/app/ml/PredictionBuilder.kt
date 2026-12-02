package org.agroleaf.app.ml

import org.agroleaf.app.core.contracts.AbstainReason
import org.agroleaf.app.core.contracts.ClassScore
import org.agroleaf.app.core.contracts.Prediction
import org.agroleaf.app.core.contracts.Tier

/**
 * Turns calibrated probabilities into the contract [Prediction], mirroring steps 4-6 of
 * `analyze()` in `web/src/ai/engine.ts`. Pure logic, no ONNX.
 */
object PredictionBuilder {

    /** Same as the main overload, taking classes and thresholds from [meta]. */
    fun build(
        meta: ModelMeta,
        probabilities: FloatArray,
        color: LeafColorStats?,
        cam7x7: FloatArray?,
        inferenceMs: Long,
    ): Prediction = build(meta.classes, probabilities, meta.thresholds, color, cam7x7, inferenceMs)

    /**
     * @param classes class ids in model output order ([ModelMeta.classes]).
     * @param probabilities calibrated probabilities (output of [softmax]) in [classes] order.
     * @param color colour stats of the whole image; null skips abstention entirely, as engine.ts
     *   does when pixel extraction fails (then [Prediction.abstainReason] is NONE even for a NOT_RICE tier).
     * @param cam7x7 already normalised CAM of the top-1 class (see [camChannel], [normalizeCam]), or null.
     * @return [Prediction] whose top1/top2 are the best rice classes (not_rice is never top1/top2) and
     *   whose probabilities map holds every class. dead_leaf / unrelated_crop force [Tier.NOT_RICE];
     *   a not_rice abstention keeps the tier from [decideTier].
     * @throws IllegalArgumentException when sizes differ or there is no rice class.
     */
    fun build(
        classes: List<String>,
        probabilities: FloatArray,
        thresholds: Thresholds,
        color: LeafColorStats?,
        cam7x7: FloatArray?,
        inferenceMs: Long,
    ): Prediction {
        require(classes.size == probabilities.size) {
            "probabilities (${probabilities.size}) must match classes (${classes.size})"
        }
        val scores = classes.mapIndexed { i, id -> ClassScore(id, probabilities[i]) }
        // Rice classes sorted desc (stable), not_rice appended last, as in engine.ts `top`.
        val rice = scores.filter { it.classId != NOT_RICE_ID }.sortedByDescending { it.probability }
        require(rice.isNotEmpty()) { "model has no rice classes" }
        val top = rice + scores.filter { it.classId == NOT_RICE_ID }

        var tier = decideTier(top, thresholds)
        var reason = AbstainReason.NONE
        if (color != null) {
            val abstention = decideAbstention(top, color, thresholds)
            if (abstention == AbstainReason.DEAD_LEAF || abstention == AbstainReason.UNRELATED_CROP) {
                tier = Tier.NOT_RICE
                reason = abstention
            } else if (tier == Tier.NOT_RICE || abstention == AbstainReason.NOT_RICE) {
                reason = AbstainReason.NOT_RICE
            }
        }

        return Prediction(
            tier = tier,
            top1 = rice[0],
            top2 = rice.getOrNull(1),
            probabilities = scores.associate { it.classId to it.probability },
            abstainReason = reason,
            cam7x7 = cam7x7,
            inferenceMs = inferenceMs,
        )
    }

    /**
     * Channel [classIndex] of a CAM tensor laid out `[classes, h, w]`; an index < 0 falls back to
     * channel 0 (as engine.ts does for an unknown class).
     */
    fun camChannel(camData: FloatArray, classIndex: Int, channelArea: Int): FloatArray {
        val start = (if (classIndex >= 0) classIndex else 0) * channelArea
        return camData.copyOfRange(start, start + channelArea)
    }

    /** Min-max normalisation to 0..1; an all-equal map becomes zeros. */
    fun normalizeCam(channel: FloatArray): FloatArray {
        var lo = Float.POSITIVE_INFINITY
        var hi = Float.NEGATIVE_INFINITY
        for (v in channel) {
            if (v < lo) lo = v
            if (v > hi) hi = v
        }
        val out = FloatArray(channel.size)
        if (hi > lo) {
            val range = hi - lo
            for (i in channel.indices) out[i] = (channel[i] - lo) / range
        }
        return out
    }
}
