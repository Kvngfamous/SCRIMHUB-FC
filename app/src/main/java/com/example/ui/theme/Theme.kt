package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ScrimHubColorScheme = darkColorScheme(
    primary = PitchGreen,
    onPrimary = OnPitchGreen,
    primaryContainer = PitchGreenGlow,
    onPrimaryContainer = PitchGreen,
    secondary = AmberWarning,
    onSecondary = OnPitchGreen,
    secondaryContainer = AmberGlow,
    onSecondaryContainer = AmberWarning,
    tertiary = CyanInfo,
    onTertiary = OnPitchGreen,
    tertiaryContainer = CyanGlow,
    onTertiaryContainer = CyanInfo,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = CardSurface,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedSurface,
    onSurfaceVariant = TextSecondary,
    outline = CrispBorder,
    outlineVariant = StrongBorder,
    error = CrimsonDispute,
    onError = TextPrimary,
    errorContainer = CrimsonGlow,
    onErrorContainer = CrimsonDispute
)

private val ScrimHubShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ScrimHubTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ScrimHubColorScheme,
        typography = ScrimTypography,
        shapes = ScrimHubShapes,
        content = content
    )
}
