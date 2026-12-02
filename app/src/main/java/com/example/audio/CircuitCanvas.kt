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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LabBgDeep
import com.example.ui.theme.LabGridMajor
import com.example.ui.theme.LabGridMinor
import com.example.ui.theme.LabInset
import com.example.ui.theme.LabSurface
import com.example.ui.theme.LabSurfaceElevated
import com.example.ui.theme.NeuShadowDark
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalMagenta
import com.example.ui.theme.neuInset
import com.example.ui.theme.neuRaised
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

private data class DragWireState(
  val startPort: PortRef,
  val startScreenPx: Offset,
  val currentScreenPx: Offset,
  val snappedTarget: PortRef?,
  val snappedScreenPx: Offset?,
)

@Composable
fun CircuitCanvas(
  uiState: CircuitUiState,
  telemetry: AudioTelemetry,
  onPanZoom: (Float, Float, Float) -> Unit,
  onSelectModule: (String?) -> Unit,
  onSelectWire: (String?) -> Unit,
  onMoveModule: (String, Float, Float) -> Unit,
  onPortTapped: (PortRef) -> Unit,
  onConnectPorts: (PortRef, PortRef) -> Unit,
  onTriggerEnvelope: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current.density
  val infiniteTransition = rememberInfiniteTransition(label = "circuit_pulse")
  val pulsePhase by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
      label = "wire_flow",
    )

  var dragWire by remember { mutableStateOf<DragWireState?>(null) }

  val moduleMap = remember(uiState.modules) { uiState.modules.associateBy { it.id } }

  fun findSnapTarget(
    startPort: PortRef,
    pointerScreenPx: Offset,
  ): Pair<PortRef, Offset>? {
    val maxSnapPx = 42f * density
    var bestDist = Float.MAX_VALUE
    var best: Pair<PortRef, Offset>? = null
    for (m in uiState.modules) {
      if (m.id == startPort.moduleId) continue
      for (p in m.ports) {
        if (p.direction == startPort.direction) continue
        val world = CircuitGeometry.portWorldDp(m, p.id) ?: continue
        val scr =
          CircuitGeometry.worldDpToScreenPx(world, uiState.panX, uiState.panY, uiState.zoom, density)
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
        .pointerInput(uiState.panX, uiState.panY, uiState.zoom, density) {
          detectTransformGestures { _, pan, zoomChange, _ ->
            onPanZoom(pan.x / density, pan.y / density, zoomChange)
          }
        }
        .pointerInput(uiState.wires, uiState.modules, uiState.panX, uiState.panY, uiState.zoom, density) {
          detectTapGestures { tapOffset ->
            val hitWire =
              findNearestWire(
                tapPx = tapOffset,
                wires = uiState.wires,
                moduleMap = moduleMap,
                panX = uiState.panX,
                panY = uiState.panY,
                zoom = uiState.zoom,
                density = density,
                thresholdPx = 22f * density,
              )
            if (hitWire != null) {
              onSelectWire(hitWire.id)
            } else {
              onSelectModule(null)
              onSelectWire(null)
            }
          }
        }
  ) {
    // Grid & Patch Wires Layer
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawNeumorphicLabGrid(uiState.panX, uiState.panY, uiState.zoom, density)

      for (wire in uiState.wires) {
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
        )
      }

      dragWire?.let { dw ->
        val end = dw.snappedScreenPx ?: dw.currentScreenPx
        val (p1, p2) =
          if (dw.startPort.direction == PortDirection.OUTPUT) dw.startScreenPx to end
          else end to dw.startScreenPx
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

    // World-space Neumorphic Module Cards Layer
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
        val level = telemetry.moduleLevels[module.id] ?: 0f
        ModuleNodeCard(
          module = module,
          isSelected = isSelected,
          signalLevel = level,
          pendingPort = uiState.pendingPort,
          connectedPorts =
            remember(uiState.wires, module.id) {
              uiState.wires
                .flatMap { w ->
                  buildList {
                    if (w.fromModuleId == module.id) add(w.fromPortId)
                    if (w.toModuleId == module.id) add(w.toPortId)
                  }
                }
                .toSet()
            },
          snappedPortId =
            dragWire?.snappedTarget?.takeIf { it.moduleId == module.id }?.portId,
          onSelect = { onSelectModule(module.id) },
          onMoveDelta = { dxDp, dyDp -> onMoveModule(module.id, dxDp, dyDp) },
          onPortTapped = onPortTapped,
          onStartPortDrag = { portRef ->
            val world = CircuitGeometry.portWorldDp(module, portRef.portId)
            if (world != null) {
              val scr =
                CircuitGeometry.worldDpToScreenPx(world, uiState.panX, uiState.panY, uiState.zoom, density)
              dragWire = DragWireState(portRef, scr, scr, null, null)
            }
          },
          onDragPortMove = { deltaWorldDp ->
            dragWire?.let { cur ->
              val nextScr =
                Offset(
                  cur.currentScreenPx.x + deltaWorldDp.x * density * uiState.zoom,
                  cur.currentScreenPx.y + deltaWorldDp.y * density * uiState.zoom,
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
        )
      }
    }
  }
}

@Composable
private fun ModuleNodeCard(
  module: SynthModule,
  isSelected: Boolean,
  signalLevel: Float,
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
) {
  val density = LocalDensity.current.density
  val accent = CircuitGeometry.accentColorFor(module.type)
  val totalH = CircuitGeometry.nodeHeightDp(module)
  val inputPorts = remember(module.type) { module.ports.filter { it.direction == PortDirection.INPUT } }
  val outputPorts = remember(module.type) { module.ports.filter { it.direction == PortDirection.OUTPUT } }
  val maxRows = max(1, max(inputPorts.size, outputPorts.size))

  Box(
    modifier =
      Modifier
        .offset { IntOffset((module.x * density).roundToInt(), (module.y * density).roundToInt()) }
        .width(CircuitGeometry.NODE_WIDTH_DP.dp)
        .height(totalH.dp)
        .testTag("module_node_${module.id}")
  ) {
    // Soft White Neumorphic Hardware Block
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(horizontal = 6.dp)
          .neuRaised(
            cornerRadius = 14.dp,
            elevation = if (isSelected) 7.dp else 5.dp,
            surfaceColor = if (isSelected) LabSurfaceElevated else LabSurface,
          )
          .then(
            if (isSelected) Modifier.border(1.5.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
            else Modifier
          )
          .clip(RoundedCornerShape(14.dp))
          .pointerInput(module.id) {
            detectTapGestures { onSelect() }
          }
          .pointerInput(module.id) {
            detectDragGestures(
              onDragStart = { onSelect() },
              onDrag = { change, dragAmount ->
                change.consume()
                onMoveDelta(dragAmount.x / density, dragAmount.y / density)
              },
            )
          }
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        // Header Row with Schematic Glyph + Title + Signal LED
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier
              .fillMaxWidth()
              .height(CircuitGeometry.HEADER_HEIGHT_DP.dp)
              .padding(horizontal = 10.dp),
        ) {
          ComponentBadgeGlyph(type = module.type, accent = accent)
          Spacer(Modifier.width(6.dp))
          Text(
            text = module.type.title.uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          val ledAlpha = (0.28f + signalLevel * 1.4f).coerceIn(0.28f, 1f)
          Box(
            modifier =
              Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = ledAlpha))
          )
        }

        // Debossed LCD / Spec Readout Well
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier =
            Modifier
              .fillMaxWidth()
              .padding(horizontal = 8.dp)
              .height(CircuitGeometry.SUMMARY_HEIGHT_DP.dp)
              .neuInset(cornerRadius = 7.dp, fillColor = LabInset)
              .padding(horizontal = 8.dp),
        ) {
          Text(
            text = formatModuleSummary(module),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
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
                  .padding(horizontal = 5.dp, vertical = 2.dp),
            )
          }
        }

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
    for (port in module.ports) {
      val local = CircuitGeometry.portLocalOffsetDp(module, port.id) ?: continue
      val portRef = PortRef(module.id, port.id, port.direction, port.kind)
      val isPending =
        pendingPort?.moduleId == module.id && pendingPort.portId == port.id
      val isSnapped = snappedPortId == port.id
      val isConnected = connectedPorts.contains(port.id)
      val jackColor = if (port.kind == PortSignalKind.CV) SignalAmber else PhosphorCyan
      val hitSizeDp = 24f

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
              .size(if (isPending || isSnapped) 16.dp else 13.dp)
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
private fun ComponentBadgeGlyph(type: ModuleType, accent: Color) {
  when (type) {
    ModuleType.RESISTOR,
    ModuleType.CAPACITOR_NP,
    ModuleType.CAPACITOR_POL,
    ModuleType.INDUCTOR,
    ModuleType.NPN_TRANSISTOR,
    ModuleType.AC_GENERATOR -> {
      Canvas(modifier = Modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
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
          ModuleType.CAPACITOR_NP -> {
            drawLine(accent, Offset(0f, h * 0.5f), Offset(w * 0.38f, h * 0.5f), strokeWidth = stroke.width)
            drawLine(accent, Offset(w * 0.38f, h * 0.18f), Offset(w * 0.38f, h * 0.82f), strokeWidth = stroke.width)
            drawLine(accent, Offset(w * 0.62f, h * 0.18f), Offset(w * 0.62f, h * 0.82f), strokeWidth = stroke.width)
            drawLine(accent, Offset(w * 0.62f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = stroke.width)
          }
          ModuleType.CAPACITOR_POL -> {
            drawLine(accent, Offset(0f, h * 0.5f), Offset(w * 0.36f, h * 0.5f), strokeWidth = stroke.width)
            drawLine(accent, Offset(w * 0.36f, h * 0.16f), Offset(w * 0.36f, h * 0.84f), strokeWidth = stroke.width)
            // Curved negative plate
            val curve =
              Path().apply {
                moveTo(w * 0.68f, h * 0.18f)
                quadraticTo(w * 0.52f, h * 0.5f, w * 0.68f, h * 0.82f)
              }
            drawPath(curve, accent, style = stroke)
            drawLine(accent, Offset(w * 0.62f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = stroke.width)
            // Small + mark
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
            // Base bar + leads
            drawLine(accent, Offset(w * 0.34f, h * 0.26f), Offset(w * 0.34f, h * 0.74f), strokeWidth = stroke.width)
            drawLine(accent, Offset(w * 0.08f, h * 0.5f), Offset(w * 0.34f, h * 0.5f), strokeWidth = stroke.width)
            drawLine(accent, Offset(w * 0.34f, h * 0.38f), Offset(w * 0.78f, h * 0.2f), strokeWidth = stroke.width)
            drawLine(accent, Offset(w * 0.34f, h * 0.62f), Offset(w * 0.78f, h * 0.8f), strokeWidth = stroke.width)
          }
          ModuleType.AC_GENERATOR -> {
            drawCircle(accent, radius = w * 0.44f, style = Stroke(1.3.dp.toPx()))
            val sine =
              Path().apply {
                moveTo(w * 0.2f, h * 0.5f)
                quadraticTo(w * 0.35f, h * 0.2f, w * 0.5f, h * 0.5f)
                quadraticTo(w * 0.65f, h * 0.8f, w * 0.8f, h * 0.5f)
              }
            drawPath(sine, accent, style = stroke)
          }
          else -> {}
        }
      }
    }
    else -> {
      Icon(
        imageVector = iconForModule(type),
        contentDescription = type.title,
        tint = accent,
        modifier = Modifier.size(16.dp),
      )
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
) {
  val path = buildWirePath(start, end)
  val baseStroke = (2.6f * density * zoom).coerceIn(2.2f, 7.5f)
  val energy = (rmsLevel * 2.2f).coerceIn(0f, 1f)

  // Soft neumorphic drop shadow under wire
  val shadowPath =
    buildWirePath(
      start + Offset(0f, 2.5f * density),
      end + Offset(0f, 2.5f * density),
    )
  drawPath(
    path = shadowPath,
    color = NeuShadowDark.copy(alpha = 0.65f),
    style = Stroke(width = baseStroke * 1.4f, cap = StrokeCap.Round),
  )

  if (isSelected) {
    drawPath(
      path = path,
      color = SignalMagenta.copy(alpha = 0.25f),
      style = Stroke(width = baseStroke * 3.2f, cap = StrokeCap.Round),
    )
  }

  // Core cable
  drawPath(
    path = path,
    color = if (isSelected) SignalMagenta else color.copy(alpha = 0.72f + energy * 0.28f),
    style = Stroke(width = baseStroke, cap = StrokeCap.Round),
  )

  // Moving signal current beads along the wire
  if (energy > 0.02f || isSelected) {
    val measure = PathMeasure()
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

  for (w in wires) {
    val fromMod = moduleMap[w.fromModuleId] ?: continue
    val toMod = moduleMap[w.toModuleId] ?: continue
    val fromWorld = CircuitGeometry.portWorldDp(fromMod, w.fromPortId) ?: continue
    val toWorld = CircuitGeometry.portWorldDp(toMod, w.toPortId) ?: continue
    val p1 = CircuitGeometry.worldDpToScreenPx(fromWorld, panX, panY, zoom, density)
    val p2 = CircuitGeometry.worldDpToScreenPx(toWorld, panX, panY, zoom, density)
    val path = buildWirePath(p1, p2)
    val measure = PathMeasure()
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

private fun iconForModule(type: ModuleType): ImageVector =
  when (type) {
    ModuleType.AUDIO_IN -> Icons.Rounded.Mic
    ModuleType.AUDIO_OUT -> Icons.Rounded.Speaker
    ModuleType.AUDIO_FILE -> Icons.Rounded.AudioFile
    ModuleType.OSCILLATOR -> Icons.Rounded.Waves
    ModuleType.LFO -> Icons.Rounded.Loop
    ModuleType.ENVELOPE -> Icons.AutoMirrored.Rounded.ShowChart
    ModuleType.FILTER -> Icons.Rounded.Tune
    ModuleType.BASS -> Icons.Rounded.GraphicEq
    ModuleType.TREBLE -> Icons.Rounded.Equalizer
    ModuleType.MIXER -> Icons.Rounded.Bolt
    ModuleType.DELAY -> Icons.Rounded.Hearing
    ModuleType.AC_GENERATOR,
    ModuleType.RESISTOR,
    ModuleType.CAPACITOR_NP,
    ModuleType.CAPACITOR_POL,
    ModuleType.INDUCTOR,
    ModuleType.NPN_TRANSISTOR -> Icons.Rounded.Bolt
  }
