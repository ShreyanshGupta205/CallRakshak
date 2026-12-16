package com.scamshield.app.telecom

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.scamshield.app.ui.incall.InCallActivity
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Handles CallStyle notification action buttons (Answer, Decline, Hang Up)
 * directly against Android Telecom Call instances stored in TelecomCallRepository.
 */
@AndroidEntryPoint
class TelecomCallActionReceiver : BroadcastReceiver() {

    @Inject
    lateinit var telecomCallRepository: TelecomCallRepository

    @Inject
    lateinit var telecomNotificationManager: TelecomNotificationManager

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val callId = intent.getStringExtra(EXTRA_CALL_ID)
        Log.i(TAG, "Received notification call action=$action callId=$callId")

        when (action) {
            ACTION_ANSWER_CALL -> {
                val answered = if (!callId.isNullOrBlank()) {
                    telecomCallRepository.answerCall(callId)
                } else {
                    telecomCallRepository.answerPrimaryRingingCall()
                }
                if (answered) {
                    context.startActivity(InCallActivity.createLaunchIntent(context))
                }
            }

            ACTION_REJECT_CALL -> {
                if (!callId.isNullOrBlank()) {
                    telecomCallRepository.rejectCall(callId)
                } else {
                    telecomCallRepository.rejectPrimaryRingingCall()
                }
            }

            ACTION_HANG_UP_CALL -> {
                if (!callId.isNullOrBlank()) {
                    telecomCallRepository.disconnectCall(callId)
                } else {
                    telecomCallRepository.disconnectPrimaryCall()
                }
            }
        }

        telecomNotificationManager.syncNotification(telecomCallRepository.calls.value)
    }

    companion object {
        private const val TAG = "TelecomCallAction"
        const val ACTION_ANSWER_CALL = "com.callrakshak.app.action.ANSWER_TELECOM_CALL"
        const val ACTION_REJECT_CALL = "com.callrakshak.app.action.REJECT_TELECOM_CALL"
        const val ACTION_HANG_UP_CALL = "com.callrakshak.app.action.HANG_UP_TELECOM_CALL"
        const val EXTRA_CALL_ID = "extra_telecom_call_id"
    }
}
