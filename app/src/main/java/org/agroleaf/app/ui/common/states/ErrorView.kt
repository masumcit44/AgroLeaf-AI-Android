package org.agroleaf.app.ui.common.states

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.agroleaf.app.R

/**
 * APP-UI-003 error and offline-assurance component using MaterialTheme defaults.
 * Shows the localized Bangla/English error message, recovery guidance, and Retry /
 * Choose Another Photo actions in a scrollable layout safe for small screens.
 */
@Composable
fun ErrorView(
    error: AppError,
    onRetry: () -> Unit,
    onChooseAnotherPhoto: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
            .testTag("states_error_view"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite },
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(error.titleRes),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.semantics { heading() }.testTag("states_error_title"),
                )
                Text(
                    text = stringResource(error.messageRes),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.testTag("states_error_message"),
                )
                Text(
                    text = stringResource(error.actionRes),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.testTag("states_error_action_hint"),
                )
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Text(
                text = stringResource(R.string.states_error_banner_offline_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp),
            )
        }

        Text(
            text = stringResource(R.string.states_help_hint),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.testTag("states_help_hint"),
        )

        if (error.primaryAction == ErrorRecoveryAction.CHOOSE_ANOTHER_PHOTO) {
            StateActionButton(
                textRes = R.string.states_action_choose_another_photo,
                testTag = "states_error_choose_photo",
                primary = true,
                onClick = onChooseAnotherPhoto,
            )
            StateActionButton(
                textRes = R.string.states_action_retry,
                testTag = "states_error_retry",
                primary = false,
                onClick = onRetry,
            )
        } else {
            StateActionButton(
                textRes = R.string.states_action_retry,
                testTag = "states_error_retry",
                primary = true,
                onClick = onRetry,
            )
            StateActionButton(
                textRes = R.string.states_action_choose_another_photo,
                testTag = "states_error_choose_photo",
                primary = false,
                onClick = onChooseAnotherPhoto,
            )
        }
    }
}

@Composable
private fun StateActionButton(
    textRes: Int,
    testTag: String,
    primary: Boolean,
    onClick: () -> Unit,
) {
    val buttonModifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .testTag(testTag)
    if (primary) {
        Button(onClick = onClick, modifier = buttonModifier) {
            Text(stringResource(textRes))
        }
    } else {
        OutlinedButton(onClick = onClick, modifier = buttonModifier) {
            Text(stringResource(textRes))
        }
    }
}

@Preview(showBackground = true, name = "Error - model load")
@Composable
private fun ErrorViewModelLoadPreview() {
    MaterialTheme { ErrorView(AppError.MODEL_LOAD_FAILED, onRetry = {}, onChooseAnotherPhoto = {}) }
}

@Preview(showBackground = true, name = "Error - image unreadable (bn)", locale = "bn", widthDp = 320)
@Composable
private fun ErrorViewImageUnreadableBnPreview() {
    MaterialTheme { ErrorView(AppError.IMAGE_UNREADABLE, onRetry = {}, onChooseAnotherPhoto = {}) }
}
