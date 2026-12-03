package org.agroleaf.app.ui.result

import org.agroleaf.app.audio.ClipMapper
import org.agroleaf.app.core.contracts.AbstainReason
import org.agroleaf.app.core.contracts.ClassScore
import org.agroleaf.app.core.contracts.Prediction
import org.agroleaf.app.core.contracts.Tier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** APP-UI-002: tier -> result layout mapping (web ResultView.tsx rules). */
class ResultUiStateTest {

    private val cam = FloatArray(49) { it / 48f }

    private fun prediction(
        tier: Tier,
        top1: String = "blast",
        p1: Float = 0.9f,
        top2: String? = "brown_spot",
        p2: Float = 0.05f,
        reason: AbstainReason = AbstainReason.NONE,
        cam7x7: FloatArray? = cam,
    ) = Prediction(
        tier = tier,
        top1 = ClassScore(top1, p1),
        top2 = top2?.let { ClassScore(it, p2) },
        probabilities = emptyMap(),
        abstainReason = reason,
        cam7x7 = cam7x7,
        inferenceMs = 5L,
    )

    @Test
    fun highDiseaseNamesTop1WithCardAudioAndHeatmap() {
        val ui = ResultUiState.from(prediction(Tier.HIGH, p1 = 0.926f))
        assertEquals(ResultKind.DISEASE, ui.kind)
        assertEquals(Candidate("blast", 0.926f), ui.primary)
        assertEquals(93, ui.primary!!.percent)
        assertNull(ui.secondary)
        assertEquals(listOf("blast"), ui.cardIds)
        assertEquals("high_blast", ClipMapper.clipName(ui.audioTier, ui.audioClassId))
        assertTrue(ui.heatmapAvailable)
        assertFalse(ui.retakeCta)
        assertTrue(ui.namesAClass)
    }

    @Test
    fun highHealthyIsTheCelebratoryLayout() {
        val ui = ResultUiState.from(prediction(Tier.HIGH, top1 = "healthy", p1 = 0.95f))
        assertEquals(ResultKind.HEALTHY, ui.kind)
        assertEquals(listOf("healthy"), ui.cardIds)
        assertEquals("high_healthy", ClipMapper.clipName(ui.audioTier, ui.audioClassId))
    }

    @Test
    fun mediumHealthyIsJustAPossibility() {
        // decideTier drops a healthy top-1 below healthyHigh to MEDIUM: no "healthy!" claim then.
        val ui = ResultUiState.from(prediction(Tier.MEDIUM, top1 = "healthy", p1 = 0.8f, top2 = "blast", p2 = 0.1f))
        assertEquals(ResultKind.POSSIBLE, ui.kind)
        assertEquals(listOf("healthy", "blast"), ui.cardIds)
    }

    @Test
    fun mediumShowsTopTwoAndClearerPhotoCta() {
        val ui = ResultUiState.from(prediction(Tier.MEDIUM, p1 = 0.7f, p2 = 0.2f))
        assertEquals(ResultKind.POSSIBLE, ui.kind)
        assertEquals(Candidate("blast", 0.7f), ui.primary)
        assertEquals(Candidate("brown_spot", 0.2f), ui.secondary)
        assertEquals(listOf("blast", "brown_spot"), ui.cardIds)
        assertTrue(ui.retakeCta)
        assertEquals("medium_pair", ClipMapper.clipName(ui.audioTier, ui.audioClassId))
    }

    @Test
    fun mediumWithoutSecondUsesTheSingleClip() {
        val ui = ResultUiState.from(prediction(Tier.MEDIUM, top2 = null))
        assertNull(ui.secondary)
        assertEquals(listOf("blast"), ui.cardIds)
        assertEquals("medium_blast", ClipMapper.clipName(ui.audioTier, ui.audioClassId))
    }

    @Test
    fun lowNamesNothingAndKeepsTheReason() {
        val ui = ResultUiState.from(prediction(Tier.LOW, p1 = 0.4f, reason = AbstainReason.NOT_RICE))
        assertEquals(ResultKind.NOT_SURE, ui.kind)
        assertNull(ui.primary)
        assertFalse(ui.namesAClass)
        assertTrue(ui.cardIds.isEmpty())
        assertEquals(AbstainReason.NOT_RICE, ui.abstainReason)
        assertEquals("low", ClipMapper.clipName(ui.audioTier, ui.audioClassId))
        assertTrue("web shows the CAM for low too", ui.heatmapAvailable)
    }

    @Test
    fun notRiceHidesHeatmapNamesNothingAndOffersRetake() {
        val ui = ResultUiState.from(prediction(Tier.NOT_RICE, reason = AbstainReason.NOT_RICE))
        assertEquals(ResultKind.NOT_RICE, ui.kind)
        assertNull(ui.primary)
        assertTrue(ui.cardIds.isEmpty())
        assertFalse(ui.heatmapAvailable)
        assertTrue(ui.retakeCta)
        assertEquals("not_rice", ClipMapper.clipName(ui.audioTier, ui.audioClassId))
    }

    @Test
    fun notRiceKeepsDeadLeafAndUnrelatedCropAndDefaultsNoneToNotRice() {
        assertEquals(
            AbstainReason.DEAD_LEAF,
            ResultUiState.from(prediction(Tier.NOT_RICE, reason = AbstainReason.DEAD_LEAF)).abstainReason,
        )
        assertEquals(
            AbstainReason.UNRELATED_CROP,
            ResultUiState.from(prediction(Tier.NOT_RICE, reason = AbstainReason.UNRELATED_CROP)).abstainReason,
        )
        assertEquals(
            AbstainReason.NOT_RICE,
            ResultUiState.from(prediction(Tier.NOT_RICE, reason = AbstainReason.NONE)).abstainReason,
        )
    }

    @Test
    fun noCamMeansNoHeatmapToggle() {
        assertFalse(ResultUiState.from(prediction(Tier.HIGH, cam7x7 = null)).heatmapAvailable)
    }

    @Test
    fun everyTierMapsToAPlayableClip() {
        Tier.entries.forEach { tier ->
            val ui = ResultUiState.from(prediction(tier))
            ClipMapper.clipName(ui.audioTier, ui.audioClassId) // throws for an unknown id
        }
    }

    @Test
    fun percentIsClampedAndLocalised() {
        assertEquals(100, Candidate("blast", 1.3f).percent)
        assertEquals(0, Candidate("blast", -0.1f).percent)
        assertEquals("87%", formatPercent(87, "en"))
        assertEquals("৮৭%", formatPercent(87, "bn"))
        assertEquals("১০০%", formatPercent(100, "bn"))
    }
}
