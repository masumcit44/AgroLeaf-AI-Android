package org.agroleaf.app.ml

import android.graphics.Bitmap
import kotlin.math.max
import kotlin.math.min

/**
 * Port of ml/agroleaf_ml/preprocess.py (and web/src/ai/preprocess.ts):
 * upright RGB -> resize shorter side to [RESIZE_SHORTER] with Pillow's BILINEAR (antialiased,
 * separable triangle filter, 8-bit fixed-point like Pillow's Resample.c) -> centre-crop
 * inputSize at floor offsets -> /255 -> (x - mean) / std -> NCHW float32 [1, 3, S, S].
 *
 * The core path is pure Kotlin. EXIF orientation must already be applied
 * (see [ExifRotation]). Alpha is ignored, as in `img.convert("RGB")`.
 */

const val RESIZE_SHORTER = 256

/** Pillow Resample.c: PRECISION_BITS = 32 - 8 - 2. */
private const val PRECISION_BITS = 22

/** Size after scaling the shorter side to [shorter], using Python's round (half to even). */
fun resizedSize(width: Int, height: Int, shorter: Int = RESIZE_SHORTER): Pair<Int, Int> {
    require(width > 0 && height > 0) { "image must be non-empty: ${width}x$height" }
    val scale = shorter.toDouble() / min(width, height)
    return max(1, Math.rint(width * scale).toInt()) to max(1, Math.rint(height * scale).toInt())
}

/** Top-left corner of the centre crop: floor((w - size) / 2), floor((h - size) / 2). */
fun centerCropOffsets(width: Int, height: Int, size: Int): Pair<Int, Int> =
    Math.floorDiv(width - size, 2) to Math.floorDiv(height - size, 2)

/** Fixed-point filter taps for one output coordinate: source start index and int weights. */
internal class Taps(val start: Int, val weights: IntArray)

/**
 * Pillow `precompute_coeffs` + `normalize_coeffs_8bpc` for the bilinear (triangle) filter,
 * mapping [inSize] source pixels to [outSize] output pixels.
 */
internal fun bilinearTaps(inSize: Int, outSize: Int): Array<Taps> {
    val scale = inSize.toDouble() / outSize
    val filterScale = max(scale, 1.0)
    val support = 1.0 * filterScale // bilinear filter support = 1.0
    val ss = 1.0 / filterScale
    return Array(outSize) { xx ->
        val center = (xx + 0.5) * scale
        val xmin = max(0, (center - support + 0.5).toInt())
        val xmax = min(inSize, (center + support + 0.5).toInt()) - xmin
        val w = DoubleArray(max(0, xmax))
        var total = 0.0
        for (x in w.indices) {
            val d = kotlin.math.abs((x + xmin - center + 0.5) * ss)
            val v = if (d < 1.0) 1.0 - d else 0.0
            w[x] = v
            total += v
        }
        val fixed = IntArray(w.size) { x ->
            val k = if (total != 0.0) w[x] / total else w[x]
            if (k < 0) (-0.5 + k * (1 shl PRECISION_BITS)).toInt()
            else (0.5 + k * (1 shl PRECISION_BITS)).toInt()
        }
        Taps(xmin, fixed)
    }
}

private fun clip8(acc: Int): Int {
    val v = acc shr PRECISION_BITS
    return if (v < 0) 0 else if (v > 255) 255 else v
}

/**
 * Preprocesses ARGB pixels (row-major, as from `Bitmap.getPixels`) into a normalised NCHW
 * float tensor of length 3 * meta.inputSize^2.
 */
fun preprocess(argb: IntArray, width: Int, height: Int, meta: ModelMeta): FloatArray {
    require(argb.size >= width * height) { "pixel buffer too small for ${width}x$height" }
    val size = meta.inputSize
    val (dstW, dstH) = resizedSize(width, height)
    val (left, top) = centerCropOffsets(dstW, dstH, size)
    require(left >= 0 && top >= 0) { "resized image ${dstW}x$dstH smaller than crop $size" }

    val tapsH = bilinearTaps(width, dstW)
    val tapsV = bilinearTaps(height, dstH)

    // Source rows actually needed by the cropped output rows.
    var rowFirst = height
    var rowLast = 0
    for (y in top until top + size) {
        val t = tapsV[y]
        rowFirst = min(rowFirst, t.start)
        rowLast = max(rowLast, t.start + t.weights.size)
    }
    val rows = max(0, rowLast - rowFirst)

    // Pass 1: horizontal resample (only cropped columns), rounded/clamped to uint8 like Pillow.
    val inter = IntArray(rows * size * 3)
    val half = 1 shl (PRECISION_BITS - 1)
    for (r in 0 until rows) {
        val rowOff = (rowFirst + r) * width
        for (x in 0 until size) {
            val t = tapsH[left + x]
            var sr = half
            var sg = half
            var sb = half
            for (k in t.weights.indices) {
                val p = argb[rowOff + t.start + k]
                val wk = t.weights[k]
                sr += ((p shr 16) and 0xFF) * wk
                sg += ((p shr 8) and 0xFF) * wk
                sb += (p and 0xFF) * wk
            }
            val o = (r * size + x) * 3
            inter[o] = clip8(sr)
            inter[o + 1] = clip8(sg)
            inter[o + 2] = clip8(sb)
        }
    }

    // Pass 2: vertical resample, then /255 and (x - mean) / std into NCHW (float32 like numpy).
    val plane = size * size
    val out = FloatArray(3 * plane)
    val m0 = meta.mean[0]; val m1 = meta.mean[1]; val m2 = meta.mean[2]
    val s0 = meta.std[0]; val s1 = meta.std[1]; val s2 = meta.std[2]
    for (y in 0 until size) {
        val t = tapsV[top + y]
        val base = t.start - rowFirst
        for (x in 0 until size) {
            var sr = half
            var sg = half
            var sb = half
            for (k in t.weights.indices) {
                val o = ((base + k) * size + x) * 3
                val wk = t.weights[k]
                sr += inter[o] * wk
                sg += inter[o + 1] * wk
                sb += inter[o + 2] * wk
            }
            val i = y * size + x
            out[i] = (clip8(sr) / 255f - m0) / s0
            out[plane + i] = (clip8(sg) / 255f - m1) / s1
            out[2 * plane + i] = (clip8(sb) / 255f - m2) / s2
        }
    }
    return out
}

/** Thin Android wrapper: pass an already EXIF-upright bitmap (see [ExifRotation.upright]). */
fun preprocess(bitmap: Bitmap, meta: ModelMeta): FloatArray {
    val w = bitmap.width
    val h = bitmap.height
    val pixels = IntArray(w * h)
    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
    return preprocess(pixels, w, h, meta)
}
