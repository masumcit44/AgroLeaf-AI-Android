package org.agroleaf.app.ui.about

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.agroleaf.app.R
import org.agroleaf.app.ui.language.AppLanguage
import org.agroleaf.app.ui.language.LocalizedContent
import org.agroleaf.app.ui.navigation.Routes
import org.agroleaf.app.ui.theme.AgroLeafTheme

/**
 * APP-UI-004 About: app + version, team, disclaimer, privacy, credits, and a link to the
 * model page (DATA-005). [versionName] comes from [appVersionName].
 */
@Composable
fun AboutScreen(
    versionName: String,
    onAboutModel: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("screen_${Routes.ABOUT}"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        Text(stringResource(R.string.about_tagline), style = MaterialTheme.typography.bodyLarge)
        Text(
            stringResource(R.string.about_version, versionName),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.testTag("about_version"),
        )
        Text(stringResource(R.string.about_team), style = MaterialTheme.typography.bodyMedium)
        DisclaimerSection()
        PrivacySection()
        CreditsSection()
        AboutButton(R.string.title_about_model, "about_model_link", onAboutModel)
        AboutButton(R.string.nav_back, "about_back", onBack)
    }
}

@Composable
private fun AboutButton(@StringRes label: Int, tag: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(tag)) {
        Text(stringResource(label))
    }
}

/**
 * versionName of the installed app, read from the package (BuildConfig generation is off in
 * this module and build files are not ours to change). "?" if unavailable.
 */
fun appVersionName(context: Context): String = try {
    val pm = context.packageManager
    val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        pm.getPackageInfo(context.packageName, 0)
    }
    info.versionName ?: "?"
} catch (_: PackageManager.NameNotFoundException) {
    "?"
}

@Preview(showBackground = true, widthDp = 360, heightDp = 1600)
@Composable
private fun AboutPreviewBn() {
    LocalizedContent(AppLanguage.BN) {
        AgroLeafTheme { Surface { AboutScreen(versionName = "1.0.0", onAboutModel = {}, onBack = {}) } }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 1600)
@Composable
private fun AboutPreviewEn() {
    LocalizedContent(AppLanguage.EN) {
        AgroLeafTheme { Surface { AboutScreen(versionName = "1.0.0", onAboutModel = {}, onBack = {}) } }
    }
}
