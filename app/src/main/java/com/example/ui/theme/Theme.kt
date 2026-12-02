package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val WaveCircuitLightColorScheme =
  lightColorScheme(
    primary = PhosphorCyan,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD4F1F7),
    onPrimaryContainer = Color(0xFF004B59),
    secondary = SignalAmber,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFEF0D6),
    onSecondaryContainer = Color(0xFF78350F),
    tertiary = SignalEmerald,
    onTertiary = Color.White,
    background = LabBgDeep,
    onBackground = InkPrimary,
    surface = LabSurface,
    onSurface = InkPrimary,
    surfaceVariant = LabInset,
    onSurfaceVariant = InkSecondary,
    outline = LabSurfaceBorder,
    error = SignalMagenta,
    onError = Color.White,
  )

@Composable
fun WaveCircuitTheme(
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = WaveCircuitLightColorScheme,
    typography = WaveCircuitTypography,
    content = content,
  )
}
