package com.example.ui.components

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FinanceProfile
import com.example.data.FinanceSummary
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
import com.example.ui.theme.ToGoAmberContainer
import java.util.Locale
import kotlin.math.abs

private fun parseDailyPayNumber(raw: String): Double? =
    raw.trim().replace(",", "").replace("$", "").toDoubleOrNull()

/**
 * Compact, collapsible Home Hub pane for tracking DailyPay paycheck advances and variable transfer fees.
 * Starts collapsed by default so it stays unobtrusive; expands smoothly to show full deduction details
 * and actions. Deducts advances + fees strictly from Expected inflow without touching Bank or Income.
 */
@Composable
fun DailyPayPaneCard(
    summary: FinanceSummary,
    onOpenLogAdvance: () -> Unit,
    onOpenEditSettings: () -> Unit,
    onClearForPayday: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberHapticPerformer()
    val hasActive = summary.hasDailyPayActive
    val accent = if (hasActive) ToGoAmber else AuroraTeal
    val iconBg = if (hasActive) ToGoAmberContainer else SurplusEmeraldContainer
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    val headerInteraction = remember { MutableInteractionSource() }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "dailypay_chevron_rotation"
    )

    AuraCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dailypay_pane_card"),
        cornerRadius = 22.dp,
        accentGlow = accent
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Compact tappable header row — always visible, toggles collapse/expand
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .popFadePress(headerInteraction, pressedScale = 0.98f, pressedAlpha = 0.84f)
                    .clickable(
                        interactionSource = headerInteraction,
                        indication = ripple(color = accent.copy(alpha = 0.14f)),
                        onClick = {
                            haptics.tick()
                            isExpanded = !isExpanded
                        }
                    )
                    .padding(horizontal = 18.dp, vertical = 14.dp)
                    .testTag("dailypay_collapse_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(iconBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.dailypay_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                !isExpanded && hasActive ->
                                    "Net Expected ${formatCurrency(summary.netExpectedInflow)}"
                                !isExpanded ->
                                    "Optional paycheck advance"
                                else ->
                                    "Expected-only paycheck advance"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(
                        text = if (hasActive) {
                            "-${formatCurrency(summary.dailyPayTotalDeduction)}"
                        } else {
                            "Fee ${formatCurrency(summary.dailyPayDefaultFee)}"
                        },
                        containerColor = if (hasActive) ToGoAmberContainer else GlassTintSurface.copy(alpha = 0.90f),
                        contentColor = if (hasActive) ToGoAmber else InkSecondary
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
                            contentDescription = if (isExpanded) "Collapse DailyPay" else "Expand DailyPay",
                            tint = InkSecondary,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer { rotationZ = chevronRotation }
                        )
                    }
                }
            }

            // Smoothly collapsible detail body & actions
            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn(tween(180)) + expandVertically(tween(240)),
                exit = fadeOut(tween(140)) + shrinkVertically(tween(200))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = CrispDivider.copy(alpha = 0.55f))

                    if (hasActive) {
                        // Active Expected Deduction Breakdown (tappable to edit totals/fee directly)
                        FrostedInsetTile(
                            tint = ToGoAmber,
                            cornerRadius = 16.dp,
                            onClick = {
                                haptics.click()
                                onOpenEditSettings()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dailypay_breakdown_tile")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Base Expected",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkSecondary
                                        )
                                        Text(
                                            text = formatCurrency(summary.grossExpectedInflow),
                                            style = MoneyBodyStyle,
                                            color = InkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "DailyPay + Fee",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkSecondary
                                        )
                                        Text(
                                            text = "-${formatCurrency(summary.dailyPayTotalDeduction)}",
                                            style = MoneyBodyStyle,
                                            color = ToGoAmber,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        horizontalAlignment = Alignment.End
                                    ) {
                                        Text(
                                            text = "Net Expected",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkSecondary
                                        )
                                        Text(
                                            text = formatCurrency(summary.netExpectedInflow),
                                            style = MoneyBodyStyle,
                                            color = if (summary.netExpectedInflow >= 0.0) SurplusEmerald else DeficitCoral,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.testTag("dailypay_net_expected_value")
                                        )
                                    }
                                }

                                HorizontalDivider(color = CrispDivider.copy(alpha = 0.55f))

                                val count = summary.dailyPayTransferCount.coerceAtLeast(1L)
                                val transferLabel = if (count == 1L) "1 advance" else "$count advances"
                                Text(
                                    text = "$transferLabel (${formatCurrency(summary.dailyPayAdvanceTotal)}) + ${formatCurrency(summary.dailyPayFeesTotal)} fee • Bank & Income untouched",
                                    style = MoneyCaptionStyle,
                                    color = InkSecondary
                                )
                            }
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.dailypay_empty_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }

                    // Action buttons row with Pop & Fade animations
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AuraPopButton(
                            onClick = {
                                haptics.click()
                                onOpenLogAdvance()
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = InkPrimary,
                                contentColor = PureWhite
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dailypay_log_advance_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.dailypay_log_button),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        if (hasActive) {
                            AuraPopOutlinedButton(
                                onClick = {
                                    haptics.confirm()
                                    onClearForPayday()
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("dailypay_clear_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = null,
                                    tint = SurplusEmerald,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = stringResource(R.string.dailypay_clear_button),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SurplusEmerald
                                )
                            }
                        } else {
                            AuraPopOutlinedButton(
                                onClick = {
                                    haptics.tick()
                                    onOpenEditSettings()
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("dailypay_edit_fee_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = InkSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = stringResource(R.string.dailypay_edit_fee_button),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = InkPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class DailyPaySheetMode {
    ADD_ADVANCE,
    EDIT_TOTALS
}

/**
 * Interactive DailyPay modal sheet for logging paycheck advances with a customizable/variable fee
 * (defaulting to $3.49), editing cumulative totals/default fee, or resetting on payday.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyPayAdvanceSheet(
    profile: FinanceProfile,
    startInEditMode: Boolean,
    onDismiss: () -> Unit,
    onLogAdvance: (advanceAmount: Double, feeAmount: Double, saveAsDefaultFee: Boolean) -> Unit,
    onUpdateTotals: (advanceTotal: Double, feesTotal: Double, transferCount: Long, defaultFee: Double) -> Unit,
    onClearAdvances: () -> Unit
) {
    val haptics = rememberHapticPerformer()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var mode by remember(startInEditMode) {
        mutableStateOf(
            if (startInEditMode) DailyPaySheetMode.EDIT_TOTALS else DailyPaySheetMode.ADD_ADVANCE
        )
    }

    // Add Advance mode state
    var advanceAmountText by remember(profile) { mutableStateOf("") }
    var transferFeeText by remember(profile) {
        mutableStateOf(String.format(Locale.US, "%.2f", profile.dailyPayDefaultFee))
    }
    var saveAsDefaultFee by remember(profile) { mutableStateOf(true) }

    // Edit Total & Fee mode state
    var totalAdvanceText by remember(profile) {
        mutableStateOf(String.format(Locale.US, "%.2f", profile.dailyPayAdvanceTotal))
    }
    var totalFeesText by remember(profile) {
        mutableStateOf(String.format(Locale.US, "%.2f", profile.dailyPayFeesTotal))
    }
    var defaultFeeText by remember(profile) {
        mutableStateOf(String.format(Locale.US, "%.2f", profile.dailyPayDefaultFee))
    }

    var errorText by remember { mutableStateOf<String?>(null) }

    val parsedAddAdvance = (parseDailyPayNumber(advanceAmountText) ?: 0.0).coerceAtLeast(0.0)
    val parsedAddFee = (parseDailyPayNumber(transferFeeText) ?: 0.0).coerceAtLeast(0.0)
    val thisTransferDeduction = if (parsedAddAdvance > 0.004) parsedAddAdvance + parsedAddFee else 0.0

    val parsedEditAdvance = (parseDailyPayNumber(totalAdvanceText) ?: 0.0).coerceAtLeast(0.0)
    val parsedEditFees = (parseDailyPayNumber(totalFeesText) ?: 0.0).coerceAtLeast(0.0)

    val projectedTotalDeduction = when (mode) {
        DailyPaySheetMode.ADD_ADVANCE -> profile.dailyPayTotalDeduction + thisTransferDeduction
        DailyPaySheetMode.EDIT_TOTALS -> parsedEditAdvance + parsedEditFees
    }
    val projectedNetExpected = profile.expectedInflow - projectedTotalDeduction
    val feeChangedFromDefault = abs(parsedAddFee - profile.dailyPayDefaultFee) > 0.004

    val feePresets = remember { listOf(3.49, 2.99, 1.99, 0.0) }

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
                    text = stringResource(R.string.dailypay_sheet_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary
                )
                Text(
                    text = stringResource(R.string.dailypay_sheet_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }

            // Mode switcher chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterChip(
                    selected = mode == DailyPaySheetMode.ADD_ADVANCE,
                    onClick = {
                        haptics.tick()
                        mode = DailyPaySheetMode.ADD_ADVANCE
                        errorText = null
                    },
                    label = { Text(stringResource(R.string.dailypay_mode_add)) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dailypay_chip_add")
                )
                FilterChip(
                    selected = mode == DailyPaySheetMode.EDIT_TOTALS,
                    onClick = {
                        haptics.tick()
                        mode = DailyPaySheetMode.EDIT_TOTALS
                        errorText = null
                    },
                    label = { Text(stringResource(R.string.dailypay_mode_manage)) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dailypay_chip_manage")
                )
            }

            // Live Expected Impact Preview Banner
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (projectedNetExpected >= 0.0) ToGoAmberContainer else DeficitCoralContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Net Expected Paycheck",
                                style = MaterialTheme.typography.labelMedium,
                                color = InkSecondary
                            )
                            Text(
                                text = "Base ${formatCurrency(profile.expectedInflow)} − ${formatCurrency(projectedTotalDeduction)} DailyPay",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                        }
                        Text(
                            text = formatCurrency(projectedNetExpected),
                            style = MoneyTitleStyle,
                            color = if (projectedNetExpected >= 0.0) InkPrimary else DeficitCoral,
                            modifier = Modifier.testTag("dailypay_preview_net_expected")
                        )
                    }
                    Text(
                        text = "Bank (${formatCurrency(profile.bankBalance)}) and Monthly Income are not affected.",
                        style = MoneyCaptionStyle,
                        color = InkTertiary
                    )
                }
            }

            if (mode == DailyPaySheetMode.ADD_ADVANCE) {
                OutlinedTextField(
                    value = advanceAmountText,
                    onValueChange = {
                        if (it != advanceAmountText) haptics.tick()
                        advanceAmountText = it
                        errorText = null
                    },
                    label = { Text("Advance Amount Taken ($)") },
                    placeholder = { Text("e.g. 100.00") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { if (it.isFocused) haptics.tick() }
                        .testTag("input_dailypay_advance_amount")
                )

                OutlinedTextField(
                    value = transferFeeText,
                    onValueChange = {
                        if (it != transferFeeText) haptics.tick()
                        transferFeeText = it
                        errorText = null
                    },
                    label = { Text("DailyPay Fee ($)") },
                    placeholder = { Text("3.49") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { if (it.isFocused) haptics.tick() }
                        .testTag("input_dailypay_fee_amount")
                )

                // Quick variable fee presets (instant vs next-day free)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    feePresets.forEach { preset ->
                        val isSelected = abs(parsedAddFee - preset) < 0.005 && transferFeeText.isNotBlank()
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                haptics.tick()
                                transferFeeText = String.format(Locale.US, "%.2f", preset)
                                errorText = null
                            },
                            label = {
                                Text(
                                    text = if (preset == 0.0) "Free" else "$${String.format(Locale.US, "%.2f", preset)}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (feeChangedFromDefault) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Checkbox(
                            checked = saveAsDefaultFee,
                            onCheckedChange = {
                                haptics.tick()
                                saveAsDefaultFee = it
                            },
                            modifier = Modifier.testTag("checkbox_dailypay_remember_fee")
                        )
                        Text(
                            text = stringResource(R.string.dailypay_remember_fee),
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkPrimary
                        )
                    }
                }
            } else {
                // Edit Total & Default Fee mode
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = totalAdvanceText,
                        onValueChange = {
                            if (it != totalAdvanceText) haptics.tick()
                            totalAdvanceText = it
                            errorText = null
                        },
                        label = { Text("Total Advances ($)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { if (it.isFocused) haptics.tick() }
                            .testTag("input_dailypay_total_advance")
                    )
                    OutlinedTextField(
                        value = totalFeesText,
                        onValueChange = {
                            if (it != totalFeesText) haptics.tick()
                            totalFeesText = it
                            errorText = null
                        },
                        label = { Text("Total Fees ($)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { if (it.isFocused) haptics.tick() }
                            .testTag("input_dailypay_total_fees")
                    )
                }

                OutlinedTextField(
                    value = defaultFeeText,
                    onValueChange = {
                        if (it != defaultFeeText) haptics.tick()
                        defaultFeeText = it
                        errorText = null
                    },
                    label = { Text("Default Transfer Fee ($)") },
                    supportingText = {
                        Text(
                            text = "Pre-filled whenever you log a new DailyPay advance (currently ${formatCurrency(profile.dailyPayDefaultFee)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { if (it.isFocused) haptics.tick() }
                        .testTag("input_dailypay_default_fee")
                )

                if (profile.hasDailyPayActive) {
                    AuraPopOutlinedButton(
                        onClick = {
                            haptics.confirm()
                            onClearAdvances()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sheet_dailypay_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            tint = SurplusEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Payday Reset — Clear Advances to $0.00",
                            style = MaterialTheme.typography.labelLarge,
                            color = SurplusEmerald
                        )
                    }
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
                        if (mode == DailyPaySheetMode.ADD_ADVANCE) {
                            val adv = parseDailyPayNumber(advanceAmountText)
                            val fee = if (transferFeeText.isBlank()) 0.0 else parseDailyPayNumber(transferFeeText)
                            when {
                                adv == null || adv <= 0.0 -> {
                                    haptics.tick()
                                    errorText = "Enter an advance amount greater than $0."
                                }
                                fee == null || fee < 0.0 || fee > 10_000.0 -> {
                                    haptics.tick()
                                    errorText = "Enter a valid fee between $0 and $10,000."
                                }
                                else -> {
                                    haptics.confirm()
                                    onLogAdvance(adv, fee, feeChangedFromDefault && saveAsDefaultFee)
                                }
                            }
                        } else {
                            val totalAdv = if (totalAdvanceText.isBlank()) 0.0 else parseDailyPayNumber(totalAdvanceText)
                            val totalFee = if (totalFeesText.isBlank()) 0.0 else parseDailyPayNumber(totalFeesText)
                            val defFee = if (defaultFeeText.isBlank()) 0.0 else parseDailyPayNumber(defaultFeeText)
                            when {
                                totalAdv == null || totalAdv < 0.0 -> {
                                    haptics.tick()
                                    errorText = "Enter a valid non-negative advance total."
                                }
                                totalFee == null || totalFee < 0.0 -> {
                                    haptics.tick()
                                    errorText = "Enter a valid non-negative fees total."
                                }
                                defFee == null || defFee < 0.0 || defFee > 10_000.0 -> {
                                    haptics.tick()
                                    errorText = "Enter a default fee between $0 and $10,000."
                                }
                                else -> {
                                    haptics.confirm()
                                    val nextCount = if (totalAdv <= 0.004 && totalFee <= 0.004) {
                                        0L
                                    } else {
                                        profile.dailyPayTransferCount.coerceAtLeast(1L)
                                    }
                                    onUpdateTotals(totalAdv, totalFee, nextCount, defFee)
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1.3f)
                        .height(50.dp)
                        .testTag(
                            if (mode == DailyPaySheetMode.ADD_ADVANCE) {
                                "save_dailypay_advance_button"
                            } else {
                                "save_dailypay_totals_button"
                            }
                        ),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = InkPrimary)
                ) {
                    Text(
                        text = if (mode == DailyPaySheetMode.ADD_ADVANCE) {
                            if (thisTransferDeduction > 0.004) {
                                "Deduct -${formatCurrency(thisTransferDeduction)}"
                            } else {
                                "Log Advance"
                            }
                        } else {
                            stringResource(R.string.action_save)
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
