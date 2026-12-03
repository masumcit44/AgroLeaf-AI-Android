package org.agroleaf.app.ui.navigation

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
import org.agroleaf.app.ui.common.states.AppError

/** Progress of decoding the picked / captured image into the holder. */
sealed interface PhotoLoadState {
    data object Idle : PhotoLoadState
    data object Loading : PhotoLoadState

    /** The photo is in the holder; the capture route navigates on and calls [PhotoHolderViewModel.consumeLoaded]. */
    data object Loaded : PhotoLoadState
    data class Failed(val error: AppError) : PhotoLoadState
}

/**
 * Hand-off of the current photo between Capture -> QualityCheck -> Analysing -> Result.
 *
 * Activity-scoped (obtained with `viewModel()` in [AgroLeafRoot], outside the NavHost), so the
 * photo and an in-flight decode survive rotation / configuration changes. It does NOT survive
 * process death: a bitmap is too large for SavedStateHandle, so after the process is killed the
 * holder is empty and the quality screen shows its "no photo" placeholder until the user
 * captures again. In memory only: the photo never leaves the device.
 *
 * The photo is dropped (references released, not recycled, since screens may still share the
 * bitmap) when the user returns Home and in [onCleared].
 *
 * Generic over the photo type so the state logic is unit-testable on the JVM without Bitmaps.
 */
open class PhotoHolderViewModel<T : Any>(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val _photo = MutableStateFlow<T?>(null)
    val photo: StateFlow<T?> = _photo.asStateFlow()

    private val _loadState = MutableStateFlow<PhotoLoadState>(PhotoLoadState.Idle)
    val loadState: StateFlow<PhotoLoadState> = _loadState.asStateFlow()

    private var loadJob: Job? = null

    /** Decodes on [ioDispatcher]; failures become [PhotoLoadState.Failed]. Replaces any running load. */
    fun load(loader: suspend () -> T) {
        loadJob?.cancel()
        _loadState.value = PhotoLoadState.Loading
        loadJob = viewModelScope.launch {
            _loadState.value = try {
                _photo.value = withContext(ioDispatcher) { loader() }
                PhotoLoadState.Loaded
            } catch (e: CancellationException) {
                throw e
            } catch (_: OutOfMemoryError) {
                PhotoLoadState.Failed(AppError.OUT_OF_MEMORY)
            } catch (_: Exception) {
                PhotoLoadState.Failed(AppError.IMAGE_UNREADABLE)
            }
        }
    }

    /** Sets the photo directly (tests, samples already decoded). */
    fun set(photo: T?) {
        _photo.value = photo
    }

    /** Called once the capture route has navigated on after [PhotoLoadState.Loaded]. */
    fun consumeLoaded() {
        if (_loadState.value == PhotoLoadState.Loaded) _loadState.value = PhotoLoadState.Idle
    }

    /** Dismisses a [PhotoLoadState.Failed] so the capture screen is shown again. */
    fun dismissError() {
        if (_loadState.value is PhotoLoadState.Failed) _loadState.value = PhotoLoadState.Idle
    }

    /** Cancels any decode and drops the photo reference. */
    fun clear() {
        loadJob?.cancel()
        loadJob = null
        _photo.value = null
        _loadState.value = PhotoLoadState.Idle
    }

    /** Clears the holder when navigation lands on [route] if that route is Home. */
    fun onDestinationChanged(route: String?) {
        if (shouldClearPhotoOn(route)) clear()
    }

    override fun onCleared() {
        clear()
        super.onCleared()
    }

    companion object {
        /** The photo belongs to one diagnosis; returning Home starts a fresh one. */
        fun shouldClearPhotoOn(route: String?): Boolean = route == Routes.HOME
    }
}

/** The app's photo holder; see [PhotoHolderViewModel]. */
class CapturedPhotoViewModel : PhotoHolderViewModel<Bitmap>()
