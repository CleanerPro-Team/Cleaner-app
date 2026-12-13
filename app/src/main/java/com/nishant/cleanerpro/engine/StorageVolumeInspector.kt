package com.nishant.cleanerpro.engine

import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import com.nishant.cleanerpro.domain.model.StorageVolumeInfo
import java.util.UUID

class StorageVolumeInspector(private val context: Context) {

  fun inspectVolumes(): List<StorageVolumeInfo> {
    val results = mutableListOf<StorageVolumeInfo>()
    val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && storageManager != null) {
      val statsManager =
        context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
      val volumes = storageManager.storageVolumes

      for (volume in volumes) {
        val label = volume.getDescription(context)?.takeIf { it.isNotBlank() }
          ?: if (volume.isPrimary) "Internal Shared Storage" else "External Volume"
        val volumePath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          volume.directory?.absolutePath
        } else if (volume.isPrimary) {
          Environment.getExternalStorageDirectory().absolutePath
        } else {
          null
        }

        val uuid: UUID? = parseVolumeUuid(volume.uuid, volume.isPrimary)
        var totalBytes = 0L
        var freeBytes = 0L
        var source = "Unavailable"

        if (statsManager != null && uuid != null) {
          try {
            totalBytes = statsManager.getTotalBytes(uuid)
            freeBytes = statsManager.getFreeBytes(uuid)
            source = "StorageStatsManager"
          } catch (_: Exception) {
            // Fall through to StatFs
          }
        }

        if (totalBytes <= 0L) {
          val statPath = volumePath ?: if (volume.isPrimary) {
            Environment.getDataDirectory().absolutePath
          } else {
            null
          }
          if (statPath != null) {
            try {
              val statFs = StatFs(statPath)
              totalBytes = statFs.totalBytes
              freeBytes = statFs.availableBytes
              source = "StatFs"
            } catch (_: Exception) {
              // Volume unmounted or unreadable
            }
          }
        }

        if (totalBytes > 0L) {
          val usedBytes = (totalBytes - freeBytes).coerceAtLeast(0L)
          results.add(
            StorageVolumeInfo(
              id = volume.uuid ?: if (volume.isPrimary) "primary" else label,
              label = label,
              path = volumePath,
              isPrimary = volume.isPrimary,
              isRemovable = volume.isRemovable,
              totalBytes = totalBytes,
              freeBytes = freeBytes,
              usedBytes = usedBytes,
              measurementSource = source
            )
          )
        }
      }
    }

    if (results.isEmpty()) {
      try {
        val dataDir = Environment.getDataDirectory()
        val statFs = StatFs(dataDir.absolutePath)
        val total = statFs.totalBytes
        val free = statFs.availableBytes
        results.add(
          StorageVolumeInfo(
            id = "primary",
            label = "Internal Storage",
            path = Environment.getExternalStorageDirectory().absolutePath,
            isPrimary = true,
            isRemovable = false,
            totalBytes = total,
            freeBytes = free,
            usedBytes = (total - free).coerceAtLeast(0L),
            measurementSource = "StatFs"
          )
        )
      } catch (_: Exception) {
        // Leave empty if StatFs is inaccessible
      }
    }

    return results
  }

  fun primaryFreeBytes(): Long =
    inspectVolumes().firstOrNull { it.isPrimary }?.freeBytes ?: 0L

  private fun parseVolumeUuid(uuidStr: String?, isPrimary: Boolean): UUID? {
    if (isPrimary && uuidStr.isNullOrBlank()) {
      return StorageManager.UUID_DEFAULT
    }
    if (uuidStr.isNullOrBlank()) return null
    return try {
      UUID.fromString(uuidStr)
    } catch (_: IllegalArgumentException) {
      if (isPrimary) StorageManager.UUID_DEFAULT else null
    }
  }
}
