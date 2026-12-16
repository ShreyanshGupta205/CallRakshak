package com.scamshield.app.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.telecom.CallHistoryType
import com.scamshield.app.ui.theme.AmberWarning
import com.scamshield.app.ui.theme.AmberWarningContainer
import com.scamshield.app.ui.theme.AvatarPalette
import com.scamshield.app.ui.theme.CrimsonAlert
import com.scamshield.app.ui.theme.CrimsonAlertContainer
import com.scamshield.app.ui.theme.EmeraldTrust
import com.scamshield.app.ui.theme.EmeraldTrustContainer
import com.scamshield.app.ui.theme.RakshakBlue
import com.scamshield.app.ui.theme.RakshakElevation
import com.scamshield.app.ui.theme.RakshakIconSize
import com.scamshield.app.ui.theme.RakshakNavy
import com.scamshield.app.ui.theme.RakshakRadius
import com.scamshield.app.ui.theme.RakshakSpacing
import com.scamshield.app.ui.theme.TabularNumberStyle
import com.scamshield.app.ui.theme.White
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

enum class PrimaryButtonTone {
    PRIMARY,
    TRUST,
    DANGER
}

enum class BannerTone {
    INFO,
    WARNING,
    HIGH_RISK
}

/**
 * 1. PrimaryButton: Consistent, high-contrast pill CTA with >=52dp touch height.
 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    tone: PrimaryButtonTone = PrimaryButtonTone.PRIMARY
) {
    val containerColor = when (tone) {
        PrimaryButtonTone.PRIMARY -> MaterialTheme.colorScheme.primary
        PrimaryButtonTone.TRUST -> EmeraldTrust
        PrimaryButtonTone.DANGER -> MaterialTheme.colorScheme.error
    }
    val contentColor = when (tone) {
        PrimaryButtonTone.TRUST -> White
        PrimaryButtonTone.DANGER -> MaterialTheme.colorScheme.onError
        PrimaryButtonTone.PRIMARY -> MaterialTheme.colorScheme.onPrimary
    }

    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = RakshakSpacing.buttonHeight),
        shape = RoundedCornerShape(RakshakRadius.md),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = RakshakSpacing.lg, vertical = RakshakSpacing.sm)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(RakshakIconSize.md),
                color = contentColor,
                strokeWidth = 2.dp
            )
            Spacer(modifier = Modifier.width(RakshakSpacing.xs))
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(RakshakIconSize.md)
            )
            Spacer(modifier = Modifier.width(RakshakSpacing.xs))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * 2. CallRakshakIconButton: Accessible >=48dp tonal icon action button.
 */
@Composable
fun CallRakshakIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    enabled: Boolean = true
) {
    FilledTonalIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(RakshakSpacing.minTouchTarget),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = containerColor,
            contentColor = contentColor
        )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(RakshakIconSize.md)
        )
    }
}

/**
 * 3. CallerAvatar: Real local contact photo loader or deterministic monogram / risk avatar.
 */
@Composable
fun CallerAvatar(
    displayNameOrNumber: String,
    modifier: Modifier = Modifier,
    photoUri: String? = null,
    size: Dp = 48.dp,
    riskLevel: ThreatLevel? = null
) {
    val context = LocalContext.current
    val decodedBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = photoUri) {
        value = if (photoUri.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(Uri.parse(photoUri))?.use { stream ->
                        BitmapFactory.decodeStream(stream)?.asImageBitmap()
                    }
                }.getOrNull()
            }
        }
    }

    val isHighRisk = riskLevel == ThreatLevel.HIGH || riskLevel == ThreatLevel.CRITICAL
    val isMediumRisk = riskLevel == ThreatLevel.MEDIUM
    val tintColor = when {
        isHighRisk -> CrimsonAlert
        isMediumRisk -> AmberWarning
        else -> {
            val hash = abs(displayNameOrNumber.hashCode())
            AvatarPalette[hash % AvatarPalette.size]
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(tintColor.copy(alpha = 0.14f))
            .semantics { contentDescription = "Avatar for $displayNameOrNumber" },
        contentAlignment = Alignment.Center
    ) {
        val bitmap = decodedBitmap
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "Caller photo for $displayNameOrNumber",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (isHighRisk) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "High risk caller icon",
                tint = CrimsonAlert,
                modifier = Modifier.size(size * 0.48f)
            )
        } else {
            val initial = displayNameOrNumber.trim()
                .firstOrNull { it.isLetter() }
                ?.uppercaseChar()
            if (initial != null) {
                Text(
                    text = initial.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tintColor
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = tintColor,
                    modifier = Modifier.size(size * 0.5f)
                )
            }
        }
    }
}

/**
 * 4. RiskBadge: Standardized LOW / MEDIUM / HIGH status badge matching Section 12.
 */
@Composable
fun RiskBadge(
    level: ThreatLevel,
    modifier: Modifier = Modifier,
    customLabel: String? = null
) {
    val (bg, fg, defaultLabel, icon) = when (level) {
        ThreatLevel.SAFE, ThreatLevel.LOW -> RiskBadgeSpec(
            bg = EmeraldTrustContainer,
            fg = Color(0xFF166534),
            label = "LOW RISK",
            icon = Icons.Default.VerifiedUser
        )
        ThreatLevel.MEDIUM -> RiskBadgeSpec(
            bg = AmberWarningContainer,
            fg = Color(0xFF92400E),
            label = "MEDIUM RISK",
            icon = Icons.Default.Warning
        )
        ThreatLevel.HIGH, ThreatLevel.CRITICAL -> RiskBadgeSpec(
            bg = CrimsonAlertContainer,
            fg = Color(0xFF991B1B),
            label = "HIGH RISK",
            icon = Icons.Default.ErrorOutline
        )
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(RakshakRadius.pill),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = RakshakSpacing.xs, vertical = RakshakSpacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.xxs)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = customLabel ?: defaultLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = fg,
                maxLines = 1
            )
        }
    }
}

private data class RiskBadgeSpec(
    val bg: Color,
    val fg: Color,
    val label: String,
    val icon: ImageVector
)

/**
 * 5. ProtectionStatusCard: Truecaller-caliber CallRakshak hero status card backed by real state.
 */
@Composable
fun ProtectionStatusCard(
    title: String,
    subtitle: String,
    isProtectionActive: Boolean,
    modifier: Modifier = Modifier,
    badgeLabel: String? = null,
    secondaryMetric: String? = null,
    onClick: (() -> Unit)? = null
) {
    val gradientColors = if (isProtectionActive) {
        listOf(RakshakNavy, RakshakBlue)
    } else {
        listOf(Color(0xFF78350F), Color(0xFFB45309))
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .let { if (onClick != null) it.clickable(onClick = onClick) else it },
        shape = RoundedCornerShape(RakshakRadius.lg),
        elevation = CardDefaults.cardElevation(defaultElevation = RakshakElevation.raised)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(gradientColors))
                .padding(RakshakSpacing.lg)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.md)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(White.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = title,
                        tint = if (isProtectionActive) Color(0xFF4ADE80) else Color(0xFFFDE68A),
                        modifier = Modifier.size(RakshakIconSize.xl)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(RakshakSpacing.xxs)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!badgeLabel.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(RakshakRadius.pill),
                                color = White.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = badgeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = White.copy(alpha = 0.88f)
                    )

                    if (!secondaryMetric.isNullOrBlank()) {
                        Text(
                            text = secondaryMetric,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFBAE6FD)
                        )
                    }
                }
            }
        }
    }
}

/**
 * 6. RecentCallItem: Truecaller-style clean recent call log row backed by real CallLog/Room data.
 */
@Composable
fun RecentCallItem(
    callerTitle: String,
    phoneNumber: String,
    callType: CallHistoryType,
    metadataText: String,
    modifier: Modifier = Modifier,
    photoUri: String? = null,
    callerLabel: String? = null,
    riskLevel: ThreatLevel? = null,
    onRowClick: () -> Unit = {},
    onCallClick: () -> Unit = {}
) {
    val (typeIcon, typeTint) = when (callType) {
        CallHistoryType.INCOMING -> Icons.AutoMirrored.Filled.CallReceived to EmeraldTrust
        CallHistoryType.OUTGOING -> Icons.AutoMirrored.Filled.CallMade to MaterialTheme.colorScheme.primary
        CallHistoryType.MISSED -> Icons.AutoMirrored.Filled.CallMissed to CrimsonAlert
        CallHistoryType.REJECTED, CallHistoryType.BLOCKED -> Icons.Default.Block to AmberWarning
        else -> Icons.Default.Call to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onRowClick),
        shape = RoundedCornerShape(RakshakRadius.md),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = RakshakElevation.card)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = RakshakSpacing.sm, vertical = RakshakSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.sm)
        ) {
            CallerAvatar(
                displayNameOrNumber = callerTitle,
                photoUri = photoUri,
                size = 46.dp,
                riskLevel = riskLevel
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
                ) {
                    Text(
                        text = callerTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (callType == CallHistoryType.MISSED) {
                            CrimsonAlert
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (riskLevel != null && riskLevel >= ThreatLevel.MEDIUM) {
                        RiskBadge(level = riskLevel)
                    }
                }

                if (!callerLabel.isNullOrBlank()) {
                    Text(
                        text = callerLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.xxs)
                ) {
                    Icon(
                        imageVector = typeIcon,
                        contentDescription = callType.label,
                        tint = typeTint,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = metadataText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (phoneNumber.isNotBlank()) {
                CallRakshakIconButton(
                    icon = Icons.Default.Call,
                    contentDescription = "Call $callerTitle",
                    onClick = onCallClick,
                    containerColor = EmeraldTrustContainer,
                    contentColor = Color(0xFF166534)
                )
            }
        }
    }
}

/**
 * 7. ContactListItem: Reusable contact row with avatar, phone number, Call & Message actions.
 */
@Composable
fun ContactListItem(
    name: String,
    phoneNumber: String,
    modifier: Modifier = Modifier,
    photoUri: String? = null,
    onClick: () -> Unit = {},
    onCallClick: () -> Unit = {},
    onMessageClick: (() -> Unit)? = null
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(RakshakRadius.md),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = RakshakElevation.card)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = RakshakSpacing.sm, vertical = RakshakSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.sm)
        ) {
            CallerAvatar(
                displayNameOrNumber = name,
                photoUri = photoUri,
                size = 44.dp
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = phoneNumber,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (onMessageClick != null) {
                CallRakshakIconButton(
                    icon = Icons.AutoMirrored.Filled.Message,
                    contentDescription = "Message $name",
                    onClick = onMessageClick,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            CallRakshakIconButton(
                icon = Icons.Default.Call,
                contentDescription = "Call $name",
                onClick = onCallClick,
                containerColor = EmeraldTrustContainer,
                contentColor = Color(0xFF166534)
            )
        }
    }
}

/**
 * 8. WarningBanner: Contextual scam or privacy-limitation banner explaining the exact reason.
 */
@Composable
fun WarningBanner(
    title: String,
    reason: String,
    modifier: Modifier = Modifier,
    tone: BannerTone = BannerTone.WARNING,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val (bg, fg, icon) = when (tone) {
        BannerTone.INFO -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            Icons.Default.Info
        )
        BannerTone.WARNING -> Triple(
            AmberWarningContainer,
            Color(0xFF78350F),
            Icons.Default.Warning
        )
        BannerTone.HIGH_RISK -> Triple(
            CrimsonAlertContainer,
            Color(0xFF7F1D1D),
            Icons.Default.ErrorOutline
        )
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RakshakRadius.md),
        colors = CardDefaults.cardColors(containerColor = bg)
    ) {
        Column(
            modifier = Modifier.padding(RakshakSpacing.md),
            verticalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.sm)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = fg,
                    modifier = Modifier.size(RakshakIconSize.md)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = fg
                    )
                    Text(
                        text = reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = fg.copy(alpha = 0.92f)
                    )
                }
            }
            if (!actionLabel.isNullOrBlank() && onActionClick != null) {
                OutlinedButton(
                    onClick = onActionClick,
                    shape = RoundedCornerShape(RakshakRadius.sm)
                ) {
                    Text(actionLabel, color = fg, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/**
 * 9. NumberKeypad: Tactile 12-key keypad shared across Dial Pad & in-call DTMF controls.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NumberKeypad(
    onDigitClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onZeroLongPress: (() -> Unit)? = null,
    keySize: Dp = 68.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    digitColor: Color = MaterialTheme.colorScheme.onSurface,
    subLabelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    val rows = listOf(
        listOf("1" to "", "2" to "ABC", "3" to "DEF"),
        listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
        listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"),
        listOf("*" to "", "0" to "+", "#" to "")
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(RakshakSpacing.sm)
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                row.forEach { (digit, subLabel) ->
                    Box(
                        modifier = Modifier
                            .size(keySize)
                            .clip(CircleShape)
                            .background(containerColor)
                            .combinedClickable(
                                onClick = { onDigitClick(digit) },
                                onLongClick = {
                                    if (digit == "0") {
                                        onZeroLongPress?.invoke()
                                    }
                                }
                            )
                            .semantics { contentDescription = "Key $digit" },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = digit,
                                style = TabularNumberStyle.copy(fontSize = 24.sp),
                                color = digitColor
                            )
                            if (subLabel.isNotEmpty()) {
                                Text(
                                    text = subLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = subLabelColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 10. EmptyState: Clean illustrated placeholder for empty Contacts / History / Alerts lists.
 */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = RakshakSpacing.xl, vertical = RakshakSpacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(RakshakSpacing.sm)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(RakshakIconSize.xl)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            Spacer(modifier = Modifier.height(RakshakSpacing.xxs))
            PrimaryButton(
                text = actionLabel,
                onClick = onActionClick
            )
        }
    }
}

/**
 * 11. PermissionCard: Explain-first permission card used lazily across features & Settings.
 */
@Composable
fun PermissionCard(
    title: String,
    description: String,
    isGranted: Boolean,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Default.PhoneAndroid,
    actionLabel: String = "Allow Permission",
    secondaryLabel: String? = null,
    onSecondaryClick: (() -> Unit)? = null
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RakshakRadius.md),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = RakshakElevation.card)
    ) {
        Column(
            modifier = Modifier.padding(RakshakSpacing.md),
            verticalArrangement = Arrangement.spacedBy(RakshakSpacing.sm)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.sm)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (isGranted) EmeraldTrustContainer else MaterialTheme.colorScheme.primaryContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isGranted) Icons.Default.CheckCircle else icon,
                        contentDescription = null,
                        tint = if (isGranted) EmeraldTrust else MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(RakshakIconSize.lg)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isGranted) "Granted and active" else "Permission needed when using this feature",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isGranted) EmeraldTrust else MaterialTheme.colorScheme.primary
                    )
                }
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!isGranted) {
                PrimaryButton(
                    text = actionLabel,
                    onClick = onActionClick
                )
            }

            if (!secondaryLabel.isNullOrBlank() && onSecondaryClick != null) {
                OutlinedButton(
                    onClick = onSecondaryClick,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(RakshakRadius.md)
                ) {
                    Text(secondaryLabel)
                }
            }
        }
    }
}
