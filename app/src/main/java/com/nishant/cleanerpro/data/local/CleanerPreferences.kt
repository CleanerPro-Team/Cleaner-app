package com.nishant.cleanerpro.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.cleanerDataStore: DataStore<Preferences> by preferencesDataStore(name = "cleaner_prefs")

data class CleanerSettings(
  val largeFileThresholdBytes: Long = 50L * 1024L * 1024L,
  val oldDownloadThresholdDays: Int = 30,
  val includeEmptyDirs: Boolean = true,
  val showSystemApps: Boolean = false
)

class CleanerPreferences(private val context: Context) {
  private object Keys {
    val LARGE_THRESHOLD_BYTES = longPreferencesKey("large_threshold_bytes")
    val OLD_DOWNLOAD_DAYS = intPreferencesKey("old_download_days")
    val INCLUDE_EMPTY_DIRS = booleanPreferencesKey("include_empty_dirs")
    val SHOW_SYSTEM_APPS = booleanPreferencesKey("show_system_apps")
  }

  val settingsFlow: Flow<CleanerSettings> = context.cleanerDataStore.data.map { prefs ->
    CleanerSettings(
      largeFileThresholdBytes = prefs[Keys.LARGE_THRESHOLD_BYTES] ?: (50L * 1024L * 1024L),
      oldDownloadThresholdDays = prefs[Keys.OLD_DOWNLOAD_DAYS] ?: 30,
      includeEmptyDirs = prefs[Keys.INCLUDE_EMPTY_DIRS] ?: true,
      showSystemApps = prefs[Keys.SHOW_SYSTEM_APPS] ?: false
    )
  }

  suspend fun setLargeFileThresholdBytes(bytes: Long) {
    context.cleanerDataStore.edit { it[Keys.LARGE_THRESHOLD_BYTES] = bytes }
  }

  suspend fun setOldDownloadThresholdDays(days: Int) {
    context.cleanerDataStore.edit { it[Keys.OLD_DOWNLOAD_DAYS] = days }
  }

  suspend fun setIncludeEmptyDirs(include: Boolean) {
    context.cleanerDataStore.edit { it[Keys.INCLUDE_EMPTY_DIRS] = include }
  }

  suspend fun setShowSystemApps(show: Boolean) {
    context.cleanerDataStore.edit { it[Keys.SHOW_SYSTEM_APPS] = show }
  }
}
