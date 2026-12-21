package com.example.ui.sheets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Debt
import com.example.data.model.DebtCategory
import com.example.data.model.DebtDirection
import com.example.data.model.LedgerFormatters
import com.example.data.repository.DebtDraft
import com.example.ui.preview.PreviewData
import com.example.ui.theme.AstorMotion
import com.example.ui.theme.AstorTheme
import com.example.ui.theme.AstorThemeTokens
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.rememberLastNonNullText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditDebtSheet(
    existingDebt: Debt?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSave: (DebtDraft) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extended = AstorThemeTokens.extended
    val reducedMotion = LocalReducedMotion.current
    val isEditing = existingDebt != null

    var direction by remember(existingDebt) {
        mutableStateOf(existingDebt?.directionEnum ?: DebtDirection.OWED_BY_ME)
    }
    var title by remember(existingDebt) { mutableStateOf(existingDebt?.title ?: "") }
    var counterparty by remember(existingDebt) { mutableStateOf(existingDebt?.counterparty ?: "") }
    var totalAmountText by remember(existingDebt) {
        mutableStateOf(existingDebt?.let { LedgerFormatters.centsToInputText(it.totalAmountCents) } ?: "")
    }
    var initialPaidText by remember(existingDebt) { mutableStateOf("") }
    var category by remember(existingDebt) {
        mutableStateOf(existingDebt?.categoryEnum ?: DebtCategory.PERSONAL)
    }
    var dueDateMillis by remember(existingDebt) { mutableStateOf(existingDebt?.dueDateMillis) }
    var reminderEnabled by remember(existingDebt) { mutableStateOf(existingDebt?.reminderEnabled ?: false) }
    var reminderDaysBefore by remember(existingDebt) { mutableIntStateOf(existingDebt?.reminderDaysBefore ?: 1) }
    var notes by remember(existingDebt) { mutableStateOf(existingDebt?.notes ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = dueDateMillis ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dueDateMillis = datePickerState.selectedDateMillis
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
            DatePicker(state = datePickerState)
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
                text = if (isEditing) "Edit Ledger Entry" else "New Ledger Entry",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // Direction toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DebtDirection.entries.forEach { option ->
                    val selected = direction == option
                    val accent = if (option == DebtDirection.OWED_BY_ME) extended.owedByMe else extended.owedToMe
                    val container = if (option == DebtDirection.OWED_BY_ME) extended.owedByMeContainer else extended.owedToMeContainer
                    val animColorSpec = if (reducedMotion) snap() else tween<Color>(AstorMotion.DURATION_FAST)
                    val animatedContainer by animateColorAsState(
                        targetValue = if (selected) container else MaterialTheme.colorScheme.surfaceContainer,
                        animationSpec = animColorSpec,
                        label = "direction_container",
                    )
                    val animatedBorder by animateColorAsState(
                        targetValue = if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
                        animationSpec = animColorSpec,
                        label = "direction_border",
                    )
                    val animatedLabel by animateColorAsState(
                        targetValue = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = animColorSpec,
                        label = "direction_label",
                    )

                    Surface(
                        onClick = { direction = option },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("direction_option_${option.name.lowercase()}"),
                        shape = RoundedCornerShape(12.dp),
                        color = animatedContainer,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = animatedBorder,
                        ),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = option.displayLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = animatedLabel,
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 120) title = it; validationError = null },
                label = { Text("Title (e.g. Apartment Deposit)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                shape = RoundedCornerShape(12.dp),
                colors = astorTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("debt_title_input"),
            )

            OutlinedTextField(
                value = counterparty,
                onValueChange = { if (it.length <= 100) counterparty = it; validationError = null },
                label = {
                    Text(
                        if (direction == DebtDirection.OWED_BY_ME) "Owed to (Person or Bank)"
                        else "Owed by (Person or Party)"
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                shape = RoundedCornerShape(12.dp),
                colors = astorTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("debt_counterparty_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = totalAmountText,
                    onValueChange = { totalAmountText = it; validationError = null },
                    label = { Text("Total Amount") },
                    prefix = { Text("₱") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = astorTextFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("debt_amount_input"),
                )

                if (!isEditing) {
                    OutlinedTextField(
                        value = initialPaidText,
                        onValueChange = { initialPaidText = it; validationError = null },
                        label = { Text("Already Paid") },
                        prefix = { Text("₱") },
                        placeholder = { Text("0.00") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        colors = astorTextFieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("debt_initial_paid_input"),
                    )
                }
            }

            // Category chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "CATEGORY",
                    style = MaterialTheme.typography.labelSmall,
                    color = extended.goldAccent,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DebtCategory.entries.forEach { cat ->
                        val selected = category == cat
                        FilterChip(
                            selected = selected,
                            onClick = { category = cat },
                            label = { Text(cat.displayLabel) },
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

            // Due Date & Reminder
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            modifier = Modifier.testTag("debt_due_date_button"),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarMonth,
                                contentDescription = null,
                                tint = extended.goldAccent,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = dueDateMillis?.let { "Due ${LedgerFormatters.formatMediumDate(it)}" }
                                    ?: "Add Due Date",
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        if (dueDateMillis != null) {
                            IconButton(
                                onClick = {
                                    dueDateMillis = null
                                    reminderEnabled = false
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Clear due date",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = dueDateMillis != null,
                        enter = AstorMotion.expandableSectionEnter(reducedMotion),
                        exit = AstorMotion.expandableSectionExit(reducedMotion),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Payment Reminder",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Local notification at 9:00 AM",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = reminderEnabled,
                                    onCheckedChange = { enabled ->
                                        reminderEnabled = enabled
                                        if (enabled) onRequestNotificationPermission()
                                    },
                                    modifier = Modifier.testTag("debt_reminder_switch"),
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                                    ),
                                )
                            }

                            AnimatedVisibility(
                                visible = reminderEnabled,
                                enter = AstorMotion.expandableSectionEnter(reducedMotion),
                                exit = AstorMotion.expandableSectionExit(reducedMotion),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf(0, 1, 3, 7).forEach { days ->
                                        val selected = reminderDaysBefore == days
                                        FilterChip(
                                            selected = selected,
                                            onClick = { reminderDaysBefore = days },
                                            label = { Text(LedgerFormatters.reminderLeadLabel(days)) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = extended.goldBright,
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 500) notes = it },
                label = { Text("Notes (optional)") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(12.dp),
                colors = astorTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("debt_notes_input"),
            )

            val displayedError = rememberLastNonNullText(validationError)
            AnimatedVisibility(
                visible = validationError != null,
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
                    val trimmedTitle = title.trim()
                    val trimmedParty = counterparty.trim()
                    val totalCents = LedgerFormatters.parsePesosToCents(totalAmountText)
                    val initialPaidCents = if (initialPaidText.isBlank()) {
                        0L
                    } else {
                        LedgerFormatters.parsePesosToCents(initialPaidText, allowZero = true)
                    }

                    when {
                        trimmedTitle.isEmpty() -> validationError = "Please enter a title."
                        trimmedParty.isEmpty() -> validationError = "Please enter a person or institution."
                        totalCents == null -> validationError = "Please enter a valid total amount greater than ₱0."
                        initialPaidCents == null -> validationError = "Already paid amount must be a valid number."
                        !isEditing && initialPaidCents > totalCents -> validationError = "Already paid cannot exceed total amount."
                        else -> {
                            onSave(
                                DebtDraft(
                                    id = existingDebt?.id,
                                    title = trimmedTitle,
                                    counterparty = trimmedParty,
                                    direction = direction,
                                    category = category,
                                    totalAmountCents = totalCents,
                                    initialPaidAmountCents = initialPaidCents,
                                    dueDateMillis = dueDateMillis,
                                    reminderEnabled = reminderEnabled && dueDateMillis != null,
                                    reminderDaysBefore = reminderDaysBefore,
                                    notes = notes.trim(),
                                )
                            )
                        }
                    }
                },
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_debt_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Text(
                    text = if (isSaving) "Saving..." else if (isEditing) stringResource(R.string.action_update_entry) else stringResource(R.string.action_save_entry),
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
internal fun astorTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Preview(name = "Add debt", showBackground = true, backgroundColor = 0xFF050D0A)
@Composable
private fun PreviewAddDebtSheet() {
    AstorTheme {
        AddEditDebtSheet(
            existingDebt = null,
            isSaving = false,
            onDismiss = {},
            onRequestNotificationPermission = {},
            onSave = {},
        )
    }
}

@Preview(name = "Edit debt", showBackground = true, backgroundColor = 0xFF050D0A)
@Composable
private fun PreviewEditDebtSheet() {
    AstorTheme {
        AddEditDebtSheet(
            existingDebt = PreviewData.debtOwedByMe,
            isSaving = false,
            onDismiss = {},
            onRequestNotificationPermission = {},
            onSave = {},
        )
    }
}
