package com.stormready.android.data

import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Test

class PowerCalculatorTest {
  private fun device(
    id: String,
    watts: Double,
    dutyCycle: Double = 1.0,
    surgeWatts: Double? = null,
    priority: Int = 3,
  ) = PowerDevice(id, "Device $id", watts, dutyCycle, surgeWatts, priority)

  private fun batterySource(capacityWh: Double = 500.0, inverterWatts: Double? = null) = PowerSource(
    kind = "battery",
    capacityWh = capacityWh,
    inverterRatedWatts = inverterWatts,
  )

  @Test
  fun effectiveWattsAppliesDutyCycle() {
    assertEquals(40.0, PowerCalculator.effectiveWatts(device("a", 40.0))!!, 1e-9)
    assertEquals(5.0, PowerCalculator.effectiveWatts(device("b", 10.0, 0.5))!!, 1e-9)
  }

  @Test
  fun effectiveWattsRejectsInvalidDevices() {
    assertNull(PowerCalculator.effectiveWatts(device("zero", 0.0)))
    assertNull(PowerCalculator.effectiveWatts(device("badDuty", 10.0, 0.0)))
    assertNull(PowerCalculator.effectiveWatts(device("nan", Double.NaN)))
  }

  @Test
  fun totalLoadSumsEffectiveLoads() {
    assertNull(PowerCalculator.totalLoad(emptyList()))
    assertEquals(45.0, PowerCalculator.totalLoad(listOf(device("a", 40.0), device("b", 10.0, 0.5)))!!, 1e-9)
  }

  @Test
  fun totalLoadRejectsInvalidDevice() {
    assertNull(PowerCalculator.totalLoad(listOf(device("a", 40.0), device("bad", 0.0))))
  }

  @Test
  fun runtimeRangeForBatterySourceUsesUsableFractionsAndEfficiency() {
    val range = PowerCalculator.runtimeRange(batterySource(), 100.0)!!
    assertEquals(3.4, range.lowHours, 1e-9)
    assertEquals(4.14, range.highHours, 1e-9)
    assertNull(range.nominalHours)
  }

  @Test
  fun runtimeRangeRejectsInvalidLoad() {
    assertNull(PowerCalculator.runtimeRange(batterySource(), 0.0))
    assertNull(PowerCalculator.runtimeRange(batterySource(), Double.NaN))
  }

  @Test
  fun runtimeRangeForFuelSourceUsesFuelAndUncertainty() {
    val source = PowerSource(
      kind = "fuel",
      fuelLiters = 10.0,
      burnLitersPerHour = 2.0,
      uncertainty = 0.2,
    )
    val range = PowerCalculator.runtimeRange(source, 1.0)!!
    assertEquals(5.0, range.nominalHours!!, 1e-9)
    assertEquals(4.166666666666667, range.lowHours, 1e-6)
    assertEquals(6.25, range.highHours, 1e-9)
  }

  @Test
  fun runtimeRangeRejectsInvalidFuelSource() {
    assertNull(PowerCalculator.runtimeRange(PowerSource(kind = "fuel", fuelLiters = 10.0, burnLitersPerHour = 0.0), 1.0))
    assertNull(PowerCalculator.runtimeRange(PowerSource(kind = "fuel", fuelLiters = 10.0, burnLitersPerHour = 2.0, uncertainty = 1.0), 1.0))
    assertNull(PowerCalculator.runtimeRange(PowerSource(kind = "fuel", fuelLiters = Double.NaN, burnLitersPerHour = 2.0), 1.0))
  }

  @Test
  fun scenariosUsePriorityPrefixes() {
    val devices = listOf(device("a", 40.0, priority = 1), device("b", 10.0, priority = 2))
    val scenarios = PowerCalculator.scenarios(devices, batterySource())
    assertEquals(2, scenarios.size)
    assertEquals(1, scenarios[0].priority)
    assertEquals(listOf("Device a"), scenarios[0].deviceNames)
    assertEquals(40.0, scenarios[0].loadWatts, 1e-9)
    assertEquals(8.5, scenarios[0].range!!.lowHours, 1e-9)
    assertEquals(2, scenarios[1].priority)
    assertEquals(listOf("Device a", "Device b"), scenarios[1].deviceNames)
    assertEquals(50.0, scenarios[1].loadWatts, 1e-9)
  }

  @Test
  fun scenariosAreEmptyWhenTotalLoadIsInvalid() {
    val devices = listOf(device("a", 0.0))
    assertTrue(PowerCalculator.scenarios(devices, batterySource()).isEmpty())
  }

  @Test
  fun surgeWarningFlagsCombinedStartupSurge() {
    val source = PowerSource(kind = "battery", capacityWh = 1000.0, inverterRatedWatts = 50.0)
    val devices = listOf(device("a", 40.0), device("b", 40.0))
    val warning = PowerCalculator.surgeWarning(source, devices)!!
    assertTrue(warning.contains("80.0 W"))
    assertTrue(warning.contains("above the inverter rating of 50.0 W"))
  }

  @Test
  fun surgeWarningUsesPeakSurgeWhenProvided() {
    val source = PowerSource(kind = "battery", capacityWh = 1000.0, inverterRatedWatts = 50.0)
    val devices = listOf(device("a", 10.0, surgeWatts = 60.0))
    val warning = PowerCalculator.surgeWarning(source, devices)!!
    assertTrue(warning.contains("60.0 W"))
  }

  @Test
  fun surgeWarningIsSilentWhenWithinRatingOrNoInverter() {
    val source = PowerSource(kind = "battery", capacityWh = 1000.0, inverterRatedWatts = 50.0)
    assertNull(PowerCalculator.surgeWarning(source, listOf(device("a", 40.0))))
    assertNull(PowerCalculator.surgeWarning(PowerSource(kind = "battery", capacityWh = 1000.0), listOf(device("a", 40.0))))
  }

  @Test
  fun remainingRangeSubtractsElapsedHoursAndClampsAtZero() {
    val range = RuntimeRange(lowHours = 2.0, highHours = 4.0, nominalHours = 3.0)
    val remaining = PowerCalculator.remainingRange(range, 1.0)!!
    assertEquals(1.0, remaining.lowHours, 1e-9)
    assertEquals(3.0, remaining.highHours, 1e-9)
    assertEquals(2.0, remaining.nominalHours!!, 1e-9)
    val spent = PowerCalculator.remainingRange(range, 10.0)!!
    assertEquals(0.0, spent.lowHours, 1e-9)
    assertEquals(0.0, spent.highHours, 1e-9)
    assertNull(PowerCalculator.remainingRange(range, Double.NaN))
    assertNull(PowerCalculator.remainingRange(range, -1.0))
  }

  @Test
  fun formatRangeHandlesSingleAndRangeCases() {
    assertEquals("about 2.0 hours", PowerCalculator.formatRange(RuntimeRange(2.0, 2.0)))
    assertEquals("about 2.0 to 4.0 hours", PowerCalculator.formatRange(RuntimeRange(2.0, 4.0)))
  }

  @Test
  fun formatWattsFormatsWithOneDecimal() {
    assertEquals("80.0 W", PowerCalculator.formatWatts(80.0))
  }

  @Test
  fun catalogItemsConvertToPowerDevices() {
    val item = PowerCatalogItem(id = "led-lamp", name = "LED lamp", watts = 10.0, dutyCycle = 1.0, priority = 4)
    val device = PowerCalculator.fromCatalog(item)
    assertEquals("LED lamp", device.name)
    assertEquals(10.0, device.watts, 1e-9)
    assertEquals(4, device.priority)
    assertEquals("led-lamp", device.catalogId)
    assertTrue(device.id.startsWith("device-"))
  }

  @Test
  fun demoPlanHasExpectedShape() {
    val plan = PowerCalculator.demoPlan()
    assertEquals("demo", plan.id)
    assertEquals("Demo: small backup battery", plan.name)
    assertEquals(2, plan.devices.size)
    assertEquals("battery", plan.source.kind)
    assertEquals(500.0, plan.source.capacityWh, 1e-9)
  }
}
