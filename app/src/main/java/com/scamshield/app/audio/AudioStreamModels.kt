package com.scamshield.app.audio

enum class SpeakerIdentity(val label: String) {
    LOCAL_USER("USER"),
    REMOTE_CALLER("CALLER")
}

enum class StreamProcessingStatus {
    IDLE,
    RECEIVING,
    DROPPING_STALE,
    STOPPED
}

data class AudioFrame(
    val speaker: SpeakerIdentity,
    val samples16k: ShortArray,
    val sampleRateHz: Int = TARGET_SAMPLE_RATE_HZ,
    val timestampMs: Long,
    val sequenceNumber: Long,
    val rmsLevel: Float
) {
    fun clear() {
        samples16k.fill(0)
    }

    companion object {
        const val TARGET_SAMPLE_RATE_HZ = 16_000
    }
}

data class StreamMetrics(
    val speaker: SpeakerIdentity,
    val framesReceived: Long = 0L,
    val framesDropped: Long = 0L,
    val inputSampleRateHz: Int = 0,
    val inputChannels: Int = 0,
    val outputSampleRateHz: Int = AudioFrame.TARGET_SAMPLE_RATE_HZ,
    val audioLevel: Float = 0f,
    val lastFrameTimestampMs: Long = 0L,
    val status: StreamProcessingStatus = StreamProcessingStatus.IDLE
)

data class DualAudioDiagnostics(
    val localStream: StreamMetrics = StreamMetrics(SpeakerIdentity.LOCAL_USER),
    val remoteStream: StreamMetrics = StreamMetrics(SpeakerIdentity.REMOTE_CALLER),
    val isActive: Boolean = false
)
