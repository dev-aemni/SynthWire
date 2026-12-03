package com.example.audio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LabInset
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalMagenta
import com.example.ui.theme.neuInset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.flow.StateFlow

/**
 * Isolated telemetry visual panel embedded inside ModuleNodeCard so only this tiny Canvas
 * recomposes on audio telemetry updates while card drag/pan remains locked at 60fps.
 */
@Composable
fun ModuleHardwareVisualWell(
  module: SynthModule,
  telemetryFlow: StateFlow<AudioTelemetry>,
  accent: Color,
  onCycleSwitch: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val heightDp = CircuitGeometry.visualCanvasHeightDp(module)
  if (heightDp <= 0f) return

  when (module.type) {
    ModuleType.WOOFER ->
      WooferVisualCanvas(
        moduleId = module.id,
        telemetryFlow = telemetryFlow,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
      )

    ModuleType.SUBWOOFER ->
      SubwooferVisualCanvas(
        moduleId = module.id,
        telemetryFlow = telemetryFlow,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
      )

    ModuleType.VISUALIZER ->
      VisualizerModuleCanvas(
        module = module,
        telemetryFlow = telemetryFlow,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
      )

    ModuleType.LED_DIODE ->
      LedDiodeVisualWell(
        moduleId = module.id,
        accent = accent,
        telemetryFlow = telemetryFlow,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 10.dp, vertical = 2.dp),
      )

    ModuleType.SWITCH_SPDT ->
      SwitchSpdtVisualWell(
        mode = module.params.switchMode,
        accent = accent,
        onCycleSwitch = onCycleSwitch,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 10.dp, vertical = 2.dp),
      )

    else -> Unit
  }
}

@Composable
private fun WooferVisualCanvas(
  moduleId: String,
  telemetryFlow: StateFlow<AudioTelemetry>,
  modifier: Modifier = Modifier,
) {
  val telemetry by telemetryFlow.collectAsStateWithLifecycle()
  val rms = telemetry.moduleLevels[moduleId] ?: 0f
  val peak = telemetry.modulePeaks[moduleId] ?: 0f
  val beat = telemetry.beatPulse
  val excursion = ((rms * 0.7f + peak * 0.75f + beat * 0.35f) * 1.1f).coerceIn(0f, 1f)

  Box(
    modifier = modifier.neuInset(cornerRadius = 10.dp, fillColor = Color(0xFF1A212C)),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val cx = size.width * 0.5f
      val cy = size.height * 0.5f
      val maxR = minOf(size.width, size.height) * 0.45f

      // Brushed metal outer mounting gasket
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color(0xFF475569), Color(0xFF1E293B), Color(0xFF0F172A)),
            center = Offset(cx, cy),
            radius = maxR * 1.05f,
          ),
        radius = maxR,
        center = Offset(cx, cy),
      )

      // 6 Radial Hex Bolts
      for (i in 0 until 6) {
        val ang = (i * 60f) * (PI.toFloat() / 180f)
        val bx = cx + cos(ang) * maxR * 0.90f
        val by = cy + sin(ang) * maxR * 0.90f
        drawCircle(Color(0xFF94A3B8), radius = maxR * 0.065f, center = Offset(bx, by))
        drawCircle(Color(0xFF0F172A), radius = maxR * 0.03f, center = Offset(bx, by))
      }

      // Outer rubber roll surround
      drawCircle(
        color = Color(0xFF0B0F17),
        radius = maxR * 0.81f,
        center = Offset(cx, cy),
      )
      drawCircle(
        brush =
          Brush.linearGradient(
            colors = listOf(Color(0xFF4B5563), Color(0xFF111827), Color(0xFF334155)),
            start = Offset(cx - maxR, cy - maxR),
            end = Offset(cx + maxR, cy + maxR),
          ),
        radius = maxR * 0.78f,
        center = Offset(cx, cy),
        style = Stroke(width = maxR * 0.13f),
      )

      // Excursion-responsive ribbed cone
      val coneScale = 1f + excursion * 0.11f
      val coneR = maxR * 0.67f * coneScale
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color(0xFF374151), Color(0xFF1F2937), Color(0xFF0F172A)),
            center = Offset(cx - coneR * 0.12f, cy - coneR * 0.12f),
            radius = coneR,
          ),
        radius = coneR,
        center = Offset(cx, cy),
      )

      // Ribbed Kevlar texture rings
      for (frac in listOf(0.54f, 0.72f, 0.88f)) {
        drawCircle(
          color = Color.White.copy(alpha = 0.07f + excursion * 0.08f),
          radius = coneR * frac,
          center = Offset(cx, cy),
          style = Stroke(width = 1.2f),
        )
      }

      // Beat excursion glow ring
      if (excursion > 0.08f) {
        val glowColor = beatSpectrumColor(excursion, beat)
        drawCircle(
          color = glowColor.copy(alpha = (excursion * 0.55f).coerceIn(0f, 0.7f)),
          radius = coneR * 0.96f,
          center = Offset(cx, cy),
          style = Stroke(width = 2.4f + excursion * 2.5f),
        )
      }

      // 3D Glossy Dust Cap
      val capR = maxR * (0.27f + excursion * 0.045f)
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color(0xFF64748B), Color(0xFF1E293B), Color(0xFF090D16)),
            center = Offset(cx - capR * 0.3f, cy - capR * 0.3f),
            radius = capR,
          ),
        radius = capR,
        center = Offset(cx, cy),
      )
      drawArc(
        color = Color.White.copy(alpha = 0.28f),
        startAngle = 200f,
        sweepAngle = 95f,
        useCenter = false,
        topLeft = Offset(cx - capR * 0.7f, cy - capR * 0.7f),
        size = Size(capR * 1.4f, capR * 1.4f),
        style = Stroke(width = 2f, cap = StrokeCap.Round),
      )
    }
  }
}

@Composable
private fun SubwooferVisualCanvas(
  moduleId: String,
  telemetryFlow: StateFlow<AudioTelemetry>,
  modifier: Modifier = Modifier,
) {
  val telemetry by telemetryFlow.collectAsStateWithLifecycle()
  val rms = telemetry.moduleLevels[moduleId] ?: 0f
  val peak = telemetry.modulePeaks[moduleId] ?: 0f
  val beat = telemetry.beatPulse
  val excursion = ((rms * 0.75f + peak * 0.85f + beat * 0.5f) * 1.15f).coerceIn(0f, 1f)

  Box(
    modifier = modifier.neuInset(cornerRadius = 11.dp, fillColor = Color(0xFF11161F)),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val cx = size.width * 0.5f
      val cy = size.height * 0.44f
      val maxR = minOf(size.width * 0.42f, size.height * 0.38f)

      // Brushed dark cabinet baffle border
      drawRoundRect(
        color = Color(0xFF1E293B),
        topLeft = Offset(4f, 4f),
        size = Size(size.width - 8f, size.height - 8f),
        cornerRadius = CornerRadius(10f, 10f),
        style = Stroke(width = 2f),
      )

      // Heavy cast aluminum basket rim
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color(0xFF475569), Color(0xFF1E293B), Color(0xFF090D16)),
            center = Offset(cx, cy),
            radius = maxR * 1.04f,
          ),
        radius = maxR,
        center = Offset(cx, cy),
      )

      // 8 Heavy Subwoofer Bolts
      for (i in 0 until 8) {
        val ang = (i * 45f) * (PI.toFloat() / 180f)
        val bx = cx + cos(ang) * maxR * 0.90f
        val by = cy + sin(ang) * maxR * 0.90f
        drawCircle(Color(0xFFCBD5E1), radius = maxR * 0.055f, center = Offset(bx, by))
        drawCircle(Color(0xFF0F172A), radius = maxR * 0.024f, center = Offset(bx, by))
      }

      // Thick High-Excursion Double-Roll Surround
      drawCircle(Color(0xFF070A10), radius = maxR * 0.80f, center = Offset(cx, cy))
      drawCircle(
        brush =
          Brush.linearGradient(
            colors = listOf(Color(0xFF6B7280), Color(0xFF111827), Color(0xFF4B5563)),
            start = Offset(cx - maxR, cy - maxR),
            end = Offset(cx + maxR, cy + maxR),
          ),
        radius = maxR * 0.75f,
        center = Offset(cx, cy),
        style = Stroke(width = maxR * 0.16f),
      )

      // Sub Cone expanding heavily on bass transients
      val coneR = maxR * (0.64f + excursion * 0.10f)
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color(0xFF273244), Color(0xFF121824), Color(0xFF070A10)),
            center = Offset(cx, cy),
            radius = coneR,
          ),
        radius = coneR,
        center = Offset(cx, cy),
      )

      // Cross-braced radial ribs
      for (i in 0 until 6) {
        val ang = (i * 60f + 15f) * (PI.toFloat() / 180f)
        drawLine(
          color = Color.White.copy(alpha = 0.06f + excursion * 0.08f),
          start = Offset(cx + cos(ang) * coneR * 0.48f, cy + sin(ang) * coneR * 0.48f),
          end = Offset(cx + cos(ang) * coneR * 0.94f, cy + sin(ang) * coneR * 0.94f),
          strokeWidth = 2f,
        )
      }

      // Dynamic Beat Halo
      val pulseColor = beatSpectrumColor(excursion, beat)
      if (excursion > 0.05f) {
        drawCircle(
          color = pulseColor.copy(alpha = (excursion * 0.65f).coerceIn(0f, 0.85f)),
          radius = maxR * (0.83f + excursion * 0.05f),
          center = Offset(cx, cy),
          style = Stroke(width = 2.5f + excursion * 3.5f),
        )
      }

      // Big Carbon Inverted/Domed Dust Cap
      val capR = maxR * (0.31f + excursion * 0.055f)
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color(0xFF475569), Color(0xFF0F172A), Color(0xFF020617)),
            center = Offset(cx - capR * 0.25f, cy - capR * 0.25f),
            radius = capR,
          ),
        radius = capR,
        center = Offset(cx, cy),
      )
      drawCircle(
        color = pulseColor.copy(alpha = 0.25f + excursion * 0.65f),
        radius = capR * 0.55f,
        center = Offset(cx, cy),
        style = Stroke(width = 1.6f),
      )

      // Twin Tuned Reflex Bass Ports along bottom edge
      val portW = size.width * 0.24f
      val portH = size.height * 0.11f
      val portY = size.height - portH - 7f
      val portGlow = pulseColor.copy(alpha = (excursion * 0.45f).coerceIn(0f, 0.65f))
      for (px in listOf(size.width * 0.14f, size.width * 0.62f)) {
        drawRoundRect(
          color = Color(0xFF020408),
          topLeft = Offset(px, portY),
          size = Size(portW, portH),
          cornerRadius = CornerRadius(portH * 0.5f, portH * 0.5f),
        )
        drawRoundRect(
          color = if (excursion > 0.1f) portGlow else Color(0xFF334155),
          topLeft = Offset(px, portY),
          size = Size(portW, portH),
          cornerRadius = CornerRadius(portH * 0.5f, portH * 0.5f),
          style = Stroke(width = 1.6f),
        )
      }
    }
  }
}

@Composable
private fun VisualizerModuleCanvas(
  module: SynthModule,
  telemetryFlow: StateFlow<AudioTelemetry>,
  modifier: Modifier = Modifier,
) {
  val telemetry by telemetryFlow.collectAsStateWithLifecycle()
  val rms = telemetry.moduleLevels[module.id] ?: 0f
  val peak = telemetry.modulePeaks[module.id] ?: 0f
  val beat = telemetry.beatPulse
  val wave = telemetry.moduleWaveforms[module.id]
  val sens = module.params.visualizerSensitivity.coerceIn(0.4f, 3.0f)
  val level = ((rms * 1.15f + peak * 0.45f) * sens).coerceIn(0f, 1.3f)

  Box(
    modifier = modifier.neuInset(cornerRadius = 10.dp, fillColor = Color(0xFF0E141E)),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      when (module.params.visualizerStyle) {
        VisualizerStyle.LED_5_VERT ->
          draw5LedVerticalTower(level = level, beat = beat)
        VisualizerStyle.LED_HORIZ ->
          drawHorizontalLedMeter(level = level, beat = beat, peakHold = module.params.visualizerPeakHold, peak = (peak * sens).coerceIn(0f, 1f))
        VisualizerStyle.SPECTRUM_BARS ->
          drawBeatSpectrumBars(level = level, beat = beat, wave = wave)
        VisualizerStyle.BEAT_RING ->
          drawBeatRingMeter(level = level, beat = beat)
        VisualizerStyle.MINI_SCOPE ->
          drawMiniScope(level = level, beat = beat, wave = wave)
      }
    }
  }
}

/**
 * 5-LED vertical tower modeled after:
 * 0
 * 0
 * 0
 * 1
 * 1
 * Bottom LEDs light first; as beat peaks grow, upper LEDs ignite & the stack shifts Emerald/Cyan -> Amber -> Crimson/Magenta!
 */
private fun DrawScope.draw5LedVerticalTower(level: Float, beat: Float) {
  val count = 5
  val litCount = (level * count * 1.15f + beat * 0.6f).toInt().coerceIn(0, count)
  val padY = 8f
  val availH = size.height - padY * 2f
  val stepH = availH / count
  val barW = size.width * 0.46f
  val barH = stepH * 0.66f
  val barX = size.width * 0.20f

  // Dynamic peak-driven color shift: shifts entire lit bank hotter when beats drive high
  val highHeat = (litCount >= 4 || beat > 0.45f)
  val activeTint: (Int) -> Color = { bottomIdx ->
    when {
      litCount == 5 || beat > 0.72f ->
        if (bottomIdx >= 3) Color(0xFFFF1744) else if (bottomIdx >= 2) Color(0xFFFF6D00) else Color(0xFFF59E0B)
      highHeat ->
        when (bottomIdx) {
          0, 1 -> Color(0xFF00E5FF)
          2 -> Color(0xFFFBBF24)
          else -> Color(0xFFFF3D71)
        }
      else ->
        when (bottomIdx) {
          0, 1 -> Color(0xFF10B981)
          2 -> Color(0xFF22D3EE)
          3 -> Color(0xFFF59E0B)
          else -> Color(0xFFEF4444)
        }
    }
  }

  for (topIdx in 0 until count) {
    val bottomIdx = (count - 1) - topIdx
    val isLit = bottomIdx < litCount
    val y = padY + topIdx * stepH + (stepH - barH) * 0.5f
    val ledColor = activeTint(bottomIdx)

    if (isLit) {
      drawRoundRect(
        color = ledColor.copy(alpha = 0.28f),
        topLeft = Offset(barX - 4f, y - 3f),
        size = Size(barW + 8f, barH + 6f),
        cornerRadius = CornerRadius(barH * 0.6f, barH * 0.6f),
      )
      drawRoundRect(
        color = ledColor,
        topLeft = Offset(barX, y),
        size = Size(barW, barH),
        cornerRadius = CornerRadius(barH * 0.5f, barH * 0.5f),
      )
      // Specular glass highlight
      drawRoundRect(
        color = Color.White.copy(alpha = 0.45f),
        topLeft = Offset(barX + 4f, y + 2f),
        size = Size(barW - 8f, barH * 0.28f),
        cornerRadius = CornerRadius(barH * 0.2f, barH * 0.2f),
      )
    } else {
      drawRoundRect(
        color = Color(0xFF1E293B),
        topLeft = Offset(barX, y),
        size = Size(barW, barH),
        cornerRadius = CornerRadius(barH * 0.5f, barH * 0.5f),
      )
    }

    // Crisp binary/digit indicator pip on right bezel ("1" bar vs "0" ring, matching 0/0/0/1/1 tower)
    val indCx = size.width * 0.80f
    val indCy = y + barH * 0.5f
    val r = barH * 0.34f
    if (isLit) {
      drawLine(
        color = ledColor,
        start = Offset(indCx, indCy - r),
        end = Offset(indCx, indCy + r),
        strokeWidth = 2.6f,
        cap = StrokeCap.Round,
      )
    } else {
      drawCircle(
        color = Color(0xFF475569),
        radius = r * 0.88f,
        center = Offset(indCx, indCy),
        style = Stroke(width = 1.8f),
      )
    }
  }
}

private fun DrawScope.drawHorizontalLedMeter(
  level: Float,
  beat: Float,
  peakHold: Boolean,
  peak: Float,
) {
  val count = 10
  val lit = (level * count * 1.15f + beat * 0.8f).toInt().coerceIn(0, count)
  val peakIdx = ((peak * count).toInt() - 1).coerceIn(0, count - 1)
  val padX = 10f
  val gap = 4f
  val segW = ((size.width - padX * 2f) - gap * (count - 1)) / count
  val segH = size.height * 0.46f
  val y = (size.height - segH) * 0.5f

  for (i in 0 until count) {
    val x = padX + i * (segW + gap)
    val frac = i / (count - 1f)
    val c = beatSpectrumColor(maxOf(frac, beat * 0.85f), beat)
    val isLit = i < lit || (peakHold && peak > 0.08f && i == peakIdx)
    if (isLit) {
      drawRoundRect(
        color = c.copy(alpha = 0.25f),
        topLeft = Offset(x - 2f, y - 3f),
        size = Size(segW + 4f, segH + 6f),
        cornerRadius = CornerRadius(4f, 4f),
      )
      drawRoundRect(
        color = c,
        topLeft = Offset(x, y),
        size = Size(segW, segH),
        cornerRadius = CornerRadius(3f, 3f),
      )
    } else {
      drawRoundRect(
        color = Color(0xFF1E293B),
        topLeft = Offset(x, y),
        size = Size(segW, segH),
        cornerRadius = CornerRadius(3f, 3f),
      )
    }
  }
}

private fun DrawScope.drawBeatSpectrumBars(
  level: Float,
  beat: Float,
  wave: FloatArray?,
) {
  val bars = 6
  val padX = 10f
  val padY = 8f
  val gap = 5f
  val barW = ((size.width - padX * 2f) - gap * (bars - 1)) / bars
  val maxH = size.height - padY * 2f

  for (b in 0 until bars) {
    val sampleEnergy =
      if (wave != null && wave.isNotEmpty()) {
        val sliceStart = (b * wave.size) / bars
        val sliceEnd = (((b + 1) * wave.size) / bars).coerceAtLeast(sliceStart + 1)
        var acc = 0f
        for (i in sliceStart until sliceEnd) {
          acc += abs(wave[i])
        }
        (acc / (sliceEnd - sliceStart)) * 2.1f
      } else {
        level * (1f - b * 0.09f)
      }
    val mag = maxOf(sampleEnergy, level * (0.65f + ((b % 3) * 0.14f))).coerceIn(0.06f, 1.15f)
    val h = (mag.coerceIn(0.05f, 1f) * maxH).coerceAtLeast(4f)
    val x = padX + b * (barW + gap)
    val y = size.height - padY - h
    val topColor = beatSpectrumColor(mag.coerceIn(0f, 1f), beat)
    val bottomColor = if (beat > 0.55f) Color(0xFF0EA5E9) else Color(0xFF10B981)

    drawRoundRect(
      brush = Brush.verticalGradient(colors = listOf(topColor, bottomColor)),
      topLeft = Offset(x, y),
      size = Size(barW, h),
      cornerRadius = CornerRadius(4f, 4f),
    )
  }
}

private fun DrawScope.drawBeatRingMeter(level: Float, beat: Float) {
  val cx = size.width * 0.5f
  val cy = size.height * 0.5f
  val maxR = minOf(size.width, size.height) * 0.42f
  val mag = level.coerceIn(0f, 1f)
  val c = beatSpectrumColor(mag, beat)

  drawCircle(Color(0xFF1E293B), radius = maxR, center = Offset(cx, cy), style = Stroke(width = 4f))
  drawArc(
    color = c,
    startAngle = 140f,
    sweepAngle = 260f * mag,
    useCenter = false,
    topLeft = Offset(cx - maxR, cy - maxR),
    size = Size(maxR * 2f, maxR * 2f),
    style = Stroke(width = 5.5f, cap = StrokeCap.Round),
  )
  drawCircle(
    color = c.copy(alpha = 0.25f + beat * 0.55f),
    radius = maxR * (0.35f + mag * 0.35f),
    center = Offset(cx, cy),
  )
}

private fun DrawScope.drawMiniScope(level: Float, beat: Float, wave: FloatArray?) {
  val midY = size.height * 0.5f
  drawLine(Color(0xFF1E293B), Offset(6f, midY), Offset(size.width - 6f, midY), strokeWidth = 1f)
  val traceColor = beatSpectrumColor(level.coerceIn(0f, 1f), beat)
  val pts = wave ?: FloatArray(32)
  val path = Path()
  val w = size.width - 12f
  val amp = size.height * 0.40f
  for (i in pts.indices) {
    val x = 6f + (i / (pts.lastIndex.coerceAtLeast(1)).toFloat()) * w
    val y = midY - pts[i].coerceIn(-1f, 1f) * amp
    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
  }
  drawPath(path, traceColor, style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun beatSpectrumColor(energy: Float, beat: Float): Color {
  val heat = (energy * 0.72f + beat * 0.45f).coerceIn(0f, 1f)
  return when {
    heat > 0.78f -> Color(0xFFFF1744) // High Beat Crimson/Red
    heat > 0.56f -> Color(0xFFEC4899) // Peak Magenta
    heat > 0.36f -> Color(0xFFF59E0B) // Mid Amber
    heat > 0.16f -> Color(0xFF06B6D4) // Cyan
    else -> Color(0xFF10B981)         // Emerald
  }
}

@Composable
private fun LedDiodeVisualWell(
  moduleId: String,
  accent: Color,
  telemetryFlow: StateFlow<AudioTelemetry>,
  modifier: Modifier = Modifier,
) {
  val telemetry by telemetryFlow.collectAsStateWithLifecycle()
  val level = ((telemetry.moduleLevels[moduleId] ?: 0f) * 1.4f + telemetry.beatPulse * 0.4f).coerceIn(0f, 1f)

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier = modifier.neuInset(cornerRadius = 8.dp, fillColor = Color(0xFF151C26)).padding(horizontal = 10.dp),
  ) {
    Text("ANODE", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp), color = Color(0xFF94A3B8))
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.size(20.dp),
    ) {
      if (level > 0.05f) {
        Box(
          modifier =
            Modifier
              .size((14f + level * 6f).dp)
              .clip(CircleShape)
              .background(accent.copy(alpha = (0.28f + level * 0.45f).coerceAtMost(0.8f)))
        )
      }
      Box(
        modifier =
          Modifier
            .size(12.dp)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.35f + level * 0.65f))
            .border(1.2.dp, Color.White.copy(alpha = 0.45f), CircleShape)
      )
    }
    Text("THRU", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp), color = Color(0xFF94A3B8))
  }
}

@Composable
private fun SwitchSpdtVisualWell(
  mode: SwitchMode,
  accent: Color,
  onCycleSwitch: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val pillColor =
    when (mode) {
      SwitchMode.PASS -> SignalEmerald
      SwitchMode.MUTE -> SignalMagenta
      SwitchMode.INVERT -> SignalAmber
    }
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier =
      modifier
        .neuInset(cornerRadius = 8.dp, fillColor = LabInset)
        .clip(RoundedCornerShape(8.dp))
        .clickable(onClick = onCycleSwitch)
        .padding(horizontal = 8.dp),
  ) {
    Text("TAP TO TOGGLE", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp), color = InkSecondary)
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier
          .clip(RoundedCornerShape(6.dp))
          .background(pillColor.copy(alpha = 0.22f))
          .border(1.dp, pillColor, RoundedCornerShape(6.dp))
          .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
      Text(
        text = mode.label,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp),
        color = pillColor,
      )
    }
  }
}
