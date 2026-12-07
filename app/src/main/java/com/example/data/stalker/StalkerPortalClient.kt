package com.example.data.stalker

import com.example.data.model.ContentType
import com.example.data.model.MediaItemEntity
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.random.Random

data class StalkerSession(
    val endpointUrl: String,
    val refererUrl: String,
    val macAddress: String,
    val token: String
)

data class StalkerSyncResult(
    val endpointUrl: String,
    val items: List<MediaItemEntity>
)

/**
 * Real Stalker Portal / Ministra MAG STB Middleware client.
 * Handles MAG250 handshake, profile activation, Live TV genres & channels,
 * VOD movie categories & items, Series catalog, and dynamic `create_link` URL resolution.
 */
class StalkerPortalClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val adultKeywords = listOf("18+", "adult", "xxx", "nsfw", "erotic", "mature")

    companion object {
        const val MAG_USER_AGENT =
            "Mozilla/5.0 (QtEmbedded; U; Linux; C) AppleWebKit/533.3 (KHTML, like Gecko) MAG200 stbapp ver: 2 rev: 250 Safari/533.3"
        const val MAG_X_USER_AGENT = "Model: MAG250; Link: WiFi"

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

        fun cleanCmdUrl(rawCmd: String): String {
            val trimmed = rawCmd.trim()
            if (trimmed.isEmpty()) return ""
            val parts = trimmed.split(Regex("\\s+"))
            return when {
                parts.size >= 2 && (parts[0].equals("ffmpeg", true) ||
                    parts[0].equals("ffrt", true) ||
                    parts[0].equals("ffrt2", true) ||
                    parts[0].equals("ffrt3", true) ||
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
    }

    fun authenticate(portalUrl: String, rawMac: String, knownEndpoint: String = ""): StalkerSession {
        val mac = normalizeMac(rawMac)
        require(isValidMac(mac)) {
            "Invalid MAC address format. Expected format: 00:1A:79:XX:XX:XX"
        }

        val cleanPortal = portalUrl.trim().trimEnd('/')
        require(
            cleanPortal.startsWith("http://", ignoreCase = true) ||
                cleanPortal.startsWith("https://", ignoreCase = true)
        ) {
            "Portal URL must start with http:// or https://"
        }

        val candidateEndpoints = buildCandidateEndpoints(cleanPortal, knownEndpoint)
        val referer = if (cleanPortal.endsWith("/c")) "$cleanPortal/" else "$cleanPortal/c/"

        var lastError: Throwable? = null
        for (endpoint in candidateEndpoints) {
            try {
                val handshakeUrl = "$endpoint?type=stb&action=handshake&token=&JsHttpRequest=1-xml"
                val json = executeJsonGet(handshakeUrl, mac, referer, token = null)
                val token = json.optJSONObject("js")?.optString("token").orEmpty()
                if (token.isNotBlank()) {
                    // Complete STB profile activation (required by Ministra/Stalker servers)
                    runCatching {
                        val profileUrl =
                            "$endpoint?type=stb&action=get_profile&hd=1&ver=ImageDescription:%200.2.18-r14-pub-250&num_banks=2&stb_type=MAG250&client_type=STB&JsHttpRequest=1-xml"
                        executeJsonGet(profileUrl, mac, referer, token)
                    }
                    return StalkerSession(
                        endpointUrl = endpoint,
                        refererUrl = referer,
                        macAddress = mac,
                        token = token
                    )
                }
            } catch (e: Throwable) {
                lastError = e
            }
        }

        throw IOException(
            "Unable to authenticate with Stalker Portal (${lastError?.localizedMessage ?: "handshake failed"}). Verify Portal URL and MAC address."
        )
    }

    fun syncCatalog(
        portalUrl: String,
        macAddress: String,
        playlistId: Long,
        knownEndpoint: String = ""
    ): StalkerSyncResult {
        val session = authenticate(portalUrl, macAddress, knownEndpoint)
        val baseHost = extractOrigin(session.endpointUrl)
        val allItems = mutableListOf<MediaItemEntity>()

        // 1. Live TV Genres & Channels
        val liveGenres = fetchGenresMap(session, type = "itv", action = "get_genres")
        allItems += fetchLiveChannels(session, playlistId, baseHost, liveGenres)

        // 2. VOD Movies Categories & Catalog (up to 4 pages for fast TV sync)
        val vodGenres = fetchGenresMap(session, type = "vod", action = "get_categories")
        allItems += fetchVodMovies(session, playlistId, baseHost, vodGenres, maxPages = 4)

        // 3. Series Categories & Catalog (up to 3 pages)
        val seriesGenres = fetchGenresMap(session, type = "series", action = "get_categories")
        allItems += fetchSeries(session, playlistId, baseHost, seriesGenres, maxPages = 3)

        if (allItems.isEmpty()) {
            throw IOException("Connected to Stalker Portal, but 0 Live TV, Movie, or Series entries were returned for this MAC.")
        }

        return StalkerSyncResult(
            endpointUrl = session.endpointUrl,
            items = allItems
        )
    }

    fun resolvePlayableStreamUrl(
        portalUrl: String,
        macAddress: String,
        knownEndpoint: String,
        stalkerType: String,
        cmd: String
    ): String {
        val directFallback = cleanCmdUrl(cmd)
        val session = authenticate(portalUrl, macAddress, knownEndpoint)
        val encodedCmd = URLEncoder.encode(cmd, "UTF-8")
        val targetType = stalkerType.ifBlank { "itv" }

        val createLinkUrl =
            "${session.endpointUrl}?type=$targetType&action=create_link&cmd=$encodedCmd&series=&forced_storage=undefined&disable_ad=0&download=0&JsHttpRequest=1-xml"
        val json = executeJsonGet(createLinkUrl, session.macAddress, session.refererUrl, session.token)
        val resolvedCmd = json.optJSONObject("js")?.optString("cmd").orEmpty()
        val cleaned = cleanCmdUrl(resolvedCmd)
        return cleaned.ifBlank { directFallback }
    }

    private fun fetchGenresMap(session: StalkerSession, type: String, action: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        runCatching {
            val url = "${session.endpointUrl}?type=$type&action=$action&JsHttpRequest=1-xml"
            val json = executeJsonGet(url, session.macAddress, session.refererUrl, session.token)
            val arr = json.optJSONArray("js") ?: return@runCatching
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val title = obj.optString("title").ifBlank { obj.optString("alias") }
                if (id.isNotBlank() && title.isNotBlank()) {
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
        runCatching {
            val url = "${session.endpointUrl}?type=itv&action=get_all_channels&JsHttpRequest=1-xml"
            val json = executeJsonGet(url, session.macAddress, session.refererUrl, session.token)
            val dataArray = extractDataArray(json)
            for (i in 0 until dataArray.length()) {
                val obj = dataArray.optJSONObject(i) ?: continue
                val title = obj.optString("name").trim()
                val rawCmd = obj.optString("cmd").trim()
                if (title.isBlank() || rawCmd.isBlank()) continue

                val genreId = obj.optString("tv_genre_id")
                val group = genres[genreId]?.takeIf { it.isNotBlank() } ?: "Stalker Live TV"
                val logo = resolveLogoUrl(obj.optString("logo"), baseHost)
                val chNum = obj.optString("number").toIntOrNull() ?: (i + 1)
                val censored = obj.optInt("censored", 0) == 1 || isAdultTitleOrGroup(title, group)

                result.add(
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
                        stalkerType = "itv"
                    )
                )
            }
        }
        return result
    }

    private fun fetchVodMovies(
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
                    "${session.endpointUrl}?type=vod&action=get_ordered_list&category=*&sortby=added&p=$page&JsHttpRequest=1-xml"
                val json = executeJsonGet(url, session.macAddress, session.refererUrl, session.token)
                val arr = extractDataArray(json)
                val parsed = mutableListOf<MediaItemEntity>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val title = obj.optString("name").trim()
                    val rawCmd = obj.optString("cmd").trim()
                    if (title.isBlank() || rawCmd.isBlank()) continue

                    val catId = obj.optString("category_id")
                    val group = genres[catId]?.takeIf { it.isNotBlank() } ?: "Stalker Movies"
                    val logo = resolveLogoUrl(obj.optString("screenshot_uri"), baseHost)
                    val year = obj.optString("year").trim()
                    val desc = obj.optString("description").trim()
                        .ifBlank { "On-demand movie from Stalker Portal ($group)." }
                    val censored = obj.optInt("censored", 0) == 1 || isAdultTitleOrGroup(title, group)
                    val rating = obj.optString("rating_imdb").takeIf { it.isNotBlank() && it != "0" }
                        ?.let { "IMDb $it" } ?: if (censored) "18+" else "HD"

                    parsed.add(
                        MediaItemEntity(
                            playlistId = playlistId,
                            title = title,
                            streamUrl = cleanCmdUrl(rawCmd),
                            logoUrl = logo,
                            groupTitle = group,
                            tvgId = obj.optString("id"),
                            contentType = ContentType.MOVIE,
                            year = year,
                            ratingLabel = rating,
                            description = desc,
                            isAdult = censored,
                            userAgent = MAG_USER_AGENT,
                            stalkerCmd = rawCmd,
                            stalkerType = "vod"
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

    private fun fetchSeries(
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
                val json = executeJsonGet(url, session.macAddress, session.refererUrl, session.token)
                val arr = extractDataArray(json)
                val parsed = mutableListOf<MediaItemEntity>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val title = obj.optString("name").trim()
                    val rawCmd = obj.optString("cmd").trim()
                    if (title.isBlank()) continue

                    val catId = obj.optString("category_id")
                    val group = genres[catId]?.takeIf { it.isNotBlank() } ?: "Stalker Series"
                    val logo = resolveLogoUrl(obj.optString("screenshot_uri"), baseHost)
                    val year = obj.optString("year").trim()
                    val desc = obj.optString("description").trim()
                        .ifBlank { "TV Series from Stalker Portal ($group)." }
                    val censored = obj.optInt("censored", 0) == 1 || isAdultTitleOrGroup(title, group)
                    val effectiveCmd = rawCmd.ifBlank { "/media/file_${obj.optString("id")}.mpg" }

                    parsed.add(
                        MediaItemEntity(
                            playlistId = playlistId,
                            title = "Episode 1",
                            streamUrl = cleanCmdUrl(effectiveCmd),
                            logoUrl = logo,
                            groupTitle = group,
                            tvgId = obj.optString("id"),
                            contentType = ContentType.SERIES,
                            seriesName = title,
                            seasonNumber = 1,
                            episodeNumber = 1,
                            year = year,
                            ratingLabel = if (censored) "18+" else "SERIES",
                            description = desc,
                            isAdult = censored,
                            userAgent = MAG_USER_AGENT,
                            stalkerCmd = effectiveCmd,
                            stalkerType = "series"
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

    private fun resolveLogoUrl(rawLogo: String, baseHost: String): String {
        val trimmed = rawLogo.trim()
        if (trimmed.isBlank()) return ""
        if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) return trimmed
        if (trimmed.startsWith("/")) return "$baseHost$trimmed"
        return "$baseHost/$trimmed"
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
            list.add("$base/portal.php")
            list.add("$base/server/load.php")
            list.add("$base/stalker_portal/server/load.php")
            list.add("$cleanPortal/portal.php")
        }
        return list.toList()
    }

    private fun executeJsonGet(
        url: String,
        mac: String,
        referer: String,
        token: String?
    ): JSONObject {
        val encodedMac = URLEncoder.encode(mac, "UTF-8")
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", MAG_USER_AGENT)
            .header("X-User-Agent", MAG_X_USER_AGENT)
            .header("Referer", referer)
            .header("Cookie", "mac=$encodedMac; stb_lang=en; timezone=GMT")
            .header("Accept", "*/*")

        if (!token.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $token")
        }

        client.newCall(builder.build()).execute().use { response ->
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
}
