package com.stormready.android.data.offline

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val SNAP_MAX_METERS = 1200.0
private const val GRID_CELL = 0.01
private const val MAX_GRAPH_EDGES = 2_000_000

private val RAMP_HIGHWAYS = setOf("motorway_link", "trunk_link", "primary_link", "secondary_link", "tertiary_link")

private fun bearing(a: RouteCoordinate, b: RouteCoordinate): Double {
  val rad = Math.PI / 180.0
  val y = sin((b[0] - a[0]) * rad) * cos(b[1] * rad)
  val x = cos(a[1] * rad) * sin(b[1] * rad) - sin(a[1] * rad) * cos(b[1] * rad) * cos((b[0] - a[0]) * rad)
  return (atan2(y, x) * 180.0 / Math.PI + 360.0) % 360.0
}

private fun maneuver(incoming: Double, outgoing: Double): String {
  val turn = ((outgoing - incoming + 540) % 360) - 180
  if (kotlin.math.abs(turn) >= 150) return "Make a U-turn"
  if (turn >= 100) return "Turn sharp right"
  if (turn >= 35) return "Turn right"
  if (turn <= -100) return "Turn sharp left"
  if (turn <= -35) return "Turn left"
  return "Continue"
}

private fun cellKey(cx: Int, cy: Int): Long = (cx + 20000).toLong() * 40000L + (cy + 20000)

private fun roadSpeed(highway: String): Int = when (highway) {
  "motorway" -> 29
  "motorway_link" -> 16
  "trunk" -> 25
  "trunk_link" -> 15
  "primary" -> 22
  "primary_link" -> 14
  "secondary" -> 18
  "secondary_link" -> 13
  "tertiary" -> 14
  "tertiary_link" -> 11
  "unclassified" -> 11
  "residential" -> 10
  "living_street" -> 6
  "service" -> 6
  "road" -> 10
  else -> 9
}

/** Binary min-heap over node indices kept in flat arrays so a search does not
 * allocate one object per step. */
class NodeHeap(capacity: Int) {
  private var ids = IntArray(maxOf(16, capacity))
  private var priority = DoubleArray(maxOf(16, capacity))
  var size = 0
    private set
  var topPriority = 0.0
    private set

  fun clear() { size = 0 }

  fun push(id: Int, value: Double) {
    if (size >= ids.size) {
      ids = ids.copyOf(ids.size * 2)
      priority = priority.copyOf(priority.size * 2)
    }
    var index = size++
    while (index > 0) {
      val parent = (index - 1) shr 1
      if (priority[parent] <= value) break
      ids[index] = ids[parent]
      priority[index] = priority[parent]
      index = parent
    }
    ids[index] = id
    priority[index] = value
  }

  fun pop(): Int {
    val top = ids[0]
    topPriority = priority[0]
    val lastId = ids[--size]
    val lastPriority = priority[size]
    if (size > 0) {
      var index = 0
      while (true) {
        var child = index * 2 + 1
        if (child >= size) break
        if (child + 1 < size && priority[child + 1] < priority[child]) child++
        if (priority[child] >= lastPriority) break
        ids[index] = ids[child]
        priority[index] = priority[child]
        index = child
      }
      ids[index] = lastId
      priority[index] = lastPriority
    }
    return top
  }
}

/** Open-addressed lookup from a rounded coordinate to a node index. */
private class NodeTable(maxNodes: Int) {
  private var slots: IntArray
  private val mask: Int
  var count = 0
    private set

  init {
    var size = 16
    while (size < maxNodes * 2) size = size shl 1
    slots = IntArray(size)
    mask = size - 1
  }

  fun find(lon: Double, lat: Double, coords: DoubleArray): Int {
    val x = (lon * 1e6).toLong()
    val y = (lat * 1e6).toLong()
    var slot = ((x * 73856093L) xor (y * 19349663L)).toInt() and mask
    while (true) {
      val stored = slots[slot]
      if (stored == 0) {
        val index = count++
        slots[slot] = index + 1
        coords[index * 2] = lon
        coords[index * 2 + 1] = lat
        return index
      }
      val index = stored - 1
      if (coords[index * 2] == lon && coords[index * 2 + 1] == lat) return index
      slot = (slot + 1) and mask
    }
  }
}

class RoutingGraph(
  val bounds: RouteBounds,
  val nodeCount: Int,
  val coords: DoubleArray,
  val edgeCount: Int,
  val edgeFrom: IntArray,
  val edgeTo: IntArray,
  val edgeMeters: FloatArray,
  val edgeSpeed: ByteArray,
  val edgeName: IntArray,
  val edgeHighway: IntArray,
  val names: List<String>,
  val highways: List<String>,
  val outStart: IntArray,
  val outEdge: IntArray,
  val maxSpeed: Int,
  val grid: Map<Long, IntArray>,
) {
  val scores = DoubleArray(nodeCount + 2)
  val previous = IntArray(nodeCount + 2)
  val heap = NodeHeap(4096)
  var reachable: ByteArray? = null
}

private fun buildRoutingGraph(network: OfflineRoadNetwork): RoutingGraph {
  val (west, south, east, north) = network.bounds
  fun inBounds(coord: RouteCoordinate) = coord.size >= 2 &&
    coord[0] >= west - 1e-9 && coord[0] <= east + 1e-9 &&
    coord[1] >= south - 1e-9 && coord[1] <= north + 1e-9

  var pointSlots = 0
  var edgeSlots = 0
  for (road in network.roads) {
    val points = road.coordinates
    pointSlots += points.size
    val reverseOnly = road.oneway == "-1"
    val forwardOnly = road.oneway == "yes" || road.oneway == "1" || road.oneway == "true"
    for (index in 0 until points.size - 1) {
      val a = points[index]; val b = points[index + 1]
      if (!inBounds(a) || !inBounds(b)) continue
      if (haversineMeters(a, b) == 0.0) continue
      if (!reverseOnly) edgeSlots++
      if (!forwardOnly) edgeSlots++
    }
  }
  if (edgeSlots > MAX_GRAPH_EDGES) throw IllegalStateException("This saved map area contains more roads than the phone can route offline. Save a smaller area or choose a nearer destination.")

  val coords = DoubleArray(maxOf(2, pointSlots * 2))
  val table = NodeTable(maxOf(16, pointSlots))
  val edgeFrom = IntArray(edgeSlots)
  val edgeTo = IntArray(edgeSlots)
  val edgeMeters = FloatArray(edgeSlots)
  val edgeSpeed = ByteArray(edgeSlots)
  val edgeName = IntArray(edgeSlots)
  val edgeHighway = IntArray(edgeSlots)
  val names = ArrayList<String>()
  val nameIndex = HashMap<String, Int>()
  val highways = ArrayList<String>()
  val highwayIndex = HashMap<String, Int>()
  val buckets = HashMap<Long, MutableList<Int>>()
  var maxSpeed = 1
  var edgeCount = 0

  fun nameFor(value: String): Int {
    val existing = nameIndex[value]
    if (existing != null) return existing
    val index = names.size
    names.add(value); nameIndex[value] = index
    return index
  }
  fun highwayFor(value: String): Int {
    val existing = highwayIndex[value]
    if (existing != null) return existing
    val index = highways.size
    highways.add(value); highwayIndex[value] = index
    return index
  }

  for (road in network.roads) {
    val points = road.coordinates
    if (points.size < 2) continue
    val speed = roadSpeed(road.highway)
    if (speed > maxSpeed) maxSpeed = speed
    val name = nameFor(road.name)
    val highway = highwayFor(road.highway)
    val reverseOnly = road.oneway == "-1"
    val forwardOnly = road.oneway == "yes" || road.oneway == "1" || road.oneway == "true"
    var previousNode = -1
    for (index in points.indices) {
      val point = points[index]
      if (point.size < 2) { previousNode = -1; continue }
      val node = table.find(point[0], point[1], coords)
      if (index > 0 && previousNode >= 0) {
        val a = points[index - 1]
        val meters = haversineMeters(a, point)
        if (meters > 0 && inBounds(a) && inBounds(point)) {
          val minLon = min(a[0], point[0]); val maxLon = max(a[0], point[0])
          val minLat = min(a[1], point[1]); val maxLat = max(a[1], point[1])
          fun add(from: Int, to: Int) {
            val id = edgeCount++
            edgeFrom[id] = from; edgeTo[id] = to
            edgeMeters[id] = meters.toFloat()
            edgeSpeed[id] = speed.toByte()
            edgeName[id] = name; edgeHighway[id] = highway
            for (cx in floor(minLon / GRID_CELL).toInt()..floor(maxLon / GRID_CELL).toInt()) {
              for (cy in floor(minLat / GRID_CELL).toInt()..floor(maxLat / GRID_CELL).toInt()) {
                val key = cellKey(cx, cy)
                buckets.getOrPut(key) { ArrayList() }.add(id)
              }
            }
          }
          if (!reverseOnly) add(previousNode, node)
          if (!forwardOnly) add(node, previousNode)
        }
      }
      previousNode = node
    }
  }

  val nodeCount = table.count
  val packedCoords = coords.copyOf(maxOf(2, nodeCount * 2))
  val outStart = IntArray(nodeCount + 1)
  for (edge in 0 until edgeCount) outStart[edgeFrom[edge] + 1]++
  for (node in 0 until nodeCount) outStart[node + 1] += outStart[node]
  val outEdge = IntArray(edgeCount)
  val cursor = outStart.copyOf(nodeCount)
  for (edge in 0 until edgeCount) outEdge[cursor[edgeFrom[edge]]++] = edge
  val grid = HashMap<Long, IntArray>(buckets.size)
  for ((key, list) in buckets) grid[key] = list.toIntArray()

  return RoutingGraph(
    bounds = network.bounds, nodeCount = nodeCount, coords = packedCoords, edgeCount = edgeCount,
    edgeFrom = edgeFrom, edgeTo = edgeTo, edgeMeters = edgeMeters, edgeSpeed = edgeSpeed,
    edgeName = edgeName, edgeHighway = edgeHighway, names = names, highways = highways,
    outStart = outStart, outEdge = outEdge, maxSpeed = maxSpeed, grid = grid,
  )
}

private val graphCache = LinkedHashMap<String, RoutingGraph>()
private const val GRAPH_CACHE_LIMIT = 2

fun routingGraphKey(network: OfflineRoadNetwork): String {
  var hash = 2166136261L
  fun mix(value: String) {
    for (char in value) {
      hash = hash xor char.code.toLong()
      hash *= 16777619L
    }
  }
  mix(network.savedAt)
  mix(network.bounds.joinToString(","))
  for (road in network.roads) { mix(road.id); mix(road.name) }
  return "${network.roads.size}-${java.lang.Long.toUnsignedString(hash, 36)}"
}

@Synchronized fun prepareRoutingGraph(network: OfflineRoadNetwork, cacheKey: String? = null): RoutingGraph {
  val key = if (cacheKey != null) "$cacheKey|${routingGraphKey(network)}" else routingGraphKey(network)
  val cached = graphCache[key]
  if (cached != null) return cached
  val prepared = buildRoutingGraph(network)
  graphCache[key] = prepared
  while (graphCache.size > GRAPH_CACHE_LIMIT) {
    val oldest = graphCache.keys.firstOrNull() ?: break
    if (oldest == key) break
    graphCache.remove(oldest)
  }
  return prepared
}

private data class Snap(val edge: Int, val ratio: Double, val meters: Double, val point: RouteCoordinate)

private fun nearestEdge(graph: RoutingGraph, target: RouteCoordinate, maxMeters: Double, usable: ((Int) -> Boolean)? = null): Snap? {
  var bestEdge = -1
  var bestRatio = 0.0
  var bestMeters = Double.POSITIVE_INFINITY
  var bestPoint = target
  val cx = floor(target[0] / GRID_CELL).toInt()
  val cy = floor(target[1] / GRID_CELL).toInt()
  val maxRings = (maxMeters / (GRID_CELL * 111320.0)).toInt()
  for (ring in 0..maxRings) {
    for (dx in -ring..ring) {
      for (dy in -ring..ring) {
        if (ring > 0 && kotlin.math.abs(dx) != ring && kotlin.math.abs(dy) != ring) continue
        val edges = graph.grid[cellKey(cx + dx, cy + dy)] ?: continue
        for (edge in edges) {
          if (RAMP_HIGHWAYS.contains(graph.highways[graph.edgeHighway[edge]])) continue
          if (usable != null && !usable(edge)) continue
          val from = graph.edgeFrom[edge]; val to = graph.edgeTo[edge]
          val a = listOf(graph.coords[from * 2], graph.coords[from * 2 + 1])
          val b = listOf(graph.coords[to * 2], graph.coords[to * 2 + 1])
          val projection = projectOnSegment(target, a, b)
          if (projection.second > maxMeters) continue
          val closer = projection.second < bestMeters - 8
          val faster = projection.second <= bestMeters + 8 && graph.edgeSpeed[edge] > (if (bestEdge >= 0) graph.edgeSpeed[bestEdge] else 0)
          if (bestEdge < 0 || closer || faster) {
            bestEdge = edge
            bestRatio = projection.first
            bestMeters = projection.second
            bestPoint = projection.third
          }
        }
      }
    }
    if (bestEdge >= 0 && bestMeters <= ring * GRID_CELL * 111320.0) break
  }
  return if (bestEdge >= 0) Snap(bestEdge, bestRatio, bestMeters, bestPoint) else null
}

private data class RouteEdgeInfo(
  val name: String, val highway: String,
  val start: RouteCoordinate, val end: RouteCoordinate,
  val meters: Double, val speed: Int,
)

private data class VirtualEdge(
  val from: Int, val to: Int,
  val start: RouteCoordinate, val end: RouteCoordinate,
  val meters: Double, val speed: Int,
  val name: String, val highway: String,
) {
  fun toEdgeInfo() = RouteEdgeInfo(name, highway, start, end, meters, speed)
}

private val OUT_OF_AREA_MESSAGE = "Start or destination is outside the saved offline road area. Download a map that covers both points, or pin a destination inside the saved area."

fun routeOffline(network: OfflineRoadNetwork, start: RoutePoint, destination: RoutePoint): OfflineRoute =
  routeWithGraph(prepareRoutingGraph(network), start, destination)

fun routeWithGraph(graph: RoutingGraph, start: RoutePoint, destination: RoutePoint): OfflineRoute {
  val startTarget = listOf(start.longitude, start.latitude)
  val endTarget = listOf(destination.longitude, destination.latitude)
  val startSnap = nearestEdge(graph, startTarget, SNAP_MAX_METERS) ?: throw RouteOutOfAreaError(OUT_OF_AREA_MESSAGE)

  fun hasReverse(edge: Int): Boolean {
    val from = graph.edgeFrom[edge]; val to = graph.edgeTo[edge]
    for (index in graph.outStart[to] until graph.outStart[to + 1]) {
      val candidate = graph.outEdge[index]
      if (graph.edgeTo[candidate] == from && graph.edgeMeters[candidate] == graph.edgeMeters[edge]) return true
    }
    return false
  }

  val startLength = graph.edgeMeters[startSnap.edge].toDouble()
  val startBackward = hasReverse(startSnap.edge)
  val origin = graph.nodeCount
  val target = graph.nodeCount + 1
  val virtual = ArrayList<VirtualEdge>()
  fun addStart(to: Int, meters: Double, endPoint: RouteCoordinate) {
    val edge = startSnap.edge
    virtual.add(VirtualEdge(
      origin, to, startSnap.point, endPoint, meters, graph.edgeSpeed[edge].toInt(),
      graph.names[graph.edgeName[edge]], graph.highways[graph.edgeHighway[edge]],
    ))
  }
  addStart(graph.edgeTo[startSnap.edge], startLength * (1 - startSnap.ratio), startSnap.point)
  if (startBackward) addStart(graph.edgeFrom[startSnap.edge], startLength * startSnap.ratio, startSnap.point)
  if (virtual.isEmpty()) throw RouteOutOfAreaError(OUT_OF_AREA_MESSAGE)
  val startVirtualCount = virtual.size

  fun coordinateOf(node: Int): RouteCoordinate =
    if (node == origin) startSnap.point
    else listOf(graph.coords[node * 2], graph.coords[node * 2 + 1])

  val plainEndSnap = nearestEdge(graph, endTarget, SNAP_MAX_METERS)
  val scores = graph.scores
  val previous = graph.previous
  val heap = graph.heap

  fun runSearch(endSnap: Snap?): Pair<List<Int>, Snap>? {
    if (endSnap == null) return null
    val endEdge = endSnap.edge
    val endLength = graph.edgeMeters[endEdge].toDouble()
    val endForwardFrom = graph.edgeFrom[endEdge]
    val endBackwardFrom = graph.edgeTo[endEdge]
    val endVirtualStart = virtual.size
    val endHasReverse = hasReverse(endEdge)
    val endSpeed = graph.edgeSpeed[endEdge].toInt()
    val endName = graph.names[graph.edgeName[endEdge]]
    val endHighway = graph.highways[graph.edgeHighway[endEdge]]
    virtual.add(VirtualEdge(
      endForwardFrom, target,
      listOf(graph.coords[endForwardFrom * 2], graph.coords[endForwardFrom * 2 + 1]), endSnap.point,
      endLength * endSnap.ratio, endSpeed, endName, endHighway,
    ))
    if (endHasReverse) virtual.add(VirtualEdge(
      endBackwardFrom, target,
      listOf(graph.coords[endBackwardFrom * 2], graph.coords[endBackwardFrom * 2 + 1]), endSnap.point,
      endLength * (1 - endSnap.ratio), endSpeed, endName, endHighway,
    ))

    for (i in 0..target) { scores[i] = Double.POSITIVE_INFINITY; previous[i] = -1 }
    scores[origin] = 0.0
    heap.clear()
    fun heuristic(node: Int): Double =
      if (node == target) 0.0 else haversineMeters(coordinateOf(node), endSnap.point) / graph.maxSpeed
    heap.push(origin, heuristic(origin))
    var visited = 0
    while (heap.size > 0) {
      val node = heap.pop()
      if (node == target) break
      val base = scores[node]
      if (base == Double.POSITIVE_INFINITY) continue
      if (heap.topPriority > base + heuristic(node) + 1e-6) continue
      visited++
      if (visited > 700000) throw IllegalStateException("This offline route is too complex. Choose a closer destination.")
      if (node == origin) {
        for (index in 0 until startVirtualCount) {
          val edge = virtual[index]
          val candidate = edge.meters / edge.speed
          if (candidate >= scores[edge.to]) continue
          scores[edge.to] = candidate
          previous[edge.to] = graph.edgeCount + index
          heap.push(edge.to, candidate + heuristic(edge.to))
        }
      }
      for (index in graph.outStart[node] until graph.outStart[node + 1]) {
        val edge = graph.outEdge[index]
        val to = graph.edgeTo[edge]
        val candidate = base + graph.edgeMeters[edge] / graph.edgeSpeed[edge]
        if (candidate >= scores[to]) continue
        scores[to] = candidate
        previous[to] = edge
        heap.push(to, candidate + heuristic(to))
      }
      if (node == endForwardFrom || (endHasReverse && node == endBackwardFrom)) {
        for (index in endVirtualStart until virtual.size) {
          val edge = virtual[index]
          if (edge.from != node) continue
          val candidate = base + edge.meters / edge.speed
          if (candidate >= scores[target]) continue
          scores[target] = candidate
          previous[target] = graph.edgeCount + index
          heap.push(target, candidate)
        }
      }
    }
    if (previous[target] < 0) return null
    val ids = ArrayList<Int>()
    var node = target
    while (node != origin) {
      val id = previous[node]
      if (id < 0) return null
      ids.add(id)
      node = if (id < graph.edgeCount) graph.edgeFrom[id] else virtual[id - graph.edgeCount].from
    }
    ids.reverse()
    return ids to endSnap
  }

  var search = runSearch(plainEndSnap)
  if (search == null) {
    val reachable = graph.reachable ?: ByteArray(graph.nodeCount).also { graph.reachable = it }
    reachable.fill(0)
    val stack = ArrayDeque<Int>()
    stack.add(graph.edgeFrom[startSnap.edge])
    stack.add(graph.edgeTo[startSnap.edge])
    reachable[stack[0]] = 1
    reachable[stack[1]] = 1
    while (stack.isNotEmpty()) {
      val node = stack.removeLast()
      for (index in graph.outStart[node] until graph.outStart[node + 1]) {
        val to = graph.edgeTo[graph.outEdge[index]]
        if (reachable[to].toInt() != 0) continue
        reachable[to] = 1
        stack.add(to)
      }
    }
    val usable = { edge: Int -> reachable[graph.edgeFrom[edge]].toInt() == 1 || reachable[graph.edgeTo[edge]].toInt() == 1 }
    val reachableSnap = nearestEdge(graph, endTarget, SNAP_MAX_METERS, usable)
      ?: nearestEdge(graph, endTarget, SNAP_MAX_METERS * 3, usable)
    if (reachableSnap != null) search = runSearch(reachableSnap)
  }
  if (search == null) throw RouteOutOfAreaError("No offline road route connects these points. Try another destination within your downloaded area.")
  val endSnap = search.second

  val edges = search.first.map { id ->
    if (id < graph.edgeCount) {
      val from = graph.edgeFrom[id]; val to = graph.edgeTo[id]
      RouteEdgeInfo(
        graph.names[graph.edgeName[id]], graph.highways[graph.edgeHighway[id]],
        listOf(graph.coords[from * 2], graph.coords[from * 2 + 1]),
        listOf(graph.coords[to * 2], graph.coords[to * 2 + 1]),
        graph.edgeMeters[id].toDouble(), graph.edgeSpeed[id].toInt(),
      )
    } else {
      virtual[id - graph.edgeCount].toEdgeInfo()
    }
  }
  if (edges.isEmpty()) throw IllegalStateException("You are already at this destination.")
  if (haversineMeters(startSnap.point, endSnap.point) < 5 && edges.all { it.meters < 5 }) throw IllegalStateException("You are already at this destination.")

  val coordinates = ArrayList<RouteCoordinate>(edges.size + 1)
  coordinates.add(edges[0].start)
  edges.forEach { coordinates.add(it.end) }

  data class Leg(var name: String, val highway: String, val startIndex: Int, var endIndex: Int, var endBearing: Double)
  val legs = ArrayList<Leg>()
  for (index in edges.indices) {
    val edge = edges[index]
    val last = legs.lastOrNull()
    if (last != null && last.name == edge.name && last.highway == edge.highway) {
      last.endIndex = index + 1
      last.endBearing = bearing(edge.start, edge.end)
    } else {
      legs.add(Leg(edge.name, edge.highway, index, index + 1, bearing(edge.start, edge.end)))
    }
  }
  data class Maneuver(val instruction: String, val coordinateIndex: Int)
  val maneuvers = ArrayList<Maneuver>()
  for (index in 0 until legs.size - 1) {
    val leg = legs[index]; val next = legs[index + 1]
    val previousEdge = edges[leg.endIndex - 1]
    val nextEdge = edges[next.startIndex]
    val turn = ((bearing(nextEdge.start, nextEdge.end) - leg.endBearing + 540) % 360) - 180
    val magnitude = kotlin.math.abs(turn)
    val sameRoad = leg.name.isNotEmpty() && next.name.isNotEmpty() && leg.name == next.name
    if (!sameRoad && next.name.isEmpty() && magnitude < 25) continue
    if (sameRoad && magnitude < 20) continue
    val direction = maneuver(bearing(previousEdge.start, previousEdge.end), bearing(nextEdge.start, nextEdge.end))
    val named = if (next.name.isNotEmpty()) " onto ${next.name}" else ""
    val instruction = if (magnitude < 20 && next.name.isNotEmpty()) "Continue on ${next.name}"
    else if (sameRoad) direction else "$direction$named"
    maneuvers.add(Maneuver(instruction, next.startIndex))
  }
  val steps = ArrayList<RouteStep>()
  steps.add(RouteStep("Head toward ${edges[0].name.ifBlank { "your destination" }}", 0.0, 0))
  maneuvers.forEach { steps.add(RouteStep(it.instruction, 0.0, it.coordinateIndex)) }
  for (index in 0 until steps.size - 1) {
    var segmentMeters = 0.0
    for (edgeIndex in steps[index].coordinateIndex until steps[index + 1].coordinateIndex) {
      segmentMeters += edges.getOrNull(edgeIndex)?.meters ?: 0.0
    }
    steps[index] = steps[index].copy(distance = segmentMeters)
  }
  steps.add(RouteStep("Arrive at your destination", 0.0, coordinates.size - 1))
  val distanceMeters = edges.sumOf { it.meters }
  val duration = edges.sumOf { it.meters / it.speed }
  return OfflineRoute(coordinates, distanceMeters, duration, steps)
}
