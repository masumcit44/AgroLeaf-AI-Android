package org.agroleaf.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp

// Colours from the reference web app (components/Layout.tsx, HelpCall.tsx, Disclaimer.tsx).
val AgroGreen = Color(0xFF0B5D3B)        // primary buttons, active nav
val AgroGreenDark = Color(0xFF0F5132)    // header bar
val AgroGreenDeep = Color(0xFF0B3B24)    // hero gradient start
val AgroGreenMint = Color(0xFFE6F4ED)    // chips / containers
val AgroInk = Color(0xFF0E1F16)          // body text
val AgroMuted = Color(0xFF4A5F52)        // secondary text
val AgroOutline = Color(0xFFE3E8DC)
val AgroSurface = Color(0xFFF8F9F5)
val AgroAmber = Color(0xFFB45309)        // safety / warning accent
val AgroAmberLight = Color(0xFFFEF3C7)

private val LightColors = lightColorScheme(
    primary = AgroGreen,
    onPrimary = Color.White,
    primaryContainer = AgroGreenMint,
    onPrimaryContainer = AgroGreenDeep,
    secondary = AgroGreenDark,
    onSecondary = Color.White,
    tertiary = AgroAmber,
    tertiaryContainer = AgroAmberLight,
    onTertiaryContainer = Color(0xFF5C2A04),
    background = AgroSurface,
    onBackground = AgroInk,
    surface = Color.White,
    onSurface = AgroInk,
    surfaceVariant = AgroGreenMint,
    onSurfaceVariant = AgroMuted,
    outline = AgroOutline,
)

/**
 * Bangla font: Android 7+ (our minSdk 24) ships Noto Sans Bengali as the system fallback for
 * Bengali script, so FontFamily.Default renders Bangla correctly without bundling a font
 * (keeps the APK small). A bundled Noto Sans Bengali / Hind Siliguri font was considered but
 * needs a download (pending approval); until then the system font is used. Line height is a
 * little taller than Material's default because Bengali vowel signs sit above and below the line.
 */
val AppFontFamily: FontFamily = FontFamily.Default

private val Base = Typography()

private fun TextStyle.bangla(): TextStyle =
    copy(fontFamily = AppFontFamily, lineHeight = (fontSize.value * 1.4f).sp)

private val AppTypography = Typography(
    displayLarge = Base.displayLarge.bangla(),
    displayMedium = Base.displayMedium.bangla(),
    displaySmall = Base.displaySmall.bangla(),
    headlineLarge = Base.headlineLarge.bangla(),
    headlineMedium = Base.headlineMedium.bangla(),
    headlineSmall = Base.headlineSmall.bangla(),
    titleLarge = Base.titleLarge.bangla(),
    titleMedium = Base.titleMedium.bangla(),
    titleSmall = Base.titleSmall.bangla(),
    bodyLarge = Base.bodyLarge.bangla(),
    bodyMedium = Base.bodyMedium.bangla(),
    bodySmall = Base.bodySmall.bangla(),
    labelLarge = Base.labelLarge.bangla(),
    labelMedium = Base.labelMedium.bangla(),
    labelSmall = Base.labelSmall.bangla(),
)

/** App theme: reference colours + Bangla-friendly typography. */
@Composable
fun AgroLeafTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LightColors, typography = AppTypography, content = content)
}
