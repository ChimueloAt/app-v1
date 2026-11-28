package com.example.util

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class EmergencyFeedbackManager(private val context: Context) {

  fun triggerSosFeedback(playTone: Boolean) {
    vibrateSosPattern()
    if (playTone) {
      playUrgentBeaconTone()
    }
  }

  private fun vibrateSosPattern() {
    val vibrator =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager =
          context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
      } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
      } ?: return

    if (!vibrator.hasVibrator()) return

    // Classic SOS Morse-inspired pattern: 3 short, 3 long, 3 short
    val timings = longArrayOf(0, 120, 90, 120, 90, 120, 180, 280, 110, 280, 110, 280)
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        vibrator.vibrate(VibrationEffect.createWaveform(timings, -1))
      } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(timings, -1)
      }
    }
  }

  private fun playUrgentBeaconTone() {
    runCatching {
      val toneGenerator = ToneGenerator(AudioManager.STREAM_ALARM, 85)
      toneGenerator.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, 900)
      android.os.Handler(android.os.Looper.getMainLooper())
        .postDelayed({ runCatching { toneGenerator.release() } }, 1100L)
    }
  }
}
