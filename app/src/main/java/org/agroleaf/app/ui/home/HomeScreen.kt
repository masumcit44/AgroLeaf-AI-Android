package org.agroleaf.app.ui.home

import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import org.agroleaf.app.R
import org.agroleaf.app.ui.language.AppLanguage
import org.agroleaf.app.ui.language.LocalizedContent
import org.agroleaf.app.ui.theme.AgroGreenDark
import org.agroleaf.app.ui.theme.AgroGreenDeep
import org.agroleaf.app.ui.theme.AgroLeafTheme

/** Minimum touch target for every tappable element (Material + acceptance criteria). */
private val MinTouch = 48.dp

private data class Crop(@param:StringRes val name: Int, val active: Boolean)

private val Crops = listOf(
    Crop(R.string.home_crop_rice, active = true),
    Crop(R.string.home_crop_wheat, active = false),
    Crop(R.string.home_crop_potato, active = false),
    Crop(R.string.home_crop_tomato, active = false),
)

/**
 * APP-UI-001 Home: hero, two big actions (camera / gallery), crop chips (rice active,
 * others "coming soon"), History / About / Settings links, safety line with 16123.
 * Stateless: navigation and the language toggle are passed in as callbacks.
 */
@Composable
fun HomeScreen(
    onTakePhoto: () -> Unit,
    onPickGallery: () -> Unit,
    onHistory: () -> Unit,
    onAbout: () -> Unit,
    onSettings: () -> Unit,
    onToggleLanguage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val upcomingToast = stringResource(R.string.home_crop_upcoming_toast)
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            val toggleCd = stringResource(R.string.lang_toggle_cd)
            OutlinedButton(
                onClick = onToggleLanguage,
                modifier = Modifier
                    .heightIn(min = MinTouch)
                    .widthIn(min = MinTouch)
                    .testTag("home_lang_toggle")
                    .semantics { contentDescription = toggleCd },
            ) { Text(stringResource(R.string.lang_toggle)) }
        }

        Hero()

        val takeCd = stringResource(R.string.home_take_photo_cd)
        Button(
            onClick = onTakePhoto,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .testTag("home_take_photo")
                .semantics { contentDescription = takeCd },
        ) { Text(stringResource(R.string.home_take_photo), style = MaterialTheme.typography.titleMedium) }

        val galleryCd = stringResource(R.string.home_pick_gallery_cd)
        OutlinedButton(
            onClick = onPickGallery,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .testTag("home_pick_gallery")
                .semantics { contentDescription = galleryCd },
        ) { Text(stringResource(R.string.home_pick_gallery), style = MaterialTheme.typography.titleMedium) }

        Text(
            stringResource(R.string.home_crops_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Crops.chunked(2).forEach { pair ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    pair.forEach { crop ->
                        CropChip(
                            crop = crop,
                            onActive = onTakePhoto,
                            onUpcoming = { Toast.makeText(context, upcomingToast, Toast.LENGTH_SHORT).show() },
                        )
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            NavLink(R.string.nav_history, onHistory, "home_history", Modifier.weight(1f))
            NavLink(R.string.nav_about, onAbout, "home_about", Modifier.weight(1f))
            NavLink(R.string.nav_settings, onSettings, "home_settings", Modifier.weight(1f))
        }

        SafetyLine(onCall = {
            try {
                context.startActivity(Intent(Intent.ACTION_DIAL, "tel:16123".toUri()))
            } catch (e: ActivityNotFoundException) {
                // No dialer (e.g. tablet): the number is still shown on screen.
            }
        })
    }
}

@Composable
private fun Hero() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(listOf(AgroGreenDeep, AgroGreenDark)),
                RoundedCornerShape(24.dp),
            )
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            stringResource(R.string.home_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.home_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.85f),
        )
    }
}

@Composable
private fun CropChip(crop: Crop, onActive: () -> Unit, onUpcoming: () -> Unit) {
    val status = stringResource(if (crop.active) R.string.home_crop_active else R.string.home_crop_upcoming)
    val name = stringResource(crop.name)
    FilterChip(
        selected = crop.active,
        onClick = if (crop.active) onActive else onUpcoming,
        label = { Text("$name · $status") },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouch)
            .semantics { contentDescription = "$name, $status" },
    )
}

@Composable
private fun NavLink(@StringRes label: Int, onClick: () -> Unit, tag: String, modifier: Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = MinTouch).testTag(tag),
    ) { Text(stringResource(label)) }
}

@Composable
private fun SafetyLine(onCall: () -> Unit) {
    val callCd = stringResource(R.string.home_call_16123_cd)
    Text(
        text = stringResource(R.string.home_safety),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouch)
            .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(16.dp))
            .clickable(onClickLabel = callCd, role = Role.Button, onClick = onCall)
            .testTag("home_safety")
            .padding(12.dp),
    )
}

@Preview(name = "Home bn", showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun HomePreviewBn() {
    LocalizedContent(AppLanguage.BN) {
        AgroLeafTheme { HomeScreen({}, {}, {}, {}, {}, {}) }
    }
}

@Preview(name = "Home en", showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun HomePreviewEn() {
    LocalizedContent(AppLanguage.EN) {
        AgroLeafTheme { HomeScreen({}, {}, {}, {}, {}, {}) }
    }
}
