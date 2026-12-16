package com.scamshield.app.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.scamshield.app.MainActivity
import com.scamshield.app.R
import com.scamshield.app.detection.ThreatAssessment
import com.scamshield.app.model.ThreatLevel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages alert notifications for medium-level threats.
 *
 * Notification Levels:
 * - MEDIUM (0.3-0.6): Standard notification with details
 * - Used as fallback when overlay permission not granted
 *
 * Features:
 * - High priority for medium alerts
 * - Tap to view details
 * - Action buttons for common responses
 */
@Singleton
class AlertNotificationManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val alertSoundManager: AlertSoundManager
) {
    private val notificationManager: NotificationManager by lazy {
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    init {
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // Critical alerts channel
            val criticalChannel = NotificationChannel(
                CHANNEL_CRITICAL,
                "Critical Scam Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts for highly suspicious calls"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 200, 500, 200, 1000)
                setBypassDnd(true)
            }

            // High alerts channel
            val highChannel = NotificationChannel(
                CHANNEL_HIGH,
                "Warning Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Warnings about suspicious calls"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 200, 100, 200)
            }

            // Medium alerts channel
            val mediumChannel = NotificationChannel(
                CHANNEL_MEDIUM,
                "Call Advisories",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Advisory notifications about calls"
                enableVibration(true)
            }

            notificationManager.createNotificationChannels(
                listOf(criticalChannel, highChannel, mediumChannel)
            )
        }
    }

    /**
     * Show notification based on threat assessment.
     */
    fun showNotification(assessment: ThreatAssessment) {
        when (assessment.level) {
            ThreatLevel.CRITICAL -> showCriticalNotification(assessment)
            ThreatLevel.HIGH -> showHighNotification(assessment)
            ThreatLevel.MEDIUM -> showMediumNotification(assessment)
            else -> { /* No notification for LOW/SAFE */ }
        }
    }

    /**
     * Critical notification - used as fallback when overlay not available.
     */
    private fun showCriticalNotification(assessment: ThreatAssessment) {
        val contentIntent = createContentIntent()
        val endCallIntent = createEndCallIntent()

        val notification = NotificationCompat.Builder(context, CHANNEL_CRITICAL)
            .setSmallIcon(R.drawable.ic_alert)
            .setContentTitle("DANGER: Possible Scam!")
            .setContentText(assessment.scamType?.displayName ?: "Suspicious call detected")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(buildNotificationText(assessment))
            )
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(contentIntent)
            .setAutoCancel(false)
            .setOngoing(true)
            .setColorized(true)
            .setColor(0xFFFF0000.toInt())
            .addAction(
                android.R.drawable.ic_menu_call,
                "END CALL NOW",
                endCallIntent
            )
            .addAction(
                android.R.drawable.ic_menu_view,
                "View Details",
                contentIntent
            )
            .build()

        notificationManager.notify(NOTIFICATION_ID_CRITICAL, notification)
        alertSoundManager.playCriticalAlert()
    }

    /**
     * High priority notification for WARNING level.
     */
    private fun showHighNotification(assessment: ThreatAssessment) {
        val contentIntent = createContentIntent()

        val notification = NotificationCompat.Builder(context, CHANNEL_HIGH)
            .setSmallIcon(R.drawable.ic_alert)
            .setContentTitle("Warning: Suspicious Call")
            .setContentText("This call has warning signs")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(buildNotificationText(assessment))
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setColorized(true)
            .setColor(0xFFFF9800.toInt())
            .addAction(
                android.R.drawable.ic_menu_view,
                "View Details",
                contentIntent
            )
            .build()

        notificationManager.notify(NOTIFICATION_ID_HIGH, notification)
        alertSoundManager.playHighAlert()
    }

    /**
     * Medium priority notification for MEDIUM level.
     */
    private fun showMediumNotification(assessment: ThreatAssessment) {
        val contentIntent = createContentIntent()

        val notification = NotificationCompat.Builder(context, CHANNEL_MEDIUM)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle("Call Advisory")
            .setContentText("Some suspicious patterns detected")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(buildNotificationText(assessment))
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setColor(0xFFFFEB3B.toInt())
            .build()

        notificationManager.notify(NOTIFICATION_ID_MEDIUM, notification)
        alertSoundManager.playMediumAlert()
    }

    /**
     * Cancel all alert notifications.
     */
    fun cancelAllNotifications() {
        notificationManager.cancel(NOTIFICATION_ID_CRITICAL)
        notificationManager.cancel(NOTIFICATION_ID_HIGH)
        notificationManager.cancel(NOTIFICATION_ID_MEDIUM)
    }

    /**
     * Cancel specific notification by threat level.
     */
    fun cancelNotification(level: ThreatLevel) {
        val id = when (level) {
            ThreatLevel.CRITICAL -> NOTIFICATION_ID_CRITICAL
            ThreatLevel.HIGH -> NOTIFICATION_ID_HIGH
            ThreatLevel.MEDIUM -> NOTIFICATION_ID_MEDIUM
            else -> return
        }
        notificationManager.cancel(id)
    }

    private fun buildNotificationText(assessment: ThreatAssessment): String {
        val sb = StringBuilder()

        assessment.scamType?.let { type ->
            sb.append("Possible ${type.displayName}\n\n")
            sb.append("${type.warningMessage}\n\n")
        }

        if (assessment.indicators.isNotEmpty()) {
            sb.append("Warning signs detected:\n")
            assessment.indicators.take(3).forEach { indicator ->
                sb.append("• $indicator\n")
            }
        }

        return sb.toString().trim()
    }

    private fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Posts a live Android heads-up notification during VoIP scam detection.
     */
    fun showLiveScamNotification(
        headline: String,
        category: String,
        reason: String,
        level: ThreatLevel
    ) {
        if (!canPostNotifications()) {
            Log.w("AlertNotif", "POST_NOTIFICATIONS denied; skipping live scam alert notification")
            return
        }
        val channel = if (level >= ThreatLevel.HIGH) CHANNEL_CRITICAL else CHANNEL_HIGH
        val notifId = if (level >= ThreatLevel.HIGH) NOTIFICATION_ID_CRITICAL else NOTIFICATION_ID_HIGH
        val contentIntent = createContentIntent()

        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_alert)
            .setContentTitle("$headline ($category)")
            .setContentText(reason)
            .setStyle(NotificationCompat.BigTextStyle().bigText(reason))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setColorized(true)
            .setColor(if (level >= ThreatLevel.HIGH) 0xFFDC2626.toInt() else 0xFFD97706.toInt())
            .build()

        runCatching { notificationManager.notify(notifId, notification) }
    }

    /**
     * Posts an immediate local warning notification when CallScreeningService flags an incoming SIM caller.
     */
    fun showSpamCallerNotification(
        callerLabel: String,
        reason: String,
        level: ThreatLevel
    ) {
        if (!canPostNotifications()) return
        val channel = if (level >= ThreatLevel.HIGH) CHANNEL_HIGH else CHANNEL_MEDIUM
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_alert)
            .setContentTitle("Suspected Spam Caller: $callerLabel")
            .setContentText(reason)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$callerLabel — $reason"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setContentIntent(createContentIntent())
            .setAutoCancel(true)
            .build()

        runCatching { notificationManager.notify(NOTIFICATION_ID_SPAM_CALLER, notification) }
    }

    private fun createContentIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_SHOW_ALERT_DETAILS, true)
        }

        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun createEndCallIntent(): PendingIntent {
        val intent = Intent(context, CallMonitorService::class.java).apply {
            action = ACTION_END_CALL_FROM_NOTIFICATION
        }

        return PendingIntent.getService(
            context,
            1,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    companion object {
        private const val CHANNEL_CRITICAL = "scam_shield_critical"
        private const val CHANNEL_HIGH = "scam_shield_high"
        private const val CHANNEL_MEDIUM = "scam_shield_medium"

        private const val NOTIFICATION_ID_CRITICAL = 2001
        private const val NOTIFICATION_ID_HIGH = 2002
        private const val NOTIFICATION_ID_MEDIUM = 2003
        private const val NOTIFICATION_ID_SPAM_CALLER = 2004

        const val EXTRA_SHOW_ALERT_DETAILS = "show_alert_details"
        const val ACTION_END_CALL_FROM_NOTIFICATION = "com.scamshield.action.END_CALL_FROM_NOTIFICATION"
    }
}
