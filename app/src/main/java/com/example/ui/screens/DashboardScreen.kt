package com.example.ui.screens

import androidx.compose.ui.tooling.preview.Preview
import com.example.ui.preview.PreviewData
import com.example.ui.theme.AstorTheme

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Debt
import com.example.data.model.LedgerFormatters
import com.example.ui.components.ArtDecoHeroCard
import com.example.ui.components.AstorSectionHeader
import com.example.ui.components.DebtLedgerCard
import com.example.ui.components.EmptyLedgerState
import com.example.ui.theme.AstorMotion
import com.example.ui.theme.AstorThemeTokens
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.viewmodel.LedgerFilter
import com.example.ui.viewmodel.LedgerSnapshot
import com.example.ui.viewmodel.UiState

@Composable
fun DashboardScreen(
    uiState: UiState<LedgerSnapshot>,
    userInitial: String,
    onRetry: () -> Unit,
    onOpenAccountSheet: () -> Unit,
    onOpenLedgerWithFilter: (LedgerFilter) -> Unit,
    onOpenDebtDetail: (String) -> Unit,
    onQuickPayDebt: (Debt) -> Unit,
    onAddDebt: () -> Unit,
) {
    val extended = AstorThemeTokens.extended
    val reducedMotion = LocalReducedMotion.current
    val snapshotForSplit = (uiState as? UiState.Success)?.data
    val (upcoming, remainingActive) = remember(snapshotForSplit) {
        if (snapshotForSplit == null) {
            emptyList<Debt>() to emptyList()
        } else {
            val topUpcoming = snapshotForSplit.upcomingDueDebts.take(4)
            val topUpcomingIds = topUpcoming.mapTo(HashSet(topUpcoming.size)) { it.id }
            val others = snapshotForSplit.activeDebts
                .filterNot { it.id in topUpcomingIds }
                .take(4)
            topUpcoming to others
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 12.dp,
                bottom = 104.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "header", contentType = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "PERSONAL LEDGER",
                            style = MaterialTheme.typography.labelSmall,
                            color = extended.goldAccent,
                        )
                    }

                    IconButton(
                        onClick = onOpenAccountSheet,
                        modifier = Modifier.testTag("account_settings_button"),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, extended.goldHairline),
                            modifier = Modifier.size(38.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (userInitial.isNotBlank()) {
                                    Text(
                                        text = userInitial,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = extended.goldAccent,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Person,
                                        contentDescription = stringResource(R.string.cd_account_settings),
                                        tint = extended.goldAccent,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            when (uiState) {
                is UiState.Loading -> {
                    item(key = "loading", contentType = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 80.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 2.5.dp,
                            )
                        }
                    }
                }

                is UiState.Error -> {
                    item(key = "error", contentType = "error") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = extended.owedByMeContainer,
                            border = BorderStroke(1.dp, extended.owedByMe.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = "Sync Interrupted",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = extended.owedByMe,
                                )
                                Text(
                                    text = uiState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                OutlinedButton(
                                    onClick = onRetry,
                                    modifier = Modifier.testTag("dashboard_retry_button"),
                                ) {
                                    Text(stringResource(R.string.action_retry))
                                }
                            }
                        }
                    }
                }

                is UiState.Success -> {
                    val snapshot = uiState.data

                    item(key = "net_standing_hero", contentType = "hero") {
                        ArtDecoHeroCard {
                            Text(
                                text = stringResource(R.string.label_net_standing),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(8.dp))
                            AnimatedContent(
                                targetState = snapshot.netStandingCents,
                                transitionSpec = { AstorMotion.balanceRollTransform(reducedMotion) },
                                label = "net_standing_roll",
                            ) { netCents ->
                                Text(
                                    text = LedgerFormatters.formatCents(
                                        cents = netCents,
                                        includePlusSign = netCents > 0L,
                                    ),
                                    style = MaterialTheme.typography.displayLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${snapshot.activeDebts.size} active · ${snapshot.settledDebts.size} settled",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (snapshot.activeReminderCount > 0) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.NotificationsActive,
                                            contentDescription = null,
                                            tint = extended.goldAccent,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = "${snapshot.activeReminderCount} armed",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = extended.goldAccent,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "direction_summary_row", contentType = "summary_row") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SummaryDirectionCard(
                                label = stringResource(R.string.label_i_owe),
                                amountCents = snapshot.totalOwedByMeCents,
                                accentColor = extended.owedByMe,
                                subtitle = "Liabilities",
                                reducedMotion = reducedMotion,
                                onClick = { onOpenLedgerWithFilter(LedgerFilter.OWED_BY_ME) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("summary_card_i_owe"),
                            )
                            SummaryDirectionCard(
                                label = stringResource(R.string.label_owed_to_me),
                                amountCents = snapshot.totalOwedToMeCents,
                                accentColor = extended.owedToMe,
                                subtitle = "Receivables",
                                reducedMotion = reducedMotion,
                                onClick = { onOpenLedgerWithFilter(LedgerFilter.OWED_TO_ME) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("summary_card_owed_to_me"),
                            )
                        }
                    }

                    if (snapshot.debts.isEmpty()) {
                        item(key = "empty_dashboard", contentType = "empty") {
                            EmptyLedgerState(
                                title = stringResource(R.string.empty_ledger_title),
                                body = stringResource(R.string.empty_ledger_body),
                                actionLabel = stringResource(R.string.action_add_debt),
                                onAction = onAddDebt,
                            )
                        }
                    } else {
                        if (upcoming.isNotEmpty()) {
                            item(key = "upcoming_header", contentType = "section_header") {
                                AstorSectionHeader(
                                    title = stringResource(R.string.section_upcoming_due),
                                    trailingText = "View All",
                                    onTrailingClick = { onOpenLedgerWithFilter(LedgerFilter.ALL) },
                                )
                            }
                            items(
                                items = upcoming,
                                key = { "upcoming_${it.id}" },
                                contentType = { "debt_card" },
                            ) { debt ->
                                DebtLedgerCard(
                                    debt = debt,
                                    onClick = { onOpenDebtDetail(debt.id) },
                                    onQuickPay = { onQuickPayDebt(debt) },
                                    modifier = if (reducedMotion) Modifier else Modifier.animateItem(
                                        placementSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                    ),
                                )
                            }
                        }

                        if (remainingActive.isNotEmpty()) {
                            item(key = "active_header", contentType = "section_header") {
                                AstorSectionHeader(
                                    title = stringResource(R.string.section_active_accounts),
                                    trailingText = "Full Ledger",
                                    onTrailingClick = { onOpenLedgerWithFilter(LedgerFilter.ALL) },
                                )
                            }
                            items(
                                items = remainingActive,
                                key = { "active_${it.id}" },
                                contentType = { "debt_card" },
                            ) { debt ->
                                DebtLedgerCard(
                                    debt = debt,
                                    onClick = { onOpenDebtDetail(debt.id) },
                                    onQuickPay = { onQuickPayDebt(debt) },
                                    modifier = if (reducedMotion) Modifier else Modifier.animateItem(
                                        placementSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                    ),
                                )
                            }
                        }

                        if (snapshot.activeDebts.isEmpty() && snapshot.settledDebts.isNotEmpty()) {
                            item(key = "all_settled_banner", contentType = "settled_banner") {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    border = BorderStroke(1.dp, extended.goldHairline),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(20.dp)) {
                                        Text(
                                            text = "All Accounts Settled",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = extended.goldBright,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "Every recorded obligation is paid in full. Review settled records in your Ledger tab anytime.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryDirectionCard(
    label: String,
    amountCents: Long,
    accentColor: Color,
    subtitle: String,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            AnimatedContent(
                targetState = amountCents,
                transitionSpec = { AstorMotion.balanceRollTransform(reducedMotion) },
                label = "summary_card_balance",
            ) { cents ->
                Text(
                    text = LedgerFormatters.formatCents(cents),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF050D0A)
@Composable
private fun PreviewDashboardScreen() {
    AstorTheme {
        DashboardScreen(
            uiState = UiState.Success(PreviewData.snapshot),
            userInitial = "A",
            onRetry = {},
            onOpenAccountSheet = {},
            onOpenLedgerWithFilter = {},
            onOpenDebtDetail = {},
            onQuickPayDebt = {},
            onAddDebt = {},
        )
    }
}
