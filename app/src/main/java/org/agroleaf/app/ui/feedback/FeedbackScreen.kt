package org.agroleaf.app.ui.feedback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.agroleaf.app.R
import org.agroleaf.app.core.contracts.HistoryRepository
import org.agroleaf.app.core.contracts.ScanRecord
import org.agroleaf.app.core.contracts.Tier
import org.agroleaf.app.core.fakes.FakeHistoryRepository
import org.agroleaf.app.ui.common.states.LoadingView
import org.agroleaf.app.ui.history.RecordState
import org.agroleaf.app.ui.history.recordState
import org.agroleaf.app.ui.navigation.Routes
import org.agroleaf.app.ui.theme.AgroLeafTheme

/** Longest note kept (characters). */
const val FEEDBACK_NOTE_MAX = 200

/** Note as stored: trimmed, capped at [FEEDBACK_NOTE_MAX], blank -> null. */
fun normalizeFeedbackNote(raw: String): String? = raw.trim().take(FEEDBACK_NOTE_MAX).ifEmpty { null }

/**
 * APP-FB-001 "report wrong result" for one saved scan: pick what it really was (6 rice classes,
 * not rice, don't know) plus an optional short note. Saved into the record's feedback columns on
 * the IO dispatcher; [onDone] after a successful save or clear.
 */
@Composable
fun FeedbackScreen(
    repository: HistoryRepository,
    scanId: Long?,
    onDone: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    clock: () -> Long = System::currentTimeMillis,
) {
    val flow = remember(repository, scanId) { repository.recordState(scanId) }
    val state by flow.collectAsState(initial = RecordState.Loading)

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("screen_${Routes.FEEDBACK}"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.title_feedback),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        when (val s = state) {
            RecordState.Loading -> LoadingView()
            RecordState.Missing ->
                Text(stringResource(R.string.history_not_found), modifier = Modifier.testTag("feedback_not_found"))
            is RecordState.Found -> FeedbackForm(s.record, repository, clock, onDone)
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.nav_back))
        }
    }
}

@Composable
private fun FeedbackForm(record: ScanRecord, repository: HistoryRepository, clock: () -> Long, onDone: () -> Unit) {
    // Keyed on the id only, so later emissions (e.g. after saving) do not reset what the user typed.
    var choiceId by rememberSaveable(record.id) { mutableStateOf(record.feedbackLabel) }
    var note by rememberSaveable(record.id) { mutableStateOf(record.feedbackNote.orEmpty()) }
    var saving by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Boolean?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(result) {
        if (result == true) onDone()
    }

    fun submit(label: String?, text: String?) {
        saving = true
        scope.launch {
            val ok = runCatching {
                withContext(Dispatchers.IO) {
                    repository.setFeedback(record.id, label, text, if (label == null) null else clock())
                }
            }.getOrDefault(false)
            saving = false
            result = ok
        }
    }

    Text(
        stringResource(R.string.feedback_predicted, stringResource(classLabelRes(record.top1ClassId))),
        style = MaterialTheme.typography.bodyLarge,
    )
    Text(
        stringResource(R.string.feedback_question),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.semantics { heading() },
    )
    Column(Modifier.selectableGroup()) {
        FeedbackChoice.entries.forEach { choice ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .selectable(selected = choice.id == choiceId, role = Role.RadioButton) { choiceId = choice.id }
                    .testTag("feedback_choice_${choice.id}"),
            ) {
                RadioButton(selected = choice.id == choiceId, onClick = null)
                Text(stringResource(choice.label), modifier = Modifier.padding(start = 12.dp))
            }
        }
    }
    OutlinedTextField(
        value = note,
        onValueChange = { note = it.take(FEEDBACK_NOTE_MAX) },
        label = { Text(stringResource(R.string.feedback_note_label)) },
        placeholder = { Text(stringResource(R.string.feedback_note_hint)) },
        supportingText = {
            Text(stringResource(R.string.feedback_note_counter, note.length, FEEDBACK_NOTE_MAX))
        },
        maxLines = 4,
        modifier = Modifier.fillMaxWidth().testTag("feedback_note"),
    )
    Text(stringResource(R.string.feedback_privacy), style = MaterialTheme.typography.bodySmall)
    if (result == false) {
        Text(stringResource(R.string.feedback_save_failed), color = MaterialTheme.colorScheme.error)
    }
    Button(
        onClick = { submit(choiceId, normalizeFeedbackNote(note)) },
        enabled = choiceId != null && !saving,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("feedback_save"),
    ) { Text(stringResource(R.string.feedback_save)) }
    if (record.feedbackLabel != null) {
        TextButton(
            onClick = { submit(null, null) },
            enabled = !saving,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("feedback_clear"),
        ) { Text(stringResource(R.string.feedback_clear)) }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 900)
@Composable
private fun FeedbackPreview() {
    val repo = remember {
        FakeHistoryRepository().also {
            kotlinx.coroutines.runBlocking { it.save(ScanRecord(0, 1_700_000_000_000, Tier.MEDIUM, "blast", 0.6f, null)) }
        }
    }
    AgroLeafTheme { FeedbackScreen(repo, scanId = 1L, onDone = {}, onBack = {}) }
}
