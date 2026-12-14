package com.nishant.cleanerpro.engine

import android.app.ActivityManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import com.nishant.cleanerpro.domain.model.DeviceIntelligenceSnapshot
import com.nishant.cleanerpro.domain.model.StorageVolumeInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import kotlin.math.roundToInt

data class ComputedRamMetrics(
  val totalBytes: Long,
  val availBytes: Long,
  val usedBytes: Long,
  val thresholdBytes: Long,
  val pressurePercent: Int,
  val statusLabel: String,
  val advertisedTierLabel: String
)

object RamMath {
  private val standardRamTiersGb = listOf(1, 2, 3, 4, 6, 8, 12, 16, 24, 32)

  fun computeMetrics(
    totalBytes: Long,
    availBytes: Long,
    thresholdBytes: Long,
    isLowMemory: Boolean
  ): ComputedRamMetrics {
    val safeTotal = totalBytes.coerceAtLeast(0L)
    val safeAvail = availBytes.coerceIn(0L, safeTotal)
    val safeUsed = (safeTotal - safeAvail).coerceAtLeast(0L)
    val safeThreshold = thresholdBytes.coerceIn(0L, safeTotal)
    val pressurePct = if (safeTotal > 0L) {
      ((safeUsed.toDouble() / safeTotal.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
    } else {
      0
    }
    val status = when {
      safeTotal <= 0L -> "Unavailable"
      isLowMemory || safeAvail <= safeThreshold -> "Low Memory"
      pressurePct >= 85 -> "High Pressure"
      pressurePct >= 65 -> "Moderate"
      else -> "Healthy"
    }
    val tierGb = inferAdvertisedTierGb(safeTotal)
    val tierLabel = if (tierGb != null) {
      "$tierGb GB physical tier (OS reserves GPU/modem)"
    } else {
      "Kernel-accessible RAM"
    }
    return ComputedRamMetrics(
      totalBytes = safeTotal,
      availBytes = safeAvail,
      usedBytes = safeUsed,
      thresholdBytes = safeThreshold,
      pressurePercent = pressurePct,
      statusLabel = status,
      advertisedTierLabel = tierLabel
    )
  }

  fun inferAdvertisedTierGb(kernelTotalBytes: Long): Int? {
    if (kernelTotalBytes <= 0L) return null
    val giB = kernelTotalBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
    return standardRamTiersGb.firstOrNull { tier -> giB <= tier + 0.35 }
  }
}

class DeviceIntelligenceEngine(
  private val context: Context,
  private val permissionChecker: PermissionChecker
) {

  suspend fun captureSnapshot(primaryVolume: StorageVolumeInfo?): DeviceIntelligenceSnapshot =
    withContext(Dispatchers.IO) {
      val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
      val memInfo = ActivityManager.MemoryInfo()
      am?.getMemoryInfo(memInfo)

      val procMemTotalBytes = if (memInfo.totalMem <= 0L) readProcMemTotalBytes() else 0L
      val effectiveTotalRam = if (memInfo.totalMem > 0L) memInfo.totalMem else procMemTotalBytes
      val ramMetrics = RamMath.computeMetrics(
        totalBytes = effectiveTotalRam,
        availBytes = memInfo.availMem,
        thresholdBytes = memInfo.threshold,
        isLowMemory = memInfo.lowMemory
      )

      val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
      val abis = Build.SUPPORTED_ABIS.joinToString(", ").ifBlank { "ARM64" }
      val cpuHw = readCpuHardwareLabel()
      val cpuMaxMhz = readCpuFreqKhz("/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_max_freq")?.div(1000)
      val cpuCurMhz = readCpuFreqKhz("/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq")?.div(1000)

      val batteryIntent = runCatching {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
      }.getOrNull()

      val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
      val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
      val batteryPct = if (level >= 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 0
      val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
      val tempC = tempTenths / 10f
      val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
      val statusInt = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        ?: BatteryManager.BATTERY_STATUS_UNKNOWN
      val plugInt = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
      val healthInt = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
        ?: BatteryManager.BATTERY_HEALTH_UNKNOWN
      val tech = batteryIntent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)?.ifBlank { "Li-ion" } ?: "Li-ion"

      val statusLabel = when (statusInt) {
        BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
        BatteryManager.BATTERY_STATUS_DISCHARGING -> "On Battery"
        BatteryManager.BATTERY_STATUS_FULL -> "Full"
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging"
        else -> "Unknown"
      }
      val plugLabel = when (plugInt) {
        BatteryManager.BATTERY_PLUGGED_AC -> "AC Adapter"
        BatteryManager.BATTERY_PLUGGED_USB -> "USB"
        BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
        else -> "Unplugged"
      }
      val healthLabel = when (healthInt) {
        BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Warm / Overheat"
        BatteryManager.BATTERY_HEALTH_DEAD -> "Degraded"
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
        BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
        else -> "Normal"
      }

      val (sotMillis, sotReason) = computeTodayScreenOnTimeMillis()

      val totalStorage = primaryVolume?.totalBytes ?: 0L
      val freeStorage = primaryVolume?.freeBytes ?: 0L
      val freePct = if (totalStorage > 0L) {
        ((freeStorage.toDouble() / totalStorage.toDouble()) * 100.0).toInt().coerceIn(0, 100)
      } else {
        0
      }
      val storageHealth = when {
        totalStorage <= 0L -> "Unavailable"
        freePct >= 25 -> "Healthy ($freePct% free)"
        freePct >= 12 -> "Moderate ($freePct% free)"
        else -> "Low Free Space ($freePct% free)"
      }

      DeviceIntelligenceSnapshot(
        ramTotalBytes = ramMetrics.totalBytes,
        ramAvailBytes = ramMetrics.availBytes,
        ramUsedBytes = ramMetrics.usedBytes,
        ramThresholdBytes = ramMetrics.thresholdBytes,
        ramPressurePercent = ramMetrics.pressurePercent,
        ramStatusLabel = ramMetrics.statusLabel,
        ramAdvertisedTierLabel = ramMetrics.advertisedTierLabel,
        isLowMemory = memInfo.lowMemory,
        cpuCores = cores,
        cpuHardware = cpuHw,
        cpuAbis = abis,
        cpuMaxFreqMhz = cpuMaxMhz,
        cpuCurFreqMhz = cpuCurMhz,
        batteryLevelPct = batteryPct,
        batteryTempCelsius = tempC,
        batteryVoltageMv = voltageMv,
        batteryStatusLabel = statusLabel,
        batteryPlugLabel = plugLabel,
        batteryHealthLabel = healthLabel,
        batteryTechnology = tech,
        screenOnTimeTodayMillis = sotMillis,
        screenOnStatsReason = sotReason,
        deviceModel = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
        androidVersionLabel = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        securityPatch = Build.VERSION.SECURITY_PATCH,
        storageHealthLabel = storageHealth,
        storageFreePercent = freePct
      )
    }

  private fun readProcMemTotalBytes(): Long {
    return runCatching {
      val line = File("/proc/meminfo").takeIf { it.canRead() }
        ?.useLines { lines -> lines.firstOrNull { it.startsWith("MemTotal:") } }
        ?: return@runCatching 0L
      val kb = line.replace(Regex("[^0-9]"), "").toLongOrNull() ?: 0L
      kb * 1024L
    }.getOrDefault(0L)
  }

  private fun readCpuHardwareLabel(): String {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val soc = Build.SOC_MODEL
      if (!soc.isNullOrBlank() && soc != Build.UNKNOWN) {
        return "${Build.SOC_MANUFACTURER} $soc".trim()
      }
    }
    val procLine = runCatching {
      File("/proc/cpuinfo").takeIf { it.canRead() }?.readLines()?.firstOrNull { line ->
        line.startsWith("Hardware", ignoreCase = true) || line.startsWith("model name", ignoreCase = true)
      }?.substringAfter(':')?.trim()
    }.getOrNull()
    return procLine?.takeIf { it.isNotBlank() } ?: Build.HARDWARE
  }

  private fun readCpuFreqKhz(path: String): Int? {
    return runCatching {
      File(path).takeIf { it.canRead() }?.readText()?.trim()?.toIntOrNull()
    }.getOrNull()
  }

  private fun computeTodayScreenOnTimeMillis(): Pair<Long?, String?> {
    if (!permissionChecker.hasUsageStatsPermission()) {
      return null to "Allow App Size Access to read real screen-on & app usage time"
    }
    val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
      ?: return null to "Usage stats unavailable"

    return runCatching {
      val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }
      val start = cal.timeInMillis
      val end = System.currentTimeMillis()
      val events = usm.queryEvents(start, end)
      val event = UsageEvents.Event()
      var totalInteractiveMs = 0L
      var lastInteractiveStart: Long? = null

      while (events.hasNextEvent()) {
        events.getNextEvent(event)
        when (event.eventType) {
          UsageEvents.Event.SCREEN_INTERACTIVE -> {
            if (lastInteractiveStart == null) lastInteractiveStart = event.timeStamp
          }
          UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
            val s = lastInteractiveStart
            if (s != null && event.timeStamp >= s) {
              totalInteractiveMs += (event.timeStamp - s)
              lastInteractiveStart = null
            }
          }
        }
      }
      val openStart = lastInteractiveStart
      if (openStart != null && end >= openStart) {
        totalInteractiveMs += (end - openStart)
      }
      totalInteractiveMs to null
    }.getOrElse {
      null to "Screen-on timeline unavailable on this Android build"
    }
  }
}
