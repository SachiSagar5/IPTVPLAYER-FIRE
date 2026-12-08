package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppSettings
import com.example.data.model.PlayerMode
import com.example.data.model.UserProfile
import com.example.data.model.defaultUserProfiles
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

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
        val ACTIVE_PROFILE_ID = stringPreferencesKey("active_profile_id")
        val PROFILES_JSON = stringPreferencesKey("profiles_json")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val modeName = prefs[Keys.PLAYER_MODE] ?: PlayerMode.BUILT_IN.name
        val mode = runCatching { PlayerMode.valueOf(modeName) }.getOrDefault(PlayerMode.BUILT_IN)
        val profiles = parseProfiles(prefs[Keys.PROFILES_JSON])
        val activeId = prefs[Keys.ACTIVE_PROFILE_ID] ?: profiles.first().id
        val resolvedActive = profiles.firstOrNull { it.id == activeId } ?: profiles.first()

        AppSettings(
            parentalEnabled = prefs[Keys.PARENTAL_ENABLED] ?: false,
            parentalPinHash = prefs[Keys.PARENTAL_PIN_HASH] ?: "",
            kidsModeEnabled = prefs[Keys.KIDS_MODE_ENABLED] ?: false,
            lockedGroups = prefs[Keys.LOCKED_GROUPS] ?: emptySet(),
            playerMode = mode,
            preferredExternalPackage = prefs[Keys.PREFERRED_EXTERNAL_PACKAGE] ?: "",
            profileName = prefs[Keys.PROFILE_NAME] ?: resolvedActive.name,
            activeProfileId = resolvedActive.id,
            profiles = profiles
        )
    }

    suspend fun selectProfile(profile: UserProfile) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_PROFILE_ID] = profile.id
            prefs[Keys.PROFILE_NAME] = profile.name
            if (profile.isKids) {
                prefs[Keys.KIDS_MODE_ENABLED] = true
                prefs[Keys.PARENTAL_ENABLED] = true
            } else {
                prefs[Keys.KIDS_MODE_ENABLED] = false
            }
        }
    }

    suspend fun addProfile(name: String, avatarIndex: Int, isKids: Boolean): UserProfile {
        val cleanName = name.trim().ifEmpty { "Viewer" }
        val newProfile = UserProfile(
            id = "profile_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            avatarIndex = avatarIndex,
            isKids = isKids
        )
        context.settingsDataStore.edit { prefs ->
            val list = parseProfiles(prefs[Keys.PROFILES_JSON]).toMutableList()
            list.add(newProfile)
            prefs[Keys.PROFILES_JSON] = serializeProfiles(list)
        }
        return newProfile
    }

    suspend fun updateProfile(updated: UserProfile) {
        context.settingsDataStore.edit { prefs ->
            val list = parseProfiles(prefs[Keys.PROFILES_JSON]).map { existing ->
                if (existing.id == updated.id) {
                    updated.copy(name = updated.name.trim().ifEmpty { existing.name })
                } else {
                    existing
                }
            }
            prefs[Keys.PROFILES_JSON] = serializeProfiles(list)
            if (prefs[Keys.ACTIVE_PROFILE_ID] == updated.id) {
                prefs[Keys.PROFILE_NAME] = updated.name.trim().ifEmpty { updated.name }
            }
        }
    }

    suspend fun deleteProfile(profileId: String) {
        context.settingsDataStore.edit { prefs ->
            val list = parseProfiles(prefs[Keys.PROFILES_JSON]).toMutableList()
            if (list.size <= 1) return@edit
            list.removeAll { it.id == profileId }
            prefs[Keys.PROFILES_JSON] = serializeProfiles(list)
            if (prefs[Keys.ACTIVE_PROFILE_ID] == profileId) {
                val fallback = list.first()
                prefs[Keys.ACTIVE_PROFILE_ID] = fallback.id
                prefs[Keys.PROFILE_NAME] = fallback.name
            }
        }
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
        val trimmed = name.trim().ifEmpty { "Main Profile" }
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.PROFILE_NAME] = trimmed
            val activeId = prefs[Keys.ACTIVE_PROFILE_ID] ?: "main"
            val updatedList = parseProfiles(prefs[Keys.PROFILES_JSON]).map {
                if (it.id == activeId) it.copy(name = trimmed) else it
            }
            prefs[Keys.PROFILES_JSON] = serializeProfiles(updatedList)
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

    private fun parseProfiles(rawJson: String?): List<UserProfile> {
        if (rawJson.isNullOrBlank()) return defaultUserProfiles()
        return runCatching {
            val arr = JSONArray(rawJson)
            val parsed = mutableListOf<UserProfile>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val name = obj.optString("name").trim()
                if (id.isNotBlank() && name.isNotBlank()) {
                    parsed.add(
                        UserProfile(
                            id = id,
                            name = name,
                            avatarIndex = obj.optInt("avatarIndex", i % 6),
                            isKids = obj.optBoolean("isKids", false)
                        )
                    )
                }
            }
            if (parsed.isEmpty()) defaultUserProfiles() else parsed
        }.getOrElse { defaultUserProfiles() }
    }

    private fun serializeProfiles(profiles: List<UserProfile>): String {
        val arr = JSONArray()
        profiles.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("avatarIndex", p.avatarIndex)
                    put("isKids", p.isKids)
                }
            )
        }
        return arr.toString()
    }
}
