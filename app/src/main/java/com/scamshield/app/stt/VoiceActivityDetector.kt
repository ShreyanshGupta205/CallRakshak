package com.scamshield.app.stt

import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Voice Activity Detection (VAD) to determine if audio contains speech.
 * Skips silent chunks to save battery and processing power.
 *
 * Uses energy-based detection with adaptive thresholding.
 * Target: Save battery by skipping ~40% of silent chunks.
 */
class VoiceActivityDetector {

    private var noiseFloor: Double = DEFAULT_NOISE_FLOOR
    private var recentEnergies = ArrayDeque<Double>(ENERGY_HISTORY_SIZE)

    /**
     * Check if audio chunk contains speech.
     *
     * @param audioData 16-bit PCM audio samples
     * @return true if speech is detected, false if silence
     */
    fun containsSpeech(audioData: ByteArray): Boolean {
        if (audioData.isEmpty()) return false

        val energy = calculateEnergy(audioData)
        val rms = calculateRMS(audioData)

        // Update noise floor estimate
        updateNoiseFloor(energy)

        // Calculate zero-crossing rate (speech has moderate rate)
        val zcr = calculateZeroCrossingRate(audioData)

        // Speech detection criteria:
        // 1. Energy above adaptive threshold
        // 2. Zero-crossing rate in speech range
        val energyThreshold = noiseFloor * ENERGY_THRESHOLD_MULTIPLIER
        val isSpeechEnergy = energy > energyThreshold
        val isSpeechZCR = zcr in ZCR_MIN_THRESHOLD..ZCR_MAX_THRESHOLD

        return isSpeechEnergy && isSpeechZCR
    }

    /**
     * Get the audio energy level in dB.
     */
    fun getEnergyLevel(audioData: ByteArray): Float {
        val rms = calculateRMS(audioData)
        return if (rms > 0) {
            (20 * log10(rms)).toFloat()
        } else {
            -96f // Minimum dB for 16-bit audio
        }
    }

    /**
     * Check if audio is loud (near microphone - likely USER speaking).
     */
    fun isLoudAudio(audioData: ByteArray): Boolean {
        val rms = calculateRMS(audioData)
        return rms > LOUD_THRESHOLD
    }

    /**
     * Check if audio is quiet (from speaker - likely CALLER).
     */
    fun isQuietAudio(audioData: ByteArray): Boolean {
        val rms = calculateRMS(audioData)
        return rms < QUIET_THRESHOLD && rms > noiseFloor
    }

    /**
     * Get estimated speaker based on audio characteristics.
     */
    fun estimateSpeaker(audioData: ByteArray): Speaker {
        if (!containsSpeech(audioData)) {
            return Speaker.UNKNOWN
        }

        val rms = calculateRMS(audioData)

        return when {
            rms > LOUD_THRESHOLD -> Speaker.USER      // Near mic = user
            rms < QUIET_THRESHOLD -> Speaker.CALLER   // Far/speaker = caller
            else -> Speaker.UNKNOWN
        }
    }

    /**
     * Reset the detector state.
     */
    fun reset() {
        noiseFloor = DEFAULT_NOISE_FLOOR
        recentEnergies.clear()
    }

    private fun calculateEnergy(audioData: ByteArray): Double {
        var sum = 0.0
        val samples = bytesToSamples(audioData)

        for (sample in samples) {
            sum += sample.toDouble() * sample.toDouble()
        }

        return sum / samples.size
    }

    private fun calculateRMS(audioData: ByteArray): Double {
        val energy = calculateEnergy(audioData)
        return sqrt(energy)
    }

    private fun calculateZeroCrossingRate(audioData: ByteArray): Double {
        val samples = bytesToSamples(audioData)
        if (samples.size < 2) return 0.0

        var crossings = 0
        for (i in 1 until samples.size) {
            if ((samples[i - 1] >= 0 && samples[i] < 0) ||
                (samples[i - 1] < 0 && samples[i] >= 0)) {
                crossings++
            }
        }

        return crossings.toDouble() / samples.size
    }

    private fun updateNoiseFloor(energy: Double) {
        recentEnergies.addLast(energy)
        if (recentEnergies.size > ENERGY_HISTORY_SIZE) {
            recentEnergies.removeFirst()
        }

        // Use the lowest 20% of energy values as noise estimate
        if (recentEnergies.size >= 5) {
            val sorted = recentEnergies.sorted()
            val lowCount = (sorted.size * 0.2).toInt().coerceAtLeast(1)
            noiseFloor = sorted.take(lowCount).average()
                .coerceAtLeast(DEFAULT_NOISE_FLOOR)
        }
    }

    private fun bytesToSamples(audioData: ByteArray): ShortArray {
        val samples = ShortArray(audioData.size / 2)
        for (i in samples.indices) {
            val low = audioData[i * 2].toInt() and 0xFF
            val high = audioData[i * 2 + 1].toInt()
            samples[i] = ((high shl 8) or low).toShort()
        }
        return samples
    }

    companion object {
        // Energy-based thresholds
        private const val DEFAULT_NOISE_FLOOR = 100.0
        private const val ENERGY_THRESHOLD_MULTIPLIER = 3.0

        // Zero-crossing rate thresholds for speech
        private const val ZCR_MIN_THRESHOLD = 0.02
        private const val ZCR_MAX_THRESHOLD = 0.25

        // Volume thresholds for speaker identification
        // These are RMS values for 16-bit audio
        private const val LOUD_THRESHOLD = 3000.0   // User speaking into mic
        private const val QUIET_THRESHOLD = 800.0   // Caller from speaker

        // History size for adaptive noise floor
        private const val ENERGY_HISTORY_SIZE = 50
    }
}
