package com.scamshield.app.telecom

import android.telecom.Connection
import android.telecom.TelecomManager
import com.scamshield.app.data.local.DetectionDao
import com.scamshield.app.data.local.DetectionEntity
import com.scamshield.app.model.ScamType
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.ui.screens.matchLocalRiskForNumber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class CallerRiskVerdict(
    val riskLevel: ThreatLevel? = null,
    val reason: String? = null,
    val isVerifiedCallerId: Boolean = false
)

/**
 * Evaluates incoming cellular numbers strictly using supported on-device signals:
 * - Local Room spam/scam reports (never uploaded)
 * - Carrier STIR/SHAKEN verification status (Android 11+ Call.Details)
 * - India 140xx commercial telemarketer series & Restricted/Private Caller ID
 */
@Singleton
class IncomingCallerRiskEvaluator @Inject constructor(
    private val detectionDao: DetectionDao
) {

    suspend fun evaluateIncomingCall(
        rawNumber: String,
        verificationStatus: Int? = null,
        isSavedContact: Boolean = false,
        presentation: Int = TelecomManager.PRESENTATION_ALLOWED
    ): CallerRiskVerdict = withContext(Dispatchers.IO) {
        val detections = runCatching { detectionDao.getAll() }.getOrDefault(emptyList())
        evaluateFromRecords(
            rawNumber = rawNumber,
            detections = detections,
            verificationStatus = verificationStatus,
            isSavedContact = isSavedContact,
            presentation = presentation
        )
    }

    fun evaluateFromRecords(
        rawNumber: String,
        detections: List<DetectionEntity>,
        verificationStatus: Int? = null,
        isSavedContact: Boolean = false,
        presentation: Int = TelecomManager.PRESENTATION_ALLOWED
    ): CallerRiskVerdict {
        val verified = verificationStatus == Connection.VERIFICATION_STATUS_PASSED
        val localRisk = matchLocalRiskForNumber(rawNumber, detections)
        if (localRisk != null && localRisk >= ThreatLevel.MEDIUM) {
            return CallerRiskVerdict(
                riskLevel = localRisk,
                reason = "Previously flagged as Spam / Scam on this device.",
                isVerifiedCallerId = verified
            )
        }

        if (verificationStatus == Connection.VERIFICATION_STATUS_FAILED && !isSavedContact) {
            return CallerRiskVerdict(
                riskLevel = ThreatLevel.MEDIUM,
                reason = "Carrier Caller ID verification failed — possible spoofed number.",
                isVerifiedCallerId = false
            )
        }

        if (presentation == TelecomManager.PRESENTATION_RESTRICTED) {
            return CallerRiskVerdict(
                riskLevel = ThreatLevel.MEDIUM,
                reason = "Private / Restricted Caller ID — hidden phone number.",
                isVerifiedCallerId = false
            )
        }

        val trimmed = rawNumber.trim()
        val digits = trimmed.filter(Char::isDigit)
        val normalized10 = if (digits.startsWith("91") && digits.length >= 12) {
            digits.takeLast(10)
        } else {
            digits
        }
        // TRAI/RBI official 1600xx BFSI transactional caller IDs should not be marked as 140 spam.
        val isOfficialBfsi1600 = normalized10.startsWith("1600")
        if (!isSavedContact && !isOfficialBfsi1600 && normalized10.startsWith("140") && normalized10.length == 10) {
            return CallerRiskVerdict(
                riskLevel = ThreatLevel.MEDIUM,
                reason = "Commercial Telemarketer prefix (140 series).",
                isVerifiedCallerId = verified
            )
        }

        if (!isSavedContact && trimmed.startsWith("+") && !digits.startsWith("91") && digits.length >= 8) {
            return CallerRiskVerdict(
                riskLevel = ThreatLevel.MEDIUM,
                reason = "Unsaved international number — stay cautious if asked for OTP, KYC, or threats.",
                isVerifiedCallerId = verified
            )
        }

        return CallerRiskVerdict(
            riskLevel = null,
            reason = null,
            isVerifiedCallerId = verified
        )
    }

    suspend fun reportNumberAsSpam(
        phoneNumber: String,
        reason: String = "Reported by user as Spam / Scam caller"
    ) = withContext(Dispatchers.IO) {
        val clean = phoneNumber.trim()
        if (clean.filter(Char::isDigit).length < 7) return@withContext
        detectionDao.insert(
            DetectionEntity(
                phoneNumber = clean,
                timestamp = System.currentTimeMillis(),
                threatLevel = ThreatLevel.HIGH.name,
                scamType = ScamType.UNKNOWN.name,
                confidenceScore = 0.95f,
                transcript = "",
                llmAnalysis = reason,
                detectedPatterns = "User spam report",
                callDurationSeconds = 0,
                wasBlocked = false,
                userMarkedSafe = false
            )
        )
    }

    suspend fun markNumberSafe(phoneNumber: String) = withContext(Dispatchers.IO) {
        val targetDigits = phoneNumber.filter(Char::isDigit).takeLast(10)
        if (targetDigits.length < 7) return@withContext
        val all = detectionDao.getAll()
        for (entity in all) {
            val stored = entity.phoneNumber.orEmpty().filter(Char::isDigit).takeLast(10)
            if (stored.length >= 7 && stored == targetDigits && !entity.userMarkedSafe) {
                detectionDao.markAsSafe(entity.id)
            }
        }
    }
}
