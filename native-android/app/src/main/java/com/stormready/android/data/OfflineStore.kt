package com.stormready.android.data

import android.content.Context
import com.stormready.android.data.offline.MAX_DESTINATION_BYTES
import com.stormready.android.data.offline.OfflineDestinationIndex
import com.stormready.android.data.offline.OfflineRoadNetwork
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream

private const val MAX_ROAD_FILE_BYTES = 40L * 1024 * 1024

/** Stores saved road networks and destination indexes as JSON under filesDir.
 * Writes are atomic (temp file + rename) and bounded so a huge area cannot
 * fill the device or leave a half-written file behind. */
object OfflineStore {
  private val json = Json { ignoreUnknownKeys = true }

  fun loadRoads(context: Context, path: String?): OfflineRoadNetwork? = load(context, path) {
    json.decodeFromString<OfflineRoadNetwork>(it)
  }

  fun loadDestinations(context: Context, path: String?): OfflineDestinationIndex? = load(context, path) {
    json.decodeFromString<OfflineDestinationIndex>(it)
  }

  fun saveRoads(context: Context, network: OfflineRoadNetwork): String? =
    save(context, "roads-${System.currentTimeMillis()}.json", json.encodeToString(network), MAX_ROAD_FILE_BYTES)

  fun saveDestinations(context: Context, index: OfflineDestinationIndex): String? =
    save(context, "destinations-${System.currentTimeMillis()}.json", json.encodeToString(index), MAX_DESTINATION_BYTES.toLong())

  fun delete(context: Context, path: String?) {
    if (path.isNullOrBlank()) return
    runCatching { resolve(context, path)?.delete() }
  }

  private inline fun <T> load(context: Context, path: String?, decode: (String) -> T): T? {
    if (path.isNullOrBlank()) return null
    return runCatching {
      val file = resolve(context, path) ?: return null
      if (!file.isFile || file.length() > MAX_ROAD_FILE_BYTES) return null
      decode(file.readText(Charsets.UTF_8))
    }.getOrNull()
  }

  private fun resolve(context: Context, path: String): File? {
    val root = context.filesDir.canonicalFile
    val file = File(root, path).canonicalFile
    return file.takeIf { it != root && it.path.startsWith(root.path + File.separator) }
  }

  private fun save(context: Context, name: String, content: String, maxBytes: Long): String? {
    val bytes = content.toByteArray(Charsets.UTF_8)
    if (bytes.size > maxBytes) return null
    val target = File(context.filesDir, name)
    val temp = File(context.filesDir, "$name.tmp")
    return try {
      FileOutputStream(temp).use { it.write(bytes) }
      if (!temp.renameTo(target)) {
        target.delete()
        if (!temp.renameTo(target)) return null
      }
      name
    } catch (_: Throwable) {
      temp.delete()
      null
    }
  }
}
