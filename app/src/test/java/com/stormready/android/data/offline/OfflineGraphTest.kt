package com.stormready.android.data.offline

import kotlin.test.assertEquals
import org.junit.Test

class OfflineGraphTest {
  private fun lineNetwork() = OfflineRoadNetwork(
    bounds = listOf(0.0, 0.0, 0.01, 0.01),
    roads = listOf(
      RoadWay(
        id = "r1",
        name = "Main St",
        highway = "residential",
        coordinates = listOf(listOf(0.0, 0.0), listOf(0.0, 0.01)),
      ),
    ),
  )

  @Test
  fun nodeHeapPopsLowestPriorityFirst() {
    val heap = NodeHeap(4)
    heap.push(1, 5.0)
    heap.push(2, 1.0)
    heap.push(3, 3.0)
    assertEquals(2, heap.pop())
    assertEquals(3, heap.pop())
    assertEquals(1, heap.pop())
    assertEquals(0, heap.size)
  }

  @Test
  fun routingGraphIndexesBidirectionalRoad() {
    val graph = prepareRoutingGraph(lineNetwork())
    assertEquals(2, graph.nodeCount)
    assertEquals(2, graph.edgeCount)
  }

  @Test
  fun routingGraphKeyIsStableForEqualNetworks() {
    val network = lineNetwork()
    assertEquals(routingGraphKey(network), routingGraphKey(network))
  }
}
