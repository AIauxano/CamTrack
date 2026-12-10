package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldPrimaryContainer,
    onPrimaryContainer = EmeraldOnPrimaryContainer,
    secondary = AmberSecondary,
    onSecondary = AmberOnSecondary,
    secondaryContainer = AmberSecondaryContainer,
    onSecondaryContainer = AmberOnSecondaryContainer,
    tertiary = CrimsonTertiary,
    onTertiary = CrimsonOnTertiary,
    tertiaryContainer = CrimsonTertiaryContainer,
    onTertiaryContainer = CrimsonOnTertiaryContainer,
    background = SandstoneBackground,
    onBackground = SandstoneOnSurface,
    surface = SandstoneSurface,
    onSurface = SandstoneOnSurface,
    surfaceVariant = SandstoneSurfaceVariant,
    onSurfaceVariant = SandstoneOnSurfaceVariant,
    outline = SandstoneOutline,
    outlineVariant = SandstoneOutlineVariant
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = DarkEmeraldOnPrimary,
    primaryContainer = DarkEmeraldPrimaryContainer,
    onPrimaryContainer = DarkEmeraldOnPrimaryContainer,
    secondary = DarkAmberSecondary,
    onSecondary = DarkAmberOnSecondary,
    secondaryContainer = DarkAmberSecondaryContainer,
    onSecondaryContainer = DarkAmberOnSecondaryContainer,
    tertiary = DarkCrimsonTertiary,
    onTertiary = DarkCrimsonOnTertiary,
    tertiaryContainer = DarkCrimsonTertiaryContainer,
    onTertiaryContainer = DarkCrimsonOnTertiaryContainer,
    background = DarkForestBackground,
    onBackground = DarkForestOnSurface,
    surface = DarkForestSurface,
    onSurface = DarkForestOnSurface,
    surfaceVariant = DarkForestSurfaceVariant,
    onSurfaceVariant = DarkForestOnSurfaceVariant,
    outline = DarkForestOutline,
    outlineVariant = DarkForestOutlineVariant
)

val CamTrackShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CamTrackTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = CamTrackShapes,
        content = content
    )
}
