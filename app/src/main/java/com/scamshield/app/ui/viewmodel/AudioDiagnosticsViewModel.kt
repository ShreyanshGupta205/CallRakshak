package com.scamshield.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.scamshield.app.audio.DualAudioDiagnostics
import com.scamshield.app.audio.DualAudioPipeline
import com.scamshield.app.audio.SpeakerIdentity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import kotlin.math.PI
import kotlin.math.sin

@HiltViewModel
class AudioDiagnosticsViewModel @Inject constructor(
    private val dualAudioPipeline: DualAudioPipeline
) : ViewModel() {

    val diagnostics: StateFlow<DualAudioDiagnostics> = dualAudioPipeline.diagnostics

    fun injectSyntheticTestPulse() {
        val localSamples = ShortArray(320) { i ->
            (sin(2.0 * PI * 440.0 * i / 16000.0) * 12000.0).toInt().toShort()
        }
        val remoteSamples = ShortArray(320) { i ->
            (sin(2.0 * PI * 880.0 * i / 16000.0) * 8000.0).toInt().toShort()
        }
        dualAudioPipeline.injectDiagnosticBuffer(SpeakerIdentity.LOCAL_USER, localSamples, 16_000)
        dualAudioPipeline.injectDiagnosticBuffer(SpeakerIdentity.REMOTE_CALLER, remoteSamples, 16_000)
    }

    fun clearBuffers() {
        dualAudioPipeline.reset()
    }
}
