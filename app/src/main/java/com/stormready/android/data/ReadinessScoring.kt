package com.stormready.android.data

import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

data class ReadinessFactor(val id: String, val label: String, val earned: Double, val weight: Int, val reason: String)
data class ReadinessSummary(val total: Int, val band: String, val copy: String, val factors: List<ReadinessFactor>, val topGaps: List<ReadinessFactor>)

/** Pure, derived readiness summary; never persisted as a score. */
fun readinessSummary(plan: Plan, now: Long = System.currentTimeMillis()): ReadinessSummary {
  val factors = mutableListOf<ReadinessFactor>()
  val done = plan.tasks.count(PlanTask::done)
  val checklist = if (plan.tasks.isEmpty()) 0.0 else done.toDouble() / plan.tasks.size
  factors += ReadinessFactor("checklist", "Checklist", checklist, 18, "$done of ${plan.tasks.size} steps complete")

  val waterRequired = plan.people * plan.days
  val waterOwned = plan.inventory["water"]?.takeIf { it.owned }?.quantity ?: 0
  val waterCoverage = if (waterRequired <= 0) 0.0 else (waterOwned.toDouble() / waterRequired).coerceIn(0.0, 1.0)
  factors += ReadinessFactor("coverage", "Water coverage", waterCoverage, 16, "You have $waterOwned of $waterRequired gallons in your plan")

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
    val reason = when { expired > 0 && expiring > 0 -> "$expired expired and $expiring expiring within 60 days"; expired > 0 -> "$expired owned item(s) are expired"; expiring > 0 -> "$expiring item(s) expire within 60 days"; else -> "No owned items are expired or expiring soon" }
    factors += ReadinessFactor("expiry", "Expiry and rotation", earned, 7, reason)
  }

  val zoneRecorded = plan.zone.isNotBlank()
  val zoneAge = if (plan.zoneCheckedAt > 0) TimeUnit.MILLISECONDS.toDays((now - plan.zoneCheckedAt).coerceAtLeast(0)) else Long.MAX_VALUE
  val zoneEarned = if (!zoneRecorded) 0.0 else if (zoneAge > 90) 0.5 else 1.0
  val zoneReason = when { !zoneRecorded -> "No evacuation zone recorded"; zoneAge > 90 -> "Zone information is older than 90 days or has no verification date"; plan.zoneSource == "florida" -> "Florida zone lookup is ${zoneAge} day(s) old"; else -> "A manually recorded zone is ${zoneAge} day(s) old" }
  factors += ReadinessFactor("zone", "Evacuation zone", zoneEarned, 12, zoneReason)

  val bagPercents = plan.goBags.map { bag -> if (bag.itemIds.isEmpty()) 0.0 else bag.packed.intersect(bag.itemIds.toSet()).size.toDouble() / bag.itemIds.size }
  val bagEarned = if (bagPercents.isEmpty()) 0.0 else bagPercents.average()
  factors += ReadinessFactor("bags", "Go-bags packed", bagEarned, 10, if (bagPercents.isEmpty()) "No go-bags recorded" else "${plan.goBags.size} bag(s) average ${(bagEarned * 100).roundToInt()}% packed")

  val commParts = listOf(
    plan.communication.contacts.any { it.name.isNotBlank() || it.phone.isNotBlank() },
    plan.communication.meetingLabel.isNotBlank() || plan.communication.meetingAddress.isNotBlank(),
    plan.communication.checkInWho.isNotBlank() || plan.communication.checkInMethod.isNotBlank(),
    plan.communication.backupContact.isNotBlank() || plan.communication.backupMethod.isNotBlank(),
  )
  val commEarned = commParts.count { it } / 4.0
  factors += ReadinessFactor("communication", "Communication plan", commEarned, 12, "${commParts.count { it }} of 4 communication details recorded")

  val hasMedical = plan.medical.medications.isNotEmpty() || plan.medical.devices.isNotEmpty() || plan.medical.contacts.isNotEmpty() || plan.medical.allergies.isNotBlank() || plan.medical.notes.isNotBlank()
  if (hasMedical) factors += ReadinessFactor("medical", "Medical plan", 1.0, 8, "Medical details are recorded; keep them current with your clinician")

  val latestDrill = plan.drills.maxOfOrNull { it.completedAt }
  val drillAge = latestDrill?.let { TimeUnit.MILLISECONDS.toDays((now - it).coerceAtLeast(0)) }
  val drillEarned = when { drillAge == null -> 0.0; drillAge < 60 -> 1.0; drillAge < 120 -> 0.5; else -> 0.0 }
  factors += ReadinessFactor("drills", "Practice", drillEarned, 7, if (drillAge == null) "No practice drill recorded" else "Last drill was $drillAge day(s) ago")

  val reviewAge = if (plan.lastKitReview > 0) TimeUnit.MILLISECONDS.toDays((now - plan.lastKitReview).coerceAtLeast(0)) else null
  val reviewEarned = if (reviewAge != null && reviewAge <= 365) 1.0 else 0.5
  factors += ReadinessFactor("review", "Kit review recency", reviewEarned, 6, when { reviewAge == null -> "The kit has not been reviewed yet"; reviewAge <= 365 -> "Kit reviewed within the last 12 months"; else -> "Kit review is older than 12 months" })

  val weight = factors.sumOf(ReadinessFactor::weight)
  val total = if (weight == 0) 0 else (factors.sumOf { it.earned * it.weight } / weight * 100).roundToInt()
  val band: String
  val copy: String
  when {
    total >= 85 -> { band = "ready"; copy = "Your plan is complete and current. Keep it fresh." }
    total >= 55 -> { band = "almost"; copy = "A few things would make this plan more dependable." }
    total >= 30 -> { band = "attention"; copy = "Your plan has gaps. Start with one item below." }
    else -> { band = "starting"; copy = "Pick one step this week. It adds up." }
  }
  val gaps = factors.filter { it.earned < 1.0 }.sortedWith(compareBy<ReadinessFactor> { it.earned }.thenByDescending { it.weight }).take(3)
  return ReadinessSummary(total, band, copy, factors, gaps)
}
