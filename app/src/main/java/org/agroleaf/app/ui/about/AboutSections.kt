package org.agroleaf.app.ui.about

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.agroleaf.app.R

/** Disclaimer lines (APP-UI-004): screening, not a diagnosis; call 16123; no chemical doses. */
internal val DisclaimerLines = listOf(
    R.string.disclaimer_1, R.string.disclaimer_2, R.string.disclaimer_3, R.string.disclaimer_4,
)

/**
 * Privacy lines. Truthful to the Android app: no INTERNET permission, on-device model, no
 * account, no location, local Room history with clear-all, allowBackup=false.
 */
internal val PrivacyLines = listOf(
    R.string.privacy_1, R.string.privacy_2, R.string.privacy_3, R.string.privacy_4,
    R.string.privacy_5, R.string.privacy_6, R.string.privacy_7,
)

/** Credit lines (dataset and library names with their licences; not translated). */
internal val CreditLines = listOf(
    R.string.credit_ds_riceleafdiseasebd, R.string.credit_ds_banglariceleaf, R.string.credit_ds_riceleafbd,
    R.string.credit_ds_bd5, R.string.credit_ds_plantdoc, R.string.credit_ds_coco,
    R.string.credit_lib_onnxruntime, R.string.credit_lib_androidx, R.string.credit_lib_kotlin,
    R.string.credit_voice, R.string.credit_content,
)

/** A titled card with bullet lines. */
@Composable
internal fun InfoSection(
    @StringRes title: Int,
    lines: List<Int>,
    tag: String,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.surfaceVariant,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = container),
        modifier = modifier.fillMaxWidth().testTag(tag),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            lines.forEach { Text("• " + stringResource(it), style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

/** Not a diagnosis; 16123; no chemical names or doses. */
@Composable
fun DisclaimerSection(modifier: Modifier = Modifier) {
    InfoSection(
        R.string.disclaimer_title, DisclaimerLines, "about_disclaimer", modifier,
        container = MaterialTheme.colorScheme.tertiaryContainer,
    )
}

/** What the app does and does not do with data. */
@Composable
fun PrivacySection(modifier: Modifier = Modifier) {
    InfoSection(R.string.privacy_title, PrivacyLines, "about_privacy", modifier)
}

/** Datasets, libraries and content sources with their licences. */
@Composable
fun CreditsSection(modifier: Modifier = Modifier) {
    InfoSection(R.string.credits_title, CreditLines, "about_credits", modifier)
}
