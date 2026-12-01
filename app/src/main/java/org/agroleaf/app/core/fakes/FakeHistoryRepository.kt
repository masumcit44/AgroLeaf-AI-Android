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
}
