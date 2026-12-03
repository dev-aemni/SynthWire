package com.example.audio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LabBgDeep
import com.example.ui.theme.LabInset
import com.example.ui.theme.LabSurface
import com.example.ui.theme.LabSurfaceElevated
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.neuInset
import com.example.ui.theme.neuRaised

private data class ModuleCatalogEntry(
  val type: ModuleType,
  val tag: String,
)

private val moduleCatalog =
  listOf(
    ModuleCatalogEntry(ModuleType.AMPLIFIER_MACHINE, "Multi-In Amp"),
    ModuleCatalogEntry(ModuleType.CLASS_A_AMP, "Tube Class-A"),
    ModuleCatalogEntry(ModuleType.CLASS_D_AMP, "Hi-Fi Class-D"),
    ModuleCatalogEntry(ModuleType.FUZZ_AMP, "Overdrive Stack"),
    ModuleCatalogEntry(ModuleType.BRIDGE_AMP, "Push-Pull BTL"),
    ModuleCatalogEntry(ModuleType.PITCH_SHIFTER, "Pitch Shift"),
    ModuleCatalogEntry(ModuleType.SIGNAL_SPLITTER, "1→2 Divider"),
    ModuleCatalogEntry(ModuleType.MIXER, "2–6 Ch Mix"),
    ModuleCatalogEntry(ModuleType.PREAMP, "Grid Preamp"),
    ModuleCatalogEntry(ModuleType.POTENTIOMETER, "Log Pot"),
    ModuleCatalogEntry(ModuleType.DIODE_CLIPPER, "Si/Ge/LED"),
    ModuleCatalogEntry(ModuleType.TRANSFORMER, "Step-Up"),
    ModuleCatalogEntry(ModuleType.SPEAKER_CAB, "Cab Mic"),
    ModuleCatalogEntry(ModuleType.AUDIO_FILE, "MP3 / WAV"),
    ModuleCatalogEntry(ModuleType.AC_GENERATOR, "AC Wave"),
    ModuleCatalogEntry(ModuleType.RESISTOR, "100Ω–50k"),
    ModuleCatalogEntry(ModuleType.CAPACITOR_NP, "Non-Pol"),
    ModuleCatalogEntry(ModuleType.CAPACITOR_POL, "Polarized"),
    ModuleCatalogEntry(ModuleType.INDUCTOR, "1–500 mH"),
    ModuleCatalogEntry(ModuleType.NPN_TRANSISTOR, "C / B / E"),
    ModuleCatalogEntry(ModuleType.OSCILLATOR, "Synth VCO"),
    ModuleCatalogEntry(ModuleType.FILTER, "LPF/HPF/BPF"),
    ModuleCatalogEntry(ModuleType.BASS, "Low Shelf"),
    ModuleCatalogEntry(ModuleType.TREBLE, "High Shelf"),
    ModuleCatalogEntry(ModuleType.ENVELOPE, "ADSR VCA"),
    ModuleCatalogEntry(ModuleType.LFO, "0.1–20 Hz"),
    ModuleCatalogEntry(ModuleType.DELAY, "Echo Line"),
    ModuleCatalogEntry(ModuleType.AUDIO_IN, "Main In"),
    ModuleCatalogEntry(ModuleType.AUDIO_OUT, "Main Out"),
  )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddModuleBottomSheet(
  customAmps: List<CustomAmpDefinition> = emptyList(),
  onDismiss: () -> Unit,
  onSelectModule: (ModuleType) -> Unit,
  onSelectCustomAmp: (CustomAmpDefinition) -> Unit = {},
  onOpenCustomAmpMaker: () -> Unit = {},
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = LabBgDeep,
    contentColor = InkPrimary,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "PARTS & MODULES",
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = InkPrimary,
        )
        FilterChip(
          selected = false,
          onClick = {
            onDismiss()
            onOpenCustomAmpMaker()
          },
          leadingIcon = { Icon(Icons.Rounded.Memory, contentDescription = null, modifier = Modifier.size(15.dp)) },
          label = { Text("+ Custom Amp IC", style = MaterialTheme.typography.labelSmall) },
          colors = FilterChipDefaults.filterChipColors(labelColor = PhosphorCyan),
        )
      }

      Spacer(Modifier.height(8.dp))
      LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 104.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().height(420.dp),
      ) {
        // User's Custom Amp SubCircuit ICs
        items(customAmps, key = { "ca_${it.id}" }) { def ->
          val accent = Color(def.accentArgb.toInt())
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .neuRaised(cornerRadius = 12.dp, elevation = 3.dp, surfaceColor = LabSurfaceElevated)
                .border(1.dp, accent.copy(alpha = 0.48f), RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                  onSelectCustomAmp(def)
                  onDismiss()
                },
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 10.dp),
            ) {
              ComponentBadgeGlyph(type = ModuleType.CUSTOM_AMP, accent = accent, modifier = Modifier.size(22.dp))
              Spacer(Modifier.height(5.dp))
              Text(
                text = def.name,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
              )
              Text(
                text = "${def.inputCount}→${def.outputCount} Sub",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = accent,
                maxLines = 1,
              )
            }
          }
        }

        // Standard Parts & Amplifiers Grid
        items(moduleCatalog, key = { it.type.name }) { item ->
          val accent = CircuitGeometry.accentColorFor(item.type)
          val surface = CircuitGeometry.cardSurfaceColorFor(item.type, selected = false)
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .neuRaised(cornerRadius = 12.dp, elevation = 3.dp, surfaceColor = surface)
                .border(0.8.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .testTag("add_module_${item.type.name.lowercase()}")
                .clickable {
                  onSelectModule(item.type)
                  onDismiss()
                },
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 10.dp),
            ) {
              ComponentBadgeGlyph(type = item.type, accent = accent, modifier = Modifier.size(22.dp))
              Spacer(Modifier.height(5.dp))
              Text(
                text = item.type.title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
              )
              Text(
                text = item.tag,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
      Spacer(Modifier.height(10.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PresetsBottomSheet(
  activePresetName: String,
  onDismiss: () -> Unit,
  onSelectPreset: (PresetPatch) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = LabBgDeep,
    contentColor = InkPrimary,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
      Text(
        text = "CIRCUIT PRESETS",
        style = MaterialTheme.typography.titleMedium,
        color = InkPrimary,
      )
      Text(
        text = "Load a starter rig, dual-amp crossover, or electronics bench.",
        style = MaterialTheme.typography.bodyMedium,
        color = InkSecondary,
      )
      Spacer(Modifier.height(12.dp))
      LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        items(PresetPatches.all) { preset ->
          val active = preset.name == activePresetName
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .neuRaised(
                  cornerRadius = 14.dp,
                  elevation = 3.dp,
                  surfaceColor = if (active) LabSurfaceElevated else LabSurface,
                )
                .then(
                  if (active) Modifier.border(1.5.dp, PhosphorCyan, RoundedCornerShape(14.dp))
                  else Modifier
                )
                .clip(RoundedCornerShape(14.dp))
                .testTag("preset_${preset.id}")
                .clickable {
                  onSelectPreset(preset)
                  onDismiss()
                },
          ) {
            Column(modifier = Modifier.padding(14.dp)) {
              Text(
                text = preset.name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = if (active) PhosphorCyan else InkPrimary,
              )
              Spacer(Modifier.height(2.dp))
              Text(
                text = preset.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary,
              )
            }
          }
        }
      }
      Spacer(Modifier.height(14.dp))
    }
  }
}

private data class SynthNote(val label: String, val freqHz: Float)

private val synthNotes =
  listOf(
    SynthNote("C2", 65.41f),
    SynthNote("D2", 73.42f),
    SynthNote("E2", 82.41f),
    SynthNote("F2", 87.31f),
    SynthNote("G2", 98.00f),
    SynthNote("A2", 110.00f),
    SynthNote("B2", 123.47f),
    SynthNote("C3", 130.81f),
  )

@Composable
fun MiniKeyboardStrip(
  onPlayNote: (Float, Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  var pressedNote by remember { mutableStateOf<String?>(null) }

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .neuRaised(cornerRadius = 14.dp, elevation = 4.dp, surfaceColor = LabSurface),
  ) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(5.dp),
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
      synthNotes.forEach { note ->
        val isHeld = pressedNote == note.label
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier
              .weight(1f)
              .height(48.dp)
              .neuInset(cornerRadius = 8.dp, fillColor = if (isHeld) SignalAmber else LabInset)
              .clip(RoundedCornerShape(8.dp))
              .testTag("key_${note.label}")
              .pointerInput(note.label) {
                detectTapGestures(
                  onPress = {
                    pressedNote = note.label
                    onPlayNote(note.freqHz, true)
                    tryAwaitRelease()
                    pressedNote = null
                    onPlayNote(note.freqHz, false)
                  }
                )
              },
        ) {
          Text(
            text = note.label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = if (isHeld) Color.White else InkPrimary,
          )
        }
      }
    }
  }
}
