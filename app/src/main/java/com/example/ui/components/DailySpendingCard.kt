package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DailySpend
import com.example.data.FinanceSummary
import com.example.data.SpendImportance
import com.example.ui.theme.AuroraCrimson
import com.example.ui.theme.AuroraEmerald
import com.example.ui.theme.AuroraTeal
import com.example.ui.theme.CrispDivider
import com.example.ui.theme.DeficitCoral
import com.example.ui.theme.DeficitCoralContainer
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.MoneyBodyStyle
import com.example.ui.theme.MoneyCaptionStyle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SurplusEmerald
import com.example.ui.theme.SurplusEmeraldContainer
import com.example.ui.theme.ToGoAmber
import com.example.ui.theme.ToGoAmberContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Prominent Home Hub Daily Spending card displaying today's Necessity vs. Impulse purchases
 * and live deduction against today's Daily Safe Spend allowance.
 */
@Composable
fun DailySpendingHubCard(
    summary: FinanceSummary,
    todayDateKey: String,
    dailySafeBudgetPerDay: Double,
    onLogSpend: () -> Unit,
    onEditSpend: (DailySpend) -> Unit,
    onOpenFullLog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberHapticPerformer()
    val todaySpends = remember(summary.dailySpends, todayDateKey) {
        summary.spendsForDate(todayDateKey)
    }
    val todayTotalSpent = remember(todaySpends) { todaySpends.sumOf { it.amount } }
    val todayDeducted = remember(todaySpends) {
        todaySpends.filter { it.deductFromDailySafe }.sumOf { it.amount }
    }
    val todayNecessity = remember(todaySpends) {
        todaySpends.filter { it.resolvedImportance == SpendImportance.NECESSITY }.sumOf { it.amount }
    }
    val todayImpulse = remember(todaySpends) {
        todaySpends.filter { it.resolvedImportance == SpendImportance.IMPULSE }.sumOf { it.amount }
    }

    val safeRemainingToday = dailySafeBudgetPerDay - todayDeducted
    val isOverTodaySafe = safeRemainingToday < -0.004
    val todayShortLabel = remember {
        SimpleDateFormat("MMM d", Locale.getDefault()).format(Date())
    }

    val scaleBase = maxOf(dailySafeBudgetPerDay, todayDeducted, 1.0)
    val deductedNecessity = remember(todaySpends) {
        todaySpends
            .filter { it.deductFromDailySafe && it.resolvedImportance == SpendImportance.NECESSITY }
            .sumOf { it.amount }
    }
    val deductedImpulse = remember(todaySpends) {
        todaySpends
            .filter { it.deductFromDailySafe && it.resolvedImportance == SpendImportance.IMPULSE }
            .sumOf { it.amount }
    }

    val necessityRatio by animateFloatAsState(
        targetValue = (deductedNecessity / scaleBase).toFloat().coerceIn(0f, 1f),
        animationSpec = tween(550),
        label = "daily_spend_necessity_ratio"
    )
    val impulseRatio by animateFloatAsState(
        targetValue = (deductedImpulse / scaleBase).toFloat().coerceIn(0f, 1f),
        animationSpec = tween(550),
        label = "daily_spend_impulse_ratio"
    )

    val glowColor = when {
        isOverTodaySafe -> AuroraCrimson
        todayImpulse > todayNecessity && todayImpulse > 0.004 -> ToGoAmber
        else -> AuroraEmerald
    }

    AuraCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("hub_daily_spending_card"),
        strong = true,
        cornerRadius = 26.dp,
        accentGlow = glowColor
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header: Title + Today badge + Log Spend CTA
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isOverTodaySafe) DeficitCoralContainer else SurplusEmeraldContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ShoppingBag,
                            contentDescription = null,
                            tint = if (isOverTodaySafe) DeficitCoral else SurplusEmerald,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.daily_spend_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary
                            )
                            StatusPill(
                                text = todayShortLabel,
                                containerColor = PureWhite.copy(alpha = 0.85f),
                                contentColor = InkSecondary
                            )
                        }
                        Text(
                            text = if (todaySpends.isEmpty()) {
                                "Log necessity or impulse purchases"
                            } else {
                                "${todaySpends.size} ${if (todaySpends.size == 1) "purchase" else "purchases"} • ${formatCurrency(todayTotalSpent)} today"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                val logInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = {
                        haptics.click()
                        onLogSpend()
                    },
                    interactionSource = logInteraction,
                    shape = RoundedCornerShape(14.dp),
                    color = InkPrimary,
                    modifier = Modifier
                        .popFadePress(logInteraction)
                        .testTag("hub_log_daily_spend_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.daily_spend_log_cta),
                            tint = PureWhite,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = stringResource(R.string.daily_spend_log_cta),
                            style = MaterialTheme.typography.labelMedium,
                            color = PureWhite
                        )
                    }
                }
            }

            // Live Daily Safe Spend Deduction Meter
            FrostedInsetTile(
                tint = if (isOverTodaySafe) DeficitCoral else SurplusEmerald,
                cornerRadius = 16.dp,
                onClick = {
                    haptics.click()
                    onLogSpend()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("daily_spend_safe_meter")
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
                        Column {
                            Text(
                                text = if (isOverTodaySafe) "Over Today's Safe Spend" else "Daily Safe Left Today",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary
                            )
                            Text(
                                text = formatCurrency(safeRemainingToday),
                                style = MoneyBodyStyle.copy(
                                    fontSize = MaterialTheme.typography.titleLarge.fontSize
                                ),
                                color = if (isOverTodaySafe) DeficitCoral else SurplusEmerald,
                                modifier = Modifier.testTag("daily_safe_remaining_today")
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Budget ${formatCurrency(dailySafeBudgetPerDay)}/day",
                                style = MoneyCaptionStyle,
                                color = InkSecondary
                            )
                            Text(
                                text = if (todayDeducted > 0.004) {
                                    "−${formatCurrency(todayDeducted)} deducted"
                                } else {
                                    "$0.00 deducted"
                                },
                                style = MoneyCaptionStyle,
                                color = if (todayDeducted > 0.004) {
                                    if (isOverTodaySafe) DeficitCoral else ToGoAmber
                                } else {
                                    InkTertiary
                                }
                            )
                        }
                    }

                    // Stacked Necessity (Teal/Emerald) + Impulse (Amber/Coral) usage bar
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(9.dp)
                    ) {
                        val cr = CornerRadius(size.height / 2f, size.height / 2f)
                        drawRoundRect(
                            color = CrispDivider.copy(alpha = 0.6f),
                            size = size,
                            cornerRadius = cr
                        )
                        var cursorX = 0f
                        val gapPx = 2.dp.toPx()

                        val necW = (size.width * necessityRatio).coerceAtLeast(0f)
                        if (necW > 1f) {
                            drawRoundRect(
                                color = AuroraTeal,
                                topLeft = Offset(cursorX, 0f),
                                size = Size(necW.coerceAtMost(size.width - cursorX), size.height),
                                cornerRadius = cr
                            )
                            cursorX += necW + gapPx
                        }

                        val impW = (size.width * impulseRatio).coerceAtLeast(0f)
                        if (impW > 1f && cursorX < size.width) {
                            drawRoundRect(
                                color = if (isOverTodaySafe) DeficitCoral else ToGoAmber,
                                topLeft = Offset(cursorX, 0f),
                                size = Size(impW.coerceAtMost(size.width - cursorX), size.height),
                                cornerRadius = cr
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SpendLegendChip(
                            label = "Necessity ${formatCurrency(todayNecessity)}",
                            dotColor = AuroraTeal
                        )
                        SpendLegendChip(
                            label = "Impulse ${formatCurrency(todayImpulse)}",
                            dotColor = if (isOverTodaySafe) DeficitCoral else ToGoAmber
                        )
                    }
                }
            }

            // Today's Purchase List or Clean Empty State
            if (todaySpends.isEmpty()) {
                FrostedInsetTile(
                    tint = PureWhite,
                    cornerRadius = 15.dp,
                    onClick = {
                        haptics.click()
                        onLogSpend()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daily_spend_empty_tile")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.daily_spend_empty_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = InkPrimary
                        )
                        Text(
                            text = stringResource(R.string.daily_spend_empty_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    todaySpends.take(4).forEach { spend ->
                        DailySpendRowItem(
                            spend = spend,
                            onClick = {
                                haptics.click()
                                onEditSpend(spend)
                            }
                        )
                    }
                    if (todaySpends.size > 4) {
                        Text(
                            text = "+${todaySpends.size - 4} more logged today — tap below to view all",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }
            }

            // Footer: View Full Daily Spend Log (past days + Necessity vs Impulse insights)
            HorizontalDivider(color = CrispDivider.copy(alpha = 0.5f))
            val viewLogInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .popFadePress(viewLogInteraction, pressedScale = 0.97f, pressedAlpha = 0.78f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        interactionSource = viewLogInteraction,
                        indication = ripple(color = SurplusEmerald.copy(alpha = 0.12f))
                    ) {
                        haptics.click()
                        onOpenFullLog()
                    }
                    .padding(horizontal = 6.dp)
                    .testTag("hub_view_full_daily_spend_log"),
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
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (summary.dailySpends.isNotEmpty()) {
                            "${stringResource(R.string.daily_spend_view_all)} (${summary.dailySpends.size})"
                        } else {
                            stringResource(R.string.daily_spend_view_all)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = InkPrimary
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Open full daily spending log",
                    tint = InkSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun SpendLegendChip(
    label: String,
    dotColor: androidx.compose.ui.graphics.Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = InkSecondary
        )
    }
}

@Composable
fun DailySpendRowItem(
    spend: DailySpend,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isNecessity = spend.resolvedImportance == SpendImportance.NECESSITY
    val accent = if (isNecessity) SurplusEmerald else DeficitCoral
    val container = if (isNecessity) SurplusEmeraldContainer else DeficitCoralContainer

    FrostedInsetTile(
        tint = PureWhite,
        cornerRadius = 15.dp,
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_spend_item_${spend.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(container),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isNecessity) Icons.Rounded.Verified else Icons.Rounded.Bolt,
                        contentDescription = spend.resolvedImportance.label,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = spend.itemName,
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = spend.resolvedImportance.label,
                            containerColor = container,
                            contentColor = accent
                        )
                        val safeModeLabel = if (spend.deductFromDailySafe) "Deducted" else "Tracked only"
                        val authorSuffix = spend.displayAuthorName.takeIf { it.isNotBlank() }
                        Text(
                            text = if (authorSuffix != null) "$safeModeLabel • $authorSuffix" else safeModeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = InkTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Text(
                text = "−${formatCurrency(spend.amount)}",
                style = MoneyBodyStyle,
                color = accent
            )
        }
    }
}
