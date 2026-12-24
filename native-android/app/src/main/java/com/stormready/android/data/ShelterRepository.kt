package com.stormready.android.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@kotlinx.serialization.Serializable
data class Shelter(
  val id: String,
  val name: String,
  val address: String,
  val city: String,
  val phone: String,
  val pets: String,
  val wheelchair: String,
  val latitude: Double,
  val longitude: Double,
  val distanceMiles: Double,
)

sealed interface ShelterSearchResult {
  data class Success(val countryCode: String, val latitude: Double, val longitude: Double, val shelters: List<Shelter>) : ShelterSearchResult
  data class Failure(val message: String) : ShelterSearchResult
}

object ShelterRepository {
  fun search(address: String, s: Strings = Strings("en")): ShelterSearchResult {
    if (address.isBlank()) return ShelterSearchResult.Failure(s.t("Enter a U.S. or Mexico address, city, or postal code.", "Ingresa una dirección, ciudad o código postal de EE. UU. o México."))
    return try {
      val encoded = URLEncoder.encode(address.trim(), Charsets.UTF_8.name())
      val place = AlertsRepository.getJson("https://nominatim.openstreetmap.org/search?format=jsonv2&addressdetails=1&limit=1&countrycodes=us,mx&q=$encoded")
        .jsonArray.firstOrNull()?.jsonObject ?: return ShelterSearchResult.Failure(s.t("No U.S. or Mexico location was found. Try a fuller address or postal code.", "No se encontró una ubicación en EE. UU. o México. Prueba con una dirección más completa."))
      val latitude = place["lat"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: return ShelterSearchResult.Failure(s.t("The address result did not include coordinates.", "El resultado no incluyó coordenadas."))
      val longitude = place["lon"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: return ShelterSearchResult.Failure(s.t("The address result did not include coordinates.", "El resultado no incluyó coordenadas."))
      val country = place["address"]?.jsonObject?.get("country_code")?.jsonPrimitive?.contentOrNull?.uppercase(Locale.US) ?: ""
      if (country !in setOf("US", "MX")) return ShelterSearchResult.Failure(s.t("Shelter search is currently available for U.S. and Mexico addresses.", "La búsqueda de refugios está disponible para direcciones de EE. UU. y México."))
      searchCoordinates(latitude, longitude, country, s)
    } catch (_: Throwable) {
      ShelterSearchResult.Failure(s.t("Shelter listings are unavailable. Check with local emergency management for current locations and access requirements.", "La lista de refugios no está disponible. Consulta a protección civil local para ubicaciones y requisitos de acceso."))
    }
  }

  fun searchCoordinates(latitude: Double, longitude: Double, country: String, s: Strings = Strings("en")): ShelterSearchResult =
    try {
      val shelters = if (country == "MX") findMexico(latitude, longitude) else findUs(latitude, longitude)
      ShelterSearchResult.Success(country, latitude, longitude, shelters.sortedBy { it.distanceMiles }.take(100))
    } catch (_: Throwable) {
      ShelterSearchResult.Failure(s.t("Shelter listings are unavailable. Check with local emergency management for current locations and access requirements.", "La lista de refugios no está disponible. Consulta a protección civil local para ubicaciones y requisitos de acceso."))
    }

  private fun findUs(latitude: Double, longitude: Double): List<Shelter> {
    val params = listOf(
      "where=" + URLEncoder.encode("state IS NOT NULL", Charsets.UTF_8.name()),
      "geometry=$longitude%2C$latitude", "geometryType=esriGeometryPoint", "inSR=4326",
      "distance=50000", "units=esriSRUnit_Meter", "outFields=shelter_name%2Caddress_1%2Ccity%2Corg_main_phone%2Cpet_accommodations_desc%2Cwheelchair_accessible",
      "returnGeometry=true", "outSR=4326", "f=geojson", "resultRecordCount=1000",
    ).joinToString("&")
    val features = AlertsRepository.getJson("https://gis.fema.gov/arcgis/rest/services/NSS/FEMA_NSS/FeatureServer/0/query?$params")
      .jsonObject["features"]?.jsonArray ?: JsonArray(emptyList())
    return features.mapNotNull { raw ->
      val feature = raw.jsonObject
      val props = feature["properties"]?.jsonObject ?: JsonObject(emptyMap())
      val coords = feature["geometry"]?.jsonObject?.get("coordinates")?.jsonArray ?: return@mapNotNull null
      if (coords.size < 2) return@mapNotNull null
      val lon = coords[0].jsonPrimitive.doubleOrNull ?: return@mapNotNull null
      val lat = coords[1].jsonPrimitive.doubleOrNull ?: return@mapNotNull null
      fun value(key: String) = props[key]?.jsonPrimitive?.contentOrNull.orEmpty()
      Shelter(
        id = feature["id"]?.jsonPrimitive?.contentOrNull ?: "fema-${lat}-${lon}",
        name = value("shelter_name").ifBlank { "Emergency shelter" },
        address = value("address_1"), city = value("city"), phone = value("org_main_phone"),
        pets = value("pet_accommodations_desc"), wheelchair = value("wheelchair_accessible"),
        latitude = lat, longitude = lon, distanceMiles = distance(latitude, longitude, lat, lon),
      )
    }
  }

  private fun findMexico(latitude: Double, longitude: Double): List<Shelter> {
    val query = "[out:json][timeout:25];(node(around:50000,$latitude,$longitude)[\"emergency\"=\"shelter\"];way(around:50000,$latitude,$longitude)[\"emergency\"=\"shelter\"];relation(around:50000,$latitude,$longitude)[\"emergency\"=\"shelter\"];node(around:50000,$latitude,$longitude)[\"amenity\"=\"shelter\"];way(around:50000,$latitude,$longitude)[\"amenity\"=\"shelter\"];relation(around:50000,$latitude,$longitude)[\"amenity\"=\"shelter\"];);out center tags;"
    val data = AlertsRepository.getJson("https://overpass-api.de/api/interpreter?data=${URLEncoder.encode(query, Charsets.UTF_8.name())}").jsonObject
    return data["elements"]?.jsonArray.orEmpty().mapNotNull { raw ->
      val element = raw.jsonObject
      val center = element["center"]?.jsonObject
      val lat = element["lat"]?.jsonPrimitive?.doubleOrNull ?: center?.get("lat")?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
      val lon = element["lon"]?.jsonPrimitive?.doubleOrNull ?: center?.get("lon")?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
      val tags = element["tags"]?.jsonObject ?: JsonObject(emptyMap())
      fun value(key: String) = tags[key]?.jsonPrimitive?.contentOrNull.orEmpty()
      val street = listOf(value("addr:housenumber"), value("addr:street")).filter(String::isNotBlank).joinToString(" ")
      val type = element["type"]?.jsonPrimitive?.contentOrNull.orEmpty()
      val id = element["id"]?.jsonPrimitive?.contentOrNull.orEmpty()
      Shelter(
        id = "osm-$type-$id", name = value("name").ifBlank { value("operator").ifBlank { "Shelter listing" } },
        address = street.ifBlank { value("addr:full") }, city = value("addr:city").ifBlank { value("addr:municipality") },
        phone = value("phone"), pets = value("pets"), wheelchair = value("wheelchair"),
        latitude = lat, longitude = lon, distanceMiles = distance(latitude, longitude, lat, lon),
      )
    }
  }

  private fun distance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val rad = Math.PI / 180.0
    val dLat = (lat2 - lat1) * rad
    val dLon = (lon2 - lon1) * rad
    val a = sin(dLat / 2) * sin(dLat / 2) + cos(lat1 * rad) * cos(lat2 * rad) * sin(dLon / 2) * sin(dLon / 2)
    return 3958.8 * 2 * atan2(sqrt(a), sqrt(1 - a))
  }
}
