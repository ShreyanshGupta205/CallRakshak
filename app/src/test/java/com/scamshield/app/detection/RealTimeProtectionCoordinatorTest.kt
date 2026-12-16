package com.scamshield.app.detection

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.scamshield.app.audio.DualAudioPipeline
import com.scamshield.app.audio.SpeakerIdentity
import com.scamshield.app.data.local.AppDatabase
import com.scamshield.app.data.preferences.UserPreferencesRepository
import com.scamshield.app.language.HinglishNormalizer
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.service.AlertNotificationManager
import com.scamshield.app.service.AlertSoundManager
import com.scamshield.app.speech.DecodedSpeechResult
import com.scamshield.app.speech.DualSpeechRecognitionCoordinator
import com.scamshield.app.speech.OfflineSpeechBackend
import com.scamshield.app.speech.VadSegmenter
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RealTimeProtectionCoordinatorTest {

    private class ImmediateVad : VadSegmenter {
        override fun acceptSamples(samples16k: FloatArray): List<FloatArray> = listOf(samples16k)
        override fun isSpeechActive(): Boolean = false
        override fun flush(): List<FloatArray> = emptyList()
        override fun reset() = Unit
        override fun release() = Unit
    }

    private class ScriptedBackend(
        private val responseText: String
    ) : OfflineSpeechBackend {
        override suspend fun initialize(): Result<Unit> = Result.success(Unit)
        override fun createVadSegmenter(): VadSegmenter = ImmediateVad()
        override suspend fun transcribe(samples16k: FloatArray): Result<DecodedSpeechResult> =
            Result.success(DecodedSpeechResult(responseText, "en", 15L))
        override fun release() = Unit
    }

    @Test
    fun endToEndPipeline_triggersWarningWithMeasuredLatencyAndMetadataStorage() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val pipeline = DualAudioPipeline()
        val speech = DualSpeechRecognitionCoordinator(
            pipeline,
            ScriptedBackend("I am calling from your bank. Please share your OTP immediately.")
        )
        val alertSound = AlertSoundManager(context)
        val coordinator = RealTimeProtectionCoordinator(
            speechCoordinator = speech,
            riskEngine = CallRakshakRiskEngine(HinglishNormalizer()),
            alertSoundManager = alertSound,
            alertNotificationManager = AlertNotificationManager(context, alertSound),
            userPreferencesRepository = UserPreferencesRepository(context),
            detectionDao = db.detectionDao()
        )

        coordinator.startMonitoring()
        assertTrue(speech.start())
        delay(50)

        pipeline.injectDiagnosticBuffer(SpeakerIdentity.REMOTE_CALLER, ShortArray(1600) { 8000 }, 16_000)
        delay(350)

        val alert = coordinator.activeAlert.value
        assertNotNull(alert)
        assertEquals("CALLER", alert!!.speakerLabel)
        assertTrue(alert.riskLevel >= ThreatLevel.HIGH)
        assertTrue(alert.reason.isNotBlank())
        assertTrue(alert.detectionLatencyMs != null && alert.detectionLatencyMs!! < 3000L)
        assertEquals(1, db.detectionDao().getTotalCount())
        assertEquals("", db.detectionDao().getAll().first().transcript) // zero transcript persisted

        coordinator.stopMonitoring()
        speech.stopAndClear()
        db.close()
    }

    @Test
    fun normalConversation_doesNotTriggerHighRiskAlert() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val pipeline = DualAudioPipeline()
        val speech = DualSpeechRecognitionCoordinator(
            pipeline,
            ScriptedBackend("Hey, I reached home safely. Never share your OTP with strangers.")
        )
        val alertSound = AlertSoundManager(context)
        val coordinator = RealTimeProtectionCoordinator(
            speechCoordinator = speech,
            riskEngine = CallRakshakRiskEngine(HinglishNormalizer()),
            alertSoundManager = alertSound,
            alertNotificationManager = AlertNotificationManager(context, alertSound),
            userPreferencesRepository = UserPreferencesRepository(context),
            detectionDao = db.detectionDao()
        )

        coordinator.startMonitoring()
        assertTrue(speech.start())
        delay(50)

        pipeline.injectDiagnosticBuffer(SpeakerIdentity.REMOTE_CALLER, ShortArray(1600) { 6000 }, 16_000)
        delay(300)

        assertNull(coordinator.activeAlert.value)
        assertEquals(0, db.detectionDao().getTotalCount())

        coordinator.stopMonitoring()
        speech.stopAndClear()
        db.close()
    }
}
