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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DebtType
import com.example.data.FinanceProfile
import com.example.data.MonthlyBill
import com.example.data.PayFrequency
import com.example.data.PayStream
import com.example.ui.components.AuraPopButton
import com.example.ui.components.AuraPopOutlinedButton
import com.example.ui.components.capitalizeEveryWord
import com.example.ui.components.formatCurrency
import com.example.ui.components.rememberHapticPerformer
import com.example.ui.theme.AuraPeriwinkleContainer
import com.example.ui.theme.DeficitCoral
import com.example.ui.theme.DeficitCoralContainer
import com.example.ui.theme.GlassTintSurface
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.MoneyBodyStyle
import com.example.ui.theme.MoneyTitleStyle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SurplusEmerald
import com.example.ui.theme.SurplusEmeraldContainer
import java.util.Locale

private fun formatEditableNumber(value: Double): String {
    return if (value == 0.0) "" else String.format(Locale.US, "%.2f", value)
}

private fun parseSignedDouble(raw: String): Double? =
    raw.trim().replace(",", "").replace("$", "").toDoubleOrNull()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditCurrentCalcSheet(
    profile: FinanceProfile,
    billsToGoTotal: Double,
    onDismiss: () -> Unit,
    onSave: (bankBalance: Double, expectedInflow: Double, calcExtra: Double) -> Unit
) {
    val haptics = rememberHapticPerformer()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var bankText by remember(profile) { mutableStateOf(String.format(Locale.US, "%.2f", profile.bankBalance)) }
    var expectedText by remember(profile) { mutableStateOf(String.format(Locale.US, "%.2f", profile.expectedInflow)) }
    var extraText by remember(profile) { mutableStateOf(String.format(Locale.US, "%.2f", profile.calcExtra)) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val previewBank = parseSignedDouble(bankText) ?: 0.0
    val previewExpected = parseSignedDouble(expectedText) ?: 0.0
    val previewExtra = parseSignedDouble(extraText) ?: 0.0
    val previewNetExpected = previewExpected - profile.dailyPayTotalDeduction
    val previewLeft = previewBank + previewNetExpected + previewExtra - billsToGoTotal

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GlassTintSurface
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
            Text(
                text = "Update Current Calc",
                style = MaterialTheme.typography.headlineSmall,
                color = InkPrimary
            )

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (previewLeft >= 0.0) SurplusEmeraldContainer else DeficitCoralContainer,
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
                            text = "Projected Left",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkSecondary
                        )
                        Text(
                            text = "After -${formatCurrency(billsToGoTotal)} bills to go",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                    Text(
                        text = formatCurrency(previewLeft),
                        style = MoneyTitleStyle,
                        color = if (previewLeft >= 0.0) SurplusEmerald else DeficitCoral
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
                label = { Text("Bank Balance ($)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) haptics.tick() }
                    .testTag("input_bank_balance")
            )

            OutlinedTextField(
                value = expectedText,
                onValueChange = {
                    if (it != expectedText) haptics.tick()
                    expectedText = it
                    errorText = null
                },
                label = {
                    Text(
                        if (profile.hasDailyPayActive) {
                            "Expected Inflow Before DailyPay ($)"
                        } else {
                            "Expected Inflow ($)"
                        }
                    )
                },
                supportingText = if (profile.hasDailyPayActive) {
                    {
                        Text(
                            text = "DailyPay active: -${formatCurrency(profile.dailyPayTotalDeduction)} → Net Expected ${formatCurrency(previewNetExpected)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) haptics.tick() }
                    .testTag("input_expected_inflow")
            )

            OutlinedTextField(
                value = extraText,
                onValueChange = {
                    if (it != extraText) haptics.tick()
                    extraText = it
                    errorText = null
                },
                label = { Text("Extra Cash / Buffer ($)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) haptics.tick() }
                    .testTag("input_calc_extra")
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
                        val bank = parseSignedDouble(bankText)
                        val exp = parseSignedDouble(expectedText)
                        val ext = if (extraText.isBlank()) 0.0 else parseSignedDouble(extraText)
                        if (bank == null || exp == null || ext == null) {
                            haptics.tick()
                            errorText = "Please enter valid dollar numbers."
                        } else {
                            haptics.confirm()
                            onSave(bank, exp, ext)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("save_current_calc_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = InkPrimary)
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditBillSheet(
    existingBill: MonthlyBill?,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        amount: Double,
        dueDay: Long,
        paid: Boolean,
        debtBalance: Double,
        debtType: DebtType,
        apr: Double,
        autoUpdateDebt: Boolean
    ) -> Unit,
    onDelete: ((String) -> Unit)?
) {
    val haptics = rememberHapticPerformer()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var nameText by remember(existingBill) { mutableStateOf(existingBill?.name ?: "") }
    var amountText by remember(existingBill) { mutableStateOf(formatEditableNumber(existingBill?.amount ?: 0.0)) }
    var dueDayText by remember(existingBill) {
        mutableStateOf(if ((existingBill?.dueDay ?: 0L) > 0L) existingBill?.dueDay.toString() else "")
    }
    var paid by remember(existingBill) { mutableStateOf(existingBill?.paid ?: false) }
    var debtBalanceText by remember(existingBill) {
        mutableStateOf(formatEditableNumber(existingBill?.debtBalance ?: 0.0))
    }
    var debtType by remember(existingBill) {
        mutableStateOf(existingBill?.resolvedDebtType ?: DebtType.NONE)
    }
    var aprText by remember(existingBill) {
        mutableStateOf(formatEditableNumber(existingBill?.apr ?: 0.0))
    }
    var autoUpdateDebt by remember(existingBill) {
        mutableStateOf(existingBill?.autoUpdateDebt ?: false)
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GlassTintSurface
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
            Text(
                text = if (existingBill == null) "Add Monthly Bill" else "Edit Bill",
                style = MaterialTheme.typography.headlineSmall,
                color = InkPrimary
            )

            OutlinedTextField(
                value = nameText,
                onValueChange = { raw ->
                    if (raw.length <= 80) {
                        val capitalized = capitalizeEveryWord(raw)
                        if (capitalized != nameText) haptics.tick()
                        nameText = capitalized
                    }
                    errorText = null
                },
                label = { Text("Bill Name (e.g. Rent, Chase)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    keyboardType = KeyboardType.Text
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) haptics.tick() }
                    .testTag("input_bill_name")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        if (it != amountText) haptics.tick()
                        amountText = it
                        errorText = null
                    },
                    label = { Text("Monthly ($)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1.3f)
                        .onFocusChanged { if (it.isFocused) haptics.tick() }
                        .testTag("input_bill_amount")
                )
                OutlinedTextField(
                    value = dueDayText,
                    onValueChange = { raw ->
                        val cleaned = raw.filter { ch -> ch.isDigit() }.take(2)
                        if (cleaned != dueDayText) haptics.tick()
                        dueDayText = cleaned
                        errorText = null
                    },
                    label = { Text("Due Day (1–31)") },
                    placeholder = { Text("Flex") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { if (it.isFocused) haptics.tick() }
                        .testTag("input_bill_due_day")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Paid This Month",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary
                    )
                    Text(
                        text = "Unpaid bills count toward Total (To Go)",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
                Switch(
                    checked = paid,
                    onCheckedChange = {
                        haptics.confirm()
                        paid = it
                    },
                    modifier = Modifier.testTag("switch_bill_paid")
                )
            }

            Text(
                text = "Linked Debt Tracking (Optional)",
                style = MaterialTheme.typography.titleSmall,
                color = InkSecondary
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DebtType.entries.forEach { type ->
                    FilterChip(
                        selected = debtType == type,
                        onClick = {
                            haptics.tick()
                            debtType = type
                            if (type == DebtType.NONE) debtBalanceText = ""
                        },
                        label = { Text(type.label) }
                    )
                }
            }

            if (debtType != DebtType.NONE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = debtBalanceText,
                        onValueChange = {
                            if (it != debtBalanceText) haptics.tick()
                            debtBalanceText = it
                            errorText = null
                        },
                        label = { Text("Debt Balance ($)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1.3f)
                            .onFocusChanged { if (it.isFocused) haptics.tick() }
                            .testTag("input_bill_debt_balance")
                    )
                    OutlinedTextField(
                        value = aprText,
                        onValueChange = {
                            if (it != aprText) haptics.tick()
                            aprText = it
                            errorText = null
                        },
                        label = { Text("APR (%)") },
                        placeholder = { Text("0.00") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { if (it.isFocused) haptics.tick() }
                            .testTag("input_bill_debt_apr")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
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
                        checked = autoUpdateDebt,
                        onCheckedChange = {
                            haptics.confirm()
                            autoUpdateDebt = it
                        },
                        modifier = Modifier.testTag("switch_bill_auto_update_debt")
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
                if (existingBill != null && onDelete != null) {
                    AuraPopOutlinedButton(
                        onClick = {
                            haptics.confirm()
                            onDelete(existingBill.id)
                        },
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("delete_bill_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DeficitCoral)
                    ) {
                        Text(stringResource(R.string.action_delete))
                    }
                }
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
                        val trimmed = capitalizeEveryWord(nameText.trim())
                        val parsedAmount = if (amountText.isBlank()) 0.0 else parseSignedDouble(amountText)
                        val parsedDay = if (dueDayText.isBlank()) 0L else dueDayText.toLongOrNull()
                        val parsedDebt = if (debtType == DebtType.NONE || debtBalanceText.isBlank()) {
                            0.0
                        } else {
                            parseSignedDouble(debtBalanceText)
                        }
                        val parsedApr = if (debtType == DebtType.NONE || aprText.isBlank()) {
                            0.0
                        } else {
                            parseSignedDouble(aprText)
                        }
                        when {
                            trimmed.isEmpty() -> {
                                haptics.tick()
                                errorText = "Please enter a bill name."
                            }
                            parsedAmount == null || parsedAmount < 0.0 -> {
                                haptics.tick()
                                errorText = "Enter a valid non-negative amount."
                            }
                            parsedDay == null || parsedDay !in 0L..31L -> {
                                haptics.tick()
                                errorText = "Due day must be between 1 and 31 (or blank)."
                            }
                            parsedDebt == null || parsedDebt < 0.0 -> {
                                haptics.tick()
                                errorText = "Enter a valid debt balance."
                            }
                            parsedApr == null || parsedApr !in 0.0..100.0 -> {
                                haptics.tick()
                                errorText = "APR must be between 0% and 100%."
                            }
                            else -> {
                                haptics.confirm()
                                onSave(
                                    trimmed,
                                    parsedAmount,
                                    parsedDay,
                                    paid,
                                    parsedDebt,
                                    debtType,
                                    parsedApr,
                                    debtType != DebtType.NONE && autoUpdateDebt
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("save_bill_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = InkPrimary)
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditPayStreamSheet(
    existingStream: PayStream?,
    onDismiss: () -> Unit,
    onSave: (personName: String, payAmount: Double, frequency: PayFrequency) -> Unit,
    onDelete: ((String) -> Unit)?
) {
    val haptics = rememberHapticPerformer()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var nameText by remember(existingStream) { mutableStateOf(existingStream?.personName ?: "") }
    var payText by remember(existingStream) { mutableStateOf(formatEditableNumber(existingStream?.payAmount ?: 0.0)) }
    var frequency by remember(existingStream) { mutableStateOf(existingStream?.payFrequency ?: PayFrequency.BI_WEEKLY) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val previewPay = parseSignedDouble(payText)?.coerceAtLeast(0.0) ?: 0.0
    val previewMonthly = previewPay * frequency.monthlyMultiplier
    val previewYearly = previewPay * frequency.yearlyMultiplier

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GlassTintSurface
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
            Text(
                text = if (existingStream == null) "Add Pay Schedule" else "Edit Pay Schedule",
                style = MaterialTheme.typography.headlineSmall,
                color = InkPrimary
            )

            OutlinedTextField(
                value = nameText,
                onValueChange = { raw ->
                    if (raw.length <= 60) {
                        val capitalized = capitalizeEveryWord(raw)
                        if (capitalized != nameText) haptics.tick()
                        nameText = capitalized
                    }
                    errorText = null
                },
                label = { Text("Person or Income Source") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    keyboardType = KeyboardType.Text
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) haptics.tick() }
                    .testTag("input_pay_person_name")
            )

            OutlinedTextField(
                value = payText,
                onValueChange = {
                    if (it != payText) haptics.tick()
                    payText = it
                    errorText = null
                },
                label = { Text("Net Pay Per Paycheck ($)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) haptics.tick() }
                    .testTag("input_pay_amount")
            )

            Text(
                text = "Pay Frequency",
                style = MaterialTheme.typography.titleSmall,
                color = InkSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PayFrequency.entries.take(2).forEach { freq ->
                    FilterChip(
                        selected = frequency == freq,
                        onClick = {
                            haptics.tick()
                            frequency = freq
                        },
                        label = { Text(freq.shortLabel) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PayFrequency.entries.drop(2).forEach { freq ->
                    FilterChip(
                        selected = frequency == freq,
                        onClick = {
                            haptics.tick()
                            frequency = freq
                        },
                        label = { Text(freq.shortLabel) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = AuraPeriwinkleContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Monthly Est.", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                        Text(formatCurrency(previewMonthly), style = MoneyBodyStyle, color = SurplusEmerald)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Yearly Total", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                        Text(formatCurrency(previewYearly), style = MoneyBodyStyle, color = SurplusEmerald)
                    }
                }
            }

            if (errorText != null) {
                Text(errorText!!, style = MaterialTheme.typography.bodySmall, color = DeficitCoral)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (existingStream != null && onDelete != null) {
                    AuraPopOutlinedButton(
                        onClick = {
                            haptics.confirm()
                            onDelete(existingStream.id)
                        },
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("delete_pay_stream_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DeficitCoral)
                    ) {
                        Text(stringResource(R.string.action_delete))
                    }
                }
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
                        val trimmed = capitalizeEveryWord(nameText.trim())
                        val amount = parseSignedDouble(payText)
                        when {
                            trimmed.isEmpty() -> {
                                haptics.tick()
                                errorText = "Please enter a name."
                            }
                            amount == null || amount < 0.0 -> {
                                haptics.tick()
                                errorText = "Enter a valid non-negative pay amount."
                            }
                            else -> {
                                haptics.confirm()
                                onSave(trimmed, amount, frequency)
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("save_pay_stream_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = InkPrimary)
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
fun LogDebtPaymentDialog(
    bill: MonthlyBill,
    onDismiss: () -> Unit,
    onConfirm: (paymentAmount: Double, markBillPaid: Boolean) -> Unit
) {
    val haptics = rememberHapticPerformer()
    var paymentText by remember(bill) {
        mutableStateOf(if (bill.amount > 0.0) String.format(Locale.US, "%.2f", bill.amount) else "")
    }
    var markPaid by remember(bill) { mutableStateOf(!bill.paid) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val parsed = parseSignedDouble(paymentText)?.coerceAtLeast(0.0) ?: 0.0
    val nextBalance = (bill.debtBalance - parsed).coerceAtLeast(0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassTintSurface,
        title = {
            Text(
                text = "Log Payment • ${bill.name}",
                style = MaterialTheme.typography.titleLarge,
                color = InkPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Current balance: ${formatCurrency(bill.debtBalance)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
                OutlinedTextField(
                    value = paymentText,
                    onValueChange = {
                        if (it != paymentText) haptics.tick()
                        paymentText = it
                        errorText = null
                    },
                    label = { Text("Payment Amount ($)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { if (it.isFocused) haptics.tick() }
                        .testTag("input_debt_payment_amount")
                )
                Text(
                    text = "New balance: ${formatCurrency(nextBalance)}",
                    style = MoneyBodyStyle,
                    color = SurplusEmerald
                )
                if (!bill.paid) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = markPaid,
                            onCheckedChange = {
                                haptics.tick()
                                markPaid = it
                            }
                        )
                        Text(
                            text = "Also mark monthly bill as Paid",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkPrimary
                        )
                    }
                }
                if (errorText != null) {
                    Text(errorText!!, style = MaterialTheme.typography.bodySmall, color = DeficitCoral)
                }
            }
        },
        confirmButton = {
            AuraPopButton(
                onClick = {
                    val amount = parseSignedDouble(paymentText)
                    if (amount == null || amount <= 0.0) {
                        haptics.tick()
                        errorText = "Enter a payment greater than $0."
                    } else {
                        haptics.confirm()
                        onConfirm(amount, markPaid)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary),
                modifier = Modifier.testTag("confirm_debt_payment_button")
            ) {
                Text("Apply Payment")
            }
        },
        dismissButton = {
            TextButton(onClick = {
                haptics.tick()
                onDismiss()
            }) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun EditMonthlyExtraDialog(
    currentMonthlyExtra: Double,
    currentDescription: String,
    onDismiss: () -> Unit,
    onSave: (Double, String) -> Unit
) {
    val haptics = rememberHapticPerformer()
    var extraText by remember(currentMonthlyExtra) {
        mutableStateOf(String.format(Locale.US, "%.2f", currentMonthlyExtra))
    }
    var descriptionText by remember(currentDescription) {
        mutableStateOf(currentDescription)
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassTintSurface,
        title = {
            Text(
                text = stringResource(R.string.income_monthly_extra_title),
                style = MaterialTheme.typography.titleLarge,
                color = InkPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.income_monthly_extra_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
                OutlinedTextField(
                    value = extraText,
                    onValueChange = {
                        if (it != extraText) haptics.tick()
                        extraText = it
                        errorText = null
                    },
                    label = { Text("Extra Monthly Amount ($)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { if (it.isFocused) haptics.tick() }
                        .testTag("input_monthly_extra")
                )
                OutlinedTextField(
                    value = descriptionText,
                    onValueChange = { raw ->
                        if (raw.length <= 120) {
                            val capitalized = capitalizeEveryWord(raw)
                            if (capitalized != descriptionText) haptics.tick()
                            descriptionText = capitalized
                        }
                        errorText = null
                    },
                    label = { Text(stringResource(R.string.income_monthly_extra_desc_label)) },
                    placeholder = { Text(stringResource(R.string.income_monthly_extra_desc_placeholder)) },
                    supportingText = {
                        Text(
                            text = "${descriptionText.length}/120",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary
                        )
                    },
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        keyboardType = KeyboardType.Text
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { if (it.isFocused) haptics.tick() }
                        .testTag("input_monthly_extra_description")
                )
                if (errorText != null) {
                    Text(errorText!!, style = MaterialTheme.typography.bodySmall, color = DeficitCoral)
                }
            }
        },
        confirmButton = {
            AuraPopButton(
                onClick = {
                    val amount = if (extraText.isBlank()) 0.0 else parseSignedDouble(extraText)
                    val cleanedDesc = capitalizeEveryWord(descriptionText.trim())
                    if (amount == null || amount < 0.0) {
                        haptics.tick()
                        errorText = "Enter a non-negative dollar amount."
                    } else {
                        haptics.confirm()
                        onSave(amount, cleanedDesc)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary),
                modifier = Modifier.testTag("save_monthly_extra_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = {
                haptics.tick()
                onDismiss()
            }) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val haptics = rememberHapticPerformer()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassTintSurface,
        title = { Text(title, style = MaterialTheme.typography.titleLarge, color = InkPrimary) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium, color = InkSecondary) },
        confirmButton = {
            AuraPopButton(
                onClick = {
                    haptics.confirm()
                    onConfirm()
                },
                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary),
                modifier = Modifier.testTag("confirm_dialog_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = {
                haptics.tick()
                onDismiss()
            }) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
