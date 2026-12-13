package com.nishant.cleanerpro

import com.nishant.cleanerpro.domain.model.FileCategory
import com.nishant.cleanerpro.domain.model.RiskClassification
import com.nishant.cleanerpro.engine.JunkClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
  fun `blank zero byte file, hidden thumbnail cache, and empty directory are safe candidates`() {
    val blank = JunkClassifier.classify(
      name = "broken_export.dat",
      extension = "dat",
      parentPath = "/storage/emulated/0/Download",
      sizeBytes = 0L,
      modifiedAtMillis = now - 2L * 86_400_000L,
      mimeType = null,
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(FileCategory.BLANK_CORRUPTED, blank.category)
    assertEquals(RiskClassification.SAFE_CANDIDATE, blank.risk)
    assertTrue(blank.cleanupScore >= 90)

    val thumbCache = JunkClassifier.classify(
      name = ".thumbdata4--123",
      extension = "",
      parentPath = "/storage/emulated/0/DCIM/.thumbnails",
      sizeBytes = 5_000_000L,
      modifiedAtMillis = now - 5L * 86_400_000L,
      mimeType = null,
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(FileCategory.TEMP_CACHE, thumbCache.category)
    assertEquals(RiskClassification.SAFE_CANDIDATE, thumbCache.risk)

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
  fun `old screenshot and old download are categorized cleanly for review`() {
    val oldShot = JunkClassifier.classify(
      name = "Screenshot_20250101-1010.png",
      extension = "png",
      parentPath = "/storage/emulated/0/Pictures/Screenshots",
      sizeBytes = 1_200_000L,
      modifiedAtMillis = now - 45L * 86_400_000L,
      mimeType = "image/png",
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      screenshotAgeDays = 30,
      nowMillis = now
    )
    assertEquals(FileCategory.SCREENSHOTS, oldShot.category)
    assertEquals(RiskClassification.REVIEW_REQUIRED, oldShot.risk)

    val oldDl = JunkClassifier.classify(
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
    assertEquals(FileCategory.OLD_DOWNLOADS, oldDl.category)
    assertEquals(RiskClassification.REVIEW_REQUIRED, oldDl.risk)
  }

  @Test
  fun `screen recordings and whatsapp media are categorized accurately`() {
    val recording = JunkClassifier.classify(
      name = "Screen_Recording_20250101.mp4",
      extension = "mp4",
      parentPath = "/storage/emulated/0/Movies/Screen recordings",
      sizeBytes = 64_000_000L,
      modifiedAtMillis = now - 10L * 86_400_000L,
      mimeType = "video/mp4",
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(FileCategory.SCREEN_RECORDINGS, recording.category)
    assertEquals(RiskClassification.REVIEW_REQUIRED, recording.risk)

    val waMedia = JunkClassifier.classify(
      name = "IMG-20250101-WA0001.jpg",
      extension = "jpg",
      parentPath = "/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/Sent",
      sizeBytes = 420_000L,
      modifiedAtMillis = now - 25L * 86_400_000L,
      mimeType = "image/jpeg",
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(FileCategory.WHATSAPP_MEDIA, waMedia.category)
    assertEquals(RiskClassification.REVIEW_REQUIRED, waMedia.risk)
  }
}
