package com.scamshield.app.telecom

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
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import com.scamshield.app.R
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.ui.incall.InCallActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages high-priority incoming and ongoing Android Telecom CallStyle notifications
 * with fullScreenIntent lockscreen support and Accept/Decline/HangUp actions.
 */
@Singleton
class TelecomNotificationManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val systemNotificationManager: NotificationManager by lazy {
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    init {
        createChannels()
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // Silent high-importance channel: Android Telecom plays the device ringtone by default
            // when IN_CALL_SERVICE_RINGING is false, preventing duplicate ringtones.
            val incomingChannel = NotificationChannel(
                CHANNEL_INCOMING_CALL,
                "Incoming Phone Calls",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Full-screen and heads-up alerts for incoming phone calls"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }

            val ongoingChannel = NotificationChannel(
                CHANNEL_ONGOING_CALL,
                "Ongoing Phone Call",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active phone call status and quick hang-up control"
                setSound(null, null)
                setShowBadge(false)
            }

            systemNotificationManager.createNotificationChannels(
                listOf(incomingChannel, ongoingChannel)
            )
        }
    }

    fun syncNotification(calls: List<TelecomCallUiModel>) {
        val activeCalls = calls.filter { !it.state.isTerminal }
        if (activeCalls.isEmpty()) {
            cancelAll()
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "POST_NOTIFICATIONS permission not granted; skipping CallStyle notification")
            return
        }

        val ringingCall = activeCalls.firstOrNull { it.state == TelecomCallState.RINGING }
        val targetCall = ringingCall ?: activeCalls.first()

        val callerPerson = Person.Builder()
            .setName(targetCall.primaryTitle().ifBlank { "Unknown Caller" })
            .setImportant(true)
            .build()

        val contentPendingIntent = PendingIntent.getActivity(
            context,
            REQ_CONTENT,
            InCallActivity.createLaunchIntent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (targetCall.state == TelecomCallState.RINGING) {
            buildIncomingCallBuilder(targetCall, callerPerson, contentPendingIntent, useCallStyle = true)
        } else {
            buildOngoingCallBuilder(targetCall, contentPendingIntent)
        }

        val notificationManager = NotificationManagerCompat.from(context)
        runCatching {
            notificationManager.notify(NOTIFICATION_ID_CALL, builder.build())
        }.onFailure { err ->
            if (targetCall.state == TelecomCallState.RINGING && err is IllegalArgumentException) {
                Log.w(TAG, "Retrying incoming notification without CallStyle: ${err.message}")
                val fallbackBuilder = buildIncomingCallBuilder(
                    targetCall,
                    callerPerson,
                    contentPendingIntent,
                    useCallStyle = false
                )
                runCatching {
                    notificationManager.notify(NOTIFICATION_ID_CALL, fallbackBuilder.build())
                }.onFailure { fallbackErr ->
                    Log.e(TAG, "Fallback notification failed: ${fallbackErr.message}", fallbackErr)
                }
            } else {
                Log.e(TAG, "Failed to post Telecom notification: ${err.message}", err)
            }
        }
    }

    private fun buildIncomingCallBuilder(
        targetCall: TelecomCallUiModel,
        callerPerson: Person,
        contentPendingIntent: PendingIntent,
        useCallStyle: Boolean
    ): NotificationCompat.Builder {
        val answerIntent = createActionPendingIntent(
            TelecomCallActionReceiver.ACTION_ANSWER_CALL,
            targetCall.callId,
            REQ_ANSWER
        )
        val rejectIntent = createActionPendingIntent(
            TelecomCallActionReceiver.ACTION_REJECT_CALL,
            targetCall.callId,
            REQ_REJECT
        )

        val isSpam = targetCall.spamRiskLevel != null && targetCall.spamRiskLevel >= ThreatLevel.MEDIUM
        val notifTitle = if (isSpam) {
            "Suspected Spam: ${targetCall.primaryTitle()}"
        } else {
            targetCall.primaryTitle()
        }
        val notifBody = if (isSpam) {
            targetCall.spamReason ?: targetCall.secondarySubtitle()
        } else {
            targetCall.secondarySubtitle()
        }

        return NotificationCompat.Builder(context, CHANNEL_INCOMING_CALL)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle(notifTitle)
            .setContentText(notifBody)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(contentPendingIntent)
            .setFullScreenIntent(contentPendingIntent, true)
            .apply {
                if (useCallStyle) {
                    setStyle(
                        NotificationCompat.CallStyle.forIncomingCall(
                            callerPerson,
                            rejectIntent,
                            answerIntent
                        )
                    )
                } else {
                    addAction(0, "Decline", rejectIntent)
                    addAction(0, "Accept", answerIntent)
                }
            }
    }

    private fun buildOngoingCallBuilder(
        targetCall: TelecomCallUiModel,
        contentPendingIntent: PendingIntent
    ): NotificationCompat.Builder {
        val hangUpIntent = createActionPendingIntent(
            TelecomCallActionReceiver.ACTION_HANG_UP_CALL,
            targetCall.callId,
            REQ_HANGUP
        )
        // Android 14+ restricts CallStyle notifications without a ForegroundService; use an ongoing
        // CATEGORY_CALL notification with chronometer + End Call action so updates never fail.
        return NotificationCompat.Builder(context, CHANNEL_ONGOING_CALL)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle(targetCall.primaryTitle())
            .setContentText("${targetCall.state.label} • Cellular SIM Call")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setUsesChronometer(targetCall.state == TelecomCallState.ACTIVE && targetCall.connectTimeMillis > 0L)
            .apply {
                if (targetCall.state == TelecomCallState.ACTIVE && targetCall.connectTimeMillis > 0L) {
                    setWhen(targetCall.connectTimeMillis)
                }
            }
            .setContentIntent(contentPendingIntent)
            .addAction(0, "End Call", hangUpIntent)
    }

    fun cancelAll() {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_CALL)
    }

    private fun createActionPendingIntent(action: String, callId: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, TelecomCallActionReceiver::class.java).apply {
            this.action = action
            putExtra(TelecomCallActionReceiver.EXTRA_CALL_ID, callId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        private const val TAG = "TelecomNotifManager"
        const val CHANNEL_INCOMING_CALL = "callrakshak_incoming_call"
        const val CHANNEL_ONGOING_CALL = "callrakshak_ongoing_call"
        const val NOTIFICATION_ID_CALL = 2101
        private const val REQ_CONTENT = 2102
        private const val REQ_ANSWER = 2103
        private const val REQ_REJECT = 2104
        private const val REQ_HANGUP = 2105
    }
}
