package com.scamshield.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.scamshield.app.ui.theme.SafeGreen
import com.scamshield.app.ui.theme.StatusDisabled

/**
 * Shows current protection status (ON/OFF).
 * Large, obvious indicator for elderly users.
 *
 * Full implementation will be added in LAYER 5: ALERT SYSTEM.
 */
@Composable
fun ProtectionStatus(
    isEnabled: Boolean,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit = {}
) {
    Column(
        modifier = modifier.padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(120.dp)
                .clip(CircleShape)
                .background(if (isEnabled) SafeGreen else StatusDisabled),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (isEnabled) "ON" else "OFF",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onPrimary
            )
        }

        Text(
            text = if (isEnabled) "Protection Active" else "Protection Disabled",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 16.dp)
        )

        // TODO: Add tap to toggle functionality
        // TODO: Add animation for state changes
        // TODO: Add pulsing animation when monitoring
    }
}
