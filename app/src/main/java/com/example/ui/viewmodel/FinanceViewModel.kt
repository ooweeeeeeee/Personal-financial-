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
import com.example.data.HouseholdPartner
import com.example.data.HouseholdSyncMode
import com.example.data.HouseholdSyncStatus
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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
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

@OptIn(ExperimentalCoroutinesApi::class)
class FinanceViewModel(
    private val repository: FinanceRepository,
    private val currentUserId: String,
    defaultUserDisplayName: String = "",
    private val userEmail: String = ""
) : ViewModel() {

    private val fallbackDisplayName: String = defaultUserDisplayName
        .trim()
        .ifBlank {
            userEmail.substringBefore("@")
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }
        .ifBlank { "Partner" }
        .take(60)

    private val _billFilter = MutableStateFlow(BillFilter.ALL)
    val billFilter: StateFlow<BillFilter> = _billFilter.asStateFlow()

    private val _billSort = MutableStateFlow(BillSort.SHEET_ORDER)
    val billSort: StateFlow<BillSort> = _billSort.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _isSyncActionRunning = MutableStateFlow(false)
    val isSyncActionRunning: StateFlow<Boolean> = _isSyncActionRunning.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessage = _snackbarMessage.asSharedFlow()

    private val _activeSyncStatus = MutableStateFlow(
        HouseholdSyncStatus(
            myUid = currentUserId,
            activeLedgerUid = currentUserId,
            mode = HouseholdSyncMode.SOLO,
            myDisplayName = fallbackDisplayName
        )
    )
    val householdSyncStatus: StateFlow<HouseholdSyncStatus> = _activeSyncStatus.asStateFlow()

    private var personalSeedRequested = false

    private data class ResolvedLedgerTarget(
        val ledgerUid: String,
        val mode: HouseholdSyncMode,
        val myDisplayName: String,
        val hostName: String,
        val activeInviteCode: String
    )

    private data class ExtendedLedgerStreams(
        val extraIncomes: List<ExtraIncomeItem>,
        val savingsGoals: List<SavingsGoal>,
        val monthlySnapshots: List<MonthlySnapshot>,
        val dailySpends: List<DailySpend>,
        val partners: List<HouseholdPartner>
    )

    private val resolvedTargetFlow: Flow<ResolvedLedgerTarget> =
        repository.observeHouseholdConfig(currentUserId)
            .flatMapLatest { config ->
                val myName = config?.displayName?.ifBlank { fallbackDisplayName } ?: fallbackDisplayName
                if (
                    config != null &&
                    config.resolvedMode == HouseholdSyncMode.PARTNER &&
                    config.activeHostUid.isNotBlank() &&
                    config.activeHostUid != currentUserId
                ) {
                    val hostUid = config.activeHostUid
                    repository.observeMyPartnerMembership(hostUid, currentUserId)
                        .map { membership ->
                            if (membership != null) {
                                ResolvedLedgerTarget(
                                    ledgerUid = hostUid,
                                    mode = HouseholdSyncMode.PARTNER,
                                    myDisplayName = membership.partnerName.ifBlank { myName },
                                    hostName = membership.hostName.ifBlank { config.hostName },
                                    activeInviteCode = ""
                                )
                            } else {
                                handleRemoteUnlinkDetected(myName)
                                ResolvedLedgerTarget(
                                    ledgerUid = currentUserId,
                                    mode = HouseholdSyncMode.SOLO,
                                    myDisplayName = myName,
                                    hostName = "",
                                    activeInviteCode = ""
                                )
                            }
                        }
                } else {
                    ensurePersonalBaselineSeededOnce()
                    flowOf(
                        ResolvedLedgerTarget(
                            ledgerUid = currentUserId,
                            mode = config?.resolvedMode ?: HouseholdSyncMode.SOLO,
                            myDisplayName = myName,
                            hostName = config?.hostName.orEmpty(),
                            activeInviteCode = config?.activeInviteCode.orEmpty()
                        )
                    )
                }
            }
            .distinctUntilChanged()

    val uiState: StateFlow<FinanceUiState> = resolvedTargetFlow
        .flatMapLatest { target ->
            val coreFlow = combine(
                repository.observeProfile(target.ledgerUid),
                repository.observePayStreams(target.ledgerUid),
                repository.observeBills(target.ledgerUid)
            ) { profile, payStreams, bills ->
                Triple(profile, payStreams, bills)
            }

            val extendedFlow = combine(
                repository.observeExtraIncomes(target.ledgerUid),
                repository.observeSavingsGoals(target.ledgerUid),
                repository.observeMonthlySnapshots(target.ledgerUid),
                repository.observeDailySpends(target.ledgerUid),
                repository.observePartners(target.ledgerUid)
            ) { extraIncomes, savingsGoals, monthlySnapshots, dailySpends, partners ->
                ExtendedLedgerStreams(
                    extraIncomes = extraIncomes,
                    savingsGoals = savingsGoals,
                    monthlySnapshots = monthlySnapshots,
                    dailySpends = dailySpends,
                    partners = partners
                )
            }

            combine(coreFlow, extendedFlow) { (profile, payStreams, bills), extended ->
                val syncStatus = HouseholdSyncStatus(
                    myUid = currentUserId,
                    activeLedgerUid = target.ledgerUid,
                    mode = target.mode,
                    myDisplayName = target.myDisplayName,
                    hostName = target.hostName,
                    activeInviteCode = target.activeInviteCode,
                    partners = extended.partners
                )
                _activeSyncStatus.value = syncStatus

                if (profile == null) {
                    if (target.ledgerUid == currentUserId) {
                        ensurePersonalBaselineSeededOnce()
                    }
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
                            dailySpends = extended.dailySpends,
                            householdSync = syncStatus
                        )
                    )
                }
            }
        }
        .onEach { /* keeps _activeSyncStatus synchronized */ }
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

    private val activeLedgerUid: String
        get() = _activeSyncStatus.value.activeLedgerUid.ifBlank { currentUserId }

    private val activeActorName: String
        get() = _activeSyncStatus.value.myDisplayName.ifBlank { fallbackDisplayName }

    private fun ensurePersonalBaselineSeededOnce() {
        if (personalSeedRequested) return
        personalSeedRequested = true
        ensureBaselineSeeded()
    }

    private fun handleRemoteUnlinkDetected(myName: String) {
        viewModelScope.launch {
            repository.resetStalePartnerConfigToSolo(currentUserId, myName)
            _snackbarMessage.tryEmit("Household link ended — viewing your personal ledger")
        }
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

    // --- Household Partner Sync Actions ---

    fun generatePartnerInviteCode(
        customHostName: String = activeActorName,
        onCodeGenerated: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSyncActionRunning.value = true
            try {
                val hostName = customHostName.trim().ifBlank { activeActorName }
                val result = repository.generatePartnerInviteCode(
                    myUid = currentUserId,
                    hostDisplayName = hostName,
                    hostEmail = userEmail
                )
                result
                    .onSuccess { code ->
                        _snackbarMessage.tryEmit("Invite code ready to share with your partner")
                        onCodeGenerated(code)
                    }
                    .onFailure { err ->
                        _snackbarMessage.tryEmit(
                            err.localizedMessage ?: "Could not create invite code."
                        )
                    }
            } finally {
                _isSyncActionRunning.value = false
            }
        }
    }

    fun revokePartnerInviteCode() {
        val code = _activeSyncStatus.value.activeInviteCode
        if (code.isBlank()) return
        viewModelScope.launch {
            _isSyncActionRunning.value = true
            try {
                repository.revokePartnerInviteCode(currentUserId, code)
                    .onSuccess { _snackbarMessage.tryEmit("Invite code revoked") }
                    .onFailure { err ->
                        _snackbarMessage.tryEmit(err.localizedMessage ?: "Could not revoke code.")
                    }
            } finally {
                _isSyncActionRunning.value = false
            }
        }
    }

    fun joinHouseholdWithCode(
        rawCode: String,
        partnerDisplayName: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSyncActionRunning.value = true
            try {
                val cleanName = partnerDisplayName.trim().ifBlank { activeActorName }
                val result = repository.joinHouseholdWithCode(
                    myUid = currentUserId,
                    rawCode = rawCode,
                    partnerDisplayName = cleanName,
                    partnerEmail = userEmail
                )
                result
                    .onSuccess { hostName ->
                        _snackbarMessage.tryEmit("Synced live with $hostName's household ledger!")
                        onSuccess()
                    }
                    .onFailure { err ->
                        val msg = err.localizedMessage ?: "Could not link with invite code."
                        onError(msg)
                    }
            } finally {
                _isSyncActionRunning.value = false
            }
        }
    }

    fun unlinkPartner(partnerUidToRemove: String) {
        val status = _activeSyncStatus.value
        val hostUid = if (status.isPartnerGuest) status.activeLedgerUid else currentUserId
        viewModelScope.launch {
            _isSyncActionRunning.value = true
            try {
                val result = repository.unlinkPartner(
                    myUid = currentUserId,
                    hostUid = hostUid,
                    partnerUidToRemove = partnerUidToRemove,
                    fallbackDisplayName = activeActorName
                )
                result
                    .onSuccess {
                        val msg = if (partnerUidToRemove == currentUserId) {
                            "Left shared ledger — switched back to your personal ledger"
                        } else {
                            "Partner unlinked from your household ledger"
                        }
                        _snackbarMessage.tryEmit(msg)
                    }
                    .onFailure { err ->
                        _snackbarMessage.tryEmit(err.localizedMessage ?: "Could not unlink partner.")
                    }
            } finally {
                _isSyncActionRunning.value = false
            }
        }
    }

    fun updateMyHouseholdDisplayName(newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return
        val status = _activeSyncStatus.value
        runMutation("Display name saved as $trimmed") {
            repository.updateHouseholdDisplayName(currentUserId, status, trimmed)
        }
    }

    // --- Ledger Filters & Financial Mutations ---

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
            repository.updateCurrentCalc(
                userId = activeLedgerUid,
                bankBalance = bankBalance,
                expectedInflow = expectedInflow,
                calcExtra = calcExtra,
                actorName = activeActorName
            )
        }
    }

    fun quickUpdateBankBalance(bankBalance: Double) {
        runMutation("Bank balance updated") {
            repository.quickUpdateBankBalance(
                userId = activeLedgerUid,
                bankBalance = bankBalance,
                actorName = activeActorName
            )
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
                userId = activeLedgerUid,
                bill = bill,
                debtBalance = debtBalance,
                apr = apr,
                monthlyPayment = monthlyPayment,
                autoUpdateDebt = autoUpdateDebt,
                actorName = activeActorName
            )
        }
    }

    fun updateMonthlyExtra(monthlyExtra: Double, monthlyExtraDescription: String) {
        runMutation("Monthly extra updated") {
            repository.updateMonthlyExtra(
                userId = activeLedgerUid,
                monthlyExtra = monthlyExtra,
                monthlyExtraDescription = monthlyExtraDescription,
                actorName = activeActorName
            )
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
                userId = activeLedgerUid,
                currentProfile = currentProfile,
                advanceAmount = advanceAmount,
                feeAmount = feeAmount,
                saveAsDefaultFee = saveAsDefaultFee,
                actorName = activeActorName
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
                userId = activeLedgerUid,
                advanceTotal = advanceTotal,
                feesTotal = feesTotal,
                transferCount = transferCount,
                defaultFee = defaultFee,
                actorName = activeActorName
            )
        }
    }

    fun clearDailyPayAdvances() {
        runMutation("DailyPay cleared for payday") {
            repository.clearDailyPayAdvances(
                userId = activeLedgerUid,
                actorName = activeActorName
            )
        }
    }

    fun toggleBillPaid(bill: MonthlyBill) {
        val nextPaid = !bill.paid
        viewModelScope.launch {
            val result = repository.toggleBillPaid(
                userId = activeLedgerUid,
                bill = bill,
                paid = nextPaid,
                actorName = activeActorName
            )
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
            repository.resetAllBillsUnpaid(
                userId = activeLedgerUid,
                billIds = ids,
                actorName = activeActorName
            )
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
                userId = activeLedgerUid,
                existingBillId = existingBill?.id,
                name = name,
                amount = amount,
                dueDay = dueDay,
                paid = paid,
                debtBalance = debtBalance,
                debtType = debtType,
                apr = apr,
                autoUpdateDebt = autoUpdateDebt,
                sortOrder = order,
                actorName = activeActorName
            )
        }
    }

    fun deleteBill(billId: String) {
        runMutation("Bill removed") {
            repository.deleteBill(activeLedgerUid, billId)
        }
    }

    fun logDebtPayment(bill: MonthlyBill, paymentAmount: Double, markBillPaid: Boolean) {
        runMutation("Payment logged for ${bill.name}") {
            repository.logDebtPayment(
                userId = activeLedgerUid,
                bill = bill,
                paymentAmount = paymentAmount,
                markBillPaid = markBillPaid,
                actorName = activeActorName
            )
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
                userId = activeLedgerUid,
                existingStreamId = existingStream?.id,
                personName = personName,
                payAmount = payAmount,
                frequency = frequency,
                sortOrder = order,
                actorName = activeActorName
            )
        }
    }

    fun deletePayStream(streamId: String) {
        runMutation("Pay schedule removed") {
            repository.deletePayStream(activeLedgerUid, streamId)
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
                userId = activeLedgerUid,
                existingItemId = existingItem?.id,
                title = title,
                amount = amount,
                sourceNote = sourceNote,
                sortOrder = order,
                clearLegacyProfileExtra = clearLegacyProfileExtra,
                actorName = activeActorName
            )
        }
    }

    fun deleteExtraIncome(itemId: String, alsoClearLegacyProfileExtra: Boolean = false) {
        runMutation("Extra income removed") {
            repository.deleteExtraIncome(activeLedgerUid, itemId, alsoClearLegacyProfileExtra)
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
                userId = activeLedgerUid,
                existingGoalId = existingGoal?.id,
                name = name,
                category = category,
                note = note,
                currentAmount = currentAmount,
                targetAmount = targetAmount,
                monthlyContribution = monthlyContribution,
                sortOrder = order,
                actorName = activeActorName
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
            repository.adjustSavingsGoalAmount(
                userId = activeLedgerUid,
                goal = goal,
                deltaAmount = deltaAmount,
                actorName = activeActorName
            )
        }
    }

    fun deleteSavingsGoal(goalId: String) {
        runMutation("Savings goal removed") {
            repository.deleteSavingsGoal(activeLedgerUid, goalId)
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
            repository.archiveAndWipeMonth(
                userId = activeLedgerUid,
                summary = summary,
                options = options,
                actorName = activeActorName
            )
        }
    }

    fun deleteMonthlySnapshot(snapshotId: String) {
        runMutation("Snapshot removed from log") {
            repository.deleteMonthlySnapshot(activeLedgerUid, snapshotId)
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
                userId = activeLedgerUid,
                existingSpendId = existingSpend?.id,
                amount = amount,
                itemName = itemName,
                importance = importance,
                spendDate = spendDate,
                deductFromDailySafe = deductFromDailySafe,
                actorUid = currentUserId,
                actorName = activeActorName
            )
        }
    }

    fun deleteDailySpend(spendId: String) {
        runMutation("Daily spend removed") {
            repository.deleteDailySpend(activeLedgerUid, spendId)
        }
    }

    fun resetToSpreadsheetBaseline() {
        runMutation("Spreadsheet defaults restored") {
            repository.resetToSpreadsheetBaseline(activeLedgerUid)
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
