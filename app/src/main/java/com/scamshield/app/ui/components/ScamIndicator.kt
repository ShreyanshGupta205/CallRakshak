package com.scamshield.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.scamshield.app.model.ScamType

/**
 * Displays the detected scam type with explanation.
 * Uses simple language and clear icons for elderly users.
 *
 * Features:
 * - Icon specific to each scam type
 * - Clear warning message
 * - "Learn more" dialog with detailed info
 */
@Composable
fun ScamIndicator(
    scamType: ScamType,
    modifier: Modifier = Modifier
) {
    var showLearnMoreDialog by remember { mutableStateOf(false) }

    // Learn More Dialog
    if (showLearnMoreDialog) {
        LearnMoreDialog(
            scamType = scamType,
            onDismiss = { showLearnMoreDialog = false }
        )
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            // Header with icon
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Scam type icon
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = getScamTypeIcon(scamType),
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column {
                    Text(
                        text = scamType.displayName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = scamType.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Warning message
            Surface(
                color = MaterialTheme.colorScheme.error,
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = scamType.warningMessage,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Learn more button
            OutlinedButton(
                onClick = { showLearnMoreDialog = true },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Learn More About This Scam")
            }
        }
    }
}

/**
 * Returns an appropriate icon for each scam type.
 */
private fun getScamTypeIcon(scamType: ScamType): ImageVector {
    return when (scamType) {
        ScamType.IRS_TAX -> Icons.Default.AccountBalance
        ScamType.SOCIAL_SECURITY -> Icons.Default.Badge
        ScamType.TECH_SUPPORT -> Icons.Default.Computer
        ScamType.GRANDPARENT -> Icons.Default.Elderly
        ScamType.LOTTERY_PRIZE -> Icons.Default.CardGiftcard
        ScamType.BANK_FRAUD -> Icons.Default.CreditCard
        ScamType.MEDICARE -> Icons.Default.LocalHospital
        ScamType.CHARITY -> Icons.Default.VolunteerActivism
        ScamType.UTILITY -> Icons.Default.Bolt
        ScamType.ROMANCE -> Icons.Default.Favorite
        ScamType.INVESTMENT -> Icons.AutoMirrored.Filled.TrendingUp
        ScamType.UNKNOWN -> Icons.AutoMirrored.Filled.HelpOutline
    }
}

/**
 * Dialog with detailed information about the scam type.
 */
@Composable
private fun LearnMoreDialog(
    scamType: ScamType,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = getScamTypeIcon(scamType),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = scamType.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Scam-specific information
                Text(
                    text = "How This Scam Works:",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = getScamDescription(scamType),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Red flags
                Text(
                    text = "Red Flags to Watch For:",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(8.dp))

                getScamRedFlags(scamType).forEach { redFlag ->
                    Row(
                        modifier = Modifier.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Flag,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = redFlag,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // What to do
                Surface(
                    color = Color(0xFF4CAF50).copy(alpha = 0.1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "What to Do:",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF4CAF50)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Hang up immediately. Do not give any personal information. Report the call to the FTC.",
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

/**
 * Returns detailed description for each scam type.
 */
private fun getScamDescription(scamType: ScamType): String {
    return when (scamType) {
        ScamType.IRS_TAX -> "Scammers pretend to be from the IRS and claim you owe back taxes. They threaten arrest, deportation, or license suspension if you don't pay immediately. The real IRS always contacts you by mail first."
        ScamType.SOCIAL_SECURITY -> "Callers claim your Social Security number has been 'suspended' due to suspicious activity. They demand payment or personal information to 'reactivate' it. Social Security numbers cannot be suspended."
        ScamType.TECH_SUPPORT -> "Scammers claim to be from Microsoft, Apple, or your internet provider. They say your computer has a virus and offer to 'fix' it remotely. They then steal your information or install malware."
        ScamType.GRANDPARENT -> "Someone pretends to be your grandchild (or their lawyer) calling from jail or a hospital. They urgently need money for bail or medical bills and beg you not to tell other family members."
        ScamType.LOTTERY_PRIZE -> "You're told you've won a lottery, sweepstakes, or prize. But to collect, you must first pay 'taxes' or 'fees.' Real lotteries never require upfront payment."
        ScamType.BANK_FRAUD -> "Callers pretend to be from your bank's fraud department. They claim there's suspicious activity and need your account details or card number to 'protect' your account."
        ScamType.MEDICARE -> "Scammers offer free medical equipment, genetic testing, or a new Medicare card. They're after your Medicare number and personal information to commit healthcare fraud."
        ScamType.CHARITY -> "Fake charities call after disasters or during holidays. They pressure you to donate immediately and often have names similar to real charities."
        ScamType.UTILITY -> "Callers claim to be from your electric or gas company. They threaten immediate shutoff unless you pay right now, often demanding gift cards or wire transfers."
        ScamType.ROMANCE -> "After building an online relationship, they ask for money for emergencies, travel, or medical bills. They always have excuses for why they can't video chat or meet in person."
        ScamType.INVESTMENT -> "Promises of huge returns with no risk. They pressure you to act fast on cryptocurrency, stocks, or other investments before you can research or consult others."
        ScamType.UNKNOWN -> "This caller is using tactics commonly associated with phone scams. Be very cautious and don't provide any personal or financial information."
    }
}

/**
 * Returns list of red flags for each scam type.
 */
private fun getScamRedFlags(scamType: ScamType): List<String> {
    return when (scamType) {
        ScamType.IRS_TAX -> listOf(
            "Demands immediate payment",
            "Threatens arrest or deportation",
            "Asks for gift cards or wire transfer",
            "Refuses to let you verify by calling back"
        )
        ScamType.SOCIAL_SECURITY -> listOf(
            "Claims your SSN is 'suspended'",
            "Asks for your full Social Security number",
            "Threatens legal action",
            "Demands payment to fix the problem"
        )
        ScamType.TECH_SUPPORT -> listOf(
            "Unsolicited call about computer problems",
            "Asks for remote access to your computer",
            "Demands payment for 'repairs'",
            "Creates fake error messages"
        )
        ScamType.GRANDPARENT -> listOf(
            "Caller sounds distressed or crying",
            "Begs you not to tell parents",
            "Needs money urgently via wire or gift cards",
            "Can't answer personal questions correctly"
        )
        ScamType.LOTTERY_PRIZE -> listOf(
            "You never entered the contest",
            "Must pay fees to claim prize",
            "Pressure to act immediately",
            "Prize seems too good to be true"
        )
        ScamType.BANK_FRAUD -> listOf(
            "Asks for PIN or full card number",
            "Wants you to transfer money to 'safe' account",
            "Creates urgency about fraud",
            "Caller ID shows your bank's name"
        )
        ScamType.MEDICARE -> listOf(
            "Offers free equipment or services",
            "Asks for your Medicare number",
            "Claims new card is required",
            "Pressure to act quickly"
        )
        ScamType.CHARITY -> listOf(
            "High-pressure donation request",
            "Name sounds like famous charity",
            "Won't provide written information",
            "Wants cash or gift cards only"
        )
        ScamType.UTILITY -> listOf(
            "Threatens immediate shutoff",
            "Demands unusual payment methods",
            "Won't let you verify with company",
            "Extremely aggressive or threatening"
        )
        ScamType.ROMANCE -> listOf(
            "Never met in person",
            "Always has excuses to avoid video calls",
            "Asks for money for emergencies",
            "Relationship progressed very quickly"
        )
        ScamType.INVESTMENT -> listOf(
            "Guaranteed high returns",
            "Pressure to invest immediately",
            "Complex or hard to understand",
            "Unsolicited investment offer"
        )
        ScamType.UNKNOWN -> listOf(
            "Caller creates sense of urgency",
            "Asks for personal information",
            "Requests unusual payment methods",
            "Won't let you verify their identity"
        )
    }
}
