package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DailySpend
import com.example.data.SpendImportance
import com.example.data.currentDateKey
import com.example.ui.components.AuraCard
import com.example.ui.components.AuraPopButton
import com.example.ui.components.AuraPopOutlinedButton
import com.example.ui.components.DailySpendRowItem
import com.example.ui.components.FrostedInsetTile
import com.example.ui.components.StatusPill
import com.example.ui.components.capitalizeEveryWord
import com.example.ui.components.formatCurrency
import com.example.ui.components.rememberHapticPerformer
import com.example.ui.theme.AuroraEmerald
import com.example.ui.theme.AuroraTeal
import com.example.ui.theme.CrispDivider
import com.example.ui.theme.DeficitCoral
import com.example.ui.theme.DeficitCoralContainer
import com.example.ui.theme.GlassTintSurface
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.MoneyBodyStyle
import com.example.ui.theme.MoneyCaptionStyle
import com.example.ui.theme.MoneyTitleStyle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SurplusEmerald
import com.example.ui.theme.SurplusEmeraldContainer
import com.example.ui.theme.ToGoAmber
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private fun parseSpendDouble(raw: String): Double? =
    raw.trim().replace(",", "").replace("$", "").toDoubleOrNull()

private fun yesterdayDateKey(): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, -1)
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
}

private fun formatReadableDateKey(dateKey: String, todayKey: String, yesterdayKey: String): String {
    val formatted = try {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey)
        if (parsed != null) SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(parsed) else dateKey
    } catch (_: Exception) {
        dateKey
    }
    return when (dateKey) {
        todayKey -> "Today • $formatted"
        yesterdayKey -> "Yesterday • $formatted"
        else -> formatted
    }
}

/**
 * Fast, tactile modal bottom sheet to log or edit a daily purchase with:
 * - Amount spent ($) + quick presets
 * - What it was (Title Case)
 * - Importance: Necessity vs. Impulse
 * - Date selection (Today / Yesterday)
 * - Live toggle to deduct from today's Daily Safe Spend allowance
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogDailySpendSheet(
    existingSpend: DailySpend?,
    dailySafeBudgetPerDay: Double,
    todayAlreadyDeducted: Double,
    onDismiss: () -> Unit,
    onSave: (
        amount: Double,
        itemName: String,
        importance: SpendImportance,
        spendDate: String,
        deductFromDailySafe: Boolean
    ) -> Unit,
    onDelete: ((String) -> Unit)?
) {
    val haptics = rememberHapticPerformer()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val todayKey = remember { currentDateKey() }
    val yesterdayKey = remember { yesterdayDateKey() }

    var amountText by remember(existingSpend) {
        mutableStateOf(
            if (existingSpend != null && existingSpend.amount > 0.0) {
                String.format(Locale.US, "%.2f", existingSpend.amount)
            } else ""
        )
    }
    var itemText by remember(existingSpend) {
        mutableStateOf(existingSpend?.itemName ?: "")
    }
    var importance by remember(existingSpend) {
        mutableStateOf(existingSpend?.resolvedImportance ?: SpendImportance.NECESSITY)
    }
    var spendDate by remember(existingSpend) {
        mutableStateOf(existingSpend?.spendDate ?: todayKey)
    }
    var deductFromDailySafe by remember(existingSpend) {
        mutableStateOf(existingSpend?.deductFromDailySafe ?: true)
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    val parsedAmount = (parseSpendDouble(amountText) ?: 0.0).coerceAtLeast(0.0)

    // Preview remaining Daily Safe Spend for today if this entry applies to today
    val existingTodayContribution = if (
        existingSpend != null &&
        existingSpend.spendDate == todayKey &&
        existingSpend.deductFromDailySafe
    ) {
        existingSpend.amount
    } else 0.0
    val nextTodayContribution = if (spendDate == todayKey && deductFromDailySafe) parsedAmount else 0.0
    val projectedTodayDeducted = (todayAlreadyDeducted - existingTodayContribution + nextTodayContribution)
        .coerceAtLeast(0.0)
    val projectedSafeRemaining = dailySafeBudgetPerDay - projectedTodayDeducted
    val isOverSafe = projectedSafeRemaining < -0.004

    val quickAmounts = remember { listOf(5.0, 10.0, 20.0, 50.0) }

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
                    text = if (existingSpend == null) "Log Daily Spend" else "Edit Daily Spend",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary
                )
                Text(
                    text = "Write down what you spent, tag it as Necessity or Impulse, and deduct it from today's safe spend.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }

            // Live Daily Safe Spend Impact Preview
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (isOverSafe) DeficitCoralContainer else SurplusEmeraldContainer,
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
                            text = if (spendDate == todayKey && deductFromDailySafe) {
                                "Today's Safe Spend After This"
                            } else {
                                "Today's Safe Spend Remaining"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary
                        )
                        Text(
                            text = "Daily allowance: ${formatCurrency(dailySafeBudgetPerDay)}/day",
                            style = MoneyCaptionStyle,
                            color = InkSecondary
                        )
                    }
                    Text(
                        text = formatCurrency(projectedSafeRemaining),
                        style = MoneyTitleStyle,
                        color = if (isOverSafe) DeficitCoral else SurplusEmerald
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
                label = { Text("Amount Spent ($)") },
                placeholder = { Text("e.g. 14.50") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) haptics.tick() }
                    .testTag("input_daily_spend_amount")
            )

            // Quick amount preset pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickAmounts.forEach { preset ->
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

            OutlinedTextField(
                value = itemText,
                onValueChange = { raw ->
                    if (raw.length <= 80) {
                        val cap = capitalizeEveryWord(raw)
                        if (cap != itemText) haptics.tick()
                        itemText = cap
                    }
                    errorText = null
                },
                label = { Text("What Was It?") },
                placeholder = { Text("e.g. Groceries, Gas, Iced Coffee, Lunch") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    keyboardType = KeyboardType.Text
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) haptics.tick() }
                    .testTag("input_daily_spend_item")
            )

            // Importance Selection: Necessity vs Impulse
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Importance",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val isNec = importance == SpendImportance.NECESSITY
                    FilterChip(
                        selected = isNec,
                        onClick = {
                            haptics.tick()
                            importance = SpendImportance.NECESSITY
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                        },
                        label = { Text("Necessity") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SurplusEmerald,
                            selectedLabelColor = PureWhite,
                            selectedLeadingIconColor = PureWhite
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("chip_spend_necessity")
                    )

                    val isImp = importance == SpendImportance.IMPULSE
                    FilterChip(
                        selected = isImp,
                        onClick = {
                            haptics.tick()
                            importance = SpendImportance.IMPULSE
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                        },
                        label = { Text("Impulse") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DeficitCoral,
                            selectedLabelColor = PureWhite,
                            selectedLeadingIconColor = PureWhite
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("chip_spend_impulse")
                    )
                }
            }

            // Day Selection (Today / Yesterday)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Day",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkSecondary
                )
                FilterChip(
                    selected = spendDate == todayKey,
                    onClick = {
                        haptics.tick()
                        spendDate = todayKey
                    },
                    label = { Text("Today") },
                    modifier = Modifier.testTag("chip_spend_today")
                )
                FilterChip(
                    selected = spendDate == yesterdayKey,
                    onClick = {
                        haptics.tick()
                        spendDate = yesterdayKey
                    },
                    label = { Text("Yesterday") },
                    modifier = Modifier.testTag("chip_spend_yesterday")
                )
                if (spendDate != todayKey && spendDate != yesterdayKey) {
                    StatusPill(
                        text = spendDate,
                        containerColor = PureWhite.copy(alpha = 0.85f),
                        contentColor = InkSecondary
                    )
                }
            }

            // Deduct from Daily Safe Spend Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.daily_spend_deduct_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary
                    )
                    Text(
                        text = stringResource(R.string.daily_spend_deduct_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
                Switch(
                    checked = deductFromDailySafe,
                    onCheckedChange = {
                        haptics.confirm()
                        deductFromDailySafe = it
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = PureWhite,
                        checkedTrackColor = SurplusEmerald
                    ),
                    modifier = Modifier.testTag("switch_spend_deduct_daily_safe")
                )
            }

            if (errorText != null) {
                Text(errorText!!, style = MaterialTheme.typography.bodySmall, color = DeficitCoral)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (existingSpend != null && onDelete != null) {
                    AuraPopOutlinedButton(
                        onClick = {
                            haptics.confirm()
                            onDelete(existingSpend.id)
                        },
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("delete_daily_spend_button"),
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
                        val amt = parseSpendDouble(amountText)
                        val cleanItem = capitalizeEveryWord(itemText.trim())
                        when {
                            amt == null || amt <= 0.0 -> {
                                haptics.tick()
                                errorText = "Enter an amount greater than $0."
                            }
                            cleanItem.isEmpty() -> {
                                haptics.tick()
                                errorText = "Write down what the spending was for."
                            }
                            else -> {
                                haptics.confirm()
                                onSave(amt, cleanItem, importance, spendDate, deductFromDailySafe)
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1.15f)
                        .height(50.dp)
                        .testTag("save_daily_spend_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (importance == SpendImportance.NECESSITY) SurplusEmerald else DeficitCoral
                    )
                ) {
                    Text(if (existingSpend == null) "Log Spend" else stringResource(R.string.action_save))
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

/**
 * Full multi-day Daily Spending Log sheet with Necessity vs. Impulse breakdown,
 * category filter chips, and per-day grouped entries.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailySpendHistorySheet(
    spends: List<DailySpend>,
    onDismiss: () -> Unit,
    onAddSpend: () -> Unit,
    onEditSpend: (DailySpend) -> Unit
) {
    val haptics = rememberHapticPerformer()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var filterImportance by remember { mutableStateOf<SpendImportance?>(null) }

    val todayKey = remember { currentDateKey() }
    val yesterdayKey = remember { yesterdayDateKey() }

    val totalAll = remember(spends) { spends.sumOf { it.amount } }
    val totalNec = remember(spends) {
        spends.filter { it.resolvedImportance == SpendImportance.NECESSITY }.sumOf { it.amount }
    }
    val totalImp = remember(spends) {
        spends.filter { it.resolvedImportance == SpendImportance.IMPULSE }.sumOf { it.amount }
    }
    val necPct = if (totalAll > 0.004) ((totalNec / totalAll) * 100.0).roundToInt() else 0
    val impPct = if (totalAll > 0.004) (100 - necPct).coerceAtLeast(0) else 0

    val filteredSpends = remember(spends, filterImportance) {
        if (filterImportance == null) spends
        else spends.filter { it.resolvedImportance == filterImportance }
    }
    val groupedByDay = remember(filteredSpends) {
        filteredSpends
            .groupBy { it.spendDate }
            .toList()
            .sortedByDescending { it.first }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GlassTintSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .heightIn(max = 650.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ReceiptLong,
                        contentDescription = null,
                        tint = SurplusEmerald,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = stringResource(R.string.daily_spend_history_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = InkPrimary
                    )
                }
                AuraPopButton(
                    onClick = {
                        haptics.click()
                        onAddSpend()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = InkPrimary),
                    modifier = Modifier.testTag("history_log_add_spend_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Log", style = MaterialTheme.typography.labelMedium)
                }
            }

            // Necessity vs Impulse Summary Card
            AuraCard(
                modifier = Modifier.fillMaxWidth(),
                accentGlow = AuroraEmerald
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Total Logged Spending",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary
                            )
                            Text(
                                text = formatCurrency(totalAll),
                                style = MoneyTitleStyle,
                                color = InkPrimary
                            )
                        }
                        StatusPill(
                            text = "${spends.size} ${if (spends.size == 1) "entry" else "entries"}",
                            containerColor = SurplusEmeraldContainer,
                            contentColor = SurplusEmerald
                        )
                    }

                    if (totalAll > 0.004) {
                        val necFraction = (totalNec / totalAll).toFloat().coerceIn(0f, 1f)
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                        ) {
                            val cr = CornerRadius(size.height / 2f, size.height / 2f)
                            drawRoundRect(
                                color = CrispDivider.copy(alpha = 0.55f),
                                size = size,
                                cornerRadius = cr
                            )
                            val necW = size.width * necFraction
                            if (necW > 1f) {
                                drawRoundRect(
                                    color = AuroraTeal,
                                    size = Size(necW, size.height),
                                    cornerRadius = cr
                                )
                            }
                            val impW = (size.width - necW).coerceAtLeast(0f)
                            if (impW > 1f) {
                                drawRoundRect(
                                    color = DeficitCoral,
                                    topLeft = Offset(necW, 0f),
                                    size = Size(impW, size.height),
                                    cornerRadius = cr
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FrostedInsetTile(
                            tint = SurplusEmerald,
                            cornerRadius = 12.dp,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Necessity ($necPct%)", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                Text(formatCurrency(totalNec), style = MoneyBodyStyle, color = SurplusEmerald)
                            }
                        }
                        FrostedInsetTile(
                            tint = DeficitCoral,
                            cornerRadius = 12.dp,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Impulse ($impPct%)", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                Text(formatCurrency(totalImp), style = MoneyBodyStyle, color = DeficitCoral)
                            }
                        }
                    }

                    val byAuthor = remember(spends) {
                        spends
                            .filter { it.displayAuthorName.isNotBlank() }
                            .groupBy { it.displayAuthorName }
                            .mapValues { (_, list) -> list.sumOf { it.amount } }
                            .entries
                            .sortedByDescending { it.value }
                    }
                    if (byAuthor.isNotEmpty()) {
                        Text(
                            text = "By partner: " + byAuthor.joinToString(" • ") { (name, amt) ->
                                "$name ${formatCurrency(amt)}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                }
            }

            // Filter Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filterImportance == null,
                    onClick = { haptics.tick(); filterImportance = null },
                    label = { Text("All (${spends.size})") },
                    modifier = Modifier.testTag("spend_history_filter_all")
                )
                FilterChip(
                    selected = filterImportance == SpendImportance.NECESSITY,
                    onClick = { haptics.tick(); filterImportance = SpendImportance.NECESSITY },
                    label = { Text("Necessity") },
                    modifier = Modifier.testTag("spend_history_filter_necessity")
                )
                FilterChip(
                    selected = filterImportance == SpendImportance.IMPULSE,
                    onClick = { haptics.tick(); filterImportance = SpendImportance.IMPULSE },
                    label = { Text("Impulse") },
                    modifier = Modifier.testTag("spend_history_filter_impulse")
                )
            }

            if (groupedByDay.isEmpty()) {
                AuraCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "No spending entries match this filter",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Text(
                            text = "Tap Log above to record what you spent and whether it was a necessity or impulse.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                }
            } else {
                groupedByDay.forEach { (dateKey, dayEntries) ->
                    val dayTotal = dayEntries.sumOf { it.amount }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatReadableDateKey(dateKey, todayKey, yesterdayKey),
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary
                            )
                            Text(
                                text = "−${formatCurrency(dayTotal)}",
                                style = MoneyCaptionStyle,
                                color = InkSecondary
                            )
                        }
                        dayEntries.forEach { spend ->
                            DailySpendRowItem(
                                spend = spend,
                                onClick = {
                                    haptics.click()
                                    onEditSpend(spend)
                                }
                            )
                        }
                        HorizontalDivider(color = CrispDivider.copy(alpha = 0.4f))
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
