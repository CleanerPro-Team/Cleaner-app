package com.nishant.cleanerpro.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    ScanSessionEntity::class,
    IndexedFileEntity::class,
    CleanupHistoryEntity::class,
    SafTreeEntity::class,
    StorageSnapshotEntity::class,
    RecycleBinEntity::class,
    VaultItemEntity::class,
    FavoriteFolderEntity::class,
    BatteryTelemetryEntity::class,
    AutomationAlertEntity::class
  ],
  version = 3,
  exportSchema = false
)
abstract class CleanerDatabase : RoomDatabase() {
  abstract fun scanDao(): ScanDao
  abstract fun cleanupHistoryDao(): CleanupHistoryDao
  abstract fun safTreeDao(): SafTreeDao
  abstract fun storageSnapshotDao(): StorageSnapshotDao
  abstract fun recycleBinDao(): RecycleBinDao
  abstract fun vaultDao(): VaultDao
  abstract fun favoriteFolderDao(): FavoriteFolderDao
  abstract fun batteryTelemetryDao(): BatteryTelemetryDao
  abstract fun automationAlertDao(): AutomationAlertDao

  companion object {
    @Volatile
    private var instance: CleanerDatabase? = null

    val MIGRATION_2_3 = object : Migration(2, 3) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS storage_snapshots (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            timestampMillis INTEGER NOT NULL,
            totalBytes INTEGER NOT NULL,
            usedBytes INTEGER NOT NULL,
            freeBytes INTEGER NOT NULL,
            safeJunkBytes INTEGER NOT NULL,
            duplicateBytes INTEGER NOT NULL
          )
          """.trimIndent()
        )
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS recycle_bin (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            originalName TEXT NOT NULL,
            originalPath TEXT NOT NULL,
            trashFilePath TEXT NOT NULL,
            sizeBytes INTEGER NOT NULL,
            deletedAtMillis INTEGER NOT NULL,
            expiresAtMillis INTEGER NOT NULL,
            mimeType TEXT
          )
          """.trimIndent()
        )
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS vault_items (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            originalName TEXT NOT NULL,
            vaultFilePath TEXT NOT NULL,
            originalPath TEXT NOT NULL,
            mimeType TEXT,
            sizeBytes INTEGER NOT NULL,
            addedAtMillis INTEGER NOT NULL,
            ivBase64 TEXT NOT NULL
          )
          """.trimIndent()
        )
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS favorite_folders (
            pathOrUri TEXT PRIMARY KEY NOT NULL,
            displayName TEXT NOT NULL,
            isSafTree INTEGER NOT NULL,
            addedAtMillis INTEGER NOT NULL
          )
          """.trimIndent()
        )
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS battery_telemetry (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            timestampMillis INTEGER NOT NULL,
            batteryPercent INTEGER NOT NULL,
            tempCelsius REAL NOT NULL,
            statusLabel TEXT NOT NULL,
            plugLabel TEXT NOT NULL,
            voltageMv INTEGER NOT NULL
          )
          """.trimIndent()
        )
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS automation_alerts (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            timestampMillis INTEGER NOT NULL,
            alertType TEXT NOT NULL,
            title TEXT NOT NULL,
            body TEXT NOT NULL,
            isRead INTEGER NOT NULL
          )
          """.trimIndent()
        )
      }
    }

    fun getInstance(context: Context): CleanerDatabase {
      return instance ?: synchronized(this) {
        instance ?: Room.databaseBuilder(
          context.applicationContext,
          CleanerDatabase::class.java,
          "cleaner_pro_local.db"
        )
          .addMigrations(MIGRATION_2_3)
          .fallbackToDestructiveMigration(dropAllTables = true)
          .build()
          .also { instance = it }
      }
    }
  }
}
