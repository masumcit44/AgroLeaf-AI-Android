package org.agroleaf.app.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DecodeMathTest {

    @Test
    fun smallImagesAreNotSubsampled() {
        assertEquals(1, ImageInput.inSampleSize(480, 480))
        assertEquals(1, ImageInput.inSampleSize(1024, 768))
        assertEquals(1, ImageInput.inSampleSize(2047, 1536))
    }

    @Test
    fun typicalPhoneCameraSizes() {
        assertEquals(2, ImageInput.inSampleSize(4000, 3000)) // 12 MP -> 2000x1500
        assertEquals(2, ImageInput.inSampleSize(3000, 4000)) // portrait, same rule
        assertEquals(4, ImageInput.inSampleSize(8000, 6000)) // 48 MP -> 2000x1500
        assertEquals(2, ImageInput.inSampleSize(2048, 1536))
    }

    @Test
    fun decodedLongSideStaysInTargetBand() {
        val sizes = listOf(1024 to 1024, 1600 to 1200, 3264 to 2448, 4032 to 3024, 4624 to 3472, 9248 to 6936, 12000 to 9000)
        for ((w, h) in sizes) {
            val s = ImageInput.inSampleSize(w, h)
            assertTrue("power of two: $s", s > 0 && (s and (s - 1)) == 0)
            val (dw, dh) = ImageInput.decodedSize(w, h, s)
            val long = maxOf(dw, dh)
            assertTrue("$w x $h -> $dw x $dh", long in ImageInput.TARGET_LONG_SIDE until 2 * ImageInput.TARGET_LONG_SIDE)
        }
    }

    @Test
    fun veryWideImagesKeepShortSideForModelResize() {
        // Panorama: long-side rule alone would allow 8, short side would drop to 125 px.
        val s = ImageInput.inSampleSize(8000, 1000)
        assertEquals(2, s)
        assertTrue(ImageInput.decodedSize(8000, 1000, s).second >= ImageInput.MIN_SHORT_SIDE)
    }

    @Test
    fun invalidSizesFallBackToOne() {
        assertEquals(1, ImageInput.inSampleSize(0, 100))
        assertEquals(1, ImageInput.inSampleSize(-1, -1))
    }

    @Test
    fun decodedSizeRoundsDownLikeBitmapFactory() {
        assertEquals(1999 to 1499, ImageInput.decodedSize(3999, 2999, 2))
        assertEquals(1 to 1, ImageInput.decodedSize(1, 1, 4))
    }

    @Test
    fun exifQuarterTurnsSwapDimensions() {
        for (o in 5..8) assertTrue("orientation $o", ImageInput.swapsDimensions(o))
        for (o in listOf(0, 1, 2, 3, 4, 9)) assertFalse("orientation $o", ImageInput.swapsDimensions(o))
    }

    @Test
    fun captureFileNames() {
        assertEquals("leaf_123.jpg", CaptureFiles.fileName(123))
    }
}
