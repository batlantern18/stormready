package com.stormready.android.data

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.junit.Test

class PlanTest {
  @Test
  fun planDefaults() {
    val plan = Plan()
    assertTrue(!plan.onboarded)
    assertEquals(2, plan.people)
    assertEquals(7, plan.days)
    assertEquals("US", plan.country)
    assertEquals("en", plan.locale)
    assertEquals(defaultTasks, plan.tasks)
    assertEquals(emptyMap(), plan.inventory)
    assertEquals(emptyList(), plan.goBags)
    assertEquals(emptyList(), plan.drills)
  }

  @Test
  fun defaultTasksContainSevenSteps() {
    assertEquals(7, defaultTasks.size)
    assertEquals(
      listOf("water", "food", "meds", "documents", "contacts", "pet", "ride"),
      defaultTasks.map { it.id },
    )
    assertFalse(defaultTasks.first { it.id == "water" }.done)
    assertTrue(defaultTasks.first { it.id == "pet" }.optional)
    assertTrue(defaultTasks.first { it.id == "ride" }.optional)
  }

  @Test
  fun planRoundTripsThroughJson() {
    val plan = Plan(
      onboarded = true,
      people = 4,
      days = 14,
      tasks = listOf(PlanTask("t1", "Task", "Detail", done = true)),
      inventory = mapOf("water" to InventoryLine(owned = true, quantity = 28)),
    )
    val json = Json { ignoreUnknownKeys = true }
    val encoded = json.encodeToString(plan)
    val decoded = assertNotNull(json.decodeFromString<Plan>(encoded))
    assertEquals(plan, decoded)
  }
}
