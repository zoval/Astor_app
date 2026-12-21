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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Debt
import com.example.data.model.DebtDirection
import com.example.data.model.LedgerFormatters
import com.example.data.model.Payment
import com.example.ui.components.ArtDecoHeroCard
import com.example.ui.components.DirectionBadge
import com.example.ui.components.GoldProgressBar
import com.example.ui.theme.AstorMotion
import com.example.ui.theme.AstorThemeTokens
import com.example.ui.theme.LocalReducedMotion

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtDetailScreen(
    debt: Debt?,
    payments: List<Payment>,
    onNavigateBack: () -> Unit,
    onEditDebt: (Debt) -> Unit,
    onDeleteDebt: (Debt) -> Unit,
    onRecordPayment: (Debt) -> Unit,
    onToggleReminder: (Debt, Boolean) -> Unit,
    onDeletePayment: (Payment) -> Unit,
) {
    val extended = AstorThemeTokens.extended
    val reducedMotion = LocalReducedMotion.current
    var showDeleteDebtDialog by remember { mutableStateOf(false) }
    var paymentToReverse by remember { mutableStateOf<Payment?>(null) }

    if (debt == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Entry Not Found",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = onNavigateBack) {
                Text("Return to Ledger")
            }
        }
        return
    }

    if (showDeleteDebtDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDebtDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = "Remove Entry?",
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Text(
                    text = "This deletes \"${debt.title}\" and all ${payments.size} recorded payment(s) linked to it.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDebtDialog = false
                        onDeleteDebt(debt)
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = extended.owedByMe,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDebtDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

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
                    text = "Remove ${LedgerFormatters.formatCents(target.amountCents)} from payment history and restore it to the remaining balance?",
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

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    text = debt.title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            navigationIcon = {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.testTag("detail_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_navigate_back),
                    )
                }
            },
            actions = {
                IconButton(
                    onClick = { onEditDebt(debt) },
                    modifier = Modifier.testTag("detail_edit_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.cd_edit_debt),
                    )
                }
                IconButton(
                    onClick = { showDeleteDebtDialog = true },
                    modifier = Modifier.testTag("detail_delete_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.cd_delete_debt),
                        tint = extended.owedByMe,
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                titleContentColor = MaterialTheme.colorScheme.onBackground,
                navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                actionIconContentColor = MaterialTheme.colorScheme.onBackground,
            ),
        )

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
                    top = 8.dp,
                    bottom = 40.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item(key = "eyebrow", contentType = "eyebrow") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        DirectionBadge(direction = debt.directionEnum, settled = debt.settled)
                        Text(
                            text = "${debt.counterparty} · ${debt.categoryEnum.displayLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                item(key = "balance_hero", contentType = "balance_hero") {
                    ArtDecoHeroCard {
                        Text(
                            text = if (debt.settled) "SETTLED PRINCIPAL" else "REMAINING BALANCE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        val heroAmountCents = if (debt.settled) debt.totalAmountCents else debt.remainingAmountCents
                        AnimatedContent(
                            targetState = heroAmountCents,
                            transitionSpec = { AstorMotion.balanceRollTransform(reducedMotion) },
                            label = "detail_balance_roll",
                        ) { cents ->
                            Text(
                                text = LedgerFormatters.formatCents(cents),
                                style = MaterialTheme.typography.displayLarge,
                                color = if (debt.settled) extended.goldBright else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        GoldProgressBar(
                            progress = debt.progressFraction,
                            settled = debt.settled,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${LedgerFormatters.formatCents(debt.paidAmountCents)} paid",
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.goldAccent,
                            )
                            Text(
                                text = "of ${LedgerFormatters.formatCents(debt.totalAmountCents)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Reminder strip
                item(key = "reminder_card", contentType = "reminder_card") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = if (debt.reminderEnabled && debt.dueDateMillis != null && !debt.settled) {
                                        Icons.Outlined.NotificationsActive
                                    } else {
                                        Icons.Outlined.NotificationsOff
                                    },
                                    contentDescription = null,
                                    tint = if (debt.reminderEnabled && !debt.settled && debt.dueDateMillis != null) {
                                        extended.goldAccent
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                                Column {
                                    val dueMillis = debt.dueDateMillis
                                    Text(
                                        text = if (dueMillis != null) {
                                            "Due ${LedgerFormatters.formatMediumDate(dueMillis)}"
                                        } else {
                                            "No due date set"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = when {
                                            debt.settled -> "Reminders off for settled account"
                                            dueMillis == null -> "Edit entry to add a due date"
                                            debt.reminderEnabled -> "Remind ${LedgerFormatters.reminderLeadLabel(debt.reminderDaysBefore).lowercase()}"
                                            else -> "Reminder paused"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            if (!debt.settled && debt.dueDateMillis != null) {
                                Switch(
                                    checked = debt.reminderEnabled,
                                    onCheckedChange = { enabled -> onToggleReminder(debt, enabled) },
                                    modifier = Modifier.testTag("detail_reminder_switch"),
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    ),
                                )
                            }
                        }
                    }
                }

                // Primary Record Payment CTA / Settled Banner
                item(key = "record_payment_cta", contentType = "record_cta") {
                    AnimatedContent(
                        targetState = debt.settled,
                        transitionSpec = { AstorMotion.stateContentTransform(reducedMotion) },
                        label = "detail_settlement_cta",
                    ) { settled ->
                        if (!settled) {
                            Button(
                                onClick = { onRecordPayment(debt) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("detail_record_payment_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            ) {
                                Text(
                                    text = stringResource(R.string.action_record_payment),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(1.dp, extended.goldHairline),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = extended.goldAccent,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Account Settled in Full",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = extended.goldBright,
                                    )
                                }
                            }
                        }
                    }
                }

                if (debt.notes.isNotBlank()) {
                    item(key = "notes_card", contentType = "notes") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "NOTES",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extended.goldAccent,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = debt.notes,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                // Payment History Section
                item(key = "history_heading", contentType = "payments_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.section_payment_history),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${payments.size} ${if (payments.size == 1) "entry" else "entries"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (payments.isEmpty()) {
                    item(key = "no_payments_for_debt", contentType = "empty_payments") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "No partial or full payments recorded yet. Tap Record Payment above to log your first installment.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp),
                            )
                        }
                    }
                } else {
                    items(
                        items = payments,
                        key = { it.id },
                        contentType = { "payment_row" },
                    ) { payment ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = (if (reducedMotion) Modifier else Modifier.animateItem(
                                placementSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            )).fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = LedgerFormatters.formatMediumDate(payment.paidAtMillis),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = buildString {
                                            append(payment.methodEnum.displayLabel)
                                            if (payment.note.isNotBlank()) {
                                                append(" · ")
                                                append(payment.note)
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                Spacer(Modifier.width(10.dp))

                                val prefix = if (payment.directionEnum == DebtDirection.OWED_BY_ME) "-" else "+"
                                Text(
                                    text = "$prefix${LedgerFormatters.formatCents(payment.amountCents)}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (payment.directionEnum == DebtDirection.OWED_BY_ME) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        extended.owedToMe
                                    },
                                )

                                IconButton(
                                    onClick = { paymentToReverse = payment },
                                    modifier = Modifier.testTag("reverse_payment_${payment.id}"),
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

@Preview(showBackground = true, backgroundColor = 0xFF050D0A)
@Composable
private fun PreviewDebtDetailScreen() {
    val debt = PreviewData.debtOwedByMe
    AstorTheme {
        DebtDetailScreen(
            debt = debt,
            payments = PreviewData.payments.filter { it.debtId == debt.id },
            onNavigateBack = {},
            onEditDebt = {},
            onDeleteDebt = {},
            onRecordPayment = {},
            onToggleReminder = { _, _ -> },
            onDeletePayment = {},
        )
    }
}
