package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FinanceSummary
import com.example.data.MonthlySnapshot
import com.example.data.WipeMonthOptions
import com.example.ui.components.AuraCard
import com.example.ui.components.AuraPopButton
import com.example.ui.components.AuraPopOutlinedButton
import com.example.ui.components.FrostedInsetTile
import com.example.ui.components.StatusPill
import com.example.ui.components.capitalizeEveryWord
import com.example.ui.components.formatCurrency
import com.example.ui.components.popFadePress
import com.example.ui.components.rememberHapticPerformer
import com.example.ui.theme.AuroraCrimson
import com.example.ui.theme.AuroraEmerald
import com.example.ui.theme.CrispDivider
import com.example.ui.theme.DeficitCoral
import com.example.ui.theme.DeficitCoralContainer
import com.example.ui.theme.GlassTintSurface
import com.example.ui.theme.HardDebtBlue
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.MoneyBodyStyle
import com.example.ui.theme.MoneyCaptionStyle
import com.example.ui.theme.MoneyTitleStyle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftDebtViolet
import com.example.ui.theme.SurplusEmerald
import com.example.ui.theme.SurplusEmeraldContainer
import com.example.ui.theme.ToGoAmber
import com.example.ui.theme.ToGoAmberContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * New Month Wipe & Snapshot Archive modal sheet.
 * Captures a complete monthly financial snapshot into the History Log before resetting selected items
 * for the fresh billing month.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WipeNewMonthSheet(
    summary: FinanceSummary,
    onDismiss: () -> Unit,
    onConfirmWipe: (WipeMonthOptions) -> Unit
) {
    val haptics = rememberHapticPerformer()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val defaultMonthLabel = remember {
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date())
    }

    var monthLabelText by remember { mutableStateOf(defaultMonthLabel) }
    var noteText by remember { mutableStateOf("") }
    var saveSnapshot by remember { mutableStateOf(true) }
    var resetBillsUnpaid by remember { mutableStateOf(true) }
    var clearDailyPay by remember { mutableStateOf(true) }
    var resetExpectedAndExtra by remember { mutableStateOf(true) }
    var resetBankBalance by remember { mutableStateOf(false) }
    var clearExtraIncomes by remember { mutableStateOf(false) }
    var clearDailySpends by remember { mutableStateOf(true) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val isPositiveLeft = summary.currentCalcLeft >= 0.0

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
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = stringResource(R.string.wipe_month_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary
                )
                Text(
                    text = stringResource(R.string.wipe_month_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }

            // Live Snapshot Preview Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (isPositiveLeft) SurplusEmeraldContainer else DeficitCoralContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Snapshot Preview",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary
                            )
                            Text(
                                text = monthLabelText.ifBlank { defaultMonthLabel },
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Left For Month",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary
                            )
                            Text(
                                text = formatCurrency(summary.currentCalcLeft),
                                style = MoneyTitleStyle,
                                color = if (isPositiveLeft) SurplusEmerald else DeficitCoral
                            )
                        }
                    }

                    HorizontalDivider(color = CrispDivider.copy(alpha = 0.55f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        PreviewMiniStat("Income + Extra", formatCurrency(summary.totalMonthlyInflow))
                        PreviewMiniStat("Bills Paid", "${summary.paidCount}/${summary.totalBillCount}")
                        PreviewMiniStat("Total Debt", formatCurrency(summary.totalDebt))
                        PreviewMiniStat("Savings", formatCurrency(summary.totalSavingsCurrent))
                    }
                }
            }

            OutlinedTextField(
                value = monthLabelText,
                onValueChange = { raw ->
                    if (raw.length <= 40) {
                        val cap = capitalizeEveryWord(raw)
                        if (cap != monthLabelText) haptics.tick()
                        monthLabelText = cap
                    }
                    errorText = null
                },
                label = { Text("Snapshot Month Label") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    keyboardType = KeyboardType.Text
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) haptics.tick() }
                    .testTag("input_wipe_month_label")
            )

            OutlinedTextField(
                value = noteText,
                onValueChange = { raw ->
                    if (raw.length <= 200) {
                        val cap = capitalizeEveryWord(raw)
                        if (cap != noteText) haptics.tick()
                        noteText = cap
                    }
                },
                label = { Text("Month Note (Optional)") },
                placeholder = { Text("e.g. Paid Car Insurance, Saved Extra For Trip") },
                maxLines = 2,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    keyboardType = KeyboardType.Text
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) haptics.tick() }
                    .testTag("input_wipe_month_note")
            )

            // Wipe checklist
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "WHAT TO ARCHIVE & WIPE",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkTertiary
                )
                WipeCheckRow(
                    checked = saveSnapshot,
                    onCheckedChange = { haptics.tick(); saveSnapshot = it },
                    title = "Save snapshot to Monthly History Log",
                    subtitle = "Keeps a permanent record you can revisit anytime",
                    testTag = "check_wipe_save_snapshot"
                )
                WipeCheckRow(
                    checked = resetBillsUnpaid,
                    onCheckedChange = { haptics.tick(); resetBillsUnpaid = it },
                    title = "Mark all bills To Go (${summary.paidCount} paid)",
                    subtitle = "Keeps bill amounts, due days & debt balances intact",
                    testTag = "check_wipe_bills"
                )
                WipeCheckRow(
                    checked = clearDailyPay,
                    onCheckedChange = { haptics.tick(); clearDailyPay = it },
                    title = "Reset DailyPay advances to $0.00",
                    subtitle = "Keeps your default fee (${formatCurrency(summary.dailyPayDefaultFee)}) saved",
                    testTag = "check_wipe_dailypay"
                )
                WipeCheckRow(
                    checked = resetExpectedAndExtra,
                    onCheckedChange = { haptics.tick(); resetExpectedAndExtra = it },
                    title = "Wipe Expected & Current Calc Extra to $0.00",
                    subtitle = "Starts next month's live calculator fresh",
                    testTag = "check_wipe_expected_extra"
                )
                WipeCheckRow(
                    checked = resetBankBalance,
                    onCheckedChange = { haptics.tick(); resetBankBalance = it },
                    title = "Also wipe Checking / Bank to $0.00",
                    subtitle = "Leave unchecked if you want to keep your live bank balance",
                    testTag = "check_wipe_bank"
                )
                WipeCheckRow(
                    checked = clearExtraIncomes,
                    onCheckedChange = { haptics.tick(); clearExtraIncomes = it },
                    title = "Clear Monthly Extra Income list (${summary.extraIncomes.size})",
                    subtitle = "Use if your extra income items were one-time for this month",
                    testTag = "check_wipe_extra_list"
                )
                WipeCheckRow(
                    checked = clearDailySpends,
                    onCheckedChange = { haptics.tick(); clearDailySpends = it },
                    title = "Clear Daily Spending log (${summary.dailySpends.size})",
                    subtitle = "Starts next month's impulse & necessity spending log fresh",
                    testTag = "check_wipe_daily_spends"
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
                        .weight(0.9f)
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                AuraPopButton(
                    onClick = {
                        val cleanLabel = capitalizeEveryWord(monthLabelText.trim())
                        if (saveSnapshot && cleanLabel.isEmpty()) {
                            haptics.tick()
                            errorText = "Please enter a month label for the snapshot."
                        } else if (
                            !saveSnapshot && !resetBillsUnpaid && !clearDailyPay &&
                            !resetExpectedAndExtra && !resetBankBalance &&
                            !clearExtraIncomes && !clearDailySpends
                        ) {
                            haptics.tick()
                            errorText = "Select at least one option to archive or wipe."
                        } else {
                            haptics.confirm()
                            onConfirmWipe(
                                WipeMonthOptions(
                                    monthLabel = cleanLabel.ifBlank { defaultMonthLabel },
                                    note = capitalizeEveryWord(noteText.trim()),
                                    saveSnapshot = saveSnapshot,
                                    resetBillsUnpaid = resetBillsUnpaid,
                                    clearDailyPay = clearDailyPay,
                                    resetExpectedAndExtra = resetExpectedAndExtra,
                                    resetBankBalance = resetBankBalance,
                                    clearExtraIncomes = clearExtraIncomes,
                                    clearDailySpends = clearDailySpends
                                )
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .height(50.dp)
                        .testTag("confirm_wipe_month_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = InkPrimary)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (saveSnapshot) {
                            stringResource(R.string.wipe_month_cta)
                        } else {
                            stringResource(R.string.wipe_month_only_cta)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun PreviewMiniStat(label: String, value: String) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = InkTertiary)
        Text(
            text = value,
            style = MoneyCaptionStyle,
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WipeCheckRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    title: String,
    subtitle: String,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = InkPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
        }
    }
}

/**
 * Scrollable Monthly History Log modal sheet listing all archived monthly snapshots.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlyHistorySheet(
    snapshots: List<MonthlySnapshot>,
    onDismiss: () -> Unit,
    onOpenWipeMonth: () -> Unit,
    onDeleteSnapshot: (MonthlySnapshot) -> Unit
) {
    val haptics = rememberHapticPerformer()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GlassTintSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .heightIn(max = 640.dp)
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
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = SurplusEmerald,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = stringResource(R.string.history_log_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = InkPrimary
                    )
                }
                StatusPill(
                    text = "${snapshots.size} saved",
                    containerColor = SurplusEmeraldContainer,
                    contentColor = SurplusEmerald
                )
            }

            if (snapshots.isEmpty()) {
                AuraCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentGlow = AuroraEmerald
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = InkTertiary,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = stringResource(R.string.history_log_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Text(
                            text = stringResource(R.string.history_log_empty_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        AuraPopButton(
                            onClick = {
                                haptics.click()
                                onOpenWipeMonth()
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = InkPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Create First Snapshot & Wipe")
                        }
                    }
                }
            } else {
                snapshots.forEachIndexed { idx, snap ->
                    SnapshotLogCard(
                        snapshot = snap,
                        initiallyExpanded = idx == 0,
                        onDelete = {
                            haptics.confirm()
                            onDeleteSnapshot(snap)
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SnapshotLogCard(
    snapshot: MonthlySnapshot,
    initiallyExpanded: Boolean,
    onDelete: () -> Unit
) {
    val haptics = rememberHapticPerformer()
    var expanded by remember(snapshot.id) { mutableStateOf(initiallyExpanded) }
    val interaction = remember { MutableInteractionSource() }
    val chevronRot by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(220),
        label = "snap_chevron"
    )
    val isPositive = snapshot.leftForMonth >= 0.0
    val accent = if (isPositive) SurplusEmerald else DeficitCoral
    val savedDateStr = remember(snapshot.createdAt) {
        snapshot.createdAt?.toDate()?.let {
            SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(it)
        } ?: snapshot.cycleKey
    }

    AuraCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("snapshot_log_card_${snapshot.id}"),
        cornerRadius = 20.dp,
        accentGlow = if (isPositive) AuroraEmerald else AuroraCrimson
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .popFadePress(interaction, pressedScale = 0.98f, pressedAlpha = 0.86f)
                    .clickable(
                        interactionSource = interaction,
                        indication = ripple(color = accent.copy(alpha = 0.14f))
                    ) {
                        haptics.tick()
                        expanded = !expanded
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = snapshot.monthLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary
                    )
                    Text(
                        text = "Archived $savedDateStr • ${snapshot.paidBillCount}/${snapshot.totalBillCount} bills paid",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(
                        text = formatCurrency(snapshot.leftForMonth, showSign = true),
                        containerColor = if (isPositive) SurplusEmeraldContainer else DeficitCoralContainer,
                        contentColor = accent
                    )
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(InkPrimary.copy(alpha = 0.06f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = if (expanded) "Collapse snapshot" else "Expand snapshot",
                            tint = InkSecondary,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer { rotationZ = chevronRot }
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(180)) + expandVertically(tween(240)),
                exit = fadeOut(tween(140)) + shrinkVertically(tween(200))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = CrispDivider.copy(alpha = 0.6f))

                    if (snapshot.note.isNotBlank()) {
                        FrostedInsetTile(
                            tint = SoftDebtViolet,
                            cornerRadius = 12.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = snapshot.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = InkPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SnapshotMetricBox("Bank", formatCurrency(snapshot.bankBalance), SurplusEmerald, Modifier.weight(1f))
                        SnapshotMetricBox("Income + Extra", formatCurrency(snapshot.combinedIncome + snapshot.extraIncomeTotal), InkPrimary, Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SnapshotMetricBox("Bills Paid", formatCurrency(snapshot.billsPaidTotal), SurplusEmerald, Modifier.weight(1f))
                        SnapshotMetricBox("Bills Left", formatCurrency(snapshot.billsToGoTotal), if (snapshot.billsToGoTotal > 0.0) ToGoAmber else InkSecondary, Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SnapshotMetricBox("Total Debt", formatCurrency(snapshot.totalDebt), HardDebtBlue, Modifier.weight(1f))
                        SnapshotMetricBox("Total Savings", formatCurrency(snapshot.totalSavings), SoftDebtViolet, Modifier.weight(1f))
                    }

                    if (snapshot.dailyPayDeduction > 0.004) {
                        StatusPill(
                            text = "DailyPay deducted: -${formatCurrency(snapshot.dailyPayDeduction)}",
                            containerColor = ToGoAmberContainer,
                            contentColor = ToGoAmber
                        )
                    }

                    if (snapshot.extraIncomeSummary.isNotBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "EXTRA INCOME SOURCES",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkTertiary
                            )
                            Text(
                                text = snapshot.extraIncomeSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                        }
                    }

                    if (snapshot.billsSummary.isNotBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "BILLS RECAP",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkTertiary
                            )
                            Text(
                                text = snapshot.billsSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                        }
                    }

                    AuraPopOutlinedButton(
                        onClick = onDelete,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DeficitCoral),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("delete_snapshot_${snapshot.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Remove Snapshot",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SnapshotMetricBox(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    FrostedInsetTile(
        tint = PureWhite,
        cornerRadius = 12.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = InkTertiary)
            Text(
                text = value,
                style = MoneyBodyStyle,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
