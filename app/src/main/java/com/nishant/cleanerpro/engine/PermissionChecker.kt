package com.nishant.cleanerpro.engine

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Process
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.nishant.cleanerpro.domain.model.PermissionSnapshot
import com.nishant.cleanerpro.domain.model.SafTreeGrant

class PermissionChecker(private val context: Context) {

  fun snapshot(safTrees: List<SafTreeGrant>): PermissionSnapshot {
    val sdk = Build.VERSION.SDK_INT
    val allFilesSupported = sdk >= Build.VERSION_CODES.R
    val allFilesGranted = if (sdk >= Build.VERSION_CODES.R) {
      Environment.isExternalStorageManager()
    } else {
      false
    }
    val legacyRequired = sdk < Build.VERSION_CODES.R
    val legacyGranted = if (legacyRequired) {
      ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_EXTERNAL_STORAGE
      ) == PackageManager.PERMISSION_GRANTED
    } else {
      false
    }
    val usageGranted = hasUsageStatsPermission()
    val notifRequired = sdk >= Build.VERSION_CODES.TIRAMISU
    val notifGranted = NotificationHelper.hasNotificationPermission(context)

    return PermissionSnapshot(
      androidVersion = sdk,
      isAllFilesAccessSupported = allFilesSupported,
      isAllFilesAccessGranted = allFilesGranted,
      isLegacyStorageRequired = legacyRequired,
      isLegacyStorageGranted = legacyGranted,
      isUsageAccessGranted = usageGranted,
      isNotificationPermissionRequired = notifRequired,
      isNotificationPermissionGranted = notifGranted,
      grantedSafTrees = safTrees
    )
  }

  fun hasUsageStatsPermission(): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
    val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      appOps.unsafeCheckOpNoThrow(
        AppOpsManager.OPSTR_GET_USAGE_STATS,
        Process.myUid(),
        context.packageName
      )
    } else {
      @Suppress("DEPRECATION")
      appOps.checkOpNoThrow(
        AppOpsManager.OPSTR_GET_USAGE_STATS,
        Process.myUid(),
        context.packageName
      )
    }
    return mode == AppOpsManager.MODE_ALLOWED
  }

  fun buildAllFilesSettingsIntent(): Intent {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      Intent(
        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
        Uri.parse("package:${context.packageName}")
      )
    } else {
      buildAppSettingsIntent()
    }
  }

  fun buildUsageAccessSettingsIntent(): Intent {
    return Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
  }

  fun buildAppSettingsIntent(): Intent {
    return Intent(
      Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
      Uri.parse("package:${context.packageName}")
    )
  }
}
