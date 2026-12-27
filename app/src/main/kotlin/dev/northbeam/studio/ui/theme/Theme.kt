package dev.northbeam.studio.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF6B3D), // live_amber — primary action (Go Live / END)
    onPrimary = Color(0xFF05121A),
    secondary = Color(0xFF34D3E8), // accent_electric_cyan — links, focus, selected
    onSecondary = Color(0xFF05121A),
    background = Color(0xFF101318), // bg_deep_charcoal
    surface = Color(0xFF1A1F27), // surface_panel
    surfaceVariant = Color(0xFF232B38), // surface_elevated
    onBackground = Color(0xFFE8EDF7), // text_primary
    onSurface = Color(0xFFE8EDF7), // text_primary
    error = Color(0xFFFF5252), // error
)

private val LightColors = lightColorScheme(
    primary = Color(0xFFFF6B3D),
    onPrimary = Color(0xFF05121A),
    secondary = Color(0xFF0AA2B8),
    onSecondary = Color(0xFF05121A),
    background = Color(0xFF101318),
    surface = Color(0xFF1A1F27),
    surfaceVariant = Color(0xFF232B38),
    onBackground = Color(0xFFE8EDF7),
    onSurface = Color(0xFFE8EDF7),
    error = Color(0xFFFF5252),
)

@Composable
fun NorthbeamTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
