package com.example.ui.sheets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Debt
import com.example.data.model.LedgerFormatters
import com.example.data.model.PaymentMethod
import com.example.data.repository.PaymentDraft
import com.example.ui.preview.PreviewData
import com.example.ui.theme.AstorMotion
import com.example.ui.theme.AstorTheme
import com.example.ui.theme.AstorThemeTokens
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.rememberLastNonNullText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordPaymentSheet(
    debt: Debt,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (PaymentDraft) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extended = AstorThemeTokens.extended
    val reducedMotion = LocalReducedMotion.current
    val remainingCents = debt.remainingAmountCents

    var amountText by remember(debt.id) { mutableStateOf("") }
    var paidAtMillis by remember(debt.id) { mutableLongStateOf(System.currentTimeMillis()) }
    var method by remember(debt.id) { mutableStateOf(PaymentMethod.BANK_TRANSFER) }
    var note by remember(debt.id) { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = paidAtMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { paidAtMillis = it }
                        showDatePicker = false
                    }
                ) {
                    Text("Set Date")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    AstorModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.action_record_payment),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, extended.goldHairline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = debt.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = debt.counterparty,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                        Text(
                            text = LedgerFormatters.formatCents(remainingCents),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = extended.goldBright,
                        )
                        Text(
                            text = "remaining",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it; errorMessage = null },
                label = { Text("Payment Amount (partial or full)") },
                prefix = { Text("₱") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                colors = astorTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_amount_input"),
            )

            // Quick-fill chips for partial or full settlement
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val quickPresets = listOf(
                    "Full Remaining" to remainingCents,
                    "50%" to (remainingCents / 2L).coerceAtLeast(1L),
                    "25%" to (remainingCents / 4L).coerceAtLeast(1L),
                )
                quickPresets.forEach { (label, presetCents) ->
                    AssistChip(
                        onClick = {
                            amountText = LedgerFormatters.centsToInputText(presetCents)
                            errorMessage = null
                        },
                        label = {
                            Text("$label (${LedgerFormatters.formatCents(presetCents)})")
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            labelColor = extended.goldAccent,
                        ),
                        border = BorderStroke(1.dp, extended.goldHairline),
                    )
                }
            }

            // Date selector
            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_date_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.CalendarMonth,
                    contentDescription = null,
                    tint = extended.goldAccent,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Payment Date: ${LedgerFormatters.formatMediumDate(paidAtMillis)}",
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            // Payment Method
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "PAYMENT METHOD",
                    style = MaterialTheme.typography.labelSmall,
                    color = extended.goldAccent,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PaymentMethod.entries.forEach { option ->
                        val selected = method == option
                        FilterChip(
                            selected = selected,
                            onClick = { method = option },
                            label = { Text(option.displayLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 300) note = it },
                label = { Text("Memo or Reference (optional)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = astorTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_note_input"),
            )

            val displayedError = rememberLastNonNullText(errorMessage)
            AnimatedVisibility(
                visible = errorMessage != null,
                enter = AstorMotion.expandableSectionEnter(reducedMotion),
                exit = AstorMotion.expandableSectionExit(reducedMotion),
            ) {
                Text(
                    text = displayedError,
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.owedByMe,
                )
            }

            Button(
                onClick = {
                    val cents = LedgerFormatters.parsePesosToCents(amountText)
                    when {
                        cents == null -> errorMessage = "Enter a valid payment amount greater than ₱0."
                        cents > remainingCents -> errorMessage = "Amount exceeds remaining balance of ${LedgerFormatters.formatCents(remainingCents)}."
                        else -> {
                            onSubmit(
                                PaymentDraft(
                                    debtId = debt.id,
                                    amountCents = cents,
                                    paidAtMillis = paidAtMillis,
                                    method = method,
                                    note = note.trim(),
                                )
                            )
                        }
                    }
                },
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("confirm_payment_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Text(
                    text = if (isSaving) "Recording..." else stringResource(R.string.action_record_payment),
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF050D0A)
@Composable
private fun PreviewRecordPaymentSheet() {
    AstorTheme {
        RecordPaymentSheet(
            debt = PreviewData.debtOwedByMe,
            isSaving = false,
            onDismiss = {},
            onSubmit = {},
        )
    }
}
