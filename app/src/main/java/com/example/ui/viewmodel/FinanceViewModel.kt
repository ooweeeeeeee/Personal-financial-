package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DailySpend
import com.example.data.DebtType
import com.example.data.ExtraIncomeItem
import com.example.data.FinanceProfile
import com.example.data.FinanceRepository
import com.example.data.FinanceSummary
import com.example.data.MonthlyBill
import com.example.data.MonthlySnapshot
import com.example.data.PayFrequency
import com.example.data.PayStream
import com.example.data.SavingsCategory
import com.example.data.SavingsGoal
import com.example.data.SpendImportance
import com.example.data.WipeMonthOptions
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface FinanceUiState {
    data object Loading : FinanceUiState
    data class Success(val summary: FinanceSummary) : FinanceUiState
    data class Error(val message: String) : FinanceUiState
}

enum class BillFilter(val label: String) {
    ALL("All"),
    TO_GO("To Go"),
    PAID("Paid"),
    DEBT("Has Debt")
}

enum class BillSort(val label: String) {
    SHEET_ORDER("Sheet Order"),
    DUE_DAY("Due Date"),
    AMOUNT_DESC("Highest Amount"),
    NAME_ASC("Name A–Z")
}

class FinanceViewModel(
    private val repository: FinanceRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _billFilter = MutableStateFlow(BillFilter.ALL)
    val billFilter: StateFlow<BillFilter> = _billFilter.asStateFlow()

    private val _billSort = MutableStateFlow(BillSort.SHEET_ORDER)
    val billSort: StateFlow<BillSort> = _billSort.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessage = _snackbarMessage.asSharedFlow()

    private val coreStreamsFlow = combine(
        repository.observeProfile(currentUserId),
        repository.observePayStreams(currentUserId),
        repository.observeBills(currentUserId)
    ) { profile, payStreams, bills ->
        Triple(profile, payStreams, bills)
    }

    private data class ExtendedLedgerStreams(
        val extraIncomes: List<ExtraIncomeItem>,
        val savingsGoals: List<SavingsGoal>,
        val monthlySnapshots: List<MonthlySnapshot>,
        val dailySpends: List<DailySpend>
    )

    private val extendedStreamsFlow = combine(
        repository.observeExtraIncomes(currentUserId),
        repository.observeSavingsGoals(currentUserId),
        repository.observeMonthlySnapshots(currentUserId),
        repository.observeDailySpends(currentUserId)
    ) { extraIncomes, savingsGoals, monthlySnapshots, dailySpends ->
        ExtendedLedgerStreams(extraIncomes, savingsGoals, monthlySnapshots, dailySpends)
    }

    val uiState: StateFlow<FinanceUiState> = combine(
        coreStreamsFlow,
        extendedStreamsFlow
    ) { (profile, payStreams, bills), extended ->
        if (profile == null) {
            FinanceUiState.Loading
        } else {
            FinanceUiState.Success(
                FinanceSummary(
                    profile = profile,
                    payStreams = payStreams,
                    bills = bills,
                    extraIncomes = extended.extraIncomes,
                    savingsGoals = extended.savingsGoals,
                    monthlySnapshots = extended.monthlySnapshots,
                    dailySpends = extended.dailySpends
                )
            )
        }
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing financial workspace", rootError)
            emit(
                FinanceUiState.Error(
                    rootError.localizedMessage ?: "Unable to sync your financial ledger."
                )
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = FinanceUiState.Loading
        )

    init {
        ensureBaselineSeeded()
    }

    fun ensureBaselineSeeded() {
        viewModelScope.launch {
            val result = repository.seedBaselineIfEmpty(currentUserId)
            result.onFailure { err ->
                _snackbarMessage.tryEmit(
                    err.localizedMessage ?: "Could not initialize your workspace."
                )
            }
        }
    }

    fun setBillFilter(filter: BillFilter) {
        _billFilter.value = filter
    }

    fun setBillSort(sort: BillSort) {
        _billSort.value = sort
    }

    fun updateCurrentCalc(
        bankBalance: Double,
        expectedInflow: Double,
        calcExtra: Double
    ) {
        runMutation("Current Calc updated") {
            repository.updateCurrentCalc(currentUserId, bankBalance, expectedInflow, calcExtra)
        }
    }

    fun quickUpdateBankBalance(bankBalance: Double) {
        runMutation("Bank balance updated") {
            repository.quickUpdateBankBalance(currentUserId, bankBalance)
        }
    }

    fun quickUpdateDebtAccount(
        bill: MonthlyBill,
        debtBalance: Double,
        apr: Double,
        monthlyPayment: Double,
        autoUpdateDebt: Boolean
    ) {
        runMutation("${bill.name} balance & APR saved") {
            repository.quickUpdateDebtAccount(
                userId = currentUserId,
                bill = bill,
                debtBalance = debtBalance,
                apr = apr,
                monthlyPayment = monthlyPayment,
                autoUpdateDebt = autoUpdateDebt
            )
        }
    }

    fun updateMonthlyExtra(monthlyExtra: Double, monthlyExtraDescription: String) {
        runMutation("Monthly extra updated") {
            repository.updateMonthlyExtra(currentUserId, monthlyExtra, monthlyExtraDescription)
        }
    }

    fun logDailyPayAdvance(
        currentProfile: FinanceProfile,
        advanceAmount: Double,
        feeAmount: Double,
        saveAsDefaultFee: Boolean
    ) {
        val deduction = advanceAmount + feeAmount
        val formatted = String.format(java.util.Locale.US, "$%,.2f", deduction)
        runMutation("DailyPay -$formatted reflected in Expected") {
            repository.logDailyPayAdvance(
                userId = currentUserId,
                currentProfile = currentProfile,
                advanceAmount = advanceAmount,
                feeAmount = feeAmount,
                saveAsDefaultFee = saveAsDefaultFee
            )
        }
    }

    fun updateDailyPayTotals(
        advanceTotal: Double,
        feesTotal: Double,
        transferCount: Long,
        defaultFee: Double
    ) {
        runMutation("DailyPay settings updated") {
            repository.updateDailyPayTotals(
                userId = currentUserId,
                advanceTotal = advanceTotal,
                feesTotal = feesTotal,
                transferCount = transferCount,
                defaultFee = defaultFee
            )
        }
    }

    fun clearDailyPayAdvances() {
        runMutation("DailyPay cleared for payday") {
            repository.clearDailyPayAdvances(currentUserId)
        }
    }

    fun toggleBillPaid(bill: MonthlyBill) {
        val nextPaid = !bill.paid
        viewModelScope.launch {
            val result = repository.toggleBillPaid(currentUserId, bill, nextPaid)
            result
                .onSuccess { autoUpdatedBalance ->
                    if (autoUpdatedBalance != null) {
                        val formatted = String.format(java.util.Locale.US, "$%,.2f", autoUpdatedBalance)
                        _snackbarMessage.tryEmit("${bill.name} paid • Debt auto-updated to $formatted")
                    }
                }
                .onFailure { err ->
                    _snackbarMessage.tryEmit(err.localizedMessage ?: "Could not update bill status.")
                }
        }
    }

    fun resetAllBillsUnpaid(bills: List<MonthlyBill>) {
        val ids = bills.filter { it.paid }.map { it.id }
        if (ids.isEmpty()) {
            _snackbarMessage.tryEmit("All bills are already marked To Go.")
            return
        }
        runMutation("New month started — all bills marked To Go") {
            repository.resetAllBillsUnpaid(currentUserId, ids)
        }
    }

    fun saveBill(
        existingBill: MonthlyBill?,
        name: String,
        amount: Double,
        dueDay: Long,
        paid: Boolean,
        debtBalance: Double,
        debtType: DebtType,
        apr: Double,
        autoUpdateDebt: Boolean,
        nextSortOrder: Long
    ) {
        val order = existingBill?.sortOrder ?: nextSortOrder
        val message = if (existingBill == null) "Bill added" else "Bill updated"
        runMutation(message) {
            repository.saveBill(
                userId = currentUserId,
                existingBillId = existingBill?.id,
                name = name,
                amount = amount,
                dueDay = dueDay,
                paid = paid,
                debtBalance = debtBalance,
                debtType = debtType,
                apr = apr,
                autoUpdateDebt = autoUpdateDebt,
                sortOrder = order
            )
        }
    }

    fun deleteBill(billId: String) {
        runMutation("Bill removed") {
            repository.deleteBill(currentUserId, billId)
        }
    }

    fun logDebtPayment(bill: MonthlyBill, paymentAmount: Double, markBillPaid: Boolean) {
        runMutation("Payment logged for ${bill.name}") {
            repository.logDebtPayment(currentUserId, bill, paymentAmount, markBillPaid)
        }
    }

    fun savePayStream(
        existingStream: PayStream?,
        personName: String,
        payAmount: Double,
        frequency: PayFrequency,
        nextSortOrder: Long
    ) {
        val order = existingStream?.sortOrder ?: nextSortOrder
        val message = if (existingStream == null) "Pay schedule added" else "Pay schedule updated"
        runMutation(message) {
            repository.savePayStream(
                userId = currentUserId,
                existingStreamId = existingStream?.id,
                personName = personName,
                payAmount = payAmount,
                frequency = frequency,
                sortOrder = order
            )
        }
    }

    fun deletePayStream(streamId: String) {
        runMutation("Pay schedule removed") {
            repository.deletePayStream(currentUserId, streamId)
        }
    }

    // --- Itemized Extra Income Actions ---

    fun saveExtraIncome(
        existingItem: ExtraIncomeItem?,
        title: String,
        amount: Double,
        sourceNote: String,
        nextSortOrder: Long,
        clearLegacyProfileExtra: Boolean = false
    ) {
        val order = existingItem?.sortOrder ?: nextSortOrder
        val message = if (existingItem == null) "Extra income added" else "Extra income updated"
        runMutation(message) {
            repository.saveExtraIncome(
                userId = currentUserId,
                existingItemId = existingItem?.id,
                title = title,
                amount = amount,
                sourceNote = sourceNote,
                sortOrder = order,
                clearLegacyProfileExtra = clearLegacyProfileExtra
            )
        }
    }

    fun deleteExtraIncome(itemId: String, alsoClearLegacyProfileExtra: Boolean = false) {
        runMutation("Extra income removed") {
            repository.deleteExtraIncome(currentUserId, itemId, alsoClearLegacyProfileExtra)
        }
    }

    // --- Savings Goals Actions ---

    fun saveSavingsGoal(
        existingGoal: SavingsGoal?,
        name: String,
        category: SavingsCategory,
        note: String,
        currentAmount: Double,
        targetAmount: Double,
        monthlyContribution: Double,
        nextSortOrder: Long
    ) {
        val order = existingGoal?.sortOrder ?: nextSortOrder
        val message = if (existingGoal == null) "Savings goal created" else "Savings goal updated"
        runMutation(message) {
            repository.saveSavingsGoal(
                userId = currentUserId,
                existingGoalId = existingGoal?.id,
                name = name,
                category = category,
                note = note,
                currentAmount = currentAmount,
                targetAmount = targetAmount,
                monthlyContribution = monthlyContribution,
                sortOrder = order
            )
        }
    }

    fun adjustSavingsGoalAmount(goal: SavingsGoal, deltaAmount: Double) {
        val formatted = String.format(java.util.Locale.US, "$%,.2f", kotlin.math.abs(deltaAmount))
        val msg = if (deltaAmount >= 0.0) {
            "Added $formatted to ${goal.name}"
        } else {
            "Withdrew $formatted from ${goal.name}"
        }
        runMutation(msg) {
            repository.adjustSavingsGoalAmount(currentUserId, goal, deltaAmount)
        }
    }

    fun deleteSavingsGoal(goalId: String) {
        runMutation("Savings goal removed") {
            repository.deleteSavingsGoal(currentUserId, goalId)
        }
    }

    // --- New Month Snapshot & Wipe Actions ---

    fun archiveAndWipeMonth(summary: FinanceSummary, options: WipeMonthOptions) {
        val msg = if (options.saveSnapshot) {
            "Saved ${options.monthLabel.trim()} snapshot & started new month"
        } else {
            "New month wiped and ready"
        }
        runMutation(msg) {
            repository.archiveAndWipeMonth(currentUserId, summary, options)
        }
    }

    fun deleteMonthlySnapshot(snapshotId: String) {
        runMutation("Snapshot removed from log") {
            repository.deleteMonthlySnapshot(currentUserId, snapshotId)
        }
    }

    // --- Daily Spending Log (Impulse vs Necessity) Actions ---

    fun saveDailySpend(
        existingSpend: DailySpend?,
        amount: Double,
        itemName: String,
        importance: SpendImportance,
        spendDate: String,
        deductFromDailySafe: Boolean
    ) {
        val formatted = String.format(java.util.Locale.US, "$%,.2f", amount)
        val msg = if (existingSpend == null) {
            if (deductFromDailySafe) {
                "Logged $formatted (${importance.label}) • Deducted from today's safe spend"
            } else {
                "Logged $formatted (${importance.label})"
            }
        } else {
            "Daily spend updated"
        }
        runMutation(msg) {
            repository.saveDailySpend(
                userId = currentUserId,
                existingSpendId = existingSpend?.id,
                amount = amount,
                itemName = itemName,
                importance = importance,
                spendDate = spendDate,
                deductFromDailySafe = deductFromDailySafe
            )
        }
    }

    fun deleteDailySpend(spendId: String) {
        runMutation("Daily spend removed") {
            repository.deleteDailySpend(currentUserId, spendId)
        }
    }

    fun resetToSpreadsheetBaseline() {
        runMutation("Spreadsheet defaults restored") {
            repository.resetToSpreadsheetBaseline(currentUserId)
        }
    }

    private fun runMutation(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val result = block()
                result
                    .onSuccess { _snackbarMessage.tryEmit(successMessage) }
                    .onFailure { err ->
                        _snackbarMessage.tryEmit(
                            err.localizedMessage ?: "Action failed. Please try again."
                        )
                    }
            } finally {
                _isSaving.value = false
            }
        }
    }

    private companion object {
        const val TAG = "FinanceViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
