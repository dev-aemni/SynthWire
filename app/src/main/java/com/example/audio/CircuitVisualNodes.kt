package com.example.audio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LabInset
import com.example.ui.theme.LabSurfaceBorder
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
  isDecoding: Boolean = false,
  onToggleFilePlaying: (Boolean) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val heightDp = CircuitGeometry.visualCanvasHeightDp(module)
  if (heightDp <= 0f) return

  when (module.type) {
    ModuleType.AUDIO_FILE ->
      AudioFileCardTimelineWell(
        module = module,
        telemetryFlow = telemetryFlow,
        accent = accent,
        isDecoding = isDecoding,
        onToggleFilePlaying = onToggleFilePlaying,
        modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
      )

    ModuleType.AUDIO_IN ->
      if (module.params.inputSource == InputSourceMode.AUDIO_FILE) {
        AudioFileCardTimelineWell(
          module = module,
          telemetryFlow = telemetryFlow,
          accent = accent,
          isDecoding = isDecoding,
          onToggleFilePlaying = onToggleFilePlaying,
          modifier = modifier.fillMaxWidth().height(heightDp.dp).padding(horizontal = 8.dp, vertical = 2.dp),
        )
      }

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

    ModuleType.SPEAKER_CAB ->
      SpeakerCabVisualCanvas(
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
  val excursion = ((rms * 0.72f + peak * 0.78f + beat * 0.36f) * 1.12f).coerceIn(0f, 1f)

  Box(
    modifier =
      modifier
        .neuInset(cornerRadius = 11.dp, fillColor = Color(0xFF0E131B))
        .border(0.9.dp, Color(0xFF2B3748), RoundedCornerShape(11.dp)),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val cx = size.width * 0.5f
      val cy = size.height * 0.5f
      val maxR = minOf(size.width, size.height) * 0.46f

      // Subtle dark brushed cabinet faceplate border + acoustic mounting recess shadow
      drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF273244), Color(0xFF090D14))),
        topLeft = Offset(3f, 3f),
        size = Size(size.width - 6f, size.height - 6f),
        cornerRadius = CornerRadius(9f, 9f),
        style = Stroke(width = 1.6f),
      )
      drawCircle(
        color = Color(0xFF030508),
        radius = maxR * 1.05f,
        center = Offset(cx + 1.5f, cy + 2.5f),
      )

      // Machined cast-alloy basket outer flange with bevel & specular edge
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color(0xFF64748B), Color(0xFF293548), Color(0xFF0B1018)),
            center = Offset(cx - maxR * 0.20f, cy - maxR * 0.22f),
            radius = maxR * 1.18f,
          ),
        radius = maxR,
        center = Offset(cx, cy),
      )
      drawArc(
        color = Color.White.copy(alpha = 0.28f),
        startAngle = 195f,
        sweepAngle = 110f,
        useCenter = false,
        topLeft = Offset(cx - maxR * 0.98f, cy - maxR * 0.98f),
        size = Size(maxR * 1.96f, maxR * 1.96f),
        style = Stroke(width = 1.6f, cap = StrokeCap.Round),
      )

      // 6 Machined Countersunk Torx Bolts with socket recess
      for (i in 0 until 6) {
        val ang = (i * 60f + 15f) * (PI.toFloat() / 180f)
        val bx = cx + cos(ang) * maxR * 0.90f
        val by = cy + sin(ang) * maxR * 0.90f
        val boltR = maxR * 0.068f
        drawCircle(Color(0xFF05080E), radius = boltR * 1.28f, center = Offset(bx, by))
        drawCircle(
          brush = Brush.radialGradient(listOf(Color(0xFFE2E8F0), Color(0xFF64748B), Color(0xFF334155)), Offset(bx - 1f, by - 1f), boltR),
          radius = boltR,
          center = Offset(bx, by),
        )
        drawCircle(color = Color(0xFF0F172A), radius = boltR * 0.42f, center = Offset(bx, by))
      }

      // Deep concave basket spider well + outer gasket lip
      drawCircle(color = Color(0xFF04070D), radius = maxR * 0.83f, center = Offset(cx, cy))
      drawCircle(color = Color(0xFF1A2230), radius = maxR * 0.82f, center = Offset(cx, cy), style = Stroke(width = 1.8f))

      // 3D Toroidal Butyl Rubber Roll Surround (outer shadow -> convex specular crest -> inner trough)
      drawCircle(
        brush =
          Brush.linearGradient(
            colors = listOf(Color(0xFF5A6577), Color(0xFF141B26), Color(0xFF2E3848)),
            start = Offset(cx - maxR, cy - maxR),
            end = Offset(cx + maxR, cy + maxR),
          ),
        radius = maxR * 0.76f,
        center = Offset(cx, cy),
        style = Stroke(width = maxR * 0.14f),
      )
      drawArc(
        brush = Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.30f), Color.Transparent)),
        startAngle = 190f,
        sweepAngle = 120f,
        useCenter = false,
        topLeft = Offset(cx - maxR * 0.77f, cy - maxR * 0.77f),
        size = Size(maxR * 1.54f, maxR * 1.54f),
        style = Stroke(width = 2.0f, cap = StrokeCap.Round),
      )
      // Inner surround-to-cone shadow crease
      drawCircle(
        color = Color(0xFF030509).copy(alpha = 0.85f),
        radius = maxR * 0.68f,
        center = Offset(cx, cy),
        style = Stroke(width = 2.4f),
      )

      // Axial cone excursion displacement + subtle forward scale
      val pumpPx = excursion * 2.2f
      val coneCx = cx - pumpPx * 0.45f
      val coneCy = cy - pumpPx * 0.65f
      val coneR = maxR * (0.66f + excursion * 0.09f)

      // Conical woven Kevlar-slate diaphragm with angled 3D shading
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color(0xFF475569), Color(0xFF1E293B), Color(0xFF090E16)),
            center = Offset(coneCx - coneR * 0.22f, coneCy - coneR * 0.22f),
            radius = coneR * 1.08f,
          ),
        radius = coneR,
        center = Offset(coneCx, coneCy),
      )

      // Woven Kevlar / Carbon crosshatch ribs inside clipped cone circle
      val coneClip = Path().apply { addOval(androidx.compose.ui.geometry.Rect(coneCx - coneR, coneCy - coneR, coneCx + coneR, coneCy + coneR)) }
      clipPath(coneClip) {
        val step = (coneR * 0.24f).coerceAtLeast(5f)
        var d = -coneR * 1.4f
        while (d <= coneR * 1.4f) {
          drawLine(
            color = Color.White.copy(alpha = 0.045f + excursion * 0.04f),
            start = Offset(coneCx + d - coneR, coneCy - coneR),
            end = Offset(coneCx + d + coneR, coneCy + coneR),
            strokeWidth = 1.0f,
          )
          drawLine(
            color = Color.Black.copy(alpha = 0.22f),
            start = Offset(coneCx + d + coneR, coneCy - coneR),
            end = Offset(coneCx + d - coneR, coneCy + coneR),
            strokeWidth = 1.0f,
          )
          d += step
        }
        for (frac in listOf(0.46f, 0.64f, 0.80f, 0.92f)) {
          drawCircle(
            color = Color.White.copy(alpha = 0.07f + excursion * 0.07f),
            radius = coneR * frac,
            center = Offset(coneCx, coneCy),
            style = Stroke(width = 1.0f),
          )
        }
      }

      // Dynamic beat excursion collar glow
      if (excursion > 0.07f) {
        val glowColor = beatSpectrumColor(excursion, beat)
        drawCircle(
          color = glowColor.copy(alpha = (excursion * 0.52f).coerceIn(0f, 0.70f)),
          radius = coneR * 0.98f,
          center = Offset(coneCx, coneCy),
          style = Stroke(width = 2.0f + excursion * 2.2f),
        )
      }

      // 3D Domed Poly/Carbon Dust Cap with deep throat shadow + copper voice-coil ring
      val capR = maxR * (0.27f + excursion * 0.045f)
      drawCircle(
        color = Color.Black.copy(alpha = 0.65f),
        radius = capR * 1.12f,
        center = Offset(coneCx + 1.4f, coneCy + 1.8f),
      )
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color(0xFF94A3B8), Color(0xFF283548), Color(0xFF04070D)),
            center = Offset(coneCx - capR * 0.34f, coneCy - capR * 0.34f),
            radius = capR * 1.1f,
          ),
        radius = capR,
        center = Offset(coneCx, coneCy),
      )
      drawCircle(
        color = Color(0xFFD97706).copy(alpha = 0.26f + excursion * 0.55f),
        radius = capR * 1.03f,
        center = Offset(coneCx, coneCy),
        style = Stroke(width = 1.2f),
      )
      drawArc(
        color = Color.White.copy(alpha = 0.42f),
        startAngle = 200f,
        sweepAngle = 92f,
        useCenter = false,
        topLeft = Offset(coneCx - capR * 0.72f, coneCy - capR * 0.72f),
        size = Size(capR * 1.44f, capR * 1.44f),
        style = Stroke(width = 2.0f, cap = StrokeCap.Round),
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
    modifier =
      modifier
        .neuInset(cornerRadius = 11.dp, fillColor = Color(0xFF0B0E15))
        .border(0.9.dp, Color(0xFF293548), RoundedCornerShape(11.dp)),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val cx = size.width * 0.5f
      val cy = size.height * 0.43f
      val maxR = minOf(size.width * 0.42f, size.height * 0.39f)

      // Brushed dark anodized cabinet baffle border with corner baffle screws
      drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF334155), Color(0xFF0F172A), Color(0xFF070A10))),
        topLeft = Offset(3.5f, 3.5f),
        size = Size(size.width - 7f, size.height - 7f),
        cornerRadius = CornerRadius(10f, 10f),
        style = Stroke(width = 2.2f),
      )
      for ((sx, sy) in listOf(
        Offset(11f, 11f),
        Offset(size.width - 11f, 11f),
        Offset(11f, size.height - 11f),
        Offset(size.width - 11f, size.height - 11f),
      )) {
        drawCircle(Color(0xFF020408), radius = 3.1f, center = Offset(sx, sy))
        drawCircle(Color(0xFF64748B), radius = 2.0f, center = Offset(sx, sy))
      }

      // Drop shadow beneath heavy cast aluminum basket
      drawCircle(color = Color(0xFF020306), radius = maxR * 1.06f, center = Offset(cx + 1.5f, cy + 2.5f))

      // Heavy cast aluminum basket rim + outer chamfer
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color(0xFF64748B), Color(0xFF1E293B), Color(0xFF070A10)),
            center = Offset(cx - maxR * 0.16f, cy - maxR * 0.16f),
            radius = maxR * 1.12f,
          ),
        radius = maxR,
        center = Offset(cx, cy),
      )
      drawArc(
        color = Color.White.copy(alpha = 0.25f),
        startAngle = 195f,
        sweepAngle = 105f,
        useCenter = false,
        topLeft = Offset(cx - maxR * 0.97f, cy - maxR * 0.97f),
        size = Size(maxR * 1.94f, maxR * 1.94f),
        style = Stroke(width = 1.6f, cap = StrokeCap.Round),
      )

      // 8 Heavy Subwoofer Allen Flange Bolts
      for (i in 0 until 8) {
        val ang = (i * 45f + 22.5f) * (PI.toFloat() / 180f)
        val bx = cx + cos(ang) * maxR * 0.90f
        val by = cy + sin(ang) * maxR * 0.90f
        val br = maxR * 0.056f
        drawCircle(Color(0xFF03050A), radius = br * 1.3f, center = Offset(bx, by))
        drawCircle(
          brush = Brush.radialGradient(listOf(Color(0xFFE2E8F0), Color(0xFF475569)), Offset(bx - 1f, by - 1f), br),
          radius = br,
          center = Offset(bx, by),
        )
        drawCircle(color = Color(0xFF090D16), radius = br * 0.42f, center = Offset(bx, by))
      }

      // Thick High-Excursion Double-Roll Foam Surround with 3D torus crest & stitched collar
      drawCircle(Color(0xFF04060A), radius = maxR * 0.82f, center = Offset(cx, cy))
      drawCircle(
        brush =
          Brush.linearGradient(
            colors = listOf(Color(0xFF64748B), Color(0xFF0D131E), Color(0xFF334155)),
            start = Offset(cx - maxR, cy - maxR),
            end = Offset(cx + maxR, cy + maxR),
          ),
        radius = maxR * 0.75f,
        center = Offset(cx, cy),
        style = Stroke(width = maxR * 0.17f),
      )
      drawArc(
        color = Color.White.copy(alpha = 0.28f),
        startAngle = 195f,
        sweepAngle = 115f,
        useCenter = false,
        topLeft = Offset(cx - maxR * 0.76f, cy - maxR * 0.76f),
        size = Size(maxR * 1.52f, maxR * 1.52f),
        style = Stroke(width = 2.0f, cap = StrokeCap.Round),
      )
      // Red/Amber stitched seam around surround collar
      for (i in 0 until 24) {
        val ang = (i * 15f) * (PI.toFloat() / 180f)
        val rStitch = maxR * 0.675f
        drawCircle(
          color = Color(0xFFF59E0B).copy(alpha = 0.35f + excursion * 0.45f),
          radius = 0.9f,
          center = Offset(cx + cos(ang) * rStitch, cy + sin(ang) * rStitch),
        )
      }

      // Carbon-fiber Sub Cone with axial excursion pump
      val pumpPx = excursion * 2.8f
      val coneCx = cx - pumpPx * 0.45f
      val coneCy = cy - pumpPx * 0.75f
      val coneR = maxR * (0.64f + excursion * 0.10f)
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color(0xFF334155), Color(0xFF111827), Color(0xFF04060A)),
            center = Offset(coneCx - coneR * 0.2f, coneCy - coneR * 0.2f),
            radius = coneR * 1.1f,
          ),
        radius = coneR,
        center = Offset(coneCx, coneCy),
      )

      // Structural carbon weave & radial bracing gussets
      val subConeClip = Path().apply { addOval(androidx.compose.ui.geometry.Rect(coneCx - coneR, coneCy - coneR, coneCx + coneR, coneCy + coneR)) }
      clipPath(subConeClip) {
        val step = (coneR * 0.22f).coerceAtLeast(4.5f)
        var d = -coneR * 1.4f
        while (d <= coneR * 1.4f) {
          drawLine(
            color = Color.White.copy(alpha = 0.04f + excursion * 0.04f),
            start = Offset(coneCx + d - coneR, coneCy - coneR),
            end = Offset(coneCx + d + coneR, coneCy + coneR),
            strokeWidth = 1.0f,
          )
          d += step
        }
      }
      for (frac in listOf(0.56f, 0.74f, 0.90f)) {
        drawCircle(
          color = Color.White.copy(alpha = 0.06f + excursion * 0.07f),
          radius = coneR * frac,
          center = Offset(coneCx, coneCy),
          style = Stroke(width = 1.1f),
        )
      }
      for (i in 0 until 6) {
        val ang = (i * 60f + 15f) * (PI.toFloat() / 180f)
        drawLine(
          color = Color.White.copy(alpha = 0.08f + excursion * 0.09f),
          start = Offset(coneCx + cos(ang) * coneR * 0.46f, coneCy + sin(ang) * coneR * 0.46f),
          end = Offset(coneCx + cos(ang) * coneR * 0.95f, coneCy + sin(ang) * coneR * 0.95f),
          strokeWidth = 2.0f,
          cap = StrokeCap.Round,
        )
      }

      // Dynamic Beat Halo
      val pulseColor = beatSpectrumColor(excursion, beat)
      if (excursion > 0.05f) {
        drawCircle(
          color = pulseColor.copy(alpha = (excursion * 0.65f).coerceIn(0f, 0.85f)),
          radius = maxR * (0.83f + excursion * 0.04f),
          center = Offset(cx, cy),
          style = Stroke(width = 2.4f + excursion * 3.2f),
        )
      }

      // Deep 3D Carbon Domed Dust Cap with brushed trim collar
      val capR = maxR * (0.31f + excursion * 0.055f)
      drawCircle(
        color = Color.Black.copy(alpha = 0.72f),
        radius = capR * 1.14f,
        center = Offset(coneCx + 1.5f, coneCy + 2.0f),
      )
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color(0xFF64748B), Color(0xFF0F172A), Color(0xFF020617)),
            center = Offset(coneCx - capR * 0.30f, coneCy - capR * 0.30f),
            radius = capR * 1.05f,
          ),
        radius = capR,
        center = Offset(coneCx, coneCy),
      )
      drawCircle(
        color = pulseColor.copy(alpha = 0.28f + excursion * 0.65f),
        radius = capR * 0.56f,
        center = Offset(coneCx, coneCy),
        style = Stroke(width = 1.6f),
      )
      drawArc(
        color = Color.White.copy(alpha = 0.34f),
        startAngle = 205f,
        sweepAngle = 90f,
        useCenter = false,
        topLeft = Offset(coneCx - capR * 0.72f, coneCy - capR * 0.72f),
        size = Size(capR * 1.44f, capR * 1.44f),
        style = Stroke(width = 2.2f, cap = StrokeCap.Round),
      )

      // Twin Flared Aero Reflex Bass Ports along bottom edge
      val portW = size.width * 0.25f
      val portH = size.height * 0.115f
      val portY = size.height - portH - 7f
      val portGlow = pulseColor.copy(alpha = (excursion * 0.52f).coerceIn(0f, 0.75f))
      for (px in listOf(size.width * 0.13f, size.width * 0.62f)) {
        // Flared outer lip
        drawRoundRect(
          brush = Brush.verticalGradient(listOf(Color(0xFF334155), Color(0xFF0F172A))),
          topLeft = Offset(px - 2f, portY - 1.5f),
          size = Size(portW + 4f, portH + 3f),
          cornerRadius = CornerRadius(portH * 0.58f, portH * 0.58f),
        )
        // Deep dark port bore
        drawRoundRect(
          color = Color(0xFF020408),
          topLeft = Offset(px, portY),
          size = Size(portW, portH),
          cornerRadius = CornerRadius(portH * 0.5f, portH * 0.5f),
        )
        drawRoundRect(
          color = if (excursion > 0.1f) portGlow else Color(0xFF475569).copy(alpha = 0.65f),
          topLeft = Offset(px, portY),
          size = Size(portW, portH),
          cornerRadius = CornerRadius(portH * 0.5f, portH * 0.5f),
          style = Stroke(width = 1.4f),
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
    modifier =
      modifier
        .neuInset(cornerRadius = 11.dp, fillColor = Color(0xFF11161F))
        .border(0.9.dp, Color(0xFF2D3A4E), RoundedCornerShape(11.dp)),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      // Chamfered cabinet enclosure trim + subtle acoustic baffle highlight
      drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF475569), Color(0xFF1E293B), Color(0xFF0A0F18))),
        topLeft = Offset(3f, 3f),
        size = Size(size.width - 6f, size.height - 6f),
        cornerRadius = CornerRadius(9f, 9f),
        style = Stroke(width = 2.0f),
      )

      // Top Folded-Ribbon AMT Tweeter in Sculpted Exponential Waveguide
      val twW = size.width * 0.48f
      val twH = size.height * 0.23f
      val twX = (size.width - twW) * 0.5f
      val twY = size.height * 0.08f
      drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF3B495E), Color(0xFF161E2B), Color(0xFF293548))),
        topLeft = Offset(twX - 4f, twY - 2f),
        size = Size(twW + 8f, twH + 4f),
        cornerRadius = CornerRadius(8f, 8f),
      )
      drawRoundRect(
        color = Color(0xFF05080E),
        topLeft = Offset(twX + 3f, twY + 2f),
        size = Size(twW - 6f, twH - 4f),
        cornerRadius = CornerRadius(5f, 5f),
      )
      drawRoundRect(
        color = Color(0xFFD97706).copy(alpha = 0.35f + excursion * 0.5f),
        topLeft = Offset(twX, twY),
        size = Size(twW, twH),
        cornerRadius = CornerRadius(6f, 6f),
        style = Stroke(width = 1.2f),
      )
      for (i in 0 until 7) {
        val sx = twX + 7f + (twW - 14f) * (i / 6f)
        drawLine(
          color = Color(0xFFFBBF24).copy(alpha = 0.45f + excursion * 0.55f),
          start = Offset(sx, twY + 4f),
          end = Offset(sx, twY + twH - 4f),
          strokeWidth = 1.5f,
        )
      }
      // Protective horizontal center bridge bar across AMT waveguide
      drawLine(
        color = Color(0xFF64748B).copy(alpha = 0.75f),
        start = Offset(twX + 3f, twY + twH * 0.5f),
        end = Offset(twX + twW - 3f, twY + twH * 0.5f),
        strokeWidth = 1.4f,
      )

      // Main 2-Way Woven Aramid/Kevlar Gold Woofer Cone
      val cx = size.width * 0.5f
      val cy = size.height * 0.61f
      val maxR = minOf(size.width * 0.31f, size.height * 0.29f)

      // Mounting ring + 4 corner driver screws
      drawCircle(Color(0xFF05080D), radius = maxR * 1.07f, center = Offset(cx, cy))
      drawCircle(
        brush = Brush.radialGradient(listOf(Color(0xFF475569), Color(0xFF1E293B)), Offset(cx - maxR * 0.2f, cy - maxR * 0.2f), maxR * 1.04f),
        radius = maxR * 1.03f,
        center = Offset(cx, cy),
      )
      for (i in 0 until 4) {
        val ang = (i * 90f + 45f) * (PI.toFloat() / 180f)
        drawCircle(
          color = Color(0xFFCBD5E1),
          radius = 1.6f,
          center = Offset(cx + cos(ang) * maxR * 0.94f, cy + sin(ang) * maxR * 0.94f),
        )
      }
      // 3D convex butyl surround
      drawCircle(Color(0xFF070A10), radius = maxR * 0.89f, center = Offset(cx, cy))
      drawCircle(
        brush = Brush.linearGradient(listOf(Color(0xFF525E70), Color(0xFF0F172A), Color(0xFF334155)), Offset(cx - maxR, cy - maxR), Offset(cx + maxR, cy + maxR)),
        radius = maxR * 0.82f,
        center = Offset(cx, cy),
        style = Stroke(width = maxR * 0.16f),
      )
      drawArc(
        color = Color.White.copy(alpha = 0.26f),
        startAngle = 195f,
        sweepAngle = 110f,
        useCenter = false,
        topLeft = Offset(cx - maxR * 0.83f, cy - maxR * 0.83f),
        size = Size(maxR * 1.66f, maxR * 1.66f),
        style = Stroke(width = 1.4f, cap = StrokeCap.Round),
      )

      val pumpPx = excursion * 1.9f
      val coneCx = cx - pumpPx * 0.35f
      val coneCy = cy - pumpPx * 0.55f
      val coneR = maxR * (0.72f + excursion * 0.09f)
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color(0xFFFBBF24), Color(0xFFD97706), Color(0xFF78350F), Color(0xFF291103)),
            center = Offset(coneCx - coneR * 0.18f, coneCy - coneR * 0.18f),
            radius = coneR * 1.05f,
          ),
        radius = coneR,
        center = Offset(coneCx, coneCy),
      )
      // Kevlar weave hash inside amber cone
      val kevlarClip = Path().apply { addOval(androidx.compose.ui.geometry.Rect(coneCx - coneR, coneCy - coneR, coneCx + coneR, coneCy + coneR)) }
      clipPath(kevlarClip) {
        val step = (coneR * 0.26f).coerceAtLeast(4f)
        var d = -coneR * 1.3f
        while (d <= coneR * 1.3f) {
          drawLine(
            color = Color(0xFF451A03).copy(alpha = 0.28f),
            start = Offset(coneCx + d - coneR, coneCy - coneR),
            end = Offset(coneCx + d + coneR, coneCy + coneR),
            strokeWidth = 0.9f,
          )
          drawLine(
            color = Color(0xFFFEF3C7).copy(alpha = 0.12f),
            start = Offset(coneCx + d + coneR, coneCy - coneR),
            end = Offset(coneCx + d - coneR, coneCy + coneR),
            strokeWidth = 0.9f,
          )
          d += step
        }
      }

      // Machined gunmetal bullet phase plug
      val capR = maxR * (0.26f + excursion * 0.035f)
      drawCircle(Color.Black.copy(alpha = 0.55f), radius = capR * 1.15f, center = Offset(coneCx + 1.2f, coneCy + 1.4f))
      drawCircle(
        brush = Brush.radialGradient(listOf(Color(0xFF94A3B8), Color(0xFF1E293B), Color(0xFF04070D)), Offset(coneCx - capR * 0.3f, coneCy - capR * 0.3f), capR),
        radius = capR,
        center = Offset(coneCx, coneCy),
      )
      drawCircle(
        color = Color(0xFFE2E8F0).copy(alpha = 0.45f),
        radius = capR * 0.28f,
        center = Offset(coneCx - capR * 0.2f, coneCy - capR * 0.2f),
      )
      if (excursion > 0.08f) {
        drawCircle(
          color = accent.copy(alpha = excursion * 0.6f),
          radius = coneR * 1.02f,
          center = Offset(coneCx, coneCy),
          style = Stroke(width = 1.9f + excursion * 2f),
        )
      }

      // Laminar flared front slot bass reflex port + recessed bi-amp LED
      val portW = size.width * 0.60f
      val portH = size.height * 0.082f
      val portX = (size.width - portW) * 0.5f
      val portY = size.height - portH - 5f
      drawRoundRect(
        color = Color(0xFF283548),
        topLeft = Offset(portX - 2f, portY - 1f),
        size = Size(portW + 4f, portH + 2f),
        cornerRadius = CornerRadius(portH * 0.55f, portH * 0.55f),
      )
      drawRoundRect(
        color = Color(0xFF030509),
        topLeft = Offset(portX, portY),
        size = Size(portW, portH),
        cornerRadius = CornerRadius(portH * 0.5f, portH * 0.5f),
      )
      drawCircle(Color(0xFF0F172A), radius = 4.2f, center = Offset(size.width - 12f, 12f))
      drawCircle(
        color = if (rms > 0.02f) SignalEmerald else Color(0xFF475569),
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
  val energy = ((rms * 1.25f + peak * 0.65f)).coerceIn(0f, 1f)

  Box(
    modifier =
      modifier
        .neuInset(cornerRadius = 11.dp, fillColor = Color(0xFF0F1622))
        .border(0.9.dp, Color(0xFF334155), RoundedCornerShape(11.dp)),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      // CNC Brushed Titanium Faceplate & Chamfered Perimeter
      drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF475569), Color(0xFF1E293B), Color(0xFF334155))),
        topLeft = Offset(5f, 5f),
        size = Size(size.width - 10f, size.height - 10f),
        cornerRadius = CornerRadius(8f, 8f),
        style = Stroke(width = 2.2f),
      )
      // 4 Countersunk Corner Hex Bolts
      for ((sx, sy) in listOf(
        Offset(13f, 13f),
        Offset(size.width - 13f, 13f),
        Offset(13f, size.height - 13f),
        Offset(size.width - 13f, size.height - 13f),
      )) {
        drawCircle(Color(0xFF05080E), radius = 3.6f, center = Offset(sx, sy))
        drawCircle(
          brush = Brush.radialGradient(listOf(Color(0xFFE2E8F0), Color(0xFF64748B)), Offset(sx - 0.8f, sy - 0.8f), 2.8f),
          radius = 2.8f,
          center = Offset(sx, sy),
        )
        drawCircle(Color(0xFF0F172A), radius = 1.1f, center = Offset(sx, sy))
      }

      // Exponential Dual-Step Horn Waveguide Throat
      val outerW = size.width * 0.72f
      val outerH = size.height * 0.72f
      val outerX = (size.width - outerW) * 0.5f
      val outerY = (size.height - outerH) * 0.5f
      drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF334155), Color(0xFF0F172A), Color(0xFF1E293B))),
        topLeft = Offset(outerX, outerY),
        size = Size(outerW, outerH),
        cornerRadius = CornerRadius(8f, 8f),
      )

      // Recessed Planar Magnetic / Ribbon Aperture Slot
      val apW = size.width * 0.54f
      val apH = size.height * 0.56f
      val apX = (size.width - apW) * 0.5f
      val apY = (size.height - apH) * 0.5f
      drawRoundRect(
        color = Color(0xFF04070D),
        topLeft = Offset(apX, apY),
        size = Size(apW, apH),
        cornerRadius = CornerRadius(5f, 5f),
      )
      // Vertical neodymium magnet pole bars
      for (xFrac in listOf(0.28f, 0.72f)) {
        val px = apX + apW * xFrac
        drawLine(
          color = Color(0xFF1E293B),
          start = Offset(px, apY + 2f),
          end = Offset(px, apY + apH - 2f),
          strokeWidth = 3.2f,
        )
      }
      // Corrugated Aluminum/Gold Ribbon Foil Slats glowing with HF energy
      val slatCount = 7
      for (i in 0 until slatCount) {
        val y = apY + apH * (0.14f + i * (0.72f / (slatCount - 1)))
        val shimmer = (0.35f + energy * 0.65f)
        drawLine(
          brush =
            Brush.horizontalGradient(
              colors = listOf(Color(0xFF64748B), accent.copy(alpha = shimmer), Color(0xFFF8FAFC), accent.copy(alpha = shimmer), Color(0xFF64748B)),
              startX = apX + 6f,
              endX = apX + apW - 6f,
            ),
          start = Offset(apX + 5f, y),
          end = Offset(apX + apW - 5f, y),
          strokeWidth = 1.9f + energy * 1.2f,
          cap = StrokeCap.Round,
        )
      }
    }
  }
}

@Composable
private fun SpeakerCabVisualCanvas(
  moduleId: String,
  telemetryFlow: StateFlow<AudioTelemetry>,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  val telemetry by telemetryFlow.collectAsStateWithLifecycle()
  val rms = telemetry.moduleLevels[moduleId] ?: 0f
  val peak = telemetry.modulePeaks[moduleId] ?: 0f
  val beat = telemetry.beatPulse
  val excursion = ((rms * 0.72f + peak * 0.78f + beat * 0.35f) * 1.1f).coerceIn(0f, 1f)

  Box(
    modifier =
      modifier
        .neuInset(cornerRadius = 11.dp, fillColor = Color(0xFF12151C))
        .border(1.dp, Color(0xFF334155), RoundedCornerShape(11.dp)),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      // Classic cream/ivory cabinet piping trim
      drawRoundRect(
        color = Color(0xFFE5DEC9).copy(alpha = 0.72f),
        topLeft = Offset(4f, 4f),
        size = Size(size.width - 8f, size.height - 8f),
        cornerRadius = CornerRadius(8f, 8f),
        style = Stroke(width = 1.6f),
      )

      // Dark woven grille cloth well
      val gX = 7f
      val gY = 7f
      val gW = size.width - 14f
      val gH = size.height - 14f
      drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF202531), Color(0xFF11141C))),
        topLeft = Offset(gX, gY),
        size = Size(gW, gH),
        cornerRadius = CornerRadius(6f, 6f),
      )

      // 4x12 Celestion driver cones dimly visible behind grille cloth
      val drvR = minOf(gW * 0.21f, gH * 0.22f)
      val centers =
        listOf(
          Offset(gX + gW * 0.30f, gY + gH * 0.30f),
          Offset(gX + gW * 0.70f, gY + gH * 0.30f),
          Offset(gX + gW * 0.30f, gY + gH * 0.73f),
          Offset(gX + gW * 0.70f, gY + gH * 0.73f),
        )
      for (c in centers) {
        drawCircle(
          brush = Brush.radialGradient(listOf(Color(0xFF334155), Color(0xFF0A0D14)), c, drvR * (1f + excursion * 0.08f)),
          radius = drvR * (0.94f + excursion * 0.07f),
          center = c,
        )
        drawCircle(
          color = Color(0xFF05070B),
          radius = drvR * 0.34f,
          center = c,
        )
        if (excursion > 0.08f) {
          drawCircle(
            color = accent.copy(alpha = excursion * 0.38f),
            radius = drvR * 0.90f,
            center = c,
            style = Stroke(width = 1.3f),
          )
        }
      }

      // Basketweave grille crosshatch lines across the front
      val gridStep = 4.5f
      var x = gX + gridStep
      while (x < gX + gW) {
        drawLine(Color.Black.copy(alpha = 0.28f), Offset(x, gY), Offset(x, gY + gH), strokeWidth = 0.8f)
        x += gridStep
      }
      var y = gY + gridStep
      while (y < gY + gH) {
        drawLine(Color.Black.copy(alpha = 0.28f), Offset(gX, y), Offset(gX + gW, y), strokeWidth = 0.8f)
        y += gridStep
      }

      // Top-center brushed gold nameplate badge + slant cabinet fold line
      drawLine(Color.White.copy(alpha = 0.12f), Offset(gX + 2f, gY + gH * 0.49f), Offset(gX + gW - 2f, gY + gH * 0.49f), strokeWidth = 1f)
      val badgeW = gW * 0.34f
      val badgeH = 6.5f
      drawRoundRect(
        brush = Brush.horizontalGradient(listOf(Color(0xFFD97706), Color(0xFFFDE68A), Color(0xFFB45309))),
        topLeft = Offset((size.width - badgeW) * 0.5f, gY + 3f),
        size = Size(badgeW, badgeH),
        cornerRadius = CornerRadius(2f, 2f),
      )

      // 4 Riveted Brushed-Steel Corner Protectors
      val cSize = 7f
      for ((cx0, cy0) in listOf(
        Offset(2.5f, 2.5f),
        Offset(size.width - cSize - 2.5f, 2.5f),
        Offset(2.5f, size.height - cSize - 2.5f),
        Offset(size.width - cSize - 2.5f, size.height - cSize - 2.5f),
      )) {
        drawRoundRect(
          brush = Brush.linearGradient(listOf(Color(0xFF94A3B8), Color(0xFF334155))),
          topLeft = Offset(cx0, cy0),
          size = Size(cSize, cSize),
          cornerRadius = CornerRadius(2f, 2f),
        )
      }
    }
  }
}

@Composable
private fun AudioFileCardTimelineWell(
  module: SynthModule,
  telemetryFlow: StateFlow<AudioTelemetry>,
  accent: Color,
  isDecoding: Boolean,
  onToggleFilePlaying: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val telemetry by telemetryFlow.collectAsStateWithLifecycle()
  val durSec = (telemetry.fileDurationsSec[module.id] ?: module.params.fileDurationSec).coerceAtLeast(0f)
  val hasAudio = durSec > 0.01f
  val posSec = if (hasAudio) (telemetry.filePositionsSec[module.id] ?: 0f).coerceIn(0f, durSec) else 0f
  val frac = if (hasAudio) (posSec / durSec).coerceIn(0f, 1f) else 0f
  val isPlaying = module.params.filePlaying

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      modifier
        .neuInset(cornerRadius = 10.dp, fillColor = Color(0xFF101722))
        .border(
          width = 0.9.dp,
          color = (if (isDecoding) SignalAmber else accent).copy(alpha = 0.36f),
          shape = RoundedCornerShape(10.dp),
        )
        .padding(end = 8.dp),
  ) {
    IconButton(
      onClick = { onToggleFilePlaying(!isPlaying) },
      enabled = hasAudio && !isDecoding,
      modifier = Modifier.size(48.dp).testTag("card_audio_play_pause_${module.id}"),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(
              when {
                !hasAudio || isDecoding -> Color(0xFF334155)
                isPlaying -> SignalAmber
                else -> SignalEmerald
              }
            ),
      ) {
        Icon(
          imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
          contentDescription = if (isPlaying) "Pause Audio" else "Play Audio",
          tint = Color.White,
          modifier = Modifier.size(18.dp),
        )
      }
    }
    Spacer(Modifier.width(2.dp))
    Column(
      verticalArrangement = Arrangement.spacedBy(3.dp),
      modifier = Modifier.weight(1f),
    ) {
      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text =
            when {
              isDecoding -> "DECODING..."
              hasAudio -> formatCardMmSs(posSec)
              else -> "00:00"
            },
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
          color = if (isDecoding) SignalAmber else Color(0xFFE2E8F0),
          maxLines = 1,
        )
        Text(
          text =
            when {
              isDecoding -> ""
              hasAudio -> formatCardMmSs(durSec)
              else -> "NO FILE"
            },
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
          color = Color(0xFF94A3B8),
          maxLines = 1,
        )
      }
      Canvas(modifier = Modifier.fillMaxWidth().height(7.dp)) {
        val barH = 4.5f
        val barY = (size.height - barH) * 0.5f
        drawRoundRect(
          color = LabSurfaceBorder.copy(alpha = 0.25f),
          topLeft = Offset(0f, barY),
          size = Size(size.width, barH),
          cornerRadius = CornerRadius(barH * 0.5f, barH * 0.5f),
        )
        if (hasAudio && frac > 0.001f) {
          val fillW = (size.width * frac).coerceIn(barH, size.width)
          drawRoundRect(
            brush = Brush.horizontalGradient(listOf(accent, if (isPlaying) SignalEmerald else PhosphorCyan)),
            topLeft = Offset(0f, barY),
            size = Size(fillW, barH),
            cornerRadius = CornerRadius(barH * 0.5f, barH * 0.5f),
          )
          drawCircle(
            color = Color.White,
            radius = 3.2f,
            center = Offset(fillW.coerceIn(3.5f, size.width - 3.5f), size.height * 0.5f),
          )
        }
      }
    }
  }
}

private fun formatCardMmSs(seconds: Float): String {
  val total = seconds.coerceAtLeast(0f).toInt()
  val mins = total / 60
  val secs = total % 60
  return "%02d:%02d".format(mins, secs)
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
