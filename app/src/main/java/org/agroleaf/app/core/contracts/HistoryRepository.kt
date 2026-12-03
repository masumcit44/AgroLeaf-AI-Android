package org.agroleaf.app.core.contracts
/** One saved scan. The `feedback*` fields (APP-FB-001) are null until the user reports the right answer. */
data class ScanRecord(val id: Long, val timestampMs: Long, val tier: Tier, val top1ClassId: String, val top1Probability: Float, val thumbnailPath: String?,
                      val feedbackLabel: String? = null, val feedbackNote: String? = null, val feedbackTimestampMs: Long? = null)
interface HistoryRepository {
    suspend fun save(record: ScanRecord): Long
    fun observeAll(): kotlinx.coroutines.flow.Flow<List<ScanRecord>>
    suspend fun deleteAll()
    /** APP-FB-001: deletes one record (and its thumbnail). False if absent or unsupported. */
    suspend fun delete(id: Long): Boolean = false
    /** APP-FB-001: stores the user's correction; null label/note clears it. False if absent or unsupported. */
    suspend fun setFeedback(id: Long, label: String?, note: String?, timestampMs: Long?): Boolean = false
}
