package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DebtType
import com.example.data.FinanceProfile
import com.example.data.MonthlyBill
import com.example.data.calculateDebtPayoff
import com.example.ui.components.AuraPopButton
import com.example.ui.components.AuraPopOutlinedButton
import com.example.ui.components.formatCurrency
import com.example.ui.components.rememberHapticPerformer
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
import com.example.ui.theme.MoneyTitleStyle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftDebtContainer
import com.example.ui.theme.SoftDebtViolet
import com.example.ui.theme.SurplusEmerald
import com.example.ui.theme.SurplusEmeraldContainer
import com.example.ui.theme.ToGoAmber
import java.util.Locale

private fun parseQuickDouble(raw: String): Double? =
    raw.trim().replace(",", "").replace("$", "").replace("%", "").toDoubleOrNull()

/**
 * Ultra-focused 1-field sheet for checking in your current Bank balance right from the Home Hub.
 * Live-updates the projected "Left For This Month" figure on every keystroke.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickBankCheckInSheet(
    profile: FinanceProfile,
    billsToGoTotal: Double,
    onDismiss: () -> Unit,
    onOpenFullCurrentCalc: () -> Unit,
    onSaveBankBalance: (Double) -> Unit
) {
    val haptics = rememberHapticPerformer()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var bankText by remember(profile) {
        mutableStateOf(String.format(Locale.US, "%.2f", profile.bankBalance))
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    val previewBank = parseQuickDouble(bankText) ?: 0.0
    val previewLeft = previewBank + profile.netExpectedInflow + profile.calcExtra - billsToGoTotal
    val isPositive = previewLeft >= 0.0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PureWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Quick Bank Check-In",
                        style = MaterialTheme.typography.headlineSmall,
                        color = InkPrimary
                    )
                    Text(
                        text = "Enter what's in checking right now",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
                TextButton(
                    onClick = {
                        haptics.tick()
                        onOpenFullCurrentCalc()
                    },
                    modifier = Modifier.testTag("open_full_calc_from_bank")
                ) {
                    Text("Edit All", color = SurplusEmerald)
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (isPositive) SurplusEmeraldContainer else DeficitCoralContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.hub_left_for_month),
                            style = MaterialTheme.typography.labelMedium,
                            color = InkSecondary
                        )
                        Text(
                            text = "+${formatCurrency(profile.netExpectedInflow + profile.calcExtra)} in • -${formatCurrency(billsToGoTotal)} to go",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                    Text(
                        text = formatCurrency(previewLeft),
                        style = MoneyTitleStyle,
                        color = if (isPositive) SurplusEmerald else DeficitCoral
                    )
                }
            }

            OutlinedTextField(
                value = bankText,
                onValueChange = {
                    if (it != bankText) haptics.tick()
                    bankText = it
                    errorText = null
                },
                label = { Text("Current Bank Balance ($)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) haptics.tick() }
                    .testTag("input_quick_bank_balance")
            )

            if (errorText != null) {
                Text(
                    text = errorText!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = DeficitCoral
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AuraPopOutlinedButton(
                    onClick = {
                        haptics.tick()
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                AuraPopButton(
                    onClick = {
                        val parsed = parseQuickDouble(bankText)
                        if (parsed == null) {
                            haptics.tick()
                            errorText = "Enter a valid dollar balance."
                        } else {
                            haptics.confirm()
                            onSaveBankBalance(parsed)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("save_quick_bank_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = InkPrimary)
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

/**
 * Focused Quick Balance, APR & Auto-Update Sheet for any debt account (Chase, Navy Federal,
 * Kohls, Car, etc.). Lets you directly punch in your current balance, adjust APR & payment,
 * see live amortization payoff length & total cost, and toggle automatic monthly balance updates.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickDebtAccountSheet(
    bill: MonthlyBill,
    onDismiss: () -> Unit,
    onSave: (
        debtBalance: Double,
        apr: Double,
        monthlyPayment: Double,
        autoUpdateDebt: Boolean
    ) -> Unit
) {
    val haptics = rememberHapticPerformer()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isHard = bill.resolvedDebtType == DebtType.HARD
    val accent = if (isHard) HardDebtBlue else SoftDebtViolet
    val container = if (isHard) HardDebtContainer else SoftDebtContainer

    var balanceText by remember(bill) {
        mutableStateOf(String.format(Locale.US, "%.2f", bill.debtBalance))
    }
    var aprText by remember(bill) {
        mutableStateOf(if (bill.apr > 0.0) String.format(Locale.US, "%.2f", bill.apr) else "")
    }
    var paymentText by remember(bill) {
        mutableStateOf(if (bill.amount > 0.0) String.format(Locale.US, "%.2f", bill.amount) else "")
    }
    var autoUpdate by remember(bill) { mutableStateOf(bill.autoUpdateDebt) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val previewBalance = (parseQuickDouble(balanceText) ?: 0.0).coerceAtLeast(0.0)
    val previewApr = (parseQuickDouble(aprText) ?: 0.0).coerceIn(0.0, 100.0)
    val previewPayment = (parseQuickDouble(paymentText) ?: 0.0).coerceAtLeast(0.0)

    val estimate = remember(previewBalance, previewApr, previewPayment) {
        calculateDebtPayoff(
            balance = previewBalance,
            monthlyPayment = previewPayment,
            aprPercent = previewApr
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PureWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column {
                Text(
                    text = "${bill.name} Check-In",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary
                )
                Text(
                    text = "Update live balance, APR payoff forecast, or auto-update",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }

            // Live APR Payoff Calculation Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (estimate.isPaymentTooLow) DeficitCoralContainer else container,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Calculate,
                                contentDescription = null,
                                tint = if (estimate.isPaymentTooLow) DeficitCoral else accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Payoff Forecast",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (estimate.isPaymentTooLow) DeficitCoral else accent
                            )
                        }
                        if (estimate.estimatedPayoffDateLabel != null) {
                            Text(
                                text = "Est. ${estimate.estimatedPayoffDateLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = InkSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Time to Pay Off",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary
                            )
                            Text(
                                text = estimate.formattedDuration,
                                style = MoneyBodyStyle,
                                color = if (estimate.isPaymentTooLow) DeficitCoral else InkPrimary,
                                modifier = Modifier.testTag("quick_debt_payoff_duration")
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Total Payoff",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary
                            )
                            Text(
                                text = formatCurrency(estimate.totalPayoffAmount),
                                style = MoneyBodyStyle,
                                color = InkPrimary
                            )
                        }
                    }

                    HorizontalDivider(color = CrispDivider.copy(alpha = 0.55f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Monthly APR Interest: ${formatCurrency(estimate.monthlyInterest)}",
                            style = MoneyCaptionStyle,
                            color = InkSecondary
                        )
                        if (estimate.totalInterestRemaining > 0.004) {
                            Text(
                                text = "+${formatCurrency(estimate.totalInterestRemaining)} int.",
                                style = MoneyCaptionStyle,
                                color = ToGoAmber
                            )
                        }
                    }
                }
            }

            // Direct Live Balance Input
            OutlinedTextField(
                value = balanceText,
                onValueChange = {
                    if (it != balanceText) haptics.tick()
                    balanceText = it
                    errorText = null
                },
                label = { Text("Current Balance ($)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) haptics.tick() }
                    .testTag("input_quick_debt_balance")
            )

            // 1-tap apply 1 month cycle (APR interest - payment) right into the balance field
            if (previewPayment > 0.004 && previewBalance > 0.004) {
                AuraPopOutlinedButton(
                    onClick = {
                        haptics.confirm()
                        balanceText = String.format(Locale.US, "%.2f", estimate.nextCycleBalanceAfterPayment)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("apply_one_cycle_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Apply 1 Month Cycle → ${formatCurrency(estimate.nextCycleBalanceAfterPayment)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                }
            }

            // APR % + Monthly Payment side-by-side
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = aprText,
                    onValueChange = {
                        if (it != aprText) haptics.tick()
                        aprText = it
                        errorText = null
                    },
                    label = { Text("APR (%)") },
                    placeholder = { Text("e.g. 24.99") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { if (it.isFocused) haptics.tick() }
                        .testTag("input_quick_debt_apr")
                )
                OutlinedTextField(
                    value = paymentText,
                    onValueChange = {
                        if (it != paymentText) haptics.tick()
                        paymentText = it
                        errorText = null
                    },
                    label = { Text("Monthly ($)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { if (it.isFocused) haptics.tick() }
                        .testTag("input_quick_debt_payment")
                )
            }

            // Auto-Update Balance Toggle
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (autoUpdate) SurplusEmeraldContainer.copy(alpha = 0.7f) else CrispDivider.copy(alpha = 0.25f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.debt_auto_update_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = InkPrimary
                        )
                        Text(
                            text = stringResource(R.string.debt_auto_update_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                    Switch(
                        checked = autoUpdate,
                        onCheckedChange = {
                            haptics.confirm()
                            autoUpdate = it
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PureWhite,
                            checkedTrackColor = SurplusEmerald
                        ),
                        modifier = Modifier.testTag("switch_quick_debt_auto_update")
                    )
                }
            }

            if (errorText != null) {
                Text(
                    text = errorText!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = DeficitCoral
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AuraPopOutlinedButton(
                    onClick = {
                        haptics.tick()
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                AuraPopButton(
                    onClick = {
                        val parsedBal = parseQuickDouble(balanceText)
                        val parsedApr = if (aprText.isBlank()) 0.0 else parseQuickDouble(aprText)
                        val parsedPay = if (paymentText.isBlank()) 0.0 else parseQuickDouble(paymentText)
                        when {
                            parsedBal == null || parsedBal < 0.0 -> {
                                haptics.tick()
                                errorText = "Enter a valid non-negative balance."
                            }
                            parsedApr == null || parsedApr !in 0.0..100.0 -> {
                                haptics.tick()
                                errorText = "APR must be between 0% and 100%."
                            }
                            parsedPay == null || parsedPay < 0.0 -> {
                                haptics.tick()
                                errorText = "Enter a valid non-negative monthly payment."
                            }
                            else -> {
                                haptics.confirm()
                                onSave(parsedBal, parsedApr, parsedPay, autoUpdate)
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("save_quick_debt_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = InkPrimary)
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
