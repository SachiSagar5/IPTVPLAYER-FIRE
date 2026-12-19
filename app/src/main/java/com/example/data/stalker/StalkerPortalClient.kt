package com.example.data.stalker

import com.example.data.model.CatalogPriority
import com.example.data.model.ContentType
import com.example.data.model.MediaItemEntity
import com.example.data.network.AppHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URI
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.coroutineContext
import kotlin.random.Random

data class StalkerCredentials(
    val portalUrl: String,
    val macAddress: String,
    val serialNumber: String = "",
    val deviceId1: String = "",
    val deviceId2: String = "",
    val knownEndpoint: String = ""
) {
    val hasCustomDeviceIdentity: Boolean
        get() = serialNumber.isNotBlank() || deviceId1.isNotBlank() || deviceId2.isNotBlank()

    fun withoutCustomDeviceIdentity(): StalkerCredentials =
        copy(serialNumber = "", deviceId1 = "", deviceId2 = "")
}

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
    val items: List<MediaItemEntity>,
    val usedAutoDerivedIdentity: Boolean = false
) {
    val liveCount: Int get() = items.count { it.contentType == ContentType.LIVE_TV }
    val movieCount: Int get() = items.count { it.contentType == ContentType.MOVIE }
    val seriesCount: Int get() = items.count { it.contentType == ContentType.SERIES }
}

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
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    // Dedicated fast client for interactive handshake & live channel create_link (fails fast instead of hanging 60s)
    private val fastClient = AppHttpClient.shared.newBuilder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val sessionCache = ConcurrentHashMap<String, StalkerSession>()
    private val authLocks = ConcurrentHashMap<String, Any>()
    private val adultKeywords = listOf("18+", "adult", "xxx", "nsfw", "erotic", "mature")

    companion object {
        const val MAG_USER_AGENT =
            "Mozilla/5.0 (QtEmbedded; U; Linux; C) AppleWebKit/533.3 (KHTML, like Gecko) MAG200 stbapp ver: 2 rev: 250 Safari/533.3"
        const val MAG_PLAYER_USER_AGENT = "Lavf/58.76.100"
        const val MAG_X_USER_AGENT = "Model: MAG250; Link: WiFi"
        const val LIVE_STATIC_LINK_MARKER = "static_live"
        const val LIVE_TMP_LINK_MARKER = "tmp_live"
        private const val SESSION_CACHE_TTL_MS = 25 * 60 * 1000L
        private const val STB_VER =
            "ImageDescription: 0.2.18-r14-pub-250; ImageDate: Fri Jan 15 15:20:44 EET 2016; PORTAL version: 5.1.0; API Version: JS API version: 328; STB API version: 134; Player Engine version: 0x566"

        private val macRegex = Regex("^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$")
        private val invisibleUrlCharsRegex = Regex("""[\u200B-\u200F\u202A-\u202E\u2060\u2066-\u2069\uFEFF]""")
        private val trailingIndexRegex = Regex("""/index\.(?:html?|php)$""", RegexOption.IGNORE_CASE)
        private val trailingPortalCSuffixRegex = Regex("""/c$""", RegexOption.IGNORE_CASE)

        fun isValidMac(mac: String): Boolean = macRegex.matches(mac.trim())

        fun normalizeMac(raw: String): String {
            val cleaned = invisibleUrlCharsRegex.replace(raw, "")
                .replace('\u00A0', ' ')
                .replace('\uFF1A', ':')
                .trim()
                .uppercase()
                .replace("-", ":")
                .replace(".", ":")
                .replace(Regex("\\s+"), "")
            if (isValidMac(cleaned)) return cleaned
            val hexOnly = cleaned.filter { it in '0'..'9' || it in 'A'..'F' }
            if (hexOnly.length == 12) {
                return hexOnly.chunked(2).joinToString(":")
            }
            return cleaned
        }

        /**
         * Cleans invisible Unicode/BiDi chars, markdown wrappers, fragments, and trailing
         * `/index.html` or query noise from a Stalker portal URL so Auto-Detect and manual
         * entries resolve identically.
         */
        fun sanitizePortalUrl(raw: String): String {
            var cleaned = invisibleUrlCharsRegex.replace(raw, "")
                .replace('\u00A0', ' ')
                .trim()
                .trim('"', '\'', '`', '*', '_', '~', '<', '>', '|', ' ', ',')
            if (cleaned.isBlank()) return ""

            // Normalize uppercase scheme (HTTP:// -> http://)
            if (cleaned.startsWith("http://", ignoreCase = true)) {
                cleaned = "http://" + cleaned.substring(7)
            } else if (cleaned.startsWith("https://", ignoreCase = true)) {
                cleaned = "https://" + cleaned.substring(8)
            }

            // Drop hash fragment
            val hashIdx = cleaned.indexOf('#')
            if (hashIdx != -1) {
                cleaned = cleaned.substring(0, hashIdx)
            }

            // For non-PHP portal base URLs (e.g. http://host:80/c/?mac=...), strip query string and /index.html
            val beforeQuery = cleaned.substringBefore('?')
            if (!beforeQuery.endsWith(".php", ignoreCase = true)) {
                cleaned = trailingIndexRegex.replace(beforeQuery.trimEnd('/'), "")
                cleaned = trailingPortalCSuffixRegex.replace(cleaned, "/c")
            }

            return cleaned.trim().trimEnd('/')
        }

        fun buildCandidateEndpointsList(portalUrl: String, knownEndpoint: String = ""): List<String> {
            val cleanPortal = sanitizePortalUrl(portalUrl)
            val list = linkedSetOf<String>()
            if (knownEndpoint.isNotBlank()) list.add(sanitizePortalUrl(knownEndpoint))
            if (cleanPortal.isBlank()) return list.toList()

            fun addCandidatesFor(portalBase: String) {
                if (portalBase.endsWith(".php", ignoreCase = true)) {
                    list.add(portalBase)
                } else {
                    val base = trailingPortalCSuffixRegex.replace(portalBase, "").trimEnd('/')
                    list.add("$base/server/load.php")
                    list.add("$base/portal.php")
                    list.add("$base/stalker_portal/server/load.php")
                    list.add("$portalBase/portal.php")
                    list.add("$portalBase/server/load.php")

                    // Origin-level fallbacks if portal URL included an extra subpath
                    val protoIdx = base.indexOf("://")
                    if (protoIdx != -1) {
                        val slashIdx = base.indexOf('/', protoIdx + 3)
                        if (slashIdx != -1) {
                            val origin = base.substring(0, slashIdx)
                            list.add("$origin/server/load.php")
                            list.add("$origin/portal.php")
                            list.add("$origin/stalker_portal/server/load.php")
                        }
                    }
                }
            }

            addCandidatesFor(cleanPortal)
            if (cleanPortal.startsWith("http://", ignoreCase = true)) {
                val parsedUri = runCatching { URI(cleanPortal) }.getOrNull()
                val explicitPort = parsedUri?.port ?: -1
                if (explicitPort == -1 || explicitPort == 80) {
                    val authorityHost = parsedUri?.host
                    val rawPath = parsedUri?.rawPath?.trimEnd('/').orEmpty()
                    val httpsBase = if (!authorityHost.isNullOrBlank()) {
                        trailingPortalCSuffixRegex.replace("https://$authorityHost$rawPath", "").trimEnd('/')
                    } else {
                        trailingPortalCSuffixRegex.replace("https://" + cleanPortal.substring(7), "").trimEnd('/')
                    }
                    list.add("$httpsBase/server/load.php")
                    list.add("$httpsBase/portal.php")
                }
            }
            return list.toList()
        }

        /**
         * Strips UTF-8 BOM, whitespace, or leading PHP warning/notice text before the opening JSON brace.
         */
        fun extractJsonObjectSubstring(rawBody: String): String {
            val cleaned = rawBody.trimStart('\uFEFF').trim()
            val startIdx = cleaned.indexOf('{')
            if (startIdx == -1) {
                throw IOException("Portal returned non-JSON response")
            }
            return cleaned.substring(startIdx)
        }

        /**
         * Safely parses a Stalker JSON object even if the PHP portal prepends a UTF-8 BOM,
         * whitespace, or PHP warning/notice text before the opening brace.
         */
        fun parsePortalJsonSafely(rawBody: String): JSONObject =
            JSONObject(extractJsonObjectSubstring(rawBody))

        /**
         * Extracts Stalker `js.data` / `js` item arrays robustly, including PHP associative
         * JSON objects (`{"0": {...}, "2": {...}}`) emitted when PHP `array_filter()` runs on VOD/Series lists.
         */
        fun extractDataArrayFromJson(json: JSONObject): JSONArray {
            val jsAny = json.opt("js")
            when (jsAny) {
                is JSONArray -> return jsAny
                is JSONObject -> {
                    val dataAny = jsAny.opt("data")
                    when (dataAny) {
                        is JSONArray -> return dataAny
                        is JSONObject -> return jsonObjectValuesToArray(dataAny)
                    }
                    // Some portals put category/item maps directly under `js` as {"0": {...}, "1": {...}}
                    val directItems = jsonObjectValuesToArray(jsAny)
                    if (directItems.length() > 0) return directItems
                }
            }
            return JSONArray()
        }

        private fun jsonObjectValuesToArray(obj: JSONObject): JSONArray {
            val out = JSONArray()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val child = obj.optJSONObject(key)
                if (child != null) {
                    out.put(child)
                }
            }
            return out
        }

        fun isTruthyRawValue(raw: Any?): Boolean = when (raw) {
            is Boolean -> raw
            is Number -> raw.toInt() == 1
            is String -> raw.trim().equals("1", ignoreCase = true) ||
                raw.trim().equals("true", ignoreCase = true)
            else -> false
        }

        fun isTruthyFlag(obj: JSONObject, key: String): Boolean = isTruthyRawValue(obj.opt(key))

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

        private val LOCALHOST_URL_REGEX =
            Regex("^https?://(localhost|127\\.0\\.0\\.1|0\\.0\\.0\\.0|\\[::1\\])(:|/|\\?|$)", RegexOption.IGNORE_CASE)
        private val STREAM_ID_CH_REGEX = Regex("/ch/(\\d+)", RegexOption.IGNORE_CASE)
        private val STREAM_ID_MEDIA_FILE_REGEX = Regex("/media/file_(\\d+)", RegexOption.IGNORE_CASE)
        private val STREAM_ID_QUERY_REGEX = Regex("[?&](?:stream|ch|id)=(\\d+)", RegexOption.IGNORE_CASE)
        private val STREAM_ID_TAIL_REGEX = Regex("/(\\d+)(?:_[a-zA-Z0-9]*|\\.[a-zA-Z0-9]{2,4})?(?:[?#].*)?$")
        private val EMPTY_STREAM_PARAM_REGEX = Regex("([?&]stream=)(?=&|$)", RegexOption.IGNORE_CASE)

        fun hasEmptyStreamParam(url: String): Boolean = EMPTY_STREAM_PARAM_REGEX.containsMatchIn(url)

        fun repairEmptyStreamParam(url: String, streamId: String): String {
            val cleanId = streamId.trim()
            if (cleanId.isEmpty() || !hasEmptyStreamParam(url)) return url
            return EMPTY_STREAM_PARAM_REGEX.replaceFirst(url, "$1$cleanId")
        }

        /**
         * XUI.one / Xtream-UI Stalker portals return `ffmpeg http://host/play/live.php?...&stream=12345&play_token=...`
         * in `get_all_channels`, but reject that same `play/live.php` URL when passed back to `create_link`
         * (returning `id: null` and `stream=` empty -> HTTP 520). Normalizing to `ffrt http://localhost/ch/<id>`
         * makes `create_link` reliably return a valid `stream=<id>` URL with a fresh `play_token`.
         */
        fun normalizeItvCreateLinkCmd(rawCmd: String, channelId: String = ""): String {
            val trimmed = rawCmd.trim()
            val lower = trimmed.lowercase()
            val cleanChannelId = channelId.trim().takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
            val resolvedId = cleanChannelId ?: extractStreamIdFromCmd(trimmed)

            if (trimmed.isEmpty()) {
                return if (!resolvedId.isNullOrBlank()) "ffrt http://localhost/ch/$resolvedId" else ""
            }
            if (lower.contains("play/live.php") || lower.contains("play_token=") || lower.contains("stream=")) {
                if (!resolvedId.isNullOrBlank()) {
                    return "ffrt http://localhost/ch/$resolvedId"
                }
            }
            return trimmed
        }

        fun isBase64JsonCmd(rawCmd: String): Boolean {
            val trimmed = rawCmd.trim()
            return trimmed.length >= 16 && trimmed.startsWith("eyJ") && !trimmed.contains(' ')
        }

        fun isLocalhostUrl(url: String): Boolean {
            val trimmed = url.trim()
            if (trimmed.isEmpty()) return false
            if (LOCALHOST_URL_REGEX.containsMatchIn(trimmed)) return true
            val host = runCatching { URI(trimmed).host?.lowercase() }.getOrNull() ?: return false
            return host == "localhost" || host == "127.0.0.1" || host == "0.0.0.0" || host == "::1"
        }

        /**
         * Mirrors IPTVnator's `resolveItvPlaybackInternal` static-link fast path:
         * When a Stalker Live TV channel already carries a direct, non-localhost remote stream URL
         * and is NOT marked as requiring a temporary/load-balanced link, we can play it immediately
         * in 0ms without blocking on `handshake` + `create_link` (and still fall back to `create_link`
         * automatically if playback fails with `forceRefresh = true`).
         */
        fun canUseDirectStaticLiveUrl(item: MediaItemEntity, forceRefresh: Boolean = false): Boolean {
            if (forceRefresh || item.contentType != ContentType.LIVE_TV) return false
            if (item.stalkerSeriesParam == LIVE_TMP_LINK_MARKER) return false
            val candidate = cleanCmdUrl(item.streamUrl.ifBlank { item.stalkerCmd })
            if (!candidate.startsWith("http://", ignoreCase = true) &&
                !candidate.startsWith("https://", ignoreCase = true)
            ) {
                return false
            }
            if (isLocalhostUrl(candidate)) return false
            val lower = candidate.lowercase()
            if (lower.contains("/ch/") ||
                lower.contains("play/live.php") ||
                lower.contains("play_token=") ||
                lower.contains("stream=") ||
                lower.contains("create_link")
            ) {
                return false
            }
            return true
        }

        fun rewriteLocalhostToOrigin(url: String, portalOrEndpointUrl: String): String {
            val trimmed = url.trim()
            if (trimmed.isEmpty() || !isLocalhostUrl(trimmed)) return trimmed
            val origin = extractOriginStatic(portalOrEndpointUrl)
            if (origin.isBlank()) return trimmed
            return trimmed.replaceFirst(Regex("^https?://[^/?#]+", RegexOption.IGNORE_CASE), origin)
        }

        fun extractStreamIdFromCmd(rawCmdOrUrl: String): String? {
            val cleaned = cleanCmdUrl(rawCmdOrUrl)
            if (cleaned.isBlank()) return null
            STREAM_ID_CH_REGEX.find(cleaned)?.groupValues?.getOrNull(1)?.let { return it }
            STREAM_ID_MEDIA_FILE_REGEX.find(cleaned)?.groupValues?.getOrNull(1)?.let { return it }
            STREAM_ID_QUERY_REGEX.find(cleaned)?.groupValues?.getOrNull(1)?.let { return it }
            STREAM_ID_TAIL_REGEX.find(cleaned)?.groupValues?.getOrNull(1)?.let { return it }
            return null
        }

        fun detectDeterministicTemplate(
            id1: String,
            resolvedUrl1: String,
            id2: String,
            resolvedUrl2: String
        ): String? {
            if (id1.isBlank() || id2.isBlank() || id1 == id2) return null
            val u1 = resolvedUrl1.trim()
            val u2 = resolvedUrl2.trim()
            if (!u1.startsWith("http://", ignoreCase = true) && !u1.startsWith("https://", ignoreCase = true)) {
                return null
            }
            if (!u2.startsWith("http://", ignoreCase = true) && !u2.startsWith("https://", ignoreCase = true)) {
                return null
            }
            if (isLocalhostUrl(u1) || isLocalhostUrl(u2)) return null
            // Portals issuing per-stream play_token parameters must always resolve individually via create_link
            if (u1.contains("play_token=", ignoreCase = true) || u2.contains("play_token=", ignoreCase = true)) {
                return null
            }

            val id1Regex = Regex("(?<!\\d)${Regex.escape(id1)}(?!\\d)")
            val id2Regex = Regex("(?<!\\d)${Regex.escape(id2)}(?!\\d)")
            if (!id1Regex.containsMatchIn(u1) || !id2Regex.containsMatchIn(u2)) return null

            val t1 = id1Regex.replace(u1, "{STREAM_ID}")
            val t2 = id2Regex.replace(u2, "{STREAM_ID}")
            return if (t1 == t2 && t1.contains("{STREAM_ID}")) t1 else null
        }

        private fun extractOriginStatic(rawUrl: String): String = runCatching {
            val uri = URI(rawUrl.trim())
            val scheme = uri.scheme ?: return@runCatching ""
            val host = uri.host ?: return@runCatching ""
            val portSuffix = if (uri.port != -1) ":${uri.port}" else ""
            "$scheme://$host$portSuffix"
        }.getOrDefault("")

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

    fun authenticate(
        creds: StalkerCredentials,
        forceRefresh: Boolean = false,
        includeLocalization: Boolean = false,
        useFastClient: Boolean = true
    ): StalkerSession {
        return try {
            authenticateInternal(creds, forceRefresh, includeLocalization, useFastClient)
        } catch (primaryError: Throwable) {
            if (creds.hasCustomDeviceIdentity) {
                try {
                    authenticateInternal(
                        creds = creds.withoutCustomDeviceIdentity(),
                        forceRefresh = true,
                        includeLocalization = includeLocalization,
                        useFastClient = useFastClient
                    )
                } catch (_: Throwable) {
                    throw primaryError
                }
            } else {
                throw primaryError
            }
        }
    }

    private fun authenticateInternal(
        creds: StalkerCredentials,
        forceRefresh: Boolean = false,
        includeLocalization: Boolean = false,
        useFastClient: Boolean = true
    ): StalkerSession {
        val mac = normalizeMac(creds.macAddress)
        require(isValidMac(mac)) {
            "Invalid MAC address format. Expected format: 00:1A:79:XX:XX:XX"
        }

        val cleanPortal = sanitizePortalUrl(creds.portalUrl)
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
            if (cached != null && System.currentTimeMillis() - cached.createdAtMs < SESSION_CACHE_TTL_MS) {
                return cached
            }
        }

        // Synchronize per-portal handshake so concurrent live zaps never issue duplicate handshakes
        // (strict Stalker servers invalidate the previous token if two handshakes overlap)
        val portalLock = authLocks.computeIfAbsent(cacheKey) { Any() }
        synchronized(portalLock) {
            if (!forceRefresh) {
                val cached = sessionCache[cacheKey]
                if (cached != null && System.currentTimeMillis() - cached.createdAtMs < SESSION_CACHE_TTL_MS) {
                    return cached
                }
            }

            val candidateEndpoints = buildCandidateEndpoints(cleanPortal, creds.knownEndpoint)
            var lastError: Throwable? = null

            for (endpoint in candidateEndpoints) {
                try {
                    var effectiveEndpoint = endpoint
                    var referer = deriveReferer(effectiveEndpoint)
                    // Send unencoded MAC & timezone in Cookie (matches IPTVnator & physical MAG250 boxes;
                    // non-PHP Stalker proxies often fail to match %3A-encoded MACs).
                    val cookies = linkedMapOf(
                        "mac" to mac,
                        "stb_lang" to "en",
                        "timezone" to "Europe/Kiev"
                    )

                    // Step 1: Handshake (try prehash=0 first, then clean handshake without prehash=0 if server rejected param)
                    val handshakeMeta = runCatching {
                        executeJsonGetWithMeta(
                            url = "$effectiveEndpoint?type=stb&action=handshake&token=&prehash=0&JsHttpRequest=1-xml",
                            cookies = cookies,
                            referer = referer,
                            token = null,
                            useFastClient = useFastClient
                        )
                    }.getOrElse { firstErr ->
                        val isTransportFailure = firstErr is java.net.SocketTimeoutException ||
                            firstErr is java.net.ConnectException ||
                            firstErr is java.net.UnknownHostException ||
                            firstErr is javax.net.ssl.SSLException
                        if (isTransportFailure) {
                            throw firstErr
                        }
                        runCatching {
                            executeJsonGetWithMeta(
                                url = "$effectiveEndpoint?type=stb&action=handshake&token=&JsHttpRequest=1-xml",
                                cookies = cookies,
                                referer = referer,
                                token = null,
                                useFastClient = useFastClient
                            )
                        }.getOrElse { throw firstErr }
                    }

                    if (handshakeMeta.resolvedEndpoint.isNotBlank() &&
                        !handshakeMeta.resolvedEndpoint.equals(effectiveEndpoint, ignoreCase = true)
                    ) {
                        effectiveEndpoint = handshakeMeta.resolvedEndpoint
                        referer = deriveReferer(effectiveEndpoint)
                    }

                    val handshakeJson = handshakeMeta.json
                    val jsAny = handshakeJson.opt("js")
                    val jsObj = jsAny as? JSONObject
                    if (jsObj == null && jsAny == null) continue

                    var token = jsObj?.optString("token").orEmpty().trim()
                    var random = jsObj?.optString("random").orEmpty().trim()
                    val isTokenFreePortal = token.isBlank()

                    var prehash = computePrehash(token, random)
                    val hwVersion2 = hashHex("SHA-1", "$mac$sn").take(40)

                    fun buildProfileUrlFor(
                        currentRandom: String,
                        authSecondStep: String,
                        signatureValue: String,
                        prehashParam: String = ""
                    ): String {
                        val timestamp = System.currentTimeMillis() / 1000L
                        val metricsJson = JSONObject().apply {
                            put("mac", mac)
                            put("sn", sn)
                            put("model", "MAG250")
                            put("type", "STB")
                            put("uid", devId1)
                            put("random", currentRandom)
                        }.toString()

                        return buildString {
                            append(effectiveEndpoint)
                            append("?type=stb&action=get_profile&hd=1")
                            append("&ver=").append(urlEncode(STB_VER))
                            append("&num_banks=2")
                            append("&sn=").append(urlEncode(sn))
                            append("&stb_type=MAG250")
                            append("&image_version=218")
                            append("&video_out=hdmi")
                            append("&device_id=").append(urlEncode(devId1))
                            append("&device_id2=").append(urlEncode(devId2))
                            append("&signature=").append(urlEncode(signatureValue))
                            append("&auth_second_step=").append(authSecondStep)
                            append("&hw_version=1.7-BD-00")
                            append("&not_valid_token=0")
                            append("&client_type=STB")
                            append("&hw_version_2=").append(urlEncode(hwVersion2))
                            append("&timestamp=").append(timestamp)
                            append("&api_signature=263")
                            append("&metrics=").append(urlEncode(metricsJson))
                            if (prehashParam.isNotBlank()) {
                                append("&prehash=").append(urlEncode(prehashParam))
                            }
                            append("&JsHttpRequest=1-xml")
                        }
                    }

                    // Step 2: Full MAG250 get_profile activation (matches iptvnator / STBEmu)
                    var signature = if (devId1.isNotBlank() && random.isNotBlank()) {
                        hashHex("SHA-256", "$devId1$sn$mac$random").uppercase()
                    } else {
                        ""
                    }

                    var profileResponse = runCatching {
                        executeJsonGet(
                            url = buildProfileUrlFor(random, authSecondStep = "1", signatureValue = signature),
                            cookies = cookies,
                            referer = referer,
                            token = token.ifBlank { null },
                            useFastClient = useFastClient
                        )
                    }.getOrNull()

                    if (!isValidProfileResponse(profileResponse)) {
                        // Retry A: Some portals expect auth_second_step=0 and/or explicit prehash param on get_profile
                        val altProfile = runCatching {
                            executeJsonGet(
                                url = buildProfileUrlFor(
                                    currentRandom = random,
                                    authSecondStep = "0",
                                    signatureValue = signature,
                                    prehashParam = prehash
                                ),
                                cookies = cookies,
                                referer = referer,
                                token = token.ifBlank { null },
                                useFastClient = useFastClient
                            )
                        }.getOrNull()
                        if (isValidProfileResponse(altProfile)) {
                            profileResponse = altProfile
                        }
                    }

                    if (!isValidProfileResponse(profileResponse) && prehash.isNotBlank() && token.isNotBlank()) {
                        // Retry B: Secondary handshake exchange with prehash (only when initial get_profile did not succeed)
                        runCatching {
                            val secondHandshakeUrl =
                                "$effectiveEndpoint?type=stb&action=handshake&token=${urlEncode(token)}&prehash=${urlEncode(prehash)}&JsHttpRequest=1-xml"
                            val secondJson = executeJsonGet(
                                url = secondHandshakeUrl,
                                cookies = cookies,
                                referer = referer,
                                token = token,
                                useFastClient = useFastClient
                            )
                            val secondJs = secondJson.optJSONObject("js")
                            val newToken = secondJs?.optString("token").orEmpty().trim()
                            val newRandom = secondJs?.optString("random").orEmpty().trim()
                            if (newToken.isNotBlank()) {
                                token = newToken
                                if (newRandom.isNotBlank()) {
                                    random = newRandom
                                    prehash = computePrehash(token, random)
                                    signature = if (devId1.isNotBlank()) {
                                        hashHex("SHA-256", "$devId1$sn$mac$random").uppercase()
                                    } else {
                                        ""
                                    }
                                }
                                val retriedProfile = executeJsonGet(
                                    url = buildProfileUrlFor(
                                        currentRandom = random,
                                        authSecondStep = "1",
                                        signatureValue = signature,
                                        prehashParam = prehash
                                    ),
                                    cookies = cookies,
                                    referer = referer,
                                    token = token,
                                    useFastClient = useFastClient
                                )
                                if (isValidProfileResponse(retriedProfile)) {
                                    profileResponse = retriedProfile
                                }
                            }
                        }
                    }

                    if (!isValidProfileResponse(profileResponse) && signature.isNotBlank()) {
                        // Retry C: Portals that reject synthetic random-salted signature accept empty signature or SHA256(sn+mac)
                        val fallbackSigs = listOf("", hashHex("SHA-256", "$sn$mac").uppercase())
                        for (sig in fallbackSigs) {
                            val res = runCatching {
                                executeJsonGet(
                                    url = buildProfileUrlFor(
                                        currentRandom = random,
                                        authSecondStep = "0",
                                        signatureValue = sig,
                                        prehashParam = prehash
                                    ),
                                    cookies = cookies,
                                    referer = referer,
                                    token = token.ifBlank { null },
                                    useFastClient = useFastClient
                                )
                            }.getOrNull()
                            if (isValidProfileResponse(res)) {
                                profileResponse = res
                                break
                            }
                        }
                    }

                    // If handshake returned no token (reseller/token-free portal), verify endpoint accepts MAC cookies
                    if (isTokenFreePortal && !isValidProfileResponse(profileResponse)) {
                        val genresProbe = runCatching {
                            executeJsonGet(
                                url = "$effectiveEndpoint?type=itv&action=get_genres&JsHttpRequest=1-xml",
                                cookies = cookies,
                                referer = referer,
                                token = null,
                                useFastClient = useFastClient
                            )
                        }.getOrNull()
                        if (genresProbe == null || genresProbe.opt("js") == null) {
                            continue
                        }
                    }

                    // Only fetch localization during full catalog sync — never add an extra RTT on live zapping
                    if (includeLocalization) {
                        runCatching {
                            val locUrl = "$effectiveEndpoint?type=stb&action=get_localization&JsHttpRequest=1-xml"
                            executeJsonGet(locUrl, cookies, referer, token.ifBlank { null }, useFastClient = useFastClient)
                        }
                    }

                    val cookieString = cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
                    val session = StalkerSession(
                        endpointUrl = effectiveEndpoint,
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
    }

    private fun computePrehash(token: String, random: String): String = when {
        random.isNotBlank() && token.isNotBlank() -> hashHex("SHA-1", "$token$random")
        random.isNotBlank() -> hashHex("SHA-1", random)
        token.isNotBlank() -> hashHex("SHA-1", token)
        else -> ""
    }

    private fun isValidProfileResponse(json: JSONObject?): Boolean {
        val js = json?.optJSONObject("js") ?: return false
        if (isTruthyFlag(js, "not_valid_token")) return false
        val msg = js.optString("msg").trim().lowercase()
        if (msg.contains("auth") || msg.contains("denied") || msg.contains("expired") || msg.contains("invalid")) {
            return false
        }
        val id = js.optString("id").trim().takeUnless { it.equals("null", ignoreCase = true) }.orEmpty()
        if (id.isNotBlank() && id != "0") return true
        val hasIdentityField = listOf("mac", "fname", "login", "name", "tariff_plan_id", "playback_limit", "default_locale")
            .any { key ->
                val v = js.optString(key).trim()
                v.isNotBlank() && !v.equals("null", ignoreCase = true)
            }
        return hasIdentityField || isTruthyFlag(js, "status")
    }

    fun syncCatalog(
        creds: StalkerCredentials,
        playlistId: Long,
        onProgress: (fraction: Float, stage: String, stepIndex: Int) -> Unit = { _, _, _ -> }
    ): StalkerSyncResult {
        return try {
            syncCatalogOnce(
                creds = creds,
                playlistId = playlistId,
                usedAutoDerivedIdentity = false,
                onProgress = onProgress
            )
        } catch (primaryError: Throwable) {
            if (creds.hasCustomDeviceIdentity) {
                onProgress(0.10f, "Retrying with MAC-derived device ID…", 0)
                try {
                    syncCatalogOnce(
                        creds = creds.withoutCustomDeviceIdentity(),
                        playlistId = playlistId,
                        usedAutoDerivedIdentity = true,
                        onProgress = onProgress
                    )
                } catch (_: Throwable) {
                    throw primaryError
                }
            } else {
                throw primaryError
            }
        }
    }

    private fun syncCatalogOnce(
        creds: StalkerCredentials,
        playlistId: Long,
        usedAutoDerivedIdentity: Boolean,
        onProgress: (fraction: Float, stage: String, stepIndex: Int) -> Unit
    ): StalkerSyncResult {
        onProgress(0.08f, "Authenticating MAG STB handshake & profile…", 0)
        val session = authenticateInternal(
            creds = creds,
            forceRefresh = true,
            includeLocalization = true,
            useFastClient = false
        )
        val baseHost = extractOrigin(session.endpointUrl)
        val allItems = mutableListOf<MediaItemEntity>()

        // 1. Live TV Genres & Channels (get_all_channels -> fallback to paginated get_ordered_list)
        onProgress(0.18f, "Fetching Live TV categories…", 1)
        val liveGenres = fetchGenresMap(session, type = "itv", action = "get_genres")
        onProgress(0.24f, "Loading Live TV channels…", 1)
        val liveItems = fetchLiveChannels(session, playlistId, baseHost, liveGenres) { frac, stage ->
            onProgress(frac, stage, 1)
        }
        allItems += liveItems
        onProgress(
            0.44f,
            if (liveItems.isNotEmpty()) "Loaded ${liveItems.size} Live TV channels" else "Checked Live TV channels",
            1
        )

        // 2. VOD Movies (handles portals that mix series inside VOD via is_series == 1, plus per-category fallback)
        onProgress(0.47f, "Fetching VOD movie categories…", 2)
        val vodGenres = fetchGenresMap(session, type = "vod", action = "get_categories")
            .ifEmpty { fetchGenresMap(session, type = "vod", action = "get_genres") }
        val vodAndMixedSeries = fetchVodItems(session, playlistId, baseHost, vodGenres, maxPages = 5) { frac, stage ->
            onProgress(frac, stage, 2)
        }
        allItems += vodAndMixedSeries
        val movieCount = vodAndMixedSeries.count { it.contentType == ContentType.MOVIE }
        onProgress(
            0.72f,
            if (movieCount > 0) "Loaded $movieCount Movies" else "Checked VOD Movies catalog",
            2
        )

        // 3. Dedicated Series Catalog (deduplicated against any series already returned inside VOD)
        onProgress(0.75f, "Fetching TV Series categories…", 3)
        val existingSeriesKeys = vodAndMixedSeries
            .filter { it.contentType == ContentType.SERIES }
            .mapTo(HashSet()) { it.stalkerMovieId.ifBlank { it.seriesName.lowercase() } }
        val seriesGenres = fetchGenresMap(session, type = "series", action = "get_categories")
            .ifEmpty { fetchGenresMap(session, type = "series", action = "get_genres") }
        val seriesItems = fetchSeriesCatalog(
            session = session,
            playlistId = playlistId,
            baseHost = baseHost,
            genres = seriesGenres,
            maxPages = 4,
            existingSeriesKeys = existingSeriesKeys
        ) { frac, stage ->
            onProgress(frac, stage, 3)
        }
        allItems += seriesItems
        val totalSeriesCount = allItems.count { it.contentType == ContentType.SERIES }
        onProgress(
            0.92f,
            "Synced ${liveItems.size} Live · $movieCount Movies · $totalSeriesCount Series",
            3
        )

        if (allItems.isEmpty()) {
            throw IOException(
                "Authenticated with Stalker Portal, but 0 channels/movies/series were returned. Check if this MAC & Device ID subscription is active."
            )
        }

        return StalkerSyncResult(
            endpointUrl = session.endpointUrl,
            items = allItems,
            usedAutoDerivedIdentity = usedAutoDerivedIdentity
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
     * Resolves a playable stream URL using IPTVnator's fast-path strategy:
     * 1. Static Live TV URLs (non-localhost, no `use_http_tmp_link`/`use_load_balancing`) start in 0ms
     *    without blocking on `handshake` + `create_link`.
     * 2. Dynamic/temporary links reuse the 25-minute warm session so only ONE fast `create_link` call runs.
     * 3. Uses the real MAG media player UA (`Lavf/58.76.100`) by default while preserving portal headers
     *    in `headers` so StreamPlayerEngine can try clean player headers first and strict MAG headers on fallback.
     */
    fun resolvePlayableStreamUrl(
        creds: StalkerCredentials,
        item: MediaItemEntity,
        forceRefresh: Boolean = false
    ): StalkerResolvedStream {
        val directFallback = cleanCmdUrl(item.streamUrl.ifBlank { item.stalkerCmd })

        // Fast-path: play static remote live channel URLs immediately with 0 network RTT
        if (canUseDirectStaticLiveUrl(item, forceRefresh = forceRefresh)) {
            val referer = deriveReferer(creds.knownEndpoint.ifBlank { creds.portalUrl })
            val headers = linkedMapOf(
                "Referer" to referer,
                "X-User-Agent" to MAG_X_USER_AGENT,
                "Accept" to "*/*"
            )
            if (item.extraHeaders.isNotBlank()) {
                val existing = parseHeaders(item.extraHeaders)
                existing["Cookie"]?.let { headers["Cookie"] = it }
            }
            return StalkerResolvedStream(
                streamUrl = directFallback,
                headers = headers,
                userAgent = MAG_PLAYER_USER_AGENT
            )
        }

        var session = authenticate(creds, forceRefresh = forceRefresh, includeLocalization = false)

        val resolved = runCatching {
            resolveWithSession(session, item, useFastClient = true)
        }.getOrElse {
            // Re-authenticate once in case token expired on portal
            session = authenticate(creds, forceRefresh = true, includeLocalization = false)
            resolveWithSession(session, item, useFastClient = true)
        }

        val finalUrl = rewriteLocalhostIfNeeded(resolved.ifBlank { directFallback }, session.endpointUrl)
        val headers = linkedMapOf(
            "Cookie" to session.cookieHeader,
            "Referer" to session.refererUrl,
            "X-User-Agent" to MAG_X_USER_AGENT,
            "Accept" to "*/*"
        ).apply {
            if (session.token.isNotBlank()) {
                put("Authorization", "Bearer ${session.token}")
            }
        }
        return StalkerResolvedStream(
            streamUrl = finalUrl,
            headers = headers,
            userAgent = MAG_PLAYER_USER_AGENT
        )
    }

    /**
     * Resolves exact external-player playable URLs for a list of Stalker Portal items prior to M3U export.
     *
     * Strategy:
     * 1. Authenticates once with the portal to obtain a valid STB session & referer.
     * 2. For each content type (Live TV / Movies / Series), probes 2 distinct items via `create_link`.
     *    If the portal uses a deterministic server URL template (no unique per-channel token), all
     *    remaining items of that type resolve instantaneously without hammering the portal.
     * 3. Otherwise, resolves items via `create_link` concurrently (up to 8 parallel workers) with
     *    automatic session refresh on expiry and live progress callbacks.
     * 4. Rewrites any lingering `localhost`/`127.0.0.1` URLs to the real portal origin so exported M3U
     *    files never contain unplayable `http://localhost/...` links.
     */
    suspend fun resolveItemsForM3uExport(
        creds: StalkerCredentials,
        items: List<MediaItemEntity>,
        onProgress: (resolved: Int, total: Int, stage: String) -> Unit = { _, _, _ -> }
    ): List<MediaItemEntity> = coroutineScope {
        if (items.isEmpty()) return@coroutineScope emptyList()

        onProgress(0, items.size, "Authenticating with MAC portal…")
        val initialSession = authenticate(creds, forceRefresh = true)
        val sessionRef = AtomicReference(initialSession)
        val resolvedCounter = AtomicInteger(0)
        val total = items.size

        fun buildExportHeaders(session: StalkerSession): String = serializeHeaders(
            linkedMapOf(
                "Cookie" to session.cookieHeader,
                "Referer" to session.refererUrl,
                "X-User-Agent" to MAG_X_USER_AGENT
            ).apply {
                if (session.token.isNotBlank()) {
                    put("Authorization", "Bearer ${session.token}")
                }
            }
        )

        fun resolveSingleBlocking(item: MediaItemEntity): MediaItemEntity {
            val currentSession = sessionRef.get()
            val directCandidate = cleanCmdUrl(item.streamUrl.ifBlank { item.stalkerCmd })
            val alreadyDirectExternal =
                directCandidate.startsWith("http", ignoreCase = true) &&
                    !isLocalhostUrl(directCandidate) &&
                    !item.isStalkerDynamicLink

            if (alreadyDirectExternal) {
                return item.copy(
                    streamUrl = directCandidate,
                    userAgent = item.userAgent.ifBlank { MAG_USER_AGENT },
                    extraHeaders = buildExportHeaders(currentSession)
                )
            }

            val resolvedUrl = runCatching {
                resolveWithSession(currentSession, item)
            }.getOrElse {
                runCatching {
                    val refreshed = authenticate(creds, forceRefresh = true)
                    sessionRef.set(refreshed)
                    resolveWithSession(refreshed, item)
                }.getOrDefault("")
            }

            val activeSession = sessionRef.get()
            val bestUrl = rewriteLocalhostIfNeeded(
                resolvedUrl.ifBlank { directCandidate },
                activeSession.endpointUrl
            )
            return item.copy(
                streamUrl = bestUrl,
                userAgent = MAG_USER_AGENT,
                extraHeaders = buildExportHeaders(activeSession)
            )
        }

        // Probe deterministic templates per content type (Live TV & Movies) using 2 distinct sample items
        val templateByType = HashMap<ContentType, String>()
        val probeResolvedById = HashMap<Long, MediaItemEntity>()

        for (type in listOf(ContentType.LIVE_TV, ContentType.MOVIE)) {
            coroutineContext.ensureActive()
            val candidates = items.filter {
                it.contentType == type && extractStreamIdFromCmd(it.stalkerCmd.ifBlank { it.streamUrl }) != null
            }
            val first = candidates.firstOrNull() ?: continue
            val firstId = extractStreamIdFromCmd(first.stalkerCmd.ifBlank { first.streamUrl }) ?: continue
            val second = candidates.firstOrNull {
                val sid = extractStreamIdFromCmd(it.stalkerCmd.ifBlank { it.streamUrl })
                sid != null && sid != firstId
            } ?: continue
            val secondId = extractStreamIdFromCmd(second.stalkerCmd.ifBlank { second.streamUrl }) ?: continue

            onProgress(resolvedCounter.get(), total, "Probing playable ${type.name.lowercase().replace('_', ' ')} URL format…")
            val r1 = resolveSingleBlocking(first)
            val r2 = resolveSingleBlocking(second)
            probeResolvedById[first.id] = r1
            probeResolvedById[second.id] = r2
            resolvedCounter.addAndGet(2)

            val template = detectDeterministicTemplate(firstId, r1.streamUrl, secondId, r2.streamUrl)
            if (template != null) {
                templateByType[type] = template
            }
        }

        val semaphore = Semaphore(permits = 8)
        val jobs = items.map { item ->
            async(Dispatchers.IO) {
                coroutineContext.ensureActive()
                probeResolvedById[item.id]?.let { return@async it }

                val template = templateByType[item.contentType]
                val extractedId = extractStreamIdFromCmd(item.stalkerCmd.ifBlank { item.streamUrl })
                if (template != null && extractedId != null) {
                    val activeSession = sessionRef.get()
                    val templatedUrl = template.replace("{STREAM_ID}", extractedId)
                    val done = resolvedCounter.incrementAndGet()
                    if (done == total || done % 25 == 0) {
                        onProgress(done, total, "Resolving playable links ($done / $total)…")
                    }
                    return@async item.copy(
                        streamUrl = templatedUrl,
                        userAgent = MAG_USER_AGENT,
                        extraHeaders = buildExportHeaders(activeSession)
                    )
                }

                semaphore.withPermit {
                    coroutineContext.ensureActive()
                    val resolved = resolveSingleBlocking(item)
                    val done = resolvedCounter.incrementAndGet()
                    if (done == total || done % 5 == 0) {
                        onProgress(done, total, "Resolving playable links ($done / $total)…")
                    }
                    resolved
                }
            }
        }

        jobs.awaitAll()
    }

    private fun rewriteLocalhostIfNeeded(url: String, endpointUrl: String): String =
        rewriteLocalhostToOrigin(url, endpointUrl)

    private fun resolveWithSession(
        session: StalkerSession,
        item: MediaItemEntity,
        useFastClient: Boolean = false
    ): String {
        val targetType = when (item.contentType) {
            ContentType.LIVE_TV -> "itv"
            ContentType.MOVIE -> "vod"
            ContentType.SERIES -> "vod"
        }

        var cmdToUse = item.stalkerCmd.trim()
        val liveStreamId = if (targetType == "itv") {
            item.stalkerMovieId.trim().takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
                ?: extractStreamIdFromCmd(cmdToUse.ifBlank { item.streamUrl })
                ?: item.tvgId.trim().takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
                ?: ""
        } else {
            ""
        }

        if (targetType == "itv") {
            cmdToUse = normalizeItvCreateLinkCmd(cmdToUse.ifBlank { item.streamUrl }, liveStreamId)
        }

        // For VOD movies / unexpanded series on classic Ministra portals, fetch the /media/file_ cmd via movie_id.
        // Skip this lookup when cmdToUse is already a direct URL, /media/file_, or XUI.one base64 JSON (`eyJ...`),
        // because XUI.one ignores `movie_id` in `get_ordered_list` and returns movie #0 for every title.
        if ((item.contentType == ContentType.MOVIE || item.contentType == ContentType.SERIES) &&
            item.stalkerMovieId.isNotBlank() &&
            !cmdToUse.startsWith("http", ignoreCase = true) &&
            !cmdToUse.startsWith("/media/file_") &&
            !isBase64JsonCmd(cmdToUse)
        ) {
            runCatching {
                val fileUrl =
                    "${session.endpointUrl}?type=vod&action=get_ordered_list&movie_id=${urlEncode(item.stalkerMovieId)}&p=1&JsHttpRequest=1-xml"
                val fileJson = executeAuthedGet(fileUrl, session, useFastClient = useFastClient)
                val firstFile = extractDataArray(fileJson).optJSONObject(0)
                val fileCmd = firstFile?.optString("cmd")?.trim().orEmpty()
                val fileId = firstFile?.optString("id")?.trim().orEmpty()
                val matchesTarget = fileId.isBlank() || fileId == item.stalkerMovieId || fileCmd.startsWith("/media/file_")
                if (fileCmd.isNotBlank() && (cmdToUse.isBlank() || matchesTarget)) {
                    cmdToUse = fileCmd
                }
            }
        }

        val seriesParam = if (item.contentType == ContentType.SERIES) {
            item.stalkerSeriesParam.ifBlank { item.episodeNumber.toString() }
        } else {
            ""
        }

        fun requestCreateLink(type: String, cmd: String, forcedStorage: String): String {
            val encoded = urlEncode(cmd)
            val url = if (type == "itv") {
                "${session.endpointUrl}?type=itv&action=create_link&cmd=$encoded&series=&forced_storage=$forcedStorage&disable_ad=0&download=0&force_ch_link_check=0&JsHttpRequest=1-xml"
            } else {
                "${session.endpointUrl}?type=$type&action=create_link&cmd=$encoded&series=${urlEncode(seriesParam)}&forced_storage=$forcedStorage&disable_ad=0&download=0&JsHttpRequest=1-xml"
            }
            val json = executeAuthedGet(url, session, useFastClient = useFastClient)
            return cleanCmdUrl(extractCreateLinkCmd(json))
        }

        var cleaned = requestCreateLink(
            type = targetType,
            cmd = cmdToUse,
            forcedStorage = if (targetType == "itv") "0" else "undefined"
        )

        // Fallback 1: for Live TV, if portal returned blank or wiped `stream=` to empty,
        // retry with `ffrt http://localhost/ch/<id>`, `ffmpeg http://localhost/ch/<id>`, and raw original cmd
        if (targetType == "itv" && (cleaned.isBlank() || hasEmptyStreamParam(cleaned))) {
            val fallbackCmds = linkedSetOf<String>()
            if (liveStreamId.isNotBlank()) {
                fallbackCmds.add("ffrt http://localhost/ch/$liveStreamId")
                fallbackCmds.add("ffmpeg http://localhost/ch/$liveStreamId")
            }
            val rawOriginal = item.stalkerCmd.trim()
            if (rawOriginal.isNotBlank() && rawOriginal != cmdToUse) {
                fallbackCmds.add(rawOriginal)
            }
            for (candidateCmd in fallbackCmds) {
                val attempt = runCatching { requestCreateLink("itv", candidateCmd, "0") }.getOrDefault("")
                if (attempt.isNotBlank() && !hasEmptyStreamParam(attempt)) {
                    cleaned = attempt
                    break
                }
                if (cleaned.isBlank() && attempt.isNotBlank()) {
                    cleaned = attempt
                }
            }
            if (cleaned.isBlank() || hasEmptyStreamParam(cleaned)) {
                val alt = runCatching { requestCreateLink("itv", cmdToUse, "undefined") }.getOrDefault("")
                if (alt.isNotBlank() && (!hasEmptyStreamParam(alt) || cleaned.isBlank())) {
                    cleaned = alt
                }
            }
            if (hasEmptyStreamParam(cleaned) && liveStreamId.isNotBlank()) {
                cleaned = repairEmptyStreamParam(cleaned, liveStreamId)
            }
        }

        // Fallback 2: if series create_link under type=vod returned empty, try type=series
        if (cleaned.isBlank() && item.contentType == ContentType.SERIES) {
            cleaned = runCatching { requestCreateLink("series", cmdToUse, "undefined") }.getOrDefault("")
        }

        if (cleaned.isBlank()) {
            throw IOException("Portal returned empty playback link.")
        }
        return cleaned
    }

    private fun extractCreateLinkCmd(json: JSONObject): String {
        val jsAny = json.opt("js") ?: return ""
        return when (jsAny) {
            is JSONObject -> jsAny.optString("cmd").trim()
            is String -> jsAny.trim()
            else -> ""
        }
    }

    private fun fetchGenresMap(session: StalkerSession, type: String, action: String): Map<String, String> {
        val map = linkedMapOf<String, String>()
        runCatching {
            val url = "${session.endpointUrl}?type=$type&action=$action&JsHttpRequest=1-xml"
            val json = executeAuthedGet(url, session)
            val arr = extractDataArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val title = firstNonBlankField(obj, "title", "name", "alias")
                if (id.isNotBlank() && id != "*" && title.isNotBlank() && title != "*") {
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
        genres: Map<String, String>,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): List<MediaItemEntity> {
        val result = mutableListOf<MediaItemEntity>()
        val seenKeys = HashSet<String>()

        // Primary: get_all_channels
        runCatching {
            val url = "${session.endpointUrl}?type=itv&action=get_all_channels&JsHttpRequest=1-xml"
            val json = executeAuthedGet(url, session)
            val dataArray = extractDataArray(json)
            parseLiveChannelArray(dataArray, playlistId, baseHost, genres, session, result, seenKeys)
        }

        fun fetchLivePageWithFallbacks(genreId: String, page: Int): Int {
            val encGenre = urlEncode(genreId)
            val candidateUrls = listOf(
                "${session.endpointUrl}?type=itv&action=get_ordered_list&genre=$encGenre&force_ch_link_check=&fav=0&sortby=number&hd=0&p=$page&JsHttpRequest=1-xml",
                "${session.endpointUrl}?type=itv&action=get_ordered_list&genre=$encGenre&p=$page&JsHttpRequest=1-xml"
            )
            for (url in candidateUrls) {
                val arr = runCatching { extractDataArray(executeAuthedGet(url, session)) }
                    .getOrDefault(JSONArray())
                if (arr.length() > 0) {
                    parseLiveChannelArray(arr, playlistId, baseHost, genres, session, result, seenKeys)
                    return arr.length()
                }
            }
            return 0
        }

        // Fallback 1: paginated get_ordered_list across all genres ("*" then "0")
        if (result.isEmpty()) {
            for (globalGenre in listOf("*", "0")) {
                for (page in 1..15) {
                    onProgress(0.24f + (page / 15f) * 0.16f, "Loading Live TV channels (page $page)…")
                    val rawCount = fetchLivePageWithFallbacks(globalGenre, page)
                    if (rawCount < 14) break
                }
                if (result.isNotEmpty()) break
            }
        }

        // Fallback 2: per-genre iteration for portals that return empty for genre=* and genre=0
        if (result.isEmpty() && genres.isNotEmpty()) {
            val orderedGenres = genres.entries
                .filter { (_, title) -> !title.equals("All", ignoreCase = true) }
                .take(25)
            for ((idx, entry) in orderedGenres.withIndex()) {
                val frac = 0.24f + ((idx + 1).toFloat() / orderedGenres.size.coerceAtLeast(1)) * 0.18f
                onProgress(frac, "Loading Live TV (${idx + 1}/${orderedGenres.size} categories)…")
                for (page in 1..4) {
                    val rawCount = fetchLivePageWithFallbacks(entry.key, page)
                    if (rawCount < 14) break
                }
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
        out: MutableList<MediaItemEntity>,
        seenKeys: MutableSet<String> = HashSet()
    ) {
        for (i in 0 until dataArray.length()) {
            val obj = dataArray.optJSONObject(i) ?: continue
            val title = firstNonBlankField(obj, "name", "title", "o_name")
            val channelId = obj.optString("id").trim().takeUnless { it.equals("null", ignoreCase = true) }.orEmpty()
            var rawCmd = obj.optString("cmd").trim().takeUnless { it.equals("null", ignoreCase = true) }.orEmpty()
            if (rawCmd.isBlank()) {
                val cmdsObj = obj.optJSONArray("cmds")?.optJSONObject(0)
                rawCmd = cmdsObj?.let { firstNonBlankField(it, "cmd", "url") }.orEmpty()
            }
            if (rawCmd.isBlank() && channelId.isNotBlank()) {
                rawCmd = "ffrt http://localhost/ch/$channelId"
            }
            if (title.isBlank() || rawCmd.isBlank()) continue

            val dedupeKey = channelId.ifBlank { "${title.lowercase()}_$rawCmd" }
            if (!seenKeys.add(dedupeKey)) continue

            val genreId = obj.optString("tv_genre_id")
            val group = genres[genreId]?.takeIf { it.isNotBlank() } ?: "Stalker Live TV"
            val rawLogo = firstNonBlankField(obj, "logo", "logo_url", "pic", "icon")
            val logo = resolveLogoUrl(rawLogo, baseHost, session.endpointUrl, isChannelLogo = true)
            val chNum = obj.optString("number").toIntOrNull() ?: (out.size + 1)
            val censored = isTruthyFlag(obj, "censored") || isAdultTitleOrGroup(title, group)
            val requiresTmpLink = isTruthyFlag(obj, "use_http_tmp_link") || isTruthyFlag(obj, "use_load_balancing")
            val cleanedLiveUrl = cleanCmdUrl(rawCmd)
            val linkMarker = if (!requiresTmpLink &&
                (cleanedLiveUrl.startsWith("http://", true) || cleanedLiveUrl.startsWith("https://", true)) &&
                !isLocalhostUrl(cleanedLiveUrl)
            ) {
                LIVE_STATIC_LINK_MARKER
            } else {
                LIVE_TMP_LINK_MARKER
            }

            out.add(
                MediaItemEntity(
                    playlistId = playlistId,
                    title = title,
                    streamUrl = cleanedLiveUrl,
                    logoUrl = logo,
                    groupTitle = group,
                    tvgId = obj.optString("xmltv_id", obj.optString("id")),
                    channelNumber = chNum,
                    contentType = ContentType.LIVE_TV,
                    ratingLabel = if (censored) "18+" else if (isTruthyFlag(obj, "hd")) "LIVE HD" else "LIVE",
                    description = "Live Stalker Portal channel #$chNum in $group.",
                    isAdult = censored,
                    userAgent = MAG_PLAYER_USER_AGENT,
                    stalkerCmd = rawCmd,
                    stalkerType = "itv",
                    stalkerMovieId = obj.optString("id").trim(),
                    stalkerSeriesParam = linkMarker,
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
        maxPages: Int,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): List<MediaItemEntity> {
        val result = mutableListOf<MediaItemEntity>()
        val seenIds = HashSet<String>()

        fun parseVodArray(arr: JSONArray, categoryId: String): List<MediaItemEntity> {
            val parsed = mutableListOf<MediaItemEntity>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = firstNonBlankField(obj, "name", "o_name", "title")
                val rawCmd = obj.optString("cmd").trim()
                val itemId = obj.optString("id").trim()
                if (title.isBlank()) continue

                val isSeriesFlag = isTruthyFlag(obj, "is_series") ||
                    (obj.optJSONArray("series")?.length() ?: 0) > 0
                val catId = obj.optString("category_id").trim()
                    .ifBlank { if (categoryId != "*" && categoryId != "0") categoryId else "" }
                val group = genres[catId]?.takeIf { it.isNotBlank() }
                    ?: if (isSeriesFlag) "Stalker Series" else "Stalker Movies"
                val rawLogo = firstNonBlankField(obj, "screenshot_uri", "screenshot", "poster", "pic", "cover", "logo")
                val logo = resolveLogoUrl(rawLogo, baseHost, session.endpointUrl, isChannelLogo = false)
                val year = obj.optString("year").trim()
                val baseDesc = obj.optString("description").trim()
                    .ifBlank { "On-demand title from Stalker Portal ($group)." }
                val actors = firstNonBlankField(obj, "actors", "cast", "starring")
                val director = firstNonBlankField(obj, "director", "directors")
                val desc = buildString {
                    append(baseDesc)
                    if (director.isNotBlank() && !baseDesc.contains("Director:", ignoreCase = true)) {
                        append("\nDirector: ").append(director)
                    }
                    if (actors.isNotBlank() && !baseDesc.contains("Cast:", ignoreCase = true)) {
                        append("\nCast: ").append(actors)
                    }
                }
                val censored = isTruthyFlag(obj, "censored") || isAdultTitleOrGroup(title, group)
                val rating = obj.optString("rating_imdb").takeIf { it.isNotBlank() && it != "0" }
                    ?.let { "IMDb $it" } ?: if (censored) "18+" else "HD"

                val dedupeKey = "${if (isSeriesFlag) "s" else "m"}_${itemId.ifBlank { "${title.lowercase()}_$group" }}"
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
            return parsed
        }

        fun fetchVodPageWithFallbacks(categoryId: String, page: Int): Pair<Int, List<MediaItemEntity>> {
            val encCat = urlEncode(categoryId)
            val candidateUrls = listOf(
                "${session.endpointUrl}?type=vod&action=get_ordered_list&category=$encCat&movie_id=0&season_id=0&episode_id=0&sortby=added&p=$page&JsHttpRequest=1-xml",
                "${session.endpointUrl}?type=vod&action=get_ordered_list&category=$encCat&movie_id=0&season_id=0&episode_id=0&p=$page&JsHttpRequest=1-xml",
                "${session.endpointUrl}?type=vod&action=get_ordered_list&genre=$encCat&sortby=added&p=$page&JsHttpRequest=1-xml"
            )
            for (url in candidateUrls) {
                val arr = runCatching { extractDataArray(executeAuthedGet(url, session)) }
                    .getOrDefault(JSONArray())
                if (arr.length() > 0) {
                    return arr.length() to parseVodArray(arr, categoryId)
                }
            }
            return 0 to emptyList()
        }

        // Priority 1: Fetch dedicated Kannada / Sandalwood movie categories first so they always appear at the top
        val kannadaCatIds = genres.entries
            .filter { (_, title) -> CatalogPriority.isKannadaGroup(title) }
            .map { it.key }
        for (catId in kannadaCatIds.take(4)) {
            onProgress(0.50f, "Loading featured Movie categories…")
            for (page in 1..3) {
                val (rawCount, pageItems) = fetchVodPageWithFallbacks(catId, page)
                result += pageItems
                if (rawCount < 14) break
            }
        }

        // Priority 2: Global recent VOD movies across all categories (tries "*" then "0")
        var globalCount = 0
        for (page in 1..maxPages) {
            val pageFrac = 0.52f + (page.toFloat() / maxPages.coerceAtLeast(1)) * 0.14f
            onProgress(pageFrac, "Loading Movies catalog (page $page/$maxPages)…")
            val (rawCount, pageItems) = fetchVodPageWithFallbacks("*", page)
            result += pageItems
            globalCount += pageItems.size
            if (rawCount < 14) break
        }
        if (globalCount == 0) {
            for (page in 1..maxPages) {
                val pageFrac = 0.54f + (page.toFloat() / maxPages.coerceAtLeast(1)) * 0.14f
                onProgress(pageFrac, "Loading Movies catalog (page $page/$maxPages)…")
                val (rawCount, pageItems) = fetchVodPageWithFallbacks("0", page)
                result += pageItems
                globalCount += pageItems.size
                if (rawCount < 14) break
            }
        }

        // Priority 3: Per-category fallback for MAC portals (Xtream-UI / XUI / Ministra) that return empty on category=*
        if (result.count { it.contentType == ContentType.MOVIE } < 10 && genres.isNotEmpty()) {
            val orderedCatIds = genres.entries
                .filter { (id, title) -> id !in kannadaCatIds && !title.equals("All", ignoreCase = true) }
                .sortedBy { (_, title) -> if (CatalogPriority.isKannadaGroup(title)) 0 else 1 }
                .map { it.key }
            val sampleCats = orderedCatIds.take(12)
            for ((idx, catId) in sampleCats.withIndex()) {
                val catFrac = 0.60f + ((idx + 1).toFloat() / sampleCats.size.coerceAtLeast(1)) * 0.11f
                onProgress(catFrac, "Loading Movies (${idx + 1}/${sampleCats.size} categories)…")
                for (page in 1..2) {
                    val (rawCount, pageItems) = fetchVodPageWithFallbacks(catId, page)
                    result += pageItems
                    if (rawCount < 14) break
                }
                if (result.size >= 140) break
            }
        }
        return result
    }

    private fun fetchSeriesCatalog(
        session: StalkerSession,
        playlistId: Long,
        baseHost: String,
        genres: Map<String, String>,
        maxPages: Int,
        existingSeriesKeys: MutableSet<String> = HashSet(),
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): List<MediaItemEntity> {
        val result = mutableListOf<MediaItemEntity>()

        fun parseSeriesArray(arr: JSONArray, categoryId: String): List<MediaItemEntity> {
            val parsed = mutableListOf<MediaItemEntity>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = firstNonBlankField(obj, "name", "o_name", "title")
                val itemId = obj.optString("id").trim()
                val rawCmd = obj.optString("cmd").trim()
                if (title.isBlank()) continue

                val dedupeKey = itemId.ifBlank { title.lowercase() }
                if (!existingSeriesKeys.add(dedupeKey)) continue

                val catId = obj.optString("category_id").trim()
                    .ifBlank { if (categoryId != "*" && categoryId != "0") categoryId else "" }
                val group = genres[catId]?.takeIf { it.isNotBlank() } ?: "Stalker Series"
                val rawLogo = firstNonBlankField(obj, "screenshot_uri", "screenshot", "poster", "pic", "cover", "logo")
                val logo = resolveLogoUrl(rawLogo, baseHost, session.endpointUrl, isChannelLogo = false)
                val year = obj.optString("year").trim()
                val baseDesc = obj.optString("description").trim()
                    .ifBlank { "TV Series from Stalker Portal ($group). Open to load all seasons & episodes." }
                val actors = firstNonBlankField(obj, "actors", "cast", "starring")
                val director = firstNonBlankField(obj, "director", "directors")
                val desc = buildString {
                    append(baseDesc)
                    if (director.isNotBlank() && !baseDesc.contains("Director:", ignoreCase = true)) {
                        append("\nDirector: ").append(director)
                    }
                    if (actors.isNotBlank() && !baseDesc.contains("Cast:", ignoreCase = true)) {
                        append("\nCast: ").append(actors)
                    }
                }
                val censored = isTruthyFlag(obj, "censored") || isAdultTitleOrGroup(title, group)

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
            return parsed
        }

        fun fetchSeriesPageWithFallbacks(categoryId: String, page: Int): Pair<Int, List<MediaItemEntity>> {
            val encCat = urlEncode(categoryId)
            val candidateUrls = listOf(
                "${session.endpointUrl}?type=series&action=get_ordered_list&category=$encCat&movie_id=0&season_id=0&episode_id=0&sortby=added&p=$page&JsHttpRequest=1-xml",
                "${session.endpointUrl}?type=series&action=get_ordered_list&category=$encCat&movie_id=0&season_id=0&episode_id=0&p=$page&JsHttpRequest=1-xml",
                "${session.endpointUrl}?type=series&action=get_ordered_list&category=$encCat&p=$page&JsHttpRequest=1-xml"
            )
            for (url in candidateUrls) {
                val arr = runCatching { extractDataArray(executeAuthedGet(url, session)) }
                    .getOrDefault(JSONArray())
                if (arr.length() > 0) {
                    return arr.length() to parseSeriesArray(arr, categoryId)
                }
            }
            return 0 to emptyList()
        }

        // Priority 1: Kannada series categories first
        val kannadaCatIds = genres.entries
            .filter { (_, title) -> CatalogPriority.isKannadaGroup(title) }
            .map { it.key }
        for (catId in kannadaCatIds.take(3)) {
            onProgress(0.77f, "Loading featured TV Series categories…")
            for (page in 1..2) {
                val (rawCount, pageItems) = fetchSeriesPageWithFallbacks(catId, page)
                result += pageItems
                if (rawCount < 14) break
            }
        }

        // Priority 2: Global series list (tries "*" then "0")
        var globalCount = 0
        for (page in 1..maxPages) {
            val pageFrac = 0.78f + (page.toFloat() / maxPages.coerceAtLeast(1)) * 0.10f
            onProgress(pageFrac, "Loading TV Series catalog (page $page/$maxPages)…")
            val (rawCount, pageItems) = fetchSeriesPageWithFallbacks("*", page)
            result += pageItems
            globalCount += pageItems.size
            if (rawCount < 14) break
        }
        if (globalCount == 0) {
            for (page in 1..maxPages) {
                val pageFrac = 0.79f + (page.toFloat() / maxPages.coerceAtLeast(1)) * 0.10f
                onProgress(pageFrac, "Loading TV Series catalog (page $page/$maxPages)…")
                val (rawCount, pageItems) = fetchSeriesPageWithFallbacks("0", page)
                result += pageItems
                globalCount += pageItems.size
                if (rawCount < 14) break
            }
        }

        // Priority 3: Per-category fallback when portal returns empty for category=*
        if (result.size < 10 && genres.isNotEmpty()) {
            val orderedCatIds = genres.entries
                .filter { (id, title) -> id !in kannadaCatIds && !title.equals("All", ignoreCase = true) }
                .sortedBy { (_, title) -> if (CatalogPriority.isKannadaGroup(title)) 0 else 1 }
                .map { it.key }
            val sampleCats = orderedCatIds.take(12)
            for ((idx, catId) in sampleCats.withIndex()) {
                val catFrac = 0.82f + ((idx + 1).toFloat() / sampleCats.size.coerceAtLeast(1)) * 0.09f
                onProgress(catFrac, "Loading TV Series (${idx + 1}/${sampleCats.size} categories)…")
                for (page in 1..2) {
                    val (rawCount, pageItems) = fetchSeriesPageWithFallbacks(catId, page)
                    result += pageItems
                    if (rawCount < 14) break
                }
                if (result.size >= 100) break
            }
        }
        return result
    }

    private fun extractFirstInt(text: String): Int? =
        Regex("\\d+").find(text)?.value?.toIntOrNull()

    private fun extractDataArray(json: JSONObject): JSONArray = extractDataArrayFromJson(json)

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

    private fun buildCandidateEndpoints(cleanPortal: String, knownEndpoint: String): List<String> =
        buildCandidateEndpointsList(cleanPortal, knownEndpoint)

    private data class JsonCallResult(
        val json: JSONObject,
        val resolvedEndpoint: String
    )

    private fun executeAuthedGet(
        url: String,
        session: StalkerSession,
        useFastClient: Boolean = false
    ): JSONObject {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", MAG_USER_AGENT)
            .header("X-User-Agent", MAG_X_USER_AGENT)
            .header("Referer", session.refererUrl)
            .header("Accept", "*/*")
        if (session.cookieHeader.isNotBlank()) {
            builder.header("Cookie", session.cookieHeader)
        }
        if (session.token.isNotBlank()) {
            builder.header("Authorization", "Bearer ${session.token}")
        }

        val http = if (useFastClient) fastClient else client
        http.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty()
            return parsePortalJsonSafely(body)
        }
    }

    private fun executeJsonGet(
        url: String,
        cookies: MutableMap<String, String>,
        referer: String,
        token: String?,
        useFastClient: Boolean = false
    ): JSONObject = executeJsonGetWithMeta(url, cookies, referer, token, useFastClient).json

    private fun executeJsonGetWithMeta(
        url: String,
        cookies: MutableMap<String, String>,
        referer: String,
        token: String?,
        useFastClient: Boolean = false
    ): JsonCallResult {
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

        val http = if (useFastClient) fastClient else client
        http.newCall(builder.build()).execute().use { response ->
            // Capture session cookies (e.g., PHPSESSID) returned by the portal without wiping mac/stb_lang/timezone
            response.headers("Set-Cookie").forEach { rawCookie ->
                val pair = rawCookie.substringBefore(';').trim()
                val eq = pair.indexOf('=')
                if (eq > 0) {
                    val key = pair.substring(0, eq).trim()
                    val value = pair.substring(eq + 1).trim()
                    val isDeleted = value.isBlank() || value.equals("deleted", ignoreCase = true)
                    val isProtectedIdentityCookie = key.equals("mac", ignoreCase = true) ||
                        key.equals("stb_lang", ignoreCase = true) ||
                        key.equals("timezone", ignoreCase = true)
                    if (!isDeleted && !isProtectedIdentityCookie) {
                        cookies[key] = value
                    }
                }
            }

            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty()
            val resolvedEndpoint = response.request.url.toString().substringBefore('?')
            return JsonCallResult(
                json = parsePortalJsonSafely(body),
                resolvedEndpoint = resolvedEndpoint
            )
        }
    }

    private fun urlEncode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
