package org.agroleaf.app.core.fakes

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.agroleaf.app.core.contracts.HistoryRepository
import org.agroleaf.app.core.contracts.ScanRecord
import java.util.concurrent.atomic.AtomicLong

/** In-memory history. Newest scan first, ids assigned on save. */
class FakeHistoryRepository : HistoryRepository {
    private val records = MutableStateFlow<List<ScanRecord>>(emptyList())
    private val nextId = AtomicLong(1L)

    override suspend fun save(record: ScanRecord): Long {
        val id = nextId.getAndIncrement()
        records.update { current -> listOf(record.copy(id = id)) + current }
        return id
    }

    override fun observeAll(): Flow<List<ScanRecord>> = records

    override suspend fun deleteAll() {
        records.value = emptyList()
    }

    override suspend fun delete(id: Long): Boolean {
        var found = false
        records.update { current -> current.filterNot { (it.id == id).also { hit -> found = found || hit } } }
        return found
    }

    override suspend fun setFeedback(id: Long, label: String?, note: String?, timestampMs: Long?): Boolean {
        var found = false
        records.update { current ->
            current.map {
                if (it.id != id) it
                else it.copy(feedbackLabel = label, feedbackNote = note, feedbackTimestampMs = timestampMs).also { found = true }
            }
        }
        return found
    }
}
