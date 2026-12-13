package com.nishant.cleanerpro.domain.model

enum class FileCategory(val label: String) {
  IMAGES("Images"),
  VIDEOS("Videos"),
  AUDIO("Audio"),
  DOCUMENTS("Documents"),
  ARCHIVES("Archives"),
  APK_INSTALLERS("APK Installers"),
  TEMP_CACHE("Temp & Artifacts"),
  EMPTY_DIRS("Empty Folders"),
  OTHER("Other")
}

enum class RiskClassification(val label: String) {
  SAFE_CANDIDATE("Safe Candidate"),
  REVIEW_REQUIRED("Review Required"),
  PROTECTED("Protected")
}

enum class AccessSource(val label: String) {
  MEDIA_STORE("MediaStore"),
  SAF_TREE("SAF Folder"),
  DIRECT_FILESYSTEM("Shared Storage"),
  PHOTO_PICKER("Photo Picker")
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
  val sha256Hash: String? = null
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
  val grantedSafTrees: List<SafTreeGrant>
) {
  val hasAnyBroadOrFolderAccess: Boolean
    get() = isAllFilesAccessGranted || isLegacyStorageGranted || grantedSafTrees.isNotEmpty()
}

data class ScanProgress(
  val isScanning: Boolean = false,
  val phase: String = "Idle",
  val currentLocation: String = "",
  val scannedCount: Int = 0,
  val indexedBytes: Long = 0L,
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
