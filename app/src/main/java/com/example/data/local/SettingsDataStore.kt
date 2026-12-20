package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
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
        val FAVORITE_CHANNEL_KEYS = stringSetPreferencesKey("favorite_channel_keys")
        val HIDDEN_CATEGORIES = stringSetPreferencesKey("hidden_categories")
        val PINNED_CATEGORIES_JSON = stringPreferencesKey("pinned_categories_json")
        val AUTO_PLAY_NEXT_EPISODE = booleanPreferencesKey("auto_play_next_episode")
        val AUTO_REFRESH_INTERVAL_HOURS = intPreferencesKey("auto_refresh_interval_hours")
        val UPDATE_REPO_SLUG = stringPreferencesKey("update_repo_slug")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val SKIPPED_UPDATE_TAG = stringPreferencesKey("skipped_update_tag")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val modeName = prefs[Keys.PLAYER_MODE] ?: PlayerMode.BUILT_IN.name
        val mode = runCatching { PlayerMode.valueOf(modeName) }.getOrDefault(PlayerMode.BUILT_IN)
        val profiles = parseProfiles(prefs[Keys.PROFILES_JSON])
        val storedActiveId = prefs[Keys.ACTIVE_PROFILE_ID]
        val matchedActive = profiles.firstOrNull { it.id == storedActiveId }
        val resolvedActive = matchedActive ?: profiles.first()
        val resolvedProfileName = if (matchedActive != null) {
            prefs[Keys.PROFILE_NAME]?.takeIf { it.isNotBlank() } ?: resolvedActive.name
        } else {
            resolvedActive.name
        }

        AppSettings(
            parentalEnabled = prefs[Keys.PARENTAL_ENABLED] ?: false,
            parentalPinHash = prefs[Keys.PARENTAL_PIN_HASH] ?: "",
            kidsModeEnabled = prefs[Keys.KIDS_MODE_ENABLED] ?: false,
            lockedGroups = prefs[Keys.LOCKED_GROUPS] ?: emptySet(),
            playerMode = mode,
            preferredExternalPackage = prefs[Keys.PREFERRED_EXTERNAL_PACKAGE] ?: "",
            profileName = resolvedProfileName,
            activeProfileId = resolvedActive.id,
            profiles = profiles,
            favoriteChannelKeys = prefs[Keys.FAVORITE_CHANNEL_KEYS] ?: emptySet(),
            hiddenCategories = prefs[Keys.HIDDEN_CATEGORIES] ?: emptySet(),
            pinnedCategories = parseStringList(prefs[Keys.PINNED_CATEGORIES_JSON]),
            autoPlayNextEpisode = prefs[Keys.AUTO_PLAY_NEXT_EPISODE] ?: true,
            autoRefreshIntervalHours = prefs[Keys.AUTO_REFRESH_INTERVAL_HOURS] ?: 24,
            updateRepoSlug = prefs[Keys.UPDATE_REPO_SLUG]?.ifBlank { null }
                ?: com.example.data.update.GitAppUpdater.DEFAULT_UPDATE_REPO_SLUG,
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            skippedUpdateTag = prefs[Keys.SKIPPED_UPDATE_TAG] ?: ""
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
            if (list.size <= 2) return@edit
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
        val trimmed = name.trim().ifEmpty { "Family" }
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.PROFILE_NAME] = trimmed
            val activeId = prefs[Keys.ACTIVE_PROFILE_ID] ?: "family"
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
            val kept = parsed.filterNot { it.id == "main" || it.id == "cinema" }
            when {
                kept.size == 2 && kept.any { !it.isKids } && kept.any { it.isKids } -> kept
                kept.isNotEmpty() -> {
                    val hasFamily = kept.any { it.id == "family" }
                    val hasKids = kept.any { it.id == "kids" }
                    if (hasFamily && hasKids) kept.filter { it.id == "family" || it.id == "kids" }
                    else defaultUserProfiles()
                }
                else -> defaultUserProfiles()
            }
        }.getOrElse { defaultUserProfiles() }
    }

    suspend fun toggleFavoriteChannel(channelKey: String): Boolean {
        var added = false
        context.settingsDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_CHANNEL_KEYS]?.toMutableSet() ?: mutableSetOf()
            if (channelKey in current) {
                current.remove(channelKey)
                added = false
            } else {
                current.add(channelKey)
                added = true
            }
            prefs[Keys.FAVORITE_CHANNEL_KEYS] = current
        }
        return added
    }

    suspend fun toggleHiddenCategory(category: String) {
        context.settingsDataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_CATEGORIES]?.toMutableSet() ?: mutableSetOf()
            if (category in current) {
                current.remove(category)
            } else {
                current.add(category)
            }
            prefs[Keys.HIDDEN_CATEGORIES] = current
        }
    }

    suspend fun updateHiddenCategories(transform: (Set<String>) -> Set<String>) {
        context.settingsDataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_CATEGORIES] ?: emptySet()
            prefs[Keys.HIDDEN_CATEGORIES] = transform(current)
        }
    }

    suspend fun togglePinnedCategory(category: String) {
        context.settingsDataStore.edit { prefs ->
            val list = parseStringList(prefs[Keys.PINNED_CATEGORIES_JSON]).toMutableList()
            if (category in list) {
                list.remove(category)
            } else {
                list.add(category)
                // Automatically unhide a category when user explicitly pins it
                val hidden = prefs[Keys.HIDDEN_CATEGORIES]?.toMutableSet()
                if (hidden != null && hidden.remove(category)) {
                    prefs[Keys.HIDDEN_CATEGORIES] = hidden
                }
            }
            prefs[Keys.PINNED_CATEGORIES_JSON] = serializeStringList(list)
        }
    }

    suspend fun movePinnedCategory(category: String, delta: Int) {
        context.settingsDataStore.edit { prefs ->
            val list = parseStringList(prefs[Keys.PINNED_CATEGORIES_JSON]).toMutableList()
            val idx = list.indexOf(category)
            if (idx == -1) return@edit
            val targetIdx = (idx + delta).coerceIn(0, list.lastIndex)
            if (targetIdx != idx) {
                list.removeAt(idx)
                list.add(targetIdx, category)
                prefs[Keys.PINNED_CATEGORIES_JSON] = serializeStringList(list)
            }
        }
    }

    suspend fun resetCategoryPreferences() {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.HIDDEN_CATEGORIES] = emptySet()
            prefs[Keys.PINNED_CATEGORIES_JSON] = "[]"
        }
    }

    suspend fun setAutoPlayNextEpisode(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.AUTO_PLAY_NEXT_EPISODE] = enabled
        }
    }

    suspend fun setAutoRefreshIntervalHours(hours: Int) {
        val safeHours = hours.coerceAtLeast(0)
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.AUTO_REFRESH_INTERVAL_HOURS] = safeHours
        }
    }

    suspend fun setUpdateRepoSlug(slug: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.UPDATE_REPO_SLUG] = slug.trim()
        }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.AUTO_CHECK_UPDATES] = enabled
        }
    }

    suspend fun setSkippedUpdateTag(tag: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.SKIPPED_UPDATE_TAG] = tag.trim()
        }
    }

    suspend fun restoreBackupSettings(
        settings: AppSettings,
        remappedFavoriteKeys: Set<String>
    ) {
        val safeProfiles = settings.profiles.ifEmpty { defaultUserProfiles() }
        val activeProfile = safeProfiles.firstOrNull { it.id == settings.activeProfileId } ?: safeProfiles.first()
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.PARENTAL_ENABLED] = settings.parentalEnabled
            prefs[Keys.PARENTAL_PIN_HASH] = settings.parentalPinHash
            prefs[Keys.KIDS_MODE_ENABLED] = settings.kidsModeEnabled
            prefs[Keys.LOCKED_GROUPS] = settings.lockedGroups
            prefs[Keys.PLAYER_MODE] = settings.playerMode.name
            prefs[Keys.PREFERRED_EXTERNAL_PACKAGE] = settings.preferredExternalPackage
            prefs[Keys.PROFILES_JSON] = serializeProfiles(safeProfiles)
            prefs[Keys.ACTIVE_PROFILE_ID] = activeProfile.id
            prefs[Keys.PROFILE_NAME] = settings.profileName.ifBlank { activeProfile.name }
            prefs[Keys.FAVORITE_CHANNEL_KEYS] = remappedFavoriteKeys
            prefs[Keys.HIDDEN_CATEGORIES] = settings.hiddenCategories
            prefs[Keys.PINNED_CATEGORIES_JSON] = serializeStringList(settings.pinnedCategories)
            prefs[Keys.AUTO_PLAY_NEXT_EPISODE] = settings.autoPlayNextEpisode
            prefs[Keys.AUTO_REFRESH_INTERVAL_HOURS] = settings.autoRefreshIntervalHours.coerceAtLeast(0)
            prefs[Keys.UPDATE_REPO_SLUG] = settings.updateRepoSlug.trim()
                .ifBlank { com.example.data.update.GitAppUpdater.DEFAULT_UPDATE_REPO_SLUG }
            prefs[Keys.AUTO_CHECK_UPDATES] = settings.autoCheckUpdates
        }
    }

    private fun parseStringList(rawJson: String?): List<String> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i).trim()
                    if (v.isNotEmpty() && v !in this) add(v)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeStringList(items: List<String>): String {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        return arr.toString()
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
