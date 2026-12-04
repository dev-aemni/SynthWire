package com.example.audio

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.roundToInt

/**
 * Pure-Kotlin 16-bit PCM RIFF `.wav` encoder + Android Share / MediaStore Downloads exporter.
 */
object AudioExporter {
  fun encodePcm16Wav(samples: FloatArray, sampleRate: Int = AudioCircuitEngine.SAMPLE_RATE): ByteArray {
    val numChannels = 1
    val bitsPerSample = 16
    val dataSize = samples.size * 2
    val chunkSize = 36 + dataSize
    val byteRate = sampleRate * numChannels * (bitsPerSample / 8)
    val blockAlign = numChannels * (bitsPerSample / 8)

    val out = ByteArrayOutputStream(44 + dataSize)
    fun writeAscii(text: String) {
      out.write(text.toByteArray(Charsets.US_ASCII))
    }
    fun writeIntLE(v: Int) {
      out.write(v and 0xFF)
      out.write((v ushr 8) and 0xFF)
      out.write((v ushr 16) and 0xFF)
      out.write((v ushr 24) and 0xFF)
    }
    fun writeShortLE(v: Int) {
      out.write(v and 0xFF)
      out.write((v ushr 8) and 0xFF)
    }

    writeAscii("RIFF")
    writeIntLE(chunkSize)
    writeAscii("WAVE")
    writeAscii("fmt ")
    writeIntLE(16) // PCM subchunk size
    writeShortLE(1) // PCM format = 1
    writeShortLE(numChannels)
    writeIntLE(sampleRate)
    writeIntLE(byteRate)
    writeShortLE(blockAlign)
    writeShortLE(bitsPerSample)
    writeAscii("data")
    writeIntLE(dataSize)

    for (s in samples) {
      val pcm = (s.coerceIn(-1f, 1f) * 32767f).roundToInt().coerceIn(-32768, 32767)
      writeShortLE(pcm)
    }
    return out.toByteArray()
  }

  fun encodePcm16StereoWav(
    leftSamples: FloatArray,
    rightSamples: FloatArray,
    sampleRate: Int = AudioCircuitEngine.SAMPLE_RATE,
  ): ByteArray {
    val frameCount = minOf(leftSamples.size, rightSamples.size)
    val numChannels = 2
    val bitsPerSample = 16
    val dataSize = frameCount * numChannels * 2
    val chunkSize = 36 + dataSize
    val byteRate = sampleRate * numChannels * (bitsPerSample / 8)
    val blockAlign = numChannels * (bitsPerSample / 8)

    val out = ByteArrayOutputStream(44 + dataSize)
    fun writeAscii(text: String) {
      out.write(text.toByteArray(Charsets.US_ASCII))
    }
    fun writeIntLE(v: Int) {
      out.write(v and 0xFF)
      out.write((v ushr 8) and 0xFF)
      out.write((v ushr 16) and 0xFF)
      out.write((v ushr 24) and 0xFF)
    }
    fun writeShortLE(v: Int) {
      out.write(v and 0xFF)
      out.write((v ushr 8) and 0xFF)
    }

    writeAscii("RIFF")
    writeIntLE(chunkSize)
    writeAscii("WAVE")
    writeAscii("fmt ")
    writeIntLE(16)
    writeShortLE(1)
    writeShortLE(numChannels)
    writeIntLE(sampleRate)
    writeIntLE(byteRate)
    writeShortLE(blockAlign)
    writeShortLE(bitsPerSample)
    writeAscii("data")
    writeIntLE(dataSize)

    for (i in 0 until frameCount) {
      val lPcm = (leftSamples[i].coerceIn(-1f, 1f) * 32767f).roundToInt().coerceIn(-32768, 32767)
      val rPcm = (rightSamples[i].coerceIn(-1f, 1f) * 32767f).roundToInt().coerceIn(-32768, 32767)
      writeShortLE(lPcm)
      writeShortLE(rPcm)
    }
    return out.toByteArray()
  }

  fun sanitizeWavFileName(rawName: String): String {
    val base = rawName.trim().replace(Regex("[/\\\\:*?\"<>|\\n\\r\\t]+"), "_").trim('_', ' ')
    val clean = base.ifBlank { "wavecircuit_output" }
    return if (clean.endsWith(".wav", ignoreCase = true)) clean else "$clean.wav"
  }

  fun downloadWavToPublicDownloads(
    context: Context,
    fileName: String,
    wavBytes: ByteArray,
  ): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
    val safeName = sanitizeWavFileName(fileName)
    return try {
      val resolver = context.contentResolver
      val values =
        ContentValues().apply {
          put(MediaStore.Downloads.DISPLAY_NAME, safeName)
          put(MediaStore.Downloads.MIME_TYPE, "audio/wav")
          put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/WaveCircuit")
          put(MediaStore.Downloads.IS_PENDING, 1)
        }
      val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
      resolver.openOutputStream(itemUri)?.use { out ->
        out.write(wavBytes)
      } ?: return false
      values.clear()
      values.put(MediaStore.Downloads.IS_PENDING, 0)
      resolver.update(itemUri, values, null, null)
      true
    } catch (_: Throwable) {
      false
    }
  }

  fun exportWavToUri(
    context: Context,
    destUri: Uri,
    wavBytes: ByteArray,
  ): Boolean {
    return try {
      context.contentResolver.openOutputStream(destUri)?.use { out ->
        out.write(wavBytes)
      } != null
    } catch (_: Throwable) {
      false
    }
  }

  fun shareWavFile(
    context: Context,
    fileName: String,
    wavBytes: ByteArray,
  ): Boolean {
    val safeName = sanitizeWavFileName(fileName)
    return try {
      val exportsDir = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }
      val file = File(exportsDir, safeName)
      file.writeBytes(wavBytes)
      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      val intent =
        Intent(Intent.ACTION_SEND).apply {
          type = "audio/wav"
          putExtra(Intent.EXTRA_STREAM, uri)
          putExtra(Intent.EXTRA_SUBJECT, safeName)
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
      val chooser = Intent.createChooser(intent, "Export $safeName")
      chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      context.startActivity(chooser)
      true
    } catch (_: Throwable) {
      false
    }
  }
}
