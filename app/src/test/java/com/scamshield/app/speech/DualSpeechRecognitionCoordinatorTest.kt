package com.scamshield.app.speech

import com.scamshield.app.audio.DualAudioPipeline
import com.scamshield.app.audio.SpeakerIdentity
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DualSpeechRecognitionCoordinatorTest {

    private class FakeVadSegmenter : VadSegmenter {
        private var chunksSeen = 0
        private var active = false

        override fun acceptSamples(samples16k: FloatArray): List<FloatArray> {
            chunksSeen++
            active = true
            return if (chunksSeen >= 2) {
                chunksSeen = 0
                active = false
                listOf(samples16k)
            } else {
                emptyList()
            }
        }

        override fun isSpeechActive(): Boolean = active
        override fun flush(): List<FloatArray> = emptyList()
        override fun reset() {
            chunksSeen = 0
            active = false
        }
        override fun release() = reset()
    }

    private class FakeSpeechBackend(
        private val shouldFailInit: Boolean = false
    ) : OfflineSpeechBackend {
        override suspend fun initialize(): Result<Unit> {
            return if (shouldFailInit) {
                Result.failure(IllegalStateException("Missing offline model"))
            } else {
                Result.success(Unit)
            }
        }

        override fun createVadSegmenter(): VadSegmenter = FakeVadSegmenter()

        override suspend fun transcribe(samples16k: FloatArray): Result<DecodedSpeechResult> {
            val avgAmp = samples16k.map { kotlin.math.abs(it) }.average()
            val text = if (avgAmp > 0.4) {
                "What happened?"
            } else {
                "Your account will be blocked today. Please share your OTP."
            }
            return Result.success(DecodedSpeechResult(text, "en", 12L))
        }

        override fun release() = Unit
    }

    @Test
    fun dualStreams_keepCallerAndUserTranscriptsSeparateAndPopulateConversationWindow() = runBlocking {
        val pipeline = DualAudioPipeline()
        val coordinator = DualSpeechRecognitionCoordinator(pipeline, FakeSpeechBackend())

        assertTrue(coordinator.start())
        delay(50)

        // Caller audio (low amplitude -> caller text)
        val callerPcm = ShortArray(16_000) { 6_000 }
        // User audio (high amplitude -> user text)
        val userPcm = ShortArray(16_000) { 20_000 }

        pipeline.injectDiagnosticBuffer(SpeakerIdentity.REMOTE_CALLER, callerPcm, 16_000)
        pipeline.injectDiagnosticBuffer(SpeakerIdentity.REMOTE_CALLER, callerPcm, 16_000)
        pipeline.injectDiagnosticBuffer(SpeakerIdentity.LOCAL_USER, userPcm, 16_000)
        pipeline.injectDiagnosticBuffer(SpeakerIdentity.LOCAL_USER, userPcm, 16_000)

        delay(250)

        val transcripts = coordinator.transcripts.value
        assertTrue(transcripts.any { it.speaker == SpeakerIdentity.REMOTE_CALLER && !it.isPartial && it.text.contains("OTP") })
        assertTrue(transcripts.any { it.speaker == SpeakerIdentity.LOCAL_USER && !it.isPartial && it.text.contains("What happened") })

        val context = coordinator.conversationWindow.getContext()
        assertEquals(1, context.callerUtterances.size)
        assertEquals(1, context.userUtterances.size)
        assertTrue(context.combinedTranscript.contains("CALLER:"))
        assertTrue(context.combinedTranscript.contains("USER:"))

        coordinator.stopAndClear()
        assertEquals(0, coordinator.transcripts.value.size)
        assertEquals(0, coordinator.conversationWindow.getUtteranceCount())
    }

    @Test
    fun start_surfacesInitializationErrorExplicitly() = runBlocking {
        val pipeline = DualAudioPipeline()
        val coordinator = DualSpeechRecognitionCoordinator(pipeline, FakeSpeechBackend(shouldFailInit = true))

        assertFalse(coordinator.start())
        assertNotNull(coordinator.status.value.errorMessage)
        assertTrue(coordinator.status.value.errorMessage!!.contains("Missing offline model"))
    }
}
