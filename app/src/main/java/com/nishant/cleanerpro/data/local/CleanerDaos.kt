package com.nishant.cleanerpro.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanDao {
  @Query("SELECT * FROM scan_sessions ORDER BY completedAtMillis DESC LIMIT 1")
  fun observeLatestSession(): Flow<ScanSessionEntity?>

  @Query("SELECT * FROM indexed_files ORDER BY sizeBytes DESC")
  fun observeAllIndexedFiles(): Flow<List<IndexedFileEntity>>

  @Query("SELECT * FROM indexed_files WHERE sizeBytes >= :minBytes AND isDirectory = 0 ORDER BY sizeBytes DESC")
  fun observeLargeFiles(minBytes: Long): Flow<List<IndexedFileEntity>>

  @Query("SELECT * FROM indexed_files WHERE category = 'APK_INSTALLERS' ORDER BY modifiedAtMillis DESC")
  fun observeApkFiles(): Flow<List<IndexedFileEntity>>

  @Query("SELECT * FROM indexed_files WHERE sha256Hash IS NOT NULL ORDER BY sizeBytes DESC, name ASC")
  fun observeHashedFiles(): Flow<List<IndexedFileEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSession(session: ScanSessionEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertFiles(files: List<IndexedFileEntity>)

  @Query("DELETE FROM indexed_files")
  suspend fun clearIndexedFiles()

  @Query("DELETE FROM scan_sessions")
  suspend fun clearScanSessions()

  @Query("DELETE FROM indexed_files WHERE uniqueKey IN (:keys)")
  suspend fun deleteFilesByKeys(keys: List<String>)

  @Query("UPDATE indexed_files SET sha256Hash = :hash WHERE uniqueKey = :key")
  suspend fun updateFileHash(key: String, hash: String)

  @Transaction
  suspend fun replaceScanSnapshot(
    session: ScanSessionEntity,
    files: List<IndexedFileEntity>
  ): Long {
    clearIndexedFiles()
    val id = insertSession(session)
    val chunked = files.map { it.copy(sessionId = id) }.chunked(500)
    for (batch in chunked) {
      insertFiles(batch)
    }
    return id
  }
}

@Dao
interface CleanupHistoryDao {
  @Query("SELECT * FROM cleanup_history ORDER BY timestampMillis DESC")
  fun observeHistory(): Flow<List<CleanupHistoryEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertHistory(entry: CleanupHistoryEntity)

  @Query("DELETE FROM cleanup_history")
  suspend fun clearHistory()
}

@Dao
interface SafTreeDao {
  @Query("SELECT * FROM saf_trees ORDER BY grantedAtMillis DESC")
  fun observeSafTrees(): Flow<List<SafTreeEntity>>

  @Query("SELECT * FROM saf_trees ORDER BY grantedAtMillis DESC")
  suspend fun getSafTreesSnapshot(): List<SafTreeEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSafTree(tree: SafTreeEntity)

  @Query("DELETE FROM saf_trees WHERE treeUri = :treeUri")
  suspend fun deleteSafTree(treeUri: String)
}

@Dao
interface StorageSnapshotDao {
  @Query("SELECT * FROM storage_snapshots ORDER BY timestampMillis DESC LIMIT 60")
  fun observeSnapshots(): Flow<List<StorageSnapshotEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSnapshot(snapshot: StorageSnapshotEntity)

  @Query("DELETE FROM storage_snapshots")
  suspend fun clearSnapshots()
}

@Dao
interface RecycleBinDao {
  @Query("SELECT * FROM recycle_bin ORDER BY deletedAtMillis DESC")
  fun observeTrash(): Flow<List<RecycleBinEntity>>

  @Query("SELECT * FROM recycle_bin")
  suspend fun getTrashSnapshot(): List<RecycleBinEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertTrash(entry: RecycleBinEntity): Long

  @Query("DELETE FROM recycle_bin WHERE id = :id")
  suspend fun deleteTrashById(id: Long)

  @Query("DELETE FROM recycle_bin WHERE expiresAtMillis < :nowMillis")
  suspend fun deleteExpiredTrash(nowMillis: Long)
}

@Dao
interface VaultDao {
  @Query("SELECT * FROM vault_items ORDER BY addedAtMillis DESC")
  fun observeVaultItems(): Flow<List<VaultItemEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertVaultItem(item: VaultItemEntity): Long

  @Query("DELETE FROM vault_items WHERE id = :id")
  suspend fun deleteVaultItemById(id: Long)
}

@Dao
interface FavoriteFolderDao {
  @Query("SELECT * FROM favorite_folders ORDER BY addedAtMillis DESC")
  fun observeFavorites(): Flow<List<FavoriteFolderEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertFavorite(fav: FavoriteFolderEntity)

  @Query("DELETE FROM favorite_folders WHERE pathOrUri = :pathOrUri")
  suspend fun deleteFavorite(pathOrUri: String)
}

@Dao
interface BatteryTelemetryDao {
  @Query("SELECT * FROM battery_telemetry ORDER BY timestampMillis DESC LIMIT 48")
  fun observeBatteryHistory(): Flow<List<BatteryTelemetryEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertTelemetry(entry: BatteryTelemetryEntity)

  @Query("DELETE FROM battery_telemetry WHERE id NOT IN (SELECT id FROM battery_telemetry ORDER BY timestampMillis DESC LIMIT :keepCount)")
  suspend fun trimOldTelemetry(keepCount: Int = 120)

  @Query("DELETE FROM battery_telemetry")
  suspend fun clearBatteryHistory()
}

@Dao
interface RamTelemetryDao {
  @Query("SELECT * FROM ram_telemetry ORDER BY timestampMillis DESC LIMIT 60")
  fun observeRamHistory(): Flow<List<RamTelemetryEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertRamTelemetry(entry: RamTelemetryEntity)

  @Query("DELETE FROM ram_telemetry WHERE id NOT IN (SELECT id FROM ram_telemetry ORDER BY timestampMillis DESC LIMIT :keepCount)")
  suspend fun trimOldRamTelemetry(keepCount: Int = 120)

  @Query("DELETE FROM ram_telemetry")
  suspend fun clearRamHistory()
}

@Dao
interface AutomationAlertDao {
  @Query("SELECT * FROM automation_alerts ORDER BY timestampMillis DESC LIMIT 40")
  fun observeAlerts(): Flow<List<AutomationAlertEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAlert(alert: AutomationAlertEntity)

  @Query("UPDATE automation_alerts SET isRead = 1")
  suspend fun markAllRead()

  @Query("DELETE FROM automation_alerts")
  suspend fun clearAlerts()
}
