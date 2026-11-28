package com.example.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.AuraCard
import com.example.ui.components.AuraPopButton
import com.example.ui.components.GeminiAuraBackground
import com.example.ui.components.rememberHapticPerformer
import com.example.ui.theme.AuroraEmerald
import com.example.ui.theme.AuroraTeal
import com.example.ui.theme.DeficitCoral
import com.example.ui.theme.DeficitCoralContainer
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SurplusEmerald
import com.example.ui.theme.SurplusEmeraldContainer

/**
 * Full-screen frosted glass lock overlay displayed when the user has opted into
 * Biometric App Lock. Automatically triggers the system fingerprint/face prompt once
 * on entry and provides a reliable tap-to-retry button if cancelled.
 */
@Composable
fun BiometricLockScreen(
    userDisplayName: String?,
    onPromptVisibilityChanged: (Boolean) -> Unit,
    onUnlocked: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = rememberHapticPerformer()
    val unlockTitle = stringResource(R.string.biometric_prompt_unlock_title)
    val unlockSubtitle = stringResource(R.string.biometric_prompt_unlock_subtitle)
    val cancelLabel = stringResource(R.string.action_cancel)
    val cancelledHint = stringResource(R.string.biometric_cancelled_hint)

    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var isErrorFeedback by remember { mutableStateOf(false) }
    var autoPromptAttempted by remember { mutableStateOf(false) }

    fun launchUnlockPrompt() {
        val activity = context.findFragmentActivity()
        if (activity == null) {
            isErrorFeedback = true
            feedbackMessage = "Unable to access biometric host activity."
            return
        }
        val availability = checkBiometricAvailability(context)
        if (availability != BiometricAvailability.AVAILABLE) {
            isErrorFeedback = true
            feedbackMessage = "Biometrics are no longer enrolled on this device."
            return
        }
        feedbackMessage = null
        isErrorFeedback = false
        showBiometricPrompt(
            activity = activity,
            title = unlockTitle,
            subtitle = unlockSubtitle,
            cancelLabel = cancelLabel,
            onPromptVisibilityChanged = onPromptVisibilityChanged,
            onSuccess = {
                haptics.confirm()
                onUnlocked()
            },
            onCancelled = {
                isErrorFeedback = false
                feedbackMessage = cancelledHint
            },
            onError = { message ->
                isErrorFeedback = true
                feedbackMessage = message
            }
        )
    }

    LaunchedEffect(Unit) {
        if (!autoPromptAttempted) {
            autoPromptAttempted = true
            launchUnlockPrompt()
        }
    }

    GeminiAuraBackground(
        isPositiveCashFlow = true,
        intensity = 1.15f,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            AuraCard(
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth()
                    .testTag("biometric_lock_card"),
                strong = true,
                cornerRadius = 30.dp,
                accentGlow = AuroraEmerald
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 26.dp, vertical = 30.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Branded Biometric Shield Badge
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(AuroraEmerald, AuroraTeal)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fingerprint,
                            contentDescription = "Biometric authentication",
                            tint = PureWhite,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = SurplusEmeraldContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = SurplusEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (!userDisplayName.isNullOrBlank()) {
                                    "Protected for $userDisplayName"
                                } else {
                                    "Protected Ledger"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = SurplusEmerald
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = stringResource(R.string.biometric_screen_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = InkPrimary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = stringResource(R.string.biometric_screen_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                        textAlign = TextAlign.Center
                    )

                    if (!feedbackMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isErrorFeedback) DeficitCoralContainer else PureWhite.copy(alpha = 0.85f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = feedbackMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isErrorFeedback) DeficitCoral else InkSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    AuraPopButton(
                        onClick = {
                            haptics.click()
                            launchUnlockPrompt()
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = InkPrimary,
                            contentColor = PureWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("biometric_unlock_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fingerprint,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.biometric_unlock_button),
                            style = MaterialTheme.typography.titleSmall
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    TextButton(
                        onClick = {
                            haptics.tick()
                            onSignOut()
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("biometric_lock_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            tint = InkTertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.account_sign_out),
                            style = MaterialTheme.typography.labelLarge,
                            color = InkSecondary
                        )
                    }
                }
            }
        }
    }
}
