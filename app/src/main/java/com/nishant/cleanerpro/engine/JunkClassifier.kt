package com.nishant.cleanerpro.engine

import com.nishant.cleanerpro.domain.model.FileCategory
import com.nishant.cleanerpro.domain.model.RiskClassification
import java.util.Locale

data class ClassificationDecision(
  val category: FileCategory,
  val risk: RiskClassification,
  val reason: String,
  val cleanupScore: Int = 0
)

object JunkClassifier {
  private val imageExts = setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp", "raw", "dng")
  private val videoExts = setOf("mp4", "mkv", "mov", "avi", "webm", "3gp", "m4v")
  private val audioExts = setOf("mp3", "m4a", "wav", "flac", "ogg", "aac", "opus")
  private val documentExts = setOf(
    "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv", "rtf", "odt", "epub"
  )
  private val archiveExts = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz")
  private val apkExts = setOf("apk", "apks", "xapk", "apkm")
  private val tempExts = setOf("tmp", "temp", "bak", "chk", "dmp", "exo", "thumb", "cache")
  private val brokenDownloadExts = setOf("part", "crdownload", "partial", "download", "unconfirmed")
  private val junkExactNames = setOf("thumbs.db", ".ds_store", "desktop.ini", "ehthumbs.db", ".thumbdata3", ".thumbdata4")
  private val protectedExts = setOf("db", "sqlite", "sqlite3", "kdbx", "keystore", "jks", "pem", "key")
  private val protectedFolderTokens = listOf(
    "/dcim/camera",
    "/.ssh",
    "/.gnupg"
  )

  fun classify(
    name: String,
    extension: String,
    parentPath: String,
    sizeBytes: Long,
    modifiedAtMillis: Long,
    mimeType: String?,
    isDirectory: Boolean,
    largeFileThresholdBytes: Long,
    oldDownloadThresholdDays: Int,
    screenshotAgeDays: Int = 30,
    nowMillis: Long = System.currentTimeMillis()
  ): ClassificationDecision {
    val ext = extension.lowercase(Locale.ROOT)
    val lowerName = name.lowercase(Locale.ROOT)
    val lowerPath = parentPath.lowercase(Locale.ROOT)

    if (isDirectory) {
      val inProtectedPath = protectedFolderTokens.any { lowerPath.contains(it) } ||
        lowerPath.contains("/android/data") ||
        lowerPath.contains("/android/obb")
      return if (inProtectedPath) {
        ClassificationDecision(
          category = FileCategory.EMPTY_DIRS,
          risk = RiskClassification.PROTECTED,
          reason = "System or protected folder is kept safe.",
          cleanupScore = 0
        )
      } else {
        ClassificationDecision(
          category = FileCategory.EMPTY_DIRS,
          risk = RiskClassification.SAFE_CANDIDATE,
          reason = "Empty folder with 0 files inside.",
          cleanupScore = 90
        )
      }
    }

    if (lowerName == ".nomedia" || ext in protectedExts || protectedFolderTokens.any { lowerPath.contains(it) }) {
      val cat = inferCategory(ext, mimeType)
      return ClassificationDecision(
        category = cat,
        risk = RiskClassification.PROTECTED,
        reason = when {
          lowerName == ".nomedia" -> "Hidden media helper file kept safe."
          lowerPath.contains("/dcim/camera") -> "Your camera photo/video is kept safe."
          ext in protectedExts -> "Important data or security file kept safe."
          else -> "Located in a protected personal folder."
        },
        cleanupScore = 0
      )
    }

    val ageDays = FormatUtils.formatRelativeAgeDays(modifiedAtMillis, nowMillis)

    // Blank / 0-byte / broken incomplete files
    if (sizeBytes == 0L || ext in brokenDownloadExts || lowerName.startsWith(".pending-")) {
      return ClassificationDecision(
        category = FileCategory.BLANK_CORRUPTED,
        risk = RiskClassification.SAFE_CANDIDATE,
        reason = if (sizeBytes == 0L) {
          "Blank 0-byte file with no usable content."
        } else {
          "Incomplete or broken download file (.$ext)."
        },
        cleanupScore = 96
      )
    }

    // Hidden thumbnail caches & temp artifacts
    if (
      lowerName in junkExactNames ||
      lowerName.startsWith(".thumbdata") ||
      lowerPath.contains("/.thumbnails") ||
      lowerPath.contains("/.cache") ||
      ext in tempExts ||
      lowerName.startsWith("~$")
    ) {
      return ClassificationDecision(
        category = FileCategory.TEMP_CACHE,
        risk = RiskClassification.SAFE_CANDIDATE,
        reason = when {
          lowerPath.contains("/.thumbnails") || lowerName.startsWith(".thumbdata") ->
            "Hidden thumbnail cache that Android rebuilds automatically if needed."
          lowerName in junkExactNames ->
            "Temporary preview index file ($name) — safe to remove."
          else ->
            "Temporary cache file (.$ext) — safe to remove."
        },
        cleanupScore = 95
      )
    }

    if (ext == "log" && (lowerPath.contains("cache") || lowerPath.contains("temp") || lowerPath.contains("logs"))) {
      return ClassificationDecision(
        category = FileCategory.TEMP_CACHE,
        risk = RiskClassification.SAFE_CANDIDATE,
        reason = "Old app log file inside a temporary logs folder.",
        cleanupScore = 92
      )
    }

    // APK installers
    if (ext in apkExts) {
      return ClassificationDecision(
        category = FileCategory.APK_INSTALLERS,
        risk = RiskClassification.REVIEW_REQUIRED,
        reason = "App installer file (${FormatUtils.formatBytes(sizeBytes)}). Review before deleting.",
        cleanupScore = 66
      )
    }

    val category = inferCategory(ext, mimeType)

    // Old Screenshots detection
    val isScreenshot = (category == FileCategory.IMAGES) && (
      lowerPath.contains("/screenshots") ||
        lowerName.startsWith("screenshot") ||
        lowerName.startsWith("screen_shot")
      )
    if (isScreenshot && ageDays >= screenshotAgeDays) {
      return ClassificationDecision(
        category = FileCategory.SCREENSHOTS,
        risk = RiskClassification.REVIEW_REQUIRED,
        reason = "Screenshot from $ageDays days ago — review to keep or clear.",
        cleanupScore = 74
      )
    }

    // Screen recordings detection (REVIEW_REQUIRED, helpful media organizer bucket)
    val isScreenRecording = (category == FileCategory.VIDEOS) && (
      lowerPath.contains("/screen recordings") ||
        lowerPath.contains("/screenrecordings") ||
        lowerName.startsWith("screen_recording") ||
        lowerName.startsWith("screen-recording") ||
        lowerName.startsWith("screenrecord")
      )
    if (isScreenRecording) {
      return ClassificationDecision(
        category = FileCategory.SCREEN_RECORDINGS,
        risk = RiskClassification.REVIEW_REQUIRED,
        reason = "Screen recording (${FormatUtils.formatBytes(sizeBytes)}) — review to free space.",
        cleanupScore = if (sizeBytes >= largeFileThresholdBytes) 72 else 48
      )
    }

    // WhatsApp media organizer bucket (Sent copies are especially good review picks)
    val isWhatsApp = lowerPath.contains("/whatsapp/media") || lowerPath.contains("/com.whatsapp/whatsapp/media")
    if (isWhatsApp && (category == FileCategory.IMAGES || category == FileCategory.VIDEOS || category == FileCategory.AUDIO || category == FileCategory.DOCUMENTS)) {
      val isSent = lowerPath.endsWith("/sent") || lowerPath.contains("/sent/")
      return ClassificationDecision(
        category = FileCategory.WHATSAPP_MEDIA,
        risk = if (isSent) RiskClassification.REVIEW_REQUIRED else RiskClassification.PROTECTED,
        reason = if (isSent) {
          "WhatsApp Sent copy (${FormatUtils.formatBytes(sizeBytes)}) — review if already backed up."
        } else {
          "WhatsApp media file kept safe unless you choose to review."
        },
        cleanupScore = if (isSent) 64 else 20
      )
    }

    // Personal media & documents are never auto-classified as safe junk
    if (category == FileCategory.IMAGES || category == FileCategory.VIDEOS || category == FileCategory.AUDIO) {
      return ClassificationDecision(
        category = category,
        risk = RiskClassification.PROTECTED,
        reason = if (sizeBytes >= largeFileThresholdBytes) {
          "Large personal media (${FormatUtils.formatBytes(sizeBytes)}). Protected unless you choose to remove it."
        } else {
          "Personal media file kept safe from automatic cleanup."
        },
        cleanupScore = if (sizeBytes >= largeFileThresholdBytes) 45 else 0
      )
    }

    if (category == FileCategory.DOCUMENTS) {
      return ClassificationDecision(
        category = FileCategory.DOCUMENTS,
        risk = RiskClassification.PROTECTED,
        reason = "Personal document (.$ext) kept safe from automatic cleanup.",
        cleanupScore = 0
      )
    }

    // Old downloads check (age alone never marks a file SAFE_CANDIDATE — only REVIEW_REQUIRED)
    val inDownloads = lowerPath.contains("/download") || lowerPath.endsWith("download")
    if (inDownloads && ageDays >= oldDownloadThresholdDays) {
      return ClassificationDecision(
        category = FileCategory.OLD_DOWNLOADS,
        risk = RiskClassification.REVIEW_REQUIRED,
        reason = "Sitting in Downloads for $ageDays days — check if you still need it.",
        cleanupScore = 70
      )
    }

    if (category == FileCategory.ARCHIVES) {
      return ClassificationDecision(
        category = FileCategory.ARCHIVES,
        risk = RiskClassification.REVIEW_REQUIRED,
        reason = "Compressed archive (.$ext) — check contents before removing.",
        cleanupScore = 55
      )
    }

    if (sizeBytes >= largeFileThresholdBytes) {
      return ClassificationDecision(
        category = category,
        risk = RiskClassification.REVIEW_REQUIRED,
        reason = "Large file (${FormatUtils.formatBytes(sizeBytes)}) — review before deleting.",
        cleanupScore = 60
      )
    }

    return ClassificationDecision(
      category = category,
      risk = RiskClassification.REVIEW_REQUIRED,
      reason = "General file — review before deleting.",
      cleanupScore = 25
    )
  }

  fun inferCategory(ext: String, mimeType: String?): FileCategory {
    val cleanExt = ext.lowercase(Locale.ROOT)
    val mime = mimeType?.lowercase(Locale.ROOT).orEmpty()
    return when {
      cleanExt in apkExts || mime == "application/vnd.android.package-archive" ->
        FileCategory.APK_INSTALLERS
      cleanExt in tempExts -> FileCategory.TEMP_CACHE
      cleanExt in brokenDownloadExts -> FileCategory.BLANK_CORRUPTED
      cleanExt in imageExts || mime.startsWith("image/") -> FileCategory.IMAGES
      cleanExt in videoExts || mime.startsWith("video/") -> FileCategory.VIDEOS
      cleanExt in audioExts || mime.startsWith("audio/") -> FileCategory.AUDIO
      cleanExt in documentExts || mime.startsWith("text/") || mime == "application/pdf" ->
        FileCategory.DOCUMENTS
      cleanExt in archiveExts || mime.contains("zip") || mime.contains("compressed") || mime.contains("rar") ->
        FileCategory.ARCHIVES
      else -> FileCategory.OTHER
    }
  }
}
