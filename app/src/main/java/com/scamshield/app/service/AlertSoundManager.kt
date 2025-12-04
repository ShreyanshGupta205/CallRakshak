package com.scamshield.app.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages alert sounds and haptic feedback for scam detection.
 *
 * Sound Design:
 * - CRITICAL: Three-tone urgent chime (880Hz -> 1046Hz -> 1318Hz)
 * - HIGH: Double soft chime (523Hz -> 659Hz)
 * - MEDIUM: Single soft tone
 *
 * Vibration Patterns:
 * - CRITICAL: LONG-SHORT-LONG, repeat every 5 seconds
 * - HIGH: Two short pulses, once
 * - MEDIUM: Single soft vibration
 *
 * Accessibility:
 * - All sounds have corresponding vibration patterns
 * - Respects system sound/vibration settings
 */
@Singleton
class AlertSoundManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    private val vibrator: Vibrator by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }

    private val audioManager: AudioManager by lazy {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    private var alertJob: Job? = null
    private var toneGenerator: ToneGenerator? = null

    /**
     * Play critical alert: three-tone chime + strong vibration pattern.
     * Repeats every 5 seconds until stopped.
     */
    fun playCriticalAlert() {
        stopAlerts()

        alertJob = scope.launch {
            while (isActive) {
                // Play vibration pattern: LONG-SHORT-LONG
                vibrateCritical()

                // Play three-tone urgent chime
                playThreeToneChime()

                // Wait 5 seconds before repeating
                delay(5000)
            }
        }

        Log.d(TAG, "Critical alert started")
    }

    /**
     * Play high alert: double soft chime + medium vibration.
     * Plays once.
     */
    fun playHighAlert() {
        stopAlerts()

        alertJob = scope.launch {
            // Play vibration: two short pulses
            vibrateHigh()

            // Play double chime
            playDoubleSoftChime()
        }

        Log.d(TAG, "High alert played")
    }

    /**
     * Play medium alert: single soft vibration.
     * Plays once.
     */
    fun playMediumAlert() {
        vibrateMedium()
        Log.d(TAG, "Medium alert played")
    }

    /**
     * Stop all ongoing alerts.
     */
    fun stopAlerts() {
        alertJob?.cancel()
        alertJob = null
        vibrator.cancel()
        releaseToneGenerator()
        Log.d(TAG, "Alerts stopped")
    }

    /**
     * Critical vibration pattern: 500ms ON -> 200ms OFF -> 500ms ON -> 200ms OFF -> 1000ms ON
     */
    private fun vibrateCritical() {
        if (!vibrator.hasVibrator()) return

        val pattern = longArrayOf(
            0,     // Start immediately
            500,   // Vibrate 500ms
            200,   // Pause 200ms
            500,   // Vibrate 500ms
            200,   // Pause 200ms
            1000   // Vibrate 1000ms
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val amplitudes = intArrayOf(0, 255, 0, 255, 0, 255) // Max amplitude
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, amplitudes, -1))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(pattern, -1)
        }
    }

    /**
     * High vibration pattern: 200ms ON -> 100ms OFF -> 200ms ON
     */
    private fun vibrateHigh() {
        if (!vibrator.hasVibrator()) return

        val pattern = longArrayOf(
            0,     // Start immediately
            200,   // Vibrate 200ms
            100,   // Pause 100ms
            200    // Vibrate 200ms
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val amplitudes = intArrayOf(0, 200, 0, 200)
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, amplitudes, -1))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(pattern, -1)
        }
    }

    /**
     * Medium vibration: single 100ms pulse.
     */
    private fun vibrateMedium() {
        if (!vibrator.hasVibrator()) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(100, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(100)
        }
    }

    /**
     * Three-tone urgent chime: 880Hz -> 1046Hz -> 1318Hz
     * Duration: 150ms each with 50ms gap
     * Repeats 3 times with 500ms between repeats
     */
    private suspend fun playThreeToneChime() {
        if (!shouldPlaySound()) return

        repeat(3) { repeatIndex ->
            try {
                ensureToneGenerator()

                // First tone: A5 (880Hz) - represented by a high tone
                toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 150)
                delay(200)

                // Second tone: C6 (1046Hz)
                toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP2, 150)
                delay(200)

                // Third tone: E6 (1318Hz)
                toneGenerator?.startTone(ToneGenerator.TONE_PROP_ACK, 150)
                delay(200)

                if (repeatIndex < 2) {
                    delay(500) // Gap between repeats
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error playing tone", e)
            }
        }
    }

    /**
     * Double soft chime: 523Hz -> 659Hz
     * Duration: 100ms each with 100ms gap
     */
    private suspend fun playDoubleSoftChime() {
        if (!shouldPlaySound()) return

        try {
            ensureToneGenerator()

            // First tone: C5 (523Hz)
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 100)
            delay(200)

            // Second tone: E5 (659Hz)
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP2, 100)
            delay(100)
        } catch (e: Exception) {
            Log.e(TAG, "Error playing double chime", e)
        }
    }

    private fun shouldPlaySound(): Boolean {
        return audioManager.ringerMode == AudioManager.RINGER_MODE_NORMAL
    }

    private fun ensureToneGenerator() {
        if (toneGenerator == null) {
            try {
                toneGenerator = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 100)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to create ToneGenerator", e)
            }
        }
    }

    private fun releaseToneGenerator() {
        try {
            toneGenerator?.release()
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing ToneGenerator", e)
        }
        toneGenerator = null
    }

    companion object {
        private const val TAG = "AlertSoundManager"
    }
}
