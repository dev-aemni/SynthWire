package com.example.audio

import androidx.compose.runtime.Immutable

enum class ModuleType(
  val title: String,
  val shortTag: String,
  val category: ModuleCategory,
  val isSingleton: Boolean = false,
) {
  AUDIO_IN("Audio Input", "IN", ModuleCategory.IO, isSingleton = false),
  AUDIO_OUT("Audio Output", "OUT", ModuleCategory.IO, isSingleton = true),
  AMPLIFIER_MACHINE("Amp Machine", "AMP", ModuleCategory.AMPLIFIER),
  CLASS_A_AMP("Class-A Tube", "CL-A", ModuleCategory.AMPLIFIER),
  CLASS_D_AMP("Class-D Power", "CL-D", ModuleCategory.AMPLIFIER),
  FUZZ_AMP("Fuzz Stack", "FUZZ", ModuleCategory.AMPLIFIER),
  BRIDGE_AMP("Bridge Amp", "BRDG", ModuleCategory.AMPLIFIER),
  OPAMP("Op-Amp IC", "OPAMP", ModuleCategory.AMPLIFIER),
  CUSTOM_AMP("Custom Amp", "SUB", ModuleCategory.AMPLIFIER),
  PITCH_SHIFTER("Pitch Ctrl", "PITCH", ModuleCategory.AMPLIFIER),
  WOOFER("12\" Woofer", "WOOF", ModuleCategory.SPEAKER_VIS),
  SUBWOOFER("18\" Subwoofer", "SUBW", ModuleCategory.SPEAKER_VIS),
  VISUALIZER("Beat Visualizer", "VIS", ModuleCategory.SPEAKER_VIS),
  SIGNAL_SPLITTER("1→2 Divider", "1:2", ModuleCategory.UTILITY),
  AUDIO_FILE("Audio File", "FILE", ModuleCategory.SOURCE),
  KICK_DRUM("Kick Drum", "KICK", ModuleCategory.SOURCE),
  AC_GENERATOR("AC Wave Gen", "AC", ModuleCategory.SOURCE),
  OSCILLATOR("Oscillator", "VCO", ModuleCategory.SOURCE),
  LFO("LFO", "LFO", ModuleCategory.MODULATION),
  ENVELOPE("Envelope Gen", "ADSR", ModuleCategory.MODULATION),
  PREAMP("Tube Preamp", "PRE", ModuleCategory.AMPLIFIER),
  POTENTIOMETER("Potentiometer", "POT", ModuleCategory.PASSIVE),
  RESISTOR("Resistor", "RES", ModuleCategory.PASSIVE),
  CAPACITOR_NP("Non-Pol Cap", "CAP", ModuleCategory.PASSIVE),
  CAPACITOR_POL("Polarized Cap", "ECAP", ModuleCategory.PASSIVE),
  INDUCTOR("Inductor", "IND", ModuleCategory.PASSIVE),
  NPN_TRANSISTOR("NPN Transistor", "NPN", ModuleCategory.PASSIVE),
  DIODE_CLIPPER("Diode Clipper", "DIODE", ModuleCategory.PASSIVE),
  ZENER_DIODE("Zener Clamp", "ZEN", ModuleCategory.PASSIVE),
  LED_DIODE("LED Diode", "LED", ModuleCategory.PASSIVE),
  SWITCH_SPDT("Toggle Switch", "SW", ModuleCategory.PASSIVE),
  TRANSFORMER("Transformer", "XFMR", ModuleCategory.AMPLIFIER),
  SPEAKER_CAB("Speaker Cab", "CAB", ModuleCategory.SPEAKER_VIS),
  FILTER("Filter", "VCF", ModuleCategory.FILTER_EQ),
  BASS("Bass EQ", "BASS", ModuleCategory.FILTER_EQ),
  TREBLE("Treble EQ", "TREB", ModuleCategory.FILTER_EQ),
  MIXER("Mixer", "MIX", ModuleCategory.UTILITY),
  DELAY("Delay", "DLY", ModuleCategory.UTILITY),
  REVERB("Reverb", "REV", ModuleCategory.UTILITY),
  VOLUME_CONTROL("Strength / Vol", "VOL", ModuleCategory.UTILITY),
  BITCRUSHER("Bitcrusher", "BIT", ModuleCategory.UTILITY),
  NOISE_GATE("Noise Gate", "GATE", ModuleCategory.UTILITY),
  COMPRESSOR("Compressor", "COMP", ModuleCategory.UTILITY),
  CHORUS_PHASER("Chorus / Phaser", "CHR", ModuleCategory.UTILITY),
  GRAPHIC_EQ("5-Band EQ", "GEQ", ModuleCategory.FILTER_EQ),
  LIMITER("Limiter / Norm", "LIM", ModuleCategory.UTILITY),
  TREMOLO("Tremolo FX", "TREM", ModuleCategory.UTILITY),
  STEREO_DIVIDER("Stereo Divider", "L/R", ModuleCategory.UTILITY),
  SMOOTHER("Smoother", "VOCL", ModuleCategory.UTILITY),
  HARMONIC_EXCITER("Harmonic Prism", "PRSM", ModuleCategory.UTILITY),
  SHIMMER_VERB("Shimmer Cloud", "SHIM", ModuleCategory.UTILITY),
  STUDIO_MONITOR("Studio Monitor", "MON", ModuleCategory.SPEAKER_VIS),
  TWEETER_RIBBON("Ribbon Tweeter", "TWTR", ModuleCategory.SPEAKER_VIS),
}

enum class ModuleCategory {
  IO,
  AMPLIFIER,
  SPEAKER_VIS,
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

enum class DiodeType(val label: String) {
  SILICON("Silicon 0.7V"),
  GERMANIUM("Germanium 0.3V"),
  LED_ASYM("LED Asym 1.6V"),
}

enum class VisualizerStyle(val label: String) {
  LED_5_VERT("5-LED Vert"),
  LED_HORIZ("Horiz LED"),
  SPECTRUM_BARS("Spectrum"),
  BEAT_RING("Beat Ring"),
  MINI_SCOPE("Mini Scope"),
}

enum class LedColorChoice(val label: String) {
  EMERALD("Green"),
  AMBER("Amber"),
  CYAN("Cyan"),
  CRIMSON("Red"),
}

enum class SwitchMode(val label: String) {
  PASS("ON"),
  MUTE("MUTE"),
  INVERT("INV"),
}

enum class InputSourceMode(val label: String) {
  MICROPHONE("Mic"),
  AUDIO_FILE("File"),
  PLUCK("Pluck"),
  NOISE("Noise"),
  DRONE("Sub"),
}

enum class SplitterMode(val label: String) {
  PARALLEL("1:2 Split"),
  DIVIDER("R-Divide"),
  CROSSOVER("X-Over"),
  PHASE_SPLIT("Phase ±"),
}

enum class AmpVoicing(val label: String) {
  STUDIO("Studio"),
  TUBE("Tube"),
  HIFI("Hi-Fi"),
  BASS_PRO("Sub Bass"),
}

@Immutable
data class SubPortTarget(
  val moduleId: String,
  val portId: String,
)

@Immutable
data class CustomAmpDefinition(
  val id: String,
  val name: String,
  val shortTag: String = "SUB",
  val accentArgb: Long = 0xFF008DA8L,
  val inputCount: Int = 1,
  val outputCount: Int = 1,
  val inputLabels: List<String> = listOf("IN 1"),
  val outputLabels: List<String> = listOf("OUT 1"),
  val internalModules: List<SynthModule> = emptyList(),
  val internalWires: List<WireConnection> = emptyList(),
  val inputRoutes: Map<String, List<SubPortTarget>> = emptyMap(),
  val outputRoutes: Map<String, SubPortTarget> = emptyMap(),
)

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
  // Envelope ADSR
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
  val samplePresetId: String = "",
  // Audio Output
  val masterGain: Float = 0.8f,
  val muted: Boolean = false,
  // Mixer (editable 2..6 channels + legacy gainA/gainB compatibility)
  val gainA: Float = 0.75f,
  val gainB: Float = 0.75f,
  val mixerChannels: Int = 2,
  val mixerGains: List<Float> = listOf(0.75f, 0.75f, 0.75f, 0.75f, 0.75f, 0.75f),
  // Delay
  val delayMs: Float = 260f,
  val delayFeedback: Float = 0.42f,
  val delayMix: Float = 0.35f,
  // Passive Electronic Components
  val resistanceOhms: Float = 2200f,
  val capacitanceUf: Float = 2.2f,
  val capMode: PassiveFilterMode = PassiveFilterMode.SERIES_HPF,
  val capPolarityForward: Boolean = true,
  val inductanceMh: Float = 68f,
  val inductorSeriesLpf: Boolean = true,
  val transistorBeta: Float = 120f,
  val baseBias: Float = 0.72f,
  val driveGain: Float = 2.4f,
  // Amplifier Machine & Multiple Amp Types
  val ampVoicing: AmpVoicing = AmpVoicing.STUDIO,
  val ampPitchSemitones: Float = 0f,
  val ampSpeed: Float = 1.0f,
  val ampBassDb: Float = 4.0f,
  val ampTrebleDb: Float = 3.0f,
  val ampMidDb: Float = 0.0f,
  val ampCh1Gain: Float = 0.85f,
  val ampCh2Gain: Float = 0.75f,
  val ampAuxGain: Float = 0.65f,
  val ampMasterVol: Float = 0.85f,
  val preampGain: Float = 3.2f,
  val preampWarmth: Float = 0.6f,
  val diodeType: DiodeType = DiodeType.SILICON,
  val transformerRatio: Float = 1.8f,
  val potPosition: Float = 0.75f,
  val cabResonanceHz: Float = 110f,
  val cabBrightness: Float = 4200f,
  val classASag: Float = 0.4f,
  val fuzzBite: Float = 0.55f,
  // Single Pitch Controller
  val pitchSemitones: Float = 0f,
  val pitchCents: Float = 0f,
  val pitchMix: Float = 1.0f,
  // 1-to-2 Divider / Splitter
  val splitterMode: SplitterMode = SplitterMode.PARALLEL,
  val splitGain1: Float = 1.0f,
  val splitGain2: Float = 1.0f,
  val splitDividerRatio: Float = 0.5f,
  val splitCrossoverHz: Float = 450f,
  // Custom Amp SubCircuit
  val customAmpDefId: String = "",
  val customAmpName: String = "",
  val customAmpDef: CustomAmpDefinition? = null,
  // Woofers & Subwoofers
  val wooferInches: Int = 12,
  val wooferDamping: Float = 0.45f,
  val subTuningHz: Float = 42f,
  // Beat Visualizers
  val visualizerStyle: VisualizerStyle = VisualizerStyle.LED_5_VERT,
  val visualizerLedCount: Int = 5,
  val visualizerSensitivity: Float = 1.0f,
  val visualizerPeakHold: Boolean = true,
  // Inline Strength / Vol & Reverb controls
  val volumeGain: Float = 1.0f,
  val volumeMuted: Boolean = false,
  val reverbSize: Float = 0.55f,
  val reverbDamping: Float = 0.45f,
  val reverbMix: Float = 0.0f,
  // Small Parts & FX (LED Diode, Switch, Zener, Op-Amp, Bitcrusher, Noise Gate)
  val ledColor: LedColorChoice = LedColorChoice.EMERALD,
  val switchMode: SwitchMode = SwitchMode.PASS,
  val zenerThreshold: Float = 0.55f,
  val opAmpInverting: Boolean = false,
  val bitDepth: Int = 6,
  val downsampleFactor: Int = 4,
  val gateThreshold: Float = 0.08f,
  // Single Kick Drum Input Device
  val kickFreqHz: Float = 54f,
  val kickPunch: Float = 0.72f,
  val kickDecaySec: Float = 0.36f,
  val kickAutoPulse: Boolean = false,
  val kickBpm: Float = 120f,
  // Audacity-style Studio FX (Compressor, Limiter, Chorus/Phaser, 5-Band EQ, Tremolo)
  val compThresholdDb: Float = -18f,
  val compRatio: Float = 4.0f,
  val compMakeupDb: Float = 4.0f,
  val limiterDriveDb: Float = 3.0f,
  val limiterCeilingDb: Float = -0.5f,
  val limiterSoftClip: Boolean = true,
  val fxIsPhaser: Boolean = false,
  val fxRateHz: Float = 0.8f,
  val fxDepth: Float = 0.6f,
  val fxFeedback: Float = 0.35f,
  val fxMix: Float = 0.45f,
  val geq60Db: Float = 0f,
  val geq250Db: Float = 0f,
  val geq1kDb: Float = 0f,
  val geq4kDb: Float = 0f,
  val geq12kDb: Float = 0f,
  // Stereo Divider (0..200% Left/Right + Mixed % Balance)
  val stereoLeftGain: Float = 1.0f,
  val stereoRightGain: Float = 1.0f,
  val stereoMixBalance: Float = 0.5f,
  // Smoother (Vocal Isolator & Background Suppressor)
  val smootherStrength: Float = 0.65f,
  val smootherVocalFocus: Float = 0.72f,
  val smootherGate: Float = 0.38f,
  // Harmonic Prism Exciter & Shimmer Cloud
  val exciterAir: Float = 0.0f,
  val exciterSub: Float = 0.0f,
  val shimmerMix: Float = 0.0f,
  val shimmerPitchSt: Float = 12f,
  // Studio Monitor & Ribbon Tweeter Speakers
  val monitorTweeterDb: Float = 0f,
  val monitorSubDb: Float = 0f,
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
    get() = portsFor(this)

  fun displayTitle(): String =
    if (type == ModuleType.CUSTOM_AMP) {
      params.customAmpName.ifBlank { params.customAmpDef?.name ?: type.title }
    } else {
      type.title
    }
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

fun portsFor(module: SynthModule): List<PortDef> {
  if (module.type == ModuleType.MIXER) {
    val count = module.params.mixerChannels.coerceIn(2, 6)
    val inputs =
      (1..count).map { idx ->
        PortDef("in_$idx", "IN $idx", PortDirection.INPUT, PortSignalKind.AUDIO)
      }
    return inputs + PortDef("out", "MIX OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO)
  }
  if (module.type == ModuleType.CUSTOM_AMP) {
    val def = module.params.customAmpDef
    val inCount = (def?.inputCount ?: 1).coerceIn(1, 4)
    val outCount = (def?.outputCount ?: 1).coerceIn(1, 3)
    val inputs =
      (1..inCount).map { idx ->
        val label = def?.inputLabels?.getOrNull(idx - 1)?.take(8) ?: "IN $idx"
        PortDef("in_$idx", label, PortDirection.INPUT, PortSignalKind.AUDIO)
      }
    val outputs =
      (1..outCount).map { idx ->
        val label = def?.outputLabels?.getOrNull(idx - 1)?.take(8) ?: "OUT $idx"
        PortDef("out_$idx", label, PortDirection.OUTPUT, PortSignalKind.AUDIO)
      }
    return inputs + outputs
  }
  return portsFor(module.type)
}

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
        PortDef("in_l", "LEFT L", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("in_r", "RIGHT R", PortDirection.INPUT, PortSignalKind.AUDIO),
      )
    ModuleType.AMPLIFIER_MACHINE ->
      listOf(
        PortDef("ch1", "CH 1", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("ch2", "CH 2", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("aux", "AUX", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("pitch_cv", "PITCH", PortDirection.INPUT, PortSignalKind.CV),
        PortDef("main_out", "MAIN", PortDirection.OUTPUT, PortSignalKind.AUDIO),
        PortDef("sub_out", "SUB", PortDirection.OUTPUT, PortSignalKind.AUDIO),
        PortDef("pre_out", "PRE", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.CLASS_A_AMP ->
      listOf(
        PortDef("in", "IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("gain_cv", "DRV CV", PortDirection.INPUT, PortSignalKind.CV),
        PortDef("out", "TUBE OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
        PortDef("pre_out", "CATH OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.CLASS_D_AMP ->
      listOf(
        PortDef("in_a", "IN A", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("in_b", "IN B", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "PWM OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
        PortDef("sub_out", "SUB OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.FUZZ_AMP ->
      listOf(
        PortDef("in", "IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("drive_cv", "GAIN CV", PortDirection.INPUT, PortSignalKind.CV),
        PortDef("out", "STACK", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.BRIDGE_AMP ->
      listOf(
        PortDef("in_pos", "+ IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("in_neg", "- IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "BTL OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
        PortDef("inv_out", "INV OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.OPAMP ->
      listOf(
        PortDef("in_pos", "+ IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("in_neg", "- IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "OP OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.CUSTOM_AMP ->
      listOf(
        PortDef("in_1", "IN 1", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out_1", "OUT 1", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.PITCH_SHIFTER ->
      listOf(
        PortDef("in", "IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("cv", "CV", PortDirection.INPUT, PortSignalKind.CV),
        PortDef("out", "OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.WOOFER ->
      listOf(
        PortDef("in", "SPK +", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "THRU", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.SUBWOOFER ->
      listOf(
        PortDef("in", "SUB IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "SUB OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.VISUALIZER ->
      listOf(
        PortDef("in", "SIG IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "THRU", PortDirection.OUTPUT, PortSignalKind.AUDIO),
        PortDef("beat", "BEAT CV", PortDirection.OUTPUT, PortSignalKind.CV),
      )
    ModuleType.SIGNAL_SPLITTER ->
      listOf(
        PortDef("in", "IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out_1", "OUT 1", PortDirection.OUTPUT, PortSignalKind.AUDIO),
        PortDef("out_2", "OUT 2", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.AUDIO_FILE ->
      listOf(
        PortDef("out", "OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
        PortDef("gate", "GATE", PortDirection.OUTPUT, PortSignalKind.CV),
      )
    ModuleType.KICK_DRUM ->
      listOf(
        PortDef("trig", "TRIG CV", PortDirection.INPUT, PortSignalKind.CV),
        PortDef("out", "KICK OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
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
    ModuleType.PREAMP ->
      listOf(
        PortDef("in", "GRID", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "PLATE", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.POTENTIOMETER ->
      listOf(
        PortDef("in", "1 IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("ref", "3 GND", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "2 WIPER", PortDirection.OUTPUT, PortSignalKind.AUDIO),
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
    ModuleType.DIODE_CLIPPER ->
      listOf(
        PortDef("in", "IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "CLIP", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.ZENER_DIODE ->
      listOf(
        PortDef("in", "CATH", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "ANODE", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.LED_DIODE ->
      listOf(
        PortDef("in", "ANODE", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "THRU", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.SWITCH_SPDT ->
      listOf(
        PortDef("in", "COM", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.TRANSFORMER ->
      listOf(
        PortDef("in", "PRI IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "SEC OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.SPEAKER_CAB ->
      listOf(
        PortDef("in", "AMP IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "MIC OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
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
        PortDef("in_1", "IN 1", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("in_2", "IN 2", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "MIX OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.DELAY ->
      listOf(
        PortDef("in", "IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.REVERB ->
      listOf(
        PortDef("in", "IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.VOLUME_CONTROL ->
      listOf(
        PortDef("in", "IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("cv", "VOL CV", PortDirection.INPUT, PortSignalKind.CV),
        PortDef("out", "OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.BITCRUSHER ->
      listOf(
        PortDef("in", "IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "CRUSH", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.NOISE_GATE ->
      listOf(
        PortDef("in", "IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.COMPRESSOR ->
      listOf(
        PortDef("in", "IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "COMP", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.CHORUS_PHASER ->
      listOf(
        PortDef("in", "IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "FX OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.GRAPHIC_EQ ->
      listOf(
        PortDef("in", "IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "EQ OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.LIMITER ->
      listOf(
        PortDef("in", "IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "NORM", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.TREMOLO ->
      listOf(
        PortDef("in", "IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("cv", "RATE CV", PortDirection.INPUT, PortSignalKind.CV),
        PortDef("out", "OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.STEREO_DIVIDER ->
      listOf(
        PortDef("in", "IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("l_out", "L OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
        PortDef("r_out", "R OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
        PortDef("mix_out", "MIX OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.SMOOTHER ->
      listOf(
        PortDef("in", "IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "VOCAL", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.HARMONIC_EXCITER ->
      listOf(
        PortDef("in", "IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "PRISM", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.SHIMMER_VERB ->
      listOf(
        PortDef("in", "IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "CLOUD", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.STUDIO_MONITOR ->
      listOf(
        PortDef("in", "MON IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "THRU", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
    ModuleType.TWEETER_RIBBON ->
      listOf(
        PortDef("in", "HF IN", PortDirection.INPUT, PortSignalKind.AUDIO),
        PortDef("out", "HF OUT", PortDirection.OUTPUT, PortSignalKind.AUDIO),
      )
  }

fun defaultParamsFor(type: ModuleType): ModuleParams =
  when (type) {
    ModuleType.AUDIO_IN -> ModuleParams(inputSource = InputSourceMode.PLUCK, inputGain = 0.85f)
    ModuleType.AUDIO_OUT -> ModuleParams(masterGain = 0.8f, muted = false)
    ModuleType.AMPLIFIER_MACHINE ->
      ModuleParams(
        ampVoicing = AmpVoicing.STUDIO,
        ampPitchSemitones = 0f,
        ampSpeed = 1.0f,
        ampBassDb = 0f,
        ampTrebleDb = 0f,
        ampMidDb = 0f,
        ampCh1Gain = 1.0f,
        ampCh2Gain = 1.0f,
        ampAuxGain = 1.0f,
        ampMasterVol = 1.0f,
        driveGain = 1.0f,
        reverbMix = 0f,
      )
    ModuleType.CLASS_A_AMP ->
      ModuleParams(
        preampGain = 2.6f,
        preampWarmth = 0.65f,
        classASag = 0.45f,
        ampBassDb = 3f,
        ampTrebleDb = 2f,
        ampMasterVol = 0.88f,
      )
    ModuleType.CLASS_D_AMP ->
      ModuleParams(
        ampCh1Gain = 0.9f,
        ampCh2Gain = 0.9f,
        ampBassDb = 2.5f,
        ampTrebleDb = 2f,
        ampMasterVol = 0.95f,
        driveGain = 1.15f,
      )
    ModuleType.FUZZ_AMP ->
      ModuleParams(
        driveGain = 3.8f,
        fuzzBite = 0.55f,
        ampBassDb = 3.5f,
        ampTrebleDb = 1.5f,
        ampMasterVol = 0.82f,
      )
    ModuleType.BRIDGE_AMP ->
      ModuleParams(
        preampGain = 2.2f,
        ampBassDb = 2f,
        ampTrebleDb = 2f,
        ampMasterVol = 0.9f,
      )
    ModuleType.OPAMP ->
      ModuleParams(
        preampGain = 3.0f,
        opAmpInverting = false,
      )
    ModuleType.CUSTOM_AMP ->
      ModuleParams(
        driveGain = 1.0f,
        ampPitchSemitones = 0f,
        ampBassDb = 0f,
        ampTrebleDb = 0f,
        ampMasterVol = 1.0f,
      )
    ModuleType.PITCH_SHIFTER ->
      ModuleParams(pitchSemitones = 0f, pitchCents = 0f, pitchMix = 1.0f)
    ModuleType.WOOFER ->
      ModuleParams(wooferInches = 12, cabResonanceHz = 88f, cabBrightness = 3200f, wooferDamping = 0.45f)
    ModuleType.SUBWOOFER ->
      ModuleParams(wooferInches = 18, subTuningHz = 42f, cabBrightness = 140f, ampBassDb = 6f)
    ModuleType.VISUALIZER ->
      ModuleParams(visualizerStyle = VisualizerStyle.LED_5_VERT, visualizerSensitivity = 1.1f, visualizerPeakHold = true)
    ModuleType.SIGNAL_SPLITTER ->
      ModuleParams(
        splitterMode = SplitterMode.PARALLEL,
        splitGain1 = 1.0f,
        splitGain2 = 1.0f,
        splitDividerRatio = 0.5f,
        splitCrossoverHz = 450f,
      )
    ModuleType.AUDIO_FILE -> ModuleParams(inputGain = 0.9f, fileLoop = true, filePlaying = true, fileSpeed = 1f)
    ModuleType.KICK_DRUM ->
      ModuleParams(
        inputGain = 1.0f,
        kickFreqHz = 54f,
        kickPunch = 0.72f,
        kickDecaySec = 0.36f,
        kickAutoPulse = false,
        kickBpm = 120f,
      )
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
    ModuleType.PREAMP -> ModuleParams(preampGain = 3.0f, preampWarmth = 0.6f)
    ModuleType.POTENTIOMETER -> ModuleParams(potPosition = 0.75f)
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
    ModuleType.DIODE_CLIPPER ->
      ModuleParams(diodeType = DiodeType.SILICON, driveGain = 2.4f)
    ModuleType.ZENER_DIODE ->
      ModuleParams(zenerThreshold = 0.55f, driveGain = 1.6f)
    ModuleType.LED_DIODE ->
      ModuleParams(ledColor = LedColorChoice.EMERALD, driveGain = 1.8f)
    ModuleType.SWITCH_SPDT ->
      ModuleParams(switchMode = SwitchMode.PASS)
    ModuleType.TRANSFORMER ->
      ModuleParams(transformerRatio = 1.8f, preampWarmth = 0.4f)
    ModuleType.SPEAKER_CAB ->
      ModuleParams(cabResonanceHz = 110f, cabBrightness = 4200f)
    ModuleType.FILTER ->
      ModuleParams(
        filterMode = FilterMode.LOW_PASS,
        cutoffHz = 1100f,
        resonance = 2.6f,
        cvDepth = 0.7f,
      )
    ModuleType.BASS -> ModuleParams(eqFreqHz = 110f, eqGainDb = 6f)
    ModuleType.TREBLE -> ModuleParams(eqFreqHz = 4200f, eqGainDb = 4f)
    ModuleType.MIXER ->
      ModuleParams(
        mixerChannels = 2,
        mixerGains = listOf(0.75f, 0.75f, 0.75f, 0.75f, 0.75f, 0.75f),
        gainA = 0.75f,
        gainB = 0.75f,
      )
    ModuleType.DELAY -> ModuleParams(delayMs = 260f, delayFeedback = 0.42f, delayMix = 0.35f)
    ModuleType.REVERB -> ModuleParams(reverbSize = 0.58f, reverbDamping = 0.45f, reverbMix = 0.35f)
    ModuleType.VOLUME_CONTROL -> ModuleParams(volumeGain = 1.0f, volumeMuted = false)
    ModuleType.BITCRUSHER -> ModuleParams(bitDepth = 6, downsampleFactor = 4, driveGain = 1.0f)
    ModuleType.NOISE_GATE -> ModuleParams(gateThreshold = 0.08f, releaseSec = 0.12f)
    ModuleType.COMPRESSOR ->
      ModuleParams(
        compThresholdDb = -18f,
        compRatio = 4.0f,
        attackSec = 0.012f,
        releaseSec = 0.15f,
        compMakeupDb = 4.0f,
      )
    ModuleType.CHORUS_PHASER ->
      ModuleParams(
        fxIsPhaser = false,
        fxRateHz = 0.85f,
        fxDepth = 0.60f,
        fxFeedback = 0.35f,
        fxMix = 0.48f,
      )
    ModuleType.GRAPHIC_EQ ->
      ModuleParams(
        geq60Db = 0f,
        geq250Db = 0f,
        geq1kDb = 0f,
        geq4kDb = 0f,
        geq12kDb = 0f,
      )
    ModuleType.LIMITER ->
      ModuleParams(
        limiterDriveDb = 3.0f,
        limiterCeilingDb = -0.5f,
        limiterSoftClip = true,
      )
    ModuleType.TREMOLO ->
      ModuleParams(
        waveform = WaveformType.SINE,
        fxRateHz = 4.5f,
        fxDepth = 0.65f,
      )
    ModuleType.STEREO_DIVIDER ->
      ModuleParams(
        stereoLeftGain = 1.0f,
        stereoRightGain = 1.0f,
        stereoMixBalance = 0.5f,
      )
    ModuleType.SMOOTHER ->
      ModuleParams(
        smootherStrength = 0.65f,
        smootherVocalFocus = 0.72f,
        smootherGate = 0.38f,
      )
    ModuleType.HARMONIC_EXCITER ->
      ModuleParams(
        exciterAir = 0.0f,
        exciterSub = 0.0f,
      )
    ModuleType.SHIMMER_VERB ->
      ModuleParams(
        reverbSize = 0.76f,
        reverbDamping = 0.35f,
        shimmerMix = 0.0f,
        shimmerPitchSt = 12f,
      )
    ModuleType.STUDIO_MONITOR ->
      ModuleParams(
        wooferInches = 8,
        cabResonanceHz = 62f,
        cabBrightness = 14000f,
        monitorTweeterDb = 0f,
        monitorSubDb = 0f,
      )
    ModuleType.TWEETER_RIBBON ->
      ModuleParams(
        cabResonanceHz = 2400f,
        cabBrightness = 16500f,
        monitorTweeterDb = 0f,
      )
  }
