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
import androidx.compose.material3.ExperimentalMaterial3Api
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
  val summary: String,
)

private val moduleCatalog =
  listOf(
    ModuleCatalogEntry(ModuleType.AUDIO_FILE, "MP3 / WAV file audio source + loop/speed"),
    ModuleCatalogEntry(ModuleType.AC_GENERATOR, "AC Sine/Sq/Tri/Saw/Pulse wave gen (0.5–5kHz)"),
    ModuleCatalogEntry(ModuleType.RESISTOR, "Resistor (100 Ω – 50 kΩ) voltage divider"),
    ModuleCatalogEntry(ModuleType.CAPACITOR_NP, "Non-polarized Cap (nF–µF) HPF / LPF"),
    ModuleCatalogEntry(ModuleType.CAPACITOR_POL, "Polarized Electrolytic Cap (+ → - / - → +)"),
    ModuleCatalogEntry(ModuleType.INDUCTOR, "Inductor coil (1–500 mH) Choke / Shunt"),
    ModuleCatalogEntry(ModuleType.NPN_TRANSISTOR, "NPN BJT (C/B/E) bias amp & overdrive"),
    ModuleCatalogEntry(ModuleType.OSCILLATOR, "Synth VCO: Sine, Saw, Square, Tri + FM"),
    ModuleCatalogEntry(ModuleType.FILTER, "Resonant VCF: LPF / HPF / BPF + Cutoff CV"),
    ModuleCatalogEntry(ModuleType.BASS, "Low-shelf Bass EQ (-18 to +18 dB)"),
    ModuleCatalogEntry(ModuleType.TREBLE, "High-shelf Treble EQ (-18 to +18 dB)"),
    ModuleCatalogEntry(ModuleType.ENVELOPE, "ADSR VCA & Envelope CV Generator"),
    ModuleCatalogEntry(ModuleType.LFO, "Sub-audio LFO modulator (0.1–20 Hz)"),
    ModuleCatalogEntry(ModuleType.MIXER, "2-channel summing signal mixer"),
    ModuleCatalogEntry(ModuleType.DELAY, "Echo / feedback delay line"),
    ModuleCatalogEntry(ModuleType.AUDIO_IN, "Main Audio Input (Mic / MP3 / Pluck / Noise)"),
    ModuleCatalogEntry(ModuleType.AUDIO_OUT, "Main Audio Output (Master Speaker Pin)"),
  )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddModuleBottomSheet(
  onDismiss: () -> Unit,
  onSelectModule: (ModuleType) -> Unit,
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
        text = "ADD CIRCUIT COMPONENT",
        style = MaterialTheme.typography.titleMedium,
        color = InkPrimary,
      )
      Text(
        text = "Tap any electronic component or synth module to place it on the bench.",
        style = MaterialTheme.typography.bodyMedium,
        color = InkSecondary,
      )
      Spacer(Modifier.height(12.dp))
      LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 156.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().height(380.dp),
      ) {
        items(moduleCatalog) { item ->
          val accent = CircuitGeometry.accentColorFor(item.type)
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .neuRaised(cornerRadius = 14.dp, elevation = 4.dp, surfaceColor = LabSurface)
                .clip(RoundedCornerShape(14.dp))
                .testTag("add_module_${item.type.name.lowercase()}")
                .clickable {
                  onSelectModule(item.type)
                  onDismiss()
                },
          ) {
            Column(modifier = Modifier.padding(12.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                  modifier =
                    Modifier
                      .size(9.dp)
                      .clip(RoundedCornerShape(3.dp))
                      .background(accent)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                  text = item.type.title,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = InkPrimary,
                )
              }
              Spacer(Modifier.height(4.dp))
              Text(
                text = item.summary,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp),
                color = InkSecondary,
              )
            }
          }
        }
      }
      Spacer(Modifier.height(12.dp))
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
        text = "Load an analog electronics bench or modular synth patch.",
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
                  elevation = 4.dp,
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
        .neuRaised(cornerRadius = 14.dp, elevation = 5.dp, surfaceColor = LabSurface),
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
