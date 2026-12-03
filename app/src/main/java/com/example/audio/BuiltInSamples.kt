package com.example.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

data class BuiltInSampleInfo(
  val id: String,
  val name: String,
  val subtitle: String,
  val durationSec: Float,
)

/**
 * Deterministic 44.1 kHz studio samples synthesized on demand so users can test
 * woofers, subwoofers, visualizers, amplifiers, and WAV export right out of the box,
 * and embed them compactly inside `.wvc` files.
 */
object BuiltInSamples {
  const val SAMPLE_RATE = 44100
  private const val TWO_PI = (2.0 * PI).toFloat()

  val catalog: List<BuiltInSampleInfo> =
    listOf(
      BuiltInSampleInfo("kick_808", "808 Sub Kick", "Deep sub-bass boom loop (120 BPM)", 2.0f),
      BuiltInSampleInfo("drum_909", "909 Beat Loop", "Punchy kick, snare & hi-hat groove", 2.0f),
      BuiltInSampleInfo("bass_riff", "Analog Bass Riff", "Warm saw/sub 4-note groove", 2.0f),
      BuiltInSampleInfo("synth_pad", "Warm Chord Pad", "Lush harmonic chord swell", 3.0f),
      BuiltInSampleInfo("guitar_riff", "Power Chord Riff", "Driven fifth-chord chugs", 2.0f),
      BuiltInSampleInfo("perc_arp", "Pluck Arp 120", "Crisp melodic synth arpeggio", 2.0f),
    )

  fun findInfo(id: String): BuiltInSampleInfo? = catalog.firstOrNull { it.id == id }

  fun generateSamples(id: String): FloatArray {
    return when (id) {
      "kick_808" -> render808KickLoop()
      "drum_909" -> render909BeatLoop()
      "bass_riff" -> renderAnalogBassRiff()
      "synth_pad" -> renderWarmChordPad()
      "guitar_riff" -> renderPowerChordRiff()
      "perc_arp" -> renderPluckArp()
      else -> render909BeatLoop()
    }
  }

  private fun render808KickLoop(): FloatArray {
    val len = SAMPLE_RATE * 2
    val out = FloatArray(len)
    val beatLen = SAMPLE_RATE / 2 // 120 BPM quarter notes
    var phase = 0f
    for (i in 0 until len) {
      val local = i % beatLen
      val t = local.toFloat() / SAMPLE_RATE
      val freq = 36f + 135f * exp(-t * 28f)
      phase += freq / SAMPLE_RATE
      if (phase >= 1f) phase -= 1f
      val env = exp(-t * 3.8f)
      val click = if (t < 0.008f) (1f - t / 0.008f) * 0.45f else 0f
      val body = sin(phase * TWO_PI) * 0.92f + sin(phase * TWO_PI * 2f) * 0.14f
      out[i] = ((body * env) + click).coerceIn(-1f, 1f)
    }
    return out
  }

  private fun render909BeatLoop(): FloatArray {
    val len = SAMPLE_RATE * 2
    val out = FloatArray(len)
    val stepLen = SAMPLE_RATE / 8 // 16th notes at 120 BPM
    val rng = Random(909)
    var kickPhase = 0f
    var snarePhase = 0f
    for (i in 0 until len) {
      val step = (i / stepLen) % 16
      val local = i % stepLen
      val t = local.toFloat() / SAMPLE_RATE
      var sum = 0f

      // Kick on 0, 4, 8, 10, 12
      if (step == 0 || step == 4 || step == 8 || step == 10 || step == 12) {
        val kf = 45f + 150f * exp(-t * 35f)
        kickPhase += kf / SAMPLE_RATE
        if (kickPhase >= 1f) kickPhase -= 1f
        sum += sin(kickPhase * TWO_PI) * exp(-t * 8.5f) * 0.85f
      } else {
        kickPhase = 0f
      }

      // Snare on 4, 12
      if (step == 4 || step == 12) {
        snarePhase += 185f / SAMPLE_RATE
        if (snarePhase >= 1f) snarePhase -= 1f
        val tone = sin(snarePhase * TWO_PI) * exp(-t * 16f) * 0.4f
        val noise = (rng.nextFloat() * 2f - 1f) * exp(-t * 20f) * 0.45f
        sum += tone + noise
      } else {
        snarePhase = 0f
      }

      // Closed hat on every 2nd step (offbeats)
      if (step % 2 == 1) {
        val hatNoise = (rng.nextFloat() * 2f - 1f) - (rng.nextFloat() * 2f - 1f)
        sum += hatNoise * exp(-t * 48f) * 0.28f
      }

      out[i] = sum.coerceIn(-1f, 1f)
    }
    return out
  }

  private fun renderAnalogBassRiff(): FloatArray {
    val len = SAMPLE_RATE * 2
    val out = FloatArray(len)
    val notes = floatArrayOf(55f, 55f, 65.41f, 73.42f, 55f, 82.41f, 65.41f, 49f)
    val stepLen = len / notes.size
    var phase = 0f
    for (i in 0 until len) {
      val idx = (i / stepLen).coerceIn(0, notes.lastIndex)
      val local = i % stepLen
      val t = local.toFloat() / SAMPLE_RATE
      val freq = notes[idx]
      phase += freq / SAMPLE_RATE
      if (phase >= 1f) phase -= 1f
      val saw = 2f * phase - 1f
      val sub = sin(phase * TWO_PI)
      val env = (1f - exp(-t * 90f)) * exp(-t * 5.2f)
      out[i] = ((sub * 0.62f + saw * 0.34f) * env).coerceIn(-1f, 1f)
    }
    return out
  }

  private fun renderWarmChordPad(): FloatArray {
    val len = SAMPLE_RATE * 3
    val out = FloatArray(len)
    val freqs = floatArrayOf(130.81f, 164.81f, 196.00f, 246.94f)
    val phases = FloatArray(freqs.size)
    for (i in 0 until len) {
      val progress = i.toFloat() / len
      val fade = sin(progress * PI).toFloat().coerceIn(0.05f, 1f)
      var chord = 0f
      for (n in freqs.indices) {
        phases[n] += freqs[n] / SAMPLE_RATE
        if (phases[n] >= 1f) phases[n] -= 1f
        chord += sin(phases[n] * TWO_PI) * 0.23f + sin(phases[n] * TWO_PI * 2f) * 0.05f
      }
      out[i] = (chord * fade).coerceIn(-1f, 1f)
    }
    return out
  }

  private fun renderPowerChordRiff(): FloatArray {
    val len = SAMPLE_RATE * 2
    val out = FloatArray(len)
    val roots = floatArrayOf(82.41f, 82.41f, 98.00f, 110.00f, 82.41f, 73.42f, 98.00f, 82.41f)
    val stepLen = len / roots.size
    var p1 = 0f
    var p2 = 0f
    var p3 = 0f
    for (i in 0 until len) {
      val idx = (i / stepLen).coerceIn(0, roots.lastIndex)
      val local = i % stepLen
      val t = local.toFloat() / SAMPLE_RATE
      val f = roots[idx]
      p1 = (p1 + f / SAMPLE_RATE) % 1f
      p2 = (p2 + (f * 1.498f) / SAMPLE_RATE) % 1f
      p3 = (p3 + (f * 2f) / SAMPLE_RATE) % 1f
      val raw = ((2f * p1 - 1f) * 0.45f + (2f * p2 - 1f) * 0.35f + sin(p3 * TWO_PI) * 0.25f)
      val env = (1f - exp(-t * 110f)) * exp(-t * 6.5f)
      out[i] = (kotlin.math.tanh((raw * 1.8).toDouble()).toFloat() * env * 0.85f).coerceIn(-1f, 1f)
    }
    return out
  }

  private fun renderPluckArp(): FloatArray {
    val len = SAMPLE_RATE * 2
    val out = FloatArray(len)
    val notes = floatArrayOf(220f, 261.63f, 329.63f, 392f, 440f, 392f, 329.63f, 261.63f)
    val stepLen = len / notes.size
    var phase = 0f
    for (i in 0 until len) {
      val idx = (i / stepLen).coerceIn(0, notes.lastIndex)
      val local = i % stepLen
      val t = local.toFloat() / SAMPLE_RATE
      val f = notes[idx]
      phase = (phase + f / SAMPLE_RATE) % 1f
      val tri = 4f * abs(phase - 0.5f) - 1f
      val sine = sin(phase * TWO_PI)
      val env = (1f - exp(-t * 140f)) * exp(-t * 7.5f)
      out[i] = ((tri * 0.45f + sine * 0.55f) * env * 0.8f).coerceIn(-1f, 1f)
    }
    return out
  }
}
