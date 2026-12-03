package org.agroleaf.app.capture

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.agroleaf.app.core.contracts.ImageSource
import org.agroleaf.app.ml.ExifRotation
import java.io.File
import java.io.IOException
import java.io.InputStream

/** Why an image could not be loaded. [problem] is null for a decode/IO failure. */
class ImageLoadException(val problem: ImageInput.Problem?, message: String, cause: Throwable? = null) :
    IOException(message, cause)

/**
 * Real [ImageSource]: decodes content:// (Photo Picker), file:// (CameraX capture in cache) and
 * `file:///android_asset/` (bundled samples) URIs with [ImageInput.inSampleSize] downsampling and
 * applies the EXIF orientation via [ExifRotation].
 *
 * The returned bitmap is already upright (ARGB_8888), so classify it with orientation 1.
 */
class AndroidImageSource(context: Context) : ImageSource {

    private val appContext = context.applicationContext

    override suspend fun load(uri: Uri): Bitmap = withContext(Dispatchers.IO) {
        validate(uri)?.let { throw ImageLoadException(it, "rejected $uri: $it") }
        decode(opener(uri), uri.toString())
    }

    /** [assetName] is a file in `assets/samples/` (`blast.jpg`) or a full asset path. */
    override suspend fun loadSample(assetName: String): Bitmap = withContext(Dispatchers.IO) {
        val path = if (assetName.contains('/')) assetName else SampleImages.assetPath(assetName)
        decode({ appContext.assets.open(path) }, path)
    }

    /**
     * Checks format and size of [uri] (MIME/name/size from the ContentResolver or the file).
     * Returns null when accepted. Safe to call from the main thread for picker results.
     */
    fun validate(uri: Uri): ImageInput.Problem? {
        if (SampleImages.assetPathFromUri(uri.scheme, uri.path) != null) return null
        if (uri.scheme == "file") {
            val file = File(requireNotNull(uri.path))
            // Our own camera captures (app cache) are always JPEG and are downsampled on decode,
            // so the picker's file-size limit does not apply to them.
            val own = file.canonicalPath.startsWith(appContext.cacheDir.canonicalPath)
            return ImageInput.validate(null, file.name, if (own) null else file.length())
        }
        val resolver = appContext.contentResolver
        var name: String? = null
        var size: Long? = null
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val si = c.getColumnIndex(OpenableColumns.SIZE)
                    if (ni >= 0 && !c.isNull(ni)) name = c.getString(ni)
                    if (si >= 0 && !c.isNull(si)) size = c.getLong(si)
                }
            }
        }
        return ImageInput.validate(resolver.getType(uri), name, size)
    }

    private fun opener(uri: Uri): () -> InputStream {
        val asset = SampleImages.assetPathFromUri(uri.scheme, uri.path)
        return if (asset != null) {
            { appContext.assets.open(asset) }
        } else {
            { appContext.contentResolver.openInputStream(uri) ?: throw IOException("cannot open $uri") }
        }
    }

    private fun decode(open: () -> InputStream, label: String): Bitmap {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            open().use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                throw ImageLoadException(null, "not a decodable image: $label")
            }
            val options = BitmapFactory.Options().apply {
                inSampleSize = ImageInput.inSampleSize(bounds.outWidth, bounds.outHeight)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = open().use { BitmapFactory.decodeStream(it, null, options) }
                ?: throw ImageLoadException(null, "decode failed: $label")
            val orientation = open().use { ExifRotation.readOrientation(it) }
            val upright = ExifRotation.upright(decoded, orientation)
            if (upright !== decoded) decoded.recycle()
            return upright
        } catch (e: ImageLoadException) {
            throw e
        } catch (e: OutOfMemoryError) {
            throw ImageLoadException(null, "out of memory decoding $label", e)
        } catch (e: Exception) {
            throw ImageLoadException(null, "cannot load $label: ${e.message}", e)
        }
    }
}
