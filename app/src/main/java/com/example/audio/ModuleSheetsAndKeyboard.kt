package com.example.audio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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

private enum class CatalogFilterTab(val label: String) {
  ALL("All"),
  SPEAKERS_VIS("Woofers & Vis"),
  AMPS("Amps"),
  PARTS("Parts"),
  STUDIO_FX("Studio FX"),
  SOURCES("Sources & I/O"),
}

private data class ModuleCatalogEntry(
  val type: ModuleType,
  val tag: String,
  val visStyle: VisualizerStyle? = null,
)

private val moduleCatalog =
  listOf(
    // Woofers, Subwoofers & Beat Visualizers
    ModuleCatalogEntry(ModuleType.WOOFER, "12\" Driver"),
    ModuleCatalogEntry(ModuleType.SUBWOOFER, "18\" Reflex Sub"),
    ModuleCatalogEntry(ModuleType.STUDIO_MONITOR, "2-Way Reference"),
    ModuleCatalogEntry(ModuleType.TWEETER_RIBBON, "Planar HF"),
    ModuleCatalogEntry(ModuleType.VISUALIZER, "0/0/0/1/1 Tower", VisualizerStyle.LED_5_VERT),
    ModuleCatalogEntry(ModuleType.VISUALIZER, "Horiz Beat Bar", VisualizerStyle.LED_HORIZ),
    ModuleCatalogEntry(ModuleType.VISUALIZER, "6-Band EQ", VisualizerStyle.SPECTRUM_BARS),
    ModuleCatalogEntry(ModuleType.VISUALIZER, "Pulse Ring", VisualizerStyle.BEAT_RING),
    ModuleCatalogEntry(ModuleType.VISUALIZER, "Mini Scope", VisualizerStyle.MINI_SCOPE),
    ModuleCatalogEntry(ModuleType.SPEAKER_CAB, "Cab Mic"),
    // Amplifiers & ICs
    ModuleCatalogEntry(ModuleType.AMPLIFIER_MACHINE, "Multi-In Amp"),
    ModuleCatalogEntry(ModuleType.CLASS_A_AMP, "Tube Class-A"),
    ModuleCatalogEntry(ModuleType.CLASS_D_AMP, "Hi-Fi Class-D"),
    ModuleCatalogEntry(ModuleType.FUZZ_AMP, "Overdrive Stack"),
    ModuleCatalogEntry(ModuleType.BRIDGE_AMP, "Push-Pull BTL"),
    ModuleCatalogEntry(ModuleType.OPAMP, "+ / - Diff IC"),
    ModuleCatalogEntry(ModuleType.PREAMP, "Grid Preamp"),
    ModuleCatalogEntry(ModuleType.TRANSFORMER, "Step-Up"),
    ModuleCatalogEntry(ModuleType.PITCH_SHIFTER, "Pitch Shift"),
    // Small Electronic Parts
    ModuleCatalogEntry(ModuleType.LED_DIODE, "Glow Clamp"),
    ModuleCatalogEntry(ModuleType.SWITCH_SPDT, "ON/MUTE/INV"),
    ModuleCatalogEntry(ModuleType.ZENER_DIODE, "Vz Clamp"),
    ModuleCatalogEntry(ModuleType.RESISTOR, "100Ω–50k"),
    ModuleCatalogEntry(ModuleType.POTENTIOMETER, "3-Pin Reg"),
    ModuleCatalogEntry(ModuleType.CAPACITOR_NP, "Non-Pol"),
    ModuleCatalogEntry(ModuleType.CAPACITOR_POL, "Polarized"),
    ModuleCatalogEntry(ModuleType.INDUCTOR, "1–500 mH"),
    ModuleCatalogEntry(ModuleType.NPN_TRANSISTOR, "C / B / E"),
    ModuleCatalogEntry(ModuleType.DIODE_CLIPPER, "Si/Ge/LED"),
    // Studio FX & Unique Glassmorphic Modules
    ModuleCatalogEntry(ModuleType.STEREO_DIVIDER, "L/R Earbud Split"),
    ModuleCatalogEntry(ModuleType.SMOOTHER, "Vocal Isolator"),
    ModuleCatalogEntry(ModuleType.HARMONIC_EXCITER, "Glass Prism Air"),
    ModuleCatalogEntry(ModuleType.SHIMMER_VERB, "Glass Octave Verb"),
    ModuleCatalogEntry(ModuleType.COMPRESSOR, "Audacity Comp"),
    ModuleCatalogEntry(ModuleType.GRAPHIC_EQ, "5-Band EQ"),
    ModuleCatalogEntry(ModuleType.LIMITER, "Peak Limiter"),
    ModuleCatalogEntry(ModuleType.CHORUS_PHASER, "Mod FX"),
    ModuleCatalogEntry(ModuleType.TREMOLO, "LFO Gate"),
    ModuleCatalogEntry(ModuleType.REVERB, "Hall / Room"),
    ModuleCatalogEntry(ModuleType.DELAY, "Echo Line"),
    ModuleCatalogEntry(ModuleType.BITCRUSHER, "Lo-Fi Bits"),
    ModuleCatalogEntry(ModuleType.NOISE_GATE, "Gate Clamp"),
    // Sources & Utilities
    ModuleCatalogEntry(ModuleType.AUDIO_IN, "Multi-In OK"),
    ModuleCatalogEntry(ModuleType.KICK_DRUM, "Single Kick Hit"),
    ModuleCatalogEntry(ModuleType.AUDIO_FILE, "MP3/WAV/Samples"),
    ModuleCatalogEntry(ModuleType.AC_GENERATOR, "AC Wave"),
    ModuleCatalogEntry(ModuleType.OSCILLATOR, "Synth VCO"),
    ModuleCatalogEntry(ModuleType.LFO, "0.1–20 Hz"),
    ModuleCatalogEntry(ModuleType.ENVELOPE, "ADSR VCA"),
    ModuleCatalogEntry(ModuleType.FILTER, "LPF/HPF/BPF"),
    ModuleCatalogEntry(ModuleType.BASS, "Low Shelf"),
    ModuleCatalogEntry(ModuleType.TREBLE, "High Shelf"),
    ModuleCatalogEntry(ModuleType.VOLUME_CONTROL, "In [Vol] Out"),
    ModuleCatalogEntry(ModuleType.MIXER, "2–6 Ch Mix"),
    ModuleCatalogEntry(ModuleType.SIGNAL_SPLITTER, "1→2 Divider"),
    ModuleCatalogEntry(ModuleType.AUDIO_OUT, "Stereo L/R Out"),
  )

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddModuleBottomSheet(
  customAmps: List<CustomAmpDefinition> = emptyList(),
  onDismiss: () -> Unit,
  onSelectModule: (ModuleType) -> Unit,
  onSelectVisualizerStyle: (VisualizerStyle) -> Unit = { onSelectModule(ModuleType.VISUALIZER) },
  onSelectCustomAmp: (CustomAmpDefinition) -> Unit = {},
  onOpenCustomAmpMaker: () -> Unit = {},
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var selectedTab by remember { mutableStateOf(CatalogFilterTab.ALL) }

  val filteredCatalog =
    remember(selectedTab) {
      when (selectedTab) {
        CatalogFilterTab.ALL -> moduleCatalog
        CatalogFilterTab.SPEAKERS_VIS ->
          moduleCatalog.filter { it.type.category == ModuleCategory.SPEAKER_VIS }
        CatalogFilterTab.AMPS ->
          moduleCatalog.filter { it.type.category == ModuleCategory.AMPLIFIER }
        CatalogFilterTab.PARTS ->
          moduleCatalog.filter { it.type.category == ModuleCategory.PASSIVE }
        CatalogFilterTab.STUDIO_FX ->
          moduleCatalog.filter {
            it.type == ModuleType.SMOOTHER ||
              it.type == ModuleType.HARMONIC_EXCITER ||
              it.type == ModuleType.SHIMMER_VERB ||
              it.type == ModuleType.STEREO_DIVIDER ||
              it.type == ModuleType.COMPRESSOR ||
              it.type == ModuleType.GRAPHIC_EQ ||
              it.type == ModuleType.LIMITER ||
              it.type == ModuleType.CHORUS_PHASER ||
              it.type == ModuleType.TREMOLO ||
              it.type == ModuleType.REVERB ||
              it.type == ModuleType.DELAY ||
              it.type == ModuleType.BITCRUSHER ||
              it.type == ModuleType.NOISE_GATE ||
              it.type == ModuleType.FILTER ||
              it.type == ModuleType.BASS ||
              it.type == ModuleType.TREBLE
          }
        CatalogFilterTab.SOURCES ->
          moduleCatalog.filter {
            it.type.category == ModuleCategory.SOURCE ||
              it.type.category == ModuleCategory.MODULATION ||
              it.type.category == ModuleCategory.UTILITY ||
              it.type.category == ModuleCategory.IO
          }
      }
    }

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

      // Clickable Category Filter Tabs (no hidden horizontal drag needed)
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
      ) {
        CatalogFilterTab.entries.forEach { tab ->
          FilterChip(
            selected = selectedTab == tab,
            onClick = { selectedTab = tab },
            label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = PhosphorCyan.copy(alpha = 0.18f),
                selectedLabelColor = PhosphorCyan,
              ),
          )
        }
      }

      Spacer(Modifier.height(4.dp))
      LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 104.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().height(400.dp),
      ) {
        // User's Custom Amp SubCircuit ICs
        if (selectedTab == CatalogFilterTab.ALL || selectedTab == CatalogFilterTab.AMPS) {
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
        }

        // Standard Parts, Woofers, Visualizers & Amplifiers Grid
        items(filteredCatalog, key = { "${it.type.name}_${it.visStyle?.name ?: ""}" }) { item ->
          val accent = CircuitGeometry.accentColorFor(item.type)
          val surface = CircuitGeometry.cardSurfaceColorFor(item.type, selected = false)
          val displayTitle = item.visStyle?.label ?: item.type.title
          val tagSuffix = item.visStyle?.name?.lowercase()?.let { "_$it" } ?: ""
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .neuRaised(cornerRadius = 12.dp, elevation = 3.dp, surfaceColor = surface)
                .border(0.8.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .testTag("add_module_${item.type.name.lowercase()}$tagSuffix")
                .clickable {
                  if (item.visStyle != null) {
                    onSelectVisualizerStyle(item.visStyle)
                  } else {
                    onSelectModule(item.type)
                  }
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
                text = displayTitle,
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
