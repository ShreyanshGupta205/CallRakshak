package com.scamshield.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.scamshield.app.model.ThreatLevel

/**
 * Visual threat meter showing current call risk level.
 * Large, easy to understand gauge for elderly users.
 *
 * Full implementation will be added in LAYER 5: ALERT SYSTEM.
 */
@Composable
fun ThreatMeter(
    threatLevel: ThreatLevel,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = threatLevel.displayName,
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground
        )

        Text(
            text = threatLevel.description,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )

        // TODO: Add circular gauge visualization
        // TODO: Add animated color transitions
        // TODO: Add score percentage display
    }
}
