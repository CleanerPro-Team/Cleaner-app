package com.nishant.cleanerpro.data.local

import com.nishant.cleanerpro.domain.model.IndexedFileItem
import com.nishant.cleanerpro.domain.model.SafTreeGrant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

class CleanerRepository(
  private val scanDao: ScanDao,
  private val cleanupHistoryDao: CleanupHistoryDao,
  private val safTreeDao: SafTreeDao,
  private val preferences: CleanerPreferences,
  private val storageSnapshotDao: StorageSnapshotDao? = null,
  private val recycleBinDao: RecycleBinDao? = null,
  private val vaultDao: VaultDao? = null,
  private val favoriteFolderDao: FavoriteFolderDao? = null,
  private val batteryTelemetryDao: BatteryTelemetryDao? = null,
  private val automationAlertDao: AutomationAlertDao? = null,
  private val ramTelemetryDao: RamTelemetryDao? = null
) {
  val latestSession: Flow<ScanSessionEntity?> = scanDao.observeLatestSession().distinctUntilChanged()

  val indexedFiles: Flow<List<IndexedFileItem>> =
    scanDao.observeAllIndexedFiles()
      .map { list -> list.map { it.toDomain() } }
      .flowOn(Dispatchers.Default)
      .distinctUntilChanged()

  val cleanupHistory: Flow<List<CleanupHistoryEntity>> =
    cleanupHistoryDao.observeHistory().distinctUntilChanged()

  val safTrees: Flow<List<SafTreeGrant>> =
    safTreeDao.observeSafTrees()
      .map { list -> list.map { it.toDomain() } }
      .distinctUntilChanged()

  val settings: Flow<CleanerSettings> = preferences.settingsFlow.distinctUntilChanged()

  val storageSnapshots: Flow<List<StorageSnapshotEntity>>? =
    storageSnapshotDao?.observeSnapshots()

  val recycleBinItems: Flow<List<RecycleBinEntity>>? =
    recycleBinDao?.observeTrash()

  val vaultItems: Flow<List<VaultItemEntity>>? =
    vaultDao?.observeVaultItems()

  val favoriteFolders: Flow<List<FavoriteFolderEntity>>? =
    favoriteFolderDao?.observeFavorites()

  val batteryHistory: Flow<List<BatteryTelemetryEntity>>? =
    batteryTelemetryDao?.observeBatteryHistory()

  val automationAlerts: Flow<List<AutomationAlertEntity>>? =
    automationAlertDao?.observeAlerts()

  val ramHistory: Flow<List<RamTelemetryEntity>>? =
    ramTelemetryDao?.observeRamHistory()

  suspend fun saveScanSnapshot(
    session: ScanSessionEntity,
    items: List<IndexedFileItem>
  ): Long {
    val placeholderEntities = items.map { it.toEntity(sessionId = 0L) }
    return scanDao.replaceScanSnapshot(session, placeholderEntities)
  }

  suspend fun recordStorageSnapshot(snapshot: StorageSnapshotEntity) {
    storageSnapshotDao?.insertSnapshot(snapshot)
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
    storageSnapshotDao?.clearSnapshots()
    batteryTelemetryDao?.clearBatteryHistory()
    ramTelemetryDao?.clearRamHistory()
    automationAlertDao?.clearAlerts()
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

  suspend fun insertRecycleBinEntry(entry: RecycleBinEntity): Long =
    recycleBinDao?.insertTrash(entry) ?: 0L

  suspend fun deleteRecycleBinById(id: Long) {
    recycleBinDao?.deleteTrashById(id)
  }

  suspend fun getRecycleBinSnapshot(): List<RecycleBinEntity> =
    recycleBinDao?.getTrashSnapshot().orEmpty()

  suspend fun purgeExpiredRecycleBin(nowMillis: Long = System.currentTimeMillis()) {
    recycleBinDao?.deleteExpiredTrash(nowMillis)
  }

  suspend fun insertVaultItem(item: VaultItemEntity): Long =
    vaultDao?.insertVaultItem(item) ?: 0L

  suspend fun deleteVaultItemById(id: Long) {
    vaultDao?.deleteVaultItemById(id)
  }

  suspend fun toggleFavoriteFolder(pathOrUri: String, displayName: String, isSafTree: Boolean, currentlyFavorite: Boolean) {
    val dao = favoriteFolderDao ?: return
    if (currentlyFavorite) {
      dao.deleteFavorite(pathOrUri)
    } else {
      dao.upsertFavorite(
        FavoriteFolderEntity(
          pathOrUri = pathOrUri,
          displayName = displayName,
          isSafTree = isSafTree,
          addedAtMillis = System.currentTimeMillis()
        )
      )
    }
  }

  suspend fun recordBatteryTelemetry(entry: BatteryTelemetryEntity) {
    batteryTelemetryDao?.insertTelemetry(entry)
    batteryTelemetryDao?.trimOldTelemetry(keepCount = 120)
  }

  suspend fun recordRamTelemetry(entry: RamTelemetryEntity) {
    ramTelemetryDao?.insertRamTelemetry(entry)
    ramTelemetryDao?.trimOldRamTelemetry(keepCount = 120)
  }

  suspend fun insertAutomationAlert(alert: AutomationAlertEntity) {
    automationAlertDao?.insertAlert(alert)
  }

  suspend fun markAutomationAlertsRead() {
    automationAlertDao?.markAllRead()
  }

  suspend fun incrementLaunchCountAndMigrateSchema() = preferences.incrementLaunchCountAndMigrateSchema()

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
  suspend fun setHapticStrength(strength: com.nishant.cleanerpro.domain.model.HapticStrength) = preferences.setHapticStrength(strength)
  suspend fun setSoundEffectsEnabled(enabled: Boolean) = preferences.setSoundEffectsEnabled(enabled)
  suspend fun setSoundTheme(theme: com.nishant.cleanerpro.domain.model.SoundTheme) = preferences.setSoundTheme(theme)
  suspend fun setOpeningAnimationEnabled(enabled: Boolean) = preferences.setOpeningAnimationEnabled(enabled)
  suspend fun setGreetingStyle(style: com.nishant.cleanerpro.domain.model.GreetingStyle) = preferences.setGreetingStyle(style)
  suspend fun setReduceMotion(reduce: Boolean) = preferences.setReduceMotion(reduce)
  suspend fun setRemindersEnabled(enabled: Boolean) = preferences.setRemindersEnabled(enabled)
  suspend fun setReminderIntervalDays(days: Int) = preferences.setReminderIntervalDays(days)
  suspend fun setReminderTime(hour: Int, minute: Int) = preferences.setReminderTime(hour, minute)
  suspend fun recordReminderSent(timestampMillis: Long = System.currentTimeMillis()) = preferences.recordReminderSent(timestampMillis)
  suspend fun setBatteryFriendlyScheduling(enabled: Boolean) = preferences.setBatteryFriendlyScheduling(enabled)
  suspend fun setWeeklyReportEnabled(enabled: Boolean) = preferences.setWeeklyReportEnabled(enabled)
  suspend fun setLargeFileAlertEnabled(enabled: Boolean) = preferences.setLargeFileAlertEnabled(enabled)
  suspend fun setDuplicateReminderEnabled(enabled: Boolean) = preferences.setDuplicateReminderEnabled(enabled)
  suspend fun setDownloadsMonitorEnabled(enabled: Boolean) = preferences.setDownloadsMonitorEnabled(enabled)
  suspend fun setClipboardReminderEnabled(enabled: Boolean) = preferences.setClipboardReminderEnabled(enabled)
  suspend fun setAppLockPin(pin: String) = preferences.setAppLockPin(pin)
  suspend fun verifyAppLockPin(pin: String): Boolean = preferences.verifyAppLockPin(pin)
  suspend fun setAppLockEnabled(enabled: Boolean) = preferences.setAppLockEnabled(enabled)
  suspend fun clearAppLock() = preferences.clearAppLock()
  suspend fun setOnboardingCompleted(completed: Boolean) = preferences.setOnboardingCompleted(completed)
  suspend fun setLargeFileThresholdBytes(bytes: Long) = preferences.setLargeFileThresholdBytes(bytes)
  suspend fun setOldDownloadThresholdDays(days: Int) = preferences.setOldDownloadThresholdDays(days)
  suspend fun setScreenshotAgeDays(days: Int) = preferences.setScreenshotAgeDays(days)
  suspend fun setIncludeEmptyDirs(include: Boolean) = preferences.setIncludeEmptyDirs(include)
  suspend fun setShowSystemApps(show: Boolean) = preferences.setShowSystemApps(show)
  suspend fun setDualPaneFiles(enabled: Boolean) = preferences.setDualPaneFiles(enabled)
  suspend fun setFileGridMode(enabled: Boolean) = preferences.setFileGridMode(enabled)
}
