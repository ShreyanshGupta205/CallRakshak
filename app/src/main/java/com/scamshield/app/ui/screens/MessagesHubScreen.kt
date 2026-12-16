package com.scamshield.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.scamshield.app.ui.components.BannerTone
import com.scamshield.app.ui.components.EmptyState
import com.scamshield.app.ui.components.PrimaryButton
import com.scamshield.app.ui.components.WarningBanner
import com.scamshield.app.ui.theme.RakshakRadius
import com.scamshield.app.ui.theme.RakshakSpacing

/**
 * Messages tab entry screen: discloses Android SMS inbox access honestly (no ROLE_SMS)
 * until the full offline paste/share scam scanner lands in Phase UI-4.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesHubScreen(
    onOpenDemoMode: () -> Unit = {},
    onOpenPrivacyCentre: () -> Unit = {}
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Messages", fontWeight = FontWeight.Bold) }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = RakshakSpacing.md),
            verticalArrangement = Arrangement.spacedBy(RakshakSpacing.md),
            contentPadding = PaddingValues(top = RakshakSpacing.xs, bottom = 92.dp)
        ) {
            item {
                WarningBanner(
                    title = "No SMS Inbox Access",
                    reason = "CallRakshak is your Default Phone app (ROLE_DIALER), not a default SMS app. It does not request READ_SMS or display your private SMS inbox.",
                    tone = BannerTone.INFO
                )
            }

            item {
                EmptyState(
                    icon = Icons.AutoMirrored.Filled.Message,
                    title = "Offline Message Scanner Coming Next",
                    subtitle = "In Phase UI-4 you can paste or share suspicious SMS and phishing links here for 100% offline Hinglish/English analysis."
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)) {
                    PrimaryButton(
                        text = "Test Scam Phrases in Demo Mode",
                        icon = Icons.Default.Science,
                        onClick = onOpenDemoMode
                    )
                    OutlinedButton(
                        onClick = onOpenPrivacyCentre,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(RakshakRadius.md)
                    ) {
                        androidx.compose.material3.Icon(Icons.Default.Lock, contentDescription = null)
                        androidx.compose.foundation.layout.Spacer(Modifier.padding(start = RakshakSpacing.xs))
                        Text("Open Privacy Centre")
                    }
                }
            }
        }
    }
}
