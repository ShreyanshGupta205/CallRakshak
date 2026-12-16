package com.scamshield.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.scamshield.app.audio.StreamMetrics
import com.scamshield.app.ui.theme.RakshakIndigo
import com.scamshield.app.ui.theme.RakshakTeal
import com.scamshield.app.ui.theme.SafeGreen
import com.scamshield.app.ui.viewmodel.AudioDiagnosticsViewModel

/**
 * Live diagnostic screen inspecting real Stream A (local mic), Stream B (remote WebRTC),
 * and on-device sherpa-onnx speech recognition metrics.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioDiagnosticsScreen(
    onNavigateBack: () -> Unit,
    viewModel: AudioDiagnosticsViewModel = hiltViewModel()
) {
    val diag by viewModel.diagnostics.collectAsState()
    val speechStatus by viewModel.speechStatus.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Audio Stream Diagnostics", fontWeight = FontWeight.Bold) },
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
            StreamDiagnosticCard(
                title = "STREAM A — Local Microphone (USER)",
                icon = Icons.Default.Mic,
                accentColor = RakshakTeal,
                metrics = diag.localStream
            )

            StreamDiagnosticCard(
                title = "STREAM B — Remote WebRTC Audio (CALLER)",
                icon = Icons.Default.PhoneInTalk,
                accentColor = RakshakIndigo,
                metrics = diag.remoteStream
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, tint = SafeGreen)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "ON-DEVICE SPEECH & VAD ENGINE",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = SafeGreen
                        )
                    }
                    DiagnosticRow("Model", speechStatus.activeModelName)
                    DiagnosticRow("Status", if (speechStatus.isInitialized) "READY" else "IDLE")
                    DiagnosticRow("USER Utterances", speechStatus.userUtteranceCount.toString())
                    DiagnosticRow("CALLER Utterances", speechStatus.callerUtteranceCount.toString())
                    DiagnosticRow("Last ASR Latency", "${speechStatus.lastInferenceLatencyMs} ms")
                    speechStatus.errorMessage?.let { err ->
                        DiagnosticRow("Error", err)
                    }
                }
            }

            OutlinedButton(
                onClick = { viewModel.clearBuffers() },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Clear In-Memory Audio Buffers")
            }
        }
    }
}

@Composable
private fun StreamDiagnosticCard(
    title: String,
    icon: ImageVector,
    accentColor: Color,
    metrics: StreamMetrics
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = accentColor)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }

            DiagnosticRow("Processing Status", metrics.status.name)
            DiagnosticRow("Frames Received", metrics.framesReceived.toString())
            DiagnosticRow("Stale Frames Dropped", metrics.framesDropped.toString())
            DiagnosticRow(
                "Sample Rate",
                if (metrics.inputSampleRateHz > 0) {
                    "${metrics.inputSampleRateHz} Hz (${metrics.inputChannels}ch) -> ${metrics.outputSampleRateHz} Hz mono"
                } else {
                    "Waiting -> ${metrics.outputSampleRateHz} Hz mono"
                }
            )
            DiagnosticRow("Audio RMS Level", "${(metrics.audioLevel * 100).toInt()}%")

            LinearProgressIndicator(
                progress = { metrics.audioLevel.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                color = accentColor
            )
        }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold
        )
    }
}
