package org.agroleaf.app.history

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One saved scan (table `scan_records`). Stores the decision, never the full photo: the only image
 * kept is an optional <=256 px JPEG thumbnail in the app's private files dir (privacy by default).
 *
 * Enum-like columns ([tier], [abstainReason]) hold the Kotlin enum name, so the schema does not
 * depend on enum ordinal order.
 *
 * The `feedback*` columns are reserved for APP-FB-001 (user marks a result wrong / gives the right
 * class) so that task needs no schema migration. They stay null until the user gives feedback.
 */
@Entity(
    tableName = "scan_records",
    indices = [Index(value = ["timestamp_ms"])],
)
data class ScanRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "timestamp_ms") val timestampMs: Long,
    @ColumnInfo(name = "tier") val tier: String,
    @ColumnInfo(name = "top1_class_id") val top1ClassId: String,
    @ColumnInfo(name = "top1_probability") val top1Probability: Float,
    @ColumnInfo(name = "top2_class_id") val top2ClassId: String? = null,
    @ColumnInfo(name = "top2_probability") val top2Probability: Float? = null,
    @ColumnInfo(name = "abstain_reason") val abstainReason: String,
    @ColumnInfo(name = "model_version") val modelVersion: String? = null,
    @ColumnInfo(name = "inference_ms") val inferenceMs: Long? = null,
    /** Absolute path of the thumbnail JPEG in the app files dir, or null (no image kept). */
    @ColumnInfo(name = "thumbnail_path") val thumbnailPath: String? = null,
    /** FB-001: class id the user says is correct (or a sentinel such as "unsure"); null = no feedback. */
    @ColumnInfo(name = "feedback_label") val feedbackLabel: String? = null,
    /** FB-001: optional free-text note from the user. */
    @ColumnInfo(name = "feedback_note") val feedbackNote: String? = null,
    /** FB-001: when the feedback was given (epoch ms). */
    @ColumnInfo(name = "feedback_timestamp_ms") val feedbackTimestampMs: Long? = null,
)
