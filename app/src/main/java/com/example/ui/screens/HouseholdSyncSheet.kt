package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.HouseholdSyncStatus
import com.example.data.LatestLedgerActivity
import com.example.data.formatInviteCodeDisplay
import com.example.data.normalizeInviteCode
import com.example.ui.components.AuraCard
import com.example.ui.components.AuraPopButton
import com.example.ui.components.AuraPopOutlinedButton
import com.example.ui.components.FrostedInsetTile
import com.example.ui.components.StatusPill
import com.example.ui.components.capitalizeEveryWord
import com.example.ui.components.rememberHapticPerformer
import com.example.ui.theme.AuroraEmerald
import com.example.ui.theme.AuroraTeal
import com.example.ui.theme.AuraPeriwinkleContainer
import com.example.ui.theme.CrispDivider
import com.example.ui.theme.DeficitCoral
import com.example.ui.theme.DeficitCoralContainer
import com.example.ui.theme.GlassTintSurface
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.MoneyHeroStyle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftDebtContainer
import com.example.ui.theme.SoftDebtViolet
import com.example.ui.theme.SurplusEmerald
import com.example.ui.theme.SurplusEmeraldContainer

enum class HouseholdSyncTab {
    SHARE_MY_LEDGER,
    JOIN_WITH_CODE
}

/**
 * Compact Home Hub banner showing live spouse/partner sync status and who made the latest update.
 */
@Composable
fun HouseholdSyncBannerTile(
    syncStatus: HouseholdSyncStatus,
    latestActivity: LatestLedgerActivity?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberHapticPerformer()
    val isSynced = syncStatus.isSharedActive
    val hasPendingInvite = !isSynced && syncStatus.activeInviteCode.length == 6

    val titleText = when {
        isSynced -> "Synced with ${syncStatus.connectedWithSummary}"
        hasPendingInvite -> "Invite Ready: ${formatInviteCodeDisplay(syncStatus.activeInviteCode)}"
        else -> stringResource(R.string.household_sync_banner_solo_title)
    }

    val subtitleText = when {
        isSynced && latestActivity != null -> latestActivity.formattedSummary
        isSynced -> "Live two-way sync • Every change updates both phones"
        hasPendingInvite -> "Tap to share this code on your partner's phone"
        else -> stringResource(R.string.household_sync_banner_solo_subtitle)
    }

    FrostedInsetTile(
        tint = if (isSynced) SurplusEmerald else AuroraTeal,
        cornerRadius = 18.dp,
        onClick = {
            haptics.click()
            onClick()
        },
        modifier = modifier
            .fillMaxWidth()
            .testTag("hub_household_sync_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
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
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (isSynced) SurplusEmeraldContainer else AuraPeriwinkleContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isSynced) Icons.Rounded.Sync else Icons.Rounded.Group,
                        contentDescription = null,
                        tint = SurplusEmerald,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            StatusPill(
                text = when {
                    isSynced -> "Live"
                    hasPendingInvite -> "Waiting"
                    else -> "Link"
                },
                containerColor = if (isSynced) SurplusEmeraldContainer else PureWhite.copy(alpha = 0.90f),
                contentColor = SurplusEmerald
            )
        }
    }
}

/**
 * Full section card in Income & Account tab for managing Household Partner Sync.
 */
@Composable
fun HouseholdSyncAccountCard(
    syncStatus: HouseholdSyncStatus,
    onOpenShareTab: () -> Unit,
    onOpenJoinTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberHapticPerformer()
    val isSynced = syncStatus.isSharedActive

    AuraCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("household_sync_account_card"),
        accentGlow = if (isSynced) AuroraEmerald else AuroraTeal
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Group,
                        contentDescription = null,
                        tint = SurplusEmerald,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.household_sync_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary
                    )
                }
                StatusPill(
                    text = if (isSynced) "Live Sync" else "Solo",
                    containerColor = if (isSynced) SurplusEmeraldContainer else PureWhite.copy(alpha = 0.85f),
                    contentColor = if (isSynced) SurplusEmerald else InkSecondary
                )
            }

            Text(
                text = if (isSynced) {
                    if (syncStatus.isPartnerGuest) {
                        "Connected to ${syncStatus.connectedWithSummary}'s household ledger as ${syncStatus.myDisplayName}. Changes on either phone sync immediately."
                    } else {
                        "Sharing your household ledger live with ${syncStatus.connectedWithSummary} (your updates show as ${syncStatus.myDisplayName})."
                    }
                } else {
                    "Link your phone and your spouse's phone using a 6-character code so bills, balances, debts, and daily spends stay synced live without losing any data."
                },
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
            )

            if (isSynced) {
                AuraPopOutlinedButton(
                    onClick = {
                        haptics.click()
                        onOpenShareTab()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("manage_household_sync_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Manage Household Sync",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AuraPopButton(
                        onClick = {
                            haptics.click()
                            onOpenShareTab()
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SurplusEmerald,
                            contentColor = PureWhite
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_my_ledger_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.household_sync_invite_cta),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }

                    AuraPopOutlinedButton(
                        onClick = {
                            haptics.click()
                            onOpenJoinTab()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("enter_partner_code_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.household_sync_join_cta),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Interactive ModalBottomSheet for generating a 6-character Partner Invite Code,
 * joining a spouse's existing ledger with zero data loss, and customizing partner display names.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HouseholdSyncSheet(
    syncStatus: HouseholdSyncStatus,
    initialTab: HouseholdSyncTab = HouseholdSyncTab.SHARE_MY_LEDGER,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onGenerateCode: (hostName: String) -> Unit,
    onRevokeCode: () -> Unit,
    onJoinWithCode: (code: String, myName: String, onError: (String) -> Unit) -> Unit,
    onUnlinkPartner: (partnerUid: String) -> Unit,
    onSaveDisplayName: (String) -> Unit
) {
    val context = LocalContext.current
    val haptics = rememberHapticPerformer()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
    var myNameText by remember(syncStatus.myDisplayName) {
        mutableStateOf(syncStatus.myDisplayName)
    }
    var joinCodeText by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var copiedFeedback by remember { mutableStateOf(false) }
    var confirmUnlinkUid by remember { mutableStateOf<String?>(null) }

    val trimmedMyName = myNameText.trim()
    val hasNameChanged = trimmedMyName.isNotBlank() && trimmedMyName != syncStatus.myDisplayName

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.household_sync_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = InkPrimary
                    )
                    Text(
                        text = "Real-time two-way sync across both phones with zero data loss.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
                if (syncStatus.isSharedActive) {
                    StatusPill(
                        text = "Live",
                        containerColor = SurplusEmeraldContainer,
                        contentColor = SurplusEmerald
                    )
                }
            }

            // Your Name Shown on Updates & Daily Spends
            FrostedInsetTile(
                tint = PureWhite,
                cornerRadius = 18.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = SurplusEmerald,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = "Your Name Shown on Updates",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkPrimary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = myNameText,
                            onValueChange = { raw ->
                                if (raw.length <= 60) {
                                    myNameText = capitalizeEveryWord(raw)
                                }
                                errorMessage = null
                            },
                            placeholder = { Text("e.g. Emili or Andrew") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                keyboardType = KeyboardType.Text
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .onFocusChanged { if (it.isFocused) haptics.tick() }
                                .testTag("input_household_display_name")
                        )
                        if (hasNameChanged) {
                            AuraPopButton(
                                onClick = {
                                    haptics.confirm()
                                    onSaveDisplayName(trimmedMyName)
                                },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SurplusEmerald,
                                    contentColor = PureWhite
                                ),
                                modifier = Modifier.height(52.dp)
                            ) {
                                Text("Save")
                            }
                        }
                    }
                    Text(
                        text = "Appears next to Daily Spends and bill check-offs you make.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkTertiary
                    )
                }
            }

            // Connected Status Card when Shared Household is Active
            if (syncStatus.isSharedActive) {
                AuraCard(
                    modifier = Modifier.fillMaxWidth(),
                    strong = true,
                    accentGlow = AuroraEmerald
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(SurplusEmeraldContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = SurplusEmerald,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (syncStatus.isPartnerGuest) {
                                        "Synced to ${syncStatus.connectedWithSummary}'s Ledger"
                                    } else {
                                        "Sharing Your Ledger with ${syncStatus.connectedWithSummary}"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkPrimary
                                )
                                Text(
                                    text = "Every bill, bank check-in, debt balance, savings goal, and daily spend updates live on both phones.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                            }
                        }

                        if (syncStatus.isPartnerGuest) {
                            HorizontalDivider(color = CrispDivider.copy(alpha = 0.5f))
                            if (confirmUnlinkUid == syncStatus.myUid) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Leave ${syncStatus.connectedWithSummary}'s shared ledger? (${syncStatus.connectedWithSummary}'s data stays untouched.)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DeficitCoral
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        AuraPopOutlinedButton(
                                            onClick = { confirmUnlinkUid = null },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Keep Synced")
                                        }
                                        AuraPopButton(
                                            onClick = {
                                                haptics.confirm()
                                                confirmUnlinkUid = null
                                                onUnlinkPartner(syncStatus.myUid)
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = DeficitCoral,
                                                contentColor = PureWhite
                                            ),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Unlink")
                                        }
                                    }
                                }
                            } else {
                                AuraPopOutlinedButton(
                                    onClick = {
                                        haptics.tick()
                                        confirmUnlinkUid = syncStatus.myUid
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                        .testTag("leave_shared_ledger_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LinkOff,
                                        contentDescription = null,
                                        tint = DeficitCoral,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Unlink From Shared Ledger",
                                        color = DeficitCoral
                                    )
                                }
                            }
                        } else {
                            syncStatus.partners.forEach { partner ->
                                HorizontalDivider(color = CrispDivider.copy(alpha = 0.5f))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = partner.partnerName.ifBlank { "Partner" },
                                            style = MaterialTheme.typography.titleSmall,
                                            color = InkPrimary
                                        )
                                        if (partner.partnerEmail.isNotBlank()) {
                                            Text(
                                                text = partner.partnerEmail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = InkSecondary
                                            )
                                        }
                                    }
                                    if (confirmUnlinkUid == partner.partnerUid) {
                                        AuraPopButton(
                                            onClick = {
                                                haptics.confirm()
                                                confirmUnlinkUid = null
                                                onUnlinkPartner(partner.partnerUid)
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = DeficitCoral,
                                                contentColor = PureWhite
                                            )
                                        ) {
                                            Text("Confirm Unlink")
                                        }
                                    } else {
                                        AuraPopOutlinedButton(
                                            onClick = {
                                                haptics.tick()
                                                confirmUnlinkUid = partner.partnerUid
                                            },
                                            enabled = !isBusy
                                        ) {
                                            Text("Remove")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Mode Selector Tabs (shown when Solo or when Host wants to generate another invite)
            if (!syncStatus.isPartnerGuest) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val isShare = selectedTab == HouseholdSyncTab.SHARE_MY_LEDGER
                    FilterChip(
                        selected = isShare,
                        onClick = {
                            haptics.tick()
                            selectedTab = HouseholdSyncTab.SHARE_MY_LEDGER
                            errorMessage = null
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Share My Ledger") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SurplusEmerald,
                            selectedLabelColor = PureWhite,
                            selectedLeadingIconColor = PureWhite
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("tab_share_my_ledger")
                    )

                    if (!syncStatus.isSharedActive) {
                        val isJoin = selectedTab == HouseholdSyncTab.JOIN_WITH_CODE
                        FilterChip(
                            selected = isJoin,
                            onClick = {
                                haptics.tick()
                                selectedTab = HouseholdSyncTab.JOIN_WITH_CODE
                                errorMessage = null
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Key,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Enter Partner Code") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = InkPrimary,
                                selectedLabelColor = PureWhite,
                                selectedLeadingIconColor = PureWhite
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("tab_enter_partner_code")
                        )
                    }
                }

                when (selectedTab) {
                    HouseholdSyncTab.SHARE_MY_LEDGER -> {
                        AuraCard(
                            modifier = Modifier.fillMaxWidth(),
                            accentGlow = AuroraEmerald
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = SurplusEmeraldContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Use this on the phone that already has your financial data. None of your bills, balances, or history will be erased.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SurplusEmerald,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }

                                val code = syncStatus.activeInviteCode
                                if (code.length == 6) {
                                    Text(
                                        text = "One-Time Partner Invite Code",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = InkSecondary
                                    )
                                    Text(
                                        text = formatInviteCodeDisplay(code),
                                        style = MoneyHeroStyle,
                                        color = InkPrimary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.testTag("active_invite_code_text")
                                    )
                                    Text(
                                        text = if (copiedFeedback) {
                                            "Copied to clipboard! Enter this code on your partner's phone."
                                        } else {
                                            "Open Personal Finance on your partner's phone → Sync With Partner → Enter Partner Code."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (copiedFeedback) SurplusEmerald else InkSecondary,
                                        textAlign = TextAlign.Center
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        AuraPopOutlinedButton(
                                            onClick = {
                                                haptics.click()
                                                copyToClipboard(context, code)
                                                copiedFeedback = true
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(46.dp)
                                                .testTag("copy_invite_code_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Copy")
                                        }

                                        AuraPopButton(
                                            onClick = {
                                                haptics.click()
                                                shareInviteCode(context, code)
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = SurplusEmerald,
                                                contentColor = PureWhite
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(46.dp)
                                                .testTag("share_invite_code_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Share,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Send Code")
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        AuraPopOutlinedButton(
                                            onClick = {
                                                haptics.click()
                                                copiedFeedback = false
                                                onGenerateCode(trimmedMyName.ifBlank { syncStatus.myDisplayName })
                                            },
                                            enabled = !isBusy,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Refresh,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text("New Code")
                                        }
                                        AuraPopOutlinedButton(
                                            onClick = {
                                                haptics.tick()
                                                copiedFeedback = false
                                                onRevokeCode()
                                            },
                                            enabled = !isBusy,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Cancel Code")
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "Generate a 6-character code to link your partner's phone to this ledger in seconds.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = InkPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                    AuraPopButton(
                                        onClick = {
                                            haptics.confirm()
                                            copiedFeedback = false
                                            onGenerateCode(trimmedMyName.ifBlank { syncStatus.myDisplayName })
                                        },
                                        enabled = !isBusy,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = SurplusEmerald,
                                            contentColor = PureWhite
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                            .testTag("generate_invite_code_button")
                                    ) {
                                        if (isBusy) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(20.dp),
                                                color = PureWhite,
                                                strokeWidth = 2.dp
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text("Creating Code…")
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Link,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Generate Partner Invite Code")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HouseholdSyncTab.JOIN_WITH_CODE -> {
                        AuraCard(
                            modifier = Modifier.fillMaxWidth(),
                            accentGlow = SoftDebtViolet
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = SoftDebtContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Enter the 6-character code from your wife's / partner's phone. Your app will immediately display and sync with their existing ledger.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SoftDebtViolet,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }

                                OutlinedTextField(
                                    value = joinCodeText,
                                    onValueChange = { raw ->
                                        val clean = normalizeInviteCode(raw)
                                        if (clean != joinCodeText) haptics.tick()
                                        joinCodeText = clean
                                        errorMessage = null
                                    },
                                    label = { Text("6-Character Invite Code") },
                                    placeholder = { Text("e.g. A7K9M2") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Characters,
                                        keyboardType = KeyboardType.Ascii
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged { if (it.isFocused) haptics.tick() }
                                        .testTag("input_join_invite_code")
                                )

                                AnimatedVisibility(visible = errorMessage != null) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = DeficitCoralContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = errorMessage.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = DeficitCoral,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }

                                AuraPopButton(
                                    onClick = {
                                        val cleanCode = normalizeInviteCode(joinCodeText)
                                        if (cleanCode.length != 6) {
                                            errorMessage = "Please enter the full 6-character invite code."
                                            return@AuraPopButton
                                        }
                                        haptics.confirm()
                                        errorMessage = null
                                        onJoinWithCode(
                                            cleanCode,
                                            trimmedMyName.ifBlank { syncStatus.myDisplayName }
                                        ) { err ->
                                            errorMessage = err
                                        }
                                    },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = InkPrimary,
                                        contentColor = PureWhite
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("confirm_join_household_button")
                                ) {
                                    if (isBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = PureWhite,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text("Linking Phones…")
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Sync,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Link Phones Now")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

private fun copyToClipboard(context: Context, code: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("Household Invite Code", code))
}

private fun shareInviteCode(context: Context, code: String) {
    val formatted = formatInviteCodeDisplay(code)
    val shareText = "Join our shared Personal Finance ledger! Open the app → Sync With Partner → Enter Partner Code: $formatted ($code)"
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    context.startActivity(Intent.createChooser(sendIntent, "Send Partner Invite Code"))
}
