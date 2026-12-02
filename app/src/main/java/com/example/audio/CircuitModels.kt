package com.example.audio

import androidx.compose.runtime.Immutable

enum class ModuleType(
  val title: String,
  val shortTag: String,
  val category: ModuleCategory,
  val isSingleton: Boolean = false,
) {
  AUDIO_IN("Audio Input", "IN", ModuleCategory.IO, isSingleton = true),
  AUDIO_OUT("Audio Output", "OUT", ModuleCategory.IO, isSingleton = true),
  AUDIO_FILE("MP3/WAV Player", "FILE", ModuleCategory.SOURCE),
  AC_GENERATOR("AC Wave Gen", "AC", ModuleCategory.SOURCE),
  OSCILLATOR("Oscillator", "VCO", ModuleCategory.SOURCE),
  LFO("LFO", "LFO", ModuleCategory.MODULATION),
  ENVELOPE("Envelope Gen", "ADSR", ModuleCategory.MODULATION),
  RESISTOR("Resistor", "RES", ModuleCategory.PASSIVE),
  CAPACITOR_NP("Non-Pol Cap", "CAP", ModuleCategory.PASSIVE),
  CAPACITOR_POL("Polarized Cap", "ECAP", ModuleCategory.PASSIVE),
  INDUCTOR("Inductor", "IND", ModuleCategory.PASSIVE),
  NPN_TRANSISTOR("NPN Transistor", "NPN", ModuleCategory.PASSIVE),
  FILTER("Filter", "VCF", ModuleCategory.FILTER_EQ),
  BASS("Bass EQ", "BASS", ModuleCategory.FILTER_EQ),
  TREBLE("Treble EQ", "TREB", ModuleCategory.FILTER_EQ),
  MIXER("Mixer", "MIX", ModuleCategory.UTILITY),
  DELAY("Delay", "DLY", ModuleCategory.UTILITY),
}

enum class ModuleCategory {
  IO,
  SOURCE,
  PASSIVE,
  FILTER_EQ,
  MODULATION,
  UTILITY,
}

enum class PortDirection {
  INPUT,
  OUTPUT,
}

enum class PortSignalKind {
  AUDIO,
  CV,
}

@Immutable
data class PortDef(
  val id: String,
  val label: String,
  val direction: PortDirection,
  val kind: PortSignalKind,
)

enum class WaveformType(val label: String) {
  SINE("Sine"),
  SAW("Saw"),
  SQUARE("Square"),
  TRIANGLE("Tri"),
  PULSE("Pulse"),
}

enum class FilterMode(val label: String) {
  LOW_PASS("LPF"),
  HIGH_PASS("HPF"),
  BAND_PASS("BPF"),
}

enum class PassiveFilterMode(val label: String) {
  SERIES_HPF("Series (HPF)"),
  SHUNT_LPF("Shunt (LPF)"),
}

enum class InputSourceMode(val label: String) {
  MICROPHONE("Live Mic"),
  AUDIO_FILE("MP3/WAV"),
  PLUCK("Pluck"),
  NOISE("Noise"),
  DRONE("Sub Tone"),
}

@Immutable
data class ModuleParams(
  // Oscillator / LFO / AC Wave Gen
  val waveform: WaveformType = WaveformType.SAW,
  val frequencyHz: Float = 110f,
  val level: Float = 0.75f,
  val cvDepth: Float = 1.0f,
  val dcOffset: Float = 0f,
  val dutyCycle: Float = 0.5f,
  // Filter
  val filterMode: FilterMode = FilterMode.LOW_PASS,
  val cutoffHz: Float = 1400f,
  val resonance: Float = 2.4f,
  // Bass / Treble EQ
  val eqGainDb: Float = 6f,
  val eqFreqHz: Float = 110f,
  // Envelope ADSR (seconds / 0..1 sustain)
  val attackSec: Float = 0.02f,
  val decaySec: Float = 0.35f,
  val sustainLevel: Float = 0.45f,
  val releaseSec: Float = 0.45f,
  val gateHeld: Boolean = false,
  // Audio Input & MP3/WAV File Player
  val inputSource: InputSourceMode = InputSourceMode.PLUCK,
  val inputGain: Float = 0.9f,
  val fileName: String = "",
  val fileDurationSec: Float = 0f,
  val fileLoop: Boolean = true,
  val filePlaying: Boolean = true,
  val fileSpeed: Float = 1.0f,
  // Audio Output
  val masterGain: Float = 0.8f,
  val muted: Boolean = false,
  // Mixer
  val gainA: Float = 0.7f,
  val gainB: Float = 0.7f,
  // Delay
  val delayMs: Float = 260f,
  val delayFeedback: Float = 0.42f,
  val delayMix: Float = 0.35f,
  // Passive Electronic & Heavy Components
  val resistanceOhms: Float = 2200f,
  val capacitanceUf: Float = 2.2f,
  val capMode: PassiveFilterMode = PassiveFilterMode.SERIES_HPF,
  val capPolarityForward: Boolean = true,
  val inductanceMh: Float = 68f,
  val inductorSeriesLpf: Boolean = true,
  val transistorBeta: Float = 120f,
  val baseBias: Float = 0.72f,
  val driveGain: Float = 2.4f,
)

@Immutable
data class SynthModule(
  val id: String,
  val type: ModuleType,
  val x: Float,
  val y: Float,
  val params: ModuleParams = defaultParamsFor(type),
) {
  val ports: List<PortDef>
    get() = portsFor(type)
}

@Immutable
data class WireConnection(
  val id: String,
  val fromModuleId: String,
  val fromPortId: String,
  val toModuleId: String,
  val toPortId: String,
)

@Immutable
data class PresetPatch(
  val id: String,
  val name: String,
  val subtitle: String,
  val modules: List<SynthModule>,
  val wires: List<WireConnection>,
)

fun portsFor(type: ModuleType): List<PortDef> =
  when (type) {
    ModuleType.AUDIO_IN ->
      listOf(
        PortDef("out", "OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
        PortDef("gate", "GATE", PortDirection.OUTPUT, PortSignalKind.CV),
      )
    ModuleType.AUDIO_OUT ->
      listOf(
        PortDef("in", "IN", PortDirection.INPUT, PortSignalKind.AUDIO),
      )
    ModuleType.AUDIO_FILE ->
      listOf(
        PortDef("out", "OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
        PortDef("gate", "GATE", PortDirection.OUTPUT, PortSignalKind.CV),
      )
    ModuleType.AC_GENERATOR ->
      listOf(
        PortDef("fm", "HZ CV", PortDirection.INPUT, PortSignalKind.CV),
        PortDef("out", "AC OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.OSCILLATOR ->
      listOf(
        PortDef("fm", "FM CV", PortDirection.INPUT, PortSignalKind.CV),
        PortDef("out", "OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.LFO ->
      listOf(
        PortDef("cv", "CV OUT", PortDirection.OUTPUT, PortSignalKind.CV),
      )
    ModuleType.ENVELOPE ->
      listOf(
        PortDef("in", "AUD IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("gate", "GATE", PortDirection.INPUT, PortSignalKind.CV),
        PortDef("out", "OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
        PortDef("env", "ENV CV", PortDirection.OUTPUT, PortSignalKind.CV),
      )
    ModuleType.RESISTOR ->
      listOf(
        PortDef("in", "TERM A", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "TERM B", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.CAPACITOR_NP ->
      listOf(
        PortDef("in", "PIN 1", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "PIN 2", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.CAPACITOR_POL ->
      listOf(
        PortDef("in", "+ ANODE", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "- CATH", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.INDUCTOR ->
      listOf(
        PortDef("in", "L IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "L OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.NPN_TRANSISTOR ->
      listOf(
        PortDef("c", "C (IN)", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("b", "B (BIAS)", PortDirection.INPUT, PortSignalKind.CV),
        PortDef("e", "E (OUT)", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.FILTER ->
      listOf(
        PortDef("in", "IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("cv", "CUT CV", PortDirection.INPUT, PortSignalKind.CV),
        PortDef("out", "OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.BASS ->
      listOf(
        PortDef("in", "IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.TREBLE ->
      listOf(
        PortDef("in", "IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.MIXER ->
      listOf(
        PortDef("in_a", "IN A", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("in_b", "IN B", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.DELAY ->
      listOf(
        PortDef("in", "IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
  }

fun defaultParamsFor(type: ModuleType): ModuleParams =
  when (type) {
    ModuleType.AUDIO_IN -> ModuleParams(inputSource = InputSourceMode.PLUCK, inputGain = 0.85f)
    ModuleType.AUDIO_OUT -> ModuleParams(masterGain = 0.8f, muted = false)
    ModuleType.AUDIO_FILE -> ModuleParams(inputGain = 0.9f, fileLoop = true, filePlaying = true, fileSpeed = 1f)
    ModuleType.AC_GENERATOR ->
      ModuleParams(
        waveform = WaveformType.SINE,
        frequencyHz = 160f,
        level = 0.72f,
        dcOffset = 0f,
        dutyCycle = 0.5f,
        cvDepth = 0.4f,
      )
    ModuleType.OSCILLATOR ->
      ModuleParams(waveform = WaveformType.SAW, frequencyHz = 110f, level = 0.75f, cvDepth = 0.35f)
    ModuleType.LFO ->
      ModuleParams(waveform = WaveformType.SINE, frequencyHz = 2.4f, level = 0.65f)
    ModuleType.ENVELOPE ->
      ModuleParams(attackSec = 0.015f, decaySec = 0.32f, sustainLevel = 0.45f, releaseSec = 0.45f)
    ModuleType.RESISTOR -> ModuleParams(resistanceOhms = 2200f)
    ModuleType.CAPACITOR_NP ->
      ModuleParams(capacitanceUf = 1.0f, capMode = PassiveFilterMode.SERIES_HPF, resistanceOhms = 1000f)
    ModuleType.CAPACITOR_POL ->
      ModuleParams(
        capacitanceUf = 22f,
        capMode = PassiveFilterMode.SERIES_HPF,
        resistanceOhms = 1000f,
        capPolarityForward = true,
      )
    ModuleType.INDUCTOR ->
      ModuleParams(inductanceMh = 80f, inductorSeriesLpf = true, resistanceOhms = 470f)
    ModuleType.NPN_TRANSISTOR ->
      ModuleParams(transistorBeta = 140f, baseBias = 0.75f, driveGain = 2.6f)
    ModuleType.FILTER ->
      ModuleParams(
        filterMode = FilterMode.LOW_PASS,
        cutoffHz = 1100f,
        resonance = 2.6f,
        cvDepth = 0.7f,
      )
    ModuleType.BASS -> ModuleParams(eqFreqHz = 110f, eqGainDb = 6f)
    ModuleType.TREBLE -> ModuleParams(eqFreqHz = 4200f, eqGainDb = 4f)
    ModuleType.MIXER -> ModuleParams(gainA = 0.75f, gainB = 0.75f)
    ModuleType.DELAY -> ModuleParams(delayMs = 260f, delayFeedback = 0.42f, delayMix = 0.35f)
  }
