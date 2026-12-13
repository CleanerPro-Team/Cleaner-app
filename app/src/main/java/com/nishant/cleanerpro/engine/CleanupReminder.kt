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
        description = "Periodic reminders with real free storage telemetry"
      }
      manager?.createNotificationChannel(channel)
    }
  }

  fun scheduleReminders(context: Context, enabled: Boolean, intervalDays: Int) {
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
    val intervalMillis = intervalDays.coerceAtLeast(1) * AlarmManager.INTERVAL_DAY
    val triggerAt = System.currentTimeMillis() + intervalMillis
    alarmManager.setInexactRepeating(
      AlarmManager.RTC_WAKEUP,
      triggerAt,
      intervalMillis,
      pendingIntent
    )
  }

  fun postStorageCheckupNotification(context: Context) {
    if (!hasNotificationPermission(context)) return
    ensureChannel(context)

    val inspector = StorageVolumeInspector(context)
    val primary = inspector.primaryVolume()
    val total = primary?.totalBytes ?: 0L
    val free = primary?.freeBytes ?: 0L
    val freeText = FormatUtils.formatStorageBytes(free)
    val totalText = FormatUtils.formatStorageBytes(total)
    val usedPct = if (total > 0L) (((total - free).toDouble() / total.toDouble()) * 100.0).toInt() else 0

    val launchIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val contentIntent = PendingIntent.getActivity(
      context,
      0,
      launchIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val body = if (total > 0L) {
      "$freeText free of $totalText ($usedPct% used). Tap to review temp cache and clutter."
    } else {
      "Tap to run a quick checkup for temp files and duplicates."
    }

    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher_round)
      .setContentTitle("Cleaner Pro Storage Checkup")
      .setContentText(body)
      .setStyle(NotificationCompat.BigTextStyle().bigText(body))
      .setContentIntent(contentIntent)
      .setAutoCancel(true)
      .build()

    runCatching {
      NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }
  }
}

class CleanupReminderReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    NotificationHelper.postStorageCheckupNotification(context)
  }
}
