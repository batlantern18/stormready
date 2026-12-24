package com.stormready.android.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.stormready.android.data.Plan
import com.stormready.android.data.PlanRepository
import com.stormready.android.data.PlanTask
import com.stormready.android.data.GoBag
import com.stormready.android.data.Medication
import com.stormready.android.data.MedicalDevice
import com.stormready.android.data.MedicalContact
import com.stormready.android.data.MedicalPlan
import com.stormready.android.data.EmergencyContact
import com.stormready.android.data.CommunicationPlan
import com.stormready.android.data.DrillResult
import com.stormready.android.data.InventoryLine
import com.stormready.android.data.AlertSnapshot
import com.stormready.android.data.SavedMapArea
import com.stormready.android.data.PowerPlannerState
import com.stormready.android.data.BackupPowerPlan
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class StormReadyUiState(val plan: Plan = Plan(), val loading: Boolean = true)

class StormReadyViewModel(private val repository: PlanRepository) : ViewModel() {
  private val mutableState = MutableStateFlow(StormReadyUiState())
  val state = mutableState.asStateFlow()
  private val writes = Channel<Unit>(Channel.CONFLATED)

  init {
    viewModelScope.launch {
      val restored = runCatching { repository.plan.first() }.getOrElse { Plan() }
      mutableState.value = StormReadyUiState(restored, loading = false)
    }
    viewModelScope.launch {
      for (ignored in writes) {
        delay(180)
        if (!mutableState.value.loading) runCatching { repository.save(mutableState.value.plan) }
      }
    }
  }

  private fun change(transform: (Plan) -> Plan) {
    mutableState.update { old -> old.copy(plan = transform(old.plan)) }
    writes.trySend(Unit)
  }

  fun completeOnboarding(people: Int, days: Int) = change {
    it.copy(onboarded = true, people = people.coerceIn(1, 20), days = days.coerceIn(1, 30))
  }

  fun completeOnboarding() = change { it.copy(onboarded = true) }

  fun setHousehold(
    people: Int? = null,
    days: Int? = null,
    infants: Int? = null,
    pets: Boolean? = null,
    petCount: Int? = null,
    hasVehicle: Boolean? = null,
    medicalNeeds: Boolean? = null,
    accessibilityNeeds: Boolean? = null,
    county: String? = null,
    state: String? = null,
  ) = change { plan ->
    val nextPets = pets ?: plan.pets
    plan.copy(
      people = people?.coerceIn(1, 20) ?: plan.people,
      days = days?.coerceIn(1, 30) ?: plan.days,
      infants = infants?.coerceIn(0, 20) ?: plan.infants,
      pets = nextPets,
      petCount = when {
        !nextPets -> 0
        petCount != null -> petCount.coerceIn(1, 20)
        pets == true && plan.petCount == 0 -> 1
        else -> plan.petCount
      },
      hasVehicle = hasVehicle ?: plan.hasVehicle,
      medicalNeeds = medicalNeeds ?: plan.medicalNeeds,
      accessibilityNeeds = accessibilityNeeds ?: plan.accessibilityNeeds,
      county = county?.take(80) ?: plan.county,
      state = state?.take(80) ?: plan.state,
    )
  }

  fun setLocale(locale: String) = change { it.copy(locale = if (locale == "es") "es" else "en") }
  fun setDarkTheme(enabled: Boolean) = change { it.copy(darkTheme = enabled) }
  fun setRemindersEnabled(enabled: Boolean) = change { it.copy(remindersEnabled = enabled) }
  fun setRefillRemindersEnabled(enabled: Boolean) = change { it.copy(refillRemindersEnabled = enabled) }
  fun replacePlan(plan: Plan) = change { current ->
    // Downloaded map files are private to the exporting install and are not
    // embedded in plan files or QR frames.
    plan.copy(
      onboarded = true,
      mapArea = null,
      darkTheme = current.darkTheme,
      remindersEnabled = current.remindersEnabled,
      refillRemindersEnabled = current.refillRemindersEnabled,
    )
  }
  fun clearPlan() = change { Plan() }

  fun toggleTask(id: String) = change {
    it.copy(tasks = it.tasks.map { task -> if (task.id == id) task.copy(done = !task.done) else task })
  }

  fun setZone(value: String) = change { plan -> plan.copy(zone = value.take(80), zoneCounty = "", zoneStatus = "", zoneSource = if (value.isBlank()) "none" else "manual", zoneCheckedAt = if (value.isBlank()) 0L else System.currentTimeMillis(), zoneNotes = "", zoneSourceUrl = "") }
  fun setFloridaZone(zone: String, county: String, status: String) = change { plan -> plan.copy(zone = zone.take(80), zoneCounty = county.take(120), zoneStatus = status.take(120), zoneSource = "florida", zoneCheckedAt = System.currentTimeMillis(), zoneSourceUrl = "https://www.floridadisaster.org/knowyourzone/") }
  fun setZoneVerification(zone: String, county: String, status: String, source: String, sourceUrl: String, notes: String = "") = change { plan ->
    plan.copy(
      zone = zone.take(80), zoneCounty = county.take(120), zoneStatus = status.take(120),
      zoneSource = source.take(80), zoneSourceUrl = sourceUrl.take(400), zoneNotes = notes.take(600),
      zoneCheckedAt = if (zone.isBlank()) 0L else System.currentTimeMillis(),
    )
  }
  fun setZoneNotes(notes: String) = change { it.copy(zoneNotes = notes.take(600)) }
  fun setCountry(country: String) = change { it.copy(country = if (country == "MX") "MX" else "US") }
  fun setState(state: String) = change { it.copy(state = state.take(80)) }
  fun setDestination(address: String, label: String = "", latitude: Double? = null, longitude: Double? = null) = change {
    it.copy(destinationAddress = address.take(300), destinationLabel = label.take(120), destinationLatitude = latitude, destinationLongitude = longitude)
  }
  fun setHomeAddress(address: String) = change { plan ->
    val value = address.take(300)
    plan.copy(
      homeAddress = value,
      homeLatitude = null,
      homeLongitude = null,
      homeLocationSource = if (value.isBlank()) "none" else "manual",
      homeLocationCheckedAt = 0L,
    )
  }
  fun saveHomeLocation(address: String, latitude: Double?, longitude: Double?, source: String) = change { plan ->
    val hasCoords = latitude != null && longitude != null
    plan.copy(
      homeAddress = address.take(300),
      homeLatitude = latitude,
      homeLongitude = longitude,
      homeLocationSource = if (hasCoords) source else if (address.isBlank()) "none" else "manual",
      homeLocationCheckedAt = if (hasCoords) System.currentTimeMillis() else 0L,
    )
  }
  fun saveMapArea(area: SavedMapArea?) = change { it.copy(mapArea = area) }
  fun updateMapArea(transform: (SavedMapArea) -> SavedMapArea) = change { plan ->
    plan.copy(mapArea = plan.mapArea?.let(transform))
  }
  fun saveAlertSnapshot(snapshot: AlertSnapshot) = change { it.copy(alertSnapshot = snapshot) }

  fun savePowerPlan(plan: BackupPowerPlan) = change { current ->
    val now = System.currentTimeMillis()
    val stored = if (plan.createdAt == 0L) plan.copy(createdAt = now) else plan
    val updated = stored.copy(updatedAt = now)
    val plans = if (current.powerPlanner.plans.any { it.id == updated.id }) {
      current.powerPlanner.plans.map { if (it.id == updated.id) updated else it }
    } else current.powerPlanner.plans + updated
    current.copy(powerPlanner = PowerPlannerState(plans))
  }

  fun removePowerPlan(id: String) = change { current ->
    current.copy(powerPlanner = PowerPlannerState(current.powerPlanner.plans.filterNot { it.id == id }))
  }

  fun setOutageStartedAt(planId: String, startedAt: Long?) = change { current ->
    current.copy(powerPlanner = PowerPlannerState(current.powerPlanner.plans.map { plan ->
      if (plan.id == planId) plan.copy(outageStartedAt = startedAt, updatedAt = System.currentTimeMillis()) else plan
    }))
  }

  fun setInventory(id: String, owned: Boolean? = null, quantity: Int? = null, purchased: String? = null, expiry: String? = null, note: String? = null) = change {
    val line = it.inventory[id] ?: InventoryLine()
    it.copy(inventory = it.inventory + (id to line.copy(
      owned = owned ?: line.owned,
      quantity = quantity?.coerceIn(0, 100_000) ?: line.quantity,
      purchasedDate = purchased?.take(10) ?: line.purchasedDate,
      expiryDate = expiry?.take(10) ?: line.expiryDate,
      note = note?.take(300) ?: line.note,
    )))
  }

  fun markKitReviewed() = change { it.copy(lastKitReview = System.currentTimeMillis()) }

  fun addBag(template: String) = change { plan ->
    val number = plan.goBags.count { it.template == template } + 1
    val label = when (template) {
      "vehicle" -> "Vehicle kit"
      "work" -> "Work bag"
      "kids" -> "Kids’ bag"
      "home" -> "Home shelter kit"
      "custom" -> "Custom bag"
      else -> "Personal go-bag"
    }
    val items = when (template) {
      "vehicle" -> listOf("water", "first-aid", "flashlights", "batteries", "power-banks", "cash", "blankets")
      "work" -> listOf("water", "food", "masks", "flashlights", "power-banks", "cash", "medication")
      "kids" -> listOf("water", "food", "masks", "blankets", "flashlights")
      "home" -> listOf("water", "food", "radio", "batteries", "first-aid", "hygiene", "flashlights")
      "custom" -> emptyList()
      else -> listOf("water", "food", "medication", "first-aid", "flashlights", "power-banks", "cash", "documents", "contacts")
    }
    plan.copy(goBags = plan.goBags + GoBag("bag-${UUID.randomUUID()}", if (number == 1) label else "$label $number", template = template, itemIds = items))
  }

  fun renameBag(bagId: String, name: String) = change { plan ->
    plan.copy(goBags = plan.goBags.map { bag -> if (bag.id == bagId) bag.copy(name = name.take(80)) else bag })
  }

  fun updateBag(bagId: String, name: String? = null, owner: String? = null, location: String? = null) = change { plan ->
    plan.copy(goBags = plan.goBags.map { bag ->
      if (bag.id != bagId) bag else bag.copy(
        name = name?.take(80) ?: bag.name,
        owner = owner?.take(120) ?: bag.owner,
        location = location?.take(180) ?: bag.location,
      )
    })
  }

  fun setBagItem(bagId: String, itemId: String, included: Boolean) = change { plan ->
    plan.copy(goBags = plan.goBags.map { bag ->
      if (bag.id != bagId) bag else bag.copy(
        itemIds = if (included) (bag.itemIds + itemId).distinct() else bag.itemIds - itemId,
        packed = if (included) bag.packed else bag.packed - itemId,
      )
    })
  }

  fun setBagPacked(bagId: String, itemId: String, packed: Boolean) = change { plan ->
    plan.copy(goBags = plan.goBags.map { bag ->
      if (bag.id != bagId) bag else bag.copy(packed = if (packed) bag.packed + itemId else bag.packed - itemId)
    })
  }

  fun removeBag(bagId: String) = change { it.copy(goBags = it.goBags.filterNot { bag -> bag.id == bagId }) }

  fun saveMedication(value: Medication) = change { plan ->
    val current = plan.medical.medications
    val next = if (current.any { it.id == value.id }) current.map { if (it.id == value.id) value else it } else current + value
    plan.copy(medical = plan.medical.copy(medications = next))
  }

  fun removeMedication(id: String) = change { plan -> plan.copy(medical = plan.medical.copy(medications = plan.medical.medications.filterNot { it.id == id })) }

  fun saveDevice(value: MedicalDevice) = change { plan ->
    val current = plan.medical.devices
    val next = if (current.any { it.id == value.id }) current.map { if (it.id == value.id) value else it } else current + value
    plan.copy(medical = plan.medical.copy(devices = next))
  }

  fun removeDevice(id: String) = change { plan -> plan.copy(medical = plan.medical.copy(devices = plan.medical.devices.filterNot { it.id == id })) }

  fun updateMedical(update: (MedicalPlan) -> MedicalPlan) = change { it.copy(medical = update(it.medical)) }
  fun saveMedicalContact(value: MedicalContact) = change { plan ->
    val current = plan.medical.contacts
    val next = if (current.any { it.id == value.id }) current.map { if (it.id == value.id) value else it } else current + value
    plan.copy(medical = plan.medical.copy(contacts = next))
  }
  fun removeMedicalContact(id: String) = change { plan -> plan.copy(medical = plan.medical.copy(contacts = plan.medical.contacts.filterNot { it.id == id })) }

  fun updateCommunication(update: (CommunicationPlan) -> CommunicationPlan) = change { it.copy(communication = update(it.communication)) }
  fun saveEmergencyContact(value: EmergencyContact) = change { plan ->
    val current = plan.communication.contacts
    val next = if (current.any { it.id == value.id }) current.map { if (it.id == value.id) value else it } else current + value
    plan.copy(communication = plan.communication.copy(contacts = next))
  }
  fun removeEmergencyContact(id: String) = change { plan -> plan.copy(communication = plan.communication.copy(contacts = plan.communication.contacts.filterNot { it.id == id })) }

  fun completeDrill(type: String, answers: Map<String, String>) = change { plan ->
    val result = DrillResult("drill-${UUID.randomUUID()}", type, System.currentTimeMillis(), answers)
    plan.copy(drills = (listOf(result) + plan.drills).take(100))
  }

  fun addSuggestedTask(task: PlanTask) = change { plan ->
    if (plan.tasks.any { it.id == task.id }) plan else plan.copy(tasks = plan.tasks + task)
  }

  companion object {
    fun factory(context: Context) = object : ViewModelProvider.Factory {
      @Suppress("UNCHECKED_CAST")
      override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return StormReadyViewModel(PlanRepository(context.applicationContext)) as T
      }
    }
  }
}
