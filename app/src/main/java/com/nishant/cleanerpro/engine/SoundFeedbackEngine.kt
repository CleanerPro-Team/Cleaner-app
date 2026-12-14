package com.nishant.cleanerpro.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.SoundPool
import com.nishant.cleanerpro.domain.model.SoundCue
import com.nishant.cleanerpro.domain.model.SoundTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Pure Kotlin PCM waveform generator for SoundTheme + SoundCue combinations.
 * Zero external audio assets required; runs deterministically and is unit-testable.
 */
object SensoryWaveformSynthesizer {
  const val SAMPLE_RATE = 44_100

  fun synthesizeCuePcm(cue: SoundCue, theme: SoundTheme): ShortArray {
    val pitchMul = when (theme) {
      SoundTheme.CRISP_GLASS -> 1.0
      SoundTheme.STUDIO_MINIMAL -> 0.88
      SoundTheme.TACTILE_SOFT -> 0.72
    }
    val gainScale = when (theme) {
      SoundTheme.CRISP_GLASS -> 0.36
      SoundTheme.STUDIO_MINIMAL -> 0.25
      SoundTheme.TACTILE_SOFT -> 0.34
    }

    return when (cue) {
      SoundCue.TAP -> singlePercussiveTone(
        durationSec = 0.032,
        freqHz = 740.0 * pitchMul,
        overtoneHz = 1480.0 * pitchMul,
        decayRate = 95.0,
        gain = gainScale * 0.75
      )
      SoundCue.NAV_SWITCH -> twoStepTone(
        durationSec = 0.095,
        f1 = 540.0 * pitchMul,
        f2 = 720.0 * pitchMul,
        secondOffsetSec = 0.032,
        decay = 45.0,
        gain = gainScale * 0.8
      )
      SoundCue.CHIP -> singlePercussiveTone(
        durationSec = 0.038,
        freqHz = 920.0 * pitchMul,
        overtoneHz = 1840.0 * pitchMul,
        decayRate = 85.0,
        gain = gainScale * 0.7
      )
      SoundCue.TOGGLE_ON -> twoStepTone(
        durationSec = 0.11,
        f1 = 587.33 * pitchMul,
        f2 = 880.0 * pitchMul,
        secondOffsetSec = 0.038,
        decay = 38.0,
        gain = gainScale * 0.85
      )
      SoundCue.TOGGLE_OFF -> twoStepTone(
        durationSec = 0.10,
        f1 = 783.99 * pitchMul,
        f2 = 523.25 * pitchMul,
        secondOffsetSec = 0.035,
        decay = 42.0,
        gain = gainScale * 0.8
      )
      SoundCue.SCAN_START -> ascendingArpeggio(
        durationSec = 0.28,
        freqs = listOf(440.0 * pitchMul, 554.37 * pitchMul, 659.25 * pitchMul),
        stepSec = 0.065,
        decay = 16.0,
        gain = gainScale * 0.9
      )
      SoundCue.SCAN_COMPLETE -> ascendingArpeggio(
        durationSec = 0.36,
        freqs = listOf(587.33 * pitchMul, 739.99 * pitchMul, 880.0 * pitchMul),
        stepSec = 0.075,
        decay = 12.0,
        gain = gainScale
      )
      SoundCue.WARNING -> twoStepTone(
        durationSec = 0.22,
        f1 = 415.30 * pitchMul,
        f2 = 349.23 * pitchMul,
        secondOffsetSec = 0.085,
        decay = 18.0,
        gain = gainScale * 0.85
      )
      SoundCue.WELCOME_SWELL -> ascendingArpeggio(
        durationSec = 0.65,
        freqs = listOf(392.0 * pitchMul, 493.88 * pitchMul, 587.33 * pitchMul, 783.99 * pitchMul),
        stepSec = 0.11,
        decay = 7.5,
        gain = gainScale * 0.72
      )
      SoundCue.CLEANUP_SUCCESS -> synthesizePaymentChime(pitchMul)
    }
  }

  fun encodeWavBytes(pcm: ShortArray, sampleRate: Int = SAMPLE_RATE): ByteArray {
    val dataSize = pcm.size * 2
    val out = ByteArrayOutputStream(44 + dataSize)
    fun writeStr(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
    fun writeIntLE(v: Int) {
      out.write(v and 0xFF)
      out.write((v shr 8) and 0xFF)
      out.write((v shr 16) and 0xFF)
      out.write((v shr 24) and 0xFF)
    }
    fun writeShortLE(v: Int) {
      out.write(v and 0xFF)
      out.write((v shr 8) and 0xFF)
    }

    writeStr("RIFF")
    writeIntLE(36 + dataSize)
    writeStr("WAVE")
    writeStr("fmt ")
    writeIntLE(16)
    writeShortLE(1) // PCM
    writeShortLE(1) // Mono
    writeIntLE(sampleRate)
    writeIntLE(sampleRate * 2)
    writeShortLE(2)
    writeShortLE(16)
    writeStr("data")
    writeIntLE(dataSize)
    for (s in pcm) {
      writeShortLE(s.toInt())
    }
    return out.toByteArray()
  }

  private fun singlePercussiveTone(
    durationSec: Double,
    freqHz: Double,
    overtoneHz: Double,
    decayRate: Double,
    gain: Double
  ): ShortArray {
    val total = (SAMPLE_RATE * durationSec).toInt().coerceAtLeast(1)
    val pcm = ShortArray(total)
    for (i in 0 until total) {
      val t = i.toDouble() / SAMPLE_RATE
      val attack = (t / 0.003).coerceAtMost(1.0)
      val env = attack * exp(-t * decayRate)
      val wave = (sin(2.0 * PI * freqHz * t) * 0.78 + sin(2.0 * PI * overtoneHz * t) * 0.22) * env * gain
      pcm[i] = (wave.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
    }
    return pcm
  }

  private fun twoStepTone(
    durationSec: Double,
    f1: Double,
    f2: Double,
    secondOffsetSec: Double,
    decay: Double,
    gain: Double
  ): ShortArray {
    val total = (SAMPLE_RATE * durationSec).toInt().coerceAtLeast(1)
    val pcm = ShortArray(total)
    for (i in 0 until total) {
      val t = i.toDouble() / SAMPLE_RATE
      val env1 = (t / 0.004).coerceAtMost(1.0) * exp(-t * decay)
      val v1 = sin(2.0 * PI * f1 * t) * 0.65 * env1
      val t2 = t - secondOffsetSec
      val v2 = if (t2 >= 0.0) {
        val env2 = (t2 / 0.004).coerceAtMost(1.0) * exp(-t2 * decay)
        (sin(2.0 * PI * f2 * t2) * 0.8 + sin(2.0 * PI * (f2 * 1.5) * t2) * 0.15) * env2
      } else 0.0
      val mixed = ((v1 + v2) * gain).coerceIn(-0.95, 0.95)
      pcm[i] = (mixed * Short.MAX_VALUE).toInt().toShort()
    }
    return pcm
  }

  private fun ascendingArpeggio(
    durationSec: Double,
    freqs: List<Double>,
    stepSec: Double,
    decay: Double,
    gain: Double
  ): ShortArray {
    val total = (SAMPLE_RATE * durationSec).toInt().coerceAtLeast(1)
    val pcm = ShortArray(total)
    for (i in 0 until total) {
      val t = i.toDouble() / SAMPLE_RATE
      var sum = 0.0
      freqs.forEachIndexed { idx, freq ->
        val dt = t - idx * stepSec
        if (dt >= 0.0) {
          val env = (dt / 0.007).coerceAtMost(1.0) * exp(-dt * decay)
          sum += (sin(2.0 * PI * freq * dt) * 0.75 + sin(2.0 * PI * freq * 2.0 * dt) * 0.14) * env
        }
      }
      val mixed = (sum * gain * 0.62).coerceIn(-0.95, 0.95)
      pcm[i] = (mixed * Short.MAX_VALUE).toInt().toShort()
    }
    return pcm
  }

  private fun synthesizePaymentChime(pitchMul: Double): ShortArray {
    val durationSec = 0.72
    val totalSamples = (SAMPLE_RATE * durationSec).toInt()
    val pcm = ShortArray(totalSamples)
    val f1 = 880.0 * pitchMul
    val f2 = 1318.51 * pitchMul
    for (i in 0 until totalSamples) {
      val t = i.toDouble() / SAMPLE_RATE
      val env1 = if (t < 0.008) t / 0.008 else exp(-(t * 11.0))
      val tone1 = (sin(2.0 * PI * f1 * t) * 0.55 + sin(2.0 * PI * (f1 * 2.0) * t) * 0.14) * env1
      val t2 = t - 0.125
      val tone2 = if (t2 >= 0.0) {
        val env2 = if (t2 < 0.008) t2 / 0.008 else exp(-(t2 * 7.2))
        (sin(2.0 * PI * f2 * t2) * 0.72 +
          sin(2.0 * PI * (f2 * 1.5) * t2) * 0.18 +
          sin(2.0 * PI * (f2 * 2.0) * t2) * 0.08) * env2
      } else 0.0
      val mixed = ((tone1 + tone2) * 0.42).coerceIn(-0.95, 0.95)
      pcm[i] = (mixed * Short.MAX_VALUE).toInt().toShort()
    }
    return pcm
  }
}

/**
 * Synthesizes and caches lightweight PCM WAV sound effects per SoundTheme into SoundPool
 * for <5ms UI cue playback, with AudioTrack fallback for long harmonic verification chimes.
 */
object SoundFeedbackEngine {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val initMutex = Mutex()
  private val cueSoundIds = ConcurrentHashMap<Pair<SoundTheme, SoundCue>, Int>()
  private val lastCuePlayedAtMs = ConcurrentHashMap<SoundCue, Long>()

  @Volatile
  private var soundPool: SoundPool? = null

  @Volatile
  private var preparedTheme: SoundTheme? = null

  fun warmUpTheme(context: Context, theme: SoundTheme, enabled: Boolean) {
    if (!enabled) return
    if (preparedTheme == theme && soundPool != null) return
    val appCtx = context.applicationContext
    scope.launch {
      ensurePoolPrepared(appCtx, theme)
    }
  }

  fun playCue(
    context: Context,
    cue: SoundCue,
    enabled: Boolean,
    theme: SoundTheme = SoundTheme.CRISP_GLASS
  ) {
    if (!enabled) return
    if (cue == SoundCue.CLEANUP_SUCCESS) {
      playPaymentStyleSuccessChime(context, enabled, theme)
      return
    }
    if (!isAudibleRingerMode(context)) return

    val now = System.currentTimeMillis()
    val prev = lastCuePlayedAtMs[cue] ?: 0L
    if (now - prev < 36L) return
    lastCuePlayedAtMs[cue] = now

    val pool = soundPool
    val soundId = cueSoundIds[theme to cue]
    if (pool != null && soundId != null && soundId > 0) {
      runCatching {
        pool.play(soundId, 0.78f, 0.78f, 1, 0, 1.0f)
      }
      return
    }

    val appCtx = context.applicationContext
    scope.launch {
      ensurePoolPrepared(appCtx, theme)
      val preparedId = cueSoundIds[theme to cue]
      if (preparedId != null && preparedId > 0) {
        runCatching { soundPool?.play(preparedId, 0.78f, 0.78f, 1, 0, 1.0f) }
      } else {
        playPcmViaAudioTrack(SensoryWaveformSynthesizer.synthesizeCuePcm(cue, theme), 320L)
      }
    }
  }

  fun playPaymentStyleSuccessChime(
    context: Context,
    enabled: Boolean,
    theme: SoundTheme = SoundTheme.CRISP_GLASS
  ) {
    if (!enabled) return
    if (!isAudibleRingerMode(context)) return

    scope.launch {
      val pcm = SensoryWaveformSynthesizer.synthesizeCuePcm(SoundCue.CLEANUP_SUCCESS, theme)
      playPcmViaAudioTrack(pcm, 820L)
    }
  }

  private fun isAudibleRingerMode(context: Context): Boolean {
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    val mode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
    return mode != AudioManager.RINGER_MODE_SILENT
  }

  private suspend fun ensurePoolPrepared(appCtx: Context, theme: SoundTheme) {
    initMutex.withLock {
      if (preparedTheme == theme && soundPool != null) return
      runCatching {
        val attrs = AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
          .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
          .build()
        val newPool = SoundPool.Builder()
          .setMaxStreams(4)
          .setAudioAttributes(attrs)
          .build()

        val sfxDir = File(appCtx.cacheDir, "sfx_v1").apply { mkdirs() }
        val shortCues = SoundCue.entries.filter { it != SoundCue.CLEANUP_SUCCESS }
        for (cue in shortCues) {
          val file = File(sfxDir, "${theme.name.lowercase()}_${cue.name.lowercase()}.wav")
          if (!file.exists() || file.length() < 64L) {
            val pcm = SensoryWaveformSynthesizer.synthesizeCuePcm(cue, theme)
            val wav = SensoryWaveformSynthesizer.encodeWavBytes(pcm)
            FileOutputStream(file).use { it.write(wav) }
          }
          val id = newPool.load(file.absolutePath, 1)
          cueSoundIds[theme to cue] = id
        }

        val oldPool = soundPool
        soundPool = newPool
        preparedTheme = theme
        oldPool?.release()
      }
    }
  }

  private suspend fun playPcmViaAudioTrack(pcm: ShortArray, holdMs: Long) {
    runCatching {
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
            .setSampleRate(SensoryWaveformSynthesizer.SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        )
        .setBufferSizeInBytes(pcm.size * 2)
        .setTransferMode(AudioTrack.MODE_STATIC)
        .build()

      track.write(pcm, 0, pcm.size)
      track.play()
      delay(holdMs)
      track.stop()
      track.release()
    }
  }
}
