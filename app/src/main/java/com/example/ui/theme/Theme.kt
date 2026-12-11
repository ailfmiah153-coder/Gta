package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val LosSantoshDarkScheme = darkColorScheme(
    primary = SunsetGold,
    onPrimary = ObsidianAsphalt,
    primaryContainer = SunsetOrange,
    onPrimaryContainer = TextPrimary,
    secondary = CoastalTeal,
    onSecondary = ObsidianAsphalt,
    secondaryContainer = ElevatedGlass,
    onSecondaryContainer = CoastalTeal,
    tertiary = ViceMagenta,
    onTertiary = TextPrimary,
    background = ObsidianAsphalt,
    onBackground = TextPrimary,
    surface = MidnightSlate,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedGlass,
    onSurfaceVariant = TextSecondary,
    outline = SteelBorder,
    error = WantedCrimson,
    onError = TextPrimary
)

@Composable
fun LosSantoshTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LosSantoshDarkScheme,
        typography = Typography,
        content = content
    )
}
