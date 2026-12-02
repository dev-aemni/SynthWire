package com.example.audio

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class PortRef(
  val moduleId: String,
  val portId: String,
  val direction: PortDirection,
  val kind: PortSignalKind,
)

@Immutable
data class CircuitUiState(
  val modules: List<SynthModule> = emptyList(),
  val wires: List<WireConnection> = emptyList(),
  val selectedModuleId: String? = null,
  val selectedWireId: String? = null,
  val pendingPort: PortRef? = null,
  val activePresetName: String = "BJT & RC Tone Lab",
  val panX: Float = 0f,
  val panY: Float = 0f,
  val zoom: Float = 0.78f,
  val audioPlaying: Boolean = true,
  val showScope: Boolean = true,
  val showKeyboard: Boolean = false,
  val micPermissionGranted: Boolean = false,
  val decodingFile: Boolean = false,
  val statusHint: String? = null,
)

class CircuitViewModel : ViewModel() {
  private val engine = AudioCircuitEngine()

  private val _uiState = MutableStateFlow(CircuitUiState())
  val uiState: StateFlow<CircuitUiState> = _uiState.asStateFlow()

  val telemetry: StateFlow<AudioTelemetry> = engine.telemetry

  init {
    val initial = PresetPatches.defaultPatch()
    _uiState.value =
      CircuitUiState(
        modules = initial.modules,
        wires = initial.wires,
        selectedModuleId = initial.modules.firstOrNull { it.type == ModuleType.NPN_TRANSISTOR }?.id
          ?: initial.modules.firstOrNull()?.id,
        activePresetName = initial.name,
        panX = 20f,
        panY = 54f,
        zoom = 0.74f,
        audioPlaying = true,
      )
    engine.updateCircuit(initial.modules, initial.wires)
    engine.start()
  }

  fun onMicPermissionResult(granted: Boolean) {
    engine.setMicPermissionGranted(granted)
    _uiState.update { state ->
      val updatedModules =
        if (granted) {
          state.modules
        } else {
          state.modules.map { m ->
            if (m.type == ModuleType.AUDIO_IN && m.params.inputSource == InputSourceMode.MICROPHONE) {
              m.copy(params = m.params.copy(inputSource = InputSourceMode.PLUCK))
            } else {
              m
            }
          }
        }
      engine.updateParamsOnly(updatedModules)
      state.copy(
        micPermissionGranted = granted,
        modules = updatedModules,
        statusHint =
          if (granted) "Live microphone input active"
          else "Microphone permission denied — switched to Pluck test source",
      )
    }
  }

  fun loadAudioFileForModule(context: Context, moduleId: String, uri: Uri) {
    _uiState.update { it.copy(decodingFile = true, statusHint = "Decoding MP3/WAV audio...") }
    viewModelScope.launch {
      try {
        val decoded = withContext(Dispatchers.IO) { AudioFileDecoder.decodeUri(context, uri) }
        engine.setAudioFileBuffer(moduleId, decoded.samples)
        _uiState.update { state ->
          val updated =
            state.modules.map { m ->
              if (m.id == moduleId) {
                val nextSource =
                  if (m.type == ModuleType.AUDIO_IN) InputSourceMode.AUDIO_FILE else m.params.inputSource
                m.copy(
                  params =
                    m.params.copy(
                      inputSource = nextSource,
                      fileName = decoded.displayName,
                      fileDurationSec = decoded.durationSec,
                      filePlaying = true,
                    )
                )
              } else {
                m
              }
            }
          engine.updateParamsOnly(updated)
          state.copy(
            modules = updated,
            decodingFile = false,
            statusHint = "Loaded ${decoded.displayName} (${"%.1f".format(decoded.durationSec)}s)",
          )
        }
      } catch (e: Throwable) {
        _uiState.update {
          it.copy(
            decodingFile = false,
            statusHint = "Could not decode audio file: ${e.message ?: "unsupported format"}",
          )
        }
      }
    }
  }

  fun restartAudioFile(moduleId: String) {
    engine.restartAudioFile(moduleId)
  }

  fun toggleAudioEngine() {
    val state = _uiState.value
    val next = !state.audioPlaying
    val outConnected =
      state.modules.any { outMod ->
        outMod.type == ModuleType.AUDIO_OUT &&
          state.wires.any { w -> w.toModuleId == outMod.id && w.toPortId == "in" }
      }
    if (next) {
      engine.start()
    } else {
      engine.stop()
    }
    _uiState.update {
      it.copy(
        audioPlaying = next,
        statusHint =
          when {
            !next -> "Audio Output paused"
            !outConnected -> "Playing — patch a wire to Audio Output IN pin to hear sound"
            else -> "Playing signal from Audio Output IN pin"
          },
      )
    }
  }

  fun toggleScope() {
    _uiState.update { it.copy(showScope = !it.showScope) }
  }

  fun toggleKeyboard() {
    _uiState.update { it.copy(showKeyboard = !it.showKeyboard) }
  }

  fun clearHint() {
    _uiState.update { it.copy(statusHint = null) }
  }

  fun selectModule(moduleId: String?) {
    _uiState.update {
      it.copy(selectedModuleId = moduleId, selectedWireId = if (moduleId != null) null else it.selectedWireId)
    }
  }

  fun selectWire(wireId: String?) {
    _uiState.update {
      it.copy(selectedWireId = wireId, selectedModuleId = if (wireId != null) null else it.selectedModuleId)
    }
  }

  fun moveModule(moduleId: String, deltaWorldX: Float, deltaWorldY: Float) {
    _uiState.update { state ->
      state.copy(
        modules =
          state.modules.map { m ->
            if (m.id == moduleId) {
              m.copy(
                x = (m.x + deltaWorldX).coerceIn(-600f, 2400f),
                y = (m.y + deltaWorldY).coerceIn(-400f, 1600f),
              )
            } else {
              m
            }
          }
      )
    }
  }

  fun panAndZoom(deltaScreenX: Float, deltaScreenY: Float, zoomFactor: Float) {
    _uiState.update { state ->
      val newZoom = (state.zoom * zoomFactor).coerceIn(0.45f, 1.85f)
      state.copy(
        panX = (state.panX + deltaScreenX).coerceIn(-2400f, 900f),
        panY = (state.panY + deltaScreenY).coerceIn(-1400f, 900f),
        zoom = newZoom,
      )
    }
  }

  fun adjustZoom(factor: Float) {
    _uiState.update { state ->
      state.copy(zoom = (state.zoom * factor).coerceIn(0.45f, 1.85f))
    }
  }

  fun resetViewport() {
    _uiState.update { it.copy(panX = 20f, panY = 54f, zoom = 0.74f) }
  }

  fun addModule(type: ModuleType) {
    if (type.isSingleton && _uiState.value.modules.any { it.type == type }) {
      val existing = _uiState.value.modules.first { it.type == type }
      _uiState.update {
        it.copy(
          selectedModuleId = existing.id,
          statusHint = "Only one main ${type.title} is on the bench — selected it",
        )
      }
      return
    }
    val state = _uiState.value
    val count = state.modules.size
    val worldCenterX = ((-state.panX + 180f) / state.zoom) + (count % 3) * 28f
    val worldCenterY = ((-state.panY + 180f) / state.zoom) + (count % 4) * 24f
    val newModule =
      SynthModule(
        id = "${type.shortTag.lowercase()}_${UUID.randomUUID().toString().take(6)}",
        type = type,
        x = worldCenterX,
        y = worldCenterY,
      )
    val updatedModules = state.modules + newModule
    engine.updateCircuit(updatedModules, state.wires)
    _uiState.update {
      it.copy(
        modules = updatedModules,
        selectedModuleId = newModule.id,
        selectedWireId = null,
        statusHint = "Added ${type.title}",
      )
    }
  }

  fun deleteSelectedModule() {
    val targetId = _uiState.value.selectedModuleId ?: return
    val module = _uiState.value.modules.find { it.id == targetId } ?: return
    if (module.type.isSingleton) {
      _uiState.update { it.copy(statusHint = "${module.type.title} is a main I/O terminal") }
      return
    }
    val updatedModules = _uiState.value.modules.filterNot { it.id == targetId }
    val updatedWires =
      _uiState.value.wires.filterNot { it.fromModuleId == targetId || it.toModuleId == targetId }
    engine.updateCircuit(updatedModules, updatedWires)
    _uiState.update {
      it.copy(
        modules = updatedModules,
        wires = updatedWires,
        selectedModuleId = null,
        statusHint = "Removed ${module.type.title}",
      )
    }
  }

  fun onPortTapped(port: PortRef) {
    val currentPending = _uiState.value.pendingPort
    if (currentPending == null) {
      _uiState.update {
        it.copy(
          pendingPort = port,
          selectedWireId = null,
          statusHint =
            if (port.direction == PortDirection.OUTPUT) "Tap any input jack to patch wire"
            else "Tap any output jack to patch wire",
        )
      }
      return
    }

    if (currentPending.moduleId == port.moduleId && currentPending.portId == port.portId) {
      _uiState.update { it.copy(pendingPort = null, statusHint = null) }
      return
    }

    if (currentPending.direction == port.direction) {
      _uiState.update { it.copy(pendingPort = port) }
      return
    }

    val (outPort, inPort) =
      if (currentPending.direction == PortDirection.OUTPUT) currentPending to port
      else port to currentPending

    connectPorts(outPort, inPort)
  }

  fun connectPorts(outPort: PortRef, inPort: PortRef) {
    if (outPort.direction != PortDirection.OUTPUT || inPort.direction != PortDirection.INPUT) return
    if (outPort.moduleId == inPort.moduleId) {
      _uiState.update { it.copy(pendingPort = null, statusHint = "Cannot patch a module directly to itself") }
      return
    }

    val state = _uiState.value
    val alreadyExists =
      state.wires.any {
        it.fromModuleId == outPort.moduleId &&
          it.fromPortId == outPort.portId &&
          it.toModuleId == inPort.moduleId &&
          it.toPortId == inPort.portId
      }
    if (alreadyExists) {
      _uiState.update { it.copy(pendingPort = null, statusHint = "Jacks already patched") }
      return
    }

    val newWire =
      WireConnection(
        id = "w_${UUID.randomUUID().toString().take(8)}",
        fromModuleId = outPort.moduleId,
        fromPortId = outPort.portId,
        toModuleId = inPort.moduleId,
        toPortId = inPort.portId,
      )
    val updatedWires = state.wires + newWire
    engine.updateCircuit(state.modules, updatedWires)
    _uiState.update {
      it.copy(
        wires = updatedWires,
        pendingPort = null,
        selectedWireId = newWire.id,
        statusHint = "Patched wire",
      )
    }
  }

  fun removeWire(wireId: String) {
    val updatedWires = _uiState.value.wires.filterNot { it.id == wireId }
    engine.updateCircuit(_uiState.value.modules, updatedWires)
    _uiState.update {
      it.copy(
        wires = updatedWires,
        selectedWireId = if (it.selectedWireId == wireId) null else it.selectedWireId,
        statusHint = "Wire disconnected",
      )
    }
  }

  fun updateModuleParams(moduleId: String, transform: (ModuleParams) -> ModuleParams) {
    _uiState.update { state ->
      val updated =
        state.modules.map { m ->
          if (m.id == moduleId) m.copy(params = transform(m.params)) else m
        }
      engine.updateParamsOnly(updated)
      state.copy(modules = updated)
    }
  }

  fun triggerEnvelope(moduleId: String) {
    engine.triggerEnvelope(moduleId)
  }

  fun playNote(freqHz: Float, held: Boolean) {
    val selectedId = _uiState.value.selectedModuleId
    _uiState.update { state ->
      val oscTargetId =
        state.modules.firstOrNull {
          it.id == selectedId && (it.type == ModuleType.OSCILLATOR || it.type == ModuleType.AC_GENERATOR)
        }?.id
          ?: state.modules.firstOrNull {
            it.type == ModuleType.OSCILLATOR || it.type == ModuleType.AC_GENERATOR
          }?.id
      val updated =
        state.modules.map { m ->
          when {
            m.id == oscTargetId -> m.copy(params = m.params.copy(frequencyHz = freqHz))
            m.type == ModuleType.ENVELOPE -> m.copy(params = m.params.copy(gateHeld = held))
            else -> m
          }
        }
      engine.updateParamsOnly(updated)
      if (held) {
        engine.triggerAllEnvelopes(updated)
      }
      state.copy(modules = updated)
    }
  }

  fun loadPreset(preset: PresetPatch) {
    engine.updateCircuit(preset.modules, preset.wires)
    _uiState.update {
      it.copy(
        modules = preset.modules,
        wires = preset.wires,
        selectedModuleId = preset.modules.firstOrNull { m ->
          m.type == ModuleType.NPN_TRANSISTOR || m.type == ModuleType.FILTER || m.type == ModuleType.AUDIO_FILE
        }?.id ?: preset.modules.firstOrNull()?.id,
        selectedWireId = null,
        pendingPort = null,
        activePresetName = preset.name,
        panX = 20f,
        panY = 54f,
        zoom = 0.74f,
        statusHint = "Loaded ${preset.name}",
      )
    }
  }

  override fun onCleared() {
    super.onCleared()
    engine.stop()
  }
}
