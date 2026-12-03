package com.example.audio

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Process
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AudioTelemetry(
  val waveform: FloatArray = FloatArray(160),
  val moduleLevels: Map<String, Float> = emptyMap(),
  val modulePeaks: Map<String, Float> = emptyMap(),
  val moduleWaveforms: Map<String, FloatArray> = emptyMap(),
  val wireLevels: Map<String, Float> = emptyMap(),
  val outputPeak: Float = 0f,
  val beatPulse: Float = 0f,
  val isRunning: Boolean = false,
  val micActive: Boolean = false,
  val audioOutConnected: Boolean = false,
  val sampleRate: Int = 44100,
)

internal data class CompiledGraph(
  val modulesInOrder: List<SynthModule>,
  val incomingWires: Map<String, Map<String, List<WireConnection>>>,
)

/**
 * Reusable single-sample DSP graph evaluator used by both the main engine and Custom Amp SubCircuits.
 */
internal class DspGraphRunner(
  private val sampleRate: Float,
  private val depth: Int = 0,
) {
  private val oscillators = ConcurrentHashMap<String, OscillatorDsp>()
  private val acGenerators = ConcurrentHashMap<String, AcGeneratorDsp>()
  private val lfos = ConcurrentHashMap<String, LfoDsp>()
  private val envelopes = ConcurrentHashMap<String, EnvelopeDsp>()
  private val kickDrums = ConcurrentHashMap<String, KickDrumDsp>()
  private val amplifiers = ConcurrentHashMap<String, AmplifierMachineDsp>()
  private val classAAmps = ConcurrentHashMap<String, ClassAAmpDsp>()
  private val classDAmps = ConcurrentHashMap<String, ClassDAmpDsp>()
  private val fuzzAmps = ConcurrentHashMap<String, FuzzAmpDsp>()
  private val bridgeAmps = ConcurrentHashMap<String, BridgeAmpDsp>()
  private val pitchShifters = ConcurrentHashMap<String, PitchShifterDsp>()
  private val splitters = ConcurrentHashMap<String, SignalSplitterDsp>()
  private val subCircuits = ConcurrentHashMap<String, SubCircuitDsp>()
  private val preamps = ConcurrentHashMap<String, PreampDsp>()
  private val pots = ConcurrentHashMap<String, PotentiometerDsp>()
  private val resistors = ConcurrentHashMap<String, ResistorDsp>()
  private val nonPolCaps = ConcurrentHashMap<String, CapacitorDsp>()
  private val polCaps = ConcurrentHashMap<String, CapacitorDsp>()
  private val inductors = ConcurrentHashMap<String, InductorDsp>()
  private val npnTransistors = ConcurrentHashMap<String, NpnTransistorDsp>()
  private val diodeClippers = ConcurrentHashMap<String, DiodeClipperDsp>()
  private val transformers = ConcurrentHashMap<String, TransformerDsp>()
  private val speakerCabs = ConcurrentHashMap<String, SpeakerCabDsp>()
  private val woofers = ConcurrentHashMap<String, WooferDsp>()
  private val subwoofers = ConcurrentHashMap<String, SubwooferDsp>()
  private val opAmps = ConcurrentHashMap<String, OpAmpDsp>()
  private val zenerDiodes = ConcurrentHashMap<String, ZenerDiodeDsp>()
  private val ledDiodes = ConcurrentHashMap<String, LedDiodeDsp>()
  private val spdtSwitches = ConcurrentHashMap<String, SwitchSpdtDsp>()
  private val bitcrushers = ConcurrentHashMap<String, BitcrusherDsp>()
  private val noiseGates = ConcurrentHashMap<String, NoiseGateDsp>()
  private val filePlayers = ConcurrentHashMap<String, AudioFilePlayerDsp>()
  private val filters = ConcurrentHashMap<String, BiquadDsp>()
  private val delays = ConcurrentHashMap<String, DelayDsp>()
  private val reverbs = ConcurrentHashMap<String, ReverbDsp>()
  private val outReverbs = ConcurrentHashMap<String, ReverbDsp>()
  private val volumeControls = ConcurrentHashMap<String, VolumeControlDsp>()
  private val audioInputs = ConcurrentHashMap<String, AudioInputDsp>()

  val portValues = HashMap<String, Float>(128)

  fun retainActiveIds(activeIds: Set<String>) {
    oscillators.keys.retainAll(activeIds)
    acGenerators.keys.retainAll(activeIds)
    lfos.keys.retainAll(activeIds)
    envelopes.keys.retainAll(activeIds)
    kickDrums.keys.retainAll(activeIds)
    amplifiers.keys.retainAll(activeIds)
    classAAmps.keys.retainAll(activeIds)
    classDAmps.keys.retainAll(activeIds)
    fuzzAmps.keys.retainAll(activeIds)
    bridgeAmps.keys.retainAll(activeIds)
    opAmps.keys.retainAll(activeIds)
    pitchShifters.keys.retainAll(activeIds)
    splitters.keys.retainAll(activeIds)
    subCircuits.keys.retainAll(activeIds)
    preamps.keys.retainAll(activeIds)
    pots.keys.retainAll(activeIds)
    resistors.keys.retainAll(activeIds)
    nonPolCaps.keys.retainAll(activeIds)
    polCaps.keys.retainAll(activeIds)
    inductors.keys.retainAll(activeIds)
    npnTransistors.keys.retainAll(activeIds)
    diodeClippers.keys.retainAll(activeIds)
    zenerDiodes.keys.retainAll(activeIds)
    ledDiodes.keys.retainAll(activeIds)
    spdtSwitches.keys.retainAll(activeIds)
    transformers.keys.retainAll(activeIds)
    speakerCabs.keys.retainAll(activeIds)
    woofers.keys.retainAll(activeIds)
    subwoofers.keys.retainAll(activeIds)
    filePlayers.keys.retainAll(activeIds)
    filters.keys.retainAll(activeIds)
    delays.keys.retainAll(activeIds)
    reverbs.keys.retainAll(activeIds)
    outReverbs.keys.retainAll(activeIds)
    volumeControls.keys.retainAll(activeIds)
    bitcrushers.keys.retainAll(activeIds)
    noiseGates.keys.retainAll(activeIds)
    audioInputs.keys.retainAll(activeIds)
  }

  fun resetAudioFile(moduleId: String) {
    filePlayers[moduleId]?.reset()
    audioInputs[moduleId]?.resetFile()
  }

  data class SampleEvalResult(
    val masterOutSample: Float,
    val outConnected: Boolean,
  )

  fun evaluateSample(
    graph: CompiledGraph,
    latestParams: Map<String, ModuleParams>,
    micSample: Float,
    audioFileBuffers: Map<String, FloatArray>,
    pendingPulses: MutableMap<String, Boolean>,
    ampSpeedMult: Float,
    hasLoadedFile: Boolean,
    injectedInputs: Map<String, Float>? = null,
    moduleEnergy: MutableMap<String, Float>? = null,
    wireEnergy: MutableMap<String, Float>? = null,
  ): SampleEvalResult {
    var masterOutSample = 0f
    var outConnected = false

    for (module in graph.modulesInOrder) {
      val params = latestParams[module.id] ?: module.params
      val moduleWires = graph.incomingWires[module.id]

      fun sumPort(portId: String, altPortId: String? = null): Pair<Float, Boolean> {
        val injectedKey = "${module.id}:$portId"
        val injected = injectedInputs?.get(injectedKey)
        val list = moduleWires?.get(portId)
        val altList = if (altPortId != null) moduleWires?.get(altPortId) else null
        var sum = injected ?: 0f
        var connected = injected != null
        if (!list.isNullOrEmpty()) {
          connected = true
          for (i in list.indices) {
            val w = list[i]
            val v = portValues["${w.fromModuleId}:${w.fromPortId}"] ?: 0f
            sum += v
            if (wireEnergy != null) {
              wireEnergy[w.id] = (wireEnergy[w.id] ?: 0f) + v * v
            }
          }
        }
        if (!altList.isNullOrEmpty()) {
          connected = true
          for (i in altList.indices) {
            val w = altList[i]
            val v = portValues["${w.fromModuleId}:${w.fromPortId}"] ?: 0f
            sum += v
            if (wireEnergy != null) {
              wireEnergy[w.id] = (wireEnergy[w.id] ?: 0f) + v * v
            }
          }
        }
        return sum to connected
      }

      fun recordEnergy(v: Float) {
        if (moduleEnergy != null) {
          moduleEnergy[module.id] = (moduleEnergy[module.id] ?: 0f) + v * v
        }
      }

      when (module.type) {
        ModuleType.AUDIO_IN -> {
          val dsp = audioInputs.getOrPut(module.id) { AudioInputDsp(sampleRate) }
          val (aud, gate) = dsp.process(params, micSample, audioFileBuffers[module.id], ampSpeedMult)
          portValues["${module.id}:out"] = aud
          portValues["${module.id}:gate"] = gate
          recordEnergy(aud)
        }
        ModuleType.AUDIO_FILE -> {
          val dsp = filePlayers.getOrPut(module.id) { AudioFilePlayerDsp() }
          val (aud, gate) = dsp.process(params, audioFileBuffers[module.id], ampSpeedMult)
          portValues["${module.id}:out"] = aud
          portValues["${module.id}:gate"] = gate
          recordEnergy(aud)
        }
        ModuleType.KICK_DRUM -> {
          val dsp = kickDrums.getOrPut(module.id) { KickDrumDsp(sampleRate) }
          val (trigCv, _) = sumPort("trig")
          val pulse = pendingPulses.remove(module.id) == true
          val (aud, gate) = dsp.process(params, trigCv, pulse)
          portValues["${module.id}:out"] = aud
          portValues["${module.id}:gate"] = gate
          recordEnergy(aud)
        }
        ModuleType.AMPLIFIER_MACHINE -> {
          val dsp = amplifiers.getOrPut(module.id) { AmplifierMachineDsp(sampleRate) }
          val (ch1, _) = sumPort("ch1")
          val (ch2, _) = sumPort("ch2")
          val (aux, _) = sumPort("aux")
          val (pitchCv, _) = sumPort("pitch_cv")
          val outs = dsp.process(params, ch1, ch2, aux, pitchCv, hasLoadedFile)
          portValues["${module.id}:main_out"] = outs.mainOut
          portValues["${module.id}:sub_out"] = outs.subOut
          portValues["${module.id}:pre_out"] = outs.preOut
          recordEnergy(outs.mainOut)
        }
        ModuleType.CLASS_A_AMP -> {
          val dsp = classAAmps.getOrPut(module.id) { ClassAAmpDsp(sampleRate) }
          val (audIn, _) = sumPort("in")
          val (gainCv, _) = sumPort("gain_cv")
          val outs = dsp.process(params, audIn, gainCv)
          portValues["${module.id}:out"] = outs.out
          portValues["${module.id}:pre_out"] = outs.preOut
          recordEnergy(outs.out)
        }
        ModuleType.CLASS_D_AMP -> {
          val dsp = classDAmps.getOrPut(module.id) { ClassDAmpDsp(sampleRate) }
          val (inA, _) = sumPort("in_a")
          val (inB, _) = sumPort("in_b")
          val outs = dsp.process(params, inA, inB)
          portValues["${module.id}:out"] = outs.out
          portValues["${module.id}:sub_out"] = outs.subOut
          recordEnergy(outs.out)
        }
        ModuleType.FUZZ_AMP -> {
          val dsp = fuzzAmps.getOrPut(module.id) { FuzzAmpDsp(sampleRate) }
          val (audIn, _) = sumPort("in")
          val (driveCv, _) = sumPort("drive_cv")
          val out = dsp.process(params, audIn, driveCv)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.BRIDGE_AMP -> {
          val dsp = bridgeAmps.getOrPut(module.id) { BridgeAmpDsp(sampleRate) }
          val (inPos, _) = sumPort("in_pos")
          val (inNeg, _) = sumPort("in_neg")
          val outs = dsp.process(params, inPos, inNeg)
          portValues["${module.id}:out"] = outs.btlOut
          portValues["${module.id}:inv_out"] = outs.invOut
          recordEnergy(outs.btlOut)
        }
        ModuleType.OPAMP -> {
          val dsp = opAmps.getOrPut(module.id) { OpAmpDsp() }
          val (inPos, _) = sumPort("in_pos")
          val (inNeg, _) = sumPort("in_neg")
          val out = dsp.process(params, inPos, inNeg)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.CUSTOM_AMP -> {
          val def = params.customAmpDef
          if (def == null || depth >= 3) {
            val (in1, _) = sumPort("in_1")
            val out = (in1 * params.ampMasterVol).coerceIn(-1.4f, 1.4f)
            portValues["${module.id}:out_1"] = out
            recordEnergy(out)
          } else {
            val subDsp = subCircuits.getOrPut(module.id) { SubCircuitDsp(sampleRate, depth + 1) }
            val extInputs = HashMap<String, Float>(def.inputCount)
            for (idx in 1..def.inputCount.coerceIn(1, 4)) {
              val portKey = "in_$idx"
              val (v, _) = sumPort(portKey)
              extInputs[portKey] = v
            }
            val outs = subDsp.process(def, params, extInputs)
            var energyMax = 0f
            for (idx in 1..def.outputCount.coerceIn(1, 3)) {
              val outKey = "out_$idx"
              val outVal = outs[outKey] ?: 0f
              portValues["${module.id}:$outKey"] = outVal
              energyMax = maxOf(energyMax, abs(outVal))
            }
            recordEnergy(energyMax)
          }
        }
        ModuleType.PITCH_SHIFTER -> {
          val dsp = pitchShifters.getOrPut(module.id) { PitchShifterDsp(sampleRate) }
          val (audIn, _) = sumPort("in")
          val (cv, _) = sumPort("cv")
          val out = dsp.process(params, audIn, cv)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.WOOFER -> {
          val dsp = woofers.getOrPut(module.id) { WooferDsp(sampleRate) }
          val (audIn, _) = sumPort("in")
          val out = dsp.process(params, audIn)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.SUBWOOFER -> {
          val dsp = subwoofers.getOrPut(module.id) { SubwooferDsp(sampleRate) }
          val (audIn, _) = sumPort("in")
          val out = dsp.process(params, audIn)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.VISUALIZER -> {
          val (audIn, _) = sumPort("in")
          portValues["${module.id}:out"] = audIn
          val beatGate = if (abs(audIn) * params.visualizerSensitivity > 0.35f) 1f else 0f
          portValues["${module.id}:beat"] = beatGate
          recordEnergy(audIn)
        }
        ModuleType.SIGNAL_SPLITTER -> {
          val dsp = splitters.getOrPut(module.id) { SignalSplitterDsp(sampleRate) }
          val (audIn, _) = sumPort("in")
          val outs = dsp.process(params, audIn)
          portValues["${module.id}:out_1"] = outs.out1
          portValues["${module.id}:out_2"] = outs.out2
          recordEnergy(maxOf(abs(outs.out1), abs(outs.out2)))
        }
        ModuleType.AC_GENERATOR -> {
          val dsp = acGenerators.getOrPut(module.id) { AcGeneratorDsp(sampleRate) }
          val (hzCv, _) = sumPort("fm")
          val out = dsp.process(params, hzCv)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.OSCILLATOR -> {
          val dsp = oscillators.getOrPut(module.id) { OscillatorDsp(sampleRate) }
          val (fmCv, _) = sumPort("fm")
          val out = dsp.process(params, fmCv)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.LFO -> {
          val dsp = lfos.getOrPut(module.id) { LfoDsp(sampleRate) }
          val out = dsp.process(params)
          portValues["${module.id}:cv"] = out
          recordEnergy(out)
        }
        ModuleType.ENVELOPE -> {
          val dsp = envelopes.getOrPut(module.id) { EnvelopeDsp(sampleRate) }
          val (audIn, hasAud) = sumPort("in")
          val (gateCv, _) = sumPort("gate")
          val pulse = pendingPulses.remove(module.id) == true
          val (audOut, envCv) = dsp.process(params, audIn, hasAud, gateCv, pulse)
          portValues["${module.id}:out"] = audOut
          portValues["${module.id}:env"] = envCv
          recordEnergy(if (hasAud) audOut else envCv)
        }
        ModuleType.PREAMP -> {
          val dsp = preamps.getOrPut(module.id) { PreampDsp() }
          val (audIn, _) = sumPort("in")
          val out = dsp.process(params, audIn)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.POTENTIOMETER -> {
          val dsp = pots.getOrPut(module.id) { PotentiometerDsp() }
          val (audIn, _) = sumPort("in")
          val (refIn, _) = sumPort("ref")
          val out = dsp.process(params, audIn, refIn)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.RESISTOR -> {
          val dsp = resistors.getOrPut(module.id) { ResistorDsp() }
          val (audIn, _) = sumPort("in")
          val out = dsp.process(params, audIn)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.CAPACITOR_NP -> {
          val dsp = nonPolCaps.getOrPut(module.id) { CapacitorDsp(sampleRate, polarized = false) }
          val (audIn, _) = sumPort("in")
          val out = dsp.process(params, audIn)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.CAPACITOR_POL -> {
          val dsp = polCaps.getOrPut(module.id) { CapacitorDsp(sampleRate, polarized = true) }
          val (audIn, _) = sumPort("in")
          val out = dsp.process(params, audIn)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.INDUCTOR -> {
          val dsp = inductors.getOrPut(module.id) { InductorDsp(sampleRate) }
          val (audIn, _) = sumPort("in")
          val out = dsp.process(params, audIn)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.NPN_TRANSISTOR -> {
          val dsp = npnTransistors.getOrPut(module.id) { NpnTransistorDsp() }
          val (colIn, _) = sumPort("c")
          val (baseCv, _) = sumPort("b")
          val out = dsp.process(params, colIn, baseCv)
          portValues["${module.id}:e"] = out
          recordEnergy(out)
        }
        ModuleType.DIODE_CLIPPER -> {
          val dsp = diodeClippers.getOrPut(module.id) { DiodeClipperDsp() }
          val (audIn, _) = sumPort("in")
          val out = dsp.process(params, audIn)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.ZENER_DIODE -> {
          val dsp = zenerDiodes.getOrPut(module.id) { ZenerDiodeDsp() }
          val (audIn, _) = sumPort("in")
          val out = dsp.process(params, audIn)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.LED_DIODE -> {
          val dsp = ledDiodes.getOrPut(module.id) { LedDiodeDsp() }
          val (audIn, _) = sumPort("in")
          val out = dsp.process(params, audIn)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.SWITCH_SPDT -> {
          val dsp = spdtSwitches.getOrPut(module.id) { SwitchSpdtDsp() }
          val (audIn, _) = sumPort("in")
          val out = dsp.process(params, audIn)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.TRANSFORMER -> {
          val dsp = transformers.getOrPut(module.id) { TransformerDsp(sampleRate) }
          val (audIn, _) = sumPort("in")
          val out = dsp.process(params, audIn)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.SPEAKER_CAB -> {
          val dsp = speakerCabs.getOrPut(module.id) { SpeakerCabDsp(sampleRate) }
          val (audIn, _) = sumPort("in")
          val out = dsp.process(params, audIn)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.FILTER -> {
          val dsp = filters.getOrPut(module.id) { BiquadDsp(sampleRate) }
          val (audIn, _) = sumPort("in")
          val (cutCv, _) = sumPort("cv")
          if (dsp.shouldRefreshCoeffs()) {
            val modCutoff = safeLogCutoff(params.cutoffHz, cutCv, params.cvDepth)
            dsp.updateFilter(params.filterMode, modCutoff, params.resonance)
          }
          val out = dsp.processSample(audIn)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.BASS -> {
          val dsp = filters.getOrPut(module.id) { BiquadDsp(sampleRate) }
          val (audIn, _) = sumPort("in")
          if (dsp.shouldRefreshCoeffs()) {
            dsp.updateLowShelf(params.eqFreqHz, params.eqGainDb)
          }
          val out = dsp.processSample(audIn)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.TREBLE -> {
          val dsp = filters.getOrPut(module.id) { BiquadDsp(sampleRate) }
          val (audIn, _) = sumPort("in")
          if (dsp.shouldRefreshCoeffs()) {
            dsp.updateHighShelf(params.eqFreqHz, params.eqGainDb)
          }
          val out = dsp.processSample(audIn)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.MIXER -> {
          val channels = params.mixerChannels.coerceIn(2, 6)
          var mixSum = 0f
          for (idx in 1..channels) {
            val altId = when (idx) {
              1 -> "in_a"
              2 -> "in_b"
              else -> null
            }
            val (sig, _) = sumPort("in_$idx", altId)
            val gain =
              params.mixerGains.getOrNull(idx - 1)
                ?: when (idx) {
                  1 -> params.gainA
                  2 -> params.gainB
                  else -> 0.75f
                }
            mixSum += sig * gain
          }
          val out = mixSum * params.ampMasterVol.coerceIn(0f, 1.5f)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.DELAY -> {
          val dsp = delays.getOrPut(module.id) { DelayDsp(sampleRate) }
          val (audIn, _) = sumPort("in")
          val out = dsp.process(params, audIn)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.REVERB -> {
          val dsp = reverbs.getOrPut(module.id) { ReverbDsp(sampleRate) }
          val (audIn, _) = sumPort("in")
          val out = dsp.process(params, audIn)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.VOLUME_CONTROL -> {
          val dsp = volumeControls.getOrPut(module.id) { VolumeControlDsp() }
          val (audIn, _) = sumPort("in")
          val (cv, _) = sumPort("cv")
          val out = dsp.process(params, audIn, cv)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.BITCRUSHER -> {
          val dsp = bitcrushers.getOrPut(module.id) { BitcrusherDsp() }
          val (audIn, _) = sumPort("in")
          val out = dsp.process(params, audIn)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.NOISE_GATE -> {
          val dsp = noiseGates.getOrPut(module.id) { NoiseGateDsp(sampleRate) }
          val (audIn, _) = sumPort("in")
          val out = dsp.process(params, audIn)
          portValues["${module.id}:out"] = out
          recordEnergy(out)
        }
        ModuleType.AUDIO_OUT -> {
          val (audIn, hasInput) = sumPort("in")
          if (hasInput) outConnected = true
          val revDsp = outReverbs.getOrPut(module.id) { ReverbDsp(sampleRate) }
          val reverbed =
            if (!params.muted && hasInput && params.reverbMix > 0.005f) {
              revDsp.process(audIn, params.reverbSize, params.reverbDamping, params.reverbMix)
            } else {
              audIn
            }
          val scaled =
            if (params.muted || !hasInput) 0f
            else tanh((reverbed * params.masterGain).toDouble()).toFloat() * 0.88f
          portValues["${module.id}:out"] = scaled
          masterOutSample += scaled
          recordEnergy(scaled)
        }
      }
    }

    return SampleEvalResult(masterOutSample, outConnected)
  }

  companion object {
    fun compileGraph(modules: List<SynthModule>, wires: List<WireConnection>): CompiledGraph {
      val ordered = topologicalSort(modules, wires)
      val incoming = HashMap<String, MutableMap<String, MutableList<WireConnection>>>()
      for (w in wires) {
        val normalizedToPort =
          if (modules.find { it.id == w.toModuleId }?.type == ModuleType.MIXER) {
            when (w.toPortId) {
              "in_a" -> "in_1"
              "in_b" -> "in_2"
              else -> w.toPortId
            }
          } else {
            w.toPortId
          }
        val byModule = incoming.getOrPut(w.toModuleId) { HashMap() }
        val list = byModule.getOrPut(normalizedToPort) { ArrayList() }
        list.add(w)
      }
      return CompiledGraph(ordered, incoming)
    }

    private fun topologicalSort(
      modules: List<SynthModule>,
      wires: List<WireConnection>,
    ): List<SynthModule> {
      if (modules.isEmpty()) return emptyList()
      val byId = modules.associateBy { it.id }
      val inDegree = HashMap<String, Int>(modules.size)
      val adj = HashMap<String, MutableList<String>>(modules.size)
      for (m in modules) {
        inDegree[m.id] = 0
        adj[m.id] = ArrayList()
      }
      for (w in wires) {
        if (w.fromModuleId != w.toModuleId && byId.containsKey(w.fromModuleId) && byId.containsKey(w.toModuleId)) {
          adj[w.fromModuleId]?.add(w.toModuleId)
          inDegree[w.toModuleId] = (inDegree[w.toModuleId] ?: 0) + 1
        }
      }

      val queue = ArrayDeque<String>()
      for (m in modules) {
        if ((inDegree[m.id] ?: 0) == 0) {
          queue.addLast(m.id)
        }
      }

      val sorted = ArrayList<SynthModule>(modules.size)
      val visited = HashSet<String>(modules.size)
      while (queue.isNotEmpty()) {
        val id = queue.removeFirst()
        if (!visited.add(id)) continue
        byId[id]?.let { sorted.add(it) }
        for (next in adj[id].orEmpty()) {
          val deg = (inDegree[next] ?: 1) - 1
          inDegree[next] = deg
          if (deg <= 0) {
            queue.addLast(next)
          }
        }
      }

      for (m in modules) {
        if (visited.add(m.id)) {
          sorted.add(m)
        }
      }
      return sorted
    }
  }
}

/**
 * Isolates and executes a user-designed Custom Amplifier SubCircuit (CircuitJS Subcircuit equivalent).
 */
internal class SubCircuitDsp(
  sampleRate: Float,
  depth: Int,
) {
  private val runner = DspGraphRunner(sampleRate, depth)
  private val pitchShifter = PitchShifterDsp(sampleRate)
  private val bassEq = BiquadDsp(sampleRate)
  private val trebleEq = BiquadDsp(sampleRate)
  private val emptyPulses = HashMap<String, Boolean>(0)

  private var cachedDef: CustomAmpDefinition? = null
  private var cachedGraph: CompiledGraph? = null
  private val paramMap = HashMap<String, ModuleParams>()
  private val injectedMap = HashMap<String, Float>()
  private val outMap = HashMap<String, Float>()

  fun process(
    def: CustomAmpDefinition,
    outerParams: ModuleParams,
    externalInputs: Map<String, Float>,
  ): Map<String, Float> {
    if (cachedDef !== def || cachedGraph == null) {
      cachedDef = def
      cachedGraph = DspGraphRunner.compileGraph(def.internalModules, def.internalWires)
      paramMap.clear()
      for (m in def.internalModules) {
        paramMap[m.id] = m.params
      }
      runner.retainActiveIds(def.internalModules.map { it.id }.toSet())
    }
    val graph = cachedGraph ?: return emptyMap()

    injectedMap.clear()
    for ((extPortId, targets) in def.inputRoutes) {
      val v = externalInputs[extPortId] ?: 0f
      for (t in targets) {
        val key = "${t.moduleId}:${t.portId}"
        injectedMap[key] = (injectedMap[key] ?: 0f) + v
      }
    }

    runner.evaluateSample(
      graph = graph,
      latestParams = paramMap,
      micSample = 0f,
      audioFileBuffers = emptyMap(),
      pendingPulses = emptyPulses,
      ampSpeedMult = 1f,
      hasLoadedFile = false,
      injectedInputs = injectedMap,
    )

    if (bassEq.shouldRefreshCoeffs()) {
      bassEq.updateLowShelf(105f, outerParams.ampBassDb)
      trebleEq.updateHighShelf(4200f, outerParams.ampTrebleDb)
    }

    outMap.clear()
    for (idx in 1..def.outputCount.coerceIn(1, 3)) {
      val outKey = "out_$idx"
      val target = def.outputRoutes[outKey]
      val raw =
        if (target != null) runner.portValues["${target.moduleId}:${target.portId}"] ?: 0f
        else 0f
      val post =
        if (idx == 1) {
          val pitched = pitchShifter.shiftSample(raw, outerParams.ampPitchSemitones)
          val eq = trebleEq.processSample(bassEq.processSample(pitched))
          (tanh((eq * outerParams.driveGain.coerceIn(0.25f, 6f)).toDouble()).toFloat() * outerParams.ampMasterVol)
            .coerceIn(-1.4f, 1.4f)
        } else {
          (raw * outerParams.ampMasterVol).coerceIn(-1.4f, 1.4f)
        }
      outMap[outKey] = post
    }
    return outMap
  }
}

class AudioCircuitEngine {
  companion object {
    const val SAMPLE_RATE = 44100
    private const val BLOCK_SIZE = 256
    private const val SCOPE_SIZE = 160
  }

  private val running = AtomicBoolean(false)
  private val micEnabled = AtomicBoolean(false)
  private val micPermissionGranted = AtomicBoolean(false)

  private val compiledGraphRef = AtomicReference(CompiledGraph(emptyList(), emptyMap()))
  private val latestParams = ConcurrentHashMap<String, ModuleParams>()
  private val pendingPulses = ConcurrentHashMap<String, Boolean>()
  private val audioFileBuffers = ConcurrentHashMap<String, FloatArray>()

  private val runner = DspGraphRunner(SAMPLE_RATE.toFloat(), depth = 0)

  private val micRing = FloatArray(4096)
  @Volatile private var micWritePos = 0
  private var micReadPos = 0

  private var audioThread: Thread? = null
  private var micThread: Thread? = null

  private val _telemetry = MutableStateFlow(AudioTelemetry())
  val telemetry: StateFlow<AudioTelemetry> = _telemetry.asStateFlow()

  private var lastTelemetryMs = 0L
  private val scopeBuffer = FloatArray(SCOPE_SIZE)
  private var scopeWriteIdx = 0
  private val modulePeakHold = ConcurrentHashMap<String, Float>()
  private val visualizerScopes = ConcurrentHashMap<String, FloatArray>()
  private var smoothedBeatAvg = 0.05f
  private var beatPulseHold = 0f

  fun setAudioFileBuffer(moduleId: String, samples: FloatArray) {
    audioFileBuffers[moduleId] = samples
    runner.resetAudioFile(moduleId)
  }

  fun snapshotAudioFileBuffers(): Map<String, FloatArray> = HashMap(audioFileBuffers)

  fun getAudioFileBuffer(moduleId: String): FloatArray? = audioFileBuffers[moduleId]

  fun restartAudioFile(moduleId: String) {
    runner.resetAudioFile(moduleId)
  }

  fun renderOfflineWavSamples(
    modules: List<SynthModule>,
    wires: List<WireConnection>,
    durationSec: Float = 6f,
  ): FloatArray {
    val clampedSec = durationSec.coerceIn(1f, 30f)
    val totalSamples = (SAMPLE_RATE * clampedSec).toInt()
    val out = FloatArray(totalSamples)
    val offlineRunner = DspGraphRunner(SAMPLE_RATE.toFloat(), depth = 0)
    val graph = DspGraphRunner.compileGraph(modules, wires)
    val paramsMap = HashMap<String, ModuleParams>(modules.size)
    val pulses = HashMap<String, Boolean>()
    var ampSpeedMult = 1f
    var hasLoadedFile = false
    for (m in modules) {
      paramsMap[m.id] = m.params
      if (m.type == ModuleType.AMPLIFIER_MACHINE) {
        ampSpeedMult = m.params.ampSpeed
      }
      if (m.type == ModuleType.ENVELOPE || m.type == ModuleType.KICK_DRUM) {
        pulses[m.id] = true
      }
      if ((m.type == ModuleType.AUDIO_FILE ||
          (m.type == ModuleType.AUDIO_IN && m.params.inputSource == InputSourceMode.AUDIO_FILE)) &&
        audioFileBuffers.containsKey(m.id)
      ) {
        hasLoadedFile = true
      }
    }
    val localBuffers = snapshotAudioFileBuffers()
    val fadeLen = 660
    for (i in 0 until totalSamples) {
      val eval =
        offlineRunner.evaluateSample(
          graph = graph,
          latestParams = paramsMap,
          micSample = 0f,
          audioFileBuffers = localBuffers,
          pendingPulses = pulses,
          ampSpeedMult = ampSpeedMult,
          hasLoadedFile = hasLoadedFile,
        )
      val fadeIn = if (i < fadeLen) i / fadeLen.toFloat() else 1f
      val fadeOut = if (i > totalSamples - fadeLen) (totalSamples - i) / fadeLen.toFloat() else 1f
      out[i] = (tanh(eval.masterOutSample.toDouble()).toFloat() * fadeIn * fadeOut).coerceIn(-1f, 1f)
    }
    return out
  }

  fun updateCircuit(modules: List<SynthModule>, wires: List<WireConnection>) {
    val activeIds = HashSet<String>(modules.size)
    for (m in modules) {
      activeIds.add(m.id)
      latestParams[m.id] = m.params
    }

    val wantsMic =
      modules.any { it.type == ModuleType.AUDIO_IN && it.params.inputSource == InputSourceMode.MICROPHONE }
    micEnabled.set(wantsMic && micPermissionGranted.get())

    runner.retainActiveIds(activeIds)
    compiledGraphRef.set(DspGraphRunner.compileGraph(modules, wires))
  }

  fun updateParamsOnly(modules: List<SynthModule>) {
    for (m in modules) {
      latestParams[m.id] = m.params
    }
    val wantsMic =
      modules.any { it.type == ModuleType.AUDIO_IN && it.params.inputSource == InputSourceMode.MICROPHONE }
    micEnabled.set(wantsMic && micPermissionGranted.get())
  }

  fun triggerEnvelope(moduleId: String) {
    pendingPulses[moduleId] = true
  }

  fun triggerAllEnvelopes(modules: List<SynthModule>) {
    for (m in modules) {
      if (m.type == ModuleType.ENVELOPE) {
        pendingPulses[m.id] = true
      }
    }
  }

  fun setMicPermissionGranted(granted: Boolean) {
    micPermissionGranted.set(granted)
    if (granted && running.get()) {
      ensureMicThreadRunning()
    }
  }

  fun start() {
    if (running.getAndSet(true)) return
    runner.portValues.clear()
    audioThread =
      Thread(::audioLoop, "WaveCircuitAudioThread").apply {
        isDaemon = true
        start()
      }
    if (micPermissionGranted.get()) {
      ensureMicThreadRunning()
    }
  }

  fun stop() {
    running.set(false)
    audioThread?.join(300)
    audioThread = null
    micThread?.join(300)
    micThread = null
    _telemetry.value = _telemetry.value.copy(isRunning = false, micActive = false, outputPeak = 0f)
  }

  private fun ensureMicThreadRunning() {
    if (micThread?.isAlive == true) return
    micThread =
      Thread(::micCaptureLoop, "WaveCircuitMicThread").apply {
        isDaemon = true
        start()
      }
  }

  @SuppressLint("MissingPermission")
  private fun micCaptureLoop() {
    Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
    val minBuf =
      AudioRecord.getMinBufferSize(
        SAMPLE_RATE,
        AudioFormat.CHANNEL_IN_MONO,
        AudioFormat.ENCODING_PCM_FLOAT,
      )
    if (minBuf <= 0) return

    val recorder =
      try {
        AudioRecord(
          MediaRecorder.AudioSource.MIC,
          SAMPLE_RATE,
          AudioFormat.CHANNEL_IN_MONO,
          AudioFormat.ENCODING_PCM_FLOAT,
          maxOf(minBuf, BLOCK_SIZE * 4),
        )
      } catch (_: Throwable) {
        return
      }

    if (recorder.state != AudioRecord.STATE_INITIALIZED) {
      recorder.release()
      return
    }

    val temp = FloatArray(BLOCK_SIZE)
    try {
      recorder.startRecording()
      while (running.get() && micPermissionGranted.get()) {
        val read = recorder.read(temp, 0, temp.size, AudioRecord.READ_BLOCKING)
        if (read > 0) {
          var pos = micWritePos
          for (i in 0 until read) {
            micRing[pos] = temp[i]
            pos = (pos + 1) % micRing.size
          }
          micWritePos = pos
        }
      }
    } catch (_: Throwable) {
    } finally {
      try {
        recorder.stop()
      } catch (_: Throwable) {}
      recorder.release()
    }
  }

  private fun audioLoop() {
    Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
    val minBytes =
      AudioTrack.getMinBufferSize(
        SAMPLE_RATE,
        AudioFormat.CHANNEL_OUT_MONO,
        AudioFormat.ENCODING_PCM_FLOAT,
      )
    val bufferBytes = maxOf(minBytes * 2, BLOCK_SIZE * 4 * 4)

    val track =
      try {
        AudioTrack.Builder()
          .setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_MEDIA)
              .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
              .build()
          )
          .setAudioFormat(
            AudioFormat.Builder()
              .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
              .setSampleRate(SAMPLE_RATE)
              .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
              .build()
          )
          .setBufferSizeInBytes(bufferBytes)
          .setTransferMode(AudioTrack.MODE_STREAM)
          .build()
      } catch (_: Throwable) {
        running.set(false)
        return
      }

    val outBlock = FloatArray(BLOCK_SIZE)
    val moduleEnergy = HashMap<String, Float>(32)
    val wireEnergy = HashMap<String, Float>(64)
    var startupFadeSamples = 882 // 20ms soft ramp-in to prevent click/spike on play

    try {
      track.play()
      while (running.get()) {
        val graph = compiledGraphRef.get()
        moduleEnergy.clear()
        wireEnergy.clear()
        var blockPeak = 0f
        var outConnected = false

        var ampSpeedMult = 1f
        var hasLoadedFile = false
        for (m in graph.modulesInOrder) {
          val p = latestParams[m.id] ?: m.params
          if (m.type == ModuleType.AMPLIFIER_MACHINE) {
            ampSpeedMult = p.ampSpeed
          }
          if ((m.type == ModuleType.AUDIO_FILE ||
              (m.type == ModuleType.AUDIO_IN && p.inputSource == InputSourceMode.AUDIO_FILE)) &&
            audioFileBuffers.containsKey(m.id)
          ) {
            hasLoadedFile = true
          }
        }

        for (sampleIdx in 0 until BLOCK_SIZE) {
          val micSample =
            if (micEnabled.get() && micReadPos != micWritePos) {
              val v = micRing[micReadPos]
              micReadPos = (micReadPos + 1) % micRing.size
              v
            } else {
              micReadPos = micWritePos
              0f
            }

          val eval =
            runner.evaluateSample(
              graph = graph,
              latestParams = latestParams,
              micSample = micSample,
              audioFileBuffers = audioFileBuffers,
              pendingPulses = pendingPulses,
              ampSpeedMult = ampSpeedMult,
              hasLoadedFile = hasLoadedFile,
              moduleEnergy = moduleEnergy,
              wireEnergy = wireEnergy,
            )
          if (eval.outConnected) outConnected = true

          val fadeGain =
            if (startupFadeSamples > 0) {
              val g = 1f - (startupFadeSamples / 882f)
              startupFadeSamples--
              g
            } else {
              1f
            }
          val finalOut = tanh(eval.masterOutSample.toDouble()).toFloat() * fadeGain
          outBlock[sampleIdx] = finalOut
          val absVal = abs(finalOut)
          if (absVal > blockPeak) blockPeak = absVal

          if ((sampleIdx and 1) == 0) {
            scopeBuffer[scopeWriteIdx] = finalOut
            scopeWriteIdx = (scopeWriteIdx + 1) % SCOPE_SIZE
          }
          if ((sampleIdx and 3) == 0) {
            for (m in graph.modulesInOrder) {
              if (m.type == ModuleType.VISUALIZER || m.type == ModuleType.AUDIO_OUT) {
                val arr = visualizerScopes.getOrPut(m.id) { FloatArray(64) }
                val sig = runner.portValues["${m.id}:out"] ?: 0f
                arr[(sampleIdx shr 2) % 64] = sig
              }
            }
          }
        }

        track.write(outBlock, 0, BLOCK_SIZE, AudioTrack.WRITE_BLOCKING)

        val now = System.currentTimeMillis()
        if (now - lastTelemetryMs >= 50L) {
          lastTelemetryMs = now
          val orderedScope = FloatArray(SCOPE_SIZE)
          val start = scopeWriteIdx
          for (i in 0 until SCOPE_SIZE) {
            orderedScope[i] = scopeBuffer[(start + i) % SCOPE_SIZE]
          }
          val modRms = HashMap<String, Float>(moduleEnergy.size)
          val modPeaks = HashMap<String, Float>(moduleEnergy.size)
          for ((k, v) in moduleEnergy) {
            val rms = sqrt(v / BLOCK_SIZE).coerceIn(0f, 1.5f)
            modRms[k] = rms
            val prevPeak = modulePeakHold[k] ?: 0f
            val nextPeak = if (rms >= prevPeak) rms else (prevPeak * 0.86f).coerceAtLeast(rms)
            modulePeakHold[k] = nextPeak
            modPeaks[k] = nextPeak
          }
          modulePeakHold.keys.retainAll(moduleEnergy.keys)
          visualizerScopes.keys.retainAll(moduleEnergy.keys)

          val wireRms = HashMap<String, Float>(wireEnergy.size)
          for ((k, v) in wireEnergy) {
            wireRms[k] = sqrt(v / BLOCK_SIZE).coerceIn(0f, 1.5f)
          }

          smoothedBeatAvg = smoothedBeatAvg * 0.90f + blockPeak * 0.10f
          val transient = ((blockPeak - smoothedBeatAvg * 1.15f) * 3.4f).coerceIn(0f, 1f)
          beatPulseHold = maxOf(transient, beatPulseHold * 0.80f)

          val visWaves = HashMap<String, FloatArray>(visualizerScopes.size)
          for ((k, arr) in visualizerScopes) {
            visWaves[k] = arr.copyOf()
          }

          _telemetry.value =
            AudioTelemetry(
              waveform = orderedScope,
              moduleLevels = modRms,
              modulePeaks = modPeaks,
              moduleWaveforms = visWaves,
              wireLevels = wireRms,
              outputPeak = blockPeak,
              beatPulse = beatPulseHold,
              isRunning = true,
              micActive = micEnabled.get(),
              audioOutConnected = outConnected,
              sampleRate = SAMPLE_RATE,
            )
        }
      }
    } catch (_: Throwable) {
    } finally {
      try {
        track.stop()
      } catch (_: Throwable) {}
      track.release()
    }
  }
}
