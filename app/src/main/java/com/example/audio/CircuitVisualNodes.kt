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
  onQuickTrigger: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val heightDp = CircuitGeometry.visualCanvasHeightDp(module)
  if (heightDp <= 0f) return

  when (module.type) {
    ModuleType.AUDIO_OUT ->
      AudioOutDefaultVisualizerCanvas(
        module = module,
        telemetryFlow = telemetryFlow,
        accent = accent,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
      )

    ModuleType.AMPLIFIER_MACHINE -> {
      val p = module.params
      KnobBankFaceplate(
        knobs =
          listOf(
            RegulatorKnobSpec("PIT", ((p.ampPitchSemitones + 12f) / 24f).coerceIn(0f, 1f), SignalAmber),
            RegulatorKnobSpec("BAS", ((p.ampBassDb + 18f) / 36f).coerceIn(0f, 1f), accent),
            RegulatorKnobSpec("TRB", ((p.ampTrebleDb + 18f) / 36f).coerceIn(0f, 1f), PhosphorCyan),
            RegulatorKnobSpec("REV", p.reverbMix.coerceIn(0f, 1f), Color(0xFF818CF8)),
            RegulatorKnobSpec("VOL", (p.ampMasterVol / 1.3f).coerceIn(0f, 1f), SignalEmerald),
          ),
        accent = accent,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
      )
    }

    ModuleType.CLASS_A_AMP -> {
      val p = module.params
      KnobBankFaceplate(
        knobs =
          listOf(
            RegulatorKnobSpec("GAIN", ((p.preampGain - 0.5f) / 7.5f).coerceIn(0f, 1f), accent),
            RegulatorKnobSpec("SAG", (p.classASag / 1.2f).coerceIn(0f, 1f), SignalAmber),
            RegulatorKnobSpec("VOL", (p.ampMasterVol / 1.3f).coerceIn(0f, 1f), SignalEmerald),
          ),
        accent = accent,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
      )
    }

    ModuleType.CLASS_D_AMP -> {
      val p = module.params
      KnobBankFaceplate(
        knobs =
          listOf(
            RegulatorKnobSpec("BASS", ((p.ampBassDb + 16f) / 32f).coerceIn(0f, 1f), accent),
            RegulatorKnobSpec("TREB", ((p.ampTrebleDb + 16f) / 32f).coerceIn(0f, 1f), PhosphorCyan),
            RegulatorKnobSpec("PWR", (p.ampMasterVol / 1.4f).coerceIn(0f, 1f), SignalEmerald),
          ),
        accent = accent,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
      )
    }

    ModuleType.FUZZ_AMP -> {
      val p = module.params
      KnobBankFaceplate(
        knobs =
          listOf(
            RegulatorKnobSpec("DRV", ((p.driveGain - 0.8f) / 9.2f).coerceIn(0f, 1f), SignalMagenta),
            RegulatorKnobSpec("BITE", p.fuzzBite.coerceIn(0f, 1f), SignalAmber),
            RegulatorKnobSpec("VOL", (p.ampMasterVol / 1.2f).coerceIn(0f, 1f), accent),
          ),
        accent = accent,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
      )
    }

    ModuleType.BRIDGE_AMP -> {
      val p = module.params
      KnobBankFaceplate(
        knobs =
          listOf(
            RegulatorKnobSpec("BTL", ((p.preampGain - 0.5f) / 7.5f).coerceIn(0f, 1f), accent),
            RegulatorKnobSpec("BASS", ((p.ampBassDb + 16f) / 32f).coerceIn(0f, 1f), PhosphorCyan),
            RegulatorKnobSpec("VOL", (p.ampMasterVol / 1.3f).coerceIn(0f, 1f), SignalEmerald),
          ),
        accent = accent,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
      )
    }

    ModuleType.CUSTOM_AMP -> {
      val p = module.params
      KnobBankFaceplate(
        knobs =
          listOf(
            RegulatorKnobSpec("PIT", ((p.ampPitchSemitones + 12f) / 24f).coerceIn(0f, 1f), SignalAmber),
            RegulatorKnobSpec("DRV", ((p.driveGain - 0.3f) / 4.2f).coerceIn(0f, 1f), accent),
            RegulatorKnobSpec("OUT", (p.ampMasterVol / 1.4f).coerceIn(0f, 1f), SignalEmerald),
          ),
        accent = accent,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
      )
    }

    ModuleType.POTENTIOMETER ->
      KnobBankFaceplate(
        knobs =
          listOf(
            RegulatorKnobSpec("1", 0f, Color(0xFF64748B), showDial = false),
            RegulatorKnobSpec("WIPER ${(module.params.potPosition * 100).toInt()}%", module.params.potPosition.coerceIn(0f, 1f), accent),
            RegulatorKnobSpec("3", 0f, Color(0xFF64748B), showDial = false),
          ),
        accent = accent,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
      )

    ModuleType.VOLUME_CONTROL -> {
      val p = module.params
      KnobBankFaceplate(
        knobs =
          listOf(
            RegulatorKnobSpec(
              label = if (p.volumeMuted) "MUTED" else "STR ${(p.volumeGain * 100).toInt()}%",
              norm = if (p.volumeMuted) 0f else (p.volumeGain / 2.0f).coerceIn(0f, 1f),
              color = if (p.volumeMuted) SignalMagenta else accent,
            ),
          ),
        accent = accent,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
      )
    }

    ModuleType.REVERB -> {
      val p = module.params
      KnobBankFaceplate(
        knobs =
          listOf(
            RegulatorKnobSpec("SIZE", p.reverbSize.coerceIn(0f, 1f), accent),
            RegulatorKnobSpec("DAMP", p.reverbDamping.coerceIn(0f, 1f), PhosphorCyan),
            RegulatorKnobSpec("MIX", p.reverbMix.coerceIn(0f, 1f), SignalAmber),
          ),
        accent = accent,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
      )
    }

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

    ModuleType.STUDIO_MONITOR ->
      StudioMonitorVisualCanvas(
        moduleId = module.id,
        telemetryFlow = telemetryFlow,
        accent = accent,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
      )

    ModuleType.TWEETER_RIBBON ->
      TweeterRibbonVisualCanvas(
        moduleId = module.id,
        telemetryFlow = telemetryFlow,
        accent = accent,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
      )

    ModuleType.STEREO_DIVIDER ->
      StereoDividerGlassWell(
        moduleId = module.id,
        p = module.params,
        telemetryFlow = telemetryFlow,
        accent = accent,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
      )

    ModuleType.SMOOTHER ->
      SmootherGlassWell(
        moduleId = module.id,
        p = module.params,
        telemetryFlow = telemetryFlow,
        accent = accent,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
      )

    ModuleType.HARMONIC_EXCITER -> {
      val p = module.params
      KnobBankFaceplate(
        knobs =
          listOf(
            RegulatorKnobSpec("AIR", p.exciterAir.coerceIn(0f, 1f), accent),
            RegulatorKnobSpec("SUB", p.exciterSub.coerceIn(0f, 1f), PhosphorCyan),
          ),
        accent = accent,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
      )
    }

    ModuleType.SHIMMER_VERB -> {
      val p = module.params
      KnobBankFaceplate(
        knobs =
          listOf(
            RegulatorKnobSpec("SHIM", p.shimmerMix.coerceIn(0f, 1f), accent),
            RegulatorKnobSpec("PTCH", ((p.shimmerPitchSt + 12f) / 36f).coerceIn(0f, 1f), PhosphorCyan),
            RegulatorKnobSpec("SIZE", p.reverbSize.coerceIn(0f, 1f), SignalAmber),
          ),
        accent = accent,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
      )
    }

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

    ModuleType.KICK_DRUM ->
      KickDrumPadVisualWell(
        moduleId = module.id,
        autoPulse = module.params.kickAutoPulse,
        accent = accent,
        telemetryFlow = telemetryFlow,
        onTriggerKick = onQuickTrigger,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 10.dp, vertical = 2.dp),
      )

    ModuleType.GRAPHIC_EQ ->
      GraphicEqVisualWell(
        p = module.params,
        accent = accent,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
      )

    ModuleType.COMPRESSOR ->
      DynamicsMeterVisualWell(
        moduleId = module.id,
        labelLeft = "GR",
        labelRight = "${module.params.compThresholdDb.toInt()}dB ${"%.1f".format(module.params.compRatio)}:1",
        telemetryFlow = telemetryFlow,
        accent = accent,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
      )

    ModuleType.LIMITER ->
      DynamicsMeterVisualWell(
        moduleId = module.id,
        labelLeft = "LIM",
        labelRight = "CEIL ${module.params.limiterCeilingDb.toInt()}dB",
        telemetryFlow = telemetryFlow,
        accent = accent,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
      )

    ModuleType.CHORUS_PHASER -> {
      val p = module.params
      KnobBankFaceplate(
        knobs =
          listOf(
            RegulatorKnobSpec("RATE", ((p.fxRateHz - 0.1f) / 6f).coerceIn(0f, 1f), accent),
            RegulatorKnobSpec("DPTH", p.fxDepth.coerceIn(0f, 1f), PhosphorCyan),
            RegulatorKnobSpec("MIX", p.fxMix.coerceIn(0f, 1f), SignalAmber),
          ),
        accent = accent,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
      )
    }

    ModuleType.TREMOLO -> {
      val p = module.params
      KnobBankFaceplate(
        knobs =
          listOf(
            RegulatorKnobSpec("RATE", ((p.fxRateHz - 0.2f) / 18f).coerceIn(0f, 1f), accent),
            RegulatorKnobSpec("DPTH", p.fxDepth.coerceIn(0f, 1f), SignalAmber),
          ),
        accent = accent,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
      )
    }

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
    modifier = modifier.neuInset(cornerRadius = 10.dp, fillColor = Color(0xFF141B24)),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val cx = size.width * 0.5f
      val cy = size.height * 0.5f
      val maxR = minOf(size.width, size.height) * 0.46f

      // Machined cast-alloy basket outer flange with metallic radial sheen
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color(0xFF64748B), Color(0xFF334155), Color(0xFF0F172A)),
            center = Offset(cx - maxR * 0.14f, cy - maxR * 0.14f),
            radius = maxR * 1.08f,
          ),
        radius = maxR,
        center = Offset(cx, cy),
      )
      drawCircle(
        brush =
          Brush.linearGradient(
            colors = listOf(Color.White.copy(alpha = 0.25f), Color.Transparent, Color.Black.copy(alpha = 0.45f)),
            start = Offset(cx - maxR, cy - maxR),
            end = Offset(cx + maxR, cy + maxR),
          ),
        radius = maxR * 0.99f,
        center = Offset(cx, cy),
        style = Stroke(width = 1.8f),
      )

      // 6 Machined Titanium Hex Bolts with slotted screw recess
      for (i in 0 until 6) {
        val ang = (i * 60f) * (PI.toFloat() / 180f)
        val bx = cx + cos(ang) * maxR * 0.90f
        val by = cy + sin(ang) * maxR * 0.90f
        val boltR = maxR * 0.068f
        drawCircle(Color(0xFF090D16), radius = boltR * 1.18f, center = Offset(bx, by))
        drawCircle(
          brush = Brush.radialGradient(listOf(Color(0xFFE2E8F0), Color(0xFF64748B)), Offset(bx - 1f, by - 1f), boltR),
          radius = boltR,
          center = Offset(bx, by),
        )
        drawLine(
          color = Color(0xFF1E293B),
          start = Offset(bx - boltR * 0.55f, by - boltR * 0.25f),
          end = Offset(bx + boltR * 0.55f, by + boltR * 0.25f),
          strokeWidth = 1.2f,
        )
      }

      // Deep concave basket well + Butyl rubber roll surround with top-left specular arc
      drawCircle(color = Color(0xFF06090F), radius = maxR * 0.82f, center = Offset(cx, cy))
      drawCircle(
        brush =
          Brush.linearGradient(
            colors = listOf(Color(0xFF525D6E), Color(0xFF0F172A), Color(0xFF334155)),
            start = Offset(cx - maxR, cy - maxR),
            end = Offset(cx + maxR, cy + maxR),
          ),
        radius = maxR * 0.77f,
        center = Offset(cx, cy),
        style = Stroke(width = maxR * 0.14f),
      )
      drawArc(
        color = Color.White.copy(alpha = 0.24f),
        startAngle = 195f,
        sweepAngle = 110f,
        useCenter = false,
        topLeft = Offset(cx - maxR * 0.77f, cy - maxR * 0.77f),
        size = Size(maxR * 1.54f, maxR * 1.54f),
        style = Stroke(width = 1.6f, cap = StrokeCap.Round),
      )

      // Excursion-responsive woven Kevlar-slate cone
      val coneScale = 1f + excursion * 0.12f
      val coneR = maxR * 0.66f * coneScale
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color(0xFF475569), Color(0xFF1E293B), Color(0xFF0B111A)),
            center = Offset(cx - coneR * 0.15f, cy - coneR * 0.15f),
            radius = coneR,
          ),
        radius = coneR,
        center = Offset(cx, cy),
      )

      // Woven cone ribs & subtle copper voice-coil heat shimmer
      for (frac in listOf(0.46f, 0.62f, 0.77f, 0.90f)) {
        drawCircle(
          color = Color.White.copy(alpha = 0.08f + excursion * 0.09f),
          radius = coneR * frac,
          center = Offset(cx, cy),
          style = Stroke(width = 1.15f),
        )
      }
      for (i in 0 until 8) {
        val ang = (i * 45f) * (PI.toFloat() / 180f)
        drawLine(
          color = Color.White.copy(alpha = 0.045f + excursion * 0.06f),
          start = Offset(cx + cos(ang) * coneR * 0.34f, cy + sin(ang) * coneR * 0.34f),
          end = Offset(cx + cos(ang) * coneR * 0.94f, cy + sin(ang) * coneR * 0.94f),
          strokeWidth = 1.2f,
        )
      }

      // Dynamic Beat excursion glow ring
      if (excursion > 0.07f) {
        val glowColor = beatSpectrumColor(excursion, beat)
        drawCircle(
          color = glowColor.copy(alpha = (excursion * 0.58f).coerceIn(0f, 0.75f)),
          radius = coneR * 0.97f,
          center = Offset(cx, cy),
          style = Stroke(width = 2.2f + excursion * 2.4f),
        )
      }

      // 3D Glossy Poly Dust Cap with copper voice-coil inner rim
      val capR = maxR * (0.27f + excursion * 0.05f)
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color(0xFF94A3B8), Color(0xFF1E293B), Color(0xFF05080F)),
            center = Offset(cx - capR * 0.32f, cy - capR * 0.32f),
            radius = capR,
          ),
        radius = capR,
        center = Offset(cx, cy),
      )
      drawCircle(
        color = Color(0xFFD97706).copy(alpha = 0.22f + excursion * 0.55f),
        radius = capR * 1.04f,
        center = Offset(cx, cy),
        style = Stroke(width = 1.3f),
      )
      drawArc(
        color = Color.White.copy(alpha = 0.34f),
        startAngle = 200f,
        sweepAngle = 95f,
        useCenter = false,
        topLeft = Offset(cx - capR * 0.72f, cy - capR * 0.72f),
        size = Size(capR * 1.44f, capR * 1.44f),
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
    modifier = modifier.neuInset(cornerRadius = 11.dp, fillColor = Color(0xFF0D1119)),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val cx = size.width * 0.5f
      val cy = size.height * 0.44f
      val maxR = minOf(size.width * 0.42f, size.height * 0.39f)

      // Brushed dark anodized cabinet baffle border with subtle beveled highlights
      drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF334155), Color(0xFF0F172A))),
        topLeft = Offset(3.5f, 3.5f),
        size = Size(size.width - 7f, size.height - 7f),
        cornerRadius = CornerRadius(10f, 10f),
        style = Stroke(width = 2.2f),
      )

      // Heavy cast aluminum basket rim
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color(0xFF64748B), Color(0xFF1E293B), Color(0xFF070A10)),
            center = Offset(cx - maxR * 0.1f, cy - maxR * 0.1f),
            radius = maxR * 1.06f,
          ),
        radius = maxR,
        center = Offset(cx, cy),
      )

      // 8 Heavy Subwoofer Bolts with countersunk recesses
      for (i in 0 until 8) {
        val ang = (i * 45f) * (PI.toFloat() / 180f)
        val bx = cx + cos(ang) * maxR * 0.90f
        val by = cy + sin(ang) * maxR * 0.90f
        val br = maxR * 0.058f
        drawCircle(Color(0xFF04060A), radius = br * 1.25f, center = Offset(bx, by))
        drawCircle(
          brush = Brush.radialGradient(listOf(Color(0xFFE2E8F0), Color(0xFF475569)), Offset(bx - 1f, by - 1f), br),
          radius = br,
          center = Offset(bx, by),
        )
      }

      // Thick High-Excursion Double-Roll Surround with stitched inner seam
      drawCircle(Color(0xFF05070C), radius = maxR * 0.81f, center = Offset(cx, cy))
      drawCircle(
        brush =
          Brush.linearGradient(
            colors = listOf(Color(0xFF6B7280), Color(0xFF0F172A), Color(0xFF4B5563)),
            start = Offset(cx - maxR, cy - maxR),
            end = Offset(cx + maxR, cy + maxR),
          ),
        radius = maxR * 0.75f,
        center = Offset(cx, cy),
        style = Stroke(width = maxR * 0.17f),
      )
      drawCircle(
        color = Color(0xFFD97706).copy(alpha = 0.25f + excursion * 0.45f),
        radius = maxR * 0.68f,
        center = Offset(cx, cy),
        style = Stroke(width = 1.2f),
      )

      // Carbon-fiber Sub Cone expanding heavily on bass transients
      val coneR = maxR * (0.64f + excursion * 0.11f)
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color(0xFF334155), Color(0xFF111827), Color(0xFF05070B)),
            center = Offset(cx - coneR * 0.1f, cy - coneR * 0.1f),
            radius = coneR,
          ),
        radius = coneR,
        center = Offset(cx, cy),
      )

      // Structural cross-braced radial & concentric carbon weave ribs
      for (frac in listOf(0.56f, 0.74f, 0.90f)) {
        drawCircle(
          color = Color.White.copy(alpha = 0.06f + excursion * 0.07f),
          radius = coneR * frac,
          center = Offset(cx, cy),
          style = Stroke(width = 1.1f),
        )
      }
      for (i in 0 until 6) {
        val ang = (i * 60f + 15f) * (PI.toFloat() / 180f)
        drawLine(
          color = Color.White.copy(alpha = 0.07f + excursion * 0.09f),
          start = Offset(cx + cos(ang) * coneR * 0.46f, cy + sin(ang) * coneR * 0.46f),
          end = Offset(cx + cos(ang) * coneR * 0.95f, cy + sin(ang) * coneR * 0.95f),
          strokeWidth = 2.1f,
        )
      }

      // Dynamic Beat Halo
      val pulseColor = beatSpectrumColor(excursion, beat)
      if (excursion > 0.05f) {
        drawCircle(
          color = pulseColor.copy(alpha = (excursion * 0.68f).coerceIn(0f, 0.88f)),
          radius = maxR * (0.83f + excursion * 0.05f),
          center = Offset(cx, cy),
          style = Stroke(width = 2.5f + excursion * 3.5f),
        )
      }

      // Deep 3D Carbon Inverted/Domed Dust Cap
      val capR = maxR * (0.31f + excursion * 0.06f)
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color(0xFF64748B), Color(0xFF0F172A), Color(0xFF020617)),
            center = Offset(cx - capR * 0.28f, cy - capR * 0.28f),
            radius = capR,
          ),
        radius = capR,
        center = Offset(cx, cy),
      )
      drawCircle(
        color = pulseColor.copy(alpha = 0.28f + excursion * 0.65f),
        radius = capR * 0.55f,
        center = Offset(cx, cy),
        style = Stroke(width = 1.7f),
      )
      drawArc(
        color = Color.White.copy(alpha = 0.28f),
        startAngle = 205f,
        sweepAngle = 90f,
        useCenter = false,
        topLeft = Offset(cx - capR * 0.72f, cy - capR * 0.72f),
        size = Size(capR * 1.44f, capR * 1.44f),
        style = Stroke(width = 2.2f, cap = StrokeCap.Round),
      )

      // Twin Tuned Reflex Bass Ports along bottom edge
      val portW = size.width * 0.24f
      val portH = size.height * 0.11f
      val portY = size.height - portH - 7f
      val portGlow = pulseColor.copy(alpha = (excursion * 0.48f).coerceIn(0f, 0.72f))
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

  val ledCount = module.params.visualizerLedCount.coerceIn(3, 30)

  Box(
    modifier = modifier.neuInset(cornerRadius = 10.dp, fillColor = Color(0xFF0E141E)),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      when (module.params.visualizerStyle) {
        VisualizerStyle.LED_5_VERT ->
          draw5LedVerticalTower(level = level, beat = beat, count = ledCount)
        VisualizerStyle.LED_HORIZ ->
          drawHorizontalLedMeter(
            level = level,
            beat = beat,
            peakHold = module.params.visualizerPeakHold,
            peak = (peak * sens).coerceIn(0f, 1f),
            count = ledCount,
          )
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

private data class RegulatorKnobSpec(
  val label: String,
  val norm: Float,
  val color: Color,
  val showDial: Boolean = true,
)

@Composable
private fun KnobBankFaceplate(
  knobs: List<RegulatorKnobSpec>,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .neuInset(cornerRadius = 10.dp, fillColor = Color(0xFF141B26))
        .border(0.8.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(10.dp)),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val slotCount = knobs.size.coerceAtLeast(1)
      val slotW = size.width / slotCount
      val knobR = minOf(slotW * 0.34f, size.height * 0.29f).coerceIn(8f, 18f)
      val cy = size.height * 0.43f

      knobs.forEachIndexed { idx, spec ->
        val cx = slotW * (idx + 0.5f)
        if (spec.showDial) {
          drawRotaryRegulatorKnob(
            cx = cx,
            cy = cy,
            radius = knobR,
            norm = spec.norm,
            color = spec.color,
          )
        } else {
          drawCircle(
            color = Color(0xFF334155),
            radius = knobR * 0.42f,
            center = Offset(cx, cy),
          )
          drawCircle(
            color = spec.color,
            radius = knobR * 0.24f,
            center = Offset(cx, cy),
          )
        }
      }
    }
    Row(
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.Bottom,
      modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 3.dp),
    ) {
      knobs.forEach { spec ->
        Text(
          text = spec.label,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp, fontWeight = FontWeight.Bold),
          color = Color(0xFFCBD5E1),
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun AudioOutDefaultVisualizerCanvas(
  module: SynthModule,
  telemetryFlow: StateFlow<AudioTelemetry>,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  val telemetry by telemetryFlow.collectAsStateWithLifecycle()
  val rms = telemetry.moduleLevels[module.id] ?: 0f
  val peak = telemetry.modulePeaks[module.id] ?: 0f
  val beat = telemetry.beatPulse
  val wave = telemetry.moduleWaveforms[module.id] ?: telemetry.waveform
  val level = (rms * 1.25f + peak * 0.45f).coerceIn(0f, 1.3f)
  val p = module.params

  Box(
    modifier =
      modifier
        .neuInset(cornerRadius = 10.dp, fillColor = Color(0xFF0E141E))
        .border(0.8.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(10.dp)),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val dividerX = size.width * 0.66f
      // Left zone: Waveform scope + bottom 10-LED reactive meter
      val scopeH = size.height * 0.60f
      val midY = scopeH * 0.5f + 2f
      drawLine(Color(0xFF1E293B), Offset(6f, midY), Offset(dividerX - 4f, midY), strokeWidth = 1f)

      if (!p.muted) {
        val traceColor = beatSpectrumColor(level.coerceIn(0f, 1f), beat)
        val path = Path()
        val w = (dividerX - 12f).coerceAtLeast(10f)
        val amp = scopeH * 0.40f
        for (i in wave.indices) {
          val x = 6f + (i / (wave.lastIndex.coerceAtLeast(1)).toFloat()) * w
          val y = midY - wave[i].coerceIn(-1f, 1f) * amp
          if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, traceColor, style = Stroke(width = 2.0f, cap = StrokeCap.Round, join = StrokeJoin.Round))
      }

      // Bottom horizontal LED bar under waveform
      val barCount = 10
      val barPadX = 6f
      val barGap = 2.2f
      val barW = ((dividerX - 6f - barPadX) - barGap * (barCount - 1)) / barCount
      val barH = size.height * 0.19f
      val barY = size.height - barH - 6f
      val lit = if (p.muted) 0 else (level * barCount * 1.15f + beat * 0.7f).toInt().coerceIn(0, barCount)
      for (i in 0 until barCount) {
        val bx = barPadX + i * (barW + barGap)
        val frac = i / (barCount - 1f)
        val c = beatSpectrumColor(maxOf(frac, beat * 0.85f), beat)
        drawRoundRect(
          color = if (i < lit) c else Color(0xFF1E293B),
          topLeft = Offset(bx, barY),
          size = Size(barW, barH),
          cornerRadius = CornerRadius(2.5f, 2.5f),
        )
      }

      // Vertical divider before mini Vol/Rev dials
      drawLine(Color(0xFF1E293B), Offset(dividerX, 6f), Offset(dividerX, size.height - 6f), strokeWidth = 1f)

      // Right zone: Rotating Master Vol & Reverb mini knobs
      val rightW = size.width - dividerX
      val knobR = minOf(rightW * 0.24f, size.height * 0.22f).coerceIn(7f, 13f)
      val knobY = size.height * 0.36f
      val cxVol = dividerX + rightW * 0.28f
      val cxRev = dividerX + rightW * 0.72f
      drawRotaryRegulatorKnob(
        cx = cxVol,
        cy = knobY,
        radius = knobR,
        norm = if (p.muted) 0f else (p.masterGain / 1.25f).coerceIn(0f, 1f),
        color = if (p.muted) SignalMagenta else SignalEmerald,
      )
      drawRotaryRegulatorKnob(
        cx = cxRev,
        cy = knobY,
        radius = knobR,
        norm = p.reverbMix.coerceIn(0f, 1f),
        color = Color(0xFF818CF8),
      )
    }

    Row(
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.Bottom,
      modifier =
        Modifier
          .align(Alignment.BottomEnd)
          .fillMaxWidth(0.34f)
          .padding(bottom = 5.dp),
    ) {
      Text(
        text = if (p.muted) "MUTE" else "VOL",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp, fontWeight = FontWeight.Bold),
        color = if (p.muted) SignalMagenta else Color(0xFFCBD5E1),
      )
      Text(
        text = "REV",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp, fontWeight = FontWeight.Bold),
        color = Color(0xFFCBD5E1),
      )
    }
  }
}

private fun DrawScope.drawRotaryRegulatorKnob(
  cx: Float,
  cy: Float,
  radius: Float,
  norm: Float,
  color: Color,
) {
  val safeNorm = norm.coerceIn(0f, 1f)
  val arcR = radius * 1.18f

  // Track arc (-225°..+45° clockwise = startAngle 135f, sweep 270f)
  drawArc(
    color = Color(0xFF283548),
    startAngle = 135f,
    sweepAngle = 270f,
    useCenter = false,
    topLeft = Offset(cx - arcR, cy - arcR),
    size = Size(arcR * 2f, arcR * 2f),
    style = Stroke(width = (radius * 0.20f).coerceAtLeast(2f), cap = StrokeCap.Round),
  )

  if (safeNorm > 0.01f) {
    drawArc(
      color = color,
      startAngle = 135f,
      sweepAngle = 270f * safeNorm,
      useCenter = false,
      topLeft = Offset(cx - arcR, cy - arcR),
      size = Size(arcR * 2f, arcR * 2f),
      style = Stroke(width = (radius * 0.22f).coerceAtLeast(2.2f), cap = StrokeCap.Round),
    )
  }

  // Metallic dark brushed knob body
  drawCircle(
    brush =
      Brush.radialGradient(
        colors = listOf(Color(0xFF475569), Color(0xFF1E293B), Color(0xFF0B1120)),
        center = Offset(cx - radius * 0.28f, cy - radius * 0.28f),
        radius = radius * 1.1f,
      ),
    radius = radius * 0.90f,
    center = Offset(cx, cy),
  )
  drawCircle(
    color = Color.White.copy(alpha = 0.16f),
    radius = radius * 0.90f,
    center = Offset(cx, cy),
    style = Stroke(width = 1.1f),
  )

  // Rotating indicator notch mapped to 135° .. 405°
  val angleRad = ((135f + 270f * safeNorm) * PI / 180.0).toFloat()
  val startR = radius * 0.22f
  val endR = radius * 0.80f
  drawLine(
    color = Color.White,
    start = Offset(cx + cos(angleRad) * startR, cy + sin(angleRad) * startR),
    end = Offset(cx + cos(angleRad) * endR, cy + sin(angleRad) * endR),
    strokeWidth = (radius * 0.18f).coerceAtLeast(2f),
    cap = StrokeCap.Round,
  )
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
private fun DrawScope.draw5LedVerticalTower(
  level: Float,
  beat: Float,
  count: Int = 5,
) {
  val safeCount = count.coerceIn(3, 30)
  val litCount = (level * safeCount * 1.15f + beat * 0.6f).toInt().coerceIn(0, safeCount)
  val padY = if (safeCount > 14) 5f else 8f
  val availH = size.height - padY * 2f
  val stepH = availH / safeCount
  val barW = size.width * 0.48f
  val barH = (stepH * 0.68f).coerceAtLeast(2.2f)
  val barX = size.width * 0.18f
  val highHeat = (litCount >= (safeCount * 0.75f).toInt().coerceAtLeast(1) || beat > 0.45f)

  val activeTint: (Int) -> Color = { bottomIdx ->
    val frac = bottomIdx / (safeCount - 1f).coerceAtLeast(1f)
    when {
      litCount >= safeCount || beat > 0.72f ->
        if (frac >= 0.65f) Color(0xFFFF1744) else if (frac >= 0.35f) Color(0xFFFF6D00) else Color(0xFFF59E0B)
      highHeat ->
        when {
          frac < 0.4f -> Color(0xFF00E5FF)
          frac < 0.72f -> Color(0xFFFBBF24)
          else -> Color(0xFFFF3D71)
        }
      else ->
        when {
          frac < 0.4f -> Color(0xFF10B981)
          frac < 0.65f -> Color(0xFF22D3EE)
          frac < 0.85f -> Color(0xFFF59E0B)
          else -> Color(0xFFEF4444)
        }
    }
  }

  for (topIdx in 0 until safeCount) {
    val bottomIdx = (safeCount - 1) - topIdx
    val isLit = bottomIdx < litCount
    val y = padY + topIdx * stepH + (stepH - barH) * 0.5f
    val ledColor = activeTint(bottomIdx)

    if (isLit) {
      drawRoundRect(
        color = ledColor.copy(alpha = 0.26f),
        topLeft = Offset(barX - 3f, y - 1.5f),
        size = Size(barW + 6f, barH + 3f),
        cornerRadius = CornerRadius(barH * 0.55f, barH * 0.55f),
      )
      drawRoundRect(
        color = ledColor,
        topLeft = Offset(barX, y),
        size = Size(barW, barH),
        cornerRadius = CornerRadius(barH * 0.48f, barH * 0.48f),
      )
      if (barH >= 5f) {
        drawRoundRect(
          color = Color.White.copy(alpha = 0.40f),
          topLeft = Offset(barX + 4f, y + 1.5f),
          size = Size(barW - 8f, barH * 0.25f),
          cornerRadius = CornerRadius(barH * 0.2f, barH * 0.2f),
        )
      }
    } else {
      drawRoundRect(
        color = Color(0xFF1E293B),
        topLeft = Offset(barX, y),
        size = Size(barW, barH),
        cornerRadius = CornerRadius(barH * 0.48f, barH * 0.48f),
      )
    }

    val indCx = size.width * 0.80f
    val indCy = y + barH * 0.5f
    val r = (barH * 0.36f).coerceIn(1.3f, 6f)
    if (isLit) {
      drawLine(
        color = ledColor,
        start = Offset(indCx, indCy - r),
        end = Offset(indCx, indCy + r),
        strokeWidth = if (safeCount > 15) 1.6f else 2.6f,
        cap = StrokeCap.Round,
      )
    } else {
      drawCircle(
        color = Color(0xFF475569),
        radius = r * 0.88f,
        center = Offset(indCx, indCy),
        style = Stroke(width = if (safeCount > 15) 1.1f else 1.8f),
      )
    }
  }
}

private fun DrawScope.drawHorizontalLedMeter(
  level: Float,
  beat: Float,
  peakHold: Boolean,
  peak: Float,
  count: Int = 10,
) {
  val safeCount = count.coerceIn(3, 30)
  val lit = (level * safeCount * 1.15f + beat * 0.8f).toInt().coerceIn(0, safeCount)
  val peakIdx = ((peak * safeCount).toInt() - 1).coerceIn(0, safeCount - 1)
  val padX = if (safeCount > 18) 6f else 10f
  val gap = when {
    safeCount > 20 -> 1.8f
    safeCount > 12 -> 2.8f
    else -> 4f
  }
  val segW = (((size.width - padX * 2f) - gap * (safeCount - 1)) / safeCount).coerceAtLeast(2f)
  val segH = size.height * 0.48f
  val y = (size.height - segH) * 0.5f
  val radiusPx = if (segW < 5f) 1.5f else 3f

  for (i in 0 until safeCount) {
    val x = padX + i * (segW + gap)
    val frac = i / (safeCount - 1f).coerceAtLeast(1f)
    val c = beatSpectrumColor(maxOf(frac, beat * 0.85f), beat)
    val isLit = i < lit || (peakHold && peak > 0.08f && i == peakIdx)
    if (isLit) {
      drawRoundRect(
        color = c.copy(alpha = 0.25f),
        topLeft = Offset(x - 1.5f, y - 3f),
        size = Size(segW + 3f, segH + 6f),
        cornerRadius = CornerRadius(radiusPx + 1f, radiusPx + 1f),
      )
      drawRoundRect(
        color = c,
        topLeft = Offset(x, y),
        size = Size(segW, segH),
        cornerRadius = CornerRadius(radiusPx, radiusPx),
      )
    } else {
      drawRoundRect(
        color = Color(0xFF1E293B),
        topLeft = Offset(x, y),
        size = Size(segW, segH),
        cornerRadius = CornerRadius(radiusPx, radiusPx),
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

@Composable
private fun KickDrumPadVisualWell(
  moduleId: String,
  autoPulse: Boolean,
  accent: Color,
  telemetryFlow: StateFlow<AudioTelemetry>,
  onTriggerKick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val telemetry by telemetryFlow.collectAsStateWithLifecycle()
  val rms = telemetry.moduleLevels[moduleId] ?: 0f
  val level = (rms * 1.6f).coerceIn(0f, 1f)

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier =
      modifier
        .neuInset(cornerRadius = 10.dp, fillColor = Color(0xFF1A1E26))
        .border(
          width = if (level > 0.08f) 1.6.dp else 0.8.dp,
          color = accent.copy(alpha = 0.30f + level * 0.65f),
          shape = RoundedCornerShape(10.dp),
        )
        .clip(RoundedCornerShape(10.dp))
        .clickable(onClick = onTriggerKick)
        .padding(horizontal = 10.dp),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.size(30.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size((20f + level * 8f).dp)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.25f + level * 0.55f))
            .border(1.4.dp, accent, CircleShape)
      )
      Box(
        modifier =
          Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(if (level > 0.12f) Color.White else accent)
      )
    }
    Text(
      text = if (autoPulse) "HIT / AUTO" else "HIT KICK",
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.5.sp),
      color = if (level > 0.12f) Color.White else Color(0xFFFDE6D8),
    )
  }
}

@Composable
private fun GraphicEqVisualWell(
  p: ModuleParams,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .neuInset(cornerRadius = 10.dp, fillColor = Color(0xFF101720))
        .border(0.8.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(10.dp)),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val bands = floatArrayOf(p.geq60Db, p.geq250Db, p.geq1kDb, p.geq4kDb, p.geq12kDb)
      val padX = 12f
      val padY = 8f
      val midY = size.height * 0.5f
      val trackH = size.height - padY * 2f
      val slotW = (size.width - padX * 2f) / bands.size

      drawLine(Color(0xFF283548), Offset(padX, midY), Offset(size.width - padX, midY), strokeWidth = 1.1f)

      val curve = Path()
      for (i in bands.indices) {
        val cx = padX + slotW * (i + 0.5f)
        val norm = (bands[i].coerceIn(-18f, 18f) / 18f)
        val handleY = midY - norm * (trackH * 0.42f)

        drawLine(Color(0xFF1E293B), Offset(cx, padY), Offset(cx, size.height - padY), strokeWidth = 3f, cap = StrokeCap.Round)
        val segColor = if (norm >= 0f) accent else SignalAmber
        drawLine(segColor, Offset(cx, midY), Offset(cx, handleY), strokeWidth = 3.5f, cap = StrokeCap.Round)
        drawCircle(Color.White, radius = 3.8f, center = Offset(cx, handleY))
        drawCircle(segColor, radius = 2.4f, center = Offset(cx, handleY))

        if (i == 0) curve.moveTo(cx, handleY) else curve.lineTo(cx, handleY)
      }
      drawPath(curve, accent.copy(alpha = 0.45f), style = Stroke(width = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
  }
}

@Composable
private fun DynamicsMeterVisualWell(
  moduleId: String,
  labelLeft: String,
  labelRight: String,
  telemetryFlow: StateFlow<AudioTelemetry>,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  val telemetry by telemetryFlow.collectAsStateWithLifecycle()
  val grNorm = (telemetry.moduleMeters[moduleId] ?: 0f).coerceIn(0f, 1f)
  val rms = (telemetry.moduleLevels[moduleId] ?: 0f).coerceIn(0f, 1f)

  Box(
    modifier =
      modifier
        .neuInset(cornerRadius = 10.dp, fillColor = Color(0xFF121822))
        .border(0.8.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(10.dp)),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val padX = 10f
      val barY = size.height * 0.54f
      val barH = size.height * 0.26f
      val count = 12
      val gap = 2.5f
      val segW = (((size.width - padX * 2f) - gap * (count - 1)) / count).coerceAtLeast(2f)
      val lit = (grNorm * count * 1.15f).toInt().coerceIn(0, count)

      for (i in 0 until count) {
        val x = padX + i * (segW + gap)
        val isLit = i < lit
        val segColor =
          when {
            i >= count - 3 -> SignalMagenta
            i >= count / 2 -> SignalAmber
            else -> accent
          }
        drawRoundRect(
          color = if (isLit) segColor else Color(0xFF1E293B),
          topLeft = Offset(x, barY),
          size = Size(segW, barH),
          cornerRadius = CornerRadius(2f, 2f),
        )
      }
      // Subtle activity dot
      drawCircle(
        color = if (rms > 0.03f) SignalEmerald else Color(0xFF334155),
        radius = 3.2f,
        center = Offset(size.width - padX - 4f, size.height * 0.28f),
      )
    }
    Row(
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.Top,
      modifier = Modifier.fillMaxSize().padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
      Text(
        text = labelLeft,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
        color = if (grNorm > 0.08f) SignalAmber else Color(0xFF94A3B8),
      )
      Text(
        text = labelRight,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
        color = Color(0xFFCBD5E1),
        modifier = Modifier.padding(end = 10.dp),
      )
    }
  }
}

@Composable
private fun StudioMonitorVisualCanvas(
  moduleId: String,
  telemetryFlow: StateFlow<AudioTelemetry>,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  val telemetry by telemetryFlow.collectAsStateWithLifecycle()
  val rms = telemetry.moduleLevels[moduleId] ?: 0f
  val peak = telemetry.modulePeaks[moduleId] ?: 0f
  val beat = telemetry.beatPulse
  val excursion = ((rms * 0.72f + peak * 0.78f + beat * 0.4f) * 1.15f).coerceIn(0f, 1f)

  Box(
    modifier = modifier.neuInset(cornerRadius = 11.dp, fillColor = Color(0xFF141821)),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      // Cabinet satin trim
      drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF475569), Color(0xFF1E293B), Color(0xFF0F172A))),
        topLeft = Offset(3f, 3f),
        size = Size(size.width - 6f, size.height - 6f),
        cornerRadius = CornerRadius(10f, 10f),
        style = Stroke(width = 2.2f),
      )

      // Top AMT Ribbon Tweeter Waveguide
      val twW = size.width * 0.44f
      val twH = size.height * 0.24f
      val twX = (size.width - twW) * 0.5f
      val twY = size.height * 0.09f
      drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF334155), Color(0xFF0F172A))),
        topLeft = Offset(twX, twY),
        size = Size(twW, twH),
        cornerRadius = CornerRadius(6f, 6f),
      )
      drawRoundRect(
        color = Color(0xFFD97706).copy(alpha = 0.35f + excursion * 0.45f),
        topLeft = Offset(twX, twY),
        size = Size(twW, twH),
        cornerRadius = CornerRadius(6f, 6f),
        style = Stroke(width = 1.4f),
      )
      for (i in 0 until 6) {
        val sx = twX + twW * (0.20f + i * 0.12f)
        drawLine(
          color = Color(0xFFFBBF24).copy(alpha = 0.45f + excursion * 0.55f),
          start = Offset(sx, twY + 4f),
          end = Offset(sx, twY + twH - 4f),
          strokeWidth = 1.6f,
        )
      }

      // Main 2-Way Yellow-Gold Kevlar Mid/Bass Woofer Cone
      val cx = size.width * 0.5f
      val cy = size.height * 0.61f
      val maxR = minOf(size.width * 0.31f, size.height * 0.29f)
      drawCircle(Color(0xFF070A10), radius = maxR * 1.04f, center = Offset(cx, cy))
      drawCircle(
        brush = Brush.linearGradient(listOf(Color(0xFF475569), Color(0xFF0F172A))),
        radius = maxR * 0.90f,
        center = Offset(cx, cy),
        style = Stroke(width = maxR * 0.20f),
      )
      val coneR = maxR * (0.76f + excursion * 0.10f)
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color(0xFFF59E0B), Color(0xFFB45309), Color(0xFF451A03)),
            center = Offset(cx - coneR * 0.14f, cy - coneR * 0.14f),
            radius = coneR,
          ),
        radius = coneR,
        center = Offset(cx, cy),
      )
      for (frac in listOf(0.55f, 0.78f)) {
        drawCircle(
          color = Color.Black.copy(alpha = 0.22f),
          radius = coneR * frac,
          center = Offset(cx, cy),
          style = Stroke(width = 1.1f),
        )
      }
      // Phase plug / Dust cap
      val capR = maxR * (0.29f + excursion * 0.04f)
      drawCircle(
        brush = Brush.radialGradient(listOf(Color(0xFF475569), Color(0xFF090D16)), Offset(cx - capR * 0.25f, cy - capR * 0.25f), capR),
        radius = capR,
        center = Offset(cx, cy),
      )
      if (excursion > 0.08f) {
        drawCircle(
          color = accent.copy(alpha = excursion * 0.6f),
          radius = coneR * 1.02f,
          center = Offset(cx, cy),
          style = Stroke(width = 2.0f + excursion * 2f),
        )
      }

      // Front slot bass reflex port + bi-amp power LED
      val portW = size.width * 0.60f
      val portH = size.height * 0.08f
      drawRoundRect(
        color = Color(0xFF030509),
        topLeft = Offset((size.width - portW) * 0.5f, size.height - portH - 5f),
        size = Size(portW, portH),
        cornerRadius = CornerRadius(portH * 0.5f, portH * 0.5f),
      )
      drawCircle(
        color = if (rms > 0.02f) SignalEmerald else Color(0xFF334155),
        radius = 2.6f,
        center = Offset(size.width - 12f, 12f),
      )
    }
  }
}

@Composable
private fun TweeterRibbonVisualCanvas(
  moduleId: String,
  telemetryFlow: StateFlow<AudioTelemetry>,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  val telemetry by telemetryFlow.collectAsStateWithLifecycle()
  val rms = telemetry.moduleLevels[moduleId] ?: 0f
  val peak = telemetry.modulePeaks[moduleId] ?: 0f
  val energy = ((rms * 1.2f + peak * 0.6f)).coerceIn(0f, 1f)

  Box(
    modifier = modifier.neuInset(cornerRadius = 10.dp, fillColor = Color(0xFF111822)),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      // Brushed Aluminum Horn Waveguide Plate
      drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF475569), Color(0xFF1E293B), Color(0xFF334155))),
        topLeft = Offset(6f, 6f),
        size = Size(size.width - 12f, size.height - 12f),
        cornerRadius = CornerRadius(8f, 8f),
        style = Stroke(width = 2.2f),
      )
      // Corner mounting screws
      for ((sx, sy) in listOf(
        Offset(14f, 14f),
        Offset(size.width - 14f, 14f),
        Offset(14f, size.height - 14f),
        Offset(size.width - 14f, size.height - 14f),
      )) {
        drawCircle(Color(0xFF94A3B8), radius = 2.8f, center = Offset(sx, sy))
        drawCircle(Color(0xFF0F172A), radius = 1.2f, center = Offset(sx, sy))
      }

      // Recessed Planar Ribbon Aperture
      val apW = size.width * 0.58f
      val apH = size.height * 0.64f
      val apX = (size.width - apW) * 0.5f
      val apY = (size.height - apH) * 0.5f
      drawRoundRect(
        color = Color(0xFF060A11),
        topLeft = Offset(apX, apY),
        size = Size(apW, apH),
        cornerRadius = CornerRadius(6f, 6f),
      )
      // Corrugated Aluminum Ribbon Foil Slats glowing with HF energy
      val slatCount = 7
      for (i in 0 until slatCount) {
        val y = apY + apH * (0.14f + i * (0.72f / (slatCount - 1)))
        val shimmer = (0.35f + energy * 0.65f)
        drawLine(
          brush =
            Brush.horizontalGradient(
              colors = listOf(Color(0xFF64748B), accent.copy(alpha = shimmer), Color(0xFFE2E8F0), accent.copy(alpha = shimmer), Color(0xFF64748B)),
              startX = apX + 6f,
              endX = apX + apW - 6f,
            ),
          start = Offset(apX + 6f, y),
          end = Offset(apX + apW - 6f, y),
          strokeWidth = 2.1f + energy * 1.1f,
          cap = StrokeCap.Round,
        )
      }
    }
  }
}

@Composable
private fun StereoDividerGlassWell(
  moduleId: String,
  p: ModuleParams,
  telemetryFlow: StateFlow<AudioTelemetry>,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  val telemetry by telemetryFlow.collectAsStateWithLifecycle()
  val rms = (telemetry.moduleLevels[moduleId] ?: 0f).coerceIn(0f, 1f)
  val lFrac = (p.stereoLeftGain / 2f).coerceIn(0f, 1f)
  val rFrac = (p.stereoRightGain / 2f).coerceIn(0f, 1f)
  val mixFrac = p.stereoMixBalance.coerceIn(0f, 1f)

  Box(
    modifier =
      modifier
        .clip(RoundedCornerShape(10.dp))
        .background(Color.White.copy(alpha = 0.42f))
        .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val padX = 10f
      val barW = size.width - padX * 2f
      val lY = size.height * 0.24f
      val rY = size.height * 0.54f
      val mY = size.height * 0.82f

      // Left rail (Cyan)
      drawRoundRect(Color(0xFFCBD5E1).copy(alpha = 0.45f), Offset(padX, lY), Size(barW, 7f), CornerRadius(3.5f, 3.5f))
      drawRoundRect(
        color = PhosphorCyan.copy(alpha = 0.72f + rms * 0.28f),
        topLeft = Offset(padX, lY),
        size = Size(barW * lFrac, 7f),
        cornerRadius = CornerRadius(3.5f, 3.5f),
      )

      // Right rail (Magenta/Amber)
      drawRoundRect(Color(0xFFCBD5E1).copy(alpha = 0.45f), Offset(padX, rY), Size(barW, 7f), CornerRadius(3.5f, 3.5f))
      drawRoundRect(
        color = SignalMagenta.copy(alpha = 0.72f + rms * 0.28f),
        topLeft = Offset(padX, rY),
        size = Size(barW * rFrac, 7f),
        cornerRadius = CornerRadius(3.5f, 3.5f),
      )

      // Mixed Stereo Pan slider line + dot
      drawLine(Color(0xFF94A3B8).copy(alpha = 0.6f), Offset(padX, mY), Offset(padX + barW, mY), strokeWidth = 2f, cap = StrokeCap.Round)
      val dotX = padX + barW * mixFrac
      drawCircle(Color.White, radius = 4.6f, center = Offset(dotX, mY))
      drawCircle(accent, radius = 3.0f, center = Offset(dotX, mY))
    }
    Row(
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.Top,
      modifier = Modifier.fillMaxSize().padding(horizontal = 9.dp, vertical = 2.dp),
    ) {
      Text(
        text = "L ${(p.stereoLeftGain * 100).toInt()}%",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
        color = PhosphorCyan,
      )
      Text(
        text = "MIX ${(p.stereoMixBalance * 100).toInt()}%",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
        color = InkPrimary,
      )
      Text(
        text = "R ${(p.stereoRightGain * 100).toInt()}%",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
        color = SignalMagenta,
      )
    }
  }
}

@Composable
private fun SmootherGlassWell(
  moduleId: String,
  p: ModuleParams,
  telemetryFlow: StateFlow<AudioTelemetry>,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  val telemetry by telemetryFlow.collectAsStateWithLifecycle()
  val supNorm = (telemetry.moduleMeters[moduleId] ?: 0f).coerceIn(0f, 1f)
  val rms = (telemetry.moduleLevels[moduleId] ?: 0f).coerceIn(0f, 1f)

  Box(
    modifier =
      modifier
        .clip(RoundedCornerShape(10.dp))
        .background(Color.White.copy(alpha = 0.44f))
        .border(1.dp, accent.copy(alpha = 0.38f), RoundedCornerShape(10.dp)),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val padX = 10f
      val barW = size.width - padX * 2f
      val midY = size.height * 0.62f

      // Glass Vocal Isolation Wave + Suppression Bar
      drawRoundRect(
        color = Color(0xFFE2E8F0).copy(alpha = 0.6f),
        topLeft = Offset(padX, midY),
        size = Size(barW, 8f),
        cornerRadius = CornerRadius(4f, 4f),
      )
      val activeFrac = if (p.smootherStrength <= 0.002f) 0f else (supNorm * 0.85f + rms * 0.15f).coerceIn(0.05f, 1f)
      drawRoundRect(
        brush = Brush.horizontalGradient(listOf(accent, PhosphorCyan)),
        topLeft = Offset(padX, midY),
        size = Size(barW * activeFrac, 8f),
        cornerRadius = CornerRadius(4f, 4f),
      )

      // Smooth center vocal highlight dot
      drawCircle(
        color = if (p.smootherStrength <= 0.002f) Color(0xFF94A3B8) else accent,
        radius = 3.5f + rms * 3f,
        center = Offset(size.width - padX - 4f, size.height * 0.28f),
      )
    }
    Row(
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.Top,
      modifier = Modifier.fillMaxSize().padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
      Text(
        text = if (p.smootherStrength <= 0.002f) "0% PASS" else "VOCAL ISOLATE",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
        color = accent,
      )
      Text(
        text = "BG -${(supNorm * p.smootherStrength * 100).toInt()}%",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
        color = InkPrimary,
        modifier = Modifier.padding(end = 10.dp),
      )
    }
  }
}
