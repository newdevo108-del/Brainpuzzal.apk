package com.example.ui

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class SoundHapticHelper(private val context: Context) {

    fun playSlideOut(soundsEnabled: Boolean, vibrationEnabled: Boolean) {
        if (soundsEnabled) {
            playTone(ToneGenerator.TONE_PROP_BEEP, 55)
        }
        if (vibrationEnabled) {
            vibrate(20L, 110)
        }
    }

    fun playBlocked(soundsEnabled: Boolean, vibrationEnabled: Boolean) {
        if (soundsEnabled) {
            playTone(ToneGenerator.TONE_PROP_NACK, 110)
        }
        if (vibrationEnabled) {
            vibrate(65L, 200)
        }
    }

    fun playVictory(soundsEnabled: Boolean, vibrationEnabled: Boolean) {
        if (soundsEnabled) {
            playTone(ToneGenerator.TONE_PROP_ACK, 180)
        }
        if (vibrationEnabled) {
            vibrate(90L, 180)
        }
    }

    private fun playTone(tone: Int, durationMs: Int) {
        try {
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 65)
            tg.startTone(tone, durationMs)
        } catch (_: Exception) {
            // Audio device unavailable on some headless emulators; fail silently.
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrate(durationMs: Long, amplitude: Int) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
            } else {
                vibrator.vibrate(durationMs)
            }
        } catch (_: Exception) {
            // Ignore haptic errors on devices without vibrator hardware.
        }
    }
}
