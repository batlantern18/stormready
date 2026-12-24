package com.stormready.android.data

/** Pure helpers that mirror the Expo onboarding rules. */

/** True when the user has saved an address or checked coordinates for home. */
fun Plan.hasHomeLocation(): Boolean = homeAddress.isNotBlank() || (homeLatitude != null && homeLongitude != null)

/** True when the saved home location has coordinates from a check or device fix. */
fun Plan.hasHomeCoordinates(): Boolean = homeLatitude != null && homeLongitude != null

data class ZoneValidationResult(
  val valid: Boolean,
  val errors: Map<String, String> = emptyMap(),
  val value: String = "",
  val county: String = "",
  val notes: String = "",
  val sourceUrl: String = "",
)

private val httpUrlPattern = Regex("^https?://\\S+$", RegexOption.IGNORE_CASE)

fun validateManualZone(
  value: String,
  county: String,
  notes: String,
  sourceUrl: String,
  s: Strings = Strings("en"),
): ZoneValidationResult {
  val errors = mutableMapOf<String, String>()
  val trimmedValue = value.trim()
  val trimmedCounty = county.trim()
  val trimmedNotes = notes.trim()
  val trimmedUrl = sourceUrl.trim()
  if (trimmedValue.isEmpty()) errors["value"] = s.t("Enter the zone or evacuation area from your local authority.", "Ingresa la zona o área de evacuación de tu autoridad local.")
  if (trimmedValue.length > 40) errors["value"] = s.t("Keep the zone name under 40 characters.", "Mantén el nombre de la zona en menos de 40 caracteres.")
  if (trimmedCounty.length > 80) errors["county"] = s.t("Keep the county or area under 80 characters.", "Mantén el condado o área en menos de 80 caracteres.")
  if (trimmedNotes.length > 500) errors["notes"] = s.t("Keep notes under 500 characters.", "Mantén las notas en menos de 500 caracteres.")
  if (trimmedUrl.isNotEmpty() && !httpUrlPattern.matches(trimmedUrl)) errors["sourceUrl"] = s.t("Enter a full http or https web address.", "Ingresa una dirección web completa http o https.")
  return ZoneValidationResult(errors.isEmpty(), errors, trimmedValue, trimmedCounty, trimmedNotes, trimmedUrl)
}

/** Number of kit lines the Expo catalog produces for this household. */
fun onboardingKitLineCount(plan: Plan): Int {
  var count = 13
  if (plan.infants > 0) count++
  if (plan.medicalNeeds) count++
  if (plan.pets && plan.petCount > 0) count++
  if (plan.accessibilityNeeds) count++
  return count
}

fun onboardingWaterGallons(plan: Plan): Int = plan.people * plan.days

/** Same visibility rules as Expo visibleTasks: pet only with pets, ride only without a vehicle. */
fun onboardingVisibleTasks(plan: Plan): List<PlanTask> = plan.tasks.filter { task ->
  when {
    !task.optional -> true
    task.id == "pet" -> plan.pets
    task.id == "ride" -> !plan.hasVehicle
    else -> true
  }
}

data class ZoneSummary(val label: String, val provenance: String, val warning: String?)

fun onboardingZoneSummary(plan: Plan, s: Strings = Strings("en"), now: Long = System.currentTimeMillis()): ZoneSummary {
  val value = plan.zone.trim()
  val label = when {
    value.isEmpty() -> s.t("No zone recorded", "Sin zona registrada")
    Regex("^zone\\b", RegexOption.IGNORE_CASE).containsMatchIn(value) -> value
    else -> s.t("Zone $value", "Zona $value")
  }
  val provenance = when (plan.zoneSource) {
    "florida" -> s.t("Checked with Florida’s official lookup", "Verificada con la búsqueda oficial de Florida")
    "manual" -> if (value.isEmpty()) s.t("Not recorded", "Sin registrar") else s.t("Entered by you", "Ingresada por ti")
    else -> s.t("Not recorded", "Sin registrar")
  }
  val ageDays = if (plan.zoneCheckedAt > 0L) ((now - plan.zoneCheckedAt) / (24L * 60L * 60L * 1000L)).coerceAtLeast(0L) else null
  val stale = ageDays != null && ageDays > 90L
  val warning = if (stale) s.t(
    "This zone was verified $ageDays days ago. Check it again with your local emergency authority.",
    "Esta zona se verificó hace $ageDays días. Vuelve a confirmarla con tu autoridad de emergencias local.",
  ) else null
  return ZoneSummary(label, provenance, warning)
}
