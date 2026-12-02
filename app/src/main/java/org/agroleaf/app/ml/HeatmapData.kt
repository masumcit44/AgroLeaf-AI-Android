package org.agroleaf.app.ml

import org.agroleaf.app.core.contracts.Prediction
import org.agroleaf.app.core.contracts.Tier

/*
 * Heat-map data for the result-screen overlay ("why this answer?").
 * Port of web/src/features/result/HeatmapOverlay.tsx + the gate in ResultView.tsx. Pure Kotlin.
 *
 * How to draw it (what the web app does):
 *  1. Only when [shouldShowHeatmap] is true. The web shows a toggle button, hidden by default,
 *     with the legend "লাল = যেখানে মডেল বেশি গুরুত্ব দিয়েছে (আনুমানিক)" under it.
 *  2. `val px = heatmapArgb(prediction.cam7x7!!, 7, 7, outW, outH)` and turn it into a bitmap
 *     (see heatmapBitmap in HeatmapBitmap.kt). outW/outH: the on-screen size of the crop square,
 *     or a fixed small size such as 224x224 and let the image scale it with bilinear filtering.
 *  3. Place it over the photo in [cropRegion] of the photo's (EXIF-rotated) size, stretched to
 *     that square, NOT over the whole photo.
 *  4. Draw it with alpha 0.75 and multiply blending (web: `opacity-75 mix-blend-multiply`);
 *     in Compose: `Image(bitmap, alpha = 0.75f, contentScale = ContentScale.FillBounds)` inside a
 *     `graphicsLayer` / `drawImage(..., blendMode = BlendMode.Multiply)`.
 */

/**
 * True when the result screen should offer the CAM overlay for [prediction].
 *
 * Same rule as the web app: the tier is not [Tier.NOT_RICE] (ResultView hides the overlay for
 * not_rice, which also covers the dead_leaf / unrelated_crop abstentions) and the prediction has a
 * non-empty CAM (HeatmapOverlay renders nothing without one). There is no extra rule for healthy
 * or low confidence: those still show it.
 */
fun shouldShowHeatmap(prediction: Prediction): Boolean {
    val cam = prediction.cam7x7
    return prediction.tier != Tier.NOT_RICE && cam != null && cam.isNotEmpty()
}

/**
 * Scales a normalised CAM grid to [outW] x [outH] pixels and colours it with [heatmapColor].
 *
 * Returns `outW * outH` non-premultiplied ARGB Ints, row-major (index = `y * outW + x`), ready for
 * `Bitmap.createBitmap(pixels, outW, outH, Bitmap.Config.ARGB_8888)`.
 *
 * Scaling: the web draws the 7x7 grid into a 7x7 canvas and lets the browser stretch it with its
 * default smoothing. This does the same explicitly with bilinear interpolation on pixel centres
 * (`srcX = (x + 0.5) * gridW / outW - 0.5`, clamped at the edges) on the CAM values, then colours
 * each value. A same-size call is a plain colour map; values stay within the grid's range.
 *
 * @param cam row-major grid of [gridW] * [gridH] values in 0..1 (e.g. [Prediction.cam7x7], 7x7).
 * @throws IllegalArgumentException when a size is not positive, `cam.size != gridW * gridH`,
 *   `outW * outH` does not fit an IntArray. NaN in [cam] draws as transparent, infinity is clamped.
 */
fun heatmapArgb(cam: FloatArray, gridW: Int, gridH: Int, outW: Int, outH: Int): IntArray {
    require(gridW > 0 && gridH > 0) { "grid must be positive, got ${gridW}x$gridH" }
    require(outW > 0 && outH > 0) { "output must be positive, got ${outW}x$outH" }
    require(cam.size.toLong() == gridW.toLong() * gridH) {
        "cam has ${cam.size} values, grid ${gridW}x$gridH needs ${gridW.toLong() * gridH}"
    }
    require(outW.toLong() * outH <= MAX_OUTPUT_PIXELS) { "output ${outW}x$outH is too large" }
    // Like the web: never crash the result screen on a bad value. NaN -> 0 (transparent), +/-Inf -> 1/0.
    val g = if (cam.all { it.isFinite() }) cam else FloatArray(cam.size) { i ->
        val v = cam[i]
        if (v.isNaN()) 0f else v.coerceIn(0f, 1f)
    }

    // Per-column source indices and weights, computed once.
    val x0 = IntArray(outW)
    val x1 = IntArray(outW)
    val fx = DoubleArray(outW)
    for (x in 0 until outW) {
        val s = sourceCoord(x, gridW, outW)
        val i = s.toInt()
        x0[x] = i
        x1[x] = if (i + 1 < gridW) i + 1 else i
        fx[x] = s - i
    }

    val out = IntArray(outW * outH)
    for (y in 0 until outH) {
        val sy = sourceCoord(y, gridH, outH)
        val y0 = sy.toInt()
        val y1 = if (y0 + 1 < gridH) y0 + 1 else y0
        val fy = sy - y0
        val row0 = y0 * gridW
        val row1 = y1 * gridW
        val base = y * outW
        for (x in 0 until outW) {
            val wx = fx[x]
            val top = g[row0 + x0[x]] * (1 - wx) + g[row0 + x1[x]] * wx
            val bottom = g[row1 + x0[x]] * (1 - wx) + g[row1 + x1[x]] * wx
            out[base + x] = heatmapColorOf(top * (1 - fy) + bottom * fy)
        }
    }
    return out
}

/** Source coordinate of the centre of output pixel [i], clamped to 0..size-1. */
private fun sourceCoord(i: Int, size: Int, outSize: Int): Double {
    val s = (i + 0.5) * size / outSize - 0.5
    return if (s < 0.0) 0.0 else if (s > size - 1.0) size - 1.0 else s
}

/** 64 Mpx (256 MB of ARGB): far above any screen, keeps IntArray allocation sane. */
private const val MAX_OUTPUT_PIXELS = 64L * 1024 * 1024
