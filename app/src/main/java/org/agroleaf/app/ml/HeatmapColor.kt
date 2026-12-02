package org.agroleaf.app.ml

import kotlin.math.floor
import kotlin.math.min

/*
 * Port of web/src/features/result/heatmapColor.ts (AgroLeaf web app). Pure Kotlin, no android.*.
 */

/**
 * Where the CAM belongs on the original photo.
 *
 * The model resizes the shorter side to 256 and centre-crops 224x224, so the CAM covers only a
 * centred square of side `(224 / 256) * min(w, h)` of the photo, not the whole photo. Draw the
 * heat-map bitmap stretched into this square (pixels: [left], [top], [side]; or the percents of
 * the displayed photo size: [leftPercent], [topPercent], [widthPercent], [heightPercent]).
 */
data class CropRegion(
    val side: Double,
    val left: Double,
    val top: Double,
    val leftPercent: Double,
    val topPercent: Double,
    val widthPercent: Double,
    val heightPercent: Double,
)

/**
 * Model crop region for a photo of [w] x [h] pixels (after EXIF rotation, i.e. as displayed).
 * A zero width/height gives 0 % offsets and 100 % size, as the reference does.
 */
fun cropRegion(w: Double, h: Double): CropRegion {
    val side = (224.0 / 256.0) * min(w, h)
    val left = (w - side) / 2
    val top = (h - side) / 2
    return CropRegion(
        side = side,
        left = left,
        top = top,
        leftPercent = if (w > 0) left / w * 100 else 0.0,
        topPercent = if (h > 0) top / h * 100 else 0.0,
        widthPercent = if (w > 0) side / w * 100 else 100.0,
        heightPercent = if (h > 0) side / h * 100 else 100.0,
    )
}

/**
 * Colour of one normalised CAM value as a non-premultiplied ARGB Int (the layout of
 * `android.graphics.Color` / `Bitmap.Config.ARGB_8888`).
 *
 * Identical to the web `heatmapToRGBA`: the value is clamped to 0..1, then
 * `r = 255, g = round(255 * (1 - v)), b = 0, a = round(255 * v)`, so 0 is fully transparent,
 * 0.5 is half-transparent orange and 1 is opaque red. Low values fade out by alpha; there is no
 * hard cut-off. NaN gives a fully transparent pixel (as the web typed-array path does).
 */
fun heatmapColor(value: Float): Int = heatmapColorOf(value.toDouble())

/** [heatmapColor] for every value, same order (row-major for a CAM grid). */
fun heatmapColors(values: FloatArray): IntArray = IntArray(values.size) { heatmapColor(values[it]) }

internal fun heatmapColorOf(value: Double): Int {
    if (value.isNaN()) return 0x00FF0000
    val v = if (value < 0.0) 0.0 else if (value > 1.0) 1.0 else value
    val g = jsRound(255 * (1 - v))
    val a = jsRound(v * 255)
    return (a shl 24) or (0xFF shl 16) or (g shl 8)
}

/** JavaScript `Math.round` for finite values: halves round towards +infinity. */
private fun jsRound(x: Double): Int = floor(x + 0.5).toInt()
