package org.agroleaf.app.ui.result

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.agroleaf.app.AgroLeafApp
import org.agroleaf.app.AppContainer
import org.agroleaf.app.R
import org.agroleaf.app.audio.AudioPlayer
import org.agroleaf.app.core.contracts.ContentRepository
import org.agroleaf.app.core.contracts.DiseaseCard
import org.agroleaf.app.core.contracts.Prediction
import org.agroleaf.app.ml.heatmapBitmap
import org.agroleaf.app.ui.card.Helpline
import org.agroleaf.app.ui.common.states.ErrorView
import org.agroleaf.app.ui.common.states.LoadingView
import org.agroleaf.app.ui.navigation.CaptureSource
import org.agroleaf.app.ui.navigation.Routes
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** The app's [AppContainer] (a fakes-only container in previews / tests without the app class). */
@Composable
fun rememberAppContainer(): AppContainer {
    val app = LocalActivity.current?.application ?: LocalContext.current.applicationContext
    return remember(app) { (app as? AgroLeafApp)?.container ?: AppContainer() }
}

/**
 * Activity-scoped [ScanAnalysisViewModel], shared by the analysing and result destinations and
 * kept across rotation. Falls back to the current owner when there is no activity (previews).
 */
@Composable
fun rememberScanAnalysisViewModel(container: AppContainer = rememberAppContainer()): ScanAnalysisViewModel {
    val context = LocalContext.current
    val factory = remember(container) {
        viewModelFactory {
            initializer {
                ScanAnalysisViewModel.create(context.applicationContext, container.classifier, container.historyRepository)
            }
        }
    }
    val activity = LocalActivity.current as? ComponentActivity
    return if (activity != null) viewModel(viewModelStoreOwner = activity, factory = factory) else viewModel(factory = factory)
}

/**
 * Analysing destination: classifies [photo] off the main thread with a [LoadingView]; a classifier
 * failure shows [ErrorView] (retry / retake); success calls [onDone] exactly once.
 */
@Composable
fun AnalysingRoute(
    photo: Bitmap?,
    analysis: AnalysisViewModel<Bitmap>,
    onDone: () -> Unit,
    onRetake: () -> Unit,
    onHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by analysis.state.collectAsState()
    LaunchedEffect(photo) {
        photo?.let(analysis::analyse)
        // Same photo already analysed (back from the result, then Continue again): show it, no re-run.
        if (analysis.consumeNavigation()) onDone()
    }
    LaunchedEffect(state) {
        if (state is AnalysisState.Done && analysis.consumeNavigation()) onDone()
    }
    if (photo == null && state !is AnalysisState.Done) {
        NoResultView(onRetake = onRetake, onHome = onHome, modifier = modifier)
        return
    }
    when (val s = state) {
        is AnalysisState.Failed -> ErrorView(
            error = s.error,
            onRetry = analysis::retry,
            onChooseAnotherPhoto = onRetake,
            modifier = modifier,
        )
        else -> LoadingView(modifier = modifier, message = stringResource(R.string.result_analysing_message))
    }
}

/** Result destination for the finished analysis; [NoResultView] when there is none. */
@Composable
fun ResultRoute(
    photo: Bitmap?,
    analysis: AnalysisViewModel<Bitmap>,
    contentRepository: ContentRepository,
    language: String,
    onRetake: () -> Unit,
    onHome: () -> Unit,
    onReportWrong: (scanId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by analysis.state.collectAsState()
    val done = state as? AnalysisState.Done
    if (done == null) {
        NoResultView(onRetake = onRetake, onHome = onHome, modifier = modifier)
        return
    }
    val ui = done.ui
    val cards: Map<String, DiseaseCard> = remember(ui, language, contentRepository) {
        ui.cardIds.plus(listOfNotNull(ui.primary?.classId, ui.secondary?.classId))
            .distinct()
            .mapNotNull { id -> runCatching { contentRepository.card(id, language) }.getOrNull()?.let { id to it } }
            .toMap()
    }
    val photoBitmap = remember(photo) { photo?.takeUnless { it.isRecycled }?.asImageBitmap() }
    val heatmap by produceState<ImageBitmap?>(initialValue = null, done.prediction, ui.heatmapAvailable) {
        value = if (ui.heatmapAvailable) withContext(Dispatchers.Default) { heatmapImage(done.prediction) } else null
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val player = remember(lifecycleOwner) { AudioPlayer(context, lifecycleOwner) }
    DisposableEffect(player) { onDispose { player.close() } }

    ResultScreen(
        state = ui,
        cards = cards,
        language = language,
        photo = photoBitmap,
        heatmap = heatmap,
        onPlayAudio = { player.play(ui.audioTier, ui.audioClassId) },
        onStopAudio = player::stop,
        isAudioPlaying = { player.isPlaying },
        onCallHelpline = { Helpline.dial(context) },
        onRetake = onRetake,
        onHome = onHome,
        onReportWrong = done.scanId?.let { id -> { onReportWrong(id) } },
        modifier = modifier,
    )
}

/** 224 x 224 CAM image (scaled to the crop square when drawn); null when the CAM is unusable. */
private fun heatmapImage(prediction: Prediction): ImageBitmap? {
    val cam = prediction.cam7x7 ?: return null
    val side = sqrt(cam.size.toDouble()).roundToInt()
    if (side <= 0 || side * side != cam.size) return null
    return runCatching { heatmapBitmap(cam, side, side, HEATMAP_PX, HEATMAP_PX).asImageBitmap() }.getOrNull()
}

private const val HEATMAP_PX = 224

/** Retake: back to the capture screen already on the stack, else a fresh camera capture. */
fun retakePhoto(navController: NavHostController) {
    if (!navController.popBackStack(Routes.CAPTURE, inclusive = false)) {
        navController.navigate(Routes.capture(CaptureSource.CAMERA)) {
            popUpTo(Routes.HOME) { inclusive = false }
            launchSingleTop = true
        }
    }
}
