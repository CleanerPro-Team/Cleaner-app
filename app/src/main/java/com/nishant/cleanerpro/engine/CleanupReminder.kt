package com.nishant.cleanerpro.engine

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.nishant.cleanerpro.CleanerProApplication
import com.nishant.cleanerpro.data.local.CleanerPreferences
import com.nishant.cleanerpro.data.local.CleanerSettings
import com.nishant.cleanerpro.domain.model.RiskClassification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

object NotificationHelper {
  const val CHANNEL_ID = "cleaner_pro_reminders"
  private const val NOTIFICATION_ID = 4091
  private const val REQUEST_CODE = 4092

  fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS
      ) == PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
  }

  fun ensureChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      val channel = NotificationChannel(
        CHANNEL_ID,
        "Storage Checkup Reminders",
        NotificationManager.IMPORTANCE_DEFAULT
      ).apply {
        description = "Periodic personalized reminders with real free storage telemetry"
      }
      manager?.createNotificationChannel(channel)
    }
  }

  fun scheduleReminders(
    context: Context,
    enabled: Boolean,
    intervalDays: Int,
    preferredHour: Int = 9,
    preferredMinute: Int = 0
  ) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    val intent = Intent(context, CleanupReminderReceiver::class.java)
    val pendingIntent = PendingIntent.getBroadcast(
      context,
      REQUEST_CODE,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    if (!enabled) {
      alarmManager.cancel(pendingIntent)
      return
    }

    ensureChannel(context)
    val safeInterval = intervalDays.coerceIn(1, 30)
    val intervalMillis = safeInterval * AlarmManager.INTERVAL_DAY
    val triggerAt = ReminderScheduleCalculator.computeNextTriggerMillis(
      nowMillis = System.currentTimeMillis(),
      intervalDays = safeInterval,
      preferredHour = preferredHour,
      preferredMinute = preferredMinute
    )

    alarmManager.setInexactRepeating(
      AlarmManager.RTC_WAKEUP,
      triggerAt,
      intervalMillis,
      pendingIntent
    )
  }

  /**
   * Posts a personalized, data-backed storage checkup notification.
   * Returns true if notification was dispatched, false if blocked by permission or cooldown.
   */
  suspend fun postStorageCheckupNotification(
    context: Context,
    bypassCooldown: Boolean = false
  ): Boolean {
    if (!hasNotificationPermission(context)) return false
    ensureChannel(context)

    val app = context.applicationContext as? CleanerProApplication
    val settings = runCatching {
      app?.container?.repository?.settings?.first() ?: CleanerPreferences(context).settingsFlow.first()
    }.getOrDefault(CleanerSettings())

    val now = System.currentTimeMillis()
    if (!bypassCooldown && ReminderScheduleCalculator.shouldSuppressNotification(settings.lastReminderSentMillis, now)) {
      return false
    }

    val inspector = app?.container?.volumeInspector ?: StorageVolumeInspector(context)
    val primary = inspector.primaryVolume()
    val total = primary?.totalBytes ?: 0L
    val free = primary?.freeBytes ?: 0L
    val safeJunkBytes = runCatching {
      app?.container?.repository?.indexedFiles?.first()
        ?.filter { it.riskClassification == RiskClassification.SAFE_CANDIDATE }
        ?.sumOf { it.sizeBytes } ?: 0L
    }.getOrDefault(0L)

    val bundle = PersonalizationMessageEngine.buildGreetingBundle(
      profileName = settings.profileName,
      greetingStyle = settings.greetingStyle,
      freeBytes = free,
      totalBytes = total,
      goalFreeGb = settings.storageGoalFreeGb,
      safeJunkBytes = safeJunkBytes,
      variantSeed = settings.launchCount + (now / 60_000L).toInt()
    )

    val launchIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val contentIntent = PendingIntent.getActivity(
      context,
      0,
      launchIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher_round)
      .setContentTitle(bundle.reminderTitle)
      .setContentText(bundle.reminderBody)
      .setStyle(NotificationCompat.BigTextStyle().bigText(bundle.reminderBody))
      .setContentIntent(contentIntent)
      .setAutoCancel(true)
      .build()

    val sent = runCatching {
      NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
      true
    }.getOrElse { err ->
      AppResilienceBrain.recordRecovery("NotificationPost", err)
      false
    }

    if (sent) {
      runCatching {
        app?.container?.repository?.recordReminderSent(now)
          ?: CleanerPreferences(context).recordReminderSent(now)
      }
    }
    return sent
  }
}

class CleanupReminderReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val pendingResult = goAsync()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    scope.launch {
      try {
        val action = intent?.action
        val app = context.applicationContext as? CleanerProApplication
        val settings = runCatching {
          app?.container?.repository?.settings?.first() ?: CleanerPreferences(context).settingsFlow.first()
        }.getOrDefault(CleanerSettings())

        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
          if (settings.remindersEnabled) {
            NotificationHelper.scheduleReminders(
              context = context,
              enabled = true,
              intervalDays = settings.reminderIntervalDays,
              preferredHour = settings.reminderHour,
              preferredMinute = settings.reminderMinute
            )
            AutomationScheduler.schedulePeriodicChecks(
              context = context,
              enabled = true,
              intervalDays = settings.reminderIntervalDays,
              batteryFriendly = settings.batteryFriendlyScheduling
            )
          }
        } else {
          NotificationHelper.postStorageCheckupNotification(context, bypassCooldown = false)
        }
      } catch (t: Throwable) {
        AppResilienceBrain.recordRecovery("ReminderReceiver", t)
      } finally {
        pendingResult.finish()
      }
    }
  }
}
