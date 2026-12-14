package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val RacingColorScheme = darkColorScheme(
    primary = RacingAccent,
    onPrimary = PanelWhite,
    primaryContainer = RacingAccentDark,
    onPrimaryContainer = PanelWhite,
    secondary = PanelWhite,
    onSecondary = TextOnWhite,
    secondaryContainer = CharcoalElevated,
    onSecondaryContainer = TextPrimary,
    tertiary = CharcoalElevated,
    onTertiary = TextPrimary,
    background = CharcoalBg,
    onBackground = TextPrimary,
    surface = CharcoalSurface,
    onSurface = TextPrimary,
    surfaceVariant = CharcoalCard,
    onSurfaceVariant = TextSecondary,
    outline = CharcoalBorder,
    error = DangerRed,
    onError = PanelWhite
)

val RacingShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun NeonDriftTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RacingColorScheme,
        typography = RacingTypography,
        shapes = RacingShapes,
        content = content
    )
}
