package com.focusguard.app.audio

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Tactile haptic feedback helper tuned for crisp UI confirmations, padlock slams, and focus milestones.
 */
object HapticFeedbackHelper {

    @Volatile
    var isEnabled: Boolean = true

    fun tap(context: Context) = vibrate(context, 16L, 70)

    fun lock(context: Context) = vibrate(context, 38L, 180)

    fun milestone(context: Context) = vibratePattern(context, longArrayOf(0, 45, 70, 80))

    fun alert(context: Context) = vibratePattern(context, longArrayOf(0, 60, 80, 60))

    private fun vibrate(context: Context, durationMs: Long, amplitude: Int) {
        if (!isEnabled) return
        try {
            val v = getVibrator(context) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(durationMs)
            }
        } catch (_: Exception) {
        }
    }

    private fun vibratePattern(context: Context, timings: LongArray) {
        if (!isEnabled) return
        try {
            val v = getVibrator(context) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createWaveform(timings, -1))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(timings, -1)
            }
        } catch (_: Exception) {
        }
    }

    private fun getVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}
