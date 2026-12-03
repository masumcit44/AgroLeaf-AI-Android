package org.agroleaf.app.ui.aboutmodel

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.agroleaf.app.ml.ModelMeta
import org.agroleaf.app.ml.ModelReport
import org.agroleaf.app.ml.Thresholds
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** One text in both app languages. */
data class Bilingual(val en: String, val bn: String) {
    fun pick(bangla: Boolean): String = if (bangla) bn else en
}

/** One number shown on the About-this-model screen: always with its test set and n. */
data class DisplayMetric(
    val label: Bilingual,
    val value: Double,
    val isPercent: Boolean,
    val testSet: Bilingual,
    val n: Int,
) {
    fun formattedValue(bangla: Boolean): String = AboutModelFormat.value(value, isPercent, bangla)
}

/** One confidence tier on the internal test: how many photos land there and how often it is right. */
data class TierRow(val tierId: String, val share: DisplayMetric, val accuracy: DisplayMetric)

/** Results for one place / data source. [isWeakness] marks a known serious failure. */
data class PlaceSection(
    val place: Bilingual,
    val source: Bilingual,
    val inTraining: Bilingual,
    val metrics: List<DisplayMetric>,
    val note: Bilingual,
    val isWeakness: Boolean,
)

/**
 * APP-DATA-005: everything the About-this-model screen shows, built from model_meta.json,
 * report.json (via [ModelReport] plus the few keys it does not expose) and [PlaceResults].
 * Metrics whose sample size is not published (calibration error, simulated screen photos) are
 * left out: the screen never shows a number without its test set and n.
 */
data class AboutModelContent(
    val version: String,
    val trainedFromScratch: Boolean,
    val classIds: List<String>,
    val thresholds: Thresholds,
    val trainImages: Int,
    val valImages: Int,
    val testImages: Int,
    val headline: List<DisplayMetric>,
    val tiers: List<TierRow>,
    val places: List<PlaceSection>,
    val limits: List<Bilingual>,
) {
    /** Every number on the screen. */
    val allMetrics: List<DisplayMetric>
        get() = headline + tiers.flatMap { listOf(it.share, it.accuracy) } + places.flatMap { it.metrics }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        private val INTERNAL_RICE = Bilingual(
            "internal test, rice photos (Gazipur, Sylhet/Dhaka sources)",
            "অভ্যন্তরীণ টেস্ট, ধানের ছবি (গাজীপুর, সিলেট/ঢাকার উৎস)",
        )

        fun build(meta: ModelMeta, reportText: String): AboutModelContent {
            val report = ModelReport.parse(reportText)
            val raw = json.parseToJsonElement(reportText).jsonObject
            val notRice = raw.obj("notRice")
            val testN = report.testImages

            val headline = report.metrics.mapNotNull { m ->
                m.n?.let { DisplayMetric(Bilingual(m.labelEn, m.labelBn), m.value, m.isPercent, Bilingual(m.testSetEn, m.testSetBn), it) }
            }

            val tiers = raw["tiers"]!!.jsonArray.map { t ->
                val o = t.jsonObject
                val id = o["tier"]!!.jsonPrimitive.content
                val coverage = o.dbl("coverage")
                val inTier = countOf(coverage, testN)
                TierRow(
                    tierId = id,
                    share = DisplayMetric(Bilingual("Share of photos", "ছবির অংশ"), coverage, true, INTERNAL_RICE, testN),
                    accuracy = DisplayMetric(Bilingual("Accuracy in this tier", "এই স্তরে নির্ভুলতা"), o.dbl("accuracy"), true, INTERNAL_RICE, inTier),
                )
            }

            val bd5Gate = notRice.obj("bd5GateOnly")
            val bd5GateTestN = bd5Gate.obj("split").int("test")

            val places = listOf(
                PlaceSection(
                    place = Bilingual("Gazipur, Sylhet / Dhaka (pooled)", "গাজীপুর, সিলেট / ঢাকা (একত্রে)"),
                    source = Bilingual(
                        "RiceLeafDiseaseBD v3, BanglaRiceLeaf, RiceLeafBD field photos; held-out test split",
                        "RiceLeafDiseaseBD v3, BanglaRiceLeaf, RiceLeafBD মাঠের ছবি; আলাদা রাখা টেস্ট অংশ",
                    ),
                    inTraining = Bilingual("Same sources were used in training", "একই উৎসের অন্য ছবি দিয়ে শেখানো"),
                    metrics = listOf(
                        DisplayMetric(Bilingual("Macro-F1, 6 rice classes, not-rice check off", "ম্যাক্রো-F1, ধানের ৬টি শ্রেণি, \"ধান নয়\" যাচাই বন্ধ"),
                            notRice.dbl("macroF1SixClassBase"), false, INTERNAL_RICE, testN),
                        DisplayMetric(Bilingual("Macro-F1, 6 rice classes, not-rice check on", "ম্যাক্রো-F1, ধানের ৬টি শ্রেণি, \"ধান নয়\" যাচাই চালু"),
                            notRice.dbl("macroF1SixClassWithGate"), false, INTERNAL_RICE, testN),
                    ),
                    note = Bilingual("Results per source are not published.", "উৎস অনুযায়ী আলাদা ফল প্রকাশিত নয়।"),
                    isWeakness = false,
                ),
                PlaceSection(
                    place = Bilingual("Savar", "সাভার"),
                    source = Bilingual("RiceLeafDisease-BD5 v2: detached leaves on white paper, indoors", "RiceLeafDisease-BD5 v2: সাদা কাগজে রাখা ছিঁড়ে আনা পাতা, ঘরের ভেতরে"),
                    inTraining = Bilingual("Not used to train the disease model", "রোগ শনাক্তের মডেল এতে শেখানো হয়নি"),
                    metrics = listOf(PlaceResults.SAVAR_MACRO_F1, PlaceResults.SAVAR_HIGH_SHARE, PlaceResults.SAVAR_HIGH_ACCURACY)
                        .map { it.toDisplay() } +
                        DisplayMetric(
                            Bilingual("Rice leaves wrongly rejected as \"not rice\"", "ধানপাতা ভুল করে \"ধান নয়\" বলা"),
                            bd5Gate.dbl("testFalseReject"), true,
                            Bilingual("BD5 held-out part of the not-rice check", "BD5, \"ধান নয়\" যাচাইয়ের আলাদা টেস্ট অংশ"),
                            bd5GateTestN,
                        ),
                    note = Bilingual(
                        "Paper photos look unlike field photos, so results are low. Most weak answers are held back as \"not sure\".",
                        "কাগজের ওপর তোলা ছবি মাঠের ছবির মতো নয়, তাই ফল কম। বেশিরভাগ দুর্বল উত্তর \"নিশ্চিত নই\" হিসেবে আটকে রাখা হয়।",
                    ),
                    isWeakness = true,
                ),
                PlaceSection(
                    place = Bilingual("Sirajganj + Pabna", "সিরাজগঞ্জ + পাবনা"),
                    source = Bilingual(
                        "Rice Leaf Bacterial and Fungal Disease Dataset (Mendeley), field photos; the two districts are not recorded separately",
                        "Rice Leaf Bacterial and Fungal Disease Dataset (Mendeley), মাঠের ছবি; দুই জেলার ছবি আলাদা করে লেখা নেই",
                    ),
                    inTraining = Bilingual("Not used in training", "শেখানোর কাজে ব্যবহার হয়নি"),
                    metrics = listOf(
                        PlaceResults.SP_ACCURACY, PlaceResults.SP_MACRO_F1, PlaceResults.SP_HIGH_SHARE, PlaceResults.SP_HIGH_ACCURACY,
                        PlaceResults.SP_UNKNOWN_SAFE, PlaceResults.SP_UNKNOWN_CONFIDENT_WRONG,
                    ).map { it.toDisplay() },
                    note = Bilingual(
                        "A serious failure. Here the confidence tiers do NOT protect you: many \"high\" answers are wrong, and diseases the model does not know are often named Tungro. Treat every result as a hint only and confirm with an agriculture officer or 16123.",
                        "এটি একটি বড় ব্যর্থতা। এখানে আস্থার স্তর আপনাকে রক্ষা করে না: অনেক \"উচ্চ\" উত্তর ভুল, আর মডেলের অজানা রোগকে প্রায়ই টুংরো বলা হয়। প্রতিটি ফলকে শুধু ইঙ্গিত ধরুন এবং কৃষি কর্মকর্তা বা ১৬১২৩-এ নিশ্চিত করুন।",
                    ),
                    isWeakness = true,
                ),
            )

            val limits = report.limitations.map { Bilingual(it.en, it.bn) } + EXTRA_LIMITS

            return AboutModelContent(
                version = report.modelVersion.also { require(it == meta.version) { "report.json and model_meta.json disagree: $it vs ${meta.version}" } },
                trainedFromScratch = meta.trainedFromScratch,
                classIds = meta.classes,
                thresholds = meta.thresholds,
                trainImages = report.trainImages,
                valImages = report.valImages,
                testImages = testN,
                headline = headline,
                tiers = tiers,
                places = places,
                limits = limits,
            )
        }

        /** Limits from MODEL_CARD "Known limits" not already in report.json. Deliberately number-free. */
        private val EXTRA_LIMITS = listOf(
            Bilingual(
                "Photos of a phone or computer screen are unreliable.",
                "ফোন বা কম্পিউটারের স্ক্রিনের ছবি তুললে ফল নির্ভরযোগ্য নয়।",
            ),
            Bilingual(
                "It knows only 6 rice leaf conditions. Other diseases (for example bacterial leaf blight or rice hispa) can get a confident wrong name, often Tungro.",
                "এটি শুধু ধানপাতার ৬টি অবস্থা চেনে। অন্য রোগ (যেমন ব্যাকটেরিয়াজনিত পাতাপোড়া বা পামরি পোকা) আত্মবিশ্বাসের সাথে ভুল নাম পেতে পারে, প্রায়ই টুংরো।",
            ),
            Bilingual(
                "Outside the training sources we have measured results only for Savar and Sirajganj + Pabna.",
                "শেখানোর উৎসের বাইরে শুধু সাভার এবং সিরাজগঞ্জ + পাবনার ফল মাপা হয়েছে।",
            ),
            Bilingual(
                "Some leaves of other crops get past the not-rice check.",
                "অন্য ফসলের কিছু পাতা \"ধান নয়\" যাচাই পার হয়ে যায়।",
            ),
            Bilingual(
                "It never gives pesticide names or doses.",
                "এটি কখনো কীটনাশকের নাম বা মাত্রা বলে না।",
            ),
        )

        /** Photos behind a share of [total]; report.json stores shares only. */
        internal fun countOf(share: Double, total: Int): Int {
            val exact = share * total
            val count = exact.roundToInt()
            require(abs(exact - count) < 1e-6) { "share $share of $total is not a whole number of photos" }
            return count
        }

        private fun JsonObject.obj(k: String): JsonObject = this[k]!!.jsonObject
        private fun JsonObject.int(k: String): Int = this[k]!!.jsonPrimitive.int
        private fun JsonObject.dbl(k: String): Double = this[k]!!.jsonPrimitive.double
    }
}

/** Number formatting for the screen; Bangla uses Bangla digits. */
object AboutModelFormat {
    fun value(value: Double, isPercent: Boolean, bangla: Boolean): String {
        val text = if (isPercent) {
            val pct = value * 100
            val decimals = if (pct != 0.0 && pct < 1.0) 2 else 1
            String.format(Locale.US, "%.${decimals}f%%", pct)
        } else {
            String.format(Locale.US, "%.3f", value)
        }
        return digits(text, bangla)
    }

    fun count(n: Int, bangla: Boolean): String = digits(String.format(Locale.US, "%,d", n), bangla)

    fun threshold(value: Double, bangla: Boolean): String = digits(String.format(Locale.US, "%.0f%%", value * 100), bangla)

    fun digits(text: String, bangla: Boolean): String =
        if (!bangla) text else buildString { text.forEach { append(if (it in '0'..'9') '০' + (it - '0') else it) } }
}
