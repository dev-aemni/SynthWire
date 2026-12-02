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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import kotlinx.coroutines.delay

@Composable
fun WaveCircuitScreen(
  viewModel: CircuitViewModel = viewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
  val context = LocalContext.current

  var showAddSheet by remember { mutableStateOf(false) }
  var showPresetsSheet by remember { mutableStateOf(false) }
  var pendingFileTargetModuleId by remember { mutableStateOf<String?>(null) }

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
      delay(2800L)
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
        telemetry = telemetry,
        onPanZoom = viewModel::panAndZoom,
        onSelectModule = viewModel::selectModule,
        onSelectWire = viewModel::selectWire,
        onMoveModule = viewModel::moveModule,
        onPortTapped = viewModel::onPortTapped,
        onConnectPorts = viewModel::connectPorts,
        onTriggerEnvelope = viewModel::triggerEnvelope,
        modifier = Modifier.fillMaxSize().testTag("circuit_canvas"),
      )

      // Top Soft-Neumorphic Studio Bar + Oscilloscope
      Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier =
          Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
      ) {
        TopStudioBar(
          activePresetName = uiState.activePresetName,
          audioPlaying = uiState.audioPlaying,
          audioOutConnected = telemetry.audioOutConnected,
          showScope = uiState.showScope,
          showKeyboard = uiState.showKeyboard,
          onOpenPresets = { showPresetsSheet = true },
          onToggleAudio = viewModel::toggleAudioEngine,
          onToggleScope = viewModel::toggleScope,
          onToggleKeyboard = viewModel::toggleKeyboard,
          onOpenAddModule = { showAddSheet = true },
        )

        AnimatedVisibility(
          visible = uiState.showScope,
          enter = fadeIn(),
          exit = fadeOut(),
        ) {
          OscilloscopeBar(telemetry = telemetry)
        }

        // Pending Wire or Status Hint Pill
        AnimatedVisibility(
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
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
              Text(
                text = uiState.statusHint ?: "Tap a destination jack to patch wire",
                style = MaterialTheme.typography.labelMedium,
                color = if (uiState.pendingPort != null) SignalAmber else InkPrimary,
                modifier = Modifier.weight(1f, fill = false),
              )
              if (uiState.pendingPort != null) {
                Spacer(Modifier.width(8.dp))
                IconButton(
                  onClick = {
                    val p = uiState.pendingPort
                    if (p != null) viewModel.onPortTapped(p)
                  },
                  modifier = Modifier.size(32.dp),
                ) {
                  Icon(Icons.Rounded.Close, contentDescription = "Cancel Patch", tint = SignalAmber)
                }
              }
            }
          }
        }
      }

      // Right-edge Neumorphic Zoom / Recenter Controls
      Box(
        modifier =
          Modifier
            .align(Alignment.CenterEnd)
            .padding(end = 12.dp)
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
            .padding(horizontal = 12.dp, vertical = 10.dp),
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
          ModuleInspectorPanel(
            module = selectedModule,
            micPermissionGranted = uiState.micPermissionGranted,
            decodingFile = uiState.decodingFile,
            onRequestMicPermission = {
              micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onPickAudioFile = {
              pendingFileTargetModuleId = selectedModule.id
              audioFilePickerLauncher.launch(
                arrayOf("audio/mpeg", "audio/wav", "audio/x-wav", "audio/*")
              )
            },
            onRestartAudioFile = { viewModel.restartAudioFile(selectedModule.id) },
            onUpdateParams = { transform ->
              viewModel.updateModuleParams(selectedModule.id, transform)
            },
            onTriggerEnvelope = { viewModel.triggerEnvelope(selectedModule.id) },
            onDeleteModule = viewModel::deleteSelectedModule,
            onClose = { viewModel.selectModule(null) },
            modifier = Modifier.widthIn(max = 620.dp),
          )
        }
      }
    }
  }

  if (showAddSheet) {
    AddModuleBottomSheet(
      onDismiss = { showAddSheet = false },
      onSelectModule = viewModel::addModule,
    )
  }

  if (showPresetsSheet) {
    PresetsBottomSheet(
      activePresetName = uiState.activePresetName,
      onDismiss = { showPresetsSheet = false },
      onSelectPreset = viewModel::loadPreset,
    )
  }
}

@Composable
private fun TopStudioBar(
  activePresetName: String,
  audioPlaying: Boolean,
  audioOutConnected: Boolean,
  showScope: Boolean,
  showKeyboard: Boolean,
  onOpenPresets: () -> Unit,
  onToggleAudio: () -> Unit,
  onToggleScope: () -> Unit,
  onToggleKeyboard: () -> Unit,
  onOpenAddModule: () -> Unit,
) {
  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .neuRaised(cornerRadius = 16.dp, elevation = 6.dp, surfaceColor = LabSurface),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
      // Presets Selector Well
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier
            .weight(1f)
            .height(48.dp)
            .neuInset(cornerRadius = 10.dp, fillColor = LabInset)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onOpenPresets)
            .padding(horizontal = 10.dp)
            .testTag("presets_button"),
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
        Spacer(Modifier.width(7.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "WAVECIRCUIT",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
            color = PhosphorCyan,
            maxLines = 1,
          )
          Text(
            text = activePresetName,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp),
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Icon(Icons.Rounded.ExpandMore, contentDescription = "Presets", tint = InkSecondary)
      }

      // Play Audio Output Pin Button
      Button(
        onClick = onToggleAudio,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = if (audioPlaying) SignalEmerald else LabInset,
            contentColor = if (audioPlaying) Color.White else InkPrimary,
          ),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 10.dp),
        modifier = Modifier.height(48.dp).testTag("audio_toggle_button"),
      ) {
        Icon(
          imageVector = if (audioPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
          contentDescription = if (audioPlaying) "Pause Audio Output" else "Play Audio Output",
          modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(3.dp))
        Text(
          text = if (audioPlaying) "Live" else "Play",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        )
      }

      // Oscilloscope Toggle
      IconButton(
        onClick = onToggleScope,
        modifier =
          Modifier
            .size(48.dp)
            .neuInset(
              cornerRadius = 10.dp,
              fillColor = if (showScope) PhosphorCyan.copy(alpha = 0.16f) else LabInset,
            )
            .testTag("scope_toggle_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ShowChart,
          contentDescription = "Toggle Oscilloscope",
          tint = if (showScope) PhosphorCyan else InkSecondary,
        )
      }

      // Mini Keyboard Toggle
      IconButton(
        onClick = onToggleKeyboard,
        modifier =
          Modifier
            .size(48.dp)
            .neuInset(
              cornerRadius = 10.dp,
              fillColor = if (showKeyboard) SignalAmber.copy(alpha = 0.18f) else LabInset,
            )
            .testTag("keyboard_toggle_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Piano,
          contentDescription = "Toggle Keyboard",
          tint = if (showKeyboard) SignalAmber else InkSecondary,
        )
      }

      // Add Component Button
      Button(
        onClick = onOpenAddModule,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = PhosphorCyan,
            contentColor = Color.White,
          ),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 10.dp),
        modifier = Modifier.height(48.dp).testTag("add_module_button"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = "Add Component", modifier = Modifier.size(18.dp))
      }
    }
  }
}
