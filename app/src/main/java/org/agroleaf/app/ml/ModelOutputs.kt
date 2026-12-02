package org.agroleaf.app.ml

/*
 * Decoding of raw model outputs (step 3 and 6 of `analyze()` in web/src/ai/engine.ts).
 * Pure functions; contract violations throw ClassifierException(BAD_OUTPUT).
 */

private fun badOutput(message: String): Nothing =
    throw ClassifierException(ClassifierException.Reason.BAD_OUTPUT, message)

/**
 * Validates the `logits` output and turns it into calibrated probabilities with
 * [softmax] at [temperature] (the model emits log-probabilities, so T = 1 recovers them).
 *
 * @throws ClassifierException BAD_OUTPUT when the count differs from [classes] or a value is NaN/Inf.
 */
fun decodeProbabilities(logits: FloatArray, classes: List<String>, temperature: Float): FloatArray {
    if (logits.size != classes.size) badOutput("logits has ${logits.size} values, model has ${classes.size} classes")
    for (i in logits.indices) {
        if (!logits[i].isFinite()) badOutput("logit $i (${classes[i]}) is ${logits[i]}")
    }
    val probs = softmax(logits, temperature)
    if (probs.any { !it.isFinite() }) badOutput("softmax produced non-finite probabilities")
    return probs
}

/**
 * Id of the most probable rice class (not_rice excluded, first wins ties) — the top-1 of the
 * prediction and the class whose CAM is shown.
 */
fun topRiceClassId(probabilities: FloatArray, classes: List<String>): String {
    var best = -1
    for (i in classes.indices) {
        if (classes[i] == NOT_RICE_ID) continue
        if (best < 0 || probabilities[i] > probabilities[best]) best = i
    }
    if (best < 0) badOutput("model has no rice classes")
    return classes[best]
}

/** CAM channel for [top1ClassId]: its index in model order, or 0 for an unknown class (as engine.ts). */
fun camChannelFor(top1ClassId: String, classes: List<String>): Int =
    classes.indexOf(top1ClassId).let { if (it >= 0) it else 0 }

/**
 * Validates `cam` [1, C, H, W] and returns the min-max normalised H*W map of the channel of
 * [top1ClassId] (see [camChannelFor], [PredictionBuilder.normalizeCam]).
 *
 * @throws ClassifierException BAD_OUTPUT when the shape is not [1, classes.size, H, W] or the data
 *   length does not match it.
 */
fun decodeCam(cam: FloatArray, camShape: LongArray, classes: List<String>, top1ClassId: String): FloatArray {
    if (camShape.size != 4 || camShape[0] != 1L || camShape[1] != classes.size.toLong() ||
        camShape[2] <= 0 || camShape[3] <= 0
    ) {
        badOutput("cam shape ${camShape.contentToString()} is not [1, ${classes.size}, H, W]")
    }
    val area = (camShape[2] * camShape[3]).toInt()
    if (cam.size.toLong() != classes.size.toLong() * area) {
        badOutput("cam has ${cam.size} values, shape ${camShape.contentToString()} needs ${classes.size * area}")
    }
    val channel = PredictionBuilder.camChannel(cam, camChannelFor(top1ClassId, classes), area)
    if (channel.any { !it.isFinite() }) badOutput("cam channel of $top1ClassId has non-finite values")
    return PredictionBuilder.normalizeCam(channel)
}
