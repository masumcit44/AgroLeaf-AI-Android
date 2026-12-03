package org.agroleaf.app.quality

import android.graphics.Bitmap
import androidx.core.graphics.scale
import kotlin.math.floor
import kotlin.math.roundToInt

/** Single source of truth for image-quality thresholds (same values as the reference web app). */
object QualityThresholds {
    const val TOO_DARK = 40.0
    const val TOO_BRIGHT = 220.0
    const val TOO_BLURRY = 15.0
    const val MAX_EVAL_DIM = 256
}

enum class QualityWarning { TOO_DARK, TOO_BRIGHT, TOO_BLURRY }

/**
 * Result of [ImageQuality.assess]. Warnings never block analysis: the user may always continue.
 *
 * @property brightness mean BT.601 luma (0..255), rounded to 0.1
 * @property sharpness variance of the 4-neighbour Laplacian, rounded to 0.1
 */
data class QualityReport(
    val brightness: Double,
    val sharpness: Double,
    val tooDark: Boolean,
    val tooBright: Boolean,
    val tooBlurry: Boolean,
) {
    /** Warnings in display order: dark OR bright (dark wins), then blurry. */
    fun warnings(): List<QualityWarning> = buildList {
        if (tooDark) add(QualityWarning.TOO_DARK) else if (tooBright) add(QualityWarning.TOO_BRIGHT)
        if (tooBlurry) add(QualityWarning.TOO_BLURRY)
    }

    val isGood: Boolean get() = warnings().isEmpty()
}

/**
 * Port of reference `web/src/features/quality/quality.ts` (APP-CAM-002).
 * Pure function of pixels, so it is unit-testable on the JVM via [assess] with an ARGB IntArray.
 */
object ImageQuality {

    /** Size used for evaluation: the long side is reduced to at most [QualityThresholds.MAX_EVAL_DIM]. */
    fun evalSize(width: Int, height: Int): Pair<Int, Int> {
        var w = width
        var h = height
        val max = QualityThresholds.MAX_EVAL_DIM
        if (w > max || h > max) {
            if (w >= h) {
                h = jsRound(h.toDouble() * max / w)
                w = max
            } else {
                w = jsRound(w.toDouble() * max / h)
                h = max
            }
        }
        return maxOf(1, w) to maxOf(1, h)
    }

    /** Assess an Android bitmap (downscaled first, like the web canvas path). Call off the main thread. */
    fun assess(bitmap: Bitmap): QualityReport {
        val (w, h) = evalSize(bitmap.width, bitmap.height)
        val scaled = if (w == bitmap.width && h == bitmap.height) bitmap else bitmap.scale(w, h, filter = true)
        val pixels = IntArray(w * h)
        scaled.getPixels(pixels, 0, w, 0, 0, w, h)
        if (scaled !== bitmap) scaled.recycle()
        return assess(pixels, w, h)
    }

    /** Assess ARGB pixels (`Color.argb` layout, row-major, `width * height` entries). */
    fun assess(argb: IntArray, width: Int, height: Int): QualityReport {
        val n = width * height
        if (n <= 0 || argb.isEmpty()) {
            return QualityReport(0.0, 0.0, tooDark = true, tooBright = false, tooBlurry = true)
        }
        require(argb.size >= n) { "pixel array smaller than width*height" }

        // 1. Mean luma (ITU-R BT.601). Luma is stored as float32 like the reference Float32Array.
        val luma = FloatArray(n)
        var sum = 0.0
        for (p in 0 until n) {
            val c = argb[p]
            val y = 0.299 * ((c shr 16) and 0xFF) + 0.587 * ((c shr 8) and 0xFF) + 0.114 * (c and 0xFF)
            luma[p] = y.toFloat()
            sum += y
        }
        val brightness = round1(sum / n)

        // 2. Variance of the 4-neighbour Laplacian.
        var sharpness = 0.0
        if (width >= 3 && height >= 3) {
            val count = (width - 2) * (height - 2)
            val laps = DoubleArray(count)
            var lapSum = 0.0
            var k = 0
            for (y in 1 until height - 1) {
                val row = y * width
                for (x in 1 until width - 1) {
                    val lap = luma[row - width + x].toDouble() + luma[row + width + x].toDouble() +
                        luma[row + x - 1].toDouble() + luma[row + x + 1].toDouble() - 4.0 * luma[row + x].toDouble()
                    laps[k++] = lap
                    lapSum += lap
                }
            }
            val mean = lapSum / count
            var varSum = 0.0
            for (v in laps) {
                val d = v - mean
                varSum += d * d
            }
            sharpness = round1(varSum / count)
        }

        return QualityReport(
            brightness = brightness,
            sharpness = sharpness,
            tooDark = brightness < QualityThresholds.TOO_DARK,
            tooBright = brightness > QualityThresholds.TOO_BRIGHT,
            tooBlurry = sharpness < QualityThresholds.TOO_BLURRY,
        )
    }

    /** JavaScript Math.round(v * 10) / 10 for the non-negative values used here. */
    private fun round1(v: Double): Double = floor(v * 10 + 0.5) / 10

    /** JavaScript Math.round for non-negative values. */
    private fun jsRound(v: Double): Int = floor(v + 0.5).roundToInt()
}
