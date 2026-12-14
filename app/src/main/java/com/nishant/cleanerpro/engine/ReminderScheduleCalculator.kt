package com.nishant.cleanerpro.engine

import java.util.Calendar
import java.util.TimeZone

/**
 * Pure Kotlin reminder time calculator and duplicate-notification guard.
 */
object ReminderScheduleCalculator {

  /**
   * Computes the next scheduled alarm timestamp aligned with the user's preferred hour & minute.
   * Ensures trigger is always at least 60 seconds in the future so enabling a reminder never
   * immediately misfires if the selected hour already passed today.
   */
  fun computeNextTriggerMillis(
    nowMillis: Long,
    intervalDays: Int,
    preferredHour: Int,
    preferredMinute: Int,
    timeZone: TimeZone = TimeZone.getDefault()
  ): Long {
    val safeInterval = intervalDays.coerceIn(1, 30)
    val safeHour = preferredHour.coerceIn(0, 23)
    val safeMinute = preferredMinute.coerceIn(0, 59)

    val cal = Calendar.getInstance(timeZone).apply {
      timeInMillis = nowMillis
      set(Calendar.HOUR_OF_DAY, safeHour)
      set(Calendar.MINUTE, safeMinute)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }

    if (cal.timeInMillis <= nowMillis + 60_000L) {
      cal.add(Calendar.DAY_OF_YEAR, if (safeInterval == 1) 1 else safeInterval)
    }
    return cal.timeInMillis
  }

  /**
   * Prevents AlarmManager and WorkManager from firing duplicate notifications inside the same cycle.
   */
  fun shouldSuppressNotification(
    lastSentMillis: Long,
    nowMillis: Long,
    minGapHours: Int = 10
  ): Boolean {
    if (lastSentMillis <= 0L) return false
    val elapsed = nowMillis - lastSentMillis
    if (elapsed < 0L) return false
    return elapsed < minGapHours.coerceAtLeast(1) * 3_600_000L
  }

  fun formatPreferredTime(hour: Int, minute: Int): String {
    val h = hour.coerceIn(0, 23)
    val m = minute.coerceIn(0, 59)
    val amPm = if (h < 12) "AM" else "PM"
    val h12 = when (val mod = h % 12) {
      0 -> 12
      else -> mod
    }
    return "%d:%02d %s".format(h12, m, amPm)
  }
}
