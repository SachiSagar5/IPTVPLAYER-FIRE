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

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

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
        WHERE p.isActive = 1 AND m.lastWatchedAt > 0
        ORDER BY m.lastWatchedAt DESC
        LIMIT 20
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

    @Query("SELECT streamUrl FROM media_items WHERE playlistId = :playlistId AND isInWatchlist = 1")
    suspend fun getWatchlistedUrlsForPlaylist(playlistId: Long): List<String>

    @Transaction
    suspend fun replacePlaylistItems(playlistId: Long, items: List<MediaItemEntity>) {
        val watchlistedUrls = getWatchlistedUrlsForPlaylist(playlistId).toSet()
        deleteMediaItemsByPlaylist(playlistId)
        val merged = items.map { item ->
            if (item.streamUrl in watchlistedUrls) item.copy(isInWatchlist = true) else item
        }
        merged.chunked(500).forEach { chunk ->
            insertMediaItems(chunk)
        }
        updatePlaylistMeta(playlistId, merged.size, System.currentTimeMillis())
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
    version = 2,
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
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
