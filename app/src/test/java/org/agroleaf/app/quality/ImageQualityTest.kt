package org.agroleaf.app.quality

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * APP-CAM-002: port of the reference web module web/src/features/quality/quality.ts (+ quality.test.ts).
 * Expected numbers for the patterned image were computed with the reference algorithm
 * (BT.601 luma stored as float32, 4-neighbour Laplacian variance, JS Math.round to 0.1).
 */
class ImageQualityTest {

    private fun argb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    private fun solid(w: Int, h: Int, r: Int, g: Int, b: Int) = IntArray(w * h) { argb(r, g, b) }

    private fun checkerboard(w: Int, h: Int) = IntArray(w * h) { i ->
        val x = i % w
        val y = i / w
        if ((x + y) % 2 == 0) argb(255, 255, 255) else argb(0, 0, 0)
    }

    @Test
    fun thresholdsMatchReference() {
        assertEquals(40.0, QualityThresholds.TOO_DARK, 0.0)
        assertEquals(220.0, QualityThresholds.TOO_BRIGHT, 0.0)
        assertEquals(15.0, QualityThresholds.TOO_BLURRY, 0.0)
        assertTrue(QualityThresholds.MAX_EVAL_DIM <= 256)
    }

    @Test
    fun blackIsTooDarkAndWhiteIsTooBright() {
        val black = ImageQuality.assess(solid(32, 32, 0, 0, 0), 32, 32)
        assertTrue(black.tooDark)
        assertFalse(black.tooBright)
        assertTrue(black.brightness < QualityThresholds.TOO_DARK)

        val white = ImageQuality.assess(solid(32, 32, 255, 255, 255), 32, 32)
        assertTrue(white.tooBright)
        assertFalse(white.tooDark)
        assertTrue(white.brightness > QualityThresholds.TOO_BRIGHT)
    }

    @Test
    fun solidIsBlurryAndCheckerboardIsSharp() {
        val flat = ImageQuality.assess(solid(32, 32, 120, 120, 120), 32, 32)
        assertEquals(0.0, flat.sharpness, 0.0)
        assertTrue(flat.tooBlurry)

        val sharp = ImageQuality.assess(checkerboard(32, 32), 32, 32)
        assertEquals(127.5, sharp.brightness, 1e-9)
        assertEquals(1040400.0, sharp.sharpness, 1e-6)
        assertFalse(sharp.tooBlurry)
    }

    @Test
    fun matchesReferenceNumbersOnPatternedImage() {
        val w = 12
        val h = 9
        val px = IntArray(w * h) { i ->
            val x = i % w
            val y = i / w
            argb((x * x * 7) % 256, (y * y * 11) % 256, (x * y * 13) % 256)
        }
        val r = ImageQuality.assess(px, w, h)
        assertEquals(87.2, r.brightness, 1e-9)
        assertEquals(17145.3, r.sharpness, 1e-6)
    }

    @Test
    fun thresholdBoundariesAreStrict() {
        // brightness exactly 40 is NOT too dark (reference uses < 40)
        val edge = ImageQuality.assess(solid(4, 4, 40, 40, 40), 4, 4)
        assertEquals(40.0, edge.brightness, 1e-9)
        assertFalse(edge.tooDark)
    }

    @Test
    fun emptyImageIsDarkAndBlurry() {
        val r = ImageQuality.assess(IntArray(0), 0, 0)
        assertTrue(r.tooDark)
        assertTrue(r.tooBlurry)
        assertFalse(r.tooBright)
    }

    @Test
    fun tinyImageHasNoLaplacianButStillReportsBrightness() {
        val r = ImageQuality.assess(solid(2, 2, 200, 200, 200), 2, 2)
        assertEquals(200.0, r.brightness, 1e-9)
        assertEquals(0.0, r.sharpness, 0.0)
    }

    @Test
    fun evalSizeDownsamplesLongSideTo256() {
        assertEquals(256 to 192, ImageQuality.evalSize(1024, 768))
        assertEquals(128 to 256, ImageQuality.evalSize(300, 600))
        assertEquals(200 to 100, ImageQuality.evalSize(200, 100))
        assertEquals(256 to 1, ImageQuality.evalSize(4000, 1))
    }

    @Test
    fun warningsFollowReferenceOrder() {
        // dark XOR bright (dark wins), blurry independent - same as QualityHint.tsx
        val darkBlurry = QualityReport(10.0, 0.0, tooDark = true, tooBright = false, tooBlurry = true)
        assertEquals(listOf(QualityWarning.TOO_DARK, QualityWarning.TOO_BLURRY), darkBlurry.warnings())
        val bright = QualityReport(230.0, 50.0, tooDark = false, tooBright = true, tooBlurry = false)
        assertEquals(listOf(QualityWarning.TOO_BRIGHT), bright.warnings())
        val good = QualityReport(120.0, 50.0, tooDark = false, tooBright = false, tooBlurry = false)
        assertTrue(good.warnings().isEmpty())
        assertTrue(good.isGood)
    }
}
