package com.stormready.android.data.offline

import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val INDEX_INITIAL_DEPTH = 2
private const val MAX_INDEX_SPLIT_DEPTH = 3
private const val INDEX_CONCURRENCY = 4
private const val INDEX_TIMEOUT_MS = 18_000

fun corridorBounds(start: RoutePoint, destination: RoutePoint, padDeg: Double = 0.03): RouteBounds =
  listOf(
    minOf(start.longitude, destination.longitude) - padDeg,
    minOf(start.latitude, destination.latitude) - padDeg,
    maxOf(start.longitude, destination.longitude) + padDeg,
    maxOf(start.latitude, destination.latitude) + padDeg,
  )

fun boundsInclude(bounds: RouteBounds, target: RouteBounds): Boolean =
  bounds[0] <= target[0] && bounds[1] <= target[1] && bounds[2] >= target[2] && bounds[3] >= target[3]

fun haversineMeters(a: RouteCoordinate, b: RouteCoordinate): Double {
  if (a.size < 2 || b.size < 2) return 0.0
  val rad = Math.PI / 180.0
  val dLat = (b[1] - a[1]) * rad
  val dLon = (b[0] - a[0]) * rad
  val x = sin(dLat / 2) * sin(dLat / 2) + cos(a[1] * rad) * cos(b[1] * rad) * sin(dLon / 2) * sin(dLon / 2)
  return 6371000.0 * 2 * atan2(sqrt(x), sqrt(1 - x))
}

/** Projects a point onto a segment and returns the distance in meters plus the projected point. */
fun projectOnSegment(target: RouteCoordinate, a: RouteCoordinate, b: RouteCoordinate): Triple<Double, Double, RouteCoordinate> {
  val scale = cos(((a[1] + b[1]) / 2) * Math.PI / 180.0)
  val ax = a[0] * scale; val ay = a[1]
  val bx = b[0] * scale; val by = b[1]
  val tx = target[0] * scale; val ty = target[1]
  val dx = bx - ax; val dy = by - ay
  val lengthSquared = dx * dx + dy * dy
  if (lengthSquared == 0.0) return Triple(0.0, haversineMeters(target, a), a)
  var ratio = ((tx - ax) * dx + (ty - ay) * dy) / lengthSquared
  ratio = ratio.coerceIn(0.0, 1.0)
  val projected = listOf(a[0] + (b[0] - a[0]) * ratio, a[1] + (b[1] - a[1]) * ratio)
  return Triple(ratio, haversineMeters(target, projected), projected)
}

fun distanceToRouteMeters(point: RoutePoint, line: List<RouteCoordinate>): Pair<Double, Int> {
  val target = listOf(point.longitude, point.latitude)
  var nearest = Double.POSITIVE_INFINITY
  var index = 0
  for (i in 0 until line.size - 1) {
    val projection = projectOnSegment(target, line[i], line[i + 1])
    if (projection.second < nearest) {
      nearest = projection.second
      index = if (haversineMeters(target, line[i]) <= haversineMeters(target, line[i + 1])) i else i + 1
    }
  }
  if (line.size == 1) return haversineMeters(target, line[0]) to 0
  return nearest to index
}

fun distanceAlongRouteMeters(line: List<RouteCoordinate>, fromIndex: Int, toIndex: Int): Double {
  var total = 0.0
  for (i in maxOf(0, fromIndex) until minOf(toIndex, line.size - 1)) total += haversineMeters(line[i], line[i + 1])
  return total
}

private fun normalizeSearchText(value: String): String {
  val decomposed = java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD)
    .replace(Regex("[\\u0300-\\u036f]"), "")
    .lowercase(java.util.Locale.ROOT)
  val abbreviations = listOf(
    "\\bst\\b" to "street", "\\brd\\b" to "road", "\\bave\\b" to "avenue",
    "\\bblvd\\b" to "boulevard", "\\bdr\\b" to "drive", "\\bln\\b" to "lane",
    "\\bhwy\\b" to "highway",
  )
  var result = decomposed
  for ((pattern, replacement) in abbreviations) result = result.replace(Regex(pattern), replacement)
  return result.replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
}

fun searchOfflineDestinations(index: OfflineDestinationIndex, query: String, limit: Int = 6): List<OfflineDestination> {
  val normalized = normalizeSearchText(query)
  val terms = normalized.split(Regex("\\s+")).filter(String::isNotEmpty)
  if (terms.isEmpty()) return emptyList()
  return index.destinations.mapNotNull { destination ->
    val full = normalizeSearchText("${destination.name} ${destination.address} ${destination.city} ${destination.region}")
    if (!terms.all { full.contains(it) }) return@mapNotNull null
    val exact = if (full == normalized) 0 else if (full.startsWith(normalized)) 1 else 2
    val ordered = if (full.contains(terms.joinToString(" "))) 0 else 1
    Triple(destination, exact * 2 + ordered, full)
  }.sortedWith(compareBy<Triple<OfflineDestination, Int, String>> { it.second }
    .thenBy { it.third })
    .take(limit)
    .map { it.first }
}

private fun parseDestinationElements(elements: kotlinx.serialization.json.JsonElement?): List<OfflineDestination> {
  val result = LinkedHashMap<String, OfflineDestination>()
  for (raw in elements?.jsonArray.orEmpty()) {
    val element = raw.jsonObject
    val tags = element["tags"]?.jsonObject
    val type = element["type"]?.jsonPrimitive?.contentOrNull.orEmpty()
    val id = element["id"]?.jsonPrimitive?.contentOrNull.orEmpty()
    fun tag(key: String) = tags?.get(key)?.jsonPrimitive?.contentOrNull.orEmpty()
    val coordinates: Pair<Double, Double>? = if (type == "node") {
      val lat = element["lat"]?.jsonPrimitive?.doubleOrNull
      val lon = element["lon"]?.jsonPrimitive?.doubleOrNull
      if (lat != null && lon != null) lat to lon else null
    } else {
      val center = element["center"]?.jsonObject
      val lat = center?.get("lat")?.jsonPrimitive?.doubleOrNull
      val lon = center?.get("lon")?.jsonPrimitive?.doubleOrNull
      if (lat != null && lon != null) lat to lon else null
    }
    val name = tag("name")
    val house = tag("addr:housenumber")
    val street = tag("addr:street")
    if (coordinates == null || (name.isEmpty() && house.isEmpty())) continue
    val address = tag("addr:full").ifBlank { listOf(house, street).filter(String::isNotEmpty).joinToString(" ") }.ifBlank { name }
    val key = "$type/$id"
    result.putIfAbsent(key, OfflineDestination(
      id = key,
      name = name.ifBlank { address },
      address = address,
      city = tag("addr:city").ifBlank { tag("addr:suburb") }.ifBlank { tag("addr:town") },
      region = tag("addr:state").ifBlank { tag("addr:province") },
      latitude = coordinates.first,
      longitude = coordinates.second,
    ))
  }
  return result.values.toList()
}

private data class IndexJob(val bounds: RouteBounds, val depth: Int, val root: Int)

/** Downloads the address/place index as a 4×4 grid and stitches the answers.
 * Lost leaves are retried twice before being reported as partial. */
fun downloadOfflineDestinationIndex(
  bounds: RouteBounds,
  onProgress: ((Int, Int) -> Unit)? = null,
  detail: String = "full",
  deadlineMs: Long = 120_000L,
  token: DownloadToken = DownloadToken(),
): OfflineDestinationIndex {
  val deadline = System.currentTimeMillis() + deadlineMs
  val pool = MirrorPool()
  var initial = listOf(bounds)
  repeat(INDEX_INITIAL_DEPTH) { initial = initial.flatMap { splitBounds(it) } }

  val tiles = Collections.synchronizedList(ArrayList<List<OfflineDestination>>())
  val failures = Collections.synchronizedList(ArrayList<Throwable>())
  val failedLeaves = LinkedHashMap<String, IndexJob>()
  val failureCountByRoot = HashMap<Int, Int>()
  val pendingByRoot = HashMap<Int, Int>()
  val reportedRoots = HashSet<Int>()
  var cancelled = false
  var timedOut = false
  val lock = Any()

  fun leafKey(job: IndexJob) = "${job.root}:${job.bounds.joinToString(",")}"
  fun notePending(job: IndexJob) = synchronized(lock) { pendingByRoot[job.root] = (pendingByRoot[job.root] ?: 0) + 1 }
  fun settle(job: IndexJob) = synchronized(lock) {
    val left = maxOf(0, (pendingByRoot[job.root] ?: 1) - 1)
    pendingByRoot[job.root] = left
    if (left == 0 && (failureCountByRoot[job.root] ?: 0) == 0 && reportedRoots.add(job.root)) {
      onProgress?.invoke(reportedRoots.size, initial.size)
    }
  }

  fun runPass(jobs: List<IndexJob>) {
    val queue = ArrayDeque<IndexJob>()
    queue.addAll(jobs)
    var inFlight = 0
    var passCancelled = false
    var passTimedOut = false
    val executor = Executors.newFixedThreadPool(INDEX_CONCURRENCY)
    val latch = CountDownLatch(INDEX_CONCURRENCY)
    try {
      repeat(INDEX_CONCURRENCY) {
        executor.execute {
          try {
            while (true) {
              if (token.cancelled) { synchronized(lock) { passCancelled = true }; return@execute }
              if (System.currentTimeMillis() >= deadline) { synchronized(lock) { passTimedOut = true }; return@execute }
              val job = synchronized(lock) {
                if (queue.isEmpty()) null else { inFlight++; queue.removeFirst() }
              } ?: run {
                if (synchronized(lock) { inFlight == 0 }) return@execute
                Thread.sleep(5)
                continue
              }
              try {
                val raw = fetchOverpassBox(job.bounds, INDEX_TIMEOUT_MS, detail, 0, 3, pool, token, destinationIndex = true)
                val destinations = parseDestinationElements(raw.jsonObject["elements"])
                if (destinations.isNotEmpty()) tiles.add(destinations)
                synchronized(lock) {
                  if (failedLeaves.remove(leafKey(job)) != null) {
                    failureCountByRoot[job.root] = maxOf(0, (failureCountByRoot[job.root] ?: 1) - 1)
                  }
                }
                settle(job)
              } catch (error: Throwable) {
                if (token.cancelled) { synchronized(lock) { passCancelled = true }; return@execute }
                if (System.currentTimeMillis() >= deadline) {
                  synchronized(lock) { passTimedOut = true }
                } else if (job.depth < MAX_INDEX_SPLIT_DEPTH) {
                  val children = splitBounds(job.bounds).map { IndexJob(it, job.depth + 1, job.root) }
                  synchronized(lock) { children.forEach { notePending(it) } }
                  synchronized(lock) { queue.addAll(0, children) }
                  settle(job)
                } else {
                  val key = leafKey(job)
                  synchronized(lock) {
                    if (!failedLeaves.containsKey(key)) {
                      failedLeaves[key] = job
                      failureCountByRoot[job.root] = (failureCountByRoot[job.root] ?: 0) + 1
                    }
                  }
                  failures.add(error)
                  settle(job)
                }
              } finally {
                synchronized(lock) { inFlight-- }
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
    synchronized(lock) {
      if (passCancelled) cancelled = true
      if (passTimedOut) timedOut = true
    }
  }

  try {
    val initialJobs = initial.mapIndexed { root, part -> IndexJob(part, INDEX_INITIAL_DEPTH, root) }
    initialJobs.forEach { notePending(it) }
    runPass(initialJobs)
    repeat(2) { pass ->
      if (cancelled || timedOut) return@repeat
      if (System.currentTimeMillis() >= deadline) { timedOut = true; return@repeat }
      Thread.sleep(600)
      if (System.currentTimeMillis() >= deadline) { timedOut = true; return@repeat }
      val retry = synchronized(lock) { failedLeaves.values.toList() }
      if (retry.isEmpty()) return@repeat
      retry.forEach { notePending(it) }
      runPass(retry)
    }
  } finally {
    token.check()
  }
  if (cancelled) throw RoadDownloadCancelledError("The download was cancelled.")
  if (tiles.isEmpty()) {
    if (timedOut) throw IllegalStateException("The offline address and place download ran out of time. Check your connection and try again.")
    val first = if (failures.isNotEmpty()) failures[0] else null
    throw first ?: IllegalStateException("The offline destination search data service could not be reached. Check your connection and try again.")
  }
  val destinations = LinkedHashMap<String, OfflineDestination>()
  for (tile in tiles) {
    for (destination in tile) destinations.putIfAbsent(destination.id, destination)
  }
  val records = destinations.values.toList()
  val estimatedBytes = records.sumOf { it.id.length + it.name.length + it.address.length + it.city.length + it.region.length + 60 }.toLong() * 2
  if (estimatedBytes > MAX_DESTINATION_BYTES) throw IllegalStateException("This area has too many address and place records to save offline.")
  val missingRoots = HashSet<Int>()
  synchronized(lock) {
    failedLeaves.values.forEach { missingRoots.add(it.root) }
    if (timedOut) pendingByRoot.forEach { (root, pending) -> if (pending > 0) missingRoots.add(root) }
  }
  return OfflineDestinationIndex(
    bounds = bounds,
    destinations = records,
    savedAt = Instant.now().toString(),
    partial = missingRoots.isNotEmpty(),
    missingSections = missingRoots.size,
  )
}
