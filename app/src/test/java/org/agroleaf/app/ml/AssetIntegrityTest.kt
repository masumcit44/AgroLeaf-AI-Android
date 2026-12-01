package org.agroleaf.app.ml

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/** APP-ML-001: the model file and test fixtures are exactly the reference files. */
class AssetIntegrityTest {

    private val assets = File("src/main/assets/model")
    private val fixtures = File("src/test/resources/fixtures")

    @Test
    fun modelFileIsUnchanged() {
        val model = File(assets, "agroleaf.onnx")
        assertEquals(ModelMeta.MODEL_SIZE_BYTES, model.length())
        val md5 = MessageDigest.getInstance("MD5").digest(model.readBytes()).joinToString("") { "%02x".format(it) }
        assertEquals("578108f0575c6ca65206bd04b48ab2c4", md5)
    }

    @Test
    fun reportBelongsToTheSameModel() {
        val report = Json.parseToJsonElement(File(assets, "report.json").readText()).jsonObject
        assertEquals("v2-blend-p2-p3-scratch-gate", report["modelVersion"]!!.jsonPrimitive.content)
        assertTrue(report.containsKey("calibration"))
        assertTrue(report.containsKey("limitations"))
    }

    @Test
    fun parityFixturesArePresent() {
        val parity = Json.parseToJsonElement(File(fixtures, "model_parity.json").readText()).jsonObject
        assertTrue(parity.containsKey("atol"))
        assertTrue(parity["cases"]!!.jsonArray.isNotEmpty())
        assertTrue(File(fixtures, "preprocess.python.json").length() > 0)
        assertTrue(File(fixtures, "preprocess.sample.json").length() > 0)
    }
}
