package org.agroleaf.app.ui.history

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.agroleaf.app.AgroLeafApp
import org.agroleaf.app.core.contracts.HistoryRepository
import org.agroleaf.app.core.contracts.ScanRecord
import org.agroleaf.app.core.fakes.FakeHistoryRepository
import java.text.DateFormat
import java.util.Date

/**
 * The app's history repository (Room in the real app), read from the application container so the
 * NavHost signature stays unchanged. Previews and non-app hosts get an in-memory fake.
 */
@Composable
fun rememberHistoryRepository(): HistoryRepository {
    val app = LocalContext.current.applicationContext
    return remember(app) { (app as? AgroLeafApp)?.container?.historyRepository ?: FakeHistoryRepository() }
}

/** One record by id; emits null once it no longer exists. */
fun HistoryRepository.observeRecord(id: Long): Flow<ScanRecord?> =
    observeAll().map { list -> list.firstOrNull { it.id == id } }

/** Parses a `{scanId}` route argument; anything that is not a positive Long is null. */
fun parseScanId(raw: String?): Long? = raw?.toLongOrNull()?.takeIf { it > 0 }

/** Date + time in the UI language. */
@Composable
fun formatScanDate(epochMs: Long): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(epochMs, locale) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale).format(Date(epochMs))
    }
}

/** History thumbnail, decoded on the IO dispatcher; a plain tile when there is none. */
@Composable
fun ScanThumbnail(path: String?, contentDescription: String?, modifier: Modifier = Modifier, size: Dp = 64.dp) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, path) {
        value = path?.let { p ->
            withContext(Dispatchers.IO) { runCatching { BitmapFactory.decodeFile(p)?.asImageBitmap() }.getOrNull() }
        }
    }
    val shaped = modifier.size(size).clip(RoundedCornerShape(8.dp))
    val image = bitmap
    if (image != null) {
        Image(image, contentDescription = contentDescription, contentScale = ContentScale.Crop, modifier = shaped)
    } else {
        Box(shaped.background(MaterialTheme.colorScheme.surfaceVariant))
    }
}
