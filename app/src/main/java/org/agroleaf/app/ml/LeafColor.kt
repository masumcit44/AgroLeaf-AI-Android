package org.agroleaf.app.ml

import kotlin.math.max
import kotlin.math.min

/** Share of pixels in a region (each 0..1), plus mean HSV saturation. */
data class LeafColorStats(
    /** Living-leaf green: hue 60-170 deg, enough saturation and value. */
    val greenRatio: Double,
    /** Dry / brown / yellow (hue 15-55 deg) or straw-coloured pixels. */
    val brownRatio: Double,
    /** Low-saturation background (sky, soil, grey) that is not straw. */
    val greyRatio: Double,
    val meanSaturation: Double,
)

/** Region of interest in pixels of the original image. */
data class LeafBox(val x: Int, val y: Int, val w: Int, val h: Int)

private val EMPTY_STATS = LeafColorStats(0.0, 0.0, 0.0, 0.0)

/**
 * Per-pixel RGB -> HSV colour analysis used for leaf screening and abstention
 * (port of `computeColorStats` in `web/src/ai/leafColor.ts`).
 *
 * Each pixel is classified, in priority order, as green, brown (incl. straw) or grey; other
 * pixels only count towards the total. Regions over [ColorBands.STRIDE_AREA_LIMIT] pixels are
 * sampled with stride 2. Alpha is ignored.
 *
 * @param argb packed ARGB pixels, row-major (as from `Bitmap.getPixels`).
 * @param box optional crop, clamped to the image; an empty region returns all zeros.
 */
fun computeColorStats(argb: IntArray, width: Int, height: Int, box: LeafBox? = null): LeafColorStats {
    val bx = if (box != null) max(0, box.x) else 0
    val by = if (box != null) max(0, box.y) else 0
    val bw = if (box != null) min(width - bx, box.w) else width
    val bh = if (box != null) min(height - by, box.h) else height
    if (bw <= 0 || bh <= 0 || width <= 0 || height <= 0) return EMPTY_STATS

    val stride = if (bw.toLong() * bh > ColorBands.STRIDE_AREA_LIMIT) 2 else 1
    var total = 0
    var greenCount = 0
    var brownCount = 0
    var greyCount = 0
    var sumSat = 0.0

    var y = by
    while (y < by + bh) {
        var x = bx
        while (x < bx + bw) {
            val px = argb[y * width + x]
            when (classifyPixel(px)) {
                PIXEL_GREEN -> greenCount++
                PIXEL_BROWN -> brownCount++
                PIXEL_GREY -> greyCount++
            }
            sumSat += saturation(px)
            total++
            x += stride
        }
        y += stride
    }

    val n = total.toDouble()
    return LeafColorStats(greenCount / n, brownCount / n, greyCount / n, sumSat / n)
}

private const val PIXEL_OTHER = 0
private const val PIXEL_GREEN = 1
private const val PIXEL_BROWN = 2
private const val PIXEL_GREY = 3

private fun red(px: Int) = ((px shr 16) and 0xFF) / 255.0
private fun green(px: Int) = ((px shr 8) and 0xFF) / 255.0
private fun blue(px: Int) = (px and 0xFF) / 255.0

/** HSV saturation of one ARGB pixel. */
private fun saturation(px: Int): Double {
    val r = red(px)
    val g = green(px)
    val b = blue(px)
    val mx = max(r, max(g, b))
    return if (mx == 0.0) 0.0 else (mx - min(r, min(g, b))) / mx
}

/** HSV hue in degrees [0, 360) of one pixel (0 for achromatic pixels). */
private fun hue(r: Double, g: Double, b: Double, mx: Double, delta: Double): Double {
    if (delta == 0.0) return 0.0
    val h = when (mx) {
        r -> 60 * (((g - b) / delta) % 6)
        g -> 60 * ((b - r) / delta + 2)
        else -> 60 * ((r - g) / delta + 4)
    }
    return if (h < 0) h + 360 else h
}

/** Green > brown (incl. straw) > grey > other, exactly as in leafColor.ts. */
private fun classifyPixel(px: Int): Int {
    val r = red(px)
    val g = green(px)
    val b = blue(px)
    val mx = max(r, max(g, b))
    val delta = mx - min(r, min(g, b))
    val v = mx
    val s = if (mx == 0.0) 0.0 else delta / mx
    val h = hue(r, g, b, mx, delta)

    val isGreen = h >= ColorBands.GREEN_HUE_MIN && h <= ColorBands.GREEN_HUE_MAX &&
        s >= ColorBands.GREEN_SAT_MIN && v >= ColorBands.GREEN_VAL_MIN
    if (isGreen) return PIXEL_GREEN

    val isStraw = s < ColorBands.STRAW_SAT_MAX && v > ColorBands.STRAW_VAL_MIN &&
        v < ColorBands.STRAW_VAL_MAX && r > g && g > b
    val isBrown = (h >= ColorBands.BROWN_HUE_MIN && h <= ColorBands.BROWN_HUE_MAX && s >= ColorBands.BROWN_SAT_MIN) ||
        isStraw
    if (isBrown) return PIXEL_BROWN

    return if (s < ColorBands.GREY_SAT_MAX && !isStraw) PIXEL_GREY else PIXEL_OTHER
}
