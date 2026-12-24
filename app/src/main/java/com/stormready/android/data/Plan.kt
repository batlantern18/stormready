package com.stormready.android.data

import kotlinx.serialization.Serializable

@Serializable
data class Plan(
  val onboarded: Boolean = false,
  val people: Int = 2,
  val days: Int = 7,
  val infants: Int = 0,
  val pets: Boolean = false,
  val petCount: Int = 0,
  val hasVehicle: Boolean = true,
  val medicalNeeds: Boolean = false,
  val accessibilityNeeds: Boolean = false,
  val county: String = "",
  val country: String = "US",
  val state: String = "",
  val locale: String = "en",
  val zone: String = "",
  val zoneCounty: String = "",
  val zoneStatus: String = "",
  val zoneSource: String = "none",
  val zoneCheckedAt: Long = 0L,
  val zoneNotes: String = "",
  val zoneSourceUrl: String = "",
  val destinationAddress: String = "",
  val destinationLabel: String = "",
  val destinationLatitude: Double? = null,
  val destinationLongitude: Double? = null,
  // Single home location shared by onboarding, Home, zone lookup, alerts, and maps.
  val homeAddress: String = "",
  val homeLatitude: Double? = null,
  val homeLongitude: Double? = null,
  val homeLocationSource: String = "none",
  val homeLocationCheckedAt: Long = 0L,
  val mapArea: SavedMapArea? = null,
  val powerPlanner: PowerPlannerState = PowerPlannerState(),
  val tasks: List<PlanTask> = defaultTasks,
  val inventory: Map<String, InventoryLine> = emptyMap(),
  val lastKitReview: Long = 0L,
  val goBags: List<GoBag> = emptyList(),
  val medical: MedicalPlan = MedicalPlan(),
  val communication: CommunicationPlan = CommunicationPlan(),
  val drills: List<DrillResult> = emptyList(),
  val darkTheme: Boolean = false,
  val remindersEnabled: Boolean = false,
  val refillRemindersEnabled: Boolean = false,
  val alertSnapshot: AlertSnapshot? = null,
  val updatedAt: Long = 0L,
)

@Serializable
data class PlanTask(
  val id: String,
  val title: String,
  val detail: String,
  val done: Boolean = false,
  val optional: Boolean = false,
)

@Serializable
data class InventoryLine(
  val owned: Boolean = false,
  val quantity: Int = 0,
  val purchasedDate: String = "",
  val expiryDate: String = "",
  val note: String = "",
)

@Serializable
data class GoBag(
  val id: String,
  val name: String,
  val owner: String = "",
  val location: String = "",
  val template: String = "personal",
  val itemIds: List<String> = emptyList(),
  val packed: Set<String> = emptySet(),
)

@Serializable
data class Medication(
  val id: String,
  val name: String,
  val dose: String = "",
  val schedule: String = "",
  val days: Int = 7,
  val refrigerated: Boolean = false,
  val refillDate: String = "",
  val pharmacy: String = "",
  val notes: String = "",
)

@Serializable
data class MedicalDevice(
  val id: String,
  val name: String,
  val power: String = "battery",
  val backupHours: Int = 0,
  val refrigerated: Boolean = false,
)

@Serializable
data class MedicalContact(val id: String, val name: String, val role: String = "", val phone: String = "")

@Serializable
data class MedicalPlan(
  val medications: List<Medication> = emptyList(),
  val devices: List<MedicalDevice> = emptyList(),
  val contacts: List<MedicalContact> = emptyList(),
  val allergies: String = "",
  val notes: String = "",
)

@Serializable
data class EmergencyContact(
  val id: String,
  val name: String,
  val phone: String = "",
  val relationship: String = "",
  val distance: String = "",
)

@Serializable
data class CommunicationPlan(
  val contacts: List<EmergencyContact> = emptyList(),
  val meetingLabel: String = "",
  val meetingAddress: String = "",
  val meetingNote: String = "",
  val checkInWho: String = "",
  val checkInHours: Int = 24,
  val checkInMethod: String = "",
  val checkInFallback: String = "",
  val backupContact: String = "",
  val backupMethod: String = "",
  val backupNote: String = "",
)

@Serializable
data class DrillResult(
  val id: String,
  val type: String,
  val completedAt: Long,
  val answers: Map<String, String>,
)

val defaultTasks = listOf(
  PlanTask("water", "Set aside drinking water", "Use local emergency guidance to decide how much water to store."),
  PlanTask("food", "Build a shelf-stable food supply", "Include a manual can opener and food your household can eat."),
  PlanTask("meds", "Gather prescriptions and essentials", "Follow your clinician’s instructions for medicines and equipment."),
  PlanTask("documents", "Protect important documents", "Keep copies in a waterproof pouch or secure digital location."),
  PlanTask("contacts", "Choose an out-of-area contact", "Share the contact and meeting place with everyone."),
  PlanTask("pet", "Prepare your pet’s go-bag", "Food, leash, carrier, identification and records.", optional = true),
  PlanTask("ride", "Confirm a backup ride", "Agree on who can help and how you will reach them.", optional = true),
)

@Serializable
data class PlanTransferEnvelope(
  val format: String,
  val version: Int,
  val exportedAt: String,
  val plan: Plan,
)

@Serializable
data class SavedMapArea(
  val label: String,
  val latitude: Double,
  val longitude: Double,
  val county: String = "",
  val region: String = "",
  val countryCode: String = "US",
  val roadsPath: String? = null,
  val destinationsPath: String? = null,
  val lightTileRegionIds: List<Long> = emptyList(),
  val darkTileRegionIds: List<Long> = emptyList(),
  val savedAt: Long = 0L,
  val partialRoads: Boolean = false,
  val missingRoadSections: Int = 0,
  val partialDestinations: Boolean = false,
  val missingDestinationSections: Int = 0,
  val shelters: List<Shelter> = emptyList(),
  val shelterCheckedAt: Long = 0L,
)

@Serializable
data class PowerPlannerState(
  val plans: List<BackupPowerPlan> = emptyList(),
)

@Serializable
data class BackupPowerPlan(
  val id: String,
  val name: String,
  val devices: List<PowerDevice> = emptyList(),
  val source: PowerSource = PowerSource(),
  val outageStartedAt: Long? = null,
  val createdAt: Long = 0L,
  val updatedAt: Long = 0L,
)

@Serializable
data class PowerDevice(
  val id: String,
  val name: String,
  val watts: Double,
  val dutyCycle: Double = 1.0,
  val surgeWatts: Double? = null,
  val priority: Int = 3,
  val notes: String = "",
  val userEntered: Boolean = false,
  val catalogId: String = "",
)

@Serializable
data class PowerSource(
  val kind: String = "battery",
  val capacityWh: Double = 0.0,
  val inverterRatedWatts: Double? = null,
  val usableFractionLow: Double = 0.8,
  val usableFractionHigh: Double = 0.9,
  val efficiencyLow: Double = 0.85,
  val efficiencyHigh: Double = 0.92,
  val fuelLiters: Double = 0.0,
  val burnLitersPerHour: Double = 0.0,
  val uncertainty: Double = 0.15,
  val ratedWatts: Double? = null,
)

@Serializable
data class AlertSnapshot(
  val alerts: List<WeatherAlert> = emptyList(),
  val latitude: Double,
  val longitude: Double,
  val checkedAt: Long,
  val countryCode: String,
)

@Serializable
data class WeatherAlert(
  val id: String,
  val event: String,
  val headline: String = "",
  val severity: String = "",
  val urgency: String = "",
  val area: String = "",
  val ends: String = "",
  val sender: String = "",
  val description: String = "",
  val instruction: String = "",
)
