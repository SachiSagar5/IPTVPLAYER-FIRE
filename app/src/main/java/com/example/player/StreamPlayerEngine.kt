package com.example.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.drm.DefaultDrmSessionManagerProvider
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultAllocator
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.extractor.ts.TsExtractor
import com.example.data.jiotv.JioTvClient
import com.example.data.jiotv.JioTvPlaybackResult
import com.example.data.model.ContentType
import com.example.data.model.MediaItemEntity
import com.example.data.network.AppHttpClient
import com.example.data.stalker.StalkerPortalClient
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.Protocol
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Tuned Media3 / ExoPlayer buffer profile per content type so Live TV zaps fast with
 * a resilient jitter cushion while Movies & Series buffer deeply yet resume instantly after seeking.
 */
data class StreamBufferConfig(
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val bufferForPlaybackMs: Int,
    val bufferForPlaybackAfterRebufferMs: Int,
    val backBufferMs: Int,
    val targetBufferBytes: Int,
    val stallWatchdogTimeoutMs: Long
)

data class StreamRequestProfile(
    val userAgent: String,
    val headers: Map<String, String>
)

object StreamPlayerEngine {

    private const val LIVE_TARGET_OFFSET_MS = 3_500L
    private const val LIVE_MIN_OFFSET_MS = 1_500L
    private const val LIVE_MAX_OFFSET_MS = 20_000L
    private const val INITIAL_BITRATE_ESTIMATE_BPS = 6_000_000L
    private const val VLC_USER_AGENT = "VLC/3.0.18 LibVLC/3.0.18"

    fun bufferConfigFor(contentType: ContentType): StreamBufferConfig = when (contentType) {
        ContentType.LIVE_TV -> StreamBufferConfig(
            minBufferMs = 10_000,
            maxBufferMs = 25_000,
            bufferForPlaybackMs = 500,
            bufferForPlaybackAfterRebufferMs = 1_500,
            backBufferMs = 3_000,
            targetBufferBytes = 10 * 1024 * 1024,
            stallWatchdogTimeoutMs = 8_000L
        )

        ContentType.MOVIE,
        ContentType.SERIES -> StreamBufferConfig(
            minBufferMs = 8_000,
            maxBufferMs = 20_000,
            bufferForPlaybackMs = 1_000,
            bufferForPlaybackAfterRebufferMs = 1_500,
            backBufferMs = 4_000,
            targetBufferBytes = 12 * 1024 * 1024,
            stallWatchdogTimeoutMs = 15_000L
        )
    }

    /**
     * Clamps a VOD seek target safely away from the exact EOF boundary so hardware decoders
     * don't stall or hang when fast-forwarding near the end of a movie or episode.
     */
    fun clampVodSeekTarget(targetMs: Long, durationMs: Long): Long {
        if (durationMs <= 0L) return targetMs.coerceAtLeast(0L)
        val safeMax = (durationMs - 1_500L).coerceAtLeast(0L)
        return targetMs.coerceIn(0L, safeMax)
    }

    /**
     * Explicitly identifies HLS / DASH streams (including query-parameter IPTV URLs like
     * `output=m3u8`, `extension=m3u8`, or `format=hls`) while leaving MPEG-TS (`extension=ts`,
     * `.ts`, extensionless) as null so they hit our TS-first extractor immediately.
     */
    fun inferMimeType(streamUrl: String): String? {
        val lower = streamUrl.trim().lowercase()
        val pathOnly = lower.substringBefore('?').substringBefore('#')
        return when {
            pathOnly.endsWith(".m3u8") ||
                pathOnly.endsWith(".m3u") ||
                lower.contains("output=m3u8") ||
                lower.contains("output=hls") ||
                lower.contains("type=m3u8") ||
                lower.contains("format=hls") ||
                lower.contains("extension=m3u8") ||
                lower.contains("extension=hls") -> MimeTypes.APPLICATION_M3U8

            pathOnly.endsWith(".mpd") ||
                lower.contains("format=dash") ||
                lower.contains("extension=mpd") -> MimeTypes.APPLICATION_MPD

            else -> null
        }
    }

    /**
     * Builds progressive HTTP header profiles aligned with 4gray/iptvnator and real MAG250 STBs:
     * - For Stalker portals:
     *   - Profile 0: Lavf/58.76.100 (native MAG ffmpeg player UA) + Referer only (no portal Cookie/Auth
     *     leaked to CDN edge servers that reject Bearer/Cookie headers with 403 or slow stalls).
     *   - Profile 1: Full MAG QtEmbedded WebKit UA + full portal Cookie/Authorization/X-User-Agent headers.
     *   - Profile 2: Clean VLC player headers.
     * - For standard M3U streams:
     *   - Profile 0: Stream's declared User-Agent (or VLC) + custom M3U headers.
     *   - Profile 1: Lavf/58.76.100 + Referer.
     *   - Profile 2: Clean VLC player headers.
     */
    fun extractDrmLicenseUrl(item: MediaItemEntity): String {
        val parsed = StalkerPortalClient.parseHeaders(item.extraHeaders)
        return parsed[JioTvPlaybackResult.DRM_LICENSE_HEADER_KEY].orEmpty().trim()
    }

    fun extractFallbackHlsUrl(item: MediaItemEntity): String {
        val parsed = StalkerPortalClient.parseHeaders(item.extraHeaders)
        return parsed[JioTvPlaybackResult.FALLBACK_HLS_HEADER_KEY].orEmpty().trim()
    }

    fun usesMinimalCdnHeaders(item: MediaItemEntity): Boolean {
        val parsed = StalkerPortalClient.parseHeaders(item.extraHeaders)
        return parsed[JioTvPlaybackResult.MINIMAL_CDN_HEADERS_KEY]
            .equals("true", ignoreCase = true)
    }

    /**
     * Detects Android Emulator environments (AVD / Goldfish / Ranchu / Genymotion) where
     * SurfaceView compositing inside Compose and emulated hardware codecs (`c2.goldfish.*`)
     * frequently produce black video frames.
     */
    fun isLikelyEmulator(): Boolean {
        val fingerprint = runCatching { android.os.Build.FINGERPRINT.orEmpty() }.getOrDefault("")
        val model = runCatching { android.os.Build.MODEL.orEmpty() }.getOrDefault("")
        val product = runCatching { android.os.Build.PRODUCT.orEmpty() }.getOrDefault("")
        val hardware = runCatching { android.os.Build.HARDWARE.orEmpty() }.getOrDefault("")
        val manufacturer = runCatching { android.os.Build.MANUFACTURER.orEmpty() }.getOrDefault("")
        return fingerprint.startsWith("generic", ignoreCase = true) ||
            fingerprint.startsWith("unknown", ignoreCase = true) ||
            fingerprint.contains("emulator", ignoreCase = true) ||
            model.contains("google_sdk", ignoreCase = true) ||
            model.contains("Emulator", ignoreCase = true) ||
            model.contains("Android SDK built for", ignoreCase = true) ||
            manufacturer.contains("Genymotion", ignoreCase = true) ||
            hardware.contains("goldfish", ignoreCase = true) ||
            hardware.contains("ranchu", ignoreCase = true) ||
            product.contains("sdk", ignoreCase = true) ||
            product.contains("emulator", ignoreCase = true) ||
            product.contains("simulator", ignoreCase = true)
    }

    fun isWidevineL1Supported(): Boolean = runCatching {
        val drm = android.media.MediaDrm(C.WIDEVINE_UUID)
        try {
            drm.getPropertyString("securityLevel").equals("L1", ignoreCase = true)
        } finally {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                drm.close()
            } else {
                @Suppress("DEPRECATION")
                drm.release()
            }
        }
    }.getOrDefault(false)

    /**
     * Uses TextureView for all HLS/non-DRM streams, Widevine L3 devices, and Android Emulators
     * (preventing Compose SurfaceView z-order and emulator black-screen glitches). Uses
     * SurfaceView only for hardware-protected Widevine L1 DASH playback on real devices.
     */
    fun shouldUseTextureView(
        item: MediaItemEntity,
        isEmulator: Boolean = isLikelyEmulator(),
        hasWidevineL1: Boolean = isWidevineL1Supported()
    ): Boolean {
        val mimeType = inferMimeType(item.streamUrl)
        val hasWidevineDash = mimeType == MimeTypes.APPLICATION_MPD && extractDrmLicenseUrl(item).isNotBlank()
        if (!hasWidevineDash) return true
        if (isEmulator || !hasWidevineL1) return true
        return false
    }

    fun resolveRequestProfile(item: MediaItemEntity, retryAttempt: Int): StreamRequestProfile {
        val parsedHeaders = StalkerPortalClient.parseHeaders(item.extraHeaders)
            .filterKeys {
                !it.equals(JioTvPlaybackResult.DRM_LICENSE_HEADER_KEY, ignoreCase = true) &&
                    !it.equals(JioTvPlaybackResult.MINIMAL_CDN_HEADERS_KEY, ignoreCase = true) &&
                    !it.equals(JioTvPlaybackResult.FALLBACK_HLS_HEADER_KEY, ignoreCase = true)
            }
        val headers = linkedMapOf<String, String>()

        if (item.isJioTvChannel) {
            headers.putAll(parsedHeaders)
            if (!headers.containsKey("Accept")) {
                headers["Accept"] = "*/*"
            }
            val ua = if (retryAttempt == 0) {
                item.userAgent.ifBlank { JioTvClient.JIOTV_PLAYBACK_USER_AGENT }
            } else {
                JioTvClient.JIOTV_PLAYBACK_USER_AGENT
            }
            return StreamRequestProfile(
                userAgent = ua,
                headers = headers
            )
        }

        if (item.isStalkerDynamicLink) {
            return when (retryAttempt) {
                0 -> {
                    parsedHeaders["Referer"]?.let { headers["Referer"] = it }
                    headers["Accept"] = "*/*"
                    StreamRequestProfile(
                        userAgent = StalkerPortalClient.MAG_PLAYER_USER_AGENT,
                        headers = headers
                    )
                }

                1 -> {
                    headers.putAll(parsedHeaders)
                    if (!headers.containsKey("Accept")) {
                        headers["Accept"] = "*/*"
                    }
                    StreamRequestProfile(
                        userAgent = StalkerPortalClient.MAG_USER_AGENT,
                        headers = headers
                    )
                }

                else -> {
                    headers["Accept"] = "*/*"
                    StreamRequestProfile(
                        userAgent = VLC_USER_AGENT,
                        headers = headers
                    )
                }
            }
        }

        return when (retryAttempt) {
            0 -> {
                headers.putAll(parsedHeaders)
                if (!headers.containsKey("Accept")) {
                    headers["Accept"] = "*/*"
                }
                StreamRequestProfile(
                    userAgent = item.userAgent.ifBlank { VLC_USER_AGENT },
                    headers = headers
                )
            }

            1 -> {
                parsedHeaders["Referer"]?.let { headers["Referer"] = it }
                headers["Accept"] = "*/*"
                StreamRequestProfile(
                    userAgent = StalkerPortalClient.MAG_PLAYER_USER_AGENT,
                    headers = headers
                )
            }

            else -> {
                headers["Accept"] = "*/*"
                StreamRequestProfile(
                    userAgent = VLC_USER_AGENT,
                    headers = headers
                )
            }
        }
    }

    fun buildMediaItem(item: MediaItemEntity): MediaItem {
        val builder = MediaItem.Builder().setUri(item.streamUrl)
        val mimeType = inferMimeType(item.streamUrl)
        mimeType?.let { builder.setMimeType(it) }
        val drmLicenseUrl = extractDrmLicenseUrl(item)
        if (drmLicenseUrl.isNotBlank() && mimeType == MimeTypes.APPLICATION_MPD) {
            val requestProfile = resolveRequestProfile(item, retryAttempt = 0)
            val drmHeaders = linkedMapOf<String, String>()
            drmHeaders.putAll(requestProfile.headers)
            drmHeaders["User-Agent"] = requestProfile.userAgent
            builder.setDrmConfiguration(
                MediaItem.DrmConfiguration.Builder(C.WIDEVINE_UUID)
                    .setLicenseUri(drmLicenseUrl)
                    .setLicenseRequestHeaders(drmHeaders)
                    .setMultiSession(true)
                    .build()
            )
        }
        if (item.contentType == ContentType.LIVE_TV) {
            builder.setLiveConfiguration(
                MediaItem.LiveConfiguration.Builder()
                    .setTargetOffsetMs(LIVE_TARGET_OFFSET_MS)
                    .setMinOffsetMs(LIVE_MIN_OFFSET_MS)
                    .setMaxOffsetMs(LIVE_MAX_OFFSET_MS)
                    .setMinPlaybackSpeed(0.97f)
                    .setMaxPlaybackSpeed(1.03f)
                    .build()
            )
        }
        return builder.build()
    }

    fun shouldAutoRetryError(error: PlaybackException, httpCode: Int?): Boolean {
        // Never waste retries on hard legal/geo blocks (451) or permanently missing streams (404)
        if (httpCode == 451 || httpCode == 404) return false
        if (httpCode == 401 || httpCode == 403 || httpCode == 410) return true
        if (httpCode != null && httpCode in 500..599) return true
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            PlaybackException.ERROR_CODE_TIMEOUT,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED -> true
            else -> false
        }
    }

    /**
     * Determines whether ExoPlayer should fail fast without internal retries for a given HTTP status.
     */
    fun isFailFastHttpStatus(code: Int, isLive: Boolean): Boolean =
        code == 401 ||
            code == 403 ||
            code == 404 ||
            code == 410 ||
            code == 451 ||
            (isLive && (code == 400 || code == 502 || code == 503 || code == 504 || code == 511 || code == 520))

    @OptIn(UnstableApi::class)
    fun buildExoPlayer(
        context: Context,
        item: MediaItemEntity,
        retryAttempt: Int,
        startPositionMs: Long,
        preferSoftwareVideoDecoder: Boolean = isLikelyEmulator()
    ): ExoPlayer {
        val isLive = item.contentType == ContentType.LIVE_TV
        val bufferConfig = bufferConfigFor(item.contentType)
        val requestProfile = resolveRequestProfile(item, retryAttempt)
        val initialHost = runCatching { Uri.parse(item.streamUrl).host.orEmpty() }.getOrDefault("")
        val initialHdneaCookie = if (item.isJioTvChannel) {
            requestProfile.headers["Cookie"].orEmpty().ifBlank {
                JioTvClient.extractHdneaCookie(item.streamUrl, emptyList(), "")
            }
        } else {
            ""
        }

        // Lightweight in-memory CookieJar scoped strictly to the playback host / verified Jio CDN edges
        // so Akamai/Jio Set-Cookie headers (__hdnea__, hdntl) from master.m3u8 carry over to child playlists & .ts chunks.
        val scopedCookieStore = ConcurrentHashMap<String, List<Cookie>>()
        val playbackCookieJar = object : CookieJar {
            private fun isTrustedCookieHost(host: String): Boolean {
                val sameHost = initialHost.isNotBlank() && host.equals(initialHost, ignoreCase = true)
                val allowedJio = item.isJioTvChannel && JioTvClient.isAllowedJioCdnHost(host)
                return sameHost || allowedJio
            }

            override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                if (cookies.isEmpty() || !isTrustedCookieHost(url.host)) return
                val key = if (item.isJioTvChannel && JioTvClient.isAllowedJioCdnHost(url.host)) {
                    "__jio_cdn__"
                } else {
                    url.host.lowercase()
                }
                val merged = linkedMapOf<String, Cookie>()
                scopedCookieStore[key].orEmpty().forEach { merged[it.name] = it }
                cookies.forEach { merged[it.name] = it }
                scopedCookieStore[key] = merged.values.toList()
            }

            override fun loadForRequest(url: HttpUrl): List<Cookie> {
                if (!isTrustedCookieHost(url.host)) return emptyList()
                val key = if (item.isJioTvChannel && JioTvClient.isAllowedJioCdnHost(url.host)) {
                    "__jio_cdn__"
                } else {
                    url.host.lowercase()
                }
                val now = System.currentTimeMillis()
                return scopedCookieStore[key].orEmpty().filter { it.expiresAt >= now }
            }
        }

        val useMinimalJioCdnHeaders = item.isJioTvChannel && usesMinimalCdnHeaders(item)
        val dynamicSignedQueryParams = ConcurrentHashMap<String, String>()
        val dynamicRedirectCookie = ConcurrentHashMap<String, String>()
        if (item.isJioTvChannel) {
            dynamicSignedQueryParams.putAll(JioTvClient.extractSignedQueryParams(item.streamUrl))
        }

        val okHttpClient = AppHttpClient.shared.newBuilder()
            // Use HTTP/2 + HTTP/1.1 for JioTV Akamai/Jio HTTPS CDN edges; keep HTTP/1.1 for VOD/Stalker
            // to prevent HTTP/2 RST_STREAM flow-control stalls when canceling Range reads during VOD fast-forward.
            .protocols(
                if (item.isJioTvChannel) {
                    listOf(Protocol.HTTP_2, Protocol.HTTP_1_1)
                } else {
                    listOf(Protocol.HTTP_1_1)
                }
            )
            .cookieJar(playbackCookieJar)
            .connectTimeout(if (isLive) 6L else 12L, TimeUnit.SECONDS)
            .readTimeout(if (isLive) 10L else 15L, TimeUnit.SECONDS)
            .writeTimeout(if (isLive) 8L else 15L, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                val original = chain.request()
                val reqHost = original.url.host
                val reqPath = original.url.encodedPath
                val isMediaCdnRequest = item.isJioTvChannel &&
                    original.method.equals("GET", ignoreCase = true) &&
                    !JioTvClient.isJioKeyOrApiHost(reqHost, reqPath) &&
                    (JioTvClient.isAllowedJioCdnHost(reqHost) ||
                        (initialHost.isNotBlank() && reqHost.equals(initialHost, ignoreCase = true)))

                val requestToRun = if (isMediaCdnRequest && dynamicSignedQueryParams.isNotEmpty()) {
                    val hasFreshJarToken = scopedCookieStore["__jio_cdn__"].orEmpty().any { c ->
                        val lower = c.name.lowercase()
                        lower == "__hdnea__" || lower == "hdntl" || lower == "hdnts"
                    }
                    val rewrittenUrl = JioTvClient.appendSignedQueryParams(
                        targetUrl = original.url.toString(),
                        signedParams = dynamicSignedQueryParams,
                        includeAkamaiTokens = !hasFreshJarToken
                    )
                    if (rewrittenUrl != original.url.toString()) {
                        original.newBuilder().url(rewrittenUrl).build()
                    } else {
                        original
                    }
                } else {
                    original
                }

                val response = chain.proceed(requestToRun)
                if (isMediaCdnRequest) {
                    val finalUrlStr = response.request.url.toString()
                    val harvestedParams = JioTvClient.extractSignedQueryParams(finalUrlStr)
                    if (harvestedParams.isNotEmpty()) {
                        dynamicSignedQueryParams.putAll(harvestedParams)
                    }
                    val redirectedCookie = JioTvClient.extractHdneaCookie(finalUrlStr, emptyList(), "")
                    if (redirectedCookie.isNotBlank()) {
                        val eq = redirectedCookie.indexOf('=')
                        if (eq > 0) {
                            dynamicRedirectCookie[redirectedCookie.substring(0, eq).trim()] =
                                redirectedCookie.substring(eq + 1).trim()
                        }
                    }
                }
                response
            }
            .addNetworkInterceptor { chain ->
                val original = chain.request()
                val reqHost = original.url.host
                val reqPath = original.url.encodedPath
                val builder = original.newBuilder()
                // Prevent leaking portal Cookie/Authorization to third-party CDN hosts on 302 redirects
                // (for JioTV streams, allow signed __hdnea__ cookie across verified Jio/Akamai CDN edges only)
                val sameHost = initialHost.isNotBlank() && reqHost.equals(initialHost, ignoreCase = true)
                val allowedJioEdge = item.isJioTvChannel && JioTvClient.isAllowedJioCdnHost(reqHost)
                val isJioAuthHost = item.isJioTvChannel && JioTvClient.isJioKeyOrApiHost(reqHost, reqPath)
                if (initialHost.isNotBlank() && !sameHost && !allowedJioEdge) {
                    builder.removeHeader("Cookie")
                    builder.removeHeader("Authorization")
                    builder.removeHeader("ssotoken")
                    builder.removeHeader("accesstoken")
                    builder.removeHeader("crmid")
                    builder.removeHeader("uniqueId")
                    builder.removeHeader("subscriberId")
                    builder.removeHeader("userId")
                    builder.removeHeader("deviceId")
                    builder.removeHeader("appkey")
                    builder.removeHeader("appname")
                    builder.removeHeader("x-platform")
                    builder.removeHeader("channelid")
                    builder.removeHeader("channel_id")
                    builder.removeHeader("srno")
                    builder.removeHeader("usergroup")
                } else if (allowedJioEdge) {
                    // Separate media-CDN headers from *.media.jio.com AES-128/Widevine auth headers:
                    // - On key/DRM/API hosts (`isJioAuthHost == true`), keep all full Jio auth headers.
                    // - On media CDN hosts (`isJioAuthHost == false`):
                    //   - Minimal mode strips all extra Jio headers (keeps User-Agent, Cookie, Accept).
                    //   - Standard mode strips API-only headers (`accesstoken`, `appkey`, `appname`,
                    //     `x-platform`, `channel_id`, `isott`, `languageId`, `userId`) while keeping
                    //     JioTV's clean ExoPlayer media-CDN headers (`ssotoken`, `crmid`, `channelid`, etc.).
                    if (!isJioAuthHost) {
                        builder.removeHeader("accesstoken")
                        builder.removeHeader("appkey")
                        builder.removeHeader("appname")
                        builder.removeHeader("x-platform")
                        builder.removeHeader("channel_id")
                        builder.removeHeader("isott")
                        builder.removeHeader("languageId")
                        builder.removeHeader("userId")
                        if (useMinimalJioCdnHeaders) {
                            builder.removeHeader("ssotoken")
                            builder.removeHeader("crmid")
                            builder.removeHeader("uniqueId")
                            builder.removeHeader("subscriberId")
                            builder.removeHeader("deviceId")
                            builder.removeHeader("channelid")
                            builder.removeHeader("srno")
                            builder.removeHeader("usergroup")
                            builder.removeHeader("lbcookie")
                            builder.removeHeader("versionCode")
                            builder.removeHeader("os")
                            builder.removeHeader("osVersion")
                            builder.removeHeader("devicetype")
                        }
                    }

                    val mergedCookies = linkedMapOf<String, String>()
                    // 1. Seed with initial signed __hdnea__ / hdntl cookie from geturl
                    if (initialHdneaCookie.isNotBlank()) {
                        initialHdneaCookie.split(';').forEach { pair ->
                            val eq = pair.indexOf('=')
                            if (eq > 0) {
                                mergedCookies[pair.substring(0, eq).trim()] = pair.substring(eq + 1).trim()
                            }
                        }
                    }
                    // 2. Preserve any request-level Cookie entries
                    original.header("Cookie").orEmpty().split(';').forEach { pair ->
                        val eq = pair.indexOf('=')
                        if (eq > 0) {
                            mergedCookies[pair.substring(0, eq).trim()] = pair.substring(eq + 1).trim()
                        }
                    }
                    // 3. Overlay any signed token cookies harvested from 302 redirect URLs
                    dynamicRedirectCookie.forEach { (k, v) ->
                        if (k.isNotBlank() && v.isNotBlank()) mergedCookies[k] = v
                    }
                    // 4. Overlay fresh cookies issued by Jio/Akamai CDN Set-Cookie responses
                    val now = System.currentTimeMillis()
                    scopedCookieStore["__jio_cdn__"].orEmpty()
                        .filter { it.expiresAt >= now }
                        .forEach { cookie -> mergedCookies[cookie.name] = cookie.value }

                    if (mergedCookies.isNotEmpty()) {
                        val combined = mergedCookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
                        builder.header("Cookie", combined)
                    }
                }
                chain.proceed(builder.build())
            }
            .build()

        val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient).apply {
            setUserAgent(requestProfile.userAgent)
            if (requestProfile.headers.isNotEmpty()) {
                setDefaultRequestProperties(requestProfile.headers)
            }
        }

        // IPTV MPEG-TS & VOD Extractor tuning:
        // - FLAG_ALLOW_NON_IDR_KEYFRAMES prevents infinite buffering spinner on live H.264/HEVC TS streams
        // - Avoid CBR linear-scan seeking and 2x timestamp search overhead on VOD MKV/MP4/TS so seeking
        //   never stalls the HTTP socket or pegs the CPU on Android TV / Fire TV boxes.
        val baseExtractorsFactory = DefaultExtractorsFactory()
            .setTsExtractorFlags(
                DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                    DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS
            )
            .setTsExtractorTimestampSearchBytes(TsExtractor.DEFAULT_TIMESTAMP_SEARCH_BYTES)

        val extractorsFactory: ExtractorsFactory = if (isLive) {
            object : ExtractorsFactory {
                override fun createExtractors(): Array<Extractor> =
                    prioritizeTsExtractor(baseExtractorsFactory.createExtractors())

                override fun createExtractors(
                    uri: Uri,
                    responseHeaders: Map<String, List<String>>
                ): Array<Extractor> =
                    prioritizeTsExtractor(baseExtractorsFactory.createExtractors(uri, responseHeaders))
            }
        } else {
            baseExtractorsFactory
        }

        val errorPolicy = createResilientLoadErrorPolicy(isLive = isLive)

        val defaultMediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)
            .setLoadErrorHandlingPolicy(errorPolicy)

        // Enforce targetBufferBytes as a HARD RAM cap (prioritizeTimeOverSizeThresholds = false)
        // so high-bitrate 1080p/4K MKV movies never allocate 150-225 MB of buffer memory and freeze
        // low-RAM TV boxes or emulators during playback and fast-forward.
        val loadControl = DefaultLoadControl.Builder()
            .setAllocator(DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE))
            .setBufferDurationsMs(
                /* minBufferMs = */ bufferConfig.minBufferMs,
                /* maxBufferMs = */ bufferConfig.maxBufferMs,
                /* bufferForPlaybackMs = */ bufferConfig.bufferForPlaybackMs,
                /* bufferForPlaybackAfterRebufferMs = */ bufferConfig.bufferForPlaybackAfterRebufferMs
            )
            .setTargetBufferBytes(bufferConfig.targetBufferBytes)
            .setBackBuffer(bufferConfig.backBufferMs, /* retainBackBufferFromKeyframe = */ false)
            .setPrioritizeTimeOverSizeThresholds(false)
            .build()

        // Use Media3's vetted per-SoC codec configuration with automatic software fallback.
        // On Android Emulators (or when first-frame recovery requests software video decoding),
        // prioritize Android's reliable software AVC/HEVC decoders over emulated goldfish codecs
        // that frequently render solid black frames.
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
            .apply {
                if (preferSoftwareVideoDecoder) {
                    setMediaCodecSelector(buildSoftwarePreferredVideoSelector())
                }
            }

        val trackSelector = DefaultTrackSelector(context).apply {
            val paramsBuilder = buildUponParameters()
                .setAllowVideoMixedMimeTypeAdaptiveness(true)
                .setAllowAudioMixedMimeTypeAdaptiveness(true)
                // Never force-select a video track that exceeds device/emulator decoder capabilities
                .setExceedRendererCapabilitiesIfNecessary(false)
            if (preferSoftwareVideoDecoder) {
                paramsBuilder.setMaxVideoSize(1280, 720)
            }
            parameters = paramsBuilder.build()
        }

        val bandwidthMeter = DefaultBandwidthMeter.Builder(context)
            .setInitialBitrateEstimate(INITIAL_BITRATE_ESTIMATE_BPS)
            .build()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        return ExoPlayer.Builder(context, renderersFactory)
            .setLoadControl(loadControl)
            .setTrackSelector(trackSelector)
            .setBandwidthMeter(bandwidthMeter)
            .setMediaSourceFactory(defaultMediaSourceFactory)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            // Strict main-thread timeout bounds prevent UI/ANR hangs if a server stalls during seek/release
            .setReleaseTimeoutMs(500L)
            .setDetachSurfaceTimeoutMs(500L)
            .build()
            .apply {
                // Use PREVIOUS_SYNC for Movies & Series so forward/backward seeks jump to the
                // preceding keyframe in ONE HTTP Range request without scanning forward past the target.
                if (!isLive) {
                    setSeekParameters(SeekParameters.PREVIOUS_SYNC)
                }

                val mediaItem = buildMediaItem(item)
                val mimeType = inferMimeType(item.streamUrl)
                val drmProvider = DefaultDrmSessionManagerProvider().apply {
                    setDrmHttpDataSourceFactory(dataSourceFactory)
                }
                when (mimeType) {
                    MimeTypes.APPLICATION_M3U8 -> {
                        // Disable chunkless preparation for JioTV Broadpeak HLS so ExoPlayer always
                        // inspects the first TS segment to bind video + audio decoders accurately.
                        val hlsSource = HlsMediaSource.Factory(dataSourceFactory)
                            .setDrmSessionManagerProvider(drmProvider)
                            .setAllowChunklessPreparation(!item.isJioTvChannel)
                            .setLoadErrorHandlingPolicy(errorPolicy)
                            .createMediaSource(mediaItem)
                        setMediaSource(hlsSource)
                    }

                    MimeTypes.APPLICATION_MPD -> {
                        val dashSource = DashMediaSource.Factory(dataSourceFactory)
                            .setDrmSessionManagerProvider(drmProvider)
                            .setLoadErrorHandlingPolicy(errorPolicy)
                            .createMediaSource(mediaItem)
                        setMediaSource(dashSource)
                    }

                    else -> setMediaItem(mediaItem)
                }
                if (!isLive && startPositionMs > 1000L) {
                    seekTo(startPositionMs)
                }
                playWhenReady = true
                prepare()
            }
    }

    @OptIn(UnstableApi::class)
    private fun buildSoftwarePreferredVideoSelector(): MediaCodecSelector =
        MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
            val defaultCodecs = MediaCodecSelector.DEFAULT.getDecoderInfos(
                mimeType,
                requiresSecureDecoder,
                requiresTunnelingDecoder
            )
            if (!mimeType.startsWith("video/", ignoreCase = true) || requiresSecureDecoder) {
                defaultCodecs
            } else {
                val (software, hardware) = defaultCodecs.partition { codec ->
                    codec.softwareOnly ||
                        codec.name.startsWith("c2.android.", ignoreCase = true) ||
                        codec.name.startsWith("OMX.google.", ignoreCase = true)
                }
                software + hardware
            }
        }

    @OptIn(UnstableApi::class)
    private fun prioritizeTsExtractor(extractors: Array<Extractor>): Array<Extractor> {
        val tsIndex = extractors.indexOfFirst { it is TsExtractor }
        if (tsIndex <= 0) return extractors
        val reordered = extractors.copyOf()
        val ts = reordered[tsIndex]
        System.arraycopy(reordered, 0, reordered, 1, tsIndex)
        reordered[0] = ts
        return reordered
    }

    @OptIn(UnstableApi::class)
    private fun createResilientLoadErrorPolicy(isLive: Boolean): DefaultLoadErrorHandlingPolicy =
        object : DefaultLoadErrorHandlingPolicy(/* minimumLoadableRetryCount = */ if (isLive) 2 else 5) {
            override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
                val exception = loadErrorInfo.exception
                if (exception is HttpDataSource.InvalidResponseCodeException) {
                    // Fail fast on auth/not-found/geo-block(451)/edge-gateway errors
                    if (isFailFastHttpStatus(exception.responseCode, isLive)) {
                        return C.TIME_UNSET
                    }
                }
                if (exception is IOException) {
                    return if (isLive) {
                        minOf(loadErrorInfo.errorCount * 350L, 1_000L)
                    } else {
                        minOf(loadErrorInfo.errorCount * 800L, 3_000L)
                    }
                }
                return super.getRetryDelayMsFor(loadErrorInfo)
            }
        }
}
