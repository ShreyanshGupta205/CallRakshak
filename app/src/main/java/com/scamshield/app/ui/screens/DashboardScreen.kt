package com.scamshield.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

import com.scamshield.app.model.ThreatLevel

/**
 * CallRakshak Home Dashboard screen backed by real protection state & Room DB metrics.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    isProtectionEnabled: Boolean = true,
    detectionCount: Int = 0,
    latestThreatLevel: ThreatLevel? = null,
    isDefaultDialer: Boolean = false,
    onNavigateToStartCall: () -> Unit = {},
    onNavigateToDialer: () -> Unit = {},
    onNavigateToContacts: () -> Unit = {},
    onNavigateToCallHistory: () -> Unit = {},
    onNavigateToDemoMode: () -> Unit = {},
    onNavigateToScamAlert: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    onNavigateToHistory: () -> Unit = {},
    onNavigateToPrivacy: () -> Unit = {},
    onNavigateToDiagnostics: () -> Unit = {}
) {
    val scrollState = rememberScrollState()
    var showHowItWorksDialog by remember { mutableStateOf(false) }

    // How It Works Dialog
    if (showHowItWorksDialog) {
        HowItWorksDialog(onDismiss = { showHowItWorksDialog = false })
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "CallRakshak",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "On-Device Live Scam Guard",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurface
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
                .verticalScroll(scrollState)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Protection Status Card
            ProtectionStatusCard(
                isProtectionEnabled = isProtectionEnabled,
                detectionCount = detectionCount
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Trust Badges Row
            TrustBadgesRow()

            Spacer(modifier = Modifier.height(16.dp))

            // Privacy Status Card
            PrivacyStatusCard(onClick = onNavigateToPrivacy)

            Spacer(modifier = Modifier.height(16.dp))

            // Primary Action: Start Protected Call
            Button(
                onClick = onNavigateToStartCall,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF0D3B66)
                )
            ) {
                Icon(Icons.Default.Call, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Start / Join Protected Call",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Quick Actions
            Text(
                text = "CallRakshak Modules",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NavigationCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Science,
                    title = "Demo Mode",
                    subtitle = "Test offline rules",
                    onClick = onNavigateToDemoMode
                )

                NavigationCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Warning,
                    title = "Scam Alert",
                    subtitle = latestThreatLevel?.let { "Latest: ${it.displayName}" } ?: "No alerts yet",
                    onClick = onNavigateToScamAlert
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Navigation Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NavigationCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.History,
                    title = "History",
                    subtitle = if (detectionCount == 0) "No logs yet" else "$detectionCount logged",
                    onClick = onNavigateToHistory
                )

                NavigationCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Lock,
                    title = "Privacy Centre",
                    subtitle = "Your data",
                    onClick = onNavigateToPrivacy
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NavigationCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.GraphicEq,
                    title = "Audio Streams",
                    subtitle = "Live PCM & VAD",
                    onClick = onNavigateToDiagnostics
                )

                NavigationCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.AutoMirrored.Filled.Help,
                    title = "How It Works",
                    subtitle = "Learn more",
                    onClick = { showHowItWorksDialog = true }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            NavigationCard(
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Default.Dialpad,
                title = "Phone Dialer & Default App",
                subtitle = if (isDefaultDialer) {
                    "Active Default Phone App • Keypad & Telecom Calls"
                } else {
                    "Numeric Dial Pad, ROLE_DIALER & SIM Calls"
                },
                onClick = onNavigateToDialer
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NavigationCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Contacts,
                    title = "Contacts",
                    subtitle = "Local phonebook",
                    onClick = onNavigateToContacts
                )

                NavigationCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Call,
                    title = "Call History",
                    subtitle = "Recent SIM calls",
                    onClick = onNavigateToCallHistory
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Bottom info
            Text(
                text = "CallRakshak analyzes speech locally on your phone.\nNo cloud AI or transcript uploads.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ProtectionStatusCard(
    isProtectionEnabled: Boolean = true,
    detectionCount: Int = 0
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isProtectionEnabled) Color(0xFF00796B) else Color(0xFFB7410E)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Shield Icon with glow effect
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = if (isProtectionEnabled) "Protected" else "Paused",
                    modifier = Modifier.size(60.dp),
                    tint = Color.White
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = if (isProtectionEnabled) "PROTECTED" else "PROTECTION PAUSED",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Text(
                text = when {
                    !isProtectionEnabled -> "Enable protection in Settings to monitor live calls"
                    detectionCount > 0 -> "On-device AI active • $detectionCount alert(s) logged"
                    else -> "On-device protection active"
                },
                fontSize = 16.sp,
                color = Color.White.copy(alpha = 0.9f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun TrustBadgesRow() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TrustBadge(
            modifier = Modifier.weight(1f),
            icon = Icons.Default.PhoneAndroid,
            text = "On-Device AI"
        )
        TrustBadge(
            modifier = Modifier.weight(1f),
            icon = Icons.Default.Lock,
            text = "No Cloud STT"
        )
    }
}

@Composable
private fun TrustBadge(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    text: String
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun PrivacyStatusCard(onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF4CAF50).copy(alpha = 0.1f))
                    .padding(12.dp),
                tint = Color(0xFF4CAF50)
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Privacy Centre",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = Color(0xFF00796B)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "0 cloud AI uploads",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF00796B)
                    )
                }
                Text(
                    text = "Speech & scam analysis stay on your phone",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "View privacy details",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun NavigationCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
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
private fun HowItWorksDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "How CallRakshak Works",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Step 1
                HowItWorksStep(
                    number = "1",
                    title = "Two-Way Encrypted Calling",
                    description = "CallRakshak processes local microphone and remote caller audio independently."
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Step 2
                HowItWorksStep(
                    number = "2",
                    title = "On-Device Speech & Risk Engine",
                    description = "Local speech recognition and rule/context analysis check Hindi, English, and Hinglish patterns."
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Step 3
                HowItWorksStep(
                    number = "3",
                    title = "Instant Warning",
                    description = "If risky requests appear, CallRakshak warns you immediately and explains why."
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Privacy note
                Surface(
                    color = Color(0xFF4CAF50).copy(alpha = 0.1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = null,
                            tint = Color(0xFF4CAF50),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Speech recognition & scam analysis stay 100% on-device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF4CAF50)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Got It")
                }
            }
        }
    }
}

@Composable
private fun HowItWorksStep(
    number: String,
    title: String,
    description: String
) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
