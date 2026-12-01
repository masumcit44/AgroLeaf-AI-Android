package org.agroleaf.app.core

import kotlinx.coroutines.test.runTest
import org.agroleaf.app.core.contracts.AbstainReason
import org.agroleaf.app.core.contracts.Tier
import org.agroleaf.app.core.fakes.FakeClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FakeClassifierTest {

    @Test
    fun classify_returnsFixedHighConfidenceBlast() = runTest {
        val prediction = FakeClassifier().classify(fakeBitmap())

        assertEquals(Tier.HIGH, prediction.tier)
        assertEquals("blast", prediction.top1.classId)
        assertEquals(AbstainReason.NONE, prediction.abstainReason)
    }

    @Test
    fun classify_hasSecondChoiceAndNoHeatmap() = runTest {
        val prediction = FakeClassifier().classify(fakeBitmap())

        assertNotNull(prediction.top2)
        assertNull(prediction.cam7x7)
    }

    @Test
    fun classify_probabilitiesContainTopClassAndSumToOne() = runTest {
        val prediction = FakeClassifier().classify(fakeBitmap())

        assertEquals(prediction.top1.probability, prediction.probabilities.getValue("blast"), 0.0001f)
        assertEquals(1.0f, prediction.probabilities.values.sum(), 0.0001f)
    }

    @Test
    fun classify_isDeterministic() = runTest {
        val classifier = FakeClassifier()
        val first = classifier.classify(fakeBitmap())
        val second = classifier.classify(fakeBitmap())

        assertEquals(first.tier, second.tier)
        assertEquals(first.top1, second.top1)
        assertEquals(first.probabilities, second.probabilities)
    }
}
