package org.agroleaf.app.ui.card

import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.agroleaf.app.R
import org.agroleaf.app.core.contracts.DiseaseCard
import java.util.Locale

/**
 * APP-DATA-004 disease card + guidance view.
 *
 * Renders an already-localized [DiseaseCard] (from ContentRepository) and its labels in
 * [language] ("bn" or "en"), independent of the device locale. Not scrollable itself:
 * host it in a scrolling container.
 *
 * Audio: pass [onPlayAudio] (returns true when the clip started), e.g.
 * `{ audioPlayer.play(tier, card.id) }`, plus `onStopAudio = audioPlayer::stop` and
 * `isAudioPlaying = { audioPlayer.isPlaying }` so the button returns to "stopped" when the
 * clip ends. Pass `onPlayAudio = null` to hide the button.
 *
 * Never shows chemicals or doses (the content has none). Always shows the 16123 call button;
 * by default it opens the dialer via [Helpline.dial] (ACTION_DIAL, no CALL_PHONE permission).
 */
@Composable
fun DiseaseCardView(
    card: DiseaseCard,
    language: String,
    onPlayAudio: (() -> Boolean)?,
    modifier: Modifier = Modifier,
    onStopAudio: () -> Unit = {},
    isAudioPlaying: (() -> Boolean)? = null,
    /** Returns false when no dialer could be opened; the view then shows a text fallback. */
    onCallHelpline: (() -> Boolean)? = null,
) {
    val res = rememberLocalizedResources(language)
    val context = LocalContext.current
    val severity = CardSections.severityOf(card)
    val sections = remember(card) { CardSections.sectionsFor(card) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(TAG_CARD),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = severityContainer(severity)),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = card.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .semantics { heading() }
                        .testTag(TAG_NAME),
                )
                Text(
                    text = res.getString(severityLabel(severity)),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag(TAG_SEVERITY),
                )
                Text(text = card.summary, style = MaterialTheme.typography.bodyLarge)
            }
        }

        if (onPlayAudio != null) {
            AudioPlayButton(
                res = res,
                onPlayAudio = onPlayAudio,
                onStopAudio = onStopAudio,
                isAudioPlaying = isAudioPlaying,
            )
        }

        sections.forEach { section ->
            GuidanceSection(
                title = res.getString(sectionTitle(section.type)),
                items = section.items,
                modifier = Modifier.testTag(sectionTag(section.type)),
            )
        }

        HelplineCallout(
            res = res,
            onCall = onCallHelpline ?: { Helpline.dial(context) },
        )
    }
}

/** A titled list of guidance points; each bullet is one TalkBack node. */
@Composable
fun GuidanceSection(
    title: String,
    items: List<String>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        items.forEach { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {},
            ) {
                Text(
                    text = "•",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.width(20.dp),
                )
                Text(text = item, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun AudioPlayButton(
    res: Resources,
    onPlayAudio: () -> Boolean,
    onStopAudio: () -> Unit,
    isAudioPlaying: (() -> Boolean)?,
) {
    var state by remember { mutableStateOf(AudioButtonState.STOPPED) }

    // AudioPlayer has no completion callback; poll so the button resets when the clip ends.
    if (isAudioPlaying != null) {
        LaunchedEffect(state) {
            while (state == AudioButtonState.PLAYING) {
                delay(AUDIO_POLL_MS)
                if (!isAudioPlaying()) state = state.afterStop()
            }
        }
    }

    val playing = state == AudioButtonState.PLAYING
    val label = res.getString(if (playing) R.string.card_audio_stop else R.string.card_audio_play)
    val description = res.getString(if (playing) R.string.card_audio_stop_cd else R.string.card_audio_play_cd)
    val buttonModifier = Modifier
        .fillMaxWidth()
        .heightIn(min = MIN_TOUCH)
        .semantics { contentDescription = description }
        .testTag(TAG_AUDIO)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (playing) {
            Button(
                onClick = {
                    onStopAudio()
                    state = state.afterStop()
                },
                modifier = buttonModifier,
            ) { Text(label) }
        } else {
            OutlinedButton(
                onClick = { state = state.afterPlayAttempt(onPlayAudio()) },
                modifier = buttonModifier,
            ) { Text(label) }
        }
        if (state == AudioButtonState.UNAVAILABLE) {
            Text(
                text = res.getString(R.string.card_audio_unavailable),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .testTag(TAG_AUDIO_UNAVAILABLE),
            )
        }
    }
}

@Composable
private fun HelplineCallout(res: Resources, onCall: () -> Boolean) {
    val callDescription = res.getString(R.string.card_call_16123_cd)
    var noDialer by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(TAG_HELPLINE),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = res.getString(R.string.card_confirm_officer),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Button(
                onClick = { noDialer = !onCall() },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MIN_TOUCH)
                    .semantics { contentDescription = callDescription }
                    .testTag(TAG_CALL),
            ) {
                Text(res.getString(R.string.card_call_16123))
            }
            if (noDialer) {
                Text(
                    text = res.getString(R.string.card_call_no_dialer),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .testTag(TAG_CALL_NO_DIALER),
                )
            }
        }
    }
}

/** Resources for [language] regardless of the device locale (content and labels must match). */
@Composable
private fun rememberLocalizedResources(language: String): Resources {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(language, configuration) {
        val tag = if (language.startsWith("bn")) "bn" else "en"
        val localized = Configuration(configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
        context.createConfigurationContext(localized).resources
    }
}

@Composable
private fun severityContainer(severity: CardSeverity): Color = when (severity) {
    CardSeverity.NONE -> MaterialTheme.colorScheme.primaryContainer
    CardSeverity.WATCH -> MaterialTheme.colorScheme.tertiaryContainer
    CardSeverity.ACT -> MaterialTheme.colorScheme.errorContainer
    CardSeverity.UNKNOWN -> MaterialTheme.colorScheme.surfaceVariant
}

private fun severityLabel(severity: CardSeverity): Int = when (severity) {
    CardSeverity.NONE -> R.string.card_severity_none
    CardSeverity.WATCH -> R.string.card_severity_watch
    CardSeverity.ACT -> R.string.card_severity_act
    CardSeverity.UNKNOWN -> R.string.card_severity_unknown
}

private fun sectionTitle(type: CardSectionType): Int = when (type) {
    CardSectionType.SYMPTOMS -> R.string.card_section_symptoms
    CardSectionType.PREVENTION -> R.string.card_section_prevention
    CardSectionType.CAUSES -> R.string.card_section_causes
    CardSectionType.WHEN_TO_CALL -> R.string.card_section_when_to_call
    CardSectionType.SOURCES -> R.string.card_section_sources
}

fun sectionTag(type: CardSectionType): String = "card_section_${type.name.lowercase()}"

const val TAG_CARD = "card_view"
const val TAG_NAME = "card_name"
const val TAG_SEVERITY = "card_severity"
const val TAG_AUDIO = "card_audio_button"
const val TAG_AUDIO_UNAVAILABLE = "card_audio_unavailable"
const val TAG_HELPLINE = "card_helpline"
const val TAG_CALL = "card_call_16123"
const val TAG_CALL_NO_DIALER = "card_call_no_dialer"

private val MIN_TOUCH = 48.dp
private const val AUDIO_POLL_MS = 400L

// ---------------------------------------------------------------- previews

private val previewCardEn = DiseaseCard(
    id = "blast",
    name = "Rice Blast",
    summary = "A fungal disease that causes spindle-shaped spots on leaves.",
    symptoms = listOf("Spindle-shaped spots with grey centres", "Brown or reddish borders around the spots"),
    causes = listOf("Fungus favoured by long leaf wetness and cool nights"),
    prevention = listOf("Remove infected stubble after harvest", "Avoid excess nitrogen; keep fertilizer balanced"),
    whenToCallExpert = "If spots spread quickly across the field, call 16123.",
    severity = "act",
    sources = listOf("Rice Knowledge Bank (https://www.knowledgebank.irri.org)"),
)

private val previewCardBn = DiseaseCard(
    id = "blast",
    name = "ব্লাস্ট রোগ",
    summary = "ছত্রাকজনিত রোগ, পাতায় মাকু আকৃতির দাগ তৈরি করে।",
    symptoms = listOf("ধূসর মাঝখানসহ মাকু আকৃতির দাগ", "দাগের চারপাশে বাদামি বা লালচে কিনারা"),
    causes = listOf("দীর্ঘ সময় পাতা ভেজা থাকলে ও ঠান্ডা রাতে ছত্রাক বাড়ে"),
    prevention = listOf("ফসল কাটার পর আক্রান্ত নাড়া সরিয়ে ফেলুন", "অতিরিক্ত নাইট্রোজেন এড়িয়ে সুষম সার দিন"),
    whenToCallExpert = "দাগ দ্রুত মাঠে ছড়ালে ১৬১২৩ নম্বরে কল করুন।",
    severity = "act",
    sources = listOf("Rice Knowledge Bank (https://www.knowledgebank.irri.org)"),
)

private val previewCardLong = previewCardBn.copy(
    severity = "watch",
    symptoms = List(4) { "খুব লম্বা লক্ষণের বর্ণনা যা ছোট পর্দায় কয়েক লাইনে ভেঙে যায় এবং তবুও পড়া সহজ থাকে (${it + 1})" },
    prevention = List(4) { "দীর্ঘ নিরাপদ করণীয়: জমি পরিষ্কার রাখুন, পানি নিষ্কাশন ঠিক রাখুন, সুষম সার দিন (${it + 1})" },
)

@Composable
private fun PreviewFrame(content: @Composable () -> Unit) {
    MaterialTheme {
        Surface {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            ) { content() }
        }
    }
}

@Preview(showBackground = true, name = "Card - en", locale = "en")
@Composable
private fun DiseaseCardEnPreview() {
    PreviewFrame { DiseaseCardView(previewCardEn, "en", onPlayAudio = { true }) }
}

@Preview(showBackground = true, name = "Card - bn", locale = "bn")
@Composable
private fun DiseaseCardBnPreview() {
    PreviewFrame { DiseaseCardView(previewCardBn, "bn", onPlayAudio = { true }) }
}

@Preview(showBackground = true, name = "Card - long text 320dp (bn)", locale = "bn", widthDp = 320, heightDp = 1400)
@Composable
private fun DiseaseCardLongPreview() {
    PreviewFrame { DiseaseCardView(previewCardLong, "bn", onPlayAudio = { false }) }
}

@Preview(showBackground = true, name = "Guidance section - 320dp", widthDp = 320)
@Composable
private fun GuidanceSectionPreview() {
    PreviewFrame { GuidanceSection("Symptoms to compare with your leaf", previewCardEn.symptoms) }
}
