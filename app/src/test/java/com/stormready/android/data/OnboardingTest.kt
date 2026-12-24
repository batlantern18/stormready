package com.stormready.android.data

import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Test

class OnboardingTest {
  @Test
  fun manualZoneValidationMatchesExpoRules() {
    assertFalse(validateManualZone("", "", "", "").valid)
    assertFalse(validateManualZone("A".repeat(41), "", "", "").valid)
    assertFalse(validateManualZone("A", "C".repeat(81), "", "").valid)
    assertFalse(validateManualZone("A", "", "N".repeat(501), "").valid)
    assertFalse(validateManualZone("A", "", "", "not-a-url").valid)

    val valid = validateManualZone(" Zone C ", " Harris County ", " note ", "https://example.org/zone")
    assertTrue(valid.valid)
    assertEquals("Zone C", valid.value)
    assertEquals("Harris County", valid.county)
    assertEquals("note", valid.notes)
    assertEquals("https://example.org/zone", valid.sourceUrl)
  }

  @Test
  fun kitCountAndWaterFollowHousehold() {
    val plan = Plan(people = 3, days = 10)
    assertEquals(13, onboardingKitLineCount(plan))
    assertEquals(30, onboardingWaterGallons(plan))
    val full = plan.copy(infants = 1, medicalNeeds = true, pets = true, petCount = 2, accessibilityNeeds = true)
    assertEquals(17, onboardingKitLineCount(full))
  }

  @Test
  fun zoneSummaryMarksMissingAndStaleZones() {
    val empty = onboardingZoneSummary(Plan(zone = "", zoneSource = "none"), now = 0L)
    assertEquals("No zone recorded", empty.label)
    assertEquals("Not recorded", empty.provenance)
    assertNull(empty.warning)

    val now = 100L * 24 * 60 * 60 * 1000
    val stale = onboardingZoneSummary(Plan(zone = "Zone A", zoneSource = "manual", zoneCheckedAt = 0L), now = now)
    assertEquals("Zone A", stale.label)
    assertEquals("Entered by you", stale.provenance)
    val old = onboardingZoneSummary(Plan(zone = "B", zoneSource = "manual", zoneCheckedAt = 1L), now = now)
    assertEquals("Zone B", old.label)
    assertNotNull(old.warning)
  }

  @Test
  fun homeLocationRequiresAddressOrCoordinates() {
    val empty = Plan()
    assertFalse(empty.hasHomeLocation())
    assertFalse(empty.hasHomeCoordinates())
    val typed = empty.copy(homeAddress = "123 Main St", homeLocationSource = "manual")
    assertTrue(typed.hasHomeLocation())
    assertFalse(typed.hasHomeCoordinates())
    val checked = trimmed(typed.copy(homeLatitude = 27.95, homeLongitude = -82.46))
    assertTrue(checked.hasHomeLocation())
    assertTrue(checked.hasHomeCoordinates())
  }

  private fun trimmed(plan: Plan) = plan

  @Test
  fun visibleTasksHideOptionalTasksForHousehold() {
    val noPets = onboardingVisibleTasks(Plan(pets = false, hasVehicle = true))
    assertTrue(noPets.none { it.id == "pet" || it.id == "ride" })
    val petsNoVehicle = onboardingVisibleTasks(Plan(pets = true, hasVehicle = false))
    assertTrue(petsNoVehicle.any { it.id == "pet" })
    assertTrue(petsNoVehicle.any { it.id == "ride" })
  }
}
