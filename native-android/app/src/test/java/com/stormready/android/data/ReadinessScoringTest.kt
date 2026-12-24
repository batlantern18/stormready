package com.stormready.android.data

import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class ReadinessScoringTest {
  private val now = 1_700_000_000_000L

  private fun completePlan(): Plan {
    return Plan(
      tasks = defaultTasks.map { it.copy(done = true) },
      people = 2,
      days = 7,
      inventory = mapOf("water" to InventoryLine(owned = true, quantity = 14)),
      zone = "Miami-Dade",
      zoneCheckedAt = now,
      goBags = listOf(
        GoBag(id = "bag1", name = "Go-bag", itemIds = listOf("i1", "i2"), packed = setOf("i1", "i2")),
      ),
      communication = CommunicationPlan(
        contacts = listOf(EmergencyContact(id = "c1", name = "Alex", phone = "555")),
        meetingLabel = "Community center",
        checkInWho = "Alex",
        backupContact = "Alex",
      ),
      medical = MedicalPlan(medications = listOf(Medication(id = "m1", name = "Aspirin"))),
      drills = listOf(DrillResult(id = "d1", type = "fire", completedAt = now, answers = emptyMap())),
      lastKitReview = now,
    )
  }

  private fun factor(summary: ReadinessSummary, id: String): ReadinessFactor =
    summary.factors.first { it.id == id }

  @Test
  fun completePlanScoresFull() {
    val summary = readinessSummary(completePlan(), now)
    assertEquals(100, summary.total)
    assertEquals("ready", summary.band)
    assertEquals("Your plan is complete and current. Keep it fresh.", summary.copy)
    assertTrue(summary.topGaps.isEmpty())
    assertEquals(8, summary.factors.size)
    assertEquals(1.0, factor(summary, "checklist").earned, 1e-9)
    assertEquals(1.0, factor(summary, "coverage").earned, 1e-9)
    assertEquals(1.0, factor(summary, "zone").earned, 1e-9)
    assertEquals(1.0, factor(summary, "bags").earned, 1e-9)
    assertEquals(1.0, factor(summary, "communication").earned, 1e-9)
    assertEquals(1.0, factor(summary, "medical").earned, 1e-9)
    assertEquals(1.0, factor(summary, "drills").earned, 1e-9)
    assertEquals(1.0, factor(summary, "review").earned, 1e-9)
  }

  @Test
  fun emptyPlanStartsAtStartingBandWithTopGaps() {
    val summary = readinessSummary(Plan(), now)
    assertEquals(4, summary.total)
    assertEquals("starting", summary.band)
    assertEquals(listOf("checklist", "coverage", "zone"), summary.topGaps.map { it.id })
  }

  @Test
  fun waterCoverageUsesPlanInventory() {
    val plan = Plan(
      tasks = listOf(PlanTask("water", "Set aside drinking water", "detail", done = true)),
      people = 2,
      days = 7,
      inventory = mapOf(
        "water" to InventoryLine(owned = true, quantity = 7),
      ),
    )
    val summary = readinessSummary(plan, now)
    assertEquals(0.5, factor(summary, "coverage").earned, 1e-9)
  }

  @Test
  fun expiryFactorPenalizesExpiredItems() {
    val plan = Plan(
      tasks = listOf(PlanTask("water", "Set aside drinking water", "detail", done = true)),
      people = 2,
      days = 7,
      inventory = mapOf(
        "water" to InventoryLine(owned = true, quantity = 14),
        "food" to InventoryLine(owned = true, quantity = 1, expiryDate = "2020-01-01"),
      ),
    )
    val summary = readinessSummary(plan, now)
    val expiry = factor(summary, "expiry")
    assertEquals(0.0, expiry.earned, 1e-9)
    assertTrue(expiry.reason.contains("expired"))
  }

  @Test
  fun expiryFactorHalfCreditsItemsExpiringSoon() {
    val plan = Plan(
      tasks = listOf(PlanTask("water", "Set aside drinking water", "detail", done = true)),
      people = 2,
      days = 7,
      inventory = mapOf(
        "food" to InventoryLine(owned = true, quantity = 1, expiryDate = java.time.LocalDate.now().plusDays(30).toString()),
      ),
    )
    val summary = readinessSummary(plan, now)
    val expiry = factor(summary, "expiry")
    assertEquals(0.5, expiry.earned, 1e-9)
    assertTrue(expiry.reason.contains("expire within 60 days"))
  }

  @Test
  fun staleZoneIsHalfCredited() {
    val plan = Plan(zone = "Miami-Dade", zoneCheckedAt = now - TimeUnit.DAYS.toMillis(100))
    val summary = readinessSummary(plan, now)
    val zone = factor(summary, "zone")
    assertEquals(0.5, zone.earned, 1e-9)
    assertTrue(zone.reason.contains("older than 90 days"))
  }

  @Test
  fun goBagPackingAveragesAcrossBags() {
    val plan = Plan(goBags = listOf(GoBag(id = "b1", name = "Bag", itemIds = listOf("i1", "i2"), packed = setOf("i1"))))
    val summary = readinessSummary(plan, now)
    assertEquals(0.5, factor(summary, "bags").earned, 1e-9)
    assertTrue(factor(summary, "bags").reason.contains("1 bag(s) average 50% packed"))
  }

  @Test
  fun communicationRequiresAllFourDetails() {
    val plan = Plan(communication = CommunicationPlan(contacts = listOf(EmergencyContact(id = "c1", name = "Alex", phone = "555"))))
    val summary = readinessSummary(plan, now)
    assertEquals(0.25, factor(summary, "communication").earned, 1e-9)
  }

  @Test
  fun medicalFactorOnlyWhenRecorded() {
    val plan = Plan(medical = MedicalPlan(medications = listOf(Medication(id = "m1", name = "Aspirin"))))
    val summary = readinessSummary(plan, now)
    assertEquals(1.0, factor(summary, "medical").earned, 1e-9)
  }

  @Test
  fun drillRecencyEarned() {
    val fresh = Plan(drills = listOf(DrillResult(id = "d1", type = "fire", completedAt = now, answers = emptyMap())))
    assertEquals(1.0, factor(readinessSummary(fresh, now), "drills").earned, 1e-9)

    val stale = Plan(drills = listOf(DrillResult(id = "d1", type = "fire", completedAt = now - TimeUnit.DAYS.toMillis(70), answers = emptyMap())))
    assertEquals(0.5, factor(readinessSummary(stale, now), "drills").earned, 1e-9)

    val none = Plan()
    assertEquals(0.0, factor(readinessSummary(none, now), "drills").earned, 1e-9)
  }

  @Test
  fun kitReviewRecencyEarned() {
    val recent = Plan(lastKitReview = now)
    assertEquals(1.0, factor(readinessSummary(recent, now), "review").earned, 1e-9)

    val old = Plan(lastKitReview = now - TimeUnit.DAYS.toMillis(400))
    assertEquals(0.5, factor(readinessSummary(old, now), "review").earned, 1e-9)

    val none = Plan()
    assertEquals(0.5, factor(readinessSummary(none, now), "review").earned, 1e-9)
  }
}
