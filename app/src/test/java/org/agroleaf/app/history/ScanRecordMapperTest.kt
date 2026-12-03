package org.agroleaf.app.history

import org.agroleaf.app.core.contracts.AbstainReason
import org.agroleaf.app.core.contracts.ClassScore
import org.agroleaf.app.core.contracts.Prediction
import org.agroleaf.app.core.contracts.ScanRecord
import org.agroleaf.app.core.contracts.Tier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScanRecordMapperTest {

    private val prediction = Prediction(
        tier = Tier.MEDIUM,
        top1 = ClassScore("blast", 0.61f),
        top2 = ClassScore("brown_spot", 0.30f),
        probabilities = mapOf("blast" to 0.61f, "brown_spot" to 0.30f, "healthy" to 0.09f),
        abstainReason = AbstainReason.NONE,
        cam7x7 = FloatArray(49),
        inferenceMs = 42L,
    )

    @Test
    fun prediction_toEntity_keepsTop2TierAbstainVersion() {
        val e = ScanRecordMapper.fromPrediction(prediction, 1_000L, "v7", "/files/history_thumbs/a.jpg")

        assertEquals(0L, e.id)
        assertEquals(1_000L, e.timestampMs)
        assertEquals("MEDIUM", e.tier)
        assertEquals("blast", e.top1ClassId)
        assertEquals(0.61f, e.top1Probability)
        assertEquals("brown_spot", e.top2ClassId)
        assertEquals(0.30f, e.top2Probability)
        assertEquals("NONE", e.abstainReason)
        assertEquals("v7", e.modelVersion)
        assertEquals(42L, e.inferenceMs)
        assertEquals("/files/history_thumbs/a.jpg", e.thumbnailPath)
        assertNull(e.feedbackLabel)
        assertNull(e.feedbackNote)
        assertNull(e.feedbackTimestampMs)
    }

    @Test
    fun entity_toPrediction_roundTripsTopTwo() {
        val back = ScanRecordMapper.toPrediction(ScanRecordMapper.fromPrediction(prediction, 1L, null, null))

        assertEquals(Tier.MEDIUM, back.tier)
        assertEquals(prediction.top1, back.top1)
        assertEquals(prediction.top2, back.top2)
        assertEquals(AbstainReason.NONE, back.abstainReason)
        assertEquals(mapOf("blast" to 0.61f, "brown_spot" to 0.30f), back.probabilities)
        assertNull(back.cam7x7)
        assertEquals(42L, back.inferenceMs)
    }

    @Test
    fun notRice_withoutTop2_roundTrips() {
        val p = prediction.copy(tier = Tier.NOT_RICE, top2 = null, abstainReason = AbstainReason.UNRELATED_CROP)
        val back = ScanRecordMapper.toPrediction(ScanRecordMapper.fromPrediction(p, 1L, null, null))

        assertEquals(Tier.NOT_RICE, back.tier)
        assertNull(back.top2)
        assertEquals(AbstainReason.UNRELATED_CROP, back.abstainReason)
    }

    @Test
    fun contractRecord_roundTrips_andDerivesAbstain() {
        val r = ScanRecord(id = 99L, timestampMs = 5L, tier = Tier.NOT_RICE, top1ClassId = "not_rice",
            top1Probability = 0.9f, thumbnailPath = null)
        val e = ScanRecordMapper.fromRecord(r, "v7")

        assertEquals(0L, e.id) // Room assigns ids
        assertEquals("NOT_RICE", e.abstainReason)
        assertEquals("v7", e.modelVersion)
        assertEquals(r.copy(id = 0L), ScanRecordMapper.toRecord(e))

        val high = ScanRecordMapper.fromRecord(r.copy(tier = Tier.HIGH, top1ClassId = "blast"), null)
        assertEquals("NONE", high.abstainReason)
    }

    @Test
    fun unknownEnumNames_fallBackSafely() {
        assertEquals(Tier.LOW, ScanRecordMapper.tierOf("SOMETHING_NEW"))
        assertEquals(AbstainReason.NONE, ScanRecordMapper.abstainOf("SOMETHING_NEW"))
    }

    @Test
    fun thumbnailSize_capsLongestSideAndNeverUpscales() {
        assertEquals(256 to 192, ThumbnailStore.scaledSize(4000, 3000))
        assertEquals(144 to 256, ThumbnailStore.scaledSize(1080, 1920))
        assertEquals(200 to 100, ThumbnailStore.scaledSize(200, 100))
        assertEquals(256 to 1, ThumbnailStore.scaledSize(10000, 10))
    }
}
