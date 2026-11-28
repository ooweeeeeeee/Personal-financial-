package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FinanceSummary
import com.example.data.SavingsCategory
import com.example.data.SavingsGoal
import com.example.ui.components.AuraCard
import com.example.ui.components.AuraPopButton
import com.example.ui.components.AuraPopOutlinedButton
import com.example.ui.components.FrostedInsetTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCurrency
import com.example.ui.components.popFadePress
import com.example.ui.components.rememberHapticPerformer
import com.example.ui.theme.AuraBlue
import com.example.ui.theme.AuraCyan
import com.example.ui.theme.AuraPeriwinkleContainer
import com.example.ui.theme.AuroraEmerald
import com.example.ui.theme.AuroraMint
import com.example.ui.theme.AuroraTeal
import com.example.ui.theme.CrispDivider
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
import com.example.ui.theme.ToGoAmber
import com.example.ui.theme.ToGoAmberContainer
import kotlin.math.roundToInt

data class SavingsQuickTemplate(
    val name: String,
    val category: SavingsCategory,
    val note: String,
    val suggestedTarget: Double
)

private val QUICK_SAVINGS_TEMPLATES = listOf(
    SavingsQuickTemplate("Vehicle Maintenance", SavingsCategory.VEHICLE, "Oil changes, tires & repairs", 800.0),
    SavingsQuickTemplate("Hobby Fund", SavingsCategory.HOBBY, "Gear, supplies & weekend projects", 400.0),
    SavingsQuickTemplate("Getaway Trip", SavingsCategory.TRIP, "Flights, lodging & fun money", 1500.0),
    SavingsQuickTemplate("Life Want", SavingsCategory.LIFE_WANT, "Treat-yourself upgrade fund", 500.0)
)

@Composable
fun SavingsScreen(
    summary: FinanceSummary,
    onAddGoal: (SavingsQuickTemplate?) -> Unit,
    onEditGoal: (SavingsGoal) -> Unit,
    onAdjustGoalBalance: (SavingsGoal) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberHapticPerformer()
    var selectedCategoryName by rememberSaveable { mutableStateOf<String?>(null) }

    val filteredGoals = remember(summary.savingsGoals, selectedCategoryName) {
        if (selectedCategoryName == null) {
            summary.savingsGoals
        } else {
            summary.savingsGoals.filter { it.category == selectedCategoryName }
        }
    }

    val overallTarget = summary.totalSavingsTarget
    val overallProgressTarget = if (overallTarget > 0.004) {
        (summary.savingsGoals.filter { it.hasTarget }.sumOf { it.currentAmount.coerceAtMost(it.targetAmount) } / overallTarget)
            .toFloat()
            .coerceIn(0f, 1f)
    } else 0f

    val overallProgress by animateFloatAsState(
        targetValue = overallProgressTarget,
        animationSpec = tween(durationMillis = 650),
        label = "savings_overall_progress"
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header Row
        item(key = "savings_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.savings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = InkPrimary
                )
                val addInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = {
                        haptics.click()
                        onAddGoal(null)
                    },
                    interactionSource = addInteraction,
                    shape = RoundedCornerShape(14.dp),
                    color = InkPrimary,
                    modifier = Modifier
                        .popFadePress(addInteraction)
                        .testTag("add_savings_goal_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.savings_add_goal),
                            tint = PureWhite,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.savings_add_goal),
                            style = MaterialTheme.typography.labelMedium,
                            color = PureWhite
                        )
                    }
                }
            }
        }

        // Hero Savings Overview Card
        item(key = "savings_hero_card") {
            AuraCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("savings_hero_card"),
                strong = true,
                cornerRadius = 28.dp,
                accentGlow = AuroraEmerald
            ) {
                Column(modifier = Modifier.padding(22.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.savings_total_label),
                            style = MaterialTheme.typography.titleMedium,
                            color = InkSecondary
                        )
                        StatusPill(
                            text = if (summary.savingsGoals.isEmpty()) {
                                "0 buckets"
                            } else {
                                "${summary.savingsGoals.size} ${if (summary.savingsGoals.size == 1) "goal" else "goals"}"
                            },
                            containerColor = SurplusEmeraldContainer,
                            contentColor = SurplusEmerald
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = formatCurrency(summary.totalSavingsCurrent),
                        style = MoneyHeroStyle,
                        color = InkPrimary,
                        modifier = Modifier.testTag("savings_total_amount")
                    )

                    if (overallTarget > 0.004) {
                        Spacer(modifier = Modifier.height(6.dp))
                        val pct = (overallProgressTarget * 100f).roundToInt()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Goal target ${formatCurrency(overallTarget)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                            Text(
                                text = "$pct% funded",
                                style = MaterialTheme.typography.labelMedium,
                                color = SurplusEmerald
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                        ) {
                            val cr = CornerRadius(size.height / 2f, size.height / 2f)
                            drawRoundRect(
                                color = CrispDivider.copy(alpha = 0.65f),
                                size = size,
                                cornerRadius = cr
                            )
                            val w = (size.width * overallProgress).coerceAtLeast(if (overallProgress > 0f) size.height else 0f)
                            if (w > 0f) {
                                drawRoundRect(
                                    brush = Brush.horizontalGradient(listOf(AuroraEmerald, AuroraTeal, AuroraMint)),
                                    size = Size(w, size.height),
                                    cornerRadius = cr
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FrostedInsetTile(
                            tint = SurplusEmerald,
                            cornerRadius = 16.dp,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Monthly Plan",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSecondary
                                )
                                Text(
                                    text = if (summary.totalSavingsMonthlyPlan > 0.0) {
                                        "${formatCurrency(summary.totalSavingsMonthlyPlan)}/mo"
                                    } else {
                                        "Flexible"
                                    },
                                    style = MoneyBodyStyle,
                                    color = InkPrimary
                                )
                            }
                        }
                        FrostedInsetTile(
                            tint = AuroraTeal,
                            cornerRadius = 16.dp,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Goals Reached",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSecondary
                                )
                                Text(
                                    text = "${summary.completedSavingsGoalsCount} of ${summary.savingsGoals.count { it.hasTarget }}",
                                    style = MoneyBodyStyle,
                                    color = SurplusEmerald
                                )
                            }
                        }
                    }
                }
            }
        }

        // Category Filter Chips
        if (summary.savingsGoals.isNotEmpty()) {
            item(key = "savings_category_filters") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedCategoryName == null,
                        onClick = {
                            haptics.tick()
                            selectedCategoryName = null
                        },
                        label = { Text("All (${summary.savingsGoals.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = PureWhite.copy(alpha = 0.72f),
                            labelColor = InkSecondary,
                            selectedContainerColor = InkPrimary,
                            selectedLabelColor = PureWhite
                        ),
                        modifier = Modifier.testTag("savings_filter_all")
                    )
                    SavingsCategory.entries.forEach { cat ->
                        val count = summary.savingsGoals.count { it.resolvedCategory == cat }
                        if (count > 0) {
                            val selected = selectedCategoryName == cat.name
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    haptics.tick()
                                    selectedCategoryName = if (selected) null else cat.name
                                },
                                label = { Text("${cat.label} ($count)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = PureWhite.copy(alpha = 0.72f),
                                    labelColor = InkSecondary,
                                    selectedContainerColor = categoryStyle(cat).accent,
                                    selectedLabelColor = PureWhite
                                ),
                                modifier = Modifier.testTag("savings_filter_${cat.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        // Quick-Start Templates or Goals List
        if (summary.savingsGoals.isEmpty()) {
            item(key = "savings_empty_card") {
                AuraCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentGlow = AuroraTeal
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(SurplusEmeraldContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Savings,
                                contentDescription = null,
                                tint = SurplusEmerald,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.savings_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Text(
                            text = stringResource(R.string.savings_empty_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "QUICK IDEAS — TAP TO START",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkTertiary
                        )

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QUICK_SAVINGS_TEMPLATES.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    pair.forEach { tpl ->
                                        val style = categoryStyle(tpl.category)
                                        FrostedInsetTile(
                                            tint = style.accent,
                                            cornerRadius = 15.dp,
                                            onClick = {
                                                haptics.click()
                                                onAddGoal(tpl)
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("savings_template_${tpl.category.name.lowercase()}")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = style.icon,
                                                    contentDescription = null,
                                                    tint = style.accent,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = tpl.name,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = InkPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = formatCurrency(tpl.suggestedTarget),
                                                        style = MoneyCaptionStyle,
                                                        color = style.accent
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            item(key = "savings_list_header") {
                SectionHeader(
                    title = "Your Savings Buckets",
                    trailing = {
                        Text(
                            text = "${filteredGoals.size} shown",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkSecondary
                        )
                    }
                )
            }

            items(items = filteredGoals, key = { it.id }) { goal ->
                SavingsGoalCard(
                    goal = goal,
                    onAdjustBalance = {
                        haptics.click()
                        onAdjustGoalBalance(goal)
                    },
                    onEdit = {
                        haptics.click()
                        onEditGoal(goal)
                    }
                )
            }
        }

        item(key = "savings_bottom_spacer") {
            Spacer(modifier = Modifier.height(84.dp))
        }
    }
}

@Composable
private fun SavingsGoalCard(
    goal: SavingsGoal,
    onAdjustBalance: () -> Unit,
    onEdit: () -> Unit
) {
    val style = categoryStyle(goal.resolvedCategory)
    val animatedProgress by animateFloatAsState(
        targetValue = goal.progressFraction,
        animationSpec = tween(durationMillis = 600),
        label = "goal_progress_${goal.id}"
    )

    AuraCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("savings_goal_card_${goal.id}"),
        cornerRadius = 22.dp,
        accentGlow = if (goal.goalReached) AuroraEmerald else style.accent
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onAdjustBalance)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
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
                            .background(style.container),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = style.icon,
                            contentDescription = null,
                            tint = style.accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text(
                            text = goal.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = goal.resolvedCategory.label,
                                containerColor = style.container,
                                contentColor = style.accent
                            )
                            if (goal.goalReached) {
                                StatusPill(
                                    text = "Reached",
                                    containerColor = SurplusEmeraldContainer,
                                    contentColor = SurplusEmerald
                                )
                            } else if (!goal.hasTarget) {
                                StatusPill(
                                    text = "Sinking Fund",
                                    containerColor = AuraPeriwinkleContainer,
                                    contentColor = InkSecondary
                                )
                            }
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatCurrency(goal.currentAmount),
                        style = MoneyTitleStyle,
                        color = if (goal.goalReached) SurplusEmerald else InkPrimary
                    )
                    if (goal.hasTarget) {
                        Text(
                            text = "of ${formatCurrency(goal.targetAmount)}",
                            style = MoneyCaptionStyle,
                            color = InkSecondary
                        )
                    }
                }
            }

            if (goal.note.isNotBlank()) {
                Text(
                    text = goal.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (goal.hasTarget) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(9.dp)
                    ) {
                        val cr = CornerRadius(size.height / 2f, size.height / 2f)
                        drawRoundRect(
                            color = CrispDivider.copy(alpha = 0.65f),
                            size = size,
                            cornerRadius = cr
                        )
                        val w = (size.width * animatedProgress).coerceAtLeast(if (animatedProgress > 0f) size.height else 0f)
                        if (w > 0f) {
                            drawRoundRect(
                                color = if (goal.goalReached) SurplusEmerald else style.accent,
                                size = Size(w, size.height),
                                cornerRadius = cr
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val pct = (goal.progressFraction * 100f).roundToInt()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (goal.goalReached) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = SurplusEmerald,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = if (goal.goalReached) {
                                    "Goal funded!"
                                } else {
                                    "$pct% • ${formatCurrency(goal.remainingAmount)} left"
                                },
                                style = MoneyCaptionStyle,
                                color = if (goal.goalReached) SurplusEmerald else InkSecondary
                            )
                        }

                        val etaMonths = goal.estimatedMonthsToGoal
                        if (etaMonths != null && etaMonths > 0) {
                            Text(
                                text = "~$etaMonths mo @ ${formatCurrency(goal.monthlyContribution)}/mo",
                                style = MoneyCaptionStyle,
                                color = style.accent
                            )
                        } else if (goal.monthlyContribution > 0.004 && !goal.goalReached) {
                            Text(
                                text = "${formatCurrency(goal.monthlyContribution)}/mo",
                                style = MoneyCaptionStyle,
                                color = InkTertiary
                            )
                        }
                    }
                }
            } else if (goal.monthlyContribution > 0.004) {
                Text(
                    text = "Planned saving: ${formatCurrency(goal.monthlyContribution)} / month",
                    style = MoneyCaptionStyle,
                    color = style.accent
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AuraPopOutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("edit_savings_goal_${goal.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = InkSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_edit),
                        style = MaterialTheme.typography.labelMedium,
                        color = InkPrimary
                    )
                }

                AuraPopButton(
                    onClick = onAdjustBalance,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (goal.goalReached) SurplusEmerald else style.accent,
                        contentColor = PureWhite
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("add_savings_funds_${goal.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Add / Use Funds",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

private data class SavingsCategoryStyle(
    val icon: ImageVector,
    val accent: Color,
    val container: Color
)

private fun categoryStyle(category: SavingsCategory): SavingsCategoryStyle = when (category) {
    SavingsCategory.VEHICLE -> SavingsCategoryStyle(Icons.Rounded.DirectionsCar, HardDebtBlue, HardDebtContainer)
    SavingsCategory.HOBBY -> SavingsCategoryStyle(Icons.Rounded.Palette, SoftDebtViolet, SoftDebtContainer)
    SavingsCategory.TRIP -> SavingsCategoryStyle(Icons.Rounded.FlightTakeoff, AuraCyan, AuraPeriwinkleContainer)
    SavingsCategory.LIFE_WANT -> SavingsCategoryStyle(Icons.Rounded.AutoAwesome, ToGoAmber, ToGoAmberContainer)
    SavingsCategory.EMERGENCY -> SavingsCategoryStyle(Icons.Rounded.Shield, SurplusEmerald, SurplusEmeraldContainer)
    SavingsCategory.HOME -> SavingsCategoryStyle(Icons.Rounded.Home, AuraBlue, HardDebtContainer)
    SavingsCategory.OTHER -> SavingsCategoryStyle(Icons.Rounded.Build, AuroraTeal, SurplusEmeraldContainer)
}
