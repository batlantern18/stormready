package com.stormready.android.data.offline

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.SocketTimeoutException

/** Small synchronous JSON client for Overpass, Nominatim, and OSRM. Always called
 * from an IO dispatcher; supports cancellation and a hard response-size cap so a
 * busy public service cannot exhaust the phone's memory. */
object OfflineHttp {
  private val json = Json { ignoreUnknownKeys = true }

  fun getJson(url: String, timeoutMs: Int = 15_000, maxBytes: Int = MAX_NETWORK_BYTES, cancelled: () -> Boolean = { false }): JsonElement =
    request(url, "GET", null, timeoutMs, maxBytes, cancelled)

  fun postForm(url: String, body: String, timeoutMs: Int, maxBytes: Int = MAX_NETWORK_BYTES, cancelled: () -> Boolean = { false }): JsonElement =
    request(url, "POST", body, timeoutMs, maxBytes, cancelled)

  private fun request(url: String, method: String, body: String?, timeoutMs: Int, maxBytes: Int, cancelled: () -> Boolean): JsonElement {
    if (cancelled()) throw RoadDownloadCancelledError("The download was cancelled.")
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = minOf(timeoutMs, 12_000)
    connection.readTimeout = timeoutMs
    connection.requestMethod = method
    connection.setRequestProperty("User-Agent", USER_AGENT)
    connection.setRequestProperty("Accept", "application/json, application/geo+json")
    if (body != null) {
      connection.doOutput = true
      connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
    }
    return try {
      if (body != null) connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
      val status = try { connection.responseCode } catch (error: SocketTimeoutException) {
        throw HttpError(null, "The request timed out.")
      }
      val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        ?: throw HttpError(status, "The service returned HTTP $status.")
      val bytes = ByteArrayOutputStream()
      val buffer = ByteArray(8192)
      stream.use { input ->
        var total = 0
        while (true) {
          if (cancelled()) throw RoadDownloadCancelledError("The download was cancelled.")
          val count = try { input.read(buffer) } catch (error: SocketTimeoutException) {
            throw HttpError(status, "The request timed out.")
          }
          if (count < 0) break
          total += count
          if (total > maxBytes) throw HttpResponseTooLargeError("The response is larger than the phone can keep offline.")
          bytes.write(buffer, 0, count)
        }
      }
      if (status !in 200..299) throw HttpError(status, "The service returned HTTP $status.")
      val text = bytes.toString("UTF-8")
      try {
        json.parseToJsonElement(text)
      } catch (_: Exception) {
        throw HttpResponseTruncatedError("The service cut off its response before finishing.")
      }
    } catch (error: java.io.IOException) {
      if (cancelled()) throw RoadDownloadCancelledError("The download was cancelled.")
      throw HttpError(null, error.message ?: "The service could not be reached.")
    } finally {
      connection.disconnect()
    }
  }
}
