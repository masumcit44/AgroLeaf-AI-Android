package org.agroleaf.app.ml

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Decision thresholds shipped with the model (see model_meta.json). Kept as Double, exactly the
 * JSON literal: the reference compares Float32 probabilities against float64 thresholds, so
 * probabilities are widened with `toDouble()` before every comparison.
 */
@Serializable
data class Thresholds(
    val high: Double,
    val medium: Double,
    val healthyHigh: Double,
    val notRice: Double,
)

/**
 * Contract of the bundled model `assets/model/agroleaf.onnx`.
 *
 * Source of truth: `assets/model/model_meta.json`, copied byte-for-byte from the reference
 * repository (web/public/model/model_meta.json). The class ORDER is part of the contract:
 * index i of the model output `logits` is `classes[i]`.
 */
@Serializable
data class ModelMeta(
    val version: String,
    val architecture: String = "",
    val trainedFromScratch: Boolean,
    val classes: List<String>,
    val inputSize: Int,
    val mean: List<Float>,
    val std: List<Float>,
    val temperature: Float,
    val thresholds: Thresholds,
    val camOutput: Boolean = false,
) {
    /** Index of the not-rice output. */
    val notRiceIndex: Int get() = classes.indexOf(NOT_RICE)

    /** The six rice classes (everything except not_rice), in model order. */
    val riceClasses: List<String> get() = classes.filter { it != NOT_RICE }

    /** Fails fast if the bundled metadata does not match what the app code was written for. */
    fun validate() {
        require(classes == EXPECTED_CLASSES) { "Unexpected class order: $classes" }
        require(inputSize == EXPECTED_INPUT_SIZE) { "Unexpected input size: $inputSize" }
        require(mean.size == 3 && std.size == 3) { "mean/std must have 3 values" }
        require(std.all { it > 0f }) { "std values must be > 0" }
        require(temperature > 0f) { "temperature must be > 0" }
        require(thresholds.medium <= thresholds.high) { "medium threshold must be <= high" }
    }

    companion object {
        const val NOT_RICE = "not_rice"
        const val META_ASSET = "model/model_meta.json"
        const val MODEL_ASSET = "model/agroleaf.onnx"
        const val REPORT_ASSET = "model/report.json"
        const val MODEL_SIZE_BYTES = 16_637_529L
        const val EXPECTED_INPUT_SIZE = 224
        val EXPECTED_CLASSES = listOf(
            "healthy", "blast", "brown_spot", "leaf_smut", "tungro", "sheath_blight", "not_rice",
        )

        private val json = Json { ignoreUnknownKeys = true }

        /** Parses and validates model_meta.json text. */
        fun parse(text: String): ModelMeta =
            json.decodeFromString(serializer(), text).also { it.validate() }

        /** Loads and validates the bundled metadata from app assets. */
        fun load(context: android.content.Context): ModelMeta =
            context.assets.open(META_ASSET).bufferedReader().use { parse(it.readText()) }
    }
}
