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
  val profileName: String = "",
  val deviceLabel: String = "My Phone",
  val avatarId: Int = 0,
  val storageGoalFreeGb: Int = 10,
  val isLocalAccountConfigured: Boolean = false,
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
    val DEVICE_LABEL = stringPreferencesKey("device_label")
    val AVATAR_ID = intPreferencesKey("avatar_id")
    val STORAGE_GOAL_FREE_GB = intPreferencesKey("storage_goal_free_gb")
    val LOCAL_ACCOUNT_CONFIGURED = booleanPreferencesKey("local_account_configured")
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
      profileName = prefs[Keys.PROFILE_NAME]?.trim().orEmpty(),
      deviceLabel = prefs[Keys.DEVICE_LABEL]?.takeIf { it.isNotBlank() } ?: "My Phone",
      avatarId = (prefs[Keys.AVATAR_ID] ?: 0).coerceIn(0, 5),
      storageGoalFreeGb = (prefs[Keys.STORAGE_GOAL_FREE_GB] ?: 10).coerceIn(2, 64),
      isLocalAccountConfigured = prefs[Keys.LOCAL_ACCOUNT_CONFIGURED] ?: false,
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

  suspend fun saveLocalAccount(
    name: String,
    deviceLabel: String,
    avatarId: Int,
    storageGoalFreeGb: Int
  ) {
    context.cleanerDataStore.edit { prefs ->
      prefs[Keys.PROFILE_NAME] = name.trim()
      prefs[Keys.DEVICE_LABEL] = deviceLabel.trim().ifBlank { "My Phone" }
      prefs[Keys.AVATAR_ID] = avatarId.coerceIn(0, 5)
      prefs[Keys.STORAGE_GOAL_FREE_GB] = storageGoalFreeGb.coerceIn(2, 64)
      prefs[Keys.LOCAL_ACCOUNT_CONFIGURED] = name.trim().isNotEmpty()
    }
  }

  suspend fun clearLocalAccount() {
    context.cleanerDataStore.edit { prefs ->
      prefs[Keys.PROFILE_NAME] = ""
      prefs[Keys.DEVICE_LABEL] = "My Phone"
      prefs[Keys.AVATAR_ID] = 0
      prefs[Keys.STORAGE_GOAL_FREE_GB] = 10
      prefs[Keys.LOCAL_ACCOUNT_CONFIGURED] = false
    }
  }

  suspend fun setProfileName(name: String) {
    context.cleanerDataStore.edit {
      val trimmed = name.trim()
      it[Keys.PROFILE_NAME] = trimmed
      it[Keys.LOCAL_ACCOUNT_CONFIGURED] = trimmed.isNotEmpty()
    }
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
