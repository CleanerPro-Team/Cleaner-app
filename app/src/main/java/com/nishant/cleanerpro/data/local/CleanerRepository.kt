package com.nishant.cleanerpro.data.local

import com.nishant.cleanerpro.domain.model.IndexedFileItem
import com.nishant.cleanerpro.domain.model.SafTreeGrant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CleanerRepository(
  private val scanDao: ScanDao,
  private val cleanupHistoryDao: CleanupHistoryDao,
  private val safTreeDao: SafTreeDao,
  private val preferences: CleanerPreferences
) {
  val latestSession: Flow<ScanSessionEntity?> = scanDao.observeLatestSession()

  val indexedFiles: Flow<List<IndexedFileItem>> =
    scanDao.observeAllIndexedFiles().map { list -> list.map { it.toDomain() } }

  val apkFiles: Flow<List<IndexedFileItem>> =
    scanDao.observeApkFiles().map { list -> list.map { it.toDomain() } }

  val hashedFiles: Flow<List<IndexedFileItem>> =
    scanDao.observeHashedFiles().map { list -> list.map { it.toDomain() } }

  val cleanupHistory: Flow<List<CleanupHistoryEntity>> = cleanupHistoryDao.observeHistory()

  val safTrees: Flow<List<SafTreeGrant>> =
    safTreeDao.observeSafTrees().map { list -> list.map { it.toDomain() } }

  val settings: Flow<CleanerSettings> = preferences.settingsFlow

  fun observeLargeFiles(minBytes: Long): Flow<List<IndexedFileItem>> =
    scanDao.observeLargeFiles(minBytes).map { list -> list.map { it.toDomain() } }

  suspend fun saveScanSnapshot(
    session: ScanSessionEntity,
    items: List<IndexedFileItem>
  ): Long {
    val placeholderEntities = items.map { it.toEntity(sessionId = 0L) }
    return scanDao.replaceScanSnapshot(session, placeholderEntities)
  }

  suspend fun removeDeletedKeys(keys: List<String>) {
    if (keys.isEmpty()) return
    keys.chunked(200).forEach { batch ->
      scanDao.deleteFilesByKeys(batch)
    }
  }

  suspend fun updateHash(uniqueKey: String, sha256: String) {
    scanDao.updateFileHash(uniqueKey, sha256)
  }

  suspend fun recordCleanupHistory(entry: CleanupHistoryEntity) {
    cleanupHistoryDao.insertHistory(entry)
  }

  suspend fun clearAllLocalHistory() {
    scanDao.clearIndexedFiles()
    scanDao.clearScanSessions()
    cleanupHistoryDao.clearHistory()
  }

  suspend fun addSafTree(treeUri: String, displayName: String) {
    safTreeDao.upsertSafTree(
      SafTreeEntity(
        treeUri = treeUri,
        displayName = displayName,
        grantedAtMillis = System.currentTimeMillis()
      )
    )
  }

  suspend fun removeSafTree(treeUri: String) {
    safTreeDao.deleteSafTree(treeUri)
  }

  suspend fun getSafTreesSnapshot(): List<SafTreeGrant> =
    safTreeDao.getSafTreesSnapshot().map { it.toDomain() }

  suspend fun setLargeFileThresholdBytes(bytes: Long) =
    preferences.setLargeFileThresholdBytes(bytes)

  suspend fun setOldDownloadThresholdDays(days: Int) =
    preferences.setOldDownloadThresholdDays(days)

  suspend fun setIncludeEmptyDirs(include: Boolean) =
    preferences.setIncludeEmptyDirs(include)

  suspend fun setShowSystemApps(show: Boolean) =
    preferences.setShowSystemApps(show)
}
