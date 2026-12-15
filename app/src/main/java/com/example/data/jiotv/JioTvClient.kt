package com.example.data.jiotv

import com.example.data.model.ContentType
import com.example.data.model.MediaItemEntity
import com.example.data.network.AppHttpClient
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Exception raised when Jio's OTP login reports that the user's Jio account has reached
 * its active device limit (mirroring Vistaar's device-limit handling).
 */
class JioDeviceLimitException(message: String) : IOException(message)

/**
 * Result of Vistaar-style fast background channel availability verification.
 */
sealed class JioChannelAvailabilityStatus {
    data object Playable : JioChannelAvailabilityStatus()
    data class Unavailable(val httpCode: Int) : JioChannelAvailabilityStatus()
    data object GeoBlocked : JioChannelAvailabilityStatus()
    data object AuthExpired : JioChannelAvailabilityStatus()
    data object TransientError : JioChannelAvailabilityStatus()
}

/**
 * Native Kotlin client implementing the JioTV OTP login, token refresh, channel catalog,
 * and signed live playback URL resolution workflow (matching fortysev-en/vistaar's JioTV logic).
 */
class JioTvClient(
    private val httpClient: OkHttpClient = AppHttpClient.shared.newBuilder()
        .connectTimeout(12L, TimeUnit.SECONDS)
        .readTimeout(18L, TimeUnit.SECONDS)
        .writeTimeout(12L, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
) {

    companion object {
        const val JIOTV_PLAYBACK_USER_AGENT = "plaYtv/7.1.5 (Linux;Android 13) ExoPlayerLib/2.11.6"
        private const val JIOTV_API_USER_AGENT = "okhttp/4.9.3"
        private const val JIOTV_APP_NAME = "RJIL_JioTV"
        private const val JIOTV_APP_KEY = "NzNiMDhlYzQyNjJm"
        private const val JIOTV_PUBLIC_CLIENT_KEY = "l7xx75e822925f184370b2e25170c5d5820a"
        private const val JIOTV_VERSION_CODE = "389"
        private const val JIOTV_LEGACY_VERSION_CODE = "331"
        private const val JIOTV_OS_VERSION = "13"
        private const val LOGO_CDN_BASE = "https://jiotvimages.cdn.jio.com/dare_images/images/"

        private const val SEND_OTP_URL = "https://jiotvapi.media.jio.com/userservice/apis/v1/loginotp/send"
        private const val VERIFY_OTP_URL = "https://jiotvapi.media.jio.com/userservice/apis/v1/loginotp/verify"
        private const val REFRESH_TOKEN_URL = "https://auth.media.jio.com/tokenservice/apis/v1/refreshtoken?langId=6"
        private const val CHANNEL_LIST_URL_V3_1 =
            "https://jiotv.data.cdn.jio.com/apis/v3.1/getMobileChannelList/get/?os=android&devicetype=phone&usertype=JIO&version=389&langId=6"
        private const val CHANNEL_LIST_URL_PRIMARY =
            "https://jiotvapi.cdn.jio.com/apis/v3.0/getMobileChannelList/get/?os=android&devicetype=phone&usertype=JIO&version=389&langId=6"
        private const val CHANNEL_LIST_URL_FALLBACK =
            "https://jiotv.data.cdn.jio.com/apis/v3.0/getMobileChannelList/get/?os=android&devicetype=phone&usertype=JIO&version=389"
        private const val PLAYBACK_URL_V1 = "https://jiotvapi.media.jio.com/playback/apis/v1/geturl?langId=6"
        private const val PLAYBACK_URL_V1_1 = "https://jiotvapi.media.jio.com/playback/apis/v1.1/geturl?langId=6"
        private const val PLAYBACK_URL_V2_2 = "https://tv.media.jio.com/apis/v2.2/getchannelurl/getchannelurl"

        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val SIGNED_QUERY_KEYS = setOf(
            "jct",
            "pxe",
            "st",
            "__hdnea__",
            "hdntl",
            "hdnts",
            "hdnea",
            "token"
        )
        private val AKAMAI_TOKEN_KEYS = setOf("__hdnea__", "hdntl", "hdnts", "hdnea")

        fun encodeIndianNumberBase64(rawMobile: String): String {
            val clean = JioTvMetadata.normalizeIndianMobile(rawMobile)
            require(JioTvMetadata.isValidIndianMobile(clean)) {
                "Please enter a valid 10-digit Jio mobile number."
            }
            return Base64.getEncoder()
                .encodeToString("+91$clean".toByteArray(StandardCharsets.UTF_8))
        }

        fun buildChannelLogoUrl(rawLogo: String): String {
            val trimmed = rawLogo.trim()
            if (trimmed.isBlank()) return ""
            if (trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("http://", ignoreCase = true)
            ) {
                return trimmed
            }
            return LOGO_CDN_BASE + trimmed.trimStart('/')
        }

        fun extractHdneaCookie(streamUrl: String, setCookieHeaders: List<String>, jsonCookie: String): String {
            // 1. Check query string for __hdnea__, hdntl, hdnts, or hdnea (Jio/Akamai CDN signed cookie token)
            val queryIdx = streamUrl.indexOf('?')
            if (queryIdx != -1) {
                val query = streamUrl.substring(queryIdx + 1).substringBefore('#')
                for (cookieKey in listOf("__hdnea__", "hdntl", "hdnts", "hdnea")) {
                    val marker = "$cookieKey="
                    val idx = query.indexOf(marker, ignoreCase = true)
                    if (idx >= 0) {
                        val tokenPart = query.substring(idx + marker.length).substringBefore('&')
                        if (tokenPart.isNotBlank()) {
                            return "$cookieKey=$tokenPart"
                        }
                    }
                }
            }
            // 2. Check JSON cookie field
            if (jsonCookie.isNotBlank()) {
                val cleaned = jsonCookie.trim()
                return if (cleaned.contains("=")) cleaned else "__hdnea__=$cleaned"
            }
            // 3. Check HTTP Set-Cookie response headers
            for (header in setCookieHeaders) {
                val cookiePair = header.substringBefore(';').trim()
                if (cookiePair.startsWith("__hdnea__=", ignoreCase = true) ||
                    cookiePair.startsWith("hdntl=", ignoreCase = true) ||
                    cookiePair.startsWith("hdnts=", ignoreCase = true) ||
                    cookiePair.startsWith("hdnea=", ignoreCase = true)
                ) {
                    return cookiePair
                }
            }
            return ""
        }

        /**
         * Extracts raw signed query parameters (`jct`, `pxe`, `st`, `__hdnea__`, `hdntl`, `hdnts`,
         * `hdnea`, `token`) from a JioTV master stream URL without re-encoding characters like `~`
         * or `/` inside Akamai/Jio HMAC signatures.
         */
        fun extractSignedQueryParams(streamUrl: String): LinkedHashMap<String, String> {
            val result = linkedMapOf<String, String>()
            val queryIdx = streamUrl.indexOf('?')
            if (queryIdx == -1) return result
            val query = streamUrl.substring(queryIdx + 1).substringBefore('#')
            for (part in query.split('&')) {
                val eq = part.indexOf('=')
                if (eq <= 0) continue
                val key = part.substring(0, eq).trim()
                val value = part.substring(eq + 1).trim()
                if (key.lowercase() in SIGNED_QUERY_KEYS && value.isNotBlank()) {
                    result[key] = value
                }
            }
            return result
        }

        /**
         * Appends missing signed JioTV/Akamai query parameters (such as `jct`, `pxe`, `st`, or
         * `__hdnea__`) onto a child HLS variant playlist or media segment URL while preserving the
         * exact raw signature bytes.
         */
        fun appendSignedQueryParams(
            targetUrl: String,
            signedParams: Map<String, String>,
            includeAkamaiTokens: Boolean = true
        ): String {
            if (signedParams.isEmpty() || targetUrl.isBlank()) return targetUrl
            val hashIdx = targetUrl.indexOf('#')
            val withoutFragment = if (hashIdx >= 0) targetUrl.substring(0, hashIdx) else targetUrl
            val fragment = if (hashIdx >= 0) targetUrl.substring(hashIdx) else ""

            val queryIdx = withoutFragment.indexOf('?')
            val existingKeys = hashSetOf<String>()
            if (queryIdx >= 0) {
                withoutFragment.substring(queryIdx + 1).split('&').forEach { part ->
                    val eq = part.indexOf('=')
                    if (eq > 0) {
                        existingKeys.add(part.substring(0, eq).trim().lowercase())
                    }
                }
            }

            val toAppend = signedParams.entries.filter { (key, value) ->
                val lower = key.lowercase()
                value.isNotBlank() &&
                    lower !in existingKeys &&
                    (includeAkamaiTokens || lower !in AKAMAI_TOKEN_KEYS)
            }
            if (toAppend.isEmpty()) return targetUrl

            val separator = if (queryIdx >= 0) "&" else "?"
            val suffix = toAppend.joinToString("&") { "${it.key}=${it.value}" }
            return "$withoutFragment$separator$suffix$fragment"
        }

        fun isJioKeyOrApiHost(host: String, path: String = ""): Boolean {
            val lowerHost = host.lowercase()
            val lowerPath = path.lowercase()
            if (lowerHost == "tv.media.jio.com" ||
                lowerHost == "jiotvapi.media.jio.com" ||
                lowerHost == "auth.media.jio.com" ||
                lowerHost.endsWith(".media.jio.com")
            ) {
                return true
            }
            if (isAllowedJioCdnHost(lowerHost)) {
                return lowerPath.contains("/proxy") ||
                    lowerPath.contains("/fallback/") ||
                    lowerPath.endsWith(".key") ||
                    lowerPath.endsWith(".pkey") ||
                    lowerPath.contains("license")
            }
            return false
        }

        /**
         * Decodes standard Base64URL JWT payload claims (`crmid`, `subscriberId`, `uniqueId`,
         * `deviceId`) so older saved JioTV sessions with missing profile fields self-heal without
         * forcing an immediate re-login.
         */
        fun backfillSessionFromJwt(session: JioTvSession): JioTvSession {
            if (session.crmid.isNotBlank() &&
                session.subscriberId.isNotBlank() &&
                session.uniqueId.isNotBlank() &&
                session.deviceId.isNotBlank()
            ) {
                return session
            }
            val token = session.authToken.ifBlank { session.ssoToken }
            val parts = token.split('.')
            if (parts.size < 2) return session
            val payloadText = runCatching {
                val decoded = Base64.getUrlDecoder().decode(parts[1])
                String(decoded, StandardCharsets.UTF_8)
            }.getOrNull().orEmpty()
            if (payloadText.isBlank()) return session

            fun claim(vararg keys: String): String {
                for (key in keys) {
                    val strRegex = Regex("\"${Regex.escape(key)}\"\\s*:\\s*\"([^\"]+)\"")
                    val strMatch = strRegex.find(payloadText)?.groupValues?.getOrNull(1)?.trim()
                    if (!strMatch.isNullOrBlank() && strMatch != "null") return strMatch
                    val numRegex = Regex("\"${Regex.escape(key)}\"\\s*:\\s*([0-9]+)")
                    val numMatch = numRegex.find(payloadText)?.groupValues?.getOrNull(1)?.trim()
                    if (!numMatch.isNullOrBlank()) return numMatch
                }
                return ""
            }

            val resolvedSub = session.subscriberId.ifBlank { session.crmid }
                .ifBlank { claim("subscriberId", "crmid", "userId", "uid") }
            val resolvedCrm = session.crmid.ifBlank { resolvedSub }
            val resolvedUnique = session.uniqueId
                .ifBlank { claim("uniqueId", "unique", "jti", "sub") }
            val resolvedDevice = session.deviceId
                .ifBlank { claim("deviceId", "androidId") }
                .ifBlank { JioTvSessionStore.generateRandomHex(16) }

            return session.copy(
                crmid = resolvedCrm,
                subscriberId = resolvedSub,
                uniqueId = resolvedUnique,
                deviceId = resolvedDevice
            )
        }

        data class PlaybackCandidate(
            val url: String,
            val isDash: Boolean,
            val drmLicenseUrl: String
        )

        private fun String.isHttpUrl(): Boolean =
            startsWith("http://", ignoreCase = true) || startsWith("https://", ignoreCase = true)

        /**
         * Orders and deduplicates all candidate stream URLs returned by JioTV's playback APIs.
         * - For DRM-protected channels with an MPD + Widevine license URL, tries DASH+Widevine first
         *   and keeps HLS/bitrate URLs as fallbacks.
         * - For non-DRM channels, prioritizes HLS (`result`, `bitrates.auto`, `high`, `medium`, `low`)
         *   and falls back to `mpd` if HLS candidates fail probing.
         */
        fun orderPlaybackCandidates(
            resultUrl: String,
            bitrateAuto: String,
            bitrateHigh: String,
            bitrateMedium: String,
            mpdUrl: String,
            drmLicenseUrl: String,
            isDrm: Boolean,
            bitrateLow: String = ""
        ): List<PlaybackCandidate> {
            val cleanResult = resultUrl.trim().takeIf { it.isHttpUrl() }.orEmpty()
            val cleanAuto = bitrateAuto.trim().takeIf { it.isHttpUrl() }.orEmpty()
            val cleanHigh = bitrateHigh.trim().takeIf { it.isHttpUrl() }.orEmpty()
            val cleanMedium = bitrateMedium.trim().takeIf { it.isHttpUrl() }.orEmpty()
            val cleanLow = bitrateLow.trim().takeIf { it.isHttpUrl() }.orEmpty()
            val cleanMpd = mpdUrl.trim().takeIf { it.isHttpUrl() }.orEmpty()
            val cleanDrm = drmLicenseUrl.trim().takeIf { it.isHttpUrl() }.orEmpty()

            fun asCandidate(url: String, forceDash: Boolean = false): PlaybackCandidate {
                val dash = forceDash || url.substringBefore('?').endsWith(".mpd", ignoreCase = true)
                return PlaybackCandidate(
                    url = url,
                    isDash = dash,
                    drmLicenseUrl = if (dash) cleanDrm else ""
                )
            }

            val raw = mutableListOf<PlaybackCandidate>()
            if (isDrm && cleanMpd.isNotBlank() && cleanDrm.isNotBlank()) {
                raw += asCandidate(cleanMpd, forceDash = true)
            }
            if (cleanResult.isNotBlank()) raw += asCandidate(cleanResult)
            if (cleanAuto.isNotBlank()) raw += asCandidate(cleanAuto)
            if (cleanHigh.isNotBlank()) raw += asCandidate(cleanHigh)
            if (cleanMedium.isNotBlank()) raw += asCandidate(cleanMedium)
            if (cleanLow.isNotBlank()) raw += asCandidate(cleanLow)
            if (cleanMpd.isNotBlank()) raw += asCandidate(cleanMpd, forceDash = true)

            val seen = LinkedHashSet<String>()
            return raw.filter { seen.add(it.url) }
        }

        /**
         * Extracts and resolves the first variant playlist URL from an HLS master manifest
         * (`#EXT-X-STREAM-INF`) relative to [baseUrl], or returns null if [masterManifest] is not
         * a master playlist.
         */
        fun extractFirstHlsVariantUrl(masterManifest: String, baseUrl: String): String? {
            if (!masterManifest.contains("#EXT-X-STREAM-INF", ignoreCase = true)) return null
            var expectUri = false
            for (rawLine in masterManifest.lineSequence()) {
                val line = rawLine.trim()
                if (line.isEmpty()) continue
                if (line.startsWith("#EXT-X-STREAM-INF", ignoreCase = true)) {
                    expectUri = true
                    continue
                }
                if (expectUri && !line.startsWith("#")) {
                    return resolveRelativeManifestUri(baseUrl, line)
                }
            }
            return null
        }

        fun resolveRelativeManifestUri(baseUrl: String, reference: String): String? {
            val trimmed = reference.trim()
            if (trimmed.isBlank()) return null
            if (trimmed.isHttpUrl()) return trimmed
            return runCatching {
                java.net.URI(baseUrl).resolve(trimmed).toString()
            }.getOrNull()?.takeIf { it.isHttpUrl() }
        }

        fun mergeCookieHeaders(existingCookie: String, setCookieHeaders: List<String>): String {
            val merged = linkedMapOf<String, String>()
            existingCookie.split(';').forEach { pair ->
                val eq = pair.indexOf('=')
                if (eq > 0) {
                    val key = pair.substring(0, eq).trim()
                    val value = pair.substring(eq + 1).trim()
                    if (key.isNotBlank() && value.isNotBlank()) merged[key] = value
                }
            }
            setCookieHeaders.forEach { header ->
                val pair = header.substringBefore(';').trim()
                val eq = pair.indexOf('=')
                if (eq > 0) {
                    val key = pair.substring(0, eq).trim()
                    val value = pair.substring(eq + 1).trim()
                    if (key.isNotBlank() && value.isNotBlank()) merged[key] = value
                }
            }
            return merged.entries.joinToString("; ") { "${it.key}=${it.value}" }
        }

        fun isAllowedJioCdnHost(host: String): Boolean {
            val lower = host.lowercase()
            return lower.endsWith(".jio.com") ||
                lower == "jio.com" ||
                lower.endsWith(".akamaized.net") ||
                lower.endsWith(".akamaihd.net") ||
                lower.endsWith(".ril.com") ||
                lower.endsWith(".jiotv.com") ||
                lower.endsWith(".reliancejio.com") ||
                lower.endsWith(".jiocinema.com")
        }

        fun buildChannelEntity(
            playlistId: Long,
            channelId: String,
            title: String,
            categoryId: Int,
            languageId: Int,
            rawLogoUrl: String,
            isHdFlag: Boolean,
            isCatchup: Boolean,
            channelOrder: Int
        ): MediaItemEntity {
            val categoryName = JioTvMetadata.categoryNameFor(categoryId)
            val languageName = JioTvMetadata.languageNameFor(languageId)
            val logoUrl = buildChannelLogoUrl(rawLogoUrl)
            val isHd = isHdFlag ||
                title.contains(" HD", ignoreCase = true) ||
                title.endsWith("HD", ignoreCase = false)

            val desc = buildString {
                append(categoryName)
                if (languageName.isNotBlank() && languageName != "Other") {
                    append(" · ").append(languageName)
                }
                if (isHd) append(" · HD")
                if (isCatchup) append(" · Catch-up")
            }

            return MediaItemEntity(
                playlistId = playlistId,
                title = title,
                streamUrl = "jiotv://channel/$channelId",
                logoUrl = logoUrl,
                groupTitle = categoryName,
                tvgId = "jiotv_$channelId",
                channelNumber = channelOrder,
                contentType = ContentType.LIVE_TV,
                ratingLabel = if (isHd) "HD" else "LIVE",
                description = desc,
                isAdult = false,
                userAgent = JIOTV_PLAYBACK_USER_AGENT,
                stalkerType = "jiotv",
                stalkerMovieId = channelId,
                stalkerSeasonId = languageName,
                stalkerSeriesParam = categoryName
            )
        }

        fun parseChannelsJson(rawJson: String, playlistId: Long): List<MediaItemEntity> {
            val root = JSONObject(rawJson.trimStart('\uFEFF').trim())
            val arr: JSONArray = root.optJSONArray("result")
                ?: root.optJSONArray("channels")
                ?: return emptyList()

            val items = ArrayList<MediaItemEntity>(arr.length())
            for (i in 0 until arr.length()) {
                val ch = arr.optJSONObject(i) ?: continue
                val channelId = ch.optString("channel_id").ifBlank { ch.optInt("channel_id", 0).takeIf { it > 0 }?.toString().orEmpty() }.trim()
                val title = ch.optString("channel_name").trim()
                if (channelId.isBlank() || title.isBlank()) continue

                val categoryId = ch.optInt("channelCategoryId", 0)
                val languageId = ch.optInt("channelLanguageId", 0)
                val isHdFlag = ch.optBoolean("isHD", false) || ch.optInt("isHD", 0) == 1
                val isCatchup = ch.optBoolean("isCatchupAvailable", false) || ch.optInt("isCatchupAvailable", 0) == 1
                val channelOrder = ch.optInt("channel_order", i + 1).takeIf { it > 0 } ?: (i + 1)

                items.add(
                    buildChannelEntity(
                        playlistId = playlistId,
                        channelId = channelId,
                        title = title,
                        categoryId = categoryId,
                        languageId = languageId,
                        rawLogoUrl = ch.optString("logoUrl"),
                        isHdFlag = isHdFlag,
                        isCatchup = isCatchup,
                        channelOrder = channelOrder
                    )
                )
            }
            return items
        }

        private fun currentSrno(): String {
            val fmt = SimpleDateFormat("yyMMdd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("Asia/Kolkata")
            }
            return fmt.format(Date()) + "144000"
        }
    }

    /**
     * Step 1: Requests an SMS OTP from Jio for the user's 10-digit Indian Jio mobile number.
     */
    fun sendOtp(rawMobileNumber: String) {
        val encodedNumber = encodeIndianNumberBase64(rawMobileNumber)
        val payload = JSONObject().apply {
            put("number", encodedNumber)
        }.toString()

        val request = Request.Builder()
            .url(SEND_OTP_URL)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .header("appname", JIOTV_APP_NAME)
            .header("x-api-key", JIOTV_PUBLIC_CLIENT_KEY)
            .header("os", "android")
            .header("osVersion", JIOTV_OS_VERSION)
            .header("devicetype", "phone")
            .header("versionCode", JIOTV_VERSION_CODE)
            .header("Content-Type", "application/json")
            .header("User-Agent", JIOTV_API_USER_AGENT)
            .build()

        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (response.code == 204 || response.isSuccessful) {
                return
            }
            val parsedMsg = runCatching {
                val j = JSONObject(body)
                j.optString("message").ifBlank { j.optString("errorMessage") }
            }.getOrDefault("")
            throw IOException(
                parsedMsg.ifBlank {
                    "Could not send OTP (HTTP ${response.code}). Make sure this is an active Jio mobile number."
                }
            )
        }
    }

    /**
     * Step 2: Verifies the 6-digit SMS OTP and returns a populated [JioTvSession] with
     * ssoToken, authToken, refreshToken, crmid, and uniqueId.
     */
    fun verifyOtp(rawMobileNumber: String, rawOtp: String, deviceId: String): JioTvSession {
        val cleanMobile = JioTvMetadata.normalizeIndianMobile(rawMobileNumber)
        require(JioTvMetadata.isValidIndianMobile(cleanMobile)) {
            "Please enter a valid 10-digit Jio mobile number."
        }
        val cleanOtp = rawOtp.filter { it.isDigit() }
        require(JioTvMetadata.isValidOtp(cleanOtp)) {
            "Please enter the 6-digit OTP sent to your Jio number."
        }

        val encodedNumber = encodeIndianNumberBase64(cleanMobile)
        val effectiveDeviceId = deviceId.ifBlank { JioTvSessionStore.generateRandomHex(16) }

        val payload = JSONObject().apply {
            put("number", encodedNumber)
            put("otp", cleanOtp)
            put(
                "deviceInfo",
                JSONObject().apply {
                    put("consumptionDeviceName", "RMX1945")
                    put(
                        "info",
                        JSONObject().apply {
                            put("type", "android")
                            put(
                                "platform",
                                JSONObject().apply {
                                    put("name", "RMX1945")
                                }
                            )
                            put("androidId", effectiveDeviceId)
                        }
                    )
                }
            )
        }.toString()

        val request = Request.Builder()
            .url(VERIFY_OTP_URL)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .header("appname", JIOTV_APP_NAME)
            .header("x-api-key", JIOTV_PUBLIC_CLIENT_KEY)
            .header("os", "android")
            .header("osVersion", JIOTV_OS_VERSION)
            .header("devicetype", "phone")
            .header("versionCode", JIOTV_VERSION_CODE)
            .header("Content-Type", "application/json")
            .header("User-Agent", JIOTV_API_USER_AGENT)
            .build()

        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            val json = runCatching { JSONObject(body) }.getOrNull()

            if (!response.isSuccessful || json == null) {
                val errMsg = json?.optString("message").orEmpty()
                    .ifBlank { json?.optString("errorMessage").orEmpty() }
                val lower = (errMsg + " " + body).lowercase()
                if (lower.contains("device limit") ||
                    lower.contains("maximum") ||
                    lower.contains("too many devices") ||
                    lower.contains("max_device")
                ) {
                    throw JioDeviceLimitException(
                        errMsg.ifBlank {
                            "Your Jio account has reached the maximum connected device limit. Sign out of another device in the JioTV app and try again."
                        }
                    )
                }
                throw IOException(
                    errMsg.ifBlank {
                        "OTP verification failed (HTTP ${response.code}). Please check the 6-digit code and try again."
                    }
                )
            }

            val ssoToken = json.optString("ssoToken").trim()
            val authToken = json.optString("authToken").trim()
            val refreshToken = json.optString("refreshToken").trim()
            val userObj = json.optJSONObject("sessionAttributes")?.optJSONObject("user")
            val subscriberId = userObj?.optString("subscriberId").orEmpty().trim()
                .ifBlank { json.optString("subscriberId").trim() }
                .ifBlank { userObj?.optString("uid").orEmpty().trim() }
            val uniqueId = userObj?.optString("unique").orEmpty().trim()
                .ifBlank { json.optString("uniqueId").trim() }
                .ifBlank { json.optString("unique").trim() }
            val commonName = userObj?.optString("commonName").orEmpty().trim()
            val returnedDeviceId = json.optString("deviceId").trim().ifBlank { effectiveDeviceId }

            if (ssoToken.isBlank()) {
                val msg = json.optString("message").ifBlank { "Jio login did not return a valid session token." }
                throw IOException(msg)
            }

            return JioTvSession(
                mobileNumber = cleanMobile,
                ssoToken = ssoToken,
                authToken = authToken,
                refreshToken = refreshToken,
                crmid = subscriberId,
                uniqueId = uniqueId,
                deviceId = returnedDeviceId,
                subscriberId = subscriberId,
                userName = commonName,
                lastRefreshedMs = System.currentTimeMillis()
            )
        }
    }

    /**
     * Exchanges the saved `refreshToken` for a fresh short-lived `authToken`.
     * Tries both Jio's standard tokenservice header set and the `x-api-key` variant.
     */
    fun refreshAuthToken(session: JioTvSession): JioTvSession {
        if (session.refreshToken.isBlank()) {
            throw IOException("JioTV session expired. Please sign in again with OTP.")
        }
        val payload = JSONObject().apply {
            put("appName", JIOTV_APP_NAME)
            put("deviceId", session.deviceId)
            put("refreshToken", session.refreshToken)
        }.toString()

        var lastCode = 0
        for (includeApiKey in listOf(false, true)) {
            val reqBuilder = Request.Builder()
                .url(REFRESH_TOKEN_URL)
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .header("accesstoken", session.authToken)
                .header("uniqueId", session.uniqueId)
                .header("devicetype", "phone")
                .header("versionCode", JIOTV_VERSION_CODE)
                .header("os", "android")
                .header("osVersion", JIOTV_OS_VERSION)
                .header("Content-Type", "application/json")
                .header("User-Agent", JIOTV_API_USER_AGENT)
            if (includeApiKey) {
                reqBuilder
                    .header("appname", JIOTV_APP_NAME)
                    .header("x-api-key", JIOTV_PUBLIC_CLIENT_KEY)
            }

            httpClient.newCall(reqBuilder.build()).execute().use { response ->
                lastCode = response.code
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) return@use
                val json = runCatching { JSONObject(body) }.getOrNull() ?: return@use
                val newAuth = json.optString("authToken").trim()
                val newSso = json.optString("ssoToken").trim().ifBlank { session.ssoToken }
                if (newAuth.isNotBlank()) {
                    return session.copy(
                        authToken = newAuth,
                        ssoToken = newSso,
                        lastRefreshedMs = System.currentTimeMillis()
                    )
                }
            }
        }
        throw IOException("Failed to refresh JioTV token (HTTP $lastCode). Please sign in again with OTP.")
    }

    /**
     * Fetches the full JioTV mobile channel catalog and converts it into Room [MediaItemEntity] records.
     */
    fun fetchChannels(
        playlistId: Long,
        session: JioTvSession,
        onProgress: (fraction: Float, stage: String, stepIndex: Int) -> Unit = { _, _, _ -> }
    ): List<MediaItemEntity> {
        onProgress(0.25f, "Downloading JioTV live channel guide…", 1)
        val urls = listOf(CHANNEL_LIST_URL_V3_1, CHANNEL_LIST_URL_PRIMARY, CHANNEL_LIST_URL_FALLBACK)
        var lastError: Throwable? = null

        for (url in urls) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .get()
                    .header("User-Agent", JIOTV_API_USER_AGENT)
                    .header("appkey", JIOTV_APP_KEY)
                    .header("devicetype", "phone")
                    .header("os", "android")
                    .header("osVersion", JIOTV_OS_VERSION)
                    .header("versionCode", JIOTV_VERSION_CODE)
                    .header("lbcookie", "1")
                    .header("Accept", "application/json")
                    .apply {
                        if (session.authToken.isNotBlank()) header("accesstoken", session.authToken)
                        if (session.ssoToken.isNotBlank()) header("ssotoken", session.ssoToken)
                        if (session.crmid.isNotBlank()) header("crmid", session.crmid)
                        if (session.uniqueId.isNotBlank()) header("uniqueId", session.uniqueId)
                        if (session.deviceId.isNotBlank()) header("deviceId", session.deviceId)
                    }
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful || body.isBlank()) {
                        throw IOException("JioTV channel list returned HTTP ${response.code}")
                    }
                    onProgress(0.68f, "Organizing genres & languages…", 2)
                    val parsed = parseChannelsJson(body, playlistId)
                    if (parsed.isNotEmpty()) {
                        return parsed
                    }
                    throw IOException("JioTV returned 0 channels.")
                }
            } catch (e: Throwable) {
                lastError = e
            }
        }
        throw IOException(
            "Unable to load JioTV channels (${lastError?.localizedMessage ?: "network error"})."
        )
    }

    /**
     * Resolves a fresh signed HLS/DASH stream URL and CDN headers for a specific JioTV `channelId`.
     * Automatically refreshes `authToken` once if Jio responds with HTTP 401/403/419.
     */
    fun resolveLiveStreamUrl(
        session: JioTvSession,
        channelId: String,
        onSessionRefreshed: (JioTvSession) -> Unit = {}
    ): JioTvPlaybackResult {
        require(session.isLoggedIn) {
            "Please sign in with your Jio mobile number to watch JioTV channels."
        }
        val cleanChannelId = channelId.filter { it.isDigit() }
        require(cleanChannelId.isNotBlank()) { "Invalid JioTV channel ID." }

        var activeSession = backfillSessionFromJwt(session)
        // Proactively refresh authToken if older than 90 minutes
        val ageMs = System.currentTimeMillis() - activeSession.lastRefreshedMs
        if (activeSession.refreshToken.isNotBlank() && (activeSession.authToken.isBlank() || ageMs > 90 * 60 * 1000L)) {
            runCatching { refreshAuthToken(activeSession) }.getOrNull()?.let { refreshed ->
                activeSession = backfillSessionFromJwt(refreshed)
                onSessionRefreshed(activeSession)
            }
        }

        return try {
            requestPlaybackUrlOnce(activeSession, cleanChannelId)
        } catch (firstErr: AuthExpiredException) {
            if (activeSession.refreshToken.isBlank()) throw firstErr
            val refreshed = try {
                refreshAuthToken(activeSession)
            } catch (refreshErr: Throwable) {
                throw IOException(
                    "${firstErr.localizedMessage ?: "JioTV session expired."} (${refreshErr.localizedMessage ?: "Please sign in again."})"
                )
            }
            onSessionRefreshed(refreshed)
            requestPlaybackUrlOnce(refreshed, cleanChannelId)
        }
    }

    private class AuthExpiredException(message: String) : IOException(message)

    private sealed class ManifestProbeResult {
        data class Verified(
            val finalUrl: String,
            val headers: Map<String, String>,
            val cookieHeader: String,
            val variantVerified: Boolean
        ) : ManifestProbeResult()

        data class Failed(val httpCode: Int?, val stage: String, val reason: String) : ManifestProbeResult()
    }

    private fun newScopedProbeClient(): OkHttpClient {
        val cookieStore = java.util.concurrent.ConcurrentHashMap<String, List<okhttp3.Cookie>>()
        val jar = object : okhttp3.CookieJar {
            override fun saveFromResponse(url: okhttp3.HttpUrl, cookies: List<okhttp3.Cookie>) {
                if (cookies.isEmpty() || !isAllowedJioCdnHost(url.host)) return
                val merged = linkedMapOf<String, okhttp3.Cookie>()
                cookieStore["__jio__"].orEmpty().forEach { merged[it.name] = it }
                cookies.forEach { merged[it.name] = it }
                cookieStore["__jio__"] = merged.values.toList()
            }

            override fun loadForRequest(url: okhttp3.HttpUrl): List<okhttp3.Cookie> {
                if (!isAllowedJioCdnHost(url.host)) return emptyList()
                val now = System.currentTimeMillis()
                return cookieStore["__jio__"].orEmpty().filter { it.expiresAt >= now }
            }
        }
        return httpClient.newBuilder()
            .cookieJar(jar)
            .connectTimeout(5L, TimeUnit.SECONDS)
            .readTimeout(5L, TimeUnit.SECONDS)
            .writeTimeout(5L, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(false)
            .build()
    }

    private fun collectAllResponseSetCookies(response: okhttp3.Response): List<String> {
        val collected = mutableListOf<String>()
        val chain = mutableListOf<okhttp3.Response>()
        var cursor: okhttp3.Response? = response
        while (cursor != null) {
            chain.add(cursor)
            cursor = cursor.priorResponse
        }
        // Apply oldest -> newest so newer Set-Cookie values overwrite older ones
        for (i in chain.lastIndex downTo 0) {
            collected.addAll(chain[i].headers("Set-Cookie"))
        }
        return collected
    }

    private fun readSnippet(response: okhttp3.Response, maxChars: Int = 16_384): String {
        val reader = response.body?.charStream() ?: return ""
        return reader.use {
            val buf = CharArray(2048)
            val sb = StringBuilder()
            while (sb.length < maxChars) {
                val read = it.read(buf, 0, minOf(buf.size, maxChars - sb.length))
                if (read <= 0) break
                sb.append(buf, 0, read)
            }
            sb.toString()
        }
    }

    private fun probeManifestCandidate(
        candidate: PlaybackCandidate,
        headers: Map<String, String>,
        initialCookie: String
    ): ManifestProbeResult {
        val probeClient = newScopedProbeClient()
        return try {
            val reqBuilder = Request.Builder()
                .url(candidate.url)
                .get()
                .header("User-Agent", JIOTV_PLAYBACK_USER_AGENT)
            headers.forEach { (k, v) ->
                if (!k.equals("User-Agent", ignoreCase = true)) {
                    reqBuilder.header(k, v)
                }
            }
            probeClient.newCall(reqBuilder.build()).execute().use { response ->
                val code = response.code
                if (code !in 200..299) {
                    return ManifestProbeResult.Failed(code, "CDN manifest", "HTTP $code")
                }
                val snippet = readSnippet(response)
                val trimmed = snippet.trimStart()
                if (trimmed.startsWith("<!DOCTYPE", ignoreCase = true) ||
                    trimmed.startsWith("<html", ignoreCase = true)
                ) {
                    return ManifestProbeResult.Failed(404, "CDN manifest", "Received HTML instead of stream manifest")
                }
                val looksValid = if (candidate.isDash) {
                    snippet.contains("<MPD", ignoreCase = true)
                } else {
                    snippet.contains("#EXTM3U", ignoreCase = true) ||
                        snippet.contains("<MPD", ignoreCase = true)
                }
                if (!looksValid) {
                    return ManifestProbeResult.Failed(404, "CDN manifest", "Unrecognized stream manifest body")
                }

                val redirectedUrl = response.request.url.toString()
                val responseSetCookies = collectAllResponseSetCookies(response)
                val redirectedQueryCookie = extractHdneaCookie(redirectedUrl, emptyList(), "")
                val mergedCookie = mergeCookieHeaders(
                    existingCookie = mergeCookieHeaders(
                        initialCookie,
                        listOfNotNull(redirectedQueryCookie.takeIf { it.isNotBlank() })
                    ),
                    setCookieHeaders = responseSetCookies
                )
                val finalHeaders = LinkedHashMap(headers).apply {
                    if (mergedCookie.isNotBlank()) {
                        this["Cookie"] = mergedCookie
                    }
                }

                // Propagate Jio/Akamai signed query tokens (jct, pxe, st, __hdnea__, hdntl) from
                // the master manifest URL (and any 302 redirect target) onto the first child variant
                // playlist so we verify end-to-end HLS reachability before launching ExoPlayer.
                val candidateSigned = extractSignedQueryParams(candidate.url)
                val redirectedSigned = extractSignedQueryParams(redirectedUrl)
                val signedParams = linkedMapOf<String, String>().apply {
                    putAll(candidateSigned)
                    putAll(redirectedSigned)
                }
                // Preserve redirected URL when a 302 redirect attached new signed tokens (e.g. jct/pxe/st)
                val effectiveMasterUrl = if (redirectedSigned.size > candidateSigned.size) {
                    redirectedUrl
                } else {
                    candidate.url
                }

                val firstVariantRaw = extractFirstHlsVariantUrl(snippet, redirectedUrl)
                if (firstVariantRaw != null) {
                    val hasFreshSetCookie = responseSetCookies.any { h ->
                        val lower = h.lowercase()
                        lower.startsWith("__hdnea__=") || lower.startsWith("hdntl=") || lower.startsWith("hdnts=")
                    }
                    val firstVariantUrl = appendSignedQueryParams(
                        targetUrl = firstVariantRaw,
                        signedParams = signedParams,
                        includeAkamaiTokens = !hasFreshSetCookie
                    )
                    val variantReq = Request.Builder()
                        .url(firstVariantUrl)
                        .get()
                        .header("User-Agent", JIOTV_PLAYBACK_USER_AGENT)
                    val variantHost = runCatching { java.net.URI(firstVariantUrl).host.orEmpty() }.getOrDefault("")
                    val sendPrivateHeaders = isAllowedJioCdnHost(variantHost)
                    finalHeaders.forEach { (k, v) ->
                        if (k.equals("User-Agent", ignoreCase = true)) return@forEach
                        if (!sendPrivateHeaders && !k.equals("Accept", ignoreCase = true)) return@forEach
                        variantReq.header(k, v)
                    }
                    probeClient.newCall(variantReq.build()).execute().use { variantResp ->
                        if (variantResp.code !in 200..299) {
                            return ManifestProbeResult.Verified(
                                finalUrl = effectiveMasterUrl,
                                headers = finalHeaders,
                                cookieHeader = mergedCookie,
                                variantVerified = false
                            )
                        }
                        val variantBody = readSnippet(variantResp, maxChars = 4096)
                        if (!variantBody.contains("#EXTM3U", ignoreCase = true)) {
                            return ManifestProbeResult.Verified(
                                finalUrl = effectiveMasterUrl,
                                headers = finalHeaders,
                                cookieHeader = mergedCookie,
                                variantVerified = false
                            )
                        }
                        val variantCookie = mergeCookieHeaders(
                            mergedCookie,
                            collectAllResponseSetCookies(variantResp)
                        )
                        if (variantCookie.isNotBlank()) {
                            finalHeaders["Cookie"] = variantCookie
                        }
                        return ManifestProbeResult.Verified(
                            finalUrl = effectiveMasterUrl,
                            headers = finalHeaders,
                            cookieHeader = variantCookie,
                            variantVerified = true
                        )
                    }
                }

                ManifestProbeResult.Verified(
                    finalUrl = effectiveMasterUrl,
                    headers = finalHeaders,
                    cookieHeader = mergedCookie,
                    variantVerified = true
                )
            }
        } catch (e: Throwable) {
            ManifestProbeResult.Failed(null, "CDN probe", e.localizedMessage ?: "Network probe error")
        }
    }

    /**
     * Builds JioTV headers tailored to the destination:
     * - `minimal = true`: Only `Cookie` + `Accept` (strict Akamai/third-party CDN fallback).
     * - `includeApiAuth = false`: Clean JioTV ExoPlayer media-CDN headers (`bpk-tv` / `*.cdn.jio.com`),
     *   omitting API-only headers (`accesstoken`, `appname`, `x-platform`, `channel_id`, `isott`,
     *   `languageId`, `userId`) that some media CDN edges reject.
     * - `includeApiAuth = true`: Full JioTV auth & Widevine/AES-128 license headers for
     *   `*.media.jio.com` (`/proxy`, `/fallback/.../key`).
     */
    private fun buildPlaybackHeaders(
        session: JioTvSession,
        channelId: String,
        srno: String,
        effectiveSubscriberId: String,
        cookieHeader: String,
        minimal: Boolean,
        includeApiAuth: Boolean = true
    ): LinkedHashMap<String, String> {
        val headers = linkedMapOf<String, String>()
        if (cookieHeader.isNotBlank()) {
            headers["Cookie"] = cookieHeader
        }
        headers["Accept"] = "*/*"
        if (minimal) return headers

        if (session.ssoToken.isNotBlank()) {
            headers["ssotoken"] = session.ssoToken
        }
        if (session.crmid.isNotBlank()) headers["crmid"] = session.crmid
        if (session.deviceId.isNotBlank()) headers["deviceId"] = session.deviceId
        headers["devicetype"] = "phone"
        headers["lbcookie"] = "1"
        headers["os"] = "android"
        headers["osVersion"] = JIOTV_OS_VERSION
        headers["srno"] = srno
        if (effectiveSubscriberId.isNotBlank()) headers["subscriberId"] = effectiveSubscriberId
        if (session.uniqueId.isNotBlank()) headers["uniqueId"] = session.uniqueId
        headers["usergroup"] = "tvYR7NSNn7rymo3F"
        headers["versionCode"] = JIOTV_VERSION_CODE
        headers["channelid"] = channelId

        if (includeApiAuth) {
            if (session.authToken.isNotBlank()) {
                headers["accesstoken"] = session.authToken
            }
            headers["appkey"] = JIOTV_APP_KEY
            headers["appname"] = JIOTV_APP_NAME
            headers["x-platform"] = "android"
            headers["isott"] = "false"
            headers["languageId"] = "6"
            if (session.crmid.isNotBlank()) headers["userId"] = session.crmid
            headers["channel_id"] = channelId
        }
        return headers
    }

    private data class PlaybackApiAttempt(
        val label: String,
        val endpoint: String,
        val streamType: String,
        val useLegacySsoAuth: Boolean,
        val isOtt: Boolean = false
    )

    private val fastCheckClient: OkHttpClient by lazy {
        httpClient.newBuilder()
            .connectTimeout(3500L, TimeUnit.MILLISECONDS)
            .readTimeout(4000L, TimeUnit.MILLISECONDS)
            .writeTimeout(3500L, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    /**
     * Vistaar-style fast background availability probe (`Checking X/N`) that tests whether a
     * JioTV channel currently resolves to a live HTTP 200 HLS/DASH manifest vs a dead 404/451 stream.
     */
    fun quickCheckChannelPlayable(
        session: JioTvSession,
        channelId: String
    ): JioChannelAvailabilityStatus {
        val activeSession = backfillSessionFromJwt(session)
        if (!activeSession.isLoggedIn) return JioChannelAvailabilityStatus.AuthExpired
        val cleanId = channelId.filter { it.isDigit() }
        if (cleanId.isBlank()) return JioChannelAvailabilityStatus.Unavailable(404)

        val srno = currentSrno()
        val effectiveSubscriberId = activeSession.subscriberId.ifBlank { activeSession.crmid }
        val quickEndpoints = listOf(
            PLAYBACK_URL_V1_1 to "Seek",
            PLAYBACK_URL_V1 to "Live"
        )

        var sawHardFailureCode: Int? = null
        var sawGeoBlock = false

        for ((endpoint, streamType) in quickEndpoints) {
            try {
                val formBody = FormBody.Builder()
                    .add("stream_type", streamType)
                    .add("channel_id", cleanId)
                    .build()

                val reqBuilder = Request.Builder()
                    .url(endpoint)
                    .post(formBody)
                    .header("appkey", JIOTV_APP_KEY)
                    .header("crmid", activeSession.crmid)
                    .header("subscriberId", effectiveSubscriberId)
                    .header("userId", activeSession.crmid)
                    .header("uniqueId", activeSession.uniqueId)
                    .header("deviceId", activeSession.deviceId)
                    .header("devicetype", "phone")
                    .header("isott", "false")
                    .header("languageId", "6")
                    .header("os", "android")
                    .header("osVersion", JIOTV_OS_VERSION)
                    .header("versionCode", JIOTV_VERSION_CODE)
                    .header("lbcookie", "1")
                    .header("srno", srno)
                    .header("usergroup", "tvYR7NSNn7rymo3F")
                    .header("channel_id", cleanId)
                    .header("channelid", cleanId)
                    .header("User-Agent", JIOTV_API_USER_AGENT)

                if (activeSession.authToken.isNotBlank()) {
                    reqBuilder.header("accesstoken", activeSession.authToken)
                } else if (activeSession.ssoToken.isNotBlank()) {
                    reqBuilder.header("ssotoken", activeSession.ssoToken)
                }

                fastCheckClient.newCall(reqBuilder.build()).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    val json = runCatching { JSONObject(body) }.getOrNull()
                    val jsonCode = json?.optInt("code", resp.code) ?: resp.code
                    if (resp.code == 401 || resp.code == 419 || jsonCode == 401 || jsonCode == 419) {
                        return JioChannelAvailabilityStatus.AuthExpired
                    }
                    if (!resp.isSuccessful || json == null) {
                        if (resp.code == 451) sawGeoBlock = true
                        sawHardFailureCode = resp.code
                        return@use
                    }

                    val bitrates = json.optJSONObject("bitrates")
                    val mpdObj = json.optJSONObject("mpd")
                    val isDrm = json.optBoolean("isDRM", false) ||
                        json.optInt("isDRM", 0) == 1 ||
                        !mpdObj?.optString("key").isNullOrBlank()
                    val resultUrl = json.optString("result").trim()
                    val drmLicenseUrl = mpdObj?.optString("key").orEmpty().trim()
                        .ifBlank { json.optString("key").trim() }
                    val candidates = orderPlaybackCandidates(
                        resultUrl = resultUrl,
                        bitrateAuto = bitrates?.optString("auto").orEmpty(),
                        bitrateHigh = bitrates?.optString("high").orEmpty(),
                        bitrateMedium = bitrates?.optString("medium").orEmpty(),
                        mpdUrl = mpdObj?.optString("result").orEmpty(),
                        drmLicenseUrl = drmLicenseUrl,
                        isDrm = isDrm,
                        bitrateLow = bitrates?.optString("low").orEmpty()
                    )
                    if (candidates.isEmpty()) {
                        sawHardFailureCode = 404
                        return@use
                    }

                    val setCookies = collectAllResponseSetCookies(resp)
                    val jsonCookie = json.optString("cookie").trim()
                    val fallbackCookie = extractHdneaCookie(resultUrl, setCookies, jsonCookie)

                    for (candidate in candidates.take(2)) {
                        val cookie = extractHdneaCookie(candidate.url, setCookies, jsonCookie)
                            .ifBlank { fallbackCookie }
                        val headers = buildPlaybackHeaders(
                            session = activeSession,
                            channelId = cleanId,
                            srno = srno,
                            effectiveSubscriberId = effectiveSubscriberId,
                            cookieHeader = cookie,
                            minimal = false,
                            includeApiAuth = false
                        )
                        val manifestReq = Request.Builder()
                            .url(candidate.url)
                            .get()
                            .header("User-Agent", JIOTV_PLAYBACK_USER_AGENT)
                        headers.forEach { (k, v) ->
                            if (!k.equals("User-Agent", ignoreCase = true)) manifestReq.header(k, v)
                        }
                        fastCheckClient.newCall(manifestReq.build()).execute().use { cdnResp ->
                            when (cdnResp.code) {
                                in 200..299 -> {
                                    val snippet = readSnippet(cdnResp, maxChars = 1024)
                                    if (snippet.contains("#EXTM3U", ignoreCase = true) ||
                                        snippet.contains("<MPD", ignoreCase = true)
                                    ) {
                                        return JioChannelAvailabilityStatus.Playable
                                    }
                                    sawHardFailureCode = 404
                                }
                                451 -> {
                                    sawGeoBlock = true
                                    sawHardFailureCode = 451
                                }
                                403 -> {
                                    // Retry once with minimal headers before declaring 403
                                    val minReq = Request.Builder()
                                        .url(candidate.url)
                                        .get()
                                        .header("User-Agent", JIOTV_PLAYBACK_USER_AGENT)
                                        .header("Accept", "*/*")
                                        .apply { if (cookie.isNotBlank()) header("Cookie", cookie) }
                                        .build()
                                    fastCheckClient.newCall(minReq).execute().use { minResp ->
                                        if (minResp.code in 200..299) {
                                            val snippet = readSnippet(minResp, maxChars = 1024)
                                            if (snippet.contains("#EXTM3U", ignoreCase = true) ||
                                                snippet.contains("<MPD", ignoreCase = true)
                                            ) {
                                                return JioChannelAvailabilityStatus.Playable
                                            }
                                        }
                                        sawHardFailureCode = minResp.code
                                    }
                                }
                                else -> sawHardFailureCode = cdnResp.code
                            }
                        }
                    }
                }
            } catch (_: Throwable) {
                return JioChannelAvailabilityStatus.TransientError
            }
        }

        if (sawGeoBlock) return JioChannelAvailabilityStatus.GeoBlocked
        return sawHardFailureCode?.let { JioChannelAvailabilityStatus.Unavailable(it) }
            ?: JioChannelAvailabilityStatus.TransientError
    }

    private fun requestPlaybackUrlOnce(session: JioTvSession, channelId: String): JioTvPlaybackResult {
        // Match JioTV / Vistaar / jiotv_go v3 playback resolution order:
        // 1. playback/apis/v1.1/geturl (primary in jiotv_go v3 — returns HLS + DASH/Widevine MPD & bitrates)
        // 2. playback/apis/v1/geturl (classic HLS/DASH endpoint)
        // 3. tv.media.jio.com/apis/v2.2/getchannelurl/getchannelurl (ssotoken + versionCode 331 fallback)
        // 4. Live stream_type & OTT fallbacks for channels without Seek/catch-up
        val attempts = listOf(
            PlaybackApiAttempt("v1.1/Seek", PLAYBACK_URL_V1_1, "Seek", useLegacySsoAuth = false),
            PlaybackApiAttempt("v1/Seek", PLAYBACK_URL_V1, "Seek", useLegacySsoAuth = false),
            PlaybackApiAttempt("v2.2/Seek", PLAYBACK_URL_V2_2, "Seek", useLegacySsoAuth = true),
            PlaybackApiAttempt("v1.1/Live", PLAYBACK_URL_V1_1, "Live", useLegacySsoAuth = false),
            PlaybackApiAttempt("v1/Live", PLAYBACK_URL_V1, "Live", useLegacySsoAuth = false),
            PlaybackApiAttempt("v2.2/Live", PLAYBACK_URL_V2_2, "Live", useLegacySsoAuth = true),
            PlaybackApiAttempt("v1.1/OTT", PLAYBACK_URL_V1_1, "Seek", useLegacySsoAuth = false, isOtt = true)
        )
        var lastError: Throwable? = null
        var lastApiMessage = ""
        var lastFailureStage = ""
        var sawApiAuthError = false
        var sawSuccessfulApiResponse = false
        var highestPriorityHttpFailure: Int? = null
        var bestMasterOnlyResult: JioTvPlaybackResult? = null
        var firstTimeoutFallbackResult: JioTvPlaybackResult? = null
        val traceSteps = mutableListOf<String>()
        val seenProbedUrls = HashSet<String>()
        val srno = currentSrno()
        val effectiveSubscriberId = session.subscriberId.ifBlank { session.crmid }

        fun recordHttpFailure(code: Int?, stage: String) {
            if (code == null) return
            val priority = { c: Int ->
                when (c) {
                    451 -> 4
                    403 -> 3
                    404 -> 2
                    else -> 1
                }
            }
            val current = highestPriorityHttpFailure
            if (current == null || priority(code) > priority(current)) {
                highestPriorityHttpFailure = code
                lastFailureStage = stage
            }
        }

        for (attempt in attempts) {
            try {
                val formBody = FormBody.Builder()
                    .add("stream_type", attempt.streamType)
                    .add("channel_id", channelId)
                    .build()

                val reqBuilder = Request.Builder()
                    .url(attempt.endpoint)
                    .post(formBody)
                    .header("appkey", JIOTV_APP_KEY)
                    .header("crmid", session.crmid)
                    .header("subscriberId", effectiveSubscriberId)
                    .header("userId", session.crmid)
                    .header("uniqueId", session.uniqueId)
                    .header("deviceId", session.deviceId)
                    .header("devicetype", "phone")
                    .header("isott", if (attempt.isOtt) "true" else "false")
                    .header("languageId", "6")
                    .header("os", "android")
                    .header("osVersion", JIOTV_OS_VERSION)
                    .header(
                        "versionCode",
                        if (attempt.useLegacySsoAuth) JIOTV_LEGACY_VERSION_CODE else JIOTV_VERSION_CODE
                    )
                    .header("lbcookie", "1")
                    .header("srno", srno)
                    .header("usergroup", "tvYR7NSNn7rymo3F")
                    .header("channel_id", channelId)
                    .header("channelid", channelId)
                    .header("User-Agent", JIOTV_API_USER_AGENT)

                if (attempt.useLegacySsoAuth) {
                    if (session.ssoToken.isNotBlank()) {
                        reqBuilder.header("ssotoken", session.ssoToken)
                    }
                } else {
                    if (session.authToken.isNotBlank()) {
                        reqBuilder.header("accesstoken", session.authToken)
                    } else if (session.ssoToken.isNotBlank()) {
                        reqBuilder.header("ssotoken", session.ssoToken)
                    }
                }

                httpClient.newCall(reqBuilder.build()).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    val parsedJson = runCatching { JSONObject(body) }.getOrNull()
                    val apiErrMsg = parsedJson?.optString("message").orEmpty().trim()
                        .ifBlank { parsedJson?.optString("errorMessage").orEmpty().trim() }
                    val jsonCode = parsedJson?.optInt("code", response.code) ?: response.code

                    if (response.code == 401 || response.code == 419 || jsonCode == 401 || jsonCode == 419) {
                        sawApiAuthError = true
                        traceSteps += "${attempt.label}:API ${response.code}"
                        if (apiErrMsg.isNotBlank()) lastApiMessage = apiErrMsg
                        throw IOException(apiErrMsg.ifBlank { "JioTV session token expired (HTTP ${response.code})." })
                    }
                    if (response.code == 403 || jsonCode == 403) {
                        if (!attempt.useLegacySsoAuth) {
                            sawApiAuthError = true
                        }
                        traceSteps += "${attempt.label}:API 403"
                        recordHttpFailure(403, "Playback API")
                        if (apiErrMsg.isNotBlank()) lastApiMessage = apiErrMsg
                        throw IOException(apiErrMsg.ifBlank { "JioTV playback API returned HTTP 403" })
                    }
                    if (!response.isSuccessful || parsedJson == null) {
                        traceSteps += "${attempt.label}:API ${response.code}"
                        recordHttpFailure(response.code, "Playback API")
                        if (apiErrMsg.isNotBlank()) lastApiMessage = apiErrMsg
                        throw IOException(apiErrMsg.ifBlank { "JioTV playback API returned HTTP ${response.code}" })
                    }

                    val bitrates = parsedJson.optJSONObject("bitrates")
                    val mpdObj = parsedJson.optJSONObject("mpd")
                    val isDrm = parsedJson.optBoolean("isDRM", false) ||
                        parsedJson.optInt("isDRM", 0) == 1 ||
                        !mpdObj?.optString("key").isNullOrBlank()

                    val resultUrl = parsedJson.optString("result").trim()
                    val drmLicenseUrl = mpdObj?.optString("key").orEmpty().trim()
                        .ifBlank { parsedJson.optString("key").trim() }
                        .ifBlank { parsedJson.optString("licenseUrl").trim() }

                    val candidates = orderPlaybackCandidates(
                        resultUrl = resultUrl,
                        bitrateAuto = bitrates?.optString("auto").orEmpty(),
                        bitrateHigh = bitrates?.optString("high").orEmpty(),
                        bitrateMedium = bitrates?.optString("medium").orEmpty(),
                        mpdUrl = mpdObj?.optString("result").orEmpty(),
                        drmLicenseUrl = drmLicenseUrl,
                        isDrm = isDrm,
                        bitrateLow = bitrates?.optString("low").orEmpty()
                    )

                    if (candidates.isEmpty()) {
                        traceSteps += "${attempt.label}:empty"
                        val msg = apiErrMsg.ifBlank {
                            "JioTV did not return a playable stream URL for this channel."
                        }
                        throw IOException(msg)
                    }

                    sawSuccessfulApiResponse = true
                    val fallbackHlsCandidateUrl = candidates.firstOrNull { !it.isDash }?.url.orEmpty()
                    val responseSetCookies = collectAllResponseSetCookies(response)
                    val jsonCookie = parsedJson.optString("cookie").trim()
                    // Seed fallback cookie from `resultUrl` so bitrates/mpd candidates inherit __hdnea__/hdntl
                    val fallbackCookie = extractHdneaCookie(
                        streamUrl = resultUrl,
                        setCookieHeaders = responseSetCookies,
                        jsonCookie = jsonCookie
                    )

                    for (candidate in candidates) {
                        if (!seenProbedUrls.add(candidate.url)) continue

                        val candidateCookie = extractHdneaCookie(
                            streamUrl = candidate.url,
                            setCookieHeaders = responseSetCookies,
                            jsonCookie = jsonCookie
                        ).ifBlank { fallbackCookie }

                        // Full headers kept in PlaybackResult so StreamPlayerEngine always has full
                        // auth/DRM headers for *.media.jio.com AES-128 & Widevine license requests.
                        val fullDrmAndAuthHeaders = buildPlaybackHeaders(
                            session = session,
                            channelId = channelId,
                            srno = srno,
                            effectiveSubscriberId = effectiveSubscriberId,
                            cookieHeader = candidateCookie,
                            minimal = false,
                            includeApiAuth = true
                        )
                        // Clean JioTV ExoPlayer media-CDN headers (without API-only accesstoken/appname)
                        val mediaCdnHeaders = buildPlaybackHeaders(
                            session = session,
                            channelId = channelId,
                            srno = srno,
                            effectiveSubscriberId = effectiveSubscriberId,
                            cookieHeader = candidateCookie,
                            minimal = false,
                            includeApiAuth = false
                        )

                        // 1. Try clean JioTV media-CDN headers first
                        val mediaProbe = probeManifestCandidate(candidate, mediaCdnHeaders, candidateCookie)
                        if (mediaProbe is ManifestProbeResult.Verified) {
                            val preservedHeaders = LinkedHashMap(fullDrmAndAuthHeaders).apply {
                                if (mediaProbe.cookieHeader.isNotBlank()) {
                                    this["Cookie"] = mediaProbe.cookieHeader
                                }
                            }
                            val resultObj = JioTvPlaybackResult(
                                streamUrl = mediaProbe.finalUrl,
                                cookieHeader = mediaProbe.cookieHeader,
                                userAgent = JIOTV_PLAYBACK_USER_AGENT,
                                headers = preservedHeaders,
                                isDash = candidate.isDash,
                                drmLicenseUrl = candidate.drmLicenseUrl,
                                useMinimalCdnHeaders = false,
                                fallbackHlsUrl = if (candidate.isDash) fallbackHlsCandidateUrl else ""
                            )
                            if (mediaProbe.variantVerified) {
                                return resultObj
                            }
                            if (bestMasterOnlyResult == null) {
                                bestMasterOnlyResult = resultObj
                            }
                        } else {
                            val failed = mediaProbe as ManifestProbeResult.Failed
                            recordHttpFailure(failed.httpCode, failed.stage)
                            if (failed.httpCode == null && firstTimeoutFallbackResult == null) {
                                firstTimeoutFallbackResult = JioTvPlaybackResult(
                                    streamUrl = candidate.url,
                                    cookieHeader = candidateCookie,
                                    userAgent = JIOTV_PLAYBACK_USER_AGENT,
                                    headers = fullDrmAndAuthHeaders,
                                    isDash = candidate.isDash,
                                    drmLicenseUrl = candidate.drmLicenseUrl,
                                    useMinimalCdnHeaders = false,
                                    fallbackHlsUrl = if (candidate.isDash) fallbackHlsCandidateUrl else ""
                                )
                            }
                            // On hard HTTP 451 (India geo-block), retrying the same candidate with
                            // minimal headers cannot bypass IP geo-blocking; move on immediately.
                            if (failed.httpCode == 451) {
                                traceSteps += "${attempt.label}:CDN 451"
                                continue
                            }
                        }

                        // 2. If media-CDN headers failed or didn't verify the child variant, try minimal
                        //    Cookie + User-Agent headers on the media CDN while retaining full Jio
                        //    auth headers for *.media.jio.com AES-128/Widevine key requests.
                        val minimalHeaders = buildPlaybackHeaders(
                            session = session,
                            channelId = channelId,
                            srno = srno,
                            effectiveSubscriberId = effectiveSubscriberId,
                            cookieHeader = candidateCookie,
                            minimal = true,
                            includeApiAuth = false
                        )
                        val minimalProbe = probeManifestCandidate(candidate, minimalHeaders, candidateCookie)
                        if (minimalProbe is ManifestProbeResult.Verified) {
                            val preservedHeaders = LinkedHashMap(fullDrmAndAuthHeaders).apply {
                                if (minimalProbe.cookieHeader.isNotBlank()) {
                                    this["Cookie"] = minimalProbe.cookieHeader
                                }
                            }
                            val resultObj = JioTvPlaybackResult(
                                streamUrl = minimalProbe.finalUrl,
                                cookieHeader = minimalProbe.cookieHeader,
                                userAgent = JIOTV_PLAYBACK_USER_AGENT,
                                headers = preservedHeaders,
                                isDash = candidate.isDash,
                                drmLicenseUrl = candidate.drmLicenseUrl,
                                useMinimalCdnHeaders = true,
                                fallbackHlsUrl = if (candidate.isDash) fallbackHlsCandidateUrl else ""
                            )
                            if (minimalProbe.variantVerified) {
                                return resultObj
                            }
                            if (bestMasterOnlyResult == null) {
                                bestMasterOnlyResult = resultObj
                            }
                        } else {
                            val failed = minimalProbe as ManifestProbeResult.Failed
                            recordHttpFailure(failed.httpCode, failed.stage)
                            if (failed.httpCode != null) {
                                traceSteps += "${attempt.label}:CDN ${failed.httpCode}"
                            }
                        }
                    }
                }
            } catch (e: Throwable) {
                lastError = e
            }
        }

        // If at least one candidate returned a valid HTTP 200 master manifest, hand it to ExoPlayer
        // rather than blocking playback on an inconclusive variant probe.
        bestMasterOnlyResult?.let { return it }

        // If Jio's playback API succeeded and probes only timed out with no HTTP 403/404/451 rejection,
        // hand the top stream directly to ExoPlayer rather than failing on a slow probe socket.
        if (highestPriorityHttpFailure == null && firstTimeoutFallbackResult != null) {
            return firstTimeoutFallbackResult
        }

        // Only trigger an authToken refresh if NO playback API succeeded and we hit a 401/403/419 API error.
        if (sawApiAuthError && !sawSuccessfulApiResponse) {
            throw AuthExpiredException(
                lastApiMessage.ifBlank { "JioTV session token expired or denied (Playback API HTTP 403)." }
            )
        }

        val stageTag = lastFailureStage.takeIf { it.isNotBlank() }?.let { " [$it]" }.orEmpty()
        val detailSuffix = lastApiMessage.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        val traceSummary = traceSteps.distinct().take(4).joinToString(" · ")
        val traceSuffix = if (traceSummary.isNotBlank()) "\nDiagnostics: CH#$channelId · $traceSummary" else ""
        val diagnosticMessage = when (highestPriorityHttpFailure) {
            451 -> "This JioTV channel is geo-restricted to India (HTTP 451$stageTag). Connect from an Indian network (not a US/cloud VPN or remote emulator) to watch JioTV.$traceSuffix"
            403 -> "JioTV denied stream access (HTTP 403$stageTag)$detailSuffix. If you are outside India or on a cloud emulator/VPN, JioTV blocks non-Indian IPs; otherwise tap Sign In Again to refresh your Jio OTP session.$traceSuffix"
            404 -> "This JioTV channel stream is currently offline or unavailable (HTTP 404$stageTag). Try another channel or tap Refresh Guide.$traceSuffix"
            else -> (lastError?.localizedMessage ?: "Unable to resolve JioTV live stream.") + traceSuffix
        }
        throw IOException(diagnosticMessage)
    }
}
