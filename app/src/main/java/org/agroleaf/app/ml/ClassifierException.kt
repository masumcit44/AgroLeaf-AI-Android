package org.agroleaf.app.ml

/**
 * Typed failure of [AgroLeafClassifier]. The classifier never answers with a default or fake
 * prediction: every failure surfaces as this exception, with the original error as [cause].
 */
class ClassifierException(
    val reason: Reason,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {

    enum class Reason {
        /** model_meta.json or agroleaf.onnx could not be read, parsed or loaded by ONNX Runtime. */
        MODEL_LOAD_FAILED,

        /** The image cannot be classified (empty, recycled, too small a pixel buffer, ...). */
        INVALID_INPUT,

        /** ONNX Runtime failed while running the model. */
        INFERENCE_FAILED,

        /** The model ran but its outputs do not match the contract (count, shape, NaN/Inf). */
        BAD_OUTPUT,

        /** [AgroLeafClassifier.close] was called. */
        CLOSED,
    }
}
