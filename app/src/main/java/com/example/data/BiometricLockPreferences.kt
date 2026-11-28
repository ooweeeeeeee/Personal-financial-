package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.securityPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aura_ledger_security_prefs"
)

/**
 * Device-local security preferences powered by Jetpack DataStore.
 * Stores whether the user has opted into biometric app lock on this device.
 */
class BiometricLockPreferences(private val context: Context) {

    val isBiometricLockEnabled: Flow<Boolean> = context.applicationContext
        .securityPreferencesDataStore
        .data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            prefs[KEY_BIOMETRIC_LOCK_ENABLED] ?: false
        }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.applicationContext.securityPreferencesDataStore.edit { prefs ->
            prefs[KEY_BIOMETRIC_LOCK_ENABLED] = enabled
        }
    }

    private companion object {
        val KEY_BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
    }
}
