package org.agroleaf.app.history

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.agroleaf.app.core.contracts.AbstainReason
import org.agroleaf.app.core.contracts.ClassScore
import org.agroleaf.app.core.contracts.Prediction
import org.agroleaf.app.core.contracts.ScanRecord
import org.agroleaf.app.core.contracts.Tier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Repository logic (retention, thumbnail cleanup, ordering) against an in-memory DAO. */
class RoomHistoryRepositoryTest {

    private val dao = InMemoryDao()
    private val deleted = mutableListOf<String>()

    private fun repo(keep: Int = RoomHistoryRepository.MAX_RECORDS) =
        RoomHistoryRepository(dao, deleteThumbnail = { deleted += it }, modelVersion = { "v-test" }, keep = keep)

    private fun record(ts: Long, thumb: String? = null) =
        ScanRecord(id = 0L, timestampMs = ts, tier = Tier.HIGH, top1ClassId = "blast", top1Probability = 0.9f,
            thumbnailPath = thumb)

    @Test
    fun save_assignsIds_andObserveAllIsNewestFirst() = runTest {
        val r = repo()
        val a = r.save(record(10L))
        val b = r.save(record(30L))
        val c = r.save(record(20L))

        assertEquals(listOf(b, c, a), r.observeAll().first().map { it.id })
        assertEquals("v-test", dao.rows.value.first().modelVersion)
    }

    @Test
    fun retention_keepsNewest200_andDeletesPrunedThumbnails() = runTest {
        val r = repo()
        repeat(205) { i -> r.save(record(ts = i.toLong(), thumb = "t$i.jpg")) }

        val all = r.observeAll().first()
        assertEquals(200, all.size)
        assertEquals(204L, all.first().timestampMs)
        assertEquals(5L, all.last().timestampMs)
        assertEquals(listOf("t0.jpg", "t1.jpg", "t2.jpg", "t3.jpg", "t4.jpg"), deleted.sorted())
    }

    @Test
    fun retention_dropsOldestByTimestamp_notByInsertOrder() = runTest {
        val r = repo(keep = 2)
        r.save(record(100L, "new.jpg"))
        r.save(record(50L, "mid.jpg"))
        r.save(record(1L, "old.jpg")) // inserted last but oldest -> pruned immediately

        assertEquals(listOf(100L, 50L), r.observeAll().first().map { it.timestampMs })
        assertEquals(listOf("old.jpg"), deleted)
    }

    @Test
    fun saveScan_storesFullPrediction() = runTest {
        val r = repo()
        val p = Prediction(Tier.MEDIUM, ClassScore("blast", 0.6f), ClassScore("brown_spot", 0.3f), emptyMap(),
            AbstainReason.NONE, null, 12L)
        val id = r.saveScan(p, timestampMs = 7L, thumbnailPath = "x.jpg")

        val row = r.observeById(id).first()!!
        assertEquals("brown_spot", row.top2ClassId)
        assertEquals("v-test", row.modelVersion)
        assertEquals(p.top2, ScanRecordMapper.toPrediction(row).top2)
    }

    @Test
    fun delete_removesRowAndThumbnail() = runTest {
        val r = repo()
        val id = r.save(record(1L, "a.jpg"))
        r.save(record(2L, null))

        assertTrue(r.delete(id))
        assertFalse(r.delete(id))
        assertEquals(1, r.observeAll().first().size)
        assertEquals(listOf("a.jpg"), deleted)
    }

    @Test
    fun deleteAll_clearsRowsAndThumbnails() = runTest {
        val r = repo()
        r.save(record(1L, "a.jpg"))
        r.save(record(2L, null))
        r.save(record(3L, "c.jpg"))

        r.deleteAll()
        assertTrue(r.observeAll().first().isEmpty())
        assertEquals(listOf("a.jpg", "c.jpg"), deleted.sorted())
    }

    @Test
    fun setFeedback_updatesReservedColumns() = runTest {
        val r = repo()
        val id = r.save(record(1L))

        assertTrue(r.setFeedback(id, "brown_spot", "spots were brown", 9L))
        val row = r.observeById(id).first()!!
        assertEquals("brown_spot", row.feedbackLabel)
        assertEquals("spots were brown", row.feedbackNote)
        assertEquals(9L, row.feedbackTimestampMs)
        assertFalse(r.setFeedback(999L, "x", null, null))
        // APP-FB-001: feedback reaches the contract record (history list badge, CSV export).
        val record = r.observeAll().first().single()
        assertEquals("brown_spot", record.feedbackLabel)
        assertEquals("spots were brown", record.feedbackNote)
        assertEquals(9L, record.feedbackTimestampMs)
    }

    /** Mirrors the SQL semantics of [ScanRecordDao] (ordering: timestamp desc, id desc). */
    private class InMemoryDao : ScanRecordDao {
        val rows = MutableStateFlow<List<ScanRecordEntity>>(emptyList())
        private var nextId = 1L
        private val order = compareByDescending<ScanRecordEntity> { it.timestampMs }.thenByDescending { it.id }
        private fun sorted() = rows.value.sortedWith(order)

        override suspend fun insert(record: ScanRecordEntity): Long {
            val id = nextId++
            rows.value = rows.value + record.copy(id = id)
            return id
        }
        override fun observeAll(): Flow<List<ScanRecordEntity>> = rows.map { it.sortedWith(order) }
        override fun observeById(id: Long): Flow<ScanRecordEntity?> = rows.map { l -> l.firstOrNull { it.id == id } }
        override suspend fun getById(id: Long) = rows.value.firstOrNull { it.id == id }
        override suspend fun count() = rows.value.size
        override suspend fun overflow(keep: Int) = sorted().drop(keep)
        override suspend fun deleteById(id: Long): Int = deleteByIds(listOf(id))
        override suspend fun deleteByIds(ids: List<Long>): Int {
            val before = rows.value.size
            rows.value = rows.value.filterNot { it.id in ids }
            return before - rows.value.size
        }
        override suspend fun allThumbnailPaths() = rows.value.mapNotNull { it.thumbnailPath }
        override suspend fun deleteAll() { rows.value = emptyList() }
        override suspend fun setFeedback(id: Long, label: String?, note: String?, timestampMs: Long?): Int {
            if (rows.value.none { it.id == id }) return 0
            rows.value = rows.value.map {
                if (it.id == id) it.copy(feedbackLabel = label, feedbackNote = note, feedbackTimestampMs = timestampMs) else it
            }
            return 1
        }
    }
}
