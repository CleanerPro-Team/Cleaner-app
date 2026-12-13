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
import java.security.MessageDigest

class ApkInspector(private val context: Context) {

  companion object {
    private val HIGH_RISK_APK_PERMISSIONS = mapOf(
      "android.permission.READ_SMS" to "Read SMS",
      "android.permission.RECEIVE_SMS" to "Receive SMS",
      "android.permission.SEND_SMS" to "Send SMS",
      "android.permission.READ_CALL_LOG" to "Read Call Logs",
      "android.permission.BIND_ACCESSIBILITY_SERVICE" to "Accessibility Service",
      "android.permission.SYSTEM_ALERT_WINDOW" to "Display Over Apps",
      "android.permission.REQUEST_INSTALL_PACKAGES" to "Install Other APKs",
      "android.permission.READ_CONTACTS" to "Read Contacts",
      "android.permission.RECORD_AUDIO" to "Record Microphone",
      "android.permission.ACCESS_BACKGROUND_LOCATION" to "Background Location"
    )
  }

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

      val reqPerms = pkgInfo.requestedPermissions?.toList().orEmpty()
      val sensitivePerms = reqPerms.mapNotNull { HIGH_RISK_APK_PERMISSIONS[it] }.distinct()
      val targetSdk = appInfo?.targetSdkVersion
      val signingSha256 = computeSignerSha256(pkgInfo)

      val securityWarning = buildList {
        if (targetSdk != null && targetSdk < 28) {
          add("Targets old Android API $targetSdk")
        }
        if (sensitivePerms.size >= 3) {
          add("Requests ${sensitivePerms.size} sensitive permissions (${sensitivePerms.take(3).joinToString(", ")})")
        }
        if ("android.permission.READ_SMS" in reqPerms && "android.permission.REQUEST_INSTALL_PACKAGES" in reqPerms) {
          add("High-risk permission combo (SMS + APK Installer)")
        }
      }.joinToString(" • ").ifBlank { null }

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
        targetSdk = targetSdk,
        isAlreadyInstalled = installedCode != null,
        installedVersionCode = installedCode,
        statusSummary = statusSummary,
        requestedPermissions = reqPerms,
        sensitivePermissions = sensitivePerms,
        securityWarning = securityWarning,
        signingSha256 = signingSha256
      )
    } finally {
      tempFile?.delete()
    }
  }

  private fun computeSignerSha256(pkgInfo: PackageInfo): String? {
    return runCatching {
      val rawBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val info = pkgInfo.signingInfo
        val certs = info?.apkContentsSigners ?: info?.signingCertificateHistory
        certs?.firstOrNull()?.toByteArray()
      } else {
        @Suppress("DEPRECATION")
        pkgInfo.signatures?.firstOrNull()?.toByteArray()
      } ?: return null
      MessageDigest.getInstance("SHA-256")
        .digest(rawBytes)
        .joinToString(":") { "%02X".format(it) }
    }.getOrNull()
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
    val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNING_CERTIFICATES
    } else {
      @Suppress("DEPRECATION")
      PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNATURES
    }
    return try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getPackageArchiveInfo(path, PackageManager.PackageInfoFlags.of(flags.toLong()))
      } else {
        @Suppress("DEPRECATION")
        pm.getPackageArchiveInfo(path, flags)
      }
    } catch (_: Exception) {
      null
    }
  }
}
