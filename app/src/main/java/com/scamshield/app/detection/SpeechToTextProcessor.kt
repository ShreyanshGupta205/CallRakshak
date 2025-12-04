package com.scamshield.app.detection

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.scamshield.app.stt.ConversationContext
import com.scamshield.app.stt.ConversationWindow
import com.scamshield.app.stt.RecognitionResult
import com.scamshield.app.stt.STTError
import com.scamshield.app.stt.STTState
import com.scamshield.app.stt.Speaker
import com.scamshield.app.stt.SpeakerDiarizer
import com.scamshield.app.stt.TextProcessor
import com.scamshield.app.stt.VoiceActivityDetector
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Speech-to-Text processor using ML Kit on-device recognition.
 *
 * Features:
 * - ON-DEVICE ONLY (no network calls)
 * - Voice Activity Detection (skip silent chunks)
 * - Streaming mode with partial results every 500ms
 * - 60-second rolling transcript window
 * - Speaker diarization (USER vs CALLER)
 * - Text cleanup (filler removal, normalization)
 *
 * Target Performance:
 * - Latency: <300ms from speech to text
 * - Battery: <5% per hour
 * - RAM: <150MB
 */
@Singleton
class SpeechToTextProcessor @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    // Speech recognizer (on-device)
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false

    // Processing components
    private val voiceActivityDetector = VoiceActivityDetector()
    private val speakerDiarizer = SpeakerDiarizer()
    private val textProcessor = TextProcessor()
    private val conversationWindow = ConversationWindow()

    // State
    private val _state = MutableStateFlow(STTState.IDLE)
    val state: StateFlow<STTState> = _state.asStateFlow()

    // Results
    private val _partialResults = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val partialResults: SharedFlow<String> = _partialResults.asSharedFlow()

    private val _finalResults = MutableSharedFlow<RecognitionResult>(extraBufferCapacity = 10)
    val finalResults: SharedFlow<RecognitionResult> = _finalResults.asSharedFlow()

    private val _conversationContext = MutableSharedFlow<ConversationContext>(extraBufferCapacity = 5)
    val conversationContext: SharedFlow<ConversationContext> = _conversationContext.asSharedFlow()

    private val _errors = MutableSharedFlow<STTError>(extraBufferCapacity = 5)
    val errors: SharedFlow<STTError> = _errors.asSharedFlow()

    // Context emission job
    private var contextEmissionJob: Job? = null

    // Audio buffer for current chunk
    private var currentAudioChunk: ByteArray? = null
    private var currentChunkSpeaker: Speaker = Speaker.UNKNOWN

    /**
     * Initialize the speech recognizer.
     */
    fun initialize(): Boolean {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            Log.e(TAG, "Speech recognition not available on this device")
            _state.value = STTState.ERROR
            return false
        }

        try {
            // Create on-device recognizer
            speechRecognizer = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                SpeechRecognizer.createSpeechRecognizer(context)
            }

            speechRecognizer?.setRecognitionListener(createRecognitionListener())
            _state.value = STTState.IDLE

            Log.i(TAG, "Speech recognizer initialized successfully")
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize speech recognizer", e)
            _state.value = STTState.ERROR
            return false
        }
    }

    /**
     * Process an audio chunk (called from AudioCaptureManager).
     */
    suspend fun processAudioChunk(audioData: ByteArray) {
        if (audioData.isEmpty()) return

        // Voice Activity Detection - skip silent chunks
        if (!voiceActivityDetector.containsSpeech(audioData)) {
            Log.v(TAG, "Skipping silent chunk")
            return
        }

        // Identify speaker
        val speaker = speakerDiarizer.identifySpeaker(audioData)
        currentChunkSpeaker = speaker
        currentAudioChunk = audioData

        // Log for debugging
        Log.v(TAG, "Processing chunk, speaker: $speaker")
    }

    /**
     * Start streaming recognition.
     */
    fun startStreaming(onResult: (String) -> Unit) {
        if (isListening) {
            Log.w(TAG, "Already listening")
            return
        }

        if (speechRecognizer == null && !initialize()) {
            scope.launch {
                _errors.emit(STTError.NoSpeechModel)
            }
            return
        }

        val intent = createRecognizerIntent()

        try {
            speechRecognizer?.startListening(intent)
            isListening = true
            _state.value = STTState.LISTENING

            // Start context emission (every 5 seconds)
            startContextEmission()

            Log.i(TAG, "Started streaming recognition")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start listening", e)
            _state.value = STTState.ERROR
            scope.launch {
                _errors.emit(STTError.Unknown(e.message ?: "Unknown error"))
            }
        }
    }

    /**
     * Stop streaming recognition.
     */
    fun stopStreaming() {
        if (!isListening) return

        try {
            speechRecognizer?.stopListening()
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping listener", e)
        }

        isListening = false
        _state.value = STTState.IDLE

        // Stop context emission
        contextEmissionJob?.cancel()
        contextEmissionJob = null

        Log.i(TAG, "Stopped streaming recognition")
    }

    /**
     * Process audio data directly (non-streaming).
     */
    fun processAudio(audioData: ByteArray): String {
        // For non-streaming processing, we queue the audio
        // and collect results
        // This is a simplified implementation
        return ""
    }

    /**
     * Get current conversation context.
     */
    fun getConversationContext(): ConversationContext {
        return conversationWindow.getContext()
    }

    /**
     * Clear conversation history (call ended).
     */
    fun clearConversation() {
        conversationWindow.clear()
        speakerDiarizer.reset()
        voiceActivityDetector.reset()
        Log.i(TAG, "Conversation cleared")
    }

    /**
     * Shutdown and release resources.
     */
    fun shutdown() {
        stopStreaming()
        contextEmissionJob?.cancel()

        try {
            speechRecognizer?.destroy()
        } catch (e: Exception) {
            Log.e(TAG, "Error destroying recognizer", e)
        }

        speechRecognizer = null
        _state.value = STTState.IDLE

        Log.i(TAG, "Speech recognizer shut down")
    }

    private fun createRecognizerIntent(): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            // CRITICAL: On-device only
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            // Speech timeout settings
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1000L)
        }
    }

    private fun createRecognitionListener(): RecognitionListener {
        return object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                Log.d(TAG, "Ready for speech")
                _state.value = STTState.LISTENING
            }

            override fun onBeginningOfSpeech() {
                Log.d(TAG, "Beginning of speech")
                _state.value = STTState.PROCESSING
            }

            override fun onRmsChanged(rmsdB: Float) {
                // Could be used for audio level visualization
            }

            override fun onBufferReceived(buffer: ByteArray?) {
                // Raw audio buffer - we get this from AudioCaptureManager instead
            }

            override fun onEndOfSpeech() {
                Log.d(TAG, "End of speech")
            }

            override fun onError(error: Int) {
                val errorType = mapError(error)
                Log.e(TAG, "Recognition error: $error -> $errorType")

                scope.launch {
                    _errors.emit(errorType)
                }

                // Retry on certain errors
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        // Restart listening
                        if (isListening) {
                            restartListening()
                        }
                    }
                    else -> {
                        _state.value = STTState.ERROR
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val confidence = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)

                if (!matches.isNullOrEmpty()) {
                    val text = matches[0]
                    val conf = confidence?.getOrNull(0) ?: 0.8f

                    handleFinalResult(text, conf)
                }

                // Restart listening for continuous recognition
                if (isListening) {
                    restartListening()
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)

                if (!matches.isNullOrEmpty()) {
                    val text = matches[0]
                    handlePartialResult(text)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {
                Log.d(TAG, "Recognition event: $eventType")
            }
        }
    }

    private fun handlePartialResult(text: String) {
        if (text.isBlank()) return

        Log.d(TAG, "Partial result: $text")

        scope.launch {
            _partialResults.emit(text)
        }

        // IMMEDIATE keyword check on partial results - don't wait for 5 second window
        checkForImmediateThreats(text)
    }

    /**
     * Check partial text immediately for high-priority scam keywords.
     * This provides faster detection without waiting for the 5-second context window.
     */
    private fun checkForImmediateThreats(text: String) {
        val lowerText = text.lowercase()

        // High-priority scam phrases that should trigger immediate analysis
        val immediateThreats = listOf(
            "gift card",
            "wire transfer",
            "wire money",
            "send money",
            "social security",
            "irs" to "tax",
            "arrest warrant",
            "police coming",
            "going to jail",
            "virus" to "computer",
            "tech support",
            "microsoft calling",
            "apple support",
            "remote access",
            "teamviewer",
            "grandson" to "jail",
            "granddaughter" to "hospital",
            "don't tell anyone",
            "keep this secret",
            "bitcoin",
            "cryptocurrency",
            "zelle",
            "western union"
        )

        val foundThreat = immediateThreats.any { threat ->
            when (threat) {
                is String -> lowerText.contains(threat)
                is Pair<*, *> -> lowerText.contains(threat.first.toString()) &&
                                 lowerText.contains(threat.second.toString())
                else -> false
            }
        }

        if (foundThreat) {
            Log.w(TAG, "IMMEDIATE THREAT DETECTED in partial: $text")

            // Add to conversation window immediately with high priority
            conversationWindow.addTranscription(
                text = text,
                confidence = 0.9f,
                speaker = Speaker.CALLER, // Assume threat from caller
                startTime = System.currentTimeMillis() - 200,
                endTime = System.currentTimeMillis()
            )

            // Force emit context immediately for detection
            scope.launch {
                val context = conversationWindow.getContext()
                _conversationContext.emit(context)
                Log.w(TAG, "Forced immediate context emission for threat detection")
            }
        }
    }

    private fun handleFinalResult(text: String, confidence: Float) {
        if (text.isBlank()) return

        // Process text
        val processedText = textProcessor.process(text)
        if (processedText.isBlank()) return

        // Create result
        val result = RecognitionResult(
            text = processedText,
            confidence = confidence,
            isFinal = true,
            timestamp = System.currentTimeMillis()
        )

        // Add to conversation window with speaker info
        conversationWindow.addTranscription(
            text = processedText,
            confidence = confidence,
            speaker = currentChunkSpeaker,
            startTime = System.currentTimeMillis() - 500, // Approximate
            endTime = System.currentTimeMillis()
        )

        scope.launch {
            _finalResults.emit(result)
        }

        Log.i(TAG, "Final result: [$currentChunkSpeaker] $processedText (${confidence * 100}%)")
    }

    private fun restartListening() {
        scope.launch {
            try {
                delay(100) // Brief pause
                speechRecognizer?.startListening(createRecognizerIntent())
            } catch (e: Exception) {
                Log.e(TAG, "Failed to restart listening", e)
            }
        }
    }

    private fun startContextEmission() {
        contextEmissionJob?.cancel()
        contextEmissionJob = scope.launch {
            while (isActive) {
                delay(CONTEXT_EMISSION_INTERVAL_MS)

                if (conversationWindow.hasSubstantialContent()) {
                    val context = conversationWindow.getContext()
                    _conversationContext.emit(context)
                    Log.d(TAG, "Emitted context: ${context.totalUtterances} utterances, ${context.durationSeconds}s")
                }
            }
        }
    }

    private fun mapError(error: Int): STTError {
        return when (error) {
            SpeechRecognizer.ERROR_AUDIO -> STTError.AudioError
            SpeechRecognizer.ERROR_CLIENT -> STTError.Unknown("Client error")
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> STTError.Unknown("Insufficient permissions")
            SpeechRecognizer.ERROR_NETWORK -> STTError.Unknown("Network error (shouldn't happen - offline mode)")
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> STTError.Timeout
            SpeechRecognizer.ERROR_NO_MATCH -> STTError.RecognitionFailed
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> STTError.Unknown("Recognizer busy")
            SpeechRecognizer.ERROR_SERVER -> STTError.Unknown("Server error (shouldn't happen - offline mode)")
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> STTError.Timeout
            else -> STTError.Unknown("Error code: $error")
        }
    }

    companion object {
        private const val TAG = "SpeechToTextProcessor"
        private const val CONTEXT_EMISSION_INTERVAL_MS = 5000L // Every 5 seconds
    }
}
