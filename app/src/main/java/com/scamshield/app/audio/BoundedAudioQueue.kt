package com.scamshield.app.audio

/**
 * Bounded non-blocking in-memory queue for real-time audio frames.
 * Drops the oldest stale frame when full instead of blocking WebRTC audio threads
 * or growing memory unboundedly. Clears underlying PCM arrays on reset.
 */
class BoundedAudioQueue(
    private val capacity: Int = DEFAULT_CAPACITY
) {
    private val deque = ArrayDeque<AudioFrame>(capacity)
    private val lock = Any()

    var totalEnqueued: Long = 0L
        private set
    var totalDropped: Long = 0L
        private set

    fun enqueue(frame: AudioFrame): Boolean {
        synchronized(lock) {
            var droppedOldest = false
            if (deque.size >= capacity) {
                val stale = deque.removeFirstOrNull()
                stale?.clear()
                totalDropped++
                droppedOldest = true
            }
            deque.addLast(frame)
            totalEnqueued++
            return !droppedOldest
        }
    }

    fun poll(): AudioFrame? {
        synchronized(lock) {
            return deque.removeFirstOrNull()
        }
    }

    fun drainUpTo(maxItems: Int): List<AudioFrame> {
        synchronized(lock) {
            if (deque.isEmpty() || maxItems <= 0) return emptyList()
            val count = minOf(maxItems, deque.size)
            val result = ArrayList<AudioFrame>(count)
            repeat(count) {
                deque.removeFirstOrNull()?.let { result.add(it) }
            }
            return result
        }
    }

    fun size(): Int = synchronized(lock) { deque.size }

    fun clear() {
        synchronized(lock) {
            deque.forEach { it.clear() }
            deque.clear()
        }
    }

    fun resetCounters() {
        synchronized(lock) {
            clear()
            totalEnqueued = 0L
            totalDropped = 0L
        }
    }

    companion object {
        const val DEFAULT_CAPACITY = 150 // ~1.5-3.0 seconds at 10-20ms per frame
    }
}
