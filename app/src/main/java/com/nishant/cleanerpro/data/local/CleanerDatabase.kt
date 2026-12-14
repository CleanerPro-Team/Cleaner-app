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
    RamTelemetryEntity::class,
    AutomationAlertEntity::class
  ],
  version = 5,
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
  abstract fun ramTelemetryDao(): RamTelemetryDao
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

    val MIGRATION_3_4 = object : Migration(3, 4) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE indexed_files ADD COLUMN confidencePercent INTEGER NOT NULL DEFAULT 50")
        db.execSQL("ALTER TABLE indexed_files ADD COLUMN confidenceLabel TEXT NOT NULL DEFAULT 'Medium'")
        db.execSQL("ALTER TABLE indexed_files ADD COLUMN detectionSource TEXT NOT NULL DEFAULT 'Rules'")
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS ram_telemetry (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            timestampMillis INTEGER NOT NULL,
            totalRamBytes INTEGER NOT NULL,
            availRamBytes INTEGER NOT NULL,
            usedRamBytes INTEGER NOT NULL,
            pressurePercent INTEGER NOT NULL
          )
          """.trimIndent()
        )
      }
    }

    val MIGRATION_4_5 = object : Migration(4, 5) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE INDEX IF NOT EXISTS index_storage_snapshots_timestampMillis ON storage_snapshots(timestampMillis)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_battery_telemetry_timestampMillis ON battery_telemetry(timestampMillis)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_ram_telemetry_timestampMillis ON ram_telemetry(timestampMillis)")
      }
    }

    fun getInstance(context: Context): CleanerDatabase {
      return instance ?: synchronized(this) {
        instance ?: Room.databaseBuilder(
          context.applicationContext,
          CleanerDatabase::class.java,
          "cleaner_pro_local.db"
        )
          .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
          .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
          .fallbackToDestructiveMigration(dropAllTables = true)
          .build()
          .also { instance = it }
      }
    }
  }
}
