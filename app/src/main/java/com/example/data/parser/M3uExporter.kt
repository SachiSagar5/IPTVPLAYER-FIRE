package com.example.data.parser

import com.example.data.model.CatalogPriority
import com.example.data.model.ContentType
import com.example.data.model.MediaItemEntity
import com.example.data.model.PlaylistEntity
import com.example.data.model.PlaylistSourceType
import com.example.data.stalker.StalkerPortalClient
import java.net.URI

data class M3uExportResult(
    val m3uText: String,
    val totalCount: Int,
    val liveCount: Int,
    val movieCount: Int,
    val seriesCount: Int,
    val suggestedFileName: String
)

/**
 * Exports a MAC / Stalker Portal (or any saved IPTV source) catalog—Live TV channels,
 * Movies, and Series—into a clean, standard `#EXTM3U` text file with exact external-player
 * playable URLs (never `http://localhost/...`) and VLC/Kodi HTTP header directives.
 */
object M3uExporter {

    fun buildSuggestedFileName(playlist: PlaylistEntity): String {
        val safeBase = playlist.name
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(36)
            .ifBlank { "mac_portal" }
        val macSuffix = playlist.macAddress
            .replace(":", "")
            .takeLast(6)
            .lowercase()
            .takeIf { it.isNotBlank() }
        return if (macSuffix != null) {
            "streamflix_${safeBase}_${macSuffix}.m3u"
        } else {
            "streamflix_${safeBase}.m3u"
        }
    }

    fun exportPlaylistToM3u(
        playlist: PlaylistEntity,
        items: List<MediaItemEntity>,
        includeLive: Boolean = true,
        includeMovies: Boolean = true,
        includeSeries: Boolean = true
    ): M3uExportResult {
        val portalRefUrl = playlist.portalEndpoint.ifBlank { playlist.sourceUrl }
        val origin = extractOrigin(portalRefUrl)
        val filtered = CatalogPriority.sortItemsKannadaFirst(
            items.filter { item ->
                when (item.contentType) {
                    ContentType.LIVE_TV -> includeLive
                    ContentType.MOVIE -> includeMovies
                    ContentType.SERIES -> includeSeries
                }
            }
        )

        var liveCount = 0
        var movieCount = 0
        var seriesCount = 0

        val entriesBuilder = StringBuilder(filtered.size * 220 + 256)

        for (item in filtered) {
            val exportUrl = resolveExportUrl(item, origin, portalRefUrl)
            if (exportUrl.isBlank()) continue

            when (item.contentType) {
                ContentType.LIVE_TV -> liveCount++
                ContentType.MOVIE -> movieCount++
                ContentType.SERIES -> seriesCount++
            }

            val groupTitle = formatGroupTitle(item)
            val displayTitle = formatDisplayTitle(item)
            val tvgId = sanitizeAttr(item.tvgId)
            val tvgName = sanitizeAttr(displayTitle)
            val tvgLogo = sanitizeAttr(item.logoUrl)
            val groupAttr = sanitizeAttr(groupTitle)

            entriesBuilder.append("#EXTINF:-1")
            if (tvgId.isNotEmpty()) {
                entriesBuilder.append(" tvg-id=\"").append(tvgId).append("\"")
            }
            if (tvgName.isNotEmpty()) {
                entriesBuilder.append(" tvg-name=\"").append(tvgName).append("\"")
            }
            if (item.contentType == ContentType.LIVE_TV && item.channelNumber > 0) {
                entriesBuilder.append(" tvg-chno=\"").append(item.channelNumber).append("\"")
            }
            if (tvgLogo.isNotEmpty()) {
                entriesBuilder.append(" tvg-logo=\"").append(tvgLogo).append("\"")
            }
            if (groupAttr.isNotEmpty()) {
                entriesBuilder.append(" group-title=\"").append(groupAttr).append("\"")
            }
            entriesBuilder.append(",").append(sanitizeTitle(displayTitle)).append("\n")

            if (item.userAgent.isNotBlank()) {
                entriesBuilder
                    .append("#EXTVLCOPT:http-user-agent=")
                    .append(sanitizeSingleLine(item.userAgent))
                    .append("\n")
            }

            val parsedHeaders = StalkerPortalClient.parseHeaders(item.extraHeaders)
            val referer = parsedHeaders["Referer"]?.takeIf { it.isNotBlank() }
                ?: if (playlist.sourceType == PlaylistSourceType.STALKER_PORTAL && portalRefUrl.isNotBlank()) {
                    StalkerPortalClient.deriveReferer(portalRefUrl)
                } else {
                    null
                }
            if (!referer.isNullOrBlank()) {
                entriesBuilder
                    .append("#EXTVLCOPT:http-referrer=")
                    .append(sanitizeSingleLine(referer))
                    .append("\n")
            }

            entriesBuilder.append(sanitizeSingleLine(exportUrl)).append("\n")
        }

        val totalCount = liveCount + movieCount + seriesCount
        val header = buildString {
            append("#EXTM3U\n")
            append("# Exported by StreamFlix IPTV\n")
            append("# Source: ").append(sanitizeSingleLine(playlist.name)).append("\n")
            if (playlist.sourceType == PlaylistSourceType.STALKER_PORTAL) {
                append("# Portal: ").append(sanitizeSingleLine(playlist.sourceUrl)).append("\n")
                if (playlist.macAddress.isNotBlank()) {
                    append("# MAC: ").append(sanitizeSingleLine(playlist.macAddress)).append("\n")
                }
            }
            append("# Entries: ").append(totalCount)
                .append(" (Live TV: ").append(liveCount)
                .append(", Movies: ").append(movieCount)
                .append(", Series: ").append(seriesCount).append(")\n")
        }

        return M3uExportResult(
            m3uText = header + entriesBuilder.toString(),
            totalCount = totalCount,
            liveCount = liveCount,
            movieCount = movieCount,
            seriesCount = seriesCount,
            suggestedFileName = buildSuggestedFileName(playlist)
        )
    }

    private fun resolveExportUrl(item: MediaItemEntity, portalOrigin: String, portalRefUrl: String): String {
        val primary = StalkerPortalClient.rewriteLocalhostToOrigin(item.streamUrl.trim(), portalRefUrl)
        if ((primary.startsWith("http://", ignoreCase = true) ||
                primary.startsWith("https://", ignoreCase = true)) &&
            !StalkerPortalClient.isLocalhostUrl(primary)
        ) {
            return primary
        }
        val cleanedCmd = StalkerPortalClient.rewriteLocalhostToOrigin(
            StalkerPortalClient.cleanCmdUrl(item.stalkerCmd),
            portalRefUrl
        )
        if ((cleanedCmd.startsWith("http://", ignoreCase = true) ||
                cleanedCmd.startsWith("https://", ignoreCase = true)) &&
            !StalkerPortalClient.isLocalhostUrl(cleanedCmd)
        ) {
            return cleanedCmd
        }
        val candidate = cleanedCmd.ifBlank { primary }
        if (candidate.isBlank() || StalkerPortalClient.isLocalhostUrl(candidate)) return ""
        if (portalOrigin.isNotBlank() && candidate.startsWith("/")) {
            return portalOrigin.trimEnd('/') + candidate
        }
        return candidate
    }

    private fun formatGroupTitle(item: MediaItemEntity): String {
        val rawGroup = item.groupTitle.trim()
        return when (item.contentType) {
            ContentType.LIVE_TV -> rawGroup.ifBlank { "Live TV" }
            ContentType.MOVIE -> when {
                rawGroup.isBlank() -> "Movies"
                rawGroup.contains("movie", ignoreCase = true) ||
                    rawGroup.contains("vod", ignoreCase = true) ||
                    rawGroup.contains("film", ignoreCase = true) -> rawGroup
                else -> "Movies - $rawGroup"
            }
            ContentType.SERIES -> when {
                rawGroup.isBlank() -> "Series"
                rawGroup.contains("series", ignoreCase = true) ||
                    rawGroup.contains("show", ignoreCase = true) -> rawGroup
                else -> "Series - $rawGroup"
            }
        }
    }

    private fun formatDisplayTitle(item: MediaItemEntity): String {
        if (item.contentType == ContentType.SERIES && item.seriesName.isNotBlank()) {
            val sTag = "S%02dE%02d".format(
                item.seasonNumber.coerceAtLeast(1),
                item.episodeNumber.coerceAtLeast(1)
            )
            val cleanTitle = item.title.trim()
            val cleanSeries = item.seriesName.trim()
            return when {
                cleanTitle.isBlank() || cleanTitle.equals(cleanSeries, ignoreCase = true) ->
                    "$cleanSeries $sTag"
                cleanTitle.contains(sTag, ignoreCase = true) -> cleanTitle
                else -> "$cleanSeries $sTag - $cleanTitle"
            }
        }
        return item.title.trim().ifBlank { "Untitled Stream" }
    }

    private fun extractOrigin(rawUrl: String): String {
        return runCatching {
            val uri = URI(rawUrl.trim())
            val scheme = uri.scheme ?: return@runCatching ""
            val host = uri.host ?: return@runCatching ""
            val portSuffix = if (uri.port != -1) ":${uri.port}" else ""
            "$scheme://$host$portSuffix"
        }.getOrDefault("")
    }

    private fun sanitizeAttr(value: String): String =
        value.replace("\r", " ").replace("\n", " ").replace("\"", "'").trim()

    private fun sanitizeTitle(value: String): String =
        value.replace("\r", " ").replace("\n", " ").trim()

    private fun sanitizeSingleLine(value: String): String =
        value.replace("\r", "").replace("\n", "").trim()
}
