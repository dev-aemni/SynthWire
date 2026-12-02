package com.example.audio

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalBlue
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalMagenta
import com.example.ui.theme.SignalViolet
import kotlin.math.max

object CircuitGeometry {
  const val NODE_WIDTH_DP = 176f
  const val HEADER_HEIGHT_DP = 36f
  const val SUMMARY_HEIGHT_DP = 28f
  const val PORT_ROW_HEIGHT_DP = 28f
  const val BOTTOM_PAD_DP = 10f

  fun nodeHeightDp(module: SynthModule): Float {
    val inputs = module.ports.count { it.direction == PortDirection.INPUT }
    val outputs = module.ports.count { it.direction == PortDirection.OUTPUT }
    val rows = max(1, max(inputs, outputs))
    return HEADER_HEIGHT_DP + SUMMARY_HEIGHT_DP + rows * PORT_ROW_HEIGHT_DP + BOTTOM_PAD_DP
  }

  fun portLocalOffsetDp(module: SynthModule, portId: String): Offset? {
    val port = module.ports.find { it.id == portId } ?: return null
    val sameSide = module.ports.filter { it.direction == port.direction }
    val index = sameSide.indexOfFirst { it.id == portId }
    if (index < 0) return null
    val x = if (port.direction == PortDirection.INPUT) 0f else NODE_WIDTH_DP
    val y = HEADER_HEIGHT_DP + SUMMARY_HEIGHT_DP + index * PORT_ROW_HEIGHT_DP + PORT_ROW_HEIGHT_DP * 0.5f
    return Offset(x, y)
  }

  fun portWorldDp(module: SynthModule, portId: String): Offset? {
    val local = portLocalOffsetDp(module, portId) ?: return null
    return Offset(module.x + local.x, module.y + local.y)
  }

  fun worldDpToScreenPx(
    worldDp: Offset,
    panDpX: Float,
    panDpY: Float,
    zoom: Float,
    density: Float,
  ): Offset {
    return Offset(
      x = (worldDp.x * zoom + panDpX) * density,
      y = (worldDp.y * zoom + panDpY) * density,
    )
  }

  fun accentColorFor(type: ModuleType): Color =
    when (type) {
      ModuleType.AUDIO_IN -> SignalEmerald
      ModuleType.AUDIO_OUT -> SignalMagenta
      ModuleType.AUDIO_FILE -> SignalEmerald
      ModuleType.AC_GENERATOR -> PhosphorCyan
      ModuleType.OSCILLATOR -> PhosphorCyan
      ModuleType.LFO -> SignalAmber
      ModuleType.ENVELOPE -> SignalAmber
      ModuleType.RESISTOR -> SignalCoral
      ModuleType.CAPACITOR_NP -> SignalBlue
      ModuleType.CAPACITOR_POL -> SignalAmber
      ModuleType.INDUCTOR -> SignalViolet
      ModuleType.NPN_TRANSISTOR -> SignalViolet
      ModuleType.FILTER -> SignalViolet
      ModuleType.BASS -> SignalCoral
      ModuleType.TREBLE -> SignalBlue
      ModuleType.MIXER -> PhosphorCyan
      ModuleType.DELAY -> SignalViolet
    }
}

fun formatOhms(ohms: Float): String =
  if (ohms >= 1000f) "${"%.1f".format(ohms / 1000f)} kΩ" else "${ohms.toInt()} Ω"

fun formatCapacitance(uf: Float): String =
  when {
    uf < 0.1f -> "${(uf * 1000f).toInt()} nF"
    uf < 10f -> "${"%.2f".format(uf)} µF"
    else -> "${uf.toInt()} µF"
  }

fun formatModuleSummary(module: SynthModule): String {
  val p = module.params
  return when (module.type) {
    ModuleType.AUDIO_IN ->
      if (p.inputSource == InputSourceMode.AUDIO_FILE) {
        p.fileName.ifBlank { "Pick MP3/WAV" }
      } else {
        "${p.inputSource.label} • ${(p.inputGain * 100).toInt()}%"
      }
    ModuleType.AUDIO_OUT -> if (p.muted) "MUTED" else "VOL ${(p.masterGain * 100).toInt()}%"
    ModuleType.AUDIO_FILE ->
      if (p.fileName.isBlank()) "Load MP3 / WAV"
      else "${p.fileName.take(12)} • ${"%.1f".format(p.fileSpeed)}x"
    ModuleType.AC_GENERATOR ->
      "AC ${p.waveform.label} • ${if (p.frequencyHz >= 1000f) "${"%.1f".format(p.frequencyHz / 1000f)}k" else "${p.frequencyHz.toInt()}"}Hz"
    ModuleType.OSCILLATOR -> "${p.waveform.label} • ${p.frequencyHz.toInt()} Hz"
    ModuleType.LFO -> "${p.waveform.label} • ${"%.1f".format(p.frequencyHz)} Hz"
    ModuleType.ENVELOPE ->
      "A:${(p.attackSec * 1000).toInt()} D:${(p.decaySec * 1000).toInt()}ms"
    ModuleType.RESISTOR -> formatOhms(p.resistanceOhms)
    ModuleType.CAPACITOR_NP ->
      "${formatCapacitance(p.capacitanceUf)} • ${if (p.capMode == PassiveFilterMode.SERIES_HPF) "HPF" else "LPF"}"
    ModuleType.CAPACITOR_POL ->
      "${formatCapacitance(p.capacitanceUf)} • ${if (p.capPolarityForward) "+ → -" else "- → +"}"
    ModuleType.INDUCTOR ->
      "${p.inductanceMh.toInt()} mH • ${if (p.inductorSeriesLpf) "Choke" else "Shunt"}"
    ModuleType.NPN_TRANSISTOR ->
      "β=${p.transistorBeta.toInt()} • Vb=${"%.2f".format(p.baseBias)}V"
    ModuleType.FILTER -> "${p.filterMode.label} • ${p.cutoffHz.toInt()}Hz Q:${"%.1f".format(p.resonance)}"
    ModuleType.BASS -> "${if (p.eqGainDb >= 0) "+" else ""}${"%.1f".format(p.eqGainDb)} dB @ ${p.eqFreqHz.toInt()}Hz"
    ModuleType.TREBLE -> "${if (p.eqGainDb >= 0) "+" else ""}${"%.1f".format(p.eqGainDb)} dB @ ${"%.1f".format(p.eqFreqHz / 1000f)}k"
    ModuleType.MIXER -> "A:${(p.gainA * 100).toInt()}% B:${(p.gainB * 100).toInt()}%"
    ModuleType.DELAY -> "${p.delayMs.toInt()}ms • FB ${(p.delayFeedback * 100).toInt()}%"
  }
}
