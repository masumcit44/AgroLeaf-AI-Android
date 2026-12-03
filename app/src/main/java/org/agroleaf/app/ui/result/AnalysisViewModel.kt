package org.agroleaf.app.ui.result

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.agroleaf.app.core.contracts.Classifier
import org.agroleaf.app.core.contracts.HistoryRepository
import org.agroleaf.app.core.contracts.Prediction
import org.agroleaf.app.core.contracts.ScanRecord
import org.agroleaf.app.history.RoomHistoryRepository
import org.agroleaf.app.history.ThumbnailStore
import org.agroleaf.app.ml.ClassifierException
import org.agroleaf.app.ui.common.states.AppError
import java.lang.ref.WeakReference

/** Progress of classifying the held photo. */
sealed interface AnalysisState {
    data object Idle : AnalysisState
    data object Running : AnalysisState

    /** [scanId] is the history row id, or null when saving failed (the result is still shown). */
    data class Done(val prediction: Prediction, val ui: ResultUiState, val scanId: Long?) : AnalysisState
    data class Failed(val error: AppError) : AnalysisState
}

/**
 * Analysing -> Result hand-off (APP-UI-002). Activity-scoped so a running classification and the
 * finished result survive rotation and are shared by the analysing and result destinations.
 *
 * - [analyse] runs [classify] on [workDispatcher], then [save]s the result to history exactly once,
 *   then publishes [AnalysisState.Done]. Calling it again for the same photo (recomposition,
 *   rotation, coming back from the quality screen) neither re-runs nor re-saves.
 * - [consumeNavigation] is true once per finished analysis: the analysing route navigates to the
 *   result only then (no double navigation).
 * - The photo is held weakly (identity only); the photo holder owns it.
 *
 * Generic over the photo type so it is unit-testable on the JVM.
 */
open class AnalysisViewModel<T : Any>(
    private val classify: suspend (T) -> Prediction,
    private val save: suspend (T, Prediction) -> Long,
    private val workDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val saveDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val _state = MutableStateFlow<AnalysisState>(AnalysisState.Idle)
    val state: StateFlow<AnalysisState> = _state.asStateFlow()

    private var photoRef: WeakReference<T>? = null
    private var job: Job? = null
    private var navigationPending = false

    /** Starts analysing [photo] unless it is already running / done / failed for this same photo. */
    fun analyse(photo: T) {
        if (photoRef?.get() === photo) {
            when (_state.value) {
                AnalysisState.Running, is AnalysisState.Failed -> return
                is AnalysisState.Done -> {
                    navigationPending = true // re-show the same result, no new run or save
                    return
                }
                AnalysisState.Idle -> Unit
            }
        }
        start(photo)
    }

    /** Re-runs the last photo after a failure. No-op when there is none. */
    fun retry() {
        val photo = photoRef?.get() ?: return
        if (_state.value is AnalysisState.Failed || _state.value == AnalysisState.Idle) start(photo)
    }

    /** True exactly once per finished analysis; the caller then navigates to the result. */
    fun consumeNavigation(): Boolean {
        if (navigationPending && _state.value is AnalysisState.Done) {
            navigationPending = false
            return true
        }
        return false
    }

    /** Forgets the result (retake / Home). */
    fun clear() {
        job?.cancel()
        job = null
        photoRef = null
        navigationPending = false
        _state.value = AnalysisState.Idle
    }

    private fun start(photo: T) {
        job?.cancel()
        photoRef = WeakReference(photo)
        navigationPending = false
        _state.value = AnalysisState.Running
        job = viewModelScope.launch {
            val prediction = try {
                withContext(workDispatcher) { classify(photo) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: ClassifierException) {
                _state.value = AnalysisState.Failed(errorFor(e))
                return@launch
            } catch (_: OutOfMemoryError) {
                _state.value = AnalysisState.Failed(AppError.OUT_OF_MEMORY)
                return@launch
            } catch (_: Exception) {
                _state.value = AnalysisState.Failed(AppError.MODEL_LOAD_FAILED)
                return@launch
            }
            // History is a convenience: a failed save never hides the result.
            val scanId = try {
                withContext(saveDispatcher) { save(photo, prediction) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            navigationPending = true
            _state.value = AnalysisState.Done(prediction, ResultUiState.from(prediction), scanId)
        }
    }

    override fun onCleared() {
        clear()
        super.onCleared()
    }

    companion object {
        /** Classifier failure -> the shared error state shown by ErrorView. */
        fun errorFor(e: ClassifierException): AppError = when (e.reason) {
            ClassifierException.Reason.INVALID_INPUT -> AppError.IMAGE_UNREADABLE
            ClassifierException.Reason.MODEL_LOAD_FAILED,
            ClassifierException.Reason.INFERENCE_FAILED,
            ClassifierException.Reason.BAD_OUTPUT,
            ClassifierException.Reason.CLOSED,
            -> AppError.MODEL_LOAD_FAILED
        }
    }
}

/** The app's analysis ViewModel: the container's classifier + history with a DATA-003 thumbnail. */
class ScanAnalysisViewModel(
    classifier: Classifier,
    history: HistoryRepository,
    thumbnails: ThumbnailStore?,
    now: () -> Long = System::currentTimeMillis,
    workDispatcher: CoroutineDispatcher = Dispatchers.Default,
    saveDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AnalysisViewModel<Bitmap>(
    classify = { classifier.classify(it) },
    save = { bitmap, prediction -> saveToHistory(history, thumbnails, bitmap, prediction, now()) },
    workDispatcher = workDispatcher,
    saveDispatcher = saveDispatcher,
) {
    companion object {
        fun create(context: Context, classifier: Classifier, history: HistoryRepository) =
            ScanAnalysisViewModel(classifier, history, ThumbnailStore(context.applicationContext))

        /** Saves one row; the Room repository also stores top-2, abstain reason, latency. */
        suspend fun saveToHistory(
            history: HistoryRepository,
            thumbnails: ThumbnailStore?,
            bitmap: Bitmap,
            prediction: Prediction,
            timestampMs: Long,
        ): Long {
            val thumb = thumbnails?.let { store -> runCatching { store.save(bitmap) }.getOrNull() }
            return try {
                if (history is RoomHistoryRepository) {
                    history.saveScan(prediction, timestampMs, thumb)
                } else {
                    history.save(
                        ScanRecord(
                            id = 0L,
                            timestampMs = timestampMs,
                            tier = prediction.tier,
                            top1ClassId = prediction.top1.classId,
                            top1Probability = prediction.top1.probability,
                            thumbnailPath = thumb,
                        ),
                    )
                }
            } catch (e: Exception) {
                thumbnails?.delete(thumb) // no orphan thumbnail
                throw e
            }
        }
    }
}
