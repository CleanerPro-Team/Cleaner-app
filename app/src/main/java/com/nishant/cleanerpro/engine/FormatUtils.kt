package com.nishant.cleanerpro.engine

import java.text.DecimalFormat
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

object FormatUtils {
  private val binaryUnits = arrayOf("B", "KiB", "MiB", "GiB", "TiB")
  private val decimalUnits = arrayOf("B", "KB", "MB", "GB", "TB")
  private val sizeFormatter = DecimalFormat("#,##0.##")
  private val storageFormatter = DecimalFormat("#,##0.#")
  private val integerFormatter = NumberFormat.getIntegerInstance(Locale.US)
  private val dateFormat = SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault())
  private val shortDateFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())

  /**
   * Formats byte sizes in IEC binary units (1024-based: KiB, MiB, GiB, TiB),
   * never conflating binary quantities with decimal GB.
   */
  fun formatBytes(bytes: Long): String = formatBinaryBytes(bytes)

  fun formatBinaryBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, binaryUnits.lastIndex)
    val value = bytes / 1024.0.pow(digitGroups.toDouble())
    return "${sizeFormatter.format(value)} ${binaryUnits[digitGroups]}"
  }

  /**
   * Formats storage capacities in decimal SI units (base 1000: KB, MB, GB, TB),
   * matching manufacturer / Android Settings device tier labels (e.g., 64,000,000,000 B -> "64 GB").
   */
  fun formatStorageBytes(bytes: Long): String = formatDecimalBytes(bytes)

  fun formatDecimalBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val digitGroups = (log10(bytes.toDouble()) / log10(1000.0)).toInt().coerceIn(0, decimalUnits.lastIndex)
    val value = bytes / 1000.0.pow(digitGroups.toDouble())
    return "${storageFormatter.format(value)} ${decimalUnits[digitGroups]}"
  }

  fun formatDualStorage(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    return "${formatBinaryBytes(bytes)} (${formatDecimalBytes(bytes)})"
  }

  fun formatExactBytes(bytes: Long): String = "${integerFormatter.format(bytes.coerceAtLeast(0L))} B"

  fun formatDateTime(millis: Long): String {
    if (millis <= 0L) return "Unknown"
    return dateFormat.format(Date(millis))
  }

  fun formatShortDate(millis: Long): String {
    if (millis <= 0L) return "Unknown"
    return shortDateFormat.format(Date(millis))
  }

  fun formatRelativeAgeDays(modifiedMillis: Long, nowMillis: Long = System.currentTimeMillis()): Int {
    if (modifiedMillis <= 0L || modifiedMillis > nowMillis) return 0
    return ((nowMillis - modifiedMillis) / (1000L * 60L * 60L * 24L)).toInt()
  }
}
