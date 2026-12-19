package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.os.Environment
import com.example.data.backup.AutoRefreshPolicy
import com.example.data.backup.BackupExportSummary
import com.example.data.backup.BackupRestoreSummary
import com.example.data.backup.StreamFlixBackupManager
import com.example.data.jiotv.JioTvClient
import com.example.data.jiotv.JioTvSession
import com.example.data.jiotv.JioTvSessionStore
import com.example.data.local.SettingsDataStore
import com.example.data.local.StreamFlixDao
import com.example.data.model.AppSettings
import com.example.data.model.CatalogPriority
import com.example.data.model.ContentType
import com.example.data.model.MediaItemEntity
import com.example.data.model.PlayerMode
import com.example.data.model.PlaylistEntity
import com.example.data.model.PlaylistSourceType
import com.example.data.model.SeriesGroup
import com.example.data.model.UserProfile
import com.example.data.network.AppHttpClient
import com.example.data.parser.M3uExportResult
import com.example.data.parser.M3uExporter
import com.example.data.parser.M3uParser
import com.example.data.parser.StarterCatalogM3u
import com.example.data.stalker.StalkerCredentials
import com.example.data.stalker.StalkerPortalClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

data class M3uFileExportSummary(
    val playlistName: String,
    val totalCount: Int,
    val liveCount: Int,
    val movieCount: Int,
    val seriesCount: Int,
    val savedLocation: String,
    val m3uText: String
)

data class CatalogSyncSummary(
    val totalCount: Int,
    val liveCount: Int,
    val movieCount: Int,
    val seriesCount: Int
) {
    fun formatBreakdown(): String = "$liveCount Live · $movieCount Movies · $seriesCount Series"

    companion object {
        fun fromItems(items: List<MediaItemEntity>): CatalogSyncSummary {
            val live = items.count { it.contentType == ContentType.LIVE_TV }
            val movies = items.count { it.contentType == ContentType.MOVIE }
            val series = items.count { it.contentType == ContentType.SERIES }
            return CatalogSyncSummary(
                totalCount = items.size,
                liveCount = live,
                movieCount = movies,
                seriesCount = series
            )
        }
    }
}

class IptvRepository(
    private val context: Context,
    private val dao: StreamFlixDao,
    val settingsStore: SettingsDataStore,
    val jioTvSessionStore: JioTvSessionStore = JioTvSessionStore(context)
) {
    private val httpClient = AppHttpClient.shared.newBuilder()
        .readTimeout(40, TimeUnit.SECONDS)
        .build()

    private val stalkerClient = StalkerPortalClient()
    private val jioTvClient = JioTvClient()

    val playlists: Flow<List<PlaylistEntity>> = dao.observePlaylists()
    val activeMediaItems: Flow<List<MediaItemEntity>> = dao.observeActiveMediaItems()
    val watchlistItems: Flow<List<MediaItemEntity>> = dao.observeWatchlistItems()
    val continueWatching: Flow<List<MediaItemEntity>> = dao.observeContinueWatching()
    val activeGroups: Flow<List<String>> = dao.observeActiveGroups()
    val settings: Flow<AppSettings> = settingsStore.settingsFlow
    val jioTvSession: Flow<JioTvSession> = jioTvSessionStore.sessionFlow

    suspend fun removeBuiltInStarterPlaylists() {
        withContext(Dispatchers.IO) {
            dao.deleteBuiltInPlaylists()
        }
    }

    suspend fun importPlaylistFromUrl(
        name: String,
        rawUrl: String,
        onProgress: (fraction: Float, stage: String, stepIndex: Int) -> Unit = { _, _, _ -> }
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = rawUrl.trim()
            require(
                cleanUrl.startsWith("http://", ignoreCase = true) ||
                    cleanUrl.startsWith("https://", ignoreCase = true)
            ) {
                "Please enter a valid http:// or https:// M3U playlist URL."
            }

            onProgress(0.18f, "Downloading M3U playlist…", 0)
            val m3uBody = downloadM3u(cleanUrl)
            val displayName = name.trim().ifEmpty {
                Uri.parse(cleanUrl).host?.removePrefix("www.") ?: "Custom M3U Playlist"
            }

            onProgress(0.55f, "Parsing channels, movies & series…", 1)
            val playlistId = dao.insertPlaylist(
                PlaylistEntity(
                    name = displayName,
                    sourceUrl = cleanUrl,
                    sourceType = PlaylistSourceType.M3U,
                    isBuiltIn = false,
                    isActive = true
                )
            )
            val parsed = M3uParser.parse(m3uBody, playlistId)
            if (parsed.isEmpty()) {
                dao.deletePlaylist(playlistId)
                throw IllegalArgumentException("No playable channels or streams were found in this M3U link.")
            }
            onProgress(0.88f, "Saving ${parsed.size} streams to library…", 2)
            dao.replacePlaylistItems(playlistId, parsed)
            onProgress(1.0f, "Playlist ready!", 2)
            parsed.size
        }
    }

    suspend fun importStalkerPortal(
        name: String,
        portalUrl: String,
        rawMacAddress: String,
        serialNumber: String = "",
        deviceId1: String = "",
        deviceId2: String = "",
        onProgress: (fraction: Float, stage: String, stepIndex: Int) -> Unit = { _, _, _ -> }
    ): Result<CatalogSyncSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = StalkerPortalClient.sanitizePortalUrl(portalUrl)
            val normalizedMac = StalkerPortalClient.normalizeMac(rawMacAddress)
            require(StalkerPortalClient.isValidMac(normalizedMac)) {
                "Please enter a valid MAC address (e.g., 00:1A:79:12:34:56)."
            }

            val cleanSn = serialNumber.trim()
            val cleanDev1 = deviceId1.trim()
            val cleanDev2 = deviceId2.trim().ifBlank { cleanDev1 }

            val displayName = name.trim().ifEmpty {
                val host = Uri.parse(cleanUrl).host?.removePrefix("www.") ?: "Stalker Portal"
                "$host (MAG)"
            }

            onProgress(0.05f, "Preparing MAG portal connection…", 0)
            val playlistId = dao.insertPlaylist(
                PlaylistEntity(
                    name = displayName,
                    sourceUrl = cleanUrl,
                    sourceType = PlaylistSourceType.STALKER_PORTAL,
                    macAddress = normalizedMac,
                    serialNumber = cleanSn,
                    deviceId1 = cleanDev1,
                    deviceId2 = cleanDev2,
                    isBuiltIn = false,
                    isActive = true
                )
            )

            try {
                val creds = StalkerCredentials(
                    portalUrl = cleanUrl,
                    macAddress = normalizedMac,
                    serialNumber = cleanSn,
                    deviceId1 = cleanDev1,
                    deviceId2 = cleanDev2
                )
                val syncResult = stalkerClient.syncCatalog(creds, playlistId, onProgress)
                onProgress(0.95f, "Saving ${syncResult.items.size} streams to library…", 4)
                dao.updatePlaylistEndpoint(playlistId, syncResult.endpointUrl)
                if (syncResult.usedAutoDerivedIdentity) {
                    dao.updatePlaylistDeviceIdentity(playlistId, "", "", "")
                }
                dao.replacePlaylistItems(playlistId, syncResult.items)
                onProgress(1.0f, "MAC portal synced!", 4)
                CatalogSyncSummary(
                    totalCount = syncResult.items.size,
                    liveCount = syncResult.liveCount,
                    movieCount = syncResult.movieCount,
                    seriesCount = syncResult.seriesCount
                )
            } catch (e: Throwable) {
                dao.deletePlaylist(playlistId)
                throw e
            }
        }
    }

    suspend fun loadStalkerSeriesEpisodes(series: SeriesGroup): Result<Int> = withContext(Dispatchers.IO) {
        if (series.stalkerSeriesId.isBlank() || series.playlistId == 0L) {
            return@withContext Result.success(series.episodes.size)
        }
        runCatching {
            val playlist = dao.getPlaylistById(series.playlistId)
                ?: return@runCatching series.episodes.size
            if (playlist.sourceType != PlaylistSourceType.STALKER_PORTAL) {
                return@runCatching series.episodes.size
            }
            val creds = playlist.toStalkerCredentials()
            val fetched = stalkerClient.fetchSeriesEpisodes(
                creds = creds,
                playlistId = playlist.id,
                seriesName = series.seriesName,
                seriesId = series.stalkerSeriesId,
                groupTitle = series.groupTitle,
                posterUrl = series.posterUrl,
                year = series.year,
                ratingLabel = series.ratingLabel,
                description = series.description,
                isAdult = series.isAdult
            )
            if (fetched.isNotEmpty()) {
                dao.replaceSeriesEpisodesPreservingProgress(playlist.id, series.seriesName, fetched)
                fetched.size
            } else {
                series.episodes.size
            }
        }
    }

    /**
     * Silently pre-warms a Stalker portal's handshake + get_profile session in the background
     * so the very first Live TV channel zap skips the 2-round-trip authentication wait.
     */
    suspend fun warmUpStalkerSession(playlist: PlaylistEntity) = withContext(Dispatchers.IO) {
        if (playlist.sourceType != PlaylistSourceType.STALKER_PORTAL || !playlist.isActive) return@withContext
        runCatching {
            val session = stalkerClient.authenticate(
                creds = playlist.toStalkerCredentials(),
                forceRefresh = false,
                includeLocalization = false
            )
            if (session.endpointUrl.isNotBlank() && session.endpointUrl != playlist.portalEndpoint) {
                dao.updatePlaylistEndpoint(playlist.id, session.endpointUrl)
            }
        }
    }

    suspend fun resolveStreamItemForPlayback(
        item: MediaItemEntity,
        forceRefresh: Boolean = false
    ): Result<MediaItemEntity> =
        withContext(Dispatchers.IO) {
            if (item.isJioTvChannel) {
                return@withContext runCatching {
                    val session = jioTvSessionStore.getSessionOnce()
                    var latestRefreshed: JioTvSession? = null
                    val resolved = jioTvClient.resolveLiveStreamUrl(
                        session = session,
                        channelId = item.stalkerMovieId
                    ) { refreshed ->
                        latestRefreshed = refreshed
                    }
                    latestRefreshed?.let { refreshed ->
                        jioTvSessionStore.updateAuthToken(refreshed.authToken, refreshed.ssoToken)
                    }
                    item.copy(
                        streamUrl = resolved.streamUrl,
                        userAgent = resolved.userAgent,
                        extraHeaders = resolved.serializedHeaders()
                    )
                }
            }
            if (!item.isStalkerDynamicLink) {
                return@withContext Result.success(item)
            }
            // IPTVnator fast path: direct non-localhost static Live TV URLs play immediately
            // without waiting on handshake + create_link (falls back to create_link when forceRefresh=true).
            if (StalkerPortalClient.canUseDirectStaticLiveUrl(item, forceRefresh)) {
                val directUrl = StalkerPortalClient.cleanCmdUrl(item.streamUrl.ifBlank { item.stalkerCmd })
                return@withContext Result.success(
                    item.copy(
                        streamUrl = directUrl,
                        userAgent = StalkerPortalClient.MAG_PLAYER_USER_AGENT
                    )
                )
            }
            runCatching {
                val playlist = dao.getPlaylistById(item.playlistId)
                    ?: return@runCatching item
                if (playlist.sourceType != PlaylistSourceType.STALKER_PORTAL) {
                    return@runCatching item
                }
                val resolved = stalkerClient.resolvePlayableStreamUrl(
                    creds = playlist.toStalkerCredentials(),
                    item = item,
                    forceRefresh = forceRefresh
                )
                if (resolved.streamUrl.isNotBlank()) {
                    item.copy(
                        streamUrl = resolved.streamUrl,
                        userAgent = resolved.userAgent,
                        extraHeaders = resolved.serializedHeaders()
                    )
                } else {
                    item
                }
            }
        }

    // --- JioTV OTP Login, Channel Guide Sync & Sign-Out ---

    suspend fun sendJioTvOtp(mobileNumber: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            jioTvClient.sendOtp(mobileNumber)
        }
    }

    suspend fun verifyJioTvOtpAndSync(
        mobileNumber: String,
        otp: String,
        onProgress: (fraction: Float, stage: String, stepIndex: Int) -> Unit = { _, _, _ -> }
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            onProgress(0.10f, "Verifying JioTV OTP…", 0)
            val deviceId = jioTvSessionStore.getOrCreateDeviceId()
            val session = jioTvClient.verifyOtp(mobileNumber, otp, deviceId)
            jioTvSessionStore.saveSession(session)
            syncJioTvChannelsWithSession(session, onProgress)
        }
    }

    suspend fun syncJioTvChannels(
        onProgress: (fraction: Float, stage: String, stepIndex: Int) -> Unit = { _, _, _ -> }
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val session = jioTvSessionStore.getSessionOnce()
            require(session.isLoggedIn) {
                "Sign in with your Jio mobile number to sync JioTV channels."
            }
            syncJioTvChannelsWithSession(session, onProgress)
        }
    }

    private suspend fun syncJioTvChannelsWithSession(
        session: JioTvSession,
        onProgress: (fraction: Float, stage: String, stepIndex: Int) -> Unit
    ): Int {
        val existingJio = dao.getAllPlaylistsOnce().firstOrNull { it.sourceType == PlaylistSourceType.JIOTV }
        val playlistId = existingJio?.id ?: dao.insertPlaylist(
            PlaylistEntity(
                name = "JioTV Live",
                sourceUrl = "jiotv://live",
                sourceType = PlaylistSourceType.JIOTV,
                isBuiltIn = false,
                isActive = true
            )
        )
        val channels = jioTvClient.fetchChannels(playlistId, session, onProgress)
        onProgress(0.90f, "Saving ${channels.size} JioTV channels…", 2)
        dao.replacePlaylistItems(playlistId, channels)
        onProgress(1.0f, "JioTV live guide ready!", 2)
        return channels.size
    }

    suspend fun quickCheckJioChannel(channelId: String): com.example.data.jiotv.JioChannelAvailabilityStatus =
        withContext(Dispatchers.IO) {
            val session = jioTvSessionStore.getSessionOnce()
            jioTvClient.quickCheckChannelPlayable(session, channelId)
        }

    suspend fun refreshJioTvSessionIfNeeded(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val session = jioTvSessionStore.getSessionOnce()
            if (!session.isLoggedIn || session.refreshToken.isBlank()) return@runCatching false
            val refreshed = jioTvClient.refreshAuthToken(session)
            jioTvSessionStore.updateAuthToken(refreshed.authToken, refreshed.ssoToken)
            true
        }.getOrDefault(false)
    }

    suspend fun logoutJioTv(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            jioTvSessionStore.clearSession()
            dao.getAllPlaylistsOnce()
                .filter { it.sourceType == PlaylistSourceType.JIOTV }
                .forEach { dao.deletePlaylist(it.id) }
        }
    }

    suspend fun importPlaylistFromRawText(
        name: String,
        rawText: String,
        onProgress: (fraction: Float, stage: String, stepIndex: Int) -> Unit = { _, _, _ -> }
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = rawText.trim()
            require(trimmed.isNotEmpty()) { "Please paste M3U playlist content." }
            val displayName = name.trim().ifEmpty { "Pasted M3U Playlist" }
            onProgress(0.35f, "Parsing pasted M3U content…", 1)
            val playlistId = dao.insertPlaylist(
                PlaylistEntity(
                    name = displayName,
                    sourceUrl = "local://pasted-m3u",
                    sourceType = PlaylistSourceType.M3U,
                    isBuiltIn = false,
                    isActive = true
                )
            )
            val parsed = M3uParser.parse(trimmed, playlistId)
            if (parsed.isEmpty()) {
                dao.deletePlaylist(playlistId)
                throw IllegalArgumentException("No valid stream URLs found in the pasted M3U text.")
            }
            onProgress(0.86f, "Saving ${parsed.size} streams to library…", 2)
            dao.replacePlaylistItems(playlistId, parsed)
            onProgress(1.0f, "Playlist ready!", 2)
            parsed.size
        }
    }

    suspend fun importPlaylistFromUri(
        uri: Uri,
        fallbackName: String = "Local M3U File",
        onProgress: (fraction: Float, stage: String, stepIndex: Int) -> Unit = { _, _, _ -> }
    ): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                onProgress(0.20f, "Reading M3U file…", 0)
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: throw IOException("Could not read the selected M3U file.")
                val displayName = uri.lastPathSegment
                    ?.substringAfterLast('/')
                    ?.substringBeforeLast('.')
                    ?.takeIf { it.isNotBlank() }
                    ?: fallbackName

                onProgress(0.55f, "Parsing channels, movies & series…", 1)
                val playlistId = dao.insertPlaylist(
                    PlaylistEntity(
                        name = displayName,
                        sourceUrl = uri.toString(),
                        sourceType = PlaylistSourceType.M3U,
                        isBuiltIn = false,
                        isActive = true
                    )
                )
                val parsed = M3uParser.parse(text, playlistId)
                if (parsed.isEmpty()) {
                    dao.deletePlaylist(playlistId)
                    throw IllegalArgumentException("No valid streams were found in the selected file.")
                }
                onProgress(0.88f, "Saving ${parsed.size} streams to library…", 2)
                dao.replacePlaylistItems(playlistId, parsed)
                onProgress(1.0f, "Playlist ready!", 2)
                parsed.size
            }
        }

    suspend fun refreshPlaylist(
        playlistId: Long,
        onProgress: (fraction: Float, stage: String, stepIndex: Int) -> Unit = { _, _, _ -> }
    ): Result<CatalogSyncSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val playlist = dao.getPlaylistById(playlistId)
                ?: throw IllegalStateException("Playlist not found.")

            if (playlist.sourceType == PlaylistSourceType.JIOTV) {
                val count = syncJioTvChannels(onProgress).getOrThrow()
                return@runCatching CatalogSyncSummary(
                    totalCount = count,
                    liveCount = count,
                    movieCount = 0,
                    seriesCount = 0
                )
            }

            if (playlist.sourceType == PlaylistSourceType.STALKER_PORTAL) {
                val syncResult = stalkerClient.syncCatalog(playlist.toStalkerCredentials(), playlistId, onProgress)
                onProgress(0.95f, "Saving ${syncResult.items.size} streams to library…", 4)
                dao.updatePlaylistEndpoint(playlistId, syncResult.endpointUrl)
                if (syncResult.usedAutoDerivedIdentity) {
                    dao.updatePlaylistDeviceIdentity(playlistId, "", "", "")
                }
                dao.replacePlaylistItems(playlistId, syncResult.items)
                onProgress(1.0f, "MAC portal refreshed!", 4)
                return@runCatching CatalogSyncSummary(
                    totalCount = syncResult.items.size,
                    liveCount = syncResult.liveCount,
                    movieCount = syncResult.movieCount,
                    seriesCount = syncResult.seriesCount
                )
            }

            onProgress(0.22f, "Downloading updated M3U playlist…", 0)
            val body = when {
                playlist.isBuiltIn -> StarterCatalogM3u.SAMPLE_M3U_CONTENT
                playlist.sourceUrl.startsWith("http://", ignoreCase = true) ||
                    playlist.sourceUrl.startsWith("https://", ignoreCase = true) -> downloadM3u(playlist.sourceUrl)
                else -> throw IllegalArgumentException("Only remote M3U, Stalker Portal, or built-in playlists can be refreshed.")
            }
            onProgress(0.60f, "Parsing updated streams…", 1)
            val parsed = M3uParser.parse(body, playlistId)
            require(parsed.isNotEmpty()) { "Refreshed playlist contained 0 streams." }
            onProgress(0.88f, "Saving ${parsed.size} streams to library…", 2)
            dao.replacePlaylistItems(playlistId, parsed)
            onProgress(1.0f, "Playlist refreshed!", 2)
            CatalogSyncSummary.fromItems(parsed)
        }
    }

    suspend fun setPlaylistActive(playlistId: Long, active: Boolean) = withContext(Dispatchers.IO) {
        dao.setPlaylistActive(playlistId, active)
    }

    suspend fun deletePlaylist(playlistId: Long) = withContext(Dispatchers.IO) {
        dao.deletePlaylist(playlistId)
    }

    suspend fun exportPlaylistToM3u(
        playlistId: Long,
        targetUri: Uri?,
        includeLive: Boolean = true,
        includeMovies: Boolean = true,
        includeSeries: Boolean = true,
        onProgress: (String) -> Unit = {}
    ): Result<M3uFileExportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val playlist = dao.getPlaylistById(playlistId)
                ?: throw IllegalStateException("Selected MAC portal was not found.")
            val items = dao.getMediaItemsByPlaylist(playlistId)
            require(items.isNotEmpty()) {
                "No synced channels, movies, or series found for \"${playlist.name}\". Refresh the portal first."
            }

            val filteredItems = CatalogPriority.sortItemsKannadaFirst(
                items.filter { item ->
                    when (item.contentType) {
                        ContentType.LIVE_TV -> includeLive
                        ContentType.MOVIE -> includeMovies
                        ContentType.SERIES -> includeSeries
                    }
                }
            )
            require(filteredItems.isNotEmpty()) {
                "No items matched the selected export categories (Live TV / Movies / Series)."
            }

            val itemsForExport = if (playlist.sourceType == PlaylistSourceType.STALKER_PORTAL &&
                filteredItems.any { it.isStalkerDynamicLink || StalkerPortalClient.isLocalhostUrl(it.streamUrl) }
            ) {
                stalkerClient.resolveItemsForM3uExport(
                    creds = playlist.toStalkerCredentials(),
                    items = filteredItems
                ) { _, _, stage ->
                    onProgress(stage)
                }
            } else {
                filteredItems
            }

            onProgress("Writing M3U playlist file…")
            val exported: M3uExportResult = M3uExporter.exportPlaylistToM3u(
                playlist = playlist,
                items = itemsForExport,
                includeLive = includeLive,
                includeMovies = includeMovies,
                includeSeries = includeSeries
            )
            require(exported.totalCount > 0) {
                "No playable streams matched the selected export categories (Live TV / Movies / Series)."
            }

            val savedLocation = if (targetUri != null) {
                context.contentResolver.openOutputStream(targetUri)?.bufferedWriter(Charsets.UTF_8)?.use { writer ->
                    writer.write(exported.m3uText)
                } ?: throw IOException("Could not open destination file for writing.")
                exported.suggestedFileName
            } else {
                val docsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
                if (!docsDir.exists()) docsDir.mkdirs()
                val outFile = File(docsDir, exported.suggestedFileName)
                outFile.writeText(exported.m3uText, Charsets.UTF_8)
                outFile.absolutePath
            }

            M3uFileExportSummary(
                playlistName = playlist.name,
                totalCount = exported.totalCount,
                liveCount = exported.liveCount,
                movieCount = exported.movieCount,
                seriesCount = exported.seriesCount,
                savedLocation = savedLocation,
                m3uText = exported.m3uText
            )
        }
    }

    suspend fun toggleWatchlist(item: MediaItemEntity) = withContext(Dispatchers.IO) {
        val next = !item.isInWatchlist
        if (item.contentType == ContentType.SERIES && item.seriesName.isNotBlank()) {
            dao.setSeriesWatchlist(item.seriesName, next)
        } else {
            dao.setWatchlist(item.id, next)
        }
    }

    suspend fun toggleSeriesWatchlist(seriesName: String, currentlyInList: Boolean) = withContext(Dispatchers.IO) {
        dao.setSeriesWatchlist(seriesName, !currentlyInList)
    }

    suspend fun updatePlaybackProgress(itemId: Long, positionMs: Long, durationMs: Long) = withContext(Dispatchers.IO) {
        // If watched >= 95% of a VOD title (> 60s), mark finished by clearing resume position
        val finished = durationMs > 60_000L && positionMs >= (durationMs * 0.95).toLong()
        dao.updatePlaybackProgress(
            itemId = itemId,
            positionMs = if (finished) 0L else positionMs.coerceAtLeast(0L),
            durationMs = durationMs.coerceAtLeast(0L),
            watchedAt = System.currentTimeMillis()
        )
    }

    suspend fun clearContinueWatchingItem(itemId: Long) = withContext(Dispatchers.IO) {
        dao.clearContinueWatchingItem(itemId)
    }

    // --- Auto-Refresh Sources & Settings Backup/Restore ---

    suspend fun autoRefreshDuePlaylists(): Int = withContext(Dispatchers.IO) {
        val currentSettings = settingsStore.settingsFlow.first()
        val intervalHours = currentSettings.autoRefreshIntervalHours
        if (intervalHours <= 0) return@withContext 0

        val allPlaylists = dao.getAllPlaylistsOnce()
        val due = AutoRefreshPolicy.findDuePlaylists(
            playlists = allPlaylists,
            intervalHours = intervalHours,
            nowMs = System.currentTimeMillis()
        )
        if (due.isEmpty()) return@withContext 0

        var refreshedCount = 0
        for (playlist in due) {
            val res = refreshPlaylist(playlist.id)
            if (res.isSuccess) refreshedCount++
        }
        refreshedCount
    }

    suspend fun exportBackupToJson(targetUri: Uri?): Result<BackupExportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val currentPlaylists = dao.getAllPlaylistsOnce()
                .filterNot { it.isBuiltIn || it.sourceType == PlaylistSourceType.JIOTV }
            val currentSettings = settingsStore.settingsFlow.first()
            val jsonText = StreamFlixBackupManager.serializeBackup(currentPlaylists, currentSettings)
            val suggestedName = StreamFlixBackupManager.buildSuggestedFileName()

            val savedLocation = if (targetUri != null) {
                context.contentResolver.openOutputStream(targetUri)?.bufferedWriter(Charsets.UTF_8)?.use { writer ->
                    writer.write(jsonText)
                } ?: throw IOException("Could not open destination file for backup.")
                suggestedName
            } else {
                val docsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
                if (!docsDir.exists()) docsDir.mkdirs()
                val outFile = File(docsDir, suggestedName)
                outFile.writeText(jsonText, Charsets.UTF_8)
                outFile.absolutePath
            }

            BackupExportSummary(
                savedLocation = savedLocation,
                playlistCount = currentPlaylists.size,
                favoriteCount = currentSettings.favoriteChannelKeys.size,
                pinnedGroupsCount = currentSettings.pinnedCategories.size,
                hiddenGroupsCount = currentSettings.hiddenCategories.size
            )
        }
    }

    suspend fun restoreBackupFromUri(uri: Uri): Result<BackupRestoreSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val jsonText = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            } ?: throw IOException("Could not read the selected backup file.")
            val payload = StreamFlixBackupManager.parseBackup(jsonText).getOrThrow()

            val existing = dao.getAllPlaylistsOnce()
            val idByMatchKey = HashMap<String, Long>(existing.size + payload.playlists.size)
            for (p in existing) {
                idByMatchKey[StreamFlixBackupManager.playlistMatchKey(p.sourceType, p.sourceUrl, p.macAddress)] = p.id
            }

            var addedCount = 0
            var existingCount = 0
            val newlyAddedIds = mutableListOf<Long>()

            for (backupPlaylist in payload.playlists) {
                val matchKey = StreamFlixBackupManager.playlistMatchKey(
                    backupPlaylist.sourceType,
                    backupPlaylist.sourceUrl,
                    backupPlaylist.macAddress
                )
                val existingId = idByMatchKey[matchKey]
                if (existingId != null) {
                    existingCount++
                } else {
                    val insertedId = dao.insertPlaylist(backupPlaylist.copy(id = 0L, isBuiltIn = false))
                    idByMatchKey[matchKey] = insertedId
                    newlyAddedIds.add(insertedId)
                    addedCount++
                }
            }

            val remappedFavorites = StreamFlixBackupManager.remapFavoriteKeys(
                portableEntries = payload.portableFavorites,
                fallbackRawKeys = payload.settings.favoriteChannelKeys,
                playlistIdByMatchKey = idByMatchKey
            )
            settingsStore.restoreBackupSettings(payload.settings, remappedFavorites)

            BackupRestoreSummary(
                addedPlaylists = addedCount,
                existingPlaylists = existingCount,
                restoredFavorites = remappedFavorites.size,
                restoredPinnedGroups = payload.settings.pinnedCategories.size,
                restoredHiddenGroups = payload.settings.hiddenCategories.size,
                newlyAddedPlaylistIds = newlyAddedIds
            )
        }
    }

    // Settings delegations
    suspend fun setParentalPin(pin: String, enabled: Boolean = true) = settingsStore.setParentalPin(pin, enabled)
    suspend fun setParentalEnabled(enabled: Boolean) = settingsStore.setParentalEnabled(enabled)
    suspend fun setKidsMode(enabled: Boolean) = settingsStore.setKidsMode(enabled)
    suspend fun toggleGroupLocked(group: String) = settingsStore.toggleGroupLocked(group)
    suspend fun setPlayerMode(mode: PlayerMode) = settingsStore.setPlayerMode(mode)
    suspend fun setPreferredExternalPackage(pkg: String) = settingsStore.setPreferredExternalPackage(pkg)
    suspend fun setProfileName(name: String) = settingsStore.setProfileName(name)
    suspend fun selectProfile(profile: UserProfile) = settingsStore.selectProfile(profile)
    suspend fun addProfile(name: String, avatarIndex: Int, isKids: Boolean) =
        settingsStore.addProfile(name, avatarIndex, isKids)
    suspend fun updateProfile(profile: UserProfile) = settingsStore.updateProfile(profile)
    suspend fun deleteProfile(profileId: String) = settingsStore.deleteProfile(profileId)
    suspend fun setAutoRefreshIntervalHours(hours: Int) = settingsStore.setAutoRefreshIntervalHours(hours)
    suspend fun setUpdateRepoSlug(slug: String) = settingsStore.setUpdateRepoSlug(slug)
    suspend fun setAutoCheckUpdates(enabled: Boolean) = settingsStore.setAutoCheckUpdates(enabled)
    suspend fun setSkippedUpdateTag(tag: String) = settingsStore.setSkippedUpdateTag(tag)
    fun verifyPin(rawPin: String, storedHash: String): Boolean = settingsStore.verifyPin(rawPin, storedHash)

    private fun PlaylistEntity.toStalkerCredentials() = StalkerCredentials(
        portalUrl = sourceUrl,
        macAddress = macAddress,
        serialNumber = serialNumber,
        deviceId1 = deviceId1,
        deviceId2 = deviceId2,
        knownEndpoint = portalEndpoint
    )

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
