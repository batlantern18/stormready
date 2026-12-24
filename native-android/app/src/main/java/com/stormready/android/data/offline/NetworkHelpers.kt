package com.stormready.android.data.offline

import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder

data class GeocodedPlace(
  val latitude: Double,
  val longitude: Double,
  val countryCode: String = "",
  val label: String = "",
  val county: String = "",
  val state: String = "",
)

object Geocoding {
  fun search(query: String, countryCodes: String = "us,mx"): GeocodedPlace? {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return null
    val encoded = URLEncoder.encode(trimmed, "UTF-8")
    val url = "https://nominatim.openstreetmap.org/search?format=jsonv2&addressdetails=1&limit=1&countrycodes=$countryCodes&q=$encoded"
    val first = OfflineHttp.getJson(url, 15_000, 2 * 1024 * 1024).jsonArray.firstOrNull()?.jsonObject ?: return null
    val lat = first["lat"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: return null
    val lon = first["lon"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: return null
    val address = first["address"]?.jsonObject
    fun tag(key: String) = address?.get(key)?.jsonPrimitive?.contentOrNull.orEmpty()
    return GeocodedPlace(
      latitude = lat, longitude = lon,
      countryCode = tag("country_code").uppercase(java.util.Locale.US),
      label = first["display_name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
      county = tag("county").ifBlank { tag("municipality") }.ifBlank { tag("state_district") },
      state = tag("state"),
    )
  }

  fun reverse(latitude: Double, longitude: Double): GeocodedPlace? = try {
    val url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&addressdetails=1&lat=$latitude&lon=$longitude"
    val root = OfflineHttp.getJson(url, 12_000, 1024 * 1024).jsonObject
    val address = root["address"]?.jsonObject
    fun tag(key: String) = address?.get(key)?.jsonPrimitive?.contentOrNull.orEmpty()
    GeocodedPlace(
      latitude = latitude, longitude = longitude,
      countryCode = tag("country_code").uppercase(java.util.Locale.US),
      label = root["display_name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
      county = tag("county").ifBlank { tag("municipality") }.ifBlank { tag("state_district") },
      state = tag("state"),
    )
  } catch (_: Throwable) { null }
}

private fun describeManeuver(type: String, modifier: String?, name: String?): String {
  val road = if (name.isNullOrBlank()) "" else " onto $name"
  return when (type) {
    "depart" -> "Head${if (modifier != null) " $modifier" else ""}$road"
    "arrive" -> "Arrive at your destination"
    "turn" -> "Turn ${modifier ?: "ahead"}$road"
    "merge" -> "Merge${if (modifier != null) " $modifier" else ""}$road"
    "on ramp" -> "Take the ramp${if (modifier != null) " $modifier" else ""}$road"
    "off ramp" -> "Take the exit${if (modifier != null) " $modifier" else ""}$road"
    "roundabout", "rotary" -> "Enter the roundabout$road"
    "uturn" -> "Make a U-turn$road"
    "new name" -> "Continue$road"
    else -> "Continue$road"
  }
}

/** One-off driving route from OSRM when the offline graph cannot connect the
 * points. Usable immediately for guidance, not cached as offline road data. */
object OnlineRouter {
  fun fetchRoute(origin: RoutePoint, destination: RoutePoint): OfflineRoute {
    val coordinates = "${origin.longitude},${origin.latitude};${destination.longitude},${destination.latitude}"
    val url = "https://router.project-osrm.org/route/v1/driving/$coordinates?steps=true&overview=full&geometries=geojson"
    val root = OfflineHttp.getJson(url, 20_000, 4 * 1024 * 1024).jsonObject
    val result = (if (root["code"]?.jsonPrimitive?.contentOrNull == "Ok") root["routes"]?.jsonArray?.firstOrNull()?.jsonObject else null)
      ?: throw IllegalStateException("No online driving route was found for these points.")
    val points = result["geometry"]?.jsonObject?.get("coordinates")?.jsonArray?.mapNotNull { coord ->
      val arr = coord.jsonArray
      val lon = arr.getOrNull(0)?.jsonPrimitive?.doubleOrNull
      val lat = arr.getOrNull(1)?.jsonPrimitive?.doubleOrNull
      if (lon != null && lat != null) listOf(lon, lat) else null
    }.orEmpty()
    val distance = result["distance"]?.jsonPrimitive?.doubleOrNull
    val duration = result["duration"]?.jsonPrimitive?.doubleOrNull
    if (points.size < 2 || distance == null || duration == null) throw IllegalStateException("No online driving route was found for these points.")
    val steps = ArrayList<RouteStep>()
    for (leg in result["legs"]?.jsonArray.orEmpty()) {
      for (raw in leg.jsonObject["steps"]?.jsonArray.orEmpty()) {
        val step = raw.jsonObject
        val maneuver = step["maneuver"]?.jsonObject
        val location = maneuver?.get("location")?.jsonArray
        val lon = location?.getOrNull(0)?.jsonPrimitive?.doubleOrNull
        val lat = location?.getOrNull(1)?.jsonPrimitive?.doubleOrNull
        var coordinateIndex = 0
        if (lon != null && lat != null) {
          var best = Double.POSITIVE_INFINITY
          points.forEachIndexed { index, point ->
            val d = (point[0] - lon) * (point[0] - lon) + (point[1] - lat) * (point[1] - lat)
            if (d < best) { best = d; coordinateIndex = index }
          }
        }
        steps.add(RouteStep(
          instruction = describeManeuver(
            maneuver?.get("type")?.jsonPrimitive?.contentOrNull ?: "continue",
            maneuver?.get("modifier")?.jsonPrimitive?.contentOrNull,
            step["name"]?.jsonPrimitive?.contentOrNull,
          ),
          distance = step["distance"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
          coordinateIndex = coordinateIndex,
        ))
      }
    }
    return OfflineRoute(
      geometry = points, distance = distance, duration = duration,
      steps = steps.ifEmpty { listOf(RouteStep("Follow the route to your destination", distance, 0)) },
    )
  }
}
