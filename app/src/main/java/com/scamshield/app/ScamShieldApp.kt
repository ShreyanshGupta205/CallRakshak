package com.scamshield.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.util.Log
import com.scamshield.app.speech.OfflineSpeechBackend
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Scam Shield Application class.
 * Initializes Hilt dependency injection, notification channels, and AI model extraction.
 */
@HiltAndroidApp
class ScamShieldApp : Application() {

    @Inject
    lateinit var speechBackend: OfflineSpeechBackend

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        warmUpSpeechEngine()
    }

    /**
     * Pre-warm bundled sherpa-onnx Whisper Tiny INT8 & Silero VAD engine in background
     * so live protected calls start with near-zero ASR initialization latency.
     */
    private fun warmUpSpeechEngine() {
        applicationScope.launch {
            try {
                val initResult = speechBackend.initialize()
                if (initResult.isSuccess) {
                    Log.i(TAG, "Offline sherpa-onnx Whisper Tiny INT8 engine initialized and ready")
                } else {
                    Log.e(TAG, "Failed to initialize offline speech engine: ${initResult.exceptionOrNull()?.message}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error pre-warming speech engine", e)
            }
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(NotificationManager::class.java)

            // Service notification channel (for foreground service)
            val serviceChannel = NotificationChannel(
                CHANNEL_SERVICE,
                "CallRakshak Protection",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows when CallRakshak protection is active"
                setShowBadge(false)
            }

            // Alert notification channel (for scam warnings)
            val alertChannel = NotificationChannel(
                CHANNEL_ALERTS,
                "Scam Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Urgent alerts when a scam call is detected"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 200, 500)
            }

            notificationManager.createNotificationChannels(
                listOf(serviceChannel, alertChannel)
            )
        }
    }

    companion object {
        private const val TAG = "ScamShieldApp"
        const val CHANNEL_SERVICE = "scamshield_service"
        const val CHANNEL_ALERTS = "scamshield_alerts"
    }
}
