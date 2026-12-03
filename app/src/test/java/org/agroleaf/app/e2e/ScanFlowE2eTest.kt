package org.agroleaf.app.e2e

import android.graphics.Bitmap
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.agroleaf.app.core.contracts.AbstainReason
import org.agroleaf.app.core.contracts.Classifier
import org.agroleaf.app.core.contracts.ImageSource
import org.agroleaf.app.core.contracts.Prediction
import org.agroleaf.app.core.contracts.Tier
import org.agroleaf.app.core.fakeBitmap
import org.agroleaf.app.core.fakes.FakeClassifier
import org.agroleaf.app.core.fakes.FakeHistoryRepository
import org.agroleaf.app.capture.SampleImages
import org.agroleaf.app.export.HistoryCsv
import org.agroleaf.app.quality.ImageQuality
import org.agroleaf.app.ui.result.AnalysisState
import org.agroleaf.app.ui.result.ResultKind
import org.agroleaf.app.ui.result.ScanAnalysisViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import javax.imageio.ImageIO

@OptIn(ExperimentalCoroutinesApi::class)
class ScanFlowE2eTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setMainDispatcher() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun resetMainDispatcher() {
        Dispatchers.resetMain()
    }

    @Test
    fun sampleQualityAndEachTierSaveFeedbackOnceAndExportToCsv() = runTest(dispatcher) {
        val source = JvmSampleImageSource()
        val sample = SampleImages.all.single { it.id == "blast" }
        val path = SampleImages.assetPath(sample.file)
        val photo = source.loadSample(path)
        assertEquals(path, source.loadedSample)
        assertNotNull(photo)

        // Quality gate on the real bundled sample pixels (what the Quality screen shows before analysis).
        val sampleFile = File("src/main/assets/$path")
        assertTrue("bundled sample missing: ${sampleFile.absolutePath}", sampleFile.isFile)
        val image = ImageIO.read(sampleFile)
        assertNotNull("cannot decode ${sample.file}", image)
        val pixels = image.getRGB(0, 0, image.width, image.height, null, 0, image.width)
        val quality = ImageQuality.assess(pixels, image.width, image.height)
        assertTrue("bundled sample must pass the quality gate: $quality", quality.isGood)
        val dark = ImageQuality.assess(IntArray(9) { 0xFF202020.toInt() }, 3, 3)
        assertTrue("a dark photo is flagged before analysis", dark.tooDark)

        val expectedKinds = mapOf(
            Tier.HIGH to ResultKind.DISEASE,
            Tier.MEDIUM to ResultKind.POSSIBLE,
            Tier.LOW to ResultKind.NOT_SURE,
            Tier.NOT_RICE to ResultKind.NOT_RICE,
        )
        for ((tier, kind) in expectedKinds) {
            val history = FakeHistoryRepository()
            val classifier = TieredFakeClassifier(tier)
            val viewModel = ScanAnalysisViewModel(
                classifier = classifier,
                history = history,
                thumbnails = null,
                now = { 1_000L + tier.ordinal },
                workDispatcher = dispatcher,
                saveDispatcher = dispatcher,
            )

            viewModel.analyse(photo)
            viewModel.analyse(photo)
            assertEquals(AnalysisState.Running, viewModel.state.value)
            advanceUntilIdle()

            val result = viewModel.state.value as AnalysisState.Done
            assertEquals(tier, result.prediction.tier)
            assertEquals(kind, result.ui.kind)
            assertTrue(viewModel.consumeNavigation())
            viewModel.analyse(photo)
            advanceUntilIdle()
            assertEquals(1, classifier.calls)

            val row = history.observeAll().first().single()
            assertEquals(result.scanId, row.id)
            assertEquals(tier, row.tier)
            assertTrue(history.setFeedback(row.id, "brown_spot", "Correction", 2_000L))
            val saved = history.observeAll().first().single()
            assertEquals("brown_spot", saved.feedbackLabel)
            assertEquals("Correction", saved.feedbackNote)

            val csv = String(HistoryCsv.toBytes(listOf(saved)), Charsets.UTF_8)
            assertTrue(csv.contains("${row.id},"))
            assertTrue(csv.contains(",${tier.name},brown_spot,Correction,"))
        }
    }
}

private class JvmSampleImageSource : ImageSource {
    var loadedSample: String? = null
        private set

    override suspend fun load(uri: Uri): Bitmap = fakeBitmap()

    override suspend fun loadSample(assetName: String): Bitmap {
        loadedSample = assetName
        return fakeBitmap()
    }
}

private class TieredFakeClassifier(private val tier: Tier) : Classifier {
    private val fake = FakeClassifier()
    var calls = 0
        private set

    override suspend fun classify(bitmap: Bitmap): Prediction {
        calls++
        return fake.classify(bitmap).copy(
            tier = tier,
            abstainReason = if (tier == Tier.NOT_RICE) AbstainReason.NOT_RICE else AbstainReason.NONE,
        )
    }
}
