package org.agroleaf.app.history

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * The app's single Room database (owner: APP-DATA-003). Version 1; the exported schema lives in
 * `app/schemas/` and is committed. Any later column change needs a version bump plus a Migration,
 * never destructive fallback (users would lose their history).
 */
@Database(entities = [ScanRecordEntity::class], version = 1, exportSchema = true)
abstract class AgroLeafDatabase : RoomDatabase() {

    abstract fun scanRecordDao(): ScanRecordDao

    companion object {
        const val NAME = "agroleaf.db"

        @Volatile private var instance: AgroLeafDatabase? = null

        fun get(context: Context): AgroLeafDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(context.applicationContext, AgroLeafDatabase::class.java, NAME)
                    .build()
                    .also { instance = it }
            }
    }
}
