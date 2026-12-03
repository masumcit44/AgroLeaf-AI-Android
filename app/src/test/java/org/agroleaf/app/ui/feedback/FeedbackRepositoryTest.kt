package org.agroleaf.app.ui.feedback

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.agroleaf.app.core.contracts.HistoryRepository
import org.agroleaf.app.core.contracts.ScanRecord
import org.agroleaf.app.core.contracts.Tier
import org.agroleaf.app.core.fakes.FakeHistoryRepository
import org.agroleaf.app.ui.history.parseScanId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** APP-FB-001: feedback + delete through the HistoryRepository contract (fake), choices, parsing. */
class FeedbackRepositoryTest {

    private fun record(ts: Long) = ScanRecord(0L, ts, Tier.MEDIUM, "blast", 0.6f, null)

    @Test
    fun setFeedback_updatesOnlyThatRecord_andCanBeCleared() = runTest {
        val repo = FakeHistoryRepository()
        val a = repo.save(record(1L))
        val b = repo.save(record(2L))

        assertTrue(repo.setFeedback(a, "tungro", "হলুদ পাতা", 5L))
        val rows = repo.observeAll().first().associateBy { it.id }
        assertEquals("tungro", rows.getValue(a).feedbackLabel)
        assertEquals("হলুদ পাতা", rows.getValue(a).feedbackNote)
        assertEquals(5L, rows.getValue(a).feedbackTimestampMs)
        assertNull(rows.getValue(b).feedbackLabel)

        assertTrue(repo.setFeedback(a, null, null, null))
        assertNull(repo.observeAll().first().first { it.id == a }.feedbackLabel)
        assertFalse(repo.setFeedback(999L, "blast", null, 1L))
    }

    @Test
    fun deleteOne_keepsOthers_newestFirst() = runTest {
        val repo = FakeHistoryRepository()
        val a = repo.save(record(1L))
        val b = repo.save(record(2L))
        val c = repo.save(record(3L))
        assertTrue(repo.delete(b))
        assertFalse(repo.delete(b))
        assertEquals(listOf(c, a), repo.observeAll().first().map { it.id })
    }

    @Test
    fun contractDefaults_reportUnsupported() = runTest {
        val minimal = object : HistoryRepository {
            override suspend fun save(record: ScanRecord) = 1L
            override fun observeAll() = kotlinx.coroutines.flow.flowOf(emptyList<ScanRecord>())
            override suspend fun deleteAll() = Unit
        }
        assertFalse(minimal.delete(1L))
        assertFalse(minimal.setFeedback(1L, "blast", null, 1L))
    }

    @Test
    fun choices_coverSixRiceClassesNotRiceAndUnsure_withStableIds() {
        assertEquals(
            listOf("healthy", "blast", "brown_spot", "leaf_smut", "tungro", "sheath_blight", "not_rice", "unsure"),
            FeedbackChoice.entries.map { it.id },
        )
        FeedbackChoice.entries.forEach { assertEquals(it, FeedbackChoice.fromId(it.id)) }
        assertNull(FeedbackChoice.fromId("rust"))
        assertNull(FeedbackChoice.fromId(null))
    }

    @Test
    fun note_isTrimmedCappedAndBlankIsNull() {
        assertNull(normalizeFeedbackNote("   "))
        assertEquals("দাগ", normalizeFeedbackNote("  দাগ \n"))
        assertEquals(FEEDBACK_NOTE_MAX, normalizeFeedbackNote("x".repeat(500))!!.length)
    }

    @Test
    fun scanIdArgument_parsesPositiveLongsOnly() {
        assertEquals(42L, parseScanId("42"))
        assertNull(parseScanId(null))
        assertNull(parseScanId("{scanId}"))
        assertNull(parseScanId("0"))
        assertNull(parseScanId("-3"))
    }
}
