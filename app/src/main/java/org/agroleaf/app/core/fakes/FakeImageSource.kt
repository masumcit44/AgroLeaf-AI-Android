package org.agroleaf.app.core.fakes

import android.graphics.Bitmap
import android.net.Uri
import androidx.core.graphics.createBitmap
import org.agroleaf.app.core.contracts.ImageSource

/** Returns a blank 224x224 bitmap, the model's input size. */
class FakeImageSource : ImageSource {
    override suspend fun load(uri: Uri): Bitmap = blank()

    override suspend fun loadSample(assetName: String): Bitmap = blank()

    private fun blank(): Bitmap = createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)

    private companion object {
        const val SIZE = 224
    }
}
