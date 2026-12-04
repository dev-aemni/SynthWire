package com.example.audio

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LabBgDeep
import com.example.ui.theme.LabGridMajor
import com.example.ui.theme.LabGridMinor
import com.example.ui.theme.LabInset
import com.example.ui.theme.NeuShadowDark
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalMagenta
import com.example.ui.theme.neuGlass
import com.example.ui.theme.neuInset
import com.example.ui.theme.neuRaised
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.StateFlow

private data class DragWireState(
  val startPort: PortRef,
  val startScreenPx: Offset,
  val currentScreenPx: Offset,
  val snappedTarget: PortRef?,
  val snappedScreenPx: Offset?,
  val detachedWireId: String? = null,
)

@Composable
fun CircuitCanvas(
  uiState: CircuitUiState,
  telemetryFlow: StateFlow<AudioTelemetry>,
  onPanZoom: (Float, Float, Float) -> Unit,
  onSelectModule: (String?) -> Unit,
  onSelectWire: (String?) -> Unit,
  onMoveModule: (String, Float, Float) -> Unit,
  onPortTapped: (PortRef) -> Unit,
  onConnectPorts: (PortRef, PortRef) -> Unit,
  onRemoveWire: (String) -> Unit,
  onTriggerEnvelope: (String) -> Unit,
  onCycleSwitch: (String) -> Unit,
  modifier: Modifier = Modifier,
  onToggleFilePlaying: (String, Boolean) -> Unit = { _, _ -> },
  onReplaceWire: (String, PortRef, PortRef) -> Unit = { _, outP, inP -> onConnectPorts(outP, inP) },
) {
  val density = LocalDensity.current.density
  var dragWire by remember { mutableStateOf<DragWireState?>(null) }

  val moduleMap = remember(uiState.modules) { uiState.modules.associateBy { it.id } }

  LaunchedEffect(uiState.activePresetName, uiState.wires, uiState.modules) {
    val dw = dragWire
    if (dw != null) {
      val missingModule = moduleMap[dw.startPort.moduleId] == null
      val missingDetachedWire =
        dw.detachedWireId != null && uiState.wires.none { it.id == dw.detachedWireId }
      if (missingModule || missingDetachedWire) {
        dragWire = null
      }
    }
  }

  // Keep latest state in rememberUpdatedState so pointerInput(Unit) NEVER restarts mid-pan/zoom!
  val latestPanX by rememberUpdatedState(uiState.panX)
  val latestPanY by rememberUpdatedState(uiState.panY)
  val latestZoom by rememberUpdatedState(uiState.zoom)
  val latestWires by rememberUpdatedState(uiState.wires)
  val latestModules by rememberUpdatedState(uiState.modules)
  val latestModuleMap by rememberUpdatedState(moduleMap)
  val latestOnPanZoom by rememberUpdatedState(onPanZoom)
  val latestOnSelectModule by rememberUpdatedState(onSelectModule)
  val latestOnSelectWire by rememberUpdatedState(onSelectWire)
  val latestOnConnectPorts by rememberUpdatedState(onConnectPorts)
  val latestOnReplaceWire by rememberUpdatedState(onReplaceWire)
  val latestOnRemoveWire by rememberUpdatedState(onRemoveWire)

  fun findSnapTarget(
    startPort: PortRef,
    pointerScreenPx: Offset,
  ): Pair<PortRef, Offset>? {
    val maxSnapPx = 44f * density
    var bestDist = Float.MAX_VALUE
    var best: Pair<PortRef, Offset>? = null
    for (m in latestModules) {
      if (m.id == startPort.moduleId) continue
      for (p in m.ports) {
        if (p.direction == startPort.direction) continue
        val world = CircuitGeometry.portWorldDp(m, p.id) ?: continue
        val scr =
          CircuitGeometry.worldDpToScreenPx(world, latestPanX, latestPanY, latestZoom, density)
        val dist = hypot(scr.x - pointerScreenPx.x, scr.y - pointerScreenPx.y)
        if (dist < maxSnapPx && dist < bestDist) {
          bestDist = dist
          best = PortRef(m.id, p.id, p.direction, p.kind) to scr
        }
      }
    }
    return best
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(LabBgDeep)
        .pointerInput(Unit) {
          detectTransformGestures { _, pan, zoomChange, _ ->
            latestOnPanZoom(pan.x / density, pan.y / density, zoomChange)
          }
        }
        .pointerInput(Unit) {
          detectTapGestures { tapOffset ->
            val hitWire =
              findNearestWire(
                tapPx = tapOffset,
                wires = latestWires,
                moduleMap = latestModuleMap,
                panX = latestPanX,
                panY = latestPanY,
                zoom = latestZoom,
                density = density,
                thresholdPx = 22f * density,
              )
            if (hitWire != null) {
              latestOnSelectWire(hitWire.id)
            } else {
              latestOnSelectModule(null)
              latestOnSelectWire(null)
            }
          }
        }
  ) {
    // Isolated Wire & Grid Canvas: only this Canvas reads telemetryFlow so Module cards NEVER recompose on audio ticks!
    WireAndGridCanvasLayer(
      uiState = uiState,
      moduleMap = moduleMap,
      telemetryFlow = telemetryFlow,
      dragWire = dragWire,
      density = density,
    )

    // World-space Color-Tinted Neumorphic Module Cards Layer
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .graphicsLayer {
            translationX = uiState.panX * density
            translationY = uiState.panY * density
            scaleX = uiState.zoom
            scaleY = uiState.zoom
            transformOrigin = TransformOrigin(0f, 0f)
          }
    ) {
      for (module in uiState.modules) {
        val isSelected = uiState.selectedModuleId == module.id
        val connectedPorts =
          remember(uiState.wires, module.id) {
            uiState.wires
              .flatMap { w ->
                buildList {
                  if (w.fromModuleId == module.id) add(w.fromPortId)
                  if (w.toModuleId == module.id) add(w.toPortId)
                }
              }
              .toSet()
          }
        ModuleNodeCard(
          module = module,
          telemetryFlow = telemetryFlow,
          isSelected = isSelected,
          isDecoding = module.id in uiState.decodingModuleIds,
          pendingPort = uiState.pendingPort,
          connectedPorts = connectedPorts,
          snappedPortId =
            dragWire?.snappedTarget?.takeIf { it.moduleId == module.id }?.portId,
          onSelect = { onSelectModule(module.id) },
          onMoveDelta = { dxDp, dyDp -> onMoveModule(module.id, dxDp, dyDp) },
          onPortTapped = onPortTapped,
          onStartPortDrag = { portRef ->
            val world = CircuitGeometry.portWorldDp(module, portRef.portId)
            if (world != null) {
              val scr =
                CircuitGeometry.worldDpToScreenPx(world, latestPanX, latestPanY, latestZoom, density)
              dragWire = DragWireState(portRef, scr, scr, null, null)
            }
          },
          onDragPortMove = { deltaWorldDp ->
            dragWire?.let { cur ->
              val nextScr =
                Offset(
                  cur.currentScreenPx.x + deltaWorldDp.x * density * latestZoom,
                  cur.currentScreenPx.y + deltaWorldDp.y * density * latestZoom,
                )
              val snap = findSnapTarget(cur.startPort, nextScr)
              dragWire =
                cur.copy(
                  currentScreenPx = nextScr,
                  snappedTarget = snap?.first,
                  snappedScreenPx = snap?.second,
                )
            }
          },
          onEndPortDrag = {
            dragWire?.let { cur ->
              val target = cur.snappedTarget
              if (target != null) {
                val (outP, inP) =
                  if (cur.startPort.direction == PortDirection.OUTPUT) cur.startPort to target
                  else target to cur.startPort
                onConnectPorts(outP, inP)
              }
            }
            dragWire = null
          },
          onCancelPortDrag = { dragWire = null },
          onQuickTrigger = { onTriggerEnvelope(module.id) },
          onCycleSwitch = { onCycleSwitch(module.id) },
          onToggleFilePlaying = { playing -> onToggleFilePlaying(module.id, playing) },
        )
      }
    }

    // Lightweight Signal LED Dot Overlay (decoupled from cards so LEDs pulse smoothly without recomposing cards)
    SignalLedOverlayLayer(
      modules = uiState.modules,
      telemetryFlow = telemetryFlow,
      panX = uiState.panX,
      panY = uiState.panY,
      zoom = uiState.zoom,
      density = density,
    )

    // Selected Wire Endpoint Drag-to-Disconnect & Reconnect Handles
    val selectedWire = uiState.wires.find { it.id == uiState.selectedWireId }
    if (selectedWire != null) {
      val fromMod = moduleMap[selectedWire.fromModuleId]
      val toMod = moduleMap[selectedWire.toModuleId]
      val fromPortDef = fromMod?.ports?.find { it.id == selectedWire.fromPortId }
      val toPortDef = toMod?.ports?.find { it.id == selectedWire.toPortId }
      val fromWorld = fromMod?.let { CircuitGeometry.portWorldDp(it, selectedWire.fromPortId) }
      val toWorld = toMod?.let { CircuitGeometry.portWorldDp(it, selectedWire.toPortId) }

      if (fromMod != null && toMod != null && fromPortDef != null && toPortDef != null && fromWorld != null && toWorld != null) {
        val fromPx = CircuitGeometry.worldDpToScreenPx(fromWorld, uiState.panX, uiState.panY, uiState.zoom, density)
        val toPx = CircuitGeometry.worldDpToScreenPx(toWorld, uiState.panX, uiState.panY, uiState.zoom, density)
        val fromRef = PortRef(fromMod.id, fromPortDef.id, fromPortDef.direction, fromPortDef.kind)
        val toRef = PortRef(toMod.id, toPortDef.id, toPortDef.direction, toPortDef.kind)

        val isDraggingThisWire = dragWire?.detachedWireId == selectedWire.id

        // Dragging FROM jack detaches FROM end visually while keeping handle mounted until release
        SelectedWireEndpointHandle(
          wireId = selectedWire.id,
          grabbedScreenPx = fromPx,
          oppositePort = toRef,
          density = density,
          isDragging = isDraggingThisWire,
          testTag = "wire_handle_from",
          onDetachAndStartDrag = {
            dragWire = DragWireState(toRef, toPx, fromPx, null, null, detachedWireId = selectedWire.id)
          },
          onMoveDrag = { deltaPx ->
            dragWire?.let { cur ->
              val nextScr = cur.currentScreenPx + deltaPx
              val snap = findSnapTarget(cur.startPort, nextScr)
              dragWire =
                cur.copy(
                  currentScreenPx = nextScr,
                  snappedTarget = snap?.first,
                  snappedScreenPx = snap?.second,
                )
            }
          },
          onFinishDrag = {
            val cur = dragWire
            dragWire = null
            if (cur != null) {
              val target = cur.snappedTarget
              val wireIdToReplace = cur.detachedWireId
              if (target != null) {
                val (outP, inP) =
                  if (cur.startPort.direction == PortDirection.OUTPUT) cur.startPort to target
                  else target to cur.startPort
                if (wireIdToReplace != null) {
                  latestOnReplaceWire(wireIdToReplace, outP, inP)
                } else {
                  latestOnConnectPorts(outP, inP)
                }
              } else if (wireIdToReplace != null) {
                latestOnRemoveWire(wireIdToReplace)
              }
            }
          },
          onCancelDrag = { dragWire = null },
        )

        // Dragging TO jack detaches TO end visually while keeping handle mounted until release
        SelectedWireEndpointHandle(
          wireId = selectedWire.id,
          grabbedScreenPx = toPx,
          oppositePort = fromRef,
          density = density,
          isDragging = isDraggingThisWire,
          testTag = "wire_handle_to",
          onDetachAndStartDrag = {
            dragWire = DragWireState(fromRef, fromPx, toPx, null, null, detachedWireId = selectedWire.id)
          },
          onMoveDrag = { deltaPx ->
            dragWire?.let { cur ->
              val nextScr = cur.currentScreenPx + deltaPx
              val snap = findSnapTarget(cur.startPort, nextScr)
              dragWire =
                cur.copy(
                  currentScreenPx = nextScr,
                  snappedTarget = snap?.first,
                  snappedScreenPx = snap?.second,
                )
            }
          },
          onFinishDrag = {
            val cur = dragWire
            dragWire = null
            if (cur != null) {
              val target = cur.snappedTarget
              val wireIdToReplace = cur.detachedWireId
              if (target != null) {
                val (outP, inP) =
                  if (cur.startPort.direction == PortDirection.OUTPUT) cur.startPort to target
                  else target to cur.startPort
                if (wireIdToReplace != null) {
                  latestOnReplaceWire(wireIdToReplace, outP, inP)
                } else {
                  latestOnConnectPorts(outP, inP)
                }
              } else if (wireIdToReplace != null) {
                latestOnRemoveWire(wireIdToReplace)
              }
            }
          },
          onCancelDrag = { dragWire = null },
        )
      }
    }
  }
}

@Composable
private fun SelectedWireEndpointHandle(
  wireId: String,
  grabbedScreenPx: Offset,
  oppositePort: PortRef,
  density: Float,
  isDragging: Boolean,
  testTag: String,
  onDetachAndStartDrag: () -> Unit,
  onMoveDrag: (Offset) -> Unit,
  onFinishDrag: () -> Unit,
  onCancelDrag: () -> Unit,
) {
  val sizeDp = 36f
  val latestOnDetach by rememberUpdatedState(onDetachAndStartDrag)
  val latestOnMove by rememberUpdatedState(onMoveDrag)
  val latestOnFinish by rememberUpdatedState(onFinishDrag)
  val latestOnCancel by rememberUpdatedState(onCancelDrag)

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier
        .offset {
          IntOffset(
            (grabbedScreenPx.x - (sizeDp * 0.5f) * density).roundToInt(),
            (grabbedScreenPx.y - (sizeDp * 0.5f) * density).roundToInt(),
          )
        }
        .size(sizeDp.dp)
        .testTag(testTag)
        .pointerInput(wireId, oppositePort) {
          detectDragGestures(
            onDragStart = { latestOnDetach() },
            onDrag = { change, dragAmount ->
              change.consume()
              latestOnMove(dragAmount)
            },
            onDragEnd = { latestOnFinish() },
            onDragCancel = { latestOnCancel() },
          )
        },
  ) {
    if (!isDragging) {
      Box(
        modifier =
          Modifier
            .size(18.dp)
            .clip(CircleShape)
            .background(SignalMagenta.copy(alpha = 0.25f))
            .border(2.dp, Color.White, CircleShape)
      )
    }
  }
}

@Composable
private fun WireAndGridCanvasLayer(
  uiState: CircuitUiState,
  moduleMap: Map<String, SynthModule>,
  telemetryFlow: StateFlow<AudioTelemetry>,
  dragWire: DragWireState?,
  density: Float,
) {
  val telemetry by telemetryFlow.collectAsStateWithLifecycle()
  val infiniteTransition = rememberInfiniteTransition(label = "circuit_pulse")
  val pulsePhase by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
      label = "wire_flow",
    )
  val sharedMeasure = remember { PathMeasure() }

  Canvas(modifier = Modifier.fillMaxSize()) {
    drawNeumorphicLabGrid(uiState.panX, uiState.panY, uiState.zoom, density)

    for (wire in uiState.wires) {
      if (wire.id == dragWire?.detachedWireId) continue
      val fromMod = moduleMap[wire.fromModuleId] ?: continue
      val toMod = moduleMap[wire.toModuleId] ?: continue
      val fromWorld = CircuitGeometry.portWorldDp(fromMod, wire.fromPortId) ?: continue
      val toWorld = CircuitGeometry.portWorldDp(toMod, wire.toPortId) ?: continue
      val p1 = CircuitGeometry.worldDpToScreenPx(fromWorld, uiState.panX, uiState.panY, uiState.zoom, density)
      val p2 = CircuitGeometry.worldDpToScreenPx(toWorld, uiState.panX, uiState.panY, uiState.zoom, density)
      val fromPortDef = fromMod.ports.find { it.id == wire.fromPortId }
      val wireColor =
        if (fromPortDef?.kind == PortSignalKind.CV) SignalAmber else PhosphorCyan
      val rms = telemetry.wireLevels[wire.id] ?: 0f
      val isSelected = uiState.selectedWireId == wire.id

      drawAnimatedWire(
        start = p1,
        end = p2,
        color = wireColor,
        rmsLevel = rms,
        isSelected = isSelected,
        pulsePhase = pulsePhase,
        density = density,
        zoom = uiState.zoom,
        measure = sharedMeasure,
      )
      if (isSelected) {
        val ringR = 11f * density
        drawCircle(SignalMagenta.copy(alpha = 0.35f), radius = ringR, center = p1)
        drawCircle(SignalMagenta, radius = ringR, center = p1, style = Stroke(2.2f * density))
        drawCircle(SignalMagenta.copy(alpha = 0.35f), radius = ringR, center = p2)
        drawCircle(SignalMagenta, radius = ringR, center = p2, style = Stroke(2.2f * density))
      }
    }

    dragWire?.let { dw ->
      val anchorPx =
        moduleMap[dw.startPort.moduleId]?.let { mod ->
          CircuitGeometry.portWorldDp(mod, dw.startPort.portId)?.let { world ->
            CircuitGeometry.worldDpToScreenPx(world, uiState.panX, uiState.panY, uiState.zoom, density)
          }
        } ?: dw.startScreenPx
      val end = dw.snappedScreenPx ?: dw.currentScreenPx
      val (p1, p2) =
        if (dw.startPort.direction == PortDirection.OUTPUT) anchorPx to end
        else end to anchorPx
      val previewColor =
        if (dw.startPort.kind == PortSignalKind.CV) SignalAmber else PhosphorCyan
      drawPreviewWire(
        start = p1,
        end = p2,
        color = if (dw.snappedTarget != null) previewColor else previewColor.copy(alpha = 0.75f),
        snapped = dw.snappedTarget != null,
        density = density,
      )
    }
  }
}

@Composable
private fun SignalLedOverlayLayer(
  modules: List<SynthModule>,
  telemetryFlow: StateFlow<AudioTelemetry>,
  panX: Float,
  panY: Float,
  zoom: Float,
  density: Float,
) {
  val telemetry by telemetryFlow.collectAsStateWithLifecycle()
  Canvas(modifier = Modifier.fillMaxSize()) {
    for (m in modules) {
      val level = telemetry.moduleLevels[m.id] ?: 0f
      if (level <= 0.02f) continue
      val accent = CircuitGeometry.accentColorFor(m)
      val w = CircuitGeometry.nodeWidthDp(m)
      val ledWorld = Offset(m.x + w - 18f, m.y + CircuitGeometry.HEADER_HEIGHT_DP * 0.5f)
      val ledPx = CircuitGeometry.worldDpToScreenPx(ledWorld, panX, panY, zoom, density)
      val r = (4f * density * zoom).coerceIn(2.5f, 8f)
      val alpha = (level * 1.4f).coerceIn(0f, 0.95f)
      drawCircle(color = accent.copy(alpha = alpha * 0.35f), radius = r * 1.9f, center = ledPx)
      drawCircle(color = accent.copy(alpha = alpha), radius = r, center = ledPx)
    }
  }
}

@Composable
private fun ModuleNodeCard(
  module: SynthModule,
  telemetryFlow: StateFlow<AudioTelemetry>,
  isSelected: Boolean,
  isDecoding: Boolean,
  pendingPort: PortRef?,
  connectedPorts: Set<String>,
  snappedPortId: String?,
  onSelect: () -> Unit,
  onMoveDelta: (Float, Float) -> Unit,
  onPortTapped: (PortRef) -> Unit,
  onStartPortDrag: (PortRef) -> Unit,
  onDragPortMove: (Offset) -> Unit,
  onEndPortDrag: () -> Unit,
  onCancelPortDrag: () -> Unit,
  onQuickTrigger: () -> Unit,
  onCycleSwitch: () -> Unit,
  onToggleFilePlaying: (Boolean) -> Unit,
) {
  val density = LocalDensity.current.density
  val touchSlopPx = LocalViewConfiguration.current.touchSlop
  val accent = CircuitGeometry.accentColorFor(module)
  val cardColor = CircuitGeometry.cardSurfaceColorFor(module, isSelected)
  val totalW = CircuitGeometry.nodeWidthDp(module)
  val totalH = CircuitGeometry.nodeHeightDp(module)
  val ports = remember(module.type, module.params.mixerChannels, module.params.customAmpDef) { module.ports }
  val inputPorts = remember(ports) { ports.filter { it.direction == PortDirection.INPUT } }
  val outputPorts = remember(ports) { ports.filter { it.direction == PortDirection.OUTPUT } }
  val maxRows = max(1, max(inputPorts.size, outputPorts.size))

  val latestOnSelect by rememberUpdatedState(onSelect)
  val latestOnMoveDelta by rememberUpdatedState(onMoveDelta)

  Box(
    modifier =
      Modifier
        .offset { IntOffset((module.x * density).roundToInt(), (module.y * density).roundToInt()) }
        .width(totalW.dp)
        .height(totalH.dp)
        .testTag("module_node_${module.id}")
  ) {
    // Tinted Soft White Neumorphic (or Frosted Glassmorphic) Hardware Block
    val isGlass = CircuitGeometry.isGlassModule(module.type)
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(horizontal = 6.dp)
          .then(
            if (isGlass) {
              Modifier.neuGlass(
                cornerRadius = 14.dp,
                elevation = if (isSelected) 7.dp else 5.dp,
                tintColor = accent,
                selected = isSelected,
              )
            } else {
              Modifier.neuRaised(
                cornerRadius = 14.dp,
                elevation = if (isSelected) 6.dp else 4.dp,
                surfaceColor = cardColor,
              )
            }
          )
          .then(
            if (isSelected) Modifier.border(1.8.dp, accent, RoundedCornerShape(14.dp))
            else Modifier.border(0.8.dp, accent.copy(alpha = if (isGlass) 0.38f else 0.25f), RoundedCornerShape(14.dp))
          )
          .clip(RoundedCornerShape(14.dp))
          .pointerInput(module.id) {
            awaitEachGesture {
              val down = awaitFirstDown(requireUnconsumed = false)
              if (!down.isConsumed) {
                down.consume()
              }
              var moved = false
              var totalDx = 0f
              var totalDy = 0f

              while (true) {
                val event = awaitPointerEvent()
                if (!moved && event.changes.count { it.pressed } > 1) {
                  break
                }
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) {
                  if (!moved) {
                    if (!change.isConsumed) {
                      change.consume()
                    }
                    latestOnSelect()
                  }
                  break
                }
                val delta = change.positionChange()
                if (delta != Offset.Zero) {
                  totalDx += delta.x
                  totalDy += delta.y
                  if (!moved && hypot(totalDx, totalDy) > touchSlopPx) {
                    moved = true
                    latestOnSelect()
                  }
                  if (moved) {
                    change.consume()
                    latestOnMoveDelta(delta.x / density, delta.y / density)
                  }
                }
              }
            }
          }
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        // Colored Tint Header Strip with Schematic Glyph + Title + Passive LED Socket
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier
              .fillMaxWidth()
              .height(CircuitGeometry.HEADER_HEIGHT_DP.dp)
              .background(accent.copy(alpha = 0.11f))
              .padding(horizontal = 10.dp),
        ) {
          ComponentBadgeGlyph(type = module.type, accent = accent)
          Spacer(Modifier.width(6.dp))
          Text(
            text = module.displayTitle().uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Box(
            modifier =
              Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.25f))
          )
        }

        // Debossed LCD / Spec Readout Well
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier =
            Modifier
              .fillMaxWidth()
              .padding(horizontal = 8.dp, vertical = 2.dp)
              .height((CircuitGeometry.SUMMARY_HEIGHT_DP - 4f).dp)
              .neuInset(cornerRadius = 7.dp, fillColor = LabInset.copy(alpha = 0.85f))
              .padding(horizontal = 8.dp),
        ) {
          Text(
            text = formatModuleSummary(module),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Medium),
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          if (module.type == ModuleType.ENVELOPE) {
            Text(
              text = "TRIG",
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
              color = SignalAmber,
              modifier =
                Modifier
                  .clip(RoundedCornerShape(4.dp))
                  .background(SignalAmber.copy(alpha = 0.18f))
                  .clickable { onQuickTrigger() }
                  .padding(horizontal = 5.dp, vertical = 1.dp),
            )
          }
        }

        // Embedded Hardware Visual Well (Woofers, Visualizers, LEDs, Switch, Kick Pad, Audio Timeline)
        ModuleHardwareVisualWell(
          module = module,
          telemetryFlow = telemetryFlow,
          accent = accent,
          onCycleSwitch = {
            latestOnSelect()
            onCycleSwitch()
          },
          onQuickTrigger = {
            latestOnSelect()
            onQuickTrigger()
          },
          isDecoding = isDecoding,
          onToggleFilePlaying = { playing ->
            latestOnSelect()
            onToggleFilePlaying(playing)
          },
        )

        // Port Label Rows
        Column(modifier = Modifier.fillMaxWidth()) {
          for (row in 0 until maxRows) {
            val inPort = inputPorts.getOrNull(row)
            val outPort = outputPorts.getOrNull(row)
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier =
                Modifier
                  .fillMaxWidth()
                  .height(CircuitGeometry.PORT_ROW_HEIGHT_DP.dp)
                  .padding(horizontal = 12.dp),
            ) {
              Text(
                text = inPort?.label ?: "",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Medium),
                color = if (inPort?.kind == PortSignalKind.CV) SignalAmber else InkSecondary,
              )
              Text(
                text = outPort?.label ?: "",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Medium),
                color = if (outPort?.kind == PortSignalKind.CV) SignalAmber else PhosphorCyan,
              )
            }
          }
        }
      }
    }

    // Physical Patch Jacks overlaid on left/right edges
    for (port in ports) {
      val local = CircuitGeometry.portLocalOffsetDp(module, port.id) ?: continue
      val portRef = PortRef(module.id, port.id, port.direction, port.kind)
      val isPending =
        pendingPort?.moduleId == module.id && pendingPort.portId == port.id
      val isSnapped = snappedPortId == port.id
      val isConnected = connectedPorts.contains(port.id)
      val jackColor = if (port.kind == PortSignalKind.CV) SignalAmber else PhosphorCyan
      val hitSizeDp = 26f

      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier
            .offset {
              IntOffset(
                ((local.x - hitSizeDp * 0.5f) * density).roundToInt(),
                ((local.y - hitSizeDp * 0.5f) * density).roundToInt(),
              )
            }
            .size(hitSizeDp.dp)
            .testTag("port_${module.id}_${port.id}")
            .pointerInput(module.id, port.id) {
              detectTapGestures { onPortTapped(portRef) }
            }
            .pointerInput(module.id, port.id) {
              detectDragGestures(
                onDragStart = { onStartPortDrag(portRef) },
                onDrag = { change, dragAmount ->
                  change.consume()
                  onDragPortMove(Offset(dragAmount.x / density, dragAmount.y / density))
                },
                onDragEnd = { onEndPortDrag() },
                onDragCancel = { onCancelPortDrag() },
              )
            },
      ) {
        Box(
          modifier =
            Modifier
              .size(if (isPending || isSnapped) 17.dp else 13.dp)
              .clip(CircleShape)
              .background(
                when {
                  isPending || isSnapped -> jackColor
                  isConnected -> jackColor
                  else -> LabInset
                }
              )
              .border(
                width = 2.dp,
                color = if (isPending || isSnapped) Color.White else jackColor,
                shape = CircleShape,
              )
        )
      }
    }
  }
}

@Composable
fun ComponentBadgeGlyph(type: ModuleType, accent: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(18.dp)) {
    val w = size.width
    val h = size.height
    val sw = 1.7.dp.toPx()
    val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (type) {
      ModuleType.RESISTOR -> {
        val p =
          Path().apply {
            moveTo(0f, h * 0.5f)
            lineTo(w * 0.18f, h * 0.5f)
            lineTo(w * 0.28f, h * 0.22f)
            lineTo(w * 0.44f, h * 0.78f)
            lineTo(w * 0.60f, h * 0.22f)
            lineTo(w * 0.74f, h * 0.78f)
            lineTo(w * 0.84f, h * 0.5f)
            lineTo(w, h * 0.5f)
          }
        drawPath(p, accent, style = stroke)
      }
      ModuleType.POTENTIOMETER -> {
        val p =
          Path().apply {
            moveTo(0f, h * 0.62f)
            lineTo(w * 0.2f, h * 0.62f)
            lineTo(w * 0.32f, h * 0.36f)
            lineTo(w * 0.48f, h * 0.82f)
            lineTo(w * 0.64f, h * 0.36f)
            lineTo(w * 0.78f, h * 0.62f)
            lineTo(w, h * 0.62f)
          }
        drawPath(p, accent, style = stroke)
        // Wiper arrow pointing down
        drawLine(accent, Offset(w * 0.5f, h * 0.05f), Offset(w * 0.5f, h * 0.35f), strokeWidth = sw)
        drawLine(accent, Offset(w * 0.38f, h * 0.24f), Offset(w * 0.5f, h * 0.36f), strokeWidth = sw)
        drawLine(accent, Offset(w * 0.62f, h * 0.24f), Offset(w * 0.5f, h * 0.36f), strokeWidth = sw)
      }
      ModuleType.CAPACITOR_NP -> {
        drawLine(accent, Offset(0f, h * 0.5f), Offset(w * 0.38f, h * 0.5f), strokeWidth = sw)
        drawLine(accent, Offset(w * 0.38f, h * 0.18f), Offset(w * 0.38f, h * 0.82f), strokeWidth = sw)
        drawLine(accent, Offset(w * 0.62f, h * 0.18f), Offset(w * 0.62f, h * 0.82f), strokeWidth = sw)
        drawLine(accent, Offset(w * 0.62f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = sw)
      }
      ModuleType.CAPACITOR_POL -> {
        drawLine(accent, Offset(0f, h * 0.5f), Offset(w * 0.36f, h * 0.5f), strokeWidth = sw)
        drawLine(accent, Offset(w * 0.36f, h * 0.16f), Offset(w * 0.36f, h * 0.84f), strokeWidth = sw)
        val curve =
          Path().apply {
            moveTo(w * 0.68f, h * 0.18f)
            quadraticTo(w * 0.52f, h * 0.5f, w * 0.68f, h * 0.82f)
          }
        drawPath(curve, accent, style = stroke)
        drawLine(accent, Offset(w * 0.62f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = sw)
        drawLine(accent, Offset(w * 0.1f, h * 0.24f), Offset(w * 0.24f, h * 0.24f), strokeWidth = 1.2.dp.toPx())
        drawLine(accent, Offset(w * 0.17f, h * 0.17f), Offset(w * 0.17f, h * 0.31f), strokeWidth = 1.2.dp.toPx())
      }
      ModuleType.INDUCTOR -> {
        val coils =
          Path().apply {
            moveTo(0f, h * 0.65f)
            quadraticTo(w * 0.16f, h * 0.15f, w * 0.33f, h * 0.65f)
            quadraticTo(w * 0.50f, h * 0.15f, w * 0.67f, h * 0.65f)
            quadraticTo(w * 0.84f, h * 0.15f, w, h * 0.65f)
          }
        drawPath(coils, accent, style = stroke)
      }
      ModuleType.NPN_TRANSISTOR -> {
        drawCircle(accent, radius = w * 0.44f, style = Stroke(1.3.dp.toPx()))
        drawLine(accent, Offset(w * 0.34f, h * 0.26f), Offset(w * 0.34f, h * 0.74f), strokeWidth = sw)
        drawLine(accent, Offset(w * 0.08f, h * 0.5f), Offset(w * 0.34f, h * 0.5f), strokeWidth = sw)
        drawLine(accent, Offset(w * 0.34f, h * 0.38f), Offset(w * 0.78f, h * 0.2f), strokeWidth = sw)
        drawLine(accent, Offset(w * 0.34f, h * 0.62f), Offset(w * 0.78f, h * 0.8f), strokeWidth = sw)
      }
      ModuleType.DIODE_CLIPPER -> {
        // Anti-parallel diode pair
        val tri1 =
          Path().apply {
            moveTo(w * 0.28f, h * 0.18f)
            lineTo(w * 0.28f, h * 0.48f)
            lineTo(w * 0.66f, h * 0.33f)
            close()
          }
        drawPath(tri1, accent)
        drawLine(accent, Offset(w * 0.68f, h * 0.18f), Offset(w * 0.68f, h * 0.48f), strokeWidth = sw)
        val tri2 =
          Path().apply {
            moveTo(w * 0.72f, h * 0.52f)
            lineTo(w * 0.72f, h * 0.82f)
            lineTo(w * 0.34f, h * 0.67f)
            close()
          }
        drawPath(tri2, accent)
        drawLine(accent, Offset(w * 0.32f, h * 0.52f), Offset(w * 0.32f, h * 0.82f), strokeWidth = sw)
      }
      ModuleType.TRANSFORMER -> {
        val leftCoil =
          Path().apply {
            moveTo(w * 0.28f, h * 0.15f)
            quadraticTo(w * 0.05f, h * 0.32f, w * 0.28f, h * 0.5f)
            quadraticTo(w * 0.05f, h * 0.68f, w * 0.28f, h * 0.85f)
          }
        val rightCoil =
          Path().apply {
            moveTo(w * 0.72f, h * 0.15f)
            quadraticTo(w * 0.95f, h * 0.32f, w * 0.72f, h * 0.5f)
            quadraticTo(w * 0.95f, h * 0.68f, w * 0.72f, h * 0.85f)
          }
        drawPath(leftCoil, accent, style = stroke)
        drawPath(rightCoil, accent, style = stroke)
        drawLine(accent, Offset(w * 0.45f, h * 0.15f), Offset(w * 0.45f, h * 0.85f), strokeWidth = 1.3.dp.toPx())
        drawLine(accent, Offset(w * 0.55f, h * 0.15f), Offset(w * 0.55f, h * 0.85f), strokeWidth = 1.3.dp.toPx())
      }
      ModuleType.PREAMP -> {
        // Vacuum tube envelope + filament/grid/plate
        drawCircle(accent, radius = w * 0.44f, style = Stroke(1.3.dp.toPx()))
        drawLine(accent, Offset(w * 0.28f, h * 0.32f), Offset(w * 0.72f, h * 0.32f), strokeWidth = sw)
        drawLine(accent, Offset(w * 0.25f, h * 0.5f), Offset(w * 0.75f, h * 0.5f), strokeWidth = 1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f)))
        val cath = Path().apply {
          moveTo(w * 0.32f, h * 0.74f)
          lineTo(w * 0.5f, h * 0.58f)
          lineTo(w * 0.68f, h * 0.74f)
        }
        drawPath(cath, accent, style = stroke)
      }
      ModuleType.SPEAKER_CAB -> {
        drawRoundRect(accent, cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()), style = Stroke(1.4.dp.toPx()))
        drawCircle(accent, radius = w * 0.26f, style = stroke)
        drawCircle(accent, radius = w * 0.09f)
      }
      ModuleType.AMPLIFIER_MACHINE -> {
        val amp = Path().apply {
          moveTo(w * 0.12f, h * 0.14f)
          lineTo(w * 0.92f, h * 0.5f)
          lineTo(w * 0.12f, h * 0.86f)
          close()
        }
        drawPath(amp, accent.copy(alpha = 0.22f))
        drawPath(amp, accent, style = stroke)
      }
      ModuleType.CLASS_A_AMP -> {
        drawCircle(accent.copy(alpha = 0.20f), radius = w * 0.44f)
        drawCircle(accent, radius = w * 0.44f, style = Stroke(1.3.dp.toPx()))
        val tri = Path().apply {
          moveTo(w * 0.30f, h * 0.68f)
          lineTo(w * 0.50f, h * 0.24f)
          lineTo(w * 0.70f, h * 0.68f)
        }
        drawPath(tri, accent, style = stroke)
        drawLine(accent, Offset(w * 0.36f, h * 0.54f), Offset(w * 0.64f, h * 0.54f), strokeWidth = sw)
      }
      ModuleType.CLASS_D_AMP -> {
        val box = Path().apply {
          moveTo(w * 0.12f, h * 0.18f)
          lineTo(w * 0.88f, h * 0.5f)
          lineTo(w * 0.12f, h * 0.82f)
          close()
        }
        drawPath(box, accent.copy(alpha = 0.18f))
        drawPath(box, accent, style = stroke)
        val pwm = Path().apply {
          moveTo(w * 0.20f, h * 0.58f)
          lineTo(w * 0.32f, h * 0.58f)
          lineTo(w * 0.32f, h * 0.40f)
          lineTo(w * 0.48f, h * 0.40f)
          lineTo(w * 0.48f, h * 0.58f)
          lineTo(w * 0.60f, h * 0.58f)
        }
        drawPath(pwm, accent, style = Stroke(1.3.dp.toPx(), cap = StrokeCap.Round))
      }
      ModuleType.FUZZ_AMP -> {
        val jag = Path().apply {
          moveTo(w * 0.08f, h * 0.55f)
          lineTo(w * 0.24f, h * 0.20f)
          lineTo(w * 0.42f, h * 0.80f)
          lineTo(w * 0.58f, h * 0.20f)
          lineTo(w * 0.76f, h * 0.80f)
          lineTo(w * 0.92f, h * 0.45f)
        }
        drawPath(jag, accent, style = stroke)
      }
      ModuleType.BRIDGE_AMP -> {
        val t1 = Path().apply {
          moveTo(w * 0.08f, h * 0.16f)
          lineTo(w * 0.54f, h * 0.34f)
          lineTo(w * 0.08f, h * 0.52f)
          close()
        }
        val t2 = Path().apply {
          moveTo(w * 0.92f, h * 0.48f)
          lineTo(w * 0.46f, h * 0.66f)
          lineTo(w * 0.92f, h * 0.84f)
          close()
        }
        drawPath(t1, accent, style = stroke)
        drawPath(t2, accent, style = stroke)
      }
      ModuleType.CUSTOM_AMP -> {
        // SubCircuit IC package with left/right pins
        drawRoundRect(
          color = accent.copy(alpha = 0.20f),
          topLeft = Offset(w * 0.22f, h * 0.14f),
          size = Size(w * 0.56f, h * 0.72f),
          cornerRadius = CornerRadius(2.5.dp.toPx()),
        )
        drawRoundRect(
          color = accent,
          topLeft = Offset(w * 0.22f, h * 0.14f),
          size = Size(w * 0.56f, h * 0.72f),
          cornerRadius = CornerRadius(2.5.dp.toPx()),
          style = Stroke(1.4.dp.toPx()),
        )
        for (py in listOf(0.32f, 0.50f, 0.68f)) {
          drawLine(accent, Offset(w * 0.06f, h * py), Offset(w * 0.22f, h * py), strokeWidth = sw)
          drawLine(accent, Offset(w * 0.78f, h * py), Offset(w * 0.94f, h * py), strokeWidth = sw)
        }
        drawCircle(accent, radius = w * 0.11f, center = Offset(w * 0.50f, h * 0.50f))
      }
      ModuleType.PITCH_SHIFTER -> {
        // Up & down pitch shift arrows around center note wave
        val up = Path().apply {
          moveTo(w * 0.28f, h * 0.18f)
          lineTo(w * 0.14f, h * 0.36f)
          moveTo(w * 0.28f, h * 0.18f)
          lineTo(w * 0.42f, h * 0.36f)
          moveTo(w * 0.28f, h * 0.18f)
          lineTo(w * 0.28f, h * 0.82f)
        }
        val down = Path().apply {
          moveTo(w * 0.72f, h * 0.82f)
          lineTo(w * 0.58f, h * 0.64f)
          moveTo(w * 0.72f, h * 0.82f)
          lineTo(w * 0.86f, h * 0.64f)
          moveTo(w * 0.72f, h * 0.82f)
          lineTo(w * 0.72f, h * 0.18f)
        }
        drawPath(up, accent, style = stroke)
        drawPath(down, accent, style = stroke)
      }
      ModuleType.SIGNAL_SPLITTER -> {
        // 1-to-2 Y junction
        drawLine(accent, Offset(w * 0.08f, h * 0.50f), Offset(w * 0.44f, h * 0.50f), strokeWidth = sw)
        drawLine(accent, Offset(w * 0.44f, h * 0.50f), Offset(w * 0.88f, h * 0.24f), strokeWidth = sw)
        drawLine(accent, Offset(w * 0.44f, h * 0.50f), Offset(w * 0.88f, h * 0.76f), strokeWidth = sw)
        drawCircle(accent, radius = 2.4.dp.toPx(), center = Offset(w * 0.44f, h * 0.50f))
      }
      ModuleType.AC_GENERATOR, ModuleType.OSCILLATOR -> {
        drawCircle(accent, radius = w * 0.44f, style = Stroke(1.3.dp.toPx()))
        val sine =
          Path().apply {
            moveTo(w * 0.18f, h * 0.5f)
            quadraticTo(w * 0.34f, h * 0.2f, w * 0.5f, h * 0.5f)
            quadraticTo(w * 0.66f, h * 0.8f, w * 0.82f, h * 0.5f)
          }
        drawPath(sine, accent, style = stroke)
      }
      ModuleType.FILTER -> {
        val slope = Path().apply {
          moveTo(w * 0.08f, h * 0.36f)
          lineTo(w * 0.52f, h * 0.36f)
          lineTo(w * 0.64f, h * 0.22f)
          lineTo(w * 0.9f, h * 0.82f)
        }
        drawPath(slope, accent, style = stroke)
      }
      ModuleType.BASS, ModuleType.TREBLE -> {
        drawLine(accent, Offset(w * 0.25f, h * 0.15f), Offset(w * 0.25f, h * 0.85f), strokeWidth = sw)
        drawLine(accent, Offset(w * 0.5f, h * 0.15f), Offset(w * 0.5f, h * 0.85f), strokeWidth = sw)
        drawLine(accent, Offset(w * 0.75f, h * 0.15f), Offset(w * 0.75f, h * 0.85f), strokeWidth = sw)
        val knobY1 = if (type == ModuleType.BASS) h * 0.28f else h * 0.68f
        val knobY3 = if (type == ModuleType.BASS) h * 0.68f else h * 0.28f
        drawCircle(accent, radius = 2.4.dp.toPx(), center = Offset(w * 0.25f, knobY1))
        drawCircle(accent, radius = 2.4.dp.toPx(), center = Offset(w * 0.5f, h * 0.5f))
        drawCircle(accent, radius = 2.4.dp.toPx(), center = Offset(w * 0.75f, knobY3))
      }
      ModuleType.ENVELOPE -> {
        val adsr = Path().apply {
          moveTo(w * 0.06f, h * 0.8f)
          lineTo(w * 0.26f, h * 0.18f)
          lineTo(w * 0.48f, h * 0.48f)
          lineTo(w * 0.72f, h * 0.48f)
          lineTo(w * 0.94f, h * 0.8f)
        }
        drawPath(adsr, accent, style = stroke)
      }
      ModuleType.LFO -> {
        drawCircle(accent, radius = w * 0.36f, style = stroke)
        drawCircle(accent, radius = 2.2.dp.toPx(), center = Offset(w * 0.5f, h * 0.14f))
      }
      ModuleType.MIXER -> {
        drawCircle(accent, radius = w * 0.42f, style = stroke)
        drawLine(accent, Offset(w * 0.32f, h * 0.5f), Offset(w * 0.68f, h * 0.5f), strokeWidth = sw)
        drawLine(accent, Offset(w * 0.5f, h * 0.32f), Offset(w * 0.5f, h * 0.68f), strokeWidth = sw)
      }
      ModuleType.DELAY -> {
        drawCircle(accent, radius = w * 0.16f, center = Offset(w * 0.28f, h * 0.5f))
        drawCircle(accent.copy(alpha = 0.65f), radius = w * 0.14f, center = Offset(w * 0.56f, h * 0.5f))
        drawCircle(accent.copy(alpha = 0.35f), radius = w * 0.11f, center = Offset(w * 0.80f, h * 0.5f))
      }
      ModuleType.AUDIO_FILE -> {
        drawRoundRect(accent, topLeft = Offset(w * 0.16f, h * 0.12f), size = Size(w * 0.68f, h * 0.76f), cornerRadius = CornerRadius(2.dp.toPx()), style = Stroke(1.3.dp.toPx()))
        val note = Path().apply {
          moveTo(w * 0.45f, h * 0.66f)
          lineTo(w * 0.45f, h * 0.30f)
          lineTo(w * 0.66f, h * 0.38f)
        }
        drawPath(note, accent, style = stroke)
        drawCircle(accent, radius = 2.4.dp.toPx(), center = Offset(w * 0.38f, h * 0.66f))
      }
      ModuleType.KICK_DRUM -> {
        drawCircle(accent.copy(alpha = 0.20f), radius = w * 0.40f, center = Offset(w * 0.50f, h * 0.54f))
        drawCircle(accent, radius = w * 0.40f, center = Offset(w * 0.50f, h * 0.54f), style = Stroke(1.5.dp.toPx()))
        drawCircle(accent, radius = w * 0.16f, center = Offset(w * 0.50f, h * 0.54f))
        drawLine(accent, Offset(w * 0.24f, h * 0.12f), Offset(w * 0.48f, h * 0.46f), strokeWidth = sw)
      }
      ModuleType.AUDIO_IN -> {
        // Microphone capsule
        drawRoundRect(accent, topLeft = Offset(w * 0.34f, h * 0.14f), size = Size(w * 0.32f, h * 0.46f), cornerRadius = CornerRadius(4.dp.toPx()))
        val stand = Path().apply {
          moveTo(w * 0.22f, h * 0.46f)
          quadraticTo(w * 0.5f, h * 0.78f, w * 0.78f, h * 0.46f)
        }
        drawPath(stand, accent, style = stroke)
        drawLine(accent, Offset(w * 0.5f, h * 0.64f), Offset(w * 0.5f, h * 0.88f), strokeWidth = sw)
      }
      ModuleType.AUDIO_OUT -> {
        // Speaker cone + sound waves
        val cone = Path().apply {
          moveTo(w * 0.12f, h * 0.38f)
          lineTo(w * 0.34f, h * 0.38f)
          lineTo(w * 0.58f, h * 0.16f)
          lineTo(w * 0.58f, h * 0.84f)
          lineTo(w * 0.34f, h * 0.62f)
          lineTo(w * 0.12f, h * 0.62f)
          close()
        }
        drawPath(cone, accent)
        val arc1 = Path().apply {
          moveTo(w * 0.72f, h * 0.30f)
          quadraticTo(w * 0.88f, h * 0.5f, w * 0.72f, h * 0.70f)
        }
        drawPath(arc1, accent, style = stroke)
      }
      ModuleType.WOOFER, ModuleType.SUBWOOFER -> {
        val outerR = if (type == ModuleType.SUBWOOFER) w * 0.45f else w * 0.42f
        drawCircle(accent.copy(alpha = 0.18f), radius = outerR)
        drawCircle(accent, radius = outerR, style = Stroke(1.6.dp.toPx()))
        drawCircle(accent, radius = outerR * 0.62f, style = Stroke(1.1.dp.toPx()))
        drawCircle(accent, radius = outerR * 0.25f)
      }
      ModuleType.VISUALIZER -> {
        for (i in 0 until 5) {
          val yFrac = 0.12f + i * 0.17f
          val barColor = if (i < 2) SignalAmber else SignalEmerald
          drawRoundRect(
            color = barColor,
            topLeft = Offset(w * 0.22f, h * yFrac),
            size = Size(w * 0.56f, h * 0.11f),
            cornerRadius = CornerRadius(1.5.dp.toPx()),
          )
        }
      }
      ModuleType.OPAMP -> {
        val tri = Path().apply {
          moveTo(w * 0.16f, h * 0.14f)
          lineTo(w * 0.88f, h * 0.50f)
          lineTo(w * 0.16f, h * 0.86f)
          close()
        }
        drawPath(tri, accent.copy(alpha = 0.18f))
        drawPath(tri, accent, style = stroke)
        drawLine(accent, Offset(w * 0.26f, h * 0.38f), Offset(w * 0.42f, h * 0.38f), strokeWidth = 1.2.dp.toPx())
        drawLine(accent, Offset(w * 0.34f, h * 0.30f), Offset(w * 0.34f, h * 0.46f), strokeWidth = 1.2.dp.toPx())
        drawLine(accent, Offset(w * 0.26f, h * 0.64f), Offset(w * 0.42f, h * 0.64f), strokeWidth = 1.2.dp.toPx())
      }
      ModuleType.ZENER_DIODE -> {
        val tri = Path().apply {
          moveTo(w * 0.22f, h * 0.22f)
          lineTo(w * 0.22f, h * 0.78f)
          lineTo(w * 0.66f, h * 0.50f)
          close()
        }
        drawPath(tri, accent)
        val zBar = Path().apply {
          moveTo(w * 0.58f, h * 0.18f)
          lineTo(w * 0.70f, h * 0.24f)
          lineTo(w * 0.70f, h * 0.76f)
          lineTo(w * 0.82f, h * 0.82f)
        }
        drawPath(zBar, accent, style = stroke)
      }
      ModuleType.LED_DIODE -> {
        drawCircle(accent.copy(alpha = 0.25f), radius = w * 0.36f, center = Offset(w * 0.48f, h * 0.55f))
        drawCircle(accent, radius = w * 0.24f, center = Offset(w * 0.48f, h * 0.55f))
        drawLine(accent, Offset(w * 0.70f, h * 0.28f), Offset(w * 0.86f, h * 0.14f), strokeWidth = 1.3.dp.toPx())
        drawLine(accent, Offset(w * 0.78f, h * 0.42f), Offset(w * 0.94f, h * 0.28f), strokeWidth = 1.3.dp.toPx())
      }
      ModuleType.SWITCH_SPDT -> {
        drawCircle(accent, radius = 2.dp.toPx(), center = Offset(w * 0.16f, h * 0.50f))
        drawCircle(accent, radius = 2.dp.toPx(), center = Offset(w * 0.84f, h * 0.28f))
        drawCircle(accent, radius = 2.dp.toPx(), center = Offset(w * 0.84f, h * 0.72f))
        drawLine(accent, Offset(w * 0.16f, h * 0.50f), Offset(w * 0.82f, h * 0.28f), strokeWidth = sw)
      }
      ModuleType.REVERB -> {
        drawCircle(accent, radius = w * 0.14f, center = Offset(w * 0.26f, h * 0.5f))
        for (rFrac in listOf(0.32f, 0.52f, 0.72f)) {
          drawArc(
            color = accent.copy(alpha = 1.15f - rFrac),
            startAngle = -55f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(w * (0.26f - rFrac), h * (0.5f - rFrac)),
            size = Size(w * rFrac * 2f, h * rFrac * 2f),
            style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round),
          )
        }
      }
      ModuleType.VOLUME_CONTROL -> {
        val wedge =
          Path().apply {
            moveTo(w * 0.10f, h * 0.74f)
            lineTo(w * 0.88f, h * 0.24f)
            lineTo(w * 0.88f, h * 0.74f)
            close()
          }
        drawPath(wedge, accent.copy(alpha = 0.25f))
        drawPath(wedge, accent, style = stroke)
      }
      ModuleType.BITCRUSHER -> {
        val steps = Path().apply {
          moveTo(w * 0.08f, h * 0.74f)
          lineTo(w * 0.30f, h * 0.74f)
          lineTo(w * 0.30f, h * 0.46f)
          lineTo(w * 0.54f, h * 0.46f)
          lineTo(w * 0.54f, h * 0.24f)
          lineTo(w * 0.90f, h * 0.24f)
        }
        drawPath(steps, accent, style = stroke)
      }
      ModuleType.NOISE_GATE -> {
        drawLine(accent, Offset(w * 0.12f, h * 0.72f), Offset(w * 0.46f, h * 0.72f), strokeWidth = sw)
        drawLine(accent, Offset(w * 0.46f, h * 0.72f), Offset(w * 0.56f, h * 0.26f), strokeWidth = sw)
        drawLine(accent, Offset(w * 0.56f, h * 0.26f), Offset(w * 0.90f, h * 0.26f), strokeWidth = sw)
      }
      ModuleType.COMPRESSOR -> {
        val knee = Path().apply {
          moveTo(w * 0.10f, h * 0.84f)
          lineTo(w * 0.48f, h * 0.44f)
          lineTo(w * 0.90f, h * 0.28f)
        }
        drawLine(accent.copy(alpha = 0.35f), Offset(w * 0.48f, h * 0.44f), Offset(w * 0.90f, h * 0.12f), strokeWidth = 1.1.dp.toPx())
        drawPath(knee, accent, style = stroke)
      }
      ModuleType.LIMITER -> {
        drawLine(accent.copy(alpha = 0.45f), Offset(w * 0.10f, h * 0.26f), Offset(w * 0.90f, h * 0.26f), strokeWidth = 1.2.dp.toPx())
        val wall = Path().apply {
          moveTo(w * 0.10f, h * 0.82f)
          lineTo(w * 0.52f, h * 0.26f)
          lineTo(w * 0.90f, h * 0.26f)
        }
        drawPath(wall, accent, style = stroke)
      }
      ModuleType.CHORUS_PHASER -> {
        val w1 = Path().apply {
          moveTo(w * 0.10f, h * 0.5f)
          quadraticTo(w * 0.30f, h * 0.18f, w * 0.50f, h * 0.5f)
          quadraticTo(w * 0.70f, h * 0.82f, w * 0.90f, h * 0.5f)
        }
        val w2 = Path().apply {
          moveTo(w * 0.10f, h * 0.62f)
          quadraticTo(w * 0.32f, h * 0.30f, w * 0.52f, h * 0.62f)
          quadraticTo(w * 0.72f, h * 0.94f, w * 0.90f, h * 0.62f)
        }
        drawPath(w1, accent, style = stroke)
        drawPath(w2, accent.copy(alpha = 0.55f), style = Stroke(1.2.dp.toPx()))
      }
      ModuleType.GRAPHIC_EQ -> {
        val xs = listOf(0.16f, 0.33f, 0.50f, 0.67f, 0.84f)
        val ys = listOf(0.32f, 0.62f, 0.44f, 0.26f, 0.54f)
        xs.forEachIndexed { idx, xf ->
          drawLine(accent.copy(alpha = 0.45f), Offset(w * xf, h * 0.14f), Offset(w * xf, h * 0.86f), strokeWidth = 1.2.dp.toPx())
          drawCircle(accent, radius = 2.0.dp.toPx(), center = Offset(w * xf, h * ys[idx]))
        }
      }
      ModuleType.TREMOLO -> {
        val env = Path().apply {
          moveTo(w * 0.08f, h * 0.5f)
          lineTo(w * 0.26f, h * 0.22f)
          lineTo(w * 0.48f, h * 0.76f)
          lineTo(w * 0.70f, h * 0.22f)
          lineTo(w * 0.92f, h * 0.5f)
        }
        drawPath(env, accent, style = stroke)
      }
      ModuleType.STEREO_DIVIDER -> {
        // Stereo L/R split arcs + center dot
        drawCircle(accent, radius = 2.2.dp.toPx(), center = Offset(w * 0.22f, h * 0.50f))
        drawLine(accent, Offset(w * 0.22f, h * 0.50f), Offset(w * 0.84f, h * 0.24f), strokeWidth = sw)
        drawLine(PhosphorCyan, Offset(w * 0.22f, h * 0.50f), Offset(w * 0.88f, h * 0.50f), strokeWidth = sw)
        drawLine(SignalMagenta, Offset(w * 0.22f, h * 0.50f), Offset(w * 0.84f, h * 0.76f), strokeWidth = sw)
      }
      ModuleType.SMOOTHER -> {
        // Focused vocal wave inside clean isolation frame
        drawCircle(accent.copy(alpha = 0.20f), radius = w * 0.42f)
        drawCircle(accent, radius = w * 0.42f, style = Stroke(1.2.dp.toPx()))
        val vWave = Path().apply {
          moveTo(w * 0.18f, h * 0.5f)
          lineTo(w * 0.34f, h * 0.5f)
          lineTo(w * 0.44f, h * 0.24f)
          lineTo(w * 0.56f, h * 0.76f)
          lineTo(w * 0.66f, h * 0.5f)
          lineTo(w * 0.82f, h * 0.5f)
        }
        drawPath(vWave, accent, style = stroke)
      }
      ModuleType.HARMONIC_EXCITER -> {
        // Prism triangle refracting air beam
        val prism = Path().apply {
          moveTo(w * 0.5f, h * 0.14f)
          lineTo(w * 0.84f, h * 0.80f)
          lineTo(w * 0.16f, h * 0.80f)
          close()
        }
        drawPath(prism, accent.copy(alpha = 0.20f))
        drawPath(prism, accent, style = stroke)
      }
      ModuleType.SHIMMER_VERB -> {
        // Rising octave sparkle star/arcs
        drawCircle(accent.copy(alpha = 0.22f), radius = w * 0.36f)
        drawLine(accent, Offset(w * 0.5f, h * 0.14f), Offset(w * 0.5f, h * 0.86f), strokeWidth = sw)
        drawLine(accent, Offset(w * 0.18f, h * 0.5f), Offset(w * 0.82f, h * 0.5f), strokeWidth = sw)
        drawCircle(accent, radius = 2.0.dp.toPx(), center = Offset(w * 0.76f, h * 0.24f))
      }
      ModuleType.STUDIO_MONITOR -> {
        drawRoundRect(accent, topLeft = Offset(w * 0.18f, h * 0.10f), size = Size(w * 0.64f, h * 0.80f), cornerRadius = CornerRadius(2.5.dp.toPx()), style = Stroke(1.3.dp.toPx()))
        drawRoundRect(SignalAmber, topLeft = Offset(w * 0.34f, h * 0.20f), size = Size(w * 0.32f, h * 0.16f), cornerRadius = CornerRadius(1.dp.toPx()))
        drawCircle(SignalAmber, radius = w * 0.20f, center = Offset(w * 0.50f, h * 0.62f), style = stroke)
      }
      ModuleType.TWEETER_RIBBON -> {
        drawRoundRect(accent.copy(alpha = 0.18f), topLeft = Offset(w * 0.14f, h * 0.16f), size = Size(w * 0.72f, h * 0.68f), cornerRadius = CornerRadius(2.dp.toPx()))
        drawRoundRect(accent, topLeft = Offset(w * 0.14f, h * 0.16f), size = Size(w * 0.72f, h * 0.68f), cornerRadius = CornerRadius(2.dp.toPx()), style = Stroke(1.3.dp.toPx()))
        for (yf in listOf(0.34f, 0.50f, 0.66f)) {
          drawLine(accent, Offset(w * 0.26f, h * yf), Offset(w * 0.74f, h * yf), strokeWidth = 1.4.dp.toPx())
        }
      }
    }
  }
}

private fun DrawScope.drawNeumorphicLabGrid(
  panDpX: Float,
  panDpY: Float,
  zoom: Float,
  density: Float,
) {
  val minorStepPx = 32f * density * zoom
  val majorStepPx = minorStepPx * 5f
  if (minorStepPx < 6f) return

  val offsetX = (panDpX * density) % minorStepPx
  val offsetY = (panDpY * density) % minorStepPx

  var x = offsetX
  while (x < size.width) {
    drawLine(LabGridMinor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
    x += minorStepPx
  }
  var y = offsetY
  while (y < size.height) {
    drawLine(LabGridMinor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
    y += minorStepPx
  }

  val majorOffX = (panDpX * density) % majorStepPx
  val majorOffY = (panDpY * density) % majorStepPx
  x = majorOffX
  while (x < size.width) {
    drawLine(LabGridMajor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.5f)
    x += majorStepPx
  }
  y = majorOffY
  while (y < size.height) {
    drawLine(LabGridMajor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5f)
    y += majorStepPx
  }
}

private fun buildWirePath(start: Offset, end: Offset): Path {
  val dx = abs(end.x - start.x)
  val handle = max(55f, dx * 0.48f)
  return Path().apply {
    moveTo(start.x, start.y)
    cubicTo(
      start.x + handle,
      start.y,
      end.x - handle,
      end.y,
      end.x,
      end.y,
    )
  }
}

private fun DrawScope.drawAnimatedWire(
  start: Offset,
  end: Offset,
  color: Color,
  rmsLevel: Float,
  isSelected: Boolean,
  pulsePhase: Float,
  density: Float,
  zoom: Float,
  measure: PathMeasure,
) {
  val path = buildWirePath(start, end)
  val baseStroke = (2.6f * density * zoom).coerceIn(2.2f, 7.5f)
  val energy = (rmsLevel * 2.2f).coerceIn(0f, 1f)

  val shadowPath =
    buildWirePath(
      start + Offset(0f, 2.2f * density),
      end + Offset(0f, 2.2f * density),
    )
  drawPath(
    path = shadowPath,
    color = NeuShadowDark.copy(alpha = 0.58f),
    style = Stroke(width = baseStroke * 1.35f, cap = StrokeCap.Round),
  )

  if (isSelected) {
    drawPath(
      path = path,
      color = SignalMagenta.copy(alpha = 0.25f),
      style = Stroke(width = baseStroke * 3.2f, cap = StrokeCap.Round),
    )
  }

  drawPath(
    path = path,
    color = if (isSelected) SignalMagenta else color.copy(alpha = 0.74f + energy * 0.26f),
    style = Stroke(width = baseStroke, cap = StrokeCap.Round),
  )

  if (energy > 0.02f || isSelected) {
    measure.setPath(path, false)
    val length = measure.length
    if (length > 10f) {
      val dotCount = 4
      val dotRadius = (baseStroke * (0.85f + energy * 0.45f)).coerceIn(3f, 7.5f)
      for (i in 0 until dotCount) {
        val frac = (pulsePhase + i.toFloat() / dotCount) % 1f
        val pos = measure.getPosition(frac * length)
        drawCircle(
          color = Color.White.copy(alpha = 0.75f + energy * 0.25f),
          radius = dotRadius,
          center = pos,
        )
      }
    }
  }
}

private fun DrawScope.drawPreviewWire(
  start: Offset,
  end: Offset,
  color: Color,
  snapped: Boolean,
  density: Float,
) {
  val path = buildWirePath(start, end)
  drawPath(
    path = path,
    color = color.copy(alpha = 0.24f),
    style = Stroke(width = 7f * density, cap = StrokeCap.Round),
  )
  drawPath(
    path = path,
    color = color,
    style =
      Stroke(
        width = 2.8f * density,
        cap = StrokeCap.Round,
        pathEffect = if (snapped) null else PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
      ),
  )
}

private fun findNearestWire(
  tapPx: Offset,
  wires: List<WireConnection>,
  moduleMap: Map<String, SynthModule>,
  panX: Float,
  panY: Float,
  zoom: Float,
  density: Float,
  thresholdPx: Float,
): WireConnection? {
  var bestDist = thresholdPx
  var bestWire: WireConnection? = null
  val measure = PathMeasure()

  for (w in wires) {
    val fromMod = moduleMap[w.fromModuleId] ?: continue
    val toMod = moduleMap[w.toModuleId] ?: continue
    val fromWorld = CircuitGeometry.portWorldDp(fromMod, w.fromPortId) ?: continue
    val toWorld = CircuitGeometry.portWorldDp(toMod, w.toPortId) ?: continue
    val p1 = CircuitGeometry.worldDpToScreenPx(fromWorld, panX, panY, zoom, density)
    val p2 = CircuitGeometry.worldDpToScreenPx(toWorld, panX, panY, zoom, density)
    val path = buildWirePath(p1, p2)
    measure.setPath(path, false)
    val len = measure.length
    val steps = 16
    for (i in 0..steps) {
      val pt = measure.getPosition(len * i / steps)
      val d = hypot(pt.x - tapPx.x, pt.y - tapPx.y)
      if (d < bestDist) {
        bestDist = d
        bestWire = w
      }
    }
  }
  return bestWire
}
