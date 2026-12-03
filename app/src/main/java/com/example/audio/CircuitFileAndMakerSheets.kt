package com.example.audio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LabBgDeep
import com.example.ui.theme.LabInset
import com.example.ui.theme.LabSurface
import com.example.ui.theme.LabSurfaceElevated
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalMagenta
import com.example.ui.theme.neuInset
import com.example.ui.theme.neuRaised
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Composable
fun SaveCircuitDialog(
  initialName: String,
  isSaveAs: Boolean,
  pendingOverwriteName: String?,
  onDismiss: () -> Unit,
  onAttemptSave: (String) -> Unit,
  onConfirmOverwrite: () -> Unit,
  onCancelOverwrite: () -> Unit,
) {
  var nameInput by remember(initialName, isSaveAs) { mutableStateOf(initialName) }

  if (pendingOverwriteName != null) {
    AlertDialog(
      onDismissRequest = onCancelOverwrite,
      containerColor = LabSurfaceElevated,
      icon = {
        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = SignalAmber)
      },
      title = {
        Text("Overwrite Existing Save?", color = InkPrimary, style = MaterialTheme.typography.titleMedium)
      },
      text = {
        Text(
          "Same file exists (\"$pendingOverwriteName.wvc\"). Do you want to overwrite it?",
          color = InkSecondary,
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onConfirmOverwrite()
            onDismiss()
          },
          colors = ButtonDefaults.buttonColors(containerColor = SignalAmber, contentColor = Color.White),
          modifier = Modifier.testTag("confirm_overwrite_button"),
        ) {
          Text("Overwrite")
        }
      },
      dismissButton = {
        TextButton(onClick = onCancelOverwrite) {
          Text("Rename", color = InkSecondary)
        }
      },
    )
    return
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = LabSurfaceElevated,
    icon = {
      Icon(Icons.Rounded.Save, contentDescription = null, tint = PhosphorCyan)
    },
    title = {
      Text(
        text = if (isSaveAs) "Save Circuit As" else "Save Circuit",
        color = InkPrimary,
        style = MaterialTheme.typography.titleMedium,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = nameInput,
          onValueChange = { nameInput = it },
          singleLine = true,
          label = { Text("Circuit Name (.wvc)") },
          modifier = Modifier.fillMaxWidth().testTag("save_name_input"),
        )
        Text(
          text = "Saved privately in app storage as .wvc",
          style = MaterialTheme.typography.labelSmall,
          color = InkMuted,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onAttemptSave(nameInput) },
        enabled = nameInput.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = PhosphorCyan, contentColor = Color.White),
        modifier = Modifier.testTag("confirm_save_button"),
      ) {
        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel", color = InkSecondary)
      }
    },
  )
}

@Composable
fun UnsavedChangesWarningDialog(
  circuitName: String,
  actionLabel: String,
  clearActionText: String = "Clear & Open New",
  onSaveAndContinue: () -> Unit,
  onDiscardAndContinue: () -> Unit,
  onCancel: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onCancel,
    containerColor = LabSurfaceElevated,
    icon = {
      Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = SignalAmber)
    },
    title = {
      Text(
        text = "Unsaved Changes",
        color = InkPrimary,
        style = MaterialTheme.typography.titleMedium,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Your existing work in \"$circuitName\" has unsaved edits. What would you like to do before you $actionLabel?",
          color = InkSecondary,
          style = MaterialTheme.typography.bodyMedium,
        )
        Column(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Button(
            onClick = onSaveAndContinue,
            colors = ButtonDefaults.buttonColors(containerColor = PhosphorCyan, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("unsaved_save_continue_button"),
          ) {
            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Save", maxLines = 1)
          }
          Button(
            onClick = onDiscardAndContinue,
            colors = ButtonDefaults.buttonColors(containerColor = SignalMagenta.copy(alpha = 0.14f), contentColor = SignalMagenta),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("unsaved_discard_button"),
          ) {
            Text(clearActionText, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = onCancel,
        modifier = Modifier.height(48.dp).testTag("unsaved_cancel_button"),
      ) {
        Text("Cancel", color = InkSecondary)
      }
    },
  )
}

@Composable
fun ExportAudioDialog(
  defaultFileName: String,
  audioOutConnected: Boolean,
  exporting: Boolean,
  onDismiss: () -> Unit,
  onDownloadWav: (fileName: String, durationSec: Float) -> Unit,
  onShareWav: (fileName: String, durationSec: Float) -> Unit,
) {
  var nameInput by remember(defaultFileName) { mutableStateOf(defaultFileName) }
  var selectedDuration by remember { mutableStateOf(6f) }
  val durations = listOf(3f, 6f, 12f, 20f)

  AlertDialog(
    onDismissRequest = { if (!exporting) onDismiss() },
    containerColor = LabSurfaceElevated,
    icon = {
      Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = SignalEmerald)
    },
    title = {
      Text("Export Audio Output (.wav)", color = InkPrimary, style = MaterialTheme.typography.titleMedium)
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!audioOutConnected) {
          Text(
            text = "Warning: No wire is connected to Audio Output yet, so exported WAV may be silent.",
            style = MaterialTheme.typography.labelSmall,
            color = SignalAmber,
          )
        }
        OutlinedTextField(
          value = nameInput,
          onValueChange = { nameInput = it },
          singleLine = true,
          enabled = !exporting,
          label = { Text("WAV File Name") },
          modifier = Modifier.fillMaxWidth().testTag("export_wav_name_input"),
        )
        Text("Render Duration (44.1 kHz 16-bit PCM)", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          durations.forEach { d ->
            FilterChip(
              selected = selectedDuration == d,
              enabled = !exporting,
              onClick = { selectedDuration = d },
              label = { Text("${d.toInt()}s") },
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = SignalEmerald.copy(alpha = 0.2f),
                  selectedLabelColor = SignalEmerald,
                ),
            )
          }
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Button(
            onClick = { onDownloadWav(nameInput, selectedDuration) },
            enabled = nameInput.isNotBlank() && !exporting,
            colors = ButtonDefaults.buttonColors(containerColor = SignalEmerald, contentColor = Color.White),
            modifier = Modifier.weight(1f).testTag("export_wav_download_button"),
          ) {
            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (exporting) "..." else "Download")
          }
          Button(
            onClick = { onShareWav(nameInput, selectedDuration) },
            enabled = nameInput.isNotBlank() && !exporting,
            colors = ButtonDefaults.buttonColors(containerColor = PhosphorCyan, contentColor = Color.White),
            modifier = Modifier.weight(1f).testTag("export_wav_share_button"),
          ) {
            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Share")
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss, enabled = !exporting) {
        Text("Close", color = InkSecondary)
      }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedCircuitsBottomSheet(
  savedCircuits: List<SavedCircuitSummary>,
  activeFileName: String?,
  onDismiss: () -> Unit,
  onNewBlank: () -> Unit,
  onImportWvc: () -> Unit,
  onOpen: (String) -> Unit,
  onExportWvc: (String) -> Unit,
  onDownloadWvc: (String) -> Unit,
  onDelete: (String) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val formatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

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
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("SAVED CIRCUITS (.wvc)", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
          Text("App storage library", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          IconButton(
            onClick = {
              onNewBlank()
              onDismiss()
            },
            modifier =
              Modifier
                .size(44.dp)
                .neuInset(cornerRadius = 10.dp, fillColor = LabInset)
                .testTag("sheet_new_blank_button"),
          ) {
            Icon(Icons.Rounded.NoteAdd, contentDescription = "New Blank Circuit", tint = PhosphorCyan)
          }
          IconButton(
            onClick = {
              onImportWvc()
              onDismiss()
            },
            modifier =
              Modifier
                .size(44.dp)
                .neuInset(cornerRadius = 10.dp, fillColor = LabInset)
                .testTag("sheet_import_wvc_button"),
          ) {
            Icon(Icons.Rounded.FileUpload, contentDescription = "Import .wvc", tint = SignalEmerald)
          }
        }
      }

      Spacer(Modifier.height(12.dp))

      if (savedCircuits.isEmpty()) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier
              .fillMaxWidth()
              .height(130.dp)
              .neuInset(cornerRadius = 14.dp, fillColor = LabInset),
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = InkMuted, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(6.dp))
            Text("No saved circuits yet", style = MaterialTheme.typography.labelLarge, color = InkSecondary)
            Text("Tap Save icon on top bar to store a .wvc circuit", style = MaterialTheme.typography.labelSmall, color = InkMuted)
          }
        }
      } else {
        LazyColumn(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
        ) {
          items(savedCircuits, key = { it.fileName }) { item ->
            val isActive = item.fileName == activeFileName
            var menuExpanded by remember { mutableStateOf(false) }

            Box(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .neuRaised(
                    cornerRadius = 14.dp,
                    elevation = 3.dp,
                    surfaceColor = if (isActive) LabSurfaceElevated else LabSurface,
                  )
                  .then(
                    if (isActive) Modifier.border(1.4.dp, PhosphorCyan, RoundedCornerShape(14.dp))
                    else Modifier
                  )
                  .clip(RoundedCornerShape(14.dp))
                  .clickable {
                    onOpen(item.fileName)
                    onDismiss()
                  }
                  .testTag("saved_row_${item.fileName}"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
              ) {
                // [Save icon]
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier
                      .size(38.dp)
                      .neuInset(cornerRadius = 10.dp, fillColor = PhosphorCyan.copy(alpha = 0.14f)),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Save,
                    contentDescription = "Saved Circuit",
                    tint = PhosphorCyan,
                    modifier = Modifier.size(20.dp),
                  )
                }

                Spacer(Modifier.width(10.dp))

                // (Circuit name)
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isActive) PhosphorCyan else InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${item.moduleCount} mods • ${item.wireCount} wires • ${formatter.format(Date(item.updatedAtMs))}",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary,
                    maxLines = 1,
                  )
                }

                // (3dots: Delete, Export as .wvc, Download, Open)
                Box {
                  IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(44.dp).testTag("menu_${item.fileName}"),
                  ) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "More Actions", tint = InkPrimary)
                  }
                  DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = LabSurfaceElevated,
                  ) {
                    DropdownMenuItem(
                      text = { Text("Open", color = InkPrimary) },
                      leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = PhosphorCyan) },
                      onClick = {
                        menuExpanded = false
                        onOpen(item.fileName)
                        onDismiss()
                      },
                    )
                    DropdownMenuItem(
                      text = { Text("Export as .wvc", color = InkPrimary) },
                      leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null, tint = SignalAmber) },
                      onClick = {
                        menuExpanded = false
                        onExportWvc(item.fileName)
                      },
                    )
                    DropdownMenuItem(
                      text = { Text("Download", color = InkPrimary) },
                      leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null, tint = SignalEmerald) },
                      onClick = {
                        menuExpanded = false
                        onDownloadWvc(item.fileName)
                      },
                    )
                    DropdownMenuItem(
                      text = { Text("Delete", color = SignalMagenta) },
                      leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = SignalMagenta) },
                      onClick = {
                        menuExpanded = false
                        onDelete(item.fileName)
                      },
                    )
                  }
                }
              }
            }
          }
        }
      }
      Spacer(Modifier.height(14.dp))
    }
  }
}

private val makerStagePalette =
  listOf(
    ModuleType.PREAMP,
    ModuleType.CLASS_A_AMP,
    ModuleType.CLASS_D_AMP,
    ModuleType.FUZZ_AMP,
    ModuleType.DIODE_CLIPPER,
    ModuleType.VOLUME_CONTROL,
    ModuleType.PITCH_SHIFTER,
    ModuleType.BASS,
    ModuleType.TREBLE,
    ModuleType.FILTER,
    ModuleType.TRANSFORMER,
    ModuleType.SPEAKER_CAB,
    ModuleType.REVERB,
    ModuleType.DELAY,
  )

private val customAmpAccentSwatches =
  listOf(
    0xFF008DA8L,
    0xFFB45309L,
    0xFFC2410CL,
    0xFFBE123CL,
    0xFF6D28D9L,
    0xFF0D9462L,
    0xFF4338CAL,
  )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomAmpMakerBottomSheet(
  customAmps: List<CustomAmpDefinition>,
  canPackageCurrentBench: Boolean,
  onDismiss: () -> Unit,
  onBuildCustomAmp: (CustomAmpDefinition) -> Unit,
  onPackageCurrentBench: (name: String, accentArgb: Long) -> CustomAmpDefinition?,
  onDropExistingAmp: (CustomAmpDefinition) -> Unit,
  onDeleteCustomAmp: (String) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var builderTab by remember { mutableIntStateOf(0) } // 0 = Stage Builder, 1 = From Bench (SubCircuit)
  var ampName by remember { mutableStateOf("My Studio Stack") }
  var selectedSwatch by remember { mutableStateOf(customAmpAccentSwatches.first()) }
  var inputCount by remember { mutableIntStateOf(1) }
  var outputCount by remember { mutableIntStateOf(1) }

  val stages = remember {
    mutableStateListOf(
      ModuleType.PREAMP,
      ModuleType.BASS,
      ModuleType.DIODE_CLIPPER,
      ModuleType.SPEAKER_CAB,
    )
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = LabBgDeep,
    contentColor = InkPrimary,
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier =
        Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Rounded.Memory, contentDescription = null, tint = Color(selectedSwatch.toInt()))
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text("CUSTOM AMPLIFIER MAKER", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
          Text("Create reusable SubCircuit Amp ICs (CircuitJS style)", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
          Icon(Icons.Rounded.Close, contentDescription = "Close", tint = InkSecondary)
        }
      }

      // Mode Chips
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
          selected = builderTab == 0,
          onClick = { builderTab = 0 },
          label = { Text("Stage Builder") },
          colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PhosphorCyan.copy(alpha = 0.18f), selectedLabelColor = PhosphorCyan),
        )
        FilterChip(
          selected = builderTab == 1,
          onClick = { builderTab = 1 },
          enabled = canPackageCurrentBench,
          label = { Text("SubCircuit From Bench") },
          colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SignalAmber.copy(alpha = 0.18f), selectedLabelColor = SignalAmber),
        )
      }

      // Name & Color Row
      OutlinedTextField(
        value = ampName,
        onValueChange = { ampName = it },
        singleLine = true,
        label = { Text("Amplifier IC Name") },
        modifier = Modifier.fillMaxWidth().testTag("custom_amp_name_input"),
      )

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Color", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
        customAmpAccentSwatches.forEach { argb ->
          val c = Color(argb.toInt())
          val active = selectedSwatch == argb
          Box(
            modifier =
              Modifier
                .size(if (active) 28.dp else 22.dp)
                .clip(CircleShape)
                .background(c)
                .then(if (active) Modifier.border(2.5.dp, Color.White, CircleShape) else Modifier)
                .clickable { selectedSwatch = argb }
          )
        }
      }

      if (builderTab == 0) {
        // I/O Pin counts
        Row(
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.neuInset(cornerRadius = 10.dp, fillColor = LabInset).padding(horizontal = 6.dp),
          ) {
            Text("IN:", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
            IconButton(onClick = { if (inputCount > 1) inputCount-- }, modifier = Modifier.size(34.dp)) {
              Icon(Icons.Rounded.Remove, contentDescription = "Fewer inputs", modifier = Modifier.size(16.dp))
            }
            Text("$inputCount", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
            IconButton(onClick = { if (inputCount < 3) inputCount++ }, modifier = Modifier.size(34.dp)) {
              Icon(Icons.Rounded.Add, contentDescription = "More inputs", modifier = Modifier.size(16.dp))
            }
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.neuInset(cornerRadius = 10.dp, fillColor = LabInset).padding(horizontal = 6.dp),
          ) {
            Text("OUT:", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
            IconButton(onClick = { if (outputCount > 1) outputCount-- }, modifier = Modifier.size(34.dp)) {
              Icon(Icons.Rounded.Remove, contentDescription = "Fewer outputs", modifier = Modifier.size(16.dp))
            }
            Text("$outputCount", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
            IconButton(onClick = { if (outputCount < 2) outputCount++ }, modifier = Modifier.size(34.dp)) {
              Icon(Icons.Rounded.Add, contentDescription = "More outputs", modifier = Modifier.size(16.dp))
            }
          }
        }

        // Current Internal Stage Chain
        Text("INTERNAL SIGNAL CHAIN (${stages.size} STAGES)", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
        Column(
          verticalArrangement = Arrangement.spacedBy(5.dp),
          modifier =
            Modifier
              .fillMaxWidth()
              .neuInset(cornerRadius = 12.dp, fillColor = LabInset)
              .padding(8.dp),
        ) {
          stages.forEachIndexed { idx, stType ->
            val stAccent = CircuitGeometry.accentColorFor(stType)
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier
                  .fillMaxWidth()
                  .neuRaised(cornerRadius = 10.dp, elevation = 2.dp, surfaceColor = LabSurfaceElevated)
                  .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
              Text("${idx + 1}.", style = MaterialTheme.typography.labelSmall, color = InkMuted)
              Spacer(Modifier.width(6.dp))
              ComponentBadgeGlyph(type = stType, accent = stAccent)
              Spacer(Modifier.width(6.dp))
              Text(stType.title, style = MaterialTheme.typography.labelMedium, color = InkPrimary, modifier = Modifier.weight(1f))
              if (idx > 0) {
                IconButton(
                  onClick = {
                    val tmp = stages[idx]
                    stages[idx] = stages[idx - 1]
                    stages[idx - 1] = tmp
                  },
                  modifier = Modifier.size(32.dp),
                ) {
                  Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move Up", modifier = Modifier.size(16.dp))
                }
              }
              if (idx < stages.lastIndex) {
                IconButton(
                  onClick = {
                    val tmp = stages[idx]
                    stages[idx] = stages[idx + 1]
                    stages[idx + 1] = tmp
                  },
                  modifier = Modifier.size(32.dp),
                ) {
                  Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move Down", modifier = Modifier.size(16.dp))
                }
              }
              if (stages.size > 1) {
                IconButton(onClick = { stages.removeAt(idx) }, modifier = Modifier.size(32.dp)) {
                  Icon(Icons.Rounded.Close, contentDescription = "Remove Stage", tint = SignalMagenta, modifier = Modifier.size(16.dp))
                }
              }
            }
          }
        }

        // Quick Add Stage Chips
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
          makerStagePalette.forEach { stType ->
            val stAccent = CircuitGeometry.accentColorFor(stType)
            FilterChip(
              selected = false,
              onClick = { if (stages.size < 8) stages.add(stType) },
              leadingIcon = { ComponentBadgeGlyph(type = stType, accent = stAccent, modifier = Modifier.size(14.dp)) },
              label = { Text("+ ${stType.shortTag}", style = MaterialTheme.typography.labelSmall) },
            )
          }
        }

        Button(
          onClick = {
            val def = buildDefinitionFromStages(ampName, selectedSwatch, inputCount, outputCount, stages.toList())
            onBuildCustomAmp(def)
            onDismiss()
          },
          enabled = ampName.isNotBlank() && stages.isNotEmpty(),
          colors = ButtonDefaults.buttonColors(containerColor = Color(selectedSwatch.toInt()), contentColor = Color.White),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("build_custom_amp_button"),
        ) {
          Icon(Icons.Rounded.Memory, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Create & Drop Custom Amp IC")
        }
      } else {
        Text(
          text = "Packages all modules and wires currently on your bench (between Audio In and Audio Out) into a compact SubCircuit IC block.",
          style = MaterialTheme.typography.bodyMedium,
          color = InkSecondary,
        )
        Button(
          onClick = {
            val packaged = onPackageCurrentBench(ampName, selectedSwatch)
            if (packaged != null) {
              onBuildCustomAmp(packaged)
              onDismiss()
            }
          },
          enabled = ampName.isNotBlank() && canPackageCurrentBench,
          colors = ButtonDefaults.buttonColors(containerColor = SignalAmber, contentColor = Color.White),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("package_subcircuit_button"),
        ) {
          Icon(Icons.Rounded.Memory, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Package Bench as SubCircuit")
        }
      }

      if (customAmps.isNotEmpty()) {
        Spacer(Modifier.height(4.dp))
        Text("MY CUSTOM AMP LIBRARY", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
        customAmps.forEach { def ->
          val accent = Color(def.accentArgb.toInt())
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier
                .fillMaxWidth()
                .neuRaised(cornerRadius = 12.dp, elevation = 2.dp, surfaceColor = LabSurface)
                .border(0.8.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                  onDropExistingAmp(def)
                  onDismiss()
                }
                .padding(horizontal = 10.dp, vertical = 8.dp),
          ) {
            ComponentBadgeGlyph(type = ModuleType.CUSTOM_AMP, accent = accent)
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(def.name, style = MaterialTheme.typography.labelLarge, color = InkPrimary)
              Text(
                "${def.internalModules.size} stages • ${def.inputCount} in → ${def.outputCount} out",
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary,
              )
            }
            IconButton(onClick = { onDeleteCustomAmp(def.id) }, modifier = Modifier.size(38.dp)) {
              Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Custom Amp", tint = SignalMagenta)
            }
          }
        }
      }
      Spacer(Modifier.height(10.dp))
    }
  }
}

private fun buildDefinitionFromStages(
  name: String,
  accentArgb: Long,
  inputCount: Int,
  outputCount: Int,
  stageTypes: List<ModuleType>,
): CustomAmpDefinition {
  val internalModules = ArrayList<SynthModule>(stageTypes.size + 1)
  val internalWires = ArrayList<WireConnection>()

  // Always add an internal Mixer at the front if inputCount > 1 so multi-inputs sum cleanly
  val frontInTargets = ArrayList<SubPortTarget>()
  val startModuleIndex: Int

  if (inputCount > 1) {
    val mixId = "sub_mix"
    val mixMod =
      SynthModule(
        id = mixId,
        type = ModuleType.MIXER,
        x = 0f,
        y = 0f,
        params = defaultParamsFor(ModuleType.MIXER).copy(mixerChannels = inputCount),
      )
    internalModules.add(mixMod)
    for (i in 1..inputCount) {
      frontInTargets.add(SubPortTarget(mixId, "in_$i"))
    }
    startModuleIndex = 0
  } else {
    startModuleIndex = -1
  }

  var prevId: String? = if (inputCount > 1) "sub_mix" else null
  var prevOutPort = "out"

  stageTypes.forEachIndexed { idx, type ->
    val id = "stg_${idx}_${type.shortTag.lowercase()}"
    val mod = SynthModule(id = id, type = type, x = idx * 140f, y = 0f)
    internalModules.add(mod)

    val inPort =
      mod.ports.firstOrNull { it.direction == PortDirection.INPUT && it.kind == PortSignalKind.AUDIO }?.id
        ?: mod.ports.firstOrNull { it.direction == PortDirection.INPUT }?.id
        ?: "in"

    if (idx == 0 && inputCount == 1) {
      frontInTargets.add(SubPortTarget(id, inPort))
    } else if (prevId != null) {
      internalWires.add(WireConnection("sw_$idx", prevId!!, prevOutPort, id, inPort))
    }

    prevId = id
    prevOutPort =
      mod.ports.firstOrNull { it.direction == PortDirection.OUTPUT && it.kind == PortSignalKind.AUDIO }?.id
        ?: mod.ports.firstOrNull { it.direction == PortDirection.OUTPUT }?.id
        ?: "out"
  }

  val inputRoutes =
    (1..inputCount).associate { idx ->
      val target = frontInTargets.getOrElse(idx - 1) { frontInTargets.first() }
      "in_$idx" to listOf(target)
    }

  val lastMod = internalModules.last()
  val allOuts = lastMod.ports.filter { it.direction == PortDirection.OUTPUT }
  val outputRoutes =
    (1..outputCount).associate { idx ->
      val port = allOuts.getOrElse(idx - 1) { allOuts.first() }
      "out_$idx" to SubPortTarget(lastMod.id, port.id)
    }

  return CustomAmpDefinition(
    id = "camp_${UUID.randomUUID().toString().take(8)}",
    name = name.trim().ifBlank { "Custom Amp" },
    shortTag = "SUB",
    accentArgb = accentArgb,
    inputCount = inputCount,
    outputCount = outputCount,
    inputLabels = (1..inputCount).map { "IN $it" },
    outputLabels = (1..outputCount).map { if (it == 1) "OUT" else "OUT $it" },
    internalModules = internalModules,
    internalWires = internalWires,
    inputRoutes = inputRoutes,
    outputRoutes = outputRoutes,
  )
}
