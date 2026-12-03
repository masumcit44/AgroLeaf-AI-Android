package org.agroleaf.app.ui.result

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.agroleaf.app.R
import org.agroleaf.app.core.contracts.AbstainReason
import org.agroleaf.app.core.contracts.ClassScore
import org.agroleaf.app.core.contracts.DiseaseCard
import org.agroleaf.app.core.contracts.Prediction
import org.agroleaf.app.core.contracts.Tier
import org.agroleaf.app.ml.cropRegion
import org.agroleaf.app.ui.card.DiseaseCardView
import org.agroleaf.app.ui.language.AppLanguage
import org.agroleaf.app.ui.language.LocalizedContent
import org.agroleaf.app.ui.theme.AgroLeafTheme
import kotlin.math.roundToInt

/**
 * APP-UI-002 confidence-aware result screen (port of web/src/features/result/ResultView.tsx).
 *
 * HIGH: disease name + confidence + card + audio + heat-map toggle (healthy: celebratory copy).
 * MEDIUM: one/two possibilities + "take a clearer photo". LOW: "I am not sure" + reason + officer /
 * 16123. NOT_RICE: "not a rice leaf" (or dead leaf / other crop) + retake. Every tier ends with the
 * screening-aid disclaimer. Never shows chemicals or doses (cards carry none).
 *
 * @param cards localized disease cards by class id (missing ids are simply not rendered).
 * @param heatmap CAM overlay (from heatmapBitmap), drawn over the photo's crop region when toggled.
 * @param onReportWrong null hides the button (e.g. the result could not be saved, so no scan id).
 */
@Composable
fun ResultScreen(
    state: ResultUiState,
    cards: Map<String, DiseaseCard>,
    language: String,
    photo: ImageBitmap?,
    heatmap: ImageBitmap?,
    onPlayAudio: (() -> Boolean)?,
    onCallHelpline: () -> Boolean,
    onRetake: () -> Unit,
    onHome: () -> Unit,
    onReportWrong: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onStopAudio: () -> Unit = {},
    isAudioPlaying: (() -> Boolean)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag(TAG_RESULT),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (photo != null) {
            PhotoWithHeatmap(
                photo = photo,
                heatmap = heatmap.takeIf { state.heatmapAvailable },
            )
        }

        when (state.kind) {
            ResultKind.DISEASE -> DiseaseHeader(state, cards, language)
            ResultKind.HEALTHY -> HealthyHeader(state, language)
            ResultKind.POSSIBLE -> PossibleHeader(state, cards, language, onRetake)
            ResultKind.NOT_SURE -> NotSureHeader(state, onCallHelpline)
            ResultKind.NOT_RICE -> NotRiceHeader(state, onRetake, onCallHelpline)
        }

        if (onPlayAudio != null) {
            ListenButton(onPlayAudio = onPlayAudio, onStopAudio = onStopAudio, isAudioPlaying = isAudioPlaying)
        }

        state.cardIds.mapNotNull { cards[it] }.forEach { card ->
            // One audio button per screen (above), so the cards get none.
            DiseaseCardView(card = card, language = language, onPlayAudio = null, onCallHelpline = onCallHelpline)
        }

        ResultActions(onRetake = onRetake, onHome = onHome, onReportWrong = onReportWrong)
        Disclaimer()
    }
}

// ---------------------------------------------------------------- photo + heat-map

@Composable
private fun PhotoWithHeatmap(photo: ImageBitmap, heatmap: ImageBitmap?) {
    var showHeatmap by rememberSaveable { mutableStateOf(false) }
    val ratio = if (photo.height > 0) photo.width.toFloat() / photo.height else 1f
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp)
                .clip(MaterialTheme.shapes.large)
                .background(Color(0xFF0F172A)),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.aspectRatio(ratio)) {
                Image(
                    bitmap = photo,
                    contentDescription = stringResource(R.string.result_photo_cd),
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize().testTag(TAG_PHOTO),
                )
                if (heatmap != null && showHeatmap) {
                    val cd = stringResource(R.string.result_heatmap_cd)
                    // Over the model's centre-crop square only, alpha 0.75, multiply (web HeatmapOverlay).
                    Canvas(
                        Modifier
                            .fillMaxSize()
                            .semantics { contentDescription = cd }
                            .testTag(TAG_HEATMAP),
                    ) {
                        val crop = cropRegion(photo.width.toDouble(), photo.height.toDouble())
                        val scale = size.width / photo.width
                        drawImage(
                            image = heatmap,
                            dstOffset = IntOffset((crop.left * scale).roundToInt(), (crop.top * scale).roundToInt()),
                            dstSize = IntSize(
                                (crop.side * scale).roundToInt().coerceAtLeast(1),
                                (crop.side * scale).roundToInt().coerceAtLeast(1),
                            ),
                            alpha = 0.75f,
                            blendMode = BlendMode.Multiply,
                            filterQuality = FilterQuality.Low,
                        )
                    }
                }
            }
        }
        if (heatmap != null) {
            OutlinedButton(
                onClick = { showHeatmap = !showHeatmap },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MIN_TOUCH)
                    .testTag(TAG_HEATMAP_TOGGLE),
            ) {
                Text(stringResource(if (showHeatmap) R.string.result_heatmap_hide else R.string.result_heatmap_show))
            }
            if (showHeatmap) {
                Text(
                    stringResource(R.string.result_heatmap_legend),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

// ---------------------------------------------------------------- tier headers

@Composable
private fun DiseaseHeader(state: ResultUiState, cards: Map<String, DiseaseCard>, language: String) {
    val primary = state.primary ?: return
    TierCard(MaterialTheme.colorScheme.primaryContainer, TAG_KIND_PREFIX + "disease") {
        Badge(stringResource(R.string.result_badge_high))
        Title(cards[primary.classId]?.name ?: primary.classId)
        cards[primary.classId]?.summary?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
        Confidence(primary, language)
        Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.medium) {
            Column(Modifier.padding(12.dp)) {
                Text(stringResource(R.string.result_weather_title), fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.result_weather_body), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun HealthyHeader(state: ResultUiState, language: String) {
    val primary = state.primary ?: return
    TierCard(MaterialTheme.colorScheme.primaryContainer, TAG_KIND_PREFIX + "healthy", centered = true) {
        Text(
            "✓",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { hideFromAccessibility() },
        )
        Title(stringResource(R.string.result_healthy_title), centered = true)
        Text(
            stringResource(R.string.result_healthy_body),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Confidence(primary, language)
    }
}

@Composable
private fun PossibleHeader(
    state: ResultUiState,
    cards: Map<String, DiseaseCard>,
    language: String,
    onRetake: () -> Unit,
) {
    val primary = state.primary ?: return
    val secondary = state.secondary
    TierCard(MaterialTheme.colorScheme.tertiaryContainer, TAG_KIND_PREFIX + "possible") {
        Badge(stringResource(if (secondary != null) R.string.result_medium_badge_two else R.string.result_medium_badge_one))
        Title(stringResource(R.string.result_medium_title))
        Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.result_clearer_title), fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.result_clearer_body), style = MaterialTheme.typography.bodyMedium)
                Button(
                    onClick = onRetake,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MIN_TOUCH)
                        .testTag(TAG_CLEARER),
                ) { Text(stringResource(R.string.result_take_clearer)) }
            }
        }
        CandidateRow(
            label = stringResource(if (secondary != null) R.string.result_option_1 else R.string.result_option_single),
            name = cards[primary.classId]?.name ?: primary.classId,
            candidate = primary,
            language = language,
        )
        if (secondary != null) {
            CandidateRow(
                label = stringResource(R.string.result_option_2),
                name = cards[secondary.classId]?.name ?: secondary.classId,
                candidate = secondary,
                language = language,
            )
        }
    }
}

@Composable
private fun NotSureHeader(state: ResultUiState, onCallHelpline: () -> Boolean) {
    TierCard(MaterialTheme.colorScheme.surfaceVariant, TAG_KIND_PREFIX + "not_sure", centered = true) {
        Text(
            "?",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { hideFromAccessibility() },
        )
        Title(stringResource(R.string.result_low_title), centered = true)
        Text(stringResource(R.string.result_low_body), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        if (state.abstainReason == AbstainReason.NOT_RICE) {
            Text(
                stringResource(R.string.result_low_not_rice_hint),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
        Text(stringResource(R.string.result_low_officer), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        CallButton(onCallHelpline)
    }
}

@Composable
private fun NotRiceHeader(state: ResultUiState, onRetake: () -> Unit, onCallHelpline: () -> Boolean) {
    val (title, body) = when (state.abstainReason) {
        AbstainReason.DEAD_LEAF -> R.string.result_dead_leaf_title to R.string.result_dead_leaf_body
        AbstainReason.UNRELATED_CROP -> R.string.result_unrelated_title to R.string.result_unrelated_body
        else -> R.string.result_not_rice_title to R.string.result_not_rice_body
    }
    TierCard(MaterialTheme.colorScheme.errorContainer, TAG_KIND_PREFIX + "not_rice") {
        Title(stringResource(title))
        Text(stringResource(body), style = MaterialTheme.typography.bodyLarge)
        Button(
            onClick = onRetake,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MIN_TOUCH)
                .testTag(TAG_CLEARER),
        ) { Text(stringResource(R.string.result_retake)) }
        // Web ResultView shows "Call 16123" on every tier; NOT_RICE has no disease card carrying one.
        CallButton(onCallHelpline)
    }
}

// ---------------------------------------------------------------- building blocks

@Composable
private fun TierCard(
    container: Color,
    tag: String,
    centered: Boolean = false,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag(tag),
        colors = CardDefaults.cardColors(containerColor = container),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
        ) { content() }
    }
}

@Composable
private fun Title(text: String, centered: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        textAlign = if (centered) TextAlign.Center else TextAlign.Start,
        modifier = Modifier
            .semantics { heading() }
            .testTag(TAG_TITLE),
    )
}

@Composable
private fun Badge(text: String) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.small) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun Confidence(candidate: Candidate, language: String) {
    val percent = formatPercent(candidate.percent, language)
    val cd = stringResource(R.string.result_confidence_cd, percent)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = cd }
            .testTag(TAG_CONFIDENCE),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.result_confidence_label), style = MaterialTheme.typography.labelLarge)
            Text(percent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(progress = { candidate.probability.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun CandidateRow(label: String, name: String, candidate: Candidate, language: String) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .testTag(TAG_CANDIDATE),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Confidence(candidate, language)
        }
    }
}

@Composable
private fun CallButton(onCallHelpline: () -> Boolean) {
    val cd = stringResource(R.string.card_call_16123_cd)
    var noDialer by remember { mutableStateOf(false) }
    Button(
        onClick = { noDialer = !onCallHelpline() },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MIN_TOUCH)
            .semantics { contentDescription = cd }
            .testTag(TAG_CALL),
    ) { Text(stringResource(R.string.card_call_16123)) }
    if (noDialer) {
        Text(
            stringResource(R.string.card_call_no_dialer),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
private fun ListenButton(
    onPlayAudio: () -> Boolean,
    onStopAudio: () -> Unit,
    isAudioPlaying: (() -> Boolean)?,
) {
    var playing by remember { mutableStateOf(false) }
    var unavailable by remember { mutableStateOf(false) }
    if (isAudioPlaying != null) {
        // AudioPlayer has no completion callback: poll so the button resets when the clip ends.
        LaunchedEffect(playing) {
            while (playing) {
                delay(AUDIO_POLL_MS)
                if (!isAudioPlaying()) playing = false
            }
        }
    }
    val cd = stringResource(if (playing) R.string.card_audio_stop_cd else R.string.card_audio_play_cd)
    val buttonModifier = Modifier
        .fillMaxWidth()
        .heightIn(min = MIN_TOUCH)
        .semantics { contentDescription = cd }
        .testTag(TAG_AUDIO)
    if (playing) {
        Button(onClick = { onStopAudio(); playing = false }, modifier = buttonModifier) {
            Text(stringResource(R.string.card_audio_stop))
        }
    } else {
        OutlinedButton(
            onClick = {
                val started = onPlayAudio()
                playing = started
                unavailable = !started
            },
            modifier = buttonModifier,
        ) { Text(stringResource(R.string.card_audio_play)) }
    }
    if (unavailable) {
        Text(
            stringResource(R.string.card_audio_unavailable),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
private fun ResultActions(onRetake: () -> Unit, onHome: () -> Unit, onReportWrong: (() -> Unit)?) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onRetake,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MIN_TOUCH)
                .testTag(TAG_RETAKE),
        ) { Text(stringResource(R.string.result_retake)) }
        OutlinedButton(
            onClick = onHome,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MIN_TOUCH)
                .testTag(TAG_HOME),
        ) { Text(stringResource(R.string.nav_home)) }
        if (onReportWrong != null) {
            val cd = stringResource(R.string.result_report_wrong_cd)
            TextButton(
                onClick = onReportWrong,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MIN_TOUCH)
                    .semantics { contentDescription = cd }
                    .testTag(TAG_REPORT),
            ) { Text(stringResource(R.string.result_report_wrong)) }
        }
    }
}

/** Shown on every tier: screening aid, not a diagnosis; confirm with an officer / 16123. */
@Composable
private fun Disclaimer() {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .testTag(TAG_DISCLAIMER),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(stringResource(R.string.result_disclaimer_label), fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.result_disclaimer_body), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** No held result (process death, or opened from a placeholder): offer a new photo or Home. */
@Composable
fun NoResultView(onRetake: () -> Unit, onHome: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag(TAG_NO_RESULT),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.result_no_result),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        ResultActions(onRetake = onRetake, onHome = onHome, onReportWrong = null)
    }
}

private val MIN_TOUCH = 48.dp
private const val AUDIO_POLL_MS = 400L

const val TAG_RESULT = "result_screen"
const val TAG_KIND_PREFIX = "result_kind_"
const val TAG_TITLE = "result_title"
const val TAG_PHOTO = "result_photo"
const val TAG_HEATMAP = "result_heatmap"
const val TAG_HEATMAP_TOGGLE = "result_heatmap_toggle"
const val TAG_CONFIDENCE = "result_confidence"
const val TAG_CANDIDATE = "result_candidate"
const val TAG_CLEARER = "result_clearer_cta"
const val TAG_CALL = "result_call_16123"
const val TAG_AUDIO = "result_audio"
const val TAG_RETAKE = "result_retake"
const val TAG_HOME = "result_home"
const val TAG_REPORT = "result_report_wrong"
const val TAG_DISCLAIMER = "result_disclaimer"
const val TAG_NO_RESULT = "result_none"

// ---------------------------------------------------------------- previews

private fun previewPrediction(
    tier: Tier,
    top1: String,
    p1: Float,
    top2: String? = null,
    p2: Float = 0f,
    reason: AbstainReason = AbstainReason.NONE,
) = Prediction(
    tier = tier,
    top1 = ClassScore(top1, p1),
    top2 = top2?.let { ClassScore(it, p2) },
    probabilities = emptyMap(),
    abstainReason = reason,
    cam7x7 = null,
    inferenceMs = 120L,
)

private val previewCards = mapOf(
    "blast" to DiseaseCard(
        id = "blast", name = "ব্লাস্ট রোগ", summary = "ছত্রাকজনিত রোগ, পাতায় মাকু আকৃতির দাগ তৈরি করে।",
        symptoms = listOf("ধূসর মাঝখানসহ মাকু আকৃতির দাগ"), causes = listOf("দীর্ঘ সময় পাতা ভেজা থাকলে ছত্রাক বাড়ে"),
        prevention = listOf("অতিরিক্ত নাইট্রোজেন এড়িয়ে সুষম সার দিন"),
        whenToCallExpert = "দাগ দ্রুত মাঠে ছড়ালে ১৬১২৩ নম্বরে কল করুন।", severity = "act", sources = emptyList(),
    ),
    "brown_spot" to DiseaseCard(
        id = "brown_spot", name = "বাদামি দাগ রোগ", summary = "পাতায় ছোট বাদামি গোল দাগ।",
        symptoms = listOf("ছোট বাদামি গোল দাগ"), causes = listOf("পুষ্টির ঘাটতি"),
        prevention = listOf("সুষম সার দিন"), whenToCallExpert = "দাগ বাড়লে ১৬১২৩ নম্বরে কল করুন।",
        severity = "watch", sources = emptyList(),
    ),
    "healthy" to DiseaseCard(
        id = "healthy", name = "সুস্থ পাতা", summary = "কোনো রোগের লক্ষণ নেই।",
        symptoms = emptyList(), causes = emptyList(), prevention = listOf("নিয়মিত ক্ষেত পর্যবেক্ষণ করুন"),
        whenToCallExpert = "সন্দেহ হলে ১৬১২৩ নম্বরে কল করুন।", severity = "none", sources = emptyList(),
    ),
)

@Composable
private fun PreviewResult(prediction: Prediction, language: AppLanguage = AppLanguage.BN) {
    LocalizedContent(language) {
        AgroLeafTheme {
            Surface {
                ResultScreen(
                    state = ResultUiState.from(prediction),
                    cards = previewCards,
                    language = language.tag,
                    photo = null,
                    heatmap = null,
                    onPlayAudio = { true },
                    onCallHelpline = { true },
                    onRetake = {},
                    onHome = {},
                    onReportWrong = {},
                )
            }
        }
    }
}

@Preview(showBackground = true, name = "Result HIGH - disease (bn)", widthDp = 360, heightDp = 1400)
@Composable
private fun ResultHighPreview() = PreviewResult(previewPrediction(Tier.HIGH, "blast", 0.93f, "brown_spot", 0.04f))

@Preview(showBackground = true, name = "Result HIGH - healthy (en)", widthDp = 360, heightDp = 1200)
@Composable
private fun ResultHealthyPreview() =
    PreviewResult(previewPrediction(Tier.HIGH, "healthy", 0.95f, "blast", 0.02f), AppLanguage.EN)

@Preview(showBackground = true, name = "Result MEDIUM - two options (bn)", widthDp = 360, heightDp = 1800)
@Composable
private fun ResultMediumPreview() = PreviewResult(previewPrediction(Tier.MEDIUM, "blast", 0.68f, "brown_spot", 0.22f))

@Preview(showBackground = true, name = "Result LOW - not sure (bn)", widthDp = 360, heightDp = 900)
@Composable
private fun ResultLowPreview() = PreviewResult(previewPrediction(Tier.LOW, "blast", 0.41f, "brown_spot", 0.30f))

@Preview(showBackground = true, name = "Result NOT_RICE - dead leaf (en)", widthDp = 360, heightDp = 900)
@Composable
private fun ResultNotRicePreview() = PreviewResult(
    previewPrediction(Tier.NOT_RICE, "blast", 0.20f, reason = AbstainReason.DEAD_LEAF),
    AppLanguage.EN,
)
