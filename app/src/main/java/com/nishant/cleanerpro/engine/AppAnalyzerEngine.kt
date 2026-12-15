package com.nishant.cleanerpro.engine

import android.app.usage.StorageStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Process
import android.provider.Settings
import com.nishant.cleanerpro.domain.model.InstalledAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.File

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
      val installedPackages = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
        } else {
          @Suppress("DEPRECATION")
          pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
        }
      }.getOrElse { emptyList() }

      val usageGranted = permissionChecker.hasUsageStatsPermission()
      val lastUsedMap = if (usageGranted) queryLastUsedMap() else emptyMap()
      val statsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
      } else {
        null
      }

      val externalRoot = runCatching { Environment.getExternalStorageDirectory() }.getOrNull()

      val packageList = if (installedPackages.isNotEmpty()) {
        installedPackages
      } else {
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
          addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
          @Suppress("DEPRECATION")
          pm.queryIntentActivities(mainIntent, 0)
        }
        resolved.mapNotNull { info ->
          val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
          runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
            } else {
              @Suppress("DEPRECATION")
              pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS)
            }
          }.getOrNull()
        }.distinctBy { it.packageName }
      }

      val results = coroutineScope {
        packageList.map { pkgInfo ->
          async(queryDispatcher) {
            val pkg = pkgInfo.packageName
            val appInfo = pkgInfo.applicationInfo ?: return@async null
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (!includeSystemApps && isSystem) return@async null

            val appName = runCatching { appInfo.loadLabel(pm).toString() }.getOrDefault(pkg)
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
              pkgInfo.longVersionCode
            } else {
              @Suppress("DEPRECATION")
              pkgInfo.versionCode.toLong()
            }

            val reqPerms = pkgInfo.requestedPermissions?.toList().orEmpty()
            val sensitive = reqPerms.mapNotNull { SENSITIVE_PERMISSIONS[it] }.distinct()

            val brokenReason = when {
              (appInfo.flags and ApplicationInfo.FLAG_INSTALLED) == 0 -> "Residual / Uninstalled"
              (appInfo.flags and ApplicationInfo.FLAG_IS_DATA_ONLY) != 0 -> "Data-only residual"
              appInfo.sourceDir.isNullOrBlank() || !File(appInfo.sourceDir).exists() -> "Missing APK / Broken"
              !appInfo.enabled -> "Disabled app"
              else -> null
            }

            val accessiblePaths = mutableListOf<String>()
            var accessibleBytes = 0L
            if (pkg == context.packageName) {
              listOfNotNull(context.cacheDir, context.externalCacheDir).forEach { dir ->
                if (dir.exists()) {
                  val bytes = measureDirBytes(dir)
                  if (bytes > 0L) {
                    accessibleBytes += bytes
                    accessiblePaths += dir.absolutePath
                  }
                }
              }
            } else if (externalRoot != null) {
              val pkgExtBase = File(externalRoot, "Android/data/$pkg")
              listOf(
                File(pkgExtBase, "cache"),
                File(pkgExtBase, "files/cache"),
                File(pkgExtBase, "files/temp"),
                File(pkgExtBase, "files/tmp")
              ).forEach { dir ->
                if (dir.exists() && dir.canRead()) {
                  val bytes = measureDirBytes(dir)
                  if (bytes > 0L) {
                    accessibleBytes += bytes
                    accessiblePaths += dir.absolutePath
                  }
                }
              }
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
              sensitivePermissions = sensitive,
              isEnabled = appInfo.enabled,
              isBrokenOrStub = brokenReason != null,
              brokenReason = brokenReason,
              accessibleCacheBytes = accessibleBytes,
              accessibleCachePaths = accessiblePaths
            )
          }
        }.awaitAll().filterNotNull()
      }

      results.sortedWith(
        compareByDescending<InstalledAppInfo> { it.totalMeasuredBytes ?: -1L }
          .thenBy { it.appName.lowercase() }
      )
    }

  suspend fun clearAccessibleAppCaches(apps: List<InstalledAppInfo>): Pair<Int, Long> =
    withContext(Dispatchers.IO) {
      var clearedApps = 0
      var reclaimedBytes = 0L
      for (app in apps) {
        var appCleared = false
        for (path in app.accessibleCachePaths) {
          val dir = File(path)
          if (dir.exists()) {
            val bytes = deleteDirContents(dir)
            if (bytes > 0L) {
              reclaimedBytes += bytes
              appCleared = true
            }
          }
        }
        if (appCleared) clearedApps++
      }
      clearedApps to reclaimedBytes
    }

  private fun measureDirBytes(dir: File): Long {
    var total = 0L
    val children = dir.listFiles() ?: return 0L
    for (child in children) {
      total += if (child.isDirectory) measureDirBytes(child) else child.length()
    }
    return total
  }

  private fun deleteDirContents(dir: File): Long {
    var deletedBytes = 0L
    val children = dir.listFiles() ?: return 0L
    for (child in children) {
      if (child.isDirectory) {
        deletedBytes += deleteDirContents(child)
        child.delete()
      } else {
        val len = child.length()
        if (child.delete()) {
          deletedBytes += len
        }
      }
    }
    return deletedBytes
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
