package com.scamshield.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import dagger.hilt.android.HiltAndroidApp

/**
 * Scam Shield Application class.
 * Initializes Hilt dependency injection and notification channels.
 */
@HiltAndroidApp
class ScamShieldApp : Application() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(NotificationManager::class.java)

            // Service notification channel (for foreground service)
            val serviceChannel = NotificationChannel(
                CHANNEL_SERVICE,
                "Protection Active",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows when Scam Shield is protecting your calls"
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
        const val CHANNEL_SERVICE = "scamshield_service"
        const val CHANNEL_ALERTS = "scamshield_alerts"
    }
}
