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

data class DecodedAudioFile(
  val displayName: String,
  val samples: FloatArray,
  val durationSec: Float,
)

/**
 * Unboxed primitive FloatArray chunk accumulator for zero-GC-pressure decoding of long MP3/WAV files.
 */
private class PrimitiveFloatChunks(
  private val chunkSize: Int = 65536,
  private val maxTotalSamples: Int = 44100 * 1800, // 30-min process RAM guard (no 90s limit)
) {
  private val chunks = ArrayList<FloatArray>(16)
  private var currentChunk = FloatArray(chunkSize)
  private var currentOffset = 0
  var totalSamples = 0
    private set

  val isFull: Boolean
    get() = totalSamples >= maxTotalSamples

  fun addSample(v: Float) {
    if (totalSamples >= maxTotalSamples) return
    if (currentOffset >= chunkSize) {
      chunks.add(currentChunk)
      currentChunk = FloatArray(chunkSize)
      currentOffset = 0
    }
    currentChunk[currentOffset++] = v
    totalSamples++
  }

  fun toFloatArray(): FloatArray {
    if (totalSamples == 0) return FloatArray(0)
    val result = FloatArray(totalSamples)
    var dst = 0
    for (i in 0 until chunks.size) {
      val c = chunks[i]
      System.arraycopy(c, 0, result, dst, c.size)
      dst += c.size
    }
    if (currentOffset > 0) {
      System.arraycopy(currentChunk, 0, result, dst, currentOffset)
    }
    chunks.clear()
    return result
  }
}

object AudioFileDecoder {
  private const val TARGET_SAMPLE_RATE = 44100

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

      val (monoRaw, actualRate) =
        if (mime == MediaFormat.MIMETYPE_AUDIO_RAW || mime == "audio/raw") {
          decodeRawExtractor(extractor, channels, pcmEncoding) to sampleRate
        } else {
          decodeWithCodec(extractor, trackFormat, mime, channels, sampleRate)
        }

      val resampled = resampleLinear(monoRaw, actualRate, TARGET_SAMPLE_RATE)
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
  ): FloatArray {
    val out = PrimitiveFloatChunks()
    val buf = ByteBuffer.allocateDirect(65536).order(ByteOrder.LITTLE_ENDIAN)
    val shortScratch = ShortArray(32768)
    val floatScratch = FloatArray(16384)

    while (!out.isFull) {
      buf.clear()
      val read = extractor.readSampleData(buf, 0)
      if (read <= 0) break
      buf.limit(read)
      buf.position(0)
      appendPcmBufferToMono(buf, channels, pcmEncoding, out, shortScratch, floatScratch)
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
  ): Pair<FloatArray, Int> {
    val codec = MediaCodec.createDecoderByType(mime)
    var channels = initialChannels
    var srcRate = initialRate
    var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT
    val out = PrimitiveFloatChunks()
    val shortScratch = ShortArray(32768)
    val floatScratch = FloatArray(16384)

    try {
      codec.configure(format, null, null, 0)
      codec.start()

      val bufferInfo = MediaCodec.BufferInfo()
      var inputDone = false
      var outputDone = false

      while (!outputDone && !out.isFull) {
        // Feed up to 4 available input buffers per pass so codec stays saturated
        var fed = 0
        while (!inputDone && fed < 4) {
          val inIdx = codec.dequeueInputBuffer(if (fed == 0) 2_000L else 0L)
          if (inIdx < 0) break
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
          fed++
        }

        // Drain ALL immediately ready decoded PCM buffers in a tight inner loop (0us poll after first)
        var firstDrain = true
        while (!outputDone && !out.isFull) {
          val outIdx = codec.dequeueOutputBuffer(bufferInfo, if (firstDrain) 2_000L else 0L)
          firstDrain = false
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
                appendPcmBufferToMono(slice, channels, pcmEncoding, out, shortScratch, floatScratch)
              }
              codec.releaseOutputBuffer(outIdx, false)
              if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                outputDone = true
              }
            }
            else -> break
          }
        }
      }
    } catch (_: OutOfMemoryError) {
      // Return whatever decoded samples fit safely in RAM
    } finally {
      try {
        codec.stop()
      } catch (_: Throwable) {}
      codec.release()
    }
    return out.toFloatArray() to srcRate
  }

  private fun appendPcmBufferToMono(
    buf: ByteBuffer,
    channels: Int,
    pcmEncoding: Int,
    out: PrimitiveFloatChunks,
    shortScratch: ShortArray,
    floatScratch: FloatArray,
  ) {
    val ch = channels.coerceAtLeast(1)
    val invCh = 1f / ch
    if (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
      val floats = buf.asFloatBuffer()
      while (floats.hasRemaining() && !out.isFull) {
        val rem = floats.remaining()
        val alignedCount = (minOf(rem, floatScratch.size) / ch) * ch
        if (alignedCount <= 0) break
        floats.get(floatScratch, 0, alignedCount)
        var i = 0
        while (i < alignedCount && !out.isFull) {
          var sum = 0f
          for (c in 0 until ch) {
            sum += floatScratch[i + c]
          }
          out.addSample((sum * invCh).coerceIn(-1f, 1f))
          i += ch
        }
      }
    } else {
      val shorts = buf.asShortBuffer()
      val scale = invCh / 32768f
      while (shorts.hasRemaining() && !out.isFull) {
        val rem = shorts.remaining()
        val alignedCount = (minOf(rem, shortScratch.size) / ch) * ch
        if (alignedCount <= 0) break
        shorts.get(shortScratch, 0, alignedCount)
        var i = 0
        while (i < alignedCount && !out.isFull) {
          var sum = 0
          for (c in 0 until ch) {
            sum += shortScratch[i + c].toInt()
          }
          out.addSample((sum * scale).coerceIn(-1f, 1f))
          i += ch
        }
      }
    }
  }

  private fun resampleLinear(input: FloatArray, srcRate: Int, dstRate: Int): FloatArray {
    if (input.isEmpty() || srcRate <= 0 || srcRate == dstRate) {
      return input
    }
    val ratio = srcRate.toDouble() / dstRate.toDouble()
    val dstLen = (input.size / ratio).toInt().coerceAtLeast(1)
    val out = FloatArray(dstLen)
    val lastIdx = input.lastIndex
    for (i in 0 until dstLen) {
      val pos = i * ratio
      val idx0 = pos.toInt().coerceIn(0, lastIdx)
      val idx1 = if (idx0 < lastIdx) idx0 + 1 else lastIdx
      val frac = (pos - idx0).toFloat()
      val s0 = input[idx0]
      out[i] = s0 + (input[idx1] - s0) * frac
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
