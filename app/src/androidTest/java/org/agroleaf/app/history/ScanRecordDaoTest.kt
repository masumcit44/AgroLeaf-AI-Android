package org.agroleaf.app.history

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.agroleaf.app.core.contracts.ScanRecord
import org.agroleaf.app.core.contracts.Tier
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** DAO + repository against a real in-memory Room database. */
@RunWith(AndroidJUnit4::class)
class ScanRecordDaoTest {

    private lateinit var db: AgroLeafDatabase
    private lateinit var dao: ScanRecordDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            AgroLeafDatabase::class.java,
        ).build()
        dao = db.scanRecordDao()
    }

    @After
    fun tearDown() = db.close()

    private fun row(ts: Long, thumb: String? = null) = ScanRecordEntity(
        timestampMs = ts, tier = "HIGH", top1ClassId = "blast", top1Probability = 0.9f,
        top2ClassId = "brown_spot", top2Probability = 0.05f, abstainReason = "NONE", thumbnailPath = thumb,
    )

    @Test
    fun observeAll_isNewestFirst_andObserveByIdWorks() = runBlocking {
        val a = dao.insert(row(10L))
        val b = dao.insert(row(30L))
        val c = dao.insert(row(20L))

        assertEquals(listOf(b, c, a), dao.observeAll().first().map { it.id })
        val one = dao.observeById(c).first()!!
        assertEquals(20L, one.timestampMs)
        assertEquals("brown_spot", one.top2ClassId)
        assertNull(one.feedbackLabel)
    }

    @Test
    fun overflow_deleteOne_clearAll() = runBlocking {
        val ids = (1L..5L).map { dao.insert(row(it, "t$it.jpg")) }

        assertEquals(listOf(2L, 1L), dao.overflow(3).map { it.timestampMs })
        assertEquals(1, dao.deleteById(ids[0]))
        assertNull(dao.observeById(ids[0]).first())
        assertEquals(4, dao.count())
        assertEquals(4, dao.allThumbnailPaths().size)

        dao.deleteAll()
        assertTrue(dao.observeAll().first().isEmpty())
    }

    @Test
    fun setFeedback_updatesReservedColumns() = runBlocking {
        val id = dao.insert(row(1L))
        assertEquals(1, dao.setFeedback(id, "tungro", "yellow", 5L))
        val r = dao.getById(id)!!
        assertEquals("tungro", r.feedbackLabel)
        assertEquals("yellow", r.feedbackNote)
        assertEquals(5L, r.feedbackTimestampMs)
    }

    @Test
    fun setFeedback_bangla_clear_andMissingRow_onRealDb() = runBlocking {
        val id = dao.insert(row(1L))
        assertEquals(1, dao.setFeedback(id, "unsure", "পাতায় \"দাগ\", হলুদ", 7L))
        assertEquals("পাতায় \"দাগ\", হলুদ", dao.getById(id)!!.feedbackNote)
        // Repository path (APP-FB-001): mapped into the contract record, then cleared.
        val repo = RoomHistoryRepository(dao)
        assertEquals("unsure", repo.observeAll().first().single().feedbackLabel)
        assertTrue(repo.setFeedback(id, null, null, null))
        val cleared = dao.getById(id)!!
        assertNull(cleared.feedbackLabel)
        assertNull(cleared.feedbackNote)
        assertNull(cleared.feedbackTimestampMs)
        assertEquals(0, dao.setFeedback(id + 100, "blast", null, 1L))
    }

    @Test
    fun repository_prunesToKeep_onRealDb() = runBlocking {
        val deleted = mutableListOf<String>()
        val repo = RoomHistoryRepository(dao, deleteThumbnail = { deleted += it }, keep = 3)
        repeat(5) { i ->
            repo.save(ScanRecord(0L, i.toLong(), Tier.HIGH, "blast", 0.9f, "t$i.jpg"))
        }

        assertEquals(listOf(4L, 3L, 2L), repo.observeAll().first().map { it.timestampMs })
        assertEquals(listOf("t0.jpg", "t1.jpg"), deleted.sorted())
    }

    @Test
    fun insertAndPrune_isAtomic_andReturnsPrunedThumbnails() = runBlocking {
        dao.insert(row(1L, "old.jpg"))
        dao.insert(row(2L, null))
        val result = dao.insertAndPrune(row(3L, "new.jpg"), keep = 1)

        assertEquals(1, dao.count())
        assertEquals(result.id, dao.observeAll().first().single().id)
        assertEquals(listOf("old.jpg"), result.prunedThumbnails)
        assertEquals(listOf("new.jpg"), dao.deleteAllReturningThumbnails())
        assertEquals(0, dao.count())
    }
}
