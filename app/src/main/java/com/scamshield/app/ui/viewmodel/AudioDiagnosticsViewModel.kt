package com.scamshield.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.scamshield.app.audio.DualAudioDiagnostics
import com.scamshield.app.audio.DualAudioPipeline
import com.scamshield.app.speech.DualSpeechRecognitionCoordinator
import com.scamshield.app.speech.SpeechEngineStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/**
 * Exposes live real-time Stream A (mic) & Stream B (remote WebRTC) PCM telemetry
 * plus on-device sherpa-onnx ASR/VAD engine metrics.
 */
@HiltViewModel
class AudioDiagnosticsViewModel @Inject constructor(
    private val dualAudioPipeline: DualAudioPipeline,
    speechCoordinator: DualSpeechRecognitionCoordinator
) : ViewModel() {

    val diagnostics: StateFlow<DualAudioDiagnostics> = dualAudioPipeline.diagnostics
    val speechStatus: StateFlow<SpeechEngineStatus> = speechCoordinator.status

    fun clearBuffers() {
        dualAudioPipeline.reset()
    }
}
