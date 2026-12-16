package com.scamshield.app.speech

import android.util.Log
import com.scamshield.app.audio.AudioFrame
import com.scamshield.app.audio.BoundedAudioQueue
import com.scamshield.app.audio.DualAudioPipeline
import com.scamshield.app.audio.SpeakerIdentity
import com.scamshield.app.stt.ConversationWindow
import com.scamshield.app.stt.Speaker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Orchestrates two independent offline speech recognition pipelines:
 *  - Stream A (Local User)  -> USER transcripts
 *  - Stream B (Remote Call) -> CALLER transcripts
 *
 * Emits partial updates during active speech and finalized utterances on VAD endpointing.
 */
@Singleton
class DualSpeechRecognitionCoordinator @Inject constructor(
    private val dualAudioPipeline: DualAudioPipeline,
    private val speechBackend: OfflineSpeechBackend
) {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val idCounter = AtomicLong(0L)

    val conversationWindow = ConversationWindow()

    private val _status = MutableStateFlow(SpeechEngineStatus())
    val status: StateFlow<SpeechEngineStatus> = _status.asStateFlow()

    private val _transcripts = MutableStateFlow<List<LiveTranscriptSegment>>(emptyList())
    val transcripts: StateFlow<List<LiveTranscriptSegment>> = _transcripts.asStateFlow()

    private val _finalUtterances = MutableSharedFlow<LiveTranscriptSegment>(extraBufferCapacity = 32)
    val finalUtterances: SharedFlow<LiveTranscriptSegment> = _finalUtterances.asSharedFlow()

    private val _allSegments = MutableSharedFlow<LiveTranscriptSegment>(extraBufferCapacity = 64)
    val allSegments: SharedFlow<LiveTranscriptSegment> = _allSegments.asSharedFlow()

    private var localJob: Job? = null
    private var remoteJob: Job? = null
    private var localVad: VadSegmenter? = null
    private var remoteVad: VadSegmenter? = null

    suspend fun start(): Boolean {
        if (localJob?.isActive == true || remoteJob?.isActive == true) {
            return _status.value.isInitialized
        }

        val initResult = speechBackend.initialize()
        if (initResult.isFailure) {
            val err = initResult.exceptionOrNull()?.message ?: "Failed to initialize offline ASR"
            Log.e(TAG, err)
            _status.update { it.copy(isInitialized = false, errorMessage = err) }
            return false
        }

        try {
            localVad = speechBackend.createVadSegmenter()
            remoteVad = speechBackend.createVadSegmenter()
        } catch (t: Throwable) {
            val err = "Failed to initialize Silero VAD: ${t.message}"
            Log.e(TAG, err, t)
            _status.update { it.copy(isInitialized = false, errorMessage = err) }
            return false
        }

        _status.update { it.copy(isInitialized = true, errorMessage = null) }

        localJob = scope.launch {
            val vad = localVad ?: return@launch
            val tracker = StreamRecognitionWorker(SpeakerIdentity.LOCAL_USER, vad)
            dualAudioPipeline.localFrames.collect { frame ->
                drainAndProcess(dualAudioPipeline.localQueue, frame, tracker)
            }
        }

        remoteJob = scope.launch {
            val vad = remoteVad ?: return@launch
            val tracker = StreamRecognitionWorker(SpeakerIdentity.REMOTE_CALLER, vad)
            dualAudioPipeline.remoteFrames.collect { frame ->
                drainAndProcess(dualAudioPipeline.remoteQueue, frame, tracker)
            }
        }

        return true
    }

    fun stopAndClear() {
        localJob?.cancel()
        remoteJob?.cancel()
        localJob = null
        remoteJob = null

        runCatching { localVad?.release() }
        runCatching { remoteVad?.release() }
        localVad = null
        remoteVad = null

        conversationWindow.clear()
        _transcripts.value = emptyList()
        _status.update {
            it.copy(
                userUtteranceCount = 0,
                callerUtteranceCount = 0,
                lastInferenceLatencyMs = 0L
            )
        }
    }

    private suspend fun drainAndProcess(
        queue: BoundedAudioQueue,
        fallbackFrame: AudioFrame,
        tracker: StreamRecognitionWorker
    ) {
        val batch = queue.drainUpTo(BoundedAudioQueue.DEFAULT_CAPACITY)
        if (batch.isNotEmpty()) {
            for (queued in batch) {
                if (tracker.shouldProcess(queued)) {
                    tracker.onFrame(queued)
                }
            }
        } else if (tracker.shouldProcess(fallbackFrame)) {
            tracker.onFrame(fallbackFrame)
        }
    }

    private inner class StreamRecognitionWorker(
        private val speaker: SpeakerIdentity,
        private val vad: VadSegmenter
    ) {
        private val partialSamples = ArrayList<Float>(16_000 * 5)
        private var speechStartAudioTimestampMs: Long = 0L
        private var lastPartialDecodeMs: Long = 0L
        private var lastProcessedSeq: Long = 0L

        fun shouldProcess(frame: AudioFrame): Boolean {
            if (frame.sequenceNumber == 0L) return true
            if (frame.sequenceNumber <= lastProcessedSeq) return false
            lastProcessedSeq = frame.sequenceNumber
            return true
        }

        suspend fun onFrame(frame: AudioFrame) {
            val floatSamples = FloatArray(frame.samples16k.size) { i ->
                frame.samples16k[i] / 32768.0f
            }

            if (speechStartAudioTimestampMs == 0L) {
                speechStartAudioTimestampMs = frame.timestampMs
            }

            val completedSegments = vad.acceptSamples(floatSamples)

            if (vad.isSpeechActive()) {
                for (s in floatSamples) partialSamples.add(s)
                if (partialSamples.size > MAX_PARTIAL_SAMPLES) {
                    val overflow = partialSamples.size - MAX_PARTIAL_SAMPLES
                    partialSamples.subList(0, overflow).clear()
                }
                val now = System.currentTimeMillis()
                if (partialSamples.size >= MIN_PARTIAL_SAMPLES && now - lastPartialDecodeMs >= PARTIAL_INTERVAL_MS) {
                    lastPartialDecodeMs = now
                    decodeAndEmit(
                        samples = partialSamples.toFloatArray(),
                        isPartial = true,
                        audioTimestampMs = speechStartAudioTimestampMs
                    )
                }
            }

            for (segment in completedSegments) {
                partialSamples.clear()
                lastPartialDecodeMs = 0L
                decodeAndEmit(
                    samples = segment,
                    isPartial = false,
                    audioTimestampMs = speechStartAudioTimestampMs
                )
                speechStartAudioTimestampMs = frame.timestampMs
            }

            if (!vad.isSpeechActive() && completedSegments.isEmpty() && partialSamples.isEmpty()) {
                speechStartAudioTimestampMs = 0L
            }
        }

        private suspend fun decodeAndEmit(
            samples: FloatArray,
            isPartial: Boolean,
            audioTimestampMs: Long
        ) {
            val result = speechBackend.transcribe(samples)
            if (result.isFailure) {
                val msg = result.exceptionOrNull()?.message ?: "ASR decode failed"
                Log.e(TAG, "[$speaker] transcribe error: $msg")
                _status.update { it.copy(errorMessage = msg) }
                return
            }

            val decoded = result.getOrThrow()
            if (decoded.text.isBlank()) return
            Log.i(TAG, "[$speaker] partial=$isPartial (${decoded.inferenceLatencyMs}ms): ${decoded.text}")

            val now = System.currentTimeMillis()
            val segment = LiveTranscriptSegment(
                id = idCounter.incrementAndGet(),
                speaker = speaker,
                text = decoded.text,
                isPartial = isPartial,
                audioTimestampMs = audioTimestampMs,
                emittedTimestampMs = now,
                inferenceLatencyMs = decoded.inferenceLatencyMs,
                detectedLanguage = decoded.detectedLanguage
            )

            updateTranscriptList(segment)
            _allSegments.emit(segment)

            if (!isPartial) {
                val convSpeaker = if (speaker == SpeakerIdentity.LOCAL_USER) Speaker.USER else Speaker.CALLER
                conversationWindow.addTranscription(
                    text = decoded.text,
                    confidence = 0.85f,
                    speaker = convSpeaker,
                    startTime = audioTimestampMs,
                    endTime = now
                )
                _finalUtterances.emit(segment)
                _status.update { s ->
                    s.copy(
                        errorMessage = null,
                        lastInferenceLatencyMs = decoded.inferenceLatencyMs,
                        userUtteranceCount = if (speaker == SpeakerIdentity.LOCAL_USER) s.userUtteranceCount + 1 else s.userUtteranceCount,
                        callerUtteranceCount = if (speaker == SpeakerIdentity.REMOTE_CALLER) s.callerUtteranceCount + 1 else s.callerUtteranceCount
                    )
                }
            }
        }

        private fun updateTranscriptList(segment: LiveTranscriptSegment) {
            _transcripts.update { list ->
                val withoutTrailingPartialForSpeaker = if (list.lastOrNull()?.let { it.isPartial && it.speaker == speaker } == true) {
                    list.dropLast(1)
                } else {
                    list
                }
                (withoutTrailingPartialForSpeaker + segment).takeLast(MAX_UI_SEGMENTS)
            }
        }
    }

    companion object {
        private const val TAG = "DualSpeechCoordinator"
        private const val MIN_PARTIAL_SAMPLES = 16_000 // 1.0s
        private const val MAX_PARTIAL_SAMPLES = 16_000 * 4 // 4.0s
        private const val PARTIAL_INTERVAL_MS = 1_100L
        private const val MAX_UI_SEGMENTS = 60
    }
}
