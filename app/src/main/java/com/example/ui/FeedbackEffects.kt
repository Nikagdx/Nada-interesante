package com.example.ui

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.game.FeedbackEventType

/**
 * Crash-safe audio & haptic feedback dispatcher for shots, hits, dashes, and eliminations.
 */
class FeedbackEffects(context: Context) {
    private val appContext = context.applicationContext
    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Exception) {
        null
    }

    private var toneGenerator: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_MUSIC, 42)
    } catch (_: Exception) {
        null
    }

    fun dispatch(type: FeedbackEventType, soundEnabled: Boolean, hapticsEnabled: Boolean) {
        if (hapticsEnabled) triggerHaptic(type)
        if (soundEnabled) triggerTone(type)
    }

    private fun triggerHaptic(type: FeedbackEventType) {
        val v = vibrator ?: return
        val durationMs = when (type) {
            FeedbackEventType.LOCAL_SHOT -> 16L
            FeedbackEventType.HIT_MARKER -> 24L
            FeedbackEventType.DASH -> 28L
            FeedbackEventType.ABILITY_ACTIVATED -> 55L
            FeedbackEventType.DAMAGE_TAKEN -> 45L
            FeedbackEventType.ELIMINATION -> 95L
            else -> return
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(durationMs)
            }
        } catch (_: Exception) {
            // Safely ignore missing vibrator permission or hardware
        }
    }

    private fun triggerTone(type: FeedbackEventType) {
        val tg = toneGenerator ?: return
        val (tone, ms) = when (type) {
            FeedbackEventType.LOCAL_SHOT -> ToneGenerator.TONE_PROP_BEEP to 35
            FeedbackEventType.HIT_MARKER -> ToneGenerator.TONE_PROP_ACK to 48
            FeedbackEventType.ELIMINATION -> ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD to 140
            FeedbackEventType.DAMAGE_TAKEN -> ToneGenerator.TONE_SUP_ERROR to 65
            FeedbackEventType.DASH -> ToneGenerator.TONE_PROP_NACK to 40
            FeedbackEventType.ABILITY_ACTIVATED -> ToneGenerator.TONE_DTMF_D to 110
            FeedbackEventType.RELOAD_COMPLETE -> ToneGenerator.TONE_PROP_BEEP2 to 55
            FeedbackEventType.ROUND_START -> ToneGenerator.TONE_CDMA_PIP to 90
            else -> return
        }
        try {
            tg.startTone(tone, ms)
        } catch (_: Exception) {
            // Ignore audio focus or emulator mixer errors
        }
    }

    fun release() {
        try {
            toneGenerator?.release()
        } catch (_: Exception) {
        } finally {
            toneGenerator = null
        }
    }
}
