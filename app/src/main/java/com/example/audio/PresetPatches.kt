package com.example.audio

object PresetPatches {
  val all: List<PresetPatch> =
    listOf(
      subAndLedVisualizerRig(),
      amplifierMachineRig(),
      classAFuzzPitchRig(),
      discreteHiFiAmp(),
      mp3PassiveToneBench(),
      analogTransistorLab(),
      acidPluckChain(),
      liveMicFxRack(),
      cleanBench(),
    )

  fun defaultPatch(): PresetPatch = all.first()

  private fun subAndLedVisualizerRig(): PresetPatch {
    val kickSpec = BuiltInSamples.findInfo("kick_808")!!
    val modules =
      listOf(
        SynthModule(
          id = "in_main",
          type = ModuleType.AUDIO_IN,
          x = 24f,
          y = 140f,
          params =
            ModuleParams(
              inputSource = InputSourceMode.AUDIO_FILE,
              samplePresetId = kickSpec.id,
              fileName = "${kickSpec.name}.wav",
              fileDurationSec = kickSpec.durationSec,
              fileLoop = true,
              filePlaying = true,
              inputGain = 0.95f,
            ),
        ),
        SynthModule(
          id = "amp_1",
          type = ModuleType.AMPLIFIER_MACHINE,
          x = 240f,
          y = 110f,
          params =
            ModuleParams(
              ampVoicing = AmpVoicing.BASS_PRO,
              ampBassDb = 6f,
              ampTrebleDb = 2f,
              ampMasterVol = 0.9f,
              driveGain = 1.35f,
            ),
        ),
        SynthModule(
          id = "sub_1",
          type = ModuleType.SUBWOOFER,
          x = 480f,
          y = 40f,
          params = ModuleParams(wooferInches = 18, subTuningHz = 40f, cabBrightness = 125f, ampBassDb = 6f),
        ),
        SynthModule(
          id = "woof_1",
          type = ModuleType.WOOFER,
          x = 480f,
          y = 260f,
          params = ModuleParams(wooferInches = 12, wooferDamping = 0.5f, cabResonanceHz = 85f, cabBrightness = 1400f),
        ),
        SynthModule(
          id = "vis_1",
          type = ModuleType.VISUALIZER,
          x = 720f,
          y = 90f,
          params = ModuleParams(visualizerStyle = VisualizerStyle.LED_5_VERT, visualizerSensitivity = 1.5f),
        ),
        SynthModule(
          id = "out_main",
          type = ModuleType.AUDIO_OUT,
          x = 940f,
          y = 145f,
          params = ModuleParams(masterGain = 0.85f, muted = false),
        ),
      )

    val wires =
      listOf(
        WireConnection("w1", "in_main", "out", "amp_1", "ch1"),
        WireConnection("w2", "amp_1", "sub_out", "sub_1", "in"),
        WireConnection("w3", "amp_1", "main_out", "woof_1", "in"),
        WireConnection("w4", "sub_1", "out", "vis_1", "in"),
        WireConnection("w5", "woof_1", "out", "vis_1", "in"),
        WireConnection("w6", "vis_1", "out", "out_main", "in"),
      )

    return PresetPatch(
      id = "sub_led_tower_rig",
      name = "Sub & 5-LED Tower Rig",
      subtitle = "808 Sample -> Amp -> 18\" Sub + 12\" Woofer -> 5-LED Vis -> Out",
      modules = modules,
      wires = wires,
    )
  }

  private fun amplifierMachineRig(): PresetPatch {
    val modules =
      listOf(
        SynthModule(
          id = "in_main",
          type = ModuleType.AUDIO_IN,
          x = 30f,
          y = 50f,
          params = ModuleParams(inputSource = InputSourceMode.PLUCK, inputGain = 0.85f),
        ),
        SynthModule(
          id = "ac_1",
          type = ModuleType.AC_GENERATOR,
          x = 30f,
          y = 200f,
          params = ModuleParams(waveform = WaveformType.SINE, frequencyHz = 110f, level = 0.55f),
        ),
        SynthModule(
          id = "pre_1",
          type = ModuleType.PREAMP,
          x = 240f,
          y = 190f,
          params = ModuleParams(preampGain = 2.0f, preampWarmth = 0.5f),
        ),
        SynthModule(
          id = "amp_1",
          type = ModuleType.AMPLIFIER_MACHINE,
          x = 460f,
          y = 110f,
          params =
            ModuleParams(
              ampVoicing = AmpVoicing.STUDIO,
              ampPitchSemitones = 0f,
              ampSpeed = 1.0f,
              ampBassDb = 4f,
              ampMidDb = 0.5f,
              ampTrebleDb = 1.5f,
              ampCh1Gain = 0.85f,
              ampCh2Gain = 0.6f,
              ampAuxGain = 0.6f,
              ampMasterVol = 0.82f,
              driveGain = 1.25f,
            ),
        ),
        SynthModule(
          id = "cab_1",
          type = ModuleType.SPEAKER_CAB,
          x = 710f,
          y = 120f,
          params = ModuleParams(cabResonanceHz = 105f, cabBrightness = 4400f),
        ),
        SynthModule(
          id = "dly_1",
          type = ModuleType.DELAY,
          x = 710f,
          y = 260f,
          params = ModuleParams(delayMs = 240f, delayFeedback = 0.32f, delayMix = 0.25f),
        ),
        SynthModule(
          id = "out_main",
          type = ModuleType.AUDIO_OUT,
          x = 930f,
          y = 160f,
          params = ModuleParams(masterGain = 0.80f, muted = false),
        ),
      )

    val wires =
      listOf(
        WireConnection("w1", "in_main", "out", "amp_1", "ch1"),
        WireConnection("w2", "ac_1", "out", "pre_1", "in"),
        WireConnection("w3", "pre_1", "out", "amp_1", "ch2"),
        WireConnection("w4", "amp_1", "main_out", "cab_1", "in"),
        WireConnection("w5", "amp_1", "sub_out", "dly_1", "in"),
        WireConnection("w6", "cab_1", "out", "out_main", "in"),
        WireConnection("w7", "dly_1", "out", "out_main", "in"),
      )

    return PresetPatch(
      id = "amplifier_machine_rig",
      name = "Amplifier Machine Rig",
      subtitle = "Multi-In Amp -> Speaker Cab & Sub Delay -> Out",
      modules = modules,
      wires = wires,
    )
  }

  private fun classAFuzzPitchRig(): PresetPatch {
    val modules =
      listOf(
        SynthModule(
          id = "in_main",
          type = ModuleType.AUDIO_IN,
          x = 30f,
          y = 140f,
          params = ModuleParams(inputSource = InputSourceMode.PLUCK, inputGain = 0.88f),
        ),
        SynthModule(
          id = "pitch_1",
          type = ModuleType.PITCH_SHIFTER,
          x = 240f,
          y = 135f,
          params = ModuleParams(pitchSemitones = 0f, pitchCents = 0f, pitchMix = 1.0f),
        ),
        SynthModule(
          id = "split_1",
          type = ModuleType.SIGNAL_SPLITTER,
          x = 450f,
          y = 135f,
          params = ModuleParams(splitterMode = SplitterMode.CROSSOVER, splitCrossoverHz = 420f),
        ),
        SynthModule(
          id = "cla_1",
          type = ModuleType.CLASS_A_AMP,
          x = 670f,
          y = 60f,
          params = ModuleParams(preampGain = 2.4f, preampWarmth = 0.65f, ampBassDb = 4f),
        ),
        SynthModule(
          id = "fuzz_1",
          type = ModuleType.FUZZ_AMP,
          x = 670f,
          y = 225f,
          params = ModuleParams(driveGain = 2.6f, fuzzBite = 0.45f, ampMasterVol = 0.72f),
        ),
        SynthModule(
          id = "mix_1",
          type = ModuleType.MIXER,
          x = 890f,
          y = 130f,
          params =
            ModuleParams(
              mixerChannels = 3,
              mixerGains = listOf(0.85f, 0.55f, 0.7f, 0.75f, 0.75f, 0.75f),
            ),
        ),
        SynthModule(
          id = "out_main",
          type = ModuleType.AUDIO_OUT,
          x = 1110f,
          y = 145f,
          params = ModuleParams(masterGain = 0.8f, muted = false),
        ),
      )

    val wires =
      listOf(
        WireConnection("w1", "in_main", "out", "pitch_1", "in"),
        WireConnection("w2", "pitch_1", "out", "split_1", "in"),
        WireConnection("w3", "split_1", "out_1", "cla_1", "in"),
        WireConnection("w4", "split_1", "out_2", "fuzz_1", "in"),
        WireConnection("w5", "cla_1", "out", "mix_1", "in_1"),
        WireConnection("w6", "fuzz_1", "out", "mix_1", "in_2"),
        WireConnection("w7", "mix_1", "out", "out_main", "in"),
      )

    return PresetPatch(
      id = "class_a_xover_rig",
      name = "Dual Amp Crossover Rig",
      subtitle = "Pitch Ctrl -> 1→2 Xover -> Class-A + Fuzz -> 3ch Mixer",
      modules = modules,
      wires = wires,
    )
  }

  private fun discreteHiFiAmp(): PresetPatch {
    val modules =
      listOf(
        SynthModule(
          id = "in_main",
          type = ModuleType.AUDIO_IN,
          x = 30f,
          y = 140f,
          params = ModuleParams(inputSource = InputSourceMode.PLUCK, inputGain = 0.9f),
        ),
        SynthModule(
          id = "ecap_1",
          type = ModuleType.CAPACITOR_POL,
          x = 240f,
          y = 135f,
          params = ModuleParams(capacitanceUf = 22f, capMode = PassiveFilterMode.SERIES_HPF, capPolarityForward = true),
        ),
        SynthModule(
          id = "pot_1",
          type = ModuleType.POTENTIOMETER,
          x = 450f,
          y = 135f,
          params = ModuleParams(potPosition = 0.85f),
        ),
        SynthModule(
          id = "npn_1",
          type = ModuleType.NPN_TRANSISTOR,
          x = 660f,
          y = 125f,
          params = ModuleParams(transistorBeta = 160f, baseBias = 0.8f, driveGain = 2.6f),
        ),
        SynthModule(
          id = "xfmr_1",
          type = ModuleType.TRANSFORMER,
          x = 870f,
          y = 135f,
          params = ModuleParams(transformerRatio = 2.0f, preampWarmth = 0.45f),
        ),
        SynthModule(
          id = "diode_1",
          type = ModuleType.DIODE_CLIPPER,
          x = 870f,
          y = 275f,
          params = ModuleParams(diodeType = DiodeType.GERMANIUM, driveGain = 1.8f),
        ),
        SynthModule(
          id = "cab_1",
          type = ModuleType.SPEAKER_CAB,
          x = 1080f,
          y = 190f,
          params = ModuleParams(cabResonanceHz = 110f, cabBrightness = 4400f),
        ),
        SynthModule(
          id = "out_main",
          type = ModuleType.AUDIO_OUT,
          x = 1290f,
          y = 195f,
          params = ModuleParams(masterGain = 0.8f, muted = false),
        ),
      )

    val wires =
      listOf(
        WireConnection("w1", "in_main", "out", "ecap_1", "in"),
        WireConnection("w2", "ecap_1", "out", "pot_1", "in"),
        WireConnection("w3", "pot_1", "out", "npn_1", "c"),
        WireConnection("w4", "npn_1", "e", "xfmr_1", "in"),
        WireConnection("w5", "xfmr_1", "out", "diode_1", "in"),
        WireConnection("w6", "diode_1", "out", "cab_1", "in"),
        WireConnection("w7", "cab_1", "out", "out_main", "in"),
      )

    return PresetPatch(
      id = "discrete_hifi_amp",
      name = "Discrete Transistor Amp",
      subtitle = "E-Cap -> Pot -> NPN BJT -> Transformer -> Diode -> Cab",
      modules = modules,
      wires = wires,
    )
  }

  private fun mp3PassiveToneBench(): PresetPatch {
    val modules =
      listOf(
        SynthModule(
          id = "in_main",
          type = ModuleType.AUDIO_IN,
          x = 40f,
          y = 70f,
          params = ModuleParams(inputSource = InputSourceMode.PLUCK, inputGain = 0.8f),
        ),
        SynthModule(
          id = "file_1",
          type = ModuleType.AUDIO_FILE,
          x = 40f,
          y = 240f,
          params = ModuleParams(inputGain = 0.9f, fileLoop = true, filePlaying = true),
        ),
        SynthModule(
          id = "amp_1",
          type = ModuleType.AMPLIFIER_MACHINE,
          x = 270f,
          y = 120f,
          params = ModuleParams(ampBassDb = 5f, ampTrebleDb = 4f, ampMasterVol = 0.9f),
        ),
        SynthModule(
          id = "ind_1",
          type = ModuleType.INDUCTOR,
          x = 520f,
          y = 125f,
          params = ModuleParams(inductanceMh = 45f, inductorSeriesLpf = true, resistanceOhms = 470f),
        ),
        SynthModule(
          id = "cap_1",
          type = ModuleType.CAPACITOR_NP,
          x = 730f,
          y = 125f,
          params = ModuleParams(capacitanceUf = 2.2f, capMode = PassiveFilterMode.SERIES_HPF),
        ),
        SynthModule(
          id = "out_main",
          type = ModuleType.AUDIO_OUT,
          x = 950f,
          y = 135f,
          params = ModuleParams(masterGain = 0.85f, muted = false),
        ),
      )

    val wires =
      listOf(
        WireConnection("w1", "in_main", "out", "amp_1", "ch1"),
        WireConnection("w2", "file_1", "out", "amp_1", "ch2"),
        WireConnection("w3", "amp_1", "main_out", "ind_1", "in"),
        WireConnection("w4", "ind_1", "out", "cap_1", "in"),
        WireConnection("w5", "cap_1", "out", "out_main", "in"),
      )

    return PresetPatch(
      id = "mp3_passive_bench",
      name = "MP3/WAV Amp & Passive EQ",
      subtitle = "MP3/WAV + Input -> Amplifier Machine -> Inductor -> Cap",
      modules = modules,
      wires = wires,
    )
  }

  private fun analogTransistorLab(): PresetPatch {
    val modules =
      listOf(
        SynthModule(
          id = "in_main",
          type = ModuleType.AUDIO_IN,
          x = 40f,
          y = 50f,
          params = ModuleParams(inputSource = InputSourceMode.PLUCK, inputGain = 0.85f),
        ),
        SynthModule(
          id = "ac_1",
          type = ModuleType.AC_GENERATOR,
          x = 40f,
          y = 220f,
          params = ModuleParams(waveform = WaveformType.TRIANGLE, frequencyHz = 110f, level = 0.65f),
        ),
        SynthModule(
          id = "lfo_1",
          type = ModuleType.LFO,
          x = 40f,
          y = 390f,
          params = ModuleParams(waveform = WaveformType.SINE, frequencyHz = 2.2f, level = 0.75f),
        ),
        SynthModule(
          id = "mix_1",
          type = ModuleType.MIXER,
          x = 270f,
          y = 110f,
          params = ModuleParams(mixerChannels = 2, mixerGains = listOf(0.7f, 0.65f, 0.75f, 0.75f, 0.75f, 0.75f)),
        ),
        SynthModule(
          id = "ecap_1",
          type = ModuleType.CAPACITOR_POL,
          x = 490f,
          y = 110f,
          params = ModuleParams(capacitanceUf = 10f, capMode = PassiveFilterMode.SERIES_HPF, capPolarityForward = true),
        ),
        SynthModule(
          id = "res_1",
          type = ModuleType.RESISTOR,
          x = 490f,
          y = 260f,
          params = ModuleParams(resistanceOhms = 1200f),
        ),
        SynthModule(
          id = "npn_1",
          type = ModuleType.NPN_TRANSISTOR,
          x = 710f,
          y = 180f,
          params = ModuleParams(transistorBeta = 145f, baseBias = 0.78f, driveGain = 2.2f),
        ),
        SynthModule(
          id = "flt_1",
          type = ModuleType.FILTER,
          x = 930f,
          y = 180f,
          params = ModuleParams(filterMode = FilterMode.LOW_PASS, cutoffHz = 1450f, resonance = 2.5f, cvDepth = 0.65f),
        ),
        SynthModule(
          id = "out_main",
          type = ModuleType.AUDIO_OUT,
          x = 1150f,
          y = 195f,
          params = ModuleParams(masterGain = 0.78f, muted = false),
        ),
      )

    val wires =
      listOf(
        WireConnection("w1", "in_main", "out", "mix_1", "in_1"),
        WireConnection("w2", "ac_1", "out", "mix_1", "in_2"),
        WireConnection("w3", "mix_1", "out", "ecap_1", "in"),
        WireConnection("w4", "ecap_1", "out", "res_1", "in"),
        WireConnection("w5", "res_1", "out", "npn_1", "c"),
        WireConnection("w6", "lfo_1", "cv", "npn_1", "b"),
        WireConnection("w7", "npn_1", "e", "flt_1", "in"),
        WireConnection("w8", "lfo_1", "cv", "flt_1", "cv"),
        WireConnection("w9", "flt_1", "out", "out_main", "in"),
      )

    return PresetPatch(
      id = "analog_bjt_lab",
      name = "BJT & RC Tone Lab",
      subtitle = "AC Gen + Input -> E-Cap -> Resistor -> NPN -> VCF",
      modules = modules,
      wires = wires,
    )
  }

  private fun acidPluckChain(): PresetPatch {
    val modules =
      listOf(
        SynthModule(
          id = "in_main",
          type = ModuleType.AUDIO_IN,
          x = 40f,
          y = 80f,
          params = ModuleParams(inputSource = InputSourceMode.PLUCK, inputGain = 0.8f),
        ),
        SynthModule(
          id = "osc_1",
          type = ModuleType.OSCILLATOR,
          x = 40f,
          y = 260f,
          params = ModuleParams(waveform = WaveformType.SAW, frequencyHz = 110f, level = 0.65f),
        ),
        SynthModule(
          id = "mix_1",
          type = ModuleType.MIXER,
          x = 260f,
          y = 160f,
          params = ModuleParams(mixerChannels = 2, mixerGains = listOf(0.7f, 0.65f, 0.75f, 0.75f, 0.75f, 0.75f)),
        ),
        SynthModule(
          id = "env_1",
          type = ModuleType.ENVELOPE,
          x = 470f,
          y = 140f,
          params = ModuleParams(attackSec = 0.012f, decaySec = 0.28f, sustainLevel = 0.22f, releaseSec = 0.3f),
        ),
        SynthModule(
          id = "flt_1",
          type = ModuleType.FILTER,
          x = 690f,
          y = 160f,
          params = ModuleParams(filterMode = FilterMode.LOW_PASS, cutoffHz = 520f, resonance = 3.6f, cvDepth = 0.85f),
        ),
        SynthModule(
          id = "bass_1",
          type = ModuleType.BASS,
          x = 900f,
          y = 90f,
          params = ModuleParams(eqFreqHz = 110f, eqGainDb = 6f),
        ),
        SynthModule(
          id = "treb_1",
          type = ModuleType.TREBLE,
          x = 900f,
          y = 240f,
          params = ModuleParams(eqFreqHz = 4400f, eqGainDb = 3.5f),
        ),
        SynthModule(
          id = "out_main",
          type = ModuleType.AUDIO_OUT,
          x = 1120f,
          y = 165f,
          params = ModuleParams(masterGain = 0.78f, muted = false),
        ),
      )

    val wires =
      listOf(
        WireConnection("w1", "in_main", "out", "mix_1", "in_1"),
        WireConnection("w2", "osc_1", "out", "mix_1", "in_2"),
        WireConnection("w3", "mix_1", "out", "env_1", "in"),
        WireConnection("w4", "in_main", "gate", "env_1", "gate"),
        WireConnection("w5", "env_1", "out", "flt_1", "in"),
        WireConnection("w6", "env_1", "env", "flt_1", "cv"),
        WireConnection("w7", "flt_1", "out", "bass_1", "in"),
        WireConnection("w8", "bass_1", "out", "treb_1", "in"),
        WireConnection("w9", "treb_1", "out", "out_main", "in"),
      )

    return PresetPatch(
      id = "acid_pluck",
      name = "Acid Pluck Chain",
      subtitle = "VCO + Input -> ADSR -> VCF -> Bass/Treble -> Out",
      modules = modules,
      wires = wires,
    )
  }

  private fun liveMicFxRack(): PresetPatch {
    val modules =
      listOf(
        SynthModule(
          id = "in_main",
          type = ModuleType.AUDIO_IN,
          x = 40f,
          y = 170f,
          params = ModuleParams(inputSource = InputSourceMode.MICROPHONE, inputGain = 1.15f),
        ),
        SynthModule(
          id = "flt_1",
          type = ModuleType.FILTER,
          x = 260f,
          y = 165f,
          params = ModuleParams(filterMode = FilterMode.BAND_PASS, cutoffHz = 1250f, resonance = 1.8f, cvDepth = 0.6f),
        ),
        SynthModule(
          id = "bass_1",
          type = ModuleType.BASS,
          x = 470f,
          y = 165f,
          params = ModuleParams(eqFreqHz = 120f, eqGainDb = 5f),
        ),
        SynthModule(
          id = "treb_1",
          type = ModuleType.TREBLE,
          x = 680f,
          y = 165f,
          params = ModuleParams(eqFreqHz = 5000f, eqGainDb = 4f),
        ),
        SynthModule(
          id = "dly_1",
          type = ModuleType.DELAY,
          x = 890f,
          y = 165f,
          params = ModuleParams(delayMs = 280f, delayFeedback = 0.45f, delayMix = 0.35f),
        ),
        SynthModule(
          id = "out_main",
          type = ModuleType.AUDIO_OUT,
          x = 1100f,
          y = 170f,
          params = ModuleParams(masterGain = 0.85f, muted = false),
        ),
      )

    val wires =
      listOf(
        WireConnection("w1", "in_main", "out", "flt_1", "in"),
        WireConnection("w2", "flt_1", "out", "bass_1", "in"),
        WireConnection("w3", "bass_1", "out", "treb_1", "in"),
        WireConnection("w4", "treb_1", "out", "dly_1", "in"),
        WireConnection("w5", "dly_1", "out", "out_main", "in"),
      )

    return PresetPatch(
      id = "mic_fx",
      name = "Live Mic FX Rack",
      subtitle = "Main Audio In (Mic) -> Filter -> Bass -> Treble -> Delay",
      modules = modules,
      wires = wires,
    )
  }

  private fun cleanBench(): PresetPatch {
    val modules =
      listOf(
        SynthModule(
          id = "in_main",
          type = ModuleType.AUDIO_IN,
          x = 80f,
          y = 200f,
          params = ModuleParams(inputSource = InputSourceMode.PLUCK, inputGain = 0.85f),
        ),
        SynthModule(
          id = "out_main",
          type = ModuleType.AUDIO_OUT,
          x = 560f,
          y = 200f,
          params = ModuleParams(masterGain = 0.8f, muted = false),
        ),
      )

    val wires = listOf(WireConnection("w1", "in_main", "out", "out_main", "in"))

    return PresetPatch(
      id = "clean_bench",
      name = "Clean I/O Bench",
      subtitle = "Main Audio Input & Output ready for custom patching",
      modules = modules,
      wires = wires,
    )
  }
}
