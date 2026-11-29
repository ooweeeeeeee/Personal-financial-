package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

enum class PayFrequency(
    val label: String,
    val shortLabel: String,
    val monthlyMultiplier: Double,
    val yearlyMultiplier: Double
) {
    WEEKLY("Weekly", "Weekly", 4.0, 52.0),
    BI_WEEKLY("Bi-Weekly", "Bi-Weekly", 2.0, 26.0),
    SEMI_MONTHLY("Semi-Monthly", "2x / Month", 2.0, 24.0),
    MONTHLY("Monthly", "Monthly", 1.0, 12.0);

    companion object {
        fun fromRaw(raw: String): PayFrequency =
            entries.firstOrNull { it.name == raw } ?: BI_WEEKLY
    }
}

enum class DebtType(val label: String) {
    NONE("None"),
    SOFT("Soft Debt"),
    HARD("Hard Debt");

    companion object {
        fun fromRaw(raw: String): DebtType =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class SavingsCategory(val label: String) {
    VEHICLE("Vehicle"),
    HOBBY("Hobby"),
    TRIP("Trip"),
    LIFE_WANT("Life Want"),
    EMERGENCY("Emergency"),
    HOME("Home"),
    OTHER("General");

    companion object {
        fun fromRaw(raw: String): SavingsCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class SpendImportance(val label: String) {
    NECESSITY("Necessity"),
    IMPULSE("Impulse");

    companion object {
        fun fromRaw(raw: String): SpendImportance =
            entries.firstOrNull { it.name == raw } ?: NECESSITY
    }
}

data class WipeMonthOptions(
    val monthLabel: String,
    val note: String = "",
    val saveSnapshot: Boolean = true,
    val resetBillsUnpaid: Boolean = true,
    val clearDailyPay: Boolean = true,
    val resetExpectedAndExtra: Boolean = true,
    val resetBankBalance: Boolean = false,
    val clearExtraIncomes: Boolean = false,
    val clearDailySpends: Boolean = true
)


/**
 * Amortization & payoff calculation result for any debt account (Chase, Navy Federal, Auto, etc.).
 */
data class DebtPayoffEstimate(
    val monthlyInterest: Double,
    val payoffMonths: Int?,
    val isPaymentTooLow: Boolean,
    val totalInterestRemaining: Double,
    val totalPayoffAmount: Double,
    val estimatedPayoffDateLabel: String?,
    val nextCycleBalanceAfterPayment: Double
) {
    val formattedDuration: String
        get() = when {
            isPaymentTooLow -> "Payment below interest"
            payoffMonths == null -> "Set monthly payment"
            payoffMonths == 0 -> "Paid off"
            payoffMonths >= 600 -> "50+ yrs"
            payoffMonths >= 12 -> {
                val years = payoffMonths / 12
                val remMonths = payoffMonths % 12
                if (remMonths == 0) "${years} yr" else "${years} yr ${remMonths} mo"
            }
            else -> "$payoffMonths mo"
        }
}

/**
 * Computes exact monthly APR interest, payoff duration in months, estimated payoff date,
 * total payoff cost, and next-cycle projected balance after payment.
 */
fun calculateDebtPayoff(
    balance: Double,
    monthlyPayment: Double,
    aprPercent: Double
): DebtPayoffEstimate {
    val safeBalance = balance.coerceAtLeast(0.0)
    val safePayment = monthlyPayment.coerceAtLeast(0.0)
    val safeApr = aprPercent.coerceIn(0.0, 100.0)
    val monthlyRate = (safeApr / 100.0) / 12.0
    val firstMonthInterest = safeBalance * monthlyRate
    val nextBalance = ((safeBalance + firstMonthInterest - safePayment).coerceAtLeast(0.0) * 100.0)
        .roundToInt() / 100.0

    if (safeBalance <= 0.004) {
        return DebtPayoffEstimate(
            monthlyInterest = 0.0,
            payoffMonths = 0,
            isPaymentTooLow = false,
            totalInterestRemaining = 0.0,
            totalPayoffAmount = 0.0,
            estimatedPayoffDateLabel = "Paid Off",
            nextCycleBalanceAfterPayment = 0.0
        )
    }

    if (safePayment <= 0.004) {
        return DebtPayoffEstimate(
            monthlyInterest = firstMonthInterest,
            payoffMonths = null,
            isPaymentTooLow = false,
            totalInterestRemaining = 0.0,
            totalPayoffAmount = safeBalance,
            estimatedPayoffDateLabel = null,
            nextCycleBalanceAfterPayment = safeBalance + firstMonthInterest
        )
    }

    if (monthlyRate <= 0.0000001) {
        val months = ceil(safeBalance / safePayment).toInt().coerceAtMost(600)
        return DebtPayoffEstimate(
            monthlyInterest = 0.0,
            payoffMonths = months,
            isPaymentTooLow = false,
            totalInterestRemaining = 0.0,
            totalPayoffAmount = safeBalance,
            estimatedPayoffDateLabel = formatPayoffDate(months),
            nextCycleBalanceAfterPayment = nextBalance
        )
    }

    if (safePayment <= firstMonthInterest + 0.005) {
        return DebtPayoffEstimate(
            monthlyInterest = firstMonthInterest,
            payoffMonths = null,
            isPaymentTooLow = true,
            totalInterestRemaining = 0.0,
            totalPayoffAmount = safeBalance,
            estimatedPayoffDateLabel = null,
            nextCycleBalanceAfterPayment = nextBalance
        )
    }

    var remaining = safeBalance
    var totalInterest = 0.0
    var months = 0
    val maxMonths = 600

    while (remaining > 0.004 && months < maxMonths) {
        val interest = remaining * monthlyRate
        totalInterest += interest
        remaining = remaining + interest - safePayment
        months++
    }

    val totalPayoff = safeBalance + totalInterest
    return DebtPayoffEstimate(
        monthlyInterest = firstMonthInterest,
        payoffMonths = months,
        isPaymentTooLow = false,
        totalInterestRemaining = totalInterest,
        totalPayoffAmount = totalPayoff,
        estimatedPayoffDateLabel = if (months < maxMonths) formatPayoffDate(months) else "50+ yrs",
        nextCycleBalanceAfterPayment = nextBalance
    )
}

private fun formatPayoffDate(monthsFromNow: Int): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.MONTH, monthsFromNow)
    return SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(cal.time)
}

fun currentBillingCycleKey(): String =
    SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

fun currentDateKey(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

enum class ReminderUrgency {
    URGENT,
    UPCOMING,
    INFO,
    POSITIVE
}

data class HubReminder(
    val id: String,
    val title: String,
    val subtitle: String,
    val urgency: ReminderUrgency,
    val bill: MonthlyBill? = null
)

enum class HouseholdSyncMode {
    SOLO,
    HOST,
    PARTNER;

    companion object {
        fun fromRaw(raw: String): HouseholdSyncMode =
            entries.firstOrNull { it.name == raw } ?: SOLO
    }
}

fun normalizeInviteCode(raw: String): String =
    raw.uppercase(Locale.US)
        .filter { it.isLetterOrDigit() }
        .take(6)

fun formatInviteCodeDisplay(code: String): String {
    val clean = normalizeInviteCode(code)
    return if (clean.length == 6) "${clean.substring(0, 3)}-${clean.substring(3, 6)}" else clean
}

@Keep
@IgnoreExtraProperties
data class HouseholdInvite(
    val code: String = "",
    val hostUid: String = "",
    val hostName: String = "",
    val hostEmail: String = "",
    val expiresAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun isExpired(nowMillis: Long = System.currentTimeMillis()): Boolean =
        expiresAtMillis in 1L..nowMillis
}

@Keep
@IgnoreExtraProperties
data class HouseholdPartner(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val partnerUid: String = "",
    val partnerName: String = "",
    val partnerEmail: String = "",
    val hostName: String = "",
    val inviteCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HouseholdConfig(
    @DocumentId val id: String = "main",
    val userId: String = "",
    val mode: String = HouseholdSyncMode.SOLO.name,
    val activeHostUid: String = "",
    val hostName: String = "",
    val displayName: String = "",
    val activeInviteCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedMode: HouseholdSyncMode
        get() = HouseholdSyncMode.fromRaw(mode)
}

data class HouseholdSyncStatus(
    val myUid: String = "",
    val activeLedgerUid: String = "",
    val mode: HouseholdSyncMode = HouseholdSyncMode.SOLO,
    val myDisplayName: String = "",
    val hostName: String = "",
    val activeInviteCode: String = "",
    val partners: List<HouseholdPartner> = emptyList()
) {
    val isPartnerGuest: Boolean
        get() = mode == HouseholdSyncMode.PARTNER && activeLedgerUid.isNotBlank() && activeLedgerUid != myUid

    val isSharedActive: Boolean
        get() = isPartnerGuest || partners.isNotEmpty()

    val connectedWithSummary: String
        get() = when {
            isPartnerGuest -> hostName.ifBlank { "Partner" }
            partners.isNotEmpty() -> partners.joinToString(", ") { it.partnerName.ifBlank { "Partner" } }
            else -> ""
        }
}

data class LatestLedgerActivity(
    val actorName: String,
    val actionLabel: String,
    val timestampMillis: Long
) {
    val formattedSummary: String
        get() = if (actionLabel.isNotBlank()) "$actorName • $actionLabel" else "Updated by $actorName"
}

@Keep
@IgnoreExtraProperties
data class FinanceProfile(
    @DocumentId val id: String = "main",
    val userId: String = "",
    val bankBalance: Double = 0.0,
    val expectedInflow: Double = 0.0,
    val monthlyExtra: Double = 0.0,
    val monthlyExtraDescription: String = "",
    val calcExtra: Double = 0.0,
    val dailyPayAdvanceTotal: Double = 0.0,
    val dailyPayFeesTotal: Double = 0.0,
    val dailyPayTransferCount: Long = 0L,
    val dailyPayDefaultFee: Double = 3.49,
    val updatedByName: String = "",
    val lastActionSummary: String = "",
    val seeded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val dailyPayTotalDeduction: Double
        get() = (dailyPayAdvanceTotal + dailyPayFeesTotal).coerceAtLeast(0.0)

    val hasDailyPayActive: Boolean
        get() = dailyPayTotalDeduction > 0.004

    val netExpectedInflow: Double
        get() = expectedInflow - dailyPayTotalDeduction
}

@Keep
@IgnoreExtraProperties
data class PayStream(
    @DocumentId val id: String = "",
    val userId: String = "",
    val personName: String = "",
    val payAmount: Double = 0.0,
    val frequency: String = PayFrequency.BI_WEEKLY.name,
    val updatedByName: String = "",
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val payFrequency: PayFrequency
        get() = PayFrequency.fromRaw(frequency)

    val monthlyTotal: Double
        get() = payAmount * payFrequency.monthlyMultiplier

    val yearlyTotal: Double
        get() = payAmount * payFrequency.yearlyMultiplier
}

@Keep
@IgnoreExtraProperties
data class MonthlyBill(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val amount: Double = 0.0,
    val dueDay: Long = 0L,
    val paid: Boolean = false,
    val debtBalance: Double = 0.0,
    val debtType: String = DebtType.NONE.name,
    val apr: Double = 0.0,
    val autoUpdateDebt: Boolean = false,
    val lastAutoUpdatedCycle: String = "",
    val updatedByName: String = "",
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedDebtType: DebtType
        get() = DebtType.fromRaw(debtType)

    val hasDebt: Boolean
        get() = debtBalance > 0.004 || resolvedDebtType != DebtType.NONE

    val payoffEstimate: DebtPayoffEstimate
        get() = calculateDebtPayoff(
            balance = debtBalance,
            monthlyPayment = amount,
            aprPercent = apr
        )
}

@Keep
@IgnoreExtraProperties
data class ExtraIncomeItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val sourceNote: String = "",
    val updatedByName: String = "",
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavingsGoal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = SavingsCategory.OTHER.name,
    val note: String = "",
    val currentAmount: Double = 0.0,
    val targetAmount: Double = 0.0,
    val monthlyContribution: Double = 0.0,
    val updatedByName: String = "",
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedCategory: SavingsCategory
        get() = SavingsCategory.fromRaw(category)

    val hasTarget: Boolean
        get() = targetAmount > 0.004

    val remainingAmount: Double
        get() = if (hasTarget) (targetAmount - currentAmount).coerceAtLeast(0.0) else 0.0

    val progressFraction: Float
        get() = if (hasTarget) (currentAmount / targetAmount).toFloat().coerceIn(0f, 1f) else 0f

    val goalReached: Boolean
        get() = hasTarget && currentAmount >= targetAmount - 0.004

    val estimatedMonthsToGoal: Int?
        get() = when {
            !hasTarget -> null
            goalReached -> 0
            monthlyContribution <= 0.004 -> null
            else -> ceil(remainingAmount / monthlyContribution).toInt().coerceAtMost(600)
        }
}

@Keep
@IgnoreExtraProperties
data class MonthlySnapshot(
    @DocumentId val id: String = "",
    val userId: String = "",
    val monthLabel: String = "",
    val cycleKey: String = "",
    val bankBalance: Double = 0.0,
    val expectedInflow: Double = 0.0,
    val calcExtra: Double = 0.0,
    val dailyPayDeduction: Double = 0.0,
    val leftForMonth: Double = 0.0,
    val combinedIncome: Double = 0.0,
    val extraIncomeTotal: Double = 0.0,
    val totalBills: Double = 0.0,
    val billsPaidTotal: Double = 0.0,
    val billsToGoTotal: Double = 0.0,
    val paidBillCount: Long = 0L,
    val totalBillCount: Long = 0L,
    val monthlyNetDiff: Double = 0.0,
    val totalDebt: Double = 0.0,
    val totalSavings: Double = 0.0,
    val note: String = "",
    val billsSummary: String = "",
    val extraIncomeSummary: String = "",
    val updatedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DailySpend(
    @DocumentId val id: String = "",
    val userId: String = "",
    val amount: Double = 0.0,
    val itemName: String = "",
    val importance: String = SpendImportance.NECESSITY.name,
    val spendDate: String = currentDateKey(),
    val deductFromDailySafe: Boolean = true,
    val loggedByUid: String = "",
    val loggedByName: String = "",
    val updatedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedImportance: SpendImportance
        get() = SpendImportance.fromRaw(importance)

    val displayAuthorName: String
        get() = loggedByName.ifBlank { updatedByName }
}

data class FinanceSummary(
    val profile: FinanceProfile,
    val payStreams: List<PayStream>,
    val bills: List<MonthlyBill>,
    val extraIncomes: List<ExtraIncomeItem> = emptyList(),
    val savingsGoals: List<SavingsGoal> = emptyList(),
    val monthlySnapshots: List<MonthlySnapshot> = emptyList(),
    val dailySpends: List<DailySpend> = emptyList(),
    val householdSync: HouseholdSyncStatus = HouseholdSyncStatus()
) {
    val latestActivity: LatestLedgerActivity? = run {
        val candidates = mutableListOf<LatestLedgerActivity>()
        val profileTs = profile.updatedAt?.toDate()?.time ?: 0L
        if (profile.updatedByName.isNotBlank() && profileTs > 0L) {
            candidates.add(
                LatestLedgerActivity(
                    actorName = profile.updatedByName,
                    actionLabel = profile.lastActionSummary.ifBlank { "Updated balances" },
                    timestampMillis = profileTs
                )
            )
        }
        dailySpends.forEach { spend ->
            val ts = (spend.updatedAt ?: spend.createdAt)?.toDate()?.time ?: 0L
            val author = spend.updatedByName.ifBlank { spend.loggedByName }
            if (author.isNotBlank() && ts > 0L) {
                val amt = String.format(Locale.US, "$%,.2f", spend.amount)
                candidates.add(
                    LatestLedgerActivity(
                        actorName = author,
                        actionLabel = "Logged ${spend.itemName} ($amt)",
                        timestampMillis = ts
                    )
                )
            }
        }
        bills.forEach { bill ->
            val ts = bill.updatedAt?.toDate()?.time ?: 0L
            if (bill.updatedByName.isNotBlank() && ts > 0L) {
                val action = if (bill.paid) "Marked ${bill.name} Paid" else "Updated ${bill.name}"
                candidates.add(
                    LatestLedgerActivity(
                        actorName = bill.updatedByName,
                        actionLabel = action,
                        timestampMillis = ts
                    )
                )
            }
        }
        savingsGoals.forEach { goal ->
            val ts = goal.updatedAt?.toDate()?.time ?: 0L
            if (goal.updatedByName.isNotBlank() && ts > 0L) {
                candidates.add(
                    LatestLedgerActivity(
                        actorName = goal.updatedByName,
                        actionLabel = "Updated ${goal.name}",
                        timestampMillis = ts
                    )
                )
            }
        }
        candidates.maxByOrNull { it.timestampMillis }
    }
    val combinedMonthlyIncome: Double = payStreams.sumOf { it.monthlyTotal }
    val hasItemizedExtraIncome: Boolean = extraIncomes.isNotEmpty()
    val monthlyExtra: Double = if (extraIncomes.isNotEmpty()) {
        extraIncomes.sumOf { it.amount }
    } else {
        profile.monthlyExtra
    }
    val monthlyExtraDescription: String = if (extraIncomes.isNotEmpty()) {
        extraIncomes.joinToString(", ") { it.title }
    } else {
        profile.monthlyExtraDescription
    }
    val totalMonthlyInflow: Double = combinedMonthlyIncome + monthlyExtra

    val totalMonthlyBills: Double = bills.sumOf { it.amount }
    val billsToGoTotal: Double = bills.filter { !it.paid }.sumOf { it.amount }
    val billsPaidTotal: Double = bills.filter { it.paid }.sumOf { it.amount }

    val totalSavingsCurrent: Double = savingsGoals.sumOf { it.currentAmount }
    val totalSavingsTarget: Double = savingsGoals.filter { it.hasTarget }.sumOf { it.targetAmount }
    val totalSavingsMonthlyPlan: Double = savingsGoals.sumOf { it.monthlyContribution }
    val completedSavingsGoalsCount: Int = savingsGoals.count { it.goalReached }

    val paidCount: Int = bills.count { it.paid }
    val unpaidCount: Int = bills.count { !it.paid }
    val totalBillCount: Int = bills.size

    // Spreadsheet formula: Combined Monthly + Extra - Monthly Bills
    val monthlyDiff: Double = totalMonthlyInflow - totalMonthlyBills

    // Spreadsheet formula: Exact pay periods per year (26 bi-weekly + 52 weekly = $80,600)
    val yearlyIncome: Double = payStreams.sumOf { it.yearlyTotal }
    val yearlyBills: Double = totalMonthlyBills * 12.0
    val yearlyDiff: Double = yearlyIncome - yearlyBills

    // Debt breakdown
    val softDebtBills: List<MonthlyBill> =
        bills.filter { it.resolvedDebtType == DebtType.SOFT && it.debtBalance > 0.0 }
    val hardDebtBills: List<MonthlyBill> =
        bills.filter { it.resolvedDebtType == DebtType.HARD && it.debtBalance > 0.0 }
    val allDebtBills: List<MonthlyBill> =
        bills.filter { it.debtBalance > 0.0 }.sortedByDescending { it.debtBalance }

    val softDebtTotal: Double = softDebtBills.sumOf { it.debtBalance }
    val hardDebtTotal: Double = hardDebtBills.sumOf { it.debtBalance }
    val totalDebt: Double = bills.sumOf { it.debtBalance }

    // DailyPay paycheck advance deductions apply ONLY to Expected (never Bank or Income totals)
    val grossExpectedInflow: Double = profile.expectedInflow
    val dailyPayAdvanceTotal: Double = profile.dailyPayAdvanceTotal
    val dailyPayFeesTotal: Double = profile.dailyPayFeesTotal
    val dailyPayTotalDeduction: Double = profile.dailyPayTotalDeduction
    val dailyPayTransferCount: Long = profile.dailyPayTransferCount
    val dailyPayDefaultFee: Double = profile.dailyPayDefaultFee
    val hasDailyPayActive: Boolean = profile.hasDailyPayActive
    val netExpectedInflow: Double = profile.netExpectedInflow

    // Spreadsheet Current Calc formula: Bank + Net Expected (after DailyPay) + Extra - Total (To Go) = Left
    val currentCalcLeft: Double =
        profile.bankBalance + netExpectedInflow + profile.calcExtra - billsToGoTotal

    val unpaidBills: List<MonthlyBill> = bills.filter { !it.paid }

    // Daily spending aggregates (Necessity vs Impulse + Daily Safe Spend deductions)
    val totalDailySpendsAll: Double = dailySpends.sumOf { it.amount }
    val totalNecessitySpendAll: Double =
        dailySpends.filter { it.resolvedImportance == SpendImportance.NECESSITY }.sumOf { it.amount }
    val totalImpulseSpendAll: Double =
        dailySpends.filter { it.resolvedImportance == SpendImportance.IMPULSE }.sumOf { it.amount }

    fun spendsForDate(dateKey: String): List<DailySpend> =
        dailySpends.filter { it.spendDate == dateKey }

    fun totalSpentOnDate(dateKey: String): Double =
        spendsForDate(dateKey).sumOf { it.amount }

    fun deductedSpentOnDate(dateKey: String): Double =
        spendsForDate(dateKey).filter { it.deductFromDailySafe }.sumOf { it.amount }

    fun necessitySpentOnDate(dateKey: String): Double =
        spendsForDate(dateKey)
            .filter { it.resolvedImportance == SpendImportance.NECESSITY }
            .sumOf { it.amount }

    fun impulseSpentOnDate(dateKey: String): Double =
        spendsForDate(dateKey)
            .filter { it.resolvedImportance == SpendImportance.IMPULSE }
            .sumOf { it.amount }

    /**
     * Generates focused, actionable reminders for the Home Hub based on today's date,
     * unpaid bill due days, cash-flow buffer, and debt APR payment health.
     */
    fun buildHomeReminders(todayDayOfMonth: Int): List<HubReminder> {
        val list = mutableListOf<HubReminder>()

        if (currentCalcLeft < 0.0) {
            list.add(
                HubReminder(
                    id = "reminder_shortfall",
                    title = "Cash Buffer Shortfall",
                    subtitle = "Remaining bills exceed Bank + Expected + Extra right now.",
                    urgency = ReminderUrgency.URGENT
                )
            )
        }

        val datedUnpaid = unpaidBills
            .filter { it.dueDay in 1L..31L }
            .sortedBy { it.dueDay }

        datedUnpaid.forEach { bill ->
            val diff = bill.dueDay.toInt() - todayDayOfMonth
            when {
                diff < 0 -> list.add(
                    HubReminder(
                        id = "reminder_past_${bill.id}",
                        title = "${bill.name} is past its due day",
                        subtitle = "Scheduled for the ${ordinalSimple(bill.dueDay)} • Tap to mark Paid",
                        urgency = ReminderUrgency.URGENT,
                        bill = bill
                    )
                )
                diff == 0 -> list.add(
                    HubReminder(
                        id = "reminder_today_${bill.id}",
                        title = "${bill.name} is due today",
                        subtitle = "Scheduled for today • Ready to clear",
                        urgency = ReminderUrgency.URGENT,
                        bill = bill
                    )
                )
                diff in 1..7 -> list.add(
                    HubReminder(
                        id = "reminder_soon_${bill.id}",
                        title = "${bill.name} due in $diff ${if (diff == 1) "day" else "days"}",
                        subtitle = "Due on the ${ordinalSimple(bill.dueDay)}",
                        urgency = ReminderUrgency.UPCOMING,
                        bill = bill
                    )
                )
            }
        }

        // Alert if any debt account with APR has a monthly payment too low to cover interest
        allDebtBills.firstOrNull { it.payoffEstimate.isPaymentTooLow }?.let { bill ->
            list.add(
                HubReminder(
                    id = "reminder_apr_${bill.id}",
                    title = "${bill.name} payment is below APR interest",
                    subtitle = "Raise monthly payment to make principal payoff progress.",
                    urgency = ReminderUrgency.UPCOMING,
                    bill = bill
                )
            )
        }

        if (unpaidBills.isEmpty()) {
            list.add(
                HubReminder(
                    id = "reminder_all_clear",
                    title = "All monthly bills are paid",
                    subtitle = "You're completely caught up for this billing cycle.",
                    urgency = ReminderUrgency.POSITIVE
                )
            )
        } else if (list.isEmpty()) {
            val flexCount = unpaidBills.count { it.dueDay == 0L }
            val subtitle = if (flexCount > 0) {
                "$unpaidCount bills left to clear ($flexCount with flexible due dates)."
            } else {
                "$unpaidCount upcoming bills left later this month."
            }
            list.add(
                HubReminder(
                    id = "reminder_on_track",
                    title = "Month is on track",
                    subtitle = subtitle,
                    urgency = ReminderUrgency.INFO
                )
            )
        }

        return list.take(4)
    }

    private fun ordinalSimple(day: Long): String {
        val suffix = when {
            day in 11L..13L -> "th"
            day % 10L == 1L -> "st"
            day % 10L == 2L -> "nd"
            day % 10L == 3L -> "rd"
            else -> "th"
        }
        return "$day$suffix"
    }
}

/**
 * Exact baseline seed mirroring the user's Personal_Finances spreadsheet so every pay schedule,
 * bill, due date, paid toggle, soft/hard debt balance, and Current Calc figure is live immediately.
 */
object SpreadsheetBaseline {
    data class SeedPayStream(
        val docId: String,
        val personName: String,
        val payAmount: Double,
        val frequency: PayFrequency,
        val sortOrder: Long
    )

    data class SeedBill(
        val docId: String,
        val name: String,
        val amount: Double,
        val dueDay: Long,
        val paid: Boolean,
        val debtBalance: Double,
        val debtType: DebtType,
        val apr: Double = 0.0,
        val autoUpdateDebt: Boolean = false,
        val sortOrder: Long
    )

    const val INITIAL_BANK_BALANCE = 1885.00
    const val INITIAL_EXPECTED_INFLOW = 750.00
    const val INITIAL_MONTHLY_EXTRA = 500.00
    const val INITIAL_MONTHLY_EXTRA_DESCRIPTION = ""
    const val INITIAL_CALC_EXTRA = 500.00
    const val INITIAL_DAILYPAY_DEFAULT_FEE = 3.49

    val payStreams = listOf(
        SeedPayStream("emili_pay", "Emili", 1400.00, PayFrequency.BI_WEEKLY, 0L),
        SeedPayStream("andrew_pay", "Andrew", 850.00, PayFrequency.WEEKLY, 1L)
    )

    val bills = listOf(
        SeedBill("bill_chase", "Chase", 60.00, 0L, true, 1794.28, DebtType.SOFT, 0.0, true, 0L),
        SeedBill("bill_navy_federal", "Navy Federal", 195.59, 0L, true, 7728.51, DebtType.SOFT, 0.0, true, 1L),
        SeedBill("bill_bobs", "Bobs", 140.00, 0L, false, 0.0, DebtType.NONE, 0.0, false, 2L),
        SeedBill("bill_kohls", "Kohls", 0.00, 0L, true, 150.00, DebtType.SOFT, 0.0, false, 3L),
        SeedBill("bill_geico", "Geico", 262.00, 12L, true, 0.0, DebtType.NONE, 0.0, false, 4L),
        SeedBill("bill_att", "AT&T", 200.00, 0L, true, 0.0, DebtType.NONE, 0.0, false, 5L),
        SeedBill("bill_rent", "Rent", 2150.00, 1L, false, 0.0, DebtType.NONE, 0.0, false, 6L),
        SeedBill("bill_electricity", "Electricity", 400.00, 0L, true, 0.0, DebtType.NONE, 0.0, false, 7L),
        SeedBill("bill_car_atlas", "Car (Atlas)", 510.00, 16L, true, 29333.84, DebtType.HARD, 0.0, true, 8L),
        SeedBill("bill_amazon", "Amazon", 15.00, 5L, true, 0.0, DebtType.NONE, 0.0, false, 9L),
        SeedBill("bill_youtube", "YouTube", 27.00, 13L, true, 0.0, DebtType.NONE, 0.0, false, 10L),
        SeedBill("bill_spotify", "Spotify", 17.00, 16L, true, 0.0, DebtType.NONE, 0.0, false, 11L),
        SeedBill("bill_car_tarus", "Car (Tarus)", 187.00, 0L, true, 0.0, DebtType.NONE, 0.0, false, 12L),
        SeedBill("bill_hbo", "HBO", 3.00, 2L, true, 0.0, DebtType.NONE, 0.0, false, 13L),
        SeedBill("bill_google_one", "Google One", 20.00, 0L, true, 0.0, DebtType.NONE, 0.0, false, 14L),
        SeedBill("bill_disney", "Disney", 20.00, 14L, true, 0.0, DebtType.NONE, 0.0, false, 15L)
    )
}
