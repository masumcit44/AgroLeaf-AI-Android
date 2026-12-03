package org.agroleaf.app.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.agroleaf.app.R
import org.agroleaf.app.core.contracts.HistoryRepository
import org.agroleaf.app.core.contracts.ScanRecord
import org.agroleaf.app.ui.common.states.LoadingView
import org.agroleaf.app.ui.feedback.classLabelRes
import org.agroleaf.app.ui.feedback.tierLabelRes
import org.agroleaf.app.ui.navigation.Routes
import kotlin.math.roundToInt

/** Load state of one record: still loading, missing, or found. */
sealed interface RecordState {
    data object Loading : RecordState
    data object Missing : RecordState
    data class Found(val record: ScanRecord) : RecordState
}

/** Observes one record as [RecordState] (an invalid id is [RecordState.Missing] at once). */
fun HistoryRepository.recordState(scanId: Long?): Flow<RecordState> =
    if (scanId == null) {
        flowOf(RecordState.Missing)
    } else {
        observeRecord(scanId).map { r -> r?.let { RecordState.Found(it) } ?: RecordState.Missing }
    }

/**
 * APP-FB-001 history detail: read-only summary of one saved scan, "report wrong result" (opens
 * feedback) and delete (with confirmation; runs on the IO dispatcher, then [onDeleted]).
 */
@Composable
fun HistoryDetailScreen(
    repository: HistoryRepository,
    scanId: Long?,
    onReportWrong: (Long) -> Unit,
    onDeleted: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val flow = remember(repository, scanId) { repository.recordState(scanId) }
    val state by flow.collectAsState(initial = RecordState.Loading)
    val scope = rememberCoroutineScope()
    var confirmDelete by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("screen_${Routes.HISTORY_DETAIL}"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.history_detail_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        when (val s = state) {
            RecordState.Loading -> LoadingView()
            RecordState.Missing -> if (!deleting) {
                Text(stringResource(R.string.history_not_found), modifier = Modifier.testTag("history_not_found"))
            }
            is RecordState.Found -> {
                ScanSummary(s.record)
                Button(
                    onClick = { onReportWrong(s.record.id) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("history_report_wrong"),
                ) { Text(stringResource(R.string.history_report_wrong)) }
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    enabled = !deleting,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("history_delete"),
                ) { Text(stringResource(R.string.history_delete)) }
                if (confirmDelete) {
                    AlertDialog(
                        onDismissRequest = { confirmDelete = false },
                        text = { Text(stringResource(R.string.history_delete_confirm)) },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    confirmDelete = false
                                    deleting = true
                                    scope.launch {
                                        withContext(Dispatchers.IO) { repository.delete(s.record.id) }
                                        onDeleted()
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("history_delete_confirm"),
                            ) { Text(stringResource(R.string.history_delete_yes)) }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = { confirmDelete = false },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text(stringResource(R.string.history_cancel)) }
                        },
                    )
                }
            }
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.nav_back))
        }
    }
}

/** Read-only result summary shared by the history detail and feedback screens. */
@Composable
fun ScanSummary(record: ScanRecord, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ScanThumbnail(record.thumbnailPath, stringResource(R.string.history_thumbnail_cd), size = 160.dp)
        Text(
            stringResource(R.string.history_detail_result, stringResource(classLabelRes(record.top1ClassId))),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(stringResource(R.string.history_detail_tier, stringResource(tierLabelRes(record.tier))))
        Text(stringResource(R.string.history_detail_probability, (record.top1Probability * 100).roundToInt()))
        Text(stringResource(R.string.history_detail_date, formatScanDate(record.timestampMs)))
        record.feedbackLabel?.let {
            Text(
                stringResource(R.string.history_badge_feedback, stringResource(classLabelRes(it))),
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("history_detail_feedback"),
            )
        }
        record.feedbackNote?.let { Text(stringResource(R.string.history_detail_feedback_note, it)) }
    }
}
