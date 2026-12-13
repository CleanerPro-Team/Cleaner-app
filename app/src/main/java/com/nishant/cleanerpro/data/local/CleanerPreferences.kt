package com.nishant.cleanerpro.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.cleanerDataStore: DataStore<Preferences> by preferencesDataStore(name = "cleaner_prefs")

enum class AppThemeMode(val label: String) {
  LIGHT("Light Glass"),
  DARK("Dark Glass"),
  SYSTEM("System")
}

data class CleanerSettings(
  val profileName: String = "My Phone",
  val themeMode: AppThemeMode = AppThemeMode.LIGHT,
  val hapticsEnabled: Boolean = true,
  val reduceMotion: Boolean = false,
  val remindersEnabled: Boolean = false,
  val reminderIntervalDays: Int = 3,
  val hasCompletedOnboarding: Boolean = false,
  val largeFileThresholdBytes: Long = 50L * 1024L * 1024L,
  val oldDownloadThresholdDays: Int = 30,
  val screenshotAgeDays: Int = 30,
  val includeEmptyDirs: Boolean = true,
  val showSystemApps: Boolean = false
)

class CleanerPreferences(private val context: Context) {
  private object Keys {
    val PROFILE_NAME = stringPreferencesKey("profile_name")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
    val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
    val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
    val REMINDER_INTERVAL_DAYS = intPreferencesKey("reminder_interval_days")
    val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    val LARGE_THRESHOLD_BYTES = longPreferencesKey("large_threshold_bytes")
    val OLD_DOWNLOAD_DAYS = intPreferencesKey("old_download_days")
    val SCREENSHOT_AGE_DAYS = intPreferencesKey("screenshot_age_days")
    val INCLUDE_EMPTY_DIRS = booleanPreferencesKey("include_empty_dirs")
    val SHOW_SYSTEM_APPS = booleanPreferencesKey("show_system_apps")
  }

  val settingsFlow: Flow<CleanerSettings> = context.cleanerDataStore.data.map { prefs ->
    val modeName = prefs[Keys.THEME_MODE] ?: AppThemeMode.LIGHT.name
    CleanerSettings(
      profileName = prefs[Keys.PROFILE_NAME]?.takeIf { it.isNotBlank() } ?: "My Phone",
      themeMode = runCatching { AppThemeMode.valueOf(modeName) }.getOrDefault(AppThemeMode.LIGHT),
      hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
      reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
      remindersEnabled = prefs[Keys.REMINDERS_ENABLED] ?: false,
      reminderIntervalDays = prefs[Keys.REMINDER_INTERVAL_DAYS] ?: 3,
      hasCompletedOnboarding = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
      largeFileThresholdBytes = prefs[Keys.LARGE_THRESHOLD_BYTES] ?: (50L * 1024L * 1024L),
      oldDownloadThresholdDays = prefs[Keys.OLD_DOWNLOAD_DAYS] ?: 30,
      screenshotAgeDays = prefs[Keys.SCREENSHOT_AGE_DAYS] ?: 30,
      includeEmptyDirs = prefs[Keys.INCLUDE_EMPTY_DIRS] ?: true,
      showSystemApps = prefs[Keys.SHOW_SYSTEM_APPS] ?: false
    )
  }

  suspend fun setProfileName(name: String) {
    context.cleanerDataStore.edit { it[Keys.PROFILE_NAME] = name.trim().ifBlank { "My Phone" } }
  }

  suspend fun setThemeMode(mode: AppThemeMode) {
    context.cleanerDataStore.edit { it[Keys.THEME_MODE] = mode.name }
  }

  suspend fun setHapticsEnabled(enabled: Boolean) {
    context.cleanerDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
  }

  suspend fun setReduceMotion(reduce: Boolean) {
    context.cleanerDataStore.edit { it[Keys.REDUCE_MOTION] = reduce }
  }

  suspend fun setRemindersEnabled(enabled: Boolean) {
    context.cleanerDataStore.edit { it[Keys.REMINDERS_ENABLED] = enabled }
  }

  suspend fun setReminderIntervalDays(days: Int) {
    context.cleanerDataStore.edit { it[Keys.REMINDER_INTERVAL_DAYS] = days }
  }

  suspend fun setOnboardingCompleted(completed: Boolean) {
    context.cleanerDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
  }

  suspend fun setLargeFileThresholdBytes(bytes: Long) {
    context.cleanerDataStore.edit { it[Keys.LARGE_THRESHOLD_BYTES] = bytes }
  }

  suspend fun setOldDownloadThresholdDays(days: Int) {
    context.cleanerDataStore.edit { it[Keys.OLD_DOWNLOAD_DAYS] = days }
  }

  suspend fun setScreenshotAgeDays(days: Int) {
    context.cleanerDataStore.edit { it[Keys.SCREENSHOT_AGE_DAYS] = days }
  }

  suspend fun setIncludeEmptyDirs(include: Boolean) {
    context.cleanerDataStore.edit { it[Keys.INCLUDE_EMPTY_DIRS] = include }
  }

  suspend fun setShowSystemApps(show: Boolean) {
    context.cleanerDataStore.edit { it[Keys.SHOW_SYSTEM_APPS] = show }
  }
}
