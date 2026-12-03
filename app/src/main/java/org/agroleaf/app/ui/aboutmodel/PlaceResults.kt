package org.agroleaf.app.ui.aboutmodel

/**
 * APP-DATA-005: results by place that are NOT in `assets/model/report.json`.
 *
 * Source: `docs/MODEL_CARD.md`, section "Results by place (district / data source)". These are the
 * only hard-coded numbers on the About-this-model screen. `PlaceResultsModelCardTest` parses that
 * markdown table and fails if any value or n here differs from it, so they cannot drift.
 *
 * Each [PlaceMetric] names the MODEL_CARD row it comes from ([cardPlace] = start of the "Place"
 * cell, [cardMetric] = start of the "Metric" cell) and which " / "-separated part of the "Value"
 * cell it is ([cardValueIndex]).
 */
object PlaceResults {

    // RiceLeafDisease-BD5 v2: detached leaves on white paper, photographed indoors (Savar).
    private val BD5 = Bilingual(
        en = "BD5 external test, Savar (detached leaves on white paper)",
        bn = "BD5 বাইরের টেস্ট, সাভার (সাদা কাগজে রাখা ছিঁড়ে আনা পাতা)",
    )

    // Mendeley hx6f852hw4, 4 in-scope classes (healthy, blast, brown_spot, sheath_blight).
    private val SP_IN_SCOPE = Bilingual(
        en = "Sirajganj + Pabna external field test, 4 diseases the model knows",
        bn = "সিরাজগঞ্জ + পাবনা মাঠের বাইরের টেস্ট, মডেলের জানা ৪টি রোগ",
    )

    // Same dataset, 4 diseases the model was never trained on.
    private val SP_UNKNOWN = Bilingual(
        en = "Sirajganj + Pabna external field test, 4 diseases the model does not know",
        bn = "সিরাজগঞ্জ + পাবনা মাঠের বাইরের টেস্ট, মডেলের অজানা ৪টি রোগ",
    )

    val SAVAR_MACRO_F1 = PlaceMetric(
        Bilingual("Macro-F1, 4 classes", "ম্যাক্রো-F1, ৪টি শ্রেণি"), 0.371, isPercent = false,
        testSet = BD5, n = 2_671, cardPlace = "Savar", cardMetric = "Macro-F1, 4 classes", cardValueIndex = 0,
    )
    val SAVAR_HIGH_SHARE = PlaceMetric(
        Bilingual("Photos given a \"high\" confidence answer", "\"উচ্চ\" আস্থার উত্তর পাওয়া ছবি"), 0.365, isPercent = true,
        testSet = BD5, n = 2_671, cardPlace = "Savar", cardMetric = "\"High\" tier", cardValueIndex = 0,
    )
    val SAVAR_HIGH_ACCURACY = PlaceMetric(
        Bilingual("Accuracy of those \"high\" answers (n = all photos tested)", "সেই \"উচ্চ\" উত্তরের নির্ভুলতা (n = যাচাই করা সব ছবি)"), 0.377, isPercent = true,
        testSet = BD5, n = 2_671, cardPlace = "Savar", cardMetric = "\"High\" tier", cardValueIndex = 1,
    )

    val SP_ACCURACY = PlaceMetric(
        Bilingual("Accuracy", "নির্ভুলতা"), 0.287, isPercent = true,
        testSet = SP_IN_SCOPE, n = 1_000, cardPlace = "Sirajganj + Pabna", cardMetric = "Accuracy / macro-F1", cardValueIndex = 0,
    )
    val SP_MACRO_F1 = PlaceMetric(
        Bilingual("Macro-F1, 4 classes", "ম্যাক্রো-F1, ৪টি শ্রেণি"), 0.397, isPercent = false,
        testSet = SP_IN_SCOPE, n = 1_000, cardPlace = "Sirajganj + Pabna", cardMetric = "Accuracy / macro-F1", cardValueIndex = 1,
    )
    val SP_HIGH_SHARE = PlaceMetric(
        Bilingual("Photos given a \"high\" confidence answer", "\"উচ্চ\" আস্থার উত্তর পাওয়া ছবি"), 0.667, isPercent = true,
        testSet = SP_IN_SCOPE, n = 1_000, cardPlace = "Sirajganj + Pabna", cardMetric = "\"High\" tier", cardValueIndex = 0,
    )
    val SP_HIGH_ACCURACY = PlaceMetric(
        Bilingual("Accuracy of those \"high\" answers (n = all photos tested)", "সেই \"উচ্চ\" উত্তরের নির্ভুলতা (n = যাচাই করা সব ছবি)"), 0.282, isPercent = true,
        testSet = SP_IN_SCOPE, n = 1_000, cardPlace = "Sirajganj + Pabna", cardMetric = "\"High\" tier", cardValueIndex = 1,
    )
    val SP_UNKNOWN_SAFE = PlaceMetric(
        Bilingual("Safe answer (\"not sure\" or \"not rice\")", "নিরাপদ উত্তর (\"নিশ্চিত নই\" বা \"ধান নয়\")"), 0.251, isPercent = true,
        testSet = SP_UNKNOWN, n = 701, cardPlace = "Sirajganj + Pabna", cardMetric = "Safe answer", cardValueIndex = 0,
    )
    val SP_UNKNOWN_CONFIDENT_WRONG = PlaceMetric(
        Bilingual("Confidently named a wrong disease", "আত্মবিশ্বাসের সাথে ভুল রোগের নাম"), 0.673, isPercent = true,
        testSet = SP_UNKNOWN, n = 701, cardPlace = "Sirajganj + Pabna", cardMetric = "Safe answer", cardValueIndex = 1,
    )

    /** Every hard-coded number on the screen (pinned to MODEL_CARD by the unit test). */
    val ALL: List<PlaceMetric> = listOf(
        SAVAR_MACRO_F1, SAVAR_HIGH_SHARE, SAVAR_HIGH_ACCURACY,
        SP_ACCURACY, SP_MACRO_F1, SP_HIGH_SHARE, SP_HIGH_ACCURACY,
        SP_UNKNOWN_SAFE, SP_UNKNOWN_CONFIDENT_WRONG,
    )
}

/** A hard-coded place result plus the MODEL_CARD row it is pinned to. */
data class PlaceMetric(
    val label: Bilingual,
    val value: Double,
    val isPercent: Boolean,
    val testSet: Bilingual,
    val n: Int,
    val cardPlace: String,
    val cardMetric: String,
    val cardValueIndex: Int,
) {
    fun toDisplay(): DisplayMetric = DisplayMetric(label, value, isPercent, testSet, n)
}
