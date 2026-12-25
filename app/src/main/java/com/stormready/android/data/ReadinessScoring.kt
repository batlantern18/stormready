package com.stormready.android.data

import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

data class ReadinessFactor(val id: String, val label: String, val earned: Double, val weight: Int, val reason: String)
data class ReadinessSummary(val total: Int, val band: String, val copy: String, val factors: List<ReadinessFactor>, val topGaps: List<ReadinessFactor>)

/** Pure, derived readiness summary; never persisted as a score. */
fun readinessSummary(plan: Plan, now: Long = System.currentTimeMillis(), strings: Strings = Strings("en")): ReadinessSummary {
  val s = strings
  val factors = mutableListOf<ReadinessFactor>()
  val done = plan.tasks.count(PlanTask::done)
  val checklist = if (plan.tasks.isEmpty()) 0.0 else done.toDouble() / plan.tasks.size
  factors += ReadinessFactor("checklist", s.t("Checklist", "Lista de preparación"), checklist, 18, s.t("$done of ${plan.tasks.size} steps complete", "$done de ${plan.tasks.size} pasos completados"))

  val waterRequired = plan.people * plan.days
  val waterOwned = plan.inventory["water"]?.takeIf { it.owned }?.quantity ?: 0
  val waterCoverage = if (waterRequired <= 0) 0.0 else (waterOwned.toDouble() / waterRequired).coerceIn(0.0, 1.0)
  factors += ReadinessFactor("coverage", s.t("Water coverage", "Cobertura de agua"), waterCoverage, 16, s.t("You have $waterOwned of $waterRequired gallons in your plan", "Tienes $waterOwned de $waterRequired galones en tu plan"))

  val ownedWithExpiry = plan.inventory.values.filter { it.owned && it.expiryDate.isNotBlank() }
  if (ownedWithExpiry.isNotEmpty()) {
    var expired = 0
    var expiring = 0
    val today = LocalDate.now()
    ownedWithExpiry.forEach { item ->
      val date = runCatching { LocalDate.parse(item.expiryDate) }.getOrNull() ?: return@forEach
      val daysLeft = java.time.temporal.ChronoUnit.DAYS.between(today, date)
      if (daysLeft < 0) expired++ else if (daysLeft <= 60) expiring++
    }
    val earned = ((ownedWithExpiry.size - expired - expiring * 0.5) / ownedWithExpiry.size).coerceIn(0.0, 1.0)
    val reason = when {
      expired > 0 && expiring > 0 -> s.t("$expired expired and $expiring expiring within 60 days", "$expired vencidos y $expiring vencen en 60 días")
      expired > 0 -> s.t("$expired items are expired", "$expired artículos están vencidos")
      expiring > 0 -> s.t("$expiring items expire within 60 days", "$expiring artículos vencen en 60 días")
      else -> s.t("No owned items are expired or expiring soon", "Ningún artículo propio está vencido o por vencer")
    }
    factors += ReadinessFactor("expiry", s.t("Expiry and rotation", "Vencimiento y rotación"), earned, 7, reason)
  }

  val zoneRecorded = plan.zone.isNotBlank()
  val zoneAge = if (plan.zoneCheckedAt > 0) TimeUnit.MILLISECONDS.toDays((now - plan.zoneCheckedAt).coerceAtLeast(0)) else Long.MAX_VALUE
  val zoneEarned = if (!zoneRecorded) 0.0 else if (zoneAge > 90) 0.5 else 1.0
  val zoneReason = when {
    !zoneRecorded -> s.t("No evacuation zone recorded", "No hay zona de evacuación registrada")
    zoneAge > 90 -> s.t("Zone information is older than 90 days or has no verification date", "La zona tiene más de 90 días o no tiene fecha de verificación")
    plan.zoneSource == "florida" -> s.t("Florida zone lookup is $zoneAge day(s) old", "La consulta de zona de Florida tiene $zoneAge día(s)")
    else -> s.t("A manually recorded zone is $zoneAge day(s) old", "La zona registrada manualmente tiene $zoneAge día(s)")
  }
  factors += ReadinessFactor("zone", s.t("Evacuation zone", "Zona de evacuación"), zoneEarned, 12, zoneReason)

  val bagPercents = plan.goBags.map { bag -> if (bag.itemIds.isEmpty()) 0.0 else bag.packed.intersect(bag.itemIds.toSet()).size.toDouble() / bag.itemIds.size }
  val bagEarned = if (bagPercents.isEmpty()) 0.0 else bagPercents.average()
  factors += ReadinessFactor("bags", s.t("Go-bags packed", "Bolsas preparadas"), bagEarned, 10, if (bagPercents.isEmpty()) s.t("No go-bags recorded", "No hay bolsas registradas") else s.t("${plan.goBags.size} bag(s) average ${(bagEarned * 100).roundToInt()}% packed", "${plan.goBags.size} bolsa(s) con ${(bagEarned * 100).roundToInt()}% preparado en promedio"))

  val commParts = listOf(
    plan.communication.contacts.any { it.name.isNotBlank() || it.phone.isNotBlank() },
    plan.communication.meetingLabel.isNotBlank() || plan.communication.meetingAddress.isNotBlank(),
    plan.communication.checkInWho.isNotBlank() || plan.communication.checkInMethod.isNotBlank(),
    plan.communication.backupContact.isNotBlank() || plan.communication.backupMethod.isNotBlank(),
  )
  val commEarned = commParts.count { it } / 4.0
  factors += ReadinessFactor("communication", s.t("Communication plan", "Plan de comunicación"), commEarned, 12, s.t("${commParts.count { it }} of 4 communication details recorded", "${commParts.count { it }} de 4 datos de comunicación registrados"))

  val hasMedical = plan.medical.medications.isNotEmpty() || plan.medical.devices.isNotEmpty() || plan.medical.contacts.isNotEmpty() || plan.medical.allergies.isNotBlank() || plan.medical.notes.isNotBlank()
  if (hasMedical) factors += ReadinessFactor("medical", s.t("Medical plan", "Plan médico"), 1.0, 8, s.t("Medical details are recorded; keep them current with your clinician", "Los datos médicos están registrados. Mantenlos actualizados con tu profesional de salud."))

  val latestDrill = plan.drills.maxOfOrNull { it.completedAt }
  val drillAge = latestDrill?.let { TimeUnit.MILLISECONDS.toDays((now - it).coerceAtLeast(0)) }
  val drillEarned = when { drillAge == null -> 0.0; drillAge < 60 -> 1.0; drillAge < 120 -> 0.5; else -> 0.0 }
  factors += ReadinessFactor("drills", s.t("Practice", "Práctica"), drillEarned, 7, if (drillAge == null) s.t("No practice drill recorded", "No hay práctica registrada") else s.t("Last drill was $drillAge day(s) ago", "La última práctica fue hace $drillAge día(s)"))

  val reviewAge = if (plan.lastKitReview > 0) TimeUnit.MILLISECONDS.toDays((now - plan.lastKitReview).coerceAtLeast(0)) else null
  val reviewEarned = if (reviewAge != null && reviewAge <= 365) 1.0 else 0.5
  factors += ReadinessFactor("review", s.t("Kit review recency", "Revisión reciente del kit"), reviewEarned, 6, when {
    reviewAge == null -> s.t("The kit has not been reviewed yet", "El kit aún no se ha revisado")
    reviewAge <= 365 -> s.t("Kit reviewed within the last 12 months", "Kit revisado en los últimos 12 meses")
    else -> s.t("Kit review is older than 12 months", "La revisión del kit tiene más de 12 meses")
  })

  val weight = factors.sumOf(ReadinessFactor::weight)
  val total = if (weight == 0) 0 else (factors.sumOf { it.earned * it.weight } / weight * 100).roundToInt()
  val band: String
  val copy: String
  when {
    total >= 85 -> { band = "ready"; copy = s.t("Your plan is complete and current.", "Tu plan está completo y actualizado.") }
    total >= 55 -> { band = "almost"; copy = s.t("A few things would make this plan more dependable.", "Unos ajustes harían este plan más confiable.") }
    total >= 30 -> { band = "attention"; copy = s.t("Your plan has gaps. Start with one item below.", "Tu plan tiene pendientes. Empieza por un punto de abajo.") }
    else -> { band = "starting"; copy = s.t("Pick one step this week.", "Elige un paso para esta semana.") }
  }
  val gaps = factors.filter { it.earned < 1.0 }.sortedWith(compareBy<ReadinessFactor> { it.earned }.thenByDescending { it.weight }).take(3)
  return ReadinessSummary(total, band, copy, factors, gaps)
}
