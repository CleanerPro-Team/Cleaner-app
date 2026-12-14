package com.nishant.cleanerpro.engine

import com.nishant.cleanerpro.domain.model.GreetingStyle
import com.nishant.cleanerpro.domain.model.PersonalizedGreetingBundle
import java.util.Calendar
import kotlin.math.abs

/**
 * Pure Kotlin personalized message & copy generator.
 * Guarantees varied, context-aware messages across sessions rather than static boilerplate.
 */
object PersonalizationMessageEngine {

  fun buildGreetingBundle(
    hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
    dayOfYear: Int = Calendar.getInstance().get(Calendar.DAY_OF_YEAR),
    profileName: String,
    greetingStyle: GreetingStyle,
    freeBytes: Long,
    totalBytes: Long,
    goalFreeGb: Int,
    safeJunkBytes: Long = 0L,
    variantSeed: Int = 0
  ): PersonalizedGreetingBundle {
    val cleanName = profileName.trim().ifBlank { "there" }
    val hasPersonalName = profileName.trim().isNotEmpty()
    val timePeriod = when (hourOfDay) {
      in 5..11 -> "morning"
      in 12..16 -> "afternoon"
      in 17..20 -> "evening"
      else -> "night"
    }

    val freePct = if (totalBytes > 0L) ((freeBytes.toDouble() / totalBytes.toDouble()) * 100.0).toInt() else -1
    val goalBytes = goalFreeGb.toLong() * 1_000_000_000L
    val belowGoal = totalBytes > 0L && freeBytes < goalBytes

    val greetingsPool = when (greetingStyle) {
      GreetingStyle.MINIMAL -> listOf(
        "Good $timePeriod",
        if (hasPersonalName) "Welcome back, $cleanName" else "Ready to scan",
        "Storage Overview"
      )
      GreetingStyle.MOTIVATIONAL -> when (timePeriod) {
        "morning" -> listOf(
          "Rise & shine${if (hasPersonalName) ", $cleanName" else ""}",
          "Fresh morning boost${if (hasPersonalName) ", $cleanName" else ""}",
          "Start sharp today${if (hasPersonalName) ", $cleanName" else ""}",
          "Clear space, clear mind"
        )
        "afternoon" -> listOf(
          "Midday speed check${if (hasPersonalName) ", $cleanName" else ""}",
          "Keep momentum rolling",
          "Afternoon storage tune-up",
          "Power through clutter"
        )
        "evening" -> listOf(
          "Evening refresh${if (hasPersonalName) ", $cleanName" else ""}",
          "Wrap up with clean storage",
          "Reclaim space before tomorrow",
          "Smooth evening checkup"
        )
        else -> listOf(
          "Quiet night tune-up${if (hasPersonalName) ", $cleanName" else ""}",
          "Calm late-night check",
          "Prep your phone for tomorrow",
          "Silent storage sweep"
        )
      }
      GreetingStyle.FRIENDLY -> listOf(
        "Good $timePeriod${if (hasPersonalName) ", $cleanName" else ""}",
        if (hasPersonalName) "Hey $cleanName, glad you're here" else "Hey! Ready for a checkup?",
        if (hasPersonalName) "Nice to see you, $cleanName" else "Your device buddy is ready",
        "Hope your $timePeriod is going great${if (hasPersonalName) ", $cleanName" else ""}"
      )
      GreetingStyle.ADAPTIVE -> when (timePeriod) {
        "morning" -> listOf(
          "Good morning${if (hasPersonalName) ", $cleanName" else ""}",
          "A crisp morning start",
          "Morning storage pulse",
          if (hasPersonalName) "Ready for today, $cleanName" else "Fresh device check"
        )
        "afternoon" -> listOf(
          "Good afternoon${if (hasPersonalName) ", $cleanName" else ""}",
          "Afternoon performance check",
          if (hasPersonalName) "Keeping things snappy, $cleanName" else "Midday clutter check",
          "Quick afternoon sweep"
        )
        "evening" -> listOf(
          "Good evening${if (hasPersonalName) ", $cleanName" else ""}",
          "Evening unwind & tidy",
          if (hasPersonalName) "Wrapping up the day, $cleanName" else "Evening space checkup",
          "Smooth finish for today"
        )
        else -> listOf(
          "Good night${if (hasPersonalName) ", $cleanName" else ""}",
          "Quiet midnight tune-up",
          "Night-mode storage care",
          if (hasPersonalName) "Resting easy, $cleanName" else "Calm overnight check"
        )
      }
    }

    val variantIndex = abs(variantSeed + dayOfYear + hourOfDay) % greetingsPool.size
    val chosenHeadline = greetingsPool[variantIndex]

    val statusInsight = when {
      totalBytes <= 0L -> "Tap Smart Scan to inspect real filesystem volumes."
      safeJunkBytes >= 20L * 1024L * 1024L ->
        "${FormatUtils.formatBinaryBytes(safeJunkBytes)} safe cache ready to clear cleanly."
      belowGoal ->
        "Free space (${FormatUtils.formatStorageBytes(freeBytes)}) is below your ${goalFreeGb} GB goal — a quick scan helps."
      freePct in 0..14 ->
        "Storage is tight ($freePct% free). Review large files or duplicates."
      freePct >= 35 ->
        "${FormatUtils.formatStorageBytes(freeBytes)} free ($freePct%) — looking healthy and fast."
      else ->
        "${FormatUtils.formatStorageBytes(freeBytes)} available of ${FormatUtils.formatStorageBytes(totalBytes)}."
    }

    val reminderPairs = listOf(
      "Storage Checkup for ${if (hasPersonalName) cleanName else "Your Phone"}" to
        if (totalBytes > 0L) {
          "${FormatUtils.formatStorageBytes(freeBytes)} free (${100 - freePct.coerceIn(0, 100)}% used). ${
            if (safeJunkBytes > 0L) "${FormatUtils.formatBinaryBytes(safeJunkBytes)} safe temp ready." else "Tap for a quick clutter check."
          }"
        } else {
          "Tap to inspect temp cache, duplicates, and old APKs."
        },
      "Keep ${FormatUtils.formatStorageBytes(freeBytes.coerceAtLeast(0L))} Feeling Fast" to
        if (belowGoal) {
          "Free space dipped under your ${goalFreeGb} GB target. Run Quick Clean when you have a minute."
        } else {
          "Regular sweeps prevent Downloads and thumbnails from piling up."
        },
      "Scheduled Cleaner Pro Pulse" to
        if (totalBytes > 0L) {
          "Measured ${FormatUtils.formatBinaryBytes(freeBytes)} available. Tap to review top cleanup picks."
        } else {
          "Open Cleaner Pro to verify current storage and RAM health."
        }
    )
    val reminderChoice = reminderPairs[(variantIndex + dayOfYear) % reminderPairs.size]

    val timeLabel = when (timePeriod) {
      "morning" -> "Good morning"
      "afternoon" -> "Good afternoon"
      "evening" -> "Good evening"
      else -> "Good night"
    }

    return PersonalizedGreetingBundle(
      greetingLabel = timeLabel,
      headlineMessage = chosenHeadline,
      statusInsight = statusInsight,
      reminderTitle = reminderChoice.first,
      reminderBody = reminderChoice.second,
      variantIndex = variantIndex
    )
  }
}
