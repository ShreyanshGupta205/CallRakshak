package com.scamshield.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.scamshield.app.audio.SpeakerIdentity
import com.scamshield.app.calling.CallSessionState
import com.scamshield.app.data.local.DetectionEntity
import com.scamshield.app.data.local.MessageScanEntity
import com.scamshield.app.data.preferences.SensitivityLevel
import com.scamshield.app.data.preferences.UserPreferencesData
import com.scamshield.app.data.preferences.UserPreferencesRepository
import com.scamshield.app.detection.CallRakshakRiskEngine
import com.scamshield.app.language.HinglishNormalizer
import com.scamshield.app.messages.MessageScanResult
import com.scamshield.app.messages.ShareMessageIntentParser
import com.scamshield.app.messages.SmsScamAnalyzer
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.permission.PermissionManager
import com.scamshield.app.privacy.StoredDataSummary
import com.scamshield.app.service.CallMonitorService
import com.scamshield.app.speech.SpeechEngineStatus
import com.scamshield.app.telecom.CallHistoryEntry
import com.scamshield.app.telecom.DefaultDialerRoleManager
import com.scamshield.app.telecom.DefaultDialerRoleState
import com.scamshield.app.telecom.DeviceContact
import com.scamshield.app.telecom.DialIntentParser
import com.scamshield.app.telecom.OutgoingCallResult
import com.scamshield.app.telecom.ParsedDialIntent
import com.scamshield.app.telecom.SimPhoneAccountOption
import com.scamshield.app.ui.screens.ActiveCallScreen
import com.scamshield.app.ui.screens.AudioDiagnosticsScreen
import com.scamshield.app.ui.screens.CallHistoryScreen
import com.scamshield.app.ui.screens.CallTranscriptLine
import com.scamshield.app.ui.screens.ContactsScreen
import com.scamshield.app.ui.screens.DashboardScreen
import com.scamshield.app.ui.screens.DemoModeScreen
import com.scamshield.app.ui.screens.DetectionDetailScreen
import com.scamshield.app.ui.screens.DialerScreen
import com.scamshield.app.ui.screens.HistoryScreen
import com.scamshield.app.ui.screens.MessagesHubScreen
import com.scamshield.app.ui.screens.OnboardingScreen
import com.scamshield.app.ui.screens.PrivacyDashboardScreen
import com.scamshield.app.ui.screens.ProtectionHubScreen
import com.scamshield.app.ui.screens.ScamAlertScreen
import com.scamshield.app.ui.screens.ScamAlertUiModel
import com.scamshield.app.ui.screens.SettingsScreen
import com.scamshield.app.ui.screens.StartCallParams
import com.scamshield.app.ui.screens.StartCallScreen
import com.scamshield.app.ui.screens.ViewAllDataScreen
import com.scamshield.app.ui.theme.CallRakshakTheme
import com.scamshield.app.ui.theme.ThemePreference
import com.scamshield.app.ui.viewmodel.CallViewModel
import com.scamshield.app.ui.viewmodel.DashboardViewModel
import com.scamshield.app.ui.viewmodel.MessagesViewModel
import com.scamshield.app.ui.viewmodel.PrivacyViewModel
import com.scamshield.app.ui.viewmodel.SettingsViewModel
import com.scamshield.app.ui.viewmodel.TelecomPhoneViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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

    @Inject
    lateinit var defaultDialerRoleManager: DefaultDialerRoleManager

    private var dialEventSeq = 0L
    private var latestDialIntentEvent by mutableStateOf<DialIntentEvent?>(null)
    private var shareEventSeq = 0L
    private var latestSharedTextEvent by mutableStateOf<SharedTextEvent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            ScamShieldApp(
                permissionManager = permissionManager,
                userPreferencesRepository = userPreferencesRepository,
                latestDialIntentEvent = latestDialIntentEvent,
                latestSharedTextEvent = latestSharedTextEvent,
                onStartProtection = { startProtectionService() }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        permissionManager.refreshPermissionState()
        defaultDialerRoleManager.refreshStatus()
    }

    private fun handleIncomingIntent(incomingIntent: Intent?) {
        val parsed = DialIntentParser.parse(incomingIntent)
        Log.i("CallRakshakDial", "handleIncomingIntent action=${incomingIntent?.action} parsed=$parsed")
        if (parsed.isDialIntent) {
            dialEventSeq += 1L
            latestDialIntentEvent = DialIntentEvent(id = dialEventSeq, parsed = parsed)
        }
        val shared = ShareMessageIntentParser.parse(incomingIntent)
        if (shared.isShareIntent) {
            shareEventSeq += 1L
            latestSharedTextEvent = SharedTextEvent(id = shareEventSeq, text = shared.text)
        }
    }

    private fun startProtectionService() {
        if (permissionManager.canAppFunction()) {
            CallMonitorService.start(this)
        }
    }
}

data class DialIntentEvent(
    val id: Long,
    val parsed: ParsedDialIntent
)

data class SharedTextEvent(
    val id: Long,
    val text: String
)

/**
 * Main app composable with CallRakshak navigation, onboarding, and LiveKit CallViewModel.
 */
@Composable
fun ScamShieldApp(
    permissionManager: PermissionManager,
    userPreferencesRepository: UserPreferencesRepository,
    latestDialIntentEvent: DialIntentEvent? = null,
    latestSharedTextEvent: SharedTextEvent? = null,
    onStartProtection: () -> Unit
) {
    var showOnboarding by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(Unit) {
        val prefs = userPreferencesRepository.userPreferences.first()
        showOnboarding = !prefs.hasCompletedOnboarding || !permissionManager.hasAllRequiredPermissions()
    }

    if (showOnboarding == null) return

    val initialDestination = remember(showOnboarding) {
        when {
            latestDialIntentEvent?.parsed?.isDialIntent == true -> Screen.Dialer.route
            showOnboarding == true -> Screen.Onboarding.route
            else -> Screen.Dashboard.route
        }
    }
    val callViewModel: CallViewModel = hiltViewModel()
    val dashboardViewModel: DashboardViewModel = hiltViewModel()
    val settingsViewModel: SettingsViewModel = hiltViewModel()
    val privacyViewModel: PrivacyViewModel = hiltViewModel()
    val telecomPhoneViewModel: TelecomPhoneViewModel = hiltViewModel()
    val messagesViewModel: MessagesViewModel = hiltViewModel()

    val callSession by callViewModel.sessionState.collectAsState()
    val liveSegments by callViewModel.liveTranscripts.collectAsState()
    val speechStatus by callViewModel.speechStatus.collectAsState()
    val latestRisk by callViewModel.latestRiskAssessment.collectAsState()
    val liveAlert by callViewModel.activeAlert.collectAsState()

    val prefs by settingsViewModel.preferences.collectAsState()
    val engineReady by settingsViewModel.engineReady.collectAsState()
    val engineMessage by settingsViewModel.engineCheckMessage.collectAsState()
    val defaultDialerRoleState by settingsViewModel.defaultDialerRoleState.collectAsState()
    val availableAccounts by telecomPhoneViewModel.availableAccounts.collectAsState()
    val contactsList by telecomPhoneViewModel.contacts.collectAsState()
    val hasContactsPermission by telecomPhoneViewModel.hasContactsPermission.collectAsState()
    val pickedContact by telecomPhoneViewModel.pickedContact.collectAsState()
    val callHistoryList by telecomPhoneViewModel.callHistory.collectAsState()
    val hasCallLogPermission by telecomPhoneViewModel.hasCallLogPermission.collectAsState()
    val storedDetections by dashboardViewModel.detections.collectAsState()
    val latestStoredAlert by dashboardViewModel.latestAlertUiModel.collectAsState()
    val storedDataSummary by privacyViewModel.storedDataSummary.collectAsState()
    val permState by permissionManager.permissionState.collectAsState()
    val msgInputText by messagesViewModel.inputText.collectAsState()
    val msgWasShared by messagesViewModel.wasSharedInput.collectAsState()
    val msgLatestResult by messagesViewModel.latestResult.collectAsState()
    val msgScanHistory by messagesViewModel.scanHistory.collectAsState()

    var lastCallParams by remember { mutableStateOf<StartCallParams?>(null) }
    var dialPrefillNumber by remember {
        mutableStateOf(latestDialIntentEvent?.parsed?.phoneNumber.orEmpty())
    }
    var openedFromDialIntent by remember {
        mutableStateOf(latestDialIntentEvent?.parsed?.isDialIntent == true)
    }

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

    val resolvedDarkTheme = when (prefs.themePreference) {
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }

    CallRakshakTheme(darkTheme = resolvedDarkTheme) {
        CallRakshakNavHost(
        startDestination = initialDestination,
        permissionManager = permissionManager,
        userPreferencesRepository = userPreferencesRepository,
        preferences = prefs,
        engineReady = engineReady,
        engineMessage = engineMessage,
        detectionCount = storedDetections.size,
        localDetections = storedDetections,
        latestStoredAlert = latestStoredAlert,
        storedDataSummary = storedDataSummary,
        callSessionState = callSession,
        transcriptLines = transcriptLines,
        speechStatus = speechStatus,
        hasMicPermission = permState.hasRecordAudio,
        hasNotificationsPermission = permState.hasNotifications,
        currentThreatLevel = latestRisk?.threatLevel ?: ThreatLevel.SAFE,
        liveAlert = liveAlert,
        onCompleteOnboarding = { onStartProtection() },
        onJoinCall = { params ->
            lastCallParams = params
            settingsViewModel.setCallDefaults(
                displayName = params.participantName,
                liveKitUrl = params.serverUrl,
                tokenServerUrl = params.tokenServerUrl
            )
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
        onEndCall = { callViewModel.endCall() },
        onProtectionEnabledChange = { settingsViewModel.setProtectionEnabled(it) },
        onSensitivityLevelChange = { settingsViewModel.setSensitivityLevel(it) },
        onThemePreferenceChange = { settingsViewModel.setThemePreference(it) },
        onSoundAlertsChange = { settingsViewModel.setSoundOnAlert(it) },
        onVibrationAlertsChange = { settingsViewModel.setVibrateOnAlert(it) },
        onOverlayAlertsChange = { settingsViewModel.setShowOverlayAlerts(it) },
        onHighContrastChange = { settingsViewModel.setHighContrastMode(it) },
        onTwoPartyConsentChange = { settingsViewModel.setTwoPartyConsentBeep(it) },
        onSaveCallDefaults = { name, lkUrl, tokUrl ->
            settingsViewModel.setCallDefaults(name, lkUrl, tokUrl)
        },
        onVerifyEngine = { settingsViewModel.verifySpeechEngine() },
        defaultDialerRoleState = defaultDialerRoleState,
        latestDialIntentEvent = latestDialIntentEvent,
        dialPrefillNumber = dialPrefillNumber,
        openedFromDialIntent = openedFromDialIntent,
        onDialIntentHandled = { parsed ->
            dialPrefillNumber = parsed.phoneNumber
            openedFromDialIntent = parsed.isDialIntent
        },
        onRequestDefaultDialerIntent = { settingsViewModel.createRequestDefaultDialerIntent() },
        onDefaultDialerRoleResult = { granted -> settingsViewModel.onDefaultDialerRoleResult(granted) },
        onRequestCallScreeningIntent = { settingsViewModel.createRequestCallScreeningIntent() },
        onCallScreeningRoleResult = { granted -> settingsViewModel.onCallScreeningRoleResult(granted) },
        onOpenDefaultAppsSettings = { settingsViewModel.createDefaultAppsSettingsIntent() },
        onOpenFullScreenIntentSettings = { settingsViewModel.createFullScreenIntentSettingsIntent() },
        availableSimAccounts = availableAccounts,
        onFormatPhoneNumber = { num -> telecomPhoneViewModel.formatPhoneNumber(num) },
        onPlaceOutgoingCall = { num, account -> telecomPhoneViewModel.placeOutgoingCall(num, account) },
        contacts = contactsList,
        hasContactsPermission = hasContactsPermission,
        pickedContact = pickedContact,
        onRefreshContacts = { telecomPhoneViewModel.refreshContacts() },
        onResolvePickedContact = { uri -> telecomPhoneViewModel.resolvePickedContact(uri) },
        onClearPickedContact = { telecomPhoneViewModel.clearPickedContact() },
        callHistoryEntries = callHistoryList,
        hasCallLogPermission = hasCallLogPermission,
        onRefreshCallHistory = { telecomPhoneViewModel.refreshCallHistory() },
        onReportCallAsSpam = { num -> telecomPhoneViewModel.reportNumberAsSpam(num) },
        onMarkCallNumberSafe = { num -> telecomPhoneViewModel.markNumberSafe(num) },
        onDialPrefillRequested = { num ->
            dialPrefillNumber = num
            openedFromDialIntent = false
        },
        latestSharedTextEvent = latestSharedTextEvent,
        messageInputText = msgInputText,
        messageWasShared = msgWasShared,
        messageScanResult = msgLatestResult,
        messageScanHistory = msgScanHistory,
        onSharedTextHandled = { sharedText -> messagesViewModel.applySharedText(sharedText) },
        onMessageInputChange = { txt -> messagesViewModel.updateInputText(txt) },
        onScanMessageClick = { messagesViewModel.scanCurrentMessage() },
        onClearMessageClick = { messagesViewModel.clearCurrentScan() },
        onDeleteMessageScanRecord = { id -> messagesViewModel.deleteScanRecord(id) },
        onClearMessageScanHistory = { messagesViewModel.clearScanHistory() },
        onRefreshStoredData = { privacyViewModel.loadStoredData() },
        onDeleteStoredLog = { id -> privacyViewModel.deleteDetectionLog(id) }
    )
    }
}

/**
 * Extracted NavHost for CallRakshak navigation and Compose UI testing.
 */
@Composable
fun CallRakshakNavHost(
    startDestination: String = Screen.Dashboard.route,
    permissionManager: PermissionManager? = null,
    userPreferencesRepository: UserPreferencesRepository? = null,
    preferences: UserPreferencesData = UserPreferencesData(),
    engineReady: Boolean = true,
    engineMessage: String = "sherpa-onnx Whisper Tiny INT8 + Silero VAD v4 (on-device)",
    detectionCount: Int = 0,
    localDetections: List<DetectionEntity> = emptyList(),
    latestStoredAlert: ScamAlertUiModel? = null,
    storedDataSummary: StoredDataSummary? = null,
    callSessionState: CallSessionState? = null,
    transcriptLines: List<CallTranscriptLine> = emptyList(),
    speechStatus: SpeechEngineStatus = SpeechEngineStatus(),
    hasMicPermission: Boolean = false,
    hasNotificationsPermission: Boolean = false,
    currentThreatLevel: ThreatLevel = ThreatLevel.SAFE,
    liveAlert: ScamAlertUiModel? = null,
    onCompleteOnboarding: () -> Unit = {},
    onJoinCall: (StartCallParams) -> Unit = {},
    onToggleMute: (() -> Unit)? = null,
    onToggleSpeaker: (() -> Unit)? = null,
    onRetryConnect: () -> Unit = {},
    onDismissAlert: () -> Unit = {},
    onMarkAlertSafe: () -> Unit = {},
    onEndCall: () -> Unit = {},
    onProtectionEnabledChange: (Boolean) -> Unit = {},
    onSensitivityLevelChange: (SensitivityLevel) -> Unit = {},
    onThemePreferenceChange: (ThemePreference) -> Unit = {},
    onSoundAlertsChange: (Boolean) -> Unit = {},
    onVibrationAlertsChange: (Boolean) -> Unit = {},
    onOverlayAlertsChange: (Boolean) -> Unit = {},
    onHighContrastChange: (Boolean) -> Unit = {},
    onTwoPartyConsentChange: (Boolean) -> Unit = {},
    onSaveCallDefaults: (String, String, String) -> Unit = { _, _, _ -> },
    onVerifyEngine: () -> Unit = {},
    defaultDialerRoleState: DefaultDialerRoleState = DefaultDialerRoleState(),
    latestDialIntentEvent: DialIntentEvent? = null,
    dialPrefillNumber: String = "",
    openedFromDialIntent: Boolean = false,
    onDialIntentHandled: (ParsedDialIntent) -> Unit = {},
    onRequestDefaultDialerIntent: () -> Intent? = { null },
    onDefaultDialerRoleResult: (Boolean) -> Unit = {},
    onRequestCallScreeningIntent: () -> Intent? = { null },
    onCallScreeningRoleResult: (Boolean) -> Unit = {},
    onOpenDefaultAppsSettings: () -> Intent? = { null },
    onOpenFullScreenIntentSettings: () -> Intent? = { null },
    availableSimAccounts: List<SimPhoneAccountOption> = emptyList(),
    onFormatPhoneNumber: (String) -> String = { it },
    onPlaceOutgoingCall: (String, SimPhoneAccountOption?) -> OutgoingCallResult = { _, _ ->
        OutgoingCallResult.Failure("Telecom service unavailable in preview")
    },
    contacts: List<DeviceContact> = emptyList(),
    hasContactsPermission: Boolean = false,
    pickedContact: DeviceContact? = null,
    onRefreshContacts: () -> Unit = {},
    onResolvePickedContact: (Uri) -> Unit = {},
    onClearPickedContact: () -> Unit = {},
    callHistoryEntries: List<CallHistoryEntry> = emptyList(),
    hasCallLogPermission: Boolean = false,
    onRefreshCallHistory: () -> Unit = {},
    onReportCallAsSpam: (String) -> Unit = {},
    onMarkCallNumberSafe: (String) -> Unit = {},
    onDialPrefillRequested: (String) -> Unit = {},
    latestSharedTextEvent: SharedTextEvent? = null,
    messageInputText: String? = null,
    messageWasShared: Boolean = false,
    messageScanResult: MessageScanResult? = null,
    messageScanHistory: List<MessageScanEntity> = emptyList(),
    onSharedTextHandled: (String) -> Unit = {},
    onMessageInputChange: ((String) -> Unit)? = null,
    onScanMessageClick: (() -> Unit)? = null,
    onClearMessageClick: (() -> Unit)? = null,
    onDeleteMessageScanRecord: (Long) -> Unit = {},
    onClearMessageScanHistory: () -> Unit = {},
    onRefreshStoredData: () -> Unit = {},
    onDeleteStoredLog: (Long) -> Unit = {}
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val scope = rememberCoroutineScope()
    var activeAlert by remember { mutableStateOf(ScamAlertUiModel.noActiveAlert()) }
    var testFallbackSession by remember { mutableStateOf(CallSessionState()) }
    var handledDialEventId by remember { mutableStateOf(0L) }
    var handledShareEventId by remember { mutableStateOf(0L) }
    var localMessageInput by remember { mutableStateOf("") }
    var localMessageResult by remember { mutableStateOf<MessageScanResult?>(null) }
    val fallbackAnalyzer = remember {
        val norm = HinglishNormalizer()
        SmsScamAnalyzer(norm, CallRakshakRiskEngine(norm))
    }
    var resolvedDialPrefill by remember(dialPrefillNumber) { mutableStateOf(dialPrefillNumber) }
    fun requestDialPrefill(number: String) {
        resolvedDialPrefill = number
        onDialPrefillRequested(number)
    }

    val topLevelTabs = remember {
        listOf(
            Triple(Screen.Dashboard.route, "Home", Icons.Default.Home),
            Triple(Screen.CallHistory.route, "Calls", Icons.Default.Call),
            Triple(Screen.Contacts.route, "Contacts", Icons.Default.Contacts),
            Triple(Screen.Messages.route, "Messages", Icons.AutoMirrored.Filled.Message),
            Triple(Screen.Protection.route, "Protection", Icons.Default.Shield)
        )
    }
    val showMainBottomNav = currentRoute in topLevelTabs.map { it.first }

    LaunchedEffect(latestDialIntentEvent?.id, currentRoute) {
        if (currentRoute == null) return@LaunchedEffect
        val event = latestDialIntentEvent ?: return@LaunchedEffect
        if (event.parsed.isDialIntent && event.id != handledDialEventId) {
            handledDialEventId = event.id
            onDialIntentHandled(event.parsed)
            if (navController.currentDestination?.route != Screen.Dialer.route) {
                navController.navigate(Screen.Dialer.route) {
                    launchSingleTop = true
                }
            }
        }
    }

    LaunchedEffect(latestSharedTextEvent?.id, currentRoute) {
        if (currentRoute == null) return@LaunchedEffect
        val event = latestSharedTextEvent ?: return@LaunchedEffect
        if (event.text.isNotBlank() && event.id != handledShareEventId) {
            handledShareEventId = event.id
            localMessageInput = event.text
            localMessageResult = null
            onSharedTextHandled(event.text)
            if (navController.currentDestination?.route != Screen.Messages.route) {
                navController.navigate(Screen.Messages.route) {
                    launchSingleTop = true
                }
            }
        }
    }

    fun navigateTopTab(route: String) {
        if (route == Screen.Contacts.route) onRefreshContacts()
        if (route == Screen.CallHistory.route) onRefreshCallHistory()
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            if (showMainBottomNav) {
                NavigationBar {
                    topLevelTabs.forEach { (route, label, icon) ->
                        val selected = currentRoute == route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateTopTab(route) },
                            icon = { Icon(imageVector = icon, contentDescription = label) },
                            label = { Text(text = label, maxLines = 1) }
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (showMainBottomNav) {
                FloatingActionButton(
                    onClick = {
                        requestDialPrefill("")
                        navController.navigate(Screen.Dialer.route) {
                            launchSingleTop = true
                        }
                    },
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(
                        imageVector = Icons.Default.Dialpad,
                        contentDescription = "Open Dial Pad"
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Onboarding.route) {
                if (permissionManager != null && userPreferencesRepository != null) {
                    OnboardingScreen(
                        permissionManager = permissionManager,
                        defaultDialerRoleState = defaultDialerRoleState,
                        onRequestDefaultDialerIntent = onRequestDefaultDialerIntent,
                        onDefaultDialerRoleResult = onDefaultDialerRoleResult,
                        onOpenDefaultAppsSettings = onOpenDefaultAppsSettings,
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
                val ctx = LocalContext.current
                DashboardScreen(
                    isProtectionEnabled = preferences.isProtectionEnabled,
                    detectionCount = detectionCount,
                    latestThreatLevel = liveAlert?.riskLevel ?: latestStoredAlert?.riskLevel,
                    latestAlertModel = liveAlert ?: latestStoredAlert,
                    localDetections = localDetections,
                    recentCalls = callHistoryEntries,
                    contacts = contacts,
                    hasCallLogPermission = hasCallLogPermission,
                    isDefaultDialer = defaultDialerRoleState.isDefaultDialer,
                    onNavigateToStartCall = {
                        navController.navigate(Screen.StartCall.route)
                    },
                    onNavigateToDialer = { number ->
                        requestDialPrefill(number)
                        navController.navigate(Screen.Dialer.route) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToCalls = {
                        navigateTopTab(Screen.CallHistory.route)
                    },
                    onNavigateToContacts = {
                        navigateTopTab(Screen.Contacts.route)
                    },
                    onNavigateToProtection = {
                        navigateTopTab(Screen.Protection.route)
                    },
                    onNavigateToScamAlert = {
                        activeAlert = liveAlert ?: latestStoredAlert ?: ScamAlertUiModel.noActiveAlert()
                        navController.navigate(Screen.ScamAlert.route)
                    },
                    onNavigateToSettings = {
                        navController.navigate(Screen.Settings.route)
                    },
                    onRequestDefaultDialerIntent = onRequestDefaultDialerIntent,
                    onDefaultDialerRoleResult = onDefaultDialerRoleResult,
                    onOpenDefaultAppsSettings = onOpenDefaultAppsSettings,
                    onCallNumber = { number ->
                        when (val result = onPlaceOutgoingCall(number, availableSimAccounts.firstOrNull())) {
                            is OutgoingCallResult.Placed -> Unit
                            is OutgoingCallResult.EmergencyHandoff -> {
                                result.intent?.let { runCatching { ctx.startActivity(it) } }
                            }
                            is OutgoingCallResult.Failure -> {
                                Toast.makeText(ctx, result.reason, Toast.LENGTH_SHORT).show()
                                requestDialPrefill(number)
                                navController.navigate(Screen.Dialer.route)
                            }
                            OutgoingCallResult.PermissionRequired -> {
                                requestDialPrefill(number)
                                navController.navigate(Screen.Dialer.route)
                            }
                        }
                    },
                    onOpenMessageScan = {
                        navigateTopTab(Screen.Messages.route)
                    }
                )
            }

            composable(Screen.StartCall.route) {
                StartCallScreen(
                    initialParticipantName = preferences.displayName,
                    initialServerUrl = preferences.liveKitServerUrl,
                    initialTokenServerUrl = preferences.tokenServerUrl,
                    onNavigateBack = { navController.popBackStack() },
                    onStartCall = { params ->
                        testFallbackSession = testFallbackSession.copy(
                            roomName = params.roomId,
                            participantName = params.participantName,
                            isMuted = false,
                            isSpeakerOn = false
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
                val effectiveSession = callSessionState ?: testFallbackSession

                LaunchedEffect(liveAlert?.timestampMs, liveAlert?.riskLevel, preferences.showOverlayAlerts) {
                    val triggered = liveAlert
                    if (triggered != null &&
                        preferences.showOverlayAlerts &&
                        triggered.riskLevel >= ThreatLevel.HIGH &&
                        navController.currentDestination?.route != Screen.ScamAlert.route
                    ) {
                        activeAlert = triggered
                        navController.navigate(Screen.ScamAlert.route)
                    }
                }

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
                            testFallbackSession = testFallbackSession.copy(
                                isMuted = !testFallbackSession.isMuted
                            )
                        }
                    },
                    onToggleSpeaker = {
                        if (onToggleSpeaker != null) {
                            onToggleSpeaker()
                        } else {
                            testFallbackSession = testFallbackSession.copy(
                                isSpeakerOn = !testFallbackSession.isSpeakerOn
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
                        activeAlert = liveAlert ?: ScamAlertUiModel(
                            riskLevel = currentThreatLevel,
                            headline = if (currentThreatLevel == ThreatLevel.SAFE) {
                                "NO ACTIVE SCAM ALERT"
                            } else {
                                "CALL RISK: ${currentThreatLevel.displayName.uppercase()}"
                            },
                            speakerLabel = "ROOM $roomId",
                            scamCategory = if (currentThreatLevel == ThreatLevel.SAFE) {
                                "Safe / Local Analysis Active"
                            } else {
                                "Suspicious Call Pattern"
                            },
                            reason = "Analyzed locally on Stream A & Stream B via sherpa-onnx + CallRakshakRiskEngine.",
                            safeResponse = "Never share OTP, PIN, or screen access on phone calls.",
                            recommendedAction = "Stay alert; CallRakshak monitors continuously.",
                            isDemoPreview = false
                        )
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
                    preferences = preferences,
                    engineReady = engineReady,
                    engineMessage = engineMessage,
                    speechStatus = speechStatus,
                    onProtectionEnabledChange = onProtectionEnabledChange,
                    onSensitivityLevelChange = onSensitivityLevelChange,
                    onThemePreferenceChange = onThemePreferenceChange,
                    onSoundAlertsChange = onSoundAlertsChange,
                    onVibrationAlertsChange = onVibrationAlertsChange,
                    onOverlayAlertsChange = onOverlayAlertsChange,
                    onHighContrastChange = onHighContrastChange,
                    onTwoPartyConsentChange = onTwoPartyConsentChange,
                    onSaveCallDefaults = onSaveCallDefaults,
                    onVerifyEngine = onVerifyEngine,
                    defaultDialerRoleState = defaultDialerRoleState,
                    onRequestDefaultDialerIntent = onRequestDefaultDialerIntent,
                    onDefaultDialerRoleResult = onDefaultDialerRoleResult,
                    onRequestCallScreeningIntent = onRequestCallScreeningIntent,
                    onCallScreeningRoleResult = onCallScreeningRoleResult,
                    onOpenDefaultAppsSettings = onOpenDefaultAppsSettings,
                    onOpenFullScreenIntentSettings = onOpenFullScreenIntentSettings,
                    onOpenPrivacyCentre = { navController.navigate(Screen.Privacy.route) },
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(Screen.Dialer.route) {
                DialerScreen(
                    initialNumber = resolvedDialPrefill,
                    openedFromDialIntent = openedFromDialIntent,
                    roleState = defaultDialerRoleState,
                    availableAccounts = availableSimAccounts,
                    contacts = contacts,
                    onFormatNumber = onFormatPhoneNumber,
                    onPlaceCall = onPlaceOutgoingCall,
                    onRequestRoleIntent = onRequestDefaultDialerIntent,
                    onRoleResult = onDefaultDialerRoleResult,
                    onOpenDefaultAppsSettings = onOpenDefaultAppsSettings,
                    onOpenFullScreenIntentSettings = onOpenFullScreenIntentSettings,
                    onOpenContacts = {
                        onRefreshContacts()
                        navController.navigate(Screen.Contacts.route)
                    },
                    onOpenCallHistory = {
                        onRefreshCallHistory()
                        navController.navigate(Screen.CallHistory.route)
                    },
                    onNavigateToStartVoipCall = {
                        navController.navigate(Screen.StartCall.route)
                    },
                    onNavigateBack = {
                        if (!navController.popBackStack()) {
                            navController.navigate(Screen.Dashboard.route) {
                                popUpTo(Screen.Dialer.route) { inclusive = true }
                            }
                        }
                    }
                )
            }

            composable(Screen.Contacts.route) {
                val ctx = LocalContext.current
                ContactsScreen(
                    contacts = contacts,
                    hasContactsPermission = hasContactsPermission,
                    pickedContact = pickedContact,
                    showBackNavigation = false,
                    onRefreshContacts = onRefreshContacts,
                    onResolvePickedContactUri = onResolvePickedContact,
                    onClearPickedContact = onClearPickedContact,
                    onCallContact = { number ->
                        when (val result = onPlaceOutgoingCall(number, availableSimAccounts.firstOrNull())) {
                            is OutgoingCallResult.Placed -> Unit
                            is OutgoingCallResult.EmergencyHandoff -> {
                                result.intent?.let { runCatching { ctx.startActivity(it) } }
                            }
                            is OutgoingCallResult.Failure -> {
                                Toast.makeText(ctx, result.reason, Toast.LENGTH_SHORT).show()
                                requestDialPrefill(number)
                                navController.navigate(Screen.Dialer.route)
                            }
                            OutgoingCallResult.PermissionRequired -> {
                                requestDialPrefill(number)
                                navController.navigate(Screen.Dialer.route)
                            }
                        }
                    },
                    onDialContactNumber = { number ->
                        requestDialPrefill(number)
                        navController.navigate(Screen.Dialer.route) {
                            launchSingleTop = true
                        }
                    },
                    onInviteToVoipCall = { contact ->
                        val roomCode = "rakshak-${(1000..9999).random()}"
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "Hi ${contact.displayName}, join me on a CallRakshak protected VoIP call with Room Code: $roomCode"
                            )
                        }
                        runCatching {
                            ctx.startActivity(Intent.createChooser(shareIntent, "Invite ${contact.displayName}"))
                        }
                        navController.navigate(Screen.StartCall.route)
                    },
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(Screen.CallHistory.route) {
                val ctx = LocalContext.current
                CallHistoryScreen(
                    entries = callHistoryEntries,
                    localDetections = localDetections,
                    hasCallLogPermission = hasCallLogPermission,
                    isDefaultDialer = defaultDialerRoleState.isDefaultDialer,
                    showBackNavigation = false,
                    onRefreshCallHistory = onRefreshCallHistory,
                    onCallBack = { number ->
                        when (val result = onPlaceOutgoingCall(number, availableSimAccounts.firstOrNull())) {
                            is OutgoingCallResult.Placed -> Unit
                            is OutgoingCallResult.EmergencyHandoff -> {
                                result.intent?.let { runCatching { ctx.startActivity(it) } }
                            }
                            is OutgoingCallResult.Failure -> {
                                Toast.makeText(ctx, result.reason, Toast.LENGTH_SHORT).show()
                                requestDialPrefill(number)
                                navController.navigate(Screen.Dialer.route)
                            }
                            OutgoingCallResult.PermissionRequired -> {
                                requestDialPrefill(number)
                                navController.navigate(Screen.Dialer.route)
                            }
                        }
                    },
                    onOpenInDialer = { number ->
                        requestDialPrefill(number)
                        navController.navigate(Screen.Dialer.route) {
                            launchSingleTop = true
                        }
                    },
                    onOpenContactDetails = {
                        navigateTopTab(Screen.Contacts.route)
                    },
                    onReportSpam = onReportCallAsSpam,
                    onMarkNumberSafe = onMarkCallNumberSafe,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(Screen.Messages.route) {
                MessagesHubScreen(
                    inputText = messageInputText ?: localMessageInput,
                    wasSharedInput = messageWasShared || handledShareEventId > 0L,
                    latestResult = messageScanResult ?: localMessageResult,
                    scanHistory = messageScanHistory,
                    onInputChange = { updated ->
                        localMessageInput = updated
                        onMessageInputChange?.invoke(updated)
                    },
                    onScanClick = {
                        if (onScanMessageClick != null) {
                            onScanMessageClick()
                        } else {
                            localMessageResult = fallbackAnalyzer.analyzeMessage(
                                rawMessage = localMessageInput,
                                wasShared = handledShareEventId > 0L
                            )
                        }
                    },
                    onClearInput = {
                        localMessageInput = ""
                        localMessageResult = null
                        onClearMessageClick?.invoke()
                    },
                    onDeleteScanRecord = onDeleteMessageScanRecord,
                    onClearHistory = onClearMessageScanHistory,
                    onOpenDemoMode = { navController.navigate(Screen.DemoMode.route) },
                    onOpenPrivacyCentre = { navController.navigate(Screen.Privacy.route) }
                )
            }

            composable(Screen.Protection.route) {
                ProtectionHubScreen(
                    isProtectionEnabled = preferences.isProtectionEnabled,
                    detectionCount = detectionCount,
                    latestThreatLevel = liveAlert?.riskLevel ?: latestStoredAlert?.riskLevel,
                    speechStatus = speechStatus,
                    engineReady = engineReady,
                    engineMessage = engineMessage,
                    localDetections = localDetections,
                    messageScans = messageScanHistory,
                    latestAlertModel = liveAlert ?: latestStoredAlert,
                    isDefaultDialer = defaultDialerRoleState.isDefaultDialer,
                    hasMicPermission = hasMicPermission,
                    hasContactsPermission = hasContactsPermission,
                    hasCallLogPermission = hasCallLogPermission,
                    hasNotificationsPermission = hasNotificationsPermission,
                    storedBytes = storedDataSummary?.totalStorageBytes ?: 0L,
                    onOpenStartCall = { navController.navigate(Screen.StartCall.route) },
                    onOpenDemoMode = { navController.navigate(Screen.DemoMode.route) },
                    onOpenScamAlert = {
                        activeAlert = liveAlert ?: latestStoredAlert ?: ScamAlertUiModel.noActiveAlert()
                        navController.navigate(Screen.ScamAlert.route)
                    },
                    onOpenHistory = { navController.navigate(Screen.History.route) },
                    onOpenDetectionDetail = { id ->
                        navController.navigate(Screen.DetectionDetail.createRoute(id))
                    },
                    onOpenMessages = { navigateTopTab(Screen.Messages.route) },
                    onOpenPrivacy = { navController.navigate(Screen.Privacy.route) },
                    onOpenDiagnostics = { navController.navigate(Screen.AudioDiagnostics.route) },
                    onOpenSettings = { navController.navigate(Screen.Settings.route) }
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
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToViewAllData = {
                        onRefreshStoredData()
                        navController.navigate(Screen.ViewAllData.route)
                    }
                )
            }

            composable(Screen.ViewAllData.route) {
                ViewAllDataScreen(
                    dataSummary = storedDataSummary,
                    onBack = { navController.popBackStack() },
                    onDeleteLog = onDeleteStoredLog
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
    data object Dialer : Screen("dialer")
    data object Contacts : Screen("contacts")
    data object CallHistory : Screen("call_history")
    data object Messages : Screen("messages")
    data object Protection : Screen("protection")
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
    data object ViewAllData : Screen("view_all_data")
    data object AudioDiagnostics : Screen("audio_diagnostics")
    data object DetectionDetail : Screen("detection/{id}") {
        fun createRoute(id: Long) = "detection/$id"
    }
}
