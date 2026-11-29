package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ExtraIncomeItem
import com.example.data.FinanceSummary
import com.example.data.PayStream
import com.example.ui.auth.BiometricAvailability
import com.example.ui.components.AuraCard
import com.example.ui.components.AuraPopOutlinedButton
import com.example.ui.components.FrostedInsetTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCurrency
import com.example.ui.components.popFadePress
import com.example.ui.components.rememberHapticPerformer
import com.example.ui.theme.AuroraCrimson
import com.example.ui.theme.AuroraEmerald
import com.example.ui.theme.AuroraRose
import com.example.ui.theme.AuroraTeal
import com.example.ui.theme.AuraPeriwinkleContainer
import com.example.ui.theme.CrispDivider
import com.example.ui.theme.DeficitCoral
import com.example.ui.theme.DeficitCoralContainer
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
import kotlin.math.roundToInt

@Composable
fun IncomePlanScreen(
    summary: FinanceSummary,
    userEmail: String?,
    biometricLockEnabled: Boolean,
    biometricAvailability: BiometricAvailability,
    onToggleBiometricLock: (Boolean) -> Unit,
    onOpenBiometricSettings: () -> Unit,
    onLockAppNow: () -> Unit,
    onAddPayStream: () -> Unit,
    onEditPayStream: (PayStream) -> Unit,
    onAddExtraIncome: () -> Unit,
    onEditExtraIncome: (ExtraIncomeItem) -> Unit,
    onConvertLegacyExtra: () -> Unit,
    onRequestResetBaseline: () -> Unit,
    onSignOut: () -> Unit,
    onOpenHouseholdSync: (HouseholdSyncTab) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptics = rememberHapticPerformer()
    val isPositiveMonthly = summary.monthlyDiff >= 0.0
    val reactiveAccent = if (isPositiveMonthly) AuroraEmerald else AuroraCrimson
    val reactiveSecondary = if (isPositiveMonthly) AuroraTeal else AuroraRose
    val savingsRatePct = if (summary.yearlyIncome > 0.0) {
        ((summary.yearlyDiff / summary.yearlyIncome) * 100.0).roundToInt()
    } else 0

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "income_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.income_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = InkPrimary
                )
                val addPayInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = {
                        haptics.click()
                        onAddPayStream()
                    },
                    interactionSource = addPayInteraction,
                    shape = RoundedCornerShape(14.dp),
                    color = InkPrimary,
                    modifier = Modifier
                        .popFadePress(addPayInteraction)
                        .testTag("add_pay_stream_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.income_add_stream),
                            tint = PureWhite,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Add Pay",
                            style = MaterialTheme.typography.labelMedium,
                            color = PureWhite
                        )
                    }
                }
            }
        }

        // Combined Monthly Summary Hero
        item(key = "combined_income_hero") {
            AuraCard(
                modifier = Modifier.fillMaxWidth(),
                strong = true,
                cornerRadius = 28.dp,
                accentGlow = reactiveAccent
            ) {
                Column(modifier = Modifier.padding(22.dp)) {
                    Text(
                        text = stringResource(R.string.combined_income_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = InkSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = formatCurrency(summary.combinedMonthlyIncome),
                        style = MoneyHeroStyle,
                        color = InkPrimary,
                        modifier = Modifier.testTag("combined_monthly_income")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = "Monthly Diff: ${formatCurrency(summary.monthlyDiff, showSign = true)}",
                            containerColor = if (isPositiveMonthly) SurplusEmeraldContainer else DeficitCoralContainer,
                            contentColor = if (isPositiveMonthly) SurplusEmerald else DeficitCoral
                        )
                        StatusPill(
                            text = "$savingsRatePct% yearly savings",
                            containerColor = AuraPeriwinkleContainer,
                            contentColor = SurplusEmerald
                        )
                    }
                }
            }
        }

        item(key = "pay_streams_header") {
            SectionHeader(title = stringResource(R.string.income_streams_title))
        }

        items(items = summary.payStreams, key = { it.id }) { stream ->
            PayStreamCard(
                stream = stream,
                onClick = {
                    haptics.click()
                    onEditPayStream(stream)
                }
            )
        }

        // Monthly Extra Income Organized Multi-Item List
        item(key = "monthly_extra_header") {
            SectionHeader(
                title = stringResource(R.string.income_monthly_extra_title),
                trailing = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (summary.monthlyExtra > 0.004) {
                            StatusPill(
                                text = formatCurrency(summary.monthlyExtra),
                                containerColor = SoftDebtContainer,
                                contentColor = SoftDebtViolet
                            )
                        }
                        val addExtraInteraction = remember { MutableInteractionSource() }
                        Surface(
                            onClick = {
                                haptics.click()
                                onAddExtraIncome()
                            },
                            interactionSource = addExtraInteraction,
                            shape = RoundedCornerShape(12.dp),
                            color = SoftDebtViolet,
                            modifier = Modifier
                                .popFadePress(addExtraInteraction)
                                .testTag("add_extra_income_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(R.string.income_monthly_extra_add),
                                    tint = PureWhite,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.income_monthly_extra_add),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PureWhite
                                )
                            }
                        }
                    }
                }
            )
        }

        if (summary.extraIncomes.isNotEmpty()) {
            items(items = summary.extraIncomes, key = { "extra_${it.id}" }) { item ->
                ExtraIncomeCard(
                    item = item,
                    onClick = {
                        haptics.click()
                        onEditExtraIncome(item)
                    }
                )
            }
        } else if (summary.profile.monthlyExtra > 0.004) {
            item(key = "legacy_monthly_extra_card") {
                AuraCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_monthly_extra_card"),
                    accentGlow = SoftDebtViolet,
                    onClick = {
                        haptics.click()
                        onConvertLegacyExtra()
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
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
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(SoftDebtContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Savings,
                                    contentDescription = null,
                                    tint = SoftDebtViolet,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.padding(end = 8.dp)) {
                                Text(
                                    text = summary.profile.monthlyExtraDescription.ifBlank {
                                        stringResource(R.string.income_monthly_extra_title)
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("monthly_extra_description_text")
                                )
                                Text(
                                    text = "Tap to edit or organize with source details",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = formatCurrency(summary.profile.monthlyExtra),
                                style = MoneyTitleStyle,
                                color = SoftDebtViolet
                            )
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit extra income",
                                tint = InkTertiary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        } else {
            item(key = "monthly_extra_empty_card") {
                AuraCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("empty_monthly_extra_card"),
                    accentGlow = SoftDebtViolet,
                    onClick = {
                        haptics.click()
                        onAddExtraIncome()
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(SoftDebtContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = SoftDebtViolet,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Add Extra Monthly Income",
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary
                            )
                            Text(
                                text = "Track side gigs, stipends, bonuses, or rebates and where each comes from.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                        }
                    }
                }
            }
        }

        // Full Yearly Breakdown Card
        item(key = "yearly_breakdown_card") {
            val billsRatio = if (summary.yearlyIncome > 0.0) {
                (summary.yearlyBills / summary.yearlyIncome).toFloat().coerceIn(0f, 1f)
            } else 0f

            AuraCard(
                modifier = Modifier.fillMaxWidth(),
                accentGlow = reactiveAccent
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = reactiveAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.yearly_outlook_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = InkPrimary
                        )
                    }

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                    ) {
                        val cr = CornerRadius(size.height / 2f, size.height / 2f)
                        drawRoundRect(
                            color = reactiveAccent.copy(alpha = 0.16f),
                            size = size,
                            cornerRadius = cr
                        )
                        val w = (size.width * billsRatio).coerceAtLeast(if (billsRatio > 0f) size.height else 0f)
                        if (w > 0f) {
                            drawRoundRect(
                                brush = Brush.horizontalGradient(listOf(reactiveAccent, reactiveSecondary)),
                                size = Size(w, size.height),
                                cornerRadius = cr
                            )
                        }
                    }

                    YearlyLineItem(
                        label = stringResource(R.string.yearly_total_label),
                        sublabel = "Exact pay periods per year",
                        value = formatCurrency(summary.yearlyIncome),
                        valueColor = InkPrimary
                    )
                    HorizontalDivider(color = CrispDivider.copy(alpha = 0.55f))
                    YearlyLineItem(
                        label = stringResource(R.string.yearly_bills_label),
                        sublabel = "Monthly bills × 12",
                        value = formatCurrency(summary.yearlyBills),
                        valueColor = InkPrimary
                    )
                    HorizontalDivider(color = CrispDivider.copy(alpha = 0.55f))
                    YearlyLineItem(
                        label = stringResource(R.string.yearly_diff_label),
                        sublabel = "Projected annual surplus",
                        value = formatCurrency(summary.yearlyDiff, showSign = true),
                        valueColor = if (summary.yearlyDiff >= 0.0) SurplusEmerald else DeficitCoral
                    )
                }
            }
        }

        // Household Partner Sync Card
        item(key = "household_partner_sync_card") {
            HouseholdSyncAccountCard(
                syncStatus = summary.householdSync,
                onOpenShareTab = { onOpenHouseholdSync(HouseholdSyncTab.SHARE_MY_LEDGER) },
                onOpenJoinTab = { onOpenHouseholdSync(HouseholdSyncTab.JOIN_WITH_CODE) }
            )
        }

        // Optional Biometric App Security Card
        item(key = "biometric_security_card") {
            BiometricSecurityCard(
                biometricLockEnabled = biometricLockEnabled,
                biometricAvailability = biometricAvailability,
                onToggleBiometricLock = onToggleBiometricLock,
                onOpenBiometricSettings = onOpenBiometricSettings,
                onLockAppNow = onLockAppNow
            )
        }

        // Account & Sync Card
        item(key = "account_sync_card") {
            AuraCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.account_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary
                    )
                    if (!userEmail.isNullOrBlank()) {
                        Text(
                            text = "Signed in as $userEmail",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AuraPopOutlinedButton(
                            onClick = {
                                haptics.click()
                                onRequestResetBaseline()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("reset_baseline_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Restore,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Reset Defaults",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        AuraPopOutlinedButton(
                            onClick = {
                                haptics.click()
                                onSignOut()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.account_sign_out),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        item(key = "income_bottom_spacer") {
            Spacer(modifier = Modifier.height(84.dp))
        }
    }
}

@Composable
private fun PayStreamCard(
    stream: PayStream,
    onClick: () -> Unit
) {
    AuraCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pay_stream_card_${stream.id}"),
        cornerRadius = 22.dp,
        accentGlow = AuroraEmerald
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(18.dp),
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
                        .clip(CircleShape)
                        .background(AuraPeriwinkleContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = SurplusEmerald,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "${stream.personName} Pay",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = stream.payFrequency.label,
                            containerColor = AuraPeriwinkleContainer,
                            contentColor = SurplusEmerald
                        )
                        Text(
                            text = "${formatCurrency(stream.payAmount)} / check",
                            style = MoneyCaptionStyle,
                            color = InkSecondary
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatCurrency(stream.monthlyTotal),
                    style = MoneyTitleStyle,
                    color = InkPrimary
                )
                Text(
                    text = "${formatCurrency(stream.yearlyTotal)} / yr",
                    style = MoneyCaptionStyle,
                    color = SurplusEmerald
                )
            }
        }
    }
}

@Composable
private fun ExtraIncomeCard(
    item: ExtraIncomeItem,
    onClick: () -> Unit
) {
    AuraCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("extra_income_card_${item.id}"),
        cornerRadius = 20.dp,
        accentGlow = SoftDebtViolet,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(SoftDebtContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Savings,
                        contentDescription = null,
                        tint = SoftDebtViolet,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.sourceNote.ifBlank { "Monthly extra source • Tap to edit" },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (item.sourceNote.isNotBlank()) InkSecondary else InkTertiary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = formatCurrency(item.amount),
                    style = MoneyTitleStyle,
                    color = SoftDebtViolet
                )
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit ${item.title}",
                    tint = InkTertiary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun YearlyLineItem(
    label: String,
    sublabel: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = InkPrimary
            )
            Text(
                text = sublabel,
                style = MaterialTheme.typography.bodySmall,
                color = InkTertiary
            )
        }
        Text(
            text = value,
            style = MoneyBodyStyle,
            color = valueColor
        )
    }
}

@Composable
private fun BiometricSecurityCard(
    biometricLockEnabled: Boolean,
    biometricAvailability: BiometricAvailability,
    onToggleBiometricLock: (Boolean) -> Unit,
    onOpenBiometricSettings: () -> Unit,
    onLockAppNow: () -> Unit
) {
    val haptics = rememberHapticPerformer()
    val isAvailable = biometricAvailability == BiometricAvailability.AVAILABLE
    val isActive = biometricLockEnabled && isAvailable

    val statusDescription = when {
        isActive -> stringResource(R.string.biometric_lock_desc_enabled)
        biometricAvailability == BiometricAvailability.AVAILABLE ->
            stringResource(R.string.biometric_lock_desc_disabled)
        biometricAvailability == BiometricAvailability.NONE_ENROLLED ->
            stringResource(R.string.biometric_lock_desc_none_enrolled)
        else -> stringResource(R.string.biometric_lock_desc_unavailable)
    }

    AuraCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("biometric_security_card"),
        accentGlow = if (isActive) AuroraEmerald else AuroraTeal
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.security_section_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary
                )
                StatusPill(
                    text = if (isActive) "Protected" else "Optional",
                    containerColor = if (isActive) SurplusEmeraldContainer else PureWhite.copy(alpha = 0.85f),
                    contentColor = if (isActive) SurplusEmerald else InkSecondary
                )
            }

            FrostedInsetTile(
                tint = if (isActive) SurplusEmerald else PureWhite,
                cornerRadius = 18.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(
                                if (isActive) SurplusEmeraldContainer else AuraPeriwinkleContainer
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fingerprint,
                            contentDescription = "Biometric App Lock",
                            tint = if (isActive) SurplusEmerald else InkSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.biometric_lock_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = InkPrimary
                        )
                        Text(
                            text = statusDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                    Switch(
                        checked = isActive,
                        enabled = isAvailable,
                        onCheckedChange = { checked ->
                            haptics.tick()
                            onToggleBiometricLock(checked)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PureWhite,
                            checkedTrackColor = SurplusEmerald
                        ),
                        modifier = Modifier.testTag("biometric_lock_switch")
                    )
                }
            }

            if (biometricAvailability == BiometricAvailability.NONE_ENROLLED) {
                AuraPopOutlinedButton(
                    onClick = {
                        haptics.click()
                        onOpenBiometricSettings()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("biometric_setup_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.biometric_setup_device),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            } else if (isActive) {
                AuraPopOutlinedButton(
                    onClick = {
                        haptics.confirm()
                        onLockAppNow()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("lock_app_now_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.biometric_lock_now),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}
