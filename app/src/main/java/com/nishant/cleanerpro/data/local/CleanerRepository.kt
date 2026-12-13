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

  val cleanupHistory: Flow<List<CleanupHistoryEntity>> = cleanupHistoryDao.observeHistory()

  val safTrees: Flow<List<SafTreeGrant>> =
    safTreeDao.observeSafTrees().map { list -> list.map { it.toDomain() } }

  val settings: Flow<CleanerSettings> = preferences.settingsFlow

  suspend fun saveScanSnapshot(
    session: ScanSessionEntity,
    items: List<IndexedFileItem>
  ): Long {
    val placeholderEntities = items.map { it.toEntity(sessionId = 0L) }
    return scanDao.replaceScanSnapshot(session, placeholderEntities)
  }

  suspend fun removeDeletedKeys(keys: List<String>) {
    if (keys.isEmpty()) return
    keys.chunked(150).forEach { batch ->
      scanDao.deleteFilesByKeys(batch)
    }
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

  suspend fun saveLocalAccount(
    name: String,
    deviceLabel: String,
    avatarId: Int,
    storageGoalFreeGb: Int
  ) = preferences.saveLocalAccount(name, deviceLabel, avatarId, storageGoalFreeGb)

  suspend fun clearLocalAccount() = preferences.clearLocalAccount()
  suspend fun setProfileName(name: String) = preferences.setProfileName(name)
  suspend fun setThemeMode(mode: AppThemeMode) = preferences.setThemeMode(mode)
  suspend fun setHapticsEnabled(enabled: Boolean) = preferences.setHapticsEnabled(enabled)
  suspend fun setReduceMotion(reduce: Boolean) = preferences.setReduceMotion(reduce)
  suspend fun setRemindersEnabled(enabled: Boolean) = preferences.setRemindersEnabled(enabled)
  suspend fun setReminderIntervalDays(days: Int) = preferences.setReminderIntervalDays(days)
  suspend fun setOnboardingCompleted(completed: Boolean) = preferences.setOnboardingCompleted(completed)
  suspend fun setLargeFileThresholdBytes(bytes: Long) = preferences.setLargeFileThresholdBytes(bytes)
  suspend fun setOldDownloadThresholdDays(days: Int) = preferences.setOldDownloadThresholdDays(days)
  suspend fun setScreenshotAgeDays(days: Int) = preferences.setScreenshotAgeDays(days)
  suspend fun setIncludeEmptyDirs(include: Boolean) = preferences.setIncludeEmptyDirs(include)
  suspend fun setShowSystemApps(show: Boolean) = preferences.setShowSystemApps(show)
}
