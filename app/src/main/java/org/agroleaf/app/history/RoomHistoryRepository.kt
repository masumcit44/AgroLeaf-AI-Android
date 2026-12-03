package org.agroleaf.app.history

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.agroleaf.app.core.contracts.HistoryRepository
import org.agroleaf.app.core.contracts.Prediction
import org.agroleaf.app.core.contracts.ScanRecord
import org.agroleaf.app.ml.ModelMeta

/**
 * Room-backed [HistoryRepository]. Keeps only the newest [keep] records: every insert prunes the
 * overflow and deletes the pruned rows' thumbnail files.
 *
 * Beyond the contract it offers [saveScan] (stores top-2, abstain reason, model version, latency),
 * [observeById], [delete] and the FB-001 hook [setFeedback].
 */
class RoomHistoryRepository(
    private val dao: ScanRecordDao,
    private val deleteThumbnail: (String) -> Unit = {},
    private val modelVersion: () -> String? = { null },
    private val keep: Int = MAX_RECORDS,
) : HistoryRepository {

    init {
        require(keep > 0) { "keep must be > 0" }
    }

    private val writeLock = Mutex()

    override suspend fun save(record: ScanRecord): Long =
        insertAndPrune(ScanRecordMapper.fromRecord(record, modelVersion()))

    /** Saves a full scan result. [thumbnailPath] should come from [ThumbnailStore.save] (or null). */
    suspend fun saveScan(prediction: Prediction, timestampMs: Long, thumbnailPath: String? = null): Long =
        insertAndPrune(ScanRecordMapper.fromPrediction(prediction, timestampMs, modelVersion(), thumbnailPath))

    override fun observeAll(): Flow<List<ScanRecord>> =
        dao.observeAll().map { rows -> rows.map(ScanRecordMapper::toRecord) }

    /** The stored row (all columns, incl. top-2 and feedback), or null once deleted. */
    fun observeById(id: Long): Flow<ScanRecordEntity?> = dao.observeById(id)

    /** Deletes one record and its thumbnail. Returns false if no such record. */
    suspend fun delete(id: Long): Boolean = writeLock.withLock {
        val row = dao.getById(id) ?: return@withLock false
        dao.deleteById(id)
        row.thumbnailPath?.let(deleteThumbnail)
        true
    }

    override suspend fun deleteAll() = writeLock.withLock {
        val paths = dao.allThumbnailPaths()
        dao.deleteAll()
        paths.forEach(deleteThumbnail)
    }

    /** APP-FB-001 hook: null label/note clears the feedback. */
    suspend fun setFeedback(id: Long, label: String?, note: String?, timestampMs: Long?): Boolean =
        dao.setFeedback(id, label, note, timestampMs) > 0

    private suspend fun insertAndPrune(entity: ScanRecordEntity): Long = writeLock.withLock {
        val id = dao.insert(entity.copy(id = 0L))
        val overflow = dao.overflow(keep)
        if (overflow.isNotEmpty()) {
            dao.deleteByIds(overflow.map { it.id })
            overflow.forEach { row -> row.thumbnailPath?.let(deleteThumbnail) }
        }
        id
    }

    companion object {
        /** Retention: newest 200 scans. */
        const val MAX_RECORDS = 200

        /** Production wiring: app database, thumbnails in files dir, model version from model_meta.json. */
        fun create(context: Context): RoomHistoryRepository {
            val app = context.applicationContext
            val thumbnails = ThumbnailStore(app)
            val version by lazy { runCatching { ModelMeta.load(app).version }.getOrNull() }
            return RoomHistoryRepository(
                dao = AgroLeafDatabase.get(app).scanRecordDao(),
                deleteThumbnail = { thumbnails.delete(it) },
                modelVersion = { version },
            )
        }
    }
}
