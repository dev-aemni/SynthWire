package com.example.audio

import kotlin.math.abs
import kotlin.math.pow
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

  @Test
  fun amplifierMachineSumsInputsPitchShiftsAndSplitsSubOut() {
    val sr = 44100f
    val amp = AmplifierMachineDsp(sr)
    val oscLow = OscillatorDsp(sr)
    val oscHigh = OscillatorDsp(sr)

    val params =
      ModuleParams(
        ampCh1Gain = 0.8f,
        ampCh2Gain = 0.6f,
        ampAuxGain = 0.4f,
        ampPitchSemitones = 5f,
        ampSpeed = 1.15f,
        ampBassDb = 6f,
        ampMidDb = 2f,
        ampTrebleDb = -4f,
        driveGain = 1.6f,
        ampMasterVol = 0.9f,
      )

    var mainEnergy = 0f
    var subEnergy = 0f
    var preEnergy = 0f
    for (i in 0 until 2500) {
      val s1 = oscLow.process(ModuleParams(waveform = WaveformType.SINE, frequencyHz = 80f, level = 0.7f), 0f)
      val s2 = oscHigh.process(ModuleParams(waveform = WaveformType.SINE, frequencyHz = 3200f, level = 0.7f), 0f)
      val out = amp.process(params, ch1In = s1, ch2In = s2, auxIn = 0.1f, pitchCv = 0f, filePlayingInChain = false)
      assertTrue(out.mainOut.isFinite() && out.subOut.isFinite() && out.preOut.isFinite())
      mainEnergy += abs(out.mainOut)
      subEnergy += abs(out.subOut)
      preEnergy += abs(out.preOut)
    }

    assertTrue("Preamp out sums multi-channel inputs", preEnergy > 50f)
    assertTrue("Main out produces bounded pitched/EQ audio", mainEnergy > 50f)
    assertTrue("Sub out produces low-passed energy", subEnergy > 10f)

    // Verify high-frequency attenuation on subOut when only 4kHz signal enters
    val subOnlyAmp = AmplifierMachineDsp(sr)
    val trebleOsc = OscillatorDsp(sr)
    val flatParams = ModuleParams(ampCh1Gain = 1f, ampMasterVol = 1f, driveGain = 1f)
    var highMain = 0f
    var highSub = 0f
    for (i in 0 until 1000) {
      val hf = trebleOsc.process(ModuleParams(waveform = WaveformType.SINE, frequencyHz = 4000f, level = 0.8f), 0f)
      val out = subOnlyAmp.process(flatParams, ch1In = hf, ch2In = 0f, auxIn = 0f, pitchCv = 0f, filePlayingInChain = false)
      if (i > 200) {
        highMain += abs(out.mainOut)
        highSub += abs(out.subOut)
      }
    }
    assertTrue("Sub out strongly attenuates 4kHz vs main out", highSub < highMain * 0.2f)
  }

  @Test
  fun preampPotentiometerDiodeTransformerAndCabinetProcessAudioCleanly() {
    val sr = 44100f
    val preamp = PreampDsp()
    val pot = PotentiometerDsp()
    val diode = DiodeClipperDsp()
    val xfmr = TransformerDsp(sr)
    val cab = SpeakerCabDsp(sr)

    // Potentiometer taper
    val quiet = pot.process(ModuleParams(potPosition = 0.2f), 0.5f)
    val loud = pot.process(ModuleParams(potPosition = 0.9f), 0.5f)
    assertTrue("Potentiometer scales monotonically", quiet < loud && quiet > 0f)

    // Diode clipper modes stay bounded
    for (dt in DiodeType.entries) {
      val clipped = diode.process(ModuleParams(diodeType = dt, driveGain = 4f), 0.9f)
      assertTrue("Diode $dt clips smoothly", clipped.isFinite() && abs(clipped) > 0.2f && abs(clipped) <= 1.0f)
    }

    // Preamp + Transformer + Speaker Cab chain
    val osc = OscillatorDsp(sr)
    var cabEnergy = 0f
    for (i in 0 until 1500) {
      val s = osc.process(ModuleParams(waveform = WaveformType.SAW, frequencyHz = 140f, level = 0.6f), 0f)
      val p = preamp.process(ModuleParams(preampGain = 3.2f, preampWarmth = 0.6f), s)
      val t = xfmr.process(ModuleParams(transformerRatio = 1.8f, preampWarmth = 0.5f), p)
      val c = cab.process(ModuleParams(cabResonanceHz = 110f, cabBrightness = 4200f), t)
      assertTrue(p.isFinite() && t.isFinite() && c.isFinite())
      cabEnergy += abs(c)
    }
    assertTrue("Amplifier chain delivers audible cabinet output", cabEnergy > 40f)
  }

  @Test
  fun pitchShifterSplitterAndNewAmplifierTypesProduceStableAudio() {
    val sr = 44100f
    val pitch = PitchShifterDsp(sr)
    val splitter = SignalSplitterDsp(sr)
    val classA = ClassAAmpDsp(sr)
    val classD = ClassDAmpDsp(sr)
    val fuzz = FuzzAmpDsp(sr)
    val bridge = BridgeAmpDsp(sr)
    val osc = OscillatorDsp(sr)

    var outSum = 0f
    for (i in 0 until 1200) {
      val s = osc.process(ModuleParams(waveform = WaveformType.SINE, frequencyHz = 220f, level = 0.7f), 0f)
      val pitched = pitch.process(ModuleParams(pitchSemitones = 7f, pitchCents = 15f, pitchMix = 1f), s, 0f)
      val splitXover = splitter.process(ModuleParams(splitterMode = SplitterMode.CROSSOVER, splitCrossoverHz = 400f), pitched)
      val splitPhase = splitter.process(ModuleParams(splitterMode = SplitterMode.PHASE_SPLIT), s)
      assertEquals(splitPhase.out1, -splitPhase.out2, 0.001f)

      val aOut = classA.process(ModuleParams(preampGain = 2.5f, classASag = 0.5f), splitXover.out1, 0f)
      val dOut = classD.process(ModuleParams(ampCh1Gain = 0.8f, ampCh2Gain = 0.5f), splitXover.out2, s)
      val fOut = fuzz.process(ModuleParams(driveGain = 4.2f, fuzzBite = 0.6f), s, 0f)
      val bOut = bridge.process(ModuleParams(preampGain = 2.0f), aOut.out, dOut.out)
      assertEquals(bOut.btlOut, -bOut.invOut, 0.001f)
      assertTrue(fOut.isFinite() && bOut.btlOut.isFinite())
      outSum += abs(bOut.btlOut) + abs(fOut)
    }
    assertTrue("All amp stages deliver audible finite output", outSum > 20f)
  }

  @Test
  fun subCircuitCustomAmpEvaluatesInternalGraph() {
    val sr = 44100f
    val sub = SubCircuitDsp(sr, depth = 1)
    val def =
      CustomAmpDefinition(
        id = "test_sub",
        name = "Test Tube Stack",
        inputCount = 1,
        outputCount = 1,
        internalModules =
          listOf(
            SynthModule("s1", ModuleType.PREAMP, 0f, 0f),
            SynthModule("s2", ModuleType.DIODE_CLIPPER, 100f, 0f),
          ),
        internalWires = listOf(WireConnection("sw1", "s1", "out", "s2", "in")),
        inputRoutes = mapOf("in_1" to listOf(SubPortTarget("s1", "in"))),
        outputRoutes = mapOf("out_1" to SubPortTarget("s2", "out")),
      )
    val osc = OscillatorDsp(sr)
    var energy = 0f
    for (i in 0 until 600) {
      val s = osc.process(ModuleParams(waveform = WaveformType.SINE, frequencyHz = 180f, level = 0.6f), 0f)
      val outs = sub.process(def, defaultParamsFor(ModuleType.CUSTOM_AMP), mapOf("in_1" to s))
      val y = outs["out_1"] ?: 0f
      assertTrue(y.isFinite())
      energy += abs(y)
    }
    assertTrue("SubCircuit processes audio cleanly", energy > 20f)
  }

  @Test
  fun viewModelStartsMutedEditsMixerPackagesSubCircuitAndSavesWithOverwriteAndAutosave() {
    val tempDir = java.nio.file.Files.createTempDirectory("wavecircuit_test").toFile()
    try {
      val storage = CircuitStorage(tempDir)
      val vm = CircuitViewModel(storage)

      // Never auto-play audio on launch
      assertFalse("Must start paused to prevent startup high-frequency sound", vm.uiState.value.audioPlaying)

      // Add Mixer and dynamically edit channel count 2 -> 5 -> 2
      vm.addModule(ModuleType.MIXER)
      val mixerId = vm.uiState.value.selectedModuleId!!
      vm.setMixerChannels(mixerId, 5)
      val mixer5 = vm.uiState.value.modules.first { it.id == mixerId }
      assertEquals(6, mixer5.ports.size) // 5 inputs + 1 out
      vm.setMixerChannels(mixerId, 2)
      val mixer2 = vm.uiState.value.modules.first { it.id == mixerId }
      assertEquals(3, mixer2.ports.size)

      // Package current bench into a Custom Amp SubCircuit
      val customDef = vm.buildCustomAmpFromCurrentBench("Bench IC", 0xFF008DA8L)
      assertTrue(customDef != null && customDef.internalModules.isNotEmpty())
      vm.saveAndDropCustomAmp(customDef!!, dropOnBench = true)
      assertTrue(vm.uiState.value.modules.any { it.type == ModuleType.CUSTOM_AMP })

      // Pan & Zoom and Save as .wvc
      vm.panAndZoom(45f, -30f, 1.1f)
      val savedOk = vm.requestSaveCircuit("My Custom Rig", forceOverwrite = false)
      assertTrue(savedOk)
      assertTrue(storage.existsByName("My Custom Rig"))

      // Edit and re-save with same name -> must trigger overwrite prompt
      vm.addModule(ModuleType.PITCH_SHIFTER)
      val secondSaveImmediate = vm.requestSaveCircuit("My Custom Rig", forceOverwrite = false)
      assertFalse("Re-saving existing file must ask to overwrite", secondSaveImmediate)
      assertEquals("My Custom Rig", vm.uiState.value.pendingOverwriteName)
      vm.confirmOverwriteSave()
      assertEquals(null, vm.uiState.value.pendingOverwriteName)

      // Verify internal temp autosave restores modules, custom amps, pan, and zoom in fresh ViewModel
      storage.saveAutosave(
        WorkspaceAutosaveDocument(
          currentSaveFileName = vm.uiState.value.currentSaveFileName,
          activeCircuitName = vm.uiState.value.activePresetName,
          panX = vm.uiState.value.panX,
          panY = vm.uiState.value.panY,
          zoom = vm.uiState.value.zoom,
          modules = vm.uiState.value.modules,
          wires = vm.uiState.value.wires,
          customAmps = vm.uiState.value.customAmps,
        )
      )
      val restoredVm = CircuitViewModel(storage)
      assertEquals(vm.uiState.value.modules.size, restoredVm.uiState.value.modules.size)
      assertEquals(vm.uiState.value.panX, restoredVm.uiState.value.panX, 0.01f)
      assertEquals(vm.uiState.value.panY, restoredVm.uiState.value.panY, 0.01f)
      assertEquals(vm.uiState.value.zoom, restoredVm.uiState.value.zoom, 0.01f)
      assertEquals("My Custom Rig", restoredVm.uiState.value.currentSaveDisplayName)
    } finally {
      tempDir.deleteRecursively()
    }
  }

  @Test
  fun woofersOpAmpZenerLedSwitchBitcrusherAndGateProcessAudioCorrectly() {
    val sr = 44100f
    val woofer = WooferDsp(sr)
    val sub = SubwooferDsp(sr)
    val opAmp = OpAmpDsp()
    val zener = ZenerDiodeDsp()
    val led = LedDiodeDsp()
    val sw = SwitchSpdtDsp()
    val crusher = BitcrusherDsp()
    val gate = NoiseGateDsp(sr)

    assertEquals(0f, sw.process(ModuleParams(switchMode = SwitchMode.MUTE), 0.7f), 0.0001f)
    assertEquals(0.7f, sw.process(ModuleParams(switchMode = SwitchMode.PASS), 0.7f), 0.0001f)
    assertEquals(-0.7f, sw.process(ModuleParams(switchMode = SwitchMode.INVERT), 0.7f), 0.0001f)

    assertTrue(abs(zener.process(ModuleParams(zenerThreshold = 0.35f, driveGain = 3.0f), 2.5f)) <= 0.48f)
    val ledOut = led.process(ModuleParams(driveGain = 2.5f), 0.8f)
    assertTrue(ledOut.isFinite() && abs(ledOut) > 0.2f)

    var quietGateOut = 0f
    repeat(20) {
      quietGateOut = gate.process(ModuleParams(gateThreshold = 0.2f), 0.01f)
    }
    assertTrue(abs(quietGateOut) < 0.005f)

    val osc = OscillatorDsp(sr)
    var subBassEnergy = 0f
    var subHighEnergy = 0f
    for (i in 0 until 2000) {
      val low = osc.process(ModuleParams(waveform = WaveformType.SINE, frequencyHz = 55f, level = 0.8f), 0f)
      val op = opAmp.process(ModuleParams(preampGain = 3.0f, opAmpInverting = false), low, 0f)
      val wOut = woofer.process(ModuleParams(cabBrightness = 1200f, wooferDamping = 0.5f), op)
      val sOut = sub.process(ModuleParams(subTuningHz = 42f, cabBrightness = 110f, ampBassDb = 4f), wOut)
      val crushed = crusher.process(ModuleParams(bitDepth = 6, downsampleFactor = 3), sOut)
      assertTrue(wOut.isFinite() && sOut.isFinite() && crushed.isFinite())
      if (i > 400) subBassEnergy += abs(sOut)
    }

    val subHf = SubwooferDsp(sr)
    val oscHf = OscillatorDsp(sr)
    for (i in 0 until 2000) {
      val hi = oscHf.process(ModuleParams(waveform = WaveformType.SINE, frequencyHz = 3500f, level = 0.8f), 0f)
      val sOut = subHf.process(ModuleParams(subTuningHz = 40f, cabBrightness = 100f), hi)
      if (i > 400) subHighEnergy += abs(sOut)
    }
    assertTrue("Subwoofer passes 55 Hz strongly while rolling off 3.5 kHz", subBassEnergy > subHighEnergy * 5f)
  }

  @Test
  fun builtInSamplesAndOfflineWavExportProduceValidRiffPcm() {
    for (spec in BuiltInSamples.catalog) {
      val buf = BuiltInSamples.generateSamples(spec.id)
      assertTrue("Built-in sample ${spec.id} must be non-empty", buf.size > 10000)
    }

    val vm = CircuitViewModel()
    val wavBytes = vm.renderWavExportBytes(1.0f)
    assertEquals(44 + 44100 * 2, wavBytes.size)
    assertEquals('R'.code.toByte(), wavBytes[0])
    assertEquals('I'.code.toByte(), wavBytes[1])
    assertEquals('F'.code.toByte(), wavBytes[2])
    assertEquals('F'.code.toByte(), wavBytes[3])
    assertEquals('W'.code.toByte(), wavBytes[8])
    assertEquals('A'.code.toByte(), wavBytes[9])
    assertEquals('V'.code.toByte(), wavBytes[10])
    assertEquals('E'.code.toByte(), wavBytes[11])

    val nonZeroPcm = wavBytes.drop(44).any { it != 0.toByte() }
    assertTrue("Rendered WAV from default 808 rig must contain audible non-zero PCM data", nonZeroPcm)
  }

  @Test
  fun multipleAudioInputsAllowedSingleAudioOutEnforcedAndUnsavedGuardWorks() {
    val tempDir = java.nio.file.Files.createTempDirectory("wavecircuit_multiin_test").toFile()
    try {
      val storage = CircuitStorage(tempDir)
      val vm = CircuitViewModel(storage)

      val initInCount = vm.uiState.value.modules.count { it.type == ModuleType.AUDIO_IN }
      val initOutCount = vm.uiState.value.modules.count { it.type == ModuleType.AUDIO_OUT }
      assertEquals(1, initInCount)
      assertEquals(1, initOutCount)

      // Adding second AUDIO_IN succeeds; adding second AUDIO_OUT is blocked
      vm.addModule(ModuleType.AUDIO_IN)
      val secondInId = vm.uiState.value.selectedModuleId!!
      vm.addModule(ModuleType.AUDIO_OUT)
      assertEquals(2, vm.uiState.value.modules.count { it.type == ModuleType.AUDIO_IN })
      assertEquals(1, vm.uiState.value.modules.count { it.type == ModuleType.AUDIO_OUT })

      // Load built-in sample onto second AUDIO_IN and save as .wvc
      vm.loadBuiltInSampleForModule(secondInId, "drum_909")
      assertTrue(vm.requestSaveCircuit("Dual Input Rig", forceOverwrite = false))

      // Opening .wvc in fresh ViewModel restores both inputs and samplePresetId metadata
      val reopened = CircuitViewModel(storage)
      reopened.openSavedCircuit("Dual Input Rig.wvc")
      val loadedSecond = reopened.uiState.value.modules.find { it.id == secondInId }
      assertEquals("drum_909", loadedSecond?.params?.samplePresetId)

      // Modify circuit -> New Blank must trigger UnsavedAction warning before clearing
      reopened.addModule(ModuleType.VISUALIZER)
      assertTrue(reopened.uiState.value.hasUnsavedChanges)
      reopened.requestNewBlankWithGuard()
      assertEquals(UnsavedAction.NewBlank, reopened.uiState.value.pendingUnsavedAction)
      reopened.confirmDiscardAndRunUnsavedAction()
      assertEquals(null, reopened.uiState.value.pendingUnsavedAction)
      assertEquals("Blank Circuit", reopened.uiState.value.activePresetName)
      assertEquals(2, reopened.uiState.value.modules.size)
    } finally {
      tempDir.deleteRecursively()
    }
  }

  @Test
  fun undoRedoRestoresModulesWiresAndParamsAndClearsOnNewBlank() {
    val vm = CircuitViewModel()
    assertFalse(vm.uiState.value.canUndo)
    assertFalse(vm.uiState.value.canRedo)

    val initialCount = vm.uiState.value.modules.size
    vm.addModule(ModuleType.REVERB)
    assertTrue(vm.uiState.value.canUndo)
    assertFalse(vm.uiState.value.canRedo)
    assertEquals(initialCount + 1, vm.uiState.value.modules.size)

    val addedId = vm.uiState.value.selectedModuleId!!
    vm.updateModuleParams(addedId) { it.copy(reverbMix = 0.72f, visualizerLedCount = 50) }
    val updatedMod = vm.uiState.value.modules.first { it.id == addedId }
    assertEquals(0.72f, updatedMod.params.reverbMix, 0.001f)
    assertEquals(30, updatedMod.params.visualizerLedCount)

    // Undo param edit -> restores default reverbMix
    vm.undo()
    assertTrue(vm.uiState.value.canRedo)
    val revertedParamMod = vm.uiState.value.modules.first { it.id == addedId }
    assertEquals(0.35f, revertedParamMod.params.reverbMix, 0.001f)

    // Undo module add -> restores initial module count
    vm.undo()
    assertEquals(initialCount, vm.uiState.value.modules.size)
    assertFalse(vm.uiState.value.canUndo)
    assertTrue(vm.uiState.value.canRedo)

    // Redo module add -> brings module back
    vm.redo()
    assertEquals(initialCount + 1, vm.uiState.value.modules.size)

    // Wire removal + Undo
    val firstWire = vm.uiState.value.wires.first()
    val wireCount = vm.uiState.value.wires.size
    vm.removeWire(firstWire.id)
    assertEquals(wireCount - 1, vm.uiState.value.wires.size)
    vm.undo()
    assertEquals(wireCount, vm.uiState.value.wires.size)

    // New blank clears undo/redo history
    vm.newBlankCircuit()
    assertFalse(vm.uiState.value.canUndo)
    assertFalse(vm.uiState.value.canRedo)
  }

  @Test
  fun threePinPotentiometerVolumeControlReverbAndVisualizerLedLimitsWork() {
    val sr = 44100f

    // 3-pin Potentiometer: 1 IN, 3 GND/REF, 2 WIPER
    val potPorts = portsFor(ModuleType.POTENTIOMETER)
    assertEquals(listOf("in", "ref", "out"), potPorts.map { it.id })
    val pot = PotentiometerDsp()
    assertEquals(0.20f, pot.process(ModuleParams(potPosition = 0.5f), input = 0.8f, refInput = 0.0f), 0.001f)
    // Differential sweep between pin 1 (1.0f) and pin 3 (-0.4f) at 50% (taper 0.25)
    assertEquals(-0.05f, pot.process(ModuleParams(potPosition = 0.5f), input = 1.0f, refInput = -0.4f), 0.001f)

    // In [Strength/Vol] Out block
    val vol = VolumeControlDsp()
    assertEquals(0f, vol.process(ModuleParams(volumeGain = 1.5f, volumeMuted = true), 0.6f, 0f), 0.0001f)
    assertEquals(0.9f, vol.process(ModuleParams(volumeGain = 1.5f, volumeMuted = false), 0.6f, 0f), 0.001f)

    // Reverb DSP produces finite decaying tail after impulse
    val reverb = ReverbDsp(sr)
    assertEquals(0.5f, reverb.process(0.5f, size = 0.7f, damping = 0.4f, mix = 0f), 0.0001f)
    var tailEnergy = 0f
    for (i in 0 until 4500) {
      val inp = if (i < 32) 0.9f else 0f
      val out = reverb.process(inp, size = 0.8f, damping = 0.35f, mix = 0.65f)
      assertTrue(out.isFinite())
      if (i > 1200) tailEnergy += abs(out)
    }
    assertTrue("Reverb must generate audible reverb tail after input stops", tailEnergy > 5f)

    // Visualizer LED count clamping (3..30)
    val vm = CircuitViewModel()
    vm.addVisualizerWithStyle(VisualizerStyle.LED_5_VERT)
    val visId = vm.uiState.value.selectedModuleId!!
    assertEquals(5, vm.uiState.value.modules.first { it.id == visId }.params.visualizerLedCount)
    vm.updateModuleParams(visId) { it.copy(visualizerLedCount = 30) }
    assertEquals(30, vm.uiState.value.modules.first { it.id == visId }.params.visualizerLedCount)
    vm.updateModuleParams(visId) { it.copy(visualizerLedCount = 99) }
    assertEquals(30, vm.uiState.value.modules.first { it.id == visId }.params.visualizerLedCount)
    vm.updateModuleParams(visId) { it.copy(visualizerLedCount = 1) }
    assertEquals(3, vm.uiState.value.modules.first { it.id == visId }.params.visualizerLedCount)
  }

  @Test
  fun mhzFrequencyGeneratorsProduceCleanOscillationAndFormatting() {
    val sr = 44100f
    assertEquals("1.50 MHz", formatFrequencyHz(1_500_000f))
    assertEquals("5.00 MHz", formatFrequencyHz(5_000_000f))

    for (freq in listOf(1_500_000f, 2_500_000f, 5_000_000f)) {
      val ac = AcGeneratorDsp(sr)
      val osc = OscillatorDsp(sr)
      val p = ModuleParams(waveform = WaveformType.SINE, frequencyHz = freq, level = 0.85f)
      var minAc = Float.MAX_VALUE
      var maxAc = -Float.MAX_VALUE
      var minOsc = Float.MAX_VALUE
      var maxOsc = -Float.MAX_VALUE
      for (i in 0 until 256) {
        val sAc = ac.process(p, 0f)
        val sOsc = osc.process(p, 0f)
        assertTrue(sAc.isFinite() && sOsc.isFinite())
        minAc = minOf(minAc, sAc)
        maxAc = maxOf(maxAc, sAc)
        minOsc = minOf(minOsc, sOsc)
        maxOsc = maxOf(maxOsc, sOsc)
      }
      assertTrue("AC gen @ $freq Hz must oscillate cleanly", maxAc - minAc > 0.8f)
      assertTrue("Oscillator @ $freq Hz must oscillate cleanly", maxOsc - minOsc > 0.8f)
    }
  }

  @Test
  fun kickDrumTriggersSingleHitWithGateAndDecaysCleanly() {
    val sr = 44100f
    val kick = KickDrumDsp(sr)
    val params =
      ModuleParams(
        kickFreqHz = 54f,
        kickPunch = 0.78f,
        kickDecaySec = 0.25f,
        kickAutoPulse = false,
        inputGain = 1.0f,
      )

    // Silent until triggered
    val idle = kick.process(params, trigCv = 0f, manualPulsePending = false)
    assertEquals(0f, idle.first, 0.0001f)
    assertEquals(0f, idle.second, 0.0001f)

    // Single manual hit emits punchy audio + gate, then decays back to zero
    var peakAudio = 0f
    var peakGate = 0f
    var tailAudio = 0f
    val totalSamples = (sr * 0.7f).toInt()
    for (i in 0 until totalSamples) {
      val (aud, gate) = kick.process(params, trigCv = 0f, manualPulsePending = (i == 0))
      assertTrue(aud.isFinite() && gate.isFinite())
      if (i < 4000) {
        peakAudio = maxOf(peakAudio, abs(aud))
        peakGate = maxOf(peakGate, gate)
      }
      if (i == totalSamples - 1) {
        tailAudio = abs(aud)
      }
    }
    assertTrue("Kick peak must be strong", peakAudio > 0.5f)
    assertEquals("Kick gate must pulse high", 1f, peakGate, 0.01f)
    assertTrue("Single kick must decay cleanly to silence", tailAudio < 0.01f)

    // Rising edge CV trigger also fires a kick hit
    val cvKick = kick.process(params, trigCv = 0.9f, manualPulsePending = false)
    assertEquals(1f, cvKick.second, 0.01f)
    var cvPeak = abs(cvKick.first)
    repeat(250) {
      cvPeak = maxOf(cvPeak, abs(kick.process(params, trigCv = 0.9f, manualPulsePending = false).first))
    }
    assertTrue("CV-triggered kick must produce strong kick audio", cvPeak > 0.3f)
  }

  @Test
  fun audacityStyleFxDspsProcessCompressorLimiterChorusPhaserEqAndTremolo() {
    val sr = 44100f
    val comp = CompressorDsp(sr)
    val compParams =
      ModuleParams(
        compThresholdDb = -24f,
        compRatio = 6f,
        compMakeupDb = 3f,
        attackSec = 0.004f,
        releaseSec = 0.05f,
      )
    var peakCompOut = 0f
    for (i in 0 until 800) {
      val y = comp.process(compParams, 0.9f)
      assertTrue(y.isFinite())
      peakCompOut = maxOf(peakCompOut, abs(y))
    }
    assertTrue("Compressor must register gain reduction on hot signal", comp.gainReductionDb > 2f)
    assertTrue("Compressor output stays bounded", peakCompOut <= 1.6f)

    val hardLim = LimiterDsp(sr)
    val hardLimParams = ModuleParams(limiterDriveDb = 12f, limiterCeilingDb = -6f, limiterSoftClip = false)
    val expectedCeiling = 10.0.pow(-6.0 / 20.0).toFloat()
    for (i in 0 until 200) {
      val y = hardLim.process(hardLimParams, 0.95f)
      assertTrue(y.isFinite() && abs(y) <= expectedCeiling + 0.002f)
    }
    assertTrue("Hard limiter registers reduction", hardLim.reductionNorm > 0.1f)

    val softLim = LimiterDsp(sr)
    val softLimOut = softLim.process(ModuleParams(limiterDriveDb = 10f, limiterCeilingDb = -3f, limiterSoftClip = true), 0.9f)
    assertTrue(softLimOut.isFinite() && abs(softLimOut) <= 1.2f)

    val chorus = ChorusPhaserDsp(sr)
    val phaser = ChorusPhaserDsp(sr)
    val eq = GraphicEqDsp(sr)
    val eqFlat = GraphicEqDsp(sr)
    val trem = TremoloDsp(sr)
    val osc = OscillatorDsp(sr)
    val lowOsc = OscillatorDsp(sr)

    var chorusEnergy = 0f
    var phaserEnergy = 0f
    var boostedLowEnergy = 0f
    var flatLowEnergy = 0f
    var minTrem = Float.MAX_VALUE
    var maxTrem = Float.MIN_VALUE

    val chorusParams = ModuleParams(fxIsPhaser = false, fxRateHz = 1.5f, fxDepth = 0.7f, fxFeedback = 0.3f, fxMix = 0.6f)
    val phaserParams = ModuleParams(fxIsPhaser = true, fxRateHz = 1.2f, fxDepth = 0.8f, fxFeedback = 0.5f, fxMix = 0.65f)
    val eqBoostParams = ModuleParams(geq60Db = 12f, geq250Db = 0f, geq1kDb = 0f, geq4kDb = 0f, geq12kDb = 0f)
    val eqFlatParams = ModuleParams(geq60Db = 0f, geq250Db = 0f, geq1kDb = 0f, geq4kDb = 0f, geq12kDb = 0f)
    val tremParams = ModuleParams(fxRateHz = 8f, fxDepth = 0.9f, waveform = WaveformType.SINE)

    for (i in 0 until 4000) {
      val s = osc.process(ModuleParams(waveform = WaveformType.SAW, frequencyHz = 330f, level = 0.7f), 0f)
      val cOut = chorus.process(chorusParams, s)
      val pOut = phaser.process(phaserParams, s)
      assertTrue(cOut.isFinite() && pOut.isFinite())
      chorusEnergy += abs(cOut)
      phaserEnergy += abs(pOut)

      val low = lowOsc.process(ModuleParams(waveform = WaveformType.SINE, frequencyHz = 55f, level = 0.4f), 0f)
      val boosted = eq.process(eqBoostParams, low)
      val flat = eqFlat.process(eqFlatParams, low)
      assertTrue(boosted.isFinite() && flat.isFinite())
      if (i > 1000) {
        boostedLowEnergy += abs(boosted)
        flatLowEnergy += abs(flat)
      }

      val tOut = trem.process(tremParams, 0.8f, 0f)
      assertTrue(tOut.isFinite())
      minTrem = minOf(minTrem, tOut)
      maxTrem = maxOf(maxTrem, tOut)
    }

    assertTrue("Chorus delivers finite audible energy", chorusEnergy > 50f)
    assertTrue("Phaser delivers finite audible energy", phaserEnergy > 50f)
    assertTrue("Graphic EQ +12 dB at 60 Hz boosts 55 Hz bass", boostedLowEnergy > flatLowEnergy * 1.8f)
    assertTrue("Tremolo modulates amplitude depth cleanly", maxTrem - minTrem > 0.5f)
  }

  @Test
  fun dspGraphRunnerCullsFloatingNodesAndHandlesLongAudioFileSeek() {
    val inMod = SynthModule("in_main", ModuleType.AUDIO_IN, 0f, 0f)
    val outMod = SynthModule("out_main", ModuleType.AUDIO_OUT, 200f, 0f)
    val floatingComp = SynthModule("comp_float", ModuleType.COMPRESSOR, 100f, 200f)
    val floatingEq = SynthModule("eq_float", ModuleType.GRAPHIC_EQ, 250f, 200f)

    val modules = listOf(inMod, outMod, floatingComp, floatingEq)
    val wires = listOf(WireConnection("w1", "in_main", "out", "out_main", "in"))

    val compiledCulled = DspGraphRunner.compileGraph(modules, wires, cullUnreachable = true)
    assertEquals(2, compiledCulled.nodes.size)
    assertFalse("Floating compressor must be culled", compiledCulled.nodes.any { it.type == ModuleType.COMPRESSOR })
    assertFalse("Floating Graphic EQ must be culled", compiledCulled.nodes.any { it.type == ModuleType.GRAPHIC_EQ })

    val compiledUnculled = DspGraphRunner.compileGraph(modules, wires, cullUnreachable = false)
    assertEquals(4, compiledUnculled.nodes.size)

    // Verify AudioFilePlayerDsp handles >90s buffers (100 seconds @ 44.1kHz)
    val sr = 44100f
    val longLen = 44100 * 100
    val longBuf = FloatArray(longLen) { idx -> if (idx >= longLen / 2) 0.75f else 0.15f }
    val player = AudioFilePlayerDsp()
    assertEquals(100f, player.durationSec(sr, longBuf), 0.01f)
    assertEquals("02:05", formatTimeMmSs(125f))

    player.seekFraction(0.75f, longBuf)
    assertEquals(75f, player.currentSec(sr), 0.1f)
    val outAfterSeek = player.process(ModuleParams(filePlaying = true, fileLoop = false, inputGain = 1f), longBuf)
    assertEquals(0.75f, outAfterSeek.first, 0.01f)
  }

  @Test
  fun viewModelReplaceWireAndFileControlsWorkAtomicallyWithUndoRedo() {
    val vm = CircuitViewModel()
    vm.addModule(ModuleType.COMPRESSOR)
    val compId = vm.uiState.value.selectedModuleId!!

    val firstWire = vm.uiState.value.wires.first()
    val origFrom = PortRef(firstWire.fromModuleId, firstWire.fromPortId, PortDirection.OUTPUT, PortSignalKind.AUDIO)
    val compIn = PortRef(compId, "in", PortDirection.INPUT, PortSignalKind.AUDIO)
    val countBeforeReplace = vm.uiState.value.wires.size

    vm.replaceWire(firstWire.id, origFrom, compIn)
    val afterReplace = vm.uiState.value.wires
    assertEquals(countBeforeReplace, afterReplace.size)
    assertFalse(afterReplace.any { it.id == firstWire.id })
    assertTrue(afterReplace.any { it.fromModuleId == origFrom.moduleId && it.toModuleId == compId && it.toPortId == "in" })

    // Single undo reverts replaceWire atomically
    vm.undo()
    assertTrue(vm.uiState.value.wires.any { it.id == firstWire.id && it.toModuleId == firstWire.toModuleId })
    vm.redo()
    assertTrue(vm.uiState.value.wires.any { it.toModuleId == compId && it.toPortId == "in" })

    // Pausing file playback preserves audioPlaying = false cleanly without throwing on JVM
    val inId = vm.uiState.value.modules.first { it.type == ModuleType.AUDIO_IN }.id
    vm.setAudioFilePlaying(inId, false)
    assertFalse(vm.uiState.value.modules.first { it.id == inId }.params.filePlaying)
    assertFalse(vm.uiState.value.audioPlaying)
  }

  @Test
  fun stereoDividerIsolatesLeftAndRightEarbudsAndSupportsDualSongs() {
    val sr = 44100
    val engine = AudioCircuitEngine()

    // Case 1: Song -> Stereo Divider (L=200%, R=0%) Mix Out -> Audio Out (in) => Strictly Left Ear Only
    val srcMod =
      SynthModule(
        id = "osc_s",
        type = ModuleType.OSCILLATOR,
        x = 0f,
        y = 0f,
        params = ModuleParams(waveform = WaveformType.SINE, frequencyHz = 440f, level = 0.45f),
      )
    val divMod =
      SynthModule(
        id = "div_s",
        type = ModuleType.STEREO_DIVIDER,
        x = 150f,
        y = 0f,
        params = ModuleParams(stereoLeftGain = 2.0f, stereoRightGain = 0.0f, stereoMixBalance = 0.5f),
      )
    val outMod =
      SynthModule(
        id = "out_s",
        type = ModuleType.AUDIO_OUT,
        x = 320f,
        y = 0f,
        params = ModuleParams(masterGain = 1.0f, reverbMix = 0f),
      )
    val wiresMixLeftOnly =
      listOf(
        WireConnection("w1", "osc_s", "out", "div_s", "in"),
        WireConnection("w2", "div_s", "mix_out", "out_s", "in"),
      )
    val (leftOnlyL, leftOnlyR) = engine.renderOfflineStereoWavSamples(listOf(srcMod, divMod, outMod), wiresMixLeftOnly, durationSec = 1.0f)
    val maxL = leftOnlyL.maxOf { abs(it) }
    val maxR = leftOnlyR.maxOf { abs(it) }
    assertTrue("Left ear must carry strong audio when L=200%", maxL > 0.4f)
    assertEquals("Right ear must be silent when R=0%", 0f, maxR, 0.0001f)

    // Case 2: Dual independent sources routed to AudioOut Left L (in_l) and Right R (in_r)
    val songLeft =
      SynthModule(
        id = "song_l",
        type = ModuleType.OSCILLATOR,
        x = 0f,
        y = 0f,
        params = ModuleParams(waveform = WaveformType.SINE, frequencyHz = 220f, level = 0.6f),
      )
    val songRight =
      SynthModule(
        id = "song_r",
        type = ModuleType.OSCILLATOR,
        x = 0f,
        y = 140f,
        params = ModuleParams(waveform = WaveformType.SINE, frequencyHz = 660f, level = 0.2f),
      )
    val wiresDualSongs =
      listOf(
        WireConnection("wl", "song_l", "out", "out_s", "in_l"),
        WireConnection("wr", "song_r", "out", "out_s", "in_r"),
      )
    val (dualL, dualR) = engine.renderOfflineStereoWavSamples(listOf(songLeft, songRight, outMod), wiresDualSongs, durationSec = 1.0f)
    val peakDualL = dualL.maxOf { abs(it) }
    val peakDualR = dualR.maxOf { abs(it) }
    assertTrue("Left ear carries loud Song L", peakDualL > 0.4f)
    assertTrue("Right ear carries quieter Song R independently", peakDualR in 0.1f..0.25f)

    // Verify Stereo RIFF WAV encoding header & sample length (2 channels, 16-bit)
    val wavBytes = AudioExporter.encodePcm16StereoWav(dualL, dualR, sr)
    assertEquals(44 + sr * 4, wavBytes.size)
    assertEquals("RIFF", String(wavBytes.copyOfRange(0, 4), Charsets.US_ASCII))
    assertEquals("WAVE", String(wavBytes.copyOfRange(8, 12), Charsets.US_ASCII))
    assertEquals(2, wavBytes[22].toInt())
  }

  @Test
  fun smootherVocalIsolatorSuppressesBackgroundAndPassesUnchangedAtZero() {
    val sr = 44100f
    val bypassSmoother = SmootherDsp(sr)
    val offParams = ModuleParams(smootherStrength = 0f)
    for (i in 0 until 200) {
      val s = kotlin.math.sin(2.0 * kotlin.math.PI * 1000.0 * i / sr).toFloat() * 0.5f
      assertEquals("Smoother at 0% strength must pass 0% changed", s, bypassSmoother.process(offParams, s), 1e-6f)
    }

    val activeSmoother = SmootherDsp(sr)
    val activeParams = ModuleParams(smootherStrength = 1.0f, smootherVocalFocus = 0.85f, smootherGate = 0.80f)
    var vocalRms = 0.0
    var bgRms = 0.0
    val evalN = 4000
    // Feed steady 70 Hz sub bass + 8 kHz hi-hat hiss (non-vocal background)
    for (i in 0 until 6000) {
      val bg =
        (kotlin.math.sin(2.0 * kotlin.math.PI * 70.0 * i / sr) * 0.45 +
          kotlin.math.sin(2.0 * kotlin.math.PI * 8000.0 * i / sr) * 0.35).toFloat()
      val y = activeSmoother.process(activeParams, bg)
      assertTrue(y.isFinite())
      if (i >= 2000) {
        bgRms += y * y
      }
    }
    // Now feed 1 kHz human vocal formant tone
    val vocalTester = SmootherDsp(sr)
    for (i in 0 until 6000) {
      val voc = kotlin.math.sin(2.0 * kotlin.math.PI * 1050.0 * i / sr).toFloat() * 0.5f
      val y = vocalTester.process(activeParams, voc)
      assertTrue(y.isFinite())
      if (i >= 2000) {
        vocalRms += y * y
      }
    }
    val bgLevel = kotlin.math.sqrt(bgRms / evalN)
    val vocLevel = kotlin.math.sqrt(vocalRms / evalN)
    assertTrue("Smoother must preserve vocal band clearly ($vocLevel) while suppressing non-vocal background ($bgLevel)", vocLevel > bgLevel * 4.0)
  }

  @Test
  fun zeroStateAmplifiersAndEffectsPassAudioUnmodified() {
    val sr = 44100f
    val amp = AmplifierMachineDsp(sr)
    val classA = ClassAAmpDsp(sr)
    val classD = ClassDAmpDsp(sr)
    val bridge = BridgeAmpDsp(sr)
    val geq = GraphicEqDsp(sr)
    val delay = DelayDsp(sr)
    val exciter = HarmonicExciterDsp(sr)
    val shimmer = ShimmerVerbDsp(sr)
    val monitor = StudioMonitorDsp(sr)
    val preamp = PreampDsp()

    val zeroAmp =
      ModuleParams(
        ampVoicing = AmpVoicing.STUDIO,
        ampPitchSemitones = 0f,
        ampSpeed = 1f,
        ampBassDb = 0f,
        ampMidDb = 0f,
        ampTrebleDb = 0f,
        driveGain = 1f,
        ampCh1Gain = 1f,
        ampCh2Gain = 1f,
        ampAuxGain = 1f,
        ampMasterVol = 1f,
        reverbMix = 0f,
      )
    val zeroClassA =
      ModuleParams(
        preampGain = 1f,
        preampWarmth = 0f,
        classASag = 0f,
        ampBassDb = 0f,
        ampTrebleDb = 0f,
        ampMasterVol = 1f,
      )
    val zeroClassD =
      ModuleParams(
        ampCh1Gain = 1f,
        ampCh2Gain = 1f,
        driveGain = 1f,
        ampBassDb = 0f,
        ampTrebleDb = 0f,
        ampMasterVol = 1f,
      )
    val zeroBridge = ModuleParams(preampGain = 1f, ampBassDb = 0f, ampTrebleDb = 0f, ampMasterVol = 1f)
    val zeroGeq = ModuleParams(geq60Db = 0f, geq250Db = 0f, geq1kDb = 0f, geq4kDb = 0f, geq12kDb = 0f)
    val zeroDelay = ModuleParams(delayMix = 0f)
    val zeroExciter = ModuleParams(exciterAir = 0f, exciterSub = 0f)
    val zeroShimmer = ModuleParams(shimmerMix = 0f)
    val zeroMonitor = ModuleParams(monitorTweeterDb = 0f, monitorSubDb = 0f)
    val zeroPreamp = ModuleParams(preampGain = 1f, preampWarmth = 0f)

    for (i in 0 until 256) {
      val s = kotlin.math.sin(2.0 * kotlin.math.PI * 440.0 * i / sr).toFloat() * 0.42f
      amp.processFast(zeroAmp, s, 0f, 0f, 0f, false)
      assertEquals("Amp Machine 0-state must be unmodified", s, amp.outMain, 1e-6f)
      assertEquals("Class-A 0-state must be unmodified", s, classA.process(zeroClassA, s, 0f).out, 1e-6f)
      assertEquals("Class-D 0-state must be unmodified", s, classD.process(zeroClassD, s, 0f).out, 1e-6f)
      bridge.processFast(zeroBridge, s, 0f)
      assertEquals("Bridge Amp 0-state must be unmodified", s, bridge.outBtl, 1e-6f)
      assertEquals("Graphic EQ 0-state must be unmodified", s, geq.process(zeroGeq, s), 1e-6f)
      assertEquals("Delay 0% mix must be unmodified", s, delay.process(zeroDelay, s), 1e-6f)
      assertEquals("Exciter 0% must be unmodified", s, exciter.process(zeroExciter, s), 1e-6f)
      assertEquals("Shimmer 0% mix must be unmodified", s, shimmer.process(zeroShimmer, s), 1e-6f)
      assertEquals("Studio Monitor 0 dB must be unmodified", s, monitor.process(zeroMonitor, s), 1e-6f)
      assertEquals("Preamp 1x/0% warmth must be unmodified", s, preamp.process(zeroPreamp, s), 1e-6f)
    }

    // Also verify Ribbon Tweeter stays finite and passes high frequencies cleanly
    val ribbon = TweeterRibbonDsp(sr)
    var hfEnergy = 0f
    for (i in 0 until 1000) {
      val hf = kotlin.math.sin(2.0 * kotlin.math.PI * 6000.0 * i / sr).toFloat() * 0.4f
      val out = ribbon.process(ModuleParams(cabResonanceHz = 2800f, monitorTweeterDb = 3f), hf)
      assertTrue(out.isFinite())
      hfEnergy += abs(out)
    }
    assertTrue("Ribbon tweeter passes HF energy cleanly", hfEnergy > 150f)
  }

  @Test
  fun duplicateModuleClonesParamsPositionAndSupportsUndoRedo() {
    val vm = CircuitViewModel()
    vm.addModule(ModuleType.SMOOTHER)
    val smootherId = vm.uiState.value.selectedModuleId!!
    vm.updateModuleParams(smootherId) { it.copy(smootherStrength = 0.88f, smootherVocalFocus = 0.91f) }
    val initialCount = vm.uiState.value.modules.size

    vm.duplicateModule(smootherId)
    val afterDup = vm.uiState.value
    assertEquals(initialCount + 1, afterDup.modules.size)
    val dupId = afterDup.selectedModuleId!!
    assertTrue(smootherId != dupId)
    val orig = afterDup.modules.first { it.id == smootherId }
    val copy = afterDup.modules.first { it.id == dupId }
    assertEquals(ModuleType.SMOOTHER, copy.type)
    assertEquals(orig.x + 42f, copy.x, 0.01f)
    assertEquals(orig.y + 42f, copy.y, 0.01f)
    assertEquals(0.88f, copy.params.smootherStrength, 0.001f)
    assertEquals(0.91f, copy.params.smootherVocalFocus, 0.001f)

    // Singleton AUDIO_OUT cannot be duplicated
    val outId = afterDup.modules.first { it.type == ModuleType.AUDIO_OUT }.id
    vm.duplicateModule(outId)
    assertEquals(initialCount + 1, vm.uiState.value.modules.size)

    // Undo removes the duplicated module cleanly
    vm.undo()
    assertEquals(initialCount, vm.uiState.value.modules.size)
    assertFalse(vm.uiState.value.modules.any { it.id == dupId })
  }

  @Test
  fun perModuleDecodingStateAndPausedSeekTelemetryWorkCleanly() {
    val state = CircuitUiState(decodingModuleIds = setOf("aid_1"))
    assertTrue("aid_1" in state.decodingModuleIds)
    assertFalse("aid_2" in state.decodingModuleIds)
    assertTrue(state.decodingFile)
    assertFalse((state.copy(decodingModuleIds = state.decodingModuleIds - "aid_1")).decodingFile)

    val engine = AudioCircuitEngine()
    val aid1 =
      SynthModule(
        id = "aid_1",
        type = ModuleType.AUDIO_IN,
        x = 0f,
        y = 0f,
        params = ModuleParams(inputSource = InputSourceMode.AUDIO_FILE, fileDurationSec = 2f),
      )
    val aid2 =
      SynthModule(
        id = "aid_2",
        type = ModuleType.AUDIO_IN,
        x = 200f,
        y = 0f,
        params = ModuleParams(inputSource = InputSourceMode.AUDIO_FILE, fileDurationSec = 2f),
      )
    engine.updateCircuit(listOf(aid1, aid2), emptyList())

    val buf = FloatArray(AudioCircuitEngine.SAMPLE_RATE * 2) { 0.25f } // 2.0 seconds
    engine.setAudioFileBuffer("aid_1", buf)
    assertEquals(2.0f, engine.telemetry.value.fileDurationsSec["aid_1"] ?: -1f, 0.02f)

    // Seeking before audio playback starts must create the input state and publish telemetry immediately
    engine.seekAudioFile("aid_1", 0.5f)
    assertEquals(1.0f, engine.telemetry.value.filePositionsSec["aid_1"] ?: -1f, 0.02f)

    engine.restartAudioFile("aid_1")
    assertEquals(0.0f, engine.telemetry.value.filePositionsSec["aid_1"] ?: -1f, 0.02f)
  }

  @Test
  fun audioTimelineAndSpeakerVisualHeightsMatchExpectations() {
    val audioFile = SynthModule(id = "af", type = ModuleType.AUDIO_FILE, x = 0f, y = 0f)
    val audioInFile =
      SynthModule(
        id = "ai_f",
        type = ModuleType.AUDIO_IN,
        x = 0f,
        y = 0f,
        params = ModuleParams(inputSource = InputSourceMode.AUDIO_FILE),
      )
    val audioInMic =
      SynthModule(
        id = "ai_m",
        type = ModuleType.AUDIO_IN,
        x = 0f,
        y = 0f,
        params = ModuleParams(inputSource = InputSourceMode.MICROPHONE),
      )
    val cab = SynthModule(id = "cab", type = ModuleType.SPEAKER_CAB, x = 0f, y = 0f)

    assertEquals(52f, CircuitGeometry.visualCanvasHeightDp(audioFile), 0.01f)
    assertEquals(52f, CircuitGeometry.visualCanvasHeightDp(audioInFile), 0.01f)
    assertEquals(0f, CircuitGeometry.visualCanvasHeightDp(audioInMic), 0.01f)
    assertEquals(84f, CircuitGeometry.visualCanvasHeightDp(cab), 0.01f)
  }
}
