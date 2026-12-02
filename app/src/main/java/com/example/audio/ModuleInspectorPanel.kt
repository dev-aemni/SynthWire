package com.example.audio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LabInset
import com.example.ui.theme.LabSurface
import com.example.ui.theme.LabSurfaceBorder
import com.example.ui.theme.LabSurfaceElevated
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalMagenta
import com.example.ui.theme.neuInset
import com.example.ui.theme.neuRaised
import kotlin.math.ln
import kotlin.math.pow

@Composable
fun SelectedWireBar(
  wire: WireConnection,
  modules: List<SynthModule>,
  onDisconnect: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val fromName = modules.find { it.id == wire.fromModuleId }?.type?.shortTag ?: "?"
  val toName = modules.find { it.id == wire.toModuleId }?.type?.shortTag ?: "?"
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .neuRaised(cornerRadius = 18.dp, elevation = 6.dp, surfaceColor = LabSurfaceElevated)
        .border(1.dp, SignalMagenta.copy(alpha = 0.55f), RoundedCornerShape(18.dp)),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "PATCH CABLE",
          style = MaterialTheme.typography.labelSmall,
          color = SignalMagenta,
        )
        Text(
          text = "$fromName.${wire.fromPortId.uppercase()} → $toName.${wire.toPortId.uppercase()}",
          style = MaterialTheme.typography.labelLarge,
          color = InkPrimary,
        )
      }
      Button(
        onClick = onDisconnect,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = SignalMagenta.copy(alpha = 0.14f),
            contentColor = SignalMagenta,
          ),
        modifier = Modifier.height(48.dp).testTag("disconnect_wire_button"),
      ) {
        Icon(Icons.Rounded.LinkOff, contentDescription = "Disconnect Wire", modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Cut Wire", style = MaterialTheme.typography.labelMedium)
      }
      IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = InkSecondary)
      }
    }
  }
}

@Composable
fun ModuleInspectorPanel(
  module: SynthModule,
  micPermissionGranted: Boolean,
  decodingFile: Boolean,
  onRequestMicPermission: () -> Unit,
  onPickAudioFile: () -> Unit,
  onRestartAudioFile: () -> Unit,
  onUpdateParams: ((ModuleParams) -> ModuleParams) -> Unit,
  onTriggerEnvelope: () -> Unit,
  onDeleteModule: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val accent = CircuitGeometry.accentColorFor(module.type)
  val p = module.params

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .neuRaised(cornerRadius = 20.dp, elevation = 7.dp, surfaceColor = LabSurface)
        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(20.dp)),
  ) {
    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
      // Inspector Header
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box(
          modifier =
            Modifier
              .size(10.dp)
              .clip(RoundedCornerShape(3.dp))
              .background(accent)
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text = module.type.title.uppercase(),
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = InkPrimary,
          modifier = Modifier.weight(1f),
        )
        if (!module.type.isSingleton) {
          IconButton(
            onClick = onDeleteModule,
            modifier = Modifier.size(48.dp).testTag("delete_module_button"),
          ) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Module", tint = SignalMagenta)
          }
        }
        IconButton(
          onClick = onClose,
          modifier = Modifier.size(48.dp).testTag("close_inspector_button"),
        ) {
          Icon(Icons.Rounded.Close, contentDescription = "Close Inspector", tint = InkSecondary)
        }
      }

      // Scrollable Parameter Controls
      Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(max = 190.dp)
            .verticalScroll(rememberScrollState()),
      ) {
        when (module.type) {
          ModuleType.AUDIO_IN -> {
            Row(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
              InputSourceMode.entries.forEach { mode ->
                val selected = p.inputSource == mode
                FilterChip(
                  selected = selected,
                  onClick = {
                    when (mode) {
                      InputSourceMode.MICROPHONE -> {
                        onUpdateParams { it.copy(inputSource = mode) }
                        if (!micPermissionGranted) onRequestMicPermission()
                      }
                      InputSourceMode.AUDIO_FILE -> {
                        onUpdateParams { it.copy(inputSource = mode) }
                        if (p.fileName.isBlank()) onPickAudioFile()
                      }
                      else -> onUpdateParams { it.copy(inputSource = mode) }
                    }
                  },
                  leadingIcon =
                    when (mode) {
                      InputSourceMode.MICROPHONE -> {
                        { Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(16.dp)) }
                      }
                      InputSourceMode.AUDIO_FILE -> {
                        { Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp)) }
                      }
                      else -> null
                    },
                  label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = SignalEmerald.copy(alpha = 0.18f),
                      selectedLabelColor = SignalEmerald,
                      selectedLeadingIconColor = SignalEmerald,
                    ),
                  modifier = Modifier.testTag("input_mode_${mode.name.lowercase()}"),
                )
              }
            }
            if (p.inputSource == InputSourceMode.AUDIO_FILE) {
              AudioFileControlRow(
                fileName = p.fileName,
                durationSec = p.fileDurationSec,
                decoding = decodingFile,
                fileLoop = p.fileLoop,
                accent = accent,
                onPickFile = onPickAudioFile,
                onRestart = onRestartAudioFile,
                onToggleLoop = { onUpdateParams { it.copy(fileLoop = !it.fileLoop) } },
              )
            }
            ParamSlider(
              label = "Input Gain",
              valueText = "${(p.inputGain * 100).toInt()}%",
              value = p.inputGain,
              range = 0f..1.5f,
              accent = accent,
              testTag = "slider_input_gain",
            ) { v -> onUpdateParams { it.copy(inputGain = v) } }
          }

          ModuleType.AUDIO_FILE -> {
            AudioFileControlRow(
              fileName = p.fileName,
              durationSec = p.fileDurationSec,
              decoding = decodingFile,
              fileLoop = p.fileLoop,
              accent = accent,
              onPickFile = onPickAudioFile,
              onRestart = onRestartAudioFile,
              onToggleLoop = { onUpdateParams { it.copy(fileLoop = !it.fileLoop) } },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Box(modifier = Modifier.weight(1f)) {
                ParamSlider(
                  label = "File Gain",
                  valueText = "${(p.inputGain * 100).toInt()}%",
                  value = p.inputGain,
                  range = 0f..1.5f,
                  accent = accent,
                  testTag = "slider_file_gain",
                ) { v -> onUpdateParams { it.copy(inputGain = v) } }
              }
              Box(modifier = Modifier.weight(1f)) {
                ParamSlider(
                  label = "Speed / Pitch",
                  valueText = "${"%.2f".format(p.fileSpeed)}x",
                  value = p.fileSpeed,
                  range = 0.5f..2.0f,
                  accent = accent,
                  testTag = "slider_file_speed",
                ) { v -> onUpdateParams { it.copy(fileSpeed = v) } }
              }
            }
          }

          ModuleType.AUDIO_OUT -> {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Button(
                onClick = { onUpdateParams { it.copy(muted = !it.muted) } },
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = if (p.muted) SignalMagenta.copy(alpha = 0.16f) else LabInset,
                    contentColor = if (p.muted) SignalMagenta else InkPrimary,
                  ),
                modifier = Modifier.height(48.dp).testTag("mute_output_button"),
              ) {
                Icon(
                  imageVector = if (p.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                  contentDescription = "Mute Toggle",
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(if (p.muted) "MUTED" else "LIVE", style = MaterialTheme.typography.labelMedium)
              }
              Box(modifier = Modifier.weight(1f)) {
                ParamSlider(
                  label = "Master Level",
                  valueText = "${(p.masterGain * 100).toInt()}%",
                  value = p.masterGain,
                  range = 0f..1.25f,
                  accent = accent,
                  testTag = "slider_master_gain",
                ) { v -> onUpdateParams { it.copy(masterGain = v) } }
              }
            }
          }

          ModuleType.AC_GENERATOR -> {
            WaveformSelector(p.waveform, accent) { w ->
              onUpdateParams { it.copy(waveform = w) }
            }
            LogParamSlider(
              label = "AC Frequency",
              currentVal = p.frequencyHz,
              minVal = 0.5f,
              maxVal = 5000f,
              valueText =
                if (p.frequencyHz >= 1000f) "${"%.2f".format(p.frequencyHz / 1000f)} kHz"
                else if (p.frequencyHz < 10f) "${"%.1f".format(p.frequencyHz)} Hz"
                else "${p.frequencyHz.toInt()} Hz",
              accent = accent,
              testTag = "slider_ac_freq",
            ) { f -> onUpdateParams { it.copy(frequencyHz = f) } }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Box(modifier = Modifier.weight(1f)) {
                ParamSlider(
                  label = "Amplitude (Vpp)",
                  valueText = "${"%.2f".format(p.level)} V",
                  value = p.level,
                  range = 0f..1.4f,
                  accent = accent,
                  testTag = "slider_ac_level",
                ) { v -> onUpdateParams { it.copy(level = v) } }
              }
              Box(modifier = Modifier.weight(1f)) {
                ParamSlider(
                  label = "DC Offset",
                  valueText = "${if (p.dcOffset >= 0) "+" else ""}${"%.2f".format(p.dcOffset)} V",
                  value = p.dcOffset,
                  range = -0.6f..0.6f,
                  accent = SignalAmber,
                  testTag = "slider_ac_offset",
                ) { v -> onUpdateParams { it.copy(dcOffset = v) } }
              }
            }
            if (p.waveform == WaveformType.SQUARE || p.waveform == WaveformType.PULSE) {
              ParamSlider(
                label = "Duty Cycle",
                valueText = "${(p.dutyCycle * 100).toInt()}%",
                value = p.dutyCycle,
                range = 0.1f..0.9f,
                accent = accent,
                testTag = "slider_ac_duty",
              ) { v -> onUpdateParams { it.copy(dutyCycle = v) } }
            }
          }

          ModuleType.RESISTOR -> {
            LogParamSlider(
              label = "Resistance",
              currentVal = p.resistanceOhms,
              minVal = 100f,
              maxVal = 50000f,
              valueText = formatOhms(p.resistanceOhms),
              accent = accent,
              testTag = "slider_resistor_ohms",
            ) { r -> onUpdateParams { it.copy(resistanceOhms = r) } }
          }

          ModuleType.CAPACITOR_NP -> {
            PassiveFilterModeSelector(
              selected = p.capMode,
              accent = accent,
              onSelect = { m -> onUpdateParams { it.copy(capMode = m) } },
            )
            LogParamSlider(
              label = "Capacitance (Non-Polarized)",
              currentVal = p.capacitanceUf,
              minVal = 0.005f,
              maxVal = 47f,
              valueText = formatCapacitance(p.capacitanceUf),
              accent = accent,
              testTag = "slider_cap_np_uf",
            ) { c -> onUpdateParams { it.copy(capacitanceUf = c) } }
            LogParamSlider(
              label = "Series R",
              currentVal = p.resistanceOhms,
              minVal = 100f,
              maxVal = 20000f,
              valueText = formatOhms(p.resistanceOhms),
              accent = accent,
              testTag = "slider_cap_np_r",
            ) { r -> onUpdateParams { it.copy(resistanceOhms = r) } }
          }

          ModuleType.CAPACITOR_POL -> {
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              PassiveFilterModeSelector(
                selected = p.capMode,
                accent = accent,
                onSelect = { m -> onUpdateParams { it.copy(capMode = m) } },
              )
              FilterChip(
                selected = p.capPolarityForward,
                onClick = { onUpdateParams { it.copy(capPolarityForward = !it.capPolarityForward) } },
                leadingIcon = {
                  Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = {
                  Text(
                    if (p.capPolarityForward) "+ → -" else "- → +",
                    style = MaterialTheme.typography.labelMedium,
                  )
                },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = SignalAmber.copy(alpha = 0.2f),
                    selectedLabelColor = SignalAmber,
                  ),
                modifier = Modifier.testTag("toggle_cap_polarity"),
              )
            }
            LogParamSlider(
              label = "Electrolytic Capacitance",
              currentVal = p.capacitanceUf,
              minVal = 0.47f,
              maxVal = 470f,
              valueText = formatCapacitance(p.capacitanceUf),
              accent = accent,
              testTag = "slider_cap_pol_uf",
            ) { c -> onUpdateParams { it.copy(capacitanceUf = c) } }
            LogParamSlider(
              label = "Series R",
              currentVal = p.resistanceOhms,
              minVal = 100f,
              maxVal = 20000f,
              valueText = formatOhms(p.resistanceOhms),
              accent = accent,
              testTag = "slider_cap_pol_r",
            ) { r -> onUpdateParams { it.copy(resistanceOhms = r) } }
          }

          ModuleType.INDUCTOR -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterChip(
                selected = p.inductorSeriesLpf,
                onClick = { onUpdateParams { it.copy(inductorSeriesLpf = true) } },
                label = { Text("Series Choke (LPF)", style = MaterialTheme.typography.labelMedium) },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = accent.copy(alpha = 0.2f),
                    selectedLabelColor = accent,
                  ),
              )
              FilterChip(
                selected = !p.inductorSeriesLpf,
                onClick = { onUpdateParams { it.copy(inductorSeriesLpf = false) } },
                label = { Text("Shunt Coil (HPF)", style = MaterialTheme.typography.labelMedium) },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = accent.copy(alpha = 0.2f),
                    selectedLabelColor = accent,
                  ),
              )
            }
            LogParamSlider(
              label = "Inductance",
              currentVal = p.inductanceMh,
              minVal = 1f,
              maxVal = 500f,
              valueText = "${p.inductanceMh.toInt()} mH",
              accent = accent,
              testTag = "slider_inductor_mh",
            ) { l -> onUpdateParams { it.copy(inductanceMh = l) } }
            LogParamSlider(
              label = "Load / DCR",
              currentVal = p.resistanceOhms,
              minVal = 50f,
              maxVal = 10000f,
              valueText = formatOhms(p.resistanceOhms),
              accent = accent,
              testTag = "slider_inductor_r",
            ) { r -> onUpdateParams { it.copy(resistanceOhms = r) } }
          }

          ModuleType.NPN_TRANSISTOR -> {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Box(modifier = Modifier.weight(1f)) {
                ParamSlider(
                  label = "Gain (β / hFE)",
                  valueText = "${p.transistorBeta.toInt()}",
                  value = p.transistorBeta,
                  range = 20f..300f,
                  accent = accent,
                  testTag = "slider_npn_beta",
                ) { v -> onUpdateParams { it.copy(transistorBeta = v) } }
              }
              Box(modifier = Modifier.weight(1f)) {
                ParamSlider(
                  label = "Base Bias (Vbe)",
                  valueText = "${"%.2f".format(p.baseBias)} V",
                  value = p.baseBias,
                  range = 0f..1.5f,
                  accent = SignalAmber,
                  testTag = "slider_npn_bias",
                ) { v -> onUpdateParams { it.copy(baseBias = v) } }
              }
            }
            ParamSlider(
              label = "Saturation Drive",
              valueText = "${"%.1f".format(p.driveGain)}x",
              value = p.driveGain,
              range = 0.4f..6.0f,
              accent = accent,
              testTag = "slider_npn_drive",
            ) { v -> onUpdateParams { it.copy(driveGain = v) } }
          }

          ModuleType.OSCILLATOR -> {
            WaveformSelector(p.waveform, accent) { w ->
              onUpdateParams { it.copy(waveform = w) }
            }
            LogParamSlider(
              label = "Pitch",
              currentVal = p.frequencyHz,
              minVal = 25f,
              maxVal = 2000f,
              valueText = if (p.frequencyHz >= 1000f) "${"%.2f".format(p.frequencyHz / 1000f)} kHz" else "${p.frequencyHz.toInt()} Hz",
              accent = accent,
              testTag = "slider_osc_freq",
            ) { f -> onUpdateParams { it.copy(frequencyHz = f) } }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Box(modifier = Modifier.weight(1f)) {
                ParamSlider(
                  label = "Level",
                  valueText = "${(p.level * 100).toInt()}%",
                  value = p.level,
                  range = 0f..1f,
                  accent = accent,
                  testTag = "slider_osc_level",
                ) { v -> onUpdateParams { it.copy(level = v) } }
              }
              Box(modifier = Modifier.weight(1f)) {
                ParamSlider(
                  label = "FM Depth",
                  valueText = "${(p.cvDepth * 100).toInt()}%",
                  value = p.cvDepth,
                  range = 0f..1f,
                  accent = SignalAmber,
                  testTag = "slider_osc_fm",
                ) { v -> onUpdateParams { it.copy(cvDepth = v) } }
              }
            }
          }

          ModuleType.LFO -> {
            WaveformSelector(p.waveform, accent) { w ->
              onUpdateParams { it.copy(waveform = w) }
            }
            ParamSlider(
              label = "LFO Rate",
              valueText = "${"%.2f".format(p.frequencyHz)} Hz",
              value = p.frequencyHz,
              range = 0.1f..20f,
              accent = accent,
              testTag = "slider_lfo_rate",
            ) { v -> onUpdateParams { it.copy(frequencyHz = v) } }
            ParamSlider(
              label = "Mod Depth",
              valueText = "${(p.level * 100).toInt()}%",
              value = p.level,
              range = 0f..1f,
              accent = accent,
              testTag = "slider_lfo_depth",
            ) { v -> onUpdateParams { it.copy(level = v) } }
          }

          ModuleType.ENVELOPE -> {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = if (p.gateHeld) SignalAmber else LabInset,
              border = BorderStroke(1.dp, SignalAmber),
              modifier =
                Modifier
                  .height(48.dp)
                  .fillMaxWidth()
                  .testTag("trigger_envelope_button")
                  .pointerInput(module.id) {
                    detectTapGestures(
                      onPress = {
                        onUpdateParams { it.copy(gateHeld = true) }
                        onTriggerEnvelope()
                        tryAwaitRelease()
                        onUpdateParams { it.copy(gateHeld = false) }
                      }
                    )
                  },
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 12.dp),
              ) {
                Icon(
                  Icons.Rounded.Bolt,
                  contentDescription = "Hold Gate",
                  tint = if (p.gateHeld) Color.White else SignalAmber,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  text = if (p.gateHeld) "GATE HELD" else "HOLD / TRIG GATE",
                  style = MaterialTheme.typography.labelLarge,
                  color = if (p.gateHeld) Color.White else SignalAmber,
                )
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Box(modifier = Modifier.weight(1f)) {
                ParamSlider(
                  label = "Attack",
                  valueText = "${(p.attackSec * 1000).toInt()} ms",
                  value = p.attackSec,
                  range = 0.005f..1.5f,
                  accent = accent,
                  testTag = "slider_env_attack",
                ) { v -> onUpdateParams { it.copy(attackSec = v) } }
              }
              Box(modifier = Modifier.weight(1f)) {
                ParamSlider(
                  label = "Decay",
                  valueText = "${(p.decaySec * 1000).toInt()} ms",
                  value = p.decaySec,
                  range = 0.01f..1.5f,
                  accent = accent,
                  testTag = "slider_env_decay",
                ) { v -> onUpdateParams { it.copy(decaySec = v) } }
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Box(modifier = Modifier.weight(1f)) {
                ParamSlider(
                  label = "Sustain",
                  valueText = "${(p.sustainLevel * 100).toInt()}%",
                  value = p.sustainLevel,
                  range = 0f..1f,
                  accent = accent,
                  testTag = "slider_env_sustain",
                ) { v -> onUpdateParams { it.copy(sustainLevel = v) } }
              }
              Box(modifier = Modifier.weight(1f)) {
                ParamSlider(
                  label = "Release",
                  valueText = "${(p.releaseSec * 1000).toInt()} ms",
                  value = p.releaseSec,
                  range = 0.01f..2.0f,
                  accent = accent,
                  testTag = "slider_env_release",
                ) { v -> onUpdateParams { it.copy(releaseSec = v) } }
              }
            }
          }

          ModuleType.FILTER -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterMode.entries.forEach { mode ->
                val selected = p.filterMode == mode
                FilterChip(
                  selected = selected,
                  onClick = { onUpdateParams { it.copy(filterMode = mode) } },
                  label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = accent.copy(alpha = 0.18f),
                      selectedLabelColor = accent,
                    ),
                  modifier = Modifier.testTag("filter_mode_${mode.name.lowercase()}"),
                )
              }
            }
            LogParamSlider(
              label = "Cutoff",
              currentVal = p.cutoffHz,
              minVal = 35f,
              maxVal = 12000f,
              valueText = if (p.cutoffHz >= 1000f) "${"%.2f".format(p.cutoffHz / 1000f)} kHz" else "${p.cutoffHz.toInt()} Hz",
              accent = accent,
              testTag = "slider_filter_cutoff",
            ) { f -> onUpdateParams { it.copy(cutoffHz = f) } }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Box(modifier = Modifier.weight(1f)) {
                ParamSlider(
                  label = "Resonance (Q)",
                  valueText = "%.1f".format(p.resonance),
                  value = p.resonance,
                  range = 0.5f..11.5f,
                  accent = accent,
                  testTag = "slider_filter_q",
                ) { v -> onUpdateParams { it.copy(resonance = v) } }
              }
              Box(modifier = Modifier.weight(1f)) {
                ParamSlider(
                  label = "CV Sweep",
                  valueText = "${(p.cvDepth * 100).toInt()}%",
                  value = p.cvDepth,
                  range = 0f..1.2f,
                  accent = SignalAmber,
                  testTag = "slider_filter_cv",
                ) { v -> onUpdateParams { it.copy(cvDepth = v) } }
              }
            }
          }

          ModuleType.BASS -> {
            ParamSlider(
              label = "Bass Boost / Cut",
              valueText = "${if (p.eqGainDb >= 0) "+" else ""}${"%.1f".format(p.eqGainDb)} dB",
              value = p.eqGainDb,
              range = -18f..18f,
              accent = accent,
              testTag = "slider_bass_gain",
            ) { v -> onUpdateParams { it.copy(eqGainDb = v) } }
            ParamSlider(
              label = "Low Shelf Freq",
              valueText = "${p.eqFreqHz.toInt()} Hz",
              value = p.eqFreqHz,
              range = 40f..240f,
              accent = accent,
              testTag = "slider_bass_freq",
            ) { v -> onUpdateParams { it.copy(eqFreqHz = v) } }
          }

          ModuleType.TREBLE -> {
            ParamSlider(
              label = "Treble Boost / Cut",
              valueText = "${if (p.eqGainDb >= 0) "+" else ""}${"%.1f".format(p.eqGainDb)} dB",
              value = p.eqGainDb,
              range = -18f..18f,
              accent = accent,
              testTag = "slider_treble_gain",
            ) { v -> onUpdateParams { it.copy(eqGainDb = v) } }
            ParamSlider(
              label = "High Shelf Freq",
              valueText = "${p.eqFreqHz.toInt()} Hz",
              value = p.eqFreqHz,
              range = 1500f..10000f,
              accent = accent,
              testTag = "slider_treble_freq",
            ) { v -> onUpdateParams { it.copy(eqFreqHz = v) } }
          }

          ModuleType.MIXER -> {
            ParamSlider(
              label = "Channel A Gain",
              valueText = "${(p.gainA * 100).toInt()}%",
              value = p.gainA,
              range = 0f..1.5f,
              accent = accent,
              testTag = "slider_mix_a",
            ) { v -> onUpdateParams { it.copy(gainA = v) } }
            ParamSlider(
              label = "Channel B Gain",
              valueText = "${(p.gainB * 100).toInt()}%",
              value = p.gainB,
              range = 0f..1.5f,
              accent = accent,
              testTag = "slider_mix_b",
            ) { v -> onUpdateParams { it.copy(gainB = v) } }
          }

          ModuleType.DELAY -> {
            ParamSlider(
              label = "Delay Time",
              valueText = "${p.delayMs.toInt()} ms",
              value = p.delayMs,
              range = 20f..800f,
              accent = accent,
              testTag = "slider_delay_ms",
            ) { v -> onUpdateParams { it.copy(delayMs = v) } }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Box(modifier = Modifier.weight(1f)) {
                ParamSlider(
                  label = "Feedback",
                  valueText = "${(p.delayFeedback * 100).toInt()}%",
                  value = p.delayFeedback,
                  range = 0f..0.85f,
                  accent = accent,
                  testTag = "slider_delay_fb",
                ) { v -> onUpdateParams { it.copy(delayFeedback = v) } }
              }
              Box(modifier = Modifier.weight(1f)) {
                ParamSlider(
                  label = "Mix",
                  valueText = "${(p.delayMix * 100).toInt()}%",
                  value = p.delayMix,
                  range = 0f..1f,
                  accent = accent,
                  testTag = "slider_delay_mix",
                ) { v -> onUpdateParams { it.copy(delayMix = v) } }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AudioFileControlRow(
  fileName: String,
  durationSec: Float,
  decoding: Boolean,
  fileLoop: Boolean,
  accent: Color,
  onPickFile: () -> Unit,
  onRestart: () -> Unit,
  onToggleLoop: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    modifier =
      Modifier
        .fillMaxWidth()
        .neuInset(cornerRadius = 10.dp, fillColor = LabInset)
        .padding(horizontal = 8.dp, vertical = 6.dp),
  ) {
    Button(
      onClick = onPickFile,
      enabled = !decoding,
      colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
      shape = RoundedCornerShape(8.dp),
      modifier = Modifier.height(40.dp).testTag("pick_audio_file_button"),
    ) {
      Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(4.dp))
      Text(
        text = if (decoding) "Loading..." else if (fileName.isBlank()) "Load MP3/WAV" else "Change",
        style = MaterialTheme.typography.labelMedium,
      )
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = fileName.ifBlank { "No file loaded" },
        style = MaterialTheme.typography.labelMedium,
        color = InkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (durationSec > 0f) {
        Text(
          text = "${"%.1f".format(durationSec)}s • ${if (fileLoop) "Loop ON" else "1-Shot"}",
          style = MaterialTheme.typography.labelSmall,
          color = InkSecondary,
        )
      }
    }
    IconButton(onClick = onRestart, modifier = Modifier.size(40.dp)) {
      Icon(Icons.Rounded.Replay, contentDescription = "Restart Audio File", tint = InkPrimary)
    }
    FilterChip(
      selected = fileLoop,
      onClick = onToggleLoop,
      label = { Text("Loop", style = MaterialTheme.typography.labelSmall) },
    )
  }
}

@Composable
private fun PassiveFilterModeSelector(
  selected: PassiveFilterMode,
  accent: Color,
  onSelect: (PassiveFilterMode) -> Unit,
) {
  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    PassiveFilterMode.entries.forEach { m ->
      FilterChip(
        selected = selected == m,
        onClick = { onSelect(m) },
        label = { Text(m.label, style = MaterialTheme.typography.labelMedium) },
        colors =
          FilterChipDefaults.filterChipColors(
            selectedContainerColor = accent.copy(alpha = 0.18f),
            selectedLabelColor = accent,
          ),
      )
    }
  }
}

@Composable
private fun WaveformSelector(
  selected: WaveformType,
  accent: Color,
  onSelect: (WaveformType) -> Unit,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    modifier = Modifier.horizontalScroll(rememberScrollState()),
  ) {
    WaveformType.entries.forEach { wf ->
      FilterChip(
        selected = selected == wf,
        onClick = { onSelect(wf) },
        label = { Text(wf.label, style = MaterialTheme.typography.labelMedium) },
        colors =
          FilterChipDefaults.filterChipColors(
            selectedContainerColor = accent.copy(alpha = 0.18f),
            selectedLabelColor = accent,
          ),
        modifier = Modifier.testTag("wave_${wf.name.lowercase()}"),
      )
    }
  }
}

@Composable
private fun LogParamSlider(
  label: String,
  currentVal: Float,
  minVal: Float,
  maxVal: Float,
  valueText: String,
  accent: Color,
  testTag: String,
  onValueChange: (Float) -> Unit,
) {
  val norm = (ln(currentVal.coerceIn(minVal, maxVal) / minVal) / ln(maxVal / minVal)).coerceIn(0f, 1f)
  ParamSlider(
    label = label,
    valueText = valueText,
    value = norm,
    range = 0f..1f,
    accent = accent,
    testTag = testTag,
  ) { t ->
    val mapped = minVal * (maxVal / minVal).pow(t)
    onValueChange(mapped)
  }
}

@Composable
private fun ParamSlider(
  label: String,
  valueText: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  accent: Color,
  testTag: String,
  onValueChange: (Float) -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(label, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
      Text(valueText, style = MaterialTheme.typography.labelMedium, color = accent)
    }
    Slider(
      value = value.coerceIn(range.start, range.endInclusive),
      onValueChange = onValueChange,
      valueRange = range,
      colors =
        SliderDefaults.colors(
          thumbColor = accent,
          activeTrackColor = accent,
          inactiveTrackColor = LabSurfaceBorder,
        ),
      modifier = Modifier.height(32.dp).testTag(testTag),
    )
  }
}
