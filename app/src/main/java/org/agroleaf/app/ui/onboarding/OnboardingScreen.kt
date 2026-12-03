package org.agroleaf.app.ui.onboarding

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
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

/** One onboarding page: a title and its bullet lines. */
internal data class OnboardingPage(@StringRes val title: Int, val lines: List<Int>)

/** The three first-run pages: what it does, how to take a good photo, safety. */
internal val OnboardingPages = listOf(
    OnboardingPage(
        R.string.onb_what_title,
        listOf(R.string.onb_what_1, R.string.onb_what_2, R.string.onb_what_3),
    ),
    OnboardingPage(
        R.string.onb_photo_title,
        listOf(R.string.onb_photo_1, R.string.onb_photo_2, R.string.onb_photo_3, R.string.onb_photo_4),
    ),
    OnboardingPage(
        R.string.onb_safety_title,
        listOf(R.string.onb_safety_1, R.string.onb_safety_2, R.string.onb_safety_3),
    ),
)

/**
 * APP-UI-004 first-run onboarding. The last page has the "I understand" checkbox; [onAccept]
 * is only reachable once it is ticked.
 */
@Composable
fun OnboardingScreen(onAccept: () -> Unit, modifier: Modifier = Modifier) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    var understood by rememberSaveable { mutableStateOf(false) }
    val last = OnboardingPages.lastIndex
    val current = OnboardingPages[page]
    val stepLabel = stringResource(R.string.onb_step, page + 1, OnboardingPages.size)
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("screen_${Routes.ONBOARDING}"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stepLabel,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag("onb_step"),
        )
        Text(
            stringResource(current.title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() }.testTag("onb_title_$page"),
        )
        current.lines.forEach { line ->
            Text("• " + stringResource(line), style = MaterialTheme.typography.bodyLarge)
        }
        if (page == last) {
            val consentCd = stringResource(R.string.onb_consent_cd)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(value = understood, role = Role.Checkbox) { understood = it }
                    .semantics { contentDescription = consentCd }
                    .testTag("onb_consent"),
            ) {
                Checkbox(checked = understood, onCheckedChange = null)
                Text(
                    stringResource(R.string.onb_consent),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
        }
        Spacer(Modifier.heightIn(min = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            if (page > 0) {
                OutlinedButton(
                    onClick = { page-- },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("onb_back"),
                ) { Text(stringResource(R.string.onb_back)) }
            }
            if (page < last) {
                Button(
                    onClick = { page++ },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("onb_next"),
                ) { Text(stringResource(R.string.onb_next)) }
            } else {
                Button(
                    onClick = onAccept,
                    enabled = understood,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("onb_accept"),
                ) { Text(stringResource(R.string.onb_accept)) }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun OnboardingPreviewBn() {
    LocalizedContent(AppLanguage.BN) {
        AgroLeafTheme { Surface { OnboardingScreen(onAccept = {}) } }
    }
}

@Preview(showBackground = true, widthDp = 320, heightDp = 560)
@Composable
private fun OnboardingPreviewEnSmall() {
    LocalizedContent(AppLanguage.EN) {
        AgroLeafTheme { Surface { OnboardingScreen(onAccept = {}) } }
    }
}
