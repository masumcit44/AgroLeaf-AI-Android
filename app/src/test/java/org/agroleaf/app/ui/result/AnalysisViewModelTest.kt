package org.agroleaf.app.ui.result

import android.graphics.Bitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.agroleaf.app.core.contracts.Prediction
import org.agroleaf.app.core.contracts.Tier
import org.agroleaf.app.core.fakeBitmap
import org.agroleaf.app.core.fakes.FakeClassifier
import org.agroleaf.app.core.fakes.FakeHistoryRepository
import org.agroleaf.app.ml.ClassifierException
import org.agroleaf.app.ui.common.states.AppError
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** APP-UI-002: analysing flow (classify off main, save once, navigate once, errors). */
@OptIn(ExperimentalCoroutinesApi::class)
class AnalysisViewModelTest {
    private lateinit var dispatcher: TestDispatcher

    @Before
    fun setUp() {
        dispatcher = StandardTestDispatcher()
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun scanVm(
        history: FakeHistoryRepository,
        classifier: suspend (Bitmap) -> Prediction = { FakeClassifier().classify(it) },
    ) = AnalysisViewModel(
        classify = classifier,
        save = { bmp, p -> ScanAnalysisViewModel.saveToHistory(history, null, bmp, p, 1_000L) },
        workDispatcher = dispatcher,
        saveDispatcher = dispatcher,
    )

    @Test
    fun fakeClassifierResultIsSavedOnceAndNavigatesOnce() = runTest(dispatcher) {
        val history = FakeHistoryRepository()
        val vm = scanVm(history)

        vm.analyse(fakeBitmap())
        assertEquals(AnalysisState.Running, vm.state.value)
        assertFalse(vm.consumeNavigation())
        advanceUntilIdle()

        val done = vm.state.value as AnalysisState.Done
        assertEquals(Tier.HIGH, done.prediction.tier)
        assertEquals(ResultKind.DISEASE, done.ui.kind)
        assertEquals(1L, done.scanId)
        assertTrue(vm.consumeNavigation())
        assertFalse("navigates once", vm.consumeNavigation())

        val saved = history.observeAll().first().single()
        assertEquals("blast", saved.top1ClassId)
        assertEquals(Tier.HIGH, saved.tier)
        assertEquals(1_000L, saved.timestampMs)
    }

    @Test
    fun analysingTheSamePhotoAgainNeitherReRunsNorReSaves() = runTest(dispatcher) {
        val history = FakeHistoryRepository()
        var runs = 0
        val vm = scanVm(history) { runs++; FakeClassifier().classify(it) }
        val photo = fakeBitmap()

        vm.analyse(photo)
        vm.analyse(photo) // recomposition while running
        advanceUntilIdle()
        assertTrue(vm.consumeNavigation())

        vm.analyse(photo) // back from the result, Continue again
        advanceUntilIdle()
        assertEquals(1, runs)
        assertEquals(1, history.observeAll().first().size)
        assertTrue("re-shows the same result", vm.consumeNavigation())
    }

    @Test
    fun aNewPhotoIsANewScan() = runTest(dispatcher) {
        val history = FakeHistoryRepository()
        val vm = scanVm(history)
        vm.analyse(fakeBitmap())
        advanceUntilIdle()
        vm.analyse(fakeBitmap())
        advanceUntilIdle()
        assertEquals(2, history.observeAll().first().size)
        assertEquals(2L, (vm.state.value as AnalysisState.Done).scanId)
    }

    @Test
    fun classifierExceptionShowsErrorAndRetryRecovers() = runTest(dispatcher) {
        val history = FakeHistoryRepository()
        var fail = true
        val vm = scanVm(history) {
            if (fail) throw ClassifierException(ClassifierException.Reason.MODEL_LOAD_FAILED, "no model")
            FakeClassifier().classify(it)
        }
        val photo = fakeBitmap()
        vm.analyse(photo)
        advanceUntilIdle()
        assertEquals(AnalysisState.Failed(AppError.MODEL_LOAD_FAILED), vm.state.value)
        assertFalse(vm.consumeNavigation())
        assertTrue("nothing saved on failure", history.observeAll().first().isEmpty())

        vm.analyse(photo) // recomposition does not silently retry
        advanceUntilIdle()
        assertTrue(vm.state.value is AnalysisState.Failed)

        fail = false
        vm.retry()
        advanceUntilIdle()
        assertTrue(vm.state.value is AnalysisState.Done)
        assertEquals(1, history.observeAll().first().size)
    }

    @Test
    fun classifierReasonsMapToErrorStates() {
        fun err(r: ClassifierException.Reason) = AnalysisViewModel.errorFor(ClassifierException(r, "x"))
        assertEquals(AppError.IMAGE_UNREADABLE, err(ClassifierException.Reason.INVALID_INPUT))
        assertEquals(AppError.MODEL_LOAD_FAILED, err(ClassifierException.Reason.MODEL_LOAD_FAILED))
        assertEquals(AppError.MODEL_LOAD_FAILED, err(ClassifierException.Reason.INFERENCE_FAILED))
        assertEquals(AppError.MODEL_LOAD_FAILED, err(ClassifierException.Reason.BAD_OUTPUT))
        assertEquals(AppError.MODEL_LOAD_FAILED, err(ClassifierException.Reason.CLOSED))
    }

    @Test
    fun outOfMemoryAndUnknownFailuresAreTyped() = runTest(dispatcher) {
        val history = FakeHistoryRepository()
        val oom = scanVm(history) { throw OutOfMemoryError() }
        oom.analyse(fakeBitmap())
        advanceUntilIdle()
        assertEquals(AnalysisState.Failed(AppError.OUT_OF_MEMORY), oom.state.value)

        val other = scanVm(history) { error("boom") }
        other.analyse(fakeBitmap())
        advanceUntilIdle()
        assertEquals(AnalysisState.Failed(AppError.MODEL_LOAD_FAILED), other.state.value)
    }

    @Test
    fun aFailedSaveStillShowsTheResultWithoutAScanId() = runTest(dispatcher) {
        val vm = AnalysisViewModel<Bitmap>(
            classify = { FakeClassifier().classify(it) },
            save = { _, _ -> error("disk full") },
            workDispatcher = dispatcher,
            saveDispatcher = dispatcher,
        )
        vm.analyse(fakeBitmap())
        advanceUntilIdle()
        assertNull((vm.state.value as AnalysisState.Done).scanId)
        assertTrue(vm.consumeNavigation())
    }

    @Test
    fun clearForgetsTheResult() = runTest(dispatcher) {
        val vm = scanVm(FakeHistoryRepository())
        vm.analyse(fakeBitmap())
        advanceUntilIdle()
        vm.clear()
        assertEquals(AnalysisState.Idle, vm.state.value)
        assertFalse(vm.consumeNavigation())
    }

    @Test
    fun scanAnalysisViewModelUsesTheContainerClassifierAndHistory() = runTest(dispatcher) {
        val history = FakeHistoryRepository()
        val vm = ScanAnalysisViewModel(
            classifier = FakeClassifier(),
            history = history,
            thumbnails = null,
            now = { 42L },
            workDispatcher = dispatcher,
            saveDispatcher = dispatcher,
        )
        vm.analyse(fakeBitmap())
        advanceUntilIdle()
        assertTrue(vm.state.value is AnalysisState.Done)
        assertEquals(42L, history.observeAll().first().single().timestampMs)
    }
}
