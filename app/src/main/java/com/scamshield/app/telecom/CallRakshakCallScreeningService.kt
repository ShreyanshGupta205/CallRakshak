package com.scamshield.app.telecom

import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService
import android.telecom.TelecomManager
import android.util.Log
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.service.AlertNotificationManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Android Telecom CallScreeningService that evaluates incoming SIM calls locally
 * against stored Room spam/scam flags, STIR/SHAKEN status, and telemarketer heuristics,
 * posting an immediate local notification when a risky caller rings.
 */
@AndroidEntryPoint
class CallRakshakCallScreeningService : CallScreeningService() {

    @Inject
    lateinit var callerLookupHelper: CallerLookupHelper

    @Inject
    lateinit var callerRiskEvaluator: IncomingCallerRiskEvaluator

    @Inject
    lateinit var alertNotificationManager: AlertNotificationManager

    private val screeningScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onScreenCall(callDetails: Call.Details) {
        val number = callDetails.handle?.schemeSpecificPart.orEmpty()
        val presentation = callDetails.handlePresentation
        val verificationStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            callDetails.callerNumberVerificationStatus
        } else {
            null
        }

        val isIncoming = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            callDetails.callDirection == Call.Details.DIRECTION_INCOMING
        } else {
            true
        }

        if (!isIncoming) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        screeningScope.launch {
            val contact = callerLookupHelper.lookupByNumber(number)
            val verdict = callerRiskEvaluator.evaluateIncomingCall(
                rawNumber = number,
                verificationStatus = verificationStatus,
                isSavedContact = contact.isSavedContact,
                presentation = presentation
            )

            val level = verdict.riskLevel
            if (level != null && level >= ThreatLevel.MEDIUM) {
                val label = contact.displayName
                    ?: number.ifBlank { TelecomCallMapper.presentationLabel(presentation, "") }
                Log.w(TAG, "Screened incoming caller as $level: ${verdict.reason}")
                alertNotificationManager.showSpamCallerNotification(
                    callerLabel = label,
                    reason = verdict.reason ?: "Suspicious caller indicators detected",
                    level = level
                )
            }
            respondToCall(callDetails, CallResponse.Builder().build())
        }
    }

    override fun onDestroy() {
        screeningScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "CallRakshakScreening"
    }
}
