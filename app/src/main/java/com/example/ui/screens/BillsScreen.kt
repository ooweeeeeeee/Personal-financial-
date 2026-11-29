package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FinanceSummary
import com.example.data.MonthlyBill
import com.example.ui.components.AuraCard
import com.example.ui.components.DebtTypeBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCurrency
import com.example.ui.components.formatOrdinalDay
import com.example.ui.components.popFadePress
import com.example.ui.components.rememberHapticPerformer
import com.example.ui.theme.AuroraCrimson
import com.example.ui.theme.AuroraEmerald
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.MoneyBodyStyle
import com.example.ui.theme.MoneyTitleStyle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SubtleSurfaceVariant
import com.example.ui.theme.SurplusEmerald
import com.example.ui.theme.SurplusEmeraldContainer
import com.example.ui.theme.ToGoAmber
import com.example.ui.theme.ToGoAmberContainer
import com.example.ui.viewmodel.BillFilter
import com.example.ui.viewmodel.BillSort

@Composable
fun BillsScreen(
    summary: FinanceSummary,
    activeFilter: BillFilter,
    activeSort: BillSort,
    onSelectFilter: (BillFilter) -> Unit,
    onSelectSort: (BillSort) -> Unit,
    onToggleBillPaid: (MonthlyBill) -> Unit,
    onEditBill: (MonthlyBill) -> Unit,
    onAddBill: () -> Unit,
    onRequestNewMonthReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberHapticPerformer()
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val displayedBills = remember(summary.bills, activeFilter, activeSort) {
        val filtered = when (activeFilter) {
            BillFilter.ALL -> summary.bills
            BillFilter.TO_GO -> summary.bills.filter { !it.paid }
            BillFilter.PAID -> summary.bills.filter { it.paid }
            BillFilter.DEBT -> summary.bills.filter { it.hasDebt }
        }
        when (activeSort) {
            BillSort.SHEET_ORDER -> filtered.sortedBy { it.sortOrder }
            BillSort.DUE_DAY -> filtered.sortedWith(
                compareBy<MonthlyBill> { if (it.dueDay == 0L) 99L else it.dueDay }
                    .thenBy { it.name }
            )
            BillSort.AMOUNT_DESC -> filtered.sortedByDescending { it.amount }
            BillSort.NAME_ASC -> filtered.sortedBy { it.name.lowercase() }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header with New Month Reset & Add Bill
        item(key = "bills_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.bills_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = InkPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val resetInteraction = remember { MutableInteractionSource() }
                    val addInteraction = remember { MutableInteractionSource() }

                    Surface(
                        onClick = {
                            haptics.click()
                            onRequestNewMonthReset()
                        },
                        interactionSource = resetInteraction,
                        shape = RoundedCornerShape(14.dp),
                        color = PureWhite.copy(alpha = 0.72f),
                        modifier = Modifier
                            .popFadePress(resetInteraction)
                            .testTag("reset_month_bills_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = stringResource(R.string.bills_reset_month),
                                tint = InkSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.bills_reset_month),
                                style = MaterialTheme.typography.labelMedium,
                                color = InkPrimary
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            haptics.click()
                            onAddBill()
                        },
                        interactionSource = addInteraction,
                        shape = RoundedCornerShape(14.dp),
                        color = InkPrimary,
                        modifier = Modifier
                            .popFadePress(addInteraction)
                            .testTag("add_bill_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.bills_add),
                                tint = PureWhite,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Add",
                                style = MaterialTheme.typography.labelMedium,
                                color = PureWhite
                            )
                        }
                    }
                }
            }
        }

        // Totals Summary Card (To Go | Monthly Total)
        item(key = "bills_summary_card") {
            AuraCard(
                modifier = Modifier.fillMaxWidth(),
                strong = true,
                accentGlow = if (summary.currentCalcLeft >= 0.0) AuroraEmerald else AuroraCrimson
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TOTAL (TO GO)",
                            style = MaterialTheme.typography.labelSmall,
                            color = ToGoAmber
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formatCurrency(summary.billsToGoTotal),
                            style = MoneyTitleStyle,
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${summary.unpaidCount} unpaid",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkTertiary
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = "TOTAL (MONTHLY)",
                            style = MaterialTheme.typography.labelSmall,
                            color = SurplusEmerald
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formatCurrency(summary.totalMonthlyBills),
                            style = MoneyTitleStyle,
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${formatCurrency(summary.billsPaidTotal)} paid",
                            style = MaterialTheme.typography.bodySmall,
                            color = SurplusEmerald
                        )
                    }
                }
            }
        }

        // Filter Chips + Sort Dropdown
        item(key = "bills_filters") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BillFilter.entries.forEach { filter ->
                        val selected = filter == activeFilter
                        FilterChip(
                            selected = selected,
                            onClick = {
                                haptics.tick()
                                onSelectFilter(filter)
                            },
                            label = {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = PureWhite.copy(alpha = 0.78f),
                                labelColor = InkSecondary,
                                selectedContainerColor = InkPrimary,
                                selectedLabelColor = PureWhite
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = PureWhite.copy(alpha = 0.9f),
                                selectedBorderColor = InkPrimary
                            ),
                            modifier = Modifier.testTag("bill_filter_${filter.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Box {
                    IconButton(
                        onClick = {
                            haptics.tick()
                            sortMenuExpanded = true
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(PureWhite.copy(alpha = 0.80f))
                            .testTag("bill_sort_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapVert,
                            contentDescription = "Sort bills",
                            tint = InkPrimary
                        )
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false }
                    ) {
                        BillSort.entries.forEach { sort ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = sort.label,
                                        color = if (sort == activeSort) SurplusEmerald else InkPrimary
                                    )
                                },
                                onClick = {
                                    haptics.tick()
                                    onSelectSort(sort)
                                    sortMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // Empty State or Bill Rows
        if (displayedBills.isEmpty()) {
            item(key = "bills_empty") {
                AuraCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ReceiptLong,
                            contentDescription = null,
                            tint = InkTertiary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "No matching bills",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Text(
                            text = "Try switching filters or add a new recurring bill.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                }
            }
        } else {
            items(items = displayedBills, key = { it.id }) { bill ->
                BillRowCard(
                    bill = bill,
                    onTogglePaid = {
                        haptics.confirm()
                        onToggleBillPaid(bill)
                    },
                    onEdit = {
                        haptics.click()
                        onEditBill(bill)
                    }
                )
            }
        }

        item(key = "bills_bottom_spacer") {
            Spacer(modifier = Modifier.height(84.dp))
        }
    }
}

@Composable
private fun BillRowCard(
    bill: MonthlyBill,
    onTogglePaid: () -> Unit,
    onEdit: () -> Unit
) {
    AuraCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bill_card_${bill.id}"),
        strong = !bill.paid,
        cornerRadius = 20.dp,
        accentGlow = if (bill.paid) AuroraEmerald else ToGoAmber
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onEdit)
                .padding(start = 6.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onTogglePaid,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("toggle_bill_paid_${bill.id}")
            ) {
                Icon(
                    imageVector = if (bill.paid) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (bill.paid) "Mark ${bill.name} unpaid" else "Mark ${bill.name} paid",
                    tint = if (bill.paid) SurplusEmerald else ToGoAmber,
                    modifier = Modifier.size(26.dp)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = bill.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (bill.paid) InkSecondary else InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        text = if (bill.dueDay > 0L) "Due ${formatOrdinalDay(bill.dueDay)}" else stringResource(R.string.bills_due_flexible),
                        containerColor = SubtleSurfaceVariant,
                        contentColor = InkSecondary
                    )
                    if (bill.debtBalance > 0.004) {
                        DebtTypeBadge(
                            debtType = bill.resolvedDebtType,
                            balance = bill.debtBalance
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (bill.amount > 0.004) formatCurrency(bill.amount) else "—",
                    style = MoneyBodyStyle,
                    color = if (bill.paid) InkSecondary else InkPrimary
                )
                Spacer(modifier = Modifier.height(3.dp))
                val paidPillLabel = if (bill.paid) {
                    if (bill.updatedByName.isNotBlank()) {
                        "${stringResource(R.string.bills_paid_badge)} • ${bill.updatedByName}"
                    } else {
                        stringResource(R.string.bills_paid_badge)
                    }
                } else {
                    stringResource(R.string.bills_togo_badge)
                }
                StatusPill(
                    text = paidPillLabel,
                    containerColor = if (bill.paid) SurplusEmeraldContainer else ToGoAmberContainer,
                    contentColor = if (bill.paid) SurplusEmerald else ToGoAmber
                )
            }
        }
    }
}
