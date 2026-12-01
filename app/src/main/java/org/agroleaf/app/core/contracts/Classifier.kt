package org.agroleaf.app.core.contracts
interface Classifier { suspend fun classify(bitmap: android.graphics.Bitmap): Prediction }
