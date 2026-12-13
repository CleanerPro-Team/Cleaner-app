package com.nishant.cleanerpro.engine

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.nishant.cleanerpro.domain.model.ApkMetadata
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class ApkInspector(private val context: Context) {

  suspend fun inspectApks(apkItems: List<IndexedFileItem>): List<ApkMetadata> =
    withContext(Dispatchers.IO) {
      apkItems.map { inspectSingleApk(it) }
    }

  private fun inspectSingleApk(item: IndexedFileItem): ApkMetadata {
    val pm = context.packageManager
    var tempFile: File? = null
    return try {
      val archivePath = resolveArchiveFilePath(item)?.also {
        if (it.startsWith(context.cacheDir.absolutePath)) {
          tempFile = File(it)
        }
      }

      if (archivePath == null) {
        return ApkMetadata(
          fileItem = item,
          packageName = null,
          appLabel = item.name,
          versionName = null,
          versionCode = null,
          minSdk = null,
          targetSdk = null,
          isAlreadyInstalled = false,
          installedVersionCode = null,
          statusSummary = "Archive metadata unavailable (read access limited)"
        )
      }

      val pkgInfo = getArchiveInfo(pm, archivePath)
      if (pkgInfo == null) {
        return ApkMetadata(
          fileItem = item,
          packageName = null,
          appLabel = item.name,
          versionName = null,
          versionCode = null,
          minSdk = null,
          targetSdk = null,
          isAlreadyInstalled = false,
          installedVersionCode = null,
          statusSummary = "Corrupted or split bundle (.apks/.xapk)"
        )
      }

      val appInfo = pkgInfo.applicationInfo?.apply {
        sourceDir = archivePath
        publicSourceDir = archivePath
      }
      val label = appInfo?.loadLabel(pm)?.toString() ?: item.name
      val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        pkgInfo.longVersionCode
      } else {
        @Suppress("DEPRECATION")
        pkgInfo.versionCode.toLong()
      }

      val installedInfo = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          pm.getPackageInfo(pkgInfo.packageName, PackageManager.PackageInfoFlags.of(0L))
        } else {
          @Suppress("DEPRECATION")
          pm.getPackageInfo(pkgInfo.packageName, 0)
        }
      } catch (_: Exception) {
        null
      }

      val installedCode = installedInfo?.let {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) it.longVersionCode
        else {
          @Suppress("DEPRECATION")
          it.versionCode.toLong()
        }
      }

      val statusSummary = when {
        installedCode == null -> "Not currently installed"
        installedCode > versionCode -> "Older installer (v$installedCode installed)"
        installedCode == versionCode -> "Already installed (same version)"
        else -> "Update installer (v$installedCode installed)"
      }

      ApkMetadata(
        fileItem = item,
        packageName = pkgInfo.packageName,
        appLabel = label,
        versionName = pkgInfo.versionName,
        versionCode = versionCode,
        minSdk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) appInfo?.minSdkVersion else null,
        targetSdk = appInfo?.targetSdkVersion,
        isAlreadyInstalled = installedCode != null,
        installedVersionCode = installedCode,
        statusSummary = statusSummary
      )
    } finally {
      tempFile?.delete()
    }
  }

  private fun resolveArchiveFilePath(item: IndexedFileItem): String? {
    val file = File(item.fullPathOrUri)
    if (file.exists() && file.canRead() && file.isFile) {
      return file.absolutePath
    }
    val uriStr = item.contentUri ?: return null
    return try {
      val tmp = File(context.cacheDir, "inspect_${item.uniqueKey.hashCode()}.apk")
      context.contentResolver.openInputStream(Uri.parse(uriStr))?.use { input ->
        FileOutputStream(tmp).use { output ->
          input.copyTo(output)
        }
      } ?: return null
      tmp.absolutePath
    } catch (_: Exception) {
      null
    }
  }

  private fun getArchiveInfo(pm: PackageManager, path: String): PackageInfo? {
    return try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getPackageArchiveInfo(path, PackageManager.PackageInfoFlags.of(0L))
      } else {
        @Suppress("DEPRECATION")
        pm.getPackageArchiveInfo(path, 0)
      }
    } catch (_: Exception) {
      null
    }
  }
}
