package org.agroleaf.app.history

import org.agroleaf.app.core.contracts.AbstainReason
import org.agroleaf.app.core.contracts.ClassScore
import org.agroleaf.app.core.contracts.Prediction
import org.agroleaf.app.core.contracts.ScanRecord
import org.agroleaf.app.core.contracts.Tier

/** Pure mapping between the contract types and [ScanRecordEntity] (no Android, JVM-testable). */
object ScanRecordMapper {

    /** Full scan result -> row. The probability map and CAM are not stored (top-2 only). */
    fun fromPrediction(
        prediction: Prediction,
        timestampMs: Long,
        modelVersion: String?,
        thumbnailPath: String?,
    ): ScanRecordEntity = ScanRecordEntity(
        timestampMs = timestampMs,
        tier = prediction.tier.name,
        top1ClassId = prediction.top1.classId,
        top1Probability = prediction.top1.probability,
        top2ClassId = prediction.top2?.classId,
        top2Probability = prediction.top2?.probability,
        abstainReason = prediction.abstainReason.name,
        modelVersion = modelVersion,
        inferenceMs = prediction.inferenceMs,
        thumbnailPath = thumbnailPath,
    )

    /**
     * Contract record -> row. The contract carries no top-2 or abstain reason; abstain is derived
     * from the tier (NOT_RICE -> NOT_RICE, else NONE). The id is ignored (Room assigns it).
     */
    fun fromRecord(record: ScanRecord, modelVersion: String?): ScanRecordEntity = ScanRecordEntity(
        timestampMs = record.timestampMs,
        tier = record.tier.name,
        top1ClassId = record.top1ClassId,
        top1Probability = record.top1Probability,
        abstainReason = (if (record.tier == Tier.NOT_RICE) AbstainReason.NOT_RICE else AbstainReason.NONE).name,
        modelVersion = modelVersion,
        thumbnailPath = record.thumbnailPath,
    )

    fun toRecord(entity: ScanRecordEntity): ScanRecord = ScanRecord(
        id = entity.id,
        timestampMs = entity.timestampMs,
        tier = tierOf(entity.tier),
        top1ClassId = entity.top1ClassId,
        top1Probability = entity.top1Probability,
        thumbnailPath = entity.thumbnailPath,
        feedbackLabel = entity.feedbackLabel,
        feedbackNote = entity.feedbackNote,
        feedbackTimestampMs = entity.feedbackTimestampMs,
    )

    /**
     * Row -> Prediction for re-showing a saved result. Only top-1/top-2 are known, so
     * [Prediction.probabilities] holds just those and there is no CAM.
     */
    fun toPrediction(entity: ScanRecordEntity): Prediction {
        val top1 = ClassScore(entity.top1ClassId, entity.top1Probability)
        val top2 = entity.top2ClassId?.let { ClassScore(it, entity.top2Probability ?: 0f) }
        return Prediction(
            tier = tierOf(entity.tier),
            top1 = top1,
            top2 = top2,
            probabilities = listOfNotNull(top1, top2).associate { it.classId to it.probability },
            abstainReason = abstainOf(entity.abstainReason),
            cam7x7 = null,
            inferenceMs = entity.inferenceMs ?: 0L,
        )
    }

    /** Unknown names (a future enum value read by an older build) fall back to the safest value. */
    fun tierOf(name: String): Tier = Tier.entries.firstOrNull { it.name == name } ?: Tier.LOW

    fun abstainOf(name: String): AbstainReason =
        AbstainReason.entries.firstOrNull { it.name == name } ?: AbstainReason.NONE
}
