package com.example.audio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LabGridMajor
import com.example.ui.theme.LabInset
import com.example.ui.theme.LabSurface
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalMagenta
import com.example.ui.theme.neuInset
import com.example.ui.theme.neuRaised
import kotlin.math.log10
import kotlin.math.max

@Composable
fun OscilloscopeBar(
  telemetry: AudioTelemetry,
  modifier: Modifier = Modifier,
) {
  val peakDb =
    if (telemetry.outputPeak <= 0.0001f) -60f
    else (20f * log10(telemetry.outputPeak)).coerceIn(-60f, 3f)

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .height(72.dp)
        .neuRaised(cornerRadius = 16.dp, elevation = 5.dp, surfaceColor = LabSurface),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
      // Debossed Recessed Oscilloscope Well
      Box(
        modifier =
          Modifier
            .weight(1f)
            .height(58.dp)
            .neuInset(cornerRadius = 10.dp, fillColor = LabInset)
            .clip(RoundedCornerShape(10.dp))
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val w = size.width
          val h = size.height
          val midY = h * 0.5f

          drawLine(LabGridMajor, Offset(0f, midY), Offset(w, midY), strokeWidth = 1.2f)
          for (i in 1..3) {
            val gx = w * i / 4f
            drawLine(LabGridMajor.copy(alpha = 0.7f), Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
          }

          val samples = telemetry.waveform
          if (samples.size > 4) {
            var triggerIdx = 0
            val searchLimit = samples.size / 2
            for (i in 1 until searchLimit) {
              if (samples[i - 1] < 0f && samples[i] >= 0f) {
                triggerIdx = i
                break
              }
            }
            val visibleCount = max(24, samples.size - triggerIdx)
            val path = Path()
            val fillPath = Path()
            for (i in 0 until visibleCount) {
              val x = w * i.toFloat() / (visibleCount - 1)
              val sample = samples[triggerIdx + i].coerceIn(-1f, 1f)
              val y = midY - sample * (h * 0.42f)
              if (i == 0) {
                path.moveTo(x, y)
                fillPath.moveTo(x, midY)
                fillPath.lineTo(x, y)
              } else {
                path.lineTo(x, y)
                fillPath.lineTo(x, y)
              }
            }
            fillPath.lineTo(w, midY)
            fillPath.close()

            drawPath(
              path = fillPath,
              brush =
                Brush.verticalGradient(
                  colors = listOf(PhosphorCyan.copy(alpha = 0.22f), Color.Transparent),
                ),
            )
            drawPath(
              path = path,
              color = PhosphorCyan,
              style = Stroke(width = 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
          }
        }
      }

      Spacer(Modifier.width(10.dp))

      Column(
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.End,
        modifier = Modifier.width(86.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(
            modifier =
              Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (telemetry.isRunning) SignalEmerald else InkMuted)
          )
          Spacer(Modifier.width(5.dp))
          Text(
            text = "${telemetry.sampleRate / 1000f}kHz",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = InkSecondary,
          )
        }
        Spacer(Modifier.height(2.dp))
        Text(
          text = if (peakDb <= -59f) "-∞ dB" else "${"%.1f".format(peakDb)} dB",
          style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
          color =
            when {
              peakDb > -1.5f -> SignalMagenta
              peakDb > -18f -> PhosphorCyan
              else -> InkPrimary
            },
        )
        Text(
          text =
            when {
              telemetry.micActive -> "MIC LIVE"
              !telemetry.audioOutConnected -> "NO OUT PIN"
              else -> "OUT PIN"
            },
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
          color = if (telemetry.micActive) SignalAmber else if (!telemetry.audioOutConnected) SignalMagenta else InkMuted,
        )
      }
    }
  }
}
