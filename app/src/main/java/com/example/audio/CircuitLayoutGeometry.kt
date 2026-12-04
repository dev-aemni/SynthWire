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
import kotlin.math.roundToInt

object CircuitGeometry {
  const val NODE_WIDTH_DP = 176f
  const val AMP_WIDTH_DP = 204f
  const val HEADER_HEIGHT_DP = 34f
  const val SUMMARY_HEIGHT_DP = 26f
  const val PORT_ROW_HEIGHT_DP = 27f
  const val BOTTOM_PAD_DP = 10f

  fun isGlassModule(type: ModuleType): Boolean =
    when (type) {
      ModuleType.STEREO_DIVIDER,
      ModuleType.SMOOTHER,
      ModuleType.HARMONIC_EXCITER,
      ModuleType.SHIMMER_VERB,
      ModuleType.VISUALIZER -> true
      else -> false
    }

  fun nodeWidthDp(module: SynthModule): Float =
    when (module.type) {
      ModuleType.AMPLIFIER_MACHINE,
      ModuleType.CUSTOM_AMP,
      ModuleType.SUBWOOFER,
      ModuleType.STUDIO_MONITOR,
      ModuleType.STEREO_DIVIDER -> AMP_WIDTH_DP
      else -> NODE_WIDTH_DP
    }

  fun visualCanvasHeightDp(module: SynthModule): Float =
    when (module.type) {
      ModuleType.WOOFER -> 102f
      ModuleType.SUBWOOFER -> 122f
      ModuleType.STUDIO_MONITOR -> 118f
      ModuleType.TWEETER_RIBBON -> 78f
      ModuleType.AUDIO_OUT -> 78f
      ModuleType.STEREO_DIVIDER -> 68f
      ModuleType.SMOOTHER -> 64f
      ModuleType.AMPLIFIER_MACHINE -> 64f
      ModuleType.CLASS_A_AMP,
      ModuleType.CLASS_D_AMP,
      ModuleType.FUZZ_AMP,
      ModuleType.BRIDGE_AMP,
      ModuleType.CUSTOM_AMP -> 58f
      ModuleType.GRAPHIC_EQ -> 58f
      ModuleType.HARMONIC_EXCITER,
      ModuleType.SHIMMER_VERB,
      ModuleType.POTENTIOMETER,
      ModuleType.VOLUME_CONTROL,
      ModuleType.REVERB,
      ModuleType.COMPRESSOR,
      ModuleType.CHORUS_PHASER,
      ModuleType.TREMOLO,
      ModuleType.KICK_DRUM -> 54f
      ModuleType.LIMITER -> 48f
      ModuleType.VISUALIZER ->
        if (module.params.visualizerStyle == VisualizerStyle.LED_5_VERT) {
          val count = module.params.visualizerLedCount.coerceIn(3, 30)
          (88f + (count - 5).coerceAtLeast(0) * 5.0f).coerceAtMost(218f)
        } else {
          68f
        }
      ModuleType.SPEAKER_CAB -> 84f
      ModuleType.AUDIO_FILE -> 52f
      ModuleType.AUDIO_IN ->
        if (module.params.inputSource == InputSourceMode.AUDIO_FILE) 52f else 0f
      ModuleType.LED_DIODE, ModuleType.SWITCH_SPDT -> 32f
      else -> 0f
    }

  fun nodeHeightDp(module: SynthModule): Float {
    val ports = module.ports
    val inputs = ports.count { it.direction == PortDirection.INPUT }
    val outputs = ports.count { it.direction == PortDirection.OUTPUT }
    val rows = max(1, max(inputs, outputs))
    return HEADER_HEIGHT_DP + SUMMARY_HEIGHT_DP + visualCanvasHeightDp(module) + rows * PORT_ROW_HEIGHT_DP + BOTTOM_PAD_DP
  }

  fun portLocalOffsetDp(module: SynthModule, portId: String): Offset? {
    val ports = module.ports
    val port = ports.find { it.id == portId } ?: return null
    val sameSide = ports.filter { it.direction == port.direction }
    val index = sameSide.indexOfFirst { it.id == portId }
    if (index < 0) return null
    val x = if (port.direction == PortDirection.INPUT) 0f else nodeWidthDp(module)
    val y =
      HEADER_HEIGHT_DP +
        SUMMARY_HEIGHT_DP +
        visualCanvasHeightDp(module) +
        index * PORT_ROW_HEIGHT_DP +
        PORT_ROW_HEIGHT_DP * 0.5f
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

  fun accentColorFor(module: SynthModule): Color {
    if (module.type == ModuleType.CUSTOM_AMP) {
      val customArgb = module.params.customAmpDef?.accentArgb
      if (customArgb != null && customArgb != 0L) {
        return Color(customArgb.toInt())
      }
    }
    if (module.type == ModuleType.LED_DIODE) {
      return when (module.params.ledColor) {
        LedColorChoice.EMERALD -> SignalEmerald
        LedColorChoice.AMBER -> SignalAmber
        LedColorChoice.CYAN -> PhosphorCyan
        LedColorChoice.CRIMSON -> SignalMagenta
      }
    }
    return accentColorFor(module.type)
  }

  fun accentColorFor(type: ModuleType): Color =
    when (type) {
      ModuleType.AUDIO_IN -> SignalEmerald
      ModuleType.AUDIO_OUT -> SignalMagenta
      ModuleType.AMPLIFIER_MACHINE -> Color(0xFFB45309) // Brushed Copper-Gold
      ModuleType.CLASS_A_AMP -> Color(0xFFC2410C)       // Warm Vacuum Glow
      ModuleType.CLASS_D_AMP -> Color(0xFF0284C7)       // Cool Switching Blue
      ModuleType.FUZZ_AMP -> Color(0xFFBE123C)          // Crimson Stack
      ModuleType.BRIDGE_AMP -> Color(0xFF0F766E)        // Balanced Teal
      ModuleType.OPAMP -> Color(0xFF1D4ED8)             // Precision IC Blue
      ModuleType.CUSTOM_AMP -> Color(0xFF4338CA)        // SubCircuit Indigo
      ModuleType.PITCH_SHIFTER -> Color(0xFF7C3AED)     // Violet Pitch
      ModuleType.WOOFER -> Color(0xFF334155)            // Acoustic Slate
      ModuleType.SUBWOOFER -> Color(0xFF1E293B)         // Deep Bass Charcoal
      ModuleType.VISUALIZER -> Color(0xFF0EA5E9)        // Prism Telemetry Blue
      ModuleType.SIGNAL_SPLITTER -> Color(0xFF0D9488)   // Splitter Jade
      ModuleType.AUDIO_FILE -> Color(0xFF0F766E)
      ModuleType.KICK_DRUM -> Color(0xFFEA580C)
      ModuleType.AC_GENERATOR -> Color(0xFF0284C7)
      ModuleType.OSCILLATOR -> PhosphorCyan
      ModuleType.LFO -> SignalAmber
      ModuleType.ENVELOPE -> Color(0xFFCA8A04)
      ModuleType.PREAMP -> Color(0xFFDC2626)
      ModuleType.POTENTIOMETER -> Color(0xFF15803D)
      ModuleType.RESISTOR -> SignalCoral
      ModuleType.CAPACITOR_NP -> SignalBlue
      ModuleType.CAPACITOR_POL -> SignalAmber
      ModuleType.INDUCTOR -> Color(0xFF7E22CE)
      ModuleType.NPN_TRANSISTOR -> SignalViolet
      ModuleType.DIODE_CLIPPER -> Color(0xFFD97706)
      ModuleType.ZENER_DIODE -> Color(0xFFB91C1C)
      ModuleType.LED_DIODE -> SignalEmerald
      ModuleType.SWITCH_SPDT -> Color(0xFF0F766E)
      ModuleType.TRANSFORMER -> Color(0xFF0369A1)
      ModuleType.SPEAKER_CAB -> Color(0xFF4F46E5)
      ModuleType.FILTER -> SignalViolet
      ModuleType.BASS -> SignalCoral
      ModuleType.TREBLE -> SignalBlue
      ModuleType.MIXER -> Color(0xFF0891B2)
      ModuleType.DELAY -> Color(0xFF6D28D9)
      ModuleType.REVERB -> Color(0xFF6366F1)
      ModuleType.VOLUME_CONTROL -> Color(0xFF0284C7)
      ModuleType.BITCRUSHER -> Color(0xFFE11D48)
      ModuleType.NOISE_GATE -> Color(0xFF475569)
      ModuleType.COMPRESSOR -> Color(0xFF0EA5E9)
      ModuleType.CHORUS_PHASER -> Color(0xFF9333EA)
      ModuleType.GRAPHIC_EQ -> Color(0xFF059669)
      ModuleType.LIMITER -> Color(0xFFE11D48)
      ModuleType.TREMOLO -> Color(0xFFD97706)
      ModuleType.STEREO_DIVIDER -> Color(0xFF0284C7)   // Stereo Cyan-Blue
      ModuleType.SMOOTHER -> Color(0xFF14B8A6)         // Glass Vocal Teal
      ModuleType.HARMONIC_EXCITER -> Color(0xFFD946EF) // Harmonic Prism Magenta
      ModuleType.SHIMMER_VERB -> Color(0xFF6366F1)     // Celestial Indigo
      ModuleType.STUDIO_MONITOR -> Color(0xFF334155)   // Studio Slate
      ModuleType.TWEETER_RIBBON -> Color(0xFF0EA5E9)   // Ribbon Titanium
    }

  fun cardSurfaceColorFor(module: SynthModule, selected: Boolean): Color {
    if (module.type == ModuleType.CUSTOM_AMP) {
      val accent = accentColorFor(module)
      val base =
        Color(
          red = 0.90f + accent.red * 0.08f,
          green = 0.91f + accent.green * 0.08f,
          blue = 0.93f + accent.blue * 0.07f,
        )
      return if (selected) blendHighlight(base) else base
    }
    return cardSurfaceColorFor(module.type, selected)
  }

  /** Soft pastel-tinted faceplate colors on Soft White Neumorphism so modules pop distinctively */
  fun cardSurfaceColorFor(type: ModuleType, selected: Boolean): Color {
    val base =
      when (type) {
        ModuleType.AUDIO_IN, ModuleType.LED_DIODE, ModuleType.GRAPHIC_EQ -> Color(0xFFE7F5EE)
        ModuleType.AUDIO_OUT, ModuleType.BITCRUSHER, ModuleType.LIMITER -> Color(0xFFFBEAF0)
        ModuleType.AMPLIFIER_MACHINE -> Color(0xFFF6EFE2)
        ModuleType.CLASS_A_AMP -> Color(0xFFFBEDE6)
        ModuleType.CLASS_D_AMP, ModuleType.VISUALIZER, ModuleType.COMPRESSOR -> Color(0xFFE6F3FA)
        ModuleType.FUZZ_AMP, ModuleType.ZENER_DIODE -> Color(0xFFFCE9EE)
        ModuleType.BRIDGE_AMP, ModuleType.SWITCH_SPDT -> Color(0xFFE6F4F1)
        ModuleType.OPAMP, ModuleType.CUSTOM_AMP -> Color(0xFFECEEFB)
        ModuleType.PITCH_SHIFTER, ModuleType.CHORUS_PHASER -> Color(0xFFF2ECFA)
        ModuleType.WOOFER, ModuleType.SUBWOOFER, ModuleType.NOISE_GATE -> Color(0xFFEAEFF5)
        ModuleType.SIGNAL_SPLITTER -> Color(0xFFE7F5F3)
        ModuleType.AUDIO_FILE -> Color(0xFFE6F4F2)
        ModuleType.KICK_DRUM -> Color(0xFFFDF0E6)
        ModuleType.AC_GENERATOR, ModuleType.OSCILLATOR -> Color(0xFFE6F3F8)
        ModuleType.LFO, ModuleType.ENVELOPE, ModuleType.TREMOLO -> Color(0xFFFAF3E4)
        ModuleType.PREAMP -> Color(0xFFFAECEA)
        ModuleType.POTENTIOMETER -> Color(0xFFEAF4EC)
        ModuleType.RESISTOR, ModuleType.BASS -> Color(0xFFFBF0E8)
        ModuleType.CAPACITOR_NP, ModuleType.TREBLE, ModuleType.TRANSFORMER -> Color(0xFFEAF1FA)
        ModuleType.CAPACITOR_POL, ModuleType.DIODE_CLIPPER -> Color(0xFFFCF2E4)
        ModuleType.INDUCTOR, ModuleType.NPN_TRANSISTOR, ModuleType.FILTER, ModuleType.DELAY, ModuleType.REVERB -> Color(0xFFF1ECF9)
        ModuleType.SPEAKER_CAB -> Color(0xFFECEEFB)
        ModuleType.MIXER, ModuleType.VOLUME_CONTROL -> Color(0xFFE8F4F6)
        ModuleType.STEREO_DIVIDER, ModuleType.TWEETER_RIBBON -> Color(0xFFE5F3FB)
        ModuleType.SMOOTHER -> Color(0xFFE3F7F4)
        ModuleType.HARMONIC_EXCITER -> Color(0xFFF9EAFD)
        ModuleType.SHIMMER_VERB -> Color(0xFFEBEBFF)
        ModuleType.STUDIO_MONITOR -> Color(0xFFE9EEF4)
      }
    return if (selected) blendHighlight(base) else base
  }

  private fun blendHighlight(base: Color): Color =
    Color(
      red = (base.red * 0.6f + 0.4f).coerceAtMost(1f),
      green = (base.green * 0.6f + 0.4f).coerceAtMost(1f),
      blue = (base.blue * 0.6f + 0.4f).coerceAtMost(1f),
    )
}

fun formatOhms(ohms: Float): String =
  if (ohms >= 1000f) "${"%.1f".format(ohms / 1000f)} kΩ" else "${ohms.toInt()} Ω"

fun formatCapacitance(uf: Float): String =
  when {
    uf < 0.1f -> "${(uf * 1000f).toInt()} nF"
    uf < 10f -> "${"%.2f".format(uf)} µF"
    else -> "${uf.toInt()} µF"
  }

fun formatFrequencyHz(hz: Float): String =
  when {
    hz >= 1_000_000f -> "${"%.2f".format(hz / 1_000_000f)} MHz"
    hz >= 10_000f -> "${"%.1f".format(hz / 1_000f)} kHz"
    hz >= 1_000f -> "${"%.2f".format(hz / 1_000f)} kHz"
    hz < 10f -> "${"%.1f".format(hz)} Hz"
    else -> "${hz.toInt()} Hz"
  }

fun formatTimeMmSs(seconds: Float): String {
  val total = seconds.coerceAtLeast(0f).roundToInt()
  val mins = total / 60
  val secs = total % 60
  return "%02d:%02d".format(mins, secs)
}

fun formatModuleSummary(module: SynthModule): String {
  val p = module.params
  return when (module.type) {
    ModuleType.AUDIO_IN ->
      if (p.inputSource == InputSourceMode.AUDIO_FILE) {
        p.fileName.ifBlank { "Pick Sample / MP3" }
      } else {
        "${p.inputSource.label} • ${(p.inputGain * 100).toInt()}%"
      }
    ModuleType.AUDIO_OUT ->
      when {
        p.muted -> "MUTED"
        p.reverbMix > 0.02f -> "VOL ${(p.masterGain * 100).toInt()}% • REV ${(p.reverbMix * 100).toInt()}%"
        else -> "VOL ${(p.masterGain * 100).toInt()}%"
      }
    ModuleType.AMPLIFIER_MACHINE -> {
      val st = p.ampPitchSemitones.roundToInt()
      val pitchStr = if (st > 0) "+${st}st" else "${st}st"
      "${p.ampVoicing.label} • $pitchStr ${"%.1f".format(p.ampSpeed)}x"
    }
    ModuleType.CLASS_A_AMP -> "Class-A • ${"%.1f".format(p.preampGain)}x Sag ${(p.classASag * 100).toInt()}%"
    ModuleType.CLASS_D_AMP -> "Class-D • B:${p.ampBassDb.toInt()} T:${p.ampTrebleDb.toInt()} ${(p.ampMasterVol * 100).toInt()}%"
    ModuleType.FUZZ_AMP -> "Fuzz ${"%.1f".format(p.driveGain)}x • Bite ${(p.fuzzBite * 100).toInt()}%"
    ModuleType.BRIDGE_AMP -> "BTL ${"%.1f".format(p.preampGain)}x • Vol ${(p.ampMasterVol * 100).toInt()}%"
    ModuleType.OPAMP -> "${if (p.opAmpInverting) "Inv" else "Diff"} • ${"%.1f".format(p.preampGain)}x"
    ModuleType.CUSTOM_AMP -> {
      val stages = p.customAmpDef?.internalModules?.size ?: 0
      "${stages} stg • ${(p.ampMasterVol * 100).toInt()}% Drv ${"%.1f".format(p.driveGain)}x"
    }
    ModuleType.PITCH_SHIFTER -> {
      val st = p.pitchSemitones.roundToInt()
      val s = if (st > 0) "+${st}st" else "${st}st"
      "$s (${p.pitchCents.toInt()}ct) • Mix ${(p.pitchMix * 100).toInt()}%"
    }
    ModuleType.WOOFER -> "${p.wooferInches}\" Driver • Res ${p.cabResonanceHz.toInt()}Hz"
    ModuleType.SUBWOOFER -> "${p.wooferInches}\" Sub • ${p.subTuningHz.toInt()}Hz +${p.ampBassDb.toInt()}dB"
    ModuleType.VISUALIZER ->
      "${p.visualizerStyle.label} (${p.visualizerLedCount.coerceIn(3, 30)}L) • ${"%.1f".format(p.visualizerSensitivity)}x"
    ModuleType.SIGNAL_SPLITTER ->
      when (p.splitterMode) {
        SplitterMode.PARALLEL -> "1→2 • ${(p.splitGain1 * 100).toInt()}% / ${(p.splitGain2 * 100).toInt()}%"
        SplitterMode.DIVIDER -> "R-Div • ${(p.splitDividerRatio * 100).toInt()}% : ${((1f - p.splitDividerRatio) * 100).toInt()}%"
        SplitterMode.CROSSOVER -> "Xover @ ${p.splitCrossoverHz.toInt()} Hz"
        SplitterMode.PHASE_SPLIT -> "Phase +Out / -Out"
      }
    ModuleType.AUDIO_FILE ->
      if (p.fileName.isBlank()) "Pick MP3 / Sample"
      else "${p.fileName.take(12)} • ${"%.1f".format(p.fileSpeed)}x"
    ModuleType.KICK_DRUM ->
      if (p.kickAutoPulse) "${p.kickFreqHz.toInt()}Hz • ${p.kickBpm.toInt()} BPM"
      else "Single Kick • ${p.kickFreqHz.toInt()} Hz"
    ModuleType.AC_GENERATOR -> "AC ${p.waveform.label} • ${formatFrequencyHz(p.frequencyHz)}"
    ModuleType.OSCILLATOR -> "${p.waveform.label} • ${formatFrequencyHz(p.frequencyHz)}"
    ModuleType.LFO -> "${p.waveform.label} • ${"%.1f".format(p.frequencyHz)} Hz"
    ModuleType.ENVELOPE ->
      "A:${(p.attackSec * 1000).toInt()} D:${(p.decaySec * 1000).toInt()}ms"
    ModuleType.PREAMP -> "Gain ${"%.1f".format(p.preampGain)}x • Warm ${(p.preampWarmth * 100).toInt()}%"
    ModuleType.POTENTIOMETER -> "3-Pin • ${(p.potPosition * 100).toInt()}% Taper"
    ModuleType.RESISTOR -> formatOhms(p.resistanceOhms)
    ModuleType.CAPACITOR_NP ->
      "${formatCapacitance(p.capacitanceUf)} • ${if (p.capMode == PassiveFilterMode.SERIES_HPF) "HPF" else "LPF"}"
    ModuleType.CAPACITOR_POL ->
      "${formatCapacitance(p.capacitanceUf)} • ${if (p.capPolarityForward) "+ → -" else "- → +"}"
    ModuleType.INDUCTOR ->
      "${p.inductanceMh.toInt()} mH • ${if (p.inductorSeriesLpf) "Choke" else "Shunt"}"
    ModuleType.NPN_TRANSISTOR ->
      "β=${p.transistorBeta.toInt()} • Vb=${"%.2f".format(p.baseBias)}V"
    ModuleType.DIODE_CLIPPER -> "${p.diodeType.label.substringBefore(" ")} • ${"%.1f".format(p.driveGain)}x"
    ModuleType.ZENER_DIODE -> "Vz=${"%.2f".format(p.zenerThreshold)}V • ${"%.1f".format(p.driveGain)}x"
    ModuleType.LED_DIODE -> "${p.ledColor.label} LED • ${"%.1f".format(p.driveGain)}x"
    ModuleType.SWITCH_SPDT -> "Switch: ${p.switchMode.label}"
    ModuleType.TRANSFORMER -> "1:${"%.1f".format(p.transformerRatio)} Step-Up"
    ModuleType.SPEAKER_CAB -> "${p.cabResonanceHz.toInt()}Hz–${"%.1f".format(p.cabBrightness / 1000f)}k"
    ModuleType.FILTER -> "${p.filterMode.label} • ${p.cutoffHz.toInt()}Hz Q:${"%.1f".format(p.resonance)}"
    ModuleType.BASS -> "${if (p.eqGainDb >= 0) "+" else ""}${"%.1f".format(p.eqGainDb)} dB @ ${p.eqFreqHz.toInt()}Hz"
    ModuleType.TREBLE -> "${if (p.eqGainDb >= 0) "+" else ""}${"%.1f".format(p.eqGainDb)} dB @ ${"%.1f".format(p.eqFreqHz / 1000f)}k"
    ModuleType.MIXER -> "${p.mixerChannels}ch Mix • ${(p.ampMasterVol * 100).toInt()}%"
    ModuleType.DELAY -> "${p.delayMs.toInt()}ms • FB ${(p.delayFeedback * 100).toInt()}%"
    ModuleType.REVERB -> "Size ${(p.reverbSize * 100).toInt()}% • Mix ${(p.reverbMix * 100).toInt()}%"
    ModuleType.VOLUME_CONTROL ->
      if (p.volumeMuted) "IN → [MUTE] → OUT" else "IN → [${(p.volumeGain * 100).toInt()}%] → OUT"
    ModuleType.BITCRUSHER -> "${p.bitDepth}-bit • ${44 / p.downsampleFactor.coerceAtLeast(1)}kHz"
    ModuleType.NOISE_GATE -> "Thresh ${(p.gateThreshold * 100).toInt()}%"
    ModuleType.COMPRESSOR -> "${p.compThresholdDb.toInt()}dB • ${"%.1f".format(p.compRatio)}:1 +${p.compMakeupDb.toInt()}dB"
    ModuleType.CHORUS_PHASER -> "${if (p.fxIsPhaser) "Phaser" else "Chorus"} • ${"%.1f".format(p.fxRateHz)}Hz ${(p.fxMix * 100).toInt()}%"
    ModuleType.GRAPHIC_EQ -> "${p.geq60Db.toInt()}/${p.geq250Db.toInt()}/${p.geq1kDb.toInt()}/${p.geq4kDb.toInt()}/${p.geq12kDb.toInt()} dB"
    ModuleType.LIMITER -> "Ceil ${p.limiterCeilingDb.toInt()}dB • +${p.limiterDriveDb.toInt()}dB"
    ModuleType.TREMOLO -> "${p.waveform.label} • ${"%.1f".format(p.fxRateHz)}Hz ${(p.fxDepth * 100).toInt()}%"
    ModuleType.STEREO_DIVIDER -> "L:${(p.stereoLeftGain * 100).toInt()}% R:${(p.stereoRightGain * 100).toInt()}% M:${(p.stereoMixBalance * 100).toInt()}%"
    ModuleType.SMOOTHER -> "Vocal ${(p.smootherStrength * 100).toInt()}% Keep"
    ModuleType.HARMONIC_EXCITER -> "Air ${(p.exciterAir * 100).toInt()}% • Sub ${(p.exciterSub * 100).toInt()}%"
    ModuleType.SHIMMER_VERB -> "Shimmer ${(p.shimmerMix * 100).toInt()}% • +${p.shimmerPitchSt.toInt()}st"
    ModuleType.STUDIO_MONITOR -> "2-Way • Hi ${if (p.monitorTweeterDb >= 0) "+" else ""}${"%.1f".format(p.monitorTweeterDb)} Sub ${if (p.monitorSubDb >= 0) "+" else ""}${"%.1f".format(p.monitorSubDb)}"
    ModuleType.TWEETER_RIBBON -> "Ribbon HF • Air ${if (p.monitorTweeterDb >= 0) "+" else ""}${"%.1f".format(p.monitorTweeterDb)}dB"
  }
}
