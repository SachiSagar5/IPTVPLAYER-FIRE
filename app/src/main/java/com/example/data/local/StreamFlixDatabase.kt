package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.example.data.model.ContentType
import com.example.data.model.MediaItemEntity
import com.example.data.model.PlaylistEntity
import com.example.data.model.PlaylistSourceType
import kotlinx.coroutines.flow.Flow

class ContentTypeConverters {
    @TypeConverter
    fun fromContentType(type: ContentType): String = type.name

    @TypeConverter
    fun toContentType(value: String): ContentType =
        runCatching { ContentType.valueOf(value) }.getOrDefault(ContentType.LIVE_TV)

    @TypeConverter
    fun fromPlaylistSourceType(type: PlaylistSourceType): String = type.name

    @TypeConverter
    fun toPlaylistSourceType(value: String): PlaylistSourceType =
        runCatching { PlaylistSourceType.valueOf(value) }.getOrDefault(PlaylistSourceType.M3U)
}

@Dao
interface StreamFlixDao {
    @Query("SELECT * FROM playlists ORDER BY lastUpdated DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists ORDER BY lastUpdated DESC")
    suspend fun getAllPlaylistsOnce(): List<PlaylistEntity>

    @Query("SELECT COUNT(*) FROM playlists")
    suspend fun getPlaylistCount(): Int

    @Query("SELECT * FROM playlists WHERE id = :playlistId")
    suspend fun getPlaylistById(playlistId: Long): PlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET isActive = :isActive WHERE id = :playlistId")
    suspend fun setPlaylistActive(playlistId: Long, isActive: Boolean)

    @Query("UPDATE playlists SET itemCount = :itemCount, lastUpdated = :updatedAt WHERE id = :playlistId")
    suspend fun updatePlaylistMeta(playlistId: Long, itemCount: Int, updatedAt: Long)

    @Query("UPDATE playlists SET portalEndpoint = :endpoint WHERE id = :playlistId")
    suspend fun updatePlaylistEndpoint(playlistId: Long, endpoint: String)

    @Query("UPDATE playlists SET serialNumber = :serialNumber, deviceId1 = :deviceId1, deviceId2 = :deviceId2 WHERE id = :playlistId")
    suspend fun updatePlaylistDeviceIdentity(
        playlistId: Long,
        serialNumber: String,
        deviceId1: String,
        deviceId2: String
    )

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("DELETE FROM playlists WHERE isBuiltIn = 1")
    suspend fun deleteBuiltInPlaylists()

    @Query(
        """
        SELECT m.* FROM media_items m
        INNER JOIN playlists p ON m.playlistId = p.id
        WHERE p.isActive = 1
        ORDER BY m.channelNumber ASC, m.id ASC
        """
    )
    fun observeActiveMediaItems(): Flow<List<MediaItemEntity>>

    @Query(
        """
        SELECT m.* FROM media_items m
        INNER JOIN playlists p ON m.playlistId = p.id
        WHERE p.isActive = 1 AND m.isInWatchlist = 1
        ORDER BY m.addedAt DESC, m.title ASC
        """
    )
    fun observeWatchlistItems(): Flow<List<MediaItemEntity>>

    @Query(
        """
        SELECT m.* FROM media_items m
        INNER JOIN playlists p ON m.playlistId = p.id
        WHERE p.isActive = 1 AND m.lastWatchedAt > 0 AND (m.contentType != 'LIVE_TV' AND m.lastPositionMs > 1000)
        ORDER BY m.lastWatchedAt DESC
        LIMIT 24
        """
    )
    fun observeContinueWatching(): Flow<List<MediaItemEntity>>

    @Query(
        """
        SELECT DISTINCT m.groupTitle FROM media_items m
        INNER JOIN playlists p ON m.playlistId = p.id
        WHERE p.isActive = 1
        ORDER BY m.groupTitle ASC
        """
    )
    fun observeActiveGroups(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMediaItems(items: List<MediaItemEntity>)

    @Query("DELETE FROM media_items WHERE playlistId = :playlistId")
    suspend fun deleteMediaItemsByPlaylist(playlistId: Long)

    @Query("DELETE FROM media_items WHERE playlistId = :playlistId AND seriesName = :seriesName AND contentType = 'SERIES'")
    suspend fun deleteSeriesEpisodes(playlistId: Long, seriesName: String)

    @Query("SELECT * FROM media_items WHERE playlistId = :playlistId AND seriesName = :seriesName AND contentType = 'SERIES'")
    suspend fun getSeriesEpisodes(playlistId: Long, seriesName: String): List<MediaItemEntity>

    @Query(
        """
        SELECT * FROM media_items
        WHERE playlistId = :playlistId
        ORDER BY
            CASE contentType
                WHEN 'LIVE_TV' THEN 0
                WHEN 'MOVIE' THEN 1
                ELSE 2
            END ASC,
            groupTitle ASC,
            channelNumber ASC,
            seriesName ASC,
            seasonNumber ASC,
            episodeNumber ASC,
            title ASC
        """
    )
    suspend fun getMediaItemsByPlaylist(playlistId: Long): List<MediaItemEntity>

    @Query("SELECT streamUrl FROM media_items WHERE playlistId = :playlistId AND isInWatchlist = 1")
    suspend fun getWatchlistedUrlsForPlaylist(playlistId: Long): List<String>

    @Transaction
    suspend fun replacePlaylistItems(playlistId: Long, items: List<MediaItemEntity>) {
        val watchlistedUrls = getWatchlistedUrlsForPlaylist(playlistId).toHashSet()
        deleteMediaItemsByPlaylist(playlistId)
        val merged = if (watchlistedUrls.isEmpty()) {
            items
        } else {
            items.map { item ->
                if (item.streamUrl in watchlistedUrls) item.copy(isInWatchlist = true) else item
            }
        }
        var offset = 0
        val batchSize = 1000
        while (offset < merged.size) {
            val end = (offset + batchSize).coerceAtMost(merged.size)
            insertMediaItems(merged.subList(offset, end))
            offset = end
        }
        updatePlaylistMeta(playlistId, merged.size, System.currentTimeMillis())
    }

    @Transaction
    suspend fun replaceSeriesEpisodesPreservingProgress(
        playlistId: Long,
        seriesName: String,
        newEpisodes: List<MediaItemEntity>
    ) {
        val existing = getSeriesEpisodes(playlistId, seriesName)
        val wasWatchlisted = existing.any { it.isInWatchlist }
        val progressBySeasonEp = existing.associateBy { it.seasonNumber to it.episodeNumber }
        deleteSeriesEpisodes(playlistId, seriesName)
        val merged = newEpisodes.map { ep ->
            val old = progressBySeasonEp[ep.seasonNumber to ep.episodeNumber]
            ep.copy(
                isInWatchlist = wasWatchlisted,
                lastPositionMs = old?.lastPositionMs ?: ep.lastPositionMs,
                durationMs = old?.durationMs ?: ep.durationMs,
                lastWatchedAt = old?.lastWatchedAt ?: ep.lastWatchedAt
            )
        }
        insertMediaItems(merged)
    }

    @Query("UPDATE media_items SET isInWatchlist = :inWatchlist WHERE id = :itemId")
    suspend fun setWatchlist(itemId: Long, inWatchlist: Boolean)

    @Query("UPDATE media_items SET isInWatchlist = :inWatchlist WHERE seriesName = :seriesName AND contentType = 'SERIES'")
    suspend fun setSeriesWatchlist(seriesName: String, inWatchlist: Boolean)

    @Query(
        """
        UPDATE media_items
        SET lastPositionMs = :positionMs, durationMs = :durationMs, lastWatchedAt = :watchedAt
        WHERE id = :itemId
        """
    )
    suspend fun updatePlaybackProgress(
        itemId: Long,
        positionMs: Long,
        durationMs: Long,
        watchedAt: Long
    )

    @Query("UPDATE media_items SET lastPositionMs = 0, lastWatchedAt = 0 WHERE id = :itemId")
    suspend fun clearContinueWatchingItem(itemId: Long)
}

@Database(
    entities = [PlaylistEntity::class, MediaItemEntity::class],
    version = 3,
    exportSchema = false
)
@TypeConverters(ContentTypeConverters::class)
abstract class StreamFlixDatabase : RoomDatabase() {
    abstract fun streamFlixDao(): StreamFlixDao

    companion object {
        @Volatile
        private var INSTANCE: StreamFlixDatabase? = null

        fun getInstance(context: Context): StreamFlixDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StreamFlixDatabase::class.java,
                    "streamflix_iptv.db"
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
