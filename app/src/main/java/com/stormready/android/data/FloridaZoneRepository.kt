package com.stormready.android.data

import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder
import java.util.Locale

sealed interface FloridaZoneResult {
  data class Found(val zone: String, val county: String, val status: String) : FloridaZoneResult
  data object NotFound : FloridaZoneResult
  data object Unavailable : FloridaZoneResult
}

object FloridaZoneRepository {
  fun lookup(latitude: Double, longitude: Double): FloridaZoneResult = try {
    val params = listOf(
      "geometry=${URLEncoder.encode("$longitude,$latitude", Charsets.UTF_8.name())}",
      "geometryType=esriGeometryPoint", "inSR=4326", "spatialRel=esriSpatialRelIntersects",
      "outFields=EZone%2CCounty_Nam%2CSTATUS", "returnGeometry=false", "f=json",
    ).joinToString("&")
    val result = AlertsRepository.getJson("https://services.arcgis.com/3wFbqsFPLeKqOlIK/ArcGIS/rest/services/KYZ_ZL_Vector_Enriched_Calculated_20230608/FeatureServer/46/query?$params")
      .jsonObject["features"]?.jsonArray?.firstOrNull()?.jsonObject?.get("attributes")?.jsonObject ?: return FloridaZoneResult.NotFound
    fun value(key: String) = result[key]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
    val zone = value("EZone")
    if (zone.isBlank()) FloridaZoneResult.NotFound else FloridaZoneResult.Found(zone, value("County_Nam"), value("STATUS"))
  } catch (_: Throwable) { FloridaZoneResult.Unavailable }
}
