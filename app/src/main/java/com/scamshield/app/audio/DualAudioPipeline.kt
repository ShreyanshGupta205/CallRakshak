package com.scamshield.app.audio

import android.util.Log
import io.livekit.android.audio.AudioProcessorInterface
import io.livekit.android.audio.AudioProcessorOptions
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Captures local microphone PCM (Stream A) and remote caller PCM (Stream B)
 * independently using LiveKit's AudioProcessorInterface hooks.
 *
 * All audio stays strictly in bounded RAM queues and is never written to disk.
 */
@Singleton
class DualAudioPipeline @Inject constructor() {

    val localQueue = BoundedAudioQueue()
    val remoteQueue = BoundedAudioQueue()

    private val _diagnostics = MutableStateFlow(DualAudioDiagnostics())
    val diagnostics: StateFlow<DualAudioDiagnostics> = _diagnostics.asStateFlow()

    private val _localFrames = MutableSharedFlow<AudioFrame>(extraBufferCapacity = 64)
    val localFrames: SharedFlow<AudioFrame> = _localFrames.asSharedFlow()

    private val _remoteFrames = MutableSharedFlow<AudioFrame>(extraBufferCapacity = 64)
    val remoteFrames: SharedFlow<AudioFrame> = _remoteFrames.asSharedFlow()

    private val localProcessor = StreamAudioProcessor(
        speaker = SpeakerIdentity.LOCAL_USER,
        processorName = "CallRakshak-LocalMicTap",
        queue = localQueue,
        flow = _localFrames
    ) { metrics ->
        _diagnostics.update { it.copy(localStream = metrics, isActive = true) }
    }

    private val remoteProcessor = StreamAudioProcessor(
        speaker = SpeakerIdentity.REMOTE_CALLER,
        processorName = "CallRakshak-RemoteRenderTap",
        queue = remoteQueue,
        flow = _remoteFrames
    ) { metrics ->
        _diagnostics.update { it.copy(remoteStream = metrics, isActive = true) }
    }

    val audioProcessorOptions: AudioProcessorOptions = AudioProcessorOptions(
        capturePostProcessor = localProcessor,
        capturePostBypass = false,
        renderPreProcessor = remoteProcessor,
        renderPreBypass = false
    )

    fun injectDiagnosticBuffer(
        speaker: SpeakerIdentity,
        samples16k: ShortArray,
        sampleRateHz: Int = AudioFrame.TARGET_SAMPLE_RATE_HZ
    ) {
        val byteBuffer = ByteBuffer.allocate(samples16k.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        samples16k.forEach { byteBuffer.putShort(it) }
        byteBuffer.flip()

        val target = if (speaker == SpeakerIdentity.LOCAL_USER) localProcessor else remoteProcessor
        target.initializeAudioProcessing(sampleRateHz, 1)
        target.processAudio(1, samples16k.size, byteBuffer)
    }

    fun reset() {
        localProcessor.resetState()
        remoteProcessor.resetState()
        localQueue.resetCounters()
        remoteQueue.resetCounters()
        _diagnostics.value = DualAudioDiagnostics(isActive = false)
    }

    private class StreamAudioProcessor(
        private val speaker: SpeakerIdentity,
        private val processorName: String,
        private val queue: BoundedAudioQueue,
        private val flow: MutableSharedFlow<AudioFrame>,
        private val onMetricsUpdate: (StreamMetrics) -> Unit
    ) : AudioProcessorInterface {

        @Volatile
        private var sampleRateHz: Int = 48_000

        @Volatile
        private var numChannels: Int = 1

        private var sequence: Long = 0L
        private var lastMetricsEmitMs: Long = 0L
        private var lastDiagLogMs: Long = 0L
        @Volatile
        private var observedHighFloatScale: Boolean = false

        override fun isEnabled(): Boolean = true

        override fun getName(): String = processorName

        override fun initializeAudioProcessing(sampleRateHz: Int, numChannels: Int) {
            this.sampleRateHz = sampleRateHz.coerceAtLeast(8_000)
            this.numChannels = numChannels.coerceAtLeast(1)
            this.observedHighFloatScale = false
            runCatching { Log.i(TAG, "[$speaker] initializeAudioProcessing rate=${this.sampleRateHz}Hz ch=${this.numChannels}") }
            emitMetricsNow(0f, System.currentTimeMillis(), StreamProcessingStatus.IDLE)
        }

        override fun resetAudioProcessing(newRate: Int) {
            this.sampleRateHz = newRate.coerceAtLeast(8_000)
            runCatching { Log.i(TAG, "[$speaker] resetAudioProcessing rate=${this.sampleRateHz}Hz") }
        }

        override fun processAudio(numBands: Int, numFrames: Int, buffer: ByteBuffer) {
            val remainingBytes = buffer.remaining()
            if (!observedHighFloatScale && numFrames > 0 && numChannels > 0 && remainingBytes >= numFrames * numChannels * 4) {
                val ro = buffer.asReadOnlyBuffer().order(ByteOrder.LITTLE_ENDIAN)
                val checkCount = minOf(numFrames * numChannels, remainingBytes / 4)
                for (i in 0 until checkCount) {
                    val v = ro.float
                    if (v.isFinite() && kotlin.math.abs(v) > 2.0f) {
                        observedHighFloatScale = true
                        break
                    }
                }
            }

            val samples16k = PcmResampler.toMono16k(
                buffer = buffer,
                numFrames = numFrames,
                numChannels = numChannels,
                inputSampleRateHz = sampleRateHz,
                numBands = numBands,
                treatSmallFloatAsNormalized = !observedHighFloatScale
            )
            if (samples16k.isEmpty()) return

            val now = System.currentTimeMillis()
            val rms = PcmResampler.calculateNormalizedRms(samples16k)
            val seq = ++sequence
            if (seq <= 2L || now - lastDiagLogMs >= 5_000L) {
                lastDiagLogMs = now
                runCatching {
                    Log.i(
                        TAG,
                        "[$speaker] seq=$seq bands=$numBands frames=$numFrames bytes=$remainingBytes " +
                            "rate=${sampleRateHz}Hz ch=$numChannels out16k=${samples16k.size} rms=%.4f s16Float=$observedHighFloatScale".format(rms)
                    )
                }
            }
            val frame = AudioFrame(
                speaker = speaker,
                samples16k = samples16k,
                sampleRateHz = AudioFrame.TARGET_SAMPLE_RATE_HZ,
                timestampMs = now,
                sequenceNumber = seq,
                rmsLevel = rms
            )

            val enqueuedWithoutDrop = queue.enqueue(frame)
            flow.tryEmit(frame)

            if (now - lastMetricsEmitMs >= METRICS_EMIT_INTERVAL_MS || seq <= 2L) {
                lastMetricsEmitMs = now
                val status = if (!enqueuedWithoutDrop) {
                    StreamProcessingStatus.DROPPING_STALE
                } else {
                    StreamProcessingStatus.RECEIVING
                }
                emitMetricsNow(rms, now, status)
            }
        }

        fun resetState() {
            sequence = 0L
            lastMetricsEmitMs = 0L
            lastDiagLogMs = 0L
            observedHighFloatScale = false
        }

        private fun emitMetricsNow(rms: Float, timestampMs: Long, status: StreamProcessingStatus) {
            onMetricsUpdate(
                StreamMetrics(
                    speaker = speaker,
                    framesReceived = queue.totalEnqueued,
                    framesDropped = queue.totalDropped,
                    inputSampleRateHz = sampleRateHz,
                    inputChannels = numChannels,
                    outputSampleRateHz = AudioFrame.TARGET_SAMPLE_RATE_HZ,
                    audioLevel = rms,
                    lastFrameTimestampMs = timestampMs,
                    status = status
                )
            )
        }

        companion object {
            private const val TAG = "DualAudioPipeline"
            private const val METRICS_EMIT_INTERVAL_MS = 100L
        }
    }
}
