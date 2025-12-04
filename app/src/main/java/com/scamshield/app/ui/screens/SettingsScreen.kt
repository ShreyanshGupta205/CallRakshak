package com.scamshield.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import java.io.File

/**
 * Settings screen for configuring protection options.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit = {}
) {
    val context = LocalContext.current

    // Settings state
    var protectionEnabled by remember { mutableStateOf(true) }
    var sensitivityLevel by remember { mutableFloatStateOf(0.5f) }
    var soundAlerts by remember { mutableStateOf(true) }
    var vibrationAlerts by remember { mutableStateOf(true) }
    var overlayAlerts by remember { mutableStateOf(true) }
    var highContrastMode by remember { mutableStateOf(true) }
    var twoPartyConsent by remember { mutableStateOf(false) }

    // Check if Gemma model is installed
    val modelInstalled = remember {
        checkGemmaModelInstalled(context)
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
            // Protection Section
            SettingsSection(title = "Protection") {
                SettingsToggle(
                    icon = Icons.Default.Shield,
                    title = "Enable Protection",
                    subtitle = "Monitor calls for scams",
                    checked = protectionEnabled,
                    onCheckedChange = { protectionEnabled = it }
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Sensitivity Slider
                Text(
                    text = "Detection Sensitivity",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 8.dp, top = 8.dp)
                )
                Text(
                    text = when {
                        sensitivityLevel < 0.33f -> "Low - Fewer alerts, may miss some scams"
                        sensitivityLevel < 0.66f -> "Balanced - Recommended setting"
                        else -> "High - More alerts, catches everything"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
                )
                Slider(
                    value = sensitivityLevel,
                    onValueChange = { sensitivityLevel = it },
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // AI Model Section
            SettingsSection(title = "AI Model (Gemma 2B)") {
                AiModelStatus(
                    isInstalled = modelInstalled,
                    context = context
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Alerts Section
            SettingsSection(title = "Alerts") {
                SettingsToggle(
                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                    title = "Sound Alerts",
                    subtitle = "Play warning sounds",
                    checked = soundAlerts,
                    onCheckedChange = { soundAlerts = it }
                )

                SettingsToggle(
                    icon = Icons.Default.Vibration,
                    title = "Vibration Alerts",
                    subtitle = "Vibrate on detection",
                    checked = vibrationAlerts,
                    onCheckedChange = { vibrationAlerts = it }
                )

                SettingsToggle(
                    icon = Icons.Default.Fullscreen,
                    title = "Overlay Alerts",
                    subtitle = "Show full-screen warnings",
                    checked = overlayAlerts,
                    onCheckedChange = { overlayAlerts = it }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Accessibility Section
            SettingsSection(title = "Accessibility") {
                SettingsToggle(
                    icon = Icons.Default.Contrast,
                    title = "High Contrast Mode",
                    subtitle = "Improved visibility",
                    checked = highContrastMode,
                    onCheckedChange = { highContrastMode = it }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Legal Section
            SettingsSection(title = "Legal Compliance") {
                SettingsToggle(
                    icon = Icons.Default.Gavel,
                    title = "Two-Party Consent Beep",
                    subtitle = "For CA, CT, FL, IL, MD, MA, MI, MT, NH, PA, WA",
                    checked = twoPartyConsent,
                    onCheckedChange = { twoPartyConsent = it }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // About Section
            SettingsSection(title = "About") {
                SettingsItem(
                    icon = Icons.Default.Info,
                    title = "Version",
                    subtitle = "1.0.0"
                )

                SettingsItem(
                    icon = Icons.Default.Code,
                    title = "Open Source",
                    subtitle = "View on GitHub"
                )

                SettingsItem(
                    icon = Icons.Default.Lock,
                    title = "Privacy Policy",
                    subtitle = "100% on-device, no data collection"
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
    subtitle: String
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
    }
}

@Composable
private fun AiModelStatus(
    isInstalled: Boolean,
    context: Context
) {
    var showInstructions by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.padding(12.dp)
    ) {
        // Status indicator
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isInstalled) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = if (isInstalled) Color(0xFF4CAF50) else Color(0xFFFF9800)
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isInstalled) "Model Installed" else "Model Not Found",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = if (isInstalled)
                        "Advanced AI scam detection active"
                    else
                        "Using keyword detection only",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!isInstalled) {
            Spacer(modifier = Modifier.height(12.dp))

            // Info card
            Surface(
                color = Color(0xFFFF9800).copy(alpha = 0.1f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Keyword detection is working!",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "For enhanced AI detection, install the Gemma 2B model (~1.5GB). This is optional.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = { showInstructions = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("How to Install AI Model")
            }
        }

        // Instructions dialog
        if (showInstructions) {
            AlertDialog(
                onDismissRequest = { showInstructions = false },
                title = {
                    Text("Install Gemma 2B Model")
                },
                text = {
                    Column {
                        Text(
                            "To enable advanced AI detection:",
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        Text("1. Download the Gemma 2B INT4 model from Google AI:")
                        Spacer(modifier = Modifier.height(4.dp))

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "kaggle.com/models/google/gemma-2",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(8.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text("2. Rename the file to:")
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "gemma-2b-it-cpu-int4.bin",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(8.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text("3. Copy the file to:")
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "Android/data/com.scamshield.app/files/",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(8.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text("4. Restart the app")

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Note: The app works without the model using keyword detection.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        // Copy path to clipboard
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = ClipData.newPlainText("Model Path", "Android/data/com.scamshield.app/files/")
                        clipboard.setPrimaryClip(clip)
                        Toast.makeText(context, "Path copied to clipboard", Toast.LENGTH_SHORT).show()
                        showInstructions = false
                    }) {
                        Text("Copy Path")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showInstructions = false }) {
                        Text("Close")
                    }
                }
            )
        }
    }
}

/**
 * Check if Gemma model file exists in any supported location.
 * Mirrors GemmaModelManager.getAvailableModelPath() logic.
 */
private fun checkGemmaModelInstalled(context: Context): Boolean {
    val modelFilename = "gemma-2b-it-gpu-int4.bin"
    val minSize = 500 * 1024 * 1024L // At least 500MB

    val possiblePaths = listOf(
        File(context.filesDir, modelFilename).absolutePath,
        "/data/local/tmp/scamshield/$modelFilename",
        context.getExternalFilesDir(null)?.let { File(it, modelFilename).absolutePath }
    )

    return possiblePaths.filterNotNull().any { path ->
        val file = File(path)
        file.exists() && file.length() > minSize
    }
}
