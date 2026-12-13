package com.nishant.cleanerpro.engine

import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.storage.StorageManager
import android.provider.Settings
import com.nishant.cleanerpro.domain.model.InstalledAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AppAnalyzerEngine(
  private val context: Context,
  private val permissionChecker: PermissionChecker
) {

  suspend fun loadLaunchableApps(includeSystemApps: Boolean): List<InstalledAppInfo> =
    withContext(Dispatchers.IO) {
      val pm = context.packageManager
      val mainIntent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
      }
      val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
      } else {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(mainIntent, 0)
      }

      val usageGranted = permissionChecker.hasUsageStatsPermission()
      val statsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
      } else {
        null
      }

      val uniquePackages = LinkedHashSet<String>()
      for (info in resolved) {
        info.activityInfo?.packageName?.let { uniquePackages.add(it) }
      }

      val results = mutableListOf<InstalledAppInfo>()
      for (pkg in uniquePackages) {
        val pkgInfo = try {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L))
          } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(pkg, 0)
          }
        } catch (_: Exception) {
          null
        } ?: continue

        val appInfo = pkgInfo.applicationInfo ?: continue
        val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        if (!includeSystemApps && isSystem) continue

        val appName = appInfo.loadLabel(pm).toString()
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          pkgInfo.longVersionCode
        } else {
          @Suppress("DEPRECATION")
          pkgInfo.versionCode.toLong()
        }

        var appBytes: Long? = null
        var dataBytes: Long? = null
        var cacheBytes: Long? = null
        var extCacheBytes: Long? = null
        var statsAvailable = false
        var unavailableReason: String? = null

        val canQuerySelf = pkg == context.packageName
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && statsManager != null && (usageGranted || canQuerySelf)) {
          try {
            val uuid = appInfo.storageUuid
            val stats = statsManager.queryStatsForPackage(uuid, pkg, Process.myUserHandle())
            appBytes = stats.appBytes
            dataBytes = stats.dataBytes
            cacheBytes = stats.cacheBytes
            extCacheBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
              stats.externalCacheBytes
            } else {
              null
            }
            statsAvailable = true
          } catch (_: SecurityException) {
            unavailableReason = "Usage Access required"
          } catch (_: Exception) {
            unavailableReason = "Storage stats unavailable on this volume"
          }
        } else {
          unavailableReason = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            "Requires Android 8.0+"
          } else {
            "Usage Access not granted"
          }
        }

        results.add(
          InstalledAppInfo(
            packageName = pkg,
            appName = appName,
            versionName = pkgInfo.versionName,
            versionCode = versionCode,
            firstInstallTime = pkgInfo.firstInstallTime,
            lastUpdateTime = pkgInfo.lastUpdateTime,
            isSystemApp = isSystem,
            appBytes = appBytes,
            dataBytes = dataBytes,
            cacheBytes = cacheBytes,
            externalCacheBytes = extCacheBytes,
            statsAvailable = statsAvailable,
            statsUnavailableReason = unavailableReason
          )
        )
      }

      results.sortedWith(
        compareByDescending<InstalledAppInfo> { it.totalMeasuredBytes ?: -1L }
          .thenBy { it.appName.lowercase() }
      )
    }

  fun buildAppDetailsIntent(packageName: String): Intent {
    return Intent(
      Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
      Uri.parse("package:$packageName")
    )
  }

  fun buildUninstallIntent(packageName: String): Intent {
    return Intent(
      Intent.ACTION_DELETE,
      Uri.parse("package:$packageName")
    )
  }
}
