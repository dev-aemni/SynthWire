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
  val wireLevels: Map<String, Float> = emptyMap(),
  val outputPeak: Float = 0f,
  val isRunning: Boolean = false,
  val micActive: Boolean = false,
  val audioOutConnected: Boolean = false,
  val sampleRate: Int = 44100,
)

private data class CompiledGraph(
  val modulesInOrder: List<SynthModule>,
  val incomingWires: Map<String, Map<String, List<WireConnection>>>,
)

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

  private val oscillators = ConcurrentHashMap<String, OscillatorDsp>()
  private val acGenerators = ConcurrentHashMap<String, AcGeneratorDsp>()
  private val lfos = ConcurrentHashMap<String, LfoDsp>()
  private val envelopes = ConcurrentHashMap<String, EnvelopeDsp>()
  private val resistors = ConcurrentHashMap<String, ResistorDsp>()
  private val nonPolCaps = ConcurrentHashMap<String, CapacitorDsp>()
  private val polCaps = ConcurrentHashMap<String, CapacitorDsp>()
  private val inductors = ConcurrentHashMap<String, InductorDsp>()
  private val npnTransistors = ConcurrentHashMap<String, NpnTransistorDsp>()
  private val filePlayers = ConcurrentHashMap<String, AudioFilePlayerDsp>()
  private val filters = ConcurrentHashMap<String, BiquadDsp>()
  private val delays = ConcurrentHashMap<String, DelayDsp>()
  private val audioInputs = ConcurrentHashMap<String, AudioInputDsp>()

  private val portValues = HashMap<String, Float>(96)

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

  fun setAudioFileBuffer(moduleId: String, samples: FloatArray) {
    audioFileBuffers[moduleId] = samples
    filePlayers[moduleId]?.reset()
    audioInputs[moduleId]?.resetFile()
  }

  fun restartAudioFile(moduleId: String) {
    filePlayers[moduleId]?.reset()
    audioInputs[moduleId]?.resetFile()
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

    oscillators.keys.retainAll(activeIds)
    acGenerators.keys.retainAll(activeIds)
    lfos.keys.retainAll(activeIds)
    envelopes.keys.retainAll(activeIds)
    resistors.keys.retainAll(activeIds)
    nonPolCaps.keys.retainAll(activeIds)
    polCaps.keys.retainAll(activeIds)
    inductors.keys.retainAll(activeIds)
    npnTransistors.keys.retainAll(activeIds)
    filePlayers.keys.retainAll(activeIds)
    filters.keys.retainAll(activeIds)
    delays.keys.retainAll(activeIds)
    audioInputs.keys.retainAll(activeIds)

    val ordered = topologicalSort(modules, wires)
    val incoming = HashMap<String, MutableMap<String, MutableList<WireConnection>>>()
    for (w in wires) {
      val byModule = incoming.getOrPut(w.toModuleId) { HashMap() }
      val list = byModule.getOrPut(w.toPortId) { ArrayList() }
      list.add(w)
    }
    compiledGraphRef.set(CompiledGraph(ordered, incoming))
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
      // Clean stop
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
    val bufferBytes = maxOf(minBytes, BLOCK_SIZE * 4 * 2)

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
    val moduleEnergy = HashMap<String, Float>(20)
    val wireEnergy = HashMap<String, Float>(40)

    try {
      track.play()
      while (running.get()) {
        val graph = compiledGraphRef.get()
        moduleEnergy.clear()
        wireEnergy.clear()
        var blockPeak = 0f
        var outConnected = false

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

          var masterOutSample = 0f

          for (module in graph.modulesInOrder) {
            val params = latestParams[module.id] ?: module.params
            val moduleWires = graph.incomingWires[module.id]

            fun sumPort(portId: String): Pair<Float, Boolean> {
              val list = moduleWires?.get(portId)
              if (list.isNullOrEmpty()) return 0f to false
              var sum = 0f
              for (i in list.indices) {
                val w = list[i]
                val v = portValues["${w.fromModuleId}:${w.fromPortId}"] ?: 0f
                sum += v
                wireEnergy[w.id] = (wireEnergy[w.id] ?: 0f) + v * v
              }
              return sum to true
            }

            when (module.type) {
              ModuleType.AUDIO_IN -> {
                val dsp = audioInputs.getOrPut(module.id) { AudioInputDsp(SAMPLE_RATE.toFloat()) }
                val (aud, gate) = dsp.process(params, micSample, audioFileBuffers[module.id])
                portValues["${module.id}:out"] = aud
                portValues["${module.id}:gate"] = gate
                moduleEnergy[module.id] = (moduleEnergy[module.id] ?: 0f) + aud * aud
              }
              ModuleType.AUDIO_FILE -> {
                val dsp = filePlayers.getOrPut(module.id) { AudioFilePlayerDsp() }
                val (aud, gate) = dsp.process(params, audioFileBuffers[module.id])
                portValues["${module.id}:out"] = aud
                portValues["${module.id}:gate"] = gate
                moduleEnergy[module.id] = (moduleEnergy[module.id] ?: 0f) + aud * aud
              }
              ModuleType.AC_GENERATOR -> {
                val dsp = acGenerators.getOrPut(module.id) { AcGeneratorDsp(SAMPLE_RATE.toFloat()) }
                val (hzCv, _) = sumPort("fm")
                val out = dsp.process(params, hzCv)
                portValues["${module.id}:out"] = out
                moduleEnergy[module.id] = (moduleEnergy[module.id] ?: 0f) + out * out
              }
              ModuleType.OSCILLATOR -> {
                val dsp = oscillators.getOrPut(module.id) { OscillatorDsp(SAMPLE_RATE.toFloat()) }
                val (fmCv, _) = sumPort("fm")
                val out = dsp.process(params, fmCv)
                portValues["${module.id}:out"] = out
                moduleEnergy[module.id] = (moduleEnergy[module.id] ?: 0f) + out * out
              }
              ModuleType.LFO -> {
                val dsp = lfos.getOrPut(module.id) { LfoDsp(SAMPLE_RATE.toFloat()) }
                val out = dsp.process(params)
                portValues["${module.id}:cv"] = out
                moduleEnergy[module.id] = (moduleEnergy[module.id] ?: 0f) + out * out
              }
              ModuleType.ENVELOPE -> {
                val dsp = envelopes.getOrPut(module.id) { EnvelopeDsp(SAMPLE_RATE.toFloat()) }
                val (audIn, hasAud) = sumPort("in")
                val (gateCv, _) = sumPort("gate")
                val pulse = pendingPulses.remove(module.id) == true
                val (audOut, envCv) = dsp.process(params, audIn, hasAud, gateCv, pulse)
                portValues["${module.id}:out"] = audOut
                portValues["${module.id}:env"] = envCv
                val energySample = if (hasAud) audOut else envCv
                moduleEnergy[module.id] = (moduleEnergy[module.id] ?: 0f) + energySample * energySample
              }
              ModuleType.RESISTOR -> {
                val dsp = resistors.getOrPut(module.id) { ResistorDsp() }
                val (audIn, _) = sumPort("in")
                val out = dsp.process(params, audIn)
                portValues["${module.id}:out"] = out
                moduleEnergy[module.id] = (moduleEnergy[module.id] ?: 0f) + out * out
              }
              ModuleType.CAPACITOR_NP -> {
                val dsp = nonPolCaps.getOrPut(module.id) { CapacitorDsp(SAMPLE_RATE.toFloat(), polarized = false) }
                val (audIn, _) = sumPort("in")
                val out = dsp.process(params, audIn)
                portValues["${module.id}:out"] = out
                moduleEnergy[module.id] = (moduleEnergy[module.id] ?: 0f) + out * out
              }
              ModuleType.CAPACITOR_POL -> {
                val dsp = polCaps.getOrPut(module.id) { CapacitorDsp(SAMPLE_RATE.toFloat(), polarized = true) }
                val (audIn, _) = sumPort("in")
                val out = dsp.process(params, audIn)
                portValues["${module.id}:out"] = out
                moduleEnergy[module.id] = (moduleEnergy[module.id] ?: 0f) + out * out
              }
              ModuleType.INDUCTOR -> {
                val dsp = inductors.getOrPut(module.id) { InductorDsp(SAMPLE_RATE.toFloat()) }
                val (audIn, _) = sumPort("in")
                val out = dsp.process(params, audIn)
                portValues["${module.id}:out"] = out
                moduleEnergy[module.id] = (moduleEnergy[module.id] ?: 0f) + out * out
              }
              ModuleType.NPN_TRANSISTOR -> {
                val dsp = npnTransistors.getOrPut(module.id) { NpnTransistorDsp() }
                val (colIn, _) = sumPort("c")
                val (baseCv, _) = sumPort("b")
                val out = dsp.process(params, colIn, baseCv)
                portValues["${module.id}:e"] = out
                moduleEnergy[module.id] = (moduleEnergy[module.id] ?: 0f) + out * out
              }
              ModuleType.FILTER -> {
                val dsp = filters.getOrPut(module.id) { BiquadDsp(SAMPLE_RATE.toFloat()) }
                val (audIn, _) = sumPort("in")
                val (cutCv, _) = sumPort("cv")
                if (dsp.shouldRefreshCoeffs()) {
                  val modCutoff = safeLogCutoff(params.cutoffHz, cutCv, params.cvDepth)
                  dsp.updateFilter(params.filterMode, modCutoff, params.resonance)
                }
                val out = dsp.processSample(audIn)
                portValues["${module.id}:out"] = out
                moduleEnergy[module.id] = (moduleEnergy[module.id] ?: 0f) + out * out
              }
              ModuleType.BASS -> {
                val dsp = filters.getOrPut(module.id) { BiquadDsp(SAMPLE_RATE.toFloat()) }
                val (audIn, _) = sumPort("in")
                if (dsp.shouldRefreshCoeffs()) {
                  dsp.updateLowShelf(params.eqFreqHz, params.eqGainDb)
                }
                val out = dsp.processSample(audIn)
                portValues["${module.id}:out"] = out
                moduleEnergy[module.id] = (moduleEnergy[module.id] ?: 0f) + out * out
              }
              ModuleType.TREBLE -> {
                val dsp = filters.getOrPut(module.id) { BiquadDsp(SAMPLE_RATE.toFloat()) }
                val (audIn, _) = sumPort("in")
                if (dsp.shouldRefreshCoeffs()) {
                  dsp.updateHighShelf(params.eqFreqHz, params.eqGainDb)
                }
                val out = dsp.processSample(audIn)
                portValues["${module.id}:out"] = out
                moduleEnergy[module.id] = (moduleEnergy[module.id] ?: 0f) + out * out
              }
              ModuleType.MIXER -> {
                val (inA, _) = sumPort("in_a")
                val (inB, _) = sumPort("in_b")
                val out = inA * params.gainA + inB * params.gainB
                portValues["${module.id}:out"] = out
                moduleEnergy[module.id] = (moduleEnergy[module.id] ?: 0f) + out * out
              }
              ModuleType.DELAY -> {
                val dsp = delays.getOrPut(module.id) { DelayDsp(SAMPLE_RATE.toFloat()) }
                val (audIn, _) = sumPort("in")
                val out = dsp.process(params, audIn)
                portValues["${module.id}:out"] = out
                moduleEnergy[module.id] = (moduleEnergy[module.id] ?: 0f) + out * out
              }
              ModuleType.AUDIO_OUT -> {
                val (audIn, hasInput) = sumPort("in")
                if (hasInput) outConnected = true
                val scaled =
                  if (params.muted || !hasInput) 0f
                  else tanh((audIn * params.masterGain).toDouble()).toFloat() * 0.88f
                masterOutSample += scaled
                moduleEnergy[module.id] = (moduleEnergy[module.id] ?: 0f) + scaled * scaled
              }
            }
          }

          val finalOut = tanh(masterOutSample.toDouble()).toFloat()
          outBlock[sampleIdx] = finalOut
          val absVal = abs(finalOut)
          if (absVal > blockPeak) blockPeak = absVal

          if ((sampleIdx and 1) == 0) {
            scopeBuffer[scopeWriteIdx] = finalOut
            scopeWriteIdx = (scopeWriteIdx + 1) % SCOPE_SIZE
          }
        }

        track.write(outBlock, 0, BLOCK_SIZE, AudioTrack.WRITE_BLOCKING)

        val now = System.currentTimeMillis()
        if (now - lastTelemetryMs >= 33L) {
          lastTelemetryMs = now
          val orderedScope = FloatArray(SCOPE_SIZE)
          val start = scopeWriteIdx
          for (i in 0 until SCOPE_SIZE) {
            orderedScope[i] = scopeBuffer[(start + i) % SCOPE_SIZE]
          }
          val modRms = HashMap<String, Float>(moduleEnergy.size)
          for ((k, v) in moduleEnergy) {
            modRms[k] = sqrt(v / BLOCK_SIZE).coerceIn(0f, 1.5f)
          }
          val wireRms = HashMap<String, Float>(wireEnergy.size)
          for ((k, v) in wireEnergy) {
            wireRms[k] = sqrt(v / BLOCK_SIZE).coerceIn(0f, 1.5f)
          }
          _telemetry.value =
            AudioTelemetry(
              waveform = orderedScope,
              moduleLevels = modRms,
              wireLevels = wireRms,
              outputPeak = blockPeak,
              isRunning = true,
              micActive = micEnabled.get(),
              audioOutConnected = outConnected,
              sampleRate = SAMPLE_RATE,
            )
        }
      }
    } catch (_: Throwable) {
      // Clean exit
    } finally {
      try {
        track.stop()
      } catch (_: Throwable) {}
      track.release()
    }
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
