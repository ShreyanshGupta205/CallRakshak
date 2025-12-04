package com.scamshield.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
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
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scamshield.app.detection.ThreatAssessment
import com.scamshield.app.model.ScamType
import com.scamshield.app.model.ThreatLevel
import kotlinx.coroutines.delay

/**
 * Post-call summary screen shown after a scam call is ended.
 *
 * Features:
 * - Celebration animation for protecting yourself
 * - Call statistics (duration, threat level, scam type)
 * - List of red flags detected
 * - Action buttons: Share, Report to FTC, Block number
 * - Educational tip about the scam type
 *
 * Accessibility:
 * - 24sp minimum text size
 * - High contrast colors
 * - 60dp touch targets
 */
@Composable
fun PostCallSummaryScreen(
    assessment: ThreatAssessment,
    callDurationSeconds: Int,
    phoneNumber: String?,
    onShareWithFamily: () -> Unit,
    onReportToFtc: () -> Unit,
    onBlockNumber: () -> Unit,
    onDone: () -> Unit
) {
    var showContent by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(300)
        showContent = true
    }

    val scale by animateFloatAsState(
        targetValue = if (showContent) 1f else 0.8f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1B5E20), // Dark green
                        Color(0xFF2E7D32), // Medium green
                        Color(0xFF388E3C)  // Light green
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
                .scale(scale),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(32.dp))

            // Success Animation
            AnimatedVisibility(
                visible = showContent,
                enter = scaleIn() + fadeIn()
            ) {
                SuccessCheckmark()
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Title
            Text(
                text = "You Protected Yourself!",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "You did the right thing by ending that call.",
                fontSize = 20.sp,
                color = Color.White.copy(alpha = 0.9f),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Call Statistics Card
            CallStatsCard(
                assessment = assessment,
                callDurationSeconds = callDurationSeconds
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Red Flags Card
            if (assessment.indicators.isNotEmpty()) {
                RedFlagsCard(indicators = assessment.indicators)
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Educational Tip
            assessment.scamType?.let { scamType ->
                EducationalTipCard(scamType = scamType)
                Spacer(modifier = Modifier.height(24.dp))
            }

            // Action Buttons
            ActionButtonsSection(
                onShareWithFamily = onShareWithFamily,
                onReportToFtc = onReportToFtc,
                onBlockNumber = onBlockNumber,
                phoneNumber = phoneNumber
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Done Button
            Button(
                onClick = onDone,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = Color(0xFF2E7D32)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Done",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF2E7D32)
                )
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SuccessCheckmark() {
    Box(
        modifier = Modifier
            .size(100.dp)
            .background(Color.White, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = "Success",
            modifier = Modifier.size(60.dp),
            tint = Color(0xFF2E7D32)
        )
    }
}

@Composable
private fun CallStatsCard(
    assessment: ThreatAssessment,
    callDurationSeconds: Int
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Text(
                text = "Call Summary",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )

            Spacer(modifier = Modifier.height(16.dp))

            StatRow(
                label = "Duration",
                value = formatDuration(callDurationSeconds)
            )

            StatRow(
                label = "Threat Level",
                value = assessment.level.displayName,
                valueColor = getThreatColor(assessment.level)
            )

            assessment.scamType?.let { scamType ->
                StatRow(
                    label = "Scam Type",
                    value = scamType.displayName,
                    valueColor = Color.Red
                )
            }

            StatRow(
                label = "Red Flags",
                value = "${assessment.indicators.size} detected"
            )
        }
    }
}

@Composable
private fun StatRow(
    label: String,
    value: String,
    valueColor: Color = Color.Black
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            fontSize = 18.sp,
            color = Color.Gray
        )
        Text(
            text = value,
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            color = valueColor
        )
    }
}

@Composable
private fun RedFlagsCard(indicators: List<String>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Flag,
                    contentDescription = null,
                    tint = Color.Red,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Red Flags Found",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            indicators.take(5).forEach { indicator ->
                Row(
                    modifier = Modifier.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.Red,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = indicator,
                        fontSize = 18.sp,
                        color = Color.Black.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}

@Composable
private fun EducationalTipCard(scamType: ScamType) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFFFFF8E1) // Light yellow
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Text(
                text = "Did You Know?",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF795548)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = getEducationalTip(scamType),
                fontSize = 18.sp,
                color = Color(0xFF5D4037),
                lineHeight = 26.sp
            )
        }
    }
}

@Composable
private fun ActionButtonsSection(
    onShareWithFamily: () -> Unit,
    onReportToFtc: () -> Unit,
    onBlockNumber: () -> Unit,
    phoneNumber: String?
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Share with Family
        OutlinedButton(
            onClick = onShareWithFamily,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = Color.White
            )
        ) {
            Icon(
                imageVector = Icons.Default.Share,
                contentDescription = null
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Share with Family",
                fontSize = 18.sp
            )
        }

        // Report to FTC
        OutlinedButton(
            onClick = onReportToFtc,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = Color.White
            )
        ) {
            Icon(
                imageVector = Icons.Default.Flag,
                contentDescription = null
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Report to FTC",
                fontSize = 18.sp
            )
        }

        // Block Number (if available)
        phoneNumber?.let {
            OutlinedButton(
                onClick = onBlockNumber,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Block,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Block This Number",
                    fontSize = 18.sp
                )
            }
        }
    }
}

private fun formatDuration(seconds: Int): String {
    val minutes = seconds / 60
    val secs = seconds % 60
    return "${minutes}m ${secs}s"
}

private fun getThreatColor(level: ThreatLevel): Color {
    return when (level) {
        ThreatLevel.CRITICAL -> Color.Red
        ThreatLevel.HIGH -> Color(0xFFFF9800)
        ThreatLevel.MEDIUM -> Color(0xFFFFEB3B)
        ThreatLevel.LOW -> Color(0xFF8BC34A)
        ThreatLevel.SAFE -> Color(0xFF4CAF50)
    }
}

private fun getEducationalTip(scamType: ScamType): String {
    return when (scamType) {
        ScamType.TECH_SUPPORT -> """
            Tech support scams steal over $350 million from Americans each year. Real tech companies like Microsoft and Apple will NEVER call you first about problems with your computer.
        """.trimIndent()

        ScamType.IRS_TAX -> """
            The IRS NEVER calls to demand immediate payment or threaten arrest. They always send official letters first. These scams cost Americans billions each year.
        """.trimIndent()

        ScamType.SOCIAL_SECURITY -> """
            Social Security will NEVER call to suspend your number or demand payment. Your Social Security number cannot be suspended. This is one of the most common scams targeting seniors.
        """.trimIndent()

        ScamType.GRANDPARENT -> """
            Grandparent scams steal over $41 million each year. Scammers impersonate grandchildren in fake emergencies. ALWAYS verify by calling your family directly using a number you know.
        """.trimIndent()

        ScamType.BANK_FRAUD -> """
            Your bank will NEVER call and ask for your full password, PIN, or request gift cards. If you're worried about your account, hang up and call the number on your bank card.
        """.trimIndent()

        ScamType.LOTTERY_PRIZE -> """
            You cannot win a lottery or prize you didn't enter. Real prizes NEVER require payment to claim. If someone asks you to pay to receive winnings, it's always a scam.
        """.trimIndent()

        ScamType.UTILITY -> """
            Utility companies give written notice before any service disconnection. They will NEVER demand immediate payment via gift cards or wire transfer.
        """.trimIndent()

        ScamType.MEDICARE -> """
            Medicare will NEVER call to sell you anything or ask for your bank account. Scammers often target seniors with fake Medicare offers.
        """.trimIndent()

        else -> """
            Phone scams cost Americans over $29.8 billion each year. When in doubt, hang up and call the organization directly using a number you find yourself.
        """.trimIndent()
    }
}
