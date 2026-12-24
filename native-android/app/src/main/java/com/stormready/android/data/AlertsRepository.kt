package com.stormready.android.data

import com.stormready.android.data.offline.Geocoding
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

sealed interface AlertCheck {
  data class Success(val snapshot: AlertSnapshot) : AlertCheck
  data class Failure(val message: String) : AlertCheck
}

/** Address text is only sent to Nominatim for geocoding; snapshots retain coordinates, not the address. */
object AlertsRepository {
  private val json = Json { ignoreUnknownKeys = true }

  fun checkAddress(address: String, s: Strings = Strings("en")): AlertCheck {
    val trimmed = address.trim()
    if (trimmed.isEmpty()) return AlertCheck.Failure(s.t("Enter a U.S. or Mexico address, city, or postal code.", "Ingresa una dirección, ciudad o código postal de EE. UU. o México."))
    return try {
      val encoded = URLEncoder.encode(trimmed, Charsets.UTF_8.name())
      val result = getJson("https://nominatim.openstreetmap.org/search?format=jsonv2&addressdetails=1&limit=1&countrycodes=us,mx&q=$encoded")
        .jsonArray.firstOrNull()?.jsonObject ?: return AlertCheck.Failure(s.t("No U.S. or Mexico location was found. Try a fuller address or postal code.", "No se encontró una ubicación en EE. UU. o México. Prueba con una dirección más completa."))
      val latitude = result["lat"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: return AlertCheck.Failure(s.t("The address result did not include coordinates.", "El resultado no incluyó coordenadas."))
      val longitude = result["lon"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: return AlertCheck.Failure(s.t("The address result did not include coordinates.", "El resultado no incluyó coordenadas."))
      return checkCoordinates(latitude, longitude, s)
    } catch (error: Throwable) {
      AlertCheck.Failure(error.message?.take(240) ?: s.t("The alert service could not be reached. Check official sources for current guidance.", "No se pudo conectar con el servicio de alertas. Consulta las fuentes oficiales."))
    }
  }

  /** Checks active U.S. NWS alerts for a device location; Mexico returns a
   * source-guidance snapshot because NWS covers U.S. points only. */
  fun checkCoordinates(latitude: Double, longitude: Double, s: Strings = Strings("en"), countryHint: String = ""): AlertCheck {
    return try {
      val country = countryHint.uppercase(java.util.Locale.US).ifBlank {
        Geocoding.reverse(latitude, longitude)?.countryCode.orEmpty()
      }
      if (country == "MX") return AlertCheck.Success(AlertSnapshot(latitude = latitude, longitude = longitude, checkedAt = System.currentTimeMillis(), countryCode = "MX"))
      if (country.isNotBlank() && country != "US") return AlertCheck.Failure(s.t("Automated alerts are currently supported for U.S. locations. Check your local official alert source.", "Las alertas automáticas están disponibles solo para EE. UU. Consulta tu fuente oficial local."))
      val root = getJson("https://api.weather.gov/alerts/active?point=${"%.4f".format(java.util.Locale.US, latitude)},${"%.4f".format(java.util.Locale.US, longitude)}").jsonObject
      val alerts = root["features"]?.jsonArray.orEmpty().mapNotNull { feature ->
        val item = feature.jsonObject
        val props = item["properties"]?.jsonObject ?: return@mapNotNull null
        fun text(key: String) = props[key]?.jsonPrimitive?.contentOrNull.orEmpty()
        val event = text("event")
        if (event.isBlank()) return@mapNotNull null
        WeatherAlert(
          id = item["id"]?.jsonPrimitive?.contentOrNull ?: "${event}-${alertsHash(event, text("sent"))}",
          event = event,
          headline = text("headline"),
          severity = text("severity"),
          urgency = text("urgency"),
          area = text("areaDesc").take(1000),
          ends = text("ends").ifBlank { text("expires") },
          sender = text("senderName").take(200),
          description = text("description").take(5000),
          instruction = text("instruction").take(3000),
        )
      }.take(100)
      AlertCheck.Success(AlertSnapshot(alerts, latitude, longitude, System.currentTimeMillis(), country))
    } catch (error: Throwable) {
      AlertCheck.Failure(error.message?.take(240) ?: s.t("The alert service could not be reached. Check official sources for current guidance.", "No se pudo conectar con el servicio de alertas. Consulta las fuentes oficiales."))
    }
  }

  internal fun getJson(url: String) = json.parseToJsonElement(get(url))

  private fun get(url: String): String {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 12_000
    connection.readTimeout = 18_000
    connection.setRequestProperty("Accept", "application/geo+json, application/json")
    connection.setRequestProperty("User-Agent", "StormReady/1.2 (Android preparedness app)")
    return try {
      val status = connection.responseCode
      val stream = if (status in 200..299) connection.inputStream else connection.errorStream
      if (status !in 200..299 || stream == null) throw IllegalStateException("The official alert service returned HTTP $status.")
      val bytes = java.io.ByteArrayOutputStream()
      val buffer = ByteArray(8192)
      stream.use { input ->
        var total = 0
        while (true) {
          val count = input.read(buffer)
          if (count < 0) break
          total += count
          if (total > 2 * 1024 * 1024) throw IllegalStateException("The alert response was too large to open.")
          bytes.write(buffer, 0, count)
        }
      }
      bytes.toString(Charsets.UTF_8.name())
    } finally { connection.disconnect() }
  }

  private fun alertsHash(event: String, sent: String) = 31 * event.hashCode() + sent.hashCode()
}
