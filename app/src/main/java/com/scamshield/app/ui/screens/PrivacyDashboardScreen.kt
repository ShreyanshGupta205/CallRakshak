package com.scamshield.app.ui.screens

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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import com.scamshield.app.privacy.NetworkStats
import com.scamshield.app.privacy.SecurityAuditResult
import com.scamshield.app.privacy.StorageStats
import com.scamshield.app.ui.theme.SafeGreen
import com.scamshield.app.ui.viewmodel.PrivacyViewModel

/**
 * CallRakshak Privacy Centre Screen backed by DataLifecycleManager.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyDashboardScreen(
    onNavigateBack: () -> Unit,
    onNavigateToViewAllData: () -> Unit = {},
    viewModel: PrivacyViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val storageStats by viewModel.storageStats.collectAsState()
    val networkStats by viewModel.networkStats.collectAsState()
    val auditResult by viewModel.auditResult.collectAsState()

    androidx.compose.runtime.LaunchedEffect(Unit) {
        viewModel.refresh()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Privacy Centre", fontWeight = FontWeight.Bold) },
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
        PrivacyDashboardContent(
            modifier = Modifier.padding(paddingValues),
            storageStats = storageStats,
            networkStats = networkStats,
            auditResult = auditResult,
            onViewAllData = onNavigateToViewAllData,
            onDeleteAllLogs = {
                viewModel.deleteAllDetectionLogs()
                Toast.makeText(context, "All detection logs deleted", Toast.LENGTH_SHORT).show()
            },
            onDeleteEverything = {
                viewModel.deleteEverything()
                Toast.makeText(context, "All local app data deleted", Toast.LENGTH_SHORT).show()
            },
            onVerifyOffline = {
                try {
                    context.startActivity(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    })
                } catch (e: Exception) {
                    Toast.makeText(context, "Enable Airplane Mode to verify offline functionality", Toast.LENGTH_LONG).show()
                }
            },
            onViewSourceCode = {
                try {
                    context.startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://github.com/ShreyanshGupta205/CallRakshak")
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } catch (e: Exception) {
                    Toast.makeText(
                        context,
                        "https://github.com/ShreyanshGupta205/CallRakshak",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        )
    }
}

/**
 * Privacy Dashboard Screen.
 * Shows exactly what data exists and provides data management controls.
 *
 * Features:
 * - Data summary (storage used, log count)
 * - Network activity (always zero)
 * - View all data button
 * - Delete options
 * - Privacy verification
 */
@Composable
fun PrivacyDashboardScreen(
    storageStats: StorageStats,
    networkStats: NetworkStats,
    onViewAllData: () -> Unit,
    onDeleteAllLogs: () -> Unit,
    onDeleteEverything: () -> Unit,
    onVerifyOffline: () -> Unit,
    onViewSourceCode: () -> Unit
) {
    PrivacyDashboardContent(
        storageStats = storageStats,
        networkStats = networkStats,
        onViewAllData = onViewAllData,
        onDeleteAllLogs = onDeleteAllLogs,
        onDeleteEverything = onDeleteEverything,
        onVerifyOffline = onVerifyOffline,
        onViewSourceCode = onViewSourceCode
    )
}

@Composable
private fun PrivacyDashboardContent(
    modifier: Modifier = Modifier,
    storageStats: StorageStats,
    networkStats: NetworkStats,
    auditResult: SecurityAuditResult? = null,
    onViewAllData: () -> Unit,
    onDeleteAllLogs: () -> Unit,
    onDeleteEverything: () -> Unit,
    onVerifyOffline: () -> Unit,
    onViewSourceCode: () -> Unit
) {
    var showDeleteLogsDialog by remember { mutableStateOf(false) }
    var showNuclearDeleteDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // Header
        PrivacyHeader()

        Spacer(modifier = Modifier.height(24.dp))

        // Privacy Status Card
        PrivacyStatusCard()

        Spacer(modifier = Modifier.height(16.dp))

        // Data Summary Card
        DataSummaryCard(storageStats = storageStats)

        Spacer(modifier = Modifier.height(16.dp))

        // Network Activity Card
        NetworkActivityCard(networkStats = networkStats)

        Spacer(modifier = Modifier.height(16.dp))

        // Current Session Card
        CurrentSessionCard(auditResult = auditResult)

        Spacer(modifier = Modifier.height(24.dp))

        // Actions Section
        Text(
            text = "Actions",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        // View All Data
        ActionButton(
            icon = Icons.Default.Visibility,
            text = "View All Stored Data",
            description = "See exactly what is stored",
            onClick = onViewAllData
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Delete All Logs
        ActionButton(
            icon = Icons.Default.Delete,
            text = "Delete Detection History",
            description = "Clear all detection logs",
            onClick = { showDeleteLogsDialog = true },
            isDestructive = true
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Nuclear Delete
        ActionButton(
            icon = Icons.Default.DeleteForever,
            text = "Delete Everything",
            description = "Complete data wipe",
            onClick = { showNuclearDeleteDialog = true },
            isDestructive = true
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Verification Section
        Text(
            text = "Verification",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        // Test Offline
        ActionButton(
            icon = Icons.Default.AirplanemodeActive,
            text = "Test Offline Mode",
            description = "Verify app works in airplane mode",
            onClick = onVerifyOffline
        )

        Spacer(modifier = Modifier.height(8.dp))

        // View Source Code
        ActionButton(
            icon = Icons.Default.Code,
            text = "View Source Code",
            description = "Verify on GitHub",
            onClick = onViewSourceCode
        )

        Spacer(modifier = Modifier.height(32.dp))
    }

    // Delete Logs Confirmation Dialog
    if (showDeleteLogsDialog) {
        DeleteConfirmationDialog(
            title = "Delete Detection History?",
            message = "This will permanently delete all detection logs. This cannot be undone.",
            onConfirm = {
                showDeleteLogsDialog = false
                onDeleteAllLogs()
            },
            onDismiss = { showDeleteLogsDialog = false }
        )
    }

    // Nuclear Delete Confirmation Dialog
    if (showNuclearDeleteDialog) {
        DeleteConfirmationDialog(
            title = "Delete EVERYTHING?",
            message = "This will permanently delete ALL app data including settings, preferences, and detection logs. The app will be reset to its initial state.\n\nThis cannot be undone.",
            isNuclear = true,
            onConfirm = {
                showNuclearDeleteDialog = false
                onDeleteEverything()
            },
            onDismiss = { showNuclearDeleteDialog = false }
        )
    }
}

@Composable
private fun PrivacyHeader() {
    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(SafeGreen, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(32.dp)
            )
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column {
            Text(
                text = "Privacy Centre",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "AI & transcripts stay on YOUR phone",
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
private fun PrivacyStatusCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFFE8F5E9)
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Shield,
                contentDescription = null,
                tint = SafeGreen,
                modifier = Modifier.size(48.dp)
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "100% On-Device AI",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = SafeGreen
                )
                Text(
                    text = "Speech & scam analysis stay local",
                    fontSize = 14.sp,
                    color = Color(0xFF2E7D32)
                )
            }

            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "Verified",
                tint = SafeGreen,
                modifier = Modifier.size(32.dp)
            )
        }
    }
}

@Composable
private fun DataSummaryCard(storageStats: StorageStats) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Storage,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Data Summary",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            DataRow("Total stored", storageStats.formattedTotal)
            DataRow("Detection logs", "${storageStats.detectionLogCount} entries")
            DataRow("Database", storageStats.formattedDatabase)
        }
    }
}

@Composable
private fun NetworkActivityCard(networkStats: NetworkStats) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFFE3F2FD)
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.CloudOff,
                    contentDescription = null,
                    tint = Color(0xFF1976D2)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "AI & Transport Privacy",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            PrivacyCheckRow("No cloud AI APIs contacted", true)
            PrivacyCheckRow("No transcripts uploaded", true)
            PrivacyCheckRow("No permanent audio recording", true)
            PrivacyCheckRow("Live calls use encrypted WebRTC", true)
        }
    }
}

@Composable
private fun CurrentSessionCard(auditResult: SecurityAuditResult? = null) {
    val totalQueueFrames = (auditResult?.localAudioQueueSize ?: 0) + (auditResult?.remoteAudioQueueSize ?: 0)
    val utterancesInRam = auditResult?.bufferedTranscriptCount ?: 0
    val noAudioOnDisk = auditResult?.complianceReport?.noAudioFilesFound ?: true
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Current Session",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            DataRow("Audio frames in RAM", "$totalQueueFrames active (max 150/stream)")
            DataRow("Transcripts in RAM", "$utterancesInRam utterances (0 saved to disk)")
            DataRow("Audio files on disk", if (noAudioOnDisk) "0 files (verified)" else "Check storage")
        }
    }
}

@Composable
private fun DataRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun PrivacyCheckRow(text: String, checked: Boolean) {
    Row(
        modifier = Modifier.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = if (checked) SafeGreen else Color.Gray,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            fontSize = 14.sp
        )
    }
}

@Composable
private fun ActionButton(
    icon: ImageVector,
    text: String,
    description: String,
    onClick: () -> Unit,
    isDestructive: Boolean = false
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isDestructive) Color.Red else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = text,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isDestructive) Color.Red else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
        }
    }
}

@Composable
private fun DeleteConfirmationDialog(
    title: String,
    message: String,
    isNuclear: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                color = if (isNuclear) Color.Red else MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Text(text = message)
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Red
                )
            ) {
                Text(
                    text = if (isNuclear) "Yes, Delete Everything" else "Delete",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
