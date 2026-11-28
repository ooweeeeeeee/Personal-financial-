package com.example.ui.auth

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

enum class BiometricAvailability {
    AVAILABLE,
    NONE_ENROLLED,
    UNAVAILABLE
}

/**
 * Resolves the host [FragmentActivity] from any Jetpack Compose [Context].
 */
tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

/**
 * Checks whether biometric (fingerprint / face) or device credential authentication
 * is ready to use on this device, respecting API-level authenticator combinations.
 */
fun checkBiometricAvailability(context: Context): BiometricAvailability {
    val manager = BiometricManager.from(context)
    val authenticators = allowedAuthenticatorsForApi()
    return when (manager.canAuthenticate(authenticators)) {
        BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.AVAILABLE
        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricAvailability.NONE_ENROLLED
        else -> BiometricAvailability.UNAVAILABLE
    }
}

private fun allowedAuthenticatorsForApi(): Int {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
    } else {
        BiometricManager.Authenticators.BIOMETRIC_WEAK
    }
}

/**
 * Launches the system AndroidX [BiometricPrompt] (fingerprint, face unlock, and on API 30+
 * system PIN/pattern/password fallback).
 */
fun showBiometricPrompt(
    activity: FragmentActivity,
    title: String,
    subtitle: String,
    cancelLabel: String = "Cancel",
    onPromptVisibilityChanged: (Boolean) -> Unit = {},
    onSuccess: () -> Unit,
    onCancelled: () -> Unit = {},
    onError: (String) -> Unit
) {
    val executor = ContextCompat.getMainExecutor(activity)
    val callback = object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
            super.onAuthenticationSucceeded(result)
            onPromptVisibilityChanged(false)
            onSuccess()
        }

        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
            super.onAuthenticationError(errorCode, errString)
            onPromptVisibilityChanged(false)
            when (errorCode) {
                BiometricPrompt.ERROR_USER_CANCELED,
                BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                BiometricPrompt.ERROR_CANCELED -> onCancelled()
                else -> onError(errString.toString().ifBlank { "Biometric authentication failed." })
            }
        }

        override fun onAuthenticationFailed() {
            super.onAuthenticationFailed()
            // System prompt remains open and displays its own "Not recognized" feedback.
        }
    }

    val promptBuilder = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setSubtitle(subtitle)
        .setConfirmationRequired(false)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        promptBuilder.setAllowedAuthenticators(allowedAuthenticatorsForApi())
    } else {
        promptBuilder
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            .setNegativeButtonText(cancelLabel)
    }

    val prompt = BiometricPrompt(activity, executor, callback)
    onPromptVisibilityChanged(true)
    try {
        prompt.authenticate(promptBuilder.build())
    } catch (e: Exception) {
        onPromptVisibilityChanged(false)
        onError(e.localizedMessage ?: "Unable to launch biometric prompt.")
    }
}

/**
 * Opens Android's biometric or security enrollment screen so the user can enroll
 * fingerprint or face unlock without leaving the app flow in a dead end.
 */
fun openBiometricEnrollSettings(context: Context): Boolean {
    val enrollIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
            putExtra(
                Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
        }
    } else {
        Intent(Settings.ACTION_SECURITY_SETTINGS)
    }.apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    return runCatching {
        context.startActivity(enrollIntent)
        true
    }.getOrElse {
        runCatching {
            val fallback = Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallback)
            true
        }.getOrDefault(false)
    }
}
