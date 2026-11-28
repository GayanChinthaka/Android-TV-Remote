package com.out.androidtvremote.utils

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.preference.PreferenceManager

/**
 * Short vibration for remote key presses.
 *
 * View.performHapticFeedback() obeys the system "Touch feedback" setting, and from Android 13
 * apps cannot override it. On phones where that setting is off, key presses did not vibrate.
 * The app has its own "Vibrate on Key Press" setting, so we drive the vibrator directly and
 * let that setting decide.
 */
object Haptics {

    const val PREF_HAPTIC_FEEDBACK = "haptic_feedback"

    private const val FALLBACK_DURATION_MS = 20L

    // A usage that the system touch feedback setting does not mute.
    private val MEDIA_AUDIO_ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .build()

    /** Vibrates once if "Vibrate on Key Press" is on. */
    fun keyPress(context: Context) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        if (prefs.getBoolean(PREF_HAPTIC_FEEDBACK, true)) {
            vibrate(context)
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrate(context: Context) {
        val vibrator = getVibrator(context) ?: return
        if (!vibrator.hasVibrator()) return

        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> vibrator.vibrate(
                VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK),
                VibrationAttributes.createForUsage(VibrationAttributes.USAGE_MEDIA)
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> vibrator.vibrate(
                VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK),
                MEDIA_AUDIO_ATTRIBUTES
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> vibrator.vibrate(
                VibrationEffect.createOneShot(FALLBACK_DURATION_MS, VibrationEffect.DEFAULT_AMPLITUDE),
                MEDIA_AUDIO_ATTRIBUTES
            )
            else -> vibrator.vibrate(FALLBACK_DURATION_MS)
        }
    }

    private fun getVibrator(context: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)
                ?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
}
