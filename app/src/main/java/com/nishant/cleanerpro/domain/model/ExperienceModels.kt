package com.nishant.cleanerpro.domain.model

enum class HapticStrength(val label: String, val durationMs: Long, val amplitude: Int) {
  LIGHT("Gentle", 11L, 65),
  CRISP("Crisp", 17L, 140),
  FIRM("Firm", 25L, 225)
}

enum class SoundTheme(val label: String, val description: String) {
  CRISP_GLASS("Crisp Glass", "Liquid harmonic clicks & bells"),
  STUDIO_MINIMAL("Studio Minimal", "Ultra-clean subtle soft ticks"),
  TACTILE_SOFT("Tactile Soft", "Warm acoustic & gentle tones")
}

enum class GreetingStyle(val label: String) {
  ADAPTIVE("Smart & Varied"),
  MOTIVATIONAL("Energizing"),
  FRIENDLY("Warm & Personal"),
  MINIMAL("Clean & Brief")
}

enum class SoundCue {
  TAP,
  NAV_SWITCH,
  CHIP,
  TOGGLE_ON,
  TOGGLE_OFF,
  SCAN_START,
  SCAN_COMPLETE,
  WARNING,
  WELCOME_SWELL,
  CLEANUP_SUCCESS
}

data class PersonalizedGreetingBundle(
  val greetingLabel: String,
  val headlineMessage: String,
  val statusInsight: String,
  val reminderTitle: String,
  val reminderBody: String,
  val variantIndex: Int
)

data class AppHealthDiagnostics(
  val schemaVersion: Int,
  val lastMigrationSummary: String,
  val recoveredErrorCount: Int,
  val lastRecoveredError: String?,
  val notificationStatusSummary: String,
  val storageAccessSummary: String
)
