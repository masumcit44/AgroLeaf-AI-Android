package org.agroleaf.app.capture

import android.content.Context
import java.io.File

/**
 * Camera photos go to the app cache (`cache/captures/`), never to the shared gallery, so no
 * storage permission is needed and Android can reclaim the space. Only the latest capture is kept.
 */
object CaptureFiles {

    private const val DIR = "captures"

    /** Deletes earlier captures and returns a new, not-yet-existing file for the next photo. */
    fun newCaptureFile(context: Context, nowMillis: Long = System.currentTimeMillis()): File {
        val dir = File(context.cacheDir, DIR)
        dir.mkdirs()
        dir.listFiles()?.forEach { it.delete() }
        return File(dir, fileName(nowMillis))
    }

    fun fileName(nowMillis: Long): String = "leaf_$nowMillis.jpg"
}
