package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppSettings
import com.example.data.model.PlayerMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.settingsDataStore by preferencesDataStore(name = "streamflix_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val PARENTAL_ENABLED = booleanPreferencesKey("parental_enabled")
        val PARENTAL_PIN_HASH = stringPreferencesKey("parental_pin_hash")
        val KIDS_MODE_ENABLED = booleanPreferencesKey("kids_mode_enabled")
        val LOCKED_GROUPS = stringSetPreferencesKey("locked_groups")
        val PLAYER_MODE = stringPreferencesKey("player_mode")
        val PREFERRED_EXTERNAL_PACKAGE = stringPreferencesKey("preferred_external_package")
        val PROFILE_NAME = stringPreferencesKey("profile_name")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val modeName = prefs[Keys.PLAYER_MODE] ?: PlayerMode.BUILT_IN.name
        val mode = runCatching { PlayerMode.valueOf(modeName) }.getOrDefault(PlayerMode.BUILT_IN)
        AppSettings(
            parentalEnabled = prefs[Keys.PARENTAL_ENABLED] ?: false,
            parentalPinHash = prefs[Keys.PARENTAL_PIN_HASH] ?: "",
            kidsModeEnabled = prefs[Keys.KIDS_MODE_ENABLED] ?: false,
            lockedGroups = prefs[Keys.LOCKED_GROUPS] ?: emptySet(),
            playerMode = mode,
            preferredExternalPackage = prefs[Keys.PREFERRED_EXTERNAL_PACKAGE] ?: "",
            profileName = prefs[Keys.PROFILE_NAME] ?: "Main Profile"
        )
    }

    suspend fun setParentalPin(rawPin: String, enableControls: Boolean = true) {
        val hashed = hashPin(rawPin)
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.PARENTAL_PIN_HASH] = hashed
            prefs[Keys.PARENTAL_ENABLED] = enableControls
        }
    }

    suspend fun setParentalEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.PARENTAL_ENABLED] = enabled
            if (!enabled) {
                prefs[Keys.KIDS_MODE_ENABLED] = false
            }
        }
    }

    suspend fun setKidsMode(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.KIDS_MODE_ENABLED] = enabled
            if (enabled) {
                prefs[Keys.PARENTAL_ENABLED] = true
            }
        }
    }

    suspend fun toggleGroupLocked(groupName: String) {
        context.settingsDataStore.edit { prefs ->
            val current = prefs[Keys.LOCKED_GROUPS]?.toMutableSet() ?: mutableSetOf()
            if (groupName in current) {
                current.remove(groupName)
            } else {
                current.add(groupName)
            }
            prefs[Keys.LOCKED_GROUPS] = current
        }
    }

    suspend fun setPlayerMode(mode: PlayerMode) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.PLAYER_MODE] = mode.name
        }
    }

    suspend fun setPreferredExternalPackage(packageName: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.PREFERRED_EXTERNAL_PACKAGE] = packageName
        }
    }

    suspend fun setProfileName(name: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.PROFILE_NAME] = name.trim().ifEmpty { "Main Profile" }
        }
    }

    fun verifyPin(rawPin: String, storedHash: String): Boolean {
        if (storedHash.isEmpty()) return true
        return hashPin(rawPin) == storedHash
    }

    private fun hashPin(rawPin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("streamflix_pin_v1:$rawPin".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
