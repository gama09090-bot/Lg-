package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.HidDescriptorMode
import com.example.model.RemoteCommand
import com.example.model.VerificationStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.verificationDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lg_bt_remote_verification_store"
)

/**
 * Offline local store backed by Jetpack DataStore Preferences.
 * Persists physically verified button states (GREEN/RED) per paired TV MAC address,
 * chosen HID descriptor compatibility mode, and last connected TV for reconnection.
 */
class VerificationStore(private val context: Context) {

    private val keyDescriptorMode = stringPreferencesKey("hid_descriptor_mode")
    private val keyLastTvAddress = stringPreferencesKey("last_tv_address")
    private val keyLastTvName = stringPreferencesKey("last_tv_name")

    val descriptorModeFlow: Flow<HidDescriptorMode> = context.verificationDataStore.data.map { prefs ->
        val raw = prefs[keyDescriptorMode]
        HidDescriptorMode.entries.firstOrNull { it.name == raw }
            ?: HidDescriptorMode.FULL_ENGINE_KB_CONSUMER_GAMEPAD
    }

    val lastConnectedTvFlow: Flow<Pair<String?, String?>> = context.verificationDataStore.data.map { prefs ->
        prefs[keyLastTvAddress] to prefs[keyLastTvName]
    }

    fun observeVerificationsForDevice(deviceAddress: String): Flow<Map<RemoteCommand, VerificationStatus>> {
        val sanitizedMac = sanitizeMac(deviceAddress)
        return context.verificationDataStore.data.map { prefs ->
            buildMap {
                RemoteCommand.entries.forEach { cmd ->
                    val stored = prefs[commandKey(sanitizedMac, cmd)]
                    val status = when (stored) {
                        VerificationStatus.VERIFIED_WORKING.name -> VerificationStatus.VERIFIED_WORKING
                        VerificationStatus.UNSUPPORTED_OR_FAILED.name -> VerificationStatus.UNSUPPORTED_OR_FAILED
                        else -> null
                    }
                    if (status != null) {
                        put(cmd, status)
                    }
                }
            }
        }
    }

    suspend fun saveDescriptorMode(mode: HidDescriptorMode) {
        context.verificationDataStore.edit { prefs ->
            prefs[keyDescriptorMode] = mode.name
        }
    }

    suspend fun saveLastConnectedTv(address: String, name: String) {
        context.verificationDataStore.edit { prefs ->
            prefs[keyLastTvAddress] = address
            prefs[keyLastTvName] = name
        }
    }

    suspend fun saveCommandVerification(
        deviceAddress: String,
        command: RemoteCommand,
        status: VerificationStatus
    ) {
        val sanitizedMac = sanitizeMac(deviceAddress)
        context.verificationDataStore.edit { prefs ->
            val key = commandKey(sanitizedMac, command)
            when (status) {
                VerificationStatus.VERIFIED_WORKING,
                VerificationStatus.UNSUPPORTED_OR_FAILED -> prefs[key] = status.name
                else -> prefs.remove(key)
            }
        }
    }

    suspend fun clearVerificationsForDevice(deviceAddress: String) {
        val sanitizedMac = sanitizeMac(deviceAddress)
        context.verificationDataStore.edit { prefs ->
            RemoteCommand.entries.forEach { cmd ->
                prefs.remove(commandKey(sanitizedMac, cmd))
            }
        }
    }

    private fun sanitizeMac(address: String): String =
        address.uppercase().replace(":", "_").ifBlank { "DEFAULT_TV" }

    private fun commandKey(sanitizedMac: String, command: RemoteCommand): Preferences.Key<String> =
        stringPreferencesKey("verify_${sanitizedMac}_${command.name}")
}
