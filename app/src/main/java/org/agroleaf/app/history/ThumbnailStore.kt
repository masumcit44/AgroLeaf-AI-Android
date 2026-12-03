package org.agroleaf.app.history

import android.content.Context
import android.graphics.Bitmap
import androidx.core.graphics.scale
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Small JPEG thumbnails for history rows, in `filesDir/history_thumbs` (app-private, removed on
 * uninstall). Full photos are never stored. Files are deleted together with their record.
 */
class ThumbnailStore(private val dir: File) {

    constructor(context: Context) : this(File(context.filesDir, DIR_NAME))

    /** Saves a downscaled (longest side <= [MAX_SIDE]) JPEG and returns its absolute path. */
    fun save(bitmap: Bitmap): String {
        dir.mkdirs()
        val (w, h) = scaledSize(bitmap.width, bitmap.height)
        val scaled = if (w == bitmap.width && h == bitmap.height) bitmap else bitmap.scale(w, h, filter = true)
        val file = File(dir, "${UUID.randomUUID()}.jpg")
        try {
            file.outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
        } finally {
            if (scaled !== bitmap) scaled.recycle()
        }
        return file.absolutePath
    }

    /** Deletes a thumbnail; ignores null and any path outside this store's directory. */
    fun delete(path: String?) {
        if (path == null) return
        val file = File(path)
        if (isInside(file)) file.delete()
    }

    private fun isInside(file: File): Boolean =
        file.canonicalFile.parentFile == dir.canonicalFile

    companion object {
        const val DIR_NAME = "history_thumbs"
        const val MAX_SIDE = 256
        const val JPEG_QUALITY = 80

        /** Target size keeping aspect ratio; never upscales; each side >= 1. */
        fun scaledSize(width: Int, height: Int, maxSide: Int = MAX_SIDE): Pair<Int, Int> {
            require(width > 0 && height > 0) { "invalid size ${width}x$height" }
            val longest = max(width, height)
            if (longest <= maxSide) return width to height
            val scale = maxSide.toDouble() / longest
            return max(1, (width * scale).roundToInt()) to max(1, (height * scale).roundToInt())
        }
    }
}
