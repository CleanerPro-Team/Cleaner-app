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
    val chunked = files.map { it.copy(sessionId = id) }.chunked(250)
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
