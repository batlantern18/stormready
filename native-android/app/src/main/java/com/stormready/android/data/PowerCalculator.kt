package com.stormready.android.data

import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.round

data class PowerCatalogItem(
  val id: String,
  val name: String,
  val watts: Double,
  val dutyCycle: Double = 1.0,
  val priority: Int = 3,
  val surgeWatts: Double? = null,
)

data class RuntimeRange(val lowHours: Double, val highHours: Double, val nominalHours: Double? = null)

data class PowerScenario(
  val priority: Int,
  val deviceNames: List<String>,
  val loadWatts: Double,
  val range: RuntimeRange,
)

object PowerCalculator {
  val CATALOG = listOf(
    PowerCatalogItem("cpap-no-humidifier", "CPAP machine (no humidifier)", 40.0, 1.0, 1),
    PowerCatalogItem("cpap-heated-humidifier", "CPAP machine (heated humidifier)", 80.0, 1.0, 2),
    PowerCatalogItem("stationary-oxygen-concentrator", "Stationary oxygen concentrator", 400.0, 1.0, 1),
    PowerCatalogItem("portable-oxygen-concentrator", "Portable oxygen concentrator", 60.0, 1.0, 1),
    PowerCatalogItem("nebulizer-compressor", "Nebulizer compressor", 80.0, 0.1, 2),
    PowerCatalogItem("phone-charger", "Phone charger", 10.0, 0.5, 3),
    PowerCatalogItem("led-lamp", "LED lamp", 10.0, 1.0, 4),
    PowerCatalogItem("small-refrigerator", "Small refrigerator", 120.0, 0.4, 3),
    PowerCatalogItem("fan", "Fan", 40.0, 1.0, 4),
  )

  fun fromCatalog(item: PowerCatalogItem): PowerDevice = PowerDevice(
    id = "device-${UUID.randomUUID()}",
    name = item.name,
    watts = item.watts,
    dutyCycle = item.dutyCycle,
    surgeWatts = item.surgeWatts,
    priority = item.priority,
    catalogId = item.id,
  )

  fun demoPlan(): BackupPowerPlan {
    val now = System.currentTimeMillis()
    return BackupPowerPlan(
      id = "demo",
      name = "Demo: small backup battery",
      devices = listOf(
        PowerDevice("demo-phone", "Phone charger", 10.0, 0.5, priority = 2, userEntered = true, catalogId = "phone-charger"),
        PowerDevice("demo-lamp", "LED lamp", 10.0, 1.0, priority = 3, userEntered = true, catalogId = "led-lamp"),
      ),
      source = PowerSource(kind = "battery", capacityWh = 500.0),
      createdAt = now,
      updatedAt = now,
    )
  }

  fun effectiveWatts(device: PowerDevice): Double? {
    if (!device.watts.isFinite() || device.watts <= 0 || !device.dutyCycle.isFinite() || device.dutyCycle <= 0) return null
    val load = device.watts * device.dutyCycle
    return if (load.isFinite() && load > 0) load else null
  }

  fun totalLoad(devices: List<PowerDevice>): Double? {
    if (devices.isEmpty()) return null
    var total = 0.0
    for (device in devices) {
      val load = effectiveWatts(device) ?: return null
      total += load
    }
    return if (total.isFinite() && total > 0) total else null
  }

  fun runtimeRange(source: PowerSource, loadWatts: Double): RuntimeRange? {
    if (!loadWatts.isFinite() || loadWatts <= 0) return null
    return if (source.kind == "battery") {
      val low = source.capacityWh * source.usableFractionLow * source.efficiencyLow / loadWatts
      val high = source.capacityWh * source.usableFractionHigh * source.efficiencyHigh / loadWatts
      if (!low.isFinite() || !high.isFinite() || low < 0 || high < low) null else RuntimeRange(low, high)
    } else {
      if (!source.fuelLiters.isFinite() || source.fuelLiters < 0 || !source.burnLitersPerHour.isFinite() || source.burnLitersPerHour <= 0 || source.uncertainty < 0 || source.uncertainty >= 1) return null
      val nominal = source.fuelLiters / source.burnLitersPerHour
      val low = source.fuelLiters / (source.burnLitersPerHour * (1 + source.uncertainty))
      val high = source.fuelLiters / (source.burnLitersPerHour * (1 - source.uncertainty))
      if (!nominal.isFinite() || !low.isFinite() || !high.isFinite() || high < low) null else RuntimeRange(low, high, nominal)
    }
  }

  fun scenarios(devices: List<PowerDevice>, source: PowerSource): List<PowerScenario> {
    val load = totalLoad(devices) ?: return emptyList()
    val result = ArrayList<PowerScenario>()
    for (priority in 1..5) {
      if (devices.none { it.priority == priority }) continue
      val subset = devices.filter { it.priority <= priority }
      val subsetLoad = totalLoad(subset) ?: continue
      val range = runtimeRange(source, subsetLoad) ?: continue
      result.add(PowerScenario(priority, subset.map { it.name }, subsetLoad, range))
    }
    if (result.isEmpty()) runtimeRange(source, load)?.let { result.add(PowerScenario(1, devices.map { it.name }, load, it)) }
    return result
  }

  /** Returns a warning string when combined startup surge exceeds the inverter rating. */
  fun surgeWarning(source: PowerSource, devices: List<PowerDevice>): String? {
    if (source.kind != "battery" || source.inverterRatedWatts == null) return null
    var surge = 0.0
    for (device in devices) {
      val watts = effectiveWatts(device) ?: return null
      val peak = device.surgeWatts?.takeIf { it.isFinite() && it > 0 } ?: device.watts
      surge += maxOf(watts, peak)
    }
    return if (surge.isFinite() && surge > source.inverterRatedWatts!!) {
      "Combined device startup surge is ${formatWatts(surge)}, above the inverter rating of ${formatWatts(source.inverterRatedWatts!!)}."
    } else null
  }

  fun remainingRange(range: RuntimeRange, elapsedHours: Double): RuntimeRange? {
    if (!elapsedHours.isFinite() || elapsedHours < 0) return null
    return RuntimeRange(
      lowHours = maxOf(0.0, range.lowHours - elapsedHours),
      highHours = maxOf(0.0, range.highHours - elapsedHours),
      nominalHours = range.nominalHours?.let { maxOf(0.0, it - elapsedHours) },
    )
  }

  fun formatRange(range: RuntimeRange): String {
    val low = round(range.lowHours * 10 + 2.0.pow(-52)) / 10
    val high = round(range.highHours * 10 + 2.0.pow(-52)) / 10
    return if (abs(range.highHours - range.lowHours) < 0.1) "about ${"%.1f".format(Locale.US, low)} hours"
    else "about ${"%.1f".format(Locale.US, low)} to ${"%.1f".format(Locale.US, high)} hours"
  }

  fun formatWatts(watts: Double): String = "${"%.1f".format(Locale.US, watts)} W"
}
