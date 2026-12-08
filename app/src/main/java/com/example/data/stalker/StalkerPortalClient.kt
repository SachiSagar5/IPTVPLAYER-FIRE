package com.example.data.stalker

import com.example.data.model.CatalogPriority
import com.example.data.model.ContentType
import com.example.data.model.MediaItemEntity
import com.example.data.network.AppHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.random.Random

data class StalkerCredentials(
    val portalUrl: String,
    val macAddress: String,
    val serialNumber: String = "",
    val deviceId1: String = "",
    val deviceId2: String = "",
    val knownEndpoint: String = ""
)

data class StalkerSession(
    val endpointUrl: String,
    val refererUrl: String,
    val macAddress: String,
    val serialNumber: String,
    val deviceId1: String,
    val deviceId2: String,
    val token: String,
    val random: String,
    val cookieHeader: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class StalkerSyncResult(
    val endpointUrl: String,
    val items: List<MediaItemEntity>
)

data class StalkerResolvedStream(
    val streamUrl: String,
    val headers: Map<String, String>,
    val userAgent: String = StalkerPortalClient.MAG_USER_AGENT
) {
    fun serializedHeaders(): String = StalkerPortalClient.serializeHeaders(headers)
}

/**
 * Stalker / Ministra MAG STB Middleware Client modeled after 4gray/iptvnator.
 *
 * Key protocol details implemented:
 * 1. Proper Referer normalization (`.../stalker_portal/server/load.php` -> `.../stalker_portal/c/`).
 * 2. Stateful PHP session cookie preservation (`PHPSESSID` + `mac=...; stb_lang=en; timezone=Europe/Kiev`).
 * 3. Handshake -> `token` & `random` salt -> Full `get_profile` with `sn`, `device_id`, `device_id2`,
 *    `metrics`, `signature`, `hw_version`, `hw_version_2`, `auth_second_step`, and `prehash` retry.
 * 4. Live TV (`get_all_channels` with automatic fallback to paginated `get_ordered_list`),
 *    VOD Movies (`vod` categories + paginated list + file `cmd` lookup),
 *    and Series (catalog + on-demand Season & Episode loading via `movie_id` & `season_id`).
 * 5. Dynamic `create_link` resolution supporting Live (`itv`), Movies (`vod`), and Series (`vod` + `series=<ep>`).
 */
class StalkerPortalClient {

    private val client = AppHttpClient.shared.newBuilder()
        .readTimeout(35, TimeUnit.SECONDS)
        .build()

    private val sessionCache = ConcurrentHashMap<String, StalkerSession>()
    private val adultKeywords = listOf("18+", "adult", "xxx", "nsfw", "erotic", "mature")

    companion object {
        const val MAG_USER_AGENT =
            "Mozilla/5.0 (QtEmbedded; U; Linux; C) AppleWebKit/533.3 (KHTML, like Gecko) MAG200 stbapp ver: 2 rev: 250 Safari/533.3"
        const val MAG_X_USER_AGENT = "Model: MAG250; Link: WiFi"
        private const val STB_VER =
            "ImageDescription: 0.2.18-r14-pub-250; ImageDate: Fri Jan 15 15:20:44 EET 2016; PORTAL version: 5.1.0; API Version: JS API version: 328; STB API version: 134; Player Engine version: 0x566"

        private val macRegex = Regex("^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$")

        fun isValidMac(mac: String): Boolean = macRegex.matches(mac.trim())

        fun normalizeMac(raw: String): String {
            val cleaned = raw.trim().uppercase().replace("-", ":")
            if (isValidMac(cleaned)) return cleaned
            val hexOnly = cleaned.filter { it in '0'..'9' || it in 'A'..'F' }
            if (hexOnly.length == 12) {
                return hexOnly.chunked(2).joinToString(":")
            }
            return cleaned
        }

        fun generateRandomMagMac(): String {
            val bytes = List(3) { "%02X".format(Random.nextInt(0, 256)) }
            return "00:1A:79:${bytes.joinToString(":")}"
        }

        fun deriveSerialFromMac(mac: String): String =
            hashHex("MD5", mac.uppercase()).take(13).uppercase()

        fun deriveDeviceId(mac: String, sn: String): String =
            hashHex("SHA-256", "${mac.uppercase()}$sn").uppercase()

        fun deriveReferer(portalOrEndpointUrl: String): String {
            val trimmed = portalOrEndpointUrl.trim().trimEnd('/')
            return when {
                trimmed.endsWith("/server/load.php", ignoreCase = true) ->
                    trimmed.removeSuffix("/server/load.php").removeSuffix("/SERVER/LOAD.PHP") + "/c/"
                trimmed.endsWith("/portal.php", ignoreCase = true) ->
                    trimmed.removeSuffix("/portal.php").removeSuffix("/PORTAL.PHP") + "/c/"
                trimmed.endsWith("/c", ignoreCase = true) -> "$trimmed/"
                else -> "$trimmed/c/"
            }
        }

        fun cleanCmdUrl(rawCmd: String): String {
            val trimmed = rawCmd.trim().replace("\\/", "/")
            if (trimmed.isEmpty()) return ""
            val parts = trimmed.split(Regex("\\s+"))
            return when {
                parts.size >= 2 && (parts[0].equals("ffmpeg", true) ||
                    parts[0].equals("ffrt", true) ||
                    parts[0].equals("ffrt2", true) ||
                    parts[0].equals("ffrt3", true) ||
                    parts[0].equals("ffrt4", true) ||
                    parts[0].equals("auto", true) ||
                    parts[0].equals("solution", true)) -> parts[1].trim()

                trimmed.startsWith("http://", true) ||
                    trimmed.startsWith("https://", true) ||
                    trimmed.startsWith("rtmp://", true) ||
                    trimmed.startsWith("rtsp://", true) -> trimmed

                else -> parts.firstOrNull {
                    it.startsWith("http://", true) || it.startsWith("https://", true)
                } ?: trimmed
            }
        }

        fun serializeHeaders(headers: Map<String, String>): String =
            headers.entries
                .filter { it.key.isNotBlank() && it.value.isNotBlank() }
                .joinToString("\n") { "${it.key}: ${it.value}" }

        fun parseHeaders(raw: String): Map<String, String> {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return emptyMap()
            val result = linkedMapOf<String, String>()
            val lines = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
            var matchedStructured = false
            for (line in lines) {
                val colonIdx = line.indexOf(':')
                if (colonIdx > 0) {
                    val key = line.substring(0, colonIdx).trim()
                    val value = line.substring(colonIdx + 1).trim()
                    if (key.all { it.isLetterOrDigit() || it == '-' } && value.isNotEmpty()) {
                        result[key] = value
                        matchedStructured = true
                    }
                }
            }
            if (!matchedStructured) {
                result["Cookie"] = trimmed
            }
            return result
        }

        private fun hashHex(algorithm: String, input: String): String {
            val bytes = MessageDigest.getInstance(algorithm).digest(input.toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }

    fun authenticate(creds: StalkerCredentials, forceRefresh: Boolean = false): StalkerSession {
        val mac = normalizeMac(creds.macAddress)
        require(isValidMac(mac)) {
            "Invalid MAC address format. Expected format: 00:1A:79:XX:XX:XX"
        }

        val cleanPortal = creds.portalUrl.trim().trimEnd('/')
        require(
            cleanPortal.startsWith("http://", ignoreCase = true) ||
                cleanPortal.startsWith("https://", ignoreCase = true)
        ) {
            "Portal URL must start with http:// or https://"
        }

        val sn = creds.serialNumber.trim().ifBlank { deriveSerialFromMac(mac) }
        val devId1 = creds.deviceId1.trim().ifBlank { deriveDeviceId(mac, sn) }
        val devId2 = creds.deviceId2.trim().ifBlank { devId1 }

        val cacheKey = "$cleanPortal|$mac|$sn|$devId1"
        if (!forceRefresh) {
            val cached = sessionCache[cacheKey]
            if (cached != null && System.currentTimeMillis() - cached.createdAtMs < 4 * 60 * 1000L) {
                return cached
            }
        }

        val candidateEndpoints = buildCandidateEndpoints(cleanPortal, creds.knownEndpoint)
        var lastError: Throwable? = null

        for (endpoint in candidateEndpoints) {
            try {
                val referer = deriveReferer(endpoint)
                val cookies = linkedMapOf(
                    "mac" to urlEncode(mac),
                    "stb_lang" to "en",
                    "timezone" to urlEncode("Europe/Kiev")
                )

                // Step 1: Handshake
                val handshakeUrl = "$endpoint?type=stb&action=handshake&token=&prehash=0&JsHttpRequest=1-xml"
                val handshakeJson = executeJsonGet(handshakeUrl, cookies, referer, token = null)
                val jsObj = handshakeJson.optJSONObject("js") ?: continue
                var token = jsObj.optString("token").trim()
                val random = jsObj.optString("random").trim()
                if (token.isBlank()) continue

                // If server requires prehash second-step handshake
                val prehash = if (random.isNotBlank()) {
                    hashHex("SHA-1", "$token$random")
                } else {
                    ""
                }

                // Step 2: Full MAG250 get_profile activation (exact iptvnator / STBEmu params)
                val signature = if (devId1.isNotBlank() && random.isNotBlank()) {
                    hashHex("SHA-256", "$devId1$sn$mac$random").uppercase()
                } else {
                    ""
                }
                val hwVersion2 = hashHex("SHA-1", "$mac$sn").take(40)
                val timestamp = System.currentTimeMillis() / 1000L

                val metricsJson = JSONObject().apply {
                    put("mac", mac)
                    put("sn", sn)
                    put("model", "MAG250")
                    put("type", "STB")
                    put("uid", devId1)
                    put("random", random)
                }.toString()

                val profileUrl = buildString {
                    append(endpoint)
                    append("?type=stb&action=get_profile&hd=1")
                    append("&ver=").append(urlEncode(STB_VER))
                    append("&num_banks=2")
                    append("&sn=").append(urlEncode(sn))
                    append("&stb_type=MAG250")
                    append("&image_version=218")
                    append("&video_out=hdmi")
                    append("&device_id=").append(urlEncode(devId1))
                    append("&device_id2=").append(urlEncode(devId2))
                    append("&signature=").append(urlEncode(signature))
                    append("&auth_second_step=1")
                    append("&hw_version=1.7-BD-00")
                    append("&not_valid_token=0")
                    append("&client_type=STB")
                    append("&hw_version_2=").append(urlEncode(hwVersion2))
                    append("&timestamp=").append(timestamp)
                    append("&api_signature=263")
                    append("&metrics=").append(urlEncode(metricsJson))
                    append("&JsHttpRequest=1-xml")
                }

                val profileResponse = runCatching {
                    executeJsonGet(profileUrl, cookies, referer, token)
                }.getOrNull()

                // Some Stalker portals issue a refreshed token when prehash is sent in a 2nd handshake
                val profileId = profileResponse?.optJSONObject("js")?.optString("id").orEmpty()
                if (profileId.isBlank() && prehash.isNotBlank()) {
                    runCatching {
                        val secondHandshakeUrl =
                            "$endpoint?type=stb&action=handshake&token=${urlEncode(token)}&prehash=${urlEncode(prehash)}&JsHttpRequest=1-xml"
                        val secondJson = executeJsonGet(secondHandshakeUrl, cookies, referer, token)
                        val newToken = secondJson.optJSONObject("js")?.optString("token").orEmpty()
                        if (newToken.isNotBlank()) {
                            token = newToken
                            executeJsonGet(profileUrl, cookies, referer, token)
                        }
                    }
                }

                // Also call get_localization (some Ministra builds initialize session language state here)
                runCatching {
                    val locUrl = "$endpoint?type=stb&action=get_localization&JsHttpRequest=1-xml"
                    executeJsonGet(locUrl, cookies, referer, token)
                }

                val cookieString = cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
                val session = StalkerSession(
                    endpointUrl = endpoint,
                    refererUrl = referer,
                    macAddress = mac,
                    serialNumber = sn,
                    deviceId1 = devId1,
                    deviceId2 = devId2,
                    token = token,
                    random = random,
                    cookieHeader = cookieString
                )
                sessionCache[cacheKey] = session
                return session
            } catch (e: Throwable) {
                lastError = e
            }
        }

        throw IOException(
            "Unable to authenticate with Stalker Portal (${lastError?.localizedMessage ?: "handshake rejected"}). Verify Portal URL, MAC, Serial Number, and Device IDs."
        )
    }

    fun syncCatalog(creds: StalkerCredentials, playlistId: Long): StalkerSyncResult {
        val session = authenticate(creds, forceRefresh = true)
        val baseHost = extractOrigin(session.endpointUrl)
        val allItems = mutableListOf<MediaItemEntity>()

        // 1. Live TV Genres & Channels (get_all_channels -> fallback to paginated get_ordered_list)
        val liveGenres = fetchGenresMap(session, type = "itv", action = "get_genres")
        allItems += fetchLiveChannels(session, playlistId, baseHost, liveGenres)

        // 2. VOD Movies (handles portals that mix series inside VOD via is_series == 1)
        val vodGenres = fetchGenresMap(session, type = "vod", action = "get_categories")
        allItems += fetchVodItems(session, playlistId, baseHost, vodGenres, maxPages = 5)

        // 3. Series Catalog
        val seriesGenres = fetchGenresMap(session, type = "series", action = "get_categories")
        allItems += fetchSeriesCatalog(session, playlistId, baseHost, seriesGenres, maxPages = 4)

        if (allItems.isEmpty()) {
            throw IOException(
                "Authenticated with Stalker Portal, but 0 channels/movies/series were returned. Check if this MAC & Device ID subscription is active."
            )
        }

        return StalkerSyncResult(
            endpointUrl = session.endpointUrl,
            items = allItems
        )
    }

    /**
     * Loads real Seasons and Episodes for a Stalker Series on demand (matching iptvnator's series flow).
     */
    fun fetchSeriesEpisodes(
        creds: StalkerCredentials,
        playlistId: Long,
        seriesName: String,
        seriesId: String,
        groupTitle: String,
        posterUrl: String,
        year: String,
        ratingLabel: String,
        description: String,
        isAdult: Boolean
    ): List<MediaItemEntity> {
        if (seriesId.isBlank()) return emptyList()
        val session = authenticate(creds)
        val baseHost = extractOrigin(session.endpointUrl)
        val episodes = mutableListOf<MediaItemEntity>()

        // Try type=series first, then type=vod (some portals serve series under type=vod)
        val seasonTypes = listOf("series", "vod")
        for (reqType in seasonTypes) {
            val seasonsJson = runCatching {
                val url =
                    "${session.endpointUrl}?type=$reqType&action=get_ordered_list&movie_id=${urlEncode(seriesId)}&season_id=0&episode_id=0&p=1&JsHttpRequest=1-xml"
                executeAuthedGet(url, session)
            }.getOrNull() ?: continue

            val seasonsArr = extractDataArray(seasonsJson)
            if (seasonsArr.length() == 0) continue

            for (sIdx in 0 until seasonsArr.length()) {
                val seasonObj = seasonsArr.optJSONObject(sIdx) ?: continue
                val seasonId = seasonObj.optString("id").trim()
                val seasonName = seasonObj.optString("name").trim()
                val seasonCmd = seasonObj.optString("cmd").trim()
                val seasonNum = extractFirstInt(seasonName) ?: (sIdx + 1)

                // Pattern A: Stalker returns an integer array `series: [1, 2, 3, ...]` inside each season object
                val epNumbersArr = seasonObj.optJSONArray("series")
                if (epNumbersArr != null && epNumbersArr.length() > 0 && seasonCmd.isNotBlank()) {
                    for (eIdx in 0 until epNumbersArr.length()) {
                        val epNum = epNumbersArr.optInt(eIdx, eIdx + 1)
                        episodes.add(
                            MediaItemEntity(
                                playlistId = playlistId,
                                title = "Episode $epNum",
                                streamUrl = cleanCmdUrl(seasonCmd),
                                logoUrl = posterUrl,
                                groupTitle = groupTitle,
                                tvgId = "${seriesId}_s${seasonNum}_e$epNum",
                                contentType = ContentType.SERIES,
                                seriesName = seriesName,
                                seasonNumber = seasonNum,
                                episodeNumber = epNum,
                                year = year,
                                ratingLabel = ratingLabel,
                                description = description,
                                isAdult = isAdult,
                                userAgent = MAG_USER_AGENT,
                                stalkerCmd = seasonCmd,
                                stalkerType = "vod",
                                stalkerMovieId = seriesId,
                                stalkerSeasonId = seasonId,
                                stalkerSeriesParam = epNum.toString(),
                                extraHeaders = session.cookieHeader
                            )
                        )
                    }
                } else if (seasonId.isNotBlank()) {
                    // Pattern B: Fetch episode objects for this season_id
                    val epJson = runCatching {
                        val epUrl =
                            "${session.endpointUrl}?type=$reqType&action=get_ordered_list&movie_id=${urlEncode(seriesId)}&season_id=${urlEncode(seasonId)}&episode_id=0&p=1&JsHttpRequest=1-xml"
                        executeAuthedGet(epUrl, session)
                    }.getOrNull()
                    val epArr = epJson?.let { extractDataArray(it) } ?: JSONArray()
                    for (eIdx in 0 until epArr.length()) {
                        val epObj = epArr.optJSONObject(eIdx) ?: continue
                        val epTitle = epObj.optString("name").trim().ifBlank { "Episode ${eIdx + 1}" }
                        val epCmd = epObj.optString("cmd").trim().ifBlank { seasonCmd }
                        val epSeriesNum = epObj.optString("series_number")
                            .ifBlank { epObj.optString("episode_number") }
                            .toIntOrNull() ?: (eIdx + 1)
                        val epLogo = resolveLogoUrl(epObj.optString("screenshot_uri"), baseHost).ifBlank { posterUrl }
                        val epDesc = epObj.optString("description").trim().ifBlank { description }

                        episodes.add(
                            MediaItemEntity(
                                playlistId = playlistId,
                                title = epTitle,
                                streamUrl = cleanCmdUrl(epCmd),
                                logoUrl = epLogo,
                                groupTitle = groupTitle,
                                tvgId = epObj.optString("id", "${seriesId}_s${seasonNum}_e$epSeriesNum"),
                                contentType = ContentType.SERIES,
                                seriesName = seriesName,
                                seasonNumber = seasonNum,
                                episodeNumber = epSeriesNum,
                                year = year,
                                ratingLabel = ratingLabel,
                                description = epDesc,
                                isAdult = isAdult,
                                userAgent = MAG_USER_AGENT,
                                stalkerCmd = epCmd,
                                stalkerType = "vod",
                                stalkerMovieId = seriesId,
                                stalkerSeasonId = seasonId,
                                stalkerSeriesParam = epSeriesNum.toString(),
                                extraHeaders = session.cookieHeader
                            )
                        )
                    }
                }
            }
            if (episodes.isNotEmpty()) break
        }

        return episodes
    }

    /**
     * Resolves a fresh playable stream URL via Stalker `create_link` right before playback.
     * Returns [StalkerResolvedStream] with full portal headers (Cookie, Referer, Authorization, X-User-Agent)
     * so ExoPlayer does not receive HTTP 403 from header-checked Stalker / Ministra streams.
     */
    fun resolvePlayableStreamUrl(
        creds: StalkerCredentials,
        item: MediaItemEntity,
        forceRefresh: Boolean = false
    ): StalkerResolvedStream {
        val directFallback = cleanCmdUrl(item.streamUrl.ifBlank { item.stalkerCmd })
        var session = authenticate(creds, forceRefresh = forceRefresh)

        val resolved = runCatching {
            resolveWithSession(session, item)
        }.getOrElse {
            // Re-authenticate once in case token expired on portal
            session = authenticate(creds, forceRefresh = true)
            resolveWithSession(session, item)
        }

        val finalUrl = rewriteLocalhostIfNeeded(resolved.ifBlank { directFallback }, session.endpointUrl)
        val headers = linkedMapOf(
            "Cookie" to session.cookieHeader,
            "Referer" to session.refererUrl,
            "Authorization" to "Bearer ${session.token}",
            "X-User-Agent" to MAG_X_USER_AGENT,
            "Accept" to "*/*"
        )
        return StalkerResolvedStream(
            streamUrl = finalUrl,
            headers = headers,
            userAgent = MAG_USER_AGENT
        )
    }

    private fun rewriteLocalhostIfNeeded(url: String, endpointUrl: String): String {
        val lower = url.lowercase()
        if (!lower.startsWith("http://localhost") && !lower.startsWith("http://127.0.0.1")) {
            return url
        }
        val origin = extractOrigin(endpointUrl)
        val path = url.substringAfter("localhost", "").ifBlank { url.substringAfter("127.0.0.1", "") }
        val cleanPath = path.replaceFirst(Regex("^:\\d+"), "")
        return if (cleanPath.startsWith("/")) "$origin$cleanPath" else "$origin/$cleanPath"
    }

    private fun resolveWithSession(session: StalkerSession, item: MediaItemEntity): String {
        val targetType = when (item.contentType) {
            ContentType.LIVE_TV -> "itv"
            ContentType.MOVIE -> "vod"
            ContentType.SERIES -> "vod"
        }

        var cmdToUse = item.stalkerCmd.trim()

        // For VOD movies on Stalker portals (like iptvnator), fetch the file entry cmd via movie_id if needed
        if (item.contentType == ContentType.MOVIE && item.stalkerMovieId.isNotBlank() &&
            (!cmdToUse.startsWith("http", ignoreCase = true) && !cmdToUse.startsWith("/media/file_"))
        ) {
            runCatching {
                val fileUrl =
                    "${session.endpointUrl}?type=vod&action=get_ordered_list&movie_id=${urlEncode(item.stalkerMovieId)}&p=1&JsHttpRequest=1-xml"
                val fileJson = executeAuthedGet(fileUrl, session)
                val firstFile = extractDataArray(fileJson).optJSONObject(0)
                val fileCmd = firstFile?.optString("cmd")?.trim().orEmpty()
                if (fileCmd.isNotBlank()) cmdToUse = fileCmd
            }
        }

        val seriesParam = if (item.contentType == ContentType.SERIES) {
            item.stalkerSeriesParam.ifBlank { item.episodeNumber.toString() }
        } else {
            ""
        }

        val encodedCmd = urlEncode(cmdToUse)
        val createLinkUrl = if (targetType == "itv") {
            "${session.endpointUrl}?type=itv&action=create_link&cmd=$encodedCmd&series=&forced_storage=0&disable_ad=0&download=0&force_ch_link_check=0&JsHttpRequest=1-xml"
        } else {
            "${session.endpointUrl}?type=$targetType&action=create_link&cmd=$encodedCmd&series=${urlEncode(seriesParam)}&forced_storage=undefined&disable_ad=0&download=0&JsHttpRequest=1-xml"
        }

        val json = executeAuthedGet(createLinkUrl, session)
        val resolvedCmd = json.optJSONObject("js")?.optString("cmd").orEmpty()
        var cleaned = cleanCmdUrl(resolvedCmd)

        // Fallback 1: retry ITV with forced_storage=undefined if forced_storage=0 returned blank
        if (cleaned.isBlank() && targetType == "itv") {
            val altItvUrl =
                "${session.endpointUrl}?type=itv&action=create_link&cmd=$encodedCmd&series=&forced_storage=undefined&disable_ad=0&download=0&JsHttpRequest=1-xml"
            val altJson = executeAuthedGet(altItvUrl, session)
            cleaned = cleanCmdUrl(altJson.optJSONObject("js")?.optString("cmd").orEmpty())
        }

        // Fallback 2: if series create_link under type=vod returned empty, try type=series
        if (cleaned.isBlank() && item.contentType == ContentType.SERIES) {
            val altUrl =
                "${session.endpointUrl}?type=series&action=create_link&cmd=$encodedCmd&series=${urlEncode(seriesParam)}&forced_storage=undefined&disable_ad=0&download=0&JsHttpRequest=1-xml"
            val altJson = executeAuthedGet(altUrl, session)
            cleaned = cleanCmdUrl(altJson.optJSONObject("js")?.optString("cmd").orEmpty())
        }

        if (cleaned.isBlank()) {
            throw IOException("Portal returned empty playback link.")
        }
        return cleaned
    }

    private fun fetchGenresMap(session: StalkerSession, type: String, action: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        runCatching {
            val url = "${session.endpointUrl}?type=$type&action=$action&JsHttpRequest=1-xml"
            val json = executeAuthedGet(url, session)
            val arr = json.optJSONArray("js") ?: return@runCatching
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val title = obj.optString("title").ifBlank { obj.optString("alias") }
                if (id.isNotBlank() && title.isNotBlank() && title != "*") {
                    map[id] = title
                }
            }
        }
        return map
    }

    private fun fetchLiveChannels(
        session: StalkerSession,
        playlistId: Long,
        baseHost: String,
        genres: Map<String, String>
    ): List<MediaItemEntity> {
        val result = mutableListOf<MediaItemEntity>()

        // Primary: get_all_channels
        runCatching {
            val url = "${session.endpointUrl}?type=itv&action=get_all_channels&JsHttpRequest=1-xml"
            val json = executeAuthedGet(url, session)
            val dataArray = extractDataArray(json)
            parseLiveChannelArray(dataArray, playlistId, baseHost, genres, session, result)
        }

        // Fallback: paginated get_ordered_list (needed on portals that disable get_all_channels)
        if (result.isEmpty()) {
            for (page in 1..10) {
                val beforeCount = result.size
                runCatching {
                    val url =
                        "${session.endpointUrl}?type=itv&action=get_ordered_list&genre=*&force_ch_link_check=&fav=0&sortby=number&hd=0&p=$page&JsHttpRequest=1-xml"
                    val json = executeAuthedGet(url, session)
                    val dataArray = extractDataArray(json)
                    parseLiveChannelArray(dataArray, playlistId, baseHost, genres, session, result)
                }
                if (result.size - beforeCount < 14) break
            }
        }

        return result
    }

    private fun parseLiveChannelArray(
        dataArray: JSONArray,
        playlistId: Long,
        baseHost: String,
        genres: Map<String, String>,
        session: StalkerSession,
        out: MutableList<MediaItemEntity>
    ) {
        for (i in 0 until dataArray.length()) {
            val obj = dataArray.optJSONObject(i) ?: continue
            val title = obj.optString("name").trim()
            val rawCmd = obj.optString("cmd").trim()
            if (title.isBlank() || rawCmd.isBlank()) continue

            val genreId = obj.optString("tv_genre_id")
            val group = genres[genreId]?.takeIf { it.isNotBlank() } ?: "Stalker Live TV"
            val rawLogo = firstNonBlankField(obj, "logo", "logo_url", "pic", "icon")
            val logo = resolveLogoUrl(rawLogo, baseHost, session.endpointUrl, isChannelLogo = true)
            val chNum = obj.optString("number").toIntOrNull() ?: (out.size + 1)
            val censored = obj.optInt("censored", 0) == 1 || isAdultTitleOrGroup(title, group)

            out.add(
                MediaItemEntity(
                    playlistId = playlistId,
                    title = title,
                    streamUrl = cleanCmdUrl(rawCmd),
                    logoUrl = logo,
                    groupTitle = group,
                    tvgId = obj.optString("xmltv_id", obj.optString("id")),
                    channelNumber = chNum,
                    contentType = ContentType.LIVE_TV,
                    ratingLabel = if (censored) "18+" else if (obj.optInt("hd", 0) == 1) "LIVE HD" else "LIVE",
                    description = "Live Stalker Portal channel #$chNum in $group.",
                    isAdult = censored,
                    userAgent = MAG_USER_AGENT,
                    stalkerCmd = rawCmd,
                    stalkerType = "itv",
                    extraHeaders = session.cookieHeader
                )
            )
        }
    }

    private fun fetchVodItems(
        session: StalkerSession,
        playlistId: Long,
        baseHost: String,
        genres: Map<String, String>,
        maxPages: Int
    ): List<MediaItemEntity> {
        val result = mutableListOf<MediaItemEntity>()
        val seenIds = HashSet<String>()

        fun parseVodPage(categoryId: String, page: Int): List<MediaItemEntity> {
            return runCatching {
                val url =
                    "${session.endpointUrl}?type=vod&action=get_ordered_list&category=${urlEncode(categoryId)}&sortby=added&p=$page&JsHttpRequest=1-xml"
                val json = executeAuthedGet(url, session)
                val arr = extractDataArray(json)
                val parsed = mutableListOf<MediaItemEntity>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val title = obj.optString("name").trim()
                    val rawCmd = obj.optString("cmd").trim()
                    val itemId = obj.optString("id").trim()
                    if (title.isBlank()) continue

                    val isSeriesFlag = obj.optInt("is_series", 0) == 1
                    val catId = obj.optString("category_id").ifBlank { if (categoryId != "*") categoryId else "" }
                    val group = genres[catId]?.takeIf { it.isNotBlank() }
                        ?: if (isSeriesFlag) "Stalker Series" else "Stalker Movies"
                    val rawLogo = firstNonBlankField(obj, "screenshot_uri", "screenshot", "poster", "pic", "cover", "logo")
                    val logo = resolveLogoUrl(rawLogo, baseHost, session.endpointUrl, isChannelLogo = false)
                    val year = obj.optString("year").trim()
                    val desc = obj.optString("description").trim()
                        .ifBlank { "On-demand title from Stalker Portal ($group)." }
                    val censored = obj.optInt("censored", 0) == 1 || isAdultTitleOrGroup(title, group)
                    val rating = obj.optString("rating_imdb").takeIf { it.isNotBlank() && it != "0" }
                        ?.let { "IMDb $it" } ?: if (censored) "18+" else "HD"

                    val dedupeKey = itemId.ifBlank { "${title}_$group" }
                    if (!seenIds.add(dedupeKey)) continue

                    if (isSeriesFlag) {
                        parsed.add(
                            MediaItemEntity(
                                playlistId = playlistId,
                                title = "Episode 1",
                                streamUrl = cleanCmdUrl(rawCmd),
                                logoUrl = logo,
                                groupTitle = group,
                                tvgId = itemId,
                                contentType = ContentType.SERIES,
                                seriesName = title,
                                seasonNumber = 1,
                                episodeNumber = 1,
                                year = year,
                                ratingLabel = rating,
                                description = desc,
                                isAdult = censored,
                                userAgent = MAG_USER_AGENT,
                                stalkerCmd = rawCmd,
                                stalkerType = "series",
                                stalkerMovieId = itemId,
                                extraHeaders = session.cookieHeader
                            )
                        )
                    } else if (rawCmd.isNotBlank() || itemId.isNotBlank()) {
                        parsed.add(
                            MediaItemEntity(
                                playlistId = playlistId,
                                title = title,
                                streamUrl = cleanCmdUrl(rawCmd),
                                logoUrl = logo,
                                groupTitle = group,
                                tvgId = itemId,
                                contentType = ContentType.MOVIE,
                                year = year,
                                ratingLabel = rating,
                                description = desc,
                                isAdult = censored,
                                userAgent = MAG_USER_AGENT,
                                stalkerCmd = rawCmd,
                                stalkerType = "vod",
                                stalkerMovieId = itemId,
                                extraHeaders = session.cookieHeader
                            )
                        )
                    }
                }
                parsed
            }.getOrDefault(emptyList())
        }

        // Priority 1: Fetch dedicated Kannada / Sandalwood movie categories first so they always appear at the top
        val kannadaCatIds = genres.entries
            .filter { (_, title) -> CatalogPriority.isKannadaGroup(title) }
            .map { it.key }
        for (catId in kannadaCatIds.take(4)) {
            for (page in 1..4) {
                val pageItems = parseVodPage(catId, page)
                result += pageItems
                if (pageItems.size < 14) break
            }
        }

        // Priority 2: General recent VOD movies across all categories
        for (page in 1..maxPages) {
            val pageItems = parseVodPage("*", page)
            result += pageItems
            if (pageItems.size < 14) break
        }
        return result
    }

    private fun fetchSeriesCatalog(
        session: StalkerSession,
        playlistId: Long,
        baseHost: String,
        genres: Map<String, String>,
        maxPages: Int
    ): List<MediaItemEntity> {
        val result = mutableListOf<MediaItemEntity>()
        for (page in 1..maxPages) {
            val pageItems = runCatching {
                val url =
                    "${session.endpointUrl}?type=series&action=get_ordered_list&category=*&sortby=added&p=$page&JsHttpRequest=1-xml"
                val json = executeAuthedGet(url, session)
                val arr = extractDataArray(json)
                val parsed = mutableListOf<MediaItemEntity>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val title = obj.optString("name").trim()
                    val itemId = obj.optString("id").trim()
                    val rawCmd = obj.optString("cmd").trim()
                    if (title.isBlank()) continue

                    val catId = obj.optString("category_id")
                    val group = genres[catId]?.takeIf { it.isNotBlank() } ?: "Stalker Series"
                    val rawLogo = firstNonBlankField(obj, "screenshot_uri", "screenshot", "poster", "pic", "cover", "logo")
                    val logo = resolveLogoUrl(rawLogo, baseHost, session.endpointUrl, isChannelLogo = false)
                    val year = obj.optString("year").trim()
                    val desc = obj.optString("description").trim()
                        .ifBlank { "TV Series from Stalker Portal ($group). Open to load all seasons & episodes." }
                    val censored = obj.optInt("censored", 0) == 1 || isAdultTitleOrGroup(title, group)

                    parsed.add(
                        MediaItemEntity(
                            playlistId = playlistId,
                            title = "Episode 1",
                            streamUrl = cleanCmdUrl(rawCmd),
                            logoUrl = logo,
                            groupTitle = group,
                            tvgId = itemId,
                            contentType = ContentType.SERIES,
                            seriesName = title,
                            seasonNumber = 1,
                            episodeNumber = 1,
                            year = year,
                            ratingLabel = if (censored) "18+" else "SERIES",
                            description = desc,
                            isAdult = censored,
                            userAgent = MAG_USER_AGENT,
                            stalkerCmd = rawCmd,
                            stalkerType = "series",
                            stalkerMovieId = itemId,
                            extraHeaders = session.cookieHeader
                        )
                    )
                }
                parsed
            }.getOrDefault(emptyList())

            result += pageItems
            if (pageItems.size < 14) break
        }
        return result
    }

    private fun extractFirstInt(text: String): Int? =
        Regex("\\d+").find(text)?.value?.toIntOrNull()

    private fun extractDataArray(json: JSONObject): JSONArray {
        val jsObj = json.optJSONObject("js")
        if (jsObj != null) {
            return jsObj.optJSONArray("data") ?: JSONArray()
        }
        return json.optJSONArray("js") ?: JSONArray()
    }

    private fun isAdultTitleOrGroup(title: String, group: String): Boolean {
        val lower = "${title.lowercase()} ${group.lowercase()}"
        return adultKeywords.any { lower.contains(it) }
    }

    private fun firstNonBlankField(obj: JSONObject, vararg keys: String): String {
        for (key in keys) {
            val v = obj.optString(key).trim()
            if (v.isNotBlank() &&
                !v.equals("null", ignoreCase = true) &&
                !v.equals("false", ignoreCase = true) &&
                v != "0"
            ) {
                return v
            }
        }
        return ""
    }

    private fun resolveLogoUrl(
        rawLogo: String,
        baseHost: String,
        endpointUrl: String = "",
        isChannelLogo: Boolean = false
    ): String {
        val trimmed = rawLogo.trim()
        if (trimmed.isBlank() ||
            trimmed.equals("null", ignoreCase = true) ||
            trimmed.equals("false", ignoreCase = true) ||
            trimmed == "0"
        ) {
            return ""
        }
        if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) return trimmed
        if (trimmed.startsWith("//")) return "http:$trimmed"
        if (trimmed.startsWith("/")) return "$baseHost$trimmed"

        // Derive portal base directory (e.g. http://host/stalker_portal) for relative Stalker assets
        val portalBase = if (endpointUrl.isNotBlank()) {
            endpointUrl.substringBefore("/server/load.php")
                .substringBefore("/portal.php")
                .trimEnd('/')
        } else {
            baseHost
        }

        // Stalker Live TV logos are often bare filenames like "123.png" stored under /misc/logos/320/
        if (isChannelLogo && !trimmed.contains('/')) {
            return "$portalBase/misc/logos/320/$trimmed"
        }
        return "$portalBase/$trimmed"
    }

    private fun extractOrigin(url: String): String {
        val protoIdx = url.indexOf("://")
        if (protoIdx == -1) return url
        val slashIdx = url.indexOf('/', protoIdx + 3)
        return if (slashIdx == -1) url else url.substring(0, slashIdx)
    }

    private fun buildCandidateEndpoints(cleanPortal: String, knownEndpoint: String): List<String> {
        val list = linkedSetOf<String>()
        if (knownEndpoint.isNotBlank()) list.add(knownEndpoint)
        if (cleanPortal.endsWith(".php", ignoreCase = true)) {
            list.add(cleanPortal)
        } else {
            val base = cleanPortal.removeSuffix("/c")
            list.add("$base/server/load.php")
            list.add("$base/portal.php")
            list.add("$base/stalker_portal/server/load.php")
            list.add("$cleanPortal/portal.php")
        }
        return list.toList()
    }

    private fun executeAuthedGet(url: String, session: StalkerSession): JSONObject {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", MAG_USER_AGENT)
            .header("X-User-Agent", MAG_X_USER_AGENT)
            .header("Referer", session.refererUrl)
            .header("Cookie", session.cookieHeader)
            .header("Authorization", "Bearer ${session.token}")
            .header("Accept", "*/*")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty().trim()
            if (body.isEmpty() || !body.startsWith("{")) {
                throw IOException("Portal returned non-JSON response")
            }
            return JSONObject(body)
        }
    }

    private fun executeJsonGet(
        url: String,
        cookies: MutableMap<String, String>,
        referer: String,
        token: String?
    ): JSONObject {
        val cookieHeader = cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", MAG_USER_AGENT)
            .header("X-User-Agent", MAG_X_USER_AGENT)
            .header("Referer", referer)
            .header("Cookie", cookieHeader)
            .header("Accept", "*/*")

        if (!token.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $token")
        }

        client.newCall(builder.build()).execute().use { response ->
            // Capture any session cookies (e.g., PHPSESSID) returned by the portal
            response.headers("Set-Cookie").forEach { rawCookie ->
                val pair = rawCookie.substringBefore(';').trim()
                val eq = pair.indexOf('=')
                if (eq > 0) {
                    cookies[pair.substring(0, eq).trim()] = pair.substring(eq + 1).trim()
                }
            }

            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty().trim()
            if (body.isEmpty() || !body.startsWith("{")) {
                throw IOException("Non-JSON response from portal endpoint")
            }
            return JSONObject(body)
        }
    }

    private fun urlEncode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
