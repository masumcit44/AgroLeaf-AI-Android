package org.agroleaf.app.ml

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.InputStream

/**
 * Applies the EXIF orientation tag so the bitmap is upright, like Pillow's
 * `ImageOps.exif_transpose` in ml/agroleaf_ml/preprocess.py. Must run before [preprocess].
 */
object ExifRotation {

    /** Reads the EXIF orientation from [stream] (1 = normal when absent or unreadable). */
    fun readOrientation(stream: InputStream): Int =
        runCatching {
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    /** Transform for an EXIF orientation value, or null when no change is needed (1/unknown). */
    fun matrixFor(orientation: Int): Matrix? {
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.setScale(-1f, 1f) // 2
            ExifInterface.ORIENTATION_ROTATE_180 -> m.setRotate(180f) // 3
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.setScale(1f, -1f) // 4
            ExifInterface.ORIENTATION_TRANSPOSE -> { // 5
                m.setRotate(90f)
                m.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> m.setRotate(90f) // 6
            ExifInterface.ORIENTATION_TRANSVERSE -> { // 7
                m.setRotate(-90f)
                m.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> m.setRotate(-90f) // 8
            else -> return null
        }
        return m
    }

    /** Returns an upright copy of [bitmap] for [orientation], or [bitmap] itself for 1/unknown. */
    fun upright(bitmap: Bitmap, orientation: Int): Bitmap {
        val m = matrixFor(orientation) ?: return bitmap
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, false) // exact 90°/flip: no resampling
    }

    /**
     * Convenience: [exifStream] is a fresh stream over the same encoded image [bitmap] was
     * decoded from.
     */
    fun upright(bitmap: Bitmap, exifStream: InputStream): Bitmap =
        upright(bitmap, readOrientation(exifStream))
}
