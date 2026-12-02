package org.agroleaf.app.ml

import org.agroleaf.app.core.contracts.AbstainReason
import org.agroleaf.app.core.contracts.ClassScore
import org.agroleaf.app.core.contracts.Prediction
import org.agroleaf.app.core.contracts.Tier
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ports the show/hide rules of HeatmapOverlay.tsx + ResultView.tsx and the canvas scaling. */
class HeatmapDataTest {

    private fun pred(tier: Tier, cam: FloatArray?, abstain: AbstainReason = AbstainReason.NONE) = Prediction(
        tier = tier,
        top1 = ClassScore("blast", 0.95f),
        top2 = null,
        probabilities = mapOf("blast" to 0.95f),
        abstainReason = abstain,
        cam7x7 = cam,
        inferenceMs = 120L,
    )

    private fun a(c: Int) = c ushr 24

    // --- shouldShowHeatmap ---

    /** HeatmapOverlay.test.tsx case 1: no heatmap -> nothing rendered. */
    @Test
    fun hiddenWithoutCam() {
        assertFalse(shouldShowHeatmap(pred(Tier.HIGH, null)))
    }

    @Test
    fun hiddenWithEmptyCam() {
        assertFalse(shouldShowHeatmap(pred(Tier.HIGH, FloatArray(0))))
    }

    /** HeatmapOverlay.test.tsx case 2: a 7x7 heatmap of 0.5 -> overlay available. */
    @Test
    fun shownForEveryRiceTierWithCam() {
        val cam = FloatArray(49) { 0.5f }
        for (t in listOf(Tier.HIGH, Tier.MEDIUM, Tier.LOW)) assertTrue(t.name, shouldShowHeatmap(pred(t, cam)))
    }

    /** ResultView.tsx: `tier !== 'not_rice' && <HeatmapOverlay/>`. */
    @Test
    fun hiddenForNotRiceTier() {
        val cam = FloatArray(49) { 0.5f }
        assertFalse(shouldShowHeatmap(pred(Tier.NOT_RICE, cam)))
        assertFalse(shouldShowHeatmap(pred(Tier.NOT_RICE, cam, AbstainReason.DEAD_LEAF)))
    }

    /** The web gate is the tier only; a not_rice abstention that kept a rice tier still shows it. */
    @Test
    fun gateIsTierNotAbstainReason() {
        assertTrue(shouldShowHeatmap(pred(Tier.LOW, FloatArray(49), AbstainReason.NOT_RICE)))
    }

    // --- heatmapArgb ---

    @Test
    fun sameSizeIsPlainColourMap() {
        val cam = FloatArray(49) { it / 48f }
        assertArrayEquals(heatmapColors(cam), heatmapArgb(cam, 7, 7, 7, 7))
    }

    @Test
    fun allZerosIsFullyTransparent() {
        val out = heatmapArgb(FloatArray(49), 7, 7, 224, 224)
        assertEquals(224 * 224, out.size)
        assertTrue(out.all { a(it) == 0 })
    }

    @Test
    fun allOnesIsOpaqueRed() {
        val out = heatmapArgb(FloatArray(49) { 1f }, 7, 7, 50, 30)
        assertTrue(out.all { it == 0xFFFF0000.toInt() })
    }

    @Test
    fun oneByOneOutputAveragesTheCentre() {
        // 2x2 grid scaled to 1x1: sample at the centre = mean of the four cells.
        val out = heatmapArgb(floatArrayOf(0f, 1f, 1f, 0f), 2, 2, 1, 1)
        assertArrayEquals(intArrayOf(heatmapColor(0.5f)), out)
    }

    @Test
    fun oneByOneGridFillsOutput() {
        val out = heatmapArgb(floatArrayOf(0.25f), 1, 1, 3, 2)
        assertTrue(out.all { it == heatmapColor(0.25f) })
    }

    @Test
    fun bilinearWithPixelCentresAndEdgeClamp() {
        // 2x1 grid [0, 1] -> 4 px wide: centres map to src x = -0.25, 0.25, 0.75, 1.25.
        val out = heatmapArgb(floatArrayOf(0f, 1f), 2, 1, 4, 1)
        val expected = floatArrayOf(0f, 0.25f, 0.75f, 1f).map { heatmapColor(it) }.toIntArray()
        assertArrayEquals(expected, out)
    }

    @Test
    fun rowMajorLayout() {
        // 1x2 grid (top 0, bottom 1) -> 1 wide, 4 tall.
        val out = heatmapArgb(floatArrayOf(0f, 1f), 1, 2, 1, 4)
        val expected = floatArrayOf(0f, 0.25f, 0.75f, 1f).map { heatmapColor(it) }.toIntArray()
        assertArrayEquals(expected, out)
    }

    @Test
    fun upsampledValuesStayWithinTheGridRange() {
        val cam = FloatArray(49) { ((it * 37) % 49) / 48f }
        val out = heatmapArgb(cam, 7, 7, 97, 61)
        assertEquals(97 * 61, out.size)
        // red channel is always 255, blue always 0
        assertTrue(out.all { (it shr 16) and 0xFF == 255 && it and 0xFF == 0 })
    }

    @Test
    fun downsampleWorks() {
        val out = heatmapArgb(FloatArray(49) { 1f }, 7, 7, 3, 3)
        assertEquals(9, out.size)
        assertTrue(out.all { it == 0xFFFF0000.toInt() })
    }

    @Test(expected = IllegalArgumentException::class)
    fun camSizeMustMatchGrid() {
        heatmapArgb(FloatArray(48), 7, 7, 10, 10)
    }

    @Test(expected = IllegalArgumentException::class)
    fun gridMustBePositive() {
        heatmapArgb(FloatArray(0), 0, 7, 10, 10)
    }

    @Test(expected = IllegalArgumentException::class)
    fun outputWidthMustBePositive() {
        heatmapArgb(FloatArray(49), 7, 7, 0, 10)
    }

    @Test(expected = IllegalArgumentException::class)
    fun outputHeightMustBePositive() {
        heatmapArgb(FloatArray(49), 7, 7, 10, -1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun outputTooLargeIsRejected() {
        heatmapArgb(FloatArray(49), 7, 7, 100_000, 100_000)
    }

    @Test
    fun nanInCamDrawsTransparentInsteadOfCrashing() {
        val cam = FloatArray(49).also { it[3] = Float.NaN }
        val out = heatmapArgb(cam, 7, 7, 7, 7)
        org.junit.Assert.assertEquals(heatmapColor(0f), out[3])
    }

    @Test
    fun infinityInCamIsClampedInsteadOfCrashing() {
        val cam = FloatArray(49).also { it[3] = Float.POSITIVE_INFINITY; it[4] = Float.NEGATIVE_INFINITY }
        val out = heatmapArgb(cam, 7, 7, 7, 7)
        org.junit.Assert.assertEquals(heatmapColor(1f), out[3])
        org.junit.Assert.assertEquals(heatmapColor(0f), out[4])
    }
}
