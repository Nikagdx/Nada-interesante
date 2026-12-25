package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val CyberclubColorScheme = darkColorScheme(
    primary = CyberCyan,
    onPrimary = ObsidianBg,
    primaryContainer = ArenaSurfaceElevated,
    onPrimaryContainer = IceText,
    secondary = VoidPurple,
    onSecondary = IceText,
    secondaryContainer = CyberMagentaDim,
    onSecondaryContainer = IceText,
    tertiary = TacticalAmber,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = IceText,
    surface = ArenaSurface,
    onSurface = IceText,
    surfaceVariant = ArenaSurfaceElevated,
    onSurfaceVariant = MutedIce,
    outline = ArenaOutline,
    error = CriticalRed,
    onError = ObsidianBg
)

@Composable
fun CyberclubDuelTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CyberclubColorScheme,
        typography = Typography,
        content = content
    )
}
