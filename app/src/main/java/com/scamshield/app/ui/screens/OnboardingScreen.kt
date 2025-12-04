package com.scamshield.app.ui.screens

import android.Manifest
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
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.scamshield.app.permission.PermissionIcon
import com.scamshield.app.permission.PermissionManager
import com.scamshield.app.ui.theme.SafeGreen
import com.scamshield.app.ui.theme.SafeGreenLight
import com.scamshield.app.ui.theme.WarningOrange

/**
 * Onboarding screen for first-time users.
 * Explains why permissions are needed and guides through the setup.
 *
 * Designed for elderly users:
 * - Large text (24sp+ body)
 * - Simple language
 * - Clear visual hierarchy
 * - Giant buttons (80dp height)
 */
@Composable
fun OnboardingScreen(
    permissionManager: PermissionManager,
    onComplete: () -> Unit,
    onSkip: () -> Unit = {}
) {
    val context = LocalContext.current
    val permissionState by permissionManager.permissionState.collectAsState()

    var currentStep by remember { mutableStateOf(OnboardingStep.WELCOME) }

    // Permission launcher
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        permissionManager.refreshPermissionState()

        // Check if we got required permissions
        if (permissionManager.hasAllRequiredPermissions()) {
            currentStep = if (permissionManager.hasOverlayPermission()) {
                OnboardingStep.SUCCESS
            } else {
                OnboardingStep.OVERLAY
            }
        }
    }

    // Overlay permission launcher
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
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when (currentStep) {
            OnboardingStep.WELCOME -> {
                WelcomeContent(
                    onContinue = { currentStep = OnboardingStep.PERMISSIONS }
                )
            }

            OnboardingStep.PERMISSIONS -> {
                PermissionsContent(
                    permissionState = permissionState,
                    onRequestPermissions = {
                        permissionLauncher.launch(permissionManager.getAllRuntimePermissions())
                    }
                )
            }

            OnboardingStep.OVERLAY -> {
                OverlayContent(
                    hasPermission = permissionState.hasOverlay,
                    onRequestOverlay = {
                        overlayLauncher.launch(permissionManager.getOverlaySettingsIntent())
                    },
                    onSkip = { currentStep = OnboardingStep.SUCCESS }
                )
            }

            OnboardingStep.SUCCESS -> {
                SuccessContent(
                    hasAllPermissions = permissionState.allGranted,
                    onComplete = onComplete
                )
            }
        }
    }
}

@Composable
private fun WelcomeContent(onContinue: () -> Unit) {
    Spacer(modifier = Modifier.height(48.dp))

    // Shield icon placeholder
    Box(
        modifier = Modifier
            .size(120.dp)
            .clip(CircleShape)
            .background(SafeGreen),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(80.dp)
        )
    }

    Spacer(modifier = Modifier.height(32.dp))

    Text(
        text = "Welcome to\nScam Shield",
        style = MaterialTheme.typography.displaySmall,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(24.dp))

    Text(
        text = "We protect you from phone scams by listening to your calls and warning you if something seems wrong.",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(16.dp))

    Text(
        text = "Your voice is NEVER recorded or saved. Everything happens on your phone - we never send anything to the internet.",
        style = MaterialTheme.typography.bodyMedium,
        color = SafeGreen,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(48.dp))

    Button(
        onClick = onContinue,
        modifier = Modifier
            .fillMaxWidth()
            .height(80.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = SafeGreen
        )
    ) {
        Text(
            text = "Get Started",
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
private fun PermissionsContent(
    permissionState: com.scamshield.app.permission.PermissionState,
    onRequestPermissions: () -> Unit
) {
    Spacer(modifier = Modifier.height(24.dp))

    Text(
        text = "We Need Your Permission",
        style = MaterialTheme.typography.headlineLarge,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(16.dp))

    Text(
        text = "To protect you from scams, we need access to:",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(32.dp))

    // Permission cards
    PermissionCard(
        icon = Icons.Filled.Call,
        title = "Phone Access",
        description = "Know when calls happen",
        isGranted = permissionState.hasPhoneState,
        isRequired = true
    )

    Spacer(modifier = Modifier.height(16.dp))

    PermissionCard(
        icon = Icons.Filled.Mic,
        title = "Microphone",
        description = "Listen for scam patterns",
        isGranted = permissionState.hasRecordAudio,
        isRequired = true
    )

    Spacer(modifier = Modifier.height(16.dp))

    PermissionCard(
        icon = Icons.Filled.Contacts,
        title = "Contacts",
        description = "Skip your trusted people",
        isGranted = permissionState.hasContacts,
        isRequired = false
    )

    Spacer(modifier = Modifier.height(16.dp))

    PermissionCard(
        icon = Icons.Filled.Notifications,
        title = "Notifications",
        description = "Show warnings and alerts",
        isGranted = permissionState.hasNotifications,
        isRequired = true
    )

    Spacer(modifier = Modifier.height(48.dp))

    Button(
        onClick = onRequestPermissions,
        modifier = Modifier
            .fillMaxWidth()
            .height(80.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = SafeGreen
        )
    ) {
        Text(
            text = "Allow Access",
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
private fun PermissionCard(
    icon: ImageVector,
    title: String,
    description: String,
    isGranted: Boolean,
    isRequired: Boolean
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isGranted) {
                SafeGreenLight.copy(alpha = 0.2f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(
                        if (isGranted) SafeGreen else MaterialTheme.colorScheme.outline
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isGranted) Icons.Filled.CheckCircle else icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(32.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (isRequired) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Required",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarningOrange
                        )
                    }
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun OverlayContent(
    hasPermission: Boolean,
    onRequestOverlay: () -> Unit,
    onSkip: () -> Unit
) {
    Spacer(modifier = Modifier.height(48.dp))

    Icon(
        imageVector = Icons.Filled.Warning,
        contentDescription = null,
        tint = WarningOrange,
        modifier = Modifier.size(80.dp)
    )

    Spacer(modifier = Modifier.height(32.dp))

    Text(
        text = "One More Thing",
        style = MaterialTheme.typography.headlineLarge,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(16.dp))

    Text(
        text = "To show warnings DURING a call, we need permission to display over other apps.",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(16.dp))

    Text(
        text = "This lets us show a big red warning even while you're talking to a scammer.",
        style = MaterialTheme.typography.bodyMedium,
        color = SafeGreen,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(48.dp))

    Button(
        onClick = onRequestOverlay,
        modifier = Modifier
            .fillMaxWidth()
            .height(80.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = SafeGreen
        )
    ) {
        Text(
            text = "Allow Overlay",
            style = MaterialTheme.typography.labelLarge
        )
    }

    Spacer(modifier = Modifier.height(16.dp))

    OutlinedButton(
        onClick = onSkip,
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Text(
            text = "Skip for Now",
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
private fun SuccessContent(
    hasAllPermissions: Boolean,
    onComplete: () -> Unit
) {
    Spacer(modifier = Modifier.height(48.dp))

    Box(
        modifier = Modifier
            .size(120.dp)
            .clip(CircleShape)
            .background(SafeGreen),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(80.dp)
        )
    }

    Spacer(modifier = Modifier.height(32.dp))

    Text(
        text = if (hasAllPermissions) "You're Protected!" else "Almost Ready!",
        style = MaterialTheme.typography.displaySmall,
        color = SafeGreen,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(24.dp))

    Text(
        text = if (hasAllPermissions) {
            "Scam Shield is now watching your calls. We'll warn you if we detect anything suspicious."
        } else {
            "Scam Shield is set up with basic protection. You can enable more features in Settings."
        },
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(48.dp))

    Button(
        onClick = onComplete,
        modifier = Modifier
            .fillMaxWidth()
            .height(80.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = SafeGreen
        )
    ) {
        Text(
            text = "Start Protection",
            style = MaterialTheme.typography.labelLarge
        )
    }
}

private enum class OnboardingStep {
    WELCOME,
    PERMISSIONS,
    OVERLAY,
    SUCCESS
}
