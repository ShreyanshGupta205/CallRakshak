package com.scamshield.app.service

import android.Manifest
import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.telecom.TelecomManager
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.scamshield.app.MainActivity
import com.scamshield.app.R
import com.scamshield.app.ScamShieldApp
import com.scamshield.app.data.preferences.UserPreferencesRepository
import com.scamshield.app.detection.ScamDetectionEngine
import com.scamshield.app.detection.SpeechToTextProcessor
import com.scamshield.app.detection.ThreatAssessment
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.stt.SpeechRecognitionManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Foreground service for monitoring phone calls.
 *
 * Responsibilities:
 * - Maintain foreground state with visible notification
 * - Coordinate audio capture during active calls
 * - Pass audio chunks to STT processor
 * - Trigger alerts via OverlayManager and AlertNotificationManager
 * - Handle service lifecycle and cleanup
 *
 * Privacy:
 * - Shows clear "RECORDING" indicator as required
 * - No audio is stored permanently
 * - All processing happens on-device
 */
@AndroidEntryPoint
class CallMonitorService : Service() {

    @Inject
    lateinit var audioCaptureManager: AudioCaptureManager

    @Inject
    lateinit var callStateManager: CallStateManager

    @Inject
    lateinit var speechToTextProcessor: SpeechToTextProcessor

    @Inject
    lateinit var speechRecognitionManager: SpeechRecognitionManager

    @Inject
    lateinit var scamDetectionEngine: ScamDetectionEngine

    @Inject
    lateinit var userPreferencesRepository: UserPreferencesRepository

    @Inject
    lateinit var overlayManager: OverlayManager

    @Inject
    lateinit var alertNotificationManager: AlertNotificationManager

    @Inject
    lateinit var alertSoundManager: AlertSoundManager

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private var isMonitoring = false
    private var isSTTInitialized = false
    private var isDetectionInitialized = false
    private var callStartTime: Long = 0
    private var currentPhoneNumber: String? = null
    private var lastAssessment: ThreatAssessment? = null

    // Direct call state listener as fallback for broadcast receiver
    private var telephonyManager: TelephonyManager? = null
    private var telephonyCallback: TelephonyCallback? = null
    @Suppress("DEPRECATION")
    private var phoneStateListener: PhoneStateListener? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "CallMonitorService created")

        // Setup overlay callbacks
        overlayManager.onEndCallRequested = { endCurrentCall() }
        overlayManager.onDismissed = { onAlertDismissed() }
        overlayManager.onReportRequested = { assessment -> reportScam(assessment) }

        // Register direct call state listener as fallback
        registerCallStateListener()
    }

    /**
     * Register a direct call state listener as fallback for the broadcast receiver.
     * This ensures we detect call end even if the broadcast is missed.
     */
    private fun registerCallStateListener() {
        telephonyManager = getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Android 12+ use TelephonyCallback
            registerTelephonyCallback()
        } else {
            // Older Android use PhoneStateListener
            registerPhoneStateListener()
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun registerTelephonyCallback() {
        telephonyCallback = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
            override fun onCallStateChanged(state: Int) {
                handleCallStateChange(state)
            }
        }

        try {
            telephonyManager?.registerTelephonyCallback(
                mainExecutor,
                telephonyCallback!!
            )
            Log.i(TAG, "TelephonyCallback registered")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register TelephonyCallback", e)
        }
    }

    @Suppress("DEPRECATION")
    private fun registerPhoneStateListener() {
        phoneStateListener = object : PhoneStateListener() {
            override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                handleCallStateChange(state)
            }
        }

        try {
            telephonyManager?.listen(
                phoneStateListener,
                PhoneStateListener.LISTEN_CALL_STATE
            )
            Log.i(TAG, "PhoneStateListener registered")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register PhoneStateListener", e)
        }
    }

    private fun handleCallStateChange(state: Int) {
        Log.d(TAG, "Direct call state change: $state (monitoring: $isMonitoring)")

        when (state) {
            TelephonyManager.CALL_STATE_IDLE -> {
                if (isMonitoring) {
                    Log.i(TAG, "Call ended detected via direct listener - stopping monitoring")
                    stopMonitoring()
                }
            }
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                // Call active - monitoring should already be started by receiver
                Log.d(TAG, "Call active detected via direct listener")
            }
            TelephonyManager.CALL_STATE_RINGING -> {
                Log.d(TAG, "Incoming call detected via direct listener")
            }
        }
    }

    private fun unregisterCallStateListener() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            telephonyCallback?.let {
                try {
                    telephonyManager?.unregisterTelephonyCallback(it)
                } catch (e: Exception) {
                    Log.e(TAG, "Error unregistering TelephonyCallback", e)
                }
            }
            telephonyCallback = null
        } else {
            @Suppress("DEPRECATION")
            phoneStateListener?.let {
                try {
                    telephonyManager?.listen(it, PhoneStateListener.LISTEN_NONE)
                } catch (e: Exception) {
                    Log.e(TAG, "Error unregistering PhoneStateListener", e)
                }
            }
            phoneStateListener = null
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.i(TAG, "CallMonitorService onStartCommand: ${intent?.action}")

        when (intent?.action) {
            ACTION_START_SERVICE -> {
                startForegroundService()
            }
            ACTION_STOP_SERVICE -> {
                stopMonitoring()
                stopSelf()
            }
            ACTION_START_MONITORING -> {
                val phoneNumber = intent.getStringExtra(EXTRA_PHONE_NUMBER)
                startMonitoring(phoneNumber)
            }
            ACTION_STOP_MONITORING -> {
                stopMonitoring()
            }
            AlertNotificationManager.ACTION_END_CALL_FROM_NOTIFICATION -> {
                endCurrentCall()
            }
            else -> {
                // Default behavior - start foreground
                startForegroundService()
            }
        }

        return START_STICKY
    }

    override fun onDestroy() {
        Log.i(TAG, "CallMonitorService destroyed")
        stopMonitoring()
        unregisterCallStateListener()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundService() {
        Log.i(TAG, "Starting foreground service")

        val hasMicPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMicPermission) {
            Log.w(TAG, "RECORD_AUDIO not granted; cannot start microphone foreground service")
            stopSelf()
            return
        }

        val notification = createNotification(
            title = "CallRakshak Active",
            message = "Protecting your calls",
            isRecording = false
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (se: SecurityException) {
            Log.w(TAG, "Microphone foreground service blocked by OS policy: ${se.message}")
            stopSelf()
        } catch (e: Exception) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && e is ForegroundServiceStartNotAllowedException) {
                Log.w(TAG, "Foreground service start not allowed from background: ${e.message}")
            } else {
                Log.e(TAG, "Failed to start foreground service: ${e.message}", e)
            }
            stopSelf()
        }
    }

    private fun startMonitoring(phoneNumber: String?) {
        serviceScope.launch {
            // Check if we should skip monitoring for trusted contacts
            val prefs = userPreferencesRepository.userPreferences.first()

            if (callStateManager.shouldSkipMonitoring(skipTrustedContacts = true)) {
                val contactName = callStateManager.getContactName(phoneNumber)
                Log.i(TAG, "Skipping monitoring for trusted contact: $contactName")
                updateNotification(
                    title = "Call with ${contactName ?: "Contact"}",
                    message = "Trusted caller - not monitoring",
                    isRecording = false
                )
                return@launch
            }

            if (!prefs.isProtectionEnabled) {
                Log.i(TAG, "Protection disabled by user")
                return@launch
            }

            Log.i(TAG, "Starting call monitoring")
            isMonitoring = true
            callStartTime = System.currentTimeMillis()
            currentPhoneNumber = phoneNumber

            // Update notification to show recording state
            updateNotification(
                title = "Monitoring Call",
                message = "Listening for scam patterns...",
                isRecording = true
            )

            // Initialize STT if needed
            if (!isSTTInitialized) {
                isSTTInitialized = speechRecognitionManager.initialize()
                if (!isSTTInitialized) {
                    Log.w(TAG, "STT initialization failed, will use pattern matching only")
                }
            }

            // Initialize detection engine if needed
            if (!isDetectionInitialized) {
                isDetectionInitialized = scamDetectionEngine.initialize()
                if (!isDetectionInitialized) {
                    Log.w(TAG, "Detection engine initialization failed")
                }
            }

            // Start audio capture
            val started = audioCaptureManager.startCapture()
            if (!started) {
                Log.e(TAG, "Failed to start audio capture")
                isMonitoring = false
                return@launch
            }

            // Start speech recognition and connect to detection engine
            if (isSTTInitialized) {
                speechRecognitionManager.startRecognition { context ->
                    // ConversationContext received every 5 seconds
                    Log.d(TAG, "Context received: ${context.totalUtterances} utterances")

                    // Analyze for scam patterns
                    if (isDetectionInitialized) {
                        serviceScope.launch {
                            val assessment = scamDetectionEngine.analyze(context)
                            handleThreatAssessment(assessment)
                        }
                    }
                }
            }

            // Collect threat assessments
            launch {
                scamDetectionEngine.assessments.collect { assessment ->
                    handleThreatAssessment(assessment)
                }
            }

            // Collect audio chunks and process
            launch {
                audioCaptureManager.audioChunks.collect { chunk ->
                    if (isMonitoring) {
                        processAudioChunk(chunk)
                    }
                }
            }
        }
    }

    private fun handleThreatAssessment(assessment: ThreatAssessment) {
        Log.d(TAG, "Threat assessment: ${assessment.level} (${assessment.score})")
        lastAssessment = assessment

        when (assessment.level) {
            ThreatLevel.CRITICAL -> {
                // Full-screen overlay alert
                if (overlayManager.hasOverlayPermission()) {
                    overlayManager.showAlert(assessment)
                } else {
                    // Fallback to notification
                    alertNotificationManager.showNotification(assessment)
                }

                // Update notification
                updateNotification(
                    title = "DANGER: Possible Scam!",
                    message = assessment.simpleMessage,
                    isRecording = true
                )
            }
            ThreatLevel.HIGH -> {
                // Banner overlay or notification
                if (overlayManager.hasOverlayPermission()) {
                    overlayManager.showAlert(assessment)
                } else {
                    alertNotificationManager.showNotification(assessment)
                }

                updateNotification(
                    title = "WARNING: Suspicious Call",
                    message = assessment.simpleMessage,
                    isRecording = true
                )
            }
            ThreatLevel.MEDIUM -> {
                // Notification only
                alertNotificationManager.showNotification(assessment)

                updateNotification(
                    title = "Be Careful",
                    message = assessment.simpleMessage,
                    isRecording = true
                )
            }
            else -> {
                // Continue normal monitoring
            }
        }
    }

    private fun endCurrentCall() {
        Log.i(TAG, "Ending current call from alert")

        try {
            val telecomManager = getSystemService(Context.TELECOM_SERVICE) as TelecomManager

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                telecomManager.endCall()
            }

            // Hide alerts
            overlayManager.hideAlert()
            alertNotificationManager.cancelAllNotifications()
            alertSoundManager.stopAlerts()

            // Stop monitoring
            stopMonitoring()

            // Show post-call summary
            showPostCallSummary()

        } catch (e: Exception) {
            Log.e(TAG, "Failed to end call", e)
        }
    }

    private fun onAlertDismissed() {
        Log.i(TAG, "Alert dismissed by user")
        // Continue monitoring at elevated frequency
    }

    private fun reportScam(assessment: ThreatAssessment) {
        Log.i(TAG, "User requested to report scam")
        // Open FTC complaint form in browser
        // The browser handles the network - our app doesn't need INTERNET permission
        try {
            val ftcUrl = "https://reportfraud.ftc.gov/"
            val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(ftcUrl)).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to open FTC report URL", e)
        }
    }

    private fun showPostCallSummary() {
        lastAssessment?.let { assessment ->
            val callDuration = ((System.currentTimeMillis() - callStartTime) / 1000).toInt()

            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_SHOW_SUMMARY, true)
                putExtra(EXTRA_CALL_DURATION, callDuration)
                putExtra(EXTRA_PHONE_NUMBER, currentPhoneNumber)
                // Assessment will be retrieved from the ViewModel
            }

            startActivity(intent)
        }
    }

    private fun stopMonitoring() {
        Log.i(TAG, "Stopping call monitoring")
        isMonitoring = false

        // Stop speech recognition
        if (isSTTInitialized) {
            speechRecognitionManager.stopRecognition()
        }

        // Reset detection engine state
        scamDetectionEngine.reset()

        // Stop audio capture (also clears buffer - zero retention)
        audioCaptureManager.stopCapture()

        // Hide any active alerts
        overlayManager.hideAlert()
        alertNotificationManager.cancelAllNotifications()
        alertSoundManager.stopAlerts()

        // Update notification
        updateNotification(
            title = "CallRakshak Active",
            message = "Protecting your calls",
            isRecording = false
        )

        // Reset call state
        callStateManager.reset()
        lastAssessment = null
    }

    private suspend fun processAudioChunk(audioData: ByteArray) {
        // Pass to speech-to-text processor for VAD and speaker identification
        try {
            speechRecognitionManager.processAudioChunk(audioData)
        } catch (e: Exception) {
            Log.e(TAG, "Error processing audio chunk", e)
        }
    }

    private fun createNotification(
        title: String,
        message: String,
        isRecording: Boolean
    ): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, CallMonitorService::class.java).apply {
                action = ACTION_STOP_SERVICE
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(this, ScamShieldApp.CHANNEL_SERVICE)
            .setContentTitle(title)
            .setContentText(message)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)

        if (isRecording) {
            // Show recording indicator
            builder.setSubText("RECORDING")
                .setColorized(true)
                .setColor(0xFFFF5722.toInt()) // Orange to indicate recording
        }

        // Add stop action for user control
        builder.addAction(
            android.R.drawable.ic_menu_close_clear_cancel,
            "Stop Protection",
            stopIntent
        )

        return builder.build()
    }

    private fun updateNotification(title: String, message: String, isRecording: Boolean) {
        val notification = createNotification(title, message, isRecording)
        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        private const val TAG = "CallMonitorService"
        private const val NOTIFICATION_ID = 1001

        const val ACTION_START_SERVICE = "com.scamshield.action.START_SERVICE"
        const val ACTION_STOP_SERVICE = "com.scamshield.action.STOP_SERVICE"
        const val ACTION_START_MONITORING = "com.scamshield.action.START_MONITORING"
        const val ACTION_STOP_MONITORING = "com.scamshield.action.STOP_MONITORING"

        const val EXTRA_PHONE_NUMBER = "extra_phone_number"
        const val EXTRA_SHOW_SUMMARY = "extra_show_summary"
        const val EXTRA_CALL_DURATION = "extra_call_duration"

        /**
         * Start the service in foreground mode.
         */
        fun start(context: Context) {
            val intent = Intent(context, CallMonitorService::class.java).apply {
                action = ACTION_START_SERVICE
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        /**
         * Stop the service.
         */
        fun stop(context: Context) {
            val intent = Intent(context, CallMonitorService::class.java).apply {
                action = ACTION_STOP_SERVICE
            }
            context.startService(intent)
        }

        /**
         * Start monitoring for a specific call.
         */
        fun startMonitoring(context: Context, phoneNumber: String?) {
            val intent = Intent(context, CallMonitorService::class.java).apply {
                action = ACTION_START_MONITORING
                putExtra(EXTRA_PHONE_NUMBER, phoneNumber)
            }
            context.startService(intent)
        }

        /**
         * Stop monitoring the current call.
         */
        fun stopMonitoring(context: Context) {
            val intent = Intent(context, CallMonitorService::class.java).apply {
                action = ACTION_STOP_MONITORING
            }
            context.startService(intent)
        }
    }
}
