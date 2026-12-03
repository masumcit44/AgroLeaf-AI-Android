package org.agroleaf.app.capture

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.agroleaf.app.ml.ModelMeta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SampleImagesTest {

    private val dir = File("src/main/assets/${SampleImages.ASSET_DIR}")

    @Test
    fun everySampleIsBundledAndTotalUnderOneMegabyte() {
        var total = 0L
        for (s in SampleImages.all) {
            val f = File(dir, s.file)
            assertTrue("missing ${f.path}", f.isFile)
            total += f.length()
        }
        total += File(dir, "samples.json").length()
        assertTrue("samples total $total bytes", total < 1_000_000)
    }

    @Test
    fun manifestCreditsEveryFileWithAnOpenLicence() {
        val entries = Json.parseToJsonElement(File(dir, "samples.json").readText()).jsonArray
        val byFile = entries.associateBy { it.jsonObject["file"]!!.jsonPrimitive.content }
        assertEquals(SampleImages.all.map { it.file }.toSet(), byFile.keys)
        for (s in SampleImages.all) {
            val e = byFile.getValue(s.file).jsonObject
            assertEquals(s.classId, e["classId"]!!.jsonPrimitive.content)
            val licence = e["source"]!!.jsonObject["licence"]!!.jsonPrimitive.content
            assertTrue("${s.file}: $licence", licence == "CC BY 4.0" || licence == "CC0 1.0")
            assertTrue(e["credit"]!!.jsonPrimitive.content.isNotBlank())
        }
    }

    @Test
    fun sampleClassesAreModelClasses() {
        for (s in SampleImages.all) assertTrue(s.classId, s.classId in ModelMeta.EXPECTED_CLASSES)
    }

    @Test
    fun assetUriRoundTrip() {
        val uri = SampleImages.uriString("blast.jpg")
        assertEquals("file:///android_asset/samples/blast.jpg", uri)
        assertEquals("samples/blast.jpg", SampleImages.assetPathFromUri("file", "/android_asset/samples/blast.jpg"))
    }

    @Test
    fun nonAssetUrisAreRejected() {
        assertNull(SampleImages.assetPathFromUri("content", "/android_asset/samples/blast.jpg"))
        assertNull(SampleImages.assetPathFromUri("file", "/data/user/0/org.agroleaf.app/cache/captures/leaf_1.jpg"))
        assertNull(SampleImages.assetPathFromUri("file", "/android_asset/"))
        assertNull(SampleImages.assetPathFromUri("file", "/android_asset/../secret"))
        assertNull(SampleImages.assetPathFromUri("file", null))
        assertNull(SampleImages.assetPathFromUri(null, "/android_asset/samples/blast.jpg"))
    }
}
