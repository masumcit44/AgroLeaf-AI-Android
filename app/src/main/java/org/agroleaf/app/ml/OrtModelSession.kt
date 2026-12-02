package org.agroleaf.app.ml

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import android.content.Context
import java.nio.FloatBuffer

/**
 * [ModelSession] backed by one ONNX Runtime [OrtSession]. ORT sessions are safe for concurrent
 * `run` calls; [AgroLeafClassifier] guarantees [close] never overlaps a run.
 *
 * Input name and shape come from the session metadata (expected `input` [1, 3, 224, 224]);
 * outputs are looked up by name (`logits`, `cam`), falling back to output order.
 */
class OrtModelSession(
    private val env: OrtEnvironment,
    private val session: OrtSession,
) : ModelSession {

    val inputName: String = session.inputNames.firstOrNull() ?: DEFAULT_INPUT

    /** Declared input dims (-1 for dynamic), or null when the model does not declare a tensor input. */
    private val inputShape: LongArray? = (session.inputInfo[inputName]?.info as? TensorInfo)?.shape

    private val outputNames: List<String> = session.outputNames.toList()
    val logitsName: String = if (LOGITS in outputNames) LOGITS else outputNames.first()
    val camName: String? = when {
        CAM in outputNames -> CAM
        outputNames.size > 1 -> outputNames.first { it != logitsName }
        else -> null
    }

    override fun run(input: FloatArray, shape: LongArray): RawModelOutput {
        checkShape(shape)
        OnnxTensor.createTensor(env, FloatBuffer.wrap(input), shape).use { tensor ->
            session.run(mapOf(inputName to tensor)).use { result ->
                val logits = result.get(logitsName).orElse(null) as? OnnxTensor
                    ?: throw ClassifierException(
                        ClassifierException.Reason.BAD_OUTPUT,
                        "model returned no $logitsName tensor",
                    )
                val cam = camName?.let { result.get(it).orElse(null) as? OnnxTensor }
                return RawModelOutput(
                    logits = logits.floatBuffer.toArray(),
                    cam = cam?.floatBuffer?.toArray(),
                    camShape = cam?.info?.shape,
                )
            }
        }
    }

    private fun checkShape(shape: LongArray) {
        val declared = inputShape ?: return
        val ok = declared.size == shape.size &&
            declared.indices.all { declared[it] < 0 || declared[it] == shape[it] }
        if (!ok) {
            throw ClassifierException(
                ClassifierException.Reason.INVALID_INPUT,
                "input shape ${shape.contentToString()} does not match model input $inputName ${declared.contentToString()}",
            )
        }
    }

    override fun close() {
        session.close() // the OrtEnvironment is a process-wide singleton and stays open
    }

    companion object {
        const val DEFAULT_INPUT = "input"
        const val LOGITS = "logits"
        const val CAM = "cam"

        /** Loads the model from app assets into a new session. Expensive (~16 MB): create once. */
        fun fromAssets(context: Context, assetPath: String = ModelMeta.MODEL_ASSET): OrtModelSession {
            val bytes = context.assets.open(assetPath).use { it.readBytes() }
            val env = OrtEnvironment.getEnvironment()
            val session = OrtSession.SessionOptions().use { options -> env.createSession(bytes, options) }
            return OrtModelSession(env, session)
        }

        private fun FloatBuffer.toArray(): FloatArray {
            val b = duplicate()
            b.rewind()
            return FloatArray(b.remaining()).also { b.get(it) }
        }
    }
}
