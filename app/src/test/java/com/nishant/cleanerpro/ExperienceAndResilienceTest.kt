package com.nishant.cleanerpro

import com.nishant.cleanerpro.data.local.AppThemeMode
import com.nishant.cleanerpro.domain.model.GreetingStyle
import com.nishant.cleanerpro.domain.model.HapticStrength
import com.nishant.cleanerpro.domain.model.SoundCue
import com.nishant.cleanerpro.domain.model.SoundTheme
import com.nishant.cleanerpro.engine.AppResilienceBrain
import com.nishant.cleanerpro.engine.PersonalizationMessageEngine
import com.nishant.cleanerpro.engine.ReminderScheduleCalculator
import com.nishant.cleanerpro.engine.SensoryWaveformSynthesizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ExperienceAndResilienceTest {

  @Test
  fun `personalization engine generates varied headlines across seeds and times`() {
    val morningSet = (0..6).map { seed ->
      PersonalizationMessageEngine.buildGreetingBundle(
        hourOfDay = 9,
        dayOfYear = 100,
        profileName = "Nishant",
        greetingStyle = GreetingStyle.ADAPTIVE,
        freeBytes = 12_000_000_000L,
        totalBytes = 64_000_000_000L,
        goalFreeGb = 10,
        variantSeed = seed
      ).headlineMessage
    }.toSet()

    assertTrue("Expected at least 3 distinct adaptive headlines across launches", morningSet.size >= 3)

    val nightMotivational = PersonalizationMessageEngine.buildGreetingBundle(
      hourOfDay = 23,
      dayOfYear = 100,
      profileName = "Nishant",
      greetingStyle = GreetingStyle.MOTIVATIONAL,
      freeBytes = 3_000_000_000L,
      totalBytes = 64_000_000_000L,
      goalFreeGb = 10,
      variantSeed = 1
    )
    assertEquals("Good night", nightMotivational.greetingLabel)
    assertTrue(nightMotivational.statusInsight.contains("goal", ignoreCase = true))
    assertTrue(nightMotivational.reminderTitle.isNotBlank())
    assertTrue(nightMotivational.reminderBody.isNotBlank())
  }

  @Test
  fun `reminder schedule calculator picks upcoming slot and respects cooldown`() {
    val tz = TimeZone.getTimeZone("UTC")
    val cal = Calendar.getInstance(tz).apply {
      set(2026, Calendar.MAY, 10, 8, 30, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val nowMs = cal.timeInMillis

    // Target 9:00 AM today (still in the future -> same day)
    val sameDayTarget = ReminderScheduleCalculator.computeNextTriggerMillis(
      nowMillis = nowMs,
      intervalDays = 3,
      preferredHour = 9,
      preferredMinute = 0,
      timeZone = tz
    )
    assertEquals(nowMs + 30L * 60_000L, sameDayTarget)

    // Target 7:00 AM (already passed today -> advances by clamped intervalDays = 3)
    val futureTarget = ReminderScheduleCalculator.computeNextTriggerMillis(
      nowMillis = nowMs,
      intervalDays = 3,
      preferredHour = 7,
      preferredMinute = 0,
      timeZone = tz
    )
    assertTrue(futureTarget > nowMs + 2L * 24L * 3600_000L)

    // Anti-double-notify cooldown (default 10h gap)
    assertTrue(ReminderScheduleCalculator.shouldSuppressNotification(lastSentMillis = nowMs - 60_000L, nowMillis = nowMs))
    assertFalse(ReminderScheduleCalculator.shouldSuppressNotification(lastSentMillis = nowMs - 11L * 3600_000L, nowMillis = nowMs))
    assertFalse(ReminderScheduleCalculator.shouldSuppressNotification(lastSentMillis = 0L, nowMillis = nowMs))

    assertEquals("9:00 AM", ReminderScheduleCalculator.formatPreferredTime(9, 0))
    assertEquals("2:05 PM", ReminderScheduleCalculator.formatPreferredTime(14, 5))
    assertEquals("12:00 AM", ReminderScheduleCalculator.formatPreferredTime(0, 0))
  }

  @Test
  fun `resilience brain migrates legacy v1 json and clamps invalid values`() {
    val legacyJson = """
      {
        "profileName": "Nishant",
        "deviceLabel": "Pixel",
        "avatarId": 99,
        "storageGoalFreeGb": 999,
        "themeMode": "DARK",
        "hapticsEnabled": true,
        "soundEffectsEnabled": true,
        "reduceMotion": false,
        "remindersEnabled": true,
        "reminderIntervalDays": 0,
        "largeFileThresholdBytes": 1024
      }
    """.trimIndent()

    val result = AppResilienceBrain.parseAndMigrateBackupJson(legacyJson)
    assertTrue(result.isSuccess)
    val migrated = result.getOrThrow()
    assertEquals(1, migrated.migratedFromVersion)
    assertEquals(AppResilienceBrain.CURRENT_SETTINGS_SCHEMA_VERSION, migrated.schemaVersion)
    assertEquals("Nishant", migrated.profileName)
    assertEquals(5, migrated.avatarId) // clamped from 99
    assertEquals(64, migrated.storageGoalFreeGb) // clamped from 999
    assertEquals(1, migrated.reminderIntervalDays) // clamped from 0
    assertEquals(5L * 1024L * 1024L, migrated.largeFileThresholdBytes) // clamped from 1024 to 5MB min
    assertEquals(AppThemeMode.DARK, migrated.themeMode)
    assertEquals(HapticStrength.CRISP, migrated.hapticStrength) // default on v1 -> v2
    assertEquals(SoundTheme.CRISP_GLASS, migrated.soundTheme)
    assertEquals(GreetingStyle.ADAPTIVE, migrated.greetingStyle)
    assertTrue(migrated.openingAnimationEnabled)

    val badResult = AppResilienceBrain.parseAndMigrateBackupJson("{not valid json")
    assertTrue(badResult.isFailure)
  }

  @Test
  fun `waveform synthesizer generates valid riff wav for every sound theme and cue`() {
    for (theme in SoundTheme.entries) {
      for (cue in SoundCue.entries) {
        val pcm = SensoryWaveformSynthesizer.synthesizeCuePcm(cue, theme)
        assertTrue("Expected non-empty PCM for $theme/$cue", pcm.isNotEmpty())
        val wav = SensoryWaveformSynthesizer.encodeWavBytes(pcm)
        assertEquals(44 + pcm.size * 2, wav.size)
        assertEquals('R'.code.toByte(), wav[0])
        assertEquals('I'.code.toByte(), wav[1])
        assertEquals('F'.code.toByte(), wav[2])
        assertEquals('F'.code.toByte(), wav[3])
        assertEquals('W'.code.toByte(), wav[8])
        assertEquals('A'.code.toByte(), wav[9])
        assertEquals('V'.code.toByte(), wav[10])
        assertEquals('E'.code.toByte(), wav[11])
      }
    }
  }
}
