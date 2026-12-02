package com.example.audio

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioCircuitDspTest {
  @Test
  fun oscillatorAndAcGenGenerateBoundedAudioAcrossWaveforms() {
    val sr = 44100f
    for (wf in WaveformType.entries) {
      val osc = OscillatorDsp(sr)
      val ac = AcGeneratorDsp(sr)
      val params = ModuleParams(waveform = wf, frequencyHz = 220f, level = 0.8f)
      var maxOsc = 0f
      var maxAc = 0f
      for (i in 0 until 1000) {
        val s1 = osc.process(params, 0f)
        val s2 = ac.process(params, 0f)
        assertTrue(s1.isFinite() && s2.isFinite())
        maxOsc = maxOf(maxOsc, abs(s1))
        maxAc = maxOf(maxAc, abs(s2))
      }
      assertTrue("Oscillator waveform $wf audible", maxOsc > 0.2f && maxOsc <= 1.05f)
      assertTrue("AC generator waveform $wf audible", maxAc > 0.2f && maxAc <= 1.05f)
    }
  }

  @Test
  fun passiveResistorCapacitorAndInductorBehavePhysically() {
    val sr = 44100f
    val resistor = ResistorDsp()
    val lowR = resistor.process(ModuleParams(resistanceOhms = 100f), 1.0f)
    val highR = resistor.process(ModuleParams(resistanceOhms = 47000f), 1.0f)
    assertTrue("Higher resistance must attenuate more", lowR > highR && highR > 0f)

    // Non-polarized cap HPF blocks DC
    val npCap = CapacitorDsp(sr, polarized = false)
    val npParams = ModuleParams(capacitanceUf = 1.0f, capMode = PassiveFilterMode.SERIES_HPF, resistanceOhms = 1000f)
    var dcOut = 1f
    for (i in 0 until 3000) {
      dcOut = npCap.process(npParams, 0.8f)
    }
    assertTrue("Series cap must block steady DC", abs(dcOut) < 0.05f)

    // Polarized cap clamps negative swing asymmetrically compared to positive swing
    val polCap = CapacitorDsp(sr, polarized = true)
    val polParams = ModuleParams(capacitanceUf = 47f, capMode = PassiveFilterMode.SERIES_HPF, capPolarityForward = true)
    var minNeg = 0f
    var maxPos = 0f
    val osc = OscillatorDsp(sr)
    for (i in 0 until 2000) {
      val s = osc.process(ModuleParams(waveform = WaveformType.SINE, frequencyHz = 120f, level = 0.9f), 0f)
      val y = polCap.process(polParams, s)
      minNeg = minOf(minNeg, y)
      maxPos = maxOf(maxPos, y)
    }
    assertTrue("Polarized cap positive peak exceeds compressed negative peak", maxPos > abs(minNeg) + 0.05f)

    // Inductor series choke passes DC cleanly and attenuates high frequency
    val ind = InductorDsp(sr)
    val indParams = ModuleParams(inductanceMh = 150f, inductorSeriesLpf = true, resistanceOhms = 470f)
    var indDc = 0f
    for (i in 0 until 2000) {
      indDc = ind.process(indParams, 0.7f)
    }
    assertEquals(0.7f, indDc, 0.05f)
  }

  @Test
  fun npnTransistorConductsAndSaturatesWithBaseBias() {
    val npn = NpnTransistorDsp()
    val cutoffOut = npn.process(ModuleParams(transistorBeta = 140f, baseBias = 0.1f, driveGain = 2f), 0.5f, 0f)
    assertEquals("Below Vbe threshold NPN should be cut off", 0f, cutoffOut, 0.001f)

    val activeOut = npn.process(ModuleParams(transistorBeta = 140f, baseBias = 0.9f, driveGain = 2.5f), 0.5f, 0.2f)
    assertTrue("Above Vbe NPN should amplify and stay bounded", abs(activeOut) > 0.3f && abs(activeOut) <= 1.2f)
  }

  @Test
  fun audioFilePlayerLoopsAndRespectsPlaybackFlag() {
    val player = AudioFilePlayerDsp()
    val buf = floatArrayOf(0.2f, 0.4f, 0.6f, 0.8f)
    val paused = player.process(ModuleParams(filePlaying = false, inputGain = 1f), buf)
    assertEquals(0f, paused.first, 0.0001f)

    val samples = (0 until 6).map { player.process(ModuleParams(filePlaying = true, fileLoop = true, fileSpeed = 1f, inputGain = 1f), buf).first }
    assertEquals(0.2f, samples[0], 0.001f)
    assertEquals(0.2f, samples[4], 0.001f)
  }

  @Test
  fun biquadFiltersAndEnvelopeStayStable() {
    val sr = 44100f
    val bass = BiquadDsp(sr).apply { updateLowShelf(100f, 12f) }
    val treble = BiquadDsp(sr).apply { updateHighShelf(4500f, -10f) }
    val lpf = BiquadDsp(sr).apply { updateFilter(FilterMode.LOW_PASS, 800f, 6.0f) }
    val osc = OscillatorDsp(sr)
    val oscParams = ModuleParams(waveform = WaveformType.SAW, frequencyHz = 110f, level = 0.8f)

    var outEnergy = 0f
    for (i in 0 until 1500) {
      val s = osc.process(oscParams, 0f)
      val y = lpf.processSample(treble.processSample(bass.processSample(s)))
      assertTrue(y.isFinite())
      outEnergy += abs(y)
    }
    assertTrue(outEnergy > 10f)

    val env = EnvelopeDsp(sr)
    val envParams = ModuleParams(attackSec = 0.01f, decaySec = 0.05f, sustainLevel = 0.5f, releaseSec = 0.02f, gateHeld = true)
    var peak = 0f
    for (i in 0 until 600) {
      peak = maxOf(peak, env.process(envParams, 1f, true, 0f, i == 0).second)
    }
    assertTrue(peak > 0.9f)
  }

  @Test
  fun viewModelProtectsSingletonMainIOAndManagesWires() {
    val vm = CircuitViewModel()
    val initialState = vm.uiState.value
    assertTrue(initialState.modules.any { it.type == ModuleType.AUDIO_IN })
    assertTrue(initialState.modules.any { it.type == ModuleType.AUDIO_OUT })

    vm.selectModule("in_main")
    vm.deleteSelectedModule()
    assertTrue(vm.uiState.value.modules.any { it.id == "in_main" })

    val beforeCount = vm.uiState.value.modules.size
    vm.addModule(ModuleType.NPN_TRANSISTOR)
    assertEquals(beforeCount + 1, vm.uiState.value.modules.size)
    vm.deleteSelectedModule()
    assertEquals(beforeCount, vm.uiState.value.modules.size)

    val wireToRemove = vm.uiState.value.wires.first()
    val wiresBefore = vm.uiState.value.wires.size
    vm.removeWire(wireToRemove.id)
    assertEquals(wiresBefore - 1, vm.uiState.value.wires.size)
    assertFalse(vm.uiState.value.wires.any { it.id == wireToRemove.id })
  }
}
