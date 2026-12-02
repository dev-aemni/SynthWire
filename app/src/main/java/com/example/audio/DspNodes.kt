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
  private var phase = 0f

  private fun polyBlep(t: Float, dt: Float): Float {
    if (dt <= 0f) return 0f
    return when {
      t < dt -> {
        val x = t / dt
        x + x - x * x - 1f
      }
      t > 1f - dt -> {
        val x = (t - 1f) / dt
        x * x + x + x + 1f
      }
      else -> 0f
    }
  }

  fun process(params: ModuleParams, fmCv: Float): Float {
    val modulatedFreq = (params.frequencyHz * 2f.pow(fmCv * params.cvDepth * 2f)).coerceIn(16f, 16000f)
    val dt = modulatedFreq / sampleRate
    phase += dt
    if (phase >= 1f) phase -= 1f

    val raw =
      when (params.waveform) {
        WaveformType.SINE -> sin(phase * TWO_PI)
        WaveformType.SAW -> (2f * phase - 1f) - polyBlep(phase, dt)
        WaveformType.SQUARE -> {
          var v = (if (phase < 0.5f) 1f else -1f) + polyBlep(phase, dt)
          var shifted = phase + 0.5f
          if (shifted >= 1f) shifted -= 1f
          v - polyBlep(shifted, dt)
        }
        WaveformType.TRIANGLE -> 4f * abs(phase - 0.5f) - 1f
        WaveformType.PULSE -> {
          val duty = params.dutyCycle.coerceIn(0.08f, 0.92f)
          if (phase < duty) 1f else -1f
        }
      }
    return raw * params.level
  }
}

internal class AcGeneratorDsp(private val sampleRate: Float) {
  private var phase = 0f

  fun process(params: ModuleParams, hzCv: Float): Float {
    val freq = (params.frequencyHz * 2f.pow(hzCv * params.cvDepth * 2f)).coerceIn(0.2f, 12000f)
    phase += freq / sampleRate
    if (phase >= 1f) phase -= 1f

    val wave =
      when (params.waveform) {
        WaveformType.SINE -> sin(phase * TWO_PI)
        WaveformType.SQUARE -> if (phase < params.dutyCycle.coerceIn(0.1f, 0.9f)) 1f else -1f
        WaveformType.TRIANGLE -> 4f * abs(phase - 0.5f) - 1f
        WaveformType.SAW -> 2f * phase - 1f
        WaveformType.PULSE -> if (phase < params.dutyCycle.coerceIn(0.05f, 0.5f)) 1f else -0.25f
      }
    return (wave * params.level + params.dcOffset).coerceIn(-1.5f, 1.5f)
  }
}

internal class LfoDsp(private val sampleRate: Float) {
  private var phase = 0f

  fun process(params: ModuleParams): Float {
    val freq = params.frequencyHz.coerceIn(0.05f, 30f)
    phase += freq / sampleRate
    if (phase >= 1f) phase -= 1f
    val wave =
      when (params.waveform) {
        WaveformType.SINE -> sin(phase * TWO_PI)
        WaveformType.SAW -> 2f * phase - 1f
        WaveformType.SQUARE -> if (phase < 0.5f) 1f else -1f
        WaveformType.TRIANGLE -> 4f * abs(phase - 0.5f) - 1f
        WaveformType.PULSE -> if (phase < 0.25f) 1f else -1f
      }
    return wave * params.level
  }
}

internal class ResistorDsp {
  fun process(params: ModuleParams, input: Float): Float {
    // Voltage divider attenuation against a 4.7 kOhm nominal load impedance
    val r = params.resistanceOhms.coerceIn(10f, 100_000f)
    val load = 4700f
    return input * (load / (r + load))
  }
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

    // Electrolytic polarized oxide diode-leak behavior when reverse-biased beyond -0.35V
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
      // Series choke: blocks high frequencies (LPF)
      val alpha = dt / (tau + dt)
      val y = prevY + alpha * (input - prevY)
      prevX = input
      prevY = y
      y
    } else {
      // Shunt coil: passes high frequencies (HPF)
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
    // Silicon BJT Vbe threshold ~0.5V; Base bias + CV controls collector-emitter transconductance
    val vBase = (params.baseBias + baseCv * 0.85f).coerceIn(-0.5f, 2.2f)
    val conduction = ((vBase - 0.35f) / 0.65f).coerceIn(0f, 2.2f)
    val gain = (params.transistorBeta / 100f) * params.driveGain * conduction
    // Asymmetric Class-AB saturation characteristic of an NPN stage
    val driven = collectorIn * gain
    val biasShift = 0.14f * conduction
    return (tanh((driven + biasShift).toDouble()) - tanh(biasShift.toDouble())).toFloat()
  }
}

internal class AudioFilePlayerDsp {
  private var readIndex = 0.0

  fun reset() {
    readIndex = 0.0
  }

  fun process(params: ModuleParams, buffer: FloatArray?): Pair<Float, Float> {
    if (buffer == null || buffer.isEmpty() || !params.filePlaying) return 0f to 0f
    val idx = readIndex.toInt().coerceIn(0, buffer.lastIndex)
    val nextIdx = if (idx + 1 < buffer.size) idx + 1 else if (params.fileLoop) 0 else idx
    val frac = (readIndex - idx).toFloat()
    val sample = (buffer[idx] * (1f - frac) + buffer[nextIdx] * frac) * params.inputGain

    readIndex += params.fileSpeed.coerceIn(0.25f, 2.5f).toDouble()
    if (readIndex >= buffer.size) {
      readIndex = if (params.fileLoop) readIndex % buffer.size else (buffer.size - 1).toDouble()
    }
    val gate = if (abs(sample) > 0.12f) 1f else 0f
    return sample to gate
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

  fun process(
    params: ModuleParams,
    audioIn: Float,
    hasAudioIn: Boolean,
    extGateCv: Float,
    manualPulsePending: Boolean,
  ): Pair<Float, Float> {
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

    val audioOut = if (hasAudioIn) audioIn * value else 0f
    return audioOut to value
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

  private var updateCounter = 0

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
    val delaySamples = ((params.delayMs / 1000f) * sampleRate).toInt().coerceIn(1, maxSamples - 2)
    var readIdx = writeIdx - delaySamples
    if (readIdx < 0) readIdx += maxSamples
    val delayed = buffer[readIdx]
    val fb = params.delayFeedback.coerceIn(0f, 0.88f)
    buffer[writeIdx] = tanh((input + delayed * fb).toDouble()).toFloat()
    writeIdx++
    if (writeIdx >= maxSamples) writeIdx = 0
    val mix = params.delayMix.coerceIn(0f, 1f)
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

  fun resetFile() {
    filePlayer.reset()
  }

  fun process(params: ModuleParams, micSample: Float, fileBuffer: FloatArray?): Pair<Float, Float> {
    val signalAndGate =
      when (params.inputSource) {
        InputSourceMode.MICROPHONE -> micSample to (if (abs(micSample) > 0.08f) 1f else 0f)
        InputSourceMode.AUDIO_FILE -> return filePlayer.process(params, fileBuffer)
        InputSourceMode.PLUCK -> {
          val periodSamples = (sampleRate * 0.75f).toInt()
          pluckCounter = (pluckCounter + 1) % periodSamples
          val t = pluckCounter / sampleRate
          val env = exp(-t * 9.5f)
          phase += 130.81f / sampleRate
          if (phase >= 1f) phase -= 1f
          val tone = sin(phase * TWO_PI) * 0.65f + sin(phase * TWO_PI * 2f) * 0.35f
          val gate = if (pluckCounter < (sampleRate * 0.14f).toInt()) 1f else 0f
          (tone * env) to gate
        }
        InputSourceMode.NOISE -> {
          val white = Random.nextFloat() * 2f - 1f
          pinkB0 = 0.997f * pinkB0 + white * 0.029f
          pinkB1 = 0.985f * pinkB1 + white * 0.032f
          pinkB2 = 0.950f * pinkB2 + white * 0.048f
          val pink = (pinkB0 + pinkB1 + pinkB2 + white * 0.12f) * 0.55f
          pink to 1f
        }
        InputSourceMode.DRONE -> {
          phase += 65.41f / sampleRate
          if (phase >= 1f) phase -= 1f
          val tone = sin(phase * TWO_PI) * 0.7f + (2f * phase - 1f) * 0.25f
          tone to 1f
        }
      }
    return (signalAndGate.first * params.inputGain) to signalAndGate.second
  }
}

internal fun safeLogCutoff(baseHz: Float, cv: Float, depth: Float): Float {
  return (baseHz * exp((cv * depth * 2.4f).toDouble()).toFloat()).coerceIn(30f, 16000f)
}
