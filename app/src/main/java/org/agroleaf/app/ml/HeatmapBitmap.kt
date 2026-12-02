package org.agroleaf.app.ml

import android.graphics.Bitmap

/**
 * [heatmapArgb] as an ARGB_8888 [Bitmap] of [outW] x [outH], ready to draw over the photo's
 * [cropRegion] (alpha 0.75, multiply blending; see HeatmapData.kt). Call off the main thread for
 * large sizes. Compose: `heatmapBitmap(...).asImageBitmap()`.
 */
fun heatmapBitmap(cam: FloatArray, gridW: Int, gridH: Int, outW: Int, outH: Int): Bitmap =
    Bitmap.createBitmap(heatmapArgb(cam, gridW, gridH, outW, outH), outW, outH, Bitmap.Config.ARGB_8888)
