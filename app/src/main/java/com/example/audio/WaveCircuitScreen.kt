package com.example.audio

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SaveAs
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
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
import com.example.ui.theme.neuInset
import com.example.ui.theme.neuRaised
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun WaveCircuitScreen() {
  val context = LocalContext.current
  val viewModel: CircuitViewModel = viewModel(factory = CircuitViewModel.factory(context))
  val storage = remember(context) { CircuitStorage.fromContext(context) }
  val scope = rememberCoroutineScope()

  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()

  var showAddSheet by remember { mutableStateOf(false) }
  var showPresetsSheet by remember { mutableStateOf(false) }
  var showSavedSheet by remember { mutableStateOf(false) }
  var showCustomAmpMaker by remember { mutableStateOf(false) }
  var showExportAudioDialog by remember { mutableStateOf(false) }
  var exportingAudio by remember { mutableStateOf(false) }
  var saveDialogMode by remember { mutableStateOf<String?>(null) } // "save" or "save_as"
  var continueUnsavedAfterSave by remember { mutableStateOf(false) }

  var pendingFileTargetModuleId by remember { mutableStateOf<String?>(null) }
  var pendingDownloadFileName by remember { mutableStateOf<String?>(null) }
  var pendingExportWavBytes by remember { mutableStateOf<ByteArray?>(null) }

  val micPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      viewModel.onMicPermissionResult(granted)
    }

  val audioFilePickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      val targetId = pendingFileTargetModuleId ?: uiState.selectedModuleId
      if (uri != null && targetId != null) {
        viewModel.loadAudioFileForModule(context, targetId, uri)
      }
      pendingFileTargetModuleId = null
    }

  val importWvcLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        viewModel.importWvcFromUri(context, uri)
      }
    }

  val saveWvcDocumentLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
      val fn = pendingDownloadFileName
      if (uri != null && fn != null) {
        val ok = CircuitFileIo.exportWvcToUri(context, storage, fn, uri)
        viewModel.setStatusHint(if (ok) "Saved $fn" else "Export failed")
      }
      pendingDownloadFileName = null
    }

  val saveWavDocumentLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/wav")) { uri ->
      val bytes = pendingExportWavBytes
      if (uri != null && bytes != null) {
        val ok = AudioExporter.exportWavToUri(context, uri, bytes)
        viewModel.setStatusHint(if (ok) "Exported WAV audio" else "WAV export failed")
      }
      pendingExportWavBytes = null
    }

  LaunchedEffect(uiState.pendingImportPickerTrigger) {
    if (uiState.pendingImportPickerTrigger > 0) {
      importWvcLauncher.launch(arrayOf("*/*"))
    }
  }

  LaunchedEffect(Unit) {
    val granted =
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    if (granted) {
      viewModel.onMicPermissionResult(true)
    }
  }

  LaunchedEffect(uiState.statusHint, uiState.pendingPort) {
    if (uiState.statusHint != null && uiState.pendingPort == null) {
      delay(2600L)
      viewModel.clearHint()
    }
  }

  Scaffold(
    containerColor = LabBgDeep,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      // Full-bleed 2D Interactive Circuit Canvas
      CircuitCanvas(
        uiState = uiState,
        telemetryFlow = viewModel.telemetry,
        onPanZoom = viewModel::panAndZoom,
        onSelectModule = viewModel::selectModule,
        onSelectWire = viewModel::selectWire,
        onMoveModule = viewModel::moveModule,
        onPortTapped = viewModel::onPortTapped,
        onConnectPorts = viewModel::connectPorts,
        onRemoveWire = viewModel::removeWire,
        onTriggerEnvelope = viewModel::triggerEnvelope,
        onCycleSwitch = viewModel::cycleSwitchMode,
        onToggleFilePlaying = viewModel::setAudioFilePlaying,
        onReplaceWire = viewModel::replaceWire,
        modifier = Modifier.fillMaxSize().testTag("circuit_canvas"),
      )

      // Top Compact Icon-Driven Studio Bar + Oscilloscope
      Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier =
          Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp),
      ) {
        CompactTopStudioBar(
          circuitName = uiState.activePresetName,
          hasUnsavedChanges = uiState.hasUnsavedChanges,
          canUndo = uiState.canUndo,
          canRedo = uiState.canRedo,
          audioPlaying = uiState.audioPlaying,
          audioOutConnected = telemetry.audioOutConnected,
          showScope = uiState.showScope,
          showKeyboard = uiState.showKeyboard,
          onNewBlank = viewModel::requestNewBlankWithGuard,
          onOpenSaved = {
            viewModel.refreshSavedCircuits()
            showSavedSheet = true
          },
          onImportWvc = viewModel::requestImportWvcWithGuard,
          onSave = { saveDialogMode = "save" },
          onSaveAs = { saveDialogMode = "save_as" },
          onUndo = viewModel::undo,
          onRedo = viewModel::redo,
          onExportAudio = { showExportAudioDialog = true },
          onToggleAudio = viewModel::toggleAudioEngine,
          onToggleScope = viewModel::toggleScope,
          onToggleKeyboard = viewModel::toggleKeyboard,
          onOpenPresets = { showPresetsSheet = true },
          onOpenCustomAmpMaker = { showCustomAmpMaker = true },
          onResetViewport = viewModel::resetViewport,
          onOpenAddModule = { showAddSheet = true },
        )

        AnimatedVisibility(
          visible = uiState.showScope,
          enter = fadeIn(),
          exit = fadeOut(),
        ) {
          OscilloscopeBar(telemetry = telemetry)
        }

        // Status Hint / Pending Wire Pill + Undo/Redo Capsule
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Box(modifier = Modifier.weight(1f)) {
            androidx.compose.animation.AnimatedVisibility(
              visible = uiState.statusHint != null || uiState.pendingPort != null,
              enter = fadeIn(),
              exit = fadeOut(),
            ) {
              Box(
                modifier =
                  Modifier
                    .neuRaised(
                      cornerRadius = 12.dp,
                      elevation = 4.dp,
                      surfaceColor = LabSurfaceElevated,
                    )
                    .then(
                      if (uiState.pendingPort != null) {
                        Modifier.border(1.dp, SignalAmber, RoundedCornerShape(12.dp))
                      } else Modifier
                    ),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                  Text(
                    text = uiState.statusHint ?: "Tap jack to patch",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (uiState.pendingPort != null) SignalAmber else InkPrimary,
                    modifier = Modifier.weight(1f, fill = false),
                  )
                  if (uiState.pendingPort != null) {
                    Spacer(Modifier.width(6.dp))
                    IconButton(
                      onClick = {
                        val p = uiState.pendingPort
                        if (p != null) viewModel.onPortTapped(p)
                      },
                      modifier = Modifier.size(30.dp),
                    ) {
                      Icon(Icons.Rounded.Close, contentDescription = "Cancel Patch", tint = SignalAmber)
                    }
                  }
                }
              }
            }
          }

          Spacer(Modifier.width(8.dp))

          // Undo / Redo Capsule
          Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.neuRaised(
                cornerRadius = 14.dp,
                elevation = 4.dp,
                surfaceColor = LabSurface,
              ),
          ) {
            IconButton(
              onClick = viewModel::undo,
              enabled = uiState.canUndo,
              modifier = Modifier.size(48.dp).testTag("undo_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Undo,
                contentDescription = "Undo",
                tint = if (uiState.canUndo) InkPrimary else InkMuted.copy(alpha = 0.45f),
              )
            }
            IconButton(
              onClick = viewModel::redo,
              enabled = uiState.canRedo,
              modifier = Modifier.size(48.dp).testTag("redo_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Redo,
                contentDescription = "Redo",
                tint = if (uiState.canRedo) InkPrimary else InkMuted.copy(alpha = 0.45f),
              )
            }
          }
        }
      }

      // Right-edge Compact Zoom / Recenter Controls
      Box(
        modifier =
          Modifier
            .align(Alignment.CenterEnd)
            .padding(end = 10.dp)
            .neuRaised(cornerRadius = 14.dp, elevation = 5.dp, surfaceColor = LabSurface),
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          IconButton(
            onClick = { viewModel.adjustZoom(1.18f) },
            modifier = Modifier.size(48.dp).testTag("zoom_in_button"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = "Zoom In", tint = InkPrimary)
          }
          IconButton(
            onClick = { viewModel.adjustZoom(0.84f) },
            modifier = Modifier.size(48.dp).testTag("zoom_out_button"),
          ) {
            Icon(Icons.Rounded.Remove, contentDescription = "Zoom Out", tint = InkPrimary)
          }
          IconButton(
            onClick = viewModel::resetViewport,
            modifier = Modifier.size(48.dp).testTag("reset_view_button"),
          ) {
            Icon(Icons.Rounded.CenterFocusStrong, contentDescription = "Reset View", tint = PhosphorCyan)
          }
        }
      }

      // Bottom Dock: Mini Keyboard + Selected Module Inspector / Wire Bar
      val selectedModule = uiState.modules.find { it.id == uiState.selectedModuleId }
      val selectedWire = uiState.wires.find { it.id == uiState.selectedWireId }

      Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
          Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp),
      ) {
        AnimatedVisibility(visible = uiState.showKeyboard) {
          MiniKeyboardStrip(
            onPlayNote = viewModel::playNote,
            modifier = Modifier.widthIn(max = 620.dp),
          )
        }

        if (selectedWire != null) {
          SelectedWireBar(
            wire = selectedWire,
            modules = uiState.modules,
            onDisconnect = { viewModel.removeWire(selectedWire.id) },
            onClose = { viewModel.selectWire(null) },
            modifier = Modifier.widthIn(max = 620.dp),
          )
        } else if (selectedModule != null) {
          val audioInCount = uiState.modules.count { it.type == ModuleType.AUDIO_IN }
          val canDelete =
            !selectedModule.type.isSingleton &&
              (selectedModule.type != ModuleType.AUDIO_IN || audioInCount > 1)
          ModuleInspectorPanel(
            module = selectedModule,
            canDeleteModule = canDelete,
            micPermissionGranted = uiState.micPermissionGranted,
            decodingFile = selectedModule.id in uiState.decodingModuleIds,
            onRequestMicPermission = {
              micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onPickAudioFile = {
              pendingFileTargetModuleId = selectedModule.id
              audioFilePickerLauncher.launch(
                arrayOf("audio/mpeg", "audio/wav", "audio/x-wav", "audio/*")
              )
            },
            onLoadBuiltInSample = { sampleId ->
              viewModel.loadBuiltInSampleForModule(selectedModule.id, sampleId)
            },
            onRestartAudioFile = { viewModel.restartAudioFile(selectedModule.id) },
            onExportAudio = { showExportAudioDialog = true },
            onUpdateParams = { transform ->
              viewModel.updateModuleParams(selectedModule.id, transform)
            },
            onSetMixerChannels = { count ->
              viewModel.setMixerChannels(selectedModule.id, count)
            },
            onOpenCustomAmpMaker = { showCustomAmpMaker = true },
            onTriggerEnvelope = { viewModel.triggerEnvelope(selectedModule.id) },
            onDeleteModule = viewModel::deleteSelectedModule,
            onDuplicateModule = { viewModel.duplicateModule(selectedModule.id) },
            onClose = { viewModel.selectModule(null) },
            telemetry = telemetry,
            onToggleFilePlaying = { playing ->
              viewModel.setAudioFilePlaying(selectedModule.id, playing)
            },
            onSeekAudioFile = { frac ->
              viewModel.seekAudioFile(selectedModule.id, frac)
            },
            modifier = Modifier.widthIn(max = 620.dp),
          )
        }
      }
    }
  }

  // Unsaved Changes Warning Dialog (New Blank, Open Saved, Import .wvc, Load Preset)
  val pendingAction = uiState.pendingUnsavedAction
  if (pendingAction != null && saveDialogMode == null) {
    val (actionLabel, clearActionText) =
      when (pendingAction) {
        UnsavedAction.NewBlank -> "start a blank circuit" to "Clear & Open New"
        is UnsavedAction.OpenSaved -> "open \"${pendingAction.fileName}\"" to "Clear & Open"
        UnsavedAction.ImportWvc -> "import a .wvc circuit" to "Clear & Import"
        is UnsavedAction.LoadPreset -> "load preset \"${pendingAction.preset.name}\"" to "Clear & Load"
      }
    UnsavedChangesWarningDialog(
      circuitName = uiState.activePresetName,
      actionLabel = actionLabel,
      clearActionText = clearActionText,
      onSaveAndContinue = {
        continueUnsavedAfterSave = true
        saveDialogMode = "save"
      },
      onDiscardAndContinue = {
        continueUnsavedAfterSave = false
        viewModel.confirmDiscardAndRunUnsavedAction()
      },
      onCancel = {
        continueUnsavedAfterSave = false
        viewModel.dismissUnsavedWarning()
      },
    )
  }

  // Save / Save As / Overwrite Prompt Dialog
  if (saveDialogMode != null) {
    val isSaveAs = saveDialogMode == "save_as"
    val baseName = uiState.currentSaveDisplayName ?: uiState.activePresetName
    val initialName = if (isSaveAs) "$baseName Copy" else baseName

    SaveCircuitDialog(
      initialName = initialName,
      isSaveAs = isSaveAs,
      pendingOverwriteName = uiState.pendingOverwriteName,
      onDismiss = {
        viewModel.dismissOverwritePrompt()
        saveDialogMode = null
        continueUnsavedAfterSave = false
      },
      onAttemptSave = { enteredName ->
        val savedImmediately = viewModel.requestSaveCircuit(enteredName, forceOverwrite = false)
        if (savedImmediately) {
          saveDialogMode = null
          if (continueUnsavedAfterSave) {
            continueUnsavedAfterSave = false
            viewModel.continuePendingUnsavedActionAfterSave()
          }
        }
      },
      onConfirmOverwrite = {
        viewModel.confirmOverwriteSave()
        if (continueUnsavedAfterSave) {
          continueUnsavedAfterSave = false
          viewModel.continuePendingUnsavedActionAfterSave()
        }
      },
      onCancelOverwrite = viewModel::dismissOverwritePrompt,
    )
  }

  // Export Audio Output (.wav) Dialog
  if (showExportAudioDialog) {
    ExportAudioDialog(
      defaultFileName = uiState.activePresetName,
      audioOutConnected = telemetry.audioOutConnected,
      exporting = exportingAudio,
      onDismiss = { showExportAudioDialog = false },
      onDownloadWav = { fileName, durationSec ->
        exportingAudio = true
        scope.launch {
          val wavBytes = withContext(Dispatchers.IO) { viewModel.renderStereoWavExportBytes(durationSec) }
          val savedName = AudioExporter.sanitizeWavFileName(fileName)
          val downloaded =
            withContext(Dispatchers.IO) {
              AudioExporter.downloadWavToPublicDownloads(context, savedName, wavBytes)
            }
          exportingAudio = false
          showExportAudioDialog = false
          if (downloaded) {
            viewModel.setStatusHint("Saved $savedName to Downloads/WaveCircuit")
          } else {
            pendingExportWavBytes = wavBytes
            saveWavDocumentLauncher.launch(savedName)
          }
        }
      },
      onShareWav = { fileName, durationSec ->
        exportingAudio = true
        scope.launch {
          val wavBytes = withContext(Dispatchers.IO) { viewModel.renderStereoWavExportBytes(durationSec) }
          val savedName = AudioExporter.sanitizeWavFileName(fileName)
          val shared = AudioExporter.shareWavFile(context, savedName, wavBytes)
          exportingAudio = false
          showExportAudioDialog = false
          if (!shared) {
            pendingExportWavBytes = wavBytes
            saveWavDocumentLauncher.launch(savedName)
          }
        }
      },
    )
  }

  // Saved Circuits App Storage Sheet (Open, 3dots: Delete, Export as .wvc, Download, Open)
  if (showSavedSheet) {
    SavedCircuitsBottomSheet(
      savedCircuits = uiState.savedCircuits,
      activeFileName = uiState.currentSaveFileName,
      onDismiss = { showSavedSheet = false },
      onNewBlank = viewModel::requestNewBlankWithGuard,
      onImportWvc = viewModel::requestImportWvcWithGuard,
      onOpen = viewModel::requestOpenSavedWithGuard,
      onExportWvc = { fileName ->
        val shared = CircuitFileIo.shareWvcFile(context, storage, fileName)
        if (!shared) {
          pendingDownloadFileName = fileName
          saveWvcDocumentLauncher.launch(fileName)
        }
      },
      onDownloadWvc = { fileName ->
        val downloaded = CircuitFileIo.downloadWvcToPublicDownloads(context, storage, fileName)
        if (downloaded) {
          viewModel.setStatusHint("Downloaded $fileName to Downloads/WaveCircuit")
        } else {
          pendingDownloadFileName = fileName
          saveWvcDocumentLauncher.launch(fileName)
        }
      },
      onDelete = viewModel::deleteSavedCircuit,
    )
  }

  // Custom Amplifier / SubCircuit Maker
  if (showCustomAmpMaker) {
    val hasBenchParts = uiState.modules.any { !it.type.isSingleton }
    CustomAmpMakerBottomSheet(
      customAmps = uiState.customAmps,
      canPackageCurrentBench = hasBenchParts,
      onDismiss = { showCustomAmpMaker = false },
      onBuildCustomAmp = { def -> viewModel.saveAndDropCustomAmp(def, dropOnBench = true) },
      onPackageCurrentBench = { name, argb -> viewModel.buildCustomAmpFromCurrentBench(name, argb) },
      onDropExistingAmp = viewModel::addCustomAmpInstance,
      onDeleteCustomAmp = viewModel::deleteCustomAmpDefinition,
    )
  }

  if (showAddSheet) {
    AddModuleBottomSheet(
      customAmps = uiState.customAmps,
      onDismiss = { showAddSheet = false },
      onSelectModule = viewModel::addModule,
      onSelectVisualizerStyle = viewModel::addVisualizerWithStyle,
      onSelectCustomAmp = viewModel::addCustomAmpInstance,
      onOpenCustomAmpMaker = { showCustomAmpMaker = true },
    )
  }

  if (showPresetsSheet) {
    PresetsBottomSheet(
      activePresetName = uiState.activePresetName,
      onDismiss = { showPresetsSheet = false },
      onSelectPreset = viewModel::requestLoadPresetWithGuard,
    )
  }
}

@Composable
private fun CompactTopStudioBar(
  circuitName: String,
  hasUnsavedChanges: Boolean,
  canUndo: Boolean,
  canRedo: Boolean,
  audioPlaying: Boolean,
  audioOutConnected: Boolean,
  showScope: Boolean,
  showKeyboard: Boolean,
  onNewBlank: () -> Unit,
  onOpenSaved: () -> Unit,
  onImportWvc: () -> Unit,
  onSave: () -> Unit,
  onSaveAs: () -> Unit,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  onExportAudio: () -> Unit,
  onToggleAudio: () -> Unit,
  onToggleScope: () -> Unit,
  onToggleKeyboard: () -> Unit,
  onOpenPresets: () -> Unit,
  onOpenCustomAmpMaker: () -> Unit,
  onResetViewport: () -> Unit,
  onOpenAddModule: () -> Unit,
) {
  var studioMenuExpanded by remember { mutableStateOf(false) }

  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .neuRaised(cornerRadius = 16.dp, elevation = 5.dp, surfaceColor = LabSurface),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(5.dp),
      modifier = Modifier.fillMaxWidth().padding(horizontal = 7.dp, vertical = 6.dp),
    ) {
      // Row 1: Clickable Studio Menu (≡) + Circuit Name + File Operations (New Blank, Open, Save, Save As)
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box {
          CompactToolIcon(
            icon = Icons.Rounded.Menu,
            contentDescription = "Studio Menu",
            tint = InkPrimary,
            fill = LabInset,
            testTag = "studio_menu_button",
            onClick = { studioMenuExpanded = true },
          )
          DropdownMenu(
            expanded = studioMenuExpanded,
            onDismissRequest = { studioMenuExpanded = false },
            containerColor = LabSurfaceElevated,
          ) {
            DropdownMenuItem(
              text = { Text("Undo", color = if (canUndo) InkPrimary else InkMuted) },
              enabled = canUndo,
              leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, tint = if (canUndo) InkPrimary else InkMuted) },
              onClick = {
                studioMenuExpanded = false
                onUndo()
              },
            )
            DropdownMenuItem(
              text = { Text("Redo", color = if (canRedo) InkPrimary else InkMuted) },
              enabled = canRedo,
              leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = null, tint = if (canRedo) InkPrimary else InkMuted) },
              onClick = {
                studioMenuExpanded = false
                onRedo()
              },
            )
            HorizontalDivider()
            DropdownMenuItem(
              text = { Text("New Blank Circuit", color = InkPrimary) },
              leadingIcon = { Icon(Icons.Rounded.NoteAdd, contentDescription = null, tint = InkPrimary) },
              onClick = {
                studioMenuExpanded = false
                onNewBlank()
              },
            )
            DropdownMenuItem(
              text = { Text("Open Saved (.wvc)", color = InkPrimary) },
              leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = PhosphorCyan) },
              onClick = {
                studioMenuExpanded = false
                onOpenSaved()
              },
            )
            DropdownMenuItem(
              text = { Text("Save Circuit", color = InkPrimary) },
              leadingIcon = { Icon(Icons.Rounded.Save, contentDescription = null, tint = PhosphorCyan) },
              onClick = {
                studioMenuExpanded = false
                onSave()
              },
            )
            DropdownMenuItem(
              text = { Text("Save As Copy...", color = InkPrimary) },
              leadingIcon = { Icon(Icons.Rounded.SaveAs, contentDescription = null, tint = InkSecondary) },
              onClick = {
                studioMenuExpanded = false
                onSaveAs()
              },
            )
            DropdownMenuItem(
              text = { Text("Import .wvc File", color = InkPrimary) },
              leadingIcon = { Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = SignalEmerald) },
              onClick = {
                studioMenuExpanded = false
                onImportWvc()
              },
            )
            HorizontalDivider()
            DropdownMenuItem(
              text = { Text("Export Audio Output (.wav)", color = SignalEmerald) },
              leadingIcon = { Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = SignalEmerald) },
              onClick = {
                studioMenuExpanded = false
                onExportAudio()
              },
            )
            DropdownMenuItem(
              text = { Text("Circuit Presets", color = InkPrimary) },
              leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, tint = PhosphorCyan) },
              onClick = {
                studioMenuExpanded = false
                onOpenPresets()
              },
            )
            DropdownMenuItem(
              text = { Text("Custom Amplifier Maker", color = InkPrimary) },
              leadingIcon = { Icon(Icons.Rounded.Memory, contentDescription = null, tint = Color(0xFF4338CA)) },
              onClick = {
                studioMenuExpanded = false
                onOpenCustomAmpMaker()
              },
            )
            DropdownMenuItem(
              text = { Text("Reset Canvas View", color = InkSecondary) },
              leadingIcon = { Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null, tint = InkSecondary) },
              onClick = {
                studioMenuExpanded = false
                onResetViewport()
              },
            )
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier
              .weight(1f)
              .height(48.dp)
              .neuInset(cornerRadius = 10.dp, fillColor = LabInset)
              .clip(RoundedCornerShape(10.dp))
              .clickable(onClick = onOpenSaved)
              .padding(horizontal = 9.dp)
              .testTag("circuit_name_pill"),
        ) {
          Box(
            modifier =
              Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(
                  when {
                    audioPlaying && audioOutConnected -> SignalEmerald
                    audioPlaying -> SignalAmber
                    else -> InkMuted
                  }
                )
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text = if (hasUnsavedChanges) "$circuitName *" else circuitName,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        CompactToolIcon(
          icon = Icons.Rounded.NoteAdd,
          contentDescription = "New Blank Circuit",
          tint = InkPrimary,
          fill = LabInset,
          testTag = "new_blank_button",
          onClick = onNewBlank,
        )
        CompactToolIcon(
          icon = Icons.Rounded.FolderOpen,
          contentDescription = "Open Saved Circuit",
          tint = PhosphorCyan,
          fill = LabInset,
          testTag = "open_saved_button",
          onClick = onOpenSaved,
        )
        CompactToolIcon(
          icon = Icons.Rounded.Save,
          contentDescription = "Save Circuit",
          tint = PhosphorCyan,
          fill = if (hasUnsavedChanges) PhosphorCyan.copy(alpha = 0.16f) else LabInset,
          testTag = "save_circuit_button",
          onClick = onSave,
        )
      }

      // Row 2: Live Audio Transport + Export WAV + Tools + Add Component
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        CompactToolIcon(
          icon = if (audioPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
          contentDescription = if (audioPlaying) "Pause Audio" else "Play Audio",
          tint = if (audioPlaying) Color.White else SignalEmerald,
          fill = if (audioPlaying) SignalEmerald else LabInset,
          testTag = "audio_toggle_button",
          modifier = Modifier.weight(1f),
          onClick = onToggleAudio,
        )
        Spacer(Modifier.width(4.dp))
        CompactToolIcon(
          icon = Icons.Rounded.GraphicEq,
          contentDescription = "Export Audio WAV",
          tint = SignalEmerald,
          fill = SignalEmerald.copy(alpha = 0.12f),
          testTag = "export_audio_button",
          modifier = Modifier.weight(1f),
          onClick = onExportAudio,
        )
        Spacer(Modifier.width(4.dp))
        CompactToolIcon(
          icon = Icons.AutoMirrored.Rounded.ShowChart,
          contentDescription = "Oscilloscope",
          tint = if (showScope) PhosphorCyan else InkSecondary,
          fill = if (showScope) PhosphorCyan.copy(alpha = 0.16f) else LabInset,
          testTag = "scope_toggle_button",
          modifier = Modifier.weight(1f),
          onClick = onToggleScope,
        )
        Spacer(Modifier.width(4.dp))
        CompactToolIcon(
          icon = Icons.Rounded.Piano,
          contentDescription = "Keyboard",
          tint = if (showKeyboard) SignalAmber else InkSecondary,
          fill = if (showKeyboard) SignalAmber.copy(alpha = 0.18f) else LabInset,
          testTag = "keyboard_toggle_button",
          modifier = Modifier.weight(1f),
          onClick = onToggleKeyboard,
        )
        Spacer(Modifier.width(4.dp))
        CompactToolIcon(
          icon = Icons.Rounded.Tune,
          contentDescription = "Presets",
          tint = InkPrimary,
          fill = LabInset,
          testTag = "presets_button",
          modifier = Modifier.weight(1f),
          onClick = onOpenPresets,
        )
        Spacer(Modifier.width(4.dp))
        CompactToolIcon(
          icon = Icons.Rounded.Memory,
          contentDescription = "Custom Amp Maker",
          tint = Color(0xFF4338CA),
          fill = Color(0xFF4338CA).copy(alpha = 0.13f),
          testTag = "custom_amp_maker_button",
          modifier = Modifier.weight(1f),
          onClick = onOpenCustomAmpMaker,
        )
        Spacer(Modifier.width(4.dp))
        CompactToolIcon(
          icon = Icons.Rounded.Add,
          contentDescription = "Add Part",
          tint = Color.White,
          fill = PhosphorCyan,
          testTag = "add_module_button",
          modifier = Modifier.weight(1f),
          onClick = onOpenAddModule,
        )
      }
    }
  }
}

@Composable
private fun CompactToolIcon(
  icon: ImageVector,
  contentDescription: String,
  tint: Color,
  fill: Color,
  testTag: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  IconButton(
    onClick = onClick,
    modifier =
      modifier
        .height(48.dp)
        .widthIn(min = 48.dp)
        .neuInset(cornerRadius = 10.dp, fillColor = fill)
        .testTag(testTag),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = tint,
      modifier = Modifier.size(20.dp),
    )
  }
}
