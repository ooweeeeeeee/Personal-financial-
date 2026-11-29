package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DailySpend
import com.example.data.DebtType
import com.example.data.FinanceSummary
import com.example.data.HubReminder
import com.example.data.MonthlyBill
import com.example.data.ReminderUrgency
import com.example.data.currentDateKey
import com.example.ui.components.AuraCard
import com.example.ui.components.DailyPayPaneCard
import com.example.ui.components.DailySpendingHubCard
import com.example.ui.components.FrostedInsetTile
import com.example.ui.components.MonthlyOverviewCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCurrency
import com.example.ui.components.formatOrdinalDay
import com.example.ui.components.popFadePress
import com.example.ui.components.rememberHapticPerformer
import kotlin.math.roundToInt
import com.example.ui.theme.AuroraCrimson
import com.example.ui.theme.AuroraEmerald
import com.example.ui.theme.AuroraRose
import com.example.ui.theme.AuroraTeal
import com.example.ui.theme.CrispDivider
import com.example.ui.theme.DeficitCoral
import com.example.ui.theme.DeficitCoralContainer
import com.example.ui.theme.HardDebtBlue
import com.example.ui.theme.HardDebtContainer
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.MoneyBodyStyle
import com.example.ui.theme.MoneyCaptionStyle
import com.example.ui.theme.MoneyHeroStyle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftDebtContainer
import com.example.ui.theme.SoftDebtViolet
import com.example.ui.theme.SurplusEmerald
import com.example.ui.theme.SurplusEmeraldContainer
import com.example.ui.theme.ToGoAmber
import com.example.ui.theme.ToGoAmberContainer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Focused, straightforward Home Hub designed for fast daily check-ins:
 * 1. Hero "Left For This Month" cash-flow command card + bills paid/to-go progress bar.
 * 2. Quick Balance Check-In for Checking/Bank and all active debt accounts (Chase, Navy Federal, etc.)
 *    with APR payoff timelines and Auto-Update status.
 * 3. Actionable Reminders & What's Next bills checklist.
 * 4. Aggregated Monthly Overview (Paychecks + Extra vs. Monthly Bills).
 */
@Composable
fun OverviewScreen(
    summary: FinanceSummary,
    userDisplayName: String?,
    onQuickUpdateBank: () -> Unit,
    onEditCurrentCalc: () -> Unit,
    onOpenDailyPay: (startInEditMode: Boolean) -> Unit,
    onClearDailyPay: () -> Unit,
    onQuickUpdateDebt: (MonthlyBill) -> Unit,
    onToggleBillPaid: (MonthlyBill) -> Unit,
    onEditBill: (MonthlyBill) -> Unit,
    onNavigateToBills: () -> Unit,
    onNavigateToDebt: () -> Unit,
    onNavigateToIncome: () -> Unit,
    onOpenWipeNewMonth: () -> Unit,
    onOpenMonthlyHistory: () -> Unit,
    onLogDailySpend: () -> Unit,
    onEditDailySpend: (DailySpend) -> Unit,
    onOpenDailySpendHistory: () -> Unit,
    onOpenHouseholdSync: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptics = rememberHapticPerformer()
    val isPositiveCashFlow = summary.currentCalcLeft >= 0.0
    val reactiveAccent = if (isPositiveCashFlow) AuroraEmerald else AuroraCrimson
    val reactiveSecondary = if (isPositiveCashFlow) AuroraTeal else AuroraRose

    val todayDay = remember { Calendar.getInstance().get(Calendar.DAY_OF_MONTH) }
    val todayDateKey = remember { currentDateKey() }
    val daysRemainingInMonth = remember {
        val cal = Calendar.getInstance()
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val today = cal.get(Calendar.DAY_OF_MONTH)
        (maxDay - today + 1).coerceAtLeast(1)
    }
    val dailySafeBudgetPerDay = if (summary.currentCalcLeft >= 0.0) {
        summary.currentCalcLeft / daysRemainingInMonth
    } else 0.0
    val monthHeaderLabel = remember {
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date())
    }
    val reminders = remember(summary, todayDay) {
        summary.buildHomeReminders(todayDay)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Calm, Scannable Header
        item(key = "hub_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.linearGradient(listOf(reactiveAccent, reactiveSecondary))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.overview_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = InkPrimary
                        )
                    }
                    Text(
                        text = if (!userDisplayName.isNullOrBlank()) {
                            "$monthHeaderLabel • $userDisplayName"
                        } else {
                            monthHeaderLabel
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                StatusPill(
                    text = "${summary.paidCount}/${summary.totalBillCount} Paid",
                    containerColor = if (summary.unpaidCount == 0) SurplusEmeraldContainer else PureWhite.copy(alpha = 0.90f),
                    contentColor = if (summary.unpaidCount == 0) SurplusEmerald else reactiveAccent
                )
            }
        }

        // 1a. Live Household Partner Sync Banner (Invite / Link / Live Partner Activity)
        item(key = "hub_household_sync") {
            HouseholdSyncBannerTile(
                syncStatus = summary.householdSync,
                latestActivity = summary.latestActivity,
                onClick = onOpenHouseholdSync
            )
        }

        // 1b. Quick Monthly Log & New Month Wipe Action Bar
        item(key = "hub_month_actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FrostedInsetTile(
                    tint = AuroraTeal,
                    cornerRadius = 16.dp,
                    onClick = {
                        haptics.click()
                        onOpenMonthlyHistory()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("hub_history_log_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 13.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = SurplusEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (summary.monthlySnapshots.isNotEmpty()) {
                                "${stringResource(R.string.hub_history_log_button)} (${summary.monthlySnapshots.size})"
                            } else {
                                stringResource(R.string.hub_history_log_button)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                FrostedInsetTile(
                    tint = SoftDebtViolet,
                    cornerRadius = 16.dp,
                    onClick = {
                        haptics.click()
                        onOpenWipeNewMonth()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("hub_wipe_month_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 13.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            tint = SoftDebtViolet,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.hub_wipe_month_button),
                            style = MaterialTheme.typography.labelMedium,
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 2. Hero: Left For This Month + Instant Input Tiles + Bills Progress
        item(key = "hub_left_hero") {
            LeftForMonthHeroCard(
                summary = summary,
                todayDateKey = todayDateKey,
                daysRemainingInMonth = daysRemainingInMonth,
                dailySafeBudgetPerDay = dailySafeBudgetPerDay,
                onQuickUpdateBank = {
                    haptics.click()
                    onQuickUpdateBank()
                },
                onEditCurrentCalc = {
                    haptics.click()
                    onEditCurrentCalc()
                },
                onOpenBills = {
                    haptics.click()
                    onNavigateToBills()
                },
                onLogDailySpend = {
                    haptics.click()
                    onLogDailySpend()
                }
            )
        }

        // 2a. Daily Spending Tracker (Necessity vs. Impulse • Deducts from Daily Safe Spend)
        item(key = "hub_daily_spending") {
            DailySpendingHubCard(
                summary = summary,
                todayDateKey = todayDateKey,
                dailySafeBudgetPerDay = dailySafeBudgetPerDay,
                onLogSpend = onLogDailySpend,
                onEditSpend = onEditDailySpend,
                onOpenFullLog = onOpenDailySpendHistory
            )
        }

        // 2b. DailyPay Paycheck Advance Pane (Variable Fee • Deducts from Expected Only)
        item(key = "hub_dailypay_pane") {
            DailyPayPaneCard(
                summary = summary,
                onOpenLogAdvance = { onOpenDailyPay(false) },
                onOpenEditSettings = { onOpenDailyPay(true) },
                onClearForPayday = onClearDailyPay
            )
        }

        // 3. Quick Balance Check-In (Bank + Chase / Navy Federal / Debt Accounts with APR & Auto-Update)
        item(key = "hub_quick_accounts") {
            QuickAccountsCheckInCard(
                summary = summary,
                onQuickUpdateBank = {
                    haptics.click()
                    onQuickUpdateBank()
                },
                onQuickUpdateDebt = { bill ->
                    haptics.click()
                    onQuickUpdateDebt(bill)
                },
                onViewAllDebt = {
                    haptics.click()
                    onNavigateToDebt()
                }
            )
        }

        // 4. Smart Reminders & What's Next Bills
        item(key = "hub_reminders_and_next") {
            RemindersAndNextCard(
                reminders = reminders,
                unpaidBills = summary.unpaidBills,
                billsToGoTotal = summary.billsToGoTotal,
                accentColor = reactiveAccent,
                onToggleBillPaid = { bill ->
                    haptics.confirm()
                    onToggleBillPaid(bill)
                },
                onEditBill = { bill ->
                    haptics.click()
                    onEditBill(bill)
                },
                onQuickUpdateDebt = { bill ->
                    haptics.click()
                    onQuickUpdateDebt(bill)
                },
                onViewAllBills = {
                    haptics.click()
                    onNavigateToBills()
                }
            )
        }

        // 5. Monthly Overview (Aggregated Paychecks + Extra vs. Bills)
        item(key = "hub_monthly_overview") {
            MonthlyOverviewCard(
                summary = summary,
                onNavigateToIncome = onNavigateToIncome,
                onNavigateToBills = onNavigateToBills
            )
        }

        item(key = "hub_bottom_spacer") {
            Spacer(modifier = Modifier.height(84.dp))
        }
    }
}

@Composable
private fun LeftForMonthHeroCard(
    summary: FinanceSummary,
    todayDateKey: String,
    daysRemainingInMonth: Int,
    dailySafeBudgetPerDay: Double,
    onQuickUpdateBank: () -> Unit,
    onEditCurrentCalc: () -> Unit,
    onOpenBills: () -> Unit,
    onLogDailySpend: () -> Unit
) {
    val haptics = rememberHapticPerformer()
    var detailsExpanded by rememberSaveable { mutableStateOf(false) }

    val isPositiveLeft = summary.currentCalcLeft >= 0.0
    val leftColor = if (isPositiveLeft) SurplusEmerald else DeficitCoral
    val leftBadgeBg = if (isPositiveLeft) SurplusEmeraldContainer else DeficitCoralContainer
    val glowColor = if (isPositiveLeft) AuroraEmerald else AuroraCrimson
    val ctaGradient = if (isPositiveLeft) {
        listOf(AuroraEmerald, AuroraTeal)
    } else {
        listOf(AuroraCrimson, AuroraRose)
    }

    // Intuitive real-time financial metrics derived from the current month's balances
    val totalCashPool = summary.profile.bankBalance + summary.netExpectedInflow + summary.profile.calcExtra
    val todayDeductedSpend = remember(summary.dailySpends, todayDateKey) {
        summary.deductedSpentOnDate(todayDateKey)
    }
    val dailySafeRemainingToday = dailySafeBudgetPerDay - todayDeductedSpend
    val isOverTodaySafe = isPositiveLeft && dailySafeRemainingToday < -0.004
    val dailySafeTileColor = if (!isPositiveLeft || isOverTodaySafe) DeficitCoral else SurplusEmerald
    val paidPercent = if (summary.totalMonthlyBills > 0.0) {
        ((summary.billsPaidTotal / summary.totalMonthlyBills) * 100.0).roundToInt().coerceIn(0, 100)
    } else 100
    val coveragePercent = if (summary.billsToGoTotal > 0.004) {
        ((totalCashPool / summary.billsToGoTotal) * 100.0).roundToInt().coerceAtLeast(0)
    } else 100

    val paidFractionTarget = if (summary.totalMonthlyBills > 0.0) {
        (summary.billsPaidTotal / summary.totalMonthlyBills).toFloat().coerceIn(0f, 1f)
    } else 1f
    val paidFraction by animateFloatAsState(
        targetValue = paidFractionTarget,
        animationSpec = tween(durationMillis = 600),
        label = "hub_bills_paid_progress"
    )

    val adjustInteraction = remember { MutableInteractionSource() }
    val breakdownToggleInteraction = remember { MutableInteractionSource() }

    AuraCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("current_calc_card"),
        strong = true,
        cornerRadius = 28.dp,
        accentGlow = glowColor
    ) {
        Column(modifier = Modifier.padding(22.dp)) {
            // Top Row: Title + Live Surplus/Shortfall Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.hub_left_for_month),
                    style = MaterialTheme.typography.titleMedium,
                    color = InkSecondary
                )
                StatusPill(
                    text = if (isPositiveLeft) "Surplus • ${summary.unpaidCount} to go" else "Shortfall Alert",
                    containerColor = leftBadgeBg,
                    contentColor = leftColor
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Animated Hero Cash Remaining Number
            AnimatedContent(
                targetState = formatCurrency(summary.currentCalcLeft),
                transitionSpec = {
                    (fadeIn(tween(220)) + scaleIn(initialScale = 0.94f, animationSpec = tween(220)))
                        .togetherWith(fadeOut(tween(150)))
                },
                label = "hero_left_amount_anim"
            ) { formattedLeft ->
                Text(
                    text = formattedLeft,
                    style = MoneyHeroStyle,
                    color = if (isPositiveLeft) InkPrimary else DeficitCoral,
                    modifier = Modifier.testTag("current_calc_left_amount")
                )
            }

            // Plain-English Formula Equation Summary
            Text(
                text = "${formatCurrency(totalCashPool)} cash pool − ${formatCurrency(summary.billsToGoTotal)} bills left",
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary,
                modifier = Modifier.padding(top = 2.dp)
            )

            if (summary.hasDailyPayActive) {
                Spacer(modifier = Modifier.height(8.dp))
                StatusPill(
                    text = "DailyPay -${formatCurrency(summary.dailyPayTotalDeduction)} reflected in Expected",
                    containerColor = ToGoAmberContainer,
                    contentColor = ToGoAmber
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Actionable Financial Insights Row: Daily Safe Spend & Cash Coverage
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FrostedInsetTile(
                    tint = dailySafeTileColor,
                    cornerRadius = 15.dp,
                    onClick = onLogDailySpend,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hub_daily_safe_tile")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = null,
                            tint = dailySafeTileColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Column {
                            Text(
                                text = when {
                                    !isPositiveLeft -> "Monthly Gap"
                                    todayDeductedSpend > 0.004 -> "Safe Left Today"
                                    else -> "Daily Safe Spend"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    !isPositiveLeft -> formatCurrency(summary.currentCalcLeft)
                                    todayDeductedSpend > 0.004 -> formatCurrency(dailySafeRemainingToday)
                                    else -> "${formatCurrency(dailySafeBudgetPerDay)}/day"
                                },
                                style = MoneyBodyStyle,
                                color = dailySafeTileColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    !isPositiveLeft -> "$daysRemainingInMonth ${if (daysRemainingInMonth == 1) "day" else "days"} left in month"
                                    todayDeductedSpend > 0.004 -> "After −${formatCurrency(todayDeductedSpend)} today"
                                    else -> "$daysRemainingInMonth days • Tap to log"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = InkTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                FrostedInsetTile(
                    tint = if (summary.billsToGoTotal <= 0.004 || coveragePercent >= 100) AuroraTeal else ToGoAmber,
                    cornerRadius = 15.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = if (summary.billsToGoTotal <= 0.004 || coveragePercent >= 100) AuroraTeal else ToGoAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Column {
                            Text(
                                text = "Bill Coverage",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (summary.billsToGoTotal <= 0.004) "100% Clear" else "$coveragePercent% covered",
                                style = MoneyBodyStyle,
                                color = InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${summary.paidCount}/${summary.totalBillCount} paid ($paidPercent%)",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 1-tap quick input tiles (Bank opens direct check-in; Expected reflects DailyPay; Extra opens full calc)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HubMetricTile(
                    label = stringResource(R.string.current_calc_bank),
                    value = formatCurrency(summary.profile.bankBalance),
                    subtitle = "In checking",
                    accentColor = SurplusEmerald,
                    highlighted = true,
                    onClick = onQuickUpdateBank,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hub_bank_metric_tile")
                )
                HubMetricTile(
                    label = if (summary.hasDailyPayActive) "Expected*" else stringResource(R.string.current_calc_expected),
                    value = formatCurrency(summary.netExpectedInflow),
                    subtitle = if (summary.hasDailyPayActive) "Net of DP" else "Pay coming",
                    accentColor = if (summary.hasDailyPayActive) ToGoAmber else AuroraTeal,
                    highlighted = false,
                    onClick = onEditCurrentCalc,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hub_expected_metric_tile")
                )
                HubMetricTile(
                    label = stringResource(R.string.current_calc_extra),
                    value = formatCurrency(summary.profile.calcExtra),
                    subtitle = "Cash buffer",
                    accentColor = SoftDebtViolet,
                    highlighted = false,
                    onClick = onEditCurrentCalc,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Inline Month Bills Progress Strip
            FrostedInsetTile(
                tint = if (summary.billsToGoTotal > 0.0) ToGoAmber else SurplusEmerald,
                cornerRadius = 16.dp,
                onClick = onOpenBills,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hub_bills_progress_strip")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Paid ${formatCurrency(summary.billsPaidTotal)} ($paidPercent%)",
                            style = MaterialTheme.typography.labelMedium,
                            color = SurplusEmerald
                        )
                        Text(
                            text = if (summary.billsToGoTotal > 0.0) {
                                "${formatCurrency(summary.billsToGoTotal)} to go"
                            } else {
                                "All bills paid"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (summary.billsToGoTotal > 0.0) ToGoAmber else SurplusEmerald
                        )
                    }
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                    ) {
                        val cr = CornerRadius(size.height / 2f, size.height / 2f)
                        drawRoundRect(
                            color = CrispDivider.copy(alpha = 0.65f),
                            size = size,
                            cornerRadius = cr
                        )
                        val fillW = (size.width * paidFraction).coerceAtLeast(if (paidFraction > 0f) size.height else 0f)
                        if (fillW > 0f) {
                            drawRoundRect(
                                color = SurplusEmerald,
                                size = Size(fillW, size.height),
                                cornerRadius = cr
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Expandable Itemized Cash-Flow Breakdown Toggle (Pop & Fade interactive)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .popFadePress(breakdownToggleInteraction, pressedScale = 0.97f, pressedAlpha = 0.78f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        interactionSource = breakdownToggleInteraction,
                        indication = ripple(color = leftColor.copy(alpha = 0.12f))
                    ) {
                        haptics.tick()
                        detailsExpanded = !detailsExpanded
                    }
                    .padding(horizontal = 6.dp)
                    .testTag("hub_toggle_formula_details"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (detailsExpanded) {
                        stringResource(R.string.hub_hide_formula_details)
                    } else {
                        stringResource(R.string.hub_show_formula_details)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = leftColor
                )
                Icon(
                    imageVector = if (detailsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (detailsExpanded) "Collapse cash-flow breakdown" else "Expand cash-flow breakdown",
                    tint = leftColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(
                visible = detailsExpanded,
                enter = fadeIn(tween(200)) + expandVertically(tween(240)),
                exit = fadeOut(tween(150)) + shrinkVertically(tween(200))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 6.dp, start = 4.dp, end = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    HorizontalDivider(color = CrispDivider.copy(alpha = 0.7f))
                    HeroLedgerLine("Checking / Bank", "+${formatCurrency(summary.profile.bankBalance)}", SurplusEmerald)
                    HeroLedgerLine(
                        if (summary.hasDailyPayActive) "Expected Inflow (Gross)" else "Expected Inflow",
                        "+${formatCurrency(summary.grossExpectedInflow)}",
                        InkPrimary
                    )
                    if (summary.hasDailyPayActive) {
                        HeroLedgerLine(
                            "DailyPay Advances + Fees",
                            "-${formatCurrency(summary.dailyPayTotalDeduction)}",
                            ToGoAmber
                        )
                    }
                    HeroLedgerLine("Extra Cash / Buffer", "+${formatCurrency(summary.profile.calcExtra)}", SoftDebtViolet)
                    HorizontalDivider(color = CrispDivider.copy(alpha = 0.55f))
                    HeroLedgerLine("Total Cash Available", formatCurrency(totalCashPool), InkPrimary)
                    HeroLedgerLine(
                        "Less Unpaid Bills (${summary.unpaidCount} left)",
                        "-${formatCurrency(summary.billsToGoTotal)}",
                        if (summary.billsToGoTotal > 0.0) ToGoAmber else InkSecondary
                    )
                    HorizontalDivider(color = CrispDivider.copy(alpha = 0.7f))
                    HeroLedgerLine("Left For This Month", formatCurrency(summary.currentCalcLeft), leftColor)
                    HeroLedgerLine(
                        "Already Paid (${summary.paidCount} bills)",
                        formatCurrency(summary.billsPaidTotal),
                        InkTertiary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Pronounced, Larger, Inviting Gradient "Adjust" Primary Action Button with Pop & Fade
            val adjustShape = RoundedCornerShape(16.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .popFadePress(adjustInteraction, pressedScale = 0.945f, pressedAlpha = 0.80f)
                    .shadow(
                        elevation = 10.dp,
                        shape = adjustShape,
                        ambientColor = leftColor.copy(alpha = 0.35f),
                        spotColor = leftColor.copy(alpha = 0.42f)
                    )
                    .clip(adjustShape)
                    .background(Brush.horizontalGradient(ctaGradient))
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                PureWhite.copy(alpha = 0.48f),
                                Color.Transparent
                            )
                        ),
                        shape = adjustShape
                    )
                    .clickable(
                        interactionSource = adjustInteraction,
                        indication = ripple(color = PureWhite.copy(alpha = 0.28f)),
                        onClick = onEditCurrentCalc
                    )
                    .testTag("edit_current_calc_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(PureWhite.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Adjust Balances",
                                tint = PureWhite,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.hub_adjust_balances_cta),
                            style = MaterialTheme.typography.titleSmall,
                            color = PureWhite
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = PureWhite.copy(alpha = 0.92f),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroLedgerLine(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = InkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
        Text(
            text = value,
            style = MoneyCaptionStyle,
            color = valueColor
        )
    }
}

@Composable
private fun HubMetricTile(
    label: String,
    value: String,
    subtitle: String,
    accentColor: Color,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FrostedInsetTile(
        tint = if (highlighted) accentColor else PureWhite,
        cornerRadius = 16.dp,
        onClick = onClick,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MoneyBodyStyle,
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = InkTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickAccountsCheckInCard(
    summary: FinanceSummary,
    onQuickUpdateBank: () -> Unit,
    onQuickUpdateDebt: (MonthlyBill) -> Unit,
    onViewAllDebt: () -> Unit
) {
    AuraCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hub_quick_accounts_card"),
        accentGlow = AuroraTeal
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionHeader(
                title = stringResource(R.string.hub_quick_accounts_title),
                trailing = {
                    TextButton(
                        onClick = onViewAllDebt,
                        modifier = Modifier.testTag("hub_view_all_debt_button")
                    ) {
                        Text(
                            text = "Debt Tab",
                            style = MaterialTheme.typography.labelLarge,
                            color = HardDebtBlue
                        )
                    }
                }
            )

            Text(
                text = stringResource(R.string.hub_quick_accounts_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
            )

            // Bank Account Quick Check-In Row
            FrostedInsetTile(
                tint = SurplusEmerald,
                cornerRadius = 16.dp,
                onClick = onQuickUpdateBank,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hub_quick_bank_row")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(SurplusEmeraldContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalance,
                                contentDescription = null,
                                tint = SurplusEmerald,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.hub_bank_account_label),
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary
                            )
                            Text(
                                text = "Tap to enter live bank balance",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = formatCurrency(summary.profile.bankBalance),
                            style = MoneyBodyStyle,
                            color = SurplusEmerald
                        )
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Update bank balance",
                            tint = SurplusEmerald,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            // Active Debt Accounts (Chase, Navy Federal, Kohls, Car, etc.)
            summary.allDebtBills.forEach { bill ->
                val isHard = bill.resolvedDebtType == DebtType.HARD
                val accent = if (isHard) HardDebtBlue else SoftDebtViolet
                val container = if (isHard) HardDebtContainer else SoftDebtContainer
                val estimate = bill.payoffEstimate

                FrostedInsetTile(
                    tint = PureWhite,
                    cornerRadius = 16.dp,
                    onClick = { onQuickUpdateDebt(bill) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hub_quick_debt_row_${bill.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(11.dp),
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(container),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isHard) Icons.Rounded.DirectionsCar else Icons.Rounded.CreditCard,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = bill.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (bill.autoUpdateDebt) {
                                        StatusPill(
                                            text = "Auto",
                                            containerColor = SurplusEmeraldContainer,
                                            contentColor = SurplusEmerald
                                        )
                                    }
                                }
                                Text(
                                    text = buildString {
                                        if (bill.apr > 0.0) {
                                            append("${String.format(Locale.US, "%.1f", bill.apr)}% APR • ")
                                        } else {
                                            append("Tap to set APR • ")
                                        }
                                        append(estimate.formattedDuration)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (estimate.isPaymentTooLow) DeficitCoral else InkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formatCurrency(bill.debtBalance),
                                style = MoneyBodyStyle,
                                color = InkPrimary
                            )
                            if (bill.amount > 0.0) {
                                Text(
                                    text = "${formatCurrency(bill.amount)}/mo",
                                    style = MoneyCaptionStyle,
                                    color = InkTertiary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RemindersAndNextCard(
    reminders: List<HubReminder>,
    unpaidBills: List<MonthlyBill>,
    billsToGoTotal: Double,
    accentColor: Color,
    onToggleBillPaid: (MonthlyBill) -> Unit,
    onEditBill: (MonthlyBill) -> Unit,
    onQuickUpdateDebt: (MonthlyBill) -> Unit,
    onViewAllBills: () -> Unit
) {
    AuraCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hub_reminders_card"),
        accentGlow = if (unpaidBills.isEmpty()) AuroraEmerald else ToGoAmber
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionHeader(
                title = stringResource(R.string.hub_reminders_title),
                trailing = {
                    TextButton(
                        onClick = onViewAllBills,
                        modifier = Modifier.testTag("view_all_bills_button")
                    ) {
                        Text(
                            text = "All Bills",
                            style = MaterialTheme.typography.labelLarge,
                            color = accentColor
                        )
                    }
                }
            )

            // Timely Smart Reminders
            reminders.forEach { reminder ->
                val (tint, icon) = when (reminder.urgency) {
                    ReminderUrgency.URGENT -> DeficitCoral to Icons.Rounded.WarningAmber
                    ReminderUrgency.UPCOMING -> ToGoAmber to Icons.Rounded.NotificationsActive
                    ReminderUrgency.POSITIVE -> SurplusEmerald to Icons.Rounded.CheckCircle
                    ReminderUrgency.INFO -> AuroraTeal to Icons.Rounded.NotificationsActive
                }

                FrostedInsetTile(
                    tint = tint,
                    cornerRadius = 14.dp,
                    onClick = reminder.bill?.let { target ->
                        {
                            if (target.hasDebt && reminder.id.startsWith("reminder_apr_")) {
                                onQuickUpdateDebt(target)
                            } else {
                                onEditBill(target)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = reminder.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = InkPrimary
                            )
                            Text(
                                text = reminder.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                        }
                    }
                }
            }

            // What's Next Unpaid Bills Checklist
            if (unpaidBills.isNotEmpty()) {
                HorizontalDivider(
                    color = CrispDivider.copy(alpha = 0.55f),
                    modifier = Modifier.padding(top = 2.dp)
                )

                Text(
                    text = "${unpaidBills.size} remaining • ${formatCurrency(billsToGoTotal)} left to clear",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkSecondary
                )

                unpaidBills.take(5).forEachIndexed { index, bill ->
                    if (index > 0) {
                        HorizontalDivider(color = CrispDivider.copy(alpha = 0.45f))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEditBill(bill) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { onToggleBillPaid(bill) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("overview_toggle_bill_${bill.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = "Mark ${bill.name} as paid",
                                tint = ToGoAmber,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = bill.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append(
                                        if (bill.dueDay > 0L) "Due ${formatOrdinalDay(bill.dueDay)}" else "Flexible due date"
                                    )
                                    if (bill.autoUpdateDebt && bill.debtBalance > 0.004) {
                                        append(" • Auto-updates debt")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = InkTertiary
                            )
                        }
                        Text(
                            text = formatCurrency(bill.amount),
                            style = MoneyBodyStyle,
                            color = InkPrimary
                        )
                    }
                }
            }
        }
    }
}
