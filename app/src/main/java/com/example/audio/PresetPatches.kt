package com.example.audio

object PresetPatches {
  val all: List<PresetPatch> =
    listOf(
      analogTransistorLab(),
      mp3PassiveToneBench(),
      acidPluckChain(),
      liveMicFxRack(),
      cleanBench(),
    )

  fun defaultPatch(): PresetPatch = all.first()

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
          params = ModuleParams(waveform = WaveformType.SAW, frequencyHz = 110f, level = 0.72f),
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
          params = ModuleParams(gainA = 0.7f, gainB = 0.65f),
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
        WireConnection("w1", "in_main", "out", "mix_1", "in_a"),
        WireConnection("w2", "ac_1", "out", "mix_1", "in_b"),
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
      subtitle = "AC Gen + Input -> E-Cap -> Resistor -> NPN Transistor -> VCF -> Out",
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
          id = "mix_1",
          type = ModuleType.MIXER,
          x = 260f,
          y = 150f,
          params = ModuleParams(gainA = 0.55f, gainB = 0.85f),
        ),
        SynthModule(
          id = "ind_1",
          type = ModuleType.INDUCTOR,
          x = 480f,
          y = 150f,
          params = ModuleParams(inductanceMh = 45f, inductorSeriesLpf = true, resistanceOhms = 470f),
        ),
        SynthModule(
          id = "cap_1",
          type = ModuleType.CAPACITOR_NP,
          x = 690f,
          y = 150f,
          params = ModuleParams(capacitanceUf = 2.2f, capMode = PassiveFilterMode.SERIES_HPF),
        ),
        SynthModule(
          id = "bass_1",
          type = ModuleType.BASS,
          x = 900f,
          y = 85f,
          params = ModuleParams(eqFreqHz = 110f, eqGainDb = 5f),
        ),
        SynthModule(
          id = "treb_1",
          type = ModuleType.TREBLE,
          x = 900f,
          y = 225f,
          params = ModuleParams(eqFreqHz = 4400f, eqGainDb = 4f),
        ),
        SynthModule(
          id = "out_main",
          type = ModuleType.AUDIO_OUT,
          x = 1120f,
          y = 155f,
          params = ModuleParams(masterGain = 0.85f, muted = false),
        ),
      )

    val wires =
      listOf(
        WireConnection("w1", "in_main", "out", "mix_1", "in_a"),
        WireConnection("w2", "file_1", "out", "mix_1", "in_b"),
        WireConnection("w3", "mix_1", "out", "ind_1", "in"),
        WireConnection("w4", "ind_1", "out", "cap_1", "in"),
        WireConnection("w5", "cap_1", "out", "bass_1", "in"),
        WireConnection("w6", "bass_1", "out", "treb_1", "in"),
        WireConnection("w7", "treb_1", "out", "out_main", "in"),
      )

    return PresetPatch(
      id = "mp3_passive_bench",
      name = "MP3/WAV Passive EQ",
      subtitle = "Audio File + Input -> Inductor -> NP Cap -> Bass & Treble -> Out",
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
          params = ModuleParams(gainA = 0.7f, gainB = 0.65f),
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
        WireConnection("w1", "in_main", "out", "mix_1", "in_a"),
        WireConnection("w2", "osc_1", "out", "mix_1", "in_b"),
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
