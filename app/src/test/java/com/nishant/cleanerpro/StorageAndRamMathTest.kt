package com.nishant.cleanerpro

import com.nishant.cleanerpro.engine.RamMath
import com.nishant.cleanerpro.engine.VolumeMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageAndRamMathTest {

  @Test
  fun `volume math maintains non-overlapping invariant without exceeding filesystem total`() {
    val total = 53_687_091_200L // ~50 GiB usable /data partition on a 64 GB device
    val free = 21_474_836_480L  // includes OS reserved
    val avail = 19_327_352_832L // user-available space

    val breakdown = VolumeMath.computeBreakdown(
      statFsTotalBytes = total,
      statFsFreeBytes = free,
      statFsAvailableBytes = avail
    )

    assertEquals(total, breakdown.filesystemTotalBytes)
    assertEquals(avail, breakdown.availableBytes)
    assertEquals(free - avail, breakdown.reservedBytes)
    assertEquals(total - free, breakdown.usedBytes)
    assertEquals(
      breakdown.filesystemTotalBytes,
      breakdown.usedBytes + breakdown.availableBytes + breakdown.reservedBytes
    )
    assertTrue(breakdown.usedBytes <= breakdown.filesystemTotalBytes)
    assertTrue(breakdown.availableBytes <= breakdown.filesystemTotalBytes)
  }

  @Test
  fun `volume math clamps inconsistent StatFs figures safely`() {
    val total = 10_000L
    val breakdown = VolumeMath.computeBreakdown(
      statFsTotalBytes = total,
      statFsFreeBytes = 12_500L, // edge case larger than total
      statFsAvailableBytes = 15_000L
    )
    assertEquals(total, breakdown.filesystemTotalBytes)
    assertEquals(total, breakdown.availableBytes)
    assertEquals(0L, breakdown.reservedBytes)
    assertEquals(0L, breakdown.usedBytes)
  }

  @Test
  fun `ram math calculates used, pressure percentage, status, and physical tier`() {
    val sixGbKernelTotal = 5_750_000_000L // ~5.35 GiB reported by Linux kernel on 6 GB phone
    val avail = 2_000_000_000L
    val threshold = 400_000_000L

    val metrics = RamMath.computeMetrics(
      totalBytes = sixGbKernelTotal,
      availBytes = avail,
      thresholdBytes = threshold,
      isLowMemory = false
    )

    assertEquals(sixGbKernelTotal - avail, metrics.usedBytes)
    assertEquals(65, metrics.pressurePercent)
    assertEquals("Moderate", metrics.statusLabel)
    assertEquals(6, RamMath.inferAdvertisedTierGb(sixGbKernelTotal))
    assertTrue(metrics.advertisedTierLabel.contains("6 GB"))
  }

  @Test
  fun `ram math detects low memory status when available drops below threshold`() {
    val fourGbTotal = 3_800_000_000L
    val metrics = RamMath.computeMetrics(
      totalBytes = fourGbTotal,
      availBytes = 250_000_000L,
      thresholdBytes = 350_000_000L,
      isLowMemory = true
    )
    assertEquals("Low Memory", metrics.statusLabel)
    assertEquals(4, RamMath.inferAdvertisedTierGb(fourGbTotal))
  }
}
