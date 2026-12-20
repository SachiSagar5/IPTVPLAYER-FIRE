package com.example.data.backup

import com.example.data.model.AppSettings
import com.example.data.model.PlayerMode
import com.example.data.model.PlaylistEntity
import com.example.data.model.PlaylistSourceType
import com.example.data.model.UserProfile
import com.example.data.model.defaultUserProfiles
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure, unit-testable scheduling policy for automatic background playlist & MAC portal refreshes.
 */
object AutoRefreshPolicy {
    val supportedIntervalsHours: List<Int> = listOf(0, 12, 24, 72, 168)

    fun labelForHours(hours: Int): String = when {
        hours <= 0 -> "Off"
        hours == 12 -> "Every 12 Hours"
        hours == 24 -> "Daily (24h)"
        hours == 72 -> "Every 3 Days"
        hours == 168 -> "Weekly"
        else -> "Every ${hours}h"
    }

    fun isRefreshableSource(playlist: PlaylistEntity): Boolean {
        if (!playlist.isActive || playlist.isBuiltIn) return false
        if (playlist.sourceType == PlaylistSourceType.STALKER_PORTAL) return playlist.sourceUrl.isNotBlank()
        return playlist.sourceUrl.startsWith("http://", ignoreCase = true) ||
            playlist.sourceUrl.startsWith("https://", ignoreCase = true)
    }

    fun findDuePlaylists(
        playlists: List<PlaylistEntity>,
        intervalHours: Int,
        nowMs: Long
    ): List<PlaylistEntity> {
        if (intervalHours <= 0) return emptyList()
        val thresholdMs = intervalHours.toLong() * 3_600_000L
        return playlists.filter { playlist ->
            isRefreshableSource(playlist) && (nowMs - playlist.lastUpdated) >= thresholdMs
        }
    }
}

data class BackupFavoriteEntry(
    val sourceType: PlaylistSourceType,
    val sourceUrl: String,
    val macAddress: String,
    val titleLower: String
)

data class BackupPayload(
    val schemaVersion: Int,
    val exportedAtMs: Long,
    val playlists: List<PlaylistEntity>,
    val settings: AppSettings,
    val portableFavorites: List<BackupFavoriteEntry>
)

data class BackupExportSummary(
    val savedLocation: String,
    val playlistCount: Int,
    val favoriteCount: Int,
    val pinnedGroupsCount: Int,
    val hiddenGroupsCount: Int
)

data class BackupRestoreSummary(
    val addedPlaylists: Int,
    val existingPlaylists: Int,
    val restoredFavorites: Int,
    val restoredPinnedGroups: Int,
    val restoredHiddenGroups: Int,
    val newlyAddedPlaylistIds: List<Long>
)

/**
 * Versioned JSON serializer/deserializer for StreamFlix portals, favorite channels,
 * category group rules (pinned/hidden/locked), viewer profiles, and playback preferences.
 */
object StreamFlixBackupManager {
    const val BACKUP_SCHEMA_VERSION = 1

    fun buildSuggestedFileName(nowMs: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date(nowMs))
        return "StreamFlix_Backup_$stamp.json"
    }

    fun playlistMatchKey(
        sourceType: PlaylistSourceType,
        sourceUrl: String,
        macAddress: String
    ): String {
        val cleanUrl = sourceUrl.trim().lowercase(Locale.ROOT).trimEnd('/')
        val cleanMac = macAddress.trim().uppercase(Locale.ROOT)
        return "${sourceType.name}|$cleanUrl|$cleanMac"
    }

    fun serializeBackup(
        playlists: List<PlaylistEntity>,
        settings: AppSettings,
        exportedAtMs: Long = System.currentTimeMillis()
    ): String {
        val playlistsById = playlists.associateBy { it.id }

        val root = JSONObject().apply {
            put("app", "StreamFlix")
            put("schemaVersion", BACKUP_SCHEMA_VERSION)
            put("exportedAtMs", exportedAtMs)

            // 1. Playlists / MAC Portals
            val playlistsArr = JSONArray()
            playlists.filterNot { it.isBuiltIn }.forEach { p ->
                playlistsArr.put(
                    JSONObject().apply {
                        put("name", p.name)
                        put("sourceUrl", p.sourceUrl)
                        put("sourceType", p.sourceType.name)
                        put("macAddress", p.macAddress)
                        put("serialNumber", p.serialNumber)
                        put("deviceId1", p.deviceId1)
                        put("deviceId2", p.deviceId2)
                        put("portalEndpoint", p.portalEndpoint)
                        put("isActive", p.isActive)
                    }
                )
            }
            put("playlists", playlistsArr)

            // 2. Portable Favorite Channel Entries (survive new auto-increment playlist IDs on another device!)
            val favEntriesArr = JSONArray()
            settings.favoriteChannelKeys.forEach { rawKey ->
                val sep = rawKey.indexOf(':')
                if (sep > 0) {
                    val pId = rawKey.substring(0, sep).toLongOrNull()
                    val titleLower = rawKey.substring(sep + 1).trim().lowercase(Locale.ROOT)
                    val playlist = pId?.let { playlistsById[it] }
                    if (playlist != null && titleLower.isNotEmpty()) {
                        favEntriesArr.put(
                            JSONObject().apply {
                                put("sourceType", playlist.sourceType.name)
                                put("sourceUrl", playlist.sourceUrl)
                                put("macAddress", playlist.macAddress)
                                put("titleLower", titleLower)
                            }
                        )
                    }
                }
            }
            put("portableFavorites", favEntriesArr)

            // 3. Settings, Profiles & Category Preferences
            put(
                "settings",
                JSONObject().apply {
                    put("parentalEnabled", settings.parentalEnabled)
                    put("parentalPinHash", settings.parentalPinHash)
                    put("kidsModeEnabled", settings.kidsModeEnabled)
                    put("lockedGroups", toJsonArray(settings.lockedGroups))
                    put("playerMode", settings.playerMode.name)
                    put("preferredExternalPackage", settings.preferredExternalPackage)
                    put("profileName", settings.profileName)
                    put("activeProfileId", settings.activeProfileId)
                    put("favoriteChannelKeys", toJsonArray(settings.favoriteChannelKeys))
                    put("hiddenCategories", toJsonArray(settings.hiddenCategories))
                    put("pinnedCategories", toJsonArray(settings.pinnedCategories))
                    put("autoPlayNextEpisode", settings.autoPlayNextEpisode)
                    put("autoRefreshIntervalHours", settings.autoRefreshIntervalHours)
                    put("updateRepoSlug", settings.updateRepoSlug)
                    put("autoCheckUpdates", settings.autoCheckUpdates)

                    val profilesArr = JSONArray()
                    settings.profiles.forEach { profile ->
                        profilesArr.put(
                            JSONObject().apply {
                                put("id", profile.id)
                                put("name", profile.name)
                                put("avatarIndex", profile.avatarIndex)
                                put("isKids", profile.isKids)
                            }
                        )
                    }
                    put("profiles", profilesArr)
                }
            )
        }
        return root.toString(2)
    }

    fun parseBackup(jsonText: String): Result<BackupPayload> = runCatching {
        val clean = jsonText.trim().removePrefix("\uFEFF")
        require(clean.startsWith("{")) { "Selected file is not a valid StreamFlix JSON backup." }
        val root = JSONObject(clean)
        val appTag = root.optString("app")
        require(appTag.equals("StreamFlix", ignoreCase = true) || root.has("settings") || root.has("playlists")) {
            "Unrecognized backup format. Please choose a StreamFlix backup .json file."
        }

        val schemaVersion = root.optInt("schemaVersion", 1)
        val exportedAtMs = root.optLong("exportedAtMs", 0L)

        val playlists = mutableListOf<PlaylistEntity>()
        val playlistsArr = root.optJSONArray("playlists")
        if (playlistsArr != null) {
            for (i in 0 until playlistsArr.length()) {
                val obj = playlistsArr.optJSONObject(i) ?: continue
                val sourceUrl = obj.optString("sourceUrl").trim()
                if (sourceUrl.isBlank()) continue
                val sourceType = runCatching {
                    PlaylistSourceType.valueOf(obj.optString("sourceType", PlaylistSourceType.M3U.name))
                }.getOrDefault(PlaylistSourceType.M3U)
                playlists.add(
                    PlaylistEntity(
                        id = 0L,
                        name = obj.optString("name").trim().ifEmpty { "Restored Source" },
                        sourceUrl = sourceUrl,
                        sourceType = sourceType,
                        macAddress = obj.optString("macAddress").trim(),
                        serialNumber = obj.optString("serialNumber").trim(),
                        deviceId1 = obj.optString("deviceId1").trim(),
                        deviceId2 = obj.optString("deviceId2").trim(),
                        portalEndpoint = obj.optString("portalEndpoint").trim(),
                        isBuiltIn = false,
                        isActive = obj.optBoolean("isActive", true),
                        itemCount = 0,
                        lastUpdated = 0L
                    )
                )
            }
        }

        val portableFavs = mutableListOf<BackupFavoriteEntry>()
        val favArr = root.optJSONArray("portableFavorites")
        if (favArr != null) {
            for (i in 0 until favArr.length()) {
                val obj = favArr.optJSONObject(i) ?: continue
                val sourceUrl = obj.optString("sourceUrl").trim()
                val titleLower = obj.optString("titleLower").trim().lowercase(Locale.ROOT)
                if (sourceUrl.isBlank() || titleLower.isBlank()) continue
                val sourceType = runCatching {
                    PlaylistSourceType.valueOf(obj.optString("sourceType", PlaylistSourceType.M3U.name))
                }.getOrDefault(PlaylistSourceType.M3U)
                portableFavs.add(
                    BackupFavoriteEntry(
                        sourceType = sourceType,
                        sourceUrl = sourceUrl,
                        macAddress = obj.optString("macAddress").trim(),
                        titleLower = titleLower
                    )
                )
            }
        }

        val sObj = root.optJSONObject("settings")
        val settings = if (sObj != null) {
            val profiles = parseProfiles(sObj.optJSONArray("profiles"))
            val activeId = sObj.optString("activeProfileId", profiles.first().id)
            val resolvedActive = profiles.firstOrNull { it.id == activeId } ?: profiles.first()
            val playerMode = runCatching {
                PlayerMode.valueOf(sObj.optString("playerMode", PlayerMode.BUILT_IN.name))
            }.getOrDefault(PlayerMode.BUILT_IN)

            AppSettings(
                parentalEnabled = sObj.optBoolean("parentalEnabled", false),
                parentalPinHash = sObj.optString("parentalPinHash", ""),
                kidsModeEnabled = sObj.optBoolean("kidsModeEnabled", false),
                lockedGroups = readStringSet(sObj.optJSONArray("lockedGroups")),
                playerMode = playerMode,
                preferredExternalPackage = sObj.optString("preferredExternalPackage", ""),
                profileName = sObj.optString("profileName", resolvedActive.name).ifBlank { resolvedActive.name },
                activeProfileId = resolvedActive.id,
                profiles = profiles,
                favoriteChannelKeys = readStringSet(sObj.optJSONArray("favoriteChannelKeys")),
                hiddenCategories = readStringSet(sObj.optJSONArray("hiddenCategories")),
                pinnedCategories = readStringList(sObj.optJSONArray("pinnedCategories")),
                autoPlayNextEpisode = sObj.optBoolean("autoPlayNextEpisode", true),
                autoRefreshIntervalHours = sObj.optInt("autoRefreshIntervalHours", 24).coerceAtLeast(0),
                updateRepoSlug = sObj.optString("updateRepoSlug", "").trim()
                    .ifBlank { com.example.data.update.GitAppUpdater.DEFAULT_UPDATE_REPO_SLUG },
                autoCheckUpdates = sObj.optBoolean("autoCheckUpdates", true)
            )
        } else {
            AppSettings()
        }

        BackupPayload(
            schemaVersion = schemaVersion,
            exportedAtMs = exportedAtMs,
            playlists = playlists,
            settings = settings,
            portableFavorites = portableFavs
        )
    }

    /**
     * Remaps portable favorite channel entries onto the restored/existing Room playlist IDs.
     */
    fun remapFavoriteKeys(
        portableEntries: List<BackupFavoriteEntry>,
        fallbackRawKeys: Set<String>,
        playlistIdByMatchKey: Map<String, Long>
    ): Set<String> {
        if (portableEntries.isEmpty()) return fallbackRawKeys
        val mapped = LinkedHashSet<String>(portableEntries.size)
        for (entry in portableEntries) {
            val key = playlistMatchKey(entry.sourceType, entry.sourceUrl, entry.macAddress)
            val targetId = playlistIdByMatchKey[key]
            if (targetId != null) {
                mapped.add("$targetId:${entry.titleLower}")
            }
        }
        return if (mapped.isNotEmpty()) mapped else fallbackRawKeys
    }

    private fun toJsonArray(items: Collection<String>): JSONArray {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        return arr
    }

    private fun readStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val result = ArrayList<String>(arr.length())
        for (i in 0 until arr.length()) {
            val v = arr.optString(i).trim()
            if (v.isNotEmpty() && v !in result) result.add(v)
        }
        return result
    }

    private fun readStringSet(arr: JSONArray?): Set<String> {
        if (arr == null) return emptySet()
        val result = LinkedHashSet<String>(arr.length())
        for (i in 0 until arr.length()) {
            val v = arr.optString(i).trim()
            if (v.isNotEmpty()) result.add(v)
        }
        return result
    }

    private fun parseProfiles(arr: JSONArray?): List<UserProfile> {
        if (arr == null || arr.length() == 0) return defaultUserProfiles()
        val parsed = ArrayList<UserProfile>(arr.length())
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
        return parsed.ifEmpty { defaultUserProfiles() }
    }
}
