package com.scamshield.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.scamshield.app.audio.SpeakerIdentity
import com.scamshield.app.calling.CallConnectionState
import com.scamshield.app.calling.CallSessionState
import com.scamshield.app.data.preferences.UserPreferencesRepository
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.permission.PermissionManager
import com.scamshield.app.service.CallMonitorService
import com.scamshield.app.speech.SpeechEngineStatus
import com.scamshield.app.ui.screens.ActiveCallScreen
import com.scamshield.app.ui.screens.AudioDiagnosticsScreen
import com.scamshield.app.ui.screens.CallTranscriptLine
import com.scamshield.app.ui.screens.DashboardScreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.scamshield.app.ui.screens.DemoModeScreen
import com.scamshield.app.ui.screens.DetectionDetailScreen
import com.scamshield.app.ui.screens.HistoryScreen
import com.scamshield.app.ui.screens.OnboardingScreen
import com.scamshield.app.ui.screens.PrivacyDashboardScreen
import com.scamshield.app.ui.screens.ScamAlertScreen
import com.scamshield.app.ui.screens.ScamAlertUiModel
import com.scamshield.app.ui.screens.SettingsScreen
import com.scamshield.app.ui.screens.StartCallParams
import com.scamshield.app.ui.screens.StartCallScreen
import com.scamshield.app.ui.theme.CallRakshakTheme
import com.scamshield.app.ui.viewmodel.CallViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Main activity for CallRakshak.
 * Entry point for the app, sets up navigation and theme.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var permissionManager: PermissionManager

    @Inject
    lateinit var userPreferencesRepository: UserPreferencesRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            CallRakshakTheme {
                ScamShieldApp(
                    permissionManager = permissionManager,
                    userPreferencesRepository = userPreferencesRepository,
                    onStartProtection = { startProtectionService() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        permissionManager.refreshPermissionState()
    }

    private fun startProtectionService() {
        if (permissionManager.canAppFunction()) {
            CallMonitorService.start(this)
        }
    }
}

/**
 * Main app composable with CallRakshak navigation, onboarding, and LiveKit CallViewModel.
 */
@Composable
fun ScamShieldApp(
    permissionManager: PermissionManager,
    userPreferencesRepository: UserPreferencesRepository,
    onStartProtection: () -> Unit
) {
    var showOnboarding by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(Unit) {
        val prefs = userPreferencesRepository.userPreferences.first()
        showOnboarding = !prefs.hasCompletedOnboarding || !permissionManager.hasAllRequiredPermissions()
    }

    if (showOnboarding == null) return

    val startDestination = if (showOnboarding == true) Screen.Onboarding.route else Screen.Dashboard.route
    val callViewModel: CallViewModel = hiltViewModel()
    val callSession by callViewModel.sessionState.collectAsState()
    val liveSegments by callViewModel.liveTranscripts.collectAsState()
    val speechStatus by callViewModel.speechStatus.collectAsState()
    val latestRisk by callViewModel.latestRiskAssessment.collectAsState()
    val liveAlert by callViewModel.activeAlert.collectAsState()
    var lastCallParams by remember { mutableStateOf<StartCallParams?>(null) }

    val transcriptLines = remember(liveSegments) {
        val fmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        liveSegments.map { seg ->
            val prefix = if (seg.isPartial) "[partial] " else ""
            CallTranscriptLine(
                speaker = if (seg.speaker == SpeakerIdentity.REMOTE_CALLER) "CALLER" else "USER",
                text = "$prefix${seg.text}",
                timestampLabel = "${fmt.format(Date(seg.audioTimestampMs))} (${seg.inferenceLatencyMs}ms)",
                isCaller = seg.speaker == SpeakerIdentity.REMOTE_CALLER
            )
        }
    }

    CallRakshakNavHost(
        startDestination = startDestination,
        permissionManager = permissionManager,
        userPreferencesRepository = userPreferencesRepository,
        callSessionState = callSession,
        transcriptLines = transcriptLines,
        speechStatus = speechStatus,
        currentThreatLevel = latestRisk?.threatLevel ?: ThreatLevel.SAFE,
        liveAlert = liveAlert,
        onCompleteOnboarding = { onStartProtection() },
        onJoinCall = { params ->
            lastCallParams = params
            callViewModel.joinCall(
                serverUrl = params.serverUrl,
                tokenServerUrl = params.tokenServerUrl,
                roomName = params.roomId,
                participantName = params.participantName,
                manualToken = params.manualToken,
                e2eePassphrase = params.e2eePassphrase
            )
        },
        onToggleMute = { callViewModel.toggleMute() },
        onToggleSpeaker = { callViewModel.toggleSpeakerphone() },
        onRetryConnect = {
            lastCallParams?.let { params ->
                callViewModel.joinCall(
                    serverUrl = params.serverUrl,
                    tokenServerUrl = params.tokenServerUrl,
                    roomName = params.roomId,
                    participantName = params.participantName,
                    manualToken = params.manualToken,
                    e2eePassphrase = params.e2eePassphrase
                )
            }
        },
        onDismissAlert = { callViewModel.dismissAlert() },
        onMarkAlertSafe = { callViewModel.markCallSafe() },
        onEndCall = { callViewModel.endCall() }
    )
}

/**
 * Extracted NavHost for CallRakshak navigation and Compose UI testing.
 */
@Composable
fun CallRakshakNavHost(
    startDestination: String = Screen.Dashboard.route,
    permissionManager: PermissionManager? = null,
    userPreferencesRepository: UserPreferencesRepository? = null,
    callSessionState: CallSessionState? = null,
    transcriptLines: List<CallTranscriptLine> = emptyList(),
    speechStatus: SpeechEngineStatus = SpeechEngineStatus(),
    currentThreatLevel: ThreatLevel = ThreatLevel.SAFE,
    liveAlert: ScamAlertUiModel? = null,
    onCompleteOnboarding: () -> Unit = {},
    onJoinCall: (StartCallParams) -> Unit = {},
    onToggleMute: (() -> Unit)? = null,
    onToggleSpeaker: (() -> Unit)? = null,
    onRetryConnect: () -> Unit = {},
    onDismissAlert: () -> Unit = {},
    onMarkAlertSafe: () -> Unit = {},
    onEndCall: () -> Unit = {}
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    var activeAlert by remember { mutableStateOf(ScamAlertUiModel()) }
    var localPreviewSession by remember {
        mutableStateOf(
            CallSessionState(
                roomName = "preview",
                participantName = "User",
                connectionState = CallConnectionState.CONNECTED,
                statusDetail = "Connected"
            )
        )
    }

    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Onboarding.route) {
                if (permissionManager != null && userPreferencesRepository != null) {
                    OnboardingScreen(
                        permissionManager = permissionManager,
                        onComplete = {
                            scope.launch {
                                userPreferencesRepository.setOnboardingCompleted(true)
                                onCompleteOnboarding()
                                navController.navigate(Screen.Dashboard.route) {
                                    popUpTo(Screen.Onboarding.route) { inclusive = true }
                                }
                            }
                        }
                    )
                }
            }

            composable(Screen.Dashboard.route) {
                DashboardScreen(
                    onNavigateToStartCall = {
                        navController.navigate(Screen.StartCall.route)
                    },
                    onNavigateToDemoMode = {
                        navController.navigate(Screen.DemoMode.route)
                    },
                    onNavigateToScamAlert = {
                        activeAlert = ScamAlertUiModel()
                        navController.navigate(Screen.ScamAlert.route)
                    },
                    onNavigateToSettings = {
                        navController.navigate(Screen.Settings.route)
                    },
                    onNavigateToHistory = {
                        navController.navigate(Screen.History.route)
                    },
                    onNavigateToPrivacy = {
                        navController.navigate(Screen.Privacy.route)
                    }
                )
            }

            composable(Screen.StartCall.route) {
                StartCallScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onStartCall = { params ->
                        localPreviewSession = localPreviewSession.copy(
                            roomName = params.roomId,
                            participantName = params.participantName,
                            isMuted = false,
                            isSpeakerOn = false,
                            connectionState = CallConnectionState.CONNECTED,
                            statusDetail = "Connected to ${params.roomId}"
                        )
                        onJoinCall(params)
                        navController.navigate(
                            Screen.ActiveCall.createRoute(params.roomId, params.participantName)
                        )
                    }
                )
            }

            composable(
                route = Screen.ActiveCall.route,
                arguments = listOf(
                    navArgument("roomId") { type = NavType.StringType },
                    navArgument("participantName") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                val roomId = backStackEntry.arguments?.getString("roomId") ?: "rakshak-room"
                val participantName = backStackEntry.arguments?.getString("participantName") ?: "User"
                val effectiveSession = callSessionState ?: localPreviewSession

                ActiveCallScreen(
                    roomId = roomId,
                    participantName = participantName,
                    sessionState = effectiveSession,
                    transcriptLines = transcriptLines,
                    speechStatus = speechStatus,
                    currentThreatLevel = currentThreatLevel,
                    liveAlertBanner = liveAlert,
                    onToggleMute = {
                        if (onToggleMute != null) {
                            onToggleMute()
                        } else {
                            localPreviewSession = localPreviewSession.copy(
                                isMuted = !localPreviewSession.isMuted
                            )
                        }
                    },
                    onToggleSpeaker = {
                        if (onToggleSpeaker != null) {
                            onToggleSpeaker()
                        } else {
                            localPreviewSession = localPreviewSession.copy(
                                isSpeakerOn = !localPreviewSession.isSpeakerOn
                            )
                        }
                    },
                    onRetryConnect = onRetryConnect,
                    onOpenDiagnostics = {
                        navController.navigate(Screen.AudioDiagnostics.route)
                    },
                    onEndCall = {
                        onEndCall()
                        navController.popBackStack(Screen.Dashboard.route, inclusive = false)
                    },
                    onInspectAlert = {
                        activeAlert = liveAlert ?: ScamAlertUiModel(isDemoPreview = true)
                        navController.navigate(Screen.ScamAlert.route)
                    }
                )
            }

            composable(Screen.ScamAlert.route) {
                ScamAlertScreen(
                    alert = liveAlert ?: activeAlert,
                    onEndCall = {
                        onEndCall()
                        navController.popBackStack(Screen.Dashboard.route, inclusive = false)
                    },
                    onMarkSafe = {
                        onMarkAlertSafe()
                        navController.popBackStack()
                    },
                    onDismiss = {
                        onDismissAlert()
                        navController.popBackStack()
                    }
                )
            }

            composable(Screen.DemoMode.route) {
                DemoModeScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onOpenAlertPreview = { alertModel ->
                        activeAlert = alertModel
                        navController.navigate(Screen.ScamAlert.route)
                    }
                )
            }

            composable(Screen.Settings.route) {
                SettingsScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(Screen.History.route) {
                HistoryScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onDetectionClick = { detectionId ->
                        navController.navigate(Screen.DetectionDetail.createRoute(detectionId))
                    }
                )
            }

            composable(
                route = Screen.DetectionDetail.route,
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType }
                )
            ) { backStackEntry ->
                val detectionId = backStackEntry.arguments?.getLong("id") ?: 0L
                DetectionDetailScreen(
                    detectionId = detectionId,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(Screen.Privacy.route) {
                PrivacyDashboardScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(Screen.AudioDiagnostics.route) {
                AudioDiagnosticsScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }
}

/**
 * Navigation destinations for CallRakshak.
 */
sealed class Screen(val route: String) {
    data object Onboarding : Screen("onboarding")
    data object Dashboard : Screen("dashboard")
    data object StartCall : Screen("start_call")
    data object ActiveCall : Screen("active_call/{roomId}/{participantName}") {
        fun createRoute(roomId: String, participantName: String): String =
            "active_call/${Uri.encode(roomId)}/${Uri.encode(participantName)}"
    }
    data object ScamAlert : Screen("scam_alert")
    data object DemoMode : Screen("demo_mode")
    data object Settings : Screen("settings")
    data object History : Screen("history")
    data object Privacy : Screen("privacy")
    data object AudioDiagnostics : Screen("audio_diagnostics")
    data object DetectionDetail : Screen("detection/{id}") {
        fun createRoute(id: Long) = "detection/$id"
    }
}
