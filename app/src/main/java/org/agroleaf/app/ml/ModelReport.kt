package org.agroleaf.app.ml

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** One honest, labelled number for the About-this-model screen: every value carries its test set and n. */
data class LabelledMetric(
    val labelEn: String,
    val labelBn: String,
    val value: Double,
    val isPercent: Boolean,
    val testSetEn: String,
    val testSetBn: String,
    val n: Int?,
)

data class Limitation(val en: String, val bn: String)

/**
 * APP-ML-004: reads `assets/model/report.json` (copied unchanged from the reference project) and
 * exposes the numbers the app may show, each with its test set and sample size.
 */
data class ModelReport(
    val modelVersion: String,
    val trainImages: Int,
    val valImages: Int,
    val testImages: Int,
    val metrics: List<LabelledMetric>,
    val limitations: List<Limitation>,
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): ModelReport {
            val r = json.parseToJsonElement(text).jsonObject
            val images = r.obj("dataset").obj("images")
            val test = r.obj("test")
            val cal = r.obj("calibration")
            val nr = r.obj("notRice")
            val screen = nr.obj("screenRecapture")
            val testN = images.int("test")
            val allN = test.int("n")
            val internalBn = "অভ্যন্তরীণ টেস্ট"
            val metrics = listOf(
                LabelledMetric("Macro-F1, 6 rice classes", "ম্যাক্রো-F1, ধানের ৬টি শ্রেণি", nr.dbl("macroF1SixClassWithGate"), false,
                    "internal test (rice photos only, not-rice check on)", "$internalBn (শুধু ধানের ছবি)", testN),
                LabelledMetric("Macro-F1, 7 classes incl. not-rice", "ম্যাক্রো-F1, ধান-নয় সহ ৭টি শ্রেণি", test.dbl("macroF1"), false,
                    "internal test + not-rice photos", "$internalBn + ধান-নয় ছবি", allN),
                LabelledMetric("Accuracy, 7 classes", "নির্ভুলতা, ৭টি শ্রেণি", test.dbl("accuracy"), true,
                    "internal test + not-rice photos", "$internalBn + ধান-নয় ছবি", allN),
                LabelledMetric("Not-rice photos rejected", "ধান-নয় ছবি বাতিল", nr.dbl("notRiceTestRejected"), true,
                    "internal test (PlantDoc + COCO)", "$internalBn (PlantDoc + COCO)", allN - testN),
                LabelledMetric("Rice photos wrongly rejected", "ধানের ছবি ভুল করে বাতিল", nr.dbl("riceTestFalseReject"), true,
                    "internal test", internalBn, testN),
                LabelledMetric("Calibration error (ECE) after temperature", "ক্যালিব্রেশন ত্রুটি (ECE)", cal.dbl("eceAfter"), false,
                    "internal test", internalBn, null),
                LabelledMetric("Macro-F1 on photos of a screen (simulated)", "স্ক্রিনের ছবির ছবিতে ম্যাক্রো-F1 (সিমুলেটেড)",
                    screen.dbl("macroF1SixClassWithGate"), false, "simulated screen re-photos", "সিমুলেটেড স্ক্রিন ছবি", null),
            )
            val limitations = (r["limitations"] as? JsonArray).orEmpty().map {
                val o = it.jsonObject
                Limitation(o["en"]?.jsonPrimitive?.content.orEmpty(), o["bn"]?.jsonPrimitive?.content.orEmpty())
            }
            return ModelReport(
                modelVersion = r["modelVersion"]!!.jsonPrimitive.content,
                trainImages = images.int("train"), valImages = images.int("val"), testImages = testN,
                metrics = metrics, limitations = limitations,
            )
        }

        fun load(context: android.content.Context): ModelReport =
            context.assets.open(ModelMeta.REPORT_ASSET).bufferedReader().use { parse(it.readText()) }

        private fun JsonObject.obj(k: String): JsonObject = this[k]!!.jsonObject
        private fun JsonObject.int(k: String): Int = this[k]!!.jsonPrimitive.int
        private fun JsonObject.dbl(k: String): Double = this[k]!!.jsonPrimitive.double
    }
}
