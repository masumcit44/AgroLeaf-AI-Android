package org.agroleaf.app.ui.quality

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.agroleaf.app.R
import org.agroleaf.app.quality.QualityReport
import org.agroleaf.app.quality.QualityWarning

/**
 * APP-CAM-002 quality check screen: shows the photo and warnings. Warnings never block:
 * the user can always continue ("Use this photo") or retake.
 * Stateless: the caller computes [report] with ImageQuality.assess(bitmap) off the main thread.
 */
@Composable
fun QualityCheckScreen(
    bitmap: Bitmap,
    report: QualityReport,
    onRetake: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            stringResource(R.string.title_quality),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = stringResource(R.string.quality_photo_preview),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        )
        QualityHint(report)
        Button(
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("quality_continue"),
        ) { Text(stringResource(R.string.quality_use_this_photo)) }
        OutlinedButton(
            onClick = onRetake,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("quality_retake"),
        ) { Text(stringResource(R.string.quality_retake)) }
    }
}

/** Warning card (amber) or "good photo" card (green), same rules as the reference QualityHint.tsx. */
@Composable
fun QualityHint(report: QualityReport, modifier: Modifier = Modifier) {
    val warnings = report.warnings()
    val good = warnings.isEmpty()
    Card(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag(if (good) "quality_good" else "quality_warning"),
        colors = CardDefaults.cardColors(containerColor = if (good) Color(0xFFF0FDF4) else Color(0xFFFFFBEB)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (good) {
                Text(stringResource(R.string.quality_good), color = Color(0xFF15803D), fontWeight = FontWeight.Bold)
            } else {
                Text(stringResource(R.string.quality_warning_title), color = Color(0xFFB45309), fontWeight = FontWeight.Bold)
                warnings.forEach { w ->
                    Text(
                        "• " + stringResource(
                            when (w) {
                                QualityWarning.TOO_DARK -> R.string.quality_too_dark
                                QualityWarning.TOO_BRIGHT -> R.string.quality_too_bright
                                QualityWarning.TOO_BLURRY -> R.string.quality_too_blurry
                            },
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color(0xFF0E1F16),
                    )
                }
                Text(stringResource(R.string.quality_can_proceed), color = Color(0xFFB45309))
            }
        }
    }
}
