package com.scamshield.app.stt

import kotlin.math.sqrt

/**
 * Speaker diarization to identify WHO is speaking (USER vs CALLER).
 *
 * Uses audio characteristics to distinguish:
 * - USER: Speaking directly into microphone (loud, clear, near)
 * - CALLER: Audio from phone speaker (quieter, more distant)
 *
 * This is critical for scam analysis:
 * - CALLER patterns: urgency, threats, authority claims
 * - USER patterns: confusion, compliance, giving info
 */
class SpeakerDiarizer {

    private val voiceActivityDetector = VoiceActivityDetector()

    // Track recent speaker assignments for smoothing
    private val recentSpeakers = ArrayDeque<SpeakerAssignment>(SMOOTHING_WINDOW_SIZE)

    // Adaptive thresholds
    private var userEnergyBaseline: Double = DEFAULT_USER_ENERGY
    private var callerEnergyBaseline: Double = DEFAULT_CALLER_ENERGY
    private var sampleCount = 0

    /**
     * Identify the speaker for an audio chunk.
     *
     * @param audioData 16-bit PCM audio samples
     * @return Identified speaker
     */
    fun identifySpeaker(audioData: ByteArray): Speaker {
        if (audioData.isEmpty()) return Speaker.UNKNOWN

        // First check if there's speech at all
        if (!voiceActivityDetector.containsSpeech(audioData)) {
            return Speaker.UNKNOWN
        }

        val energy = calculateEnergy(audioData)
        val spectralCentroid = calculateSpectralCentroid(audioData)

        // Update baselines
        updateBaselines(energy)

        // Calculate speaker probabilities
        val userScore = calculateUserScore(energy, spectralCentroid)
        val callerScore = calculateCallerScore(energy, spectralCentroid)

        val rawSpeaker = when {
            userScore > callerScore + CONFIDENCE_MARGIN -> Speaker.USER
            callerScore > userScore + CONFIDENCE_MARGIN -> Speaker.CALLER
            else -> Speaker.UNKNOWN
        }

        // Apply temporal smoothing
        val smoothedSpeaker = applySmoothening(rawSpeaker)

        return smoothedSpeaker
    }

    /**
     * Get speaker with confidence score.
     */
    fun identifySpeakerWithConfidence(audioData: ByteArray): Pair<Speaker, Float> {
        if (audioData.isEmpty()) return Pair(Speaker.UNKNOWN, 0f)

        if (!voiceActivityDetector.containsSpeech(audioData)) {
            return Pair(Speaker.UNKNOWN, 0f)
        }

        val energy = calculateEnergy(audioData)
        val spectralCentroid = calculateSpectralCentroid(audioData)

        val userScore = calculateUserScore(energy, spectralCentroid)
        val callerScore = calculateCallerScore(energy, spectralCentroid)
        val total = userScore + callerScore

        if (total == 0.0) return Pair(Speaker.UNKNOWN, 0f)

        val speaker: Speaker
        val confidence: Float

        when {
            userScore > callerScore -> {
                speaker = Speaker.USER
                confidence = (userScore / total).toFloat()
            }
            callerScore > userScore -> {
                speaker = Speaker.CALLER
                confidence = (callerScore / total).toFloat()
            }
            else -> {
                speaker = Speaker.UNKNOWN
                confidence = 0.5f
            }
        }

        return Pair(applySmoothening(speaker), confidence)
    }

    /**
     * Reset the diarizer state (new call).
     */
    fun reset() {
        recentSpeakers.clear()
        userEnergyBaseline = DEFAULT_USER_ENERGY
        callerEnergyBaseline = DEFAULT_CALLER_ENERGY
        sampleCount = 0
        voiceActivityDetector.reset()
    }

    /**
     * Get the likely speaker based on recent history.
     */
    fun getMostLikelySpeaker(): Speaker {
        if (recentSpeakers.isEmpty()) return Speaker.UNKNOWN

        val counts = recentSpeakers.groupingBy { it.speaker }.eachCount()
        return counts.maxByOrNull { it.value }?.key ?: Speaker.UNKNOWN
    }

    private fun calculateEnergy(audioData: ByteArray): Double {
        var sum = 0.0
        val samples = bytesToSamples(audioData)

        for (sample in samples) {
            sum += sample.toDouble() * sample.toDouble()
        }

        return sqrt(sum / samples.size)
    }

    private fun calculateSpectralCentroid(audioData: ByteArray): Double {
        // Simplified spectral centroid estimation
        // Higher values = brighter sound (closer mic, clearer audio)
        val samples = bytesToSamples(audioData)
        if (samples.isEmpty()) return 0.0

        var sumWeighted = 0.0
        var sumMagnitude = 0.0

        // Zero-crossing based frequency estimation
        var zeroCrossings = 0
        for (i in 1 until samples.size) {
            if ((samples[i - 1] >= 0 && samples[i] < 0) ||
                (samples[i - 1] < 0 && samples[i] >= 0)) {
                zeroCrossings++
            }
            val magnitude = kotlin.math.abs(samples[i].toDouble())
            sumWeighted += i * magnitude
            sumMagnitude += magnitude
        }

        return if (sumMagnitude > 0) sumWeighted / sumMagnitude else 0.0
    }

    private fun calculateUserScore(energy: Double, spectralCentroid: Double): Double {
        // User speaking into mic: high energy, higher spectral centroid
        var score = 0.0

        // Energy factor
        if (energy > userEnergyBaseline * 0.7) {
            score += (energy / userEnergyBaseline).coerceAtMost(2.0)
        }

        // Spectral clarity factor (higher = closer to mic)
        if (spectralCentroid > SPECTRAL_USER_THRESHOLD) {
            score += 0.5
        }

        return score
    }

    private fun calculateCallerScore(energy: Double, spectralCentroid: Double): Double {
        // Caller from speaker: lower energy, lower spectral centroid
        var score = 0.0

        // Energy factor
        if (energy < callerEnergyBaseline * 1.3 && energy > MINIMUM_ENERGY) {
            score += (callerEnergyBaseline / energy).coerceAtMost(2.0)
        }

        // Spectral distance factor (lower = further from mic)
        if (spectralCentroid < SPECTRAL_CALLER_THRESHOLD) {
            score += 0.5
        }

        return score
    }

    private fun updateBaselines(energy: Double) {
        sampleCount++

        // Slowly adapt baselines
        val alpha = 0.1

        if (energy > userEnergyBaseline * 0.8) {
            userEnergyBaseline = userEnergyBaseline * (1 - alpha) + energy * alpha
        }

        if (energy < callerEnergyBaseline * 1.2 && energy > MINIMUM_ENERGY) {
            callerEnergyBaseline = callerEnergyBaseline * (1 - alpha) + energy * alpha
        }

        // Ensure user baseline is higher than caller
        if (userEnergyBaseline < callerEnergyBaseline * 1.5) {
            userEnergyBaseline = callerEnergyBaseline * 2.0
        }
    }

    private fun applySmoothening(speaker: Speaker): Speaker {
        recentSpeakers.addLast(SpeakerAssignment(speaker, System.currentTimeMillis()))

        // Keep only recent assignments
        while (recentSpeakers.size > SMOOTHING_WINDOW_SIZE) {
            recentSpeakers.removeFirst()
        }

        // If we don't have enough history, return as-is
        if (recentSpeakers.size < 3) return speaker

        // Count recent assignments
        val counts = recentSpeakers.groupingBy { it.speaker }.eachCount()
        val userCount = counts[Speaker.USER] ?: 0
        val callerCount = counts[Speaker.CALLER] ?: 0

        // Apply hysteresis - stick with current speaker unless clear change
        return when {
            userCount > callerCount + 1 -> Speaker.USER
            callerCount > userCount + 1 -> Speaker.CALLER
            speaker != Speaker.UNKNOWN -> speaker
            else -> getMostLikelySpeaker()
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

    private data class SpeakerAssignment(
        val speaker: Speaker,
        val timestamp: Long
    )

    companion object {
        private const val SMOOTHING_WINDOW_SIZE = 5
        private const val CONFIDENCE_MARGIN = 0.3

        // Default energy baselines (will adapt)
        private const val DEFAULT_USER_ENERGY = 3000.0
        private const val DEFAULT_CALLER_ENERGY = 800.0
        private const val MINIMUM_ENERGY = 100.0

        // Spectral thresholds
        private const val SPECTRAL_USER_THRESHOLD = 500.0
        private const val SPECTRAL_CALLER_THRESHOLD = 300.0
    }
}
