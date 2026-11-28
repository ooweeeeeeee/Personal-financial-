package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DebtType
import com.example.data.FinanceSummary
import com.example.data.MonthlyBill
import com.example.ui.components.AuraCard
import com.example.ui.components.AuraPopButton
import com.example.ui.components.AuraPopOutlinedButton
import com.example.ui.components.FrostedInsetTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCurrency
import com.example.ui.components.popFadePress
import com.example.ui.components.rememberHapticPerformer
import com.example.ui.theme.AuroraCrimson
import com.example.ui.theme.AuroraEmerald
import com.example.ui.theme.CrispDivider
import com.example.ui.theme.DeficitCoral
import com.example.ui.theme.HardDebtBlue
import com.example.ui.theme.HardDebtContainer
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.MoneyBodyStyle
import com.example.ui.theme.MoneyCaptionStyle
import com.example.ui.theme.MoneyHeroStyle
import com.example.ui.theme.MoneyTitleStyle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftDebtContainer
import com.example.ui.theme.SoftDebtViolet
import com.example.ui.theme.SurplusEmerald
import com.example.ui.theme.SurplusEmeraldContainer
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DebtScreen(
    summary: FinanceSummary,
    onAddDebtAccount: () -> Unit,
    onLogDebtPayment: (MonthlyBill) -> Unit,
    onQuickUpdateDebt: (MonthlyBill) -> Unit,
    onEditBill: (MonthlyBill) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberHapticPerformer()
    val softRatioTarget = if (summary.totalDebt > 0.0) {
        (summary.softDebtTotal / summary.totalDebt).toFloat().coerceIn(0f, 1f)
    } else 0f
    val softRatio by animateFloatAsState(
        targetValue = softRatioTarget,
        animationSpec = tween(durationMillis = 700),
        label = "soft_debt_ratio"
    )
    val hardRatio = (1f - softRatio).coerceIn(0f, 1f)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "debt_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.debt_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = InkPrimary
                )
                val addDebtInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = {
                        haptics.click()
                        onAddDebtAccount()
                    },
                    interactionSource = addDebtInteraction,
                    shape = RoundedCornerShape(14.dp),
                    color = InkPrimary,
                    modifier = Modifier
                        .popFadePress(addDebtInteraction)
                        .testTag("add_debt_account_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.debt_add_account),
                            tint = PureWhite,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.debt_add_account),
                            style = MaterialTheme.typography.labelMedium,
                            color = PureWhite
                        )
                    }
                }
            }
        }

        // Hero Ring Visualization Card
        item(key = "debt_hero_card") {
            AuraCard(
                modifier = Modifier.fillMaxWidth(),
                strong = true,
                cornerRadius = 28.dp,
                accentGlow = if (summary.totalDebt > 0.0) AuroraCrimson else AuroraEmerald
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.debt_total_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = InkSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = formatCurrency(summary.totalDebt),
                        style = MoneyHeroStyle,
                        color = InkPrimary,
                        modifier = Modifier.testTag("total_debt_amount")
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    Box(
                        modifier = Modifier.size(164.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeWidth = 18.dp.toPx()
                            val inset = strokeWidth / 2f
                            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                            val topLeft = Offset(inset, inset)

                            drawArc(
                                color = CrispDivider.copy(alpha = 0.55f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )

                            if (summary.totalDebt > 0.0) {
                                val gap = if (softRatio > 0.02f && hardRatio > 0.02f) 10f else 0f
                                val hardSweep = (360f * hardRatio - gap).coerceAtLeast(0f)
                                val softSweep = (360f * softRatio - gap).coerceAtLeast(0f)

                                if (hardSweep > 0f) {
                                    drawArc(
                                        color = HardDebtBlue,
                                        startAngle = -90f,
                                        sweepAngle = hardSweep,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                    )
                                }
                                if (softSweep > 0f) {
                                    drawArc(
                                        color = SoftDebtViolet,
                                        startAngle = -90f + hardSweep + gap,
                                        sweepAngle = softSweep,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                    )
                                }
                            }
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${(hardRatio * 100).roundToInt()}%",
                                style = MoneyTitleStyle,
                                color = HardDebtBlue
                            )
                            Text(
                                text = "Hard Debt",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${(softRatio * 100).roundToInt()}% Soft",
                                style = MaterialTheme.typography.labelSmall,
                                color = SoftDebtViolet
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DebtSplitTile(
                            title = stringResource(R.string.debt_soft_label),
                            subtitle = stringResource(R.string.debt_soft_desc),
                            amount = formatCurrency(summary.softDebtTotal),
                            count = summary.softDebtBills.size,
                            accentColor = SoftDebtViolet,
                            modifier = Modifier.weight(1f)
                        )
                        DebtSplitTile(
                            title = stringResource(R.string.debt_hard_label),
                            subtitle = stringResource(R.string.debt_hard_desc),
                            amount = formatCurrency(summary.hardDebtTotal),
                            count = summary.hardDebtBills.size,
                            accentColor = HardDebtBlue,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item(key = "debt_accounts_header") {
            SectionHeader(
                title = "Active Debt Accounts",
                trailing = {
                    Text(
                        text = "${summary.allDebtBills.size} total",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary
                    )
                }
            )
        }

        if (summary.allDebtBills.isEmpty()) {
            item(key = "debt_empty") {
                AuraCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentGlow = AuroraEmerald
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = null,
                            tint = SurplusEmerald,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = stringResource(R.string.debt_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Text(
                            text = stringResource(R.string.debt_empty_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        AuraPopButton(
                            onClick = {
                                haptics.click()
                                onAddDebtAccount()
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = InkPrimary,
                                contentColor = PureWhite
                            ),
                            modifier = Modifier.testTag("empty_add_debt_account_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Add Debt Account",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        } else {
            items(items = summary.allDebtBills, key = { it.id }) { bill ->
                DebtAccountCard(
                    bill = bill,
                    totalDebt = summary.totalDebt,
                    onLogPayment = {
                        haptics.click()
                        onLogDebtPayment(bill)
                    },
                    onQuickUpdate = {
                        haptics.click()
                        onQuickUpdateDebt(bill)
                    },
                    onEdit = {
                        haptics.click()
                        onEditBill(bill)
                    }
                )
            }
        }

        item(key = "debt_bottom_spacer") {
            Spacer(modifier = Modifier.height(84.dp))
        }
    }
}

@Composable
private fun DebtSplitTile(
    title: String,
    subtitle: String,
    amount: String,
    count: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    FrostedInsetTile(
        tint = accentColor,
        cornerRadius = 18.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor
                )
            }
            Text(
                text = amount,
                style = MoneyBodyStyle,
                color = InkPrimary
            )
            Text(
                text = "$count acct • $subtitle",
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
            )
        }
    }
}

@Composable
private fun DebtAccountCard(
    bill: MonthlyBill,
    totalDebt: Double,
    onLogPayment: () -> Unit,
    onQuickUpdate: () -> Unit,
    onEdit: () -> Unit
) {
    val isHard = bill.resolvedDebtType == DebtType.HARD
    val accent = if (isHard) HardDebtBlue else SoftDebtViolet
    val container = if (isHard) HardDebtContainer else SoftDebtContainer
    val sharePct = if (totalDebt > 0.0) ((bill.debtBalance / totalDebt) * 100.0).roundToInt() else 0
    val estimate = bill.payoffEstimate

    AuraCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("debt_account_card_${bill.id}"),
        cornerRadius = 22.dp,
        accentGlow = accent
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onQuickUpdate)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(container),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isHard) Icons.Rounded.DirectionsCar else Icons.Rounded.CreditCard,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = bill.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = if (bill.apr > 0.0) {
                                    "${String.format(Locale.US, "%.2f", bill.apr)}% APR"
                                } else {
                                    bill.resolvedDebtType.label
                                },
                                containerColor = container,
                                contentColor = accent
                            )
                            if (bill.autoUpdateDebt) {
                                StatusPill(
                                    text = "Auto",
                                    containerColor = SurplusEmeraldContainer,
                                    contentColor = SurplusEmerald
                                )
                            } else {
                                Text(
                                    text = "$sharePct%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkTertiary
                                )
                            }
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatCurrency(bill.debtBalance),
                        style = MoneyTitleStyle,
                        color = InkPrimary
                    )
                    if (bill.amount > 0.0) {
                        Text(
                            text = "${formatCurrency(bill.amount)}/mo",
                            style = MoneyCaptionStyle,
                            color = InkSecondary
                        )
                    }
                }
            }

            // APR & Payoff Metrics Strip
            FrostedInsetTile(
                tint = accent,
                cornerRadius = 14.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Payoff Timeline",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary
                        )
                        Text(
                            text = buildString {
                                append(estimate.formattedDuration)
                                if (estimate.estimatedPayoffDateLabel != null && estimate.payoffMonths != null && estimate.payoffMonths > 0) {
                                    append(" • ${estimate.estimatedPayoffDateLabel}")
                                }
                            },
                            style = MoneyCaptionStyle,
                            color = if (estimate.isPaymentTooLow) DeficitCoral else InkPrimary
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
                            style = MoneyCaptionStyle,
                            color = InkPrimary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AuraPopOutlinedButton(
                    onClick = onQuickUpdate,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_update_debt_${bill.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Balance / APR",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkPrimary
                    )
                }
                AuraPopButton(
                    onClick = onLogPayment,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = PureWhite
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("log_debt_payment_${bill.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Payments,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.debt_log_payment),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}
