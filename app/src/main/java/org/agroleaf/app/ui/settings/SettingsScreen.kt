package org.agroleaf.app.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.agroleaf.app.R
import org.agroleaf.app.ui.language.AppLanguage
import org.agroleaf.app.ui.language.LocalizedContent
import org.agroleaf.app.ui.navigation.Routes
import org.agroleaf.app.ui.theme.AgroLeafTheme

/**
 * APP-UI-004 Settings: bn/en language (LanguageStore), clear scan history (confirm dialog first;
 * [onClearHistory] is HistoryRepository.deleteAll) and show the welcome pages again.
 */
@Composable
fun SettingsScreen(
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onClearHistory: suspend () -> Unit,
    onShowOnboarding: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    var cleared by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("screen_${Routes.SETTINGS}"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.title_settings),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        SectionTitle(R.string.settings_language)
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
        SectionTitle(R.string.settings_history)
        Text(stringResource(R.string.settings_history_desc), style = MaterialTheme.typography.bodyMedium)
        val clearCd = stringResource(R.string.settings_clear_history_cd)
        SettingsButton(
            R.string.settings_clear_history,
            "settings_clear_history",
            Modifier.semantics { contentDescription = clearCd },
        ) { confirming = true }
        if (cleared) {
            Text(
                stringResource(R.string.settings_history_cleared),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("settings_cleared"),
            )
        }
        SectionTitle(R.string.settings_welcome)
        SettingsButton(R.string.settings_show_onboarding, "settings_show_onboarding", onClick = onShowOnboarding)
        SettingsButton(R.string.nav_back, "settings_back", onClick = onBack)
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.settings_clear_confirm_title)) },
            text = { Text(stringResource(R.string.settings_clear_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirming = false
                        scope.launch {
                            onClearHistory()
                            cleared = true
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("settings_clear_confirm"),
                ) { Text(stringResource(R.string.settings_clear_confirm_yes)) }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirming = false },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("settings_clear_cancel"),
                ) { Text(stringResource(R.string.settings_clear_confirm_no)) }
            },
        )
    }
}

@Composable
private fun SectionTitle(@StringRes label: Int) {
    Text(
        stringResource(label),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 8.dp).semantics { heading() },
    )
}

@Composable
private fun SettingsButton(
    @StringRes label: Int,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    OutlinedButton(onClick = onClick, modifier = modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(tag)) {
        Text(stringResource(label))
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun SettingsPreviewBn() {
    LocalizedContent(AppLanguage.BN) {
        AgroLeafTheme { Surface { SettingsScreen(AppLanguage.BN, {}, {}, {}, {}) } }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun SettingsPreviewEn() {
    LocalizedContent(AppLanguage.EN) {
        AgroLeafTheme { Surface { SettingsScreen(AppLanguage.EN, {}, {}, {}, {}) } }
    }
}
