package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Debt
import com.example.data.model.DebtDirection
import com.example.data.model.DueUrgency
import com.example.data.model.LedgerFormatters
import com.example.ui.theme.AstorThemeTokens

/**
 * Signature Modern Old New York hero card with subtle emerald depth gradient
 * and crisp Art Deco double-hairline antique gold corner brackets.
 */
@Composable
fun ArtDecoHeroCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val extended = AstorThemeTokens.extended
    val shape = RoundedCornerShape(20.dp)
    val goldColor = extended.goldAccent
    val hairlineColor = extended.goldHairline

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(extended.heroTop, extended.heroBottom)
                )
            )
            .border(1.dp, hairlineColor, shape)
            .drawBehind {
                val insetOuter = 10.dp.toPx()
                val insetInner = 14.dp.toPx()
                val bracketLen = 14.dp.toPx()
                val stroke = 1.dp.toPx()

                // Four Art Deco brass corner L-brackets
                fun drawCorner(cx: Float, cy: Float, dx: Float, dy: Float, alpha: Float) {
                    val color = goldColor.copy(alpha = alpha)
                    drawLine(
                        color = color,
                        start = Offset(cx, cy),
                        end = Offset(cx + dx * bracketLen, cy),
                        strokeWidth = stroke
                    )
                    drawLine(
                        color = color,
                        start = Offset(cx, cy),
                        end = Offset(cx, cy + dy * bracketLen),
                        strokeWidth = stroke
                    )
                }

                // Top-left
                drawCorner(insetOuter, insetOuter, 1f, 1f, 0.55f)
                drawCorner(insetInner, insetInner, 1f, 1f, 0.25f)
                // Top-right
                drawCorner(size.width - insetOuter, insetOuter, -1f, 1f, 0.55f)
                drawCorner(size.width - insetInner, insetInner, -1f, 1f, 0.25f)
                // Bottom-left
                drawCorner(insetOuter, size.height - insetOuter, 1f, -1f, 0.55f)
                drawCorner(insetInner, size.height - insetInner, 1f, -1f, 0.25f)
                // Bottom-right
                drawCorner(size.width - insetOuter, size.height - insetOuter, -1f, -1f, 0.55f)
                drawCorner(size.width - insetInner, size.height - insetInner, -1f, -1f, 0.25f)
            }
            .padding(horizontal = 24.dp, vertical = 22.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            content = content
        )
    }
}

@Composable
fun DirectionBadge(
    direction: DebtDirection,
    settled: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val extended = AstorThemeTokens.extended
    val (bg, fg, label) = when {
        settled -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            extended.goldAccent,
            "SETTLED"
        )
        direction == DebtDirection.OWED_BY_ME -> Triple(
            extended.owedByMeContainer,
            extended.owedByMe,
            direction.shortBadge
        )
        else -> Triple(
            extended.owedToMeContainer,
            extended.owedToMe,
            direction.shortBadge
        )
    }

    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(0.75.dp, fg.copy(alpha = 0.35f)),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            maxLines = 1,
        )
    }
}

@Composable
fun GoldProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    settled: Boolean = false,
) {
    val extended = AstorThemeTokens.extended
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "payoff_progress",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animatedProgress)
                .height(6.dp)
                .clip(CircleShape)
                .background(
                    if (settled) extended.goldBright else extended.goldAccent
                )
        )
    }
}

@Composable
fun DebtLedgerCard(
    debt: Debt,
    onClick: () -> Unit,
    onQuickPay: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val extended = AstorThemeTokens.extended
    val direction = debt.directionEnum
    val amountColor = when {
        debt.settled -> extended.goldAccent
        direction == DebtDirection.OWED_BY_ME -> extended.owedByMe
        else -> extended.owedToMe
    }
    val dueStatus = debt.dueDateMillis?.let { LedgerFormatters.formatDueStatus(it, debt.settled) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("debt_card_${debt.id}")
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (dueStatus?.urgency == DueUrgency.OVERDUE) {
                extended.owedByMe.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DirectionBadge(direction = direction, settled = debt.settled)
                        Text(
                            text = debt.categoryEnum.displayLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = debt.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = debt.counterparty,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (debt.settled) {
                            LedgerFormatters.formatCents(debt.totalAmountCents)
                        } else {
                            LedgerFormatters.formatCents(debt.remainingAmountCents)
                        },
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = amountColor,
                        maxLines = 1,
                    )
                    Text(
                        text = if (debt.settled) "Paid in full" else "remaining",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            GoldProgressBar(
                progress = debt.progressFraction,
                settled = debt.settled,
            )

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    if (dueStatus != null) {
                        val (icon, tint) = when (dueStatus.urgency) {
                            DueUrgency.OVERDUE -> Icons.Outlined.WarningAmber to extended.owedByMe
                            DueUrgency.DUE_SOON -> Icons.Outlined.Event to extended.warningAmber
                            DueUrgency.UPCOMING -> Icons.Outlined.Event to MaterialTheme.colorScheme.onSurfaceVariant
                            DueUrgency.SETTLED -> Icons.Filled.CheckCircle to extended.goldAccent
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = dueStatus.label,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = if (dueStatus.urgency == DueUrgency.OVERDUE) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Text(
                            text = "${LedgerFormatters.formatCents(debt.paidAmountCents)} of ${LedgerFormatters.formatCents(debt.totalAmountCents)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (debt.reminderEnabled && !debt.settled && debt.dueDateMillis != null) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = "Reminder enabled",
                            tint = extended.goldAccent,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }

                if (onQuickPay != null && !debt.settled) {
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onQuickPay,
                        modifier = Modifier.testTag("quick_pay_${debt.id}"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.action_pay),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyLedgerState(
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_astor_crest_1797800752279),
            contentDescription = stringResource(R.string.cd_astor_crest),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(140.dp)
                .clip(RoundedCornerShape(24.dp))
                .border(
                    width = 1.dp,
                    color = AstorThemeTokens.extended.goldHairline,
                    shape = RoundedCornerShape(24.dp)
                ),
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onAction,
                modifier = Modifier.testTag("empty_state_action_button"),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
fun AstorSectionHeader(
    title: String,
    trailingText: String? = null,
    onTrailingClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (trailingText != null && onTrailingClick != null) {
            Surface(
                onClick = onTrailingClick,
                color = Color.Transparent,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = trailingText,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                )
            }
        }
    }
}
