package com.nishant.cleanerpro

import com.nishant.cleanerpro.engine.FormatUtils
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatUtilsTest {

  @Test
  fun `formats binary byte sizes accurately in IEC units`() {
    assertEquals("0 B", FormatUtils.formatBytes(0L))
    assertEquals("512 B", FormatUtils.formatBytes(512L))
    assertEquals("1 KiB", FormatUtils.formatBytes(1024L))
    assertEquals("1.5 MiB", FormatUtils.formatBytes(1536L * 1024L))
    assertEquals("2 GiB", FormatUtils.formatBytes(2L * 1024L * 1024L * 1024L))
    assertEquals("4,096 B", FormatUtils.formatExactBytes(4096L))
  }

  @Test
  fun `formats device storage using decimal SI matching phone variant`() {
    assertEquals("64 GB", FormatUtils.formatStorageBytes(64_000_000_000L))
    assertEquals("128 GB", FormatUtils.formatStorageBytes(128_000_000_000L))
    assertEquals("18.4 GB", FormatUtils.formatStorageBytes(18_400_000_000L))
    assertEquals("1 GiB (1.1 GB)", FormatUtils.formatDualStorage(1024L * 1024L * 1024L))
  }

  @Test
  fun `computes relative age days without negative values`() {
    val now = 1_750_000_000_000L
    val tenDaysAgo = now - 10L * 86_400_000L
    assertEquals(10, FormatUtils.formatRelativeAgeDays(tenDaysAgo, now))
    assertEquals(0, FormatUtils.formatRelativeAgeDays(now + 5000L, now))
  }
}
