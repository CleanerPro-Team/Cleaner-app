package com.nishant.cleanerpro.ui.components

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import com.nishant.cleanerpro.domain.model.HapticStrength
import com.nishant.cleanerpro.domain.model.SoundCue
import com.nishant.cleanerpro.domain.model.SoundTheme
import com.nishant.cleanerpro.engine.HapticFeedbackEngine
import com.nishant.cleanerpro.engine.SoundFeedbackEngine

@Stable
class SensoryFeedbackController(
  private val context: Context,
  private val composeHaptic: HapticFeedback,
  val hapticsEnabled: Boolean,
  val hapticStrength: HapticStrength,
  val soundEffectsEnabled: Boolean,
  val soundTheme: SoundTheme
) {
  fun tap(accent: Boolean = false) {
    emitHaptic(accent)
    SoundFeedbackEngine.playCue(context, SoundCue.TAP, soundEffectsEnabled, soundTheme)
  }

  fun nav() {
    emitHaptic(accent = false)
    SoundFeedbackEngine.playCue(context, SoundCue.NAV_SWITCH, soundEffectsEnabled, soundTheme)
  }

  fun chip() {
    emitHaptic(accent = false)
    SoundFeedbackEngine.playCue(context, SoundCue.CHIP, soundEffectsEnabled, soundTheme)
  }

  fun toggle(checked: Boolean) {
    emitHaptic(accent = checked)
    val cue = if (checked) SoundCue.TOGGLE_ON else SoundCue.TOGGLE_OFF
    SoundFeedbackEngine.playCue(context, cue, soundEffectsEnabled, soundTheme)
  }

  fun scanStart() {
    emitHaptic(accent = true)
    SoundFeedbackEngine.playCue(context, SoundCue.SCAN_START, soundEffectsEnabled, soundTheme)
  }

  fun scanComplete() {
    HapticFeedbackEngine.pulseSuccessDouble(context, hapticsEnabled, hapticStrength)
    SoundFeedbackEngine.playCue(context, SoundCue.SCAN_COMPLETE, soundEffectsEnabled, soundTheme)
  }

  fun warning() {
    emitHaptic(accent = true)
    SoundFeedbackEngine.playCue(context, SoundCue.WARNING, soundEffectsEnabled, soundTheme)
  }

  fun welcomeSwell() {
    SoundFeedbackEngine.playCue(context, SoundCue.WELCOME_SWELL, soundEffectsEnabled, soundTheme)
  }

  fun cleanupSuccess() {
    HapticFeedbackEngine.pulseSuccessDouble(context, hapticsEnabled, hapticStrength)
    SoundFeedbackEngine.playPaymentStyleSuccessChime(context, soundEffectsEnabled, soundTheme)
  }

  private fun emitHaptic(accent: Boolean) {
    if (!hapticsEnabled) return
    HapticFeedbackEngine.pulse(context, enabled = true, strength = hapticStrength, isAccent = accent)
    runCatching {
      composeHaptic.performHapticFeedback(
        if (accent) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
      )
    }
  }
}

val LocalSensoryFeedback = staticCompositionLocalOf<SensoryFeedbackController?> { null }

@Composable
fun rememberSensoryFeedbackController(
  hapticsEnabled: Boolean,
  hapticStrength: HapticStrength,
  soundEffectsEnabled: Boolean,
  soundTheme: SoundTheme
): SensoryFeedbackController {
  val context = LocalContext.current
  val composeHaptic = LocalHapticFeedback.current

  LaunchedEffect(soundEffectsEnabled, soundTheme) {
    SoundFeedbackEngine.warmUpTheme(context, soundTheme, soundEffectsEnabled)
  }

  return remember(context, composeHaptic, hapticsEnabled, hapticStrength, soundEffectsEnabled, soundTheme) {
    SensoryFeedbackController(
      context = context,
      composeHaptic = composeHaptic,
      hapticsEnabled = hapticsEnabled,
      hapticStrength = hapticStrength,
      soundEffectsEnabled = soundEffectsEnabled,
      soundTheme = soundTheme
    )
  }
}
