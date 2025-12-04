package com.scamshield.app.stt

/**
 * Speaker identification for utterances.
 * Used to distinguish between the phone user and the caller.
 */
enum class Speaker {
    USER,    // Phone owner speaking into microphone
    CALLER,  // Other party from speaker
    UNKNOWN  // Cannot determine speaker
}

/**
 * A single utterance (speech segment) with metadata.
 */
data class Utterance(
    val text: String,
    val startTime: Long,
    val endTime: Long,
    val confidence: Float,
    val speaker: Speaker
) {
    /**
     * Duration of the utterance in milliseconds.
     */
    val durationMs: Long
        get() = endTime - startTime

    /**
     * Check if this is a high-confidence transcription.
     */
    val isHighConfidence: Boolean
        get() = confidence >= 0.7f

    /**
     * Check if utterance is from the caller (potential scammer).
     */
    val isFromCaller: Boolean
        get() = speaker == Speaker.CALLER
}

/**
 * Conversation context sent to the Scam Detection Engine every 5 seconds.
 * Contains the rolling 60-second window of conversation.
 */
data class ConversationContext(
    val timestamp: Long,
    val durationSeconds: Int,
    val callerUtterances: List<Utterance>,
    val userUtterances: List<Utterance>,
    val combinedTranscript: String,
    val averageConfidence: Float,
    val speakerSegments: Int
) {
    /**
     * Total number of utterances.
     */
    val totalUtterances: Int
        get() = callerUtterances.size + userUtterances.size

    /**
     * Check if there's enough content for analysis.
     * Lowered thresholds for faster scam detection.
     */
    val hasSubstantialContent: Boolean
        get() = combinedTranscript.length >= 10 || totalUtterances >= 1

    /**
     * Get caller text only (for scam pattern analysis).
     */
    val callerText: String
        get() = callerUtterances.joinToString(" ") { it.text }

    /**
     * Get user text only (for vulnerability analysis).
     */
    val userText: String
        get() = userUtterances.joinToString(" ") { it.text }

    /**
     * Format transcript for LLM analysis.
     */
    fun formatForAnalysis(): String {
        val allUtterances = (callerUtterances + userUtterances)
            .sortedBy { it.startTime }

        if (allUtterances.isEmpty()) return ""

        return buildString {
            allUtterances.forEach { utterance ->
                val speaker = when (utterance.speaker) {
                    Speaker.CALLER -> "CALLER"
                    Speaker.USER -> "USER"
                    Speaker.UNKNOWN -> "UNKNOWN"
                }
                appendLine("$speaker: ${utterance.text}")
            }
        }.trim()
    }

    companion object {
        fun empty() = ConversationContext(
            timestamp = System.currentTimeMillis(),
            durationSeconds = 0,
            callerUtterances = emptyList(),
            userUtterances = emptyList(),
            combinedTranscript = "",
            averageConfidence = 0f,
            speakerSegments = 0
        )
    }
}

/**
 * Result of speech recognition for a single audio chunk.
 */
data class RecognitionResult(
    val text: String,
    val confidence: Float,
    val isFinal: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * State of the speech-to-text engine.
 */
enum class STTState {
    IDLE,           // Not processing
    LISTENING,      // Actively listening
    PROCESSING,     // Processing audio
    ERROR,          // Error occurred
    MODEL_MISSING   // Speech model not downloaded
}

/**
 * Error types for STT processing.
 */
sealed class STTError {
    data object NoSpeechModel : STTError()
    data object RecognitionFailed : STTError()
    data object Timeout : STTError()
    data object AudioError : STTError()
    data class Unknown(val message: String) : STTError()
}
