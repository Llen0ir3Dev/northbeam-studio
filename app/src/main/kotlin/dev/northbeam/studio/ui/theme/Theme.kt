package dev.northbeam.studio.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Single source of truth for the reference design language.
 * See docs/DESIGN_TOKENS.md for the full specification and provenance.
 */
object NorthbeamTokens {
    object Colors {
        // Measured from com.prism.live 5.5.2 resources.arsc (see docs/DESIGN_TOKENS.md).
        val BgMidnight = Color(0xFF020107)
        val BgDeepCharcoal = Color(0xFF161518)       // color/dark
        val SurfacePanel = Color(0xFF1D1D1D)         // color/color_1d1d1d
        val SurfaceBottomMenu = Color(0xFF1E1E1F)    // color/mystudio_bottom_menu_background
        val SurfaceElevated = Color(0xFF282828)      // color/color_282828
        val HeaderSlate = Color(0xFF464E66)          // color/header_background
        val AccentLime = Color(0xFFEFFC35)           // color/button_background_enable
        val AccentLimePressed = Color(0xFFD2DF15)    // color/button_background_pressed
        val ButtonDisabled = Color(0xFFEAEBED)       // color/button_background_disable
        val LiveAmber = Color(0xFFFF273B)            // color/color_ff273b — LIVE/REC red
        val Error = Color(0xFFFF7043)                // color/error_color_material_dark
        val TextPrimary = Color(0xFFFFFFFF)          // color/white
        val TextSecondary = Color(0xFFB3B3B3)        // color/secondary_text_default_material_dark (#B3FFFFFF)
        val TextDisabled = Color(0xFF4D4D4D)         // color/primary_text_disabled_material_dark (#4DFFFFFF)
        val BorderSubtle = Color(0xFF333333)         // color/white_20 (#33FFFFFF) on dark
        val OnAccent = Color(0xFF020107)             // color/button_text_color_enable
        val TextDisabledOnAccent = Color(0x33050407) // color/button_text_color_disable
        val LightPanel = Color(0xFFF9F9F9)           // color/tab_background
        val LightPanelText = Color(0xFF1E1E1E)       // color/target_item_text
        val Scrim = Color(0xB3020107)                // color/bg_effect_item_default_bg
    }

    /** Measured reference spacing scale (dp). */
    object Spacing {
        val D2: Dp = 2.dp
        val D4: Dp = 4.dp
        val D6: Dp = 6.dp
        val D8: Dp = 8.dp
        val D10: Dp = 10.dp
        val D12: Dp = 12.dp
        val D16: Dp = 16.dp
        val D20: Dp = 20.dp
        val D24: Dp = 24.dp
        val D32: Dp = 32.dp
        val D48: Dp = 48.dp

        val Xs: Dp get() = D4
        val Sm: Dp get() = D8
        val Md: Dp get() = D12
        val Lg: Dp get() = D16
        val Xl: Dp get() = D20
        val Xxl: Dp get() = D24
        val Xxxl: Dp get() = D32
        val Huge: Dp get() = D48
    }

    val Shapes = androidx.compose.material3.Shapes(
        extraSmall = RoundedCornerShape(Spacing.D4),
        small = RoundedCornerShape(Spacing.D10), // effect_item_round_radius
        medium = RoundedCornerShape(Spacing.D8),
        large = RoundedCornerShape(Spacing.D8),
        extraLarge = RoundedCornerShape(Spacing.D8),
    )
    val CardShape = RoundedCornerShape(Spacing.D8)
    val ButtonShape = RoundedCornerShape(50)

    val Typography = androidx.compose.material3.Typography(
        displaySmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Colors.TextPrimary),
        headlineSmall = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Colors.TextPrimary),
        titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Colors.TextPrimary),
        bodyLarge = TextStyle(fontSize = 14.sp, color = Colors.TextPrimary),
        bodyMedium = TextStyle(fontSize = 14.sp, color = Colors.TextPrimary),
        bodySmall = TextStyle(fontSize = 12.sp, color = Colors.TextSecondary),
        labelLarge = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Colors.TextPrimary),
        labelSmall = TextStyle(fontSize = 11.sp, color = Colors.TextSecondary),
    )
}

private val DarkColors = darkColorScheme(
    primary = NorthbeamTokens.Colors.AccentLime,
    onPrimary = NorthbeamTokens.Colors.OnAccent,
    secondary = NorthbeamTokens.Colors.AccentLime,
    onSecondary = NorthbeamTokens.Colors.OnAccent,
    background = NorthbeamTokens.Colors.BgDeepCharcoal,
    surface = NorthbeamTokens.Colors.SurfacePanel,
    surfaceVariant = NorthbeamTokens.Colors.SurfaceElevated,
    onBackground = NorthbeamTokens.Colors.TextPrimary,
    onSurface = NorthbeamTokens.Colors.TextPrimary,
    onSurfaceVariant = NorthbeamTokens.Colors.TextSecondary,
    error = NorthbeamTokens.Colors.Error,
    outline = NorthbeamTokens.Colors.BorderSubtle,
)

// The reference studio interface is dark-only; both branches use the measured dark palette.
private val LightColors = DarkColors

@Composable
fun NorthbeamTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = NorthbeamTokens.Typography,
        shapes = NorthbeamTokens.Shapes,
        content = content,
    )
}
