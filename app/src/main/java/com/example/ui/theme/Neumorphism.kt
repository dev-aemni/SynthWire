package com.example.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Draws soft white neumorphic outer shadows (top-left bright highlight + bottom-right soft cool shadow)
 * and a rounded hardware surface fill.
 */
fun Modifier.neuRaised(
  cornerRadius: Dp = 14.dp,
  elevation: Dp = 5.dp,
  surfaceColor: Color = LabSurface,
  lightColor: Color = NeuShadowLight,
  darkColor: Color = NeuShadowDark,
): Modifier =
  this.drawBehind {
    val radiusPx = cornerRadius.toPx()
    val offsetPx = elevation.toPx()
    val blurPx = offsetPx * 1.8f

    drawIntoCanvas { canvas ->
      val paintLight = Paint()
      val fwLight = paintLight.asFrameworkPaint()
      fwLight.isAntiAlias = true
      fwLight.color = surfaceColor.toArgb()
      fwLight.setShadowLayer(blurPx, -offsetPx, -offsetPx, lightColor.toArgb())
      canvas.drawRoundRect(0f, 0f, size.width, size.height, radiusPx, radiusPx, paintLight)

      val paintDark = Paint()
      val fwDark = paintDark.asFrameworkPaint()
      fwDark.isAntiAlias = true
      fwDark.color = surfaceColor.toArgb()
      fwDark.setShadowLayer(blurPx, offsetPx, offsetPx, darkColor.toArgb())
      canvas.drawRoundRect(0f, 0f, size.width, size.height, radiusPx, radiusPx, paintDark)
    }

    drawRoundRect(
      color = surfaceColor,
      topLeft = Offset.Zero,
      size = Size(size.width, size.height),
      cornerRadius = CornerRadius(radiusPx, radiusPx),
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
    drawRoundRect(
      color = fillColor,
      cornerRadius = CornerRadius(r, r),
    )
    val stroke = 1.5.dp.toPx()
    // Top & left cool inner edge
    drawLine(
      color = NeuShadowDark.copy(alpha = 0.75f),
      start = Offset(r * 0.4f, stroke * 0.5f),
      end = Offset(size.width - r * 0.4f, stroke * 0.5f),
      strokeWidth = stroke,
    )
    drawLine(
      color = NeuShadowDark.copy(alpha = 0.65f),
      start = Offset(stroke * 0.5f, r * 0.4f),
      end = Offset(stroke * 0.5f, size.height - r * 0.4f),
      strokeWidth = stroke,
    )
    // Bottom & right bright inner highlight
    drawLine(
      color = NeuShadowLight.copy(alpha = 0.9f),
      start = Offset(r * 0.4f, size.height - stroke * 0.5f),
      end = Offset(size.width - r * 0.4f, size.height - stroke * 0.5f),
      strokeWidth = stroke,
    )
    drawLine(
      color = NeuShadowLight.copy(alpha = 0.85f),
      start = Offset(size.width - stroke * 0.5f, r * 0.4f),
      end = Offset(size.width - stroke * 0.5f, size.height - r * 0.4f),
      strokeWidth = stroke,
    )
  }
