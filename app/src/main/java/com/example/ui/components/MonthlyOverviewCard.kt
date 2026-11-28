package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FinanceSummary
import com.example.ui.theme.AuroraCrimson
import com.example.ui.theme.AuroraEmerald
import com.example.ui.theme.AuroraMint
import com.example.ui.theme.AuroraTeal
import com.example.ui.theme.CrispDivider
import com.example.ui.theme.DeficitCoral
import com.example.ui.theme.DeficitCoralContainer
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
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Aggregated Monthly Overview component combining all household paychecks, monthly extra income,
 * paid bills, and remaining bills into a clear current-month net cash-flow summary.
 */
@Composable
fun MonthlyOverviewCard(
    summary: FinanceSummary,
    onNavigateToIncome: () -> Unit,
    onNavigateToBills: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberHapticPerformer()
    var breakdownExpanded by rememberSaveable { mutableStateOf(false) }

    val currentMonthLabel = remember {
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date())
    }

    val isNetPositive = summary.monthlyDiff >= 0.0
    val netAccent = if (isNetPositive) SurplusEmerald else DeficitCoral
    val glowColor = if (isNetPositive) AuroraEmerald else AuroraCrimson
    val badgeBg = if (isNetPositive) SurplusEmeraldContainer else DeficitCoralContainer

    val retainedPercent = if (summary.totalMonthlyInflow > 0.0) {
        ((summary.monthlyDiff / summary.totalMonthlyInflow) * 100.0).roundToInt()
    } else 0

    // Proportion targets for the stacked inflow allocation bar
    val totalScale = maxOf(summary.totalMonthlyInflow, summary.totalMonthlyBills, 1.0)
    val paidRatio by animateFloatAsState(
        targetValue = (summary.billsPaidTotal / totalScale).toFloat().coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650),
        label = "monthly_overview_paid_ratio"
    )
    val toGoRatio by animateFloatAsState(
        targetValue = (summary.billsToGoTotal / totalScale).toFloat().coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650),
        label = "monthly_overview_togo_ratio"
    )
    val netRatio by animateFloatAsState(
        targetValue = if (isNetPositive) {
            (summary.monthlyDiff / totalScale).toFloat().coerceIn(0f, 1f)
        } else 0f,
        animationSpec = tween(durationMillis = 650),
        label = "monthly_overview_net_ratio"
    )

    AuraCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("monthly_overview_card"),
        strong = true,
        cornerRadius = 26.dp,
        accentGlow = glowColor
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            // Header Row: Title + Current Month Pill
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
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = netAccent,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = stringResource(R.string.monthly_overview_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary
                    )
                }

                StatusPill(
                    text = currentMonthLabel,
                    containerColor = PureWhite.copy(alpha = 0.85f),
                    contentColor = InkSecondary
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Net Cash Flow Hero Metric Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.monthly_overview_net_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatCurrency(summary.monthlyDiff, showSign = true),
                        style = MoneyTitleStyle.copy(
                            fontSize = MaterialTheme.typography.headlineMedium.fontSize
                        ),
                        color = netAccent,
                        modifier = Modifier.testTag("monthly_overview_net_amount")
                    )
                }

                StatusPill(
                    text = if (isNetPositive) "$retainedPercent% retained" else "Over budget",
                    containerColor = badgeBg,
                    contentColor = netAccent
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Stacked Cash-Flow Allocation Bar (Paid Bills | Bills To Go | Net Remaining)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
            ) {
                val r = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(
                    color = CrispDivider.copy(alpha = 0.45f),
                    size = size,
                    cornerRadius = r
                )

                val gapPx = 3.dp.toPx()
                var cursorX = 0f

                val paidW = (size.width * paidRatio).coerceAtLeast(0f)
                if (paidW > 1f) {
                    drawRoundRect(
                        color = AuroraTeal,
                        topLeft = Offset(cursorX, 0f),
                        size = Size(paidW.coerceAtMost(size.width - cursorX), size.height),
                        cornerRadius = r
                    )
                    cursorX += paidW + gapPx
                }

                val toGoW = (size.width * toGoRatio).coerceAtLeast(0f)
                if (toGoW > 1f && cursorX < size.width) {
                    drawRoundRect(
                        color = if (isNetPositive) ToGoAmber else AuroraCrimson,
                        topLeft = Offset(cursorX, 0f),
                        size = Size(toGoW.coerceAtMost(size.width - cursorX), size.height),
                        cornerRadius = r
                    )
                    cursorX += toGoW + gapPx
                }

                val netW = (size.width * netRatio).coerceAtLeast(0f)
                if (netW > 1f && cursorX < size.width) {
                    drawRoundRect(
                        color = AuroraMint,
                        topLeft = Offset(cursorX, 0f),
                        size = Size((size.width - cursorX).coerceAtMost(netW), size.height),
                        cornerRadius = r
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Compact Bar Legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                LegendDot(label = "Paid", color = AuroraTeal)
                LegendDot(label = "To Go", color = if (isNetPositive) ToGoAmber else AuroraCrimson)
                LegendDot(
                    label = if (isNetPositive) "Net Surplus" else "Deficit",
                    color = if (isNetPositive) AuroraMint else DeficitCoral
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Side-by-Side Aggregated Paychecks vs Monthly Bills Tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FrostedInsetTile(
                    tint = SurplusEmerald,
                    cornerRadius = 18.dp,
                    onClick = {
                        haptics.click()
                        onNavigateToIncome()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("monthly_overview_inflow_tile")
                ) {
                    Column(
                        modifier = Modifier.padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDownward,
                                contentDescription = null,
                                tint = SurplusEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.monthly_overview_paychecks_in),
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = formatCurrency(summary.totalMonthlyInflow),
                            style = MoneyBodyStyle,
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                append("${summary.payStreams.size} pay ")
                                append(if (summary.payStreams.size == 1) "stream" else "streams")
                                if (summary.extraIncomes.size > 1) {
                                    append(" + ${summary.extraIncomes.size} extra")
                                } else if (summary.monthlyExtra > 0.0) {
                                    val extraDesc = summary.extraIncomes.firstOrNull()?.title
                                        ?: summary.monthlyExtraDescription
                                    if (extraDesc.isNotBlank()) {
                                        append(" + $extraDesc")
                                    } else {
                                        append(" + extra")
                                    }
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SurplusEmerald,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                FrostedInsetTile(
                    tint = if (summary.unpaidCount > 0) ToGoAmber else AuroraTeal,
                    cornerRadius = 18.dp,
                    onClick = {
                        haptics.click()
                        onNavigateToBills()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("monthly_overview_outflow_tile")
                ) {
                    Column(
                        modifier = Modifier.padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = null,
                                tint = if (isNetPositive) ToGoAmber else DeficitCoral,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.monthly_overview_bills_out),
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = formatCurrency(summary.totalMonthlyBills),
                            style = MoneyBodyStyle,
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${summary.paidCount} paid • ${summary.unpaidCount} to go",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Expandable Aggregation Breakdown Toggle (48dp min touch target + Pop & Fade)
            val toggleInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .popFadePress(toggleInteraction, pressedScale = 0.97f, pressedAlpha = 0.78f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        interactionSource = toggleInteraction,
                        indication = ripple(color = netAccent.copy(alpha = 0.12f))
                    ) {
                        haptics.tick()
                        breakdownExpanded = !breakdownExpanded
                    }
                    .padding(horizontal = 6.dp)
                    .testTag("monthly_overview_toggle_breakdown"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (breakdownExpanded) {
                        stringResource(R.string.monthly_overview_hide_breakdown)
                    } else {
                        stringResource(R.string.monthly_overview_show_breakdown)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = netAccent
                )
                Icon(
                    imageVector = if (breakdownExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (breakdownExpanded) "Collapse monthly breakdown" else "Expand monthly breakdown",
                    tint = netAccent,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Itemized Paychecks & Bills Aggregation Breakdown
            AnimatedVisibility(
                visible = breakdownExpanded,
                enter = fadeIn(tween(200)) + expandVertically(tween(250)),
                exit = fadeOut(tween(150)) + shrinkVertically(tween(200))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = CrispDivider.copy(alpha = 0.6f))

                    Text(
                        text = "PAYCHECKS & INFLOWS",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkTertiary
                    )

                    summary.payStreams.forEach { stream ->
                        BreakdownLine(
                            label = "${stream.personName} (${stream.payFrequency.shortLabel})",
                            amount = "+${formatCurrency(stream.monthlyTotal)}",
                            amountColor = SurplusEmerald
                        )
                    }

                    if (summary.extraIncomes.isNotEmpty()) {
                        summary.extraIncomes.forEach { extra ->
                            val label = if (extra.sourceNote.isNotBlank()) {
                                "${extra.title} • ${extra.sourceNote}"
                            } else {
                                "Extra • ${extra.title}"
                            }
                            BreakdownLine(
                                label = label,
                                amount = "+${formatCurrency(extra.amount)}",
                                amountColor = SurplusEmerald
                            )
                        }
                    } else if (summary.monthlyExtra > 0.0) {
                        val extraLabel = if (summary.monthlyExtraDescription.isNotBlank()) {
                            "Extra • ${summary.monthlyExtraDescription}"
                        } else {
                            "Monthly Extra"
                        }
                        BreakdownLine(
                            label = extraLabel,
                            amount = "+${formatCurrency(summary.monthlyExtra)}",
                            amountColor = SurplusEmerald
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    HorizontalDivider(color = CrispDivider.copy(alpha = 0.5f))

                    Text(
                        text = "BILLS AGGREGATE",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkTertiary
                    )

                    BreakdownLine(
                        label = "Paid Bills (${summary.paidCount})",
                        amount = "-${formatCurrency(summary.billsPaidTotal)}",
                        amountColor = InkPrimary
                    )
                    BreakdownLine(
                        label = "Bills To Go (${summary.unpaidCount})",
                        amount = "-${formatCurrency(summary.billsToGoTotal)}",
                        amountColor = if (summary.unpaidCount > 0) ToGoAmber else InkSecondary
                    )

                    HorizontalDivider(color = CrispDivider.copy(alpha = 0.7f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Net Monthly Cash Flow",
                            style = MaterialTheme.typography.titleSmall,
                            color = InkPrimary
                        )
                        Text(
                            text = formatCurrency(summary.monthlyDiff, showSign = true),
                            style = MoneyBodyStyle,
                            color = netAccent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(
    label: String,
    color: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = InkSecondary
        )
    }
}

@Composable
private fun BreakdownLine(
    label: String,
    amount: String,
    amountColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = InkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
        Text(
            text = amount,
            style = MoneyCaptionStyle,
            color = amountColor
        )
    }
}
