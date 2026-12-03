package org.agroleaf.app.export

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.agroleaf.app.core.contracts.ScanRecord
import java.io.File

/**
 * APP-FB-001: writes the history CSV into `cacheDir/exports/` and builds an ACTION_SEND intent
 * for it through the app's FileProvider (no storage permission needed; the receiving app gets a
 * one-time read grant). Older exports are replaced, so the cache holds one file at most.
 */
object CsvShare {

    const val DIR = "exports"
    const val FILE_PREFIX = "agroleaf_history_"

    fun authority(context: Context): String = "${context.packageName}.fileprovider"

    /** Writes the CSV off the main thread and returns the file. */
    suspend fun writeExport(context: Context, records: List<ScanRecord>, nowMs: Long = System.currentTimeMillis()): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, DIR).apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val file = File(dir, "$FILE_PREFIX$nowMs.csv")
            file.outputStream().buffered().use { HistoryCsv.write(records, it) }
            file
        }

    /** Chooser intent that shares [file] as text/csv. */
    fun shareIntent(context: Context, file: File, chooserTitle: CharSequence): Intent {
        val uri = FileProvider.getUriForFile(context, authority(context), file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = HistoryCsv.MIME_TYPE
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, chooserTitle)
    }
}
