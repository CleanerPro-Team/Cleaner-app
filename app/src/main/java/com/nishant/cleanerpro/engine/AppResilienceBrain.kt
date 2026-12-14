package com.nishant.cleanerpro.engine

import com.nishant.cleanerpro.data.local.AppThemeMode
import com.nishant.cleanerpro.domain.model.GreetingStyle
import com.nishant.cleanerpro.domain.model.HapticStrength
import com.nishant.cleanerpro.domain.model.SoundTheme
import kotlinx.coroutines.CancellationException
import java.util.concurrent.CopyOnWriteArrayList

data class MigratedBackupSettings(
  val schemaVersion: Int,
  val migratedFromVersion: Int,
  val profileName: String,
  val deviceLabel: String,
  val avatarId: Int,
  val storageGoalFreeGb: Int,
  val themeMode: AppThemeMode,
  val hapticsEnabled: Boolean,
  val hapticStrength: HapticStrength,
  val soundEffectsEnabled: Boolean,
  val soundTheme: SoundTheme,
  val openingAnimationEnabled: Boolean,
  val greetingStyle: GreetingStyle,
  val reduceMotion: Boolean,
  val remindersEnabled: Boolean,
  val reminderIntervalDays: Int,
  val reminderHour: Int,
  val reminderMinute: Int,
  val batteryFriendlyScheduling: Boolean,
  val weeklyReportEnabled: Boolean,
  val largeFileAlertEnabled: Boolean,
  val duplicateReminderEnabled: Boolean,
  val downloadsMonitorEnabled: Boolean,
  val largeFileThresholdBytes: Long,
  val oldDownloadThresholdDays: Int,
  val screenshotAgeDays: Int,
  val includeEmptyDirs: Boolean
)

/**
 * Centralized Resilience, Schema Migration & Error-Boundary Engine ("Brain").
 * - Upgrades v1 settings/backup envelopes cleanly to v2 without losing user data.
 * - Sanitizes and clamps out-of-range fields from malformed imports or future app downgrades.
 * - Captures bounded non-fatal recovery events so edge-case errors degrade gracefully.
 */
object AppResilienceBrain {
  const val CURRENT_SETTINGS_SCHEMA_VERSION = 2
  private const val MAX_EVENTS = 25

  private val recentRecoveredErrors = CopyOnWriteArrayList<String>()

  @Volatile
  var lastMigrationSummary: String = "Schema v$CURRENT_SETTINGS_SCHEMA_VERSION ready"
    private set

  fun recordRecovery(scope: String, throwable: Throwable): String {
    val msg = "$scope: ${throwable.localizedMessage ?: throwable::class.java.simpleName}"
    recentRecoveredErrors.add(0, msg)
    while (recentRecoveredErrors.size > MAX_EVENTS) {
      recentRecoveredErrors.removeAt(recentRecoveredErrors.lastIndex)
    }
    return msg
  }

  fun recoveredErrorCount(): Int = recentRecoveredErrors.size

  fun latestRecoveredError(): String? = recentRecoveredErrors.firstOrNull()

  suspend inline fun <T> guardSuspend(
    scope: String,
    fallback: T,
    crossinline onError: (String) -> Unit = {},
    crossinline block: suspend () -> T
  ): T {
    return try {
      block()
    } catch (c: CancellationException) {
      throw c
    } catch (t: Throwable) {
      val msg = recordRecovery(scope, t)
      onError(msg)
      fallback
    }
  }

  fun parseAndMigrateBackupJson(rawJson: String): Result<MigratedBackupSettings> = runCatching {
    val map = PureJsonObjectParser(rawJson).parseObject()
    fun optInt(key: String, default: Int): Int =
      (map[key] as? Number)?.toInt() ?: (map[key] as? String)?.toIntOrNull() ?: default
    fun optLong(key: String, default: Long): Long =
      (map[key] as? Number)?.toLong() ?: (map[key] as? String)?.toLongOrNull() ?: default
    fun optBool(key: String, default: Boolean): Boolean =
      (map[key] as? Boolean) ?: (map[key] as? String)?.toBooleanStrictOrNull() ?: default
    fun optString(key: String, default: String): String =
      map[key]?.toString() ?: default

    val sourceVersion = optInt("version", 1).coerceAtLeast(1)

    val themeMode = parseEnumSafe(optString("themeMode", AppThemeMode.LIGHT.name), AppThemeMode.LIGHT)
    val hapticStrength = parseEnumSafe(optString("hapticStrength", HapticStrength.CRISP.name), HapticStrength.CRISP)
    val soundTheme = parseEnumSafe(optString("soundTheme", SoundTheme.CRISP_GLASS.name), SoundTheme.CRISP_GLASS)
    val greetingStyle = parseEnumSafe(optString("greetingStyle", GreetingStyle.ADAPTIVE.name), GreetingStyle.ADAPTIVE)

    val migrated = MigratedBackupSettings(
      schemaVersion = CURRENT_SETTINGS_SCHEMA_VERSION,
      migratedFromVersion = sourceVersion,
      profileName = optString("profileName", "").trim().take(28),
      deviceLabel = optString("deviceLabel", "My Phone").trim().ifBlank { "My Phone" }.take(28),
      avatarId = optInt("avatarId", 0).coerceIn(0, 5),
      storageGoalFreeGb = optInt("storageGoalFreeGb", 10).coerceIn(2, 64),
      themeMode = themeMode,
      hapticsEnabled = optBool("hapticsEnabled", true),
      hapticStrength = hapticStrength,
      soundEffectsEnabled = optBool("soundEffectsEnabled", true),
      soundTheme = soundTheme,
      openingAnimationEnabled = optBool("openingAnimationEnabled", true),
      greetingStyle = greetingStyle,
      reduceMotion = optBool("reduceMotion", false),
      remindersEnabled = optBool("remindersEnabled", false),
      reminderIntervalDays = optInt("reminderIntervalDays", 3).coerceIn(1, 30),
      reminderHour = optInt("reminderHour", 9).coerceIn(0, 23),
      reminderMinute = optInt("reminderMinute", 0).coerceIn(0, 59),
      batteryFriendlyScheduling = optBool("batteryFriendlyScheduling", true),
      weeklyReportEnabled = optBool("weeklyReportEnabled", true),
      largeFileAlertEnabled = optBool("largeFileAlertEnabled", true),
      duplicateReminderEnabled = optBool("duplicateReminderEnabled", true),
      downloadsMonitorEnabled = optBool("downloadsMonitorEnabled", true),
      largeFileThresholdBytes = optLong("largeFileThresholdBytes", 50L * 1024L * 1024L)
        .coerceIn(5L * 1024L * 1024L, 2L * 1024L * 1024L * 1024L),
      oldDownloadThresholdDays = optInt("oldDownloadThresholdDays", 30).coerceIn(7, 365),
      screenshotAgeDays = optInt("screenshotAgeDays", 30).coerceIn(7, 365),
      includeEmptyDirs = optBool("includeEmptyDirs", true)
    )

    lastMigrationSummary = if (sourceVersion < CURRENT_SETTINGS_SCHEMA_VERSION) {
      "Upgraded backup v$sourceVersion → v$CURRENT_SETTINGS_SCHEMA_VERSION cleanly"
    } else {
      "Validated v$sourceVersion backup cleanly"
    }
    migrated
  }.onFailure { t ->
    recordRecovery("BackupImport", t)
  }

  private inline fun <reified T : Enum<T>> parseEnumSafe(raw: String, default: T): T {
    return enumValues<T>().firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: default
  }

  /**
   * Minimal pure-Kotlin RFC-8259 JSON object reader so backup migration is zero-dependency and
   * never hits Android framework `org.json` unit-test stubs.
   */
  private class PureJsonObjectParser(private val src: String) {
    private var idx = 0

    fun parseObject(): Map<String, Any?> {
      skipWs()
      require(idx < src.length && src[idx] == '{') { "Expected JSON object start '{'" }
      idx++
      val result = linkedMapOf<String, Any?>()
      skipWs()
      if (idx < src.length && src[idx] == '}') {
        idx++
        skipWs()
        require(idx == src.length) { "Trailing characters after JSON object" }
        return result
      }
      while (true) {
        skipWs()
        val key = parseString()
        skipWs()
        require(idx < src.length && src[idx] == ':') { "Expected ':' after key '$key'" }
        idx++
        skipWs()
        result[key] = parseValue()
        skipWs()
        require(idx < src.length) { "Unexpected end of JSON" }
        when (src[idx]) {
          ',' -> idx++
          '}' -> {
            idx++
            skipWs()
            require(idx == src.length) { "Trailing characters after JSON object" }
            return result
          }
          else -> throw IllegalArgumentException("Expected ',' or '}' in JSON")
        }
      }
    }

    private fun parseValue(): Any? {
      skipWs()
      require(idx < src.length) { "Unexpected end of JSON value" }
      return when (src[idx]) {
        '"' -> parseString()
        '{' -> parseObjectNested()
        '[' -> parseArray()
        't' -> expectLiteral("true", true)
        'f' -> expectLiteral("false", false)
        'n' -> expectLiteral("null", null)
        '-', in '0'..'9' -> parseNumber()
        else -> throw IllegalArgumentException("Unexpected token '${src[idx]}' at index $idx")
      }
    }

    private fun parseObjectNested(): Map<String, Any?> {
      idx++ // '{'
      val nested = linkedMapOf<String, Any?>()
      skipWs()
      if (idx < src.length && src[idx] == '}') {
        idx++
        return nested
      }
      while (true) {
        skipWs()
        val k = parseString()
        skipWs()
        require(idx < src.length && src[idx] == ':') { "Expected ':'" }
        idx++
        nested[k] = parseValue()
        skipWs()
        require(idx < src.length) { "Unexpected EOF in nested object" }
        when (src[idx]) {
          ',' -> idx++
          '}' -> {
            idx++
            return nested
          }
          else -> throw IllegalArgumentException("Expected ',' or '}'")
        }
      }
    }

    private fun parseArray(): List<Any?> {
      idx++ // '['
      val list = mutableListOf<Any?>()
      skipWs()
      if (idx < src.length && src[idx] == ']') {
        idx++
        return list
      }
      while (true) {
        list.add(parseValue())
        skipWs()
        require(idx < src.length) { "Unexpected EOF in array" }
        when (src[idx]) {
          ',' -> idx++
          ']' -> {
            idx++
            return list
          }
          else -> throw IllegalArgumentException("Expected ',' or ']'")
        }
      }
    }

    private fun parseString(): String {
      require(idx < src.length && src[idx] == '"') { "Expected string quote at $idx" }
      idx++
      val sb = StringBuilder()
      while (idx < src.length) {
        val c = src[idx++]
        when (c) {
          '"' -> return sb.toString()
          '\\' -> {
            require(idx < src.length) { "Unterminated escape" }
            when (val esc = src[idx++]) {
              '"', '\\', '/' -> sb.append(esc)
              'b' -> sb.append('\b')
              'f' -> sb.append('\u000C')
              'n' -> sb.append('\n')
              'r' -> sb.append('\r')
              't' -> sb.append('\t')
              'u' -> {
                require(idx + 4 <= src.length) { "Invalid unicode escape" }
                val code = src.substring(idx, idx + 4).toInt(16)
                sb.append(code.toChar())
                idx += 4
              }
              else -> throw IllegalArgumentException("Invalid escape \\$esc")
            }
          }
          else -> sb.append(c)
        }
      }
      throw IllegalArgumentException("Unterminated JSON string")
    }

    private fun parseNumber(): Number {
      val start = idx
      if (src[idx] == '-') idx++
      while (idx < src.length && src[idx] in '0'..'9') idx++
      var isFloat = false
      if (idx < src.length && src[idx] == '.') {
        isFloat = true
        idx++
        require(idx < src.length && src[idx] in '0'..'9') { "Invalid decimal number" }
        while (idx < src.length && src[idx] in '0'..'9') idx++
      }
      if (idx < src.length && (src[idx] == 'e' || src[idx] == 'E')) {
        isFloat = true
        idx++
        if (idx < src.length && (src[idx] == '+' || src[idx] == '-')) idx++
        require(idx < src.length && src[idx] in '0'..'9') { "Invalid exponent" }
        while (idx < src.length && src[idx] in '0'..'9') idx++
      }
      val token = src.substring(start, idx)
      return if (isFloat) token.toDouble() else token.toLong()
    }

    private fun <T> expectLiteral(lit: String, value: T): T {
      require(src.startsWith(lit, idx)) { "Expected literal $lit" }
      idx += lit.length
      return value
    }

    private fun skipWs() {
      while (idx < src.length && src[idx].isWhitespace()) idx++
    }
  }
}
