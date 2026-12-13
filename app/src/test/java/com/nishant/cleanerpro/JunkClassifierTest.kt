package com.nishant.cleanerpro

import com.nishant.cleanerpro.domain.model.FileCategory
import com.nishant.cleanerpro.domain.model.RiskClassification
import com.nishant.cleanerpro.engine.JunkClassifier
import org.junit.Assert.assertEquals
import org.junit.Test

class JunkClassifierTest {

  private val now = 1_750_000_000_000L
  private val fiftyMb = 50L * 1024L * 1024L

  @Test
  fun `personal camera photo is always protected even if large or old`() {
    val decision = JunkClassifier.classify(
      name = "IMG_20230101_120000.jpg",
      extension = "jpg",
      parentPath = "/storage/emulated/0/DCIM/Camera",
      sizeBytes = 75L * 1024L * 1024L,
      modifiedAtMillis = now - 400L * 86_400_000L,
      mimeType = "image/jpeg",
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(FileCategory.IMAGES, decision.category)
    assertEquals(RiskClassification.PROTECTED, decision.risk)
  }

  @Test
  fun `document pdf in downloads is protected and never marked safe junk`() {
    val decision = JunkClassifier.classify(
      name = "Tax_Return_2025.pdf",
      extension = "pdf",
      parentPath = "/storage/emulated/0/Download",
      sizeBytes = 2_000_000L,
      modifiedAtMillis = now - 120L * 86_400_000L,
      mimeType = "application/pdf",
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(FileCategory.DOCUMENTS, decision.category)
    assertEquals(RiskClassification.PROTECTED, decision.risk)
  }

  @Test
  fun `tmp file and empty directory are safe candidates`() {
    val tmp = JunkClassifier.classify(
      name = "export_cache.tmp",
      extension = "tmp",
      parentPath = "/storage/emulated/0/Download",
      sizeBytes = 1024L,
      modifiedAtMillis = now - 5L * 86_400_000L,
      mimeType = null,
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(FileCategory.TEMP_CACHE, tmp.category)
    assertEquals(RiskClassification.SAFE_CANDIDATE, tmp.risk)

    val emptyDir = JunkClassifier.classify(
      name = "OldExportFolder",
      extension = "",
      parentPath = "/storage/emulated/0/Download",
      sizeBytes = 0L,
      modifiedAtMillis = now,
      mimeType = null,
      isDirectory = true,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(FileCategory.EMPTY_DIRS, emptyDir.category)
    assertEquals(RiskClassification.SAFE_CANDIDATE, emptyDir.risk)
  }

  @Test
  fun `old unknown download and apk require review`() {
    val apk = JunkClassifier.classify(
      name = "installer.apk",
      extension = "apk",
      parentPath = "/storage/emulated/0/Download",
      sizeBytes = 25_000_000L,
      modifiedAtMillis = now - 60L * 86_400_000L,
      mimeType = "application/vnd.android.package-archive",
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(FileCategory.APK_INSTALLERS, apk.category)
    assertEquals(RiskClassification.REVIEW_REQUIRED, apk.risk)

    val oldBin = JunkClassifier.classify(
      name = "firmware_dump.bin",
      extension = "bin",
      parentPath = "/storage/emulated/0/Download",
      sizeBytes = 12_000_000L,
      modifiedAtMillis = now - 45L * 86_400_000L,
      mimeType = "application/octet-stream",
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(RiskClassification.REVIEW_REQUIRED, oldBin.risk)
  }
}
