package com.nishant.cleanerpro.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Synthesizes a clean, crisp, musical ascending verification chime (reminiscent of modern
 * UPI / payment verification bells) using Android AudioTrack PCM with zero external audio files.
 */
object SoundFeedbackEngine {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  fun playPaymentStyleSuccessChime(context: Context, enabled: Boolean) {
    if (!enabled) return
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    if (audioManager != null && audioManager.ringerMode == AudioManager.RINGER_MODE_SILENT) {
      return
    }

    scope.launch {
      runCatching {
        val sampleRate = 44_100
        val durationSec = 0.72
        val totalSamples = (sampleRate * durationSec).toInt()
        val pcm = ShortArray(totalSamples)

        // Two-stage crystal harmonic chime: A5 (880 Hz) -> E6 (1318.51 Hz) with gentle C#6 overtone
        for (i in 0 until totalSamples) {
          val t = i.toDouble() / sampleRate.toDouble()

          // Tone 1: soft bell start (0.00s..0.32s)
          val env1 = if (t < 0.008) t / 0.008 else exp(-(t * 11.0))
          val tone1 = (sin(2.0 * PI * 880.0 * t) * 0.55 +
            sin(2.0 * PI * 1760.0 * t) * 0.14) * env1

          // Tone 2: bright confirmation chime (starts at 0.125s)
          val t2 = t - 0.125
          val tone2 = if (t2 >= 0.0) {
            val env2 = if (t2 < 0.008) t2 / 0.008 else exp(-(t2 * 7.2))
            (sin(2.0 * PI * 1318.51 * t2) * 0.72 +
              sin(2.0 * PI * 1975.53 * t2) * 0.18 +
              sin(2.0 * PI * 2637.02 * t2) * 0.08) * env2
          } else 0.0

          val mixed = ((tone1 + tone2) * 0.42).coerceIn(-0.95, 0.95)
          pcm[i] = (mixed * Short.MAX_VALUE).toInt().toShort()
        }

        val track = AudioTrack.Builder()
          .setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
              .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
              .build()
          )
          .setAudioFormat(
            AudioFormat.Builder()
              .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
              .setSampleRate(sampleRate)
              .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
              .build()
          )
          .setBufferSizeInBytes(pcm.size * 2)
          .setTransferMode(AudioTrack.MODE_STATIC)
          .build()

        track.write(pcm, 0, pcm.size)
        track.play()
        kotlinx.coroutines.delay(820L)
        track.stop()
        track.release()
      }
    }
  }
}
