package com.scamshield.app.privacy

import android.content.Context
import com.scamshield.app.audio.DualAudioPipeline
import com.scamshield.app.speech.DualSpeechRecognitionCoordinator
import dagger.hilt.android.qualifiers.ApplicationContext
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton

data class NetworkTrafficAudit(
    val signallingExplanation: String,
    val mediaExplanation: String,
    val turnRelayExplanation: String,
    val aiProcessingExplanation: String,
    val localStorageExplanation: String,
    val e2eeActive: Boolean,
    val hasCloudAiEndpoints: Boolean = false
)

data class SecurityAuditResult(
    val complianceReport: PrivacyComplianceReport,
    val localAudioQueueSize: Int,
    val remoteAudioQueueSize: Int,
    val bufferedTranscriptCount: Int,
    val trafficAudit: NetworkTrafficAudit
)

/**
 * Verifies CallRakshak's privacy invariants and documents exact network boundaries
 * without overclaiming end-to-end anonymity where SFU/TURN signalling metadata exists.
 */
@Singleton
class PrivacySecurityAuditor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dataLifecycleManager: DataLifecycleManager,
    private val dualAudioPipeline: DualAudioPipeline,
    private val speechCoordinator: DualSpeechRecognitionCoordinator
) {
    fun runAudit(isE2eeEnabled: Boolean = false): SecurityAuditResult {
        val compliance = dataLifecycleManager.verifyPrivacyCompliance()
        val traffic = NetworkTrafficAudit(
            signallingExplanation = "LiveKit WebSocket signalling (wss:// in production, ws:// only for local LAN/emulator dev) + local token endpoint. Room & participant names are visible to the LiveKit server.",
            mediaExplanation = if (isE2eeEnabled) {
                "WebRTC DTLS-SRTP + client-side LiveKit E2EE (GCM): SFU & TURN cannot decode audio frames."
            } else {
                "WebRTC DTLS-SRTP encrypted in transit to the LiveKit SFU (enable E2EE passphrase for client-side frame encryption)."
            },
            turnRelayExplanation = "If direct P2P/UDP is blocked, TURN relays encrypted SRTP packets and observes IP/port routing metadata.",
            aiProcessingExplanation = "100% on-device: Silero VAD, sherpa-onnx Whisper Tiny INT8, HinglishNormalizer, and CallRakshakRiskEngine make zero network calls.",
            localStorageExplanation = "Room database stores only alert metadata (timestamp, risk level, scam category, indicator labels). Raw audio & transcripts are never written to disk.",
            e2eeActive = isE2eeEnabled,
            hasCloudAiEndpoints = false
        )
        return SecurityAuditResult(
            complianceReport = compliance,
            localAudioQueueSize = dualAudioPipeline.localQueue.size(),
            remoteAudioQueueSize = dualAudioPipeline.remoteQueue.size(),
            bufferedTranscriptCount = speechCoordinator.conversationWindow.getUtteranceCount(),
            trafficAudit = traffic
        )
    }

    fun wipeVolatileBuffersAndLogs(onCleared: () -> Unit = {}) {
        dualAudioPipeline.reset()
        speechCoordinator.stopAndClear()
        onCleared()
    }

    companion object {
        fun isSecureTransportOrLocalDev(urlString: String): Boolean {
            val uri = runCatching { URI(urlString.trim()) }.getOrNull() ?: return false
            val scheme = uri.scheme?.lowercase() ?: return false
            val host = uri.host?.lowercase() ?: return false
            if (scheme == "https" || scheme == "wss") return true
            if (scheme == "http" || scheme == "ws") {
                return host == "localhost" ||
                    host == "127.0.0.1" ||
                    host == "10.0.2.2" ||
                    host.startsWith("192.168.") ||
                    host.startsWith("10.")
            }
            return false
        }
    }
}
