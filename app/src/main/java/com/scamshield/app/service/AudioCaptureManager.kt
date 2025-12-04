package com.scamshield.app.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import androidx.core.content.ContextCompat
import com.scamshield.app.audio.CircularAudioBuffer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages audio capture during phone calls.
 * Uses AudioRecord API for real-time audio capture.
 *
 * Technical specs:
 * - Sample rate: 16kHz (optimal for speech recognition)
 * - Channel: Mono
 * - Encoding: 16-bit PCM
 * - Buffer: 5-second circular buffer
 *
 * Audio source priority:
 * 1. VOICE_COMMUNICATION - Best for call audio (mic side)
 * 2. MIC - Fallback, works with speakerphone
 *
 * Privacy: Audio is never stored permanently, only held in
 * circular buffer for real-time processing.
 */
@Singleton
class AudioCaptureManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var captureJob: Job? = null
    private var audioRecord: AudioRecord? = null

    private val _captureState = MutableStateFlow(CaptureState.IDLE)
    val captureState: StateFlow<CaptureState> = _captureState.asStateFlow()

    private val _audioChunks = MutableSharedFlow<ByteArray>(extraBufferCapacity = 10)
    val audioChunks: SharedFlow<ByteArray> = _audioChunks.asSharedFlow()

    private val circularBuffer = CircularAudioBuffer()

    private var currentAudioSource = MediaRecorder.AudioSource.VOICE_COMMUNICATION

    /**
     * Start audio capture with the best available audio source.
     */
    fun startCapture(): Boolean {
        if (_captureState.value == CaptureState.CAPTURING) {
            Log.w(TAG, "Already capturing audio")
            return true
        }

        if (!hasRecordPermission()) {
            Log.e(TAG, "RECORD_AUDIO permission not granted")
            _captureState.value = CaptureState.ERROR
            return false
        }

        // Try audio sources in order of preference
        val audioSourcesToTry = listOf(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            MediaRecorder.AudioSource.MIC
        )

        for (source in audioSourcesToTry) {
            if (initializeAudioRecord(source)) {
                currentAudioSource = source
                startCaptureLoop()
                Log.i(TAG, "Audio capture started with source: ${getSourceName(source)}")
                return true
            }
        }

        Log.e(TAG, "Failed to initialize AudioRecord with any source")
        _captureState.value = CaptureState.ERROR
        return false
    }

    /**
     * Stop audio capture and clear all buffers.
     */
    fun stopCapture() {
        Log.i(TAG, "Stopping audio capture")

        runBlocking {
            captureJob?.cancelAndJoin()
        }
        captureJob = null

        try {
            audioRecord?.apply {
                if (recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    stop()
                }
                release()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping AudioRecord", e)
        }
        audioRecord = null

        // Zero retention policy - clear all audio data
        circularBuffer.clear()
        _captureState.value = CaptureState.IDLE

        Log.i(TAG, "Audio capture stopped and buffer cleared")
    }

    /**
     * Check if currently capturing audio.
     */
    fun isCapturing(): Boolean = _captureState.value == CaptureState.CAPTURING

    /**
     * Get the current audio chunk for processing.
     */
    fun getCurrentChunk(): ByteArray = circularBuffer.getChunk()

    /**
     * Get recent audio for specified duration.
     */
    fun getRecentAudio(seconds: Int): ByteArray = circularBuffer.getRecentAudio(seconds)

    /**
     * Check if enough audio data is available for processing.
     */
    fun hasMinimumData(): Boolean = circularBuffer.hasMinimumData()

    /**
     * Get buffer fill level (0.0 to 1.0).
     */
    fun getBufferFillLevel(): Float = circularBuffer.getFillLevel()

    /**
     * Check if using speakerphone would improve capture.
     * Returns true if using MIC source (speakerphone recommended).
     */
    fun isSpeakerphoneRecommended(): Boolean {
        return currentAudioSource == MediaRecorder.AudioSource.MIC
    }

    private fun hasRecordPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun initializeAudioRecord(audioSource: Int): Boolean {
        val bufferSize = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            CHANNEL_CONFIG,
            AUDIO_FORMAT
        )

        if (bufferSize == AudioRecord.ERROR_BAD_VALUE || bufferSize == AudioRecord.ERROR) {
            Log.e(TAG, "Invalid buffer size for source: ${getSourceName(audioSource)}")
            return false
        }

        // Double buffer for safety
        val actualBufferSize = bufferSize * 2

        return try {
            audioRecord = AudioRecord(
                audioSource,
                SAMPLE_RATE,
                CHANNEL_CONFIG,
                AUDIO_FORMAT,
                actualBufferSize
            )

            if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
                Log.e(TAG, "AudioRecord not initialized for source: ${getSourceName(audioSource)}")
                audioRecord?.release()
                audioRecord = null
                false
            } else {
                true
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException creating AudioRecord", e)
            false
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "IllegalArgumentException creating AudioRecord", e)
            false
        }
    }

    private fun startCaptureLoop() {
        captureJob = scope.launch {
            try {
                audioRecord?.startRecording()
                _captureState.value = CaptureState.CAPTURING

                val readBuffer = ByteArray(READ_BUFFER_SIZE)

                while (isActive && audioRecord?.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    val bytesRead = audioRecord?.read(readBuffer, 0, READ_BUFFER_SIZE) ?: -1

                    when {
                        bytesRead > 0 -> {
                            // Write to circular buffer
                            circularBuffer.write(readBuffer, 0, bytesRead)

                            // Emit chunk if we have enough data
                            if (circularBuffer.hasMinimumData()) {
                                _audioChunks.tryEmit(circularBuffer.getChunk())
                            }
                        }
                        bytesRead == AudioRecord.ERROR_INVALID_OPERATION -> {
                            Log.e(TAG, "ERROR_INVALID_OPERATION during read")
                            break
                        }
                        bytesRead == AudioRecord.ERROR_BAD_VALUE -> {
                            Log.e(TAG, "ERROR_BAD_VALUE during read")
                            break
                        }
                        bytesRead == AudioRecord.ERROR_DEAD_OBJECT -> {
                            Log.e(TAG, "ERROR_DEAD_OBJECT during read")
                            break
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error in capture loop", e)
                _captureState.value = CaptureState.ERROR
            }
        }
    }

    private fun getSourceName(source: Int): String = when (source) {
        MediaRecorder.AudioSource.VOICE_COMMUNICATION -> "VOICE_COMMUNICATION"
        MediaRecorder.AudioSource.MIC -> "MIC"
        MediaRecorder.AudioSource.VOICE_CALL -> "VOICE_CALL"
        else -> "UNKNOWN($source)"
    }

    companion object {
        private const val TAG = "AudioCaptureManager"

        // Audio configuration matching CircularAudioBuffer specs
        const val SAMPLE_RATE = 16000
        const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT

        // Read buffer size: ~100ms of audio
        private const val READ_BUFFER_SIZE = SAMPLE_RATE * 2 / 10 // 3200 bytes
    }
}

/**
 * Audio capture state.
 */
enum class CaptureState {
    IDLE,
    CAPTURING,
    PAUSED,
    ERROR
}
