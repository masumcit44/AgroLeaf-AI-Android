package org.agroleaf.app.ui.feedback

import androidx.annotation.StringRes
import org.agroleaf.app.R
import org.agroleaf.app.core.contracts.Tier

/**
 * APP-FB-001: answers to "what was it really?". [id] is what is stored in
 * `scan_records.feedback_label` and exported to CSV: the six rice class ids of model_meta.json,
 * plus `not_rice` and the sentinel `unsure` ("don't know"). Never rename an id (stored data).
 */
enum class FeedbackChoice(val id: String, @StringRes val label: Int) {
    HEALTHY("healthy", R.string.class_healthy),
    BLAST("blast", R.string.class_blast),
    BROWN_SPOT("brown_spot", R.string.class_brown_spot),
    LEAF_SMUT("leaf_smut", R.string.class_leaf_smut),
    TUNGRO("tungro", R.string.class_tungro),
    SHEATH_BLIGHT("sheath_blight", R.string.class_sheath_blight),
    NOT_RICE("not_rice", R.string.class_not_rice),
    UNSURE("unsure", R.string.feedback_unsure);

    companion object {
        fun fromId(id: String?): FeedbackChoice? = entries.firstOrNull { it.id == id }
    }
}

/** Display name for a class id (model output or feedback label); unknown ids show as "unknown". */
@StringRes
fun classLabelRes(classId: String?): Int = FeedbackChoice.fromId(classId)?.label ?: R.string.class_unknown

@StringRes
fun tierLabelRes(tier: Tier): Int = when (tier) {
    Tier.HIGH -> R.string.tier_high
    Tier.MEDIUM -> R.string.tier_medium
    Tier.LOW -> R.string.tier_low
    Tier.NOT_RICE -> R.string.tier_not_rice
}
