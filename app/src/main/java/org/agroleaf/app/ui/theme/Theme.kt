package org.agroleaf.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AgroGreen = Color(0xFF2E7D32)
private val AgroGreenLight = Color(0xFFC8E6C9)

private val LightColors = lightColorScheme(
    primary = AgroGreen,
    onPrimary = Color.White,
    primaryContainer = AgroGreenLight,
    onPrimaryContainer = Color(0xFF0B3D0F),
    background = Color(0xFFFAFDF7),
    surface = Color(0xFFFAFDF7),
)

/** Base theme. APP-UI-001 extends it with Noto Sans Bengali and the language toggle. */
@Composable
fun AgroLeafTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LightColors, content = content)
}
