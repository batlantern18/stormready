package com.stormready.android.data.offline

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder
import java.time.Instant
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.cos
import kotlin.math.roundToLong

/** Cancellation handle for a tiled download. */
class DownloadToken {
  @Volatile var cancelled: Boolean = false
    private set
  fun cancel() { cancelled = true }
  fun check() { if (cancelled) throw RoadDownloadCancelledError("The download was cancelled.") }
}

private val OVERPASS_URLS = listOf(
  "https://overpass.openstreetmap.fr/api/interpreter",
  "https://overpass-api.de/api/interpreter",
  "https://lz4.overpass-api.de/api/interpreter",
  "https://overpass.kumi.systems/api/interpreter",
  "https://overpass.osm.jp/api/interpreter",
  "https://overpass.private.coffee/api/interpreter",
  "https://maps.mail.ru/osm/tools/overpass/api/interpreter",
)

private const val TILE_DEGREES = 0.10
private val TILE_TIMEOUTS_MS = intArrayOf(20_000, 12_000, 10_000)
private const val MAX_TILE_SPLIT_DEPTH = 2
private const val TILE_CONCURRENCY = 4
private const val MIRRORS_PER_TILE = 3

fun overpassUrls(): List<String> = OVERPASS_URLS

fun highwayFilter(detail: String = "full"): String = if (detail == "core") CORE_HIGHWAYS else ROUTABLE_HIGHWAYS

fun isDetailRoad(highway: String): Boolean = highway == "service" || highway == "road"

class MirrorPool {
  private val failures = HashMap<String, Int>()

  @Synchronized fun order(offset: Int): List<String> {
    val count = OVERPASS_URLS.size
    val start = Math.floorMod(offset, count)
    val rotated = OVERPASS_URLS.drop(start) + OVERPASS_URLS.take(start)
    return rotated.mapIndexed { index, url -> url to index }
      .sortedWith(compareBy<Pair<String, Int>> { failures[it.first] ?: 0 }.thenBy { it.second })
      .map { it.first }
  }

  @Synchronized fun failed(url: String) { failures[url] = (failures[url] ?: 0) + 1 }
  @Synchronized fun succeeded(url: String) { failures.remove(url) }
}

/** Overpass returns [lon, lat] rounded to ~10 cm; shared coordinates join ways. */
fun parseRoadWays(elements: JsonElement?): List<RoadWay> {
  val list = elements?.jsonArray ?: return emptyList()
  val roads = ArrayList<RoadWay>()
  for (raw in list) {
    val way = raw.jsonObject
    if (way["type"]?.jsonPrimitive?.contentOrNull != "way") continue
    val nodes = way["nodes"]?.jsonArray ?: continue
    val geometry = way["geometry"]?.jsonArray ?: continue
    if (nodes.size != geometry.size) continue
    val coordinates = ArrayList<RouteCoordinate>(geometry.size)
    for (point in geometry) {
      val lat = point.jsonObject["lat"]?.jsonPrimitive?.doubleOrNull ?: continue
      val lon = point.jsonObject["lon"]?.jsonPrimitive?.doubleOrNull ?: continue
      coordinates.add(listOf((lon * 1e6).roundToLong() / 1e6, (lat * 1e6).roundToLong() / 1e6))
    }
    if (coordinates.size < 2) continue
    val tags = way["tags"]?.jsonObject
    fun tag(key: String) = tags?.get(key)?.jsonPrimitive?.contentOrNull.orEmpty()
    val name = tag("name").ifBlank { tag("ref") }
    val highway = tag("highway").ifBlank { "road" }
    val oneway = tag("oneway").ifBlank { if (tag("junction") == "roundabout") "yes" else "no" }
    roads.add(RoadWay(tag("id"), coordinates, name, highway, oneway))
  }
  return roads
}

private fun queryFor(bounds: RouteBounds, detail: String, timeoutMs: Int, destinationIndex: Boolean): String {
  val (west, south, east, north) = bounds
  val box = "${"%.7f".format(java.util.Locale.US, south)},${"%.7f".format(java.util.Locale.US, west)},${"%.7f".format(java.util.Locale.US, north)},${"%.7f".format(java.util.Locale.US, east)}"
  val seconds = maxOf(8, minOf(if (destinationIndex) 45 else 90, timeoutMs / 1000 - 2))
  return if (destinationIndex) {
    val namedRoads = highwayFilter(detail)
    "[out:json][timeout:$seconds];(node[\"addr:housenumber\"]($box);way[\"addr:housenumber\"]($box);way[\"name\"][\"highway\"~\"^($namedRoads)$\"]($box);nw[\"name\"][\"amenity\"~\"^(restaurant|cafe|hospital|clinic|school|pharmacy|fuel|parking|shelter|library|police|fire_station|townhall|place_of_worship)$\"]($box);nw[\"name\"][\"shop\"]($box);nw[\"name\"][\"tourism\"]($box);nw[\"name\"][\"leisure\"]($box);nw[\"name\"][\"place\"]($box););out center;"
  } else {
    "[out:json][timeout:$seconds];way[\"highway\"~\"^(${highwayFilter(detail)})$\"][\"access\"!~\"^(no|private)$\"][\"motor_vehicle\"!~\"^(no|private)$\"]($box);out body geom;"
  }
}

/** Fetches one Overpass box against the mirror pool; used by both road and
 * destination-index downloads. Returns the raw JSON so each caller can parse
 * its own element shape. */
fun fetchOverpassBox(
  bounds: RouteBounds,
  timeoutMs: Int,
  detail: String = "full",
  mirrorOffset: Int = 0,
  mirrors: Int = MIRRORS_PER_TILE,
  pool: MirrorPool = MirrorPool(),
  token: DownloadToken = DownloadToken(),
  destinationIndex: Boolean = false,
): JsonElement {
  token.check()
  val preferred = OVERPASS_URLS[Math.floorMod(mirrorOffset, OVERPASS_URLS.size)]
  val urls = listOf(preferred) + pool.order(mirrorOffset).filter { it != preferred }
  val maxBytes = if (destinationIndex) MAX_DESTINATION_BYTES else MAX_NETWORK_BYTES
  val body = "data=" + URLEncoder.encode(queryFor(bounds, detail, timeoutMs, destinationIndex), "UTF-8")
  var data: JsonElement? = null
  var lastFailure: Throwable? = null
  for (url in urls.take(minOf(mirrors, urls.size))) {
    token.check()
    val attempts = if (destinationIndex) 2 else 1
    for (attempt in 0 until attempts) {
      val startedAt = System.currentTimeMillis()
      try {
        val remaining = timeoutMs - (System.currentTimeMillis() - startedAt)
        if (remaining < 3000) break
        val parsed = OfflineHttp.postForm(url, body, remaining.toInt(), maxBytes, token::cancelled)
        val remark = parsed.jsonObject["remark"]?.jsonPrimitive?.contentOrNull
        val elements = parsed.jsonObject["elements"]?.jsonArray
        if (!remark.isNullOrBlank() && (elements == null || elements.isEmpty())) {
          throw IllegalStateException("The road data service could not finish this area. Try downloading again.")
        }
        pool.succeeded(url)
        data = parsed
        break
      } catch (error: Throwable) {
        lastFailure = error
        token.check()
        if (error is RoadDataTooLargeError || error is HttpResponseTooLargeError || error is HttpResponseTruncatedError) throw error
        if (error is IllegalStateException && error.message?.contains("could not finish") == true) throw error
        val timedOut = error is HttpError && error.message?.contains("timed out") == true
        if (!timedOut) pool.failed(url)
        val droppedConnection = error is HttpError && error.status == null
        if (!(destinationIndex && droppedConnection && attempt == 0)) break
      }
    }
    if (data != null) break
  }
  if (data == null) {
    if (lastFailure is HttpError && lastFailure.status in setOf(408, 429, 502, 503, 504)) {
      throw IllegalStateException("The map data service is busy right now. Try again in a few minutes.")
    }
    throw lastFailure ?: IllegalStateException("The map data service could not be reached. Check your connection and try again.")
  }
  return data
}

fun downloadOfflineRoadNetwork(
  bounds: RouteBounds,
  timeoutMs: Int,
  detail: String = "full",
  mirrorOffset: Int = 0,
  mirrors: Int = MIRRORS_PER_TILE,
  allowEmpty: Boolean = true,
  pool: MirrorPool = MirrorPool(),
  token: DownloadToken = DownloadToken(),
): OfflineRoadNetwork {
  val data = fetchOverpassBox(bounds, timeoutMs, detail, mirrorOffset, mirrors, pool, token, destinationIndex = false)
  val roads = parseRoadWays(data.jsonObject["elements"])
  if (!allowEmpty && roads.isEmpty()) throw IllegalStateException("No routable roads were found in this area. Download a nearby map area.")
  if (estimateRoadBytes(roads) > MAX_NETWORK_BYTES) {
    throw RoadDataTooLargeError("Road data for this area is larger than the phone can keep offline. Try a smaller nearby map area.")
  }
  return OfflineRoadNetwork(
    bounds = bounds,
    roads = roads,
    savedAt = Instant.now().toString(),
  )
}

internal fun estimateRoadBytes(roads: List<RoadWay>): Long {
  var points = 0L
  var chars = 0L
  for (road in roads) {
    points += road.coordinates.size
    chars += road.id.length.toLong() + road.name.length.toLong() + road.highway.length.toLong() + 40
  }
  return points * 22 + chars
}

fun tileBounds(bounds: RouteBounds, sizeDegrees: Double = TILE_DEGREES): List<RouteBounds> {
  val (west, south, east, north) = bounds
  val midLatitude = (south + north) / 2
  val longitudeStep = sizeDegrees / maxOf(0.45, cos(Math.toRadians(midLatitude)))
  val tiles = ArrayList<RouteBounds>()
  var tileSouth = south
  while (tileSouth < north - 1e-9) {
    var tileWest = west
    while (tileWest < east - 1e-9) {
      tiles.add(listOf(tileWest, tileSouth, minOf(tileWest + longitudeStep, east), minOf(tileSouth + sizeDegrees, north)))
      tileWest += longitudeStep
    }
    tileSouth += sizeDegrees
  }
  return tiles
}

fun splitBounds(bounds: RouteBounds): List<RouteBounds> {
  val (west, south, east, north) = bounds
  val midLon = (west + east) / 2
  val midLat = (south + north) / 2
  return listOf(
    listOf(west, south, midLon, midLat),
    listOf(midLon, south, east, midLat),
    listOf(west, midLat, midLon, north),
    listOf(midLon, midLat, east, north),
  )
}

private data class TileJob(val bounds: RouteBounds, val depth: Int, val mirror: Int, val retried: Boolean = false)

/** Downloads a road network as small tiles, splitting failed tiles into four
 * smaller boxes so one overloaded mirror cannot sink the whole area. */
fun downloadOfflineRoadNetworkTiled(
  bounds: RouteBounds,
  onProgress: ((Int, Int) -> Unit)? = null,
  detail: String = "full",
  deadlineMs: Long = 120_000L,
  concurrency: Int = TILE_CONCURRENCY,
  token: DownloadToken = DownloadToken(),
): OfflineRoadNetwork {
  val deadline = System.currentTimeMillis() + deadlineMs
  val queue = ArrayDeque<TileJob>()
  tileBounds(bounds).forEach { queue.addLast(TileJob(it, 0, 0)) }
  var total = queue.size
  var completed = 0
  val networks = Collections.synchronizedList(ArrayList<OfflineRoadNetwork>())
  val failures = Collections.synchronizedList(ArrayList<String>())
  val pool = MirrorPool()
  var answered = 0
  var inFlight = 0
  var cancelled = false
  var timedOut = false
  val lock = Any()
  onProgress?.invoke(0, total)

  val executor = Executors.newFixedThreadPool(maxOf(1, concurrency))
  val latch = CountDownLatch(maxOf(1, concurrency))
  try {
    repeat(maxOf(1, concurrency)) {
      executor.execute {
        try {
          while (true) {
            synchronized(lock) {
              if (token.cancelled) { cancelled = true; return@execute }
              if (System.currentTimeMillis() >= deadline) { timedOut = true; return@execute }
              if (queue.isEmpty()) {
                if (inFlight == 0) return@execute
              }
            }
            val job = synchronized(lock) {
              if (queue.isEmpty()) null else { inFlight++; queue.removeFirst() }
            } ?: run {
              Thread.sleep(5)
              continue
            }
            var requeued = false
            try {
              val network = downloadOfflineRoadNetwork(
                job.bounds,
                TILE_TIMEOUTS_MS[minOf(job.depth, MAX_TILE_SPLIT_DEPTH)],
                detail,
                job.mirror,
                MIRRORS_PER_TILE,
                true,
                pool,
                token,
              )
              answered++
              if (network.roads.isNotEmpty()) {
                networks.add(network)
              } else if (!job.retried) {
                val nextMirror = pool.order(job.mirror + 1).firstOrNull()
                val offset = if (nextMirror == null) 0 else maxOf(0, OVERPASS_URLS.indexOf(nextMirror))
                synchronized(lock) {
                  queue.addFirst(job.copy(mirror = offset, retried = true))
                  total += 1
                  onProgress?.invoke(completed, total)
                }
                requeued = true
              }
            } catch (error: Throwable) {
              token.check()
              if (System.currentTimeMillis() >= deadline) {
                synchronized(lock) { timedOut = true }
              } else if (job.depth < MAX_TILE_SPLIT_DEPTH) {
                val parts = splitBounds(job.bounds)
                synchronized(lock) {
                  parts.reversed().forEach { queue.addFirst(TileJob(it, job.depth + 1, job.mirror)) }
                  total += parts.size - 1
                  onProgress?.invoke(completed, total)
                }
                requeued = true
              } else {
                failures.add(error.message ?: "A map section could not be downloaded.")
              }
            } finally {
              synchronized(lock) { inFlight-- }
            }
            if (!requeued) {
              val done = synchronized(lock) { completed++; completed }
              onProgress?.invoke(done, total)
            }
          }
        } finally {
          latch.countDown()
        }
      }
    }
    latch.await(deadlineMs + 60_000, TimeUnit.MILLISECONDS)
  } finally {
    executor.shutdownNow()
  }
  token.check()
  if (cancelled) throw RoadDownloadCancelledError("The download was cancelled.")
  if (networks.isEmpty()) {
    if (answered > 0) throw IllegalStateException("No routable roads were found in this area. Download a nearby map area.")
    if (timedOut) throw IllegalStateException("The road data download ran out of time. Check your connection and try again.")
    throw IllegalStateException(failures.firstOrNull() ?: "The road data service could not be reached. Check your connection and try again.")
  }
  val merged = mergeOfflineRoadNetworks(networks)
  val missing = failures.size + (total - completed)
  return if (missing > 0) merged.copy(partial = true, missingSections = missing) else merged
}

/** Stitches downloaded road networks into one: dedupes by id, unions bounds, and
 * guards against a combined file too large for a phone. */
fun mergeOfflineRoadNetworks(networks: List<OfflineRoadNetwork>): OfflineRoadNetwork {
  if (networks.isEmpty()) return OfflineRoadNetwork(savedAt = Instant.now().toString())
  val roads = ArrayList<RoadWay>()
  val seen = HashSet<String>()
  for (network in networks) for (road in network.roads) {
    if (seen.add(road.id)) roads.add(road)
  }
  val bounds = listOf(
    networks.minOf { it.bounds[0] },
    networks.minOf { it.bounds[1] },
    networks.maxOf { it.bounds[2] },
    networks.maxOf { it.bounds[3] },
  )
  if (estimateRoadBytes(roads) > MAX_NETWORK_BYTES) {
    throw IllegalStateException("The combined road data for this area is larger than the phone can keep offline. Choose a nearer destination, or save a map area closer to it.")
  }
  val missing = networks.sumOf { it.missingSections }
  val partial = networks.any { it.partial } || missing > 0
  return OfflineRoadNetwork(
    bounds = bounds,
    roads = roads,
    savedAt = Instant.now().toString(),
    partial = partial,
    missingSections = missing,
  )
}
