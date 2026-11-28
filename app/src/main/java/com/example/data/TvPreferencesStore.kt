package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.SavedTvProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.tvRemoteDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lg_remote_pro_ssap_prefs"
)

class TvPreferencesStore(private val context: Context) {

    private object Keys {
        val TV_IP = stringPreferencesKey("saved_tv_ip")
        val TV_NAME = stringPreferencesKey("saved_tv_name")
        val CLIENT_KEY = stringPreferencesKey("saved_client_key")
        val TV_MAC = stringPreferencesKey("saved_tv_mac")
        val TOUCHPAD_SENSITIVITY = floatPreferencesKey("touchpad_sensitivity")
    }

    val profileFlow: Flow<SavedTvProfile> = context.tvRemoteDataStore.data.map { prefs ->
        SavedTvProfile(
            ip = prefs[Keys.TV_IP].orEmpty(),
            name = prefs[Keys.TV_NAME]?.takeIf { it.isNotBlank() } ?: "LG 32LQ640BPTA",
            clientKey = prefs[Keys.CLIENT_KEY].orEmpty(),
            macAddress = prefs[Keys.TV_MAC].orEmpty(),
            touchpadSensitivity = (prefs[Keys.TOUCHPAD_SENSITIVITY] ?: 1.6f).coerceIn(0.6f, 3.0f)
        )
    }

    suspend fun savePairing(ip: String, name: String, clientKey: String) {
        context.tvRemoteDataStore.edit { prefs ->
            prefs[Keys.TV_IP] = ip.trim()
            if (name.isNotBlank()) {
                prefs[Keys.TV_NAME] = name.trim()
            }
            if (clientKey.isNotBlank()) {
                prefs[Keys.CLIENT_KEY] = clientKey.trim()
            }
        }
    }

    suspend fun saveTargetIpAndName(ip: String, name: String?) {
        context.tvRemoteDataStore.edit { prefs ->
            prefs[Keys.TV_IP] = ip.trim()
            if (!name.isNullOrBlank()) {
                prefs[Keys.TV_NAME] = name.trim()
            }
        }
    }

    suspend fun saveMacAddress(mac: String) {
        context.tvRemoteDataStore.edit { prefs ->
            prefs[Keys.TV_MAC] = mac.trim().uppercase()
        }
    }

    suspend fun saveTouchpadSensitivity(sensitivity: Float) {
        context.tvRemoteDataStore.edit { prefs ->
            prefs[Keys.TOUCHPAD_SENSITIVITY] = sensitivity.coerceIn(0.6f, 3.0f)
        }
    }

    suspend fun clearClientKey() {
        context.tvRemoteDataStore.edit { prefs ->
            prefs.remove(Keys.CLIENT_KEY)
        }
    }
}
