package org.agroleaf.app.ml

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.agroleaf.app.core.contracts.AbstainReason
import org.agroleaf.app.core.contracts.Tier
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.ln

/** APP-ML-003 part 2: the classifier pipeline around an abstract model session (no native ORT). */
class AgroLeafClassifierTest {

    private val meta = ModelMeta(
        version = "test", trainedFromScratch = true, classes = ModelMeta.EXPECTED_CLASSES, inputSize = 224,
        mean = listOf(0.485f, 0.456f, 0.406f), std = listOf(0.229f, 0.224f, 0.225f), temperature = 1.0f,
        thresholds = Thresholds(high = 0.65, medium = 0.57, healthyHigh = 0.72, notRice = 0.9471), camOutput = true,
    )

    private val size = 256
    private val greenLeaf = IntArray(size * size) { 0xFF2E8B57.toInt() } // sea green
    private val brownLeaf = IntArray(size * size) { 0xFF8B5A2B.toInt() } // dry brown

    /** healthy, blast, brown_spot, leaf_smut, tungro, sheath_blight, not_rice */
    private val confidentBlast = floatArrayOf(0.05f, 0.80f, 0.06f, 0.03f, 0.02f, 0.03f, 0.01f)
    private val notRice = floatArrayOf(0.005f, 0.01f, 0.02f, 0.005f, 0.005f, 0.005f, 0.95f)

    private fun logProbs(p: FloatArray) = FloatArray(p.size) { ln(p[it].toDouble()).toFloat() }

    /** cam [1, C, 7, 7]: channel c holds c*100 + position. */
    private fun cam(channels: Int) = FloatArray(channels * 49) { (it / 49) * 100f + (it % 49) }

    private class FakeSession(
        var output: () -> RawModelOutput,
    ) : ModelSession {
        val runs = AtomicInteger()
        var closed = false
        var lastShape: LongArray? = null
        var lastInputSize = -1
        var lastThread: String? = null

        override fun run(input: FloatArray, shape: LongArray): RawModelOutput {
            runs.incrementAndGet()
            lastShape = shape
            lastInputSize = input.size
            lastThread = Thread.currentThread().name
            return output()
        }

        override fun close() {
            closed = true
        }
    }

    private fun outputs(probs: FloatArray, channels: Int = probs.size, withCam: Boolean = true) = RawModelOutput(
        logits = logProbs(probs),
        cam = if (withCam) cam(channels) else null,
        camShape = if (withCam) longArrayOf(1, channels.toLong(), 7, 7) else null,
    )

    private fun classifier(
        session: FakeSession,
        modelMeta: ModelMeta = meta,
        factoryCalls: AtomicInteger = AtomicInteger(),
        clockStepNanos: Long = 5_000_000L,
    ): AgroLeafClassifier {
        var now = 0L
        return AgroLeafClassifier(
            loadMeta = { modelMeta },
            sessionFactory = { factoryCalls.incrementAndGet(); session },
            dispatcher = Dispatchers.Default,
            nanoTime = { now.also { now += clockStepNanos } },
        )
    }

    private fun expectReason(reason: ClassifierException.Reason, block: suspend () -> Unit): ClassifierException {
        try {
            runBlocking { block() }
        } catch (e: ClassifierException) {
            assertEquals(reason, e.reason)
            return e
        }
        fail("expected ClassifierException($reason)")
        throw AssertionError()
    }

    @Test
    fun confidentDiseaseOnGreenLeaf() = runBlocking<Unit> {
        val session = FakeSession { outputs(confidentBlast) }
        val pred = classifier(session).classifyPixels(greenLeaf, size, size)

        assertEquals(Tier.HIGH, pred.tier)
        assertEquals("blast", pred.top1.classId)
        assertEquals(0.80f, pred.top1.probability, 1e-5f)
        assertEquals("brown_spot", pred.top2?.classId)
        assertEquals(AbstainReason.NONE, pred.abstainReason)
        assertEquals(7, pred.probabilities.size)
        // CAM = channel 1 (blast), min-max normalised over its 7x7 grid
        val expectedCam = FloatArray(49) { it / 48f }
        assertArrayEquals(expectedCam, pred.cam7x7, 1e-6f)
    }

    @Test
    fun inferenceTimeIsMeasured() = runBlocking<Unit> {
        val session = FakeSession { outputs(confidentBlast) }
        val pred = classifier(session, clockStepNanos = 7_000_000L).classifyPixels(greenLeaf, size, size)
        assertEquals(7L, pred.inferenceMs)
    }

    @Test
    fun feedsNchwTensorWithMetaShape() = runBlocking<Unit> {
        val session = FakeSession { outputs(confidentBlast) }
        classifier(session).classifyPixels(greenLeaf, size, size)
        assertArrayEquals(longArrayOf(1, 3, 224, 224), session.lastShape)
        assertEquals(3 * 224 * 224, session.lastInputSize)
    }

    @Test
    fun runsOnTheGivenDispatcher() {
        val executor = Executors.newSingleThreadExecutor { r -> Thread(r, "ml-worker") }
        try {
            val session = FakeSession { outputs(confidentBlast) }
            val c = AgroLeafClassifier({ meta }, { session }, executor.asCoroutineDispatcher())
            runBlocking { c.classifyPixels(greenLeaf, size, size) }
            assertTrue(session.lastThread.orEmpty().startsWith("ml-worker"))
        } finally {
            executor.shutdown()
        }
    }

    @Test
    fun notRiceKeepsCamOfTopRiceClass() = runBlocking<Unit> {
        val session = FakeSession { outputs(notRice) }
        val pred = classifier(session).classifyPixels(greenLeaf, size, size)
        assertEquals(Tier.NOT_RICE, pred.tier)
        assertEquals(AbstainReason.NOT_RICE, pred.abstainReason)
        assertEquals("brown_spot", pred.top1.classId)
        // channel 2 (brown_spot), not channel 6 (not_rice): same ramp so same normalised values,
        // so check the selection through decodeCam directly as well.
        assertNotNull(pred.cam7x7)
        assertEquals(2, camChannelFor(pred.top1.classId, meta.classes))
    }

    @Test
    fun colourStatsComeFromThePixels() = runBlocking<Unit> {
        val session = FakeSession { outputs(confidentBlast) }
        val pred = classifier(session).classifyPixels(brownLeaf, size, size)
        assertEquals(Tier.NOT_RICE, pred.tier)
        assertEquals(AbstainReason.DEAD_LEAF, pred.abstainReason)
    }

    @Test
    fun missingCamGivesNullHeatmapNotAFakeOne() = runBlocking<Unit> {
        val session = FakeSession { outputs(confidentBlast, withCam = false) }
        val pred = classifier(session).classifyPixels(greenLeaf, size, size)
        assertNull(pred.cam7x7)
        assertEquals("blast", pred.top1.classId)
    }

    @Test
    fun sixClassModelWithoutNotRice() = runBlocking<Unit> {
        val six = meta.copy(classes = ModelMeta.EXPECTED_CLASSES.dropLast(1))
        val probs = floatArrayOf(0.02f, 0.03f, 0.03f, 0.02f, 0.88f, 0.02f)
        val session = FakeSession { outputs(probs) }
        val pred = classifier(session, modelMeta = six).classifyPixels(greenLeaf, size, size)
        assertEquals(Tier.HIGH, pred.tier)
        assertEquals("tungro", pred.top1.classId)
        assertFalse(pred.probabilities.containsKey("not_rice"))
        assertArrayEquals(FloatArray(49) { it / 48f }, pred.cam7x7, 1e-6f)
    }

    @Test
    fun sessionIsCreatedOnceAndReused() = runBlocking<Unit> {
        val calls = AtomicInteger()
        val session = FakeSession { outputs(confidentBlast) }
        val c = classifier(session, factoryCalls = calls)
        repeat(3) { c.classifyPixels(greenLeaf, size, size) }
        assertEquals(1, calls.get())
        assertEquals(3, session.runs.get())
    }

    @Test
    fun concurrentCallsShareOneSession() = runBlocking<Unit> {
        val calls = AtomicInteger()
        val session = FakeSession { outputs(confidentBlast) }
        val c = classifier(session, factoryCalls = calls)
        val results = (1..8).map { async(Dispatchers.Default) { c.classifyPixels(greenLeaf, size, size) } }.awaitAll()
        assertEquals(8, results.size)
        assertTrue(results.all { it.top1.classId == "blast" })
        assertEquals(1, calls.get())
    }

    @Test
    fun sessionRunFailureIsInferenceFailed() {
        val boom = IllegalStateException("ort exploded")
        val session = FakeSession { throw boom }
        val e = expectReason(ClassifierException.Reason.INFERENCE_FAILED) {
            classifier(session).classifyPixels(greenLeaf, size, size)
        }
        assertSame(boom, e.cause)
    }

    @Test
    fun badLogitsAreBadOutput() {
        val session = FakeSession { RawModelOutput(FloatArray(3), null, null) }
        expectReason(ClassifierException.Reason.BAD_OUTPUT) {
            classifier(session).classifyPixels(greenLeaf, size, size)
        }
    }

    @Test
    fun malformedCamIsBadOutput() {
        val session = FakeSession { RawModelOutput(logProbs(confidentBlast), FloatArray(10), longArrayOf(1, 7, 7, 7)) }
        expectReason(ClassifierException.Reason.BAD_OUTPUT) {
            classifier(session).classifyPixels(greenLeaf, size, size)
        }
    }

    @Test
    fun invalidImageIsInvalidInput() {
        val session = FakeSession { outputs(confidentBlast) }
        val c = classifier(session)
        expectReason(ClassifierException.Reason.INVALID_INPUT) { c.classifyPixels(IntArray(0), 0, 0) }
        expectReason(ClassifierException.Reason.INVALID_INPUT) { c.classifyPixels(IntArray(10), size, size) }
        assertEquals(0, session.runs.get())
    }

    @Test
    fun metaLoadFailureIsModelLoadFailed() {
        val c = AgroLeafClassifier({ throw IllegalStateException("no asset") }, { FakeSession { outputs(confidentBlast) } })
        expectReason(ClassifierException.Reason.MODEL_LOAD_FAILED) { c.classifyPixels(greenLeaf, size, size) }
    }

    @Test
    fun sessionFactoryFailureIsModelLoadFailedAndRetried() = runBlocking<Unit> {
        val attempts = AtomicInteger()
        val session = FakeSession { outputs(confidentBlast) }
        val c = AgroLeafClassifier({ meta }, {
            if (attempts.incrementAndGet() == 1) throw RuntimeException("bad model bytes")
            session
        })
        expectReason(ClassifierException.Reason.MODEL_LOAD_FAILED) { c.classifyPixels(greenLeaf, size, size) }
        assertEquals("blast", c.classifyPixels(greenLeaf, size, size).top1.classId)
        assertEquals(2, attempts.get())
    }

    @Test
    fun closeReleasesSessionAndRejectsLaterCalls() = runBlocking<Unit> {
        val session = FakeSession { outputs(confidentBlast) }
        val c = classifier(session)
        c.classifyPixels(greenLeaf, size, size)
        c.close()
        assertTrue(session.closed)
        c.close() // idempotent
        expectReason(ClassifierException.Reason.CLOSED) { c.classifyPixels(greenLeaf, size, size) }
    }

    @Test
    fun closeBeforeFirstUseNeverLoadsTheModel() {
        val calls = AtomicInteger()
        val c = classifier(FakeSession { outputs(confidentBlast) }, factoryCalls = calls)
        c.close()
        expectReason(ClassifierException.Reason.CLOSED) { c.classifyPixels(greenLeaf, size, size) }
        assertEquals(0, calls.get())
    }
}
