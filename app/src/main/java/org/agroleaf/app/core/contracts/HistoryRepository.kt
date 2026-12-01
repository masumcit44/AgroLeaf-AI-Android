package org.agroleaf.app.core.contracts
data class ScanRecord(val id: Long, val timestampMs: Long, val tier: Tier, val top1ClassId: String, val top1Probability: Float, val thumbnailPath: String?)
interface HistoryRepository { suspend fun save(record: ScanRecord): Long; fun observeAll(): kotlinx.coroutines.flow.Flow<List<ScanRecord>>; suspend fun deleteAll() }
