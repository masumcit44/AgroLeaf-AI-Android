package org.agroleaf.app.ml

import android.content.Context
import android.graphics.Bitmap
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.agroleaf.app.core.contracts.Classifier
import org.agroleaf.app.core.contracts.Prediction
import java.io.Closeable
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

/**
 * On-device classifier for the bundled `agroleaf.onnx` (port of `analyze()` in web/src/ai/engine.ts).
 *
 * Pipeline: upright bitmap -> [preprocess] (Pillow-exact, NCHW [1, 3, S, S]) -> model ->
 * `logits` (log-probabilities) -> [softmax] at the meta temperature -> [decideTier] ->
 * [computeColorStats] + [decideAbstention] -> [PredictionBuilder], with the min-max normalised
 * CAM of the top rice class and the measured wall time of the whole pipeline.
 *
 * The model metadata and session are created lazily on first use, once, and reused by every call
 * (thread-safe; a failed load is retried on the next call). All work runs on [dispatcher].
 * Failures throw [ClassifierException]; there is never a default or fake prediction.
 */
class AgroLeafClassifier internal constructor(
    private val loadMeta: () -> ModelMeta,
    private val sessionFactory: (ModelMeta) -> ModelSession,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val nanoTime: () -> Long = System::nanoTime,
) : Classifier, Closeable {

    /** Production classifier reading `model/model_meta.json` and `model/agroleaf.onnx` from app assets. */
    constructor(context: Context) : this(
        loadMeta = appMetaLoader(context.applicationContext ?: context),
        sessionFactory = appSessionFactory(context.applicationContext ?: context),
    )

    private val lock = ReentrantReadWriteLock()
    private var meta: ModelMeta? = null
    private var session: ModelSession? = null
    private var closed = false

    /** [bitmap] must already be upright (see [ExifRotation]); use the overload to pass an EXIF orientation. */
    override suspend fun classify(bitmap: Bitmap): Prediction =
        classify(bitmap, ExifInterface.ORIENTATION_NORMAL)

    /** Applies the EXIF [exifOrientation] (see [ExifRotation.readOrientation]) before classifying. */
    suspend fun classify(bitmap: Bitmap, exifOrientation: Int): Prediction = withContext(dispatcher) {
        val start = nanoTime()
        val upright: Bitmap
        val pixels: IntArray
        try {
            check(!bitmap.isRecycled) { "bitmap is recycled" }
            upright = ExifRotation.upright(bitmap, exifOrientation)
            pixels = IntArray(upright.width * upright.height)
            upright.getPixels(pixels, 0, upright.width, 0, 0, upright.width, upright.height)
        } catch (e: Exception) {
            throw ClassifierException(ClassifierException.Reason.INVALID_INPUT, "cannot read bitmap: ${e.message}", e)
        }
        classifyBlocking(pixels, upright.width, upright.height, start)
            .also { if (upright !== bitmap) upright.recycle() } // free the rotated copy
    }

    /** Classifies upright packed ARGB pixels (row-major, as from `Bitmap.getPixels`). */
    suspend fun classifyPixels(argb: IntArray, width: Int, height: Int): Prediction = withContext(dispatcher) {
        classifyBlocking(argb, width, height, nanoTime())
    }

    private fun classifyBlocking(argb: IntArray, width: Int, height: Int, start: Long): Prediction {
        if (width <= 0 || height <= 0 || argb.size < width.toLong() * height) {
            throw ClassifierException(
                ClassifierException.Reason.INVALID_INPUT,
                "invalid image ${width}x$height with ${argb.size} pixels",
            )
        }
        ensureLoaded()
        return lock.read {
            if (closed) throw closedException()
            val meta = checkNotNull(meta)
            val session = checkNotNull(session)

            val input = try {
                preprocess(argb, width, height, meta)
            } catch (e: IllegalArgumentException) {
                throw ClassifierException(ClassifierException.Reason.INVALID_INPUT, "preprocess failed: ${e.message}", e)
            }
            val shape = longArrayOf(1, 3, meta.inputSize.toLong(), meta.inputSize.toLong())

            val raw = try {
                session.run(input, shape)
            } catch (e: ClassifierException) {
                throw e
            } catch (e: Exception) {
                throw ClassifierException(ClassifierException.Reason.INFERENCE_FAILED, "inference failed: ${e.message}", e)
            }

            val probs = decodeProbabilities(raw.logits, meta.classes, meta.temperature)
            val top1 = topRiceClassId(probs, meta.classes)
            val camData = raw.cam
            val cam = if (camData != null) {
                val camShape = raw.camShape
                    ?: throw ClassifierException(ClassifierException.Reason.BAD_OUTPUT, "cam output without a shape")
                decodeCam(camData, camShape, meta.classes, top1)
            } else {
                null
            }
            val color = computeColorStats(argb, width, height)
            val elapsedMs = maxOf(0L, (nanoTime() - start) / NANOS_PER_MS)
            try {
                PredictionBuilder.build(meta, probs, color, cam, elapsedMs)
            } catch (e: IllegalArgumentException) {
                throw ClassifierException(ClassifierException.Reason.BAD_OUTPUT, "cannot build prediction: ${e.message}", e)
            }
        }
    }

    /** Creates metadata + session once; concurrent first calls wait for a single load. */
    private fun ensureLoaded() {
        lock.read {
            if (closed) throw closedException()
            if (session != null) return
        }
        lock.write {
            if (closed) throw closedException()
            if (session != null) return
            val loadedMeta = try {
                meta ?: loadMeta()
            } catch (e: Exception) {
                throw ClassifierException(
                    ClassifierException.Reason.MODEL_LOAD_FAILED,
                    "cannot load model metadata: ${e.message}",
                    e,
                )
            }
            meta = loadedMeta
            session = try {
                sessionFactory(loadedMeta)
            } catch (e: Exception) {
                throw ClassifierException(ClassifierException.Reason.MODEL_LOAD_FAILED, "cannot load model: ${e.message}", e)
            } catch (e: LinkageError) { // native library missing or incompatible
                throw ClassifierException(
                    ClassifierException.Reason.MODEL_LOAD_FAILED,
                    "cannot load ONNX Runtime: ${e.message}",
                    e,
                )
            }
        }
    }

    /** Releases the model session. Idempotent; later calls throw [ClassifierException.Reason.CLOSED]. */
    override fun close() {
        lock.write {
            if (closed) return
            closed = true
            session?.close()
            session = null
        }
    }

    private fun closedException() =
        ClassifierException(ClassifierException.Reason.CLOSED, "classifier is closed")

    private companion object {
        const val NANOS_PER_MS = 1_000_000L

        fun appMetaLoader(context: Context): () -> ModelMeta = { ModelMeta.load(context) }

        fun appSessionFactory(context: Context): (ModelMeta) -> ModelSession =
            { OrtModelSession.fromAssets(context, ModelMeta.MODEL_ASSET) }
    }
}
