package org.agroleaf.app.capture

import org.agroleaf.app.capture.ImageInput.Problem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Mirrors reference web/src/features/capture/validateFile.test.ts. */
class FileValidationTest {

    @Test
    fun acceptsJpegPngWebpByMime() {
        for (mime in listOf("image/jpeg", "image/png", "image/webp", " IMAGE/JPEG ")) {
            assertNull(mime, ImageInput.validate(mime, "x.bin", 1000))
        }
    }

    @Test
    fun mimeWinsOverExtension() {
        assertEquals(Problem.UNSUPPORTED_FORMAT, ImageInput.validate("image/gif", "leaf.jpg", 10))
        assertEquals(Problem.UNSUPPORTED_FORMAT, ImageInput.validate("image/heic", "leaf.png", 10))
        assertNull(ImageInput.validate("image/png", "leaf.gif", 10))
    }

    @Test
    fun emptyMimeFallsBackToExtension() {
        assertNull(ImageInput.validate(null, "leaf.JPG", 10))
        assertNull(ImageInput.validate("", "leaf.jpeg", 10))
        assertNull(ImageInput.validate("  ", "leaf.webp", 10))
        assertEquals(Problem.UNSUPPORTED_FORMAT, ImageInput.validate(null, "leaf.gif", 10))
        assertEquals(Problem.UNSUPPORTED_FORMAT, ImageInput.validate(null, null, 10))
        assertEquals(Problem.UNSUPPORTED_FORMAT, ImageInput.validate(null, "jpg", 10))
    }

    @Test
    fun sizeLimitIsTenMegabytesInclusive() {
        assertNull(ImageInput.validate("image/jpeg", null, ImageInput.MAX_FILE_SIZE_BYTES))
        assertEquals(Problem.TOO_LARGE, ImageInput.validate("image/jpeg", null, ImageInput.MAX_FILE_SIZE_BYTES + 1))
        assertNull("unknown size is allowed", ImageInput.validate("image/jpeg", null, null))
    }

    @Test
    fun formatIsCheckedBeforeSize() {
        assertEquals(Problem.UNSUPPORTED_FORMAT, ImageInput.validate("application/pdf", null, Long.MAX_VALUE))
    }
}
