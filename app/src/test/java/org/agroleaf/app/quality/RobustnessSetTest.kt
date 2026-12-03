package org.agroleaf.app.quality

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.imageio.ImageIO

class RobustnessSetTest {

    private val knownBrightnessGaps = mapOf(
        "healthy_brightness_2.5.jpg" to 217.7,
        "brown_spot_brightness_2.5.jpg" to 197.9,
        "leaf_smut_brightness_2.5.jpg" to 196.6,
        "tungro_brightness_2.5.jpg" to 208.3,
        "sheath_blight_brightness_2.5.jpg" to 182.1,
    )

    @Test
    fun generatedImagesMatchTheirQualityLabelsOrDocumentedGaps() {
        val manifestUrl = javaClass.classLoader!!.getResource("robustness/manifest.json")
        assertNotNull("robustness manifest missing from test resources", manifestUrl)
        val directory = File(manifestUrl!!.toURI()).parentFile
        val entries = Json.parseToJsonElement(File(manifestUrl.toURI()).readText()).jsonArray
        assertEquals(48, entries.size)

        val seen = mutableSetOf<String>()
        var totalBytes = 0L
        for (element in entries) {
            val entry = element.jsonObject
            val filename = entry.getValue("file").jsonPrimitive.content
            assertTrue("duplicate manifest entry: $filename", seen.add(filename))
            val file = File(directory, filename)
            assertTrue("missing image: $filename", file.isFile)
            totalBytes += file.length()

            val image = ImageIO.read(file)
            assertNotNull("cannot decode $filename", image)
            assertTrue("$filename width exceeds 320", image.width <= 320)
            assertTrue("$filename height exceeds 320", image.height <= 320)
            val pixels = image.getRGB(0, 0, image.width, image.height, null, 0, image.width)
            val report = ImageQuality.assess(pixels, image.width, image.height)
            val label = entry["label"]?.jsonPrimitive?.content

            if (label == "not_leaf") {
                assertEquals("synthetic quality label is intentionally unset", JsonNull, entry["expected_quality"])
                continue
            }

            assertEquals(
                "$filename label must match its source sample",
                entry.getValue("source").jsonPrimitive.content.removeSuffix(".jpg"),
                label,
            )
            val expected = entry["expected_quality"]?.jsonPrimitive?.content
            when (expected) {
                "ok" -> assertTrue("$filename expected ok: $report", report.isGood)
                "blurry" -> assertTrue("$filename expected blurry: $report", report.tooBlurry)
                "too_dark" -> assertTrue("$filename expected too_dark: $report", report.tooDark)
                "too_bright" -> {
                    val knownGap = knownBrightnessGaps[filename]
                    if (knownGap == null) {
                        assertTrue("$filename expected too_bright: $report", report.tooBright)
                    } else {
                        assertFalse(
                            "$filename is a documented x2.5 brightness gap: $report",
                            report.tooBright,
                        )
                        assertEquals("$filename measured brightness", knownGap, report.brightness, 0.05)
                    }
                }
                else -> throw AssertionError("$filename has unsupported expected_quality=$expected")
            }
        }

        assertEquals("all known brightness gaps must be present", knownBrightnessGaps.keys, seen.intersect(knownBrightnessGaps.keys))
        assertTrue("generated images total $totalBytes bytes", totalBytes < 1_500_000)
    }

    @Test
    fun manifestPreservesSourceCreditsAndIncludesSixNonLeafExamples() {
        val manifestUrl = javaClass.classLoader!!.getResource("robustness/manifest.json")
        assertNotNull("robustness manifest missing from test resources", manifestUrl)
        val entries = Json.parseToJsonElement(File(manifestUrl!!.toURI()).readText()).jsonArray
        val nonLeaf = entries.map { it.jsonObject }.filter {
            it["label"]?.jsonPrimitive?.content == "not_leaf"
        }

        assertEquals(6, nonLeaf.size)
        for (entry in nonLeaf) {
            assertEquals("CC0 1.0 (generated for this test set)", entry.getValue("licence").jsonPrimitive.content)
        }
        for (entry in entries.map { it.jsonObject }.filter { it["source"]!!.jsonPrimitive.content != "synthetic" }) {
            assertTrue(entry.getValue("credit").jsonPrimitive.content.isNotBlank())
            assertTrue(
                entry.getValue("licence").jsonPrimitive.content in setOf("CC BY 4.0", "CC0 1.0"),
            )
        }
    }
}
