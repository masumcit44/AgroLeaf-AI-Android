package org.agroleaf.app.ml

import java.io.Closeable

/**
 * The model runtime behind [AgroLeafClassifier], kept as a small interface so the pipeline is
 * unit-testable without the native ONNX Runtime. Production implementation: [OrtModelSession].
 *
 * Implementations must allow concurrent [run] calls; [close] is only called when no run is active.
 */
interface ModelSession : Closeable {
    /**
     * Runs the model on one NCHW float tensor.
     *
     * @param input flat tensor data, length = product of [shape].
     * @param shape `[1, 3, S, S]`.
     */
    fun run(input: FloatArray, shape: LongArray): RawModelOutput
}

/**
 * Model outputs as ONNX Runtime returns them, flattened row-major.
 *
 * @property logits `logits` [1, C]: already log-probabilities, in [ModelMeta.classes] order.
 * @property cam `cam` [1, C, H, W] class activation maps, or null when the model has no CAM output.
 * @property camShape dims of [cam], or null with it.
 */
class RawModelOutput(
    val logits: FloatArray,
    val cam: FloatArray?,
    val camShape: LongArray?,
)
