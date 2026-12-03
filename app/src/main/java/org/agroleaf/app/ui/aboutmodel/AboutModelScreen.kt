package org.agroleaf.app.ui.aboutmodel

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.agroleaf.app.R
import org.agroleaf.app.ml.ModelMeta
import org.agroleaf.app.ml.Thresholds
import org.agroleaf.app.ui.card.Helpline
import org.agroleaf.app.ui.common.states.LoadingView
import org.agroleaf.app.ui.language.AppLanguage
import org.agroleaf.app.ui.language.LocalizedContent
import org.agroleaf.app.ui.navigation.Routes
import org.agroleaf.app.ui.theme.AgroLeafTheme

private sealed interface AboutLoad {
    data object Loading : AboutLoad
    data class Ready(val content: AboutModelContent) : AboutLoad
    data object Failed : AboutLoad
}

/** Nav destination: loads model_meta.json + report.json off the main thread, then shows [AboutModelScreen]. */
@Composable
fun AboutModelRoute(language: AppLanguage, onBack: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val state by produceState<AboutLoad>(AboutLoad.Loading, context) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val meta = ModelMeta.load(context)
                val report = context.assets.open(ModelMeta.REPORT_ASSET).bufferedReader().use { it.readText() }
                AboutLoad.Ready(AboutModelContent.build(meta, report))
            }.getOrElse { AboutLoad.Failed }
        }
    }
    when (val s = state) {
        AboutLoad.Loading -> LoadingView(modifier = Modifier.testTag(SCREEN_TAG))
        is AboutLoad.Ready -> AboutModelScreen(s.content, language, onBack)
        AboutLoad.Failed -> Column(
            Modifier.fillMaxSize().padding(16.dp).testTag(SCREEN_TAG),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.aboutmodel_error),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.semantics { heading() },
            )
            BackButton(onBack)
        }
    }
}

/**
 * APP-DATA-005 About-this-model screen: version, trained from scratch, classes, how the
 * confidence tiers work, labelled metrics (test set + n each), results by place including the
 * Sirajganj + Pabna failure, known limits and the "screening aid, not a diagnosis; 16123" notice.
 */
@Composable
fun AboutModelScreen(
    content: AboutModelContent,
    language: AppLanguage,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** Returns false when no dialer could be opened (a text fallback is then shown). */
    onCallHelpline: (() -> Boolean)? = null,
) {
    val bn = language == AppLanguage.BN
    val context = LocalContext.current
    val call = onCallHelpline ?: { Helpline.dial(context) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag(SCREEN_TAG),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            stringResource(R.string.title_about_model),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        Disclaimer(onCall = call)

        Section {
            Text(stringResource(R.string.aboutmodel_version, content.version), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(if (content.trainedFromScratch) R.string.aboutmodel_scratch else R.string.aboutmodel_not_scratch),
                modifier = Modifier.testTag("aboutmodel_scratch"),
            )
            Text(stringResource(R.string.aboutmodel_offline))
            Text(
                stringResource(
                    R.string.aboutmodel_data,
                    AboutModelFormat.count(content.trainImages, bn),
                    AboutModelFormat.count(content.valImages, bn),
                    AboutModelFormat.count(content.testImages, bn),
                ),
            )
        }

        Section(R.string.aboutmodel_classes_title) {
            Text(stringResource(R.string.aboutmodel_classes_body))
            content.classIds.forEach { id ->
                CLASS_NAMES[id]?.let { Text("• " + stringResource(it), modifier = Modifier.testTag("aboutmodel_class_$id")) }
            }
        }

        Section(R.string.aboutmodel_tiers_title) {
            val t = content.thresholds
            Text(stringResource(R.string.aboutmodel_tier_high, pct(t.high, bn), pct(t.healthyHigh, bn)))
            Text(stringResource(R.string.aboutmodel_tier_medium, pct(t.medium, bn)))
            Text(stringResource(R.string.aboutmodel_tier_low))
            Text(stringResource(R.string.aboutmodel_tier_not_rice))
            Text(stringResource(R.string.aboutmodel_tiers_measured), fontWeight = FontWeight.SemiBold)
            content.tiers.forEach { tier ->
                Text(
                    TIER_NAMES[tier.tierId]?.let { stringResource(it) } ?: tier.tierId,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.semantics { heading() },
                )
                MetricRow(tier.share, bn)
                MetricRow(tier.accuracy, bn)
            }
        }

        Section(R.string.aboutmodel_metrics_title) {
            Text(stringResource(R.string.aboutmodel_metrics_body))
            content.headline.forEach { MetricRow(it, bn) }
        }

        Section(R.string.aboutmodel_places_title) {
            Text(stringResource(R.string.aboutmodel_places_body))
        }
        content.places.forEach { PlaceCard(it, bn) }

        Section(R.string.aboutmodel_limits_title) {
            content.limits.forEach { Text("• " + it.pick(bn)) }
        }

        Disclaimer(onCall = call)
        BackButton(onBack)
    }
}

@Composable
private fun Section(@StringRes title: Int? = null, body: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            title?.let {
                Text(
                    stringResource(it),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() },
                )
            }
            body()
        }
    }
}

/** One number with its test set and n; read out by TalkBack as one sentence. */
@Composable
private fun MetricRow(metric: DisplayMetric, bn: Boolean) {
    val label = metric.label.pick(bn)
    val value = metric.formattedValue(bn)
    val testSet = metric.testSet.pick(bn)
    val n = AboutModelFormat.count(metric.n, bn)
    val description = stringResource(R.string.aboutmodel_metric_cd, label, value, testSet, n)
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clearAndSetSemantics { contentDescription = description }
            .testTag("aboutmodel_metric"),
    ) {
        Text("$label: $value", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        Text(
            stringResource(R.string.aboutmodel_test_set, testSet) + " · " + stringResource(R.string.aboutmodel_n, n),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PlaceCard(place: PlaceSection, bn: Boolean) {
    val warn = place.isWeakness
    Card(
        modifier = Modifier.fillMaxWidth().testTag("aboutmodel_place"),
        colors = CardDefaults.cardColors(
            containerColor = if (warn) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surface,
            contentColor = if (warn) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                place.place.pick(bn),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            if (warn) Text(stringResource(R.string.aboutmodel_weakness), fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.aboutmodel_source, place.source.pick(bn)), style = MaterialTheme.typography.bodySmall)
            Text(place.inTraining.pick(bn), style = MaterialTheme.typography.bodySmall)
            place.metrics.forEach { MetricRow(it, bn) }
            Text(place.note.pick(bn), fontWeight = if (warn) FontWeight.SemiBold else FontWeight.Normal)
        }
    }
}

@Composable
private fun Disclaimer(onCall: () -> Boolean) {
    var noDialer by remember { mutableStateOf(false) }
    val callDescription = stringResource(R.string.card_call_16123_cd)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.aboutmodel_disclaimer), fontWeight = FontWeight.SemiBold)
            Button(
                onClick = { noDialer = !onCall() },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = callDescription }
                    .testTag("aboutmodel_call"),
            ) { Text(stringResource(R.string.card_call_16123)) }
            if (noDialer) Text(stringResource(R.string.card_call_no_dialer))
        }
    }
}

@Composable
private fun BackButton(onBack: () -> Unit) {
    OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(stringResource(R.string.nav_back))
    }
}

private fun pct(value: Double, bn: Boolean) = AboutModelFormat.threshold(value, bn)

private const val SCREEN_TAG = "screen_${Routes.ABOUT_MODEL}"

/** Display name per model class id (see `AboutModelContentTest` for coverage of every class). */
internal val CLASS_NAMES: Map<String, Int> = mapOf(
    "healthy" to R.string.aboutmodel_class_healthy,
    "blast" to R.string.aboutmodel_class_blast,
    "brown_spot" to R.string.aboutmodel_class_brown_spot,
    "leaf_smut" to R.string.aboutmodel_class_leaf_smut,
    "tungro" to R.string.aboutmodel_class_tungro,
    "sheath_blight" to R.string.aboutmodel_class_sheath_blight,
    "not_rice" to R.string.aboutmodel_class_not_rice,
)

internal val TIER_NAMES: Map<String, Int> = mapOf(
    "high" to R.string.aboutmodel_tier_name_high,
    "medium" to R.string.aboutmodel_tier_name_medium,
    "low" to R.string.aboutmodel_tier_name_low,
)

/** Small fixed content for previews (real values come from the bundled assets at runtime). */
private fun previewContent(): AboutModelContent {
    val internal = Bilingual("internal test", "অভ্যন্তরীণ টেস্ট")
    val m = DisplayMetric(Bilingual("Macro-F1, 6 rice classes", "ম্যাক্রো-F1, ধানের ৬টি শ্রেণি"), 0.8925, false, internal, 1901)
    return AboutModelContent(
        version = "v2-blend-p2-p3-scratch-gate",
        trainedFromScratch = true,
        classIds = ModelMeta.EXPECTED_CLASSES,
        thresholds = Thresholds(high = 0.65, medium = 0.57, healthyHigh = 0.72, notRice = 0.9471),
        trainImages = 8863, valImages = 1902, testImages = 1901,
        headline = listOf(m),
        tiers = listOf(
            TierRow(
                "high",
                DisplayMetric(Bilingual("Share of photos", "ছবির অংশ"), 0.9253, true, internal, 1901),
                DisplayMetric(Bilingual("Accuracy in this tier", "এই স্তরে নির্ভুলতা"), 0.9437, true, internal, 1759),
            ),
        ),
        places = listOf(
            PlaceSection(
                Bilingual("Sirajganj + Pabna", "সিরাজগঞ্জ + পাবনা"),
                Bilingual("Mendeley field photos", "Mendeley মাঠের ছবি"),
                Bilingual("Not used in training", "শেখানোর কাজে ব্যবহার হয়নি"),
                listOf(PlaceResults.SP_ACCURACY.toDisplay(), PlaceResults.SP_UNKNOWN_CONFIDENT_WRONG.toDisplay()),
                Bilingual("A serious failure.", "এটি একটি বড় ব্যর্থতা।"),
                isWeakness = true,
            ),
        ),
        limits = listOf(Bilingual("Photos of a screen are unreliable.", "স্ক্রিনের ছবি নির্ভরযোগ্য নয়।")),
    )
}

@Preview(name = "About model bn", showBackground = true, widthDp = 360, heightDp = 1600)
@Composable
private fun AboutModelPreviewBn() {
    LocalizedContent(AppLanguage.BN) {
        AgroLeafTheme { AboutModelScreen(previewContent(), AppLanguage.BN, onBack = {}, onCallHelpline = { true }) }
    }
}

@Preview(name = "About model en", showBackground = true, widthDp = 360, heightDp = 1600)
@Composable
private fun AboutModelPreviewEn() {
    LocalizedContent(AppLanguage.EN) {
        AgroLeafTheme { AboutModelScreen(previewContent(), AppLanguage.EN, onBack = {}, onCallHelpline = { true }) }
    }
}
