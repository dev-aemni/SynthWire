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
  val filePositionsSec: Map<String, Float> = emptyMap(),
  val fileDurationsSec: Map<String, Float> = emptyMap(),
  val moduleMeters: Map<String, Float> = emptyMap(),
  val outputPeak: Float = 0f,
  val beatPulse: Float = 0f,
  val isRunning: Boolean = false,
  val micActive: Boolean = false,
  val audioOutConnected: Boolean = false,
  val sampleRate: Int = 44100,
)

internal class CompiledNode(
  val nodeIndex: Int,
  val moduleId: String,
  val type: ModuleType,
  val defaultParams: ModuleParams,
  val inSrcSlots: Array<IntArray>,
  val inWireIndices: Array<IntArray>,
  val inHasConnection: BooleanArray,
  val outSlots: IntArray,
  val injectedOffset: Int,
  val inputPortCount: Int,
)

internal class CompiledGraph(
  val nodes: Array<CompiledNode>,
  val wireIds: Array<String>,
  val totalPortSlots: Int,
  val totalInputSlots: Int,
  val portLookup: Map<String, Int>,
  val slotIsLeftOnly: BooleanArray = BooleanArray(totalPortSlots),
  val slotIsRightOnly: BooleanArray = BooleanArray(totalPortSlots),
)

/**
 * Zero-allocation, flat-slot DSP graph evaluator used by both the main audio engine and Custom Amp SubCircuits.
 * Unconnected floating modules (that do not feed any active sink) are culled during compilation.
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
  private val compressors = ConcurrentHashMap<String, CompressorDsp>()
  private val chorusPhasers = ConcurrentHashMap<String, ChorusPhaserDsp>()
  private val graphicEqs = ConcurrentHashMap<String, GraphicEqDsp>()
  private val limiters = ConcurrentHashMap<String, LimiterDsp>()
  private val tremolos = ConcurrentHashMap<String, TremoloDsp>()
  private val stereoDividers = ConcurrentHashMap<String, StereoDividerDsp>()
  private val smoothers = ConcurrentHashMap<String, SmootherDsp>()
  private val harmonicExciters = ConcurrentHashMap<String, HarmonicExciterDsp>()
  private val shimmerVerbs = ConcurrentHashMap<String, ShimmerVerbDsp>()
  private val studioMonitors = ConcurrentHashMap<String, StudioMonitorDsp>()
  private val ribbonTweeters = ConcurrentHashMap<String, TweeterRibbonDsp>()
  private val filePlayers = ConcurrentHashMap<String, AudioFilePlayerDsp>()
  private val filters = ConcurrentHashMap<String, BiquadDsp>()
  private val delays = ConcurrentHashMap<String, DelayDsp>()
  private val reverbs = ConcurrentHashMap<String, ReverbDsp>()
  private val outReverbs = ConcurrentHashMap<String, ReverbDsp>()
  private val outReverbsR = ConcurrentHashMap<String, ReverbDsp>()
  private val volumeControls = ConcurrentHashMap<String, VolumeControlDsp>()
  private val audioInputs = ConcurrentHashMap<String, AudioInputDsp>()

  private var boundGraph: CompiledGraph? = null
  private var boundDsps: Array<Any?> = emptyArray()
  var slotValues = FloatArray(64)
    private set
  var slotValuesR = FloatArray(64)
    private set

  private var tempSubInputs = FloatArray(4)

  fun clearSlotValues() {
    slotValues.fill(0f)
    slotValuesR.fill(0f)
  }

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
    outReverbsR.keys.retainAll(activeIds)
    volumeControls.keys.retainAll(activeIds)
    bitcrushers.keys.retainAll(activeIds)
    noiseGates.keys.retainAll(activeIds)
    compressors.keys.retainAll(activeIds)
    chorusPhasers.keys.retainAll(activeIds)
    graphicEqs.keys.retainAll(activeIds)
    limiters.keys.retainAll(activeIds)
    tremolos.keys.retainAll(activeIds)
    stereoDividers.keys.retainAll(activeIds)
    smoothers.keys.retainAll(activeIds)
    harmonicExciters.keys.retainAll(activeIds)
    shimmerVerbs.keys.retainAll(activeIds)
    studioMonitors.keys.retainAll(activeIds)
    ribbonTweeters.keys.retainAll(activeIds)
    audioInputs.keys.retainAll(activeIds)
  }

  fun resetAudioFile(moduleId: String) {
    filePlayers[moduleId]?.reset()
    audioInputs[moduleId]?.resetFile()
  }

  fun seekAudioFile(moduleId: String, fraction: Float, buffer: FloatArray?) {
    filePlayers.getOrPut(moduleId) { AudioFilePlayerDsp() }.seekFraction(fraction, buffer)
    audioInputs.getOrPut(moduleId) { AudioInputDsp(sampleRate) }.seekFileFraction(fraction, buffer)
  }

  fun collectFilePositions(
    modules: List<SynthModule>,
    buffers: Map<String, FloatArray>,
  ): Pair<Map<String, Float>, Map<String, Float>> {
    val pos = HashMap<String, Float>(4)
    val dur = HashMap<String, Float>(4)
    for (i in modules.indices) {
      val m = modules[i]
      val buf = buffers[m.id] ?: continue
      if (m.type == ModuleType.AUDIO_FILE) {
        val fp = filePlayers[m.id]
        pos[m.id] = fp?.currentSec(sampleRate) ?: 0f
        dur[m.id] = buf.size.toFloat() / sampleRate
      } else if (m.type == ModuleType.AUDIO_IN) {
        val ai = audioInputs[m.id]
        pos[m.id] = ai?.currentFileSec() ?: 0f
        dur[m.id] = buf.size.toFloat() / sampleRate
      }
    }
    return pos to dur
  }

  fun collectModuleMeters(nodes: Array<CompiledNode>): Map<String, Float> {
    var result: HashMap<String, Float>? = null
    for (i in nodes.indices) {
      val n = nodes[i]
      when (n.type) {
        ModuleType.COMPRESSOR -> {
          val gr = compressors[n.moduleId]?.gainReductionDb ?: 0f
          if (result == null) result = HashMap(4)
          result[n.moduleId] = (gr / 24f).coerceIn(0f, 1f)
        }
        ModuleType.LIMITER -> {
          val red = limiters[n.moduleId]?.reductionNorm ?: 0f
          if (result == null) result = HashMap(4)
          result[n.moduleId] = red.coerceIn(0f, 1f)
        }
        ModuleType.SMOOTHER -> {
          val sup = smoothers[n.moduleId]?.suppressionNorm ?: 0f
          if (result == null) result = HashMap(4)
          result[n.moduleId] = sup.coerceIn(0f, 1f)
        }
        else -> Unit
      }
    }
    return result ?: emptyMap()
  }

  private fun ensureBound(graph: CompiledGraph) {
    if (boundGraph === graph) return
    boundGraph = graph
    if (slotValues.size < graph.totalPortSlots) {
      val sz = graph.totalPortSlots.coerceAtLeast(16)
      slotValues = FloatArray(sz)
      slotValuesR = FloatArray(sz)
    } else {
      slotValues.fill(0f)
      slotValuesR.fill(0f)
    }
    val nodes = graph.nodes
    val dsps = arrayOfNulls<Any?>(nodes.size)
    for (i in nodes.indices) {
      val n = nodes[i]
      dsps[i] =
        when (n.type) {
          ModuleType.AUDIO_IN -> audioInputs.getOrPut(n.moduleId) { AudioInputDsp(sampleRate) }
          ModuleType.AUDIO_FILE -> filePlayers.getOrPut(n.moduleId) { AudioFilePlayerDsp() }
          ModuleType.KICK_DRUM -> kickDrums.getOrPut(n.moduleId) { KickDrumDsp(sampleRate) }
          ModuleType.AMPLIFIER_MACHINE -> amplifiers.getOrPut(n.moduleId) { AmplifierMachineDsp(sampleRate) }
          ModuleType.CLASS_A_AMP -> classAAmps.getOrPut(n.moduleId) { ClassAAmpDsp(sampleRate) }
          ModuleType.CLASS_D_AMP -> classDAmps.getOrPut(n.moduleId) { ClassDAmpDsp(sampleRate) }
          ModuleType.FUZZ_AMP -> fuzzAmps.getOrPut(n.moduleId) { FuzzAmpDsp(sampleRate) }
          ModuleType.BRIDGE_AMP -> bridgeAmps.getOrPut(n.moduleId) { BridgeAmpDsp(sampleRate) }
          ModuleType.OPAMP -> opAmps.getOrPut(n.moduleId) { OpAmpDsp() }
          ModuleType.CUSTOM_AMP -> subCircuits.getOrPut(n.moduleId) { SubCircuitDsp(sampleRate, depth + 1) }
          ModuleType.PITCH_SHIFTER -> pitchShifters.getOrPut(n.moduleId) { PitchShifterDsp(sampleRate) }
          ModuleType.WOOFER -> woofers.getOrPut(n.moduleId) { WooferDsp(sampleRate) }
          ModuleType.SUBWOOFER -> subwoofers.getOrPut(n.moduleId) { SubwooferDsp(sampleRate) }
          ModuleType.VISUALIZER -> null
          ModuleType.SIGNAL_SPLITTER -> splitters.getOrPut(n.moduleId) { SignalSplitterDsp(sampleRate) }
          ModuleType.AC_GENERATOR -> acGenerators.getOrPut(n.moduleId) { AcGeneratorDsp(sampleRate) }
          ModuleType.OSCILLATOR -> oscillators.getOrPut(n.moduleId) { OscillatorDsp(sampleRate) }
          ModuleType.LFO -> lfos.getOrPut(n.moduleId) { LfoDsp(sampleRate) }
          ModuleType.ENVELOPE -> envelopes.getOrPut(n.moduleId) { EnvelopeDsp(sampleRate) }
          ModuleType.PREAMP -> preamps.getOrPut(n.moduleId) { PreampDsp() }
          ModuleType.POTENTIOMETER -> pots.getOrPut(n.moduleId) { PotentiometerDsp() }
          ModuleType.RESISTOR -> resistors.getOrPut(n.moduleId) { ResistorDsp() }
          ModuleType.CAPACITOR_NP -> nonPolCaps.getOrPut(n.moduleId) { CapacitorDsp(sampleRate, polarized = false) }
          ModuleType.CAPACITOR_POL -> polCaps.getOrPut(n.moduleId) { CapacitorDsp(sampleRate, polarized = true) }
          ModuleType.INDUCTOR -> inductors.getOrPut(n.moduleId) { InductorDsp(sampleRate) }
          ModuleType.NPN_TRANSISTOR -> npnTransistors.getOrPut(n.moduleId) { NpnTransistorDsp() }
          ModuleType.DIODE_CLIPPER -> diodeClippers.getOrPut(n.moduleId) { DiodeClipperDsp() }
          ModuleType.ZENER_DIODE -> zenerDiodes.getOrPut(n.moduleId) { ZenerDiodeDsp() }
          ModuleType.LED_DIODE -> ledDiodes.getOrPut(n.moduleId) { LedDiodeDsp() }
          ModuleType.SWITCH_SPDT -> spdtSwitches.getOrPut(n.moduleId) { SwitchSpdtDsp() }
          ModuleType.TRANSFORMER -> transformers.getOrPut(n.moduleId) { TransformerDsp(sampleRate) }
          ModuleType.SPEAKER_CAB -> speakerCabs.getOrPut(n.moduleId) { SpeakerCabDsp(sampleRate) }
          ModuleType.FILTER,
          ModuleType.BASS,
          ModuleType.TREBLE -> filters.getOrPut(n.moduleId) { BiquadDsp(sampleRate) }
          ModuleType.MIXER -> null
          ModuleType.DELAY -> delays.getOrPut(n.moduleId) { DelayDsp(sampleRate) }
          ModuleType.REVERB -> reverbs.getOrPut(n.moduleId) { ReverbDsp(sampleRate) }
          ModuleType.VOLUME_CONTROL -> volumeControls.getOrPut(n.moduleId) { VolumeControlDsp() }
          ModuleType.BITCRUSHER -> bitcrushers.getOrPut(n.moduleId) { BitcrusherDsp() }
          ModuleType.NOISE_GATE -> noiseGates.getOrPut(n.moduleId) { NoiseGateDsp(sampleRate) }
          ModuleType.COMPRESSOR -> compressors.getOrPut(n.moduleId) { CompressorDsp(sampleRate) }
          ModuleType.CHORUS_PHASER -> chorusPhasers.getOrPut(n.moduleId) { ChorusPhaserDsp(sampleRate) }
          ModuleType.GRAPHIC_EQ -> graphicEqs.getOrPut(n.moduleId) { GraphicEqDsp(sampleRate) }
          ModuleType.LIMITER -> limiters.getOrPut(n.moduleId) { LimiterDsp(sampleRate) }
          ModuleType.TREMOLO -> tremolos.getOrPut(n.moduleId) { TremoloDsp(sampleRate) }
          ModuleType.STEREO_DIVIDER -> stereoDividers.getOrPut(n.moduleId) { StereoDividerDsp() }
          ModuleType.SMOOTHER -> smoothers.getOrPut(n.moduleId) { SmootherDsp(sampleRate) }
          ModuleType.HARMONIC_EXCITER -> harmonicExciters.getOrPut(n.moduleId) { HarmonicExciterDsp(sampleRate) }
          ModuleType.SHIMMER_VERB -> shimmerVerbs.getOrPut(n.moduleId) { ShimmerVerbDsp(sampleRate) }
          ModuleType.STUDIO_MONITOR -> studioMonitors.getOrPut(n.moduleId) { StudioMonitorDsp(sampleRate) }
          ModuleType.TWEETER_RIBBON -> ribbonTweeters.getOrPut(n.moduleId) { TweeterRibbonDsp(sampleRate) }
          ModuleType.AUDIO_OUT -> {
            outReverbsR.getOrPut(n.moduleId) { ReverbDsp(sampleRate) }
            outReverbs.getOrPut(n.moduleId) { ReverbDsp(sampleRate) }
          }
        }
    }
    boundDsps = dsps
  }

  @JvmField var lastMasterOutSample = 0f
  @JvmField var lastMasterOutL = 0f
  @JvmField var lastMasterOutR = 0f
  @JvmField var lastOutConnected = false

  fun evaluateSampleZeroAlloc(
    graph: CompiledGraph,
    nodeParams: Array<ModuleParams>,
    micSample: Float,
    nodeAudioBuffers: Array<FloatArray?>,
    pendingPulses: MutableMap<String, Boolean>,
    hasPendingPulses: Boolean,
    ampSpeedMult: Float,
    hasLoadedFile: Boolean,
    injectedInputs: FloatArray? = null,
    moduleEnergy: FloatArray? = null,
    wireEnergy: FloatArray? = null,
  ) {
    ensureBound(graph)
    val nodes = graph.nodes
    val dsps = boundDsps
    val slots = slotValues
    val slotsR = slotValuesR
    val isLeftOnly = graph.slotIsLeftOnly
    val isRightOnly = graph.slotIsRightOnly
    var masterOutL = 0f
    var masterOutR = 0f
    var outConnected = false

    for (i in nodes.indices) {
      val n = nodes[i]
      val params = nodeParams[i]
      val dsp = dsps[i]
      val inSrc = n.inSrcSlots
      val inWires = n.inWireIndices
      val outSlots = n.outSlots
      val injBase = n.injectedOffset

      fun sumPort(portIdx: Int): Float {
        var sum = if (injectedInputs != null) injectedInputs[injBase + portIdx] else 0f
        val srcs = inSrc[portIdx]
        if (srcs.isNotEmpty()) {
          val wires = inWires[portIdx]
          for (k in srcs.indices) {
            val sIdx = srcs[k]
            val v = if (isRightOnly[sIdx]) slotsR[sIdx] else slots[sIdx]
            sum += v
            if (wireEnergy != null) {
              val wIdx = wires[k]
              val vr = slotsR[sIdx]
              wireEnergy[wIdx] += maxOf(v * v, vr * vr)
            }
          }
        }
        return sum
      }

      fun sumPortR(portIdx: Int): Float {
        var sum = if (injectedInputs != null) injectedInputs[injBase + portIdx] else 0f
        val srcs = inSrc[portIdx]
        if (srcs.isNotEmpty()) {
          for (k in srcs.indices) {
            val sIdx = srcs[k]
            val v = if (isLeftOnly[sIdx]) slots[sIdx] else slotsR[sIdx]
            sum += v
          }
        }
        return sum
      }

      fun sumPortStereoL(portIdx: Int): Float {
        var sum = if (injectedInputs != null) injectedInputs[injBase + portIdx] else 0f
        val srcs = inSrc[portIdx]
        if (srcs.isNotEmpty()) {
          val wires = inWires[portIdx]
          for (k in srcs.indices) {
            val sIdx = srcs[k]
            val vl = slots[sIdx]
            sum += vl
            if (wireEnergy != null) {
              val vr = slotsR[sIdx]
              wireEnergy[wires[k]] += maxOf(vl * vl, vr * vr)
            }
          }
        }
        return sum
      }

      fun sumPortStereoR(portIdx: Int): Float {
        var sum = if (injectedInputs != null) injectedInputs[injBase + portIdx] else 0f
        val srcs = inSrc[portIdx]
        if (srcs.isNotEmpty()) {
          for (k in srcs.indices) {
            sum += slotsR[srcs[k]]
          }
        }
        return sum
      }

      fun writeMono(slotIdx: Int, v: Float) {
        slots[slotIdx] = v
        slotsR[slotIdx] = v
      }

      fun hasPortSignal(portIdx: Int): Boolean {
        if (n.inHasConnection[portIdx]) return true
        return injectedInputs != null && injectedInputs[injBase + portIdx] != 0f
      }

      var nodeEnergySample = 0f
      when (n.type) {
        ModuleType.AUDIO_IN -> {
          val d = dsp as AudioInputDsp
          d.processFast(params, micSample, nodeAudioBuffers[i], ampSpeedMult)
          writeMono(outSlots[0], d.outAudio)
          writeMono(outSlots[1], d.outGate)
          nodeEnergySample = d.outAudio
        }
        ModuleType.AUDIO_FILE -> {
          val d = dsp as AudioFilePlayerDsp
          d.processFast(params, nodeAudioBuffers[i], ampSpeedMult)
          writeMono(outSlots[0], d.outAudio)
          writeMono(outSlots[1], d.outGate)
          nodeEnergySample = d.outAudio
        }
        ModuleType.KICK_DRUM -> {
          val d = dsp as KickDrumDsp
          val trigCv = sumPort(0)
          val pulse = if (hasPendingPulses) (pendingPulses.remove(n.moduleId) == true) else false
          d.processFast(params, trigCv, pulse)
          writeMono(outSlots[0], d.outAudio)
          writeMono(outSlots[1], d.outGate)
          nodeEnergySample = d.outAudio
        }
        ModuleType.AMPLIFIER_MACHINE -> {
          val d = dsp as AmplifierMachineDsp
          val ch1 = sumPort(0)
          val ch2 = sumPort(1)
          val aux = sumPort(2)
          val pitchCv = sumPort(3)
          d.processFast(params, ch1, ch2, aux, pitchCv, hasLoadedFile)
          writeMono(outSlots[0], d.outMain)
          writeMono(outSlots[1], d.outSub)
          writeMono(outSlots[2], d.outPre)
          nodeEnergySample = d.outMain
        }
        ModuleType.CLASS_A_AMP -> {
          val d = dsp as ClassAAmpDsp
          d.processFast(params, sumPort(0), sumPort(1))
          writeMono(outSlots[0], d.outMain)
          writeMono(outSlots[1], d.outPre)
          nodeEnergySample = d.outMain
        }
        ModuleType.CLASS_D_AMP -> {
          val d = dsp as ClassDAmpDsp
          d.processFast(params, sumPort(0), sumPort(1))
          writeMono(outSlots[0], d.outMain)
          writeMono(outSlots[1], d.outSub)
          nodeEnergySample = d.outMain
        }
        ModuleType.FUZZ_AMP -> {
          val d = dsp as FuzzAmpDsp
          val out = d.process(params, sumPort(0), sumPort(1))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.BRIDGE_AMP -> {
          val d = dsp as BridgeAmpDsp
          d.processFast(params, sumPort(0), sumPort(1))
          writeMono(outSlots[0], d.outBtl)
          writeMono(outSlots[1], d.outInv)
          nodeEnergySample = d.outBtl
        }
        ModuleType.OPAMP -> {
          val d = dsp as OpAmpDsp
          val out = d.process(params, sumPort(0), sumPort(1))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.CUSTOM_AMP -> {
          val def = params.customAmpDef
          if (def == null || depth >= 3) {
            val out = (sumPort(0) * params.ampMasterVol).coerceIn(-1.4f, 1.4f)
            if (outSlots.isNotEmpty()) writeMono(outSlots[0], out)
            nodeEnergySample = out
          } else {
            val subDsp = dsp as SubCircuitDsp
            val inCount = def.inputCount.coerceIn(1, 4)
            if (tempSubInputs.size < inCount) tempSubInputs = FloatArray(inCount)
            for (idx in 0 until inCount) {
              tempSubInputs[idx] = if (idx < n.inputPortCount) sumPort(idx) else 0f
            }
            subDsp.processFast(def, params, tempSubInputs, inCount)
            var energyMax = 0f
            val outCount = minOf(def.outputCount.coerceIn(1, 3), outSlots.size)
            for (idx in 0 until outCount) {
              val outVal = subDsp.outChannels[idx]
              writeMono(outSlots[idx], outVal)
              val av = abs(outVal)
              if (av > energyMax) energyMax = av
            }
            nodeEnergySample = energyMax
          }
        }
        ModuleType.PITCH_SHIFTER -> {
          val d = dsp as PitchShifterDsp
          val out = d.process(params, sumPort(0), sumPort(1))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.WOOFER -> {
          val d = dsp as WooferDsp
          val out = d.process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.SUBWOOFER -> {
          val d = dsp as SubwooferDsp
          val out = d.process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.VISUALIZER -> {
          val audL = sumPortStereoL(0)
          val audR = sumPortStereoR(0)
          slots[outSlots[0]] = audL
          slotsR[outSlots[0]] = audR
          val peakSig = maxOf(abs(audL), abs(audR))
          writeMono(outSlots[1], if (peakSig * params.visualizerSensitivity > 0.35f) 1f else 0f)
          nodeEnergySample = peakSig
        }
        ModuleType.SIGNAL_SPLITTER -> {
          val d = dsp as SignalSplitterDsp
          d.processFast(params, sumPort(0))
          writeMono(outSlots[0], d.out1)
          writeMono(outSlots[1], d.out2)
          nodeEnergySample = maxOf(abs(d.out1), abs(d.out2))
        }
        ModuleType.AC_GENERATOR -> {
          val d = dsp as AcGeneratorDsp
          val out = d.process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.OSCILLATOR -> {
          val d = dsp as OscillatorDsp
          val out = d.process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.LFO -> {
          val d = dsp as LfoDsp
          val out = d.process(params)
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.ENVELOPE -> {
          val d = dsp as EnvelopeDsp
          val hasAud = hasPortSignal(0)
          val audIn = if (hasAud) sumPort(0) else 0f
          val gateCv = sumPort(1)
          val pulse = if (hasPendingPulses) (pendingPulses.remove(n.moduleId) == true) else false
          d.processFast(params, audIn, hasAud, gateCv, pulse)
          writeMono(outSlots[0], d.outAudio)
          writeMono(outSlots[1], d.outEnv)
          nodeEnergySample = if (hasAud) d.outAudio else d.outEnv
        }
        ModuleType.PREAMP -> {
          val out = (dsp as PreampDsp).process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.POTENTIOMETER -> {
          val out = (dsp as PotentiometerDsp).process(params, sumPort(0), sumPort(1))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.RESISTOR -> {
          val out = (dsp as ResistorDsp).process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.CAPACITOR_NP, ModuleType.CAPACITOR_POL -> {
          val out = (dsp as CapacitorDsp).process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.INDUCTOR -> {
          val out = (dsp as InductorDsp).process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.NPN_TRANSISTOR -> {
          val out = (dsp as NpnTransistorDsp).process(params, sumPort(0), sumPort(1))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.DIODE_CLIPPER -> {
          val out = (dsp as DiodeClipperDsp).process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.ZENER_DIODE -> {
          val out = (dsp as ZenerDiodeDsp).process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.LED_DIODE -> {
          val out = (dsp as LedDiodeDsp).process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.SWITCH_SPDT -> {
          val sw = dsp as SwitchSpdtDsp
          val outL = sw.process(params, sumPortStereoL(0))
          val outR = sw.process(params, sumPortStereoR(0))
          slots[outSlots[0]] = outL
          slotsR[outSlots[0]] = outR
          nodeEnergySample = maxOf(abs(outL), abs(outR))
        }
        ModuleType.TRANSFORMER -> {
          val out = (dsp as TransformerDsp).process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.SPEAKER_CAB -> {
          val out = (dsp as SpeakerCabDsp).process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.FILTER -> {
          val d = dsp as BiquadDsp
          val audIn = sumPort(0)
          val cutCv = sumPort(1)
          if (d.shouldRefreshCoeffs()) {
            d.updateFilter(params.filterMode, safeLogCutoff(params.cutoffHz, cutCv, params.cvDepth), params.resonance)
          }
          val out = d.processSample(audIn)
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.BASS -> {
          val d = dsp as BiquadDsp
          val audIn = sumPort(0)
          if (d.shouldRefreshCoeffs()) {
            d.updateLowShelf(params.eqFreqHz, params.eqGainDb)
          }
          val out = if (abs(params.eqGainDb) < 0.05f) audIn else d.processSample(audIn)
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.TREBLE -> {
          val d = dsp as BiquadDsp
          val audIn = sumPort(0)
          if (d.shouldRefreshCoeffs()) {
            d.updateHighShelf(params.eqFreqHz, params.eqGainDb)
          }
          val out = if (abs(params.eqGainDb) < 0.05f) audIn else d.processSample(audIn)
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.MIXER -> {
          val channels = params.mixerChannels.coerceIn(2, 6)
          var mixSumL = 0f
          var mixSumR = 0f
          for (ch in 0 until channels) {
            val sigL = if (ch < n.inputPortCount) sumPortStereoL(ch) else 0f
            val sigR = if (ch < n.inputPortCount) sumPortStereoR(ch) else 0f
            val gain =
              if (ch < params.mixerGains.size) params.mixerGains[ch]
              else when (ch) {
                0 -> params.gainA
                1 -> params.gainB
                else -> 0.75f
              }
            mixSumL += sigL * gain
            mixSumR += sigR * gain
          }
          val mGain = params.ampMasterVol.coerceIn(0f, 1.5f)
          val outL = mixSumL * mGain
          val outR = mixSumR * mGain
          slots[outSlots[0]] = outL
          slotsR[outSlots[0]] = outR
          nodeEnergySample = maxOf(abs(outL), abs(outR))
        }
        ModuleType.DELAY -> {
          val out = (dsp as DelayDsp).process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.REVERB -> {
          val out = (dsp as ReverbDsp).process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.VOLUME_CONTROL -> {
          val vc = dsp as VolumeControlDsp
          val cv = sumPort(1)
          val outL = vc.process(params, sumPortStereoL(0), cv)
          val outR = vc.process(params, sumPortStereoR(0), cv)
          slots[outSlots[0]] = outL
          slotsR[outSlots[0]] = outR
          nodeEnergySample = maxOf(abs(outL), abs(outR))
        }
        ModuleType.BITCRUSHER -> {
          val out = (dsp as BitcrusherDsp).process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.NOISE_GATE -> {
          val out = (dsp as NoiseGateDsp).process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.COMPRESSOR -> {
          val out = (dsp as CompressorDsp).process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.CHORUS_PHASER -> {
          val out = (dsp as ChorusPhaserDsp).process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.GRAPHIC_EQ -> {
          val out = (dsp as GraphicEqDsp).process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.LIMITER -> {
          val out = (dsp as LimiterDsp).process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.TREMOLO -> {
          val out = (dsp as TremoloDsp).process(params, sumPort(0), sumPort(1))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.STEREO_DIVIDER -> {
          val d = dsp as StereoDividerDsp
          d.processFast(params, sumPortStereoL(0), sumPortStereoR(0))
          // l_out carries strictly Left; r_out carries strictly Right; mix_out carries true stereo (L, R)
          slots[outSlots[0]] = d.outL
          slotsR[outSlots[0]] = 0f
          slots[outSlots[1]] = 0f
          slotsR[outSlots[1]] = d.outR
          slots[outSlots[2]] = d.outMixL
          slotsR[outSlots[2]] = d.outMixR
          nodeEnergySample = maxOf(abs(d.outL), abs(d.outR), abs(d.outMixL), abs(d.outMixR))
        }
        ModuleType.SMOOTHER -> {
          val out = (dsp as SmootherDsp).process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.HARMONIC_EXCITER -> {
          val out = (dsp as HarmonicExciterDsp).process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.SHIMMER_VERB -> {
          val out = (dsp as ShimmerVerbDsp).process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.STUDIO_MONITOR -> {
          val out = (dsp as StudioMonitorDsp).process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.TWEETER_RIBBON -> {
          val out = (dsp as TweeterRibbonDsp).process(params, sumPort(0))
          writeMono(outSlots[0], out)
          nodeEnergySample = out
        }
        ModuleType.AUDIO_OUT -> {
          val hasCenter = hasPortSignal(0)
          val hasL = n.inputPortCount > 1 && hasPortSignal(1)
          val hasR = n.inputPortCount > 2 && hasPortSignal(2)
          val hasInput = hasCenter || hasL || hasR
          if (hasInput) outConnected = true

          val centerL = if (hasCenter) sumPortStereoL(0) else 0f
          val centerR = if (hasCenter) sumPortStereoR(0) else 0f
          val rawL = centerL + if (hasL) sumPort(1) else 0f
          val rawR = centerR + if (hasR) sumPortR(2) else 0f

          val revL = dsp as ReverbDsp
          val revR = outReverbsR[n.moduleId]
          val applyRev = !params.muted && hasInput && params.reverbMix > 0.005f
          val procL = if (applyRev) revL.process(rawL, params.reverbSize, params.reverbDamping, params.reverbMix) else rawL
          val procR = if (applyRev && revR != null) revR.process(rawR, params.reverbSize, params.reverbDamping, params.reverbMix) else rawR

          val scaledL = if (params.muted || !hasInput) 0f else tanh((procL * params.masterGain).toDouble()).toFloat() * 0.88f
          val scaledR = if (params.muted || !hasInput) 0f else tanh((procR * params.masterGain).toDouble()).toFloat() * 0.88f

          slots[outSlots[0]] = (scaledL + scaledR) * 0.5f
          slotsR[outSlots[0]] = scaledR
          masterOutL += scaledL
          masterOutR += scaledR
          nodeEnergySample = maxOf(abs(scaledL), abs(scaledR))
        }
      }

      if (moduleEnergy != null) {
        moduleEnergy[i] += nodeEnergySample * nodeEnergySample
      }
    }

    lastMasterOutL = masterOutL
    lastMasterOutR = masterOutR
    lastMasterOutSample = (masterOutL + masterOutR) * 0.5f
    lastOutConnected = outConnected
  }

  companion object {
    private val EMPTY_INT_ARRAY = IntArray(0)

    private fun isAudioSink(type: ModuleType): Boolean =
      type == ModuleType.AUDIO_OUT ||
        type == ModuleType.VISUALIZER ||
        type == ModuleType.WOOFER ||
        type == ModuleType.SUBWOOFER ||
        type == ModuleType.STUDIO_MONITOR ||
        type == ModuleType.TWEETER_RIBBON ||
        type == ModuleType.LED_DIODE ||
        type == ModuleType.AUDIO_FILE ||
        type == ModuleType.AUDIO_IN

    private fun inputPortOrder(m: SynthModule): List<String> =
      when (m.type) {
        ModuleType.MIXER -> (1..m.params.mixerChannels.coerceIn(2, 6)).map { "in_$it" }
        ModuleType.CUSTOM_AMP -> {
          val cnt = (m.params.customAmpDef?.inputCount ?: 1).coerceIn(1, 4)
          (1..cnt).map { "in_$it" }
        }
        else -> m.ports.filter { it.direction == PortDirection.INPUT }.map { it.id }
      }

    private fun outputPortOrder(m: SynthModule): List<String> =
      when (m.type) {
        ModuleType.AUDIO_OUT -> listOf("out") // synthetic slot for scope tap
        ModuleType.CUSTOM_AMP -> {
          val cnt = (m.params.customAmpDef?.outputCount ?: 1).coerceIn(1, 3)
          (1..cnt).map { "out_$it" }
        }
        else -> m.ports.filter { it.direction == PortDirection.OUTPUT }.map { it.id }
      }

    fun compileGraph(
      modules: List<SynthModule>,
      wires: List<WireConnection>,
      cullUnreachable: Boolean = true,
    ): CompiledGraph {
      if (modules.isEmpty()) {
        return CompiledGraph(emptyArray(), emptyArray(), 0, 0, emptyMap())
      }

      val activeModules =
        if (cullUnreachable) {
          val reverseAdj = HashMap<String, MutableList<String>>(modules.size)
          for (w in wires) {
            reverseAdj.getOrPut(w.toModuleId) { ArrayList() }.add(w.fromModuleId)
          }
          val reachableIds = HashSet<String>(modules.size)
          val bfs = ArrayDeque<String>()
          for (m in modules) {
            if (isAudioSink(m.type) && reachableIds.add(m.id)) {
              bfs.addLast(m.id)
            }
          }
          while (bfs.isNotEmpty()) {
            val cur = bfs.removeFirst()
            for (upstream in reverseAdj[cur].orEmpty()) {
              if (reachableIds.add(upstream)) {
                bfs.addLast(upstream)
              }
            }
          }
          modules.filter { it.id in reachableIds }
        } else {
          modules
        }

      val activeIds = activeModules.mapTo(HashSet(activeModules.size)) { it.id }
      val activeWires = wires.filter { it.fromModuleId in activeIds && it.toModuleId in activeIds }
      val ordered = topologicalSort(activeModules, activeWires)

      // Assign flat integer slot indices for every output port
      var nextSlot = 0
      val portLookup = HashMap<String, Int>(ordered.size * 4)
      val outSlotsPerModule = ArrayList<IntArray>(ordered.size)
      val leftOnlyList = ArrayList<Boolean>(ordered.size * 2)
      val rightOnlyList = ArrayList<Boolean>(ordered.size * 2)
      for (m in ordered) {
        val outNames = outputPortOrder(m)
        val arr = IntArray(outNames.size)
        for (pIdx in outNames.indices) {
          val slot = nextSlot++
          arr[pIdx] = slot
          val pName = outNames[pIdx]
          portLookup["${m.id}:$pName"] = slot
          leftOnlyList.add(m.type == ModuleType.STEREO_DIVIDER && pName == "l_out")
          rightOnlyList.add(m.type == ModuleType.STEREO_DIVIDER && pName == "r_out")
        }
        outSlotsPerModule.add(arr)
      }

      val wireIds = Array(activeWires.size) { idx -> activeWires[idx].id }
      val compiledNodes = ArrayList<CompiledNode>(ordered.size)
      var injectedCursor = 0

      for (nodeIdx in ordered.indices) {
        val m = ordered[nodeIdx]
        val inNames = inputPortOrder(m)
        val inCount = inNames.size
        val inSrcSlots = Array(inCount) { EMPTY_INT_ARRAY }
        val inWireIndices = Array(inCount) { EMPTY_INT_ARRAY }
        val inHasConn = BooleanArray(inCount)

        for (pIdx in 0 until inCount) {
          val portName = inNames[pIdx]
          val matchedSrc = ArrayList<Int>()
          val matchedWireIdx = ArrayList<Int>()
          for (wIdx in activeWires.indices) {
            val w = activeWires[wIdx]
            if (w.toModuleId != m.id) continue
            val normalizedTo =
              if (m.type == ModuleType.MIXER) {
                when (w.toPortId) {
                  "in_a" -> "in_1"
                  "in_b" -> "in_2"
                  else -> w.toPortId
                }
              } else {
                w.toPortId
              }
            if (normalizedTo == portName) {
              val srcSlot = portLookup["${w.fromModuleId}:${w.fromPortId}"]
              if (srcSlot != null) {
                matchedSrc.add(srcSlot)
                matchedWireIdx.add(wIdx)
              }
            }
          }
          if (matchedSrc.isNotEmpty()) {
            inSrcSlots[pIdx] = matchedSrc.toIntArray()
            inWireIndices[pIdx] = matchedWireIdx.toIntArray()
            inHasConn[pIdx] = true
          }
        }

        // Also register input port coordinates in portLookup as negative/encoded or separate?
        // SubCircuitDsp uses its own pre-resolved target array, so portLookup stays pure output slots.
        compiledNodes.add(
          CompiledNode(
            nodeIndex = nodeIdx,
            moduleId = m.id,
            type = m.type,
            defaultParams = m.params,
            inSrcSlots = inSrcSlots,
            inWireIndices = inWireIndices,
            inHasConnection = inHasConn,
            outSlots = outSlotsPerModule[nodeIdx],
            injectedOffset = injectedCursor,
            inputPortCount = inCount,
          )
        )
        injectedCursor += inCount
      }

      return CompiledGraph(
        nodes = compiledNodes.toTypedArray(),
        wireIds = wireIds,
        totalPortSlots = nextSlot,
        totalInputSlots = injectedCursor,
        portLookup = portLookup,
        slotIsLeftOnly = BooleanArray(nextSlot) { idx -> leftOnlyList[idx] },
        slotIsRightOnly = BooleanArray(nextSlot) { idx -> rightOnlyList[idx] },
      )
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
  private var cachedNodeParams: Array<ModuleParams> = emptyArray()
  private var cachedAudioBuffers: Array<FloatArray?> = emptyArray()
  private var injectedArray = FloatArray(0)
  private var extRouteSrcIdx: Array<IntArray> = emptyArray()
  private var outRouteSlots = IntArray(3) { -1 }
  @JvmField val outChannels = FloatArray(3)
  private val outMap = HashMap<String, Float>(4)

  private fun ensurePrepared(def: CustomAmpDefinition) {
    if (cachedDef === def && cachedGraph != null) return
    cachedDef = def
    val g = DspGraphRunner.compileGraph(def.internalModules, def.internalWires, cullUnreachable = false)
    cachedGraph = g
    cachedNodeParams = Array(g.nodes.size) { i -> g.nodes[i].defaultParams }
    cachedAudioBuffers = arrayOfNulls(g.nodes.size)
    injectedArray = FloatArray(g.totalInputSlots.coerceAtLeast(1))
    runner.retainActiveIds(def.internalModules.mapTo(HashSet()) { it.id })

    // Pre-resolve external input routing to flat indices in injectedArray
    val routesByInput = ArrayList<IntArray>(4)
    val inCount = def.inputCount.coerceIn(1, 4)
    for (idx in 1..inCount) {
      val targets = def.inputRoutes["in_$idx"].orEmpty()
      val flatTargets = ArrayList<Int>(targets.size)
      for (t in targets) {
        val node = g.nodes.firstOrNull { it.moduleId == t.moduleId } ?: continue
        val mod = def.internalModules.firstOrNull { it.id == t.moduleId } ?: continue
        val pIdx = mod.ports.filter { it.direction == PortDirection.INPUT }.indexOfFirst { it.id == t.portId }
        if (pIdx >= 0 && pIdx < node.inputPortCount) {
          flatTargets.add(node.injectedOffset + pIdx)
        }
      }
      routesByInput.add(flatTargets.toIntArray())
    }
    extRouteSrcIdx = routesByInput.toTypedArray()

    outRouteSlots = IntArray(3) { -1 }
    for (idx in 1..def.outputCount.coerceIn(1, 3)) {
      val t = def.outputRoutes["out_$idx"] ?: continue
      outRouteSlots[idx - 1] = g.portLookup["${t.moduleId}:${t.portId}"] ?: -1
    }
  }

  fun processFast(
    def: CustomAmpDefinition,
    outerParams: ModuleParams,
    externalInputs: FloatArray,
    inputCount: Int,
  ) {
    ensurePrepared(def)
    val graph = cachedGraph ?: return
    injectedArray.fill(0f)
    val routeCount = minOf(inputCount, extRouteSrcIdx.size)
    for (i in 0 until routeCount) {
      val v = externalInputs[i]
      if (v != 0f) {
        val targets = extRouteSrcIdx[i]
        for (k in targets.indices) {
          injectedArray[targets[k]] += v
        }
      }
    }

    runner.evaluateSampleZeroAlloc(
      graph = graph,
      nodeParams = cachedNodeParams,
      micSample = 0f,
      nodeAudioBuffers = cachedAudioBuffers,
      pendingPulses = emptyPulses,
      hasPendingPulses = false,
      ampSpeedMult = 1f,
      hasLoadedFile = false,
      injectedInputs = injectedArray,
    )

    if (bassEq.shouldRefreshCoeffs()) {
      bassEq.updateLowShelf(105f, outerParams.ampBassDb)
      trebleEq.updateHighShelf(4200f, outerParams.ampTrebleDb)
    }

    val outCount = def.outputCount.coerceIn(1, 3)
    for (idx in 0 until outCount) {
      val slot = outRouteSlots[idx]
      val raw = if (slot >= 0) runner.slotValues[slot] else 0f
      outChannels[idx] =
        if (idx == 0) {
          val pitched = pitchShifter.shiftSample(raw, outerParams.ampPitchSemitones)
          val eq = trebleEq.processSample(bassEq.processSample(pitched))
          (tanh((eq * outerParams.driveGain.coerceIn(0.25f, 6f)).toDouble()).toFloat() * outerParams.ampMasterVol)
            .coerceIn(-1.4f, 1.4f)
        } else {
          (raw * outerParams.ampMasterVol).coerceIn(-1.4f, 1.4f)
        }
    }
  }

  fun process(
    def: CustomAmpDefinition,
    outerParams: ModuleParams,
    externalInputs: Map<String, Float>,
  ): Map<String, Float> {
    val inCount = def.inputCount.coerceIn(1, 4)
    val arr = FloatArray(inCount) { idx -> externalInputs["in_${idx + 1}"] ?: 0f }
    processFast(def, outerParams, arr, inCount)
    outMap.clear()
    for (idx in 1..def.outputCount.coerceIn(1, 3)) {
      outMap["out_$idx"] = outChannels[idx - 1]
    }
    return outMap
  }
}

class AudioCircuitEngine {
  companion object {
    const val SAMPLE_RATE = 44100
    private const val BLOCK_SIZE = 512
    private const val SCOPE_SIZE = 160
  }

  private val running = AtomicBoolean(false)
  private val micEnabled = AtomicBoolean(false)
  private val micPermissionGranted = AtomicBoolean(false)

  private val compiledGraphRef = AtomicReference(CompiledGraph(emptyArray(), emptyArray(), 0, 0, emptyMap()))
  private val allModulesRef = AtomicReference<List<SynthModule>>(emptyList())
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
    publishFileTelemetrySnapshot()
  }

  fun snapshotAudioFileBuffers(): Map<String, FloatArray> = HashMap(audioFileBuffers)

  fun getAudioFileBuffer(moduleId: String): FloatArray? = audioFileBuffers[moduleId]

  fun restartAudioFile(moduleId: String) {
    runner.resetAudioFile(moduleId)
    publishFileTelemetrySnapshot()
  }

  fun seekAudioFile(moduleId: String, fraction: Float) {
    val buf = audioFileBuffers[moduleId]
    runner.seekAudioFile(moduleId, fraction, buf)
    publishFileTelemetrySnapshot()
  }

  private fun publishFileTelemetrySnapshot() {
    val (filePos, fileDur) = runner.collectFilePositions(allModulesRef.get(), audioFileBuffers)
    _telemetry.value =
      _telemetry.value.copy(
        filePositionsSec = filePos,
        fileDurationsSec = fileDur,
      )
  }

  fun renderOfflineStereoWavSamples(
    modules: List<SynthModule>,
    wires: List<WireConnection>,
    durationSec: Float = 6f,
  ): Pair<FloatArray, FloatArray> {
    val clampedSec = durationSec.coerceIn(1f, 30f)
    val totalSamples = (SAMPLE_RATE * clampedSec).toInt()
    val outL = FloatArray(totalSamples)
    val outR = FloatArray(totalSamples)
    val offlineRunner = DspGraphRunner(SAMPLE_RATE.toFloat(), depth = 0)
    val graph = DspGraphRunner.compileGraph(modules, wires, cullUnreachable = true)
    val nodes = graph.nodes
    val nodeParams = Array(nodes.size) { i -> nodes[i].defaultParams }
    val localBuffers = snapshotAudioFileBuffers()
    val nodeBuffers = Array(nodes.size) { i -> localBuffers[nodes[i].moduleId] }
    val pulses = HashMap<String, Boolean>()
    var ampSpeedMult = 1f
    var hasLoadedFile = false
    for (m in modules) {
      if (m.type == ModuleType.AMPLIFIER_MACHINE) {
        ampSpeedMult = m.params.ampSpeed
      }
      if (m.type == ModuleType.ENVELOPE || m.type == ModuleType.KICK_DRUM) {
        pulses[m.id] = true
      }
      if ((m.type == ModuleType.AUDIO_FILE ||
          (m.type == ModuleType.AUDIO_IN && m.params.inputSource == InputSourceMode.AUDIO_FILE)) &&
        localBuffers.containsKey(m.id)
      ) {
        hasLoadedFile = true
      }
    }
    val fadeLen = 660
    for (i in 0 until totalSamples) {
      offlineRunner.evaluateSampleZeroAlloc(
        graph = graph,
        nodeParams = nodeParams,
        micSample = 0f,
        nodeAudioBuffers = nodeBuffers,
        pendingPulses = pulses,
        hasPendingPulses = pulses.isNotEmpty(),
        ampSpeedMult = ampSpeedMult,
        hasLoadedFile = hasLoadedFile,
      )
      val fadeIn = if (i < fadeLen) i / fadeLen.toFloat() else 1f
      val fadeOut = if (i > totalSamples - fadeLen) (totalSamples - i) / fadeLen.toFloat() else 1f
      val env = fadeIn * fadeOut
      outL[i] = (tanh(offlineRunner.lastMasterOutL.toDouble()).toFloat() * env).coerceIn(-1f, 1f)
      outR[i] = (tanh(offlineRunner.lastMasterOutR.toDouble()).toFloat() * env).coerceIn(-1f, 1f)
    }
    return outL to outR
  }

  fun renderOfflineWavSamples(
    modules: List<SynthModule>,
    wires: List<WireConnection>,
    durationSec: Float = 6f,
  ): FloatArray {
    val (l, r) = renderOfflineStereoWavSamples(modules, wires, durationSec)
    return FloatArray(l.size) { idx -> (l[idx] + r[idx]) * 0.5f }
  }

  fun updateCircuit(modules: List<SynthModule>, wires: List<WireConnection>) {
    val activeIds = HashSet<String>(modules.size)
    for (m in modules) {
      activeIds.add(m.id)
      latestParams[m.id] = m.params
    }
    allModulesRef.set(modules)

    val wantsMic =
      modules.any { it.type == ModuleType.AUDIO_IN && it.params.inputSource == InputSourceMode.MICROPHONE }
    micEnabled.set(wantsMic && micPermissionGranted.get())

    runner.retainActiveIds(activeIds)
    compiledGraphRef.set(DspGraphRunner.compileGraph(modules, wires, cullUnreachable = true))
  }

  fun updateParamsOnly(modules: List<SynthModule>) {
    for (m in modules) {
      latestParams[m.id] = m.params
    }
    allModulesRef.set(modules)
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
    runner.clearSlotValues()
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
    audioThread?.join(350)
    audioThread = null
    micThread?.join(350)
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
        AudioFormat.CHANNEL_OUT_STEREO,
        AudioFormat.ENCODING_PCM_FLOAT,
      )
    // Generous stereo AudioTrack ring headroom so UI gestures/recomposition never cause buffer underruns
    val bufferBytes = maxOf(minBytes * 3, BLOCK_SIZE * 2 * 4 * 8)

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
              .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
              .build()
          )
          .setBufferSizeInBytes(bufferBytes)
          .setTransferMode(AudioTrack.MODE_STREAM)
          .build()
      } catch (_: Throwable) {
        running.set(false)
        return
      }

    val outBlock = FloatArray(BLOCK_SIZE * 2)
    var moduleEnergy = FloatArray(32)
    var wireEnergy = FloatArray(64)
    var blockParams = emptyArray<ModuleParams>()
    var blockBuffers = emptyArray<FloatArray?>()
    var lastBlockGraph: CompiledGraph? = null
    var startupFadeSamples = 882 // 20ms soft ramp-in to prevent click/spike on play

    try {
      track.play()
      while (running.get()) {
        val graph = compiledGraphRef.get()
        val nodes = graph.nodes
        val nodeCount = nodes.size
        val wireCount = graph.wireIds.size

        if (graph !== lastBlockGraph || blockParams.size != nodeCount) {
          lastBlockGraph = graph
          blockParams = Array(nodeCount) { i -> nodes[i].defaultParams }
          blockBuffers = arrayOfNulls(nodeCount)
          if (moduleEnergy.size < nodeCount) moduleEnergy = FloatArray(nodeCount.coerceAtLeast(16))
          if (wireEnergy.size < wireCount) wireEnergy = FloatArray(wireCount.coerceAtLeast(32))
        }
        moduleEnergy.fill(0f, 0, nodeCount)
        wireEnergy.fill(0f, 0, wireCount)

        var ampSpeedMult = 1f
        var hasLoadedFile = false
        for (i in 0 until nodeCount) {
          val n = nodes[i]
          val p = latestParams[n.moduleId] ?: n.defaultParams
          blockParams[i] = p
          val buf = audioFileBuffers[n.moduleId]
          blockBuffers[i] = buf
          if (n.type == ModuleType.AMPLIFIER_MACHINE) {
            ampSpeedMult = p.ampSpeed
          }
          if (buf != null && (n.type == ModuleType.AUDIO_FILE ||
              (n.type == ModuleType.AUDIO_IN && p.inputSource == InputSourceMode.AUDIO_FILE))) {
            hasLoadedFile = true
          }
        }

        var blockPeak = 0f
        var outConnected = false
        val hasPulses = pendingPulses.isNotEmpty()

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

          runner.evaluateSampleZeroAlloc(
            graph = graph,
            nodeParams = blockParams,
            micSample = micSample,
            nodeAudioBuffers = blockBuffers,
            pendingPulses = pendingPulses,
            hasPendingPulses = hasPulses,
            ampSpeedMult = ampSpeedMult,
            hasLoadedFile = hasLoadedFile,
            moduleEnergy = moduleEnergy,
            wireEnergy = wireEnergy,
          )
          if (runner.lastOutConnected) outConnected = true

          val fadeGain =
            if (startupFadeSamples > 0) {
              val g = 1f - (startupFadeSamples / 882f)
              startupFadeSamples--
              g
            } else {
              1f
            }
          val finalL = tanh(runner.lastMasterOutL.toDouble()).toFloat() * fadeGain
          val finalR = tanh(runner.lastMasterOutR.toDouble()).toFloat() * fadeGain
          outBlock[sampleIdx * 2] = finalL
          outBlock[sampleIdx * 2 + 1] = finalR
          val finalOut = (finalL + finalR) * 0.5f
          val absVal = maxOf(abs(finalL), abs(finalR))
          if (absVal > blockPeak) blockPeak = absVal

          if ((sampleIdx and 3) == 0) {
            scopeBuffer[scopeWriteIdx] = finalOut
            scopeWriteIdx = (scopeWriteIdx + 1) % SCOPE_SIZE
          }
          if ((sampleIdx and 7) == 0) {
            val scopePos = (sampleIdx shr 3) and 63
            for (i in 0 until nodeCount) {
              val n = nodes[i]
              if (n.type == ModuleType.VISUALIZER || n.type == ModuleType.AUDIO_OUT) {
                val arr = visualizerScopes.getOrPut(n.moduleId) { FloatArray(64) }
                val sig = if (n.outSlots.isNotEmpty()) runner.slotValues[n.outSlots[0]] else 0f
                arr[scopePos] = sig
              }
            }
          }
        }

        track.write(outBlock, 0, BLOCK_SIZE * 2, AudioTrack.WRITE_BLOCKING)

        val now = System.currentTimeMillis()
        if (now - lastTelemetryMs >= 50L) {
          lastTelemetryMs = now
          val orderedScope = FloatArray(SCOPE_SIZE)
          val start = scopeWriteIdx
          for (i in 0 until SCOPE_SIZE) {
            orderedScope[i] = scopeBuffer[(start + i) % SCOPE_SIZE]
          }
          val modRms = HashMap<String, Float>(nodeCount)
          val modPeaks = HashMap<String, Float>(nodeCount)
          for (i in 0 until nodeCount) {
            val id = nodes[i].moduleId
            val rms = sqrt(moduleEnergy[i] / BLOCK_SIZE).coerceIn(0f, 1.5f)
            modRms[id] = rms
            val prevPeak = modulePeakHold[id] ?: 0f
            val nextPeak = if (rms >= prevPeak) rms else (prevPeak * 0.86f).coerceAtLeast(rms)
            modulePeakHold[id] = nextPeak
            modPeaks[id] = nextPeak
          }
          modulePeakHold.keys.retainAll(modRms.keys)
          visualizerScopes.keys.retainAll(modRms.keys)

          val wireRms = HashMap<String, Float>(wireCount)
          for (wIdx in 0 until wireCount) {
            wireRms[graph.wireIds[wIdx]] = sqrt(wireEnergy[wIdx] / BLOCK_SIZE).coerceIn(0f, 1.5f)
          }

          smoothedBeatAvg = smoothedBeatAvg * 0.90f + blockPeak * 0.10f
          val transient = ((blockPeak - smoothedBeatAvg * 1.15f) * 3.4f).coerceIn(0f, 1f)
          beatPulseHold = maxOf(transient, beatPulseHold * 0.80f)

          val visWaves = HashMap<String, FloatArray>(visualizerScopes.size)
          for ((k, arr) in visualizerScopes) {
            visWaves[k] = arr.copyOf()
          }

          val (filePos, fileDur) = runner.collectFilePositions(allModulesRef.get(), audioFileBuffers)
          val meters = runner.collectModuleMeters(nodes)

          _telemetry.value =
            AudioTelemetry(
              waveform = orderedScope,
              moduleLevels = modRms,
              modulePeaks = modPeaks,
              moduleWaveforms = visWaves,
              wireLevels = wireRms,
              filePositionsSec = filePos,
              fileDurationsSec = fileDur,
              moduleMeters = meters,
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
