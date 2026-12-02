package org.agroleaf.app.ml

import android.graphics.BitmapFactory
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runs the real classifier on labelled sample photos, if they are bundled as androidTest assets
 * under `samples/` (samples.json + images, same layout as the reference web/public/samples).
 * Skipped when the samples are not present.
 */
@RunWith(AndroidJUnit4::class)
class SampleImagesInstrumentedTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun samplesClassifyWithoutErrors() = runBlocking {
        val testAssets = instrumentation.context.assets
        val present = runCatching { testAssets.list("samples")?.contains("samples.json") == true }.getOrDefault(false)
        assumeTrue("no sample images bundled in androidTest assets", present)

        val samples = JSONArray(testAssets.open("samples/samples.json").bufferedReader().use { it.readText() })
        val classifier = AgroLeafClassifier(instrumentation.targetContext)
        var agree = 0
        try {
            for (i in 0 until samples.length()) {
                val s = samples.getJSONObject(i)
                val file = "samples/" + s.getString("file")
                val orientation = testAssets.open(file).use { ExifRotation.readOrientation(it) }
                val bitmap = testAssets.open(file).use { BitmapFactory.decodeStream(it) }
                val pred = classifier.classify(bitmap, orientation)
                assertEquals(1.0, pred.probabilities.values.sumOf { it.toDouble() }, 1e-4)
                assertTrue(pred.top1.classId in ModelMeta.EXPECTED_CLASSES)
                if (pred.top1.classId == s.getString("classId")) agree++
                Log.i("SampleImages", "$file -> ${pred.top1} tier=${pred.tier} abstain=${pred.abstainReason} ${pred.inferenceMs}ms")
            }
        } finally {
            classifier.close()
        }
        Log.i("SampleImages", "top-1 agrees with label on $agree / ${samples.length()} samples")
    }
}
