package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Debt
import com.example.data.model.DebtDirection
import com.example.data.model.LedgerFormatters
import com.example.data.model.Payment
import com.example.data.repository.DebtDraft
import com.example.data.repository.LedgerRepository
import com.example.data.repository.PaymentDraft
import com.example.notifications.ReminderScheduler
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class LedgerFilter(val label: String) {
    ALL("All"),
    OWED_BY_ME("I Owe"),
    OWED_TO_ME("Owed to Me"),
    SETTLED("Settled"),
}

enum class LedgerSort(val label: String) {
    DUE_DATE("Due Date"),
    HIGHEST_BALANCE("Balance"),
    RECENT("Recent"),
}

enum class HistoryFilter(val label: String) {
    ALL("All"),
    PAID_OUT("Paid Out"),
    RECEIVED("Received"),
}

data class LedgerSnapshot(
    val debts: List<Debt> = emptyList(),
    val payments: List<Payment> = emptyList(),
) {
    val activeDebts: List<Debt> = debts.filter { !it.settled }

    val settledDebts: List<Debt> = debts.filter { it.settled }

    val totalOwedByMeCents: Long = activeDebts
        .filter { it.directionEnum == DebtDirection.OWED_BY_ME }
        .sumOf { it.remainingAmountCents }

    val totalOwedToMeCents: Long = activeDebts
        .filter { it.directionEnum == DebtDirection.OWED_TO_ME }
        .sumOf { it.remainingAmountCents }

    val netStandingCents: Long = totalOwedToMeCents - totalOwedByMeCents

    val upcomingDueDebts: List<Debt> = activeDebts
        .filter { it.dueDateMillis != null }
        .sortedBy { it.dueDateMillis ?: Long.MAX_VALUE }

    val activeReminderCount: Int =
        activeDebts.count { it.reminderEnabled && it.dueDateMillis != null }

    private val debtsById: Map<String, Debt> = debts.associateBy { it.id }

    private val paymentsByDebtId: Map<String, List<Payment>> = payments.groupBy { it.debtId }

    fun overdueCount(nowMillis: Long = System.currentTimeMillis()): Int =
        upcomingDueDebts.count { debt ->
            val due = debt.dueDateMillis ?: return@count false
            LedgerFormatters.daysUntilDue(due, nowMillis) < 0L
        }

    val overdueCount: Int
        get() = overdueCount()

    fun debtById(id: String): Debt? = debtsById[id]

    fun paymentsForDebt(debtId: String): List<Payment> =
        paymentsByDebtId[debtId].orEmpty()
}

@OptIn(ExperimentalCoroutinesApi::class)
class LedgerViewModel(
    private val repository: LedgerRepository,
    private val reminderScheduler: ReminderScheduler,
    private val currentUserId: String,
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)

    private val _ledgerFilter = MutableStateFlow(LedgerFilter.ALL)
    val ledgerFilter: StateFlow<LedgerFilter> = _ledgerFilter.asStateFlow()

    private val _ledgerSort = MutableStateFlow(LedgerSort.DUE_DATE)
    val ledgerSort: StateFlow<LedgerSort> = _ledgerSort.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _historyFilter = MutableStateFlow(HistoryFilter.ALL)
    val historyFilter: StateFlow<HistoryFilter> = _historyFilter.asStateFlow()

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val uiState: StateFlow<UiState<LedgerSnapshot>> = retryTrigger
        .flatMapLatest {
            combine(
                repository.observeDebts(currentUserId)
                    .onEach { debts ->
                        runCatching { reminderScheduler.syncAllReminders(debts) }
                    },
                repository.observePayments(currentUserId),
            ) { debts, payments ->
                LedgerSnapshot(debts = debts, payments = payments)
            }
                .map<LedgerSnapshot, UiState<LedgerSnapshot>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing ledger streams", rootError)
                    emit(
                        UiState.Error(
                            rootError.message ?: "Unable to sync your Astor ledger right now."
                        )
                    )
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    fun retry() {
        retryTrigger.value += 1
    }

    fun setLedgerFilter(filter: LedgerFilter) {
        _ledgerFilter.value = filter
    }

    fun setLedgerSort(sort: LedgerSort) {
        _ledgerSort.value = sort
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setHistoryFilter(filter: HistoryFilter) {
        _historyFilter.value = filter
    }

    fun hasNotificationPermission(): Boolean = reminderScheduler.hasNotificationPermission()

    fun clearAllReminders() {
        reminderScheduler.clearAllReminders()
    }

    fun sendTestReminder() {
        val sent = reminderScheduler.sendTestReminder()
        viewModelScope.launch {
            if (sent) {
                _messages.emit("Test reminder notification sent.")
            } else {
                _messages.emit("Enable notification permission to receive reminders.")
            }
        }
    }

    fun saveDebt(draft: DebtDraft, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.saveDebt(currentUserId, draft)
            _isMutating.value = false
            result.fold(
                onSuccess = {
                    val verb = if (draft.id.isNullOrBlank()) "Entry added to ledger." else "Entry updated."
                    _messages.emit(verb)
                    onSuccess()
                },
                onFailure = { error ->
                    _messages.emit(error.message ?: "Could not save debt entry.")
                }
            )
        }
    }

    fun updateReminder(debtId: String, enabled: Boolean, daysBefore: Int) {
        viewModelScope.launch {
            val result = repository.updateReminderSettings(
                userId = currentUserId,
                debtId = debtId,
                enabled = enabled,
                daysBefore = daysBefore,
            )
            result.fold(
                onSuccess = {
                    if (!enabled) {
                        reminderScheduler.cancelReminder(debtId)
                        _messages.emit("Reminder turned off.")
                    } else {
                        _messages.emit("Reminder set (${LedgerFormatters.reminderLeadLabel(daysBefore)}).")
                    }
                },
                onFailure = { error ->
                    _messages.emit(error.message ?: "Could not update reminder.")
                }
            )
        }
    }

    fun recordPayment(draft: PaymentDraft, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.recordPayment(currentUserId, draft)
            _isMutating.value = false
            result.fold(
                onSuccess = { becameSettled ->
                    if (becameSettled) {
                        reminderScheduler.cancelReminder(draft.debtId)
                        _messages.emit("Payment logged: account settled in full.")
                    } else {
                        val formatted = LedgerFormatters.formatCents(draft.amountCents)
                        _messages.emit("Recorded $formatted payment.")
                    }
                    onSuccess()
                },
                onFailure = { error ->
                    _messages.emit(error.message ?: "Could not record payment.")
                }
            )
        }
    }

    fun deletePayment(payment: Payment) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.deletePayment(currentUserId, payment)
            _isMutating.value = false
            result.fold(
                onSuccess = {
                    _messages.emit("Payment reversed and balance restored.")
                },
                onFailure = { error ->
                    _messages.emit(error.message ?: "Could not reverse payment.")
                }
            )
        }
    }

    fun deleteDebt(debtId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.deleteDebt(currentUserId, debtId)
            _isMutating.value = false
            result.fold(
                onSuccess = {
                    reminderScheduler.cancelReminder(debtId)
                    _messages.emit("Entry removed from ledger.")
                    onDeleted()
                },
                onFailure = { error ->
                    _messages.emit(error.message ?: "Could not delete entry.")
                }
            )
        }
    }

    private companion object {
        const val TAG = "LedgerVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
