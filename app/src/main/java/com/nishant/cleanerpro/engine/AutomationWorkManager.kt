package com.nishant.cleanerpro.engine

import android.content.Context
import android.os.Environment
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.nishant.cleanerpro.CleanerProApplication
import com.nishant.cleanerpro.data.local.AutomationAlertEntity
import com.nishant.cleanerpro.data.local.BatteryTelemetryEntity
import com.nishant.cleanerpro.data.local.StorageSnapshotEntity
import kotlinx.coroutines.flow.first
import java.io.File
import java.util.concurrent.TimeUnit

class SmartAutomationWorker(
  appContext: Context,
  params: WorkerParameters
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val app = applicationContext as? CleanerProApplication ?: return Result.success()
    val container = app.container
    val now = System.currentTimeMillis()
    val settings = container.repository.settings.first()

    // 1. Purge expired 30-day Recycle Bin entries
    runCatching {
      val trash = container.repository.getRecycleBinSnapshot()
      for (entry in trash) {
        if (entry.expiresAtMillis < now) {
          File(entry.trashFilePath).delete()
        }
      }
      container.repository.purgeExpiredRecycleBin(now)
    }

    // 2. Capture real storage snapshot
    val primary = container.volumeInspector.primaryVolume()
    val indexed = container.repository.indexedFiles.first()
    val safeJunkBytes = indexed
      .filter { it.riskClassification == com.nishant.cleanerpro.domain.model.RiskClassification.SAFE_CANDIDATE }
      .sumOf { it.sizeBytes }
    val dupeBytes = indexed
      .filter { !it.sha256Hash.isNullOrBlank() && !it.isDirectory }
      .groupBy { it.sha256Hash }
      .values
      .filter { it.size > 1 }
      .sumOf { grp -> grp.drop(1).sumOf { it.sizeBytes } }

    if (primary != null && primary.totalBytes > 0L) {
      container.repository.recordStorageSnapshot(
        StorageSnapshotEntity(
          timestampMillis = now,
          totalBytes = primary.totalBytes,
          usedBytes = primary.usedBytes,
          freeBytes = primary.freeBytes,
          safeJunkBytes = safeJunkBytes,
          duplicateBytes = dupeBytes
        )
      )
    }

    // 3. Capture real battery telemetry sample
    val devSnap = container.deviceIntelligence.captureSnapshot(primary)
    container.repository.recordBatteryTelemetry(
      BatteryTelemetryEntity(
        timestampMillis = now,
        batteryPercent = devSnap.batteryLevelPct,
        tempCelsius = devSnap.batteryTempCelsius,
        statusLabel = devSnap.batteryStatusLabel,
        plugLabel = devSnap.batteryPlugLabel,
        voltageMv = devSnap.batteryVoltageMv
      )
    )

    // 4. Smart alerts based on real data
    if (settings.largeFileAlertEnabled) {
      val largeCount = indexed.count { !it.isDirectory && it.sizeBytes >= settings.largeFileThresholdBytes }
      if (largeCount > 0) {
        val largeTotal = indexed
          .filter { !it.isDirectory && it.sizeBytes >= settings.largeFileThresholdBytes }
          .sumOf { it.sizeBytes }
        container.repository.insertAutomationAlert(
          AutomationAlertEntity(
            timestampMillis = now,
            alertType = "LARGE_FILES",
            title = "$largeCount large files using ${FormatUtils.formatBytes(largeTotal)}",
            body = "Review large videos & installers in Clean → Large Files to reclaim space.",
            isRead = false
          )
        )
      }
    }

    if (settings.duplicateReminderEnabled && dupeBytes > 1_048_576L) {
      container.repository.insertAutomationAlert(
        AutomationAlertEntity(
          timestampMillis = now,
          alertType = "DUPLICATES",
          title = "${FormatUtils.formatBytes(dupeBytes)} in exact duplicate files",
          body = "Keep 1 copy in Clean → Duplicates to recover wasted storage.",
          isRead = false
        )
      )
    }

    if (settings.downloadsMonitorEnabled) {
      @Suppress("DEPRECATION")
      val dlDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
      if (dlDir.exists() && dlDir.canRead()) {
        val dlFiles = dlDir.listFiles().orEmpty().filter { it.isFile }
        val dlBytes = dlFiles.sumOf { it.length() }
        if (dlFiles.isNotEmpty() && dlBytes >= 50L * 1024L * 1024L) {
          container.repository.insertAutomationAlert(
            AutomationAlertEntity(
              timestampMillis = now,
              alertType = "DOWNLOADS_WATCH",
              title = "Downloads folder at ${FormatUtils.formatBytes(dlBytes)}",
              body = "${dlFiles.size} files inside Downloads. Check Old Downloads or APKs.",
              isRead = false
            )
          )
        }
      }
    }

    if (settings.weeklyReportEnabled && primary != null) {
      container.repository.insertAutomationAlert(
        AutomationAlertEntity(
          timestampMillis = now,
          alertType = "WEEKLY_REPORT",
          title = "Storage checkup: ${FormatUtils.formatStorageBytes(primary.freeBytes)} free",
          body = "${FormatUtils.formatBytes(safeJunkBytes)} safe temporary junk currently indexed.",
          isRead = false
        )
      )
    }

    if (settings.remindersEnabled) {
      NotificationHelper.postStorageCheckupNotification(applicationContext, bypassCooldown = false)
    }

    return Result.success()
  }
}

object AutomationScheduler {
  private const val PERIODIC_WORK_NAME = "cleaner_pro_smart_automation"

  fun schedulePeriodicChecks(
    context: Context,
    enabled: Boolean,
    intervalDays: Int,
    batteryFriendly: Boolean
  ) {
    val wm = WorkManager.getInstance(context)
    if (!enabled) {
      wm.cancelUniqueWork(PERIODIC_WORK_NAME)
      return
    }
    val constraints = Constraints.Builder()
      .setRequiresBatteryNotLow(batteryFriendly)
      .build()

    val repeatHours = (intervalDays.coerceIn(1, 14) * 24L)
    val request = PeriodicWorkRequestBuilder<SmartAutomationWorker>(repeatHours, TimeUnit.HOURS)
      .setConstraints(constraints)
      .build()

    wm.enqueueUniquePeriodicWork(
      PERIODIC_WORK_NAME,
      ExistingPeriodicWorkPolicy.UPDATE,
      request
    )
  }

  fun runImmediateCheck(context: Context) {
    val req = OneTimeWorkRequestBuilder<SmartAutomationWorker>().build()
    WorkManager.getInstance(context).enqueue(req)
  }
}
