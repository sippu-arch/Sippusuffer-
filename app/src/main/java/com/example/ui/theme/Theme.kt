package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val SippuDarkColorScheme = darkColorScheme(
    primary = HyperLime,
    onPrimary = ObsidianVoid,
    secondary = ElectricCyan,
    onSecondary = ObsidianVoid,
    tertiary = AmberFlare,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = FrostWhite,
    surface = ObsidianSurface,
    onSurface = FrostWhite,
    surfaceVariant = ObsidianPanel,
    onSurfaceVariant = MutedSlate,
    outline = SteelBorder,
    error = CrimsonBlade,
    onError = FrostWhite,
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = SippuDarkColorScheme,
        typography = SippuTypography,
        content = content,
    )
}
