package org.agroleaf.app.ml

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Port of web/src/ai/leafColor.test.ts (RGBA buffers become ARGB IntArrays). */
class LeafColorTest {

    @Test
    fun pureGreenPatch() {
        val stats = computeColorStats(solidArgb(34, 139, 34, 50, 50), 50, 50)
        assertTrue(stats.greenRatio > 0.9)
        assertEquals(0.0, stats.brownRatio, 0.0)
        assertEquals(0.0, stats.greyRatio, 0.0)
        assertTrue(stats.meanSaturation > 0.5)
    }

    @Test
    fun tanBrownPatch() {
        val stats = computeColorStats(solidArgb(160, 120, 60, 50, 50), 50, 50)
        assertTrue(stats.brownRatio > 0.8)
        assertEquals(0.0, stats.greenRatio, 0.0)
    }

    @Test
    fun greyPatch() {
        val stats = computeColorStats(solidArgb(128, 128, 128, 50, 50), 50, 50)
        assertTrue(stats.greyRatio > 0.9)
        assertEquals(0.0, stats.greenRatio, 0.0)
        assertEquals(0.0, stats.brownRatio, 0.0)
    }

    @Test
    fun respectsBoundingBoxCrop() {
        val width = 20
        val height = 10
        val green = argb(34, 139, 34)
        val grey = argb(128, 128, 128)
        val data = IntArray(width * height) { i -> if (i % width < 10) green else grey }

        assertTrue(computeColorStats(data, width, height, LeafBox(0, 0, 10, 10)).greenRatio > 0.9)
        assertTrue(computeColorStats(data, width, height, LeafBox(10, 0, 10, 10)).greyRatio > 0.9)
    }

    @Test
    fun emptyRegionReturnsZeros() {
        val zero = LeafColorStats(0.0, 0.0, 0.0, 0.0)
        assertEquals(zero, computeColorStats(IntArray(0), 0, 0))
        assertEquals(zero, computeColorStats(solidArgb(34, 139, 34, 10, 10), 10, 10, LeafBox(10, 0, 5, 5)))
    }

    @Test
    fun strawCountsAsBrown() {
        // Low saturation, mid value, r > g > b
        val stats = computeColorStats(solidArgb(150, 140, 125, 10, 10), 10, 10)
        assertEquals(1.0, stats.brownRatio, 0.0)
    }

    @Test
    fun largeRegionUsesStrideTwo() {
        // 500x500 > 200k pixels => stride 2 => 250x250 samples
        val stats = computeColorStats(solidArgb(34, 139, 34, 500, 500), 500, 500)
        assertEquals(1.0, stats.greenRatio, 0.0)
    }
}

internal fun argb(r: Int, g: Int, b: Int): Int = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

internal fun solidArgb(r: Int, g: Int, b: Int, width: Int, height: Int): IntArray =
    IntArray(width * height) { argb(r, g, b) }
