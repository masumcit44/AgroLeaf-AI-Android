package org.agroleaf.app.ml

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Base64
import kotlin.math.abs

/**
 * APP-ML-002-R1: the Kotlin preprocessor reproduces the Python/Pillow reference
 * (ml/agroleaf_ml/preprocess.py) on the shared parity fixtures.
 */
class PreprocessorParityTest {

    private val meta = ModelMeta.parse(File("src/main/assets/model/model_meta.json").readText())
    private val size = meta.inputSize
    private val plane = size * size

    private fun fixture(name: String) =
        Json.parseToJsonElement(File("src/test/resources/fixtures/$name").readText()).jsonObject

    private fun argb(r: Int, g: Int, b: Int, a: Int = 255): Int =
        (a shl 24) or (r shl 16) or (g shl 8) or b

    private fun solid(width: Int, height: Int, r: Int, g: Int, b: Int, a: Int = 255) =
        IntArray(width * height) { argb(r, g, b, a) }

    /** Same deterministic pattern used to generate the inline Pillow references below. */
    private fun pattern(width: Int, height: Int) = IntArray(width * height) { i ->
        val x = i % width
        val y = i / width
        argb((x * 37 + y * 11) % 256, (x * x + 3 * y) % 256, (x * y * 7 + 13) % 256)
    }

    private fun norm(u8: Int, c: Int): Float = (u8 / 255f - meta.mean[c]) / meta.std[c]

    // ---- fixture parity ------------------------------------------------------------------

    @Test
    fun matchesPythonPillowFixture() {
        val fx = fixture("preprocess.python.json")
        val width = fx["width"]!!.jsonPrimitive.int
        val height = fx["height"]!!.jsonPrimitive.int
        val rgba = Base64.getDecoder().decode(fx["pixels"]!!.jsonPrimitive.content)
        assertEquals(width * height * 4, rgba.size)
        val pixels = IntArray(width * height) { i ->
            val o = i * 4
            argb(
                rgba[o].toInt() and 0xFF,
                rgba[o + 1].toInt() and 0xFF,
                rgba[o + 2].toInt() and 0xFF,
                rgba[o + 3].toInt() and 0xFF,
            )
        }
        val out = preprocess(pixels, width, height, meta)
        val samples = fx["samples"]!!.jsonArray
        assertEquals(200, samples.size)
        var maxErr = 0f
        for (s in samples) {
            val idx = s.jsonObject["index"]!!.jsonPrimitive.int
            val expected = s.jsonObject["expected"]!!.jsonPrimitive.float
            val err = abs(out[idx] - expected)
            maxErr = maxOf(maxErr, err)
            assertEquals("index $idx", expected, out[idx], TOL)
        }
        println("preprocess.python.json max abs error = $maxErr")
    }

    @Test
    fun matchesSolidColourSampleFixture() {
        val fx = fixture("preprocess.sample.json")
        val width = fx["width"]!!.jsonPrimitive.int
        val height = fx["height"]!!.jsonPrimitive.int
        val color = fx["color"]!!.jsonArray.map { it.jsonPrimitive.int }
        val expected = fx["expectedPerChannel"]!!.jsonArray.map { it.jsonPrimitive.float }
        assertEquals(size, fx["inputSize"]!!.jsonPrimitive.int)
        assertEquals(meta.mean, fx["mean"]!!.jsonArray.map { it.jsonPrimitive.float })
        assertEquals(meta.std, fx["std"]!!.jsonArray.map { it.jsonPrimitive.float })

        val out = preprocess(solid(width, height, color[0], color[1], color[2]), width, height, meta)
        assertEquals(3 * plane, out.size)
        var maxErr = 0f
        for (c in 0 until 3) for (i in 0 until plane) {
            val err = abs(out[c * plane + i] - expected[c])
            maxErr = maxOf(maxErr, err)
            assertEquals("channel $c index $i", expected[c], out[c * plane + i], TOL)
        }
        println("preprocess.sample.json max abs error = $maxErr")
    }

    /** Extra Pillow 11.3 references (same algorithm as preprocess.py) for upscale and landscape. */
    @Test
    fun matchesPillowOnUpscaledPortraitAndLandscape() {
        val cases = mapOf(
            (50 to 120) to listOf(
                0 to -0.8335474133491516f, 1 to -1.5699118375778198f, 223 to -0.7650483846664429f,
                224 to -0.7992978692054749f, 5000 to -1.1075435876846313f,
                25087 to -1.0732940435409546f, 25088 to 0.17681314051151276f,
                50175 to -1.3301653861999512f, 50176 to 0.08263305574655533f,
                75000 to 0.3627451956272125f, 150527 to 0.7925056219100952f,
            ),
            (400 to 260) to listOf(
                0 to -1.3644148111343384f, 1 to -0.7136741280555725f, 223 to 1.8036646842956543f,
                224 to -1.1760425567626953f, 5000 to 0.9474270343780518f,
                25087 to 1.1186745166778564f, 25088 to -1.8267831802368164f,
                50175 to 0.6220567226409912f, 50176 to -0.7401959896087646f,
                75000 to 0.8529412150382996f, 150527 to 0.5484969019889832f,
            ),
        )
        for ((dims, samples) in cases) {
            val (w, h) = dims
            val out = preprocess(pattern(w, h), w, h, meta)
            for ((idx, expected) in samples) {
                assertEquals("${w}x$h index $idx", expected, out[idx], TOL)
            }
        }
    }

    // ---- geometry: resize target + centre crop ----------------------------------------------

    @Test
    fun outputIsNchw3x224x224() {
        assertEquals(3 * 224 * 224, preprocess(solid(640, 480, 1, 2, 3), 640, 480, meta).size)
        assertEquals(3 * 224 * 224, preprocess(solid(10, 10, 1, 2, 3), 10, 10, meta).size)
    }

    @Test
    fun resizedSizeScalesShorterSideTo256() {
        assertEquals(341 to 256, resizedSize(640, 480))
        assertEquals(256 to 341, resizedSize(480, 640))
        assertEquals(256 to 256, resizedSize(10, 10))
        assertEquals(355 to 256, resizedSize(301, 217))
        assertEquals(256 to 768, resizedSize(100, 300))
        assertEquals(256 to 300, resizedSize(256, 300))
    }

    @Test
    fun centreCropOffsetsUseFloor() {
        assertEquals(58 to 16, centerCropOffsets(341, 256, 224))
        assertEquals(16 to 16, centerCropOffsets(256, 256, 224))
        assertEquals(65 to 16, centerCropOffsets(355, 256, 224))
        assertEquals(16 to 272, centerCropOffsets(256, 768, 224))
        assertEquals(16 to 38, centerCropOffsets(256, 300, 224))
        assertEquals(16 to 16, centerCropOffsets(257, 257, 224)) // floor(33/2) = 16
    }

    /** 256x300 needs no resampling, so the output must be the exact crop at (16, 38). */
    @Test
    fun cropTakesPixelsAtFloorOffsetsWhenNoResizeNeeded() {
        val w = 256
        val h = 300
        val src = pattern(w, h)
        val out = preprocess(src, w, h, meta)
        for (y in listOf(0, 1, 100, 223)) for (x in listOf(0, 7, 150, 223)) {
            val p = src[(y + 38) * w + (x + 16)]
            val i = y * size + x
            assertEquals(norm((p shr 16) and 0xFF, 0), out[i], 1e-6f)
            assertEquals(norm((p shr 8) and 0xFF, 1), out[plane + i], 1e-6f)
            assertEquals(norm(p and 0xFF, 2), out[2 * plane + i], 1e-6f)
        }
    }

    // ---- edge cases ---------------------------------------------------------------------

    @Test
    fun imageSmallerThan224OnOneSideIsUpscaled() {
        val out = preprocess(solid(100, 300, 10, 200, 90), 100, 300, meta)
        assertEquals(3 * plane, out.size)
        val expected = floatArrayOf(norm(10, 0), norm(200, 1), norm(90, 2))
        for (c in 0 until 3) for (i in 0 until plane) assertEquals(expected[c], out[c * plane + i], 1e-6f)
    }

    @Test
    fun nonSquareSolidImageStaysConstant() {
        for ((w, h) in listOf(640 to 480, 480 to 640, 1001 to 333)) {
            val out = preprocess(solid(w, h, 100, 150, 200), w, h, meta)
            val expected = floatArrayOf(norm(100, 0), norm(150, 1), norm(200, 2))
            for (c in 0 until 3) for (i in 0 until plane) {
                assertEquals("${w}x$h", expected[c], out[c * plane + i], 1e-6f)
            }
        }
    }

    @Test
    fun alphaIsIgnored() {
        val w = 120
        val h = 90
        val opaque = pattern(w, h)
        val translucent = IntArray(opaque.size) { i -> (opaque[i] and 0x00FFFFFF) or (((i * 13) % 256) shl 24) }
        assertArrayEquals(preprocess(opaque, w, h, meta), preprocess(translucent, w, h, meta), 0f)
    }

    @Test
    fun outputIsFinite() {
        val out = preprocess(pattern(333, 777), 333, 777, meta)
        assertTrue(out.all { it.isFinite() })
    }

    private companion object {
        const val TOL = 1e-4f
    }
}
