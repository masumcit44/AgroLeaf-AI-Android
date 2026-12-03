package org.agroleaf.app.ui.result

import org.agroleaf.app.audio.ClipMapper
import org.agroleaf.app.core.contracts.AbstainReason
import org.agroleaf.app.core.contracts.ClassScore
import org.agroleaf.app.core.contracts.Prediction
import org.agroleaf.app.core.contracts.Tier
import org.agroleaf.app.ml.shouldShowHeatmap
import kotlin.math.roundToInt

/** Which result layout to show (port of the tier branches in web/src/features/result/ResultView.tsx). */
enum class ResultKind {
    /** HIGH with a disease top-1: name, confidence, card, audio, heat-map. */
    DISEASE,

    /** HIGH with `healthy` top-1 (the model already required thresholds.healthyHigh for that). */
    HEALTHY,

    /** MEDIUM: one or two possibilities + "take a clearer photo". */
    POSSIBLE,

    /** LOW: "I am not sure" + reason + officer / 16123. */
    NOT_SURE,

    /** NOT_RICE (incl. dead_leaf / unrelated_crop abstentions): "not a rice leaf" + retake. */
    NOT_RICE,
}

/** A named possibility with its calibrated probability. */
data class Candidate(val classId: String, val probability: Float) {
    /** 0..100, rounded like the web ProgressBar. */
    val percent: Int get() = (probability.coerceIn(0f, 1f) * 100f).roundToInt()
}

/**
 * Everything the result screen needs, derived from a [Prediction] without Android. The texts and
 * cards are looked up by the screen; this decides *what* to show, never invents a class.
 */
data class ResultUiState(
    val kind: ResultKind,
    val tier: Tier,
    /** Named result (HIGH) or first possibility (MEDIUM); null for LOW / NOT_RICE (nothing is named). */
    val primary: Candidate?,
    /** Second possibility, MEDIUM only. */
    val secondary: Candidate?,
    /** Disease-card ids to render, in order (top-1, then top-2 for MEDIUM). Empty for LOW / NOT_RICE. */
    val cardIds: List<String>,
    /** Arguments for AudioPlayer.play(tier, classId); see [ClipMapper]. */
    val audioTier: Tier,
    val audioClassId: String,
    /** Offer the CAM overlay toggle (web rule: not NOT_RICE and a CAM exists). */
    val heatmapAvailable: Boolean,
    /** Show the prominent "take a clearer photo" / "retake" call to action. */
    val retakeCta: Boolean,
    /** NOT_RICE: which copy (NOT_RICE / DEAD_LEAF / UNRELATED_CROP). LOW: NOT_RICE adds a photo hint. */
    val abstainReason: AbstainReason,
) {
    /** True when a class name is shown (HIGH / MEDIUM); LOW and NOT_RICE never name a disease. */
    val namesAClass: Boolean get() = primary != null

    companion object {
        const val HEALTHY_ID = "healthy"

        fun from(prediction: Prediction): ResultUiState {
            val top1 = prediction.top1.toCandidate()
            val top2 = prediction.top2?.toCandidate()
            val heatmap = shouldShowHeatmap(prediction)
            return when (prediction.tier) {
                Tier.HIGH -> ResultUiState(
                    kind = if (top1.classId == HEALTHY_ID) ResultKind.HEALTHY else ResultKind.DISEASE,
                    tier = Tier.HIGH,
                    primary = top1,
                    secondary = null,
                    cardIds = listOf(top1.classId),
                    audioTier = Tier.HIGH,
                    audioClassId = top1.classId,
                    heatmapAvailable = heatmap,
                    retakeCta = false,
                    abstainReason = prediction.abstainReason,
                )
                Tier.MEDIUM -> ResultUiState(
                    kind = ResultKind.POSSIBLE,
                    tier = Tier.MEDIUM,
                    primary = top1,
                    secondary = top2,
                    cardIds = listOfNotNull(top1.classId, top2?.classId),
                    audioTier = Tier.MEDIUM,
                    // Web ListenButton: a second card -> the "medium-pair" clip, else medium_<top1>.
                    audioClassId = if (top2 != null) ClipMapper.PAIR_CLASS_ID else top1.classId,
                    heatmapAvailable = heatmap,
                    retakeCta = true,
                    abstainReason = prediction.abstainReason,
                )
                Tier.LOW -> ResultUiState(
                    kind = ResultKind.NOT_SURE,
                    tier = Tier.LOW,
                    primary = null,
                    secondary = null,
                    cardIds = emptyList(),
                    audioTier = Tier.LOW,
                    audioClassId = NOT_SURE_ID,
                    heatmapAvailable = heatmap,
                    retakeCta = false,
                    abstainReason = prediction.abstainReason,
                )
                Tier.NOT_RICE -> ResultUiState(
                    kind = ResultKind.NOT_RICE,
                    tier = Tier.NOT_RICE,
                    primary = null,
                    secondary = null,
                    cardIds = emptyList(),
                    audioTier = Tier.NOT_RICE,
                    audioClassId = NOT_RICE_ID,
                    heatmapAvailable = false,
                    retakeCta = true,
                    // NONE (no colour stats) shows the generic not-rice copy.
                    abstainReason = when (prediction.abstainReason) {
                        AbstainReason.NONE -> AbstainReason.NOT_RICE
                        else -> prediction.abstainReason
                    },
                )
            }
        }

        private const val NOT_SURE_ID = "not_sure"
        private const val NOT_RICE_ID = "not_rice"

        private fun ClassScore.toCandidate() = Candidate(classId, probability)
    }
}

/** "87%" in Latin digits for English, "৮৭%" in Bangla digits for Bangla (web toBanglaDigits). */
fun formatPercent(percent: Int, language: String): String {
    val digits = percent.toString()
    val localized = if (language.startsWith("bn")) toBanglaDigits(digits) else digits
    return "$localized%"
}

fun toBanglaDigits(text: String): String = buildString(text.length) {
    text.forEach { c -> append(if (c in '0'..'9') ('০' + (c - '0')) else c) }
}
