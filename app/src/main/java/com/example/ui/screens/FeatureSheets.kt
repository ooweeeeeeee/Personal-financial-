package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import com.example.data.ExtraIncomeItem
import com.example.data.SavingsCategory
import com.example.data.SavingsGoal
import com.example.data.calculateDebtPayoff
import com.example.ui.components.AuraPopButton
import com.example.ui.components.AuraPopOutlinedButton
import com.example.ui.components.capitalizeEveryWord
import com.example.ui.components.formatCurrency
import com.example.ui.components.rememberHapticPerformer
import com.example.ui.theme.DeficitCoral
import com.example.ui.theme.DeficitCoralContainer
import com.example.ui.theme.GlassTintSurface
import com.example.ui.theme.HardDebtBlue
import com.example.ui.theme.HardDebtContainer
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.MoneyBodyStyle
import com.example.ui.theme.MoneyCaptionStyle
import com.example.ui.theme.MoneyTitleStyle
import com.example.ui.theme.SoftDebtContainer
import com.example.ui.theme.SoftDebtViolet
import com.example.ui.theme.SurplusEmerald
import com.example.ui.theme.SurplusEmeraldContainer
import java.util.Locale

private fun parseFeatureDouble(raw: String): Double? =
    raw.trim().replace(",", "").replace("$", "").toDoubleOrNull()

private fun formatEditableAmount(value: Double): String =
    if (value <= 0.004) "" else String.format(Locale.US, "%.2f", value)

/**
 * Focused sheet launched directly from the Debt screen to create a new Soft or Hard debt account
 * with live APR payoff timeline & auto-update configuration.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddDebtAccountSheet(
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        debtBalance: Double,
        debtType: DebtType,
        monthlyPayment: Double,
        apr: Double,
        dueDay: Long,
        autoUpdateDebt: Boolean
    ) -> Unit
) {
    val haptics = rememberHapticPerformer()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var nameText by remember { mutableStateOf("") }
    var debtType by remember { mutableStateOf(DebtType.SOFT) }
    var balanceText by remember { mutableStateOf("") }
    var paymentText by remember { mutableStateOf("") }
    var aprText by remember { mutableStateOf("") }
    var dueDayText by remember { mutableStateOf("") }
    var autoUpdateDebt by remember { mutableStateOf(true) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val previewBalance = (parseFeatureDouble(balanceText) ?: 0.0).coerceAtLeast(0.0)
    val previewPayment = (parseFeatureDouble(paymentText) ?: 0.0).coerceAtLeast(0.0)
    val previewApr = (parseFeatureDouble(aprText) ?: 0.0).coerceIn(0.0, 100.0)
    val payoff = calculateDebtPayoff(previewBalance, previewPayment, previewApr)

    val isHard = debtType == DebtType.HARD
    val accent = if (isHard) HardDebtBlue else SoftDebtViolet
    val container = if (isHard) HardDebtContainer else SoftDebtContainer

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
            Column {
                Text(
                    text = "Add Debt Account",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary
                )
                Text(
                    text = "Tracks balance, APR payoff timeline, and adds to your monthly bills.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }

            if (previewBalance > 0.004) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (payoff.isPaymentTooLow) DeficitCoralContainer else container,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Estimated Payoff",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary
                            )
                            Text(
                                text = buildString {
                                    append(payoff.formattedDuration)
                                    if (payoff.estimatedPayoffDateLabel != null && (payoff.payoffMonths ?: 0) > 0) {
                                        append(" • ${payoff.estimatedPayoffDateLabel}")
                                    }
                                },
                                style = MoneyBodyStyle,
                                color = if (payoff.isPaymentTooLow) DeficitCoral else accent
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Total Cost",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary
                            )
                            Text(
                                text = formatCurrency(payoff.totalPayoffAmount),
                                style = MoneyBodyStyle,
                                color = InkPrimary
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = nameText,
                onValueChange = { raw ->
                    if (raw.length <= 80) {
                        val cap = capitalizeEveryWord(raw)
                        if (cap != nameText) haptics.tick()
                        nameText = cap
                    }
                    errorText = null
                },
                label = { Text("Account Name (e.g. Capital One, Auto Loan)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    keyboardType = KeyboardType.Text
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) haptics.tick() }
                    .testTag("input_add_debt_name")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(DebtType.SOFT, DebtType.HARD).forEach { type ->
                    FilterChip(
                        selected = debtType == type,
                        onClick = {
                            haptics.tick()
                            debtType = type
                        },
                        label = {
                            Text(
                                if (type == DebtType.SOFT) "Soft Debt (Cards)" else "Hard Debt (Loans)"
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chip_add_debt_${type.name.lowercase()}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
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
                        .weight(1.25f)
                        .onFocusChanged { if (it.isFocused) haptics.tick() }
                        .testTag("input_add_debt_balance")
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
                        .testTag("input_add_debt_apr")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = paymentText,
                    onValueChange = {
                        if (it != paymentText) haptics.tick()
                        paymentText = it
                        errorText = null
                    },
                    label = { Text("Monthly Payment ($)") },
                    placeholder = { Text("0.00") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1.25f)
                        .onFocusChanged { if (it.isFocused) haptics.tick() }
                        .testTag("input_add_debt_payment")
                )
                OutlinedTextField(
                    value = dueDayText,
                    onValueChange = { raw ->
                        val cleaned = raw.filter { it.isDigit() }.take(2)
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
                        .testTag("input_add_debt_due_day")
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
                    modifier = Modifier.testTag("switch_add_debt_auto_update")
                )
            }

            if (errorText != null) {
                Text(errorText!!, style = MaterialTheme.typography.bodySmall, color = DeficitCoral)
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
                        val trimmed = capitalizeEveryWord(nameText.trim())
                        val bal = parseFeatureDouble(balanceText)
                        val pay = if (paymentText.isBlank()) 0.0 else parseFeatureDouble(paymentText)
                        val apr = if (aprText.isBlank()) 0.0 else parseFeatureDouble(aprText)
                        val day = if (dueDayText.isBlank()) 0L else dueDayText.toLongOrNull()
                        when {
                            trimmed.isEmpty() -> {
                                haptics.tick()
                                errorText = "Please enter an account name."
                            }
                            bal == null || bal <= 0.0 -> {
                                haptics.tick()
                                errorText = "Enter a current debt balance greater than $0."
                            }
                            pay == null || pay < 0.0 -> {
                                haptics.tick()
                                errorText = "Enter a valid non-negative monthly payment."
                            }
                            apr == null || apr !in 0.0..100.0 -> {
                                haptics.tick()
                                errorText = "APR must be between 0% and 100%."
                            }
                            day == null || day !in 0L..31L -> {
                                haptics.tick()
                                errorText = "Due day must be between 1 and 31 (or blank)."
                            }
                            else -> {
                                haptics.confirm()
                                onSave(trimmed, bal, debtType, pay, apr, day, autoUpdateDebt)
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1.25f)
                        .height(50.dp)
                        .testTag("save_add_debt_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent)
                ) {
                    Text("Add Debt Account")
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

/**
 * Add or edit an individual Monthly Extra Income entry (with title, dollar amount, and source note).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditExtraIncomeSheet(
    existingItem: ExtraIncomeItem?,
    initialTitle: String = "",
    initialAmount: Double = 0.0,
    initialSourceNote: String = "",
    onDismiss: () -> Unit,
    onSave: (title: String, amount: Double, sourceNote: String) -> Unit,
    onDelete: ((String) -> Unit)?
) {
    val haptics = rememberHapticPerformer()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var titleText by remember(existingItem, initialTitle) {
        mutableStateOf(existingItem?.title ?: initialTitle)
    }
    var amountText by remember(existingItem, initialAmount) {
        mutableStateOf(formatEditableAmount(existingItem?.amount ?: initialAmount))
    }
    var noteText by remember(existingItem, initialSourceNote) {
        mutableStateOf(existingItem?.sourceNote ?: initialSourceNote)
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
                text = if (existingItem == null) "Add Extra Income" else "Edit Extra Income",
                style = MaterialTheme.typography.headlineSmall,
                color = InkPrimary
            )

            OutlinedTextField(
                value = titleText,
                onValueChange = { raw ->
                    if (raw.length <= 60) {
                        val cap = capitalizeEveryWord(raw)
                        if (cap != titleText) haptics.tick()
                        titleText = cap
                    }
                    errorText = null
                },
                label = { Text("Label (e.g. Side Hustle, Bonus, Stipend)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    keyboardType = KeyboardType.Text
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) haptics.tick() }
                    .testTag("input_extra_income_title")
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    if (it != amountText) haptics.tick()
                    amountText = it
                    errorText = null
                },
                label = { Text("Monthly Amount ($)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) haptics.tick() }
                    .testTag("input_extra_income_amount")
            )

            OutlinedTextField(
                value = noteText,
                onValueChange = { raw ->
                    if (raw.length <= 120) {
                        val cap = capitalizeEveryWord(raw)
                        if (cap != noteText) haptics.tick()
                        noteText = cap
                    }
                    errorText = null
                },
                label = { Text("Where It Comes From (Optional)") },
                placeholder = { Text("e.g. Weekend Delivery, Etsy Shop, Rebate") },
                supportingText = { Text("${noteText.length}/120") },
                maxLines = 2,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    keyboardType = KeyboardType.Text
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) haptics.tick() }
                    .testTag("input_extra_income_source")
            )

            if (errorText != null) {
                Text(errorText!!, style = MaterialTheme.typography.bodySmall, color = DeficitCoral)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (existingItem != null && onDelete != null) {
                    AuraPopOutlinedButton(
                        onClick = {
                            haptics.confirm()
                            onDelete(existingItem.id)
                        },
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("delete_extra_income_button"),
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
                        val cleanTitle = capitalizeEveryWord(titleText.trim())
                        val cleanNote = capitalizeEveryWord(noteText.trim())
                        val parsedAmount = parseFeatureDouble(amountText)
                        when {
                            cleanTitle.isEmpty() -> {
                                haptics.tick()
                                errorText = "Please enter a name for this extra income."
                            }
                            parsedAmount == null || parsedAmount < 0.0 -> {
                                haptics.tick()
                                errorText = "Enter a valid non-negative dollar amount."
                            }
                            else -> {
                                haptics.confirm()
                                onSave(cleanTitle, parsedAmount, cleanNote)
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("save_extra_income_button"),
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
 * Create or edit a Savings Goal / Sinking Fund bucket.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditSavingsGoalSheet(
    existingGoal: SavingsGoal?,
    template: SavingsQuickTemplate? = null,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        category: SavingsCategory,
        note: String,
        currentAmount: Double,
        targetAmount: Double,
        monthlyContribution: Double
    ) -> Unit,
    onDelete: ((String) -> Unit)?
) {
    val haptics = rememberHapticPerformer()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var nameText by remember(existingGoal, template) {
        mutableStateOf(existingGoal?.name ?: template?.name ?: "")
    }
    var category by remember(existingGoal, template) {
        mutableStateOf(existingGoal?.resolvedCategory ?: template?.category ?: SavingsCategory.VEHICLE)
    }
    var noteText by remember(existingGoal, template) {
        mutableStateOf(existingGoal?.note ?: template?.note ?: "")
    }
    var currentText by remember(existingGoal) {
        mutableStateOf(formatEditableAmount(existingGoal?.currentAmount ?: 0.0))
    }
    var targetText by remember(existingGoal, template) {
        mutableStateOf(formatEditableAmount(existingGoal?.targetAmount ?: template?.suggestedTarget ?: 0.0))
    }
    var monthlyText by remember(existingGoal) {
        mutableStateOf(formatEditableAmount(existingGoal?.monthlyContribution ?: 0.0))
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
                text = if (existingGoal == null) "New Savings Goal" else "Edit Savings Goal",
                style = MaterialTheme.typography.headlineSmall,
                color = InkPrimary
            )

            OutlinedTextField(
                value = nameText,
                onValueChange = { raw ->
                    if (raw.length <= 60) {
                        val cap = capitalizeEveryWord(raw)
                        if (cap != nameText) haptics.tick()
                        nameText = cap
                    }
                    errorText = null
                },
                label = { Text("Goal Name (e.g. Car Tires, Japan Trip, Guitar)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    keyboardType = KeyboardType.Text
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) haptics.tick() }
                    .testTag("input_savings_name")
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SavingsCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = {
                                haptics.tick()
                                category = cat
                            },
                            label = { Text(cat.label) },
                            modifier = Modifier.testTag("chip_savings_cat_${cat.name.lowercase()}")
                        )
                    }
                }
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { raw ->
                    if (raw.length <= 120) {
                        val cap = capitalizeEveryWord(raw)
                        if (cap != noteText) haptics.tick()
                        noteText = cap
                    }
                    errorText = null
                },
                label = { Text("What It's For (Optional)") },
                placeholder = { Text("e.g. Brakes, Oil Change, Hobby Upgrade") },
                supportingText = { Text("${noteText.length}/120") },
                maxLines = 2,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    keyboardType = KeyboardType.Text
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) haptics.tick() }
                    .testTag("input_savings_note")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = targetText,
                    onValueChange = {
                        if (it != targetText) haptics.tick()
                        targetText = it
                        errorText = null
                    },
                    label = { Text("Target Goal ($)") },
                    placeholder = { Text("Optional") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { if (it.isFocused) haptics.tick() }
                        .testTag("input_savings_target")
                )
                OutlinedTextField(
                    value = currentText,
                    onValueChange = {
                        if (it != currentText) haptics.tick()
                        currentText = it
                        errorText = null
                    },
                    label = { Text("Saved So Far ($)") },
                    placeholder = { Text("0.00") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { if (it.isFocused) haptics.tick() }
                        .testTag("input_savings_current")
                )
            }

            OutlinedTextField(
                value = monthlyText,
                onValueChange = {
                    if (it != monthlyText) haptics.tick()
                    monthlyText = it
                    errorText = null
                },
                label = { Text("Planned Monthly Addition ($ Optional)") },
                placeholder = { Text("e.g. 75.00") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) haptics.tick() }
                    .testTag("input_savings_monthly")
            )

            if (errorText != null) {
                Text(errorText!!, style = MaterialTheme.typography.bodySmall, color = DeficitCoral)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (existingGoal != null && onDelete != null) {
                    AuraPopOutlinedButton(
                        onClick = {
                            haptics.confirm()
                            onDelete(existingGoal.id)
                        },
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("delete_savings_goal_button"),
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
                        val cleanName = capitalizeEveryWord(nameText.trim())
                        val cleanNote = capitalizeEveryWord(noteText.trim())
                        val cur = if (currentText.isBlank()) 0.0 else parseFeatureDouble(currentText)
                        val tgt = if (targetText.isBlank()) 0.0 else parseFeatureDouble(targetText)
                        val mo = if (monthlyText.isBlank()) 0.0 else parseFeatureDouble(monthlyText)
                        when {
                            cleanName.isEmpty() -> {
                                haptics.tick()
                                errorText = "Please enter a goal name."
                            }
                            cur == null || cur < 0.0 -> {
                                haptics.tick()
                                errorText = "Enter a valid non-negative saved amount."
                            }
                            tgt == null || tgt < 0.0 -> {
                                haptics.tick()
                                errorText = "Enter a valid non-negative target goal."
                            }
                            mo == null || mo < 0.0 -> {
                                haptics.tick()
                                errorText = "Enter a valid non-negative monthly plan."
                            }
                            else -> {
                                haptics.confirm()
                                onSave(cleanName, category, cleanNote, cur, tgt, mo)
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("save_savings_goal_button"),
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
 * Fast deposit / spend-withdraw modal for updating a savings bucket balance.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdjustSavingsAmountSheet(
    goal: SavingsGoal,
    onDismiss: () -> Unit,
    onApplyDelta: (deltaAmount: Double) -> Unit
) {
    val haptics = rememberHapticPerformer()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isDeposit by remember { mutableStateOf(true) }
    var amountText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val parsed = (parseFeatureDouble(amountText) ?: 0.0).coerceAtLeast(0.0)
    val signedDelta = if (isDeposit) parsed else -parsed
    val previewBalance = (goal.currentAmount + signedDelta).coerceAtLeast(0.0)
    val quickChips = remember { listOf(25.0, 50.0, 100.0, 250.0) }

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
            Column {
                Text(
                    text = goal.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary
                )
                Text(
                    text = if (goal.hasTarget) {
                        "Saved ${formatCurrency(goal.currentAmount)} of ${formatCurrency(goal.targetAmount)}"
                    } else {
                        "Current bucket balance: ${formatCurrency(goal.currentAmount)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterChip(
                    selected = isDeposit,
                    onClick = {
                        haptics.tick()
                        isDeposit = true
                    },
                    label = { Text("Add Money (+)") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = !isDeposit,
                    onClick = {
                        haptics.tick()
                        isDeposit = false
                    },
                    label = { Text("Use / Withdraw (−)") },
                    modifier = Modifier.weight(1f)
                )
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (isDeposit) SurplusEmeraldContainer else DeficitCoralContainer,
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
                            text = "New Bucket Balance",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkSecondary
                        )
                        if (goal.hasTarget) {
                            val rem = (goal.targetAmount - previewBalance).coerceAtLeast(0.0)
                            Text(
                                text = if (rem <= 0.004) "Goal reached!" else "${formatCurrency(rem)} remaining",
                                style = MoneyCaptionStyle,
                                color = InkSecondary
                            )
                        }
                    }
                    Text(
                        text = formatCurrency(previewBalance),
                        style = MoneyTitleStyle,
                        color = if (isDeposit) SurplusEmerald else DeficitCoral
                    )
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    if (it != amountText) haptics.tick()
                    amountText = it
                    errorText = null
                },
                label = { Text(if (isDeposit) "Amount to Add ($)" else "Amount to Withdraw ($)") },
                placeholder = { Text("e.g. 50.00") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) haptics.tick() }
                    .testTag("input_savings_adjust_amount")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickChips.forEach { preset ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            haptics.tick()
                            amountText = String.format(Locale.US, "%.2f", preset)
                            errorText = null
                        },
                        label = { Text("$${preset.toInt()}") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (errorText != null) {
                Text(errorText!!, style = MaterialTheme.typography.bodySmall, color = DeficitCoral)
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
                        val amt = parseFeatureDouble(amountText)
                        if (amt == null || amt <= 0.0) {
                            haptics.tick()
                            errorText = "Enter an amount greater than $0."
                        } else {
                            haptics.confirm()
                            onApplyDelta(if (isDeposit) amt else -amt)
                        }
                    },
                    modifier = Modifier
                        .weight(1.3f)
                        .height(50.dp)
                        .testTag("confirm_savings_adjust_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDeposit) SurplusEmerald else DeficitCoral
                    )
                ) {
                    Text(if (isDeposit) "Add to Savings" else "Withdraw Funds")
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
