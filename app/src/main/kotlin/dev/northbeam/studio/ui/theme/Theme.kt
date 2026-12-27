package dev.northbeam.studio.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFF6FA8FF),
    onPrimary = Color(0xFF081223),
    secondary = Color(0xFF6EE7D2),
    onSecondary = Color(0xFF06201C),
    background = Color(0xFF0B0E16),
    surface = Color(0xFF141B29),
    surfaceVariant = Color(0xFF1E2738),
    onBackground = Color(0xFFE8EDF7),
    onSurface = Color(0xFFE8EDF7),
    error = Color(0xFFFF6B6B),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF2459B8),
    onPrimary = Color.White,
    secondary = Color(0xFF0E8B7A),
    onSecondary = Color.White,
    background = Color(0xFFF2F5FA),
    surface = Color.White,
    surfaceVariant = Color(0xFFE4EBF5),
    onBackground = Color(0xFF111827),
    onSurface = Color(0xFF111827),
    error = Color(0xFFC62828),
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
