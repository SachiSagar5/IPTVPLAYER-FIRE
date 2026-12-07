package com.example.data.model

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
    STALKER_PORTAL
}

enum class PlayerMode(val label: String, val subtitle: String) {
    BUILT_IN("Built-in ExoPlayer", "Netflix-style fullscreen player with Fire TV remote controls"),
    ALWAYS_ASK("Always Ask", "Choose between built-in player or an installed external player"),
    EXTERNAL_PREFERRED("External Player", "Launch streams directly in your preferred external video app")
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val sourceUrl: String,
    val sourceType: PlaylistSourceType = PlaylistSourceType.M3U,
    val macAddress: String = "",
    val portalEndpoint: String = "",
    val isBuiltIn: Boolean = false,
    val itemCount: Int = 0,
    val lastUpdated: Long = System.currentTimeMillis(),
    val isActive: Boolean = true
)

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
    val addedAt: Long = System.currentTimeMillis()
) {
    val progressFraction: Float
        get() = if (durationMs > 0L && lastPositionMs > 0L) {
            (lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val isStalkerDynamicLink: Boolean
        get() = stalkerCmd.isNotBlank() && stalkerType.isNotBlank()
}

data class SeriesGroup(
    val seriesName: String,
    val groupTitle: String,
    val posterUrl: String,
    val year: String,
    val ratingLabel: String,
    val description: String,
    val isAdult: Boolean,
    val isInWatchlist: Boolean,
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
}

data class ExternalPlayerInfo(
    val id: String,
    val displayName: String,
    val packageName: String?,
    val tagline: String,
    val isInstalled: Boolean = false
)

data class AppSettings(
    val parentalEnabled: Boolean = false,
    val parentalPinHash: String = "",
    val kidsModeEnabled: Boolean = false,
    val lockedGroups: Set<String> = emptySet(),
    val playerMode: PlayerMode = PlayerMode.BUILT_IN,
    val preferredExternalPackage: String = "",
    val profileName: String = "Main Profile"
) {
    val hasPinConfigured: Boolean get() = parentalPinHash.isNotEmpty()
}
