package com.example.audio

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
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

sealed interface UnsavedAction {
  data object NewBlank : UnsavedAction
  data class OpenSaved(val fileName: String) : UnsavedAction
  data object ImportWvc : UnsavedAction
  data class LoadPreset(val preset: PresetPatch) : UnsavedAction
}

@Immutable
data class CircuitUiState(
  val modules: List<SynthModule> = emptyList(),
  val wires: List<WireConnection> = emptyList(),
  val selectedModuleId: String? = null,
  val selectedWireId: String? = null,
  val pendingPort: PortRef? = null,
  val activePresetName: String = "Amplifier Machine Rig",
  val currentSaveFileName: String? = null,
  val currentSaveDisplayName: String? = null,
  val hasUnsavedChanges: Boolean = false,
  val pendingUnsavedAction: UnsavedAction? = null,
  val pendingImportPickerTrigger: Int = 0,
  val savedCircuits: List<SavedCircuitSummary> = emptyList(),
  val customAmps: List<CustomAmpDefinition> = emptyList(),
  val pendingOverwriteName: String? = null,
  val panX: Float = 20f,
  val panY: Float = 54f,
  val zoom: Float = 0.74f,
  val audioPlaying: Boolean = false,
  val showScope: Boolean = true,
  val showKeyboard: Boolean = false,
  val micPermissionGranted: Boolean = false,
  val decodingModuleIds: Set<String> = emptySet(),
  val canUndo: Boolean = false,
  val canRedo: Boolean = false,
  val statusHint: String? = null,
) {
  val decodingFile: Boolean
    get() = decodingModuleIds.isNotEmpty()
}

@OptIn(FlowPreview::class)
class CircuitViewModel(
  private val storage: CircuitStorage? = null,
) : ViewModel() {

  companion object {
    fun factory(context: Context): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          return CircuitViewModel(CircuitStorage.fromContext(context)) as T
        }
      }
  }

  private data class CircuitSnapshot(
    val modules: List<SynthModule>,
    val wires: List<WireConnection>,
    val activePresetName: String,
  )

  private val engine = AudioCircuitEngine()

  private val _uiState = MutableStateFlow(CircuitUiState())
  val uiState: StateFlow<CircuitUiState> = _uiState.asStateFlow()

  val telemetry: StateFlow<AudioTelemetry> = engine.telemetry

  private data class CachedEncodedClip(
    val samplesRef: FloatArray,
    val samplePresetId: String,
    val fileName: String,
    val clip: EmbeddedAudioClip,
  )

  private val encodedClipCache = HashMap<String, CachedEncodedClip>()

  private val undoStack = ArrayDeque<CircuitSnapshot>()
  private val redoStack = ArrayDeque<CircuitSnapshot>()
  private var lastContinuousTag = ""
  private var lastContinuousMs = 0L

  private fun clearHistory() {
    undoStack.clear()
    redoStack.clear()
    lastContinuousTag = ""
    lastContinuousMs = 0L
  }

  private fun pushUndoSnapshot(state: CircuitUiState = _uiState.value) {
    lastContinuousTag = ""
    lastContinuousMs = 0L
    if (undoStack.size >= 50) {
      undoStack.removeFirst()
    }
    undoStack.addLast(CircuitSnapshot(state.modules, state.wires, state.activePresetName))
    redoStack.clear()
  }

  private fun pushContinuousUndoIfNeeded(tag: String, state: CircuitUiState = _uiState.value) {
    val now = System.currentTimeMillis()
    if (lastContinuousTag != tag || now - lastContinuousMs > 650L) {
      if (undoStack.size >= 50) {
        undoStack.removeFirst()
      }
      undoStack.addLast(CircuitSnapshot(state.modules, state.wires, state.activePresetName))
      redoStack.clear()
    }
    lastContinuousTag = tag
    lastContinuousMs = now
  }

  fun undo() {
    if (undoStack.isEmpty()) return
    lastContinuousTag = ""
    val current = _uiState.value
    if (redoStack.size >= 50) {
      redoStack.removeFirst()
    }
    redoStack.addLast(CircuitSnapshot(current.modules, current.wires, current.activePresetName))
    val target = undoStack.removeLast()
    restoreSnapshot(target, statusMessage = "Undid change")
  }

  fun redo() {
    if (redoStack.isEmpty()) return
    lastContinuousTag = ""
    val current = _uiState.value
    if (undoStack.size >= 50) {
      undoStack.removeFirst()
    }
    undoStack.addLast(CircuitSnapshot(current.modules, current.wires, current.activePresetName))
    val target = redoStack.removeLast()
    restoreSnapshot(target, statusMessage = "Redid change")
  }

  private fun restoreSnapshot(snapshot: CircuitSnapshot, statusMessage: String) {
    restoreEmbeddedAudioClips(snapshot.modules, emptyMap())
    engine.updateCircuit(snapshot.modules, snapshot.wires)
    _uiState.update { cur ->
      val validSelMod = cur.selectedModuleId?.takeIf { id -> snapshot.modules.any { it.id == id } }
      val validSelWire = cur.selectedWireId?.takeIf { id -> snapshot.wires.any { it.id == id } }
      cur.copy(
        modules = snapshot.modules,
        wires = snapshot.wires,
        activePresetName = snapshot.activePresetName,
        selectedModuleId = validSelMod,
        selectedWireId = validSelWire,
        pendingPort = null,
        hasUnsavedChanges = true,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
        statusHint = statusMessage,
      )
    }
  }

  init {
    val savedLibrary = storage?.loadCustomAmpsLibrary().orEmpty()
    val savedFiles = storage?.listSavedCircuits().orEmpty()
    val autosave = storage?.loadAutosave()

    if (autosave != null && autosave.modules.isNotEmpty()) {
      restoreEmbeddedAudioClips(autosave.modules, autosave.embeddedAudioFiles)
      _uiState.value =
        CircuitUiState(
          modules = autosave.modules,
          wires = autosave.wires,
          selectedModuleId = autosave.selectedModuleId,
          selectedWireId = autosave.selectedWireId,
          activePresetName = autosave.activeCircuitName,
          currentSaveFileName = autosave.currentSaveFileName,
          currentSaveDisplayName =
            autosave.currentSaveFileName?.let { fn ->
              savedFiles.firstOrNull { it.fileName == fn }?.displayName
                ?: autosave.activeCircuitName
            },
          savedCircuits = savedFiles,
          customAmps = (savedLibrary + autosave.customAmps).distinctBy { it.id },
          panX = autosave.panX,
          panY = autosave.panY,
          zoom = autosave.zoom,
          audioPlaying = false, // Never auto-play sound on open
          showScope = autosave.showScope,
          showKeyboard = autosave.showKeyboard,
        )
      engine.updateCircuit(autosave.modules, autosave.wires)
    } else {
      val initial = PresetPatches.defaultPatch()
      restoreEmbeddedAudioClips(initial.modules, emptyMap())
      _uiState.value =
        CircuitUiState(
          modules = initial.modules,
          wires = initial.wires,
          selectedModuleId = initial.modules.firstOrNull { it.type == ModuleType.AMPLIFIER_MACHINE }?.id
            ?: initial.modules.firstOrNull()?.id,
          activePresetName = initial.name,
          savedCircuits = savedFiles,
          customAmps = savedLibrary,
          panX = 20f,
          panY = 54f,
          zoom = 0.74f,
          audioPlaying = false, // Wait for Play button tap so no unexpected sound plays on startup
        )
      engine.updateCircuit(initial.modules, initial.wires)
    }

    if (storage != null) {
      viewModelScope.launch(Dispatchers.IO) {
        _uiState
          .drop(1)
          .debounce(1200L)
          .collect { state ->
            persistAutosave(state)
          }
      }
    }
  }

  private fun buildEmbeddedAudioClips(modules: List<SynthModule>): Map<String, EmbeddedAudioClip> {
    val buffers = engine.snapshotAudioFileBuffers()
    val result = LinkedHashMap<String, EmbeddedAudioClip>()
    val activeAudioModIds = HashSet<String>()
    for (m in modules) {
      if (m.type != ModuleType.AUDIO_IN && m.type != ModuleType.AUDIO_FILE) continue
      activeAudioModIds.add(m.id)
      val buf = buffers[m.id]
      if (m.params.samplePresetId.isNotBlank()) {
        val clip =
          EmbeddedAudioCodec.encodeClip(
            moduleId = m.id,
            fileName = m.params.fileName,
            samples = buf ?: FloatArray(0),
            samplePresetId = m.params.samplePresetId,
          )
        result[m.id] = clip
      } else if (buf != null && buf.isNotEmpty()) {
        val cached = encodedClipCache[m.id]
        if (cached != null &&
          cached.samplesRef === buf &&
          cached.samplePresetId.isEmpty() &&
          cached.fileName == m.params.fileName
        ) {
          result[m.id] = cached.clip
        } else {
          val clip =
            EmbeddedAudioCodec.encodeClip(
              moduleId = m.id,
              fileName = m.params.fileName,
              samples = buf,
              samplePresetId = "",
            )
          encodedClipCache[m.id] = CachedEncodedClip(buf, "", m.params.fileName, clip)
          result[m.id] = clip
        }
      }
    }
    encodedClipCache.keys.retainAll(activeAudioModIds)
    return result
  }

  private fun restoreEmbeddedAudioClips(
    modules: List<SynthModule>,
    clips: Map<String, EmbeddedAudioClip>,
  ) {
    val loadedIds = HashSet<String>()
    for ((modId, clip) in clips) {
      val samples = EmbeddedAudioCodec.decodeClip(clip)
      if (samples != null && samples.isNotEmpty()) {
        engine.setAudioFileBuffer(modId, samples)
        loadedIds.add(modId)
      }
    }
    for (m in modules) {
      if (m.id !in loadedIds && m.params.samplePresetId.isNotBlank()) {
        val samples = BuiltInSamples.generateSamples(m.params.samplePresetId)
        if (samples.isNotEmpty()) {
          engine.setAudioFileBuffer(m.id, samples)
        }
      }
    }
  }

  private fun persistAutosave(state: CircuitUiState) {
    storage?.saveAutosave(
      WorkspaceAutosaveDocument(
        currentSaveFileName = state.currentSaveFileName,
        activeCircuitName = state.activePresetName,
        selectedModuleId = state.selectedModuleId,
        selectedWireId = state.selectedWireId,
        showScope = state.showScope,
        showKeyboard = state.showKeyboard,
        panX = state.panX,
        panY = state.panY,
        zoom = state.zoom,
        modules = state.modules,
        wires = state.wires,
        customAmps = state.customAmps,
        embeddedAudioFiles = buildEmbeddedAudioClips(state.modules),
      )
    )
  }

  fun refreshSavedCircuits() {
    val list = storage?.listSavedCircuits().orEmpty()
    _uiState.update { it.copy(savedCircuits = list) }
  }

  fun requestNewBlankWithGuard() {
    if (_uiState.value.hasUnsavedChanges) {
      _uiState.update { it.copy(pendingUnsavedAction = UnsavedAction.NewBlank) }
    } else {
      newBlankCircuit()
    }
  }

  fun requestOpenSavedWithGuard(fileName: String) {
    if (_uiState.value.hasUnsavedChanges) {
      _uiState.update { it.copy(pendingUnsavedAction = UnsavedAction.OpenSaved(fileName)) }
    } else {
      openSavedCircuit(fileName)
    }
  }

  fun requestImportWvcWithGuard() {
    if (_uiState.value.hasUnsavedChanges) {
      _uiState.update { it.copy(pendingUnsavedAction = UnsavedAction.ImportWvc) }
    } else {
      _uiState.update { it.copy(pendingImportPickerTrigger = it.pendingImportPickerTrigger + 1) }
    }
  }

  fun requestLoadPresetWithGuard(preset: PresetPatch) {
    if (_uiState.value.hasUnsavedChanges) {
      _uiState.update { it.copy(pendingUnsavedAction = UnsavedAction.LoadPreset(preset)) }
    } else {
      loadPreset(preset)
    }
  }

  fun dismissUnsavedWarning() {
    _uiState.update { it.copy(pendingUnsavedAction = null) }
  }

  fun confirmDiscardAndRunUnsavedAction() {
    val action = _uiState.value.pendingUnsavedAction ?: return
    _uiState.update { it.copy(pendingUnsavedAction = null) }
    executeUnsavedAction(action)
  }

  fun continuePendingUnsavedActionAfterSave() {
    val action = _uiState.value.pendingUnsavedAction ?: return
    _uiState.update { it.copy(pendingUnsavedAction = null) }
    executeUnsavedAction(action)
  }

  private fun executeUnsavedAction(action: UnsavedAction) {
    when (action) {
      UnsavedAction.NewBlank -> newBlankCircuit()
      is UnsavedAction.OpenSaved -> openSavedCircuit(action.fileName)
      UnsavedAction.ImportWvc ->
        _uiState.update { it.copy(pendingImportPickerTrigger = it.pendingImportPickerTrigger + 1) }
      is UnsavedAction.LoadPreset -> loadPreset(action.preset)
    }
  }

  fun newBlankCircuit() {
    clearHistory()
    val modules =
      listOf(
        SynthModule("in_main", ModuleType.AUDIO_IN, x = 60f, y = 180f),
        SynthModule("out_main", ModuleType.AUDIO_OUT, x = 520f, y = 180f),
      )
    val wires = emptyList<WireConnection>()
    engine.updateCircuit(modules, wires)
    _uiState.update {
      it.copy(
        modules = modules,
        wires = wires,
        selectedModuleId = null,
        selectedWireId = null,
        pendingPort = null,
        activePresetName = "Blank Circuit",
        currentSaveFileName = null,
        currentSaveDisplayName = null,
        hasUnsavedChanges = false,
        canUndo = false,
        canRedo = false,
        panX = 20f,
        panY = 54f,
        zoom = 0.78f,
        statusHint = "New blank circuit ready",
      )
    }
    persistAutosave(_uiState.value)
  }

  fun requestSaveCircuit(rawName: String, forceOverwrite: Boolean = false): Boolean {
    val store = storage ?: return false
    val cleanName = store.sanitizeName(rawName)
    if (!forceOverwrite && store.existsByName(cleanName)) {
      _uiState.update { it.copy(pendingOverwriteName = cleanName) }
      return false
    }
    val state = _uiState.value
    val doc =
      SavedCircuitDocument(
        name = cleanName,
        panX = state.panX,
        panY = state.panY,
        zoom = state.zoom,
        modules = state.modules,
        wires = state.wires,
        customAmps = state.customAmps,
        embeddedAudioFiles = buildEmbeddedAudioClips(state.modules),
      )
    val savedFile = store.saveCircuit(doc)
    val updatedList = store.listSavedCircuits()
    _uiState.update {
      it.copy(
        activePresetName = cleanName,
        currentSaveFileName = savedFile.name,
        currentSaveDisplayName = cleanName,
        hasUnsavedChanges = false,
        savedCircuits = updatedList,
        pendingOverwriteName = null,
        statusHint = "Saved ${savedFile.name}",
      )
    }
    persistAutosave(_uiState.value)
    return true
  }

  fun confirmOverwriteSave() {
    val target = _uiState.value.pendingOverwriteName ?: return
    requestSaveCircuit(target, forceOverwrite = true)
  }

  fun dismissOverwritePrompt() {
    _uiState.update { it.copy(pendingOverwriteName = null) }
  }

  fun openSavedCircuit(fileName: String) {
    val store = storage ?: return
    val doc = store.loadCircuitByFileName(fileName)
    if (doc == null) {
      _uiState.update { it.copy(statusHint = "Could not open $fileName") }
      return
    }
    loadSavedDocument(doc, fileName)
  }

  fun importWvcFromUri(context: Context, uri: Uri) {
    val store = storage ?: return
    val doc = CircuitFileIo.importWvcFromUri(context, store, uri)
    if (doc == null) {
      _uiState.update { it.copy(statusHint = "Invalid .wvc circuit file") }
      return
    }
    val file = store.saveCircuit(doc)
    loadSavedDocument(doc, file.name)
    _uiState.update { it.copy(statusHint = "Imported & opened ${file.name}") }
  }

  private fun loadSavedDocument(doc: SavedCircuitDocument, fileName: String) {
    clearHistory()
    restoreEmbeddedAudioClips(doc.modules, doc.embeddedAudioFiles)
    engine.updateCircuit(doc.modules, doc.wires)
    val mergedAmps = (_uiState.value.customAmps + doc.customAmps).distinctBy { it.id }
    storage?.saveCustomAmpsLibrary(mergedAmps)
    _uiState.update {
      it.copy(
        modules = doc.modules,
        wires = doc.wires,
        selectedModuleId =
          doc.modules.firstOrNull { m -> m.type == ModuleType.AMPLIFIER_MACHINE || m.type == ModuleType.CUSTOM_AMP }?.id
            ?: doc.modules.firstOrNull()?.id,
        selectedWireId = null,
        pendingPort = null,
        activePresetName = doc.name,
        currentSaveFileName = fileName,
        currentSaveDisplayName = doc.name,
        hasUnsavedChanges = false,
        canUndo = false,
        canRedo = false,
        savedCircuits = storage?.listSavedCircuits().orEmpty(),
        customAmps = mergedAmps,
        panX = doc.panX,
        panY = doc.panY,
        zoom = doc.zoom,
        statusHint = "Opened ${doc.name}",
      )
    }
    persistAutosave(_uiState.value)
  }

  fun deleteSavedCircuit(fileName: String) {
    val store = storage ?: return
    store.deleteCircuit(fileName)
    val list = store.listSavedCircuits()
    _uiState.update { state ->
      val wasCurrent = state.currentSaveFileName == fileName
      state.copy(
        savedCircuits = list,
        currentSaveFileName = if (wasCurrent) null else state.currentSaveFileName,
        currentSaveDisplayName = if (wasCurrent) null else state.currentSaveDisplayName,
        statusHint = "Deleted $fileName",
      )
    }
    persistAutosave(_uiState.value)
  }

  fun setStatusHint(message: String) {
    _uiState.update { it.copy(statusHint = message) }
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
          else "Mic unavailable — using Pluck source",
      )
    }
  }

  fun loadAudioFileForModule(context: Context, moduleId: String, uri: Uri) {
    _uiState.update { state ->
      val targetName = state.modules.find { it.id == moduleId }?.displayTitle() ?: "Audio Input"
      state.copy(
        decodingModuleIds = state.decodingModuleIds + moduleId,
        statusHint = "Decoding audio for $targetName...",
      )
    }
    viewModelScope.launch {
      try {
        val decoded = withContext(Dispatchers.IO) { AudioFileDecoder.decodeUri(context, uri) }
        engine.setAudioFileBuffer(moduleId, decoded.samples)
        _uiState.update { state ->
          pushUndoSnapshot(state)
          val updated =
            state.modules.map { m ->
              if (m.id == moduleId) {
                val nextSource =
                  if (m.type == ModuleType.AUDIO_IN) InputSourceMode.AUDIO_FILE else m.params.inputSource
                m.copy(
                  params =
                    m.params.copy(
                      inputSource = nextSource,
                      samplePresetId = "",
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
            decodingModuleIds = state.decodingModuleIds - moduleId,
            hasUnsavedChanges = true,
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(),
            statusHint = "Loaded ${decoded.displayName} (${"%.1f".format(decoded.durationSec)}s)",
          )
        }
      } catch (e: Throwable) {
        _uiState.update { state ->
          state.copy(
            decodingModuleIds = state.decodingModuleIds - moduleId,
            statusHint = "Decode failed: ${e.message ?: "unsupported format"}",
          )
        }
      }
    }
  }

  fun loadBuiltInSampleForModule(moduleId: String, sampleId: String) {
    val spec = BuiltInSamples.findInfo(sampleId) ?: return
    val samples = BuiltInSamples.generateSamples(sampleId)
    engine.setAudioFileBuffer(moduleId, samples)
    pushUndoSnapshot()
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
                  samplePresetId = spec.id,
                  fileName = "${spec.name}.wav",
                  fileDurationSec = spec.durationSec,
                  fileLoop = true,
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
        hasUnsavedChanges = true,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
        statusHint = "Loaded built-in sample: ${spec.name}",
      )
    }
  }

  fun restartAudioFile(moduleId: String) {
    engine.restartAudioFile(moduleId)
  }

  fun seekAudioFile(moduleId: String, fraction: Float) {
    engine.seekAudioFile(moduleId, fraction)
  }

  fun setAudioFilePlaying(moduleId: String, playing: Boolean) {
    _uiState.update { state ->
      val updated =
        state.modules.map { m ->
          if (m.id == moduleId) {
            val nextSource =
              if (m.type == ModuleType.AUDIO_IN && playing) InputSourceMode.AUDIO_FILE else m.params.inputSource
            m.copy(params = m.params.copy(inputSource = nextSource, filePlaying = playing))
          } else {
            m
          }
        }
      engine.updateParamsOnly(updated)
      val shouldStartAudio = playing && !state.audioPlaying
      if (shouldStartAudio) {
        engine.start()
      }
      state.copy(
        modules = updated,
        audioPlaying = if (shouldStartAudio) true else state.audioPlaying,
        statusHint = if (shouldStartAudio) "Playing audio track" else state.statusHint,
      )
    }
  }

  fun toggleAudioEngine() {
    val state = _uiState.value
    val next = !state.audioPlaying
    val outConnected =
      state.modules.any { outMod ->
        outMod.type == ModuleType.AUDIO_OUT &&
          state.wires.any { w ->
            w.toModuleId == outMod.id &&
              (w.toPortId == "in" || w.toPortId == "in_l" || w.toPortId == "in_r")
          }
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
            !next -> "Audio paused"
            !outConnected -> "Patch a wire to Audio Out to hear sound"
            else -> "Playing Audio Output"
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
      pushContinuousUndoIfNeeded("move:$moduleId", state)
      state.copy(
        hasUnsavedChanges = true,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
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

  fun addVisualizerWithStyle(style: VisualizerStyle) {
    val state = _uiState.value
    pushUndoSnapshot(state)
    val count = state.modules.size
    val worldCenterX = ((-state.panX + 180f) / state.zoom) + (count % 3) * 28f
    val worldCenterY = ((-state.panY + 180f) / state.zoom) + (count % 4) * 24f
    val defaultLeds = if (style == VisualizerStyle.LED_HORIZ) 12 else 5
    val newModule =
      SynthModule(
        id = "vis_${UUID.randomUUID().toString().take(6)}",
        type = ModuleType.VISUALIZER,
        x = worldCenterX,
        y = worldCenterY,
        params =
          defaultParamsFor(ModuleType.VISUALIZER).copy(
            visualizerStyle = style,
            visualizerLedCount = defaultLeds,
          ),
      )
    val updatedModules = state.modules + newModule
    engine.updateCircuit(updatedModules, state.wires)
    _uiState.update {
      it.copy(
        modules = updatedModules,
        selectedModuleId = newModule.id,
        selectedWireId = null,
        hasUnsavedChanges = true,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
        statusHint = "Added ${style.label} Visualizer",
      )
    }
  }

  fun addModule(type: ModuleType) {
    if (type.isSingleton && _uiState.value.modules.any { it.type == type }) {
      val existing = _uiState.value.modules.first { it.type == type }
      _uiState.update {
        it.copy(
          selectedModuleId = existing.id,
          statusHint = "Only 1 ${type.title} allowed — selected it",
        )
      }
      return
    }
    val state = _uiState.value
    pushUndoSnapshot(state)
    val count = state.modules.size
    val worldCenterX = ((-state.panX + 180f) / state.zoom) + (count % 3) * 28f
    val worldCenterY = ((-state.panY + 180f) / state.zoom) + (count % 4) * 24f
    val newModule =
      SynthModule(
        id = "${type.shortTag.lowercase().replace("-", "").replace(":", "")}_${UUID.randomUUID().toString().take(6)}",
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
        hasUnsavedChanges = true,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
        statusHint = "Added ${type.title}",
      )
    }
  }

  fun addCustomAmpInstance(def: CustomAmpDefinition) {
    val state = _uiState.value
    pushUndoSnapshot(state)
    val count = state.modules.size
    val worldCenterX = ((-state.panX + 180f) / state.zoom) + (count % 3) * 28f
    val worldCenterY = ((-state.panY + 180f) / state.zoom) + (count % 4) * 24f
    val newModule =
      SynthModule(
        id = "sub_${UUID.randomUUID().toString().take(6)}",
        type = ModuleType.CUSTOM_AMP,
        x = worldCenterX,
        y = worldCenterY,
        params =
          defaultParamsFor(ModuleType.CUSTOM_AMP).copy(
            customAmpDefId = def.id,
            customAmpName = def.name,
            customAmpDef = def,
          ),
      )
    val updatedModules = state.modules + newModule
    engine.updateCircuit(updatedModules, state.wires)
    _uiState.update {
      it.copy(
        modules = updatedModules,
        selectedModuleId = newModule.id,
        selectedWireId = null,
        hasUnsavedChanges = true,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
        statusHint = "Added Custom Amp: ${def.name}",
      )
    }
  }

  fun saveAndDropCustomAmp(def: CustomAmpDefinition, dropOnBench: Boolean = true) {
    _uiState.update { state ->
      val updatedLib = (state.customAmps.filterNot { it.id == def.id } + def)
      storage?.saveCustomAmpsLibrary(updatedLib)
      state.copy(customAmps = updatedLib)
    }
    if (dropOnBench) {
      addCustomAmpInstance(def)
    } else {
      _uiState.update { it.copy(statusHint = "Saved Custom Amp: ${def.name}") }
    }
  }

  fun deleteCustomAmpDefinition(defId: String) {
    _uiState.update { state ->
      val updatedLib = state.customAmps.filterNot { it.id == defId }
      storage?.saveCustomAmpsLibrary(updatedLib)
      state.copy(customAmps = updatedLib, statusHint = "Removed Custom Amp preset")
    }
  }

  /**
   * CircuitJS-style SubCircuit packaging: converts all non-singleton modules on the current bench
   * into an isolated, reusable Custom Amp IC block.
   */
  fun buildCustomAmpFromCurrentBench(name: String, accentArgb: Long): CustomAmpDefinition? {
    val state = _uiState.value
    val nonIoModules = state.modules.filterNot { it.type.isSingleton }
    if (nonIoModules.isEmpty()) {
      _uiState.update { it.copy(statusHint = "Add at least 1 module on bench first") }
      return null
    }
    val nonIoIds = nonIoModules.map { it.id }.toSet()
    val internalWires =
      state.wires.filter { it.fromModuleId in nonIoIds && it.toModuleId in nonIoIds }

    // Inputs wired from AUDIO_IN become external SubCircuit inputs; fallback to first open audio input
    val wiresFromAudioIn =
      state.wires.filter { w ->
        val src = state.modules.find { it.id == w.fromModuleId }
        src?.type == ModuleType.AUDIO_IN && w.toModuleId in nonIoIds
      }
    val inputTargets =
      if (wiresFromAudioIn.isNotEmpty()) {
        wiresFromAudioIn.take(4).map { SubPortTarget(it.toModuleId, it.toPortId) }
      } else {
        val firstIn =
          nonIoModules.firstNotNullOfOrNull { m ->
            m.ports.firstOrNull { it.direction == PortDirection.INPUT && it.kind == PortSignalKind.AUDIO }
              ?.let { SubPortTarget(m.id, it.id) }
          }
        listOfNotNull(firstIn)
      }

    // Wires going into AUDIO_OUT become external SubCircuit outputs; fallback to last module's first output
    val wiresToAudioOut =
      state.wires.filter { w ->
        val dst = state.modules.find { it.id == w.toModuleId }
        dst?.type == ModuleType.AUDIO_OUT && w.fromModuleId in nonIoIds
      }
    val outputSources =
      if (wiresToAudioOut.isNotEmpty()) {
        wiresToAudioOut.take(3).map { SubPortTarget(it.fromModuleId, it.fromPortId) }
      } else {
        val lastOut =
          nonIoModules.lastOrNull()?.let { m ->
            m.ports.firstOrNull { it.direction == PortDirection.OUTPUT }
              ?.let { SubPortTarget(m.id, it.id) }
          }
        listOfNotNull(lastOut)
      }

    val inCount = inputTargets.size.coerceIn(1, 4)
    val outCount = outputSources.size.coerceIn(1, 3)

    val inputRoutes =
      inputTargets.mapIndexed { idx, target -> "in_${idx + 1}" to listOf(target) }.toMap()
    val outputRoutes =
      outputSources.mapIndexed { idx, source -> "out_${idx + 1}" to source }.toMap()

    return CustomAmpDefinition(
      id = "camp_${UUID.randomUUID().toString().take(8)}",
      name = name.trim().ifBlank { "Custom Amp" },
      shortTag = "SUB",
      accentArgb = accentArgb,
      inputCount = inCount,
      outputCount = outCount,
      inputLabels = (1..inCount).map { "IN $it" },
      outputLabels = (1..outCount).map { if (it == 1) "OUT" else "OUT $it" },
      internalModules = nonIoModules,
      internalWires = internalWires,
      inputRoutes = inputRoutes,
      outputRoutes = outputRoutes,
    )
  }

  fun setMixerChannels(moduleId: String, channelCount: Int) {
    val clamped = channelCount.coerceIn(2, 6)
    val state = _uiState.value
    pushUndoSnapshot(state)
    val allowedPorts = (1..clamped).map { "in_$it" }.toSet() + setOf("in_a", "in_b")
    val prunedWires =
      state.wires.filterNot { w ->
        w.toModuleId == moduleId && w.toPortId !in allowedPorts
      }
    val updatedModules =
      state.modules.map { m ->
        if (m.id == moduleId) {
          val gains = m.params.mixerGains.toMutableList()
          while (gains.size < 6) gains.add(0.75f)
          m.copy(params = m.params.copy(mixerChannels = clamped, mixerGains = gains))
        } else {
          m
        }
      }
    engine.updateCircuit(updatedModules, prunedWires)
    _uiState.update {
      it.copy(
        modules = updatedModules,
        wires = prunedWires,
        hasUnsavedChanges = true,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
        statusHint = "Mixer set to $clamped channels",
      )
    }
  }

  fun duplicateModule(moduleId: String) {
    val state = _uiState.value
    val src = state.modules.find { it.id == moduleId } ?: return
    if (src.type.isSingleton) {
      _uiState.update { it.copy(statusHint = "${src.type.title} is a singleton terminal") }
      return
    }
    pushUndoSnapshot(state)
    val prefix =
      src.type.shortTag.lowercase().replace("-", "").replace(":", "").replace("/", "")
    val newId = "${prefix}_${UUID.randomUUID().toString().take(6)}"
    val cloned =
      src.copy(
        id = newId,
        x = (src.x + 42f).coerceIn(-600f, 2400f),
        y = (src.y + 42f).coerceIn(-400f, 1600f),
      )
    val srcBuf = engine.getAudioFileBuffer(src.id)
    if (srcBuf != null) {
      engine.setAudioFileBuffer(newId, srcBuf.copyOf())
    }
    val updatedModules = state.modules + cloned
    engine.updateCircuit(updatedModules, state.wires)
    _uiState.update {
      it.copy(
        modules = updatedModules,
        selectedModuleId = newId,
        selectedWireId = null,
        hasUnsavedChanges = true,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
        statusHint = "Duplicated ${src.displayTitle()}",
      )
    }
  }

  fun deleteSelectedModule() {
    val targetId = _uiState.value.selectedModuleId ?: return
    val module = _uiState.value.modules.find { it.id == targetId } ?: return
    if (module.type.isSingleton) {
      _uiState.update { it.copy(statusHint = "${module.type.title} is a main output terminal") }
      return
    }
    if (module.type == ModuleType.AUDIO_IN &&
      _uiState.value.modules.count { it.type == ModuleType.AUDIO_IN } <= 1
    ) {
      _uiState.update { it.copy(statusHint = "Keep at least 1 Audio Input device") }
      return
    }
    pushUndoSnapshot()
    val updatedModules = _uiState.value.modules.filterNot { it.id == targetId }
    val updatedWires =
      _uiState.value.wires.filterNot { it.fromModuleId == targetId || it.toModuleId == targetId }
    engine.updateCircuit(updatedModules, updatedWires)
    _uiState.update {
      it.copy(
        modules = updatedModules,
        wires = updatedWires,
        selectedModuleId = null,
        hasUnsavedChanges = true,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
        statusHint = "Removed ${module.displayTitle()}",
      )
    }
  }

  fun cycleSwitchMode(moduleId: String) {
    _uiState.update { state ->
      pushUndoSnapshot(state)
      val updated =
        state.modules.map { m ->
          if (m.id == moduleId && m.type == ModuleType.SWITCH_SPDT) {
            val nextMode =
              when (m.params.switchMode) {
                SwitchMode.PASS -> SwitchMode.MUTE
                SwitchMode.MUTE -> SwitchMode.INVERT
                SwitchMode.INVERT -> SwitchMode.PASS
              }
            m.copy(params = m.params.copy(switchMode = nextMode))
          } else {
            m
          }
        }
      engine.updateParamsOnly(updated)
      state.copy(
        modules = updated,
        hasUnsavedChanges = true,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
      )
    }
  }

  fun renderWavExportBytes(durationSec: Float): ByteArray {
    val state = _uiState.value
    val samples = engine.renderOfflineWavSamples(state.modules, state.wires, durationSec)
    return AudioExporter.encodePcm16Wav(samples)
  }

  fun renderStereoWavExportBytes(durationSec: Float): ByteArray {
    val state = _uiState.value
    val (left, right) = engine.renderOfflineStereoWavSamples(state.modules, state.wires, durationSec)
    return AudioExporter.encodePcm16StereoWav(left, right)
  }

  fun onPortTapped(port: PortRef) {
    val currentPending = _uiState.value.pendingPort
    if (currentPending == null) {
      _uiState.update {
        it.copy(
          pendingPort = port,
          selectedWireId = null,
          statusHint =
            if (port.direction == PortDirection.OUTPUT) "Tap input jack"
            else "Tap output jack",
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
      _uiState.update { it.copy(pendingPort = null, statusHint = "Cannot patch to self") }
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
      _uiState.update { it.copy(pendingPort = null, statusHint = "Already patched") }
      return
    }

    pushUndoSnapshot(state)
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
        hasUnsavedChanges = true,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
        statusHint = "Patched",
      )
    }
  }

  fun replaceWire(oldWireId: String, outPort: PortRef, inPort: PortRef) {
    if (outPort.direction != PortDirection.OUTPUT || inPort.direction != PortDirection.INPUT) return
    val state = _uiState.value
    val existingOld = state.wires.find { it.id == oldWireId }
    if (outPort.moduleId == inPort.moduleId) {
      if (existingOld != null) removeWire(oldWireId)
      return
    }
    if (existingOld != null &&
      existingOld.fromModuleId == outPort.moduleId &&
      existingOld.fromPortId == outPort.portId &&
      existingOld.toModuleId == inPort.moduleId &&
      existingOld.toPortId == inPort.portId
    ) {
      _uiState.update { it.copy(pendingPort = null) }
      return
    }
    val duplicateOther =
      state.wires.any {
        it.id != oldWireId &&
          it.fromModuleId == outPort.moduleId &&
          it.fromPortId == outPort.portId &&
          it.toModuleId == inPort.moduleId &&
          it.toPortId == inPort.portId
      }
    if (duplicateOther) {
      removeWire(oldWireId)
      return
    }
    pushUndoSnapshot(state)
    val newWire =
      WireConnection(
        id = "w_${UUID.randomUUID().toString().take(8)}",
        fromModuleId = outPort.moduleId,
        fromPortId = outPort.portId,
        toModuleId = inPort.moduleId,
        toPortId = inPort.portId,
      )
    val updatedWires = state.wires.filterNot { it.id == oldWireId } + newWire
    engine.updateCircuit(state.modules, updatedWires)
    _uiState.update {
      it.copy(
        wires = updatedWires,
        pendingPort = null,
        selectedWireId = newWire.id,
        hasUnsavedChanges = true,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
        statusHint = "Re-patched",
      )
    }
  }

  fun removeWire(wireId: String) {
    val state = _uiState.value
    if (state.wires.none { it.id == wireId }) return
    pushUndoSnapshot(state)
    val updatedWires = state.wires.filterNot { it.id == wireId }
    engine.updateCircuit(state.modules, updatedWires)
    _uiState.update {
      it.copy(
        wires = updatedWires,
        selectedWireId = if (it.selectedWireId == wireId) null else it.selectedWireId,
        hasUnsavedChanges = true,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
        statusHint = "Disconnected",
      )
    }
  }

  fun updateModuleParams(moduleId: String, transform: (ModuleParams) -> ModuleParams) {
    _uiState.update { state ->
      pushContinuousUndoIfNeeded("param:$moduleId", state)
      val updated =
        state.modules.map { m ->
          if (m.id == moduleId) {
            val next = transform(m.params)
            val clamped =
              next.copy(
                visualizerLedCount = next.visualizerLedCount.coerceIn(3, 30),
                volumeGain = next.volumeGain.coerceIn(0f, 2.0f),
                reverbSize = next.reverbSize.coerceIn(0f, 1f),
                reverbDamping = next.reverbDamping.coerceIn(0f, 1f),
                reverbMix = next.reverbMix.coerceIn(0f, 1f),
                compThresholdDb = next.compThresholdDb.coerceIn(-48f, -1f),
                compRatio = next.compRatio.coerceIn(1.1f, 20f),
                compMakeupDb = next.compMakeupDb.coerceIn(-6f, 24f),
                limiterDriveDb = next.limiterDriveDb.coerceIn(-6f, 18f),
                limiterCeilingDb = next.limiterCeilingDb.coerceIn(-18f, 0f),
                fxRateHz = next.fxRateHz.coerceIn(0.08f, 24f),
                fxDepth = next.fxDepth.coerceIn(0f, 1f),
                fxFeedback = next.fxFeedback.coerceIn(-0.75f, 0.75f),
                fxMix = next.fxMix.coerceIn(0f, 1f),
                geq60Db = next.geq60Db.coerceIn(-18f, 18f),
                geq250Db = next.geq250Db.coerceIn(-18f, 18f),
                geq1kDb = next.geq1kDb.coerceIn(-18f, 18f),
                geq4kDb = next.geq4kDb.coerceIn(-18f, 18f),
                geq12kDb = next.geq12kDb.coerceIn(-18f, 18f),
                stereoLeftGain = next.stereoLeftGain.coerceIn(0f, 2.0f),
                stereoRightGain = next.stereoRightGain.coerceIn(0f, 2.0f),
                stereoMixBalance = next.stereoMixBalance.coerceIn(0f, 1.0f),
                smootherStrength = next.smootherStrength.coerceIn(0f, 1.0f),
                smootherVocalFocus = next.smootherVocalFocus.coerceIn(0f, 1.0f),
                smootherGate = next.smootherGate.coerceIn(0f, 1.0f),
                exciterAir = next.exciterAir.coerceIn(0f, 1.0f),
                exciterSub = next.exciterSub.coerceIn(0f, 1.0f),
                shimmerMix = next.shimmerMix.coerceIn(0f, 1.0f),
                shimmerPitchSt = next.shimmerPitchSt.coerceIn(-12f, 24f),
                monitorTweeterDb = next.monitorTweeterDb.coerceIn(-12f, 12f),
                monitorSubDb = next.monitorSubDb.coerceIn(-12f, 12f),
              )
            m.copy(params = clamped)
          } else {
            m
          }
        }
      engine.updateParamsOnly(updated)
      state.copy(
        modules = updated,
        hasUnsavedChanges = true,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
      )
    }
  }

  fun triggerEnvelope(moduleId: String) {
    engine.triggerEnvelope(moduleId)
    val state = _uiState.value
    val mod = state.modules.find { it.id == moduleId }
    if (mod?.type == ModuleType.KICK_DRUM && !state.audioPlaying) {
      _uiState.update { it.copy(statusHint = "Kick hit queued — tap Play to hear output") }
    }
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
    clearHistory()
    restoreEmbeddedAudioClips(preset.modules, emptyMap())
    engine.updateCircuit(preset.modules, preset.wires)
    _uiState.update {
      it.copy(
        modules = preset.modules,
        wires = preset.wires,
        selectedModuleId =
          preset.modules.firstOrNull { m -> m.type == ModuleType.AMPLIFIER_MACHINE }?.id
            ?: preset.modules.firstOrNull { m ->
              m.type == ModuleType.CLASS_A_AMP || m.type == ModuleType.NPN_TRANSISTOR || m.type == ModuleType.FILTER
            }?.id
            ?: preset.modules.firstOrNull()?.id,
        selectedWireId = null,
        pendingPort = null,
        activePresetName = preset.name,
        currentSaveFileName = null,
        currentSaveDisplayName = null,
        hasUnsavedChanges = false,
        canUndo = false,
        canRedo = false,
        panX = 20f,
        panY = 54f,
        zoom = 0.74f,
        statusHint = "Loaded ${preset.name}",
      )
    }
    persistAutosave(_uiState.value)
  }

  override fun onCleared() {
    persistAutosave(_uiState.value)
    super.onCleared()
    engine.stop()
  }
}
