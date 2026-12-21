package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DebtDirection
import com.example.data.model.LedgerFormatters
import com.example.data.model.Payment
import com.example.ui.components.EmptyLedgerState
import com.example.ui.preview.PreviewData
import com.example.ui.theme.AstorMotion
import com.example.ui.theme.AstorTheme
import com.example.ui.theme.AstorThemeTokens
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.viewmodel.HistoryFilter
import com.example.ui.viewmodel.LedgerSnapshot
import com.example.ui.viewmodel.UiState

private sealed interface HistoryContentState {
    data object Loading : HistoryContentState
    data class Error(val message: String) : HistoryContentState
    data object Empty : HistoryContentState
    data class ListContent(val monthGroups: List<MonthPaymentGroup>) : HistoryContentState
}

private data class MonthPaymentGroup(
    val label: String,
    val totalCents: Long,
    val payments: List<Payment>,
)

private fun groupPaymentsByMonth(
    payments: List<Payment>,
    filter: HistoryFilter,
): List<MonthPaymentGroup> =
    payments
        .filter { payment ->
            when (filter) {
                HistoryFilter.ALL -> true
                HistoryFilter.PAID_OUT -> payment.directionEnum == DebtDirection.OWED_BY_ME
                HistoryFilter.RECEIVED -> payment.directionEnum == DebtDirection.OWED_TO_ME
            }
        }
        .groupBy { LedgerFormatters.formatMonthYear(it.paidAtMillis) }
        .map { (monthLabel, monthPayments) ->
            MonthPaymentGroup(
                label = monthLabel,
                totalCents = monthPayments.sumOf { it.amountCents },
                payments = monthPayments,
            )
        }

@Composable
fun PaymentHistoryScreen(
    uiState: UiState<LedgerSnapshot>,
    selectedFilter: HistoryFilter,
    onFilterChange: (HistoryFilter) -> Unit,
    onRetry: () -> Unit,
    onOpenDebtDetail: (String) -> Unit,
    onDeletePayment: (Payment) -> Unit,
) {
    val extended = AstorThemeTokens.extended
    val reducedMotion = LocalReducedMotion.current
    var paymentToReverse by remember { mutableStateOf<Payment?>(null) }

    paymentToReverse?.let { target ->
        AlertDialog(
            onDismissRequest = { paymentToReverse = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = "Reverse Payment?",
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Text(
                    text = "Remove ${LedgerFormatters.formatCents(target.amountCents)} for \"${target.debtTitle}\" and restore it to the debt's remaining balance?",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePayment(target)
                        paymentToReverse = null
                    }
                ) {
                    Text(
                        text = "Reverse",
                        color = extended.owedByMe,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { paymentToReverse = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.section_payment_history),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Chronological partial & full settlements",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HistoryFilter.entries.forEach { filter ->
                    val selected = filter == selectedFilter
                    FilterChip(
                        selected = selected,
                        onClick = { onFilterChange(filter) },
                        label = {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        },
                        modifier = Modifier.testTag("history_filter_${filter.name.lowercase()}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outlineVariant,
                            selectedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            val paymentsSource = (uiState as? UiState.Success)?.data?.payments
            val monthGroups = remember(paymentsSource, selectedFilter) {
                if (paymentsSource == null) {
                    emptyList()
                } else {
                    groupPaymentsByMonth(payments = paymentsSource, filter = selectedFilter)
                }
            }

            val contentState: HistoryContentState = when (uiState) {
                is UiState.Loading -> HistoryContentState.Loading
                is UiState.Error -> HistoryContentState.Error(uiState.message)
                is UiState.Success -> if (monthGroups.isEmpty()) {
                    HistoryContentState.Empty
                } else {
                    HistoryContentState.ListContent(monthGroups)
                }
            }

            AnimatedContent(
                targetState = contentState,
                transitionSpec = { AstorMotion.stateContentTransform(reducedMotion) },
                contentKey = { it::class },
                label = "history_content_state",
                modifier = Modifier.weight(1f),
            ) { state ->
                when (state) {
                    HistoryContentState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    is HistoryContentState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = extended.owedByMeContainer,
                            border = BorderStroke(1.dp, extended.owedByMe.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                OutlinedButton(onClick = onRetry) {
                                    Text(stringResource(R.string.action_retry))
                                }
                            }
                        }
                    }

                    HistoryContentState.Empty -> {
                        EmptyLedgerState(
                            title = stringResource(R.string.empty_history_title),
                            body = stringResource(R.string.empty_history_body),
                        )
                    }

                    is HistoryContentState.ListContent -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 20.dp,
                                end = 20.dp,
                                top = 8.dp,
                                bottom = 96.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            state.monthGroups.forEach { group ->
                                item(
                                    key = "month_${group.label}",
                                    contentType = "month_header",
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 8.dp, bottom = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = group.label.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = extended.goldAccent,
                                        )
                                        Text(
                                            text = "${group.payments.size} · ${LedgerFormatters.formatCents(group.totalCents)}",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                items(
                                    items = group.payments,
                                    key = { it.id },
                                    contentType = { "payment_row" },
                                ) { payment ->
                                    val isOutflow = payment.directionEnum == DebtDirection.OWED_BY_ME
                                    val amountColor = if (isOutflow) extended.owedByMe else extended.owedToMe
                                    val prefix = if (isOutflow) "-" else "+"

                                    Surface(
                                        onClick = { onOpenDebtDetail(payment.debtId) },
                                        enabled = payment.debtId.isNotBlank(),
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = (if (reducedMotion) Modifier else Modifier.animateItem(
                                            placementSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                        ))
                                            .fillMaxWidth()
                                            .testTag("history_payment_${payment.id}"),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = payment.debtTitle,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Spacer(Modifier.height(2.dp))
                                                Text(
                                                    text = "${payment.counterparty} · ${LedgerFormatters.formatShortDate(payment.paidAtMillis)} · ${payment.methodEnum.displayLabel}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (payment.note.isNotBlank()) {
                                                    Spacer(Modifier.height(2.dp))
                                                    Text(
                                                        text = payment.note,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }

                                            Spacer(Modifier.width(10.dp))

                                            Text(
                                                text = "$prefix${LedgerFormatters.formatCents(payment.amountCents)}",
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = amountColor,
                                            )

                                            IconButton(
                                                onClick = { paymentToReverse = payment },
                                                modifier = Modifier.testTag("history_reverse_${payment.id}"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Delete,
                                                    contentDescription = stringResource(R.string.cd_delete_payment),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp),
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
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF050D0A)
@Composable
private fun PreviewPaymentHistoryScreen() {
    AstorTheme {
        PaymentHistoryScreen(
            uiState = UiState.Success(PreviewData.snapshot),
            selectedFilter = HistoryFilter.ALL,
            onFilterChange = {},
            onRetry = {},
            onOpenDebtDetail = {},
            onDeletePayment = {},
        )
    }
}
