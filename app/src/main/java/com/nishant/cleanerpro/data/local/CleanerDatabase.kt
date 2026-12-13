package com.nishant.cleanerpro.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [
    ScanSessionEntity::class,
    IndexedFileEntity::class,
    CleanupHistoryEntity::class,
    SafTreeEntity::class
  ],
  version = 2,
  exportSchema = false
)
abstract class CleanerDatabase : RoomDatabase() {
  abstract fun scanDao(): ScanDao
  abstract fun cleanupHistoryDao(): CleanupHistoryDao
  abstract fun safTreeDao(): SafTreeDao

  companion object {
    @Volatile
    private var instance: CleanerDatabase? = null

    fun getInstance(context: Context): CleanerDatabase {
      return instance ?: synchronized(this) {
        instance ?: Room.databaseBuilder(
          context.applicationContext,
          CleanerDatabase::class.java,
          "cleaner_pro_local.db"
        )
          .fallbackToDestructiveMigration(dropAllTables = true)
          .build()
          .also { instance = it }
      }
    }
  }
}
