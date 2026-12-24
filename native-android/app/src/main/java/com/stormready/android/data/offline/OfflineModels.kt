package com.stormready.android.data.offline

import kotlinx.serialization.Serializable

/** [longitude, latitude] */
typealias RouteCoordinate = List<Double>
/** [west, south, east, north] */
typealias RouteBounds = List<Double>

@Serializable
data class RoadWay(
  val id: String,
  val coordinates: List<RouteCoordinate> = emptyList(),
  val name: String = "",
  val highway: String = "road",
  val oneway: String = "no",
)

@Serializable
data class OfflineRoadNetwork(
  val version: Int = 1,
  val bounds: RouteBounds = listOf(0.0, 0.0, 0.0, 0.0),
  val roads: List<RoadWay> = emptyList(),
  val savedAt: String = "",
  val partial: Boolean = false,
  val missingSections: Int = 0,
)

@Serializable
data class OfflineDestination(
  val id: String,
  val name: String,
  val address: String,
  val city: String = "",
  val region: String = "",
  val latitude: Double,
  val longitude: Double,
)

@Serializable
data class OfflineDestinationIndex(
  val version: Int = 1,
  val bounds: RouteBounds = listOf(0.0, 0.0, 0.0, 0.0),
  val destinations: List<OfflineDestination> = emptyList(),
  val savedAt: String = "",
  val partial: Boolean = false,
  val missingSections: Int = 0,
)

@Serializable
data class RouteStep(
  val instruction: String,
  val distance: Double,
  val coordinateIndex: Int,
)

@Serializable
data class OfflineRoute(
  val geometry: List<RouteCoordinate> = emptyList(),
  val distance: Double,
  val duration: Double,
  val steps: List<RouteStep> = emptyList(),
)

data class RoutePoint(val latitude: Double, val longitude: Double)

open class RouteOutOfAreaError(message: String) : Exception(message)
class RoadDownloadCancelledError(message: String) : Exception(message)
class RoadDataTooLargeError(message: String) : Exception(message)
class HttpResponseTooLargeError(message: String) : Exception(message)
class HttpResponseTruncatedError(message: String) : Exception(message)
class HttpError(val status: Int?, message: String) : Exception(message)

const val CORE_HIGHWAYS = "motorway|motorway_link|trunk|trunk_link|primary|primary_link|secondary|secondary_link|tertiary|tertiary_link|unclassified|residential|living_street"
const val ROUTABLE_HIGHWAYS = "$CORE_HIGHWAYS|service|road"
const val MAX_NETWORK_BYTES = 30 * 1024 * 1024
const val MAX_DESTINATION_BYTES = 20 * 1024 * 1024
const val USER_AGENT = "StormReady/1.2 (Android offline map data)"
