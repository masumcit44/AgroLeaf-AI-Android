package org.agroleaf.app.capture

/**
 * Pure (JVM-testable) rules for image input, ported from reference
 * web/src/features/capture/validateFile.ts plus the decode-size math used by [AndroidImageSource].
 */
object ImageInput {

    /** Largest accepted file, as in the reference app (10 MB). */
    const val MAX_FILE_SIZE_BYTES: Long = 10L * 1024 * 1024

    /**
     * Long side the decoder aims for. [inSampleSize] keeps the decoded long side at or above this,
     * so the result is between 1024 and 2047 px: enough detail for the 256 px model resize,
     * small enough to avoid OOM on old phones.
     */
    const val TARGET_LONG_SIDE = 1024

    /** Never subsample the short side below this (model resizes the shorter side to 256). */
    const val MIN_SHORT_SIDE = 256

    private val ALLOWED_MIME = setOf("image/jpeg", "image/jpg", "image/png", "image/webp")
    private val ALLOWED_EXT = Regex("""\.(jpe?g|png|webp)$""", RegexOption.IGNORE_CASE)

    enum class Problem { UNSUPPORTED_FORMAT, TOO_LARGE }

    /**
     * Validates a picked file. Like the reference: a non-blank MIME type decides the format
     * (extension ignored); otherwise the file name extension is used. Unknown size is allowed
     * (decoding is bounded by [inSampleSize] anyway). Returns null when the file is accepted.
     */
    fun validate(mimeType: String?, fileName: String?, sizeBytes: Long?): Problem? {
        val mime = mimeType?.trim()?.lowercase().orEmpty()
        val formatOk = if (mime.isNotEmpty()) mime in ALLOWED_MIME else ALLOWED_EXT.containsMatchIn(fileName.orEmpty())
        if (!formatOk) return Problem.UNSUPPORTED_FORMAT
        if (sizeBytes != null && sizeBytes > MAX_FILE_SIZE_BYTES) return Problem.TOO_LARGE
        return null
    }

    /**
     * Power-of-two `BitmapFactory.Options.inSampleSize` for a [width] x [height] image: the
     * largest value whose decoded long side stays >= [targetLongSide] and short side stays
     * >= [minShortSide]. Returns 1 for small or invalid sizes.
     */
    fun inSampleSize(
        width: Int,
        height: Int,
        targetLongSide: Int = TARGET_LONG_SIDE,
        minShortSide: Int = MIN_SHORT_SIDE,
    ): Int {
        if (width <= 0 || height <= 0) return 1
        val long = maxOf(width, height)
        val short = minOf(width, height)
        var sample = 1
        while (long / (sample * 2) >= targetLongSide && short / (sample * 2) >= minShortSide) {
            sample *= 2
        }
        return sample
    }

    /** Decoded size for [inSampleSize] (BitmapFactory rounds down). */
    fun decodedSize(width: Int, height: Int, sample: Int): Pair<Int, Int> =
        maxOf(1, width / sample) to maxOf(1, height / sample)

    /** True when an EXIF orientation swaps width and height (5, 6, 7, 8). */
    fun swapsDimensions(exifOrientation: Int): Boolean = exifOrientation in 5..8
}
