package com.example.audio

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.math.roundToInt

@Immutable
data class SavedCircuitSummary(
  val fileName: String,
  val displayName: String,
  val moduleCount: Int,
  val wireCount: Int,
  val updatedAtMs: Long,
)

data class EmbeddedAudioClip(
  val moduleId: String,
  val fileName: String,
  val sampleRate: Int = 44100,
  val sampleCount: Int = 0,
  val samplePresetId: String = "",
  val pcm16GzipBase64: String = "",
)

data class SavedCircuitDocument(
  val version: Int = 2,
  val name: String,
  val updatedAtMs: Long = System.currentTimeMillis(),
  val panX: Float = 20f,
  val panY: Float = 54f,
  val zoom: Float = 0.74f,
  val modules: List<SynthModule> = emptyList(),
  val wires: List<WireConnection> = emptyList(),
  val customAmps: List<CustomAmpDefinition> = emptyList(),
  val embeddedAudioFiles: Map<String, EmbeddedAudioClip> = emptyMap(),
)

data class WorkspaceAutosaveDocument(
  val version: Int = 2,
  val currentSaveFileName: String? = null,
  val activeCircuitName: String = "Amplifier Machine Rig",
  val selectedModuleId: String? = null,
  val selectedWireId: String? = null,
  val showScope: Boolean = true,
  val showKeyboard: Boolean = false,
  val panX: Float = 20f,
  val panY: Float = 54f,
  val zoom: Float = 0.74f,
  val modules: List<SynthModule> = emptyList(),
  val wires: List<WireConnection> = emptyList(),
  val customAmps: List<CustomAmpDefinition> = emptyList(),
  val embeddedAudioFiles: Map<String, EmbeddedAudioClip> = emptyMap(),
)

object EmbeddedAudioCodec {
  private const val MAX_RAW_SAMPLES = 44100 * 120 // cap ultra-long files for fast JSON I/O

  fun encodeClip(
    moduleId: String,
    fileName: String,
    samples: FloatArray,
    samplePresetId: String = "",
  ): EmbeddedAudioClip {
    if (samplePresetId.isNotBlank() && BuiltInSamples.findInfo(samplePresetId) != null) {
      return EmbeddedAudioClip(
        moduleId = moduleId,
        fileName = fileName,
        sampleRate = BuiltInSamples.SAMPLE_RATE,
        sampleCount = samples.size,
        samplePresetId = samplePresetId,
        pcm16GzipBase64 = "",
      )
    }
    val step =
      if (samples.size > MAX_RAW_SAMPLES) {
        ((samples.size + MAX_RAW_SAMPLES - 1) / MAX_RAW_SAMPLES).coerceAtLeast(2)
      } else {
        1
      }
    val effectiveRate = (AudioCircuitEngine.SAMPLE_RATE / step).coerceAtLeast(1000)
    val len = (samples.size / step).coerceAtMost(MAX_RAW_SAMPLES)
    val pcmBytes = ByteArray(len * 2)
    var bIdx = 0
    for (i in 0 until len) {
      val s = samples[i * step].coerceIn(-1f, 1f)
      val v = (s * 32767f).roundToInt().coerceIn(-32768, 32767)
      pcmBytes[bIdx++] = (v and 0xFF).toByte()
      pcmBytes[bIdx++] = ((v ushr 8) and 0xFF).toByte()
    }
    val gzOut = ByteArrayOutputStream()
    GZIPOutputStream(gzOut).use { it.write(pcmBytes) }
    val b64 = encodeBase64(gzOut.toByteArray())
    return EmbeddedAudioClip(
      moduleId = moduleId,
      fileName = fileName,
      sampleRate = effectiveRate,
      sampleCount = len,
      samplePresetId = "",
      pcm16GzipBase64 = b64,
    )
  }

  fun decodeClip(clip: EmbeddedAudioClip): FloatArray? {
    if (clip.samplePresetId.isNotBlank()) {
      return BuiltInSamples.generateSamples(clip.samplePresetId)
    }
    if (clip.pcm16GzipBase64.isBlank()) return null
    return try {
      val compressed = decodeBase64(clip.pcm16GzipBase64)
      val pcmBytes = GZIPInputStream(ByteArrayInputStream(compressed)).use { it.readBytes() }
      val rawCount = pcmBytes.size / 2
      if (rawCount <= 0) return null
      val decoded = FloatArray(rawCount)
      for (i in 0 until rawCount) {
        val lo = pcmBytes[i * 2].toInt() and 0xFF
        val hi = pcmBytes[i * 2 + 1].toInt()
        val s16 = (hi shl 8) or lo
        decoded[i] = (s16 / 32768f).coerceIn(-1f, 1f)
      }
      // If saved downsampled, linearly upsample back to 44100 Hz
      val upsampleFactor =
        if (clip.sampleRate in 500..38000) {
          (AudioCircuitEngine.SAMPLE_RATE.toFloat() / clip.sampleRate.toFloat()).roundToInt().coerceIn(2, 8)
        } else {
          1
        }
      if (upsampleFactor > 1) {
        val up = FloatArray(rawCount * upsampleFactor)
        for (i in 0 until rawCount) {
          val a = decoded[i]
          val b = if (i + 1 < rawCount) decoded[i + 1] else a
          val base = i * upsampleFactor
          for (k in 0 until upsampleFactor) {
            val t = k.toFloat() / upsampleFactor.toFloat()
            up[base + k] = a + (b - a) * t
          }
        }
        up
      } else {
        decoded
      }
    } catch (_: Throwable) {
      null
    }
  }

  private const val B64_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

  private fun encodeBase64(bytes: ByteArray): String {
    val sb = StringBuilder(((bytes.size + 2) / 3) * 4)
    var i = 0
    while (i < bytes.size) {
      val b0 = bytes[i].toInt() and 0xFF
      val hasB1 = i + 1 < bytes.size
      val hasB2 = i + 2 < bytes.size
      val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
      val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0
      val triple = (b0 shl 16) or (b1 shl 8) or b2
      sb.append(B64_CHARS[(triple ushr 18) and 0x3F])
      sb.append(B64_CHARS[(triple ushr 12) and 0x3F])
      sb.append(if (hasB1) B64_CHARS[(triple ushr 6) and 0x3F] else '=')
      sb.append(if (hasB2) B64_CHARS[triple and 0x3F] else '=')
      i += 3
    }
    return sb.toString()
  }

  private fun decodeBase64(input: String): ByteArray {
    val clean = input.filter { !it.isWhitespace() }
    val out = ByteArrayOutputStream((clean.length * 3) / 4)
    var i = 0
    while (i + 3 < clean.length) {
      val c0 = B64_CHARS.indexOf(clean[i])
      val c1 = B64_CHARS.indexOf(clean[i + 1])
      val c2Char = clean[i + 2]
      val c3Char = clean[i + 3]
      val c2 = if (c2Char == '=') 0 else B64_CHARS.indexOf(c2Char)
      val c3 = if (c3Char == '=') 0 else B64_CHARS.indexOf(c3Char)
      if (c0 < 0 || c1 < 0 || c2 < 0 || c3 < 0) break
      val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
      out.write((triple ushr 16) and 0xFF)
      if (c2Char != '=') out.write((triple ushr 8) and 0xFF)
      if (c3Char != '=') out.write(triple and 0xFF)
      i += 4
    }
    return out.toByteArray()
  }
}

/**
 * Stores `.wvc` circuits inside app-private storage (`filesDir/circuits/`),
 * maintains custom SubCircuit library, and persists internal temp workspace snapshots.
 */
class CircuitStorage(private val rootDir: File) {
  companion object {
    const val WVC_EXTENSION = ".wvc"

    fun fromContext(context: Context): CircuitStorage =
      CircuitStorage(context.applicationContext.filesDir)
  }

  private val moshi: Moshi =
    Moshi.Builder()
      .addLast(KotlinJsonAdapterFactory())
      .build()

  private val savedAdapter = moshi.adapter(SavedCircuitDocument::class.java).indent("  ")
  private val autosaveAdapter = moshi.adapter(WorkspaceAutosaveDocument::class.java)
  private val customAmpListType = Types.newParameterizedType(List::class.java, CustomAmpDefinition::class.java)
  private val customAmpListAdapter = moshi.adapter<List<CustomAmpDefinition>>(customAmpListType)

  val circuitsDir: File
    get() = File(rootDir, "circuits").apply { if (!exists()) mkdirs() }

  private val autosaveFile: File
    get() = File(rootDir, "workspace_autosave.json")

  private val customAmpsFile: File
    get() = File(rootDir, "custom_amps_library.json")

  fun sanitizeName(raw: String): String {
    val cleaned = raw.trim().replace(Regex("[/\\\\:*?\"<>|\\n\\r\\t]+"), "_").trim('_', ' ')
    return cleaned.ifBlank { "Untitled Circuit" }
  }

  fun fileNameForCircuitName(name: String): String {
    val clean = sanitizeName(name)
    return if (clean.endsWith(WVC_EXTENSION, ignoreCase = true)) clean else "$clean$WVC_EXTENSION"
  }

  fun existsByName(name: String): Boolean {
    val file = File(circuitsDir, fileNameForCircuitName(name))
    return file.exists()
  }

  fun saveCircuit(doc: SavedCircuitDocument): File {
    val safeName = sanitizeName(doc.name)
    val file = File(circuitsDir, fileNameForCircuitName(safeName))
    val normalizedDoc = doc.copy(name = safeName, updatedAtMs = System.currentTimeMillis())
    val json = savedAdapter.toJson(normalizedDoc)
    file.writeText(json, Charsets.UTF_8)
    return file
  }

  fun listSavedCircuits(): List<SavedCircuitSummary> {
    val files = circuitsDir.listFiles { f -> f.isFile && f.name.endsWith(WVC_EXTENSION, ignoreCase = true) }
      ?: return emptyList()
    return files
      .mapNotNull { f ->
        try {
          val doc = savedAdapter.fromJson(f.readText(Charsets.UTF_8)) ?: return@mapNotNull null
          SavedCircuitSummary(
            fileName = f.name,
            displayName = doc.name.ifBlank { f.name.removeSuffix(WVC_EXTENSION) },
            moduleCount = doc.modules.size,
            wireCount = doc.wires.size,
            updatedAtMs = doc.updatedAtMs,
          )
        } catch (_: Throwable) {
          null
        }
      }
      .sortedByDescending { it.updatedAtMs }
  }

  fun loadCircuitByFileName(fileName: String): SavedCircuitDocument? {
    val file = File(circuitsDir, fileName)
    if (!file.exists()) return null
    return try {
      savedAdapter.fromJson(file.readText(Charsets.UTF_8))
    } catch (_: Throwable) {
      null
    }
  }

  fun deleteCircuit(fileName: String): Boolean {
    val file = File(circuitsDir, fileName)
    return file.exists() && file.delete()
  }

  fun getCircuitFile(fileName: String): File? {
    val file = File(circuitsDir, fileName)
    return if (file.exists()) file else null
  }

  fun readRawWvc(fileName: String): String? {
    val file = File(circuitsDir, fileName)
    return if (file.exists()) file.readText(Charsets.UTF_8) else null
  }

  fun parseWvcJson(rawJson: String, fallbackName: String): SavedCircuitDocument? {
    return try {
      val parsed = savedAdapter.fromJson(rawJson) ?: return null
      val resolvedName = sanitizeName(parsed.name.ifBlank { fallbackName })
      parsed.copy(name = resolvedName)
    } catch (_: Throwable) {
      null
    }
  }

  @Synchronized
  fun saveAutosave(doc: WorkspaceAutosaveDocument) {
    try {
      val tempFile = File(rootDir, "workspace_autosave.tmp")
      tempFile.writeText(autosaveAdapter.toJson(doc), Charsets.UTF_8)
      if (!tempFile.renameTo(autosaveFile)) {
        autosaveFile.writeText(tempFile.readText(Charsets.UTF_8), Charsets.UTF_8)
        tempFile.delete()
      }
    } catch (_: Throwable) {
    }
  }

  @Synchronized
  fun loadAutosave(): WorkspaceAutosaveDocument? {
    if (!autosaveFile.exists()) return null
    return try {
      autosaveAdapter.fromJson(autosaveFile.readText(Charsets.UTF_8))
    } catch (_: Throwable) {
      null
    }
  }

  @Synchronized
  fun saveCustomAmpsLibrary(list: List<CustomAmpDefinition>) {
    try {
      customAmpsFile.writeText(customAmpListAdapter.toJson(list), Charsets.UTF_8)
    } catch (_: Throwable) {
    }
  }

  @Synchronized
  fun loadCustomAmpsLibrary(): List<CustomAmpDefinition> {
    if (!customAmpsFile.exists()) return emptyList()
    return try {
      customAmpListAdapter.fromJson(customAmpsFile.readText(Charsets.UTF_8)).orEmpty()
    } catch (_: Throwable) {
      emptyList()
    }
  }
}

object CircuitFileIo {
  fun shareWvcFile(context: Context, storage: CircuitStorage, fileName: String): Boolean {
    val file = storage.getCircuitFile(fileName) ?: return false
    return try {
      val uri =
        FileProvider.getUriForFile(
          context,
          "${context.packageName}.fileprovider",
          file,
        )
      val intent =
        Intent(Intent.ACTION_SEND).apply {
          type = "application/octet-stream"
          putExtra(Intent.EXTRA_STREAM, uri)
          putExtra(Intent.EXTRA_SUBJECT, fileName)
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
      val chooser = Intent.createChooser(intent, "Export $fileName")
      chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      context.startActivity(chooser)
      true
    } catch (_: Throwable) {
      false
    }
  }

  fun downloadWvcToPublicDownloads(
    context: Context,
    storage: CircuitStorage,
    fileName: String,
  ): Boolean {
    val content = storage.readRawWvc(fileName) ?: return false
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
    return try {
      val resolver = context.contentResolver
      val values =
        ContentValues().apply {
          put(MediaStore.Downloads.DISPLAY_NAME, fileName)
          put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
          put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/WaveCircuit")
          put(MediaStore.Downloads.IS_PENDING, 1)
        }
      val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
      resolver.openOutputStream(itemUri)?.use { out ->
        out.write(content.toByteArray(Charsets.UTF_8))
      } ?: return false
      values.clear()
      values.put(MediaStore.Downloads.IS_PENDING, 0)
      resolver.update(itemUri, values, null, null)
      true
    } catch (_: Throwable) {
      false
    }
  }

  fun exportWvcToUri(
    context: Context,
    storage: CircuitStorage,
    fileName: String,
    destUri: Uri,
  ): Boolean {
    val content = storage.readRawWvc(fileName) ?: return false
    return try {
      context.contentResolver.openOutputStream(destUri)?.use { out ->
        out.write(content.toByteArray(Charsets.UTF_8))
      } != null
    } catch (_: Throwable) {
      false
    }
  }

  fun importWvcFromUri(
    context: Context,
    storage: CircuitStorage,
    uri: Uri,
  ): SavedCircuitDocument? {
    val raw =
      try {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
      } catch (_: Throwable) {
        null
      } ?: return null

    var displayName = "Imported Circuit"
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
      val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
      if (idx >= 0 && cursor.moveToFirst()) {
        displayName = cursor.getString(idx).removeSuffix(CircuitStorage.WVC_EXTENSION)
      }
    }
    return storage.parseWvcJson(raw, displayName)
  }
}
