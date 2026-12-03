package org.agroleaf.app.history

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** Newest first everywhere: timestamp descending, id descending as tie-break. */
@Dao
interface ScanRecordDao {

    @Insert
    suspend fun insert(record: ScanRecordEntity): Long

    @Query("SELECT * FROM scan_records ORDER BY timestamp_ms DESC, id DESC")
    fun observeAll(): Flow<List<ScanRecordEntity>>

    @Query("SELECT * FROM scan_records WHERE id = :id")
    fun observeById(id: Long): Flow<ScanRecordEntity?>

    @Query("SELECT * FROM scan_records WHERE id = :id")
    suspend fun getById(id: Long): ScanRecordEntity?

    @Query("SELECT COUNT(*) FROM scan_records")
    suspend fun count(): Int

    /** Records beyond the newest [keep] (the ones retention must drop), newest first. */
    @Query("SELECT * FROM scan_records ORDER BY timestamp_ms DESC, id DESC LIMIT -1 OFFSET :keep")
    suspend fun overflow(keep: Int): List<ScanRecordEntity>

    @Query("DELETE FROM scan_records WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("DELETE FROM scan_records WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>): Int

    /** Thumbnail paths of every record (to delete the files on clear-all). */
    @Query("SELECT thumbnail_path FROM scan_records WHERE thumbnail_path IS NOT NULL")
    suspend fun allThumbnailPaths(): List<String>

    @Query("DELETE FROM scan_records")
    suspend fun deleteAll()

    /** Reserved for APP-FB-001. */
    @Query(
        "UPDATE scan_records SET feedback_label = :label, feedback_note = :note, " +
            "feedback_timestamp_ms = :timestampMs WHERE id = :id",
    )
    suspend fun setFeedback(id: Long, label: String?, note: String?, timestampMs: Long?): Int

    /**
     * Inserts [record] and drops everything beyond the newest [keep] rows in ONE transaction, so
     * the table never stays above [keep] rows. Returns the new id and the pruned rows' thumbnail
     * paths (the caller deletes those files after the commit).
     */
    @Transaction
    suspend fun insertAndPrune(record: ScanRecordEntity, keep: Int): InsertResult {
        val id = insert(record)
        val overflow = overflow(keep)
        if (overflow.isNotEmpty()) deleteByIds(overflow.map { it.id })
        return InsertResult(id, overflow.mapNotNull { it.thumbnailPath })
    }

    /** Deletes one row atomically; returns the deleted row (for its thumbnail) or null. */
    @Transaction
    suspend fun deleteAndGet(id: Long): ScanRecordEntity? {
        val row = getById(id) ?: return null
        deleteById(id)
        return row
    }

    /** Clears the table atomically; returns the thumbnail paths of the deleted rows. */
    @Transaction
    suspend fun deleteAllReturningThumbnails(): List<String> {
        val paths = allThumbnailPaths()
        deleteAll()
        return paths
    }
}

/** Result of [ScanRecordDao.insertAndPrune]. */
data class InsertResult(val id: Long, val prunedThumbnails: List<String>)
