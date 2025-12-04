package com.scamshield.app.audio

import java.nio.ByteBuffer
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * Thread-safe circular buffer for audio data.
 * Stores rolling 5-second chunks for processing.
 * Audio is never persisted - only held temporarily for analysis.
 *
 * Technical specs from Layer 2:
 * - 16kHz sample rate
 * - 16-bit (2 bytes per sample)
 * - Mono channel
 * - 5 seconds = 16000 * 2 * 5 = 160,000 bytes per chunk
 */
class CircularAudioBuffer(
    private val chunkDurationSeconds: Int = CHUNK_DURATION_SECONDS
) {
    private val lock = ReentrantLock()
    private val bufferSize = SAMPLE_RATE * BYTES_PER_SAMPLE * chunkDurationSeconds
    private val buffer = ByteBuffer.allocateDirect(bufferSize)
    private var writePosition = 0
    private var isFull = false

    /**
     * Write audio data to the buffer.
     * Overwrites oldest data when buffer is full (circular behavior).
     */
    fun write(data: ByteArray, offset: Int = 0, length: Int = data.size) {
        lock.withLock {
            var remaining = length
            var dataOffset = offset

            while (remaining > 0) {
                val spaceToEnd = bufferSize - writePosition
                val bytesToWrite = minOf(remaining, spaceToEnd)

                buffer.position(writePosition)
                buffer.put(data, dataOffset, bytesToWrite)

                writePosition = (writePosition + bytesToWrite) % bufferSize
                dataOffset += bytesToWrite
                remaining -= bytesToWrite

                if (writePosition == 0 && bytesToWrite > 0) {
                    isFull = true
                }
            }
        }
    }

    /**
     * Get the current chunk of audio data for processing.
     * Returns a copy of the buffer contents.
     */
    fun getChunk(): ByteArray {
        lock.withLock {
            val dataSize = if (isFull) bufferSize else writePosition
            val result = ByteArray(dataSize)

            if (isFull) {
                // Buffer is full, read from writePosition to end, then start to writePosition
                val firstPartSize = bufferSize - writePosition
                buffer.position(writePosition)
                buffer.get(result, 0, firstPartSize)
                buffer.position(0)
                buffer.get(result, firstPartSize, writePosition)
            } else {
                // Buffer not full, read from start to writePosition
                buffer.position(0)
                buffer.get(result, 0, dataSize)
            }

            return result
        }
    }

    /**
     * Get the most recent N seconds of audio.
     */
    fun getRecentAudio(seconds: Int): ByteArray {
        lock.withLock {
            val requestedBytes = SAMPLE_RATE * BYTES_PER_SAMPLE * seconds
            val availableBytes = if (isFull) bufferSize else writePosition
            val bytesToGet = minOf(requestedBytes, availableBytes)

            if (bytesToGet == 0) return ByteArray(0)

            val result = ByteArray(bytesToGet)
            val startPosition = if (isFull) {
                (writePosition - bytesToGet + bufferSize) % bufferSize
            } else {
                maxOf(0, writePosition - bytesToGet)
            }

            if (startPosition + bytesToGet <= bufferSize) {
                buffer.position(startPosition)
                buffer.get(result, 0, bytesToGet)
            } else {
                val firstPartSize = bufferSize - startPosition
                buffer.position(startPosition)
                buffer.get(result, 0, firstPartSize)
                buffer.position(0)
                buffer.get(result, firstPartSize, bytesToGet - firstPartSize)
            }

            return result
        }
    }

    /**
     * Clear all audio data from buffer.
     * Called when call ends - zero retention policy.
     */
    fun clear() {
        lock.withLock {
            buffer.clear()
            // Zero out the buffer for security
            val zeros = ByteArray(minOf(1024, bufferSize))
            var pos = 0
            while (pos < bufferSize) {
                val bytesToWrite = minOf(zeros.size, bufferSize - pos)
                buffer.position(pos)
                buffer.put(zeros, 0, bytesToWrite)
                pos += bytesToWrite
            }
            buffer.clear()
            writePosition = 0
            isFull = false
        }
    }

    /**
     * Get current buffer fill level as percentage.
     */
    fun getFillLevel(): Float {
        lock.withLock {
            return if (isFull) 1.0f else writePosition.toFloat() / bufferSize
        }
    }

    /**
     * Check if buffer has enough data for processing.
     */
    fun hasMinimumData(): Boolean {
        lock.withLock {
            val minimumBytes = SAMPLE_RATE * BYTES_PER_SAMPLE * MINIMUM_SECONDS_FOR_PROCESSING
            val availableBytes = if (isFull) bufferSize else writePosition
            return availableBytes >= minimumBytes
        }
    }

    companion object {
        const val SAMPLE_RATE = 16000
        const val BYTES_PER_SAMPLE = 2 // 16-bit audio
        const val CHUNK_DURATION_SECONDS = 5
        const val MINIMUM_SECONDS_FOR_PROCESSING = 2

        /**
         * Calculate buffer size for given duration.
         */
        fun calculateBufferSize(seconds: Int): Int {
            return SAMPLE_RATE * BYTES_PER_SAMPLE * seconds
        }
    }
}
