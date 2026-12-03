package org.agroleaf.app.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.agroleaf.app.R
import org.agroleaf.app.quality.ImageQuality
import org.agroleaf.app.quality.QualityReport
import org.agroleaf.app.ui.home.HomeScreen
import org.agroleaf.app.ui.language.AppLanguage
import org.agroleaf.app.ui.language.InMemoryLanguageStore
import org.agroleaf.app.ui.language.LanguageStore
import org.agroleaf.app.ui.language.LocalizedContent
import org.agroleaf.app.ui.quality.QualityCheckScreen
import org.agroleaf.app.ui.theme.AgroLeafTheme

/**
 * App root: language (DataStore), theme, edge-to-edge insets and the NavHost.
 * The Scaffold applies the system-bar insets once, so screens do not add their own.
 */
@Composable
fun AgroLeafRoot(
    languageStore: LanguageStore,
    capturedPhoto: CapturedPhoto = remember { CapturedPhoto() },
    navController: NavHostController = rememberNavController(),
) {
    val language by languageStore.language.collectAsState(initial = null)
    val current = language
    if (current == null) {
        // First DataStore read (a few ms): render nothing rather than flash the wrong language.
        AgroLeafTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {} }
        return
    }
    val scope = rememberCoroutineScope()
    val setLanguage: (AppLanguage) -> Unit = { scope.launch { languageStore.set(it) } }
    LocalizedContent(current) {
        AgroLeafTheme {
            Scaffold(containerColor = MaterialTheme.colorScheme.background) { insets ->
                AppNavHost(
                    navController = navController,
                    language = current,
                    onLanguageChange = setLanguage,
                    capturedPhoto = capturedPhoto,
                    modifier = Modifier.padding(insets),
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
    capturedPhoto: CapturedPhoto,
    modifier: Modifier = Modifier,
) {
    val back: () -> Unit = { navController.popBackStack() }
    NavHost(navController = navController, startDestination = Routes.START, modifier = modifier) {
        composable(Routes.ONBOARDING) {
            PlaceholderScreen(R.string.title_onboarding, Routes.ONBOARDING, onBack = back)
        }
        composable(Routes.HOME) {
            HomeScreen(
                onTakePhoto = { navController.navigate(Routes.capture(CaptureSource.CAMERA)) },
                onPickGallery = { navController.navigate(Routes.capture(CaptureSource.GALLERY)) },
                onHistory = { navController.navigate(Routes.HISTORY) },
                onAbout = { navController.navigate(Routes.ABOUT) },
                onSettings = { navController.navigate(Routes.SETTINGS) },
                onToggleLanguage = { onLanguageChange(language.toggled()) },
            )
        }
        // CAM-001 owns this destination: camera preview or gallery picker, then
        // capturedPhoto.set(bitmap) and navigate(Routes.QUALITY).
        composable(
            Routes.CAPTURE,
            arguments = listOf(navArgument(Routes.ARG_SOURCE) { type = NavType.StringType }),
        ) { entry ->
            val source = CaptureSource.fromRouteValue(entry.arguments?.getString(Routes.ARG_SOURCE))
            val title = if (source == CaptureSource.CAMERA) R.string.title_capture_camera else R.string.title_capture_gallery
            PlaceholderScreen(title, Routes.capture(source), onBack = back) {
                PlaceholderLink(R.string.title_quality) { navController.navigate(Routes.QUALITY) }
            }
        }
        composable(Routes.QUALITY) {
            QualityRoute(
                capturedPhoto = capturedPhoto,
                onRetake = back,
                onContinue = { navController.navigate(Routes.ANALYSING) },
                onBack = back,
            )
        }
        composable(Routes.ANALYSING) {
            PlaceholderScreen(R.string.title_analysing, Routes.ANALYSING, onBack = back) {
                PlaceholderLink(R.string.title_result) { navController.navigate(Routes.RESULT) }
            }
        }
        composable(Routes.RESULT) {
            PlaceholderScreen(R.string.title_result, Routes.RESULT, onBack = back) {
                PlaceholderLink(R.string.title_feedback) { navController.navigate(Routes.FEEDBACK) }
            }
        }
        composable(Routes.HISTORY) {
            PlaceholderScreen(R.string.title_history, Routes.HISTORY, onBack = back) {
                PlaceholderLink(R.string.title_result) { navController.navigate(Routes.RESULT) }
            }
        }
        composable(Routes.ABOUT_MODEL) {
            PlaceholderScreen(R.string.title_about_model, Routes.ABOUT_MODEL, onBack = back)
        }
        composable(Routes.ABOUT) {
            PlaceholderScreen(R.string.title_about, Routes.ABOUT, onBack = back) {
                PlaceholderLink(R.string.title_about_model) { navController.navigate(Routes.ABOUT_MODEL) }
                PlaceholderLink(R.string.title_onboarding) { navController.navigate(Routes.ONBOARDING) }
            }
        }
        composable(Routes.FEEDBACK) {
            PlaceholderScreen(R.string.title_feedback, Routes.FEEDBACK, onBack = back)
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(language = language, onLanguageChange = onLanguageChange, onBack = back)
        }
    }
}

/** Quality check for the captured photo; a placeholder until CAM-001 supplies a photo. */
@Composable
private fun QualityRoute(
    capturedPhoto: CapturedPhoto,
    onRetake: () -> Unit,
    onContinue: () -> Unit,
    onBack: () -> Unit,
) {
    val bitmap by capturedPhoto.bitmap.collectAsState()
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

/** Settings: the bn/en language choice (stored in DataStore, applied immediately). */
@Composable
fun SettingsScreen(language: AppLanguage, onLanguageChange: (AppLanguage) -> Unit, onBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp).testTag("screen_${Routes.SETTINGS}"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.title_settings),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleMedium)
        listOf(AppLanguage.BN to R.string.lang_bn, AppLanguage.EN to R.string.lang_en).forEach { (lang, label) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .selectable(selected = lang == language, role = Role.RadioButton) { onLanguageChange(lang) }
                    .testTag("settings_lang_${lang.tag}"),
            ) {
                RadioButton(selected = lang == language, onClick = null)
                Text(stringResource(label), modifier = Modifier.padding(start = 12.dp))
            }
        }
        Box(Modifier.padding(top = 8.dp)) { PlaceholderLink(R.string.nav_back, onBack) }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun PlaceholderPreview() {
    AgroLeafTheme { PlaceholderScreen(R.string.title_result, Routes.RESULT, onBack = {}) }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun SettingsPreview() {
    LocalizedContent(AppLanguage.BN) {
        AgroLeafTheme { SettingsScreen(AppLanguage.BN, {}, {}) }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun RootPreview() {
    AgroLeafRoot(languageStore = remember { InMemoryLanguageStore() })
}
