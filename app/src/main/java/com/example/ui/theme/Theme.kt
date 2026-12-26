package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ParkCarColorScheme = darkColorScheme(
    primary = CyanPrimary,
    onPrimary = ObsidianBg,
    primaryContainer = CyanContainer,
    onPrimaryContainer = TextPrimary,
    secondary = AmberReverse,
    onSecondary = ObsidianBg,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = EmeraldSafe,
    onTertiary = ObsidianBg,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = TextPrimary,
    error = CoralDanger,
    onError = TextPrimary,
    errorContainer = CoralContainer,
    onErrorContainer = TextPrimary,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = CarbonSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateGlassLight,
    onSurfaceVariant = TextSecondary,
    outline = GlassBorder,
    outlineVariant = SteelInactive
)

private val ParkCarShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun ParkCarTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ParkCarColorScheme,
        typography = Typography,
        shapes = ParkCarShapes,
        content = content
    )
}
