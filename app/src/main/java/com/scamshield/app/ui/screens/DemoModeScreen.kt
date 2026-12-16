package com.scamshield.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.ui.theme.DangerRed
import com.scamshield.app.ui.theme.RakshakIndigo
import com.scamshield.app.ui.theme.SafeGreen
import com.scamshield.app.ui.theme.WarningOrange
import com.scamshield.app.ui.viewmodel.DemoModeViewModel

/**
 * Interactive offline Demo Mode screen.
 * Uses the local PatternMatcher + ThreatClassifier on sample or custom text;
 * explicitly labeled as a local simulation (not live WebRTC/sherpa-onnx audio).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DemoModeScreen(
    onNavigateBack: () -> Unit,
    onOpenAlertPreview: (ScamAlertUiModel) -> Unit,
    viewModel: DemoModeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startLiveMicCheck()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Demo Mode", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Science,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Interactive Local Engine Sandbox: speak into your phone mic (offline Whisper + VAD) or run sample text below. Live two-way calls use WebRTC VoIP.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Speak to Test Offline AI Model",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = uiState.micStatusMessage +
                            (uiState.lastMicLatencyMs?.let { " (Whisper ${it}ms)" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Single-phone microphone check only (does not capture ordinary SIM calls).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    uiState.micErrorMessage?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = DangerRed
                        )
                    }
                    Button(
                        onClick = {
                            if (uiState.isMicListening) {
                                viewModel.stopLiveMicCheck()
                            } else {
                                val hasMic = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasMic) {
                                    viewModel.startLiveMicCheck()
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        enabled = !uiState.isMicProcessing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (uiState.isMicListening) DangerRed else SafeGreen
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        when {
                            uiState.isMicProcessing -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Transcribing Offline...")
                            }
                            uiState.isMicListening -> {
                                Icon(Icons.Default.Stop, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Stop Mic & Analyze Now")
                            }
                            else -> {
                                Icon(Icons.Default.Mic, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Start Live Mic AI Check")
                            }
                        }
                    }
                }
            }

            Text(
                text = "Choose a Test Scenario",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                viewModel.scenarios.forEach { scenario ->
                    FilterChip(
                        selected = uiState.selectedScenarioId == scenario.id,
                        onClick = { viewModel.selectScenario(scenario) },
                        label = {
                            Text("${scenario.title} — ${scenario.subtitle}")
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = uiState.speaker == "CALLER",
                    onClick = { viewModel.updateSpeaker("CALLER") },
                    label = { Text("Speaker: CALLER") }
                )
                FilterChip(
                    selected = uiState.speaker == "USER",
                    onClick = { viewModel.updateSpeaker("USER") },
                    label = { Text("Speaker: USER") }
                )
            }

            OutlinedTextField(
                value = uiState.transcriptInput,
                onValueChange = { viewModel.updateTranscript(it) },
                label = { Text("Sample Conversation Text") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = { viewModel.runLocalAnalysis(saveToHistory = true, notifyOnRisk = true) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RakshakIndigo)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Run Local Scam Check", fontWeight = FontWeight.Bold)
            }

            if (uiState.hasRunAnalysis) {
                val badgeColor = when (uiState.lastThreatLevel) {
                    ThreatLevel.CRITICAL, ThreatLevel.HIGH -> DangerRed
                    ThreatLevel.MEDIUM -> WarningOrange
                    else -> SafeGreen
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = badgeColor.copy(alpha = 0.12f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Result: ${uiState.lastThreatLevel.name} (Score ${(uiState.lastScore * 100).toInt()}%)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor
                        )
                        Text(
                            text = "Category: ${uiState.lastCategory}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = uiState.lastReason,
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (uiState.matchedIndicators.isNotEmpty()) {
                            Text(
                                text = "Indicators: ${uiState.matchedIndicators.joinToString(", ")}",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = { onOpenAlertPreview(viewModel.toAlertModel()) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open Scam Alert Screen")
                }
            }
        }
    }
}
