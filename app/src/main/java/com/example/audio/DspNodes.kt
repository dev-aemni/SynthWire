package com.example.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

private const val TWO_PI = (2.0 * PI).toFloat()

internal class OscillatorDsp(private val sampleRate: Float) {
  private var phase = 0.0

  fun process(params: ModuleParams, fmCv: Float): Float {
    val freq = (params.frequencyHz.toDouble() * (1.0 + fmCv * params.cvDepth * 0.6)).coerceIn(1.0, 10_000_000.0)
    phase = (phase + freq / sampleRate.toDouble()) % 1.0
    if (phase < 0.0) phase += 1.0
    val p = phase.toFloat()
    val duty = params.dutyCycle.coerceIn(0.08f, 0.92f)
    val wave =
      when (params.waveform) {
        WaveformType.SINE -> sin(p * TWO_PI)
        WaveformType.SAW -> 2f * p - 1f
        WaveformType.SQUARE -> if (p < duty) 1f else -1f
        WaveformType.TRIANGLE -> 4f * abs(p - 0.5f) - 1f
        WaveformType.PULSE -> if (p < 0.25f) 1f else -1f
      }
    return wave * params.level
  }
}

internal class AcGeneratorDsp(private val sampleRate: Float) {
  private var phase = 0.0

  fun process(params: ModuleParams, hzCv: Float): Float {
    val freq = (params.frequencyHz.toDouble() * (1.0 + hzCv * params.cvDepth * 0.65)).coerceIn(0.1, 10_000_000.0)
    phase = (phase + freq / sampleRate.toDouble()) % 1.0
    if (phase < 0.0) phase += 1.0
    val p = phase.toFloat()
    val duty = params.dutyCycle.coerceIn(0.08f, 0.92f)
    val wave =
      when (params.waveform) {
        WaveformType.SINE -> sin(p * TWO_PI)
        WaveformType.SAW -> 2f * p - 1f
        WaveformType.SQUARE -> if (p < duty) 1f else -1f
        WaveformType.TRIANGLE -> 4f * abs(p - 0.5f) - 1f
        WaveformType.PULSE -> if (p < 0.22f) 1f else -1f
      }
    return (wave * params.level + params.dcOffset).coerceIn(-1.5f, 1.5f)
  }
}

internal class LfoDsp(private val sampleRate: Float) {
  private var phase = 0.0

  fun process(params: ModuleParams): Float {
    val rate = params.frequencyHz.toDouble().coerceIn(0.05, 10_000_000.0)
    phase = (phase + rate / sampleRate.toDouble()) % 1.0
    if (phase < 0.0) phase += 1.0
    val p = phase.toFloat()
    val wave =
      when (params.waveform) {
        WaveformType.SINE -> sin(p * TWO_PI)
        WaveformType.SAW -> 2f * p - 1f
        WaveformType.SQUARE -> if (p < 0.5f) 1f else -1f
        WaveformType.TRIANGLE -> 4f * abs(p - 0.5f) - 1f
        WaveformType.PULSE -> if (p < 0.25f) 1f else -1f
      }
    return wave * params.level
  }
}

internal class KickDrumDsp(private val sampleRate: Float) {
  private var oscPhase = 0.0
  private var hitSampleIdx = 0
  private var active = false
  private var prevTrigHigh = false
  private var autoTimerSamples = 0
  @JvmField var outAudio = 0f
  @JvmField var outGate = 0f

  fun processFast(
    params: ModuleParams,
    trigCv: Float,
    manualPulsePending: Boolean,
  ) {
    val trigHigh = trigCv > 0.4f
    val autoFire =
      if (params.kickAutoPulse) {
        if (autoTimerSamples <= 0) {
          val periodSamples = ((60f / params.kickBpm.coerceIn(40f, 220f)) * sampleRate).toInt().coerceAtLeast(1000)
          autoTimerSamples = periodSamples
          true
        } else {
          autoTimerSamples--
          false
        }
      } else {
        autoTimerSamples = 0
        false
      }

    if (manualPulsePending || (trigHigh && !prevTrigHigh) || autoFire) {
      active = true
      hitSampleIdx = 0
      oscPhase = 0.0
    }
    prevTrigHigh = trigHigh

    if (!active) {
      outAudio = 0f
      outGate = 0f
      return
    }

    val t = hitSampleIdx / sampleRate
    val decaySec = params.kickDecaySec.coerceIn(0.06f, 1.5f)
    if (t > decaySec * 2.2f) {
      active = false
      outAudio = 0f
      outGate = 0f
      return
    }

    val punch = params.kickPunch.coerceIn(0f, 1f)
    val baseHz = params.kickFreqHz.coerceIn(28f, 140f)
    val instHz = baseHz + (45f + 165f * punch) * exp(-t * 34f) + 320f * punch * exp(-t * 140f)
    oscPhase = (oscPhase + instHz / sampleRate.toDouble()) % 1.0
    val p = oscPhase.toFloat()

    val body = sin(p * TWO_PI) * 0.92f + sin(p * TWO_PI * 2f) * 0.14f
    val click = sin(p * TWO_PI * 4.2f) * exp(-t * 280f) * punch * 0.55f
    val ampEnv = (1f - exp(-t * 420f)) * exp(-t * (4.2f / decaySec))
    val raw = (body + click) * ampEnv
    outAudio =
      (tanh((raw * (1f + punch * 0.9f)).toDouble()).toFloat() * params.inputGain.coerceIn(0f, 1.5f))
        .coerceIn(-1.4f, 1.4f)
    outGate = if (t < 0.06f) 1f else 0f
    hitSampleIdx++
  }

  fun process(
    params: ModuleParams,
    trigCv: Float,
    manualPulsePending: Boolean,
  ): Pair<Float, Float> {
    processFast(params, trigCv, manualPulsePending)
    return outAudio to outGate
  }
}

internal class ResistorDsp {
  fun process(params: ModuleParams, input: Float): Float {
    val r = params.resistanceOhms.coerceIn(10f, 100_000f)
    val load = 4700f
    return input * (load / (r + load))
  }
}

internal class PotentiometerDsp {
  fun process(params: ModuleParams, input: Float, refInput: Float = 0f): Float {
    val pos = params.potPosition.coerceIn(0f, 1f)
    val taper = pos * pos
    return (refInput + (input - refInput) * taper).coerceIn(-1.6f, 1.6f)
  }
}

internal class VolumeControlDsp {
  fun process(params: ModuleParams, input: Float, cv: Float = 0f): Float {
    if (params.volumeMuted) return 0f
    val cvScale = (1f + cv * 0.5f).coerceIn(0f, 2f)
    return (input * params.volumeGain.coerceIn(0f, 2.0f) * cvScale).coerceIn(-1.8f, 1.8f)
  }
}

internal class ReverbDsp(sampleRate: Float) {
  private val scale = (sampleRate / 44100f).coerceIn(0.5f, 2.5f)
  private val combLengths = intArrayOf(
    (1116 * scale).toInt().coerceAtLeast(64),
    (1277 * scale).toInt().coerceAtLeast(64),
    (1422 * scale).toInt().coerceAtLeast(64),
    (1556 * scale).toInt().coerceAtLeast(64),
  )
  private val combBuffers = Array(4) { i -> FloatArray(combLengths[i]) }
  private val combIdx = IntArray(4)
  private val combLp = FloatArray(4)

  private val apLengths = intArrayOf(
    (225 * scale).toInt().coerceAtLeast(32),
    (556 * scale).toInt().coerceAtLeast(32),
  )
  private val apBuffers = Array(2) { i -> FloatArray(apLengths[i]) }
  private val apIdx = IntArray(2)

  fun process(input: Float, size: Float, damping: Float, mix: Float): Float {
    val clampedMix = mix.coerceIn(0f, 1f)
    if (clampedMix <= 0.002f) return input

    val feedback = 0.62f + size.coerceIn(0f, 1f) * 0.30f
    val damp = damping.coerceIn(0.05f, 0.92f)
    val safeIn = if (input.isFinite()) input else 0f

    var combSum = 0f
    for (c in 0 until 4) {
      val buf = combBuffers[c]
      val idx = combIdx[c]
      val y = buf[idx]
      val lp = y * (1f - damp) + combLp[c] * damp
      combLp[c] = if (lp.isFinite()) lp else 0f
      buf[idx] = tanh((safeIn * 0.35f + combLp[c] * feedback).toDouble()).toFloat()
      var nextIdx = idx + 1
      if (nextIdx >= buf.size) nextIdx = 0
      combIdx[c] = nextIdx
      combSum += y
    }

    var wet = combSum * 0.32f
    for (a in 0 until 2) {
      val buf = apBuffers[a]
      val idx = apIdx[a]
      val bufOut = buf[idx]
      val v = tanh((wet + bufOut * 0.5f).toDouble()).toFloat()
      buf[idx] = v
      wet = bufOut - v * 0.5f
      var nextIdx = idx + 1
      if (nextIdx >= buf.size) nextIdx = 0
      apIdx[a] = nextIdx
    }

    return (safeIn * (1f - clampedMix) + wet * clampedMix * 1.35f).coerceIn(-1.6f, 1.6f)
  }

  fun process(params: ModuleParams, input: Float): Float =
    process(input, params.reverbSize, params.reverbDamping, params.reverbMix)
}

internal class CapacitorDsp(private val sampleRate: Float, private val polarized: Boolean) {
  private var prevX = 0f
  private var prevY = 0f

  fun process(params: ModuleParams, input: Float): Float {
    val dt = 1f / sampleRate
    val cFarads = params.capacitanceUf.coerceIn(0.001f, 1000f) * 1e-6f
    val rOhms = params.resistanceOhms.coerceIn(50f, 50_000f)
    val tau = rOhms * cFarads

    val rcOut =
      if (params.capMode == PassiveFilterMode.SERIES_HPF) {
        val alpha = tau / (tau + dt)
        val y = alpha * (prevY + input - prevX)
        prevX = input
        prevY = y
        y
      } else {
        val alpha = dt / (tau + dt)
        val y = prevY + alpha * (input - prevY)
        prevX = input
        prevY = y
        y
      }

    if (!polarized) return rcOut

    val signed = if (params.capPolarityForward) rcOut else -rcOut
    val clamped =
      if (signed < -0.35f) {
        -0.35f + (signed + 0.35f) * 0.28f
      } else {
        signed
      }
    return if (params.capPolarityForward) clamped else -clamped
  }
}

internal class InductorDsp(private val sampleRate: Float) {
  private var prevX = 0f
  private var prevY = 0f

  fun process(params: ModuleParams, input: Float): Float {
    val dt = 1f / sampleRate
    val lHenries = params.inductanceMh.coerceIn(0.5f, 1000f) * 1e-3f
    val rOhms = params.resistanceOhms.coerceIn(50f, 20_000f)
    val tau = lHenries / rOhms

    return if (params.inductorSeriesLpf) {
      val alpha = dt / (tau + dt)
      val y = prevY + alpha * (input - prevY)
      prevX = input
      prevY = y
      y
    } else {
      val alpha = tau / (tau + dt)
      val y = alpha * (prevY + input - prevX)
      prevX = input
      prevY = y
      y
    }
  }
}

internal class NpnTransistorDsp {
  fun process(params: ModuleParams, collectorIn: Float, baseCv: Float): Float {
    val vBase = (params.baseBias + baseCv * 0.85f).coerceIn(-0.5f, 2.2f)
    val conduction = ((vBase - 0.35f) / 0.65f).coerceIn(0f, 2.2f)
    val gain = (params.transistorBeta / 100f) * params.driveGain * conduction
    val driven = collectorIn * gain
    val biasShift = 0.14f * conduction
    return (tanh((driven + biasShift).toDouble()) - tanh(biasShift.toDouble())).toFloat()
  }
}

internal class PreampDsp {
  fun process(params: ModuleParams, input: Float): Float {
    val gain = params.preampGain.coerceIn(0.5f, 12f)
    if (abs(gain - 1f) < 0.01f && params.preampWarmth <= 0.01f) return input
    val warmth = params.preampWarmth.coerceIn(0f, 1f) * 0.32f
    val driven = input * gain
    return (tanh((driven + warmth).toDouble()) - tanh(warmth.toDouble())).toFloat()
  }
}

internal class DiodeClipperDsp {
  fun process(params: ModuleParams, input: Float): Float {
    val x = input * params.driveGain.coerceIn(0.5f, 8f)
    return when (params.diodeType) {
      DiodeType.SILICON -> (tanh((x * 1.4).toDouble()) * 0.72).toFloat()
      DiodeType.GERMANIUM -> (tanh((x * 2.4).toDouble()) * 0.42).toFloat()
      DiodeType.LED_ASYM -> {
        val pos = if (x > 0f) tanh((x * 0.9).toDouble()) * 0.95 else tanh((x * 1.6).toDouble()) * 0.65
        pos.toFloat()
      }
    }
  }
}

internal class TransformerDsp(private val sampleRate: Float) {
  private var prevX = 0f
  private var prevY = 0f
  private val alpha = (1f / (2f * PI.toFloat() * 26f)) / ((1f / (2f * PI.toFloat() * 26f)) + (1f / sampleRate))

  fun process(params: ModuleParams, input: Float): Float {
    val acCoupled = alpha * (prevY + input - prevX)
    prevX = input
    prevY = acCoupled
    val stepped = acCoupled * params.transformerRatio.coerceIn(0.5f, 4.5f)
    val sat = params.preampWarmth.coerceIn(0f, 1f)
    return if (sat > 0.05f) {
      tanh((stepped * (1f + sat * 0.8f)).toDouble()).toFloat() / (1f + sat * 0.3f)
    } else {
      stepped.coerceIn(-1.5f, 1.5f)
    }
  }
}

internal class SpeakerCabDsp(private val sampleRate: Float) {
  private val thumpBiquad = BiquadDsp(sampleRate)
  private val coneLpf = BiquadDsp(sampleRate)

  fun process(params: ModuleParams, input: Float): Float {
    if (thumpBiquad.shouldRefreshCoeffs()) {
      thumpBiquad.updateLowShelf(params.cabResonanceHz.coerceIn(60f, 220f), 4.5f)
      coneLpf.updateFilter(FilterMode.LOW_PASS, params.cabBrightness.coerceIn(1800f, 9000f), 0.9f)
    }
    return coneLpf.processSample(thumpBiquad.processSample(input))
  }
}

internal class WooferDsp(private val sampleRate: Float) {
  private val bodyPeak = BiquadDsp(sampleRate)
  private val coneLpf = BiquadDsp(sampleRate)

  fun process(params: ModuleParams, input: Float): Float {
    if (bodyPeak.shouldRefreshCoeffs()) {
      val resHz = params.cabResonanceHz.coerceIn(45f, 180f)
      val q = (0.6f + (1f - params.wooferDamping.coerceIn(0f, 1f)) * 1.4f)
      bodyPeak.updatePeaking(resHz, q, 5.0f)
      coneLpf.updateFilter(FilterMode.LOW_PASS, params.cabBrightness.coerceIn(450f, 5500f), 0.75f)
    }
    val shaped = coneLpf.processSample(bodyPeak.processSample(input))
    return tanh((shaped * 1.1).toDouble()).toFloat()
  }
}

internal class SubwooferDsp(private val sampleRate: Float) {
  private val portBoost = BiquadDsp(sampleRate)
  private val subLpf = BiquadDsp(sampleRate)

  fun process(params: ModuleParams, input: Float): Float {
    if (portBoost.shouldRefreshCoeffs()) {
      val tune = params.subTuningHz.coerceIn(26f, 80f)
      portBoost.updateLowShelf(tune, params.ampBassDb.coerceIn(-6f, 16f))
      subLpf.updateFilter(FilterMode.LOW_PASS, params.cabBrightness.coerceIn(55f, 240f), 0.95f)
    }
    val sub = subLpf.processSample(portBoost.processSample(input))
    return tanh((sub * 1.18).toDouble()).toFloat()
  }
}

internal class OpAmpDsp {
  fun process(params: ModuleParams, inPos: Float, inNeg: Float): Float {
    val diff = if (params.opAmpInverting) -(inPos + inNeg) else (inPos - inNeg)
    val gain = params.preampGain.coerceIn(0.25f, 12f)
    return tanh((diff * gain).toDouble()).toFloat() * 1.05f
  }
}

internal class ZenerDiodeDsp {
  fun process(params: ModuleParams, input: Float): Float {
    val vz = params.zenerThreshold.coerceIn(0.15f, 1.2f)
    val x = input * params.driveGain.coerceIn(0.5f, 6f)
    return when {
      x > vz -> vz + tanh(((x - vz) * 2.5).toDouble()).toFloat() * 0.12f
      x < -0.65f -> -0.65f + tanh(((x + 0.65f) * 2.5).toDouble()).toFloat() * 0.12f
      else -> x
    }
  }
}

internal class LedDiodeDsp {
  fun process(params: ModuleParams, input: Float): Float {
    val x = input * params.driveGain.coerceIn(0.5f, 6f)
    return tanh((x * 1.15).toDouble()).toFloat() * 0.92f
  }
}

internal class SwitchSpdtDsp {
  fun process(params: ModuleParams, input: Float): Float =
    when (params.switchMode) {
      SwitchMode.PASS -> input
      SwitchMode.MUTE -> 0f
      SwitchMode.INVERT -> -input
    }
}

internal class BitcrusherDsp {
  private var holdCounter = 0
  private var heldSample = 0f

  fun process(params: ModuleParams, input: Float): Float {
    val factor = params.downsampleFactor.coerceIn(1, 32)
    if (holdCounter == 0) {
      val bits = params.bitDepth.coerceIn(2, 16)
      val levels = (1 shl (bits - 1)).toFloat()
      val driven = (input * params.driveGain.coerceIn(0.5f, 4f)).coerceIn(-1f, 1f)
      heldSample = kotlin.math.round(driven * levels) / levels
    }
    holdCounter = (holdCounter + 1) % factor
    return heldSample
  }
}

internal class NoiseGateDsp(private val sampleRate: Float) {
  private var env = 0f

  fun process(params: ModuleParams, input: Float): Float {
    val absIn = abs(input)
    val attack = 1f - exp(-1f / (0.003f * sampleRate))
    val release = 1f - exp(-1f / (params.releaseSec.coerceIn(0.02f, 0.8f) * sampleRate))
    env += (absIn - env) * (if (absIn > env) attack else release)
    val thresh = params.gateThreshold.coerceIn(0.005f, 0.5f)
    val gateGain =
      if (env >= thresh) 1f
      else (env / thresh).coerceIn(0f, 1f).let { it * it }
    return input * gateGain
  }
}

/**
 * Reusable dual-tap crossfading granular pitch shifter (smooth, low-latency, +/-24 semitones).
 */
internal class PitchShifterDsp(sampleRate: Float) {
  private val windowSamples = (sampleRate * 0.04f).toInt().coerceIn(512, 2048)
  private val ringSize = 4096
  private val ring = FloatArray(ringSize)
  private var writePos = 0
  private var grainPhase = 0f

  fun shiftSample(input: Float, totalSemitones: Float): Float {
    ring[writePos] = input
    val ratio = 2f.pow(totalSemitones.coerceIn(-24f, 24f) / 12f).coerceIn(0.25f, 4.0f)
    val pitched =
      if (abs(ratio - 1f) < 0.005f) {
        input
      } else {
        grainPhase += (1f - ratio) / windowSamples
        while (grainPhase >= 1f) grainPhase -= 1f
        while (grainPhase < 0f) grainPhase += 1f

        val phaseB = (grainPhase + 0.5f) % 1f
        val sampleA = readInterpolated(grainPhase * windowSamples)
        val sampleB = readInterpolated(phaseB * windowSamples)
        val weightA = 1f - abs(2f * grainPhase - 1f)
        val weightB = 1f - abs(2f * phaseB - 1f)
        sampleA * weightA + sampleB * weightB
      }
    writePos = (writePos + 1) % ringSize
    return pitched
  }

  fun process(params: ModuleParams, input: Float, pitchCv: Float): Float {
    val totalSemis = params.pitchSemitones + params.pitchCents / 100f + pitchCv * 12f
    val wet = shiftSample(input, totalSemis)
    val mix = params.pitchMix.coerceIn(0f, 1f)
    return input * (1f - mix) + wet * mix
  }

  private fun readInterpolated(delaySamples: Float): Float {
    var pos = writePos - delaySamples
    while (pos < 0f) pos += ringSize
    while (pos >= ringSize) pos -= ringSize
    val i0 = pos.toInt().coerceIn(0, ringSize - 1)
    val i1 = (i0 + 1) % ringSize
    val frac = pos - i0
    return ring[i0] * (1f - frac) + ring[i1] * frac
  }
}

/**
 * 1-to-2 Signal Divider / Splitter: Buffered copy, Resistive Divider, 2-Way Crossover, or Phase Split.
 */
internal class SignalSplitterDsp(sampleRate: Float) {
  private val lpf = BiquadDsp(sampleRate)
  private val hpf = BiquadDsp(sampleRate)
  @JvmField var out1 = 0f
  @JvmField var out2 = 0f

  data class SplitOutputs(val out1: Float, val out2: Float)

  fun processFast(params: ModuleParams, input: Float) {
    when (params.splitterMode) {
      SplitterMode.PARALLEL -> {
        out1 = input * params.splitGain1
        out2 = input * params.splitGain2
      }
      SplitterMode.DIVIDER -> {
        val ratio = params.splitDividerRatio.coerceIn(0.05f, 0.95f)
        out1 = input * ratio * params.splitGain1
        out2 = input * (1f - ratio) * params.splitGain2
      }
      SplitterMode.CROSSOVER -> {
        if (lpf.shouldRefreshCoeffs()) {
          val f = params.splitCrossoverHz.coerceIn(60f, 6000f)
          lpf.updateFilter(FilterMode.LOW_PASS, f, 0.707f)
          hpf.updateFilter(FilterMode.HIGH_PASS, f, 0.707f)
        }
        out1 = lpf.processSample(input) * params.splitGain1
        out2 = hpf.processSample(input) * params.splitGain2
      }
      SplitterMode.PHASE_SPLIT -> {
        out1 = input * params.splitGain1
        out2 = -input * params.splitGain2
      }
    }
  }

  fun process(params: ModuleParams, input: Float): SplitOutputs {
    processFast(params, input)
    return SplitOutputs(out1, out2)
  }
}

/**
 * Class-A Single-Ended Triode Tube Amplifier with power-supply sag and 2-band tone stack.
 */
internal class ClassAAmpDsp(sampleRate: Float) {
  private var sagEnv = 0f
  private val bassEq = BiquadDsp(sampleRate)
  private val trebleEq = BiquadDsp(sampleRate)
  @JvmField var outMain = 0f
  @JvmField var outPre = 0f

  data class Outputs(val out: Float, val preOut: Float)

  fun processFast(params: ModuleParams, input: Float, gainCv: Float) {
    val dynGain = (params.preampGain * (1f + gainCv * 0.5f)).coerceIn(0.4f, 10f)
    val absIn = abs(input * dynGain)
    sagEnv = sagEnv * 0.996f + absIn * 0.004f
    val sag = params.classASag.coerceIn(0f, 1.5f)
    val warmth = params.preampWarmth.coerceIn(0f, 1f)
    val sagAtten = 1f / (1f + sagEnv * sag * 1.6f)
    val bias = 0.24f * warmth
    val driven = input * dynGain * sagAtten
    val tubeStage =
      if (warmth <= 0.01f && sag <= 0.01f && abs(driven) <= 1.0f) {
        driven
      } else {
        (tanh((driven + bias).toDouble()) - tanh(bias.toDouble())).toFloat()
      }

    if (bassEq.shouldRefreshCoeffs()) {
      bassEq.updateLowShelf(115f, params.ampBassDb)
      trebleEq.updateHighShelf(3800f, params.ampTrebleDb)
    }
    var toned = if (abs(params.ampBassDb) >= 0.02f) bassEq.processSample(tubeStage) else tubeStage
    if (abs(params.ampTrebleDb) >= 0.02f) {
      toned = trebleEq.processSample(toned)
    }
    outMain = (toned * params.ampMasterVol).coerceIn(-1.4f, 1.4f)
    outPre = tubeStage
  }

  fun process(params: ModuleParams, input: Float, gainCv: Float): Outputs {
    processFast(params, input, gainCv)
    return Outputs(out = outMain, preOut = outPre)
  }
}

/**
 * Class-D High-Headroom Dual-Input Digital Switching Power Amplifier with Sub Crossover.
 */
internal class ClassDAmpDsp(sampleRate: Float) {
  private val bassEq = BiquadDsp(sampleRate)
  private val trebleEq = BiquadDsp(sampleRate)
  private val subLpf = BiquadDsp(sampleRate)
  @JvmField var outMain = 0f
  @JvmField var outSub = 0f

  data class Outputs(val out: Float, val subOut: Float)

  fun processFast(params: ModuleParams, inA: Float, inB: Float) {
    val sum = inA * params.ampCh1Gain + inB * params.ampCh2Gain
    if (bassEq.shouldRefreshCoeffs()) {
      bassEq.updateLowShelf(95f, params.ampBassDb)
      trebleEq.updateHighShelf(5200f, params.ampTrebleDb)
      subLpf.updateFilter(FilterMode.LOW_PASS, 120f, 0.85f)
    }
    var eq = if (abs(params.ampBassDb) >= 0.02f) bassEq.processSample(sum) else sum
    if (abs(params.ampTrebleDb) >= 0.02f) {
      eq = trebleEq.processSample(eq)
    }
    val scaled = eq * params.driveGain * params.ampMasterVol
    outMain =
      if (params.driveGain <= 1.01f && abs(scaled) <= 1.0f) {
        scaled
      } else {
        (tanh((scaled * 0.85f).toDouble()) * 1.12).toFloat().coerceIn(-1.35f, 1.35f)
      }
    outSub = (subLpf.processSample(outMain) * 1.15f).coerceIn(-1.35f, 1.35f)
  }

  fun process(params: ModuleParams, inA: Float, inB: Float): Outputs {
    processFast(params, inA, inB)
    return Outputs(out = outMain, subOut = outSub)
  }
}

/**
 * High-Gain Overdrive / Fuzz Guitar Stack Amplifier with asymmetric crunch & presence bite.
 */
internal class FuzzAmpDsp(sampleRate: Float) {
  private val bassEq = BiquadDsp(sampleRate)
  private val biteEq = BiquadDsp(sampleRate)
  private val smoothLpf = BiquadDsp(sampleRate)

  fun process(params: ModuleParams, input: Float, driveCv: Float): Float {
    val drive = (params.driveGain * (1f + driveCv * 0.6f)).coerceIn(0.8f, 12f)
    val x = input * drive
    val fuzz =
      if (x >= 0f) {
        tanh((x * 1.7).toDouble()).toFloat() * 0.92f
      } else {
        tanh((x * 2.6).toDouble()).toFloat() * 0.68f
      }
    if (bassEq.shouldRefreshCoeffs()) {
      bassEq.updateLowShelf(130f, params.ampBassDb)
      biteEq.updatePeaking(2600f, 1.3f, params.ampTrebleDb + params.fuzzBite * 6f)
      smoothLpf.updateFilter(FilterMode.LOW_PASS, 5400f, 0.75f)
    }
    val shaped = smoothLpf.processSample(biteEq.processSample(bassEq.processSample(fuzz)))
    return (shaped * params.ampMasterVol).coerceIn(-1.35f, 1.35f)
  }
}

/**
 * Differential Push-Pull Bridge Amplifier (+IN - -IN -> BTL Out & Inverted Out).
 */
internal class BridgeAmpDsp(sampleRate: Float) {
  private val bassEq = BiquadDsp(sampleRate)
  private val trebleEq = BiquadDsp(sampleRate)
  @JvmField var outBtl = 0f
  @JvmField var outInv = 0f

  data class Outputs(val btlOut: Float, val invOut: Float)

  fun processFast(params: ModuleParams, inPos: Float, inNeg: Float) {
    val gain = params.preampGain.coerceIn(0.5f, 8f)
    val diff = (inPos - inNeg) * gain
    if (bassEq.shouldRefreshCoeffs()) {
      bassEq.updateLowShelf(100f, params.ampBassDb)
      trebleEq.updateHighShelf(4500f, params.ampTrebleDb)
    }
    var eq = if (abs(params.ampBassDb) >= 0.02f) bassEq.processSample(diff) else diff
    if (abs(params.ampTrebleDb) >= 0.02f) {
      eq = trebleEq.processSample(eq)
    }
    val outLin = eq * params.ampMasterVol
    outBtl =
      if (gain <= 1.01f && abs(outLin) <= 1.0f) {
        outLin
      } else {
        (tanh(outLin.toDouble()) * 1.05).toFloat().coerceIn(-1.4f, 1.4f)
      }
    outInv = -outBtl
  }

  fun process(params: ModuleParams, inPos: Float, inNeg: Float): Outputs {
    processFast(params, inPos, inNeg)
    return Outputs(btlOut = outBtl, invOut = outInv)
  }
}

/**
 * Multi-input Amplifier Machine: Pitch + Speed + 3-Band EQ + Voicing + Main/Sub/Pre outputs.
 * Passes audio 100% unmodified when controls are at neutral / 0-change state.
 */
internal class AmplifierMachineDsp(sampleRate: Float) {
  private val pitchShifter = PitchShifterDsp(sampleRate)
  private val bassEq = BiquadDsp(sampleRate)
  private val midEq = BiquadDsp(sampleRate)
  private val trebleEq = BiquadDsp(sampleRate)
  private val subLpf = BiquadDsp(sampleRate)
  private val reverb = ReverbDsp(sampleRate)
  @JvmField var outMain = 0f
  @JvmField var outSub = 0f
  @JvmField var outPre = 0f

  data class AmpOutputs(
    val mainOut: Float,
    val subOut: Float,
    val preOut: Float,
  )

  fun processFast(
    params: ModuleParams,
    ch1In: Float,
    ch2In: Float,
    auxIn: Float,
    pitchCv: Float,
    filePlayingInChain: Boolean,
  ) {
    val preMix =
      ch1In * params.ampCh1Gain +
        ch2In * params.ampCh2Gain +
        auxIn * params.ampAuxGain

    val pitchSemis = params.ampPitchSemitones + pitchCv * 12f
    val speedPitchFactor = if (filePlayingInChain) 1f else params.ampSpeed
    val speedSemis = (kotlin.math.ln(speedPitchFactor.coerceIn(0.4f, 2.5f).toDouble()) / kotlin.math.ln(2.0) * 12.0).toFloat()
    val totalSemis = pitchSemis + speedSemis
    val pitched = pitchShifter.shiftSample(preMix, totalSemis)

    var bExtra = 0f
    var mExtra = 0f
    var tExtra = 0f
    when (params.ampVoicing) {
      AmpVoicing.STUDIO -> Unit
      AmpVoicing.TUBE -> { bExtra = 2f; mExtra = 1.5f; tExtra = -1.5f }
      AmpVoicing.HIFI -> { bExtra = 1.5f; mExtra = -1.5f; tExtra = 2.5f }
      AmpVoicing.BASS_PRO -> { bExtra = 5.5f; mExtra = -1f; tExtra = -1f }
    }
    val totalBassDb = params.ampBassDb + bExtra
    val totalMidDb = params.ampMidDb + mExtra
    val totalTrebleDb = params.ampTrebleDb + tExtra

    if (bassEq.shouldRefreshCoeffs()) {
      bassEq.updateLowShelf(105f, totalBassDb)
      midEq.updatePeaking(1100f, 1.1f, totalMidDb)
      trebleEq.updateHighShelf(4200f, totalTrebleDb)
      subLpf.updateFilter(FilterMode.LOW_PASS, 125f, 0.85f)
    }

    var eqOut = if (abs(totalBassDb) > 0.02f) bassEq.processSample(pitched) else pitched
    if (abs(totalMidDb) > 0.02f) {
      eqOut = midEq.processSample(eqOut)
    }
    if (abs(totalTrebleDb) > 0.02f) {
      eqOut = trebleEq.processSample(eqOut)
    }

    val safeDrive = params.driveGain.coerceIn(0.3f, 5f)
    val driven =
      if (params.ampVoicing != AmpVoicing.TUBE && safeDrive <= 1.01f && abs(eqOut) <= 1.0f) {
        eqOut * safeDrive
      } else {
        val satBias = if (params.ampVoicing == AmpVoicing.TUBE) 0.12 else 0.0
        (tanh((eqOut * safeDrive + satBias)) - tanh(satBias)).toFloat()
      }
    val reverbed =
      if (params.reverbMix > 0.005f) {
        reverb.process(driven, params.reverbSize, params.reverbDamping, params.reverbMix)
      } else {
        driven
      }
    outMain = (reverbed * params.ampMasterVol).coerceIn(-1.4f, 1.4f)
    outSub = (subLpf.processSample(driven) * params.ampMasterVol * 1.15f).coerceIn(-1.4f, 1.4f)
    outPre = preMix
  }

  fun process(
    params: ModuleParams,
    ch1In: Float,
    ch2In: Float,
    auxIn: Float,
    pitchCv: Float,
    filePlayingInChain: Boolean,
  ): AmpOutputs {
    processFast(params, ch1In, ch2In, auxIn, pitchCv, filePlayingInChain)
    return AmpOutputs(mainOut = outMain, subOut = outSub, preOut = outPre)
  }
}

internal class AudioFilePlayerDsp {
  @Volatile private var readIndex = 0.0
  @Volatile private var pendingSeekFrac = -1f
  @JvmField var outAudio = 0f
  @JvmField var outGate = 0f

  fun reset() {
    readIndex = 0.0
    pendingSeekFrac = -1f
  }

  fun seekFraction(fraction: Float, buffer: FloatArray?) {
    val clamped = fraction.coerceIn(0f, 1f)
    if (buffer != null && buffer.isNotEmpty()) {
      readIndex = (clamped * buffer.lastIndex).toDouble()
    }
    pendingSeekFrac = clamped
  }

  fun currentSec(sampleRate: Float): Float = (readIndex / sampleRate.toDouble()).toFloat().coerceAtLeast(0f)

  fun durationSec(sampleRate: Float, buffer: FloatArray?): Float =
    if (buffer == null || buffer.isEmpty()) 0f else (buffer.size.toFloat() / sampleRate)

  fun processFast(params: ModuleParams, buffer: FloatArray?, speedMultiplier: Float = 1f) {
    if (buffer == null || buffer.isEmpty()) {
      outAudio = 0f
      outGate = 0f
      return
    }
    val seek = pendingSeekFrac
    if (seek >= 0f) {
      pendingSeekFrac = -1f
      readIndex = (seek.coerceIn(0f, 1f) * buffer.lastIndex).toDouble()
    }
    if (!params.filePlaying) {
      outAudio = 0f
      outGate = 0f
      return
    }
    val idx = readIndex.toInt().coerceIn(0, buffer.lastIndex)
    val nextIdx = if (idx + 1 < buffer.size) idx + 1 else if (params.fileLoop) 0 else idx
    val frac = (readIndex - idx).toFloat()
    val sample = (buffer[idx] * (1f - frac) + buffer[nextIdx] * frac) * params.inputGain

    readIndex += (params.fileSpeed * speedMultiplier).coerceIn(0.25f, 3.0f).toDouble()
    if (readIndex >= buffer.size) {
      readIndex = if (params.fileLoop) readIndex % buffer.size else (buffer.size - 1).toDouble()
    }
    outAudio = sample
    outGate = if (abs(sample) > 0.12f) 1f else 0f
  }

  fun process(params: ModuleParams, buffer: FloatArray?, speedMultiplier: Float = 1f): Pair<Float, Float> {
    processFast(params, buffer, speedMultiplier)
    return outAudio to outGate
  }
}

internal class EnvelopeDsp(private val sampleRate: Float) {
  private enum class Stage {
    IDLE,
    ATTACK,
    DECAY,
    SUSTAIN,
    RELEASE,
  }

  private var stage = Stage.IDLE
  private var value = 0f
  private var prevGate = false
  @JvmField var outAudio = 0f
  @JvmField var outEnv = 0f

  fun processFast(
    params: ModuleParams,
    audioIn: Float,
    hasAudioIn: Boolean,
    extGateCv: Float,
    manualPulsePending: Boolean,
  ) {
    val gate = params.gateHeld || extGateCv > 0.45f
    if (manualPulsePending || (gate && !prevGate)) {
      stage = Stage.ATTACK
    } else if (!gate && prevGate && stage != Stage.IDLE) {
      stage = Stage.RELEASE
    }
    prevGate = gate

    val attackRate = 1f / (params.attackSec.coerceAtLeast(0.002f) * sampleRate)
    val decayCoeff = exp(-4.5f / (params.decaySec.coerceAtLeast(0.005f) * sampleRate))
    val releaseCoeff = exp(-4.5f / (params.releaseSec.coerceAtLeast(0.005f) * sampleRate))
    val sustain = params.sustainLevel.coerceIn(0f, 1f)

    when (stage) {
      Stage.IDLE -> value = 0f
      Stage.ATTACK -> {
        value += attackRate
        if (value >= 1f) {
          value = 1f
          stage = Stage.DECAY
        }
      }
      Stage.DECAY -> {
        value = sustain + (value - sustain) * decayCoeff
        if (abs(value - sustain) < 0.001f) {
          value = sustain
          stage = if (gate) Stage.SUSTAIN else Stage.RELEASE
        }
      }
      Stage.SUSTAIN -> {
        value = sustain
        if (!gate) stage = Stage.RELEASE
      }
      Stage.RELEASE -> {
        value *= releaseCoeff
        if (value < 0.0005f) {
          value = 0f
          stage = Stage.IDLE
        }
      }
    }

    outAudio = if (hasAudioIn) audioIn * value else 0f
    outEnv = value
  }

  fun process(
    params: ModuleParams,
    audioIn: Float,
    hasAudioIn: Boolean,
    extGateCv: Float,
    manualPulsePending: Boolean,
  ): Pair<Float, Float> {
    processFast(params, audioIn, hasAudioIn, extGateCv, manualPulsePending)
    return outAudio to outEnv
  }
}

internal class BiquadDsp(private val sampleRate: Float) {
  private var b0 = 1.0
  private var b1 = 0.0
  private var b2 = 0.0
  private var a1 = 0.0
  private var a2 = 0.0

  private var x1 = 0.0
  private var x2 = 0.0
  private var y1 = 0.0
  private var y2 = 0.0

  private var updateCounter = 15

  fun updateLowShelf(freqHz: Float, gainDb: Float) {
    val f0 = freqHz.coerceIn(25f, sampleRate * 0.42f).toDouble()
    val a = 10.0.pow(gainDb.coerceIn(-20f, 20f).toDouble() / 40.0)
    val w0 = 2.0 * PI * f0 / sampleRate
    val cosW0 = cos(w0)
    val sinW0 = sin(w0)
    val alpha = sinW0 / 2.0 * sqrt((a + 1.0 / a) * (1.0 / 0.9 - 1.0) + 2.0)
    val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

    val a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
    b0 = (a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)) / a0
    b1 = (2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)) / a0
    b2 = (a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)) / a0
    a1 = (-2.0 * ((a - 1.0) + (a + 1.0) * cosW0)) / a0
    a2 = ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0
  }

  fun updateHighShelf(freqHz: Float, gainDb: Float) {
    val f0 = freqHz.coerceIn(500f, sampleRate * 0.45f).toDouble()
    val a = 10.0.pow(gainDb.coerceIn(-20f, 20f).toDouble() / 40.0)
    val w0 = 2.0 * PI * f0 / sampleRate
    val cosW0 = cos(w0)
    val sinW0 = sin(w0)
    val alpha = sinW0 / 2.0 * sqrt((a + 1.0 / a) * (1.0 / 0.9 - 1.0) + 2.0)
    val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

    val a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
    b0 = (a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)) / a0
    b1 = (-2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)) / a0
    b2 = (a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)) / a0
    a1 = (2.0 * ((a - 1.0) - (a + 1.0) * cosW0)) / a0
    a2 = ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0
  }

  fun updatePeaking(freqHz: Float, q: Float, gainDb: Float) {
    val f0 = freqHz.coerceIn(100f, sampleRate * 0.43f).toDouble()
    val a = 10.0.pow(gainDb.coerceIn(-16f, 16f).toDouble() / 40.0)
    val w0 = 2.0 * PI * f0 / sampleRate
    val cosW0 = cos(w0)
    val alpha = sin(w0) / (2.0 * q.coerceIn(0.4f, 6f))
    val a0 = 1.0 + alpha / a
    b0 = (1.0 + alpha * a) / a0
    b1 = (-2.0 * cosW0) / a0
    b2 = (1.0 - alpha * a) / a0
    a1 = (-2.0 * cosW0) / a0
    a2 = (1.0 - alpha / a) / a0
  }

  fun updateFilter(mode: FilterMode, cutoffHz: Float, q: Float) {
    val f0 = cutoffHz.coerceIn(28f, sampleRate * 0.43f).toDouble()
    val safeQ = q.coerceIn(0.5f, 12.0f).toDouble()
    val w0 = 2.0 * PI * f0 / sampleRate
    val cosW0 = cos(w0)
    val alpha = sin(w0) / (2.0 * safeQ)
    val a0 = 1.0 + alpha

    when (mode) {
      FilterMode.LOW_PASS -> {
        b0 = ((1.0 - cosW0) / 2.0) / a0
        b1 = (1.0 - cosW0) / a0
        b2 = ((1.0 - cosW0) / 2.0) / a0
      }
      FilterMode.HIGH_PASS -> {
        b0 = ((1.0 + cosW0) / 2.0) / a0
        b1 = (-(1.0 + cosW0)) / a0
        b2 = ((1.0 + cosW0) / 2.0) / a0
      }
      FilterMode.BAND_PASS -> {
        b0 = alpha / a0
        b1 = 0.0
        b2 = (-alpha) / a0
      }
    }
    a1 = (-2.0 * cosW0) / a0
    a2 = (1.0 - alpha) / a0
  }

  fun shouldRefreshCoeffs(): Boolean {
    updateCounter = (updateCounter + 1) and 15
    return updateCounter == 0
  }

  fun processSample(input: Float): Float {
    val x = input.toDouble()
    var y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
    if (!y.isFinite() || abs(y) > 16.0) {
      y = tanh(y.coerceIn(-16.0, 16.0))
    }
    x2 = x1
    x1 = x
    y2 = y1
    y1 = y
    return y.toFloat()
  }
}

internal class DelayDsp(private val sampleRate: Float) {
  private val maxSamples = (sampleRate * 1.2f).toInt()
  private val buffer = FloatArray(maxSamples)
  private var writeIdx = 0

  fun process(params: ModuleParams, input: Float): Float {
    val mix = params.delayMix.coerceIn(0f, 1f)
    val delaySamples = ((params.delayMs / 1000f) * sampleRate).toInt().coerceIn(1, maxSamples - 2)
    var readIdx = writeIdx - delaySamples
    if (readIdx < 0) readIdx += maxSamples
    val delayed = buffer[readIdx]
    val fb = params.delayFeedback.coerceIn(0f, 0.88f)
    buffer[writeIdx] = tanh((input + delayed * fb).toDouble()).toFloat()
    writeIdx++
    if (writeIdx >= maxSamples) writeIdx = 0
    if (mix <= 0.002f) return input
    return input * (1f - mix) + delayed * mix
  }
}

internal class AudioInputDsp(private val sampleRate: Float) {
  private var phase = 0f
  private var pluckCounter = 0
  private var pinkB0 = 0f
  private var pinkB1 = 0f
  private var pinkB2 = 0f
  private val filePlayer = AudioFilePlayerDsp()
  @JvmField var outAudio = 0f
  @JvmField var outGate = 0f

  fun resetFile() {
    filePlayer.reset()
  }

  fun seekFileFraction(fraction: Float, buffer: FloatArray?) {
    filePlayer.seekFraction(fraction, buffer)
  }

  fun currentFileSec(): Float = filePlayer.currentSec(sampleRate)

  fun fileDurationSec(buffer: FloatArray?): Float = filePlayer.durationSec(sampleRate, buffer)

  fun processFast(
    params: ModuleParams,
    micSample: Float,
    fileBuffer: FloatArray?,
    speedMultiplier: Float = 1f,
  ) {
    when (params.inputSource) {
      InputSourceMode.MICROPHONE -> {
        outAudio = micSample * params.inputGain
        outGate = if (abs(micSample) > 0.08f) 1f else 0f
      }
      InputSourceMode.AUDIO_FILE -> {
        filePlayer.processFast(params, fileBuffer, speedMultiplier)
        outAudio = filePlayer.outAudio
        outGate = filePlayer.outGate
      }
      InputSourceMode.PLUCK -> {
        val periodSamples = (sampleRate * 0.75f / speedMultiplier.coerceIn(0.4f, 2.5f)).toInt().coerceAtLeast(200)
        pluckCounter = (pluckCounter + 1) % periodSamples
        val t = pluckCounter / sampleRate
        val env = exp(-t * 9.5f)
        phase += 130.81f / sampleRate
        if (phase >= 1f) phase -= 1f
        val tone = sin(phase * TWO_PI) * 0.65f + sin(phase * TWO_PI * 2f) * 0.35f
        outAudio = tone * env * params.inputGain
        outGate = if (pluckCounter < (sampleRate * 0.14f).toInt()) 1f else 0f
      }
      InputSourceMode.NOISE -> {
        val white = Random.nextFloat() * 2f - 1f
        pinkB0 = 0.997f * pinkB0 + white * 0.029f
        pinkB1 = 0.985f * pinkB1 + white * 0.032f
        pinkB2 = 0.950f * pinkB2 + white * 0.048f
        val pink = (pinkB0 + pinkB1 + pinkB2 + white * 0.12f) * 0.55f
        outAudio = pink * params.inputGain
        outGate = 1f
      }
      InputSourceMode.DRONE -> {
        phase += 65.41f / sampleRate
        if (phase >= 1f) phase -= 1f
        val tone = sin(phase * TWO_PI) * 0.7f + (2f * phase - 1f) * 0.25f
        outAudio = tone * params.inputGain
        outGate = 1f
      }
    }
  }

  fun process(
    params: ModuleParams,
    micSample: Float,
    fileBuffer: FloatArray?,
    speedMultiplier: Float = 1f,
  ): Pair<Float, Float> {
    processFast(params, micSample, fileBuffer, speedMultiplier)
    return outAudio to outGate
  }
}

/**
 * Audacity-style Dynamics Compressor with soft knee, attack/release envelope, and makeup gain.
 */
internal class CompressorDsp(private val sampleRate: Float) {
  private var envDb = -60f
  @JvmField @Volatile var gainReductionDb = 0f

  fun process(params: ModuleParams, input: Float): Float {
    val safeIn = if (input.isFinite()) input else 0f
    if (params.compRatio <= 1.01f && abs(params.compMakeupDb) < 0.05f) {
      gainReductionDb = 0f
      return safeIn
    }
    val absIn = maxOf(abs(safeIn), 1e-6f)
    val inDb = 20f * kotlin.math.log10(absIn)
    val atkCoeff = exp(-1f / (params.attackSec.coerceIn(0.001f, 0.25f) * sampleRate))
    val relCoeff = exp(-1f / (params.releaseSec.coerceIn(0.015f, 1.0f) * sampleRate))
    val coeff = if (inDb > envDb) atkCoeff else relCoeff
    envDb = coeff * envDb + (1f - coeff) * inDb

    val threshDb = params.compThresholdDb.coerceIn(-48f, -1f)
    val ratio = params.compRatio.coerceIn(1.0f, 20f)
    val kneeDb = 4f
    val over = envDb - threshDb
    val grDb =
      when {
        over <= -kneeDb * 0.5f -> 0f
        over >= kneeDb * 0.5f -> over * (1f - 1f / ratio)
        else -> {
          val x = over + kneeDb * 0.5f
          ((x * x) / (2f * kneeDb)) * (1f - 1f / ratio)
        }
      }
    gainReductionDb = grDb
    val totalDb = -grDb + params.compMakeupDb.coerceIn(-6f, 24f)
    val linGain = 10f.pow(totalDb / 20f)
    return (safeIn * linGain).coerceIn(-1.6f, 1.6f)
  }
}

/**
 * Audacity-style Limiter / Normalizer with pre-drive, ceiling dB, and soft/hard brickwall clipping.
 */
internal class LimiterDsp(private val sampleRate: Float) {
  private var peakEnv = 0f
  @JvmField @Volatile var reductionNorm = 0f

  fun process(params: ModuleParams, input: Float): Float {
    val safeIn = if (input.isFinite()) input else 0f
    if (abs(params.limiterDriveDb) < 0.05f &&
      params.limiterCeilingDb >= -0.05f &&
      !params.limiterSoftClip &&
      abs(safeIn) <= 1.0f
    ) {
      reductionNorm = 0f
      return safeIn
    }
    val driveLin = 10f.pow(params.limiterDriveDb.coerceIn(-6f, 18f) / 20f)
    val ceilingLin = 10f.pow(params.limiterCeilingDb.coerceIn(-18f, 0f) / 20f).coerceIn(0.1f, 1.0f)
    val driven = safeIn * driveLin
    val mag = abs(driven)
    val atk = 1f - exp(-1f / (0.0008f * sampleRate))
    val rel = 1f - exp(-1f / (0.060f * sampleRate))
    peakEnv += (mag - peakEnv) * (if (mag > peakEnv) atk else rel)

    val gain = if (peakEnv > ceilingLin) ceilingLin / peakEnv else 1f
    reductionNorm = (1f - gain).coerceIn(0f, 1f)
    val limited = driven * gain
    return if (params.limiterSoftClip) {
      (tanh((limited / ceilingLin).toDouble()).toFloat() * ceilingLin).coerceIn(-1.2f, 1.2f)
    } else {
      limited.coerceIn(-ceilingLin, ceilingLin)
    }
  }
}

/**
 * Audacity-style Modulation FX: Lush Stereo-feel Chorus (modulated delay) OR 4-stage swept Phaser.
 */
internal class ChorusPhaserDsp(private val sampleRate: Float) {
  private val maxDelay = (sampleRate * 0.06f).toInt().coerceAtLeast(1024)
  private val delayBuf = FloatArray(maxDelay)
  private var writeIdx = 0
  private var lfoPhase = 0.0
  private val apX = FloatArray(4)
  private val apY = FloatArray(4)

  fun process(params: ModuleParams, input: Float): Float {
    val safeIn = if (input.isFinite()) input else 0f
    val mix = params.fxMix.coerceIn(0f, 1f)
    if (mix <= 0.002f) return safeIn
    val rate = params.fxRateHz.coerceIn(0.08f, 10f)
    lfoPhase = (lfoPhase + rate / sampleRate.toDouble()) % 1.0
    val lfo = (0.5 + 0.5 * sin(lfoPhase * 2.0 * PI)).toFloat()
    val depth = params.fxDepth.coerceIn(0f, 1f)
    val fb = params.fxFeedback.coerceIn(-0.75f, 0.75f)

    return if (!params.fxIsPhaser) {
      val baseMs = 8f + lfo * (4f + depth * 14f)
      val delaySamples = (baseMs * 0.001f * sampleRate).coerceIn(4f, (maxDelay - 3).toFloat())
      var readPos = writeIdx - delaySamples
      while (readPos < 0f) readPos += maxDelay
      val i0 = readPos.toInt() % maxDelay
      val i1 = (i0 + 1) % maxDelay
      val frac = readPos - i0
      val delayed = delayBuf[i0] * (1f - frac) + delayBuf[i1] * frac
      delayBuf[writeIdx] = tanh((safeIn + delayed * fb * 0.65f).toDouble()).toFloat()
      writeIdx = (writeIdx + 1) % maxDelay
      (safeIn * (1f - mix * 0.5f) + delayed * mix).coerceIn(-1.5f, 1.5f)
    } else {
      val fMin = 280f
      val fMax = 280f + depth * 3200f
      val sweepHz = fMin + (fMax - fMin) * lfo
      val w = (PI * sweepHz / sampleRate).coerceIn(0.01, 1.45)
      val t = kotlin.math.tan(w)
      val c = ((t - 1.0) / (t + 1.0)).toFloat()

      var sig = (safeIn + apY[3] * fb).coerceIn(-1.5f, 1.5f)
      for (stage in 0 until 4) {
        val y = c * sig + apX[stage] - c * apY[stage]
        apX[stage] = sig
        apY[stage] = if (y.isFinite()) y else 0f
        sig = apY[stage]
      }
      (safeIn * (1f - mix * 0.5f) + sig * mix).coerceIn(-1.5f, 1.5f)
    }
  }
}

/**
 * Audacity-style 5-Band Graphic Equalizer (60Hz, 250Hz, 1kHz, 4kHz, 12kHz).
 * Bypasses individual 0 dB bands for true bit-exact 0% change pass-through.
 */
internal class GraphicEqDsp(sampleRate: Float) {
  private val b60 = BiquadDsp(sampleRate)
  private val b250 = BiquadDsp(sampleRate)
  private val b1k = BiquadDsp(sampleRate)
  private val b4k = BiquadDsp(sampleRate)
  private val b12k = BiquadDsp(sampleRate)

  private var prev60 = Float.NaN
  private var prev250 = Float.NaN
  private var prev1k = Float.NaN
  private var prev4k = Float.NaN
  private var prev12k = Float.NaN

  fun process(params: ModuleParams, input: Float): Float {
    if (prev60 != params.geq60Db) {
      prev60 = params.geq60Db
      b60.updateLowShelf(60f, prev60.coerceIn(-18f, 18f))
    }
    if (prev250 != params.geq250Db) {
      prev250 = params.geq250Db
      b250.updatePeaking(250f, 1.1f, prev250.coerceIn(-18f, 18f))
    }
    if (prev1k != params.geq1kDb) {
      prev1k = params.geq1kDb
      b1k.updatePeaking(1000f, 1.1f, prev1k.coerceIn(-18f, 18f))
    }
    if (prev4k != params.geq4kDb) {
      prev4k = params.geq4kDb
      b4k.updatePeaking(4000f, 1.1f, prev4k.coerceIn(-18f, 18f))
    }
    if (prev12k != params.geq12kDb) {
      prev12k = params.geq12kDb
      b12k.updateHighShelf(12000f, prev12k.coerceIn(-18f, 18f))
    }
    var s = if (abs(params.geq60Db) >= 0.05f) b60.processSample(input) else input
    if (abs(params.geq250Db) >= 0.05f) s = b250.processSample(s)
    if (abs(params.geq1kDb) >= 0.05f) s = b1k.processSample(s)
    if (abs(params.geq4kDb) >= 0.05f) s = b4k.processSample(s)
    if (abs(params.geq12kDb) >= 0.05f) s = b12k.processSample(s)
    return s.coerceIn(-1.8f, 1.8f)
  }
}

/**
 * Audacity-style Tremolo FX (rhythmic LFO amplitude modulator with Rate CV input).
 */
internal class TremoloDsp(private val sampleRate: Float) {
  private var phase = 0.0

  fun process(params: ModuleParams, input: Float, rateCv: Float = 0f): Float {
    val depth = params.fxDepth.coerceIn(0f, 1f)
    if (depth <= 0.002f) return input
    val rate = (params.fxRateHz * (1f + rateCv * 0.6f)).coerceIn(0.2f, 24f)
    phase = (phase + rate / sampleRate.toDouble()) % 1.0
    val p = phase.toFloat()
    val lfoBipolar =
      when (params.waveform) {
        WaveformType.SINE -> sin(p * TWO_PI)
        WaveformType.TRIANGLE -> 4f * abs(p - 0.5f) - 1f
        WaveformType.SQUARE -> if (p < 0.5f) 1f else -1f
        WaveformType.SAW -> 2f * p - 1f
        WaveformType.PULSE -> if (p < 0.25f) 1f else -1f
      }
    val uni = 0.5f + 0.5f * lfoBipolar
    val gain = (1f - depth) + depth * uni
    return (input * gain).coerceIn(-1.6f, 1.6f)
  }
}

/**
 * True Stereo L/R Divider: scales Left (0..200%), Right (0..200%), and Mixed balance (0..100%)
 * while exposing independent L OUT, R OUT, and stereo MIX OUT jacks.
 */
internal class StereoDividerDsp {
  @JvmField var outL = 0f
  @JvmField var outR = 0f
  @JvmField var outMixL = 0f
  @JvmField var outMixR = 0f

  fun processFast(params: ModuleParams, inL: Float, inR: Float) {
    val monoIn = if (inL == inR) inL else (inL + inR) * 0.5f
    val lGain = params.stereoLeftGain.coerceIn(0f, 2f)
    val rGain = params.stereoRightGain.coerceIn(0f, 2f)
    val bal = params.stereoMixBalance.coerceIn(0f, 1f)
    val panL = if (bal <= 0.5f) 1f else ((1f - bal) * 2f).coerceIn(0f, 1f)
    val panR = if (bal >= 0.5f) 1f else (bal * 2f).coerceIn(0f, 1f)
    outL = (inL * lGain).coerceIn(-2.0f, 2.0f)
    outR = (inR * rGain).coerceIn(-2.0f, 2.0f)
    outMixL = (monoIn * lGain * panL).coerceIn(-2.0f, 2.0f)
    outMixR = (monoIn * rGain * panR).coerceIn(-2.0f, 2.0f)
  }
}

/**
 * Smoother (Vocal Isolator & Background Suppressor): isolates human vocal frequencies & formants
 * and dynamically attenuates background music/noise down toward silence.
 * Passes signal 0% changed when smootherStrength <= 0.002f.
 */
internal class SmootherDsp(private val sampleRate: Float) {
  private val vocalHpf1 = BiquadDsp(sampleRate).apply { updateFilter(FilterMode.HIGH_PASS, 185f, 0.72f) }
  private val vocalHpf2 = BiquadDsp(sampleRate).apply { updateFilter(FilterMode.HIGH_PASS, 220f, 0.72f) }
  private val vocalLpf = BiquadDsp(sampleRate).apply { updateFilter(FilterMode.LOW_PASS, 4600f, 0.72f) }
  private val formant1 = BiquadDsp(sampleRate).apply { updatePeaking(1050f, 1.3f, 4.5f) }
  private val formant2 = BiquadDsp(sampleRate).apply { updatePeaking(2650f, 1.4f, 5.0f) }

  private val bgLowLpf = BiquadDsp(sampleRate).apply { updateFilter(FilterMode.LOW_PASS, 165f, 0.707f) }
  private val bgHighHpf = BiquadDsp(sampleRate).apply { updateFilter(FilterMode.HIGH_PASS, 5400f, 0.707f) }

  private var vocalEnv = 0f
  private var bgEnv = 0f
  private var floorEnv = 0.002f
  private var smoothGate = 1f
  private var prevFocus = -1f
  @JvmField @Volatile var suppressionNorm = 0f

  fun process(params: ModuleParams, input: Float): Float {
    val safeIn = if (input.isFinite()) input else 0f
    val strength = params.smootherStrength.coerceIn(0f, 1f)
    if (strength <= 0.002f) {
      suppressionNorm = 0f
      return safeIn
    }

    val focus = params.smootherVocalFocus.coerceIn(0f, 1f)
    if (abs(focus - prevFocus) > 0.02f && formant1.shouldRefreshCoeffs()) {
      prevFocus = focus
      formant1.updatePeaking(1050f, 1.25f, focus * 5.5f)
      formant2.updatePeaking(2650f, 1.35f, focus * 6.0f)
      vocalLpf.updateFilter(FilterMode.LOW_PASS, 5600f - strength * 1400f, 0.75f)
    }

    val hp1 = vocalHpf1.processSample(safeIn)
    val hp2 = vocalHpf2.processSample(hp1)
    val bandBase = vocalLpf.processSample(hp2)
    val vocalFocused = formant2.processSample(formant1.processSample(bandBase))

    val bgLow = bgLowLpf.processSample(safeIn)
    val bgHigh = bgHighHpf.processSample(safeIn)
    val nonVocalMag = abs(bgLow) * 1.15f + abs(bgHigh) * 0.9f
    val vocalMag = abs(vocalFocused)

    val fastCoeff = 1f - exp(-1f / (0.006f * sampleRate))
    val relCoeff = 1f - exp(-1f / (0.075f * sampleRate))
    val floorCoeff = 1f - exp(-1f / (0.45f * sampleRate))

    vocalEnv += (vocalMag - vocalEnv) * (if (vocalMag > vocalEnv) fastCoeff else relCoeff)
    bgEnv += (nonVocalMag - bgEnv) * (if (nonVocalMag > bgEnv) fastCoeff else relCoeff)
    floorEnv += (vocalMag - floorEnv) * (if (vocalMag < floorEnv) fastCoeff * 0.4f else floorCoeff)

    val gateSens = params.smootherGate.coerceIn(0f, 1f)
    val dominance = vocalEnv / (vocalEnv + bgEnv * (0.6f + strength * 1.4f) + 1e-5f)
    val floorMargin = (vocalEnv / (floorEnv * (1.1f + gateSens * 2.2f) + 0.004f)).coerceIn(0f, 1.5f)
    val targetGate = (dominance * floorMargin).coerceIn(0f, 1f)

    // Higher strength pushes non-vocal suppression steeper toward complete silence (0f)
    val shapedTarget = targetGate.pow(1f + strength * 2.6f)
    val gateAtk = 1f - exp(-1f / (0.005f * sampleRate))
    val gateRel = 1f - exp(-1f / (0.055f * sampleRate))
    smoothGate += (shapedTarget - smoothGate) * (if (shapedTarget > smoothGate) gateAtk else gateRel)

    val isolated = vocalFocused * smoothGate * (1f + focus * 0.25f)
    suppressionNorm = (1f - smoothGate * strength).coerceIn(0f, 1f)
    return (safeIn * (1f - strength) + isolated * strength).coerceIn(-1.5f, 1.5f)
  }
}

/**
 * Harmonic Prism Exciter: adds silky high-frequency air and warm sub-octave harmonics.
 * Bypasses 100% unmodified when exciterAir == 0 and exciterSub == 0.
 */
internal class HarmonicExciterDsp(sampleRate: Float) {
  private val airHpf = BiquadDsp(sampleRate).apply { updateFilter(FilterMode.HIGH_PASS, 2800f, 0.707f) }
  private val subLpf = BiquadDsp(sampleRate).apply { updateFilter(FilterMode.LOW_PASS, 120f, 0.707f) }

  fun process(params: ModuleParams, input: Float): Float {
    val safeIn = if (input.isFinite()) input else 0f
    val air = params.exciterAir.coerceIn(0f, 1f)
    val sub = params.exciterSub.coerceIn(0f, 1f)
    if (air <= 0.002f && sub <= 0.002f) return safeIn

    val hi = airHpf.processSample(safeIn)
    val hiHarm = (tanh((hi * 3.2).toDouble()).toFloat() + hi * hi * 0.45f) * air * 0.42f
    val lo = subLpf.processSample(safeIn)
    val loHarm = (tanh((lo * 2.4).toDouble()).toFloat() - lo * 0.2f) * sub * 0.48f
    return (safeIn + hiHarm + loHarm).coerceIn(-1.6f, 1.6f)
  }
}

/**
 * Shimmer Cloud Reverb: octave-shifted ethereal reverb tail.
 * Bypasses 100% unmodified when shimmerMix == 0.
 */
internal class ShimmerVerbDsp(sampleRate: Float) {
  private val reverb = ReverbDsp(sampleRate)
  private val shifter = PitchShifterDsp(sampleRate)
  private var fbSample = 0f

  fun process(params: ModuleParams, input: Float): Float {
    val safeIn = if (input.isFinite()) input else 0f
    val mix = params.shimmerMix.coerceIn(0f, 1f)
    if (mix <= 0.002f) return safeIn

    val tankIn = safeIn + fbSample * 0.32f
    val verb = reverb.process(tankIn, params.reverbSize.coerceIn(0.3f, 1f), params.reverbDamping.coerceIn(0.1f, 0.85f), 1.0f)
    val shimmered = shifter.shiftSample(verb, params.shimmerPitchSt.coerceIn(-12f, 24f))
    fbSample = tanh(shimmered.toDouble()).toFloat()
    val cloud = verb * 0.45f + shimmered * 0.75f
    return (safeIn * (1f - mix * 0.45f) + cloud * mix).coerceIn(-1.6f, 1.6f)
  }
}

/**
 * 2-Way Nearfield Studio Monitor cabinet + ribbon tweeter/sub trim (0 dB = 0% change).
 */
internal class StudioMonitorDsp(sampleRate: Float) {
  private val lowShelf = BiquadDsp(sampleRate)
  private val airShelf = BiquadDsp(sampleRate)

  fun process(params: ModuleParams, input: Float): Float {
    val safeIn = if (input.isFinite()) input else 0f
    val subDb = params.monitorSubDb.coerceIn(-12f, 12f)
    val airDb = params.monitorTweeterDb.coerceIn(-12f, 12f)
    if (abs(subDb) < 0.02f && abs(airDb) < 0.02f) return safeIn
    if (lowShelf.shouldRefreshCoeffs()) {
      lowShelf.updateLowShelf(params.cabResonanceHz.coerceIn(45f, 120f), subDb)
      airShelf.updateHighShelf(6500f, airDb)
    }
    var s = if (abs(subDb) >= 0.02f) lowShelf.processSample(safeIn) else safeIn
    if (abs(airDb) >= 0.02f) s = airShelf.processSample(s)
    return s.coerceIn(-1.6f, 1.6f)
  }
}

/**
 * Planar / Ribbon High-Frequency Tweeter Driver.
 */
internal class TweeterRibbonDsp(sampleRate: Float) {
  private val xoverHpf = BiquadDsp(sampleRate)
  private val airShelf = BiquadDsp(sampleRate)

  fun process(params: ModuleParams, input: Float): Float {
    val safeIn = if (input.isFinite()) input else 0f
    if (xoverHpf.shouldRefreshCoeffs()) {
      xoverHpf.updateFilter(FilterMode.HIGH_PASS, params.cabResonanceHz.coerceIn(900f, 6000f), 0.72f)
      airShelf.updateHighShelf(8000f, params.monitorTweeterDb.coerceIn(-12f, 12f))
    }
    var s = xoverHpf.processSample(safeIn)
    if (abs(params.monitorTweeterDb) >= 0.02f) {
      s = airShelf.processSample(s)
    }
    return s.coerceIn(-1.6f, 1.6f)
  }
}

internal fun safeLogCutoff(baseHz: Float, cv: Float, depth: Float): Float {
  return (baseHz * exp((cv * depth * 2.4f).toDouble()).toFloat()).coerceIn(30f, 16000f)
}
