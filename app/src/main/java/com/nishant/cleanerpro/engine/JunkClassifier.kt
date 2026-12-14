package com.nishant.cleanerpro.engine

import com.nishant.cleanerpro.domain.model.FileCategory
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import com.nishant.cleanerpro.domain.model.RiskClassification
import java.util.Locale

data class ClassificationDecision(
  val category: FileCategory,
  val risk: RiskClassification,
  val reason: String,
  val cleanupScore: Int = 0,
  val confidencePercent: Int = 50,
  val confidenceLabel: String = "Medium",
  val detectionSource: String = "Rules"
)

object JunkClassifier {
  // Active-use safety windows (in milliseconds)
  const val TEMP_CACHE_ACTIVE_WINDOW_MS = 2L * 60L * 60L * 1000L // 2 hours
  const val DOWNLOAD_ACTIVE_WINDOW_MS = 24L * 60L * 60L * 1000L // 24 hours

  // 1. Strict Allowlist: ONLY these extensions may ever be considered temporary/cache
  val allowedTempExtensions = setOf("tmp", "temp", "cache", "log", "dmp")
  val allowedIncompleteDownloadExtensions = setOf("part", "crdownload", "download")
  val strictAllowlistExtensions = allowedTempExtensions + allowedIncompleteDownloadExtensions

  // OS preview index artifacts inside verified thumbnail/system index locations
  private val osIndexExactNames = setOf("thumbs.db", ".ds_store", "desktop.ini", "ehthumbs.db", ".thumbdata3", ".thumbdata4")

  // 2. Permanent Protected File Types — NEVER auto-recommended regardless of size, age, or folder
  private val imageExts = setOf(
    "jpg", "jpeg", "png", "webp", "gif", "heic", "heif", "bmp", "raw", "dng", "tif", "tiff", "avif"
  )
  private val videoExts = setOf(
    "mp4", "mkv", "mov", "avi", "webm", "3gp", "m4v", "flv", "wmv", "ts", "mpeg", "mpg"
  )
  private val audioExts = setOf(
    "mp3", "wav", "flac", "m4a", "ogg", "aac", "opus", "wma", "amr", "mid"
  )
  private val documentExts = setOf(
    "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt",
    "md", "csv", "rtf", "odt", "ods", "odp", "epub"
  )
  private val archiveExts = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz")
  private val apkExts = setOf("apk", "xapk", "apks", "apkm", "aab")
  private val creativeProjectExts = setOf(
    "psd", "ai", "prproj", "aep", "fig", "xd", "sketch", "indd", "blend", "c4d", "svg", "eps"
  )
  private val protectedDbAndKeyExts = setOf(
    "db", "sqlite", "sqlite3", "db-wal", "db-shm", "db-journal", "realm",
    "kdbx", "keystore", "jks", "bks", "p12", "pfx", "pem", "key", "crt", "cer", "ovpn"
  )
  private val backupExts = setOf("bak", "bkp", "backup", "old")
  private val appConfigExts = setOf(
    "json", "xml", "ini", "cfg", "conf", "yaml", "yml", "toml", "properties", "env", "plist"
  )

  private val protectedHeaderSignatures = setOf(
    DetectedSignature.SQLITE_DB,
    DetectedSignature.PDF_DOC,
    DetectedSignature.APK_OR_ZIP,
    DetectedSignature.RAR_ARCHIVE,
    DetectedSignature.GZIP_ARCHIVE,
    DetectedSignature.JPEG_IMAGE,
    DetectedSignature.PNG_IMAGE,
    DetectedSignature.GIF_IMAGE,
    DetectedSignature.WEBP_IMAGE,
    DetectedSignature.MP4_MEDIA,
    DetectedSignature.ELF_OR_DEX
  )

  // 3. Folder-Level Protection tokens
  private val userProtectedPathTokens = listOf(
    "/dcim",
    "/pictures",
    "/movies",
    "/documents",
    "/download",
    "/downloads",
    "/music",
    "/recordings",
    "/alarms",
    "/notifications",
    "/ringtones",
    "/audiobooks",
    "/podcasts",
    "/whatsapp",
    "/telegram",
    "/.ssh",
    "/.gnupg",
    "/android/data",
    "/android/obb"
  )

  private val verifiedCachePathTokens = listOf(
    "/.thumbnails",
    "/.cache",
    "/cache/",
    "/temp/",
    "/tmp/",
    "/logs/",
    "/log/",
    "/crash/",
    "/tombstones/",
    "/lost.dir"
  )

  fun filterBatchSelectable(items: List<IndexedFileItem>): List<IndexedFileItem> =
    items.filter { it.riskClassification == RiskClassification.SAFE_CANDIDATE }

  fun isVerifiedCacheOrTempPath(lowerPath: String): Boolean {
    val norm = lowerPath.trimEnd('/')
    return verifiedCachePathTokens.any { token ->
      val trimmedToken = token.trimEnd('/')
      lowerPath.contains(token) || norm.endsWith(trimmedToken)
    }
  }

  fun isProtectedUserDirectory(lowerPath: String): Boolean {
    val norm = lowerPath.trimEnd('/')
    return userProtectedPathTokens.any { token ->
      norm == token ||
        norm.endsWith(token) ||
        lowerPath.contains("$token/")
    }
  }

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
    nowMillis: Long = System.currentTimeMillis(),
    headerSignature: DetectedSignature = DetectedSignature.NONE
  ): ClassificationDecision {
    val ext = extension.lowercase(Locale.ROOT).trimStart('.')
    val lowerName = name.lowercase(Locale.ROOT)
    val lowerPath = parentPath.lowercase(Locale.ROOT).replace('\\', '/')
    val isThumbCacheArtifact =
      lowerPath.contains("/.thumbnails") ||
        lowerName.startsWith(".thumbdata") ||
        lowerName in osIndexExactNames

    // Directories are NEVER recursively deleted and user/unknown folders are ALWAYS protected.
    if (isDirectory) {
      val safeCacheEmptyDir = !isProtectedUserDirectory(lowerPath) && isVerifiedCacheOrTempPath(lowerPath)
      return if (safeCacheEmptyDir) {
        ClassificationDecision(
          category = FileCategory.EMPTY_DIRS,
          risk = RiskClassification.SAFE_CANDIDATE,
          reason = "Empty temporary cache folder with 0 files inside verified cache directory.",
          cleanupScore = 82,
          confidencePercent = 90,
          confidenceLabel = "High",
          detectionSource = "Verified cache directory"
        )
      } else {
        ClassificationDecision(
          category = FileCategory.EMPTY_DIRS,
          risk = RiskClassification.PROTECTED,
          reason = "User or unknown folder kept strictly protected — never auto-deleted.",
          cleanupScore = 0,
          confidencePercent = 98,
          confidenceLabel = "High",
          detectionSource = "Folder guard"
        )
      }
    }

    // Rule A: Encrypted backups, databases, keys, and system media markers — ALWAYS PROTECTED
    val isWhatsAppBackup =
      ext.startsWith("crypt") ||
        Regex("\\.crypt\\d*$", RegexOption.IGNORE_CASE).containsMatchIn(lowerName) ||
        lowerName.startsWith("msgstore") ||
        lowerName.startsWith("wa.db") ||
        lowerName.startsWith("chatsettingsbackup") ||
        lowerName.startsWith("axolotl.db") ||
        lowerName.startsWith("stickers.db") ||
        lowerPath.contains("/whatsapp/databases") ||
        lowerPath.contains("/whatsapp/backups")

    if (isWhatsAppBackup) {
      return protectedDecision(
        category = FileCategory.OTHER,
        reason = "Encrypted chat backup or message database kept strictly protected.",
        confidencePercent = 99,
        source = "Backup guard"
      )
    }

    if (lowerName == ".nomedia") {
      return protectedDecision(
        category = FileCategory.OTHER,
        reason = "Android media visibility helper file (.nomedia) kept protected.",
        confidencePercent = 98,
        source = "System guard"
      )
    }

    val isDatabaseOrKey =
      headerSignature == DetectedSignature.SQLITE_DB ||
        ext in protectedDbAndKeyExts ||
        lowerName.endsWith(".db-wal") ||
        lowerName.endsWith(".db-shm") ||
        lowerName.endsWith(".db-journal") ||
        lowerName.endsWith(".db.bak") ||
        lowerName.endsWith(".sqlite.bak") ||
        lowerName.endsWith(".sqlite3.bak")

    if (isDatabaseOrKey) {
      return protectedDecision(
        category = FileCategory.OTHER,
        reason = if (headerSignature == DetectedSignature.SQLITE_DB) {
          "SQLite database verified by header signature — permanently protected."
        } else {
          "Database or security key (.$ext) — permanently protected."
        },
        confidencePercent = 99,
        source = if (headerSignature == DetectedSignature.SQLITE_DB) "Header signature" else "Database guard"
      )
    }

    if (ext in backupExts || lowerName.contains(".backup")) {
      return protectedDecision(
        category = FileCategory.OTHER,
        reason = "Backup file (.$ext) — permanently protected.",
        confidencePercent = 98,
        source = "Backup guard"
      )
    }

    if (ext in appConfigExts) {
      return protectedDecision(
        category = FileCategory.OTHER,
        reason = "Configuration or structured data file (.$ext) — permanently protected.",
        confidencePercent = 96,
        source = "Config guard"
      )
    }

    if (ext in creativeProjectExts) {
      return protectedDecision(
        category = FileCategory.OTHER,
        reason = "Creative project file (.$ext) — permanently protected.",
        confidencePercent = 99,
        source = "Creative project guard"
      )
    }

    // Rule B: Permanent Protected Personal File Types (checked BEFORE size == 0 or path rules)
    val category = inferCategory(ext, mimeType, headerSignature)

    if (ext in apkExts || category == FileCategory.APK_INSTALLERS) {
      return protectedDecision(
        category = FileCategory.APK_INSTALLERS,
        reason = "App installer package (${if (ext.isNotBlank()) ".$ext" else "APK"}) — excluded from auto-clean.",
        confidencePercent = 99,
        source = "App installer guard"
      )
    }

    if (ext in archiveExts || category == FileCategory.ARCHIVES) {
      return protectedDecision(
        category = FileCategory.ARCHIVES,
        reason = "Compressed archive (${if (ext.isNotBlank()) ".$ext" else "archive"}) — permanently protected.",
        confidencePercent = 99,
        source = "Archive guard"
      )
    }

    if (ext in documentExts || category == FileCategory.DOCUMENTS) {
      return protectedDecision(
        category = FileCategory.DOCUMENTS,
        reason = "Personal document (${if (ext.isNotBlank()) ".$ext" else "verified"}) — permanently protected.",
        confidencePercent = 99,
        source = if (headerSignature == DetectedSignature.PDF_DOC) "Header signature" else "Document guard"
      )
    }

    // Detect category for UI tabs (Screenshots, Screen Recordings, WhatsApp Media) while keeping Protected
    val isScreenshot = (ext in imageExts || category == FileCategory.IMAGES) && (
      lowerPath.contains("/screenshots") ||
        lowerName.startsWith("screenshot") ||
        lowerName.startsWith("screen_shot")
      )
    if (isScreenshot) {
      return protectedDecision(
        category = FileCategory.SCREENSHOTS,
        reason = "Screenshot kept protected from automatic cleanup.",
        confidencePercent = 97,
        source = "Personal image guard"
      )
    }

    val isScreenRecording = (ext in videoExts || category == FileCategory.VIDEOS) && (
      lowerPath.contains("/screen recordings") ||
        lowerPath.contains("/screenrecordings") ||
        lowerName.startsWith("screen_recording") ||
        lowerName.startsWith("screen-recording") ||
        lowerName.startsWith("screenrecord")
      )
    if (isScreenRecording) {
      return protectedDecision(
        category = FileCategory.SCREEN_RECORDINGS,
        reason = "Screen recording kept protected from automatic cleanup.",
        confidencePercent = 97,
        source = "Personal video guard"
      )
    }

    val isWhatsAppMediaDir =
      (lowerPath.contains("/whatsapp/media") || lowerPath.contains("/com.whatsapp/whatsapp/media")) &&
        !isThumbCacheArtifact &&
        ext !in strictAllowlistExtensions

    if (isWhatsAppMediaDir && (category == FileCategory.IMAGES || category == FileCategory.VIDEOS || category == FileCategory.AUDIO || category == FileCategory.DOCUMENTS)) {
      return protectedDecision(
        category = FileCategory.WHATSAPP_MEDIA,
        reason = "WhatsApp media kept protected from automatic cleanup.",
        confidencePercent = 97,
        source = "WhatsApp media guard"
      )
    }

    if (ext in imageExts || ext in videoExts || ext in audioExts ||
      category == FileCategory.IMAGES || category == FileCategory.VIDEOS || category == FileCategory.AUDIO
    ) {
      return protectedDecision(
        category = when {
          ext in imageExts -> FileCategory.IMAGES
          ext in videoExts -> FileCategory.VIDEOS
          ext in audioExts -> FileCategory.AUDIO
          else -> category
        },
        reason = "Personal media file (${if (ext.isNotBlank()) ".$ext" else category.label}) — permanently protected.",
        confidencePercent = 99,
        source = if (headerSignature in protectedHeaderSignatures) "Header + Media guard" else "Media guard"
      )
    }

    // Disguised protected file signature (e.g., personal photo/PDF/ZIP/SQLite renamed to .tmp/.cache)
    if (headerSignature in protectedHeaderSignatures) {
      return protectedDecision(
        category = category,
        reason = "File header (${headerSignature.label}) matches protected user data — kept safe.",
        confidencePercent = 99,
        source = "Header verification"
      )
    }

    val ageMillis = if (modifiedAtMillis > 0L && nowMillis >= modifiedAtMillis) {
      nowMillis - modifiedAtMillis
    } else {
      -1L
    }
    val ageDays = FormatUtils.formatRelativeAgeDays(modifiedAtMillis, nowMillis)

    // Rule C: Verified Thumbnail Caches & OS Preview Index Artifacts
    if (isThumbCacheArtifact && (headerSignature == DetectedSignature.NONE || headerSignature == DetectedSignature.UNKNOWN)) {
      if (ageMillis in 0L until TEMP_CACHE_ACTIVE_WINDOW_MS && sizeBytes > 0L) {
        return protectedDecision(
          category = FileCategory.TEMP_CACHE,
          reason = "Recently written thumbnail cache — kept safe while active.",
          confidencePercent = 90,
          source = "Active usage guard"
        )
      }
      return ClassificationDecision(
        category = FileCategory.TEMP_CACHE,
        risk = RiskClassification.SAFE_CANDIDATE,
        reason = when {
          lowerPath.contains("/.thumbnails") || lowerName.startsWith(".thumbdata") ->
            "Verified Android thumbnail cache that regenerates automatically if needed."
          else ->
            "Verified OS preview index artifact ($name) — safe to remove."
        },
        cleanupScore = 94,
        confidencePercent = 95,
        confidenceLabel = "High",
        detectionSource = "Thumbnail cache verification"
      )
    }

    // Rule D: Strict Allowlist Verification — extensions alone NEVER qualify
    val isIncompleteDownloadExt = ext in allowedIncompleteDownloadExtensions
    if (isIncompleteDownloadExt) {
      val inProtectedMediaRoot = lowerPath.contains("/dcim") ||
        lowerPath.contains("/pictures") ||
        lowerPath.contains("/movies") ||
        lowerPath.contains("/documents") ||
        lowerPath.contains("/music")
      if (inProtectedMediaRoot) {
        return protectedDecision(
          category = FileCategory.OTHER,
          reason = "Located inside protected personal media folder — kept safe.",
          confidencePercent = 96,
          source = "Folder guard"
        )
      }
      // Active downloads (< 24h or unknown timestamp) MUST stay protected
      if (ageMillis < 0L || ageMillis < DOWNLOAD_ACTIVE_WINDOW_MS) {
        return protectedDecision(
          category = FileCategory.BLANK_CORRUPTED,
          reason = "Active or recent download artifact (.$ext) — protected to avoid breaking active downloads.",
          confidencePercent = 97,
          source = "Active download guard"
        )
      }
      val inDownloadOrCacheContext =
        lowerPath.contains("/download") ||
          isVerifiedCacheOrTempPath(lowerPath)
      if (!inDownloadOrCacheContext) {
        return protectedDecision(
          category = FileCategory.OTHER,
          reason = "Incomplete-style extension (.$ext) outside verified download/cache folder — kept protected.",
          confidencePercent = 92,
          source = "Folder guard"
        )
      }
      return ClassificationDecision(
        category = FileCategory.BLANK_CORRUPTED,
        risk = RiskClassification.SAFE_CANDIDATE,
        reason = "Stale incomplete download artifact (.$ext, $ageDays days old) verified inactive.",
        cleanupScore = 93,
        confidencePercent = 93,
        confidenceLabel = "High",
        detectionSource = "Allowlist + Age + Directory"
      )
    }

    if (ext in allowedTempExtensions) {
      val inUserProtectedFolder = isProtectedUserDirectory(lowerPath)
      val inVerifiedCacheDir = isVerifiedCacheOrTempPath(lowerPath)

      // Never auto-clean inside DCIM, Pictures, Documents, Downloads, Music, WhatsApp, Telegram, or unknown/user folders
      if (inUserProtectedFolder || !inVerifiedCacheDir) {
        return protectedDecision(
          category = FileCategory.OTHER,
          reason = if (inUserProtectedFolder) {
            "File (.$ext) is inside a protected user directory — kept safe."
          } else {
            "File (.$ext) is outside verified cache/temp directories — kept protected."
          },
          confidencePercent = 96,
          source = "Directory verification"
        )
      }

      // Active usage check: never delete recently modified temp/cache files (< 2h or unknown timestamp when > 0B)
      if ((ageMillis < 0L && sizeBytes > 0L) || (ageMillis in 0L until TEMP_CACHE_ACTIVE_WINDOW_MS)) {
        return protectedDecision(
          category = FileCategory.TEMP_CACHE,
          reason = "Recently accessed temporary file (.$ext) — protected while possibly in use.",
          confidencePercent = 95,
          source = "Active usage guard"
        )
      }

      return ClassificationDecision(
        category = if (sizeBytes == 0L) FileCategory.BLANK_CORRUPTED else FileCategory.TEMP_CACHE,
        risk = RiskClassification.SAFE_CANDIDATE,
        reason = if (sizeBytes == 0L) {
          "Empty temporary artifact (.$ext, 0 B) in verified cache folder."
        } else {
          "Verified temporary/cache artifact (.$ext) in cache directory, idle for $ageDays day(s)."
        },
        cleanupScore = 95,
        confidencePercent = 95,
        confidenceLabel = "High",
        detectionSource = "Allowlist + Verified Cache + Age"
      )
    }

    // Track Old Downloads category for manual inspection in Downloads tab — strictly PROTECTED
    val inDownloads = lowerPath.contains("/download") || lowerPath.endsWith("/downloads")
    if (inDownloads && ageDays >= oldDownloadThresholdDays) {
      return protectedDecision(
        category = FileCategory.OLD_DOWNLOADS,
        reason = "File in Downloads ($ageDays days old) kept protected unless manually chosen.",
        confidencePercent = 95,
        source = "Downloads folder guard"
      )
    }

    // Rule E: All remaining, unknown, or ambiguous files MUST remain PROTECTED
    return protectedDecision(
      category = category,
      reason = "Unverified or non-allowlisted file type (${if (ext.isNotBlank()) ".$ext" else "no extension"}) — permanently protected.",
      confidencePercent = 98,
      source = "Strict safety default"
    )
  }

  private fun protectedDecision(
    category: FileCategory,
    reason: String,
    confidencePercent: Int,
    source: String
  ): ClassificationDecision = ClassificationDecision(
    category = category,
    risk = RiskClassification.PROTECTED,
    reason = reason,
    cleanupScore = 0,
    confidencePercent = confidencePercent,
    confidenceLabel = "High",
    detectionSource = source
  )

  fun inferCategory(
    ext: String,
    mimeType: String?,
    headerSignature: DetectedSignature = DetectedSignature.NONE
  ): FileCategory {
    val cleanExt = ext.lowercase(Locale.ROOT).trimStart('.')
    val mime = mimeType?.lowercase(Locale.ROOT).orEmpty()
    return when {
      cleanExt in apkExts || mime == "application/vnd.android.package-archive" ->
        FileCategory.APK_INSTALLERS
      cleanExt in allowedTempExtensions -> FileCategory.TEMP_CACHE
      cleanExt in allowedIncompleteDownloadExtensions -> FileCategory.BLANK_CORRUPTED
      cleanExt in imageExts || mime.startsWith("image/") ||
        headerSignature in setOf(
          DetectedSignature.JPEG_IMAGE,
          DetectedSignature.PNG_IMAGE,
          DetectedSignature.GIF_IMAGE,
          DetectedSignature.WEBP_IMAGE
        ) ->
        FileCategory.IMAGES
      cleanExt in videoExts || mime.startsWith("video/") || headerSignature == DetectedSignature.MP4_MEDIA ->
        FileCategory.VIDEOS
      cleanExt in audioExts || mime.startsWith("audio/") -> FileCategory.AUDIO
      cleanExt in documentExts || mime.startsWith("text/") || mime == "application/pdf" ||
        headerSignature == DetectedSignature.PDF_DOC ->
        FileCategory.DOCUMENTS
      cleanExt in archiveExts || mime.contains("zip") || mime.contains("compressed") || mime.contains("rar") ||
        headerSignature in setOf(
          DetectedSignature.APK_OR_ZIP,
          DetectedSignature.RAR_ARCHIVE,
          DetectedSignature.GZIP_ARCHIVE
        ) ->
        FileCategory.ARCHIVES
      else -> FileCategory.OTHER
    }
  }
}
