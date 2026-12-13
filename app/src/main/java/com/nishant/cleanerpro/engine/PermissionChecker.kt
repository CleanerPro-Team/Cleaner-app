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
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.nishant.cleanerpro.domain.model.PermissionSnapshot
import com.nishant.cleanerpro.domain.model.SafTreeGrant
import java.io.File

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
    val legacyGranted = if (sdk <= Build.VERSION_CODES.S_V2) {
      ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_EXTERNAL_STORAGE
      ) == PackageManager.PERMISSION_GRANTED
    } else {
      false
    }
    val mediaReadGranted = hasMediaReadPermissions()
    val usageGranted = hasUsageStatsPermission()
    val notifRequired = sdk >= Build.VERSION_CODES.TIRAMISU
    val notifGranted = NotificationHelper.hasNotificationPermission(context)

    val locations = buildList {
      if (allFilesGranted || legacyGranted) {
        @Suppress("DEPRECATION")
        val primaryExt = Environment.getExternalStorageDirectory()
        if (primaryExt.exists() && primaryExt.canRead()) {
          add("Internal Storage (${primaryExt.absolutePath})")
        }
      } else if (mediaReadGranted) {
        add("Device Media Library (Photos, Videos, Audio & Downloads)")
      }
      val sm = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && sm != null) {
        sm.storageVolumes.filter { it.isRemovable }.forEach { vol ->
          val dir = vol.directory
          if (dir != null && dir.exists() && dir.canRead()) {
            val label = vol.getDescription(context) ?: "SD Card"
            add("$label (${dir.absolutePath})")
          }
        }
      }
      if (safTrees.isNotEmpty()) {
        add("${safTrees.size} SAF Folder(s)")
      }
    }

    return PermissionSnapshot(
      androidVersion = sdk,
      isAllFilesAccessSupported = allFilesSupported,
      isAllFilesAccessGranted = allFilesGranted,
      isLegacyStorageRequired = legacyRequired,
      isLegacyStorageGranted = legacyGranted,
      isMediaReadGranted = mediaReadGranted,
      isUsageAccessGranted = usageGranted,
      isNotificationPermissionRequired = notifRequired,
      isNotificationPermissionGranted = notifGranted,
      grantedSafTrees = safTrees,
      accessibleLocations = locations
    )
  }

  fun hasMediaReadPermissions(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val img = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
      val vid = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
      val aud = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
      img || vid || aud
    } else {
      ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }
  }

  fun requiredRuntimeMediaPermissions(): Array<String> {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_AUDIO
      )
    } else {
      arrayOf(
        Manifest.permission.READ_EXTERNAL_STORAGE,
        Manifest.permission.WRITE_EXTERNAL_STORAGE
      )
    }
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

  /**
   * Launches the exact All Files Access screen for this app, falling back cleanly across
   * OEM Settings implementations if the per-app Settings action is missing.
   */
  fun launchAllFilesAccessSettings(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
    val candidates = listOf(
      Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}")),
      Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
      buildAppSettingsIntent()
    )
    for (intent in candidates) {
      intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      val ok = runCatching { context.startActivity(intent) }.isSuccess
      if (ok) return true
    }
    return false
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

  /**
   * Starts OpenDocumentTree inside Documents/ (which Android allows!) instead of Internal Storage root
   * or Download (which Android 11+ blocks with "Can't use this folder — To protect your privacy").
   */
  fun buildSafeSafInitialUri(): Uri? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
    return runCatching {
      DocumentsContract.buildDocumentUri(
        "com.android.externalstorage.documents",
        "primary:Documents"
      )
    }.getOrNull()
  }

  fun buildRemovableVolumeSafIntent(): Intent? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
    val sm = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager ?: return null
    val sdVol = sm.storageVolumes.firstOrNull { it.isRemovable } ?: return null
    return runCatching { sdVol.createOpenDocumentTreeIntent() }.getOrNull()
  }

  /**
   * Validates a SAF tree URI returned by the user and gives a helpful explanation if Android
   * returned a restricted system/root path.
   */
  fun validateSafTreeUri(uri: Uri): String? {
    val docId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull() ?: return null
    val normalized = docId.trim().lowercase()
    return when {
      normalized == "primary:" ->
        "Android blocks selecting the internal storage root. Enable Deep Storage Access in Settings instead, or pick a subfolder like Documents."
      normalized == "primary:download" || normalized == "primary:downloads" ->
        "Android 11+ restricts folder picking on Downloads for privacy. Enable Deep Storage Access to scan Downloads automatically."
      normalized.startsWith("primary:android/data") || normalized.startsWith("primary:android/obb") || normalized == "primary:android" ->
        "Protected app folders (Android/data & Android/obb) cannot be unlocked via folder picker on Android 11–16."
      else -> null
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

  fun isReadableDirectory(path: String): Boolean {
    val f = File(path)
    return f.exists() && f.isDirectory && f.canRead()
  }
}
