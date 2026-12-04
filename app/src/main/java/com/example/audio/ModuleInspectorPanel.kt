package com.example.audio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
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
import com.example.ui.theme.LabSurfaceBorder
import com.example.ui.theme.LabSurfaceElevated
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalMagenta
import com.example.ui.theme.neuGlass
import com.example.ui.theme.neuInset
import com.example.ui.theme.neuRaised
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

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
        .neuRaised(cornerRadius = 18.dp, elevation = 5.dp, surfaceColor = LabSurfaceElevated)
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
      IconButton(
        onClick = onDisconnect,
        modifier =
          Modifier
            .size(48.dp)
            .neuInset(cornerRadius = 12.dp, fillColor = SignalMagenta.copy(alpha = 0.14f))
            .testTag("disconnect_wire_button"),
      ) {
        Icon(Icons.Rounded.LinkOff, contentDescription = "Cut Wire", tint = SignalMagenta)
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
  canDeleteModule: Boolean,
  micPermissionGranted: Boolean,
  decodingFile: Boolean,
  onRequestMicPermission: () -> Unit,
  onPickAudioFile: () -> Unit,
  onLoadBuiltInSample: (String) -> Unit = {},
  onRestartAudioFile: () -> Unit,
  onExportAudio: () -> Unit = {},
  onUpdateParams: ((ModuleParams) -> ModuleParams) -> Unit,
  onSetMixerChannels: (Int) -> Unit = {},
  onOpenCustomAmpMaker: () -> Unit = {},
  onTriggerEnvelope: () -> Unit,
  onDeleteModule: () -> Unit,
  onDuplicateModule: () -> Unit = {},
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
  telemetry: AudioTelemetry = AudioTelemetry(),
  onToggleFilePlaying: (Boolean) -> Unit = {},
  onSeekAudioFile: (Float) -> Unit = {},
) {
  val accent = CircuitGeometry.accentColorFor(module)
  val surface = CircuitGeometry.cardSurfaceColorFor(module, selected = true)
  val isGlass = CircuitGeometry.isGlassModule(module.type)
  val p = module.params
  var expanded by remember(module.id) { mutableStateOf(false) }

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .then(
          if (isGlass) {
            Modifier.neuGlass(cornerRadius = 20.dp, elevation = 6.dp, tintColor = accent, selected = true)
          } else {
            Modifier.neuRaised(cornerRadius = 20.dp, elevation = 5.dp, surfaceColor = surface)
          }
        )
        .border(1.dp, accent.copy(alpha = 0.48f), RoundedCornerShape(20.dp)),
  ) {
    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
      // Inspector Header with matching Component Glyph, Expand, Duplicate, Delete, Close
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        ComponentBadgeGlyph(type = module.type, accent = accent)
        Spacer(Modifier.width(8.dp))
        Text(
          text = module.displayTitle().uppercase(),
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = InkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        IconButton(
          onClick = { expanded = !expanded },
          modifier = Modifier.size(48.dp).testTag("toggle_inspector_expand"),
        ) {
          Icon(
            imageVector = if (expanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
            contentDescription = if (expanded) "Collapse Inspector" else "Expand Inspector",
            tint = InkSecondary,
          )
        }
        if (!module.type.isSingleton) {
          IconButton(
            onClick = onDuplicateModule,
            modifier = Modifier.size(48.dp).testTag("duplicate_module_button"),
          ) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate Part", tint = accent)
          }
        }
        if (canDeleteModule) {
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
      val collapsedMaxDp =
        if (module.type == ModuleType.AUDIO_IN || module.type == ModuleType.AUDIO_FILE) 256.dp
        else 210.dp
      Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(max = if (expanded) 390.dp else collapsedMaxDp)
            .verticalScroll(rememberScrollState()),
      ) {
        when (module.type) {
          ModuleType.AMPLIFIER_MACHINE,
          ModuleType.CLASS_A_AMP,
          ModuleType.CLASS_D_AMP,
          ModuleType.FUZZ_AMP,
          ModuleType.BRIDGE_AMP,
          ModuleType.OPAMP,
          ModuleType.CUSTOM_AMP ->
            AmplifierInspectorSection(
              type = module.type,
              p = p,
              accent = accent,
              onUpdateParams = onUpdateParams,
              onOpenCustomAmpMaker = onOpenCustomAmpMaker,
            )

          ModuleType.WOOFER,
          ModuleType.SUBWOOFER,
          ModuleType.STUDIO_MONITOR,
          ModuleType.TWEETER_RIBBON,
          ModuleType.VISUALIZER ->
            SpeakerAndVisualizerInspectorSection(
              type = module.type,
              p = p,
              accent = accent,
              onUpdateParams = onUpdateParams,
            )

          ModuleType.PITCH_SHIFTER,
          ModuleType.SIGNAL_SPLITTER ->
            PitchAndSplitterInspectorSection(
              type = module.type,
              p = p,
              accent = accent,
              onUpdateParams = onUpdateParams,
            )

          ModuleType.PREAMP,
          ModuleType.POTENTIOMETER,
          ModuleType.DIODE_CLIPPER,
          ModuleType.ZENER_DIODE,
          ModuleType.LED_DIODE,
          ModuleType.SWITCH_SPDT,
          ModuleType.TRANSFORMER,
          ModuleType.SPEAKER_CAB,
          ModuleType.RESISTOR,
          ModuleType.CAPACITOR_NP,
          ModuleType.CAPACITOR_POL,
          ModuleType.INDUCTOR,
          ModuleType.NPN_TRANSISTOR ->
            AnalogAndPassiveInspectorSection(
              type = module.type,
              p = p,
              accent = accent,
              onUpdateParams = onUpdateParams,
            )

          ModuleType.AUDIO_IN,
          ModuleType.AUDIO_FILE,
          ModuleType.AUDIO_OUT,
          ModuleType.AC_GENERATOR ->
            SourceIoInspectorSection(
              moduleId = module.id,
              type = module.type,
              p = p,
              accent = accent,
              micPermissionGranted = micPermissionGranted,
              decodingFile = decodingFile,
              telemetry = telemetry,
              onRequestMicPermission = onRequestMicPermission,
              onPickAudioFile = onPickAudioFile,
              onLoadBuiltInSample = onLoadBuiltInSample,
              onRestartAudioFile = onRestartAudioFile,
              onToggleFilePlaying = onToggleFilePlaying,
              onSeekAudioFile = onSeekAudioFile,
              onExportAudio = onExportAudio,
              onUpdateParams = onUpdateParams,
            )

          ModuleType.KICK_DRUM,
          ModuleType.OSCILLATOR,
          ModuleType.LFO,
          ModuleType.ENVELOPE,
          ModuleType.FILTER,
          ModuleType.BASS,
          ModuleType.TREBLE,
          ModuleType.VOLUME_CONTROL,
          ModuleType.MIXER,
          ModuleType.REVERB,
          ModuleType.DELAY,
          ModuleType.BITCRUSHER,
          ModuleType.NOISE_GATE,
          ModuleType.COMPRESSOR,
          ModuleType.CHORUS_PHASER,
          ModuleType.GRAPHIC_EQ,
          ModuleType.LIMITER,
          ModuleType.TREMOLO,
          ModuleType.STEREO_DIVIDER,
          ModuleType.SMOOTHER,
          ModuleType.HARMONIC_EXCITER,
          ModuleType.SHIMMER_VERB ->
            SynthAndEffectInspectorSection(
              module = module,
              p = p,
              accent = accent,
              telemetry = telemetry,
              onUpdateParams = onUpdateParams,
              onSetMixerChannels = onSetMixerChannels,
              onTriggerEnvelope = onTriggerEnvelope,
            )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AmplifierInspectorSection(
  type: ModuleType,
  p: ModuleParams,
  accent: Color,
  onUpdateParams: ((ModuleParams) -> ModuleParams) -> Unit,
  onOpenCustomAmpMaker: () -> Unit,
) {
  when (type) {
    ModuleType.AMPLIFIER_MACHINE -> {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        val isZeroPass =
          p.ampVoicing == AmpVoicing.STUDIO &&
            p.ampPitchSemitones == 0f &&
            abs(p.ampSpeed - 1f) < 0.01f &&
            p.ampBassDb == 0f &&
            p.ampMidDb == 0f &&
            p.ampTrebleDb == 0f &&
            abs(p.driveGain - 1f) < 0.02f &&
            abs(p.ampCh1Gain - 1f) < 0.02f &&
            abs(p.ampMasterVol - 1f) < 0.02f &&
            p.reverbMix == 0f
        FilterChip(
          selected = isZeroPass,
          onClick = {
            onUpdateParams {
              it.copy(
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
            }
          },
          leadingIcon = { Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(15.dp)) },
          label = { Text("0% Pass (Unity)", style = MaterialTheme.typography.labelSmall) },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = SignalEmerald.copy(alpha = 0.20f),
              selectedLabelColor = SignalEmerald,
            ),
          modifier = Modifier.testTag("amp_zero_pass_chip"),
        )
        AmpVoicing.entries.forEach { v ->
          FilterChip(
            selected = p.ampVoicing == v,
            onClick = { onUpdateParams { it.copy(ampVoicing = v) } },
            label = { Text(v.label, style = MaterialTheme.typography.labelSmall) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = accent.copy(alpha = 0.20f),
                selectedLabelColor = accent,
              ),
          )
        }
        FilterChip(
          selected = p.ampPitchSemitones == 0f && p.ampSpeed == 1f,
          onClick = { onUpdateParams { it.copy(ampPitchSemitones = 0f, ampSpeed = 1f) } },
          leadingIcon = { Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(15.dp)) },
          label = { Text("Pitch/Spd", style = MaterialTheme.typography.labelSmall) },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = accent.copy(alpha = 0.16f),
              selectedLabelColor = accent,
            ),
        )
        FilterChip(
          selected = p.ampBassDb == 0f && p.ampMidDb == 0f && p.ampTrebleDb == 0f,
          onClick = { onUpdateParams { it.copy(ampBassDb = 0f, ampMidDb = 0f, ampTrebleDb = 0f) } },
          label = { Text("Flat EQ", style = MaterialTheme.typography.labelSmall) },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = accent.copy(alpha = 0.16f),
              selectedLabelColor = accent,
            ),
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          val st = p.ampPitchSemitones.roundToInt()
          ParamSlider(
            label = "Pitch",
            valueText = if (st > 0) "+$st st" else "$st st",
            value = p.ampPitchSemitones,
            range = -12f..12f,
            accent = accent,
            testTag = "slider_amp_pitch",
          ) { v -> onUpdateParams { it.copy(ampPitchSemitones = v.roundToInt().toFloat()) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Speed",
            valueText = "${"%.2f".format(p.ampSpeed)}x",
            value = p.ampSpeed,
            range = 0.5f..2.0f,
            accent = accent,
            testTag = "slider_amp_speed",
          ) { v -> onUpdateParams { it.copy(ampSpeed = v) } }
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Bass",
            valueText = "${if (p.ampBassDb >= 0) "+" else ""}${"%.1f".format(p.ampBassDb)} dB",
            value = p.ampBassDb,
            range = -18f..18f,
            accent = accent,
            testTag = "slider_amp_bass",
          ) { v -> onUpdateParams { it.copy(ampBassDb = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Mid",
            valueText = "${if (p.ampMidDb >= 0) "+" else ""}${"%.1f".format(p.ampMidDb)} dB",
            value = p.ampMidDb,
            range = -12f..12f,
            accent = accent,
            testTag = "slider_amp_mid",
          ) { v -> onUpdateParams { it.copy(ampMidDb = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Treble",
            valueText = "${if (p.ampTrebleDb >= 0) "+" else ""}${"%.1f".format(p.ampTrebleDb)} dB",
            value = p.ampTrebleDb,
            range = -18f..18f,
            accent = accent,
            testTag = "slider_amp_treble",
          ) { v -> onUpdateParams { it.copy(ampTrebleDb = v) } }
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Tube Drive",
            valueText = "${"%.1f".format(p.driveGain)}x",
            value = p.driveGain,
            range = 0.4f..4.5f,
            accent = accent,
            testTag = "slider_amp_drive",
          ) { v -> onUpdateParams { it.copy(driveGain = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Master Vol",
            valueText = "${(p.ampMasterVol * 100).toInt()}%",
            value = p.ampMasterVol,
            range = 0f..1.3f,
            accent = accent,
            testTag = "slider_amp_master",
          ) { v -> onUpdateParams { it.copy(ampMasterVol = v) } }
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Ch 1",
            valueText = "${(p.ampCh1Gain * 100).toInt()}%",
            value = p.ampCh1Gain,
            range = 0f..1.4f,
            accent = accent,
            testTag = "slider_amp_ch1",
          ) { v -> onUpdateParams { it.copy(ampCh1Gain = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Ch 2",
            valueText = "${(p.ampCh2Gain * 100).toInt()}%",
            value = p.ampCh2Gain,
            range = 0f..1.4f,
            accent = accent,
            testTag = "slider_amp_ch2",
          ) { v -> onUpdateParams { it.copy(ampCh2Gain = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Aux",
            valueText = "${(p.ampAuxGain * 100).toInt()}%",
            value = p.ampAuxGain,
            range = 0f..1.4f,
            accent = accent,
            testTag = "slider_amp_aux",
          ) { v -> onUpdateParams { it.copy(ampAuxGain = v) } }
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Reverb Mix",
            valueText = "${(p.reverbMix * 100).toInt()}%",
            value = p.reverbMix,
            range = 0f..1f,
            accent = accent,
            testTag = "slider_amp_reverb_mix",
          ) { v -> onUpdateParams { it.copy(reverbMix = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Room Size",
            valueText = "${(p.reverbSize * 100).toInt()}%",
            value = p.reverbSize,
            range = 0f..1f,
            accent = accent,
            testTag = "slider_amp_reverb_size",
          ) { v -> onUpdateParams { it.copy(reverbSize = v) } }
        }
      }
    }

    ModuleType.CLASS_A_AMP -> {
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Triode Gain",
            valueText = "${"%.1f".format(p.preampGain)}x",
            value = p.preampGain,
            range = 0.5f..8f,
            accent = accent,
            testTag = "slider_cla_gain",
          ) { v -> onUpdateParams { it.copy(preampGain = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Tube Sag",
            valueText = "${(p.classASag * 100).toInt()}%",
            value = p.classASag,
            range = 0f..1.2f,
            accent = accent,
            testTag = "slider_cla_sag",
          ) { v -> onUpdateParams { it.copy(classASag = v) } }
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Bass",
            valueText = "${p.ampBassDb.toInt()} dB",
            value = p.ampBassDb,
            range = -16f..16f,
            accent = accent,
            testTag = "slider_cla_bass",
          ) { v -> onUpdateParams { it.copy(ampBassDb = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Treble",
            valueText = "${p.ampTrebleDb.toInt()} dB",
            value = p.ampTrebleDb,
            range = -16f..16f,
            accent = accent,
            testTag = "slider_cla_treble",
          ) { v -> onUpdateParams { it.copy(ampTrebleDb = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Master",
            valueText = "${(p.ampMasterVol * 100).toInt()}%",
            value = p.ampMasterVol,
            range = 0f..1.3f,
            accent = accent,
            testTag = "slider_cla_master",
          ) { v -> onUpdateParams { it.copy(ampMasterVol = v) } }
        }
      }
    }

    ModuleType.CLASS_D_AMP -> {
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "In A",
            valueText = "${(p.ampCh1Gain * 100).toInt()}%",
            value = p.ampCh1Gain,
            range = 0f..1.4f,
            accent = accent,
            testTag = "slider_cld_ina",
          ) { v -> onUpdateParams { it.copy(ampCh1Gain = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "In B",
            valueText = "${(p.ampCh2Gain * 100).toInt()}%",
            value = p.ampCh2Gain,
            range = 0f..1.4f,
            accent = accent,
            testTag = "slider_cld_inb",
          ) { v -> onUpdateParams { it.copy(ampCh2Gain = v) } }
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Bass",
            valueText = "${p.ampBassDb.toInt()} dB",
            value = p.ampBassDb,
            range = -16f..16f,
            accent = accent,
            testTag = "slider_cld_bass",
          ) { v -> onUpdateParams { it.copy(ampBassDb = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Treble",
            valueText = "${p.ampTrebleDb.toInt()} dB",
            value = p.ampTrebleDb,
            range = -16f..16f,
            accent = accent,
            testTag = "slider_cld_treble",
          ) { v -> onUpdateParams { it.copy(ampTrebleDb = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Power",
            valueText = "${(p.ampMasterVol * 100).toInt()}%",
            value = p.ampMasterVol,
            range = 0f..1.4f,
            accent = accent,
            testTag = "slider_cld_master",
          ) { v -> onUpdateParams { it.copy(ampMasterVol = v) } }
        }
      }
    }

    ModuleType.FUZZ_AMP -> {
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Fuzz Drive",
            valueText = "${"%.1f".format(p.driveGain)}x",
            value = p.driveGain,
            range = 0.8f..10f,
            accent = accent,
            testTag = "slider_fuzz_drive",
          ) { v -> onUpdateParams { it.copy(driveGain = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Bite",
            valueText = "${(p.fuzzBite * 100).toInt()}%",
            value = p.fuzzBite,
            range = 0f..1f,
            accent = accent,
            testTag = "slider_fuzz_bite",
          ) { v -> onUpdateParams { it.copy(fuzzBite = v) } }
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Bass",
            valueText = "${p.ampBassDb.toInt()} dB",
            value = p.ampBassDb,
            range = -14f..14f,
            accent = accent,
            testTag = "slider_fuzz_bass",
          ) { v -> onUpdateParams { it.copy(ampBassDb = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Master",
            valueText = "${(p.ampMasterVol * 100).toInt()}%",
            value = p.ampMasterVol,
            range = 0f..1.2f,
            accent = accent,
            testTag = "slider_fuzz_master",
          ) { v -> onUpdateParams { it.copy(ampMasterVol = v) } }
        }
      }
    }

    ModuleType.BRIDGE_AMP -> {
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "BTL Gain",
            valueText = "${"%.1f".format(p.preampGain)}x",
            value = p.preampGain,
            range = 0.5f..8f,
            accent = accent,
            testTag = "slider_btl_gain",
          ) { v -> onUpdateParams { it.copy(preampGain = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Master",
            valueText = "${(p.ampMasterVol * 100).toInt()}%",
            value = p.ampMasterVol,
            range = 0f..1.3f,
            accent = accent,
            testTag = "slider_btl_master",
          ) { v -> onUpdateParams { it.copy(ampMasterVol = v) } }
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Bass",
            valueText = "${p.ampBassDb.toInt()} dB",
            value = p.ampBassDb,
            range = -16f..16f,
            accent = accent,
            testTag = "slider_btl_bass",
          ) { v -> onUpdateParams { it.copy(ampBassDb = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Treble",
            valueText = "${p.ampTrebleDb.toInt()} dB",
            value = p.ampTrebleDb,
            range = -16f..16f,
            accent = accent,
            testTag = "slider_btl_treble",
          ) { v -> onUpdateParams { it.copy(ampTrebleDb = v) } }
        }
      }
    }

    ModuleType.CUSTOM_AMP -> {
      val def = p.customAmpDef
      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text =
            if (def != null) "${def.internalModules.size} internal stages • ${def.inputCount}→${def.outputCount}"
            else "SubCircuit IC",
          style = MaterialTheme.typography.labelSmall,
          color = InkSecondary,
        )
        FilterChip(
          selected = false,
          onClick = onOpenCustomAmpMaker,
          leadingIcon = { Icon(Icons.Rounded.Memory, contentDescription = null, modifier = Modifier.size(15.dp)) },
          label = { Text("Amp Maker", style = MaterialTheme.typography.labelSmall) },
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          val st = p.ampPitchSemitones.roundToInt()
          ParamSlider(
            label = "Pitch",
            valueText = if (st > 0) "+$st st" else "$st st",
            value = p.ampPitchSemitones,
            range = -12f..12f,
            accent = accent,
            testTag = "slider_sub_pitch",
          ) { v -> onUpdateParams { it.copy(ampPitchSemitones = v.roundToInt().toFloat()) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Drive",
            valueText = "${"%.1f".format(p.driveGain)}x",
            value = p.driveGain,
            range = 0.3f..4.5f,
            accent = accent,
            testTag = "slider_sub_drive",
          ) { v -> onUpdateParams { it.copy(driveGain = v) } }
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Bass",
            valueText = "${p.ampBassDb.toInt()} dB",
            value = p.ampBassDb,
            range = -16f..16f,
            accent = accent,
            testTag = "slider_sub_bass",
          ) { v -> onUpdateParams { it.copy(ampBassDb = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Treble",
            valueText = "${p.ampTrebleDb.toInt()} dB",
            value = p.ampTrebleDb,
            range = -16f..16f,
            accent = accent,
            testTag = "slider_sub_treble",
          ) { v -> onUpdateParams { it.copy(ampTrebleDb = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Out",
            valueText = "${(p.ampMasterVol * 100).toInt()}%",
            value = p.ampMasterVol,
            range = 0f..1.4f,
            accent = accent,
            testTag = "slider_sub_master",
          ) { v -> onUpdateParams { it.copy(ampMasterVol = v) } }
        }
      }
    }

    ModuleType.OPAMP -> {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
          selected = !p.opAmpInverting,
          onClick = { onUpdateParams { it.copy(opAmpInverting = false) } },
          label = { Text("Non-Inverting", style = MaterialTheme.typography.labelSmall) },
        )
        FilterChip(
          selected = p.opAmpInverting,
          onClick = { onUpdateParams { it.copy(opAmpInverting = true) } },
          label = { Text("Inverting (-)", style = MaterialTheme.typography.labelSmall) },
        )
      }
      ParamSlider(
        label = "Op-Amp Gain",
        valueText = "${"%.1f".format(p.preampGain)}x",
        value = p.preampGain,
        range = 0.25f..12f,
        accent = accent,
        testTag = "slider_opamp_gain",
      ) { v -> onUpdateParams { it.copy(preampGain = v) } }
    }

    else -> Unit
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpeakerAndVisualizerInspectorSection(
  type: ModuleType,
  p: ModuleParams,
  accent: Color,
  onUpdateParams: ((ModuleParams) -> ModuleParams) -> Unit,
) {
  when (type) {
    ModuleType.WOOFER, ModuleType.SUBWOOFER -> {
      val sizes = if (type == ModuleType.SUBWOOFER) listOf(15, 18, 21) else listOf(10, 12, 15)
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        sizes.forEach { inch ->
          FilterChip(
            selected = p.wooferInches == inch,
            onClick = { onUpdateParams { it.copy(wooferInches = inch) } },
            label = { Text("$inch\" Driver", style = MaterialTheme.typography.labelSmall) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = accent.copy(alpha = 0.18f),
                selectedLabelColor = accent,
              ),
          )
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          if (type == ModuleType.SUBWOOFER) {
            ParamSlider(
              label = "Sub Tuning",
              valueText = "${p.subTuningHz.toInt()} Hz",
              value = p.subTuningHz,
              range = 26f..80f,
              accent = accent,
              testTag = "slider_sub_tuning",
            ) { v -> onUpdateParams { it.copy(subTuningHz = v) } }
          } else {
            ParamSlider(
              label = "Cone LPF",
              valueText = "${p.cabBrightness.toInt()} Hz",
              value = p.cabBrightness,
              range = 450f..5500f,
              accent = accent,
              testTag = "slider_woofer_cutoff",
            ) { v -> onUpdateParams { it.copy(cabBrightness = v) } }
          }
        }
        Box(modifier = Modifier.weight(1f)) {
          if (type == ModuleType.SUBWOOFER) {
            ParamSlider(
              label = "Sub LPF",
              valueText = "${p.cabBrightness.toInt()} Hz",
              value = p.cabBrightness,
              range = 55f..240f,
              accent = accent,
              testTag = "slider_sub_lpf",
            ) { v -> onUpdateParams { it.copy(cabBrightness = v) } }
          } else {
            ParamSlider(
              label = "Suspension Damp",
              valueText = "${(p.wooferDamping * 100).toInt()}%",
              value = p.wooferDamping,
              range = 0.1f..1.0f,
              accent = accent,
              testTag = "slider_woofer_damping",
            ) { v -> onUpdateParams { it.copy(wooferDamping = v) } }
          }
        }
      }
    }

    ModuleType.VISUALIZER -> {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        VisualizerStyle.entries.forEach { style ->
          FilterChip(
            selected = p.visualizerStyle == style,
            onClick = { onUpdateParams { it.copy(visualizerStyle = style) } },
            label = { Text(style.label, style = MaterialTheme.typography.labelSmall) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = accent.copy(alpha = 0.18f),
                selectedLabelColor = accent,
              ),
            modifier = Modifier.testTag("vis_style_${style.name.lowercase()}"),
          )
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Beat Sensitivity",
            valueText = "${"%.1f".format(p.visualizerSensitivity)}x",
            value = p.visualizerSensitivity,
            range = 0.4f..3.0f,
            accent = accent,
            testTag = "slider_vis_sens",
          ) { v -> onUpdateParams { it.copy(visualizerSensitivity = v) } }
        }
        Box(modifier = Modifier.weight(0.7f)) {
          FilterChip(
            selected = p.visualizerPeakHold,
            onClick = { onUpdateParams { it.copy(visualizerPeakHold = !it.visualizerPeakHold) } },
            label = { Text("Peak Hold", style = MaterialTheme.typography.labelSmall) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = SignalAmber.copy(alpha = 0.2f),
                selectedLabelColor = SignalAmber,
              ),
          )
        }
      }
      if (p.visualizerStyle == VisualizerStyle.LED_5_VERT || p.visualizerStyle == VisualizerStyle.LED_HORIZ) {
        val ledCount = p.visualizerLedCount.coerceIn(3, 30)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          IconButton(
            onClick = { onUpdateParams { it.copy(visualizerLedCount = (ledCount - 1).coerceIn(3, 30)) } },
            enabled = ledCount > 3,
            modifier = Modifier.size(48.dp).testTag("vis_led_minus"),
          ) {
            Icon(Icons.Rounded.Remove, contentDescription = "Fewer LEDs", tint = accent)
          }
          Box(modifier = Modifier.weight(1f)) {
            ParamSlider(
              label = "LED Count (Max 30)",
              valueText = "$ledCount LEDs",
              value = ledCount.toFloat(),
              range = 3f..30f,
              accent = accent,
              testTag = "slider_vis_led_count",
            ) { v -> onUpdateParams { it.copy(visualizerLedCount = v.roundToInt().coerceIn(3, 30)) } }
          }
          IconButton(
            onClick = { onUpdateParams { it.copy(visualizerLedCount = (ledCount + 1).coerceIn(3, 30)) } },
            enabled = ledCount < 30,
            modifier = Modifier.size(48.dp).testTag("vis_led_plus"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = "More LEDs", tint = accent)
          }
        }
      }
    }

    ModuleType.STUDIO_MONITOR -> {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        FilterChip(
          selected = abs(p.monitorTweeterDb) < 0.05f && abs(p.monitorSubDb) < 0.05f,
          onClick = { onUpdateParams { it.copy(monitorTweeterDb = 0f, monitorSubDb = 0f) } },
          label = { Text("0 dB Flat Reference", style = MaterialTheme.typography.labelSmall) },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = SignalEmerald.copy(alpha = 0.20f),
              selectedLabelColor = SignalEmerald,
            ),
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "AMT Tweeter Trim",
            valueText = "${if (p.monitorTweeterDb >= 0) "+" else ""}${"%.1f".format(p.monitorTweeterDb)} dB",
            value = p.monitorTweeterDb,
            range = -12f..12f,
            accent = SignalAmber,
            testTag = "slider_monitor_tweeter",
          ) { v -> onUpdateParams { it.copy(monitorTweeterDb = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Sub / LF Trim",
            valueText = "${if (p.monitorSubDb >= 0) "+" else ""}${"%.1f".format(p.monitorSubDb)} dB",
            value = p.monitorSubDb,
            range = -12f..12f,
            accent = accent,
            testTag = "slider_monitor_sub",
          ) { v -> onUpdateParams { it.copy(monitorSubDb = v) } }
        }
      }
    }

    ModuleType.TWEETER_RIBBON -> {
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          LogParamSlider(
            label = "Ribbon Crossover HPF",
            currentVal = p.cabResonanceHz.coerceIn(900f, 6000f),
            minVal = 900f,
            maxVal = 6000f,
            valueText = "${p.cabResonanceHz.coerceIn(900f, 6000f).toInt()} Hz",
            accent = accent,
            testTag = "slider_ribbon_xover",
          ) { v -> onUpdateParams { it.copy(cabResonanceHz = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Ribbon Air",
            valueText = "${if (p.monitorTweeterDb >= 0) "+" else ""}${"%.1f".format(p.monitorTweeterDb)} dB",
            value = p.monitorTweeterDb,
            range = -12f..12f,
            accent = PhosphorCyan,
            testTag = "slider_ribbon_air",
          ) { v -> onUpdateParams { it.copy(monitorTweeterDb = v) } }
        }
      }
    }

    else -> Unit
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PitchAndSplitterInspectorSection(
  type: ModuleType,
  p: ModuleParams,
  accent: Color,
  onUpdateParams: ((ModuleParams) -> ModuleParams) -> Unit,
) {
  if (type == ModuleType.PITCH_SHIFTER) {
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      listOf(-12f, -7f, -5f, 0f, 5f, 7f, 12f).forEach { st ->
        FilterChip(
          selected = p.pitchSemitones.roundToInt() == st.toInt(),
          onClick = { onUpdateParams { it.copy(pitchSemitones = st) } },
          label = {
            val i = st.toInt()
            Text(if (i > 0) "+$i" else "$i", style = MaterialTheme.typography.labelSmall)
          },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = accent.copy(alpha = 0.20f),
              selectedLabelColor = accent,
            ),
        )
      }
    }
    val st = p.pitchSemitones.roundToInt()
    ParamSlider(
      label = "Pitch (Semitones)",
      valueText = if (st > 0) "+$st st" else "$st st",
      value = p.pitchSemitones,
      range = -24f..24f,
      accent = accent,
      testTag = "slider_pitch_semi",
    ) { v -> onUpdateParams { it.copy(pitchSemitones = v.roundToInt().toFloat()) } }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      Box(modifier = Modifier.weight(1f)) {
        ParamSlider(
          label = "Fine",
          valueText = "${p.pitchCents.toInt()} ct",
          value = p.pitchCents,
          range = -100f..100f,
          accent = accent,
          testTag = "slider_pitch_cents",
        ) { v -> onUpdateParams { it.copy(pitchCents = v) } }
      }
      Box(modifier = Modifier.weight(1f)) {
        ParamSlider(
          label = "Dry/Wet",
          valueText = "${(p.pitchMix * 100).toInt()}%",
          value = p.pitchMix,
          range = 0f..1f,
          accent = accent,
          testTag = "slider_pitch_mix",
        ) { v -> onUpdateParams { it.copy(pitchMix = v) } }
      }
    }
  } else {
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      SplitterMode.entries.forEach { sm ->
        FilterChip(
          selected = p.splitterMode == sm,
          onClick = { onUpdateParams { it.copy(splitterMode = sm) } },
          label = { Text(sm.label, style = MaterialTheme.typography.labelSmall) },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = accent.copy(alpha = 0.20f),
              selectedLabelColor = accent,
            ),
        )
      }
    }
    if (p.splitterMode == SplitterMode.DIVIDER) {
      ParamSlider(
        label = "Divider Ratio (Out1 / Out2)",
        valueText = "${(p.splitDividerRatio * 100).toInt()}% / ${((1f - p.splitDividerRatio) * 100).toInt()}%",
        value = p.splitDividerRatio,
        range = 0.05f..0.95f,
        accent = accent,
        testTag = "slider_split_ratio",
      ) { v -> onUpdateParams { it.copy(splitDividerRatio = v) } }
    } else if (p.splitterMode == SplitterMode.CROSSOVER) {
      LogParamSlider(
        label = "Crossover Split Freq (Low / High)",
        currentVal = p.splitCrossoverHz,
        minVal = 60f,
        maxVal = 6000f,
        valueText = "${p.splitCrossoverHz.toInt()} Hz",
        accent = accent,
        testTag = "slider_split_xover",
      ) { f -> onUpdateParams { it.copy(splitCrossoverHz = f) } }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      Box(modifier = Modifier.weight(1f)) {
        ParamSlider(
          label = "Out 1 Trim",
          valueText = "${(p.splitGain1 * 100).toInt()}%",
          value = p.splitGain1,
          range = 0f..1.5f,
          accent = accent,
          testTag = "slider_split_g1",
        ) { v -> onUpdateParams { it.copy(splitGain1 = v) } }
      }
      Box(modifier = Modifier.weight(1f)) {
        ParamSlider(
          label = "Out 2 Trim",
          valueText = "${(p.splitGain2 * 100).toInt()}%",
          value = p.splitGain2,
          range = 0f..1.5f,
          accent = accent,
          testTag = "slider_split_g2",
        ) { v -> onUpdateParams { it.copy(splitGain2 = v) } }
      }
    }
  }
}

@Composable
private fun AnalogAndPassiveInspectorSection(
  type: ModuleType,
  p: ModuleParams,
  accent: Color,
  onUpdateParams: ((ModuleParams) -> ModuleParams) -> Unit,
) {
  when (type) {
    ModuleType.PREAMP -> {
      ParamSlider(
        label = "Preamp Gain",
        valueText = "${"%.1f".format(p.preampGain)}x",
        value = p.preampGain,
        range = 0.5f..10f,
        accent = accent,
        testTag = "slider_preamp_gain",
      ) { v -> onUpdateParams { it.copy(preampGain = v) } }
      ParamSlider(
        label = "Tube Warmth (2nd Harm)",
        valueText = "${(p.preampWarmth * 100).toInt()}%",
        value = p.preampWarmth,
        range = 0f..1f,
        accent = accent,
        testTag = "slider_preamp_warmth",
      ) { v -> onUpdateParams { it.copy(preampWarmth = v) } }
    }

    ModuleType.POTENTIOMETER -> {
      ParamSlider(
        label = "Wiper (1 IN • 2 WIPER • 3 GND)",
        valueText = "${(p.potPosition * 100).toInt()}%",
        value = p.potPosition,
        range = 0f..1f,
        accent = accent,
        testTag = "slider_pot_pos",
      ) { v -> onUpdateParams { it.copy(potPosition = v) } }
    }

    ModuleType.DIODE_CLIPPER -> {
      @OptIn(ExperimentalLayoutApi::class)
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        DiodeType.entries.forEach { d ->
          FilterChip(
            selected = p.diodeType == d,
            onClick = { onUpdateParams { it.copy(diodeType = d) } },
            label = { Text(d.label, style = MaterialTheme.typography.labelSmall) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = accent.copy(alpha = 0.2f),
                selectedLabelColor = accent,
              ),
          )
        }
      }
      ParamSlider(
        label = "Clipper Drive",
        valueText = "${"%.1f".format(p.driveGain)}x",
        value = p.driveGain,
        range = 0.5f..8f,
        accent = accent,
        testTag = "slider_diode_drive",
      ) { v -> onUpdateParams { it.copy(driveGain = v) } }
    }

    ModuleType.TRANSFORMER -> {
      ParamSlider(
        label = "Turns Ratio (Step-Up)",
        valueText = "1 : ${"%.1f".format(p.transformerRatio)}",
        value = p.transformerRatio,
        range = 0.5f..4.2f,
        accent = accent,
        testTag = "slider_xfmr_ratio",
      ) { v -> onUpdateParams { it.copy(transformerRatio = v) } }
      ParamSlider(
        label = "Core Saturation",
        valueText = "${(p.preampWarmth * 100).toInt()}%",
        value = p.preampWarmth,
        range = 0f..1f,
        accent = accent,
        testTag = "slider_xfmr_sat",
      ) { v -> onUpdateParams { it.copy(preampWarmth = v) } }
    }

    ModuleType.SPEAKER_CAB -> {
      ParamSlider(
        label = "Cabinet Thump Freq",
        valueText = "${p.cabResonanceHz.toInt()} Hz",
        value = p.cabResonanceHz,
        range = 60f..220f,
        accent = accent,
        testTag = "slider_cab_res",
      ) { v -> onUpdateParams { it.copy(cabResonanceHz = v) } }
      LogParamSlider(
        label = "Cone Brightness (Rolloff)",
        currentVal = p.cabBrightness,
        minVal = 1800f,
        maxVal = 9000f,
        valueText = "${"%.1f".format(p.cabBrightness / 1000f)} kHz",
        accent = accent,
        testTag = "slider_cab_bright",
      ) { v -> onUpdateParams { it.copy(cabBrightness = v) } }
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

    ModuleType.ZENER_DIODE -> {
      ParamSlider(
        label = "Zener Clamp (Vz)",
        valueText = "${"%.2f".format(p.zenerThreshold)} V",
        value = p.zenerThreshold,
        range = 0.15f..1.2f,
        accent = accent,
        testTag = "slider_zener_vz",
      ) { v -> onUpdateParams { it.copy(zenerThreshold = v) } }
      ParamSlider(
        label = "Clamp Drive",
        valueText = "${"%.1f".format(p.driveGain)}x",
        value = p.driveGain,
        range = 0.5f..6.0f,
        accent = accent,
        testTag = "slider_zener_drive",
      ) { v -> onUpdateParams { it.copy(driveGain = v) } }
    }

    ModuleType.LED_DIODE -> {
      @OptIn(ExperimentalLayoutApi::class)
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        LedColorChoice.entries.forEach { lc ->
          FilterChip(
            selected = p.ledColor == lc,
            onClick = { onUpdateParams { it.copy(ledColor = lc) } },
            label = { Text(lc.label, style = MaterialTheme.typography.labelSmall) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = accent.copy(alpha = 0.2f),
                selectedLabelColor = accent,
              ),
          )
        }
      }
      ParamSlider(
        label = "LED Drive Gain",
        valueText = "${"%.1f".format(p.driveGain)}x",
        value = p.driveGain,
        range = 0.5f..6.0f,
        accent = accent,
        testTag = "slider_led_drive",
      ) { v -> onUpdateParams { it.copy(driveGain = v) } }
    }

    ModuleType.SWITCH_SPDT -> {
      @OptIn(ExperimentalLayoutApi::class)
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        SwitchMode.entries.forEach { sm ->
          FilterChip(
            selected = p.switchMode == sm,
            onClick = { onUpdateParams { it.copy(switchMode = sm) } },
            label = { Text(sm.label, style = MaterialTheme.typography.labelMedium) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = accent.copy(alpha = 0.22f),
                selectedLabelColor = accent,
              ),
          )
        }
      }
    }

    else -> Unit
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourceIoInspectorSection(
  moduleId: String,
  type: ModuleType,
  p: ModuleParams,
  accent: Color,
  micPermissionGranted: Boolean,
  decodingFile: Boolean,
  telemetry: AudioTelemetry,
  onRequestMicPermission: () -> Unit,
  onPickAudioFile: () -> Unit,
  onLoadBuiltInSample: (String) -> Unit,
  onRestartAudioFile: () -> Unit,
  onToggleFilePlaying: (Boolean) -> Unit,
  onSeekAudioFile: (Float) -> Unit,
  onExportAudio: () -> Unit,
  onUpdateParams: ((ModuleParams) -> ModuleParams) -> Unit,
) {
  val posSec = telemetry.filePositionsSec[moduleId] ?: 0f
  val durSec = (telemetry.fileDurationsSec[moduleId] ?: p.fileDurationSec).coerceAtLeast(p.fileDurationSec)

  when (type) {
    ModuleType.AUDIO_IN -> {
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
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
        AudioFileTransportPanel(
          moduleId = moduleId,
          fileName = p.fileName,
          positionSec = posSec,
          durationSec = durSec,
          decoding = decodingFile,
          filePlaying = p.filePlaying,
          fileLoop = p.fileLoop,
          accent = accent,
          onPickFile = onPickAudioFile,
          onTogglePlay = { onToggleFilePlaying(!p.filePlaying) },
          onRestart = onRestartAudioFile,
          onSeekFraction = onSeekAudioFile,
          onToggleLoop = { onUpdateParams { it.copy(fileLoop = !it.fileLoop) } },
        )
        BuiltInSampleChipsRow(
          activeSampleId = p.samplePresetId,
          accent = accent,
          onSelectSample = onLoadBuiltInSample,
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
      AudioFileTransportPanel(
        moduleId = moduleId,
        fileName = p.fileName,
        positionSec = posSec,
        durationSec = durSec,
        decoding = decodingFile,
        filePlaying = p.filePlaying,
        fileLoop = p.fileLoop,
        accent = accent,
        onPickFile = onPickAudioFile,
        onTogglePlay = { onToggleFilePlaying(!p.filePlaying) },
        onRestart = onRestartAudioFile,
        onSeekFraction = onSeekAudioFile,
        onToggleLoop = { onUpdateParams { it.copy(fileLoop = !it.fileLoop) } },
      )
      BuiltInSampleChipsRow(
        activeSampleId = p.samplePresetId,
        accent = accent,
        onSelectSample = onLoadBuiltInSample,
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
        horizontalArrangement = Arrangement.spacedBy(8.dp),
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
          Spacer(Modifier.width(4.dp))
          Text(if (p.muted) "MUTED" else "LIVE", style = MaterialTheme.typography.labelMedium)
        }
        Button(
          onClick = onExportAudio,
          colors = ButtonDefaults.buttonColors(containerColor = SignalEmerald, contentColor = Color.White),
          modifier = Modifier.height(48.dp).testTag("inspector_export_wav_button"),
        ) {
          Icon(Icons.Rounded.GraphicEq, contentDescription = "Export Audio WAV", modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(4.dp))
          Text("Export WAV", style = MaterialTheme.typography.labelMedium)
        }
      }
      ParamSlider(
        label = "Master Level",
        valueText = "${(p.masterGain * 100).toInt()}%",
        value = p.masterGain,
        range = 0f..1.25f,
        accent = accent,
        testTag = "slider_master_gain",
      ) { v -> onUpdateParams { it.copy(masterGain = v) } }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Reverb Mix",
            valueText = "${(p.reverbMix * 100).toInt()}%",
            value = p.reverbMix,
            range = 0f..1f,
            accent = accent,
            testTag = "slider_out_reverb_mix",
          ) { v -> onUpdateParams { it.copy(reverbMix = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Room Size",
            valueText = "${(p.reverbSize * 100).toInt()}%",
            value = p.reverbSize,
            range = 0f..1f,
            accent = accent,
            testTag = "slider_out_reverb_size",
          ) { v -> onUpdateParams { it.copy(reverbSize = v) } }
        }
      }
    }

    ModuleType.AC_GENERATOR -> {
      WaveformSelector(p.waveform, accent) { w ->
        onUpdateParams { it.copy(waveform = w) }
      }
      FrequencyGeneratorControl(
        label = "AC Frequency",
        frequencyHz = p.frequencyHz,
        minVal = 0.5f,
        maxVal = 5_000_000f,
        accent = accent,
        sliderTestTag = "slider_ac_freq",
        inputTestTag = "input_ac_freq_hz",
        onFrequencyChange = { f -> onUpdateParams { it.copy(frequencyHz = f) } },
      )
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

    else -> Unit
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SynthAndEffectInspectorSection(
  module: SynthModule,
  p: ModuleParams,
  accent: Color,
  telemetry: AudioTelemetry,
  onUpdateParams: ((ModuleParams) -> ModuleParams) -> Unit,
  onSetMixerChannels: (Int) -> Unit,
  onTriggerEnvelope: () -> Unit,
) {
  when (module.type) {
    ModuleType.KICK_DRUM -> {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Button(
          onClick = onTriggerEnvelope,
          colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.height(48.dp).weight(1f).testTag("hit_kick_button"),
        ) {
          Icon(Icons.Rounded.Bolt, contentDescription = "Hit Kick Drum", modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("HIT KICK", style = MaterialTheme.typography.labelLarge)
        }
        FilterChip(
          selected = !p.kickAutoPulse,
          onClick = { onUpdateParams { it.copy(kickAutoPulse = false) } },
          label = { Text("Single", style = MaterialTheme.typography.labelMedium) },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = accent.copy(alpha = 0.18f),
              selectedLabelColor = accent,
            ),
          modifier = Modifier.testTag("kick_mode_single"),
        )
        FilterChip(
          selected = p.kickAutoPulse,
          onClick = { onUpdateParams { it.copy(kickAutoPulse = true) } },
          label = { Text("Auto", style = MaterialTheme.typography.labelMedium) },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = accent.copy(alpha = 0.18f),
              selectedLabelColor = accent,
            ),
          modifier = Modifier.testTag("kick_mode_auto"),
        )
      }
      if (p.kickAutoPulse) {
        ParamSlider(
          label = "Beat Tempo",
          valueText = "${p.kickBpm.toInt()} BPM",
          value = p.kickBpm,
          range = 40f..200f,
          accent = accent,
          testTag = "slider_kick_bpm",
        ) { v -> onUpdateParams { it.copy(kickBpm = v) } }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Sub Pitch",
            valueText = "${p.kickFreqHz.toInt()} Hz",
            value = p.kickFreqHz,
            range = 28f..120f,
            accent = accent,
            testTag = "slider_kick_freq",
          ) { v -> onUpdateParams { it.copy(kickFreqHz = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Punch",
            valueText = "${(p.kickPunch * 100).toInt()}%",
            value = p.kickPunch,
            range = 0f..1f,
            accent = SignalAmber,
            testTag = "slider_kick_punch",
          ) { v -> onUpdateParams { it.copy(kickPunch = v) } }
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Decay",
            valueText = "${(p.kickDecaySec * 1000).toInt()} ms",
            value = p.kickDecaySec,
            range = 0.08f..1.2f,
            accent = accent,
            testTag = "slider_kick_decay",
          ) { v -> onUpdateParams { it.copy(kickDecaySec = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Kick Level",
            valueText = "${(p.inputGain * 100).toInt()}%",
            value = p.inputGain,
            range = 0f..1.5f,
            accent = SignalEmerald,
            testTag = "slider_kick_level",
          ) { v -> onUpdateParams { it.copy(inputGain = v) } }
        }
      }
    }

    ModuleType.OSCILLATOR -> {
      WaveformSelector(p.waveform, accent) { w ->
        onUpdateParams { it.copy(waveform = w) }
      }
      FrequencyGeneratorControl(
        label = "Osc Frequency",
        frequencyHz = p.frequencyHz,
        minVal = 10f,
        maxVal = 5_000_000f,
        accent = accent,
        sliderTestTag = "slider_osc_freq",
        inputTestTag = "input_osc_freq_hz",
        onFrequencyChange = { f -> onUpdateParams { it.copy(frequencyHz = f) } },
      )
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
      val chCount = p.mixerChannels.coerceIn(2, 6)
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier =
          Modifier
            .fillMaxWidth()
            .neuInset(cornerRadius = 10.dp, fillColor = LabInset)
            .padding(horizontal = 10.dp, vertical = 2.dp),
      ) {
        Text(
          text = "Channels: $chCount",
          style = MaterialTheme.typography.labelLarge,
          color = InkPrimary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          IconButton(
            onClick = { if (chCount > 2) onSetMixerChannels(chCount - 1) },
            enabled = chCount > 2,
            modifier = Modifier.size(48.dp).testTag("mixer_remove_channel"),
          ) {
            Icon(Icons.Rounded.Remove, contentDescription = "Remove Channel", tint = accent)
          }
          IconButton(
            onClick = { if (chCount < 6) onSetMixerChannels(chCount + 1) },
            enabled = chCount < 6,
            modifier = Modifier.size(48.dp).testTag("mixer_add_channel"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add Channel", tint = accent)
          }
        }
      }
      for (rowIdx in 0 until chCount step 2) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          for (col in 0..1) {
            val idx = rowIdx + col
            if (idx < chCount) {
              val g = p.mixerGains.getOrElse(idx) { 0.75f }
              Box(modifier = Modifier.weight(1f)) {
                ParamSlider(
                  label = "Ch ${idx + 1}",
                  valueText = "${(g * 100).toInt()}%",
                  value = g,
                  range = 0f..1.5f,
                  accent = accent,
                  testTag = "slider_mix_${idx + 1}",
                ) { v ->
                  onUpdateParams { cur ->
                    val list = cur.mixerGains.toMutableList()
                    while (list.size < 6) list.add(0.75f)
                    list[idx] = v
                    cur.copy(mixerGains = list)
                  }
                }
              }
            } else {
              Spacer(Modifier.weight(1f))
            }
          }
        }
      }
      ParamSlider(
        label = "Mix Master",
        valueText = "${(p.ampMasterVol * 100).toInt()}%",
        value = p.ampMasterVol,
        range = 0f..1.4f,
        accent = accent,
        testTag = "slider_mix_master",
      ) { v -> onUpdateParams { it.copy(ampMasterVol = v) } }
    }

    ModuleType.VOLUME_CONTROL -> {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Button(
          onClick = { onUpdateParams { it.copy(volumeMuted = !it.volumeMuted) } },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = if (p.volumeMuted) SignalMagenta.copy(alpha = 0.16f) else LabInset,
              contentColor = if (p.volumeMuted) SignalMagenta else accent,
            ),
          modifier = Modifier.height(48.dp).testTag("vol_mute_button"),
        ) {
          Icon(
            imageVector = if (p.volumeMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = "Mute Strength Block",
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(4.dp))
          Text(if (p.volumeMuted) "MUTED" else "ACTIVE", style = MaterialTheme.typography.labelMedium)
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Strength / Volume",
            valueText = "${(p.volumeGain * 100).toInt()}%",
            value = p.volumeGain,
            range = 0f..2.0f,
            accent = accent,
            testTag = "slider_vol_gain",
          ) { v -> onUpdateParams { it.copy(volumeGain = v) } }
        }
      }
    }

    ModuleType.REVERB -> {
      ParamSlider(
        label = "Reverb Mix",
        valueText = "${(p.reverbMix * 100).toInt()}%",
        value = p.reverbMix,
        range = 0f..1f,
        accent = accent,
        testTag = "slider_reverb_mix",
      ) { v -> onUpdateParams { it.copy(reverbMix = v) } }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Room Size",
            valueText = "${(p.reverbSize * 100).toInt()}%",
            value = p.reverbSize,
            range = 0f..1f,
            accent = accent,
            testTag = "slider_reverb_size",
          ) { v -> onUpdateParams { it.copy(reverbSize = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Damping",
            valueText = "${(p.reverbDamping * 100).toInt()}%",
            value = p.reverbDamping,
            range = 0f..1f,
            accent = accent,
            testTag = "slider_reverb_damp",
          ) { v -> onUpdateParams { it.copy(reverbDamping = v) } }
        }
      }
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

    ModuleType.BITCRUSHER -> {
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Bit Depth",
            valueText = "${p.bitDepth} bit",
            value = p.bitDepth.toFloat(),
            range = 2f..16f,
            accent = accent,
            testTag = "slider_bit_depth",
          ) { v -> onUpdateParams { it.copy(bitDepth = v.roundToInt()) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Rate Hold",
            valueText = "${p.downsampleFactor}x",
            value = p.downsampleFactor.toFloat(),
            range = 1f..24f,
            accent = accent,
            testTag = "slider_bit_hold",
          ) { v -> onUpdateParams { it.copy(downsampleFactor = v.roundToInt()) } }
        }
      }
    }

    ModuleType.NOISE_GATE -> {
      ParamSlider(
        label = "Gate Threshold",
        valueText = "${"%.2f".format(p.gateThreshold)}",
        value = p.gateThreshold,
        range = 0.005f..0.4f,
        accent = accent,
        testTag = "slider_gate_thresh",
      ) { v -> onUpdateParams { it.copy(gateThreshold = v) } }
    }

    ModuleType.COMPRESSOR -> {
      @OptIn(ExperimentalLayoutApi::class)
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        FilterChip(
          selected = false,
          onClick = {
            onUpdateParams {
              it.copy(compThresholdDb = -16f, compRatio = 3.5f, attackSec = 0.015f, releaseSec = 0.20f, compMakeupDb = 4f)
            }
          },
          label = { Text("Vocal", style = MaterialTheme.typography.labelSmall) },
        )
        FilterChip(
          selected = false,
          onClick = {
            onUpdateParams {
              it.copy(compThresholdDb = -20f, compRatio = 6.0f, attackSec = 0.008f, releaseSec = 0.14f, compMakeupDb = 7f)
            }
          },
          label = { Text("Drum Punch", style = MaterialTheme.typography.labelSmall) },
        )
        FilterChip(
          selected = false,
          onClick = {
            onUpdateParams {
              it.copy(compThresholdDb = -24f, compRatio = 10.0f, attackSec = 0.004f, releaseSec = 0.25f, compMakeupDb = 9f)
            }
          },
          label = { Text("Broadcast", style = MaterialTheme.typography.labelSmall) },
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Threshold",
            valueText = "${p.compThresholdDb.toInt()} dB",
            value = p.compThresholdDb,
            range = -48f..-1f,
            accent = accent,
            testTag = "slider_comp_thresh",
          ) { v -> onUpdateParams { it.copy(compThresholdDb = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Ratio",
            valueText = "${"%.1f".format(p.compRatio)}:1",
            value = p.compRatio,
            range = 1.1f..20f,
            accent = accent,
            testTag = "slider_comp_ratio",
          ) { v -> onUpdateParams { it.copy(compRatio = v) } }
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Attack",
            valueText = "${(p.attackSec * 1000).toInt()} ms",
            value = p.attackSec,
            range = 0.001f..0.15f,
            accent = accent,
            testTag = "slider_comp_attack",
          ) { v -> onUpdateParams { it.copy(attackSec = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Release",
            valueText = "${(p.releaseSec * 1000).toInt()} ms",
            value = p.releaseSec,
            range = 0.03f..0.8f,
            accent = accent,
            testTag = "slider_comp_release",
          ) { v -> onUpdateParams { it.copy(releaseSec = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Make-up",
            valueText = "${if (p.compMakeupDb >= 0) "+" else ""}${p.compMakeupDb.toInt()} dB",
            value = p.compMakeupDb,
            range = -6f..24f,
            accent = SignalEmerald,
            testTag = "slider_comp_makeup",
          ) { v -> onUpdateParams { it.copy(compMakeupDb = v) } }
        }
      }
    }

    ModuleType.LIMITER -> {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
          selected = p.limiterSoftClip,
          onClick = { onUpdateParams { it.copy(limiterSoftClip = true) } },
          label = { Text("Soft Clip", style = MaterialTheme.typography.labelMedium) },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = accent.copy(alpha = 0.2f),
              selectedLabelColor = accent,
            ),
          modifier = Modifier.testTag("limiter_mode_soft"),
        )
        FilterChip(
          selected = !p.limiterSoftClip,
          onClick = { onUpdateParams { it.copy(limiterSoftClip = false) } },
          label = { Text("Hard Brickwall", style = MaterialTheme.typography.labelMedium) },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = accent.copy(alpha = 0.2f),
              selectedLabelColor = accent,
            ),
          modifier = Modifier.testTag("limiter_mode_hard"),
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Pre-Drive",
            valueText = "${if (p.limiterDriveDb >= 0) "+" else ""}${"%.1f".format(p.limiterDriveDb)} dB",
            value = p.limiterDriveDb,
            range = -6f..18f,
            accent = accent,
            testTag = "slider_limiter_drive",
          ) { v -> onUpdateParams { it.copy(limiterDriveDb = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Limit Ceiling",
            valueText = "${"%.1f".format(p.limiterCeilingDb)} dB",
            value = p.limiterCeilingDb,
            range = -18f..0f,
            accent = SignalAmber,
            testTag = "slider_limiter_ceiling",
          ) { v -> onUpdateParams { it.copy(limiterCeilingDb = v) } }
        }
      }
    }

    ModuleType.CHORUS_PHASER -> {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
          selected = !p.fxIsPhaser,
          onClick = { onUpdateParams { it.copy(fxIsPhaser = false) } },
          label = { Text("Chorus", style = MaterialTheme.typography.labelMedium) },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = accent.copy(alpha = 0.2f),
              selectedLabelColor = accent,
            ),
          modifier = Modifier.testTag("fx_mode_chorus"),
        )
        FilterChip(
          selected = p.fxIsPhaser,
          onClick = { onUpdateParams { it.copy(fxIsPhaser = true) } },
          label = { Text("4-Stage Phaser", style = MaterialTheme.typography.labelMedium) },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = accent.copy(alpha = 0.2f),
              selectedLabelColor = accent,
            ),
          modifier = Modifier.testTag("fx_mode_phaser"),
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "LFO Rate",
            valueText = "${"%.2f".format(p.fxRateHz)} Hz",
            value = p.fxRateHz,
            range = 0.08f..8f,
            accent = accent,
            testTag = "slider_chorus_rate",
          ) { v -> onUpdateParams { it.copy(fxRateHz = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Depth",
            valueText = "${(p.fxDepth * 100).toInt()}%",
            value = p.fxDepth,
            range = 0f..1f,
            accent = PhosphorCyan,
            testTag = "slider_chorus_depth",
          ) { v -> onUpdateParams { it.copy(fxDepth = v) } }
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Feedback",
            valueText = "${(p.fxFeedback * 100).toInt()}%",
            value = p.fxFeedback,
            range = -0.7f..0.7f,
            accent = SignalAmber,
            testTag = "slider_chorus_fb",
          ) { v -> onUpdateParams { it.copy(fxFeedback = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Wet Mix",
            valueText = "${(p.fxMix * 100).toInt()}%",
            value = p.fxMix,
            range = 0f..1f,
            accent = accent,
            testTag = "slider_chorus_mix",
          ) { v -> onUpdateParams { it.copy(fxMix = v) } }
        }
      }
    }

    ModuleType.GRAPHIC_EQ -> {
      @OptIn(ExperimentalLayoutApi::class)
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        FilterChip(
          selected = p.geq60Db == 0f && p.geq250Db == 0f && p.geq1kDb == 0f && p.geq4kDb == 0f && p.geq12kDb == 0f,
          onClick = {
            onUpdateParams { it.copy(geq60Db = 0f, geq250Db = 0f, geq1kDb = 0f, geq4kDb = 0f, geq12kDb = 0f) }
          },
          label = { Text("Flat", style = MaterialTheme.typography.labelSmall) },
        )
        FilterChip(
          selected = false,
          onClick = {
            onUpdateParams { it.copy(geq60Db = 9f, geq250Db = 4f, geq1kDb = 0f, geq4kDb = -1f, geq12kDb = 2f) }
          },
          label = { Text("Bass Boost", style = MaterialTheme.typography.labelSmall) },
        )
        FilterChip(
          selected = false,
          onClick = {
            onUpdateParams { it.copy(geq60Db = 7f, geq250Db = 2f, geq1kDb = -5f, geq4kDb = 4f, geq12kDb = 8f) }
          },
          label = { Text("V-Scoop", style = MaterialTheme.typography.labelSmall) },
        )
        FilterChip(
          selected = false,
          onClick = {
            onUpdateParams { it.copy(geq60Db = -6f, geq250Db = 1f, geq1kDb = 5f, geq4kDb = 6f, geq12kDb = 3f) }
          },
          label = { Text("Vocal Presence", style = MaterialTheme.typography.labelSmall) },
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "60 Hz",
            valueText = "${if (p.geq60Db >= 0) "+" else ""}${p.geq60Db.toInt()}dB",
            value = p.geq60Db,
            range = -18f..18f,
            accent = accent,
            testTag = "slider_geq_60",
          ) { v -> onUpdateParams { it.copy(geq60Db = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "250 Hz",
            valueText = "${if (p.geq250Db >= 0) "+" else ""}${p.geq250Db.toInt()}dB",
            value = p.geq250Db,
            range = -18f..18f,
            accent = accent,
            testTag = "slider_geq_250",
          ) { v -> onUpdateParams { it.copy(geq250Db = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "1 kHz",
            valueText = "${if (p.geq1kDb >= 0) "+" else ""}${p.geq1kDb.toInt()}dB",
            value = p.geq1kDb,
            range = -18f..18f,
            accent = accent,
            testTag = "slider_geq_1k",
          ) { v -> onUpdateParams { it.copy(geq1kDb = v) } }
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "4 kHz",
            valueText = "${if (p.geq4kDb >= 0) "+" else ""}${p.geq4kDb.toInt()}dB",
            value = p.geq4kDb,
            range = -18f..18f,
            accent = accent,
            testTag = "slider_geq_4k",
          ) { v -> onUpdateParams { it.copy(geq4kDb = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "12 kHz",
            valueText = "${if (p.geq12kDb >= 0) "+" else ""}${p.geq12kDb.toInt()}dB",
            value = p.geq12kDb,
            range = -18f..18f,
            accent = accent,
            testTag = "slider_geq_12k",
          ) { v -> onUpdateParams { it.copy(geq12kDb = v) } }
        }
      }
    }

    ModuleType.TREMOLO -> {
      WaveformSelector(p.waveform, accent) { w ->
        onUpdateParams { it.copy(waveform = w) }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Tremolo Rate",
            valueText = "${"%.1f".format(p.fxRateHz)} Hz",
            value = p.fxRateHz,
            range = 0.2f..20f,
            accent = accent,
            testTag = "slider_tremolo_rate",
          ) { v -> onUpdateParams { it.copy(fxRateHz = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Depth",
            valueText = "${(p.fxDepth * 100).toInt()}%",
            value = p.fxDepth,
            range = 0f..1f,
            accent = SignalAmber,
            testTag = "slider_tremolo_depth",
          ) { v -> onUpdateParams { it.copy(fxDepth = v) } }
        }
      }
    }

    ModuleType.STEREO_DIVIDER -> {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        FilterChip(
          selected = abs(p.stereoLeftGain - 1f) < 0.02f && abs(p.stereoRightGain - 1f) < 0.02f && abs(p.stereoMixBalance - 0.5f) < 0.02f,
          onClick = {
            onUpdateParams { it.copy(stereoLeftGain = 1f, stereoRightGain = 1f, stereoMixBalance = 0.5f) }
          },
          label = { Text("100% Center", style = MaterialTheme.typography.labelSmall) },
          colors = FilterChipDefaults.filterChipColors(selectedContainerColor = accent.copy(alpha = 0.20f), selectedLabelColor = accent),
          modifier = Modifier.testTag("stereo_preset_center"),
        )
        FilterChip(
          selected = p.stereoLeftGain >= 1.9f && p.stereoRightGain <= 0.02f,
          onClick = {
            onUpdateParams { it.copy(stereoLeftGain = 2.0f, stereoRightGain = 0.0f, stereoMixBalance = 0.5f) }
          },
          label = { Text("Left Ear Only (200%/0%)", style = MaterialTheme.typography.labelSmall) },
          colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PhosphorCyan.copy(alpha = 0.22f), selectedLabelColor = PhosphorCyan),
          modifier = Modifier.testTag("stereo_preset_left_only"),
        )
        FilterChip(
          selected = p.stereoRightGain >= 1.9f && p.stereoLeftGain <= 0.02f,
          onClick = {
            onUpdateParams { it.copy(stereoLeftGain = 0.0f, stereoRightGain = 2.0f, stereoMixBalance = 0.5f) }
          },
          label = { Text("Right Ear Only (0%/200%)", style = MaterialTheme.typography.labelSmall) },
          colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SignalMagenta.copy(alpha = 0.22f), selectedLabelColor = SignalMagenta),
          modifier = Modifier.testTag("stereo_preset_right_only"),
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Left (L)",
            valueText = "${(p.stereoLeftGain * 100).toInt()}%",
            value = p.stereoLeftGain,
            range = 0f..2f,
            accent = PhosphorCyan,
            testTag = "slider_stereo_l",
          ) { v -> onUpdateParams { it.copy(stereoLeftGain = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Right (R)",
            valueText = "${(p.stereoRightGain * 100).toInt()}%",
            value = p.stereoRightGain,
            range = 0f..2f,
            accent = SignalMagenta,
            testTag = "slider_stereo_r",
          ) { v -> onUpdateParams { it.copy(stereoRightGain = v) } }
        }
      }
      ParamSlider(
        label = "Mixed Balance (L ↔ R)",
        valueText = "${(p.stereoMixBalance * 100).toInt()}%",
        value = p.stereoMixBalance,
        range = 0f..1f,
        accent = accent,
        testTag = "slider_stereo_mix",
      ) { v -> onUpdateParams { it.copy(stereoMixBalance = v) } }
    }

    ModuleType.SMOOTHER -> {
      val supNorm = (telemetry.moduleMeters[module.id] ?: 0f).coerceIn(0f, 1f)
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        FilterChip(
          selected = p.smootherStrength <= 0.01f,
          onClick = { onUpdateParams { it.copy(smootherStrength = 0f) } },
          label = { Text("0% Off (Bypass)", style = MaterialTheme.typography.labelSmall) },
          colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SignalEmerald.copy(alpha = 0.2f), selectedLabelColor = SignalEmerald),
          modifier = Modifier.testTag("smoother_preset_off"),
        )
        FilterChip(
          selected = p.smootherStrength in 0.45f..0.65f,
          onClick = { onUpdateParams { it.copy(smootherStrength = 0.55f, smootherVocalFocus = 0.55f, smootherGate = 0.35f) } },
          label = { Text("Clean Room", style = MaterialTheme.typography.labelSmall) },
          colors = FilterChipDefaults.filterChipColors(selectedContainerColor = accent.copy(alpha = 0.2f), selectedLabelColor = accent),
        )
        FilterChip(
          selected = p.smootherStrength in 0.72f..0.88f,
          onClick = { onUpdateParams { it.copy(smootherStrength = 0.80f, smootherVocalFocus = 0.70f, smootherGate = 0.55f) } },
          label = { Text("Vocal Focus", style = MaterialTheme.typography.labelSmall) },
          colors = FilterChipDefaults.filterChipColors(selectedContainerColor = accent.copy(alpha = 0.2f), selectedLabelColor = accent),
        )
        FilterChip(
          selected = p.smootherStrength >= 0.94f,
          onClick = { onUpdateParams { it.copy(smootherStrength = 1.0f, smootherVocalFocus = 0.85f, smootherGate = 0.78f) } },
          label = { Text("Max Acapella", style = MaterialTheme.typography.labelSmall) },
          colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SignalAmber.copy(alpha = 0.2f), selectedLabelColor = SignalAmber),
          modifier = Modifier.testTag("smoother_preset_max"),
        )
      }
      // Live Background Suppression Bar
      Column(
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier =
          Modifier
            .fillMaxWidth()
            .neuInset(cornerRadius = 10.dp, fillColor = LabInset)
            .padding(horizontal = 10.dp, vertical = 6.dp),
      ) {
        Row(
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text("BG Music Suppression", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
          Text(
            text = if (p.smootherStrength <= 0.002f) "0% (Bypass)" else "-${(supNorm * p.smootherStrength * 100).toInt()}%",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = accent,
          )
        }
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .height(6.dp)
              .clip(RoundedCornerShape(3.dp))
              .background(LabSurfaceBorder),
        ) {
          Box(
            modifier =
              Modifier
                .fillMaxWidth(fraction = if (p.smootherStrength <= 0.002f) 0f else (supNorm * p.smootherStrength).coerceIn(0f, 1f))
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(accent),
          )
        }
      }
      ParamSlider(
        label = "BG Suppress Strength",
        valueText = "${(p.smootherStrength * 100).toInt()}%",
        value = p.smootherStrength,
        range = 0f..1f,
        accent = accent,
        testTag = "slider_smoother_strength",
      ) { v -> onUpdateParams { it.copy(smootherStrength = v) } }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Vocal Focus",
            valueText = "${(p.smootherVocalFocus * 100).toInt()}%",
            value = p.smootherVocalFocus,
            range = 0f..1f,
            accent = PhosphorCyan,
            testTag = "slider_smoother_focus",
          ) { v -> onUpdateParams { it.copy(smootherVocalFocus = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Clarity Gate",
            valueText = "${(p.smootherGate * 100).toInt()}%",
            value = p.smootherGate,
            range = 0f..1f,
            accent = SignalAmber,
            testTag = "slider_smoother_gate",
          ) { v -> onUpdateParams { it.copy(smootherGate = v) } }
        }
      }
    }

    ModuleType.HARMONIC_EXCITER -> {
      FilterChip(
        selected = p.exciterAir <= 0.002f && p.exciterSub <= 0.002f,
        onClick = { onUpdateParams { it.copy(exciterAir = 0f, exciterSub = 0f) } },
        label = { Text("0% Bypass", style = MaterialTheme.typography.labelSmall) },
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SignalEmerald.copy(alpha = 0.2f), selectedLabelColor = SignalEmerald),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Air Sparkle",
            valueText = "${(p.exciterAir * 100).toInt()}%",
            value = p.exciterAir,
            range = 0f..1f,
            accent = accent,
            testTag = "slider_exciter_air",
          ) { v -> onUpdateParams { it.copy(exciterAir = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Sub Harmonics",
            valueText = "${(p.exciterSub * 100).toInt()}%",
            value = p.exciterSub,
            range = 0f..1f,
            accent = PhosphorCyan,
            testTag = "slider_exciter_sub",
          ) { v -> onUpdateParams { it.copy(exciterSub = v) } }
        }
      }
    }

    ModuleType.SHIMMER_VERB -> {
      FilterChip(
        selected = p.shimmerMix <= 0.002f,
        onClick = { onUpdateParams { it.copy(shimmerMix = 0f) } },
        label = { Text("0% Off (Bypass)", style = MaterialTheme.typography.labelSmall) },
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SignalEmerald.copy(alpha = 0.2f), selectedLabelColor = SignalEmerald),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Shimmer Mix",
            valueText = "${(p.shimmerMix * 100).toInt()}%",
            value = p.shimmerMix,
            range = 0f..1f,
            accent = accent,
            testTag = "slider_shimmer_mix",
          ) { v -> onUpdateParams { it.copy(shimmerMix = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          val st = p.shimmerPitchSt.roundToInt()
          ParamSlider(
            label = "Octave Pitch",
            valueText = if (st > 0) "+$st st" else "$st st",
            value = p.shimmerPitchSt,
            range = -12f..24f,
            accent = PhosphorCyan,
            testTag = "slider_shimmer_pitch",
          ) { v -> onUpdateParams { it.copy(shimmerPitchSt = v.roundToInt().toFloat()) } }
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Cloud Size",
            valueText = "${(p.reverbSize * 100).toInt()}%",
            value = p.reverbSize,
            range = 0.3f..1f,
            accent = accent,
            testTag = "slider_shimmer_size",
          ) { v -> onUpdateParams { it.copy(reverbSize = v) } }
        }
        Box(modifier = Modifier.weight(1f)) {
          ParamSlider(
            label = "Tone Damp",
            valueText = "${(p.reverbDamping * 100).toInt()}%",
            value = p.reverbDamping,
            range = 0.1f..0.85f,
            accent = SignalAmber,
            testTag = "slider_shimmer_damp",
          ) { v -> onUpdateParams { it.copy(reverbDamping = v) } }
        }
      }
    }

    else -> Unit
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuiltInSampleChipsRow(
  activeSampleId: String,
  accent: Color,
  onSelectSample: (String) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text("Built-In Samples (saved inside .wvc)", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      BuiltInSamples.catalog.forEach { spec ->
        FilterChip(
          selected = activeSampleId == spec.id,
          onClick = { onSelectSample(spec.id) },
          label = { Text(spec.name, style = MaterialTheme.typography.labelSmall) },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = accent.copy(alpha = 0.2f),
              selectedLabelColor = accent,
            ),
          modifier = Modifier.testTag("sample_${spec.id}"),
        )
      }
    }
  }
}

@Composable
private fun AudioFileTransportPanel(
  moduleId: String,
  fileName: String,
  positionSec: Float,
  durationSec: Float,
  decoding: Boolean,
  filePlaying: Boolean,
  fileLoop: Boolean,
  accent: Color,
  onPickFile: () -> Unit,
  onTogglePlay: () -> Unit,
  onRestart: () -> Unit,
  onSeekFraction: (Float) -> Unit,
  onToggleLoop: () -> Unit,
) {
  var isDragging by remember(moduleId) { mutableStateOf(false) }
  var dragFrac by remember(moduleId) { mutableStateOf(0f) }

  val safeDur = durationSec.coerceAtLeast(0f)
  val hasAudio = safeDur > 0.01f
  val liveFrac = if (hasAudio) (positionSec / safeDur).coerceIn(0f, 1f) else 0f
  val shownFrac = if (isDragging) dragFrac else liveFrac
  val shownPosSec = (shownFrac * safeDur).coerceIn(0f, safeDur)
  val remainingSec = (safeDur - shownPosSec).coerceAtLeast(0f)

  Column(
    verticalArrangement = Arrangement.spacedBy(4.dp),
    modifier =
      Modifier
        .fillMaxWidth()
        .neuInset(cornerRadius = 12.dp, fillColor = LabInset)
        .padding(horizontal = 8.dp, vertical = 6.dp),
  ) {
    // Prominent Top Timeline + Play/Pause Transport Bar (always immediately visible)
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      IconButton(
        onClick = onTogglePlay,
        enabled = hasAudio && !decoding,
        modifier =
          Modifier
            .size(48.dp)
            .neuRaised(
              cornerRadius = 12.dp,
              elevation = 3.dp,
              surfaceColor =
                when {
                  !hasAudio || decoding -> LabSurfaceBorder
                  filePlaying -> SignalAmber
                  else -> SignalEmerald
                },
            )
            .testTag("audio_file_play_pause"),
      ) {
        Icon(
          imageVector = if (filePlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
          contentDescription = if (filePlaying) "Pause Track" else "Play Track",
          tint = Color.White,
          modifier = Modifier.size(22.dp),
        )
      }

      Column(modifier = Modifier.weight(1f)) {
        Slider(
          value = shownFrac,
          enabled = hasAudio && !decoding,
          onValueChange = { frac ->
            isDragging = true
            dragFrac = frac.coerceIn(0f, 1f)
            onSeekFraction(dragFrac)
          },
          onValueChangeFinished = {
            onSeekFraction(dragFrac)
            isDragging = false
          },
          valueRange = 0f..1f,
          colors =
            SliderDefaults.colors(
              thumbColor = accent,
              activeTrackColor = accent,
              inactiveTrackColor = LabSurfaceBorder,
            ),
          modifier = Modifier.fillMaxWidth().height(28.dp).testTag("audio_file_seek_slider"),
        )
        Row(
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        ) {
          Text(
            text = formatTimeMmSs(shownPosSec),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = InkPrimary,
            modifier = Modifier.testTag("audio_file_elapsed"),
          )
          Text(
            text =
              if (hasAudio) "-${formatTimeMmSs(remainingSec)} / ${formatTimeMmSs(safeDur)}"
              else "00:00 / 00:00",
            style = MaterialTheme.typography.labelSmall,
            color = InkSecondary,
            modifier = Modifier.testTag("audio_file_remaining"),
          )
        }
      }
    }

    // File Picker, Track Name, Restart & Loop Row
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      IconButton(
        onClick = onPickFile,
        enabled = !decoding,
        modifier =
          Modifier
            .size(48.dp)
            .neuRaised(cornerRadius = 10.dp, elevation = 3.dp, surfaceColor = accent)
            .testTag("pick_audio_file_button"),
      ) {
        Icon(Icons.Rounded.AudioFile, contentDescription = if (decoding) "Decoding" else "Pick MP3/WAV", tint = Color.White)
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = if (decoding) "Decoding..." else fileName.ifBlank { "Pick MP3/WAV or built-in sample" },
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = if (decoding) SignalAmber else InkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text =
            when {
              decoding -> "Decoding this audio input..."
              hasAudio -> "${formatTimeMmSs(safeDur)} • ${if (filePlaying) "Playing" else "Paused"} • ${if (fileLoop) "Loop" else "1-Shot"}"
              else -> "No audio loaded"
            },
          style = MaterialTheme.typography.labelSmall,
          color = InkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      IconButton(
        onClick = onRestart,
        enabled = hasAudio && !decoding,
        modifier = Modifier.size(48.dp).testTag("restart_audio_file_button"),
      ) {
        Icon(Icons.Rounded.Replay, contentDescription = "Restart Audio File", tint = InkPrimary)
      }
      IconButton(
        onClick = onToggleLoop,
        modifier =
          Modifier
            .size(48.dp)
            .neuInset(
              cornerRadius = 10.dp,
              fillColor = if (fileLoop) accent.copy(alpha = 0.22f) else LabInset,
            )
            .testTag("loop_audio_file_button"),
      ) {
        Icon(
          Icons.Rounded.Repeat,
          contentDescription = "Loop Toggle",
          tint = if (fileLoop) accent else InkSecondary,
        )
      }
    }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WaveformSelector(
  selected: WaveformType,
  accent: Color,
  onSelect: (WaveformType) -> Unit,
) {
  FlowRow(
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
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
private fun FrequencyGeneratorControl(
  label: String,
  frequencyHz: Float,
  minVal: Float,
  maxVal: Float,
  accent: Color,
  sliderTestTag: String,
  inputTestTag: String,
  onFrequencyChange: (Float) -> Unit,
) {
  var hzText by remember { mutableStateOf(frequencyHz.roundToInt().toString()) }
  LaunchedEffect(frequencyHz) {
    val formatted =
      if (frequencyHz < 10f) "${"%.1f".format(frequencyHz)}"
      else frequencyHz.roundToInt().toString()
    if (hzText != formatted) {
      hzText = formatted
    }
  }

  LogParamSlider(
    label = label,
    currentVal = frequencyHz,
    minVal = minVal,
    maxVal = maxVal,
    valueText = formatFrequencyHz(frequencyHz),
    accent = accent,
    testTag = sliderTestTag,
    onValueChange = onFrequencyChange,
  )

  val presets =
    listOf(
      110f to "110 Hz",
      1_000f to "1 kHz",
      25_000f to "25 kHz",
      250_000f to "250 kHz",
      1_000_000f to "1 MHz",
      2_500_000f to "2.5 MHz",
      5_000_000f to "5 MHz",
    )
  Row(
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
  ) {
    presets.forEach { (presetHz, title) ->
      val selected = kotlin.math.abs(frequencyHz - presetHz) < presetHz * 0.02f
      FilterChip(
        selected = selected,
        onClick = { onFrequencyChange(presetHz) },
        label = { Text(title, style = MaterialTheme.typography.labelSmall) },
        colors =
          FilterChipDefaults.filterChipColors(
            selectedContainerColor = accent.copy(alpha = 0.18f),
            selectedLabelColor = accent,
          ),
      )
    }
  }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    OutlinedTextField(
      value = hzText,
      onValueChange = { raw ->
        hzText = raw
        parseFrequencyInputHz(raw, minVal, 10_000_000f)?.let { parsed ->
          onFrequencyChange(parsed)
        }
      },
      singleLine = true,
      label = { Text("Exact Hz (e.g. 1500000 or 2.4M)", style = MaterialTheme.typography.labelSmall) },
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
      colors =
        OutlinedTextFieldDefaults.colors(
          focusedBorderColor = accent,
          unfocusedBorderColor = LabSurfaceBorder,
        ),
      modifier = Modifier.weight(1f).testTag(inputTestTag),
    )
    Button(
      onClick = {
        val parsed = parseFrequencyInputHz(hzText, minVal, 10_000_000f)
        if (parsed != null) onFrequencyChange(parsed)
      },
      colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
      shape = RoundedCornerShape(10.dp),
      modifier = Modifier.height(48.dp).testTag("${inputTestTag}_apply"),
    ) {
      Text("SET", style = MaterialTheme.typography.labelMedium)
    }
  }
}

private fun parseFrequencyInputHz(raw: String, minHz: Float, maxHz: Float): Float? {
  val clean = raw.trim().lowercase().replace(",", "").replace("hz", "").trim()
  if (clean.isEmpty()) return null
  val multiplier =
    when {
      clean.endsWith("m") -> 1_000_000f
      clean.endsWith("k") -> 1_000f
      else -> 1f
    }
  val numPart = clean.trimEnd('m', 'k', ' ').toFloatOrNull() ?: return null
  return (numPart * multiplier).coerceIn(minHz, maxHz)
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
