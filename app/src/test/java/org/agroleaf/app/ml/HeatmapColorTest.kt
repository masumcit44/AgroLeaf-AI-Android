package org.agroleaf.app.ml

import org.junit.Assert.assertEquals
import org.junit.Test

/** Ports web/src/features/result/heatmapColor.test.ts, plus edge cases. */
class HeatmapColorTest {

    private fun a(c: Int) = c ushr 24
    private fun r(c: Int) = (c shr 16) and 0xFF
    private fun g(c: Int) = (c shr 8) and 0xFF
    private fun b(c: Int) = c and 0xFF

    // --- reference test 1: cropRegion ---

    @Test
    fun cropRegion400x300() {
        val c = cropRegion(400.0, 300.0)
        assertEquals(262.5, c.side, 0.0)
        assertEquals(68.75, c.left, 0.0)
        assertEquals(18.75, c.top, 0.0)
        assertEquals(68.75 / 400 * 100, c.leftPercent, 1e-4)
        assertEquals(18.75 / 300 * 100, c.topPercent, 1e-4)
        assertEquals(262.5 / 400 * 100, c.widthPercent, 1e-4)
        assertEquals(262.5 / 300 * 100, c.heightPercent, 1e-4)
    }

    @Test
    fun cropRegionSquare256() {
        val c = cropRegion(256.0, 256.0)
        assertEquals(224.0, c.side, 0.0)
        assertEquals(16.0, c.left, 0.0)
        assertEquals(16.0, c.top, 0.0)
        assertEquals(16.0 / 256 * 100, c.leftPercent, 1e-4)
        assertEquals(16.0 / 256 * 100, c.topPercent, 1e-4)
    }

    /** Reference HeatmapOverlay.test.tsx case 3: the canvas style for a 400x300 photo. */
    @Test
    fun cropRegionMatchesOverlayCssPercents() {
        val c = cropRegion(400.0, 300.0)
        assertEquals(17.1875, c.leftPercent, 1e-9)
        assertEquals(6.25, c.topPercent, 1e-9)
        assertEquals(65.625, c.widthPercent, 1e-9)
        assertEquals(87.5, c.heightPercent, 1e-9)
    }

    @Test
    fun cropRegionZeroSizeFallsBackLikeReference() {
        val c = cropRegion(0.0, 0.0)
        assertEquals(0.0, c.side, 0.0)
        assertEquals(0.0, c.leftPercent, 0.0)
        assertEquals(0.0, c.topPercent, 0.0)
        assertEquals(100.0, c.widthPercent, 0.0)
        assertEquals(100.0, c.heightPercent, 0.0)
    }

    // --- reference test 2: heatmapToRGBA ---

    @Test
    fun zeroIsTransparent() {
        val c = heatmapColor(0f)
        assertEquals(0, a(c))
        assertEquals(255, r(c))
        assertEquals(255, g(c))
        assertEquals(0, b(c))
    }

    @Test
    fun oneIsOpaqueRed() {
        assertEquals(0xFFFF0000.toInt(), heatmapColor(1f))
    }

    @Test
    fun midIsPartlyTransparentOrange() {
        val c = heatmapColor(0.5f)
        assertEquals(128, a(c)) // Math.round(127.5) = 128
        assertEquals(255, r(c))
        assertEquals(128, g(c))
        assertEquals(0, b(c))
    }

    @Test
    fun arrayVersionMapsEachValue() {
        val out = heatmapColors(floatArrayOf(0f, 1f))
        assertEquals(2, out.size)
        assertEquals(0, a(out[0]))
        assertEquals(255, r(out[1]))
        assertEquals(255, a(out[1]))
    }

    // --- edge cases ---

    @Test
    fun valuesOutside01AreClamped() {
        assertEquals(heatmapColor(0f), heatmapColor(-3f))
        assertEquals(heatmapColor(1f), heatmapColor(7.5f))
    }

    @Test
    fun nanIsFullyTransparent() {
        assertEquals(0, a(heatmapColor(Float.NaN)))
    }

    @Test
    fun roundingIsHalfUpLikeMathRound() {
        // 255 * 0.1 = 25.5 (in double) -> JS Math.round gives 26
        assertEquals(Math.round(0.1f.toDouble() * 255).toInt(), a(heatmapColor(0.1f)))
        for (i in 0..1000) {
            val v = i / 1000f
            val c = heatmapColor(v)
            assertEquals(kotlin.math.floor(v.toDouble() * 255 + 0.5).toInt(), a(c))
            assertEquals(kotlin.math.floor(255 * (1 - v.toDouble()) + 0.5).toInt(), g(c))
        }
    }
}
