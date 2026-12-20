package com.example.data.model

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class ContentType {
    LIVE_TV,
    MOVIE,
    SERIES
}

enum class PlaylistSourceType {
    M3U,
    STALKER_PORTAL,
    JIOTV
}

enum class PlayerMode(val label: String, val subtitle: String) {
    BUILT_IN("Built-in ExoPlayer", "Netflix-style fullscreen player with Fire TV remote controls"),
    ALWAYS_ASK("Always Ask", "Choose between built-in player or an installed external player"),
    EXTERNAL_PREFERRED("External Player", "Launch streams directly in your preferred external video app")
}

@Immutable
@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val sourceUrl: String,
    val sourceType: PlaylistSourceType = PlaylistSourceType.M3U,
    val macAddress: String = "",
    val serialNumber: String = "",
    val deviceId1: String = "",
    val deviceId2: String = "",
    val portalEndpoint: String = "",
    val isBuiltIn: Boolean = false,
    val itemCount: Int = 0,
    val lastUpdated: Long = System.currentTimeMillis(),
    val isActive: Boolean = true
)

@Immutable
@Entity(
    tableName = "media_items",
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["playlistId"]),
        Index(value = ["contentType"]),
        Index(value = ["groupTitle"]),
        Index(value = ["isInWatchlist"])
    ]
)
data class MediaItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val playlistId: Long,
    val title: String,
    val streamUrl: String,
    val logoUrl: String = "",
    val groupTitle: String = "General",
    val tvgId: String = "",
    val channelNumber: Int = 0,
    val contentType: ContentType = ContentType.LIVE_TV,
    val seriesName: String = "",
    val seasonNumber: Int = 1,
    val episodeNumber: Int = 1,
    val year: String = "",
    val ratingLabel: String = "HD",
    val description: String = "",
    val isAdult: Boolean = false,
    val isInWatchlist: Boolean = false,
    val lastPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val lastWatchedAt: Long = 0L,
    val userAgent: String = "",
    val stalkerCmd: String = "",
    val stalkerType: String = "",
    val stalkerMovieId: String = "",
    val stalkerSeasonId: String = "",
    val stalkerSeriesParam: String = "",
    val extraHeaders: String = "",
    val addedAt: Long = System.currentTimeMillis()
) {
    val progressFraction: Float
        get() = if (durationMs > 0L && lastPositionMs > 0L) {
            (lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val hasResumePosition: Boolean
        get() = contentType != ContentType.LIVE_TV && lastPositionMs > 1000L

    val isJioTvChannel: Boolean
        get() = stalkerType.equals("jiotv", ignoreCase = true) && stalkerMovieId.isNotBlank()

    val isStalkerDynamicLink: Boolean
        get() = !isJioTvChannel && stalkerType.isNotBlank() && (stalkerCmd.isNotBlank() || stalkerMovieId.isNotBlank())

    val channelLanguage: String
        get() = if (isJioTvChannel) stalkerSeasonId else ""

    /** Stable cross-refresh key for favorite Live TV channels so favorites persist across portal syncs. */
    fun favoriteChannelKey(): String = "${playlistId}:${title.trim().lowercase()}"

    fun formattedResumeTime(): String = formatTimeCompact(lastPositionMs)

    fun formattedRemainingTime(): String {
        val remaining = (durationMs - lastPositionMs).coerceAtLeast(0L)
        if (remaining <= 0L) return ""
        val mins = (remaining / 60_000L).coerceAtLeast(1L)
        return if (mins >= 60L) {
            "${mins / 60L}h ${mins % 60L}m left"
        } else {
            "${mins}m left"
        }
    }
}

fun formatTimeCompact(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0L) {
        "%d:%02d:%02d".format(hrs, mins, secs)
    } else {
        "%02d:%02d".format(mins, secs)
    }
}

@Immutable
data class SeriesGroup(
    val seriesName: String,
    val groupTitle: String,
    val posterUrl: String,
    val year: String,
    val ratingLabel: String,
    val description: String,
    val isAdult: Boolean,
    val isInWatchlist: Boolean,
    val playlistId: Long = 0L,
    val stalkerSeriesId: String = "",
    val episodes: List<MediaItemEntity>
) {
    val seasons: Map<Int, List<MediaItemEntity>>
        get() = episodes.groupBy { it.seasonNumber }
            .toSortedMap()
            .mapValues { (_, list) -> list.sortedBy { it.episodeNumber } }

    val primaryEpisode: MediaItemEntity
        get() = episodes.maxByOrNull { it.lastWatchedAt }
            ?.takeIf { it.lastWatchedAt > 0L }
            ?: episodes.minWithOrNull(compareBy<MediaItemEntity> { it.seasonNumber }.thenBy { it.episodeNumber })
            ?: episodes.first()

    val hasResumeProgress: Boolean
        get() = episodes.any { it.hasResumePosition }
}

@Immutable
data class ExternalPlayerInfo(
    val id: String,
    val displayName: String,
    val packageName: String?,
    val tagline: String,
    val isInstalled: Boolean = false
)

@Immutable
data class UserProfile(
    val id: String,
    val name: String,
    val avatarIndex: Int = 0,
    val isKids: Boolean = false
)

fun defaultUserProfiles(): List<UserProfile> = listOf(
    UserProfile(id = "family", name = "Family", avatarIndex = 1, isKids = false),
    UserProfile(id = "kids", name = "Kids", avatarIndex = 3, isKids = true)
)

@Immutable
data class AppSettings(
    val parentalEnabled: Boolean = false,
    val parentalPinHash: String = "",
    val kidsModeEnabled: Boolean = false,
    val lockedGroups: Set<String> = emptySet(),
    val playerMode: PlayerMode = PlayerMode.BUILT_IN,
    val preferredExternalPackage: String = "",
    val profileName: String = "Family",
    val activeProfileId: String = "family",
    val profiles: List<UserProfile> = defaultUserProfiles(),
    val favoriteChannelKeys: Set<String> = emptySet(),
    val hiddenCategories: Set<String> = emptySet(),
    val pinnedCategories: List<String> = emptyList(),
    val autoPlayNextEpisode: Boolean = true,
    val autoRefreshIntervalHours: Int = 24,
    val updateRepoSlug: String = com.example.data.update.GitAppUpdater.DEFAULT_UPDATE_REPO_SLUG,
    val autoCheckUpdates: Boolean = true,
    val skippedUpdateTag: String = ""
) {
    val hasPinConfigured: Boolean get() = parentalPinHash.isNotEmpty()
    val activeProfile: UserProfile
        get() = profiles.firstOrNull { it.id == activeProfileId }
            ?: profiles.firstOrNull()
            ?: defaultUserProfiles().first()
}

/**
 * Prioritizes Kannada channels, movies, series, and category groups to appear first
 * across Home, Live TV, Movies, Series, and Search.
 */
object CatalogPriority {
    private val kannadaCodeRegex = Regex(
        """(^|[\s|\-:/(\[_])(kan|kn|knd)($|[\s|\-:/)\]_])""",
        RegexOption.IGNORE_CASE
    )

    private val kannadaKeywords = listOf(
        "kannada",
        "sandalwood",
        "karnataka",
        "ಕನ್ನಡ",
        "udaya",
        "suvarna",
        "colors kannada",
        "zee kannada",
        "star suvarna",
        "tv9 kannada",
        "public tv",
        "public music",
        "public movies",
        "kasthuri",
        "kasturi",
        "dd chandana",
        "chandana",
        "sirikannada",
        "siri kannada",
        "chintu tv",
        "newsfirst kannada",
        "news18 kannada",
        "vistara news",
        "power tv",
        "dighvijay"
    )

    fun isKannadaText(text: String): Boolean {
        if (text.isBlank()) return false
        val lower = text.lowercase()
        if (kannadaKeywords.any { lower.contains(it) }) return true
        return kannadaCodeRegex.containsMatchIn(text)
    }

    fun isKannadaGroup(groupTitle: String): Boolean = isKannadaText(groupTitle)

    fun isKannadaItem(item: MediaItemEntity): Boolean =
        isKannadaText(item.groupTitle) ||
            isKannadaText(item.title) ||
            isKannadaText(item.seriesName) ||
            isKannadaText(item.tvgId)

    fun isKannadaSeries(series: SeriesGroup): Boolean =
        isKannadaText(series.groupTitle) ||
            isKannadaText(series.seriesName) ||
            series.episodes.any { isKannadaText(it.title) }

    fun itemPriorityRank(item: MediaItemEntity): Int = when {
        isKannadaGroup(item.groupTitle) -> 0
        isKannadaItem(item) -> 1
        else -> 2
    }

    fun sortItemsKannadaFirst(items: List<MediaItemEntity>): List<MediaItemEntity> {
        if (items.size <= 1) return items
        val groupCache = HashMap<String, Boolean>(64)
        val ranks = IntArray(items.size)
        for (i in items.indices) {
            val item = items[i]
            val groupMatch = groupCache.getOrPut(item.groupTitle) { isKannadaGroup(item.groupTitle) }
            ranks[i] = when {
                groupMatch -> 0
                isKannadaText(item.title) || isKannadaText(item.seriesName) || isKannadaText(item.tvgId) -> 1
                else -> 2
            }
        }
        val order = Array(items.size) { it }
        order.sortWith(compareBy { ranks[it] })
        return ArrayList<MediaItemEntity>(items.size).apply {
            for (idx in order) add(items[idx])
        }
    }

    fun sortCategoriesKannadaFirst(categories: List<String>): List<String> =
        categories.sortedWith(
            compareBy<String> { if (isKannadaGroup(it)) 0 else 1 }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it }
        )

    /**
     * Orders categories with user-pinned categories first (preserving exact user order),
     * followed by Kannada groups, then alphabetical.
     */
    fun sortCategoriesWithPins(
        categories: List<String>,
        pinnedCategories: List<String>
    ): List<String> {
        if (pinnedCategories.isEmpty()) return sortCategoriesKannadaFirst(categories)
        val pinIndexMap = pinnedCategories.withIndex().associate { (idx, name) -> name to idx }
        return categories.sortedWith(
            compareBy<String> { pinIndexMap[it] ?: Int.MAX_VALUE }
                .thenBy { if (isKannadaGroup(it)) 0 else 1 }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it }
        )
    }

    /**
     * Filters out user-hidden categories and applies pinned + Kannada-first ordering.
     */
    fun sortAndFilterCategories(
        categories: List<String>,
        hiddenCategories: Set<String>,
        pinnedCategories: List<String>
    ): List<String> {
        val visible = if (hiddenCategories.isEmpty()) {
            categories
        } else {
            categories.filterNot { it in hiddenCategories }
        }
        return sortCategoriesWithPins(visible, pinnedCategories)
    }

    fun sortSeriesKannadaFirst(seriesList: List<SeriesGroup>): List<SeriesGroup> {
        if (seriesList.size <= 1) return seriesList
        val groupCache = HashMap<String, Boolean>(64)
        val ranks = HashMap<String, Int>(seriesList.size)
        for (series in seriesList) {
            val groupMatch = groupCache.getOrPut(series.groupTitle) { isKannadaGroup(series.groupTitle) }
            ranks[series.seriesName] = when {
                groupMatch -> 0
                isKannadaText(series.seriesName) || series.episodes.any { isKannadaText(it.title) } -> 1
                else -> 2
            }
        }
        return seriesList.sortedWith(
            compareBy<SeriesGroup> { ranks[it.seriesName] ?: 2 }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.seriesName }
        )
    }
}
