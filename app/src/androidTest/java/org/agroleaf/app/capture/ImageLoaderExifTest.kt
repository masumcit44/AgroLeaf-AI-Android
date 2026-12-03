package org.agroleaf.app.capture

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** AndroidImageSource end to end: downsampling, EXIF rotation, samples, validation. */
@RunWith(AndroidJUnit4::class)
class ImageLoaderExifTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val source = AndroidImageSource(context)

    private fun jpeg(name: String, w: Int, h: Int, orientation: Int): File {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.GREEN)
        bmp.setPixel(0, 0, Color.RED) // top-left marker
        val f = File(context.cacheDir, name)
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        ExifInterface(f).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
            saveAttributes()
        }
        return f
    }

    @Test
    fun portraitExifIsRotatedUpright() = runBlocking {
        val f = jpeg("exif6.jpg", 400, 300, ExifInterface.ORIENTATION_ROTATE_90)
        val bmp = source.load(Uri.fromFile(f))
        assertEquals(300, bmp.width)
        assertEquals(400, bmp.height)
    }

    @Test
    fun landscapeWithoutExifIsUnchanged() = runBlocking {
        val f = jpeg("exif1.jpg", 400, 300, ExifInterface.ORIENTATION_NORMAL)
        val bmp = source.load(Uri.fromFile(f))
        assertEquals(400, bmp.width)
        assertEquals(300, bmp.height)
    }

    @Test
    fun largePhotoIsDownsampled() = runBlocking {
        val f = jpeg("big.jpg", 4000, 3000, ExifInterface.ORIENTATION_ROTATE_270)
        val bmp = source.load(Uri.fromFile(f))
        assertEquals(1500, bmp.width)
        assertEquals(2000, bmp.height)
    }

    @Test
    fun bundledSamplesLoadBothWays() = runBlocking {
        for (s in SampleImages.all) {
            val a = source.loadSample(s.file)
            val b = source.load(Uri.parse(SampleImages.uriString(s.file)))
            assertTrue(a.width > 0 && a.height > 0)
            assertEquals(a.width, b.width)
            assertEquals(a.height, b.height)
            assertNull(source.validate(Uri.parse(SampleImages.uriString(s.file))))
        }
    }

    @Test
    fun unsupportedFileIsRejected() {
        val f = File(context.cacheDir, "leaf.gif").apply { writeText("GIF89a") }
        assertEquals(ImageInput.Problem.UNSUPPORTED_FORMAT, source.validate(Uri.fromFile(f)))
    }
}
