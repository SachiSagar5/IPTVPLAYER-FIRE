package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.SettingsDataStore
import com.example.data.local.StreamFlixDao
import com.example.data.model.AppSettings
import com.example.data.model.MediaItemEntity
import com.example.data.model.PlayerMode
import com.example.data.model.PlaylistEntity
import com.example.data.parser.M3uParser
import com.example.data.parser.StarterCatalogM3u
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

class IptvRepository(
    private val context: Context,
    private val dao: StreamFlixDao,
    val settingsStore: SettingsDataStore
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    val playlists: Flow<List<PlaylistEntity>> = dao.observePlaylists()
    val activeMediaItems: Flow<List<MediaItemEntity>> = dao.observeActiveMediaItems()
    val watchlistItems: Flow<List<MediaItemEntity>> = dao.observeWatchlistItems()
    val continueWatching: Flow<List<MediaItemEntity>> = dao.observeContinueWatching()
    val activeGroups: Flow<List<String>> = dao.observeActiveGroups()
    val settings: Flow<AppSettings> = settingsStore.settingsFlow

    suspend fun ensureStarterPlaylistLoaded() {
        withContext(Dispatchers.IO) {
            if (dao.getPlaylistCount() == 0) {
                loadStarterPlaylist()
            }
        }
    }

    suspend fun loadStarterPlaylist(): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val playlistId = dao.insertPlaylist(
                PlaylistEntity(
                    name = StarterCatalogM3u.STARTER_PLAYLIST_NAME,
                    sourceUrl = StarterCatalogM3u.STARTER_SOURCE_URL,
                    isBuiltIn = true,
                    isActive = true
                )
            )
            val parsed = M3uParser.parse(StarterCatalogM3u.SAMPLE_M3U_CONTENT, playlistId)
            dao.replacePlaylistItems(playlistId, parsed)
            parsed.size
        }
    }

    suspend fun importPlaylistFromUrl(name: String, rawUrl: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = rawUrl.trim()
            require(
                cleanUrl.startsWith("http://", ignoreCase = true) ||
                    cleanUrl.startsWith("https://", ignoreCase = true)
            ) {
                "Please enter a valid http:// or https:// M3U playlist URL."
            }

            val m3uBody = downloadM3u(cleanUrl)
            val displayName = name.trim().ifEmpty {
                Uri.parse(cleanUrl).host?.removePrefix("www.") ?: "Custom M3U Playlist"
            }

            val playlistId = dao.insertPlaylist(
                PlaylistEntity(
                    name = displayName,
                    sourceUrl = cleanUrl,
                    isBuiltIn = false,
                    isActive = true
                )
            )
            val parsed = M3uParser.parse(m3uBody, playlistId)
            if (parsed.isEmpty()) {
                dao.deletePlaylist(playlistId)
                throw IllegalArgumentException("No playable channels or streams were found in this M3U link.")
            }
            dao.replacePlaylistItems(playlistId, parsed)
            parsed.size
        }
    }

    suspend fun importPlaylistFromRawText(name: String, rawText: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = rawText.trim()
            require(trimmed.isNotEmpty()) { "Please paste M3U playlist content." }
            val displayName = name.trim().ifEmpty { "Pasted M3U Playlist" }
            val playlistId = dao.insertPlaylist(
                PlaylistEntity(
                    name = displayName,
                    sourceUrl = "local://pasted-m3u",
                    isBuiltIn = false,
                    isActive = true
                )
            )
            val parsed = M3uParser.parse(trimmed, playlistId)
            if (parsed.isEmpty()) {
                dao.deletePlaylist(playlistId)
                throw IllegalArgumentException("No valid stream URLs found in the pasted M3U text.")
            }
            dao.replacePlaylistItems(playlistId, parsed)
            parsed.size
        }
    }

    suspend fun importPlaylistFromUri(uri: Uri, fallbackName: String = "Local M3U File"): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: throw IOException("Could not read the selected M3U file.")
                val displayName = uri.lastPathSegment
                    ?.substringAfterLast('/')
                    ?.substringBeforeLast('.')
                    ?.takeIf { it.isNotBlank() }
                    ?: fallbackName

                val playlistId = dao.insertPlaylist(
                    PlaylistEntity(
                        name = displayName,
                        sourceUrl = uri.toString(),
                        isBuiltIn = false,
                        isActive = true
                    )
                )
                val parsed = M3uParser.parse(text, playlistId)
                if (parsed.isEmpty()) {
                    dao.deletePlaylist(playlistId)
                    throw IllegalArgumentException("No valid streams were found in the selected file.")
                }
                dao.replacePlaylistItems(playlistId, parsed)
                parsed.size
            }
        }

    suspend fun refreshPlaylist(playlistId: Long): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val playlist = dao.getPlaylistById(playlistId)
                ?: throw IllegalStateException("Playlist not found.")
            val body = when {
                playlist.isBuiltIn -> StarterCatalogM3u.SAMPLE_M3U_CONTENT
                playlist.sourceUrl.startsWith("http://", ignoreCase = true) ||
                    playlist.sourceUrl.startsWith("https://", ignoreCase = true) -> downloadM3u(playlist.sourceUrl)
                else -> throw IllegalArgumentException("Only remote HTTP/HTTPS or built-in playlists can be refreshed.")
            }
            val parsed = M3uParser.parse(body, playlistId)
            require(parsed.isNotEmpty()) { "Refreshed playlist contained 0 streams." }
            dao.replacePlaylistItems(playlistId, parsed)
            parsed.size
        }
    }

    suspend fun setPlaylistActive(playlistId: Long, active: Boolean) = withContext(Dispatchers.IO) {
        dao.setPlaylistActive(playlistId, active)
    }

    suspend fun deletePlaylist(playlistId: Long) = withContext(Dispatchers.IO) {
        dao.deletePlaylist(playlistId)
    }

    suspend fun toggleWatchlist(item: MediaItemEntity) = withContext(Dispatchers.IO) {
        val next = !item.isInWatchlist
        if (item.contentType == com.example.data.model.ContentType.SERIES && item.seriesName.isNotBlank()) {
            dao.setSeriesWatchlist(item.seriesName, next)
        } else {
            dao.setWatchlist(item.id, next)
        }
    }

    suspend fun toggleSeriesWatchlist(seriesName: String, currentlyInList: Boolean) = withContext(Dispatchers.IO) {
        dao.setSeriesWatchlist(seriesName, !currentlyInList)
    }

    suspend fun updatePlaybackProgress(itemId: Long, positionMs: Long, durationMs: Long) = withContext(Dispatchers.IO) {
        dao.updatePlaybackProgress(
            itemId = itemId,
            positionMs = positionMs.coerceAtLeast(0L),
            durationMs = durationMs.coerceAtLeast(0L),
            watchedAt = System.currentTimeMillis()
        )
    }

    suspend fun clearContinueWatchingItem(itemId: Long) = withContext(Dispatchers.IO) {
        dao.clearContinueWatchingItem(itemId)
    }

    // Settings delegations
    suspend fun setParentalPin(pin: String, enabled: Boolean = true) = settingsStore.setParentalPin(pin, enabled)
    suspend fun setParentalEnabled(enabled: Boolean) = settingsStore.setParentalEnabled(enabled)
    suspend fun setKidsMode(enabled: Boolean) = settingsStore.setKidsMode(enabled)
    suspend fun toggleGroupLocked(group: String) = settingsStore.toggleGroupLocked(group)
    suspend fun setPlayerMode(mode: PlayerMode) = settingsStore.setPlayerMode(mode)
    suspend fun setPreferredExternalPackage(pkg: String) = settingsStore.setPreferredExternalPackage(pkg)
    suspend fun setProfileName(name: String) = settingsStore.setProfileName(name)
    fun verifyPin(rawPin: String, storedHash: String): Boolean = settingsStore.verifyPin(rawPin, storedHash)

    private fun downloadM3u(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "StreamFlixIPTV/1.0 (Android TV)")
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Server returned HTTP ${response.code} while loading M3U.")
            }
            return response.body?.string()
                ?: throw IOException("Empty response body from M3U server.")
        }
    }
}
