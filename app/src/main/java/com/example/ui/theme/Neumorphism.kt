package com.example.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Hardware-accelerated Soft White Neumorphism surface using fast dual-offset GPU drawRoundRect
 * layers and a crisp top-left bevel highlight (zero CPU shadowLayer blur stalls during 60fps pan/drag).
 */
fun Modifier.neuRaised(
  cornerRadius: Dp = 14.dp,
  elevation: Dp = 4.dp,
  surfaceColor: Color = LabSurface,
  lightColor: Color = NeuShadowLight,
  darkColor: Color = NeuShadowDark,
): Modifier =
  this.drawBehind {
    val radiusPx = cornerRadius.toPx()
    val offsetPx = elevation.toPx()
    val cr = CornerRadius(radiusPx, radiusPx)

    // Soft outer dark bottom-right shadow layers (fast GPU alpha falloff)
    drawRoundRect(
      color = darkColor.copy(alpha = 0.28f),
      topLeft = Offset(offsetPx * 1.15f, offsetPx * 1.15f),
      size = size,
      cornerRadius = cr,
    )
    drawRoundRect(
      color = darkColor.copy(alpha = 0.45f),
      topLeft = Offset(offsetPx * 0.6f, offsetPx * 0.6f),
      size = size,
      cornerRadius = cr,
    )

    // Soft bright top-left highlight layer
    drawRoundRect(
      color = lightColor.copy(alpha = 0.85f),
      topLeft = Offset(-offsetPx * 0.65f, -offsetPx * 0.65f),
      size = size,
      cornerRadius = cr,
    )

    // Main tinted faceplate fill
    drawRoundRect(
      color = surfaceColor,
      topLeft = Offset.Zero,
      size = size,
      cornerRadius = cr,
    )

    // Crisp 1dp diagonal bevel rim
    drawRoundRect(
      brush =
        Brush.linearGradient(
          colors = listOf(lightColor.copy(alpha = 0.95f), darkColor.copy(alpha = 0.45f)),
          start = Offset.Zero,
          end = Offset(size.width, size.height),
        ),
      topLeft = Offset.Zero,
      size = size,
      cornerRadius = cr,
      style = Stroke(width = 1.dp.toPx()),
    )
  }

/**
 * Draws a debossed/recessed soft neumorphic well (top-left inner shadow + bottom-right bright rim).
 */
fun Modifier.neuInset(
  cornerRadius: Dp = 10.dp,
  fillColor: Color = LabInset,
): Modifier =
  this.drawBehind {
    val r = cornerRadius.toPx()
    val cr = CornerRadius(r, r)
    drawRoundRect(
      color = fillColor,
      cornerRadius = cr,
    )
    drawRoundRect(
      brush =
        Brush.linearGradient(
          colors = listOf(NeuShadowDark.copy(alpha = 0.72f), NeuShadowLight.copy(alpha = 0.9f)),
          start = Offset.Zero,
          end = Offset(size.width, size.height),
        ),
      topLeft = Offset.Zero,
      size = Size(size.width, size.height),
      cornerRadius = cr,
      style = Stroke(width = 1.3.dp.toPx()),
    )
  }
