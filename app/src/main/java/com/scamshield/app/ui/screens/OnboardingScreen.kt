package com.scamshield.app.ui.screens

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.scamshield.app.permission.PermissionManager
import com.scamshield.app.permission.PermissionState
import com.scamshield.app.telecom.DefaultDialerRoleState
import com.scamshield.app.ui.components.BannerTone
import com.scamshield.app.ui.components.PrimaryButton
import com.scamshield.app.ui.components.PrimaryButtonTone
import com.scamshield.app.ui.components.WarningBanner
import com.scamshield.app.ui.theme.AmberWarning
import com.scamshield.app.ui.theme.EmeraldTrust
import com.scamshield.app.ui.theme.EmeraldTrustContainer
import com.scamshield.app.ui.theme.RakshakNavy
import com.scamshield.app.ui.theme.RakshakRadius
import com.scamshield.app.ui.theme.RakshakSpacing

/**
 * Phase UI-6 Onboarding screen with honest capabilities & privacy disclosure,
 * lazy/transparent runtime permissions, optional Default Phone setup (ROLE_DIALER),
 * and full-screen alert setup.
 */
@Composable
fun OnboardingScreen(
    permissionManager: PermissionManager,
    defaultDialerRoleState: DefaultDialerRoleState = DefaultDialerRoleState(),
    onRequestDefaultDialerIntent: () -> Intent? = { null },
    onDefaultDialerRoleResult: (Boolean) -> Unit = {},
    onOpenDefaultAppsSettings: () -> Intent? = { null },
    onComplete: () -> Unit,
    onSkip: () -> Unit = {}
) {
    val context = LocalContext.current
    val permissionState by permissionManager.permissionState.collectAsState()
    var currentStep by remember { mutableStateOf(OnboardingStep.WELCOME) }

    val nextStepAfterPermissions: () -> OnboardingStep = {
        when {
            !defaultDialerRoleState.isDefaultDialer && defaultDialerRoleState.isRoleSupported ->
                OnboardingStep.DEFAULT_PHONE
            !permissionManager.hasOverlayPermission() -> OnboardingStep.OVERLAY
            else -> OnboardingStep.SUCCESS
        }
    }

    val nextStepAfterDefaultPhone: () -> OnboardingStep = {
        if (permissionManager.hasOverlayPermission()) {
            OnboardingStep.SUCCESS
        } else {
            OnboardingStep.OVERLAY
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permissionManager.refreshPermissionState()
        if (permissionManager.hasAllRequiredPermissions()) {
            currentStep = nextStepAfterPermissions()
        }
    }

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        onDefaultDialerRoleResult(result.resultCode == Activity.RESULT_OK)
        currentStep = nextStepAfterDefaultPhone()
    }

    val overlayLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        permissionManager.refreshPermissionState()
        currentStep = OnboardingStep.SUCCESS
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(RakshakSpacing.lg)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when (currentStep) {
            OnboardingStep.WELCOME -> {
                WelcomeContent(
                    onContinue = { currentStep = OnboardingStep.PERMISSIONS },
                    onSkip = {
                        onSkip()
                        onComplete()
                    }
                )
            }

            OnboardingStep.PERMISSIONS -> {
                PermissionsContent(
                    permissionState = permissionState,
                    onRequestPermissions = {
                        permissionLauncher.launch(permissionManager.getAllRuntimePermissions())
                    },
                    onContinue = { currentStep = nextStepAfterPermissions() }
                )
            }

            OnboardingStep.DEFAULT_PHONE -> {
                DefaultPhoneStepContent(
                    isDefaultDialer = defaultDialerRoleState.isDefaultDialer,
                    onSetDefault = {
                        val intent = onRequestDefaultDialerIntent()
                        if (intent != null) {
                            runCatching { roleLauncher.launch(intent) }.onFailure {
                                onOpenDefaultAppsSettings()?.let { fallback ->
                                    runCatching { context.startActivity(fallback) }
                                }
                                currentStep = nextStepAfterDefaultPhone()
                            }
                        } else {
                            onOpenDefaultAppsSettings()?.let { fallback ->
                                runCatching { context.startActivity(fallback) }
                            }
                            currentStep = nextStepAfterDefaultPhone()
                        }
                    },
                    onSkip = { currentStep = nextStepAfterDefaultPhone() }
                )
            }

            OnboardingStep.OVERLAY -> {
                OverlayContent(
                    onRequestOverlay = {
                        overlayLauncher.launch(permissionManager.getOverlaySettingsIntent())
                    },
                    onSkip = { currentStep = OnboardingStep.SUCCESS }
                )
            }

            OnboardingStep.SUCCESS -> {
                SuccessContent(
                    hasAllPermissions = permissionState.allGranted,
                    isDefaultDialer = defaultDialerRoleState.isDefaultDialer,
                    onComplete = onComplete
                )
            }
        }
    }
}

@Composable
private fun WelcomeContent(
    onContinue: () -> Unit,
    onSkip: () -> Unit
) {
    Spacer(modifier = Modifier.height(36.dp))

    Box(
        modifier = Modifier
            .size(104.dp)
            .clip(CircleShape)
            .background(RakshakNavy),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Shield,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(60.dp)
        )
    }

    Spacer(modifier = Modifier.height(24.dp))

    Text(
        text = "Welcome to CallRakshak",
        style = MaterialTheme.typography.headlineLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(12.dp))

    Text(
        text = "Your Default Phone dialer, offline SMS/link scanner, and on-device VoIP scam shield.",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(16.dp))

    WarningBanner(
        title = "100% On-Device AI Privacy",
        reason = "Speech recognition (Whisper Tiny + Silero VAD) and scam message scanning run locally on your phone with zero cloud AI uploads. Ordinary cellular SIM calls never upload or bypass Android audio restrictions.",
        tone = BannerTone.INFO
    )

    Spacer(modifier = Modifier.height(32.dp))

    PrimaryButton(
        text = "Get Started",
        tone = PrimaryButtonTone.TRUST,
        onClick = onContinue
    )

    Spacer(modifier = Modifier.height(8.dp))

    TextButton(onClick = onSkip) {
        Text("Explore First")
    }
}

@Composable
private fun PermissionsContent(
    permissionState: PermissionState,
    onRequestPermissions: () -> Unit,
    onContinue: () -> Unit
) {
    Spacer(modifier = Modifier.height(16.dp))

    Text(
        text = "Permissions",
        style = MaterialTheme.typography.headlineLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(8.dp))

    Text(
        text = "CallRakshak only uses local permissions needed for calling and alerts:",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(20.dp))

    OnboardingPermissionCard(
        icon = Icons.Filled.Call,
        title = "Phone State",
        description = "Identify active cellular calls when used as your Phone app",
        isGranted = permissionState.hasPhoneState,
        isRequired = true
    )

    Spacer(modifier = Modifier.height(12.dp))

    OnboardingPermissionCard(
        icon = Icons.Filled.Mic,
        title = "Microphone",
        description = "Required for LiveKit VoIP calling & local speech analysis",
        isGranted = permissionState.hasRecordAudio,
        isRequired = true
    )

    Spacer(modifier = Modifier.height(12.dp))

    OnboardingPermissionCard(
        icon = Icons.Filled.Notifications,
        title = "Notifications",
        description = "Display incoming call alerts and scam risk warnings",
        isGranted = permissionState.hasNotifications,
        isRequired = true
    )

    Spacer(modifier = Modifier.height(12.dp))

    OnboardingPermissionCard(
        icon = Icons.Filled.Contacts,
        title = "Contacts (Optional)",
        description = "Display caller names locally — never uploaded",
        isGranted = permissionState.hasContacts,
        isRequired = false
    )

    Spacer(modifier = Modifier.height(28.dp))

    PrimaryButton(
        text = "Allow Permissions",
        tone = PrimaryButtonTone.TRUST,
        onClick = onRequestPermissions
    )

    Spacer(modifier = Modifier.height(8.dp))

    TextButton(onClick = onContinue) {
        Text("Continue")
    }
}

@Composable
private fun DefaultPhoneStepContent(
    isDefaultDialer: Boolean,
    onSetDefault: () -> Unit,
    onSkip: () -> Unit
) {
    Spacer(modifier = Modifier.height(36.dp))

    Icon(
        imageVector = Icons.Filled.PhoneAndroid,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(80.dp)
    )

    Spacer(modifier = Modifier.height(24.dp))

    Text(
        text = "Set as Default Phone App",
        style = MaterialTheme.typography.headlineLarge,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(12.dp))

    Text(
        text = "Make and receive ordinary SIM calls directly on CallRakshak's custom Dial Pad, Incoming Call, and Active Call screens.",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(16.dp))

    WarningBanner(
        title = "Honest Cellular Limitation",
        reason = "Becoming the default Phone app lets CallRakshak manage calling screens and history, but Android does not expose raw cellular conversation audio to third-party apps.",
        tone = BannerTone.INFO
    )

    Spacer(modifier = Modifier.height(28.dp))

    if (!isDefaultDialer) {
        PrimaryButton(
            text = "Set CallRakshak as Default Phone",
            onClick = onSetDefault
        )
        Spacer(modifier = Modifier.height(8.dp))
    }

    OutlinedButton(
        onClick = onSkip,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(RakshakRadius.pill)
    ) {
        Text(if (isDefaultDialer) "Continue" else "Skip for Now")
    }
}

@Composable
private fun OnboardingPermissionCard(
    icon: ImageVector,
    title: String,
    description: String,
    isGranted: Boolean,
    isRequired: Boolean
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isGranted) EmeraldTrustContainer else MaterialTheme.colorScheme.surfaceVariant
        ),
        shape = RoundedCornerShape(RakshakRadius.lg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(RakshakSpacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (isGranted) EmeraldTrust else MaterialTheme.colorScheme.outline),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isGranted) Icons.Filled.CheckCircle else icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.width(RakshakSpacing.sm))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (isRequired) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Required",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberWarning
                        )
                    }
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun OverlayContent(
    onRequestOverlay: () -> Unit,
    onSkip: () -> Unit
) {
    Spacer(modifier = Modifier.height(40.dp))

    Icon(
        imageVector = Icons.Filled.Warning,
        contentDescription = null,
        tint = AmberWarning,
        modifier = Modifier.size(72.dp)
    )

    Spacer(modifier = Modifier.height(24.dp))

    Text(
        text = "Call Alert Overlays",
        style = MaterialTheme.typography.headlineLarge,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(12.dp))

    Text(
        text = "Allow CallRakshak to display high-risk scam warnings prominently during active VoIP calls.",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(32.dp))

    PrimaryButton(
        text = "Allow Overlay Alerts",
        tone = PrimaryButtonTone.TRUST,
        onClick = onRequestOverlay
    )

    Spacer(modifier = Modifier.height(8.dp))

    OutlinedButton(
        onClick = onSkip,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(RakshakRadius.pill)
    ) {
        Text("Skip for Now")
    }
}

@Composable
private fun SuccessContent(
    hasAllPermissions: Boolean,
    isDefaultDialer: Boolean,
    onComplete: () -> Unit
) {
    Spacer(modifier = Modifier.height(40.dp))

    Box(
        modifier = Modifier
            .size(104.dp)
            .clip(CircleShape)
            .background(EmeraldTrust),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(64.dp)
        )
    }

    Spacer(modifier = Modifier.height(24.dp))

    Text(
        text = "CallRakshak Ready",
        style = MaterialTheme.typography.headlineLarge,
        fontWeight = FontWeight.Bold,
        color = EmeraldTrust,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(12.dp))

    Text(
        text = buildString {
            append(
                if (isDefaultDialer) {
                    "Default Phone app active for SIM calling. "
                } else {
                    "Dial Pad, Offline Message Scanner, and LiveKit VoIP Protection ready. "
                }
            )
            if (!hasAllPermissions) {
                append("Optional permissions can be adjusted anytime in Settings.")
            }
        },
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(32.dp))

    PrimaryButton(
        text = "Open CallRakshak",
        tone = PrimaryButtonTone.TRUST,
        onClick = onComplete
    )
}

private enum class OnboardingStep {
    WELCOME,
    PERMISSIONS,
    DEFAULT_PHONE,
    OVERLAY,
    SUCCESS
}
