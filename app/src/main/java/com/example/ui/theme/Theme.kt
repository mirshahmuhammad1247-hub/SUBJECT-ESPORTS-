package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val EsportsDarkScheme = darkColorScheme(
    primary = NeonEmber,
    onPrimary = BgObsidian,
    primaryContainer = NeonEmber.copy(alpha = 0.22f),
    onPrimaryContainer = NeonEmber,
    secondary = GoldAccent,
    onSecondary = BgObsidian,
    secondaryContainer = NeonEmber.copy(alpha = 0.18f),
    onSecondaryContainer = NeonEmber,
    tertiary = CyberCyan,
    onTertiary = BgObsidian,
    background = BgObsidian,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = BorderSlate,
    error = CrimsonAlert,
    onError = TextPrimary
)

@Composable
fun SubjectEsportsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = EsportsDarkScheme,
        typography = EsportsTypography,
        content = content
    )
}
