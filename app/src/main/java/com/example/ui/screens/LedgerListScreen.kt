package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Debt
import com.example.data.model.DebtDirection
import com.example.ui.components.DebtLedgerCard
import com.example.ui.components.EmptyLedgerState
import com.example.ui.theme.AstorThemeTokens
import com.example.ui.viewmodel.LedgerFilter
import com.example.ui.viewmodel.LedgerSnapshot
import com.example.ui.viewmodel.LedgerSort
import com.example.ui.viewmodel.UiState

@Composable
fun LedgerListScreen(
    uiState: UiState<LedgerSnapshot>,
    selectedFilter: LedgerFilter,
    selectedSort: LedgerSort,
    searchQuery: String,
    onFilterChange: (LedgerFilter) -> Unit,
    onSortChange: (LedgerSort) -> Unit,
    onSearchChange: (String) -> Unit,
    onRetry: () -> Unit,
    onOpenDebtDetail: (String) -> Unit,
    onQuickPayDebt: (Debt) -> Unit,
    onAddDebt: () -> Unit,
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
        ) {
            // Header + Sort
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.nav_ledger),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Sorted by ${selectedSort.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Box {
                    IconButton(
                        onClick = { sortMenuExpanded = true },
                        modifier = Modifier.testTag("ledger_sort_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Sort,
                            contentDescription = "Sort ledger",
                            tint = AstorThemeTokens.extended.goldAccent,
                        )
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        LedgerSort.entries.forEach { sort ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = sort.label,
                                        color = if (sort == selectedSort) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                },
                                onClick = {
                                    onSortChange(sort)
                                    sortMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Search input
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = {
                    Text(
                        text = "Search by name, title, or note",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.cd_clear_search),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("ledger_search_input"),
            )

            Spacer(Modifier.height(12.dp))

            // Filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LedgerFilter.entries.forEach { filter ->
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
                        modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}"),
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

            when (uiState) {
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }

                is UiState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = AstorThemeTokens.extended.owedByMeContainer,
                        border = BorderStroke(1.dp, AstorThemeTokens.extended.owedByMe.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = uiState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            OutlinedButton(onClick = onRetry) {
                                Text(stringResource(R.string.action_retry))
                            }
                        }
                    }
                }

                is UiState.Success -> {
                    val filteredDebts = remember(
                        uiState.data.debts,
                        selectedFilter,
                        selectedSort,
                        searchQuery
                    ) {
                        val query = searchQuery.trim().lowercase()
                        uiState.data.debts
                            .filter { debt ->
                                val matchesFilter = when (selectedFilter) {
                                    LedgerFilter.ALL -> true
                                    LedgerFilter.OWED_BY_ME -> !debt.settled && debt.directionEnum == DebtDirection.OWED_BY_ME
                                    LedgerFilter.OWED_TO_ME -> !debt.settled && debt.directionEnum == DebtDirection.OWED_TO_ME
                                    LedgerFilter.SETTLED -> debt.settled
                                }
                                val matchesQuery = query.isEmpty() ||
                                    debt.title.lowercase().contains(query) ||
                                    debt.counterparty.lowercase().contains(query) ||
                                    debt.notes.lowercase().contains(query)
                                matchesFilter && matchesQuery
                            }
                            .let { list ->
                                when (selectedSort) {
                                    LedgerSort.DUE_DATE -> list.sortedWith(
                                        compareBy<Debt> { it.settled }
                                            .thenBy { it.dueDateMillis ?: Long.MAX_VALUE }
                                    )
                                    LedgerSort.HIGHEST_BALANCE -> list.sortedWith(
                                        compareBy<Debt> { it.settled }
                                            .thenByDescending { it.remainingAmountCents }
                                    )
                                    LedgerSort.RECENT -> list.sortedByDescending {
                                        it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L
                                    }
                                }
                            }
                    }

                    if (filteredDebts.isEmpty()) {
                        EmptyLedgerState(
                            title = if (searchQuery.isNotBlank()) "No Matching Entries" else "Nothing in ${selectedFilter.label}",
                            body = if (searchQuery.isNotBlank()) {
                                "Try a different counterparty, title, or clear your search filter."
                            } else {
                                "Add a debt or IOU to track balances, partial payments, and due-date reminders."
                            },
                            actionLabel = if (searchQuery.isBlank()) stringResource(R.string.action_add_debt) else null,
                            onAction = if (searchQuery.isBlank()) onAddDebt else null,
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 20.dp,
                                end = 20.dp,
                                top = 8.dp,
                                bottom = 104.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(filteredDebts, key = { it.id }) { debt ->
                                DebtLedgerCard(
                                    debt = debt,
                                    onClick = { onOpenDebtDetail(debt.id) },
                                    onQuickPay = { onQuickPayDebt(debt) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
