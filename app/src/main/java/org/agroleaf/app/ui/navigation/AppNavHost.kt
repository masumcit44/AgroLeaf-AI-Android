package org.agroleaf.app.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.lifecycle.viewmodel.compose.viewModel
import org.agroleaf.app.core.contracts.HistoryRepository
import org.agroleaf.app.core.contracts.ImageSource
import org.agroleaf.app.core.fakes.FakeHistoryRepository
import org.agroleaf.app.core.fakes.FakeImageSource
import org.agroleaf.app.ui.capture.CaptureScreen
import org.agroleaf.app.ui.common.states.ErrorView
import org.agroleaf.app.ui.common.states.LoadingView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.agroleaf.app.R
import org.agroleaf.app.quality.ImageQuality
import org.agroleaf.app.quality.QualityReport
import org.agroleaf.app.ui.feedback.FeedbackScreen
import org.agroleaf.app.ui.history.HistoryDetailScreen
import org.agroleaf.app.ui.history.HistoryScreen
import org.agroleaf.app.ui.history.parseScanId
import org.agroleaf.app.ui.history.rememberHistoryRepository
import org.agroleaf.app.ui.home.HomeScreen
import org.agroleaf.app.ui.language.AppLanguage
import org.agroleaf.app.ui.language.InMemoryLanguageStore
import org.agroleaf.app.ui.language.LanguageStore
import org.agroleaf.app.ui.language.LocalizedContent
import org.agroleaf.app.ui.about.AboutScreen
import org.agroleaf.app.ui.about.appVersionName
import org.agroleaf.app.ui.onboarding.ConsentStore
import org.agroleaf.app.ui.onboarding.InMemoryConsentStore
import org.agroleaf.app.ui.onboarding.OnboardingScreen
import org.agroleaf.app.ui.onboarding.StartDestination
import org.agroleaf.app.ui.quality.QualityCheckScreen
import org.agroleaf.app.ui.settings.SettingsScreen
import kotlinx.coroutines.flow.first
import androidx.compose.ui.platform.LocalContext
import org.agroleaf.app.ui.theme.AgroLeafTheme

/**
 * App root: language (DataStore), theme, edge-to-edge insets and the NavHost.
 * The Scaffold applies the system-bar insets once, so screens do not add their own.
 */
@Composable
fun AgroLeafRoot(
    languageStore: LanguageStore,
    imageSource: ImageSource,
    // Called outside the NavHost, so this is scoped to the activity's ViewModelStore.
    photoHolder: CapturedPhotoViewModel = viewModel(),
    navController: NavHostController = rememberNavController(),
    // APP-UI-004: consent flag (start on onboarding until given) and history for Settings.
    // Defaults keep previews / older tests on Home with an in-memory history.
    consentStore: ConsentStore = remember { InMemoryConsentStore(accepted = true) },
    historyRepository: HistoryRepository = remember { FakeHistoryRepository() },
) {
    val language by languageStore.language.collectAsState(initial = null)
    val current = language
    // Resolved once from the stored flag: a later change must not swap the NavHost graph.
    val start by produceState<String?>(initialValue = null, consentStore) {
        value = StartDestination.resolve(consentStore.accepted.first())
    }
    val startRoute = start
    if (current == null || startRoute == null) {
        // First DataStore read (a few ms): render nothing rather than flash the wrong language.
        AgroLeafTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {} }
        return
    }
    val scope = rememberCoroutineScope()
    val setLanguage: (AppLanguage) -> Unit = { scope.launch { languageStore.set(it) } }
    val acceptConsent: () -> Unit = { scope.launch { consentStore.accept() } }
    LocalizedContent(current) {
        AgroLeafTheme {
            Scaffold(containerColor = MaterialTheme.colorScheme.background) { insets ->
                AppNavHost(
                    navController = navController,
                    language = current,
                    onLanguageChange = setLanguage,
                    imageSource = imageSource,
                    photoHolder = photoHolder,
                    modifier = Modifier.padding(insets),
                    startDestination = startRoute,
                    onConsentAccepted = acceptConsent,
                    // IO: thumbnail files are deleted on the caller's dispatcher. NonCancellable:
                    // leaving Settings mid-delete must not leave orphan photo files behind.
                    onClearHistory = {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO + kotlinx.coroutines.NonCancellable) {
                            historyRepository.deleteAll()
                        }
                    },
                )
            }
        }
    }
}

/**
 * Every route in [Routes] with its destination. Placeholders belong to other owners:
 * replace only the body of your own `composable(...)` block.
 */
@Composable
fun AppNavHost(
    navController: NavHostController,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    imageSource: ImageSource,
    photoHolder: CapturedPhotoViewModel,
    modifier: Modifier = Modifier,
    startDestination: String = Routes.START,
    onConsentAccepted: () -> Unit = {},
    onClearHistory: suspend () -> Unit = {},
) {
    val back: () -> Unit = { navController.popBackStack() }
    val go: (String) -> Unit = { navController.navigateSingleTop(it) }
    val home: () -> Unit = { navController.navigateHome() }
    // Returning Home ends the current diagnosis: drop the photo.
    LaunchedEffect(navController, photoHolder) {
        navController.currentBackStackEntryFlow.collect { photoHolder.onDestinationChanged(it.destination.route) }
    }
    NavHost(navController = navController, startDestination = startDestination, modifier = modifier) {
        composable(Routes.ONBOARDING) {
            // APP-UI-004: accepting stores consent and replaces the whole stack with Home.
            OnboardingScreen(onAccept = {
                onConsentAccepted()
                navController.navigate(Routes.HOME) {
                    popUpTo(navController.graph.id) { inclusive = true }
                    launchSingleTop = true
                }
            })
        }
        composable(Routes.HOME) {
            HomeScreen(
                onTakePhoto = { go(Routes.capture(CaptureSource.CAMERA)) },
                onPickGallery = { go(Routes.capture(CaptureSource.GALLERY)) },
                onHistory = { go(Routes.HISTORY) },
                onAbout = { go(Routes.ABOUT) },
                onSettings = { go(Routes.SETTINGS) },
                onToggleLanguage = { onLanguageChange(language.toggled()) },
            )
        }
        // Camera / gallery / samples (CAM-001), decode via imageSource, then the quality check.
        composable(
            Routes.CAPTURE,
            arguments = listOf(navArgument(Routes.ARG_SOURCE) { type = NavType.StringType }),
        ) { entry ->
            val source = CaptureSource.fromRouteValue(entry.arguments?.getString(Routes.ARG_SOURCE))
            CaptureRoute(
                source = source,
                imageSource = imageSource,
                photoHolder = photoHolder,
                onLoaded = { go(Routes.QUALITY) },
                onBack = back,
            )
        }
        composable(Routes.QUALITY) {
            QualityRoute(
                photoHolder = photoHolder,
                onRetake = back,
                onContinue = { go(Routes.ANALYSING) },
                onBack = back,
            )
        }
        // APP-UI-002: classify the held photo off the main thread, then the result (once).
        composable(Routes.ANALYSING) {
            val analysis = org.agroleaf.app.ui.result.rememberScanAnalysisViewModel()
            val photo by photoHolder.photo.collectAsState()
            org.agroleaf.app.ui.result.AnalysingRoute(
                photo = photo,
                analysis = analysis,
                onDone = {
                    navController.navigate(Routes.RESULT) {
                        popUpTo(Routes.ANALYSING) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onRetake = { analysis.clear(); org.agroleaf.app.ui.result.retakePhoto(navController) },
                onHome = { analysis.clear(); home() },
                modifier = Modifier.testTag("screen_${Routes.ANALYSING}"),
            )
        }
        // APP-UI-002: confidence-aware result (HIGH / MEDIUM / LOW / NOT_RICE), saved to history once.
        composable(Routes.RESULT) {
            val container = org.agroleaf.app.ui.result.rememberAppContainer()
            val analysis = org.agroleaf.app.ui.result.rememberScanAnalysisViewModel(container)
            val photo by photoHolder.photo.collectAsState()
            org.agroleaf.app.ui.result.ResultRoute(
                photo = photo,
                analysis = analysis,
                contentRepository = container.contentRepository,
                language = language.tag,
                onRetake = { analysis.clear(); org.agroleaf.app.ui.result.retakePhoto(navController) },
                onHome = { analysis.clear(); home() },
                onReportWrong = { scanId -> go(Routes.feedback(scanId)) },
                modifier = Modifier.testTag("screen_${Routes.RESULT}"),
            )
        }
        // APP-FB-001: history list, detail (report wrong / delete) and CSV export.
        composable(Routes.HISTORY) {
            HistoryScreen(
                repository = rememberHistoryRepository(),
                onOpen = { go(Routes.historyDetail(it)) },
                onBack = back,
            )
        }
        composable(
            Routes.HISTORY_DETAIL,
            arguments = listOf(navArgument(Routes.ARG_SCAN_ID) { type = NavType.StringType }),
        ) { entry ->
            HistoryDetailScreen(
                repository = rememberHistoryRepository(),
                scanId = parseScanId(entry.arguments?.getString(Routes.ARG_SCAN_ID)),
                onReportWrong = { go(Routes.feedback(it)) },
                onDeleted = back,
                onBack = back,
            )
        }
        composable(Routes.ABOUT_MODEL) {
            org.agroleaf.app.ui.aboutmodel.AboutModelRoute(language = language, onBack = back)
        }
        composable(Routes.ABOUT) {
            val context = LocalContext.current
            val version = remember(context) { appVersionName(context) }
            AboutScreen(versionName = version, onAboutModel = { go(Routes.ABOUT_MODEL) }, onBack = back)
        }
        // APP-FB-001: "what was it really?" for one saved scan (route arg = history record id).
        composable(
            Routes.FEEDBACK,
            arguments = listOf(navArgument(Routes.ARG_SCAN_ID) { type = NavType.StringType }),
        ) { entry ->
            FeedbackScreen(
                repository = rememberHistoryRepository(),
                scanId = parseScanId(entry.arguments?.getString(Routes.ARG_SCAN_ID)),
                onDone = back,
                onBack = back,
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                language = language,
                onLanguageChange = onLanguageChange,
                onClearHistory = onClearHistory,
                onShowOnboarding = { go(Routes.ONBOARDING) },
                onBack = back,
            )
        }
    }
}

/** Navigates to [route] without stacking a second copy of it on top. */
fun NavHostController.navigateSingleTop(route: String) {
    navigate(route) { launchSingleTop = true }
}

/** Back to Home, popping everything above it (Home itself stays: inclusive = false). */
fun NavHostController.navigateHome() {
    navigate(Routes.HOME) {
        popUpTo(Routes.HOME) { inclusive = false }
        launchSingleTop = true
    }
}

/**
 * Capture destination: shows [CaptureScreen]; a chosen image is decoded off the main thread
 * (in the activity-scoped [photoHolder], so it survives rotation) with a [LoadingView], an
 * [ErrorView] on failure, and [onLoaded] once the bitmap is in the holder.
 *
 * [source] = gallery shows the same screen: CaptureScreen does not expose an auto-launch of
 * the Photo Picker, so the user taps its gallery button.
 */
@Composable
private fun CaptureRoute(
    source: CaptureSource,
    imageSource: ImageSource,
    photoHolder: CapturedPhotoViewModel,
    onLoaded: () -> Unit,
    onBack: () -> Unit,
) {
    val state by photoHolder.loadState.collectAsState()
    val tagged = Modifier.testTag("screen_${Routes.capture(source)}")
    LaunchedEffect(state) {
        if (state == PhotoLoadState.Loaded) {
            photoHolder.consumeLoaded()
            onLoaded()
        }
    }
    when (val s = state) {
        PhotoLoadState.Loading, PhotoLoadState.Loaded -> LoadingView(modifier = tagged)
        is PhotoLoadState.Failed -> ErrorView(
            error = s.error,
            onRetry = photoHolder::dismissError,
            onChooseAnotherPhoto = photoHolder::dismissError,
            modifier = tagged,
        )
        PhotoLoadState.Idle -> CaptureScreen(
            onImage = { uri -> photoHolder.load { imageSource.load(uri) } },
            onBack = onBack,
            modifier = tagged,
        )
    }
}

/** Quality check for the captured photo; a placeholder if the holder is empty (e.g. after process death). */
@Composable
private fun QualityRoute(
    photoHolder: CapturedPhotoViewModel,
    onRetake: () -> Unit,
    onContinue: () -> Unit,
    onBack: () -> Unit,
) {
    val bitmap by photoHolder.photo.collectAsState()
    val photo = bitmap
    if (photo == null) {
        PlaceholderScreen(R.string.title_quality, Routes.QUALITY, onBack = onBack) {
            PlaceholderLink(R.string.title_analysing, onContinue)
        }
        return
    }
    val report by produceState<QualityReport?>(initialValue = null, photo) {
        value = withContext(Dispatchers.Default) { ImageQuality.assess(photo) }
    }
    report?.let { QualityCheckScreen(bitmap = photo, report = it, onRetake = onRetake, onContinue = onContinue) }
}

/** Generic placeholder destination: title, route name, back button and optional forward links. */
@Composable
fun PlaceholderScreen(
    @StringRes title: Int,
    route: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    links: @Composable () -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("screen_$route"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        Text(stringResource(R.string.placeholder_coming), style = MaterialTheme.typography.bodyLarge)
        links()
        PlaceholderLink(R.string.nav_back, onBack)
    }
}

@Composable
private fun PlaceholderLink(@StringRes label: Int, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(stringResource(label))
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun RootPreview() {
    AgroLeafRoot(languageStore = remember { InMemoryLanguageStore() }, imageSource = remember { FakeImageSource() })
}
