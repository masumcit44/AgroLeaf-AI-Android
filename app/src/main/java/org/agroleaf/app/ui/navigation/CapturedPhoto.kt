package org.agroleaf.app.ui.navigation

import android.graphics.Bitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Hand-off of the current photo between Capture -> QualityCheck -> Result.
 * The capture screen (CAM-001) calls [set] before navigating to [Routes.QUALITY].
 * In memory only: the photo never leaves the device.
 */
class CapturedPhoto {
    private val _bitmap = MutableStateFlow<Bitmap?>(null)
    val bitmap: StateFlow<Bitmap?> = _bitmap.asStateFlow()

    fun set(bitmap: Bitmap?) {
        _bitmap.value = bitmap
    }

    fun clear() = set(null)
}
