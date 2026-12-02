package com.example.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min

data class DecodedAudioFile(
  val displayName: String,
  val samples: FloatArray,
  val durationSec: Float,
)

object AudioFileDecoder {
  private const val TARGET_SAMPLE_RATE = 44100
  private const val MAX_OUTPUT_SAMPLES = TARGET_SAMPLE_RATE * 90 // 90s cap to keep RAM safe

  fun decodeUri(context: Context, uri: Uri): DecodedAudioFile {
    val name = queryDisplayName(context, uri) ?: "Audio Track"
    val extractor = MediaExtractor()
    try {
      extractor.setDataSource(context, uri, null)
      var trackIndex = -1
      var trackFormat: MediaFormat? = null
      for (i in 0 until extractor.trackCount) {
        val fmt = extractor.getTrackFormat(i)
        val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
        if (mime.startsWith("audio/")) {
          trackIndex = i
          trackFormat = fmt
          break
        }
      }
      require(trackIndex >= 0 && trackFormat != null) { "No audio track found in file" }
      extractor.selectTrack(trackIndex)

      val mime = trackFormat.getString(MediaFormat.KEY_MIME) ?: "audio/mpeg"
      val sampleRate =
        if (trackFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
          trackFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        } else TARGET_SAMPLE_RATE
      val channels =
        if (trackFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
          trackFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        } else 1
      val pcmEncoding =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
          trackFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)
        ) {
          trackFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
        } else {
          AudioFormat.ENCODING_PCM_16BIT
        }

      val monoRaw: FloatArray =
        if (mime == MediaFormat.MIMETYPE_AUDIO_RAW || mime == "audio/raw") {
          decodeRawExtractor(extractor, channels, pcmEncoding, sampleRate)
        } else {
          decodeWithCodec(extractor, trackFormat, mime, channels, sampleRate)
        }

      val resampled = resampleLinear(monoRaw, sampleRate, TARGET_SAMPLE_RATE)
      val duration = resampled.size.toFloat() / TARGET_SAMPLE_RATE
      return DecodedAudioFile(displayName = name, samples = resampled, durationSec = duration)
    } finally {
      try {
        extractor.release()
      } catch (_: Throwable) {}
    }
  }

  private fun decodeRawExtractor(
    extractor: MediaExtractor,
    channels: Int,
    pcmEncoding: Int,
    srcRate: Int,
  ): FloatArray {
    val maxSrcSamples = (MAX_OUTPUT_SAMPLES.toLong() * srcRate / TARGET_SAMPLE_RATE).toInt()
    val out = ArrayList<Float>(min(maxSrcSamples, srcRate * 15))
    val buf = ByteBuffer.allocate(32768).order(ByteOrder.LITTLE_ENDIAN)

    while (out.size < maxSrcSamples) {
      buf.clear()
      val read = extractor.readSampleData(buf, 0)
      if (read <= 0) break
      buf.limit(read)
      buf.position(0)
      appendPcmBufferToMono(buf, channels, pcmEncoding, out, maxSrcSamples)
      extractor.advance()
    }
    return out.toFloatArray()
  }

  private fun decodeWithCodec(
    extractor: MediaExtractor,
    format: MediaFormat,
    mime: String,
    initialChannels: Int,
    initialRate: Int,
  ): FloatArray {
    val codec = MediaCodec.createDecoderByType(mime)
    var channels = initialChannels
    var srcRate = initialRate
    var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT
    val maxSrcSamples = (MAX_OUTPUT_SAMPLES.toLong() * maxOf(srcRate, 8000) / TARGET_SAMPLE_RATE).toInt()
    val out = ArrayList<Float>(min(maxSrcSamples, 44100 * 15))

    try {
      codec.configure(format, null, null, 0)
      codec.start()

      val bufferInfo = MediaCodec.BufferInfo()
      var inputDone = false
      var outputDone = false

      while (!outputDone && out.size < maxSrcSamples) {
        if (!inputDone) {
          val inIdx = codec.dequeueInputBuffer(10_000L)
          if (inIdx >= 0) {
            val inBuf = codec.getInputBuffer(inIdx)
            if (inBuf != null) {
              val sampleSize = extractor.readSampleData(inBuf, 0)
              if (sampleSize < 0) {
                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                inputDone = true
              } else {
                val pts = extractor.sampleTime
                codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                extractor.advance()
              }
            }
          }
        }

        val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
        when {
          outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
            val outFmt = codec.outputFormat
            if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
              channels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            }
            if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
              srcRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
              outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)
            ) {
              pcmEncoding = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
            }
          }
          outIdx >= 0 -> {
            val outBuf = codec.getOutputBuffer(outIdx)
            if (outBuf != null && bufferInfo.size > 0) {
              outBuf.position(bufferInfo.offset)
              outBuf.limit(bufferInfo.offset + bufferInfo.size)
              val slice = outBuf.slice().order(ByteOrder.LITTLE_ENDIAN)
              appendPcmBufferToMono(slice, channels, pcmEncoding, out, maxSrcSamples)
            }
            codec.releaseOutputBuffer(outIdx, false)
            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
              outputDone = true
            }
          }
        }
      }
    } finally {
      try {
        codec.stop()
      } catch (_: Throwable) {}
      codec.release()
    }
    return out.toFloatArray()
  }

  private fun appendPcmBufferToMono(
    buf: ByteBuffer,
    channels: Int,
    pcmEncoding: Int,
    out: ArrayList<Float>,
    maxSamples: Int,
  ) {
    val ch = channels.coerceAtLeast(1)
    if (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
      val floats = buf.asFloatBuffer()
      while (floats.remaining() >= ch && out.size < maxSamples) {
        var sum = 0f
        for (c in 0 until ch) {
          sum += floats.get()
        }
        out.add((sum / ch).coerceIn(-1f, 1f))
      }
    } else {
      val shorts = buf.asShortBuffer()
      while (shorts.remaining() >= ch && out.size < maxSamples) {
        var sum = 0f
        for (c in 0 until ch) {
          sum += shorts.get() / 32768f
        }
        out.add((sum / ch).coerceIn(-1f, 1f))
      }
    }
  }

  private fun resampleLinear(input: FloatArray, srcRate: Int, dstRate: Int): FloatArray {
    if (input.isEmpty() || srcRate <= 0 || srcRate == dstRate) {
      return if (input.size > MAX_OUTPUT_SAMPLES) input.copyOf(MAX_OUTPUT_SAMPLES) else input
    }
    val ratio = srcRate.toDouble() / dstRate.toDouble()
    val dstLen = min((input.size / ratio).toInt().coerceAtLeast(1), MAX_OUTPUT_SAMPLES)
    val out = FloatArray(dstLen)
    for (i in 0 until dstLen) {
      val pos = i * ratio
      val idx0 = pos.toInt().coerceIn(0, input.lastIndex)
      val idx1 = (idx0 + 1).coerceIn(0, input.lastIndex)
      val frac = (pos - idx0).toFloat()
      out[i] = input[idx0] * (1f - frac) + input[idx1] * frac
    }
    return out
  }

  private fun queryDisplayName(context: Context, uri: Uri): String? {
    return try {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
          val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          if (idx >= 0) cursor.getString(idx) else null
        } else null
      }
    } catch (_: Throwable) {
      uri.lastPathSegment
    }
  }
}
