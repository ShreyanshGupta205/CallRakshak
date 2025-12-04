package com.scamshield.app.stt

import java.util.concurrent.ConcurrentLinkedDeque
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

/**
 * Rolling 60-second window of conversation transcript.
 * Automatically removes utterances older than the window duration.
 *
 * Thread-safe for concurrent access from STT and analysis threads.
 * Privacy: All data lives in RAM only and is auto-deleted.
 */
class ConversationWindow(
    private val maxDurationSeconds: Int = MAX_WINDOW_DURATION_SECONDS,
    private val maxTokens: Int = MAX_TOKENS
) {
    private val utterances = ConcurrentLinkedDeque<Utterance>()
    private val lock = ReentrantReadWriteLock()
    private var windowStartTime: Long = 0

    /**
     * Add a new utterance to the window.
     * Automatically prunes old utterances outside the window.
     */
    fun addUtterance(utterance: Utterance) {
        lock.write {
            utterances.addLast(utterance)
            pruneOldUtterances()
        }
    }

    /**
     * Add a transcription result with speaker info.
     */
    fun addTranscription(
        text: String,
        confidence: Float,
        speaker: Speaker,
        startTime: Long = System.currentTimeMillis(),
        endTime: Long = System.currentTimeMillis()
    ) {
        if (text.isBlank()) return

        val utterance = Utterance(
            text = text.trim(),
            startTime = startTime,
            endTime = endTime,
            confidence = confidence,
            speaker = speaker
        )
        addUtterance(utterance)
    }

    /**
     * Get current conversation context for analysis.
     */
    fun getContext(): ConversationContext {
        lock.read {
            pruneOldUtterances()

            val allUtterances = utterances.toList()
            val callerUtterances = allUtterances.filter { it.speaker == Speaker.CALLER }
            val userUtterances = allUtterances.filter { it.speaker == Speaker.USER }

            val combinedTranscript = buildCombinedTranscript(allUtterances)
            val avgConfidence = if (allUtterances.isNotEmpty()) {
                allUtterances.map { it.confidence }.average().toFloat()
            } else {
                0f
            }

            val duration = if (allUtterances.isNotEmpty()) {
                val earliest = allUtterances.minOf { it.startTime }
                val latest = allUtterances.maxOf { it.endTime }
                ((latest - earliest) / 1000).toInt()
            } else {
                0
            }

            return ConversationContext(
                timestamp = System.currentTimeMillis(),
                durationSeconds = duration,
                callerUtterances = callerUtterances,
                userUtterances = userUtterances,
                combinedTranscript = combinedTranscript,
                averageConfidence = avgConfidence,
                speakerSegments = countSpeakerChanges(allUtterances)
            )
        }
    }

    /**
     * Get all utterances from a specific speaker.
     */
    fun getUtterancesBySpeaker(speaker: Speaker): List<Utterance> {
        lock.read {
            pruneOldUtterances()
            return utterances.filter { it.speaker == speaker }.toList()
        }
    }

    /**
     * Get full transcript text.
     */
    fun getFullTranscript(): String {
        lock.read {
            pruneOldUtterances()
            return utterances.joinToString(" ") { it.text }
        }
    }

    /**
     * Get transcript from caller only.
     */
    fun getCallerTranscript(): String {
        return getUtterancesBySpeaker(Speaker.CALLER).joinToString(" ") { it.text }
    }

    /**
     * Get transcript from user only.
     */
    fun getUserTranscript(): String {
        return getUtterancesBySpeaker(Speaker.USER).joinToString(" ") { it.text }
    }

    /**
     * Check if window has enough content for analysis.
     */
    fun hasSubstantialContent(): Boolean {
        lock.read {
            val totalText = utterances.sumOf { it.text.length }
            return totalText >= MIN_CONTENT_LENGTH || utterances.size >= MIN_UTTERANCES
        }
    }

    /**
     * Get the number of utterances in the window.
     */
    fun getUtteranceCount(): Int {
        lock.read {
            return utterances.size
        }
    }

    /**
     * Clear all utterances (call ended).
     */
    fun clear() {
        lock.write {
            utterances.clear()
            windowStartTime = 0
        }
    }

    /**
     * Get token count estimate for the window.
     */
    fun getTokenEstimate(): Int {
        lock.read {
            // Rough estimate: 1 token per 4 characters
            return utterances.sumOf { it.text.length } / 4
        }
    }

    private fun pruneOldUtterances() {
        val cutoffTime = System.currentTimeMillis() - (maxDurationSeconds * 1000L)

        while (utterances.isNotEmpty()) {
            val oldest = utterances.peekFirst() ?: break
            if (oldest.endTime < cutoffTime) {
                utterances.removeFirst()
            } else {
                break
            }
        }

        // Also prune if over token limit
        while (getTokenEstimate() > maxTokens && utterances.isNotEmpty()) {
            utterances.removeFirst()
        }
    }

    private fun buildCombinedTranscript(utterances: List<Utterance>): String {
        if (utterances.isEmpty()) return ""

        val sorted = utterances.sortedBy { it.startTime }
        return buildString {
            sorted.forEach { utterance ->
                val speaker = when (utterance.speaker) {
                    Speaker.CALLER -> "CALLER"
                    Speaker.USER -> "USER"
                    Speaker.UNKNOWN -> "UNKNOWN"
                }
                appendLine("$speaker: ${utterance.text}")
            }
        }.trim()
    }

    private fun countSpeakerChanges(utterances: List<Utterance>): Int {
        if (utterances.size < 2) return 0

        val sorted = utterances.sortedBy { it.startTime }
        var changes = 0
        var lastSpeaker = sorted.first().speaker

        for (i in 1 until sorted.size) {
            if (sorted[i].speaker != lastSpeaker && sorted[i].speaker != Speaker.UNKNOWN) {
                changes++
                lastSpeaker = sorted[i].speaker
            }
        }

        return changes
    }

    companion object {
        const val MAX_WINDOW_DURATION_SECONDS = 60
        const val MAX_TOKENS = 500

        // Lowered thresholds for faster detection - we want to catch scam phrases immediately
        private const val MIN_CONTENT_LENGTH = 10  // ~2 words minimum
        private const val MIN_UTTERANCES = 1        // Single utterance can trigger
    }
}
