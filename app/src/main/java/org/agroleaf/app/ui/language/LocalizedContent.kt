package org.agroleaf.app.ui.language

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.LayoutDirection

/**
 * Applies [language] to everything inside [content]: `stringResource` then reads values-bn or
 * values. No activity restart and no manifest change. The wrapped context still chains to the
 * activity, so activity-result launchers and permission requests keep working.
 */
@Composable
fun LocalizedContent(language: AppLanguage, content: @Composable () -> Unit) {
    val base = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val config = remember(language, baseConfig) {
        Configuration(baseConfig).apply { setLocales(LocaleList(language.locale)) }
    }
    val context = remember(base, config) { LocalizedContext(base, base.createConfigurationContext(config).resources) }
    CompositionLocalProvider(
        LocalContext provides context,
        LocalConfiguration provides config,
        LocalResources provides context.resources,
        LocalLayoutDirection provides LayoutDirection.Ltr,
        content = content,
    )
}

private class LocalizedContext(base: Context, private val localized: Resources) : ContextWrapper(base) {
    override fun getResources(): Resources = localized
}
