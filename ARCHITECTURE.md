# Cleaner Pro — System Architecture & Scalability Blueprint

## 1. Architectural Overview (MVVM + Modular Engines)

Cleaner Pro strictly separates **UI Presentation (Jetpack Compose)**, **State Orchestration (`CleanerViewModel`)**, **Domain Models & Pure Logic Calculators**, **Platform Engines**, and **Persistence (Room + DataStore)**.

```
+-------------------------------------------------------------------------+
|                        Jetpack Compose UI Layer                         |
|  DesignerOpeningSplash | Dashboard | Clean | Files | Suite | Settings   |
|  CompositionLocal: LocalSensoryFeedback (haptics + SFX on every click)  |
+------------------------------------+------------------------------------+
                                     | StateFlow<CleanerUiState> / Events
+------------------------------------v------------------------------------+
|                          CleanerViewModel                               |
|  Coroutines + Safe Action Error Boundary (AppResilienceBrain)           |
+--------------------+---------------------------------+------------------+
                     |                                 |
      +--------------v--------------+   +--------------v--------------+
      |     Pure Domain / Logic     |   |      Platform Engines       |
      |-----------------------------|   |-----------------------------|
      | PersonalizationMessageEngine|   | SensoryFeedbackEngine (SFX) |
      | ReminderScheduleCalculator  |   | HapticFeedbackController    |
      | SettingsMigrationEngine     |   | NotificationHelper + Work   |
      | VolumeMath / RamMath        |   | StorageScanner / Executor   |
      | JunkClassifier / Dupes      |   | FileSignatureInspector      |
      +--------------+--------------+   +--------------+--------------+
                     |                                 |
      +--------------v---------------------------------v--------------+
      |                    Persistence & OS Layer                     |
      |  Room DB (v4, MIGRATION_1_2..3_4) | Versioned DataStore (v2)  |
      |  AlarmManager + CleanupReminderReceiver + WorkManager         |
      +---------------------------------------------------------------+
```

---

## 2. End-to-End Data Flow & State Management

1. **Preferences & Schema Migration Flow**:
   - `CleanerPreferences` reads `DataStore<Preferences>` and normalizes any missing or legacy keys through `SettingsMigrationEngine` (`SCHEMA_VERSION = 2`).
   - Any exported/imported JSON backup passes through `AppResilienceBrain.migrateAndValidateBackupJson(...)` before mutating DataStore.
2. **Global Sensory Feedback Flow (`Haptics` + `SFX`)**:
   - `CleanerProApp` observes `state.settings` (`hapticsEnabled`, `hapticStrength`, `soundEffectsEnabled`, `soundTheme`) and provides a remembered `SensoryFeedbackController` via `LocalSensoryFeedback`.
   - Every interactive surface (`GlassCard`, `GlassActionButton`, `NavigationBarItem`, `NavigationRailItem`, `FilterChip`, `Switch`, `Checkbox`, `IconButton`, clickable rows) routes click events through `SensoryFeedbackController`, ensuring consistent tactile vibration + synthesized low-latency SFX without duplicating logic in screens.
3. **Spotify-Style Opening Animation Flow**:
   - On launch (when `!skipLaunchSplash && state.settings.openingAnimationEnabled`), `DesignerOpeningSplash` runs a curated **4.4-second** multi-stage choreography while `CleanerViewModel` pre-warms storage volumes, permissions, and telemetry in parallel.
   - `PersonalizationMessageEngine` selects a non-repeating, time-aware, style-aware personalized greeting and status insight using `lastGreetingVariantSeed`.
   - After 1.1s, a subtle tap-to-enter affordance allows skipping immediately; if `reduceMotion` is active, duration condenses gracefully to ~350 ms.
4. **Reliable Reminder Scheduling Flow**:
   - Updating reminder toggles, interval days, or preferred time invokes `ReminderScheduleCalculator.computeNextTriggerMillis(...)`, updates DataStore, schedules `AlarmManager` (`RTC_WAKEUP` repeating/window), and updates `WorkManager` (`SmartAutomationWorker`).
   - `CleanupReminderReceiver` listens to scheduled alarms **plus** `ACTION_BOOT_COMPLETED` and `ACTION_MY_PACKAGE_REPLACED` using `goAsync()` to re-arm schedules after device reboot or APK updates.
   - `NotificationHelper` enforces a per-interval cooldown via `lastReminderSentMillis` so WorkManager and AlarmManager never double-notify on the same cycle.

---

## 3. SOLID & Clean Code Boundaries

- **Single Responsibility**: `PersonalizationMessageEngine`, `ReminderScheduleCalculator`, `SettingsMigrationEngine`, and `SensoryWaveformSynthesizer` contain zero Android `View` or Compose imports, enabling instant deterministic JVM unit testing.
- **Open/Closed**: Adding a new `SoundTheme`, `GreetingStyle`, `HapticStrength`, or preference key requires extending only the enum/codec and registering a migration step in `SettingsMigrationEngine` without breaking existing UI screens.
- **Dependency Inversion**: UI components consume the `SensoryFeedback` interface via `LocalSensoryFeedback`, avoiding tight coupling to Android `AudioTrack`/`SoundPool`/`Vibrator` APIs (and keeping Compose UI previews & tests crash-free).

---

## 4. Folder Structure

```
app/src/main/java/com/nishant/cleanerpro/
├── data/local/
│   ├── CleanerPreferences.kt        # Versioned DataStore & CleanerSettings
│   ├── CleanerDatabase.kt           # Room v4 + migrations
│   └── CleanerRepository.kt         # Unified data facade
├── domain/model/
│   ├── StorageModels.kt             # Storage, RAM, Scan, Cleanup models
│   └── ExperienceModels.kt          # SoundTheme, HapticStrength, GreetingStyle, HealthStatus
├── engine/
│   ├── AppResilienceBrain.kt        # Schema migration, backup repair, safe error boundaries
│   ├── PersonalizationMessageEngine.kt # Dynamic non-repeating greetings, insights & reminders
│   ├── ReminderScheduleCalculator.kt   # Exact next-trigger & cooldown math
│   ├── SoundFeedbackEngine.kt       # Low-latency SoundPool + PCM waveform synthesizer
│   ├── HapticFeedbackEngine.kt      # API 24-36 Vibrator/VibrationEffect controller
│   ├── CleanupReminder.kt           # NotificationHelper + Reboot-resilient BroadcastReceiver
│   └── AutomationWorkManager.kt     # WorkManager periodic storage & alert worker
└── ui/
    ├── components/
    │   ├── SensoryFeedbackLocal.kt  # CompositionLocal & interactive wrappers
    │   └── LiquidGlassComponents.kt # Glass cards, buttons, chips, switches
    └── screens/
        ├── LaunchAndOnboarding.kt   # 4.4s Spotify-style designer opening animation + onboarding
        └── SettingsScreen.kt        # Extended Sensory, Personalization, Reminders & Rules UI
```
