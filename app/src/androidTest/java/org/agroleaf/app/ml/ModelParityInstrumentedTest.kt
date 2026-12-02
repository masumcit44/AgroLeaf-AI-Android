package org.agroleaf.app.ml

import android.graphics.Bitmap
import android.util.Base64
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.exp

/**
 * M6 parity on device: the bundled agroleaf.onnx run through ONNX Runtime Android gives the same
 * outputs as Python onnxruntime (fixture: androidTest/assets/fixtures/model_parity.json, inputs
 * already preprocessed by Python). Port of web/src/ai/model.parity.test.ts.
 */
@RunWith(AndroidJUnit4::class)
class ModelParityInstrumentedTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val appContext = instrumentation.targetContext
    private lateinit var meta: ModelMeta
    private lateinit var session: OrtModelSession

    @Before
    fun setUp() {
        meta = ModelMeta.load(appContext)
        session = OrtModelSession.fromAssets(appContext, ModelMeta.MODEL_ASSET)
    }

    @After
    fun tearDown() {
        session.close()
    }

    private fun f32(b64: String): FloatArray {
        val buf = ByteBuffer.wrap(Base64.decode(b64, Base64.DEFAULT)).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
        return FloatArray(buf.remaining()).also { buf.get(it) }
    }

    private fun probs(v: FloatArray): DoubleArray {
        val m = v.maxOf { it.toDouble() }
        val e = v.map { exp(it - m) }
        val s = e.sum()
        return e.map { it / s }.toDoubleArray()
    }

    @Test
    fun sessionExposesTheExpectedNames() {
        assertEquals("input", session.inputName)
        assertEquals("logits", session.logitsName)
        assertEquals("cam", session.camName)
    }

    @Test
    fun everyFixtureCaseMatchesPythonOnnxRuntime() {
        val text = instrumentation.context.assets.open("fixtures/model_parity.json").bufferedReader().use { it.readText() }
        val fixture = JSONObject(text)
        val atol = fixture.getDouble("atol")
        val cases = fixture.getJSONArray("cases")
        assertTrue(cases.length() > 0)
        val s = meta.inputSize.toLong()

        for (i in 0 until cases.length()) {
            val c = cases.getJSONObject(i)
            val name = c.getString("name")
            val input = f32(c.getString("input"))
            assertEquals(name, 3 * meta.inputSize * meta.inputSize, input.size)
            val expectedJson = c.getJSONArray("logits")
            val expected = FloatArray(expectedJson.length()) { expectedJson.getDouble(it).toFloat() }

            val out = session.run(input, longArrayOf(1, 3, s, s))
            assertEquals(name, meta.classes.size, out.logits.size)

            // Logits are log-probabilities; log() of p ~ 1e-6 amplifies harmless float noise, so raw
            // logits are held to atol for every non-negligible class and probabilities for all.
            val pDevice = probs(out.logits)
            val pPython = probs(expected)
            for (k in expected.indices) {
                assertTrue("$name prob $k: ${pDevice[k]} vs ${pPython[k]}", abs(pDevice[k] - pPython[k]) <= atol)
                if (pPython[k] >= 1e-3) {
                    assertEquals("$name logit $k", expected[k], out.logits[k], atol.toFloat())
                }
            }
            assertEquals(
                "$name top-1",
                pPython.indices.maxByOrNull { pPython[it] },
                pDevice.indices.maxByOrNull { pDevice[it] },
            )

            assertNotNull(name, out.cam)
            assertArrayEquals(name, longArrayOf(1, meta.classes.size.toLong(), 7, 7), out.camShape)
            if (c.has("camSum")) {
                val camSum = out.cam!!.sumOf { it.toDouble() }
                val expectedSum = c.getDouble("camSum")
                assertEquals("$name camSum", expectedSum, camSum, 1e-3 * maxOf(1.0, abs(expectedSum)))
            }
        }
    }

    @Test
    fun classifierRunsEndToEndOnABitmap() = runBlocking {
        val classifier = AgroLeafClassifier(appContext)
        try {
            val bitmap = Bitmap.createBitmap(320, 240, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF2E8B57.toInt()) }
            val pred = classifier.classify(bitmap)
            assertEquals(meta.classes.toSet(), pred.probabilities.keys)
            assertEquals(1.0, pred.probabilities.values.sumOf { it.toDouble() }, 1e-4)
            assertTrue(pred.top1.classId != ModelMeta.NOT_RICE)
            assertEquals(49, pred.cam7x7?.size)
            assertTrue(pred.cam7x7!!.all { it in 0f..1f })
            assertTrue(pred.inferenceMs >= 0)
        } finally {
            classifier.close()
        }
    }
}
