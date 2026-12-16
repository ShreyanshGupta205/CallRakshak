package com.scamshield.app.privacy

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.scamshield.app.audio.DualAudioPipeline
import com.scamshield.app.audio.SpeakerIdentity
import com.scamshield.app.data.local.AppDatabase
import com.scamshield.app.speech.DecodedSpeechResult
import com.scamshield.app.speech.DualSpeechRecognitionCoordinator
import com.scamshield.app.speech.OfflineSpeechBackend
import com.scamshield.app.speech.VadSegmenter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PrivacySecurityAuditorTest {

    private val dummyBackend = object : OfflineSpeechBackend {
        override suspend fun initialize() = Result.success(Unit)
        override fun createVadSegmenter() = object : VadSegmenter {
            override fun acceptSamples(samples16k: FloatArray) = emptyList<FloatArray>()
            override fun isSpeechActive() = false
            override fun flush() = emptyList<FloatArray>()
            override fun reset() = Unit
            override fun release() = Unit
        }
        override suspend fun transcribe(samples16k: FloatArray) = Result.success(DecodedSpeechResult("", "", 0L))
        override fun release() = Unit
    }

    @Test
    fun audit_verifiesZeroAudioFilesAndWipesVolatileBuffers() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val lifecycle = DataLifecycleManager(context, db.detectionDao(), db.messageScanDao())
        val pipeline = DualAudioPipeline()
        val speech = DualSpeechRecognitionCoordinator(pipeline, dummyBackend)
        val auditor = PrivacySecurityAuditor(context, lifecycle, pipeline, speech)

        pipeline.injectDiagnosticBuffer(SpeakerIdentity.LOCAL_USER, ShortArray(160) { 5000 }, 16_000)
        assertEquals(1, pipeline.localQueue.size())

        val beforeWipe = auditor.runAudit(isE2eeEnabled = true)
        assertTrue(beforeWipe.complianceReport.noAudioFilesFound)
        assertTrue(beforeWipe.complianceReport.noTranscriptFilesFound)
        assertFalse(beforeWipe.trafficAudit.hasCloudAiEndpoints)
        assertTrue(beforeWipe.trafficAudit.e2eeActive)
        assertTrue(beforeWipe.trafficAudit.turnRelayExplanation.contains("TURN"))

        auditor.wipeVolatileBuffersAndLogs()
        val afterWipe = auditor.runAudit(isE2eeEnabled = false)
        assertEquals(0, afterWipe.localAudioQueueSize)
        assertEquals(0, afterWipe.remoteAudioQueueSize)
        assertEquals(0, afterWipe.bufferedTranscriptCount)

        db.close()
    }

    @Test
    fun transportValidator_allowsTlsAndLocalDevOnly() {
        assertTrue(PrivacySecurityAuditor.isSecureTransportOrLocalDev("wss://livekit.example.com"))
        assertTrue(PrivacySecurityAuditor.isSecureTransportOrLocalDev("https://tokens.example.com"))
        assertTrue(PrivacySecurityAuditor.isSecureTransportOrLocalDev("ws://10.0.2.2:7880"))
        assertTrue(PrivacySecurityAuditor.isSecureTransportOrLocalDev("http://192.168.1.50:8080"))
        assertFalse(PrivacySecurityAuditor.isSecureTransportOrLocalDev("ws://public-server.com:7880"))
        assertFalse(PrivacySecurityAuditor.isSecureTransportOrLocalDev("http://public-server.com:8080"))
    }
}
