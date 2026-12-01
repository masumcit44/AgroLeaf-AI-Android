package org.agroleaf.app.core.contracts
interface ImageSource { suspend fun load(uri: android.net.Uri): android.graphics.Bitmap; suspend fun loadSample(assetName: String): android.graphics.Bitmap }
