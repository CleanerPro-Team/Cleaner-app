# Cleaner Pro — Deep Logic, Edge Cases & Future-Proofing Blueprint

## 1. Core Algorithms & State Logic

### A. 4.4-Second Spotify-Style Designer Opening Choreography (`DesignerOpeningSplash`)
Timeline (when `openingAnimationEnabled = true && !reduceMotion`):
- **T = 0 ms .. 1150 ms (Stage 1 — Deep Aurora Bloom & Harmonic Emblem)**:
  - Layered multi-stop radial aurora canvas drifts smoothly (`Animatable` `0f -> 1f`).
  - Concentric acoustic/storage wave rings pulse outward with phase offsets.
  - Central Liquid Glass emblem springs from `0.45f -> 1.0f` (`dampingRatio = 0.62f`, `StiffnessLow`) while 5 stylized equalizer/pulse bars animate smoothly.
- **T = 1150 ms .. 2250 ms (Stage 2 — Editorial Time Badge & Kinetic Hairline)**:
  - Shimmering horizontal gradient divider sweeps from center outward (`0f -> 1f`).
  - Time-of-day atmospheric pill (`Good morning`, `Good afternoon`, `Good evening`, `Good night`) slides upward with spring ease; `"Tap anywhere to continue"` affordance fades in softly.
- **T = 2250 ms .. 3450 ms (Stage 3 — Personalized Name & Dynamic Insight)**:
  - User profile name (or `"Cleaner Pro"`) scales & fades in cleanly.
  - A context-aware message from `PersonalizationMessageEngine.buildOpeningMessage(...)` appears below, adapting to time of day, `GreetingStyle`, and real storage free percentage.
- **T = 3450 ms .. 4400 ms (Stage 4 — Live Storage Capsule & Silky Dissolve)**:
  - Live `StatFs` capacity badge reveals real free/total storage, then root alpha + scale (`1f -> 1.03f`) dissolves smoothly over `450 ms` into `DashboardScreen`.
- **Total Duration**: **~4,400 ms** (strictly within the requested 3–6 second window), non-blocking while background storage/RAM inspection runs concurrently.

### B. Multi-Theme Synthesized Sound & Haptic Engine
- **Waveforms (`SoundTheme`: `CRISP_GLASS`, `STUDIO_MINIMAL`, `TACTILE_SOFT`)**:
  - Instead of bundling bulky `.mp3`/`.ogg` assets or allocating a new `AudioTrack` per tap, `SoundFeedbackEngine` pre-synthesizes lightweight 16-bit mono PCM WAV clips (`18ms–140ms`) into `context.cacheDir/sfx/<theme>_<cue>.wav` and loads them into a bounded `SoundPool` (`maxStreams = 4`).
  - Cues: `TAP`, `NAV_SWITCH`, `TOGGLE_ON`, `TOGGLE_OFF`, `CHIP`, `SCAN_START`, `SCAN_COMPLETE`, `WARNING`, `CLEANUP_SUCCESS` (rich harmonic chime).
  - Pre-rendering happens once per theme change on `Dispatchers.IO`; UI clicks trigger `SoundPool.play(...)` in `< 2ms` with zero audio-thread blocking.
- **Haptics (`HapticStrength`: `LIGHT`, `CRISP`, `FIRM`)**:
  - Uses `VibratorManager` (API 31+) / `Vibrator` (API 24–30) with `VibrationEffect.createPredefined(...)` (API 29+) or amplitude-scaled `createOneShot` (`12ms–28ms`) when device supports amplitude control, falling back gracefully to Compose `LocalHapticFeedback`.

### C. Personalized Messaging Engine (`PersonalizationMessageEngine`)
- Deterministic variation without repetitive `"Good morning"` / `"Tap to clean"` boilerplate:
  - Inputs: `hourOfDay`, `profileName`, `greetingStyle`, `freeBytes`, `totalBytes`, `goalFreeGb`, `safeJunkBytes`, `sessionSeed`.
  - Picks a message variant `(sessionSeed + dayOfYear) % pool.size` guaranteed different from `lastVariantIndex` when pool size > 1.
  - Produces distinct pools for:
    1. Opening Splash & Dashboard Subtitle
    2. Smart Scan Completion Summary
    3. Scheduled Storage Checkup Notification Title & Body

### D. Reminder Scheduling & Cooldown Math (`ReminderScheduleCalculator`)
- Given `nowMillis`, `intervalDays`, `preferredHour`, `preferredMinute`:
  - Computes today's candidate `preferredHour:preferredMinute:00`.
  - If candidate <= `nowMillis + 60_000L`, shifts forward to tomorrow (`+1 day`) for daily or `+intervalDays` so enabling reminders never fires spuriously 1 second later at the wrong time, nor silently skips today if the chosen hour is still ahead.
- Cooldown guard (`shouldSuppressNotification(lastSentMillis, nowMillis, minGapHours = 12)`):
  - Prevents duplicate alerts when both `AlarmManager` and `WorkManager` run around the same window.

---

## 2. Edge Cases & Graceful Error Handling (6+ Cases)

1. **Audio Hardware Busy / Silent Mode / Missing `AudioTrack` or `SoundPool` Failure (Headless or Restricted OEM)**:
   - Checks `AudioManager.ringerMode` (`SILENT` suppresses SFX; `VIBRATE` allows gentle haptics unless disabled).
   - Every `SoundPool` / `AudioTrack` / cache-file operation runs inside `runCatching` on `Dispatchers.IO`, never crashing the main thread if an audio codec or cache file fails.
2. **Device Lacks Vibrator Hardware or Disables System Touch Feedback (e.g., Tablets / Emulators)**:
   - Inspects `vibrator.hasVibrator()` and `vibrator.hasAmplitudeControl()` before invoking `VibrationEffect`; falls back silently to Compose `HapticFeedback` or no-op without throwing `SecurityException` or `NullPointerException`.
3. **Notification Permission Denied (Android 13+) / Exact Alarm Restriction / Reboot**:
   - Checks `POST_NOTIFICATIONS` before notifying; if denied while user taps "Enable Reminders", prompts runtime permission cleanly and shows actionable inline status in Settings without falsely claiming notifications were sent.
   - `CleanupReminderReceiver` handles `BOOT_COMPLETED` and `MY_PACKAGE_REPLACED` via `goAsync()` to restore alarms and WorkManager jobs immediately after OS updates or restarts.
4. **Corrupted, Partial, or Future-Version Backup JSON / DataStore Update**:
   - `AppResilienceBrain.parseAndMigrateBackupJson(...)` validates JSON structure, upgrades `version = 1` backups to `SCHEMA_VERSION = 2` with safe defaults for newly added settings (`soundTheme`, `hapticStrength`, `greetingStyle`, `reminderHour`), clamps out-of-range numeric values (e.g., `reminderHour` `0..23`, `storageGoalFreeGb` `2..64`), and returns a typed `ResilienceOutcome.Failure` banner instead of partial overwrites.
5. **Rapid Multi-Taps / Concurrent Scan, Cleanup, or Theme/Sound Switch Race Conditions**:
   - `SoundFeedbackEngine` uses atomic theme/pool swap with a serial mutex on cache generation and rate-limits identical cues within `35ms` (`debounce`) so rapid scrolling/tapping never causes audio clipping or ANRs.
   - `CleanerViewModel` guards `runSafeAction(...)` with `CancellationException` rethrow and surfaces bounded user-friendly diagnostics in `AppResilienceBrain`.
6. **Zero/Unavailable `StatFs` Storage Readings During Cold Launch Splash**:
   - If `totalStorageBytes <= 0L` while initial `StatFs` inspection is still completing, `DesignerOpeningSplash` switches smoothly to the qualitative personalized insight subtitle instead of showing `"0 B free of 0 B"`.

---

## 3. Scalability & Forward Schema Compatibility

- **DataStore Schema Version Key (`settings_schema_version`)**: Tracks migrations cleanly (`v1 -> v2`) so future releases can add fields, migrate enums, or deprecate keys deterministically.
- **Versioned Backup Envelope (`schemaVersion = 2`)**: Preserves backward compatibility with existing `v1` JSON backups exported by older app versions.
- **Typed `AppHealthReport` / `ResilienceEvent`**: Centralized error recorder tracks non-fatal engine recoveries (permission denials, storage IO exceptions, backup parse errors) for transparent diagnostics without crashing user workflows.
