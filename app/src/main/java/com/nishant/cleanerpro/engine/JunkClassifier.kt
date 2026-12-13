package com.nishant.cleanerpro.engine

import com.nishant.cleanerpro.domain.model.FileCategory
import com.nishant.cleanerpro.domain.model.RiskClassification
import java.util.Locale

data class ClassificationDecision(
  val category: FileCategory,
  val risk: RiskClassification,
  val reason: String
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
  private val tempExts = setOf("tmp", "temp", "bak", "chk", "dmp", "part", "crdownload", "partial")
  private val junkExactNames = setOf("thumbs.db", ".ds_store", "desktop.ini", "ehthumbs.db")
  private val protectedExts = setOf("db", "sqlite", "sqlite3", "kdbx", "keystore", "jks", "pem", "key")
  private val protectedFolderTokens = listOf(
    "/android/data",
    "/android/obb",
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
    nowMillis: Long = System.currentTimeMillis()
  ): ClassificationDecision {
    val ext = extension.lowercase(Locale.ROOT)
    val lowerName = name.lowercase(Locale.ROOT)
    val lowerPath = parentPath.lowercase(Locale.ROOT)

    if (isDirectory) {
      val inProtectedPath = protectedFolderTokens.any { lowerPath.contains(it) } ||
        lowerName.startsWith(".")
      return if (inProtectedPath) {
        ClassificationDecision(
          category = FileCategory.EMPTY_DIRS,
          risk = RiskClassification.PROTECTED,
          reason = "Empty directory inside a system or hidden folder is protected."
        )
      } else {
        ClassificationDecision(
          category = FileCategory.EMPTY_DIRS,
          risk = RiskClassification.SAFE_CANDIDATE,
          reason = "Empty folder containing 0 files or subdirectories."
        )
      }
    }

    if (lowerName == ".nomedia" || ext in protectedExts || protectedFolderTokens.any { lowerPath.contains(it) }) {
      val cat = inferCategory(ext, mimeType)
      return ClassificationDecision(
        category = cat,
        risk = RiskClassification.PROTECTED,
        reason = when {
          lowerName == ".nomedia" -> "Media index control file (.nomedia) is protected."
          lowerPath.contains("/dcim/camera") -> "Personal camera media in DCIM/Camera is protected."
          ext in protectedExts -> "Sensitive database or credential format (.$ext) is protected."
          else -> "Located inside a protected app or system path."
        }
      )
    }

    val ageDays = FormatUtils.formatRelativeAgeDays(modifiedAtMillis, nowMillis)

    // Confidently identifiable temporary/artifact files
    if (lowerName in junkExactNames || ext in tempExts || lowerName.startsWith("~$")) {
      return ClassificationDecision(
        category = FileCategory.TEMP_CACHE,
        risk = RiskClassification.SAFE_CANDIDATE,
        reason = if (lowerName in junkExactNames) {
          "OS metadata cache file ($name) is safely removable."
        } else {
          "Temporary or incomplete transfer file (.$ext) is a safe cleanup candidate."
        }
      )
    }

    if (ext == "log" && (lowerPath.contains("cache") || lowerPath.contains("temp") || lowerPath.contains("logs"))) {
      return ClassificationDecision(
        category = FileCategory.TEMP_CACHE,
        risk = RiskClassification.SAFE_CANDIDATE,
        reason = "Diagnostic log inside a cache/log directory."
      )
    }

    if (sizeBytes == 0L && (lowerPath.contains("cache") || lowerPath.contains("temp") || ext.isBlank())) {
      return ClassificationDecision(
        category = FileCategory.TEMP_CACHE,
        risk = RiskClassification.SAFE_CANDIDATE,
        reason = "Zero-byte orphaned temporary file."
      )
    }

    // APK installers
    if (ext in apkExts) {
      return ClassificationDecision(
        category = FileCategory.APK_INSTALLERS,
        risk = RiskClassification.REVIEW_REQUIRED,
        reason = "Installer package (${FormatUtils.formatBytes(sizeBytes)}). Review before deleting."
      )
    }

    val category = inferCategory(ext, mimeType)

    // Personal media & documents are never auto-classified as safe junk
    if (category == FileCategory.IMAGES || category == FileCategory.VIDEOS || category == FileCategory.AUDIO) {
      val isLarge = sizeBytes >= largeFileThresholdBytes
      return ClassificationDecision(
        category = category,
        risk = RiskClassification.PROTECTED,
        reason = if (isLarge) {
          "Personal media (${FormatUtils.formatBytes(sizeBytes)}); protected unless explicitly reviewed in Large Files."
        } else {
          "Personal media file; protected from automatic junk cleanup."
        }
      )
    }

    if (category == FileCategory.DOCUMENTS) {
      return ClassificationDecision(
        category = FileCategory.DOCUMENTS,
        risk = RiskClassification.PROTECTED,
        reason = "Document file (.$ext); never classified as automatic junk."
      )
    }

    if (category == FileCategory.ARCHIVES) {
      return ClassificationDecision(
        category = FileCategory.ARCHIVES,
        risk = RiskClassification.REVIEW_REQUIRED,
        reason = "Archive bundle (.$ext); inspect contents before removal."
      )
    }

    // Old downloads check (age alone never makes a file SAFE_CANDIDATE — only REVIEW_REQUIRED)
    val inDownloads = lowerPath.contains("/download") || lowerPath.endsWith("download")
    if (inDownloads && ageDays >= oldDownloadThresholdDays) {
      return ClassificationDecision(
        category = category,
        risk = RiskClassification.REVIEW_REQUIRED,
        reason = "In Downloads for $ageDays days; review whether still needed."
      )
    }

    if (sizeBytes >= largeFileThresholdBytes) {
      return ClassificationDecision(
        category = category,
        risk = RiskClassification.REVIEW_REQUIRED,
        reason = "Large file (${FormatUtils.formatBytes(sizeBytes)}); manual review required."
      )
    }

    return ClassificationDecision(
      category = category,
      risk = RiskClassification.REVIEW_REQUIRED,
      reason = "Standard file requiring manual review before deletion."
    )
  }

  fun inferCategory(ext: String, mimeType: String?): FileCategory {
    val cleanExt = ext.lowercase(Locale.ROOT)
    val mime = mimeType?.lowercase(Locale.ROOT).orEmpty()
    return when {
      cleanExt in apkExts || mime == "application/vnd.android.package-archive" ->
        FileCategory.APK_INSTALLERS
      cleanExt in tempExts -> FileCategory.TEMP_CACHE
      cleanExt in imageExts || mime.startsWith("image/") -> FileCategory.IMAGES
      cleanExt in videoExts || mime.startsWith("video/") -> FileCategory.VIDEOS
      cleanExt in audioExts || mime.startsWith("audio/") -> FileCategory.AUDIO
      cleanExt in documentExts || mime.startsWith("text/") || mime == "application/pdf" ->
        FileCategory.DOCUMENTS
      cleanExt in archiveExts || mime.contains("zip") || mime.contains("compressed") ->
        FileCategory.ARCHIVES
      else -> FileCategory.OTHER
    }
  }
}
