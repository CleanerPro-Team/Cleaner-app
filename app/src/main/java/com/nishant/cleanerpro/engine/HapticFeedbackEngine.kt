package com.nishant.cleanerpro.engine

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.nishant.cleanerpro.domain.model.HapticStrength

/**
 * Hardware-safe tactile vibration engine supporting API 24-36 and user-selectable strength.
 * Falls back cleanly on tablets or devices lacking vibrator motors or amplitude control.
 */
object HapticFeedbackEngine {

  @Volatile
  private var lastPulseAtMs: Long = 0L

  fun pulse(
    context: Context,
    enabled: Boolean,
    strength: HapticStrength = HapticStrength.CRISP,
    isAccent: Boolean = false
  ) {
    if (!enabled) return
    val now = System.currentTimeMillis()
    if (now - lastPulseAtMs < 24L) return
    lastPulseAtMs = now

    runCatching {
      val vibrator = resolveVibrator(context) ?: return
      if (!vibrator.hasVibrator()) return

      val duration = if (isAccent) (strength.durationMs + 8L) else strength.durationMs
      val amp = if (isAccent) (strength.amplitude + 25).coerceAtMost(255) else strength.amplitude

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val effect = if (vibrator.hasAmplitudeControl()) {
          VibrationEffect.createOneShot(duration, amp)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          val predefined = when {
            isAccent -> VibrationEffect.EFFECT_HEAVY_CLICK
            strength == HapticStrength.LIGHT -> VibrationEffect.EFFECT_TICK
            else -> VibrationEffect.EFFECT_CLICK
          }
          VibrationEffect.createPredefined(predefined)
        } else {
          VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE)
        }
        vibrator.vibrate(effect)
      } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(duration)
      }
    }
  }

  fun pulseSuccessDouble(
    context: Context,
    enabled: Boolean,
    strength: HapticStrength = HapticStrength.CRISP
  ) {
    if (!enabled) return
    runCatching {
      val vibrator = resolveVibrator(context) ?: return
      if (!vibrator.hasVibrator()) return
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val amp = strength.amplitude.coerceIn(40, 255)
        val timings = longArrayOf(0L, strength.durationMs, 48L, strength.durationMs + 10L)
        val amps = intArrayOf(0, amp, 0, (amp + 25).coerceAtMost(255))
        if (vibrator.hasAmplitudeControl()) {
          vibrator.vibrate(VibrationEffect.createWaveform(timings, amps, -1))
        } else {
          vibrator.vibrate(VibrationEffect.createWaveform(timings, -1))
        }
      } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(longArrayOf(0L, strength.durationMs, 48L, strength.durationMs + 10L), -1)
      }
    }
  }

  private fun resolveVibrator(context: Context): Vibrator? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
      mgr?.defaultVibrator
    } else {
      @Suppress("DEPRECATION")
      context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
  }
}
