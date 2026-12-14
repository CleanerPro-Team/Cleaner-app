package com.nishant.cleanerpro.engine

import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import com.nishant.cleanerpro.domain.model.StorageVolumeInfo
import java.io.File
import java.util.UUID

data class ComputedVolumeBreakdown(
  val filesystemTotalBytes: Long,
  val availableBytes: Long,
  val reservedBytes: Long,
  val usedBytes: Long
)

object VolumeMath {
  /**
   * Computes exact non-overlapping storage partition metrics from StatFs measurements.
   * Guarantee: usedBytes + availableBytes + reservedBytes == filesystemTotalBytes
   * and no component ever exceeds filesystemTotalBytes.
   */
  fun computeBreakdown(
    statFsTotalBytes: Long,
    statFsFreeBytes: Long,
    statFsAvailableBytes: Long
  ): ComputedVolumeBreakdown {
    val total = statFsTotalBytes.coerceAtLeast(0L)
    val available = statFsAvailableBytes.coerceIn(0L, total)
    val free = statFsFreeBytes.coerceIn(available, total)
    val reserved = (free - available).coerceAtLeast(0L)
    val used = (total - free).coerceAtLeast(0L)
    return ComputedVolumeBreakdown(
      filesystemTotalBytes = total,
      availableBytes = available,
      reservedBytes = reserved,
      usedBytes = used
    )
  }
}

class StorageVolumeInspector(private val context: Context) {

  fun inspectVolumes(): List<StorageVolumeInfo> {
    val results = mutableListOf<StorageVolumeInfo>()
    val seenIds = HashSet<String>()
    val seenCanonicalPaths = HashSet<String>()
    var primarySignature: Pair<Long, Long>? = null
    val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && storageManager != null) {
      val statsManager =
        context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
      // Primary volume first so clone/emulated volumes sharing /data are strictly deduplicated
      val volumes = storageManager.storageVolumes.sortedByDescending { it.isPrimary }

      for (volume in volumes) {
        if (!volume.isPrimary && !volume.isRemovable) {
          continue
        }

        val mountState = runCatching { volume.state }.getOrDefault(Environment.MEDIA_MOUNTED)
        val isMounted = mountState == Environment.MEDIA_MOUNTED || mountState == Environment.MEDIA_MOUNTED_READ_ONLY
        if (!volume.isPrimary && !isMounted) {
          continue
        }

        val label = volume.getDescription(context)?.takeIf { it.isNotBlank() }
          ?: if (volume.isPrimary) "Internal Shared Storage" else "SD / Removable Storage"

        val volumePath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          volume.directory?.absolutePath
        } else if (volume.isPrimary) {
          @Suppress("DEPRECATION")
          Environment.getExternalStorageDirectory().absolutePath
        } else {
          null
        }

        val canonicalVolPath = volumePath?.let { path ->
          runCatching { File(path).canonicalPath }.getOrDefault(path)
        }
        if (canonicalVolPath != null && !seenCanonicalPaths.add(canonicalVolPath)) {
          continue
        }

        // Measure actual filesystem blocks via StatFs first so total = used + avail + reserved holds strictly
        val statTarget = volumePath ?: if (volume.isPrimary) {
          Environment.getDataDirectory().absolutePath
        } else {
          null
        }
        var breakdown: ComputedVolumeBreakdown? = null
        var source = "Unavailable"

        if (statTarget != null) {
          try {
            val statFs = StatFs(statTarget)
            breakdown = VolumeMath.computeBreakdown(
              statFsTotalBytes = statFs.totalBytes,
              statFsFreeBytes = statFs.freeBytes,
              statFsAvailableBytes = statFs.availableBytes
            )
            source = "StatFs"
          } catch (_: Exception) {
            // Fall through to StorageStatsManager
          }
        }

        val uuid: UUID? = parseVolumeUuid(volume.uuid, volume.isPrimary)
        var hardwareNominalBytes: Long? = null
        if (statsManager != null && uuid != null) {
          try {
            val nominalTotal = statsManager.getTotalBytes(uuid)
            if (nominalTotal > 0L) {
              hardwareNominalBytes = nominalTotal
            }
            if (breakdown == null || breakdown.filesystemTotalBytes <= 0L) {
              val nominalFree = statsManager.getFreeBytes(uuid).coerceIn(0L, nominalTotal)
              breakdown = VolumeMath.computeBreakdown(
                statFsTotalBytes = nominalTotal,
                statFsFreeBytes = nominalFree,
                statFsAvailableBytes = nominalFree
              )
              source = "StorageStatsManager"
            }
          } catch (_: Exception) {
            // Unavailable on restricted volumes or older mounts
          }
        }

        val validBreakdown = breakdown?.takeIf { it.filesystemTotalBytes > 0L } ?: continue
        val normalizedId = if (volume.isPrimary) "primary" else (volume.uuid ?: volumePath ?: label)
        if (!seenIds.add(normalizedId)) continue

        val sig = validBreakdown.filesystemTotalBytes to validBreakdown.availableBytes
        if (volume.isPrimary) {
          primarySignature = sig
        } else if (primarySignature == sig) {
          continue
        }

        results.add(
          StorageVolumeInfo(
            id = normalizedId,
            label = label,
            path = volumePath,
            isPrimary = volume.isPrimary,
            isRemovable = volume.isRemovable,
            totalBytes = validBreakdown.filesystemTotalBytes,
            freeBytes = validBreakdown.availableBytes,
            usedBytes = validBreakdown.usedBytes,
            reservedBytes = validBreakdown.reservedBytes,
            hardwareNominalBytes = hardwareNominalBytes,
            mountState = mountState,
            measurementSource = source
          )
        )
      }
    }

    if (results.none { it.isPrimary }) {
      try {
        val dataDir = Environment.getDataDirectory()
        val statFs = StatFs(dataDir.absolutePath)
        val b = VolumeMath.computeBreakdown(
          statFsTotalBytes = statFs.totalBytes,
          statFsFreeBytes = statFs.freeBytes,
          statFsAvailableBytes = statFs.availableBytes
        )
        @Suppress("DEPRECATION")
        val extPath = Environment.getExternalStorageDirectory().absolutePath
        results.add(
          0,
          StorageVolumeInfo(
            id = "primary",
            label = "Internal Storage",
            path = extPath,
            isPrimary = true,
            isRemovable = false,
            totalBytes = b.filesystemTotalBytes,
            freeBytes = b.availableBytes,
            usedBytes = b.usedBytes,
            reservedBytes = b.reservedBytes,
            hardwareNominalBytes = null,
            mountState = Environment.getExternalStorageState(),
            measurementSource = "StatFs"
          )
        )
      } catch (_: Exception) {
        // Leave empty if inaccessible
      }
    }

    return results
  }

  fun primaryVolume(): StorageVolumeInfo? =
    inspectVolumes().let { list -> list.firstOrNull { it.isPrimary } ?: list.firstOrNull() }

  fun primaryFreeBytes(): Long = primaryVolume()?.freeBytes ?: 0L

  private fun parseVolumeUuid(uuidStr: String?, isPrimary: Boolean): UUID? {
    if (isPrimary) {
      return StorageManager.UUID_DEFAULT
    }
    if (uuidStr.isNullOrBlank()) return null
    return try {
      UUID.fromString(uuidStr)
    } catch (_: IllegalArgumentException) {
      null
    }
  }
}
