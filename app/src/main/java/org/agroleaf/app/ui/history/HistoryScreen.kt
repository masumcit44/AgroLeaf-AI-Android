package org.agroleaf.app.ui.history

import android.content.ActivityNotFoundException
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.agroleaf.app.R
import org.agroleaf.app.core.contracts.HistoryRepository
import org.agroleaf.app.core.contracts.ScanRecord
import org.agroleaf.app.core.contracts.Tier
import org.agroleaf.app.core.fakes.FakeHistoryRepository
import org.agroleaf.app.export.CsvShare
import org.agroleaf.app.ui.common.states.LoadingView
import org.agroleaf.app.ui.feedback.classLabelRes
import org.agroleaf.app.ui.feedback.tierLabelRes
import org.agroleaf.app.ui.navigation.Routes
import org.agroleaf.app.ui.theme.AgroLeafTheme
import java.io.IOException

/**
 * APP-FB-001 history list: newest first (repository order) with thumbnail, date, result, tier and
 * a feedback badge. Tapping a row opens the detail. "Export CSV" writes history + feedback (no
 * photos) on the IO dispatcher and opens the share sheet.
 */
@Composable
fun HistoryScreen(
    repository: HistoryRepository,
    onOpen: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val flow = remember(repository) { repository.observeAll() }
    val records by flow.collectAsState(initial = null)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<Int?>(null) }
    val chooserTitle = stringResource(R.string.history_export_chooser)

    Column(modifier.fillMaxSize().padding(16.dp).testTag("screen_${Routes.HISTORY}")) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.title_history),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            Button(
                onClick = {
                    val list = records.orEmpty()
                    if (list.isEmpty()) {
                        message = R.string.history_export_empty
                    } else {
                        scope.launch {
                            message = try {
                                val file = CsvShare.writeExport(context, list)
                                context.startActivity(CsvShare.shareIntent(context, file, chooserTitle))
                                null
                            } catch (e: IOException) {
                                R.string.history_export_failed
                            } catch (e: IllegalArgumentException) {
                                R.string.history_export_failed
                            } catch (e: ActivityNotFoundException) {
                                R.string.history_export_failed
                            }
                        }
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("history_export"),
            ) { Text(stringResource(R.string.history_export)) }
        }
        message?.let {
            Text(stringResource(it), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
        }
        val list = records
        when {
            list == null -> LoadingView(modifier = Modifier.weight(1f))
            list.isEmpty() -> Text(
                stringResource(R.string.history_empty),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f).padding(top = 24.dp).testTag("history_empty"),
            )
            else -> LazyColumn(Modifier.weight(1f).padding(top = 8.dp)) {
                items(list, key = { it.id }) { record ->
                    HistoryRow(record, onClick = { onOpen(record.id) })
                    HorizontalDivider()
                }
            }
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp)) {
            Text(stringResource(R.string.nav_back))
        }
    }
}

@Composable
private fun HistoryRow(record: ScanRecord, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp)
            .testTag("history_row_${record.id}"),
    ) {
        ScanThumbnail(record.thumbnailPath, stringResource(R.string.history_thumbnail_cd))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(classLabelRes(record.top1ClassId)),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(stringResource(tierLabelRes(record.tier)), style = MaterialTheme.typography.bodyMedium)
            Text(formatScanDate(record.timestampMs), style = MaterialTheme.typography.bodySmall)
            record.feedbackLabel?.let { label ->
                AssistChip(
                    onClick = onClick,
                    label = { Text(stringResource(R.string.history_badge_feedback, stringResource(classLabelRes(label)))) },
                    modifier = Modifier.testTag("history_badge_${record.id}"),
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun HistoryPreview() {
    val repo = remember {
        FakeHistoryRepository().also {
            kotlinx.coroutines.runBlocking {
                it.save(ScanRecord(0, 1_700_000_000_000, Tier.HIGH, "blast", 0.91f, null))
                val id = it.save(ScanRecord(0, 1_700_000_100_000, Tier.MEDIUM, "brown_spot", 0.6f, null))
                it.setFeedback(id, "tungro", null, 1L)
            }
        }
    }
    AgroLeafTheme { HistoryScreen(repo, onOpen = {}, onBack = {}) }
}
