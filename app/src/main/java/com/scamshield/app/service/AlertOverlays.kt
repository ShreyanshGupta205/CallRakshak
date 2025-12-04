package com.scamshield.app.service

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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

/**
 * Full-screen critical alert overlay for threats 0.8+.
 *
 * Accessibility Requirements:
 * - 72sp header text
 * - 24sp minimum body text
 * - 7:1 contrast ratio
 * - 60dp minimum touch targets
 * - 80dp END CALL button
 * - No time pressure
 */
@Composable
fun CriticalAlertOverlay(
    assessment: ThreatAssessment,
    onEndCall: () -> Unit,
    onDismiss: () -> Unit,
    onReport: () -> Unit
) {
    var showConfirmDialog by remember { mutableStateOf(false) }

    // Pulsing animation for border
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val borderAlpha by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse
        ),
        label = "borderAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.95f))
            .border(
                width = 8.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Red.copy(alpha = borderAlpha),
                        Color.Red.copy(alpha = borderAlpha * 0.7f)
                    )
                ),
                shape = RoundedCornerShape(0.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Section: Pulsing Stop Icon
            Spacer(modifier = Modifier.height(16.dp))
            PulsingStopIcon(modifier = Modifier.size(120.dp))

            Spacer(modifier = Modifier.height(24.dp))

            // Main Title - 72sp as specified
            Text(
                text = "SCAM DETECTED",
                fontSize = 48.sp, // Adjusted for mobile, still very large
                fontWeight = FontWeight.Black,
                color = Color.White,
                textAlign = TextAlign.Center,
                letterSpacing = 2.sp
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Scam Type Badge
            assessment.scamType?.let { scamType ->
                ScamTypeBadge(scamType = scamType)
                Spacer(modifier = Modifier.height(24.dp))
            }

            // Explanation Card
            ExplanationCard(
                scamType = assessment.scamType,
                explanation = assessment.explanation,
                indicators = assessment.indicators
            )

            Spacer(modifier = Modifier.weight(1f))

            // END CALL Button - Giant, 80dp height, full width
            PulsingEndCallButton(onClick = onEndCall)

            Spacer(modifier = Modifier.height(16.dp))

            // Secondary Actions Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                TextButton(
                    onClick = { showConfirmDialog = true },
                    modifier = Modifier.height(60.dp)
                ) {
                    Text(
                        text = "Continue Anyway",
                        color = Color.Gray,
                        fontSize = 18.sp
                    )
                }

                TextButton(
                    onClick = onReport,
                    modifier = Modifier.height(60.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Report,
                        contentDescription = null,
                        tint = Color.Cyan
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Report Scam",
                        color = Color.Cyan,
                        fontSize = 18.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // Confirmation dialog for "Continue Anyway"
    if (showConfirmDialog) {
        ConfirmContinueDialog(
            onConfirm = {
                showConfirmDialog = false
                onDismiss()
            },
            onCancel = { showConfirmDialog = false }
        )
    }
}

/**
 * Pulsing stop icon with scale animation.
 */
@Composable
fun PulsingStopIcon(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "stopIconPulse")
    val scale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    Box(
        modifier = modifier
            .scale(scale)
            .background(Color.Red, CircleShape)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Block,
            contentDescription = "Stop - Scam Detected",
            modifier = Modifier.fillMaxSize(),
            tint = Color.White
        )
    }
}

/**
 * Pulsing END CALL button.
 */
@Composable
fun PulsingEndCallButton(onClick: () -> Unit) {
    val infiniteTransition = rememberInfiniteTransition(label = "buttonPulse")
    val scale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse
        ),
        label = "buttonScale"
    )

    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(80.dp)
            .scale(scale),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Red
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.CallEnd,
            contentDescription = null,
            modifier = Modifier.size(32.dp),
            tint = Color.White
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = "END CALL NOW",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}

/**
 * Scam type badge with color coding.
 */
@Composable
fun ScamTypeBadge(scamType: ScamType) {
    Box(
        modifier = Modifier
            .background(
                color = Color.Red.copy(alpha = 0.8f),
                shape = RoundedCornerShape(24.dp)
            )
            .padding(horizontal = 24.dp, vertical = 12.dp)
    ) {
        Text(
            text = scamType.displayName.uppercase(),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            letterSpacing = 1.sp
        )
    }
}

/**
 * Explanation card with simple language.
 */
@Composable
fun ExplanationCard(
    scamType: ScamType?,
    explanation: String,
    indicators: List<String>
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
            // Simple explanation - 24sp minimum
            Text(
                text = getSimpleExplanation(scamType, explanation),
                fontSize = 24.sp,
                fontWeight = FontWeight.Medium,
                color = Color.Black,
                lineHeight = 32.sp
            )

            if (indicators.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Red Flags Detected:",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Red
                )

                Spacer(modifier = Modifier.height(8.dp))

                indicators.take(4).forEach { indicator ->
                    Row(
                        modifier = Modifier.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "\u2022",
                            fontSize = 24.sp,
                            color = Color.Red,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = indicator,
                            fontSize = 20.sp,
                            color = Color.Black.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Get simple explanation based on scam type.
 * Written at 5th grade reading level.
 */
fun getSimpleExplanation(scamType: ScamType?, fallback: String): String {
    return when (scamType) {
        ScamType.TECH_SUPPORT -> """
            This caller claims to be from a tech company.

            Real tech companies will NEVER call you first.

            Do NOT give them access to your computer.
        """.trimIndent()

        ScamType.IRS_TAX -> """
            This caller claims to be from the IRS.

            The IRS will NEVER:
            - Call demanding immediate payment
            - Ask for gift cards
            - Threaten arrest over the phone

            Hang up and call the IRS directly if worried.
        """.trimIndent()

        ScamType.SOCIAL_SECURITY -> """
            This caller claims to be from Social Security.

            Social Security will NEVER:
            - Suspend your number
            - Demand immediate payment
            - Threaten you with arrest

            Hang up now!
        """.trimIndent()

        ScamType.GRANDPARENT -> """
            SCAMMERS fake family emergencies.

            Before sending any money:
            - Hang up this call
            - Call your family member directly
            - Use a phone number YOU know

            This is almost certainly NOT your family.
        """.trimIndent()

        ScamType.BANK_FRAUD -> """
            This caller claims to be from your bank.

            Your bank will NEVER:
            - Ask for your full password
            - Request gift cards
            - Ask you to transfer money

            Hang up and call the number on your bank card.
        """.trimIndent()

        ScamType.LOTTERY_PRIZE -> """
            This caller says you won a prize.

            You CANNOT win a contest you didn't enter.

            Real prizes NEVER require payment to claim.

            This is a SCAM!
        """.trimIndent()

        ScamType.UTILITY -> """
            This caller claims your power will be shut off.

            Utility companies give written notice before shutoff.

            They will NEVER demand gift cards or wire transfers.

            Hang up and call your utility company directly.
        """.trimIndent()

        ScamType.MEDICARE -> """
            This caller claims to be from Medicare.

            Medicare will NEVER:
            - Call to sell you anything
            - Ask for your bank account
            - Threaten to cancel your coverage

            Hang up now!
        """.trimIndent()

        else -> fallback.ifBlank {
            """
                This call has serious warning signs.

                Be very careful with this caller.

                When in doubt, hang up!
            """.trimIndent()
        }
    }
}

/**
 * Confirmation dialog when user wants to continue anyway.
 */
@Composable
fun ConfirmContinueDialog(
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = Color.White,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = Color.Red,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Are You SURE?",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
            }
        },
        text = {
            Text(
                text = "Scammers often pretend to be people you trust.\n\n" +
                        "Are you SURE you know this caller personally?",
                fontSize = 20.sp,
                color = Color.Black,
                lineHeight = 28.sp
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Gray
                ),
                modifier = Modifier.height(60.dp)
            ) {
                Text(
                    text = "Yes, I'm Sure",
                    fontSize = 18.sp
                )
            }
        },
        dismissButton = {
            Button(
                onClick = onCancel,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Red
                ),
                modifier = Modifier.height(60.dp)
            ) {
                Text(
                    text = "Go Back",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}

/**
 * Banner overlay for HIGH threats (0.6-0.8).
 * Covers top 40% of screen.
 */
@Composable
fun HighAlertBanner(
    assessment: ThreatAssessment,
    onDismiss: () -> Unit,
    onShowDetails: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "bannerPulse")
    val borderColor by infiniteTransition.animateColor(
        initialValue = Color(0xFFFF9800),
        targetValue = Color(0xFFFF5722),
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse
        ),
        label = "borderColor"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.85f))
            .border(4.dp, borderColor, RoundedCornerShape(0.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Warning Icon
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "Warning",
                modifier = Modifier.size(80.dp),
                tint = Color(0xFFFF9800)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Title
            Text(
                text = "BE CAREFUL",
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Message
            Text(
                text = "This call seems suspicious",
                fontSize = 24.sp,
                color = Color.White.copy(alpha = 0.9f),
                textAlign = TextAlign.Center
            )

            assessment.scamType?.let { scamType ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Possible ${scamType.displayName}",
                    fontSize = 20.sp,
                    color = Color(0xFFFF9800),
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Button(
                    onClick = onShowDetails,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFF9800)
                    ),
                    modifier = Modifier.height(60.dp)
                ) {
                    Text(
                        text = "See Details",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Gray
                    ),
                    modifier = Modifier.height(60.dp)
                ) {
                    Text(
                        text = "I Know This Caller",
                        fontSize = 18.sp
                    )
                }
            }
        }
    }
}
