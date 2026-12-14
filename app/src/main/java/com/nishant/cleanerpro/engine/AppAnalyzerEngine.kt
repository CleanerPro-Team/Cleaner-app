package com.nishant.cleanerpro.engine

import android.app.usage.StorageStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import com.nishant.cleanerpro.domain.model.InstalledAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

class AppAnalyzerEngine(
  private val context: Context,
  private val permissionChecker: PermissionChecker
) {

  @OptIn(ExperimentalCoroutinesApi::class)
  private val queryDispatcher = Dispatchers.IO.limitedParallelism(4)

  companion object {
    private val SENSITIVE_PERMISSIONS = mapOf(
      "android.permission.CAMERA" to "Camera",
      "android.permission.RECORD_AUDIO" to "Microphone",
      "android.permission.ACCESS_FINE_LOCATION" to "Precise Location",
      "android.permission.ACCESS_COARSE_LOCATION" to "Location",
      "android.permission.ACCESS_BACKGROUND_LOCATION" to "Background Location",
      "android.permission.READ_CONTACTS" to "Contacts",
      "android.permission.READ_SMS" to "Read SMS",
      "android.permission.READ_CALL_LOG" to "Call Logs",
      "android.permission.MANAGE_EXTERNAL_STORAGE" to "All Files Access",
      "android.permission.READ_MEDIA_IMAGES" to "Photos Access",
      "android.permission.READ_MEDIA_VIDEO" to "Videos Access",
      "android.permission.REQUEST_INSTALL_PACKAGES" to "Install APKs"
    )
  }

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
      val lastUsedMap = if (usageGranted) queryLastUsedMap() else emptyMap()
      val statsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
      } else {
        null
      }

      val uniquePackages = LinkedHashSet<String>()
      for (info in resolved) {
        info.activityInfo?.packageName?.let { uniquePackages.add(it) }
      }

      val results = coroutineScope {
        uniquePackages.map { pkg ->
          async(queryDispatcher) {
            val pkgInfo = try {
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                  pkg,
                  PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
                )
              } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS)
              }
            } catch (_: Exception) {
              null
            } ?: return@async null

            val appInfo = pkgInfo.applicationInfo ?: return@async null
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (!includeSystemApps && isSystem) return@async null

            val appName = appInfo.loadLabel(pm).toString()
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
              pkgInfo.longVersionCode
            } else {
              @Suppress("DEPRECATION")
              pkgInfo.versionCode.toLong()
            }

            val reqPerms = pkgInfo.requestedPermissions?.toList().orEmpty()
            val sensitive = reqPerms.mapNotNull { SENSITIVE_PERMISSIONS[it] }.distinct()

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
              statsUnavailableReason = unavailableReason,
              lastTimeUsedMillis = lastUsedMap[pkg]?.takeIf { it > 0L },
              requestedPermissions = reqPerms,
              sensitivePermissions = sensitive
            )
          }
        }.awaitAll().filterNotNull()
      }

      results.sortedWith(
        compareByDescending<InstalledAppInfo> { it.totalMeasuredBytes ?: -1L }
          .thenBy { it.appName.lowercase() }
      )
    }

  private fun queryLastUsedMap(): Map<String, Long> {
    val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return emptyMap()
    val end = System.currentTimeMillis()
    val start = end - (30L * 24L * 60L * 60L * 1000L)
    return runCatching {
      val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_MONTHLY, start, end)
      val map = HashMap<String, Long>(stats.size)
      for (entry in stats) {
        val prev = map[entry.packageName] ?: 0L
        if (entry.lastTimeUsed > prev) {
          map[entry.packageName] = entry.lastTimeUsed
        }
      }
      map
    }.getOrDefault(emptyMap())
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
