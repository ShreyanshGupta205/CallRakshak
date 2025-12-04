package com.scamshield.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * History screen showing past detections.
 * Displays:
 * - List of past detections
 * - Filtering by threat level
 * - Detection details on tap
 * - Option to delete history
 *
 * Full implementation will be added in LAYER 5: ALERT SYSTEM.
 */
@Composable
fun HistoryScreen(
    onNavigateBack: () -> Unit = {},
    onDetectionClick: (Long) -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Text(
            text = "Call History",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground
        )

        Text(
            text = "Past scam detections",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 16.dp)
        )

        // TODO: Add detection list
        // TODO: Add filtering options
        // TODO: Add empty state
        // TODO: Add delete all option
    }
}
