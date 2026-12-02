package org.agroleaf.app.core.fakes

import android.graphics.Bitmap
import org.agroleaf.app.core.contracts.AbstainReason
import org.agroleaf.app.core.contracts.ClassScore
import org.agroleaf.app.core.contracts.Classifier
import org.agroleaf.app.core.contracts.Prediction
import org.agroleaf.app.core.contracts.Tier

/** Always answers with a confident "blast" result so UI work does not wait for the real model. */
class FakeClassifier : Classifier {
    override suspend fun classify(bitmap: Bitmap): Prediction = Prediction(
        tier = Tier.HIGH,
        top1 = ClassScore(classId = "blast", probability = 0.92f),
        top2 = ClassScore(classId = "brown_spot", probability = 0.05f),
        probabilities = mapOf(
            "blast" to 0.92f,
            "brown_spot" to 0.05f,
            "healthy" to 0.03f,
        ),
        abstainReason = AbstainReason.NONE,
        cam7x7 = null,
        inferenceMs = 1L,
    )
}
