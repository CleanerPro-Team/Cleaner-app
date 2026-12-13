package com.nishant.cleanerpro.engine

import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

object FormatUtils {
  private val units = arrayOf("B", "KB", "MB", "GB", "TB")
  private val sizeFormatter = DecimalFormat("#,##0.##")
  private val storageFormatter = DecimalFormat("#,##0.#")
  private val dateFormat = SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault())
  private val shortDateFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())

  fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
    val value = bytes / 1024.0.pow(digitGroups.toDouble())
    return "${sizeFormatter.format(value)} ${units[digitGroups]}"
  }

  /**
   * Formats device storage capacity & free/used space in decimal SI (base 1000),
   * matching Android System Settings (e.g., 64,000,000,000 bytes -> "64 GB").
   */
  fun formatStorageBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val digitGroups = (log10(bytes.toDouble()) / log10(1000.0)).toInt().coerceIn(0, units.lastIndex)
    val value = bytes / 1000.0.pow(digitGroups.toDouble())
    return "${storageFormatter.format(value)} ${units[digitGroups]}"
  }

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
