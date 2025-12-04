package com.scamshield.app.stt

import android.content.Context
import android.speech.SpeechRecognizer
import android.util.Log
import com.scamshield.app.detection.SpeechToTextProcessor
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages the lifecycle of speech recognition.
 *
 * Responsibilities:
 * - Check speech recognition availability
 * - Manage model download status
 * - Handle service lifecycle
 * - Coordinate between audio capture and STT
 * - Provide fallback to pattern-only matching
 */
@Singleton
class SpeechRecognitionManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val speechToTextProcessor: SpeechToTextProcessor
) {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private val _status = MutableStateFlow(RecognitionStatus.NOT_INITIALIZED)
    val status: StateFlow<RecognitionStatus> = _status.asStateFlow()

    private val _modelStatus = MutableStateFlow(ModelStatus.UNKNOWN)
    val modelStatus: StateFlow<ModelStatus> = _modelStatus.asStateFlow()

    private var processingJob: Job? = null

    /**
     * Initialize the speech recognition system.
     */
    fun initialize(): Boolean {
        Log.i(TAG, "Initializing speech recognition manager")

        // Check if speech recognition is available
        if (!isRecognitionAvailable()) {
            Log.e(TAG, "Speech recognition not available on this device")
            _status.value = RecognitionStatus.NOT_AVAILABLE
            return false
        }

        // Check model status
        checkModelStatus()

        // Initialize the processor
        val success = speechToTextProcessor.initialize()

        if (success) {
            _status.value = RecognitionStatus.READY
            Log.i(TAG, "Speech recognition ready")
        } else {
            _status.value = RecognitionStatus.ERROR
            Log.e(TAG, "Failed to initialize speech recognition")
        }

        return success
    }

    /**
     * Start speech recognition for a call.
     */
    fun startRecognition(
        onContext: (ConversationContext) -> Unit
    ) {
        if (_status.value != RecognitionStatus.READY) {
            Log.w(TAG, "Cannot start recognition, status: ${_status.value}")
            return
        }

        _status.value = RecognitionStatus.ACTIVE

        // Start streaming
        speechToTextProcessor.startStreaming { partialResult ->
            Log.v(TAG, "Partial: $partialResult")
        }

        // Collect conversation contexts
        processingJob = scope.launch {
            speechToTextProcessor.conversationContext.collect { context ->
                onContext(context)
            }
        }

        Log.i(TAG, "Recognition started")
    }

    /**
     * Stop speech recognition.
     */
    fun stopRecognition() {
        if (_status.value != RecognitionStatus.ACTIVE) {
            return
        }

        processingJob?.cancel()
        processingJob = null

        speechToTextProcessor.stopStreaming()
        speechToTextProcessor.clearConversation()

        _status.value = RecognitionStatus.READY

        Log.i(TAG, "Recognition stopped")
    }

    /**
     * Process an audio chunk from the audio capture manager.
     */
    suspend fun processAudioChunk(audioData: ByteArray) {
        if (_status.value == RecognitionStatus.ACTIVE) {
            speechToTextProcessor.processAudioChunk(audioData)
        }
    }

    /**
     * Get current conversation context.
     */
    fun getConversationContext(): ConversationContext {
        return speechToTextProcessor.getConversationContext()
    }

    /**
     * Check if speech recognition is available.
     */
    fun isRecognitionAvailable(): Boolean {
        return SpeechRecognizer.isRecognitionAvailable(context)
    }

    /**
     * Check if on-device recognition is available.
     */
    fun isOnDeviceRecognitionAvailable(): Boolean {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        } else {
            // On older devices, assume it's available if recognition is available
            isRecognitionAvailable()
        }
    }

    /**
     * Check the status of the speech model.
     */
    fun checkModelStatus() {
        _modelStatus.value = when {
            !isRecognitionAvailable() -> ModelStatus.NOT_AVAILABLE
            isOnDeviceRecognitionAvailable() -> ModelStatus.READY
            else -> ModelStatus.NEEDS_DOWNLOAD
        }
    }

    /**
     * Check if fallback mode should be used.
     */
    fun shouldUseFallback(): Boolean {
        return _modelStatus.value != ModelStatus.READY
    }

    /**
     * Shutdown and cleanup.
     */
    fun shutdown() {
        stopRecognition()
        speechToTextProcessor.shutdown()
        _status.value = RecognitionStatus.NOT_INITIALIZED

        Log.i(TAG, "Speech recognition manager shut down")
    }

    companion object {
        private const val TAG = "SpeechRecognitionMgr"
    }
}

/**
 * Status of the speech recognition system.
 */
enum class RecognitionStatus {
    NOT_INITIALIZED,
    NOT_AVAILABLE,
    READY,
    ACTIVE,
    PAUSED,
    ERROR
}

/**
 * Status of the speech recognition model.
 */
enum class ModelStatus {
    UNKNOWN,
    NOT_AVAILABLE,
    NEEDS_DOWNLOAD,
    DOWNLOADING,
    READY,
    ERROR
}
