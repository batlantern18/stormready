package com.stormready.android.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import com.stormready.android.MainActivity
import java.util.Calendar

object ReminderScheduler {
  const val PREFS = "stormready_reminders"
  const val ENABLED = "enabled"
  private const val CHANNEL = "plan_reminders"
  private const val CHECKLIST = "checklist"
  private const val ZONE = "zone"
  private const val WEEKLY_ID = 101
  private const val ZONE_ID = 102
  private const val REFILL_ID = 103
  private const val REFILL_ENABLED = "refill_enabled"
  private const val REFILL_DATE = "refill_date"
  private const val DAY_MS = 24L * 60L * 60L * 1000L

  fun enable(context: Context) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean(ENABLED, true) }
    val manager = context.getSystemService(AlarmManager::class.java)
    manager.cancel(pending(context, CHECKLIST, WEEKLY_ID))
    manager.setInexactRepeating(AlarmManager.RTC_WAKEUP, nextSundayNine(), 7L * DAY_MS, pending(context, CHECKLIST, WEEKLY_ID))
    scheduleNextZone(context)
  }

  fun disable(context: Context) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean(ENABLED, false) }
    val manager = context.getSystemService(AlarmManager::class.java)
    manager.cancel(pending(context, CHECKLIST, WEEKLY_ID))
    manager.cancel(pending(context, ZONE, ZONE_ID))
  }

  fun rescheduleAfterBoot(context: Context) {
    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    if (prefs.getBoolean(ENABLED, false)) enable(context)
    if (prefs.getBoolean(REFILL_ENABLED, false)) setRefillReminder(context, prefs.getString(REFILL_DATE, null))
  }

  fun setRefillReminder(context: Context, refillDate: String?) {
    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    val manager = context.getSystemService(AlarmManager::class.java)
    val pending = pending(context, "refill", REFILL_ID)
    manager.cancel(pending)
    val date = refillDate?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() }
    val enabled = date != null
    prefs.edit { putBoolean(REFILL_ENABLED, enabled); putString(REFILL_DATE, if (enabled) refillDate else null) }
    if (!enabled) return
    val trigger = date!!.atTime(9, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    if (trigger > System.currentTimeMillis()) manager.set(AlarmManager.RTC_WAKEUP, trigger, pending)
  }

  internal fun scheduleNextZone(context: Context) {
    val manager = context.getSystemService(AlarmManager::class.java)
    manager.set(AlarmManager.RTC_WAKEUP, nextMonthFirstTen(), pending(context, ZONE, ZONE_ID))
  }

  internal fun isEnabled(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(ENABLED, false)

  internal fun notify(context: Context, type: String) {
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(NotificationChannel(CHANNEL, "Plan reminders", NotificationManager.IMPORTANCE_LOW))
    val isZone = type == ZONE
    val isRefill = type == "refill"
    val launch = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    val requestCode = when { isZone -> ZONE_ID; isRefill -> REFILL_ID; else -> WEEKLY_ID }
    val contentIntent = PendingIntent.getActivity(context, requestCode, launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val notification = android.app.Notification.Builder(context, CHANNEL)
    notification
      .setSmallIcon(android.R.drawable.ic_dialog_info)
      .setContentTitle(when { isZone -> "Recheck your evacuation zone"; isRefill -> "A refill is coming up"; else -> "A small step today" })
      .setContentText(when { isZone -> "Zones and orders can change. Verify yours with your local emergency authority."; isRefill -> "A medication you added is close to its refill date. Open your medical plan to check."; else -> "Open StormReady and finish one preparedness step." })
      .setContentIntent(contentIntent)
      .setAutoCancel(true)
    manager.notify(when { isZone -> ZONE_ID; isRefill -> REFILL_ID; else -> WEEKLY_ID }, notification.build())
  }

  private fun pending(context: Context, type: String, id: Int) = PendingIntent.getBroadcast(
    context,
    id,
    Intent(context, ReminderReceiver::class.java).putExtra("type", type),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
  )

  private fun nextSundayNine(): Long {
    val now = Calendar.getInstance()
    val next = (now.clone() as Calendar).apply {
      set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
      set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
      if (!after(now)) add(Calendar.DAY_OF_YEAR, 7)
    }
    return next.timeInMillis
  }

  private fun nextMonthFirstTen(): Long = Calendar.getInstance().let { now ->
    (now.clone() as Calendar).apply {
      add(Calendar.MONTH, 1)
      set(Calendar.DAY_OF_MONTH, 1)
      set(Calendar.HOUR_OF_DAY, 10); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
  }
}

class ReminderReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val type = intent.getStringExtra("type") ?: return
    val refillEnabled = context.getSharedPreferences(ReminderScheduler.PREFS, Context.MODE_PRIVATE)
      .getBoolean("refill_enabled", false)
    val generalEnabled = ReminderScheduler.isEnabled(context)
    val allowed = when (type) {
      "refill" -> refillEnabled
      "zone", "checklist" -> generalEnabled
      else -> false
    }
    if (!allowed) return
    ReminderScheduler.notify(context, type)
    if (type == "zone" && generalEnabled) ReminderScheduler.scheduleNextZone(context)
  }
}

class ReminderRescheduleReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
    ReminderScheduler.rescheduleAfterBoot(context)
  }
}
