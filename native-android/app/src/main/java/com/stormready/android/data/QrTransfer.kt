package com.stormready.android.data

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant

private const val PREFIX = "SRP1"
private const val CHUNK_SIZE = 500
private const val MAX_PARTS = 180
private val SESSION_ID = Regex("^[a-z\\d-]{1,80}$", RegexOption.IGNORE_CASE)

data class TransferQrFrame(val sessionId: String, val index: Int, val total: Int, val chunk: String)

object QrTransfer {
  private val json = Json { ignoreUnknownKeys = true }

  fun envelopeJson(plan: Plan, compact: Boolean = true): String {
    val exported = plan.copy(
      zone = if (compact) "" else plan.zone,
      zoneCounty = if (compact) "" else plan.zoneCounty,
      zoneStatus = if (compact) "" else plan.zoneStatus,
      zoneSource = if (compact) "none" else plan.zoneSource,
      zoneCheckedAt = if (compact) 0L else plan.zoneCheckedAt,
      zoneNotes = if (compact) "" else plan.zoneNotes,
      zoneSourceUrl = if (compact) "" else plan.zoneSourceUrl,
      alertSnapshot = null,
      mapArea = if (compact) null else plan.mapArea,
      darkTheme = false,
      remindersEnabled = false,
      refillRemindersEnabled = false,
    )
    return json.encodeToString(PlanTransferEnvelope("stormready-android-plan", 1, Instant.now().toString(), exported))
  }

  /** Splits the Android-format plan envelope into camera-readable QR frames.
   * Chunking counts Unicode code points, not UTF-16 chars, so emoji and accents
   * never overflow a frame. */
  fun makeFrames(envelopeJson: String, sessionId: String): List<String> {
    require(SESSION_ID.matches(sessionId)) { "Invalid QR transfer session." }
    val codePoints = envelopeJson.codePoints().toArray()
    val chunks = ArrayList<String>()
    var offset = 0
    while (offset < codePoints.size) {
      val end = minOf(offset + CHUNK_SIZE, codePoints.size)
      chunks.add(String(codePoints, offset, end - offset))
      offset = end
    }
    if (chunks.size > MAX_PARTS) throw IllegalStateException("This plan is too large to share by QR code. Use the plan file instead.")
    return chunks.mapIndexed { index, chunk -> "$PREFIX:$sessionId:${index + 1}:${chunks.size}:$chunk" }
  }

  /** Returns null for unrelated QR codes so the scanner ignores them. */
  fun parseFrame(value: String): TransferQrFrame? {
    val parts = value.split(":", limit = 5)
    if (parts.size != 5) return null
    val (prefix, sessionId, rawIndex, rawTotal, chunk) = parts
    if (prefix != PREFIX || !SESSION_ID.matches(sessionId) || chunk.isEmpty() || chunk.codePointCount(0, chunk.length) > CHUNK_SIZE) return null
    val index = rawIndex.toIntOrNull() ?: return null
    val total = rawTotal.toIntOrNull() ?: return null
    if (total < 1 || total > MAX_PARTS || index < 1 || index > total) return null
    return TransferQrFrame(sessionId, index, total, chunk)
  }

  /** Reassembles all numbered frames into the original envelope JSON. */
  fun assemble(frames: Map<Int, String>, total: Int): String? {
    if (frames.size != total || total < 1 || total > MAX_PARTS) return null
    val builder = StringBuilder()
    for (index in 1..total) builder.append(frames[index] ?: return null)
    return builder.toString()
  }

  fun parseEnvelope(text: String): Plan? {
    val envelope = runCatching { json.decodeFromString<PlanTransferEnvelope>(text) }.getOrNull() ?: return null
    if (envelope.format != "stormready-android-plan" || envelope.version != 1) return null
    return envelope.plan
  }
}
