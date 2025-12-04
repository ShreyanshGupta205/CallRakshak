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
 * Settings screen for configuring protection options.
 * Includes:
 * - Protection toggle
 * - Sensitivity level selector
 * - Alert preferences
 * - Data management options
 * - Accessibility settings
 *
 * Full implementation will be added in LAYER 5: ALERT SYSTEM.
 */
@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground
        )

        Text(
            text = "Adjust your protection settings",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 16.dp)
        )

        // TODO: Add protection toggle
        // TODO: Add sensitivity slider
        // TODO: Add alert preferences
        // TODO: Add data management section
        // TODO: Add accessibility options
    }
}
