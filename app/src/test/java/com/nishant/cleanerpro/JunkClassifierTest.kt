package com.nishant.cleanerpro

import com.nishant.cleanerpro.domain.model.AccessSource
import com.nishant.cleanerpro.domain.model.FileCategory
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import com.nishant.cleanerpro.domain.model.RiskClassification
import com.nishant.cleanerpro.engine.DetectedSignature
import com.nishant.cleanerpro.engine.JunkClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JunkClassifierTest {

  private val now = 1_750_000_000_000L
  private val fiftyMb = 50L * 1024L * 1024L

  @Test
  fun `personal photos are strictly protected even if zero byte or in cache`() {
    val cameraPhoto = JunkClassifier.classify(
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
    assertEquals(FileCategory.IMAGES, cameraPhoto.category)
    assertEquals(RiskClassification.PROTECTED, cameraPhoto.risk)

    val heicInCache = JunkClassifier.classify(
      name = "portrait_zero.heic",
      extension = "heic",
      parentPath = "/storage/emulated/0/AppData/cache",
      sizeBytes = 0L,
      modifiedAtMillis = now - 60L * 86_400_000L,
      mimeType = "image/heic",
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(FileCategory.IMAGES, heicInCache.category)
    assertEquals(RiskClassification.PROTECTED, heicInCache.risk)
  }

  @Test
  fun `personal videos, documents, archives, apks, and creative projects are protected`() {
    val video = JunkClassifier.classify(
      name = "Family_Trip.mp4",
      extension = "mp4",
      parentPath = "/storage/emulated/0/Movies",
      sizeBytes = 120L * 1024L * 1024L,
      modifiedAtMillis = now - 90L * 86_400_000L,
      mimeType = "video/mp4",
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(RiskClassification.PROTECTED, video.risk)

    val pdf = JunkClassifier.classify(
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
    assertEquals(FileCategory.DOCUMENTS, pdf.category)
    assertEquals(RiskClassification.PROTECTED, pdf.risk)

    val docx = JunkClassifier.classify(
      name = "Contract_Draft.docx",
      extension = "docx",
      parentPath = "/storage/emulated/0/temp",
      sizeBytes = 0L,
      modifiedAtMillis = now - 30L * 86_400_000L,
      mimeType = null,
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(FileCategory.DOCUMENTS, docx.category)
    assertEquals(RiskClassification.PROTECTED, docx.risk)

    val archive = JunkClassifier.classify(
      name = "Wedding_Photos_Archive.zip",
      extension = "zip",
      parentPath = "/storage/emulated/0/Download",
      sizeBytes = 500_000_000L,
      modifiedAtMillis = now - 200L * 86_400_000L,
      mimeType = "application/zip",
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(FileCategory.ARCHIVES, archive.category)
    assertEquals(RiskClassification.PROTECTED, archive.risk)

    val apk = JunkClassifier.classify(
      name = "CleanerPro_v1.0.4.apk",
      extension = "apk",
      parentPath = "/storage/emulated/0/Download",
      sizeBytes = 25_000_000L,
      modifiedAtMillis = now - 100L * 86_400_000L,
      mimeType = "application/vnd.android.package-archive",
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(FileCategory.APK_INSTALLERS, apk.category)
    assertEquals(RiskClassification.PROTECTED, apk.risk)

    val psd = JunkClassifier.classify(
      name = "Brand_Banner.psd",
      extension = "psd",
      parentPath = "/storage/emulated/0/Projects",
      sizeBytes = 85_000_000L,
      modifiedAtMillis = now - 60L * 86_400_000L,
      mimeType = null,
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(RiskClassification.PROTECTED, psd.risk)
  }

  @Test
  fun `tmp and cache files require verified cache dir AND active-use age guard`() {
    val verifiedStaleTmp = JunkClassifier.classify(
      name = "render_buffer.tmp",
      extension = "tmp",
      parentPath = "/storage/emulated/0/MyApp/cache",
      sizeBytes = 2_048_000L,
      modifiedAtMillis = now - 5L * 3_600_000L,
      mimeType = null,
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(FileCategory.TEMP_CACHE, verifiedStaleTmp.category)
    assertEquals(RiskClassification.SAFE_CANDIDATE, verifiedStaleTmp.risk)
    assertTrue(verifiedStaleTmp.cleanupScore >= 85)

    // Same .tmp inside active window (< 2h) must stay PROTECTED
    val activeTmp = JunkClassifier.classify(
      name = "render_buffer.tmp",
      extension = "tmp",
      parentPath = "/storage/emulated/0/MyApp/cache",
      sizeBytes = 2_048_000L,
      modifiedAtMillis = now - 15L * 60_000L,
      mimeType = null,
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(RiskClassification.PROTECTED, activeTmp.risk)

    // Same .tmp inside Download/Documents or unknown user folder must NEVER be SAFE_CANDIDATE
    val userDirTmp = JunkClassifier.classify(
      name = "notes_draft.tmp",
      extension = "tmp",
      parentPath = "/storage/emulated/0/Documents/Work",
      sizeBytes = 4096L,
      modifiedAtMillis = now - 10L * 86_400_000L,
      mimeType = null,
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(RiskClassification.PROTECTED, userDirTmp.risk)

    val unknownUserTmp = JunkClassifier.classify(
      name = "export.temp",
      extension = "temp",
      parentPath = "/storage/emulated/0/CustomUserFolder",
      sizeBytes = 4096L,
      modifiedAtMillis = now - 10L * 86_400_000L,
      mimeType = null,
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(RiskClassification.PROTECTED, unknownUserTmp.risk)
  }

  @Test
  fun `hidden thumbnail cache and verified empty cache subdir are safe while empty user folders stay protected`() {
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

    val emptyUserFolder = JunkClassifier.classify(
      name = "NewProjectFolder",
      extension = "",
      parentPath = "/storage/emulated/0/Download",
      sizeBytes = 0L,
      modifiedAtMillis = now - 10L * 86_400_000L,
      mimeType = null,
      isDirectory = true,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(FileCategory.EMPTY_DIRS, emptyUserFolder.category)
    assertEquals(RiskClassification.PROTECTED, emptyUserFolder.risk)

    val emptyCacheSubdir = JunkClassifier.classify(
      name = "stale_cache_bucket",
      extension = "",
      parentPath = "/storage/emulated/0/AppData/cache",
      sizeBytes = 0L,
      modifiedAtMillis = now - 10L * 86_400_000L,
      mimeType = null,
      isDirectory = true,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(FileCategory.EMPTY_DIRS, emptyCacheSubdir.category)
    assertEquals(RiskClassification.SAFE_CANDIDATE, emptyCacheSubdir.risk)
  }

  @Test
  fun `active partial downloads are protected until stale for 24 hours`() {
    val activeCrdownload = JunkClassifier.classify(
      name = "ubuntu.iso.crdownload",
      extension = "crdownload",
      parentPath = "/storage/emulated/0/Download",
      sizeBytes = 350_000_000L,
      modifiedAtMillis = now - 2L * 3_600_000L,
      mimeType = null,
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(RiskClassification.PROTECTED, activeCrdownload.risk)

    val staleCrdownload = JunkClassifier.classify(
      name = "abandoned.part",
      extension = "part",
      parentPath = "/storage/emulated/0/Download",
      sizeBytes = 12_000_000L,
      modifiedAtMillis = now - 30L * 3_600_000L,
      mimeType = null,
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(FileCategory.BLANK_CORRUPTED, staleCrdownload.category)
    assertEquals(RiskClassification.SAFE_CANDIDATE, staleCrdownload.risk)
  }

  @Test
  fun `disguised magic byte headers inside tmp or cache extensions are always protected`() {
    val disguisedJpeg = JunkClassifier.classify(
      name = "private_backup.tmp",
      extension = "tmp",
      parentPath = "/storage/emulated/0/AppData/cache",
      sizeBytes = 1_500_000L,
      modifiedAtMillis = now - 10L * 86_400_000L,
      mimeType = null,
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now,
      headerSignature = DetectedSignature.JPEG_IMAGE
    )
    assertEquals(RiskClassification.PROTECTED, disguisedJpeg.risk)

    val disguisedPdf = JunkClassifier.classify(
      name = "statement.cache",
      extension = "cache",
      parentPath = "/storage/emulated/0/AppData/cache",
      sizeBytes = 420_000L,
      modifiedAtMillis = now - 10L * 86_400_000L,
      mimeType = null,
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now,
      headerSignature = DetectedSignature.PDF_DOC
    )
    assertEquals(RiskClassification.PROTECTED, disguisedPdf.risk)
  }

  @Test
  fun `unknown extensions and zero byte unknown files are protected`() {
    val zeroByteDat = JunkClassifier.classify(
      name = "key_marker.dat",
      extension = "dat",
      parentPath = "/storage/emulated/0/Download",
      sizeBytes = 0L,
      modifiedAtMillis = now - 5L * 86_400_000L,
      mimeType = null,
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(RiskClassification.PROTECTED, zeroByteDat.risk)

    val zeroByteCacheTmp = JunkClassifier.classify(
      name = "dead_lock.tmp",
      extension = "tmp",
      parentPath = "/storage/emulated/0/MyApp/cache",
      sizeBytes = 0L,
      modifiedAtMillis = now - 5L * 3_600_000L,
      mimeType = null,
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(FileCategory.BLANK_CORRUPTED, zeroByteCacheTmp.category)
    assertEquals(RiskClassification.SAFE_CANDIDATE, zeroByteCacheTmp.risk)
  }

  @Test
  fun `old screenshot, screen recording, and whatsapp media are categorized for tabs but remain protected`() {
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
    assertEquals(RiskClassification.PROTECTED, oldShot.risk)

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
    assertEquals(RiskClassification.PROTECTED, recording.risk)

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
    assertEquals(RiskClassification.PROTECTED, waMedia.risk)
  }

  @Test
  fun `whatsapp encrypted backups and database backups are strictly protected`() {
    val crypt14 = JunkClassifier.classify(
      name = "msgstore.db.crypt14",
      extension = "crypt14",
      parentPath = "/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Databases",
      sizeBytes = 42_000_000L,
      modifiedAtMillis = now - 90L * 86_400_000L,
      mimeType = null,
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now
    )
    assertEquals(RiskClassification.PROTECTED, crypt14.risk)
    assertEquals(0, crypt14.cleanupScore)

    val sqliteBak = JunkClassifier.classify(
      name = "contacts_backup.bak",
      extension = "bak",
      parentPath = "/storage/emulated/0/Download",
      sizeBytes = 4_000_000L,
      modifiedAtMillis = now - 40L * 86_400_000L,
      mimeType = null,
      isDirectory = false,
      largeFileThresholdBytes = fiftyMb,
      oldDownloadThresholdDays = 30,
      nowMillis = now,
      headerSignature = DetectedSignature.SQLITE_DB
    )
    assertEquals(RiskClassification.PROTECTED, sqliteBak.risk)
    assertEquals(0, sqliteBak.cleanupScore)
  }

  @Test
  fun `filterBatchSelectable selects only verified safe candidates in a mixed folder`() {
    fun makeItem(name: String, ext: String, dir: String, risk: RiskClassification, cat: FileCategory): IndexedFileItem =
      IndexedFileItem(
        uniqueKey = "fs:$dir/$name",
        name = name,
        extension = ext,
        sizeBytes = 1024L,
        parentPath = dir,
        fullPathOrUri = "$dir/$name",
        contentUri = null,
        modifiedAtMillis = now - 86_400_000L,
        mimeType = null,
        category = cat,
        accessSource = AccessSource.DIRECT_FILESYSTEM,
        isDirectory = false,
        riskClassification = risk,
        riskReason = "test"
      )

    val mixed = listOf(
      makeItem("old.log", "log", "/storage/emulated/0/cache", RiskClassification.SAFE_CANDIDATE, FileCategory.TEMP_CACHE),
      makeItem("photo.jpg", "jpg", "/storage/emulated/0/DCIM", RiskClassification.PROTECTED, FileCategory.IMAGES),
      makeItem("invoice.pdf", "pdf", "/storage/emulated/0/Download", RiskClassification.PROTECTED, FileCategory.DOCUMENTS),
      makeItem("shot.png", "png", "/storage/emulated/0/Pictures/Screenshots", RiskClassification.REVIEW_REQUIRED, FileCategory.SCREENSHOTS),
      makeItem("installer.apk", "apk", "/storage/emulated/0/Download", RiskClassification.PROTECTED, FileCategory.APK_INSTALLERS),
      makeItem("stale.tmp", "tmp", "/storage/emulated/0/temp", RiskClassification.SAFE_CANDIDATE, FileCategory.TEMP_CACHE)
    )

    val selected = JunkClassifier.filterBatchSelectable(mixed)
    assertEquals(listOf("old.log", "stale.tmp"), selected.map { it.name })
  }
}
