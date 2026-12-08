package com.example.data.parser

import com.example.data.model.ContentType
import com.example.data.model.MediaItemEntity
import java.io.BufferedReader
import java.io.StringReader

object M3uParser {

    private val attrRegex = Regex("""([a-zA-Z0-9_-]+)="([^"]*)"""")
    private val seriesRegexStandard = Regex("""(?i)^(.*?)[\s._-]+[Ss](\d{1,2})[\s._-]*[Ee](\d{1,3})(.*)$""")
    private val seriesRegexAlt = Regex("""(?i)^(.*?)[\s._-]+(\d{1,2})x(\d{1,3})(.*)$""")
    private val yearRegex = Regex("""\((19\d{2}|20\d{2})\)""")

    private val adultKeywords = listOf(
        "18+", "adult", "xxx", "nsfw", "erotic", "mature", "after dark", "horror"
    )
    private val movieKeywords = listOf(
        "movie", "movies", "film", "films", "vod", "cinema", "box office", "4k movies", "premiere"
    )
    private val seriesKeywords = listOf(
        "series", "tv show", "tv shows", "episodes", "season", "drama series", "originals", "anime"
    )
    private val movieExtensions = listOf(".mp4", ".mkv", ".avi", ".mov", ".m4v", ".webm")

    fun parse(content: String, playlistId: Long): List<MediaItemEntity> {
        val results = mutableListOf<MediaItemEntity>()
        val reader = BufferedReader(StringReader(content))

        var currentTitle = ""
        var currentGroup = "Live Channels"
        var currentLogo = ""
        var currentTvgId = ""
        var currentChno = 0
        var currentTypeHint = ""
        var currentDescription = ""
        var currentRating = ""
        var currentUserAgent = ""
        var pendingExtInf = false

        var line: String? = reader.readLine()
        while (line != null) {
            val trimmed = line.trim()
            when {
                trimmed.isEmpty() -> Unit
                trimmed.startsWith("#EXTINF:", ignoreCase = true) -> {
                    pendingExtInf = true
                    currentUserAgent = ""
                    val commaIndex = findMetadataCommaIndex(trimmed)
                    val metadataPart = if (commaIndex != -1) trimmed.substring(8, commaIndex) else trimmed.substring(8)
                    val displayTitle = if (commaIndex != -1 && commaIndex + 1 < trimmed.length) {
                        trimmed.substring(commaIndex + 1).trim()
                    } else {
                        ""
                    }

                    val attrs = mutableMapOf<String, String>()
                    attrRegex.findAll(metadataPart).forEach { match ->
                        attrs[match.groupValues[1].lowercase()] = match.groupValues[2].trim()
                    }

                    currentTvgId = attrs["tvg-id"] ?: ""
                    currentLogo = sanitizeLogoUrl(
                        attrs["tvg-logo"]
                            ?: attrs["logo"]
                            ?: attrs["tvg-icon"]
                            ?: attrs["channel-logo"]
                            ?: attrs["poster"]
                            ?: attrs["cover"]
                            ?: attrs["icon"]
                            ?: ""
                    )
                    currentGroup = attrs["group-title"]?.takeIf { it.isNotBlank() } ?: "General"
                    currentChno = attrs["tvg-chno"]?.toIntOrNull() ?: (results.size + 1)
                    currentTypeHint = attrs["tvg-type"] ?: attrs["content-type"] ?: ""
                    val baseDesc = attrs["tvg-desc"] ?: attrs["description"] ?: ""
                    val castAttr = attrs["tvg-cast"] ?: attrs["cast"] ?: attrs["tvg-actors"] ?: attrs["actors"] ?: ""
                    val directorAttr = attrs["tvg-director"] ?: attrs["director"] ?: ""
                    currentDescription = buildString {
                        append(baseDesc)
                        if (directorAttr.isNotBlank() && !baseDesc.contains("Director:", ignoreCase = true)) {
                            if (isNotBlank()) append("\n")
                            append("Director: ").append(directorAttr)
                        }
                        if (castAttr.isNotBlank() && !baseDesc.contains("Cast:", ignoreCase = true)) {
                            if (isNotBlank()) append("\n")
                            append("Cast: ").append(castAttr)
                        }
                    }
                    currentRating = attrs["tvg-rating"] ?: ""
                    currentTitle = displayTitle.ifBlank { attrs["tvg-name"] ?: "Channel ${results.size + 1}" }
                }

                trimmed.startsWith("#EXTIMG:", ignoreCase = true) -> {
                    val img = sanitizeLogoUrl(trimmed.substringAfter(":").trim())
                    if (img.isNotBlank()) currentLogo = img
                }

                trimmed.startsWith("#EXTGRP:", ignoreCase = true) -> {
                    val grp = trimmed.substringAfter(":").trim()
                    if (grp.isNotBlank()) currentGroup = grp
                }

                trimmed.startsWith("#EXTVLCOPT:http-user-agent=", ignoreCase = true) -> {
                    currentUserAgent = trimmed.substringAfter("=").trim()
                }

                trimmed.startsWith("#") -> {
                    // Other comment or directive, ignore
                }

                trimmed.startsWith("http://", ignoreCase = true) ||
                    trimmed.startsWith("https://", ignoreCase = true) ||
                    trimmed.startsWith("rtmp://", ignoreCase = true) ||
                    trimmed.startsWith("rtsp://", ignoreCase = true) -> {
                    val streamUrl = trimmed
                    val rawTitle = if (pendingExtInf) currentTitle else extractTitleFromUrl(streamUrl, results.size + 1)
                    val classified = classifyItem(
                        playlistId = playlistId,
                        rawTitle = rawTitle,
                        streamUrl = streamUrl,
                        logoUrl = currentLogo,
                        groupTitle = currentGroup,
                        tvgId = currentTvgId,
                        channelNumber = if (currentChno > 0) currentChno else results.size + 1,
                        typeHint = currentTypeHint,
                        description = currentDescription,
                        ratingHint = currentRating,
                        userAgent = currentUserAgent
                    )
                    results.add(classified)

                    // Reset for next entry
                    pendingExtInf = false
                    currentTitle = ""
                    currentLogo = ""
                    currentTvgId = ""
                    currentChno = 0
                    currentTypeHint = ""
                    currentDescription = ""
                    currentRating = ""
                    currentUserAgent = ""
                }
            }
            line = reader.readLine()
        }

        return results
    }

    private fun findMetadataCommaIndex(extInfLine: String): Int {
        var inQuotes = false
        for (i in extInfLine.indices) {
            when (extInfLine[i]) {
                '"' -> inQuotes = !inQuotes
                ',' -> if (!inQuotes) return i
            }
        }
        return -1
    }

    private fun sanitizeLogoUrl(raw: String): String {
        val cleaned = raw.trim()
        if (cleaned.isBlank() ||
            cleaned.equals("null", ignoreCase = true) ||
            cleaned.equals("none", ignoreCase = true) ||
            cleaned.equals("n/a", ignoreCase = true)
        ) {
            return ""
        }
        return if (cleaned.startsWith("http://", true) || cleaned.startsWith("https://", true)) {
            cleaned
        } else {
            ""
        }
    }

    private fun extractTitleFromUrl(url: String, index: Int): String {
        val lastSegment = url.substringAfterLast('/').substringBefore('?').substringBefore('.')
        return lastSegment.replace('_', ' ').replace('-', ' ').trim()
            .takeIf { it.isNotBlank() } ?: "Stream $index"
    }

    private fun classifyItem(
        playlistId: Long,
        rawTitle: String,
        streamUrl: String,
        logoUrl: String,
        groupTitle: String,
        tvgId: String,
        channelNumber: Int,
        typeHint: String,
        description: String,
        ratingHint: String,
        userAgent: String
    ): MediaItemEntity {
        val lowerGroup = groupTitle.lowercase()
        val lowerUrl = streamUrl.lowercase()
        val lowerTitle = rawTitle.lowercase()
        val lowerHint = typeHint.lowercase()

        val yearMatch = yearRegex.find(rawTitle)
        val extractedYear = yearMatch?.groupValues?.get(1) ?: ""

        // Check Series pattern first
        val standardSeriesMatch = seriesRegexStandard.find(rawTitle)
        val altSeriesMatch = if (standardSeriesMatch == null) seriesRegexAlt.find(rawTitle) else null
        val seriesMatch = standardSeriesMatch ?: altSeriesMatch

        val isAdult = adultKeywords.any { kw ->
            lowerGroup.contains(kw) || lowerTitle.contains(kw)
        }

        val contentType: ContentType
        var seriesName = ""
        var seasonNum = 1
        var episodeNum = 1
        var cleanTitle = rawTitle

        when {
            lowerHint == "series" || seriesMatch != null || lowerUrl.contains("/series/") -> {
                contentType = ContentType.SERIES
                if (seriesMatch != null) {
                    seriesName = seriesMatch.groupValues[1].trim().trimEnd('-', '|', ':').trim()
                        .ifEmpty { rawTitle }
                    seasonNum = seriesMatch.groupValues[2].toIntOrNull() ?: 1
                    episodeNum = seriesMatch.groupValues[3].toIntOrNull() ?: 1
                    val epSuffix = seriesMatch.groupValues[4].trim().trimStart('-', '|', ':').trim()
                    cleanTitle = if (epSuffix.isNotEmpty()) {
                        "E${episodeNum.toString().padStart(2, '0')} · $epSuffix"
                    } else {
                        "Season $seasonNum, Episode $episodeNum"
                    }
                } else {
                    seriesName = rawTitle.replace(yearRegex, "").trim()
                }
            }

            lowerHint == "movie" ||
                lowerUrl.contains("/movie/") ||
                movieExtensions.any { lowerUrl.substringBefore('?').endsWith(it) } ||
                movieKeywords.any { lowerGroup.contains(it) } -> {
                contentType = ContentType.MOVIE
                cleanTitle = rawTitle.replace(yearRegex, "").trim().ifEmpty { rawTitle }
            }

            seriesKeywords.any { lowerGroup.contains(it) } -> {
                contentType = ContentType.SERIES
                seriesName = rawTitle.replace(yearRegex, "").trim()
            }

            else -> {
                contentType = ContentType.LIVE_TV
            }
        }

        val resolvedRating = ratingHint.ifBlank {
            when {
                isAdult -> "18+"
                lowerTitle.contains("4k") || lowerTitle.contains("uhd") -> "4K UHD"
                lowerTitle.contains("fhd") || lowerTitle.contains("1080") -> "Full HD"
                contentType == ContentType.LIVE_TV -> "LIVE HD"
                else -> "HD"
            }
        }

        val resolvedDesc = description.ifBlank {
            when (contentType) {
                ContentType.LIVE_TV -> "Live IPTV broadcast channel from $groupTitle. Supports built-in Media3 ExoPlayer and external players."
                ContentType.MOVIE -> "Feature film in $groupTitle${if (extractedYear.isNotEmpty()) " ($extractedYear)" else ""}. Stream instantly in HD."
                ContentType.SERIES -> "Episode from $seriesName ($groupTitle). Watch seamlessly with resume progress and episode switcher."
            }
        }

        return MediaItemEntity(
            playlistId = playlistId,
            title = cleanTitle,
            streamUrl = streamUrl,
            logoUrl = logoUrl,
            groupTitle = groupTitle,
            tvgId = tvgId,
            channelNumber = channelNumber,
            contentType = contentType,
            seriesName = seriesName,
            seasonNumber = seasonNum,
            episodeNumber = episodeNum,
            year = extractedYear,
            ratingLabel = resolvedRating,
            description = resolvedDesc,
            isAdult = isAdult,
            userAgent = userAgent
        )
    }
}
