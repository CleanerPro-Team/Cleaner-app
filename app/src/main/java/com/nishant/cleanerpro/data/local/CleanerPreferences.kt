package com.nishant.cleanerpro.data.local

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nishant.cleanerpro.domain.model.GreetingStyle
import com.nishant.cleanerpro.domain.model.HapticStrength
import com.nishant.cleanerpro.domain.model.SoundTheme
import com.nishant.cleanerpro.engine.AppResilienceBrain
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private val Context.cleanerDataStore: DataStore<Preferences> by preferencesDataStore(name = "cleaner_prefs")

enum class AppThemeMode(val label: String) {
  LIGHT("Light Glass"),
  DARK("Dark Glass"),
  SYSTEM("System")
}

data class CleanerSettings(
  val schemaVersion: Int = AppResilienceBrain.CURRENT_SETTINGS_SCHEMA_VERSION,
  val profileName: String = "",
  val deviceLabel: String = "My Phone",
  val avatarId: Int = 0,
  val storageGoalFreeGb: Int = 10,
  val isLocalAccountConfigured: Boolean = false,
  val themeMode: AppThemeMode = AppThemeMode.LIGHT,
  val hapticsEnabled: Boolean = true,
  val hapticStrength: HapticStrength = HapticStrength.CRISP,
  val soundEffectsEnabled: Boolean = true,
  val soundTheme: SoundTheme = SoundTheme.CRISP_GLASS,
  val openingAnimationEnabled: Boolean = true,
  val greetingStyle: GreetingStyle = GreetingStyle.ADAPTIVE,
  val reduceMotion: Boolean = false,
  val remindersEnabled: Boolean = false,
  val reminderIntervalDays: Int = 3,
  val reminderHour: Int = 9,
  val reminderMinute: Int = 0,
  val lastReminderSentMillis: Long = 0L,
  val launchCount: Int = 0,
  val batteryFriendlyScheduling: Boolean = true,
  val weeklyReportEnabled: Boolean = true,
  val largeFileAlertEnabled: Boolean = true,
  val duplicateReminderEnabled: Boolean = true,
  val downloadsMonitorEnabled: Boolean = true,
  val clipboardReminderEnabled: Boolean = false,
  val appLockEnabled: Boolean = false,
  val hasAppLockPin: Boolean = false,
  val hasCompletedOnboarding: Boolean = false,
  val largeFileThresholdBytes: Long = 50L * 1024L * 1024L,
  val oldDownloadThresholdDays: Int = 30,
  val screenshotAgeDays: Int = 30,
  val includeEmptyDirs: Boolean = true,
  val showSystemApps: Boolean = false,
  val dualPaneFiles: Boolean = false,
  val fileGridMode: Boolean = false
)

class CleanerPreferences(private val context: Context) {
  private object Keys {
    val SCHEMA_VERSION = intPreferencesKey("settings_schema_version")
    val PROFILE_NAME = stringPreferencesKey("profile_name")
    val DEVICE_LABEL = stringPreferencesKey("device_label")
    val AVATAR_ID = intPreferencesKey("avatar_id")
    val STORAGE_GOAL_FREE_GB = intPreferencesKey("storage_goal_free_gb")
    val LOCAL_ACCOUNT_CONFIGURED = booleanPreferencesKey("local_account_configured")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
    val HAPTIC_STRENGTH = stringPreferencesKey("haptic_strength")
    val SOUND_EFFECTS_ENABLED = booleanPreferencesKey("sound_effects_enabled")
    val SOUND_THEME = stringPreferencesKey("sound_theme")
    val OPENING_ANIMATION_ENABLED = booleanPreferencesKey("opening_animation_enabled")
    val GREETING_STYLE = stringPreferencesKey("greeting_style")
    val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
    val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
    val REMINDER_INTERVAL_DAYS = intPreferencesKey("reminder_interval_days")
    val REMINDER_HOUR = intPreferencesKey("reminder_hour")
    val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
    val LAST_REMINDER_SENT_MILLIS = longPreferencesKey("last_reminder_sent_millis")
    val LAUNCH_COUNT = intPreferencesKey("launch_count")
    val BATTERY_FRIENDLY_SCHED = booleanPreferencesKey("battery_friendly_sched")
    val WEEKLY_REPORT_ENABLED = booleanPreferencesKey("weekly_report_enabled")
    val LARGE_FILE_ALERT_ENABLED = booleanPreferencesKey("large_file_alert_enabled")
    val DUPLICATE_REMINDER_ENABLED = booleanPreferencesKey("duplicate_reminder_enabled")
    val DOWNLOADS_MONITOR_ENABLED = booleanPreferencesKey("downloads_monitor_enabled")
    val CLIPBOARD_REMINDER_ENABLED = booleanPreferencesKey("clipboard_reminder_enabled")
    val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
    val APP_LOCK_PIN_HASH = stringPreferencesKey("app_lock_pin_hash")
    val APP_LOCK_PIN_SALT = stringPreferencesKey("app_lock_pin_salt")
    val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    val LARGE_THRESHOLD_BYTES = longPreferencesKey("large_threshold_bytes")
    val OLD_DOWNLOAD_DAYS = intPreferencesKey("old_download_days")
    val SCREENSHOT_AGE_DAYS = intPreferencesKey("screenshot_age_days")
    val INCLUDE_EMPTY_DIRS = booleanPreferencesKey("include_empty_dirs")
    val SHOW_SYSTEM_APPS = booleanPreferencesKey("show_system_apps")
    val DUAL_PANE_FILES = booleanPreferencesKey("dual_pane_files")
    val FILE_GRID_MODE = booleanPreferencesKey("file_grid_mode")
  }

  val settingsFlow: Flow<CleanerSettings> = context.cleanerDataStore.data.map { prefs ->
    val modeName = prefs[Keys.THEME_MODE] ?: AppThemeMode.LIGHT.name
    val hapticName = prefs[Keys.HAPTIC_STRENGTH] ?: HapticStrength.CRISP.name
    val soundThemeName = prefs[Keys.SOUND_THEME] ?: SoundTheme.CRISP_GLASS.name
    val greetingName = prefs[Keys.GREETING_STYLE] ?: GreetingStyle.ADAPTIVE.name
    val pinHash = prefs[Keys.APP_LOCK_PIN_HASH].orEmpty()

    CleanerSettings(
      schemaVersion = (prefs[Keys.SCHEMA_VERSION] ?: AppResilienceBrain.CURRENT_SETTINGS_SCHEMA_VERSION),
      profileName = prefs[Keys.PROFILE_NAME]?.trim().orEmpty(),
      deviceLabel = prefs[Keys.DEVICE_LABEL]?.takeIf { it.isNotBlank() } ?: "My Phone",
      avatarId = (prefs[Keys.AVATAR_ID] ?: 0).coerceIn(0, 5),
      storageGoalFreeGb = (prefs[Keys.STORAGE_GOAL_FREE_GB] ?: 10).coerceIn(2, 64),
      isLocalAccountConfigured = prefs[Keys.LOCAL_ACCOUNT_CONFIGURED] ?: false,
      themeMode = runCatching { AppThemeMode.valueOf(modeName) }.getOrDefault(AppThemeMode.LIGHT),
      hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
      hapticStrength = runCatching { HapticStrength.valueOf(hapticName) }.getOrDefault(HapticStrength.CRISP),
      soundEffectsEnabled = prefs[Keys.SOUND_EFFECTS_ENABLED] ?: true,
      soundTheme = runCatching { SoundTheme.valueOf(soundThemeName) }.getOrDefault(SoundTheme.CRISP_GLASS),
      openingAnimationEnabled = prefs[Keys.OPENING_ANIMATION_ENABLED] ?: true,
      greetingStyle = runCatching { GreetingStyle.valueOf(greetingName) }.getOrDefault(GreetingStyle.ADAPTIVE),
      reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
      remindersEnabled = prefs[Keys.REMINDERS_ENABLED] ?: false,
      reminderIntervalDays = (prefs[Keys.REMINDER_INTERVAL_DAYS] ?: 3).coerceIn(1, 30),
      reminderHour = (prefs[Keys.REMINDER_HOUR] ?: 9).coerceIn(0, 23),
      reminderMinute = (prefs[Keys.REMINDER_MINUTE] ?: 0).coerceIn(0, 59),
      lastReminderSentMillis = prefs[Keys.LAST_REMINDER_SENT_MILLIS] ?: 0L,
      launchCount = (prefs[Keys.LAUNCH_COUNT] ?: 0).coerceAtLeast(0),
      batteryFriendlyScheduling = prefs[Keys.BATTERY_FRIENDLY_SCHED] ?: true,
      weeklyReportEnabled = prefs[Keys.WEEKLY_REPORT_ENABLED] ?: true,
      largeFileAlertEnabled = prefs[Keys.LARGE_FILE_ALERT_ENABLED] ?: true,
      duplicateReminderEnabled = prefs[Keys.DUPLICATE_REMINDER_ENABLED] ?: true,
      downloadsMonitorEnabled = prefs[Keys.DOWNLOADS_MONITOR_ENABLED] ?: true,
      clipboardReminderEnabled = prefs[Keys.CLIPBOARD_REMINDER_ENABLED] ?: false,
      appLockEnabled = (prefs[Keys.APP_LOCK_ENABLED] ?: false) && pinHash.isNotEmpty(),
      hasAppLockPin = pinHash.isNotEmpty(),
      hasCompletedOnboarding = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
      largeFileThresholdBytes = (prefs[Keys.LARGE_THRESHOLD_BYTES] ?: (50L * 1024L * 1024L))
        .coerceIn(5L * 1024L * 1024L, 2L * 1024L * 1024L * 1024L),
      oldDownloadThresholdDays = (prefs[Keys.OLD_DOWNLOAD_DAYS] ?: 30).coerceIn(7, 365),
      screenshotAgeDays = (prefs[Keys.SCREENSHOT_AGE_DAYS] ?: 30).coerceIn(7, 365),
      includeEmptyDirs = prefs[Keys.INCLUDE_EMPTY_DIRS] ?: true,
      showSystemApps = prefs[Keys.SHOW_SYSTEM_APPS] ?: false,
      dualPaneFiles = prefs[Keys.DUAL_PANE_FILES] ?: false,
      fileGridMode = prefs[Keys.FILE_GRID_MODE] ?: false
    )
  }

  suspend fun incrementLaunchCountAndMigrateSchema() {
    context.cleanerDataStore.edit { prefs ->
      prefs[Keys.SCHEMA_VERSION] = AppResilienceBrain.CURRENT_SETTINGS_SCHEMA_VERSION
      prefs[Keys.LAUNCH_COUNT] = (prefs[Keys.LAUNCH_COUNT] ?: 0) + 1
    }
  }

  suspend fun saveLocalAccount(
    name: String,
    deviceLabel: String,
    avatarId: Int,
    storageGoalFreeGb: Int
  ) {
    context.cleanerDataStore.edit { prefs ->
      prefs[Keys.PROFILE_NAME] = name.trim().take(28)
      prefs[Keys.DEVICE_LABEL] = deviceLabel.trim().ifBlank { "My Phone" }.take(28)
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
      val trimmed = name.trim().take(28)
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

  suspend fun setHapticStrength(strength: HapticStrength) {
    context.cleanerDataStore.edit { it[Keys.HAPTIC_STRENGTH] = strength.name }
  }

  suspend fun setSoundEffectsEnabled(enabled: Boolean) {
    context.cleanerDataStore.edit { it[Keys.SOUND_EFFECTS_ENABLED] = enabled }
  }

  suspend fun setSoundTheme(theme: SoundTheme) {
    context.cleanerDataStore.edit { it[Keys.SOUND_THEME] = theme.name }
  }

  suspend fun setOpeningAnimationEnabled(enabled: Boolean) {
    context.cleanerDataStore.edit { it[Keys.OPENING_ANIMATION_ENABLED] = enabled }
  }

  suspend fun setGreetingStyle(style: GreetingStyle) {
    context.cleanerDataStore.edit { it[Keys.GREETING_STYLE] = style.name }
  }

  suspend fun setReduceMotion(reduce: Boolean) {
    context.cleanerDataStore.edit { it[Keys.REDUCE_MOTION] = reduce }
  }

  suspend fun setRemindersEnabled(enabled: Boolean) {
    context.cleanerDataStore.edit { it[Keys.REMINDERS_ENABLED] = enabled }
  }

  suspend fun setReminderIntervalDays(days: Int) {
    context.cleanerDataStore.edit { it[Keys.REMINDER_INTERVAL_DAYS] = days.coerceIn(1, 30) }
  }

  suspend fun setReminderTime(hour: Int, minute: Int) {
    context.cleanerDataStore.edit {
      it[Keys.REMINDER_HOUR] = hour.coerceIn(0, 23)
      it[Keys.REMINDER_MINUTE] = minute.coerceIn(0, 59)
    }
  }

  suspend fun recordReminderSent(timestampMillis: Long = System.currentTimeMillis()) {
    context.cleanerDataStore.edit { it[Keys.LAST_REMINDER_SENT_MILLIS] = timestampMillis }
  }

  suspend fun setBatteryFriendlyScheduling(enabled: Boolean) {
    context.cleanerDataStore.edit { it[Keys.BATTERY_FRIENDLY_SCHED] = enabled }
  }

  suspend fun setWeeklyReportEnabled(enabled: Boolean) {
    context.cleanerDataStore.edit { it[Keys.WEEKLY_REPORT_ENABLED] = enabled }
  }

  suspend fun setLargeFileAlertEnabled(enabled: Boolean) {
    context.cleanerDataStore.edit { it[Keys.LARGE_FILE_ALERT_ENABLED] = enabled }
  }

  suspend fun setDuplicateReminderEnabled(enabled: Boolean) {
    context.cleanerDataStore.edit { it[Keys.DUPLICATE_REMINDER_ENABLED] = enabled }
  }

  suspend fun setDownloadsMonitorEnabled(enabled: Boolean) {
    context.cleanerDataStore.edit { it[Keys.DOWNLOADS_MONITOR_ENABLED] = enabled }
  }

  suspend fun setClipboardReminderEnabled(enabled: Boolean) {
    context.cleanerDataStore.edit { it[Keys.CLIPBOARD_REMINDER_ENABLED] = enabled }
  }

  suspend fun setAppLockPin(pin: String) {
    val cleanPin = pin.trim()
    if (cleanPin.length < 4) return
    val salt = ByteArray(16).apply { SecureRandom().nextBytes(this) }
    val derived = derivePinHash(cleanPin, salt)
    context.cleanerDataStore.edit { prefs ->
      prefs[Keys.APP_LOCK_PIN_SALT] = Base64.encodeToString(salt, Base64.NO_WRAP)
      prefs[Keys.APP_LOCK_PIN_HASH] = Base64.encodeToString(derived, Base64.NO_WRAP)
      prefs[Keys.APP_LOCK_ENABLED] = true
    }
  }

  suspend fun verifyAppLockPin(pin: String): Boolean {
    val prefs = context.cleanerDataStore.data.first()
    val savedHashStr = prefs[Keys.APP_LOCK_PIN_HASH] ?: return false
    val savedSaltStr = prefs[Keys.APP_LOCK_PIN_SALT] ?: return false
    val salt = runCatching { Base64.decode(savedSaltStr, Base64.NO_WRAP) }.getOrNull() ?: return false
    val expected = runCatching { Base64.decode(savedHashStr, Base64.NO_WRAP) }.getOrNull() ?: return false
    val actual = derivePinHash(pin.trim(), salt)
    return MessageDigest.isEqual(expected, actual)
  }

  suspend fun setAppLockEnabled(enabled: Boolean) {
    context.cleanerDataStore.edit { prefs ->
      if (!enabled) {
        prefs[Keys.APP_LOCK_ENABLED] = false
      } else if (!prefs[Keys.APP_LOCK_PIN_HASH].isNullOrEmpty()) {
        prefs[Keys.APP_LOCK_ENABLED] = true
      }
    }
  }

  suspend fun clearAppLock() {
    context.cleanerDataStore.edit { prefs ->
      prefs[Keys.APP_LOCK_ENABLED] = false
      prefs.remove(Keys.APP_LOCK_PIN_HASH)
      prefs.remove(Keys.APP_LOCK_PIN_SALT)
    }
  }

  suspend fun setOnboardingCompleted(completed: Boolean) {
    context.cleanerDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
  }

  suspend fun setLargeFileThresholdBytes(bytes: Long) {
    context.cleanerDataStore.edit { it[Keys.LARGE_THRESHOLD_BYTES] = bytes.coerceAtLeast(5L * 1024L * 1024L) }
  }

  suspend fun setOldDownloadThresholdDays(days: Int) {
    context.cleanerDataStore.edit { it[Keys.OLD_DOWNLOAD_DAYS] = days.coerceIn(7, 365) }
  }

  suspend fun setScreenshotAgeDays(days: Int) {
    context.cleanerDataStore.edit { it[Keys.SCREENSHOT_AGE_DAYS] = days.coerceIn(7, 365) }
  }

  suspend fun setIncludeEmptyDirs(include: Boolean) {
    context.cleanerDataStore.edit { it[Keys.INCLUDE_EMPTY_DIRS] = include }
  }

  suspend fun setShowSystemApps(show: Boolean) {
    context.cleanerDataStore.edit { it[Keys.SHOW_SYSTEM_APPS] = show }
  }

  suspend fun setDualPaneFiles(enabled: Boolean) {
    context.cleanerDataStore.edit { it[Keys.DUAL_PANE_FILES] = enabled }
  }

  suspend fun setFileGridMode(enabled: Boolean) {
    context.cleanerDataStore.edit { it[Keys.FILE_GRID_MODE] = enabled }
  }

  private fun derivePinHash(pin: String, salt: ByteArray): ByteArray {
    val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
    val spec = PBEKeySpec(pin.toCharArray(), salt, 12_000, 256)
    return factory.generateSecret(spec).encoded
  }
}
