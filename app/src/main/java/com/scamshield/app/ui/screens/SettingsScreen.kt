package com.scamshield.app.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.scamshield.app.BuildConfig
import com.scamshield.app.data.preferences.SensitivityLevel
import com.scamshield.app.data.preferences.UserPreferencesData
import com.scamshield.app.speech.SpeechEngineStatus
import com.scamshield.app.telecom.DefaultDialerRoleState
import com.scamshield.app.ui.theme.RakshakRadius
import com.scamshield.app.ui.theme.RakshakSpacing
import com.scamshield.app.ui.theme.ThemePreference

/**
 * Real Settings screen persisted via UserPreferencesRepository & live sherpa-onnx engine status.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    preferences: UserPreferencesData = UserPreferencesData(),
    engineReady: Boolean = true,
    engineMessage: String = "sherpa-onnx Whisper Tiny INT8 + Silero VAD v4 (on-device)",
    speechStatus: SpeechEngineStatus = SpeechEngineStatus(),
    onProtectionEnabledChange: (Boolean) -> Unit = {},
    onSensitivityLevelChange: (SensitivityLevel) -> Unit = {},
    onThemePreferenceChange: (ThemePreference) -> Unit = {},
    onSoundAlertsChange: (Boolean) -> Unit = {},
    onVibrationAlertsChange: (Boolean) -> Unit = {},
    onOverlayAlertsChange: (Boolean) -> Unit = {},
    onHighContrastChange: (Boolean) -> Unit = {},
    onTwoPartyConsentChange: (Boolean) -> Unit = {},
    onSaveCallDefaults: (displayName: String, liveKitUrl: String, tokenServerUrl: String) -> Unit = { _, _, _ -> },
    onVerifyEngine: () -> Unit = {},
    defaultDialerRoleState: DefaultDialerRoleState = DefaultDialerRoleState(),
    onRequestDefaultDialerIntent: () -> Intent? = { null },
    onDefaultDialerRoleResult: (Boolean) -> Unit = {},
    onRequestCallScreeningIntent: () -> Intent? = { null },
    onCallScreeningRoleResult: (Boolean) -> Unit = {},
    onOpenDefaultAppsSettings: () -> Intent? = { null },
    onOpenFullScreenIntentSettings: () -> Intent? = { null },
    onOpenPrivacyCentre: () -> Unit = {},
    onNavigateBack: () -> Unit = {}
) {
    val context = LocalContext.current
    var showDialerRoleDialog by remember { mutableStateOf(false) }

    val roleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        onDefaultDialerRoleResult(result.resultCode == Activity.RESULT_OK)
    }

    val screeningRoleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        onCallScreeningRoleResult(result.resultCode == Activity.RESULT_OK)
    }

    if (showDialerRoleDialog) {
        AlertDialog(
            onDismissRequest = { showDialerRoleDialog = false },
            title = { Text("Default Phone App Role") },
            text = {
                Text(
                    "Allow CallRakshak to handle system Phone intents (ACTION_DIAL / tel:) " +
                        "and Telecom calls as your Default Phone app.\n\n" +
                        "Live AI speech analysis remains restricted to supported VoIP calls; " +
                        "ordinary cellular call audio is not captured."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDialerRoleDialog = false
                        val roleIntent = onRequestDefaultDialerIntent()
                        if (roleIntent != null) {
                            runCatching { roleLauncher.launch(roleIntent) }.onFailure {
                                onOpenDefaultAppsSettings()?.let { fallback ->
                                    runCatching { context.startActivity(fallback) }
                                }
                            }
                        } else {
                            onOpenDefaultAppsSettings()?.let { fallback ->
                                runCatching { context.startActivity(fallback) }
                            }
                        }
                    }
                ) {
                    Text("Request Default Role")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialerRoleDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    var displayName by remember(preferences.displayName) { mutableStateOf(preferences.displayName) }
    var liveKitUrl by remember(preferences.liveKitServerUrl) { mutableStateOf(preferences.liveKitServerUrl) }
    var tokenUrl by remember(preferences.tokenServerUrl) { mutableStateOf(preferences.tokenServerUrl) }

    val sliderValue = when (preferences.sensitivityLevel) {
        SensitivityLevel.LOW -> 0f
        SensitivityLevel.BALANCED -> 0.34f
        SensitivityLevel.HIGH -> 0.67f
        SensitivityLevel.MAXIMUM -> 1f
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            SettingsSection(title = "Protection") {
                SettingsToggle(
                    icon = Icons.Default.Shield,
                    title = "Enable Protection",
                    subtitle = "Analyze live call transcripts locally for scams",
                    checked = preferences.isProtectionEnabled,
                    onCheckedChange = onProtectionEnabledChange
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Detection Sensitivity (${preferences.sensitivityLevel.displayName})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 8.dp, top = 8.dp)
                )
                Text(
                    text = preferences.sensitivityLevel.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
                )
                Slider(
                    value = sliderValue,
                    onValueChange = { value ->
                        val next = when {
                            value < 0.25f -> SensitivityLevel.LOW
                            value < 0.55f -> SensitivityLevel.BALANCED
                            value < 0.85f -> SensitivityLevel.HIGH
                            else -> SensitivityLevel.MAXIMUM
                        }
                        onSensitivityLevelChange(next)
                    },
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            SettingsSection(title = "On-Device AI Engine") {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (engineReady) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                            tint = if (engineReady) Color(0xFF4CAF50) else Color(0xFFFF9800)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = speechStatus.activeModelName,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = engineMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = onVerifyEngine,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Verify Offline ASR & VAD")
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            SettingsSection(title = "Calling Server Defaults") {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Default Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = liveKitUrl,
                        onValueChange = { liveKitUrl = it.trim() },
                        label = { Text("Default LiveKit WebSocket URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tokenUrl,
                        onValueChange = { tokenUrl = it.trim() },
                        label = { Text("Default Local Token Server URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSaveCallDefaults(displayName, liveKitUrl, tokenUrl)
                            Toast.makeText(context, "Calling defaults saved", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Calling Defaults")
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            SettingsSection(title = "Default Phone App") {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (defaultDialerRoleState.isDefaultDialer) {
                                Icons.Default.CheckCircle
                            } else {
                                Icons.Default.PhoneAndroid
                            },
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                            tint = if (defaultDialerRoleState.isDefaultDialer) {
                                Color(0xFF4CAF50)
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (defaultDialerRoleState.isDefaultDialer) {
                                    "CallRakshak (Active Default)"
                                } else {
                                    "Not Default Phone App"
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = defaultDialerRoleState.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    defaultDialerRoleState.lastResultNote?.let { note ->
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (!defaultDialerRoleState.isDefaultDialer && defaultDialerRoleState.isRoleSupported) {
                        Button(
                            onClick = { showDialerRoleDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Set as Default Phone App")
                        }
                    }

                    if (defaultDialerRoleState.isCallScreeningSupported && !defaultDialerRoleState.isCallScreeningHeld) {
                        Button(
                            onClick = {
                                val intent = onRequestCallScreeningIntent()
                                if (intent != null) {
                                    runCatching { screeningRoleLauncher.launch(intent) }.onFailure {
                                        onOpenDefaultAppsSettings()?.let { fallback ->
                                            runCatching { context.startActivity(fallback) }
                                        }
                                    }
                                } else {
                                    onOpenDefaultAppsSettings()?.let { fallback ->
                                        runCatching { context.startActivity(fallback) }
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Enable Caller ID & Spam Screening")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val intent = onOpenDefaultAppsSettings()
                            if (intent != null) {
                                runCatching { context.startActivity(intent) }.onFailure {
                                    Toast.makeText(
                                        context,
                                        "Unable to open System Default Apps Settings",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Open System Default Apps Settings")
                    }

                    if (defaultDialerRoleState.isDefaultDialer && !defaultDialerRoleState.canUseFullScreenIntent) {
                        OutlinedButton(
                            onClick = {
                                onOpenFullScreenIntentSettings()?.let { fsi ->
                                    runCatching { context.startActivity(fsi) }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Enable Lockscreen Call Alerts")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val appInfo = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { context.startActivity(appInfo) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Manage System App Permissions")
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            SettingsSection(title = "Appearance & Theme") {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
                ) {
                    Text(
                        text = "Choose how CallRakshak looks across all screens",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
                    ) {
                        ThemePreference.entries.forEach { option ->
                            FilterChip(
                                selected = preferences.themePreference == option,
                                onClick = { onThemePreferenceChange(option) },
                                label = { Text(option.label) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            SettingsSection(title = "Alerts") {
                SettingsToggle(
                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                    title = "Sound Alerts",
                    subtitle = "Play warning sounds",
                    checked = preferences.soundOnAlert,
                    onCheckedChange = onSoundAlertsChange
                )

                SettingsToggle(
                    icon = Icons.Default.Vibration,
                    title = "Vibration Alerts",
                    subtitle = "Vibrate on detection",
                    checked = preferences.vibrateOnAlert,
                    onCheckedChange = onVibrationAlertsChange
                )

                SettingsToggle(
                    icon = Icons.Default.Fullscreen,
                    title = "Overlay Alerts",
                    subtitle = "Show full-screen warnings",
                    checked = preferences.showOverlayAlerts,
                    onCheckedChange = onOverlayAlertsChange
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            SettingsSection(title = "Accessibility & Compliance") {
                SettingsToggle(
                    icon = Icons.Default.Contrast,
                    title = "High Contrast Mode",
                    subtitle = "Improved visibility",
                    checked = preferences.highContrastMode,
                    onCheckedChange = onHighContrastChange
                )

                SettingsToggle(
                    icon = Icons.Default.Gavel,
                    title = "Two-Party Consent Beep",
                    subtitle = "Periodic audio disclosure cue during protected calls",
                    checked = preferences.twoPartyConsentBeep,
                    onCheckedChange = onTwoPartyConsentChange
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            SettingsSection(title = "About") {
                SettingsItem(
                    icon = Icons.Default.Info,
                    title = "Version",
                    subtitle = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
                )

                SettingsItem(
                    icon = Icons.Default.Code,
                    title = "Open Source Repository",
                    subtitle = "github.com/ShreyanshGupta205/CallRakshak",
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://github.com/ShreyanshGupta205/CallRakshak")
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }.onFailure {
                            Toast.makeText(
                                context,
                                "https://github.com/ShreyanshGupta205/CallRakshak",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                )

                SettingsItem(
                    icon = Icons.Default.Lock,
                    title = "Privacy Architecture & Data",
                    subtitle = "On-device Whisper ASR & risk scoring • Open Privacy Centre",
                    onClick = onOpenPrivacyCentre
                )
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(bottom = 12.dp)
    )
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            content = content
        )
    }
}

@Composable
private fun SettingsToggle(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun SettingsItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null
) {
    val rowModifier = if (onClick != null) {
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(12.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .padding(12.dp)
    }
    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
