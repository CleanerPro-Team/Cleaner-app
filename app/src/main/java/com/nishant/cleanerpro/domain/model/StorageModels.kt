package com.nishant.cleanerpro.domain.model

enum class FileCategory(val label: String) {
  TEMP_CACHE("Temp & Cache"),
  BLANK_CORRUPTED("Blank & Broken"),
  EMPTY_DIRS("Empty Folders"),
  SCREENSHOTS("Old Screenshots"),
  OLD_DOWNLOADS("Old Downloads"),
  APK_INSTALLERS("APK Installers"),
  IMAGES("Photos"),
  VIDEOS("Videos"),
  AUDIO("Audio"),
  DOCUMENTS("Documents"),
  ARCHIVES("Archives"),
  OTHER("Other Files")
}

enum class RiskClassification(val label: String) {
  SAFE_CANDIDATE("Safe to Clean"),
  REVIEW_REQUIRED("Review First"),
  PROTECTED("Protected")
}

enum class AccessSource(val label: String) {
  MEDIA_STORE("Device Media"),
  SAF_TREE("Selected Folder"),
  DIRECT_FILESYSTEM("Shared Storage"),
  PHOTO_PICKER("Picked Photos")
}

data class StorageVolumeInfo(
  val id: String,
  val label: String,
  val path: String?,
  val isPrimary: Boolean,
  val isRemovable: Boolean,
  val totalBytes: Long,
  val freeBytes: Long,
  val usedBytes: Long,
  val measurementSource: String
)

data class IndexedFileItem(
  val uniqueKey: String,
  val name: String,
  val extension: String,
  val sizeBytes: Long,
  val parentPath: String,
  val fullPathOrUri: String,
  val contentUri: String?,
  val modifiedAtMillis: Long,
  val mimeType: String?,
  val category: FileCategory,
  val accessSource: AccessSource,
  val isDirectory: Boolean,
  val riskClassification: RiskClassification,
  val riskReason: String,
  val sha256Hash: String? = null,
  val cleanupScore: Int = 0
)

data class DuplicateGroup(
  val sha256: String,
  val fileSizeBytes: Long,
  val items: List<IndexedFileItem>
) {
  val wastedBytes: Long
    get() = if (items.size > 1) fileSizeBytes * (items.size - 1) else 0L
}

data class ApkMetadata(
  val fileItem: IndexedFileItem,
  val packageName: String?,
  val appLabel: String?,
  val versionName: String?,
  val versionCode: Long?,
  val minSdk: Int?,
  val targetSdk: Int?,
  val isAlreadyInstalled: Boolean,
  val installedVersionCode: Long?,
  val statusSummary: String
)

data class InstalledAppInfo(
  val packageName: String,
  val appName: String,
  val versionName: String?,
  val versionCode: Long,
  val firstInstallTime: Long,
  val lastUpdateTime: Long,
  val isSystemApp: Boolean,
  val appBytes: Long?,
  val dataBytes: Long?,
  val cacheBytes: Long?,
  val externalCacheBytes: Long?,
  val statsAvailable: Boolean,
  val statsUnavailableReason: String?
) {
  val totalMeasuredBytes: Long?
    get() = if (statsAvailable) {
      (appBytes ?: 0L) + (dataBytes ?: 0L) + (cacheBytes ?: 0L)
    } else {
      null
    }
}

data class SafTreeGrant(
  val treeUri: String,
  val displayName: String,
  val grantedAtMillis: Long
)

data class PermissionSnapshot(
  val androidVersion: Int,
  val isAllFilesAccessSupported: Boolean,
  val isAllFilesAccessGranted: Boolean,
  val isLegacyStorageRequired: Boolean,
  val isLegacyStorageGranted: Boolean,
  val isUsageAccessGranted: Boolean,
  val isNotificationPermissionRequired: Boolean,
  val isNotificationPermissionGranted: Boolean,
  val grantedSafTrees: List<SafTreeGrant>
) {
  val hasAnyBroadOrFolderAccess: Boolean
    get() = isAllFilesAccessGranted || isLegacyStorageGranted || grantedSafTrees.isNotEmpty()
}

data class ScanProgress(
  val isScanning: Boolean = false,
  val progressPercent: Int = 0,
  val phase: String = "Ready",
  val currentLocation: String = "",
  val scannedCount: Int = 0,
  val indexedBytes: Long = 0L,
  val clutterBytesFound: Long = 0L,
  val duplicatesHashed: Int = 0,
  val canCancel: Boolean = true,
  val errorMessage: String? = null
)

enum class DeletionStatus {
  DELETED,
  FAILED,
  SKIPPED
}

data class CleanupItemOutcome(
  val item: IndexedFileItem,
  val status: DeletionStatus,
  val message: String
)

data class CleanupExecutionResult(
  val requestedCount: Int,
  val deletedCount: Int,
  val failedCount: Int,
  val skippedCount: Int,
  val reclaimedSelectedBytes: Long,
  val storageFreeBeforeBytes: Long,
  val storageFreeAfterBytes: Long,
  val outcomes: List<CleanupItemOutcome>
) {
  val measuredStorageDeltaBytes: Long
    get() = (storageFreeAfterBytes - storageFreeBeforeBytes).coerceAtLeast(0L)
}
