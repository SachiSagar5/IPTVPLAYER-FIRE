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
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultAllocator
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.extractor.ts.TsExtractor
import com.example.data.model.ContentType
import com.example.data.model.MediaItemEntity
import com.example.data.network.AppHttpClient
import com.example.data.stalker.StalkerPortalClient
import java.io.IOException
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

object StreamPlayerEngine {

    private const val LIVE_TARGET_OFFSET_MS = 6_000L
    private const val LIVE_MIN_OFFSET_MS = 2_000L
    private const val LIVE_MAX_OFFSET_MS = 24_000L
    private const val INITIAL_BITRATE_ESTIMATE_BPS = 6_000_000L

    fun bufferConfigFor(contentType: ContentType): StreamBufferConfig = when (contentType) {
        ContentType.LIVE_TV -> StreamBufferConfig(
            minBufferMs = 25_000,
            maxBufferMs = 50_000,
            bufferForPlaybackMs = 1_500,
            bufferForPlaybackAfterRebufferMs = 2_500,
            backBufferMs = 12_000,
            targetBufferBytes = 36 * 1024 * 1024,
            stallWatchdogTimeoutMs = 12_000L
        )

        ContentType.MOVIE,
        ContentType.SERIES -> StreamBufferConfig(
            minBufferMs = 20_000,
            maxBufferMs = 45_000,
            bufferForPlaybackMs = 1_200,
            bufferForPlaybackAfterRebufferMs = 1_500,
            backBufferMs = 15_000,
            targetBufferBytes = 24 * 1024 * 1024,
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
     * `output=m3u8` or `format=hls`) so ExoPlayer skips slow format probing and starts immediately.
     */
    fun inferMimeType(streamUrl: String): String? {
        val lower = streamUrl.trim().lowercase()
        val pathOnly = lower.substringBefore('?').substringBefore('#')
        return when {
            pathOnly.endsWith(".m3u8") ||
                pathOnly.endsWith(".m3u") ||
                lower.contains("output=m3u8") ||
                lower.contains("type=m3u8") ||
                lower.contains("format=hls") -> MimeTypes.APPLICATION_M3U8

            pathOnly.endsWith(".mpd") ||
                lower.contains("format=dash") -> MimeTypes.APPLICATION_MPD

            else -> null
        }
    }

    fun buildMediaItem(item: MediaItemEntity): MediaItem {
        val builder = MediaItem.Builder().setUri(item.streamUrl)
        inferMimeType(item.streamUrl)?.let { builder.setMimeType(it) }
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

    @OptIn(UnstableApi::class)
    fun buildExoPlayer(
        context: Context,
        item: MediaItemEntity,
        retryAttempt: Int,
        startPositionMs: Long
    ): ExoPlayer {
        val bufferConfig = bufferConfigFor(item.contentType)
        val parsedHeaders = StalkerPortalClient.parseHeaders(item.extraHeaders)
        val initialHost = runCatching { Uri.parse(item.streamUrl).host.orEmpty() }.getOrDefault("")

        // Progressive header profiles to defeat IPTV / Stalker / CDN HTTP 403 & stalling issues:
        // Profile 0: Full portal/M3U headers (redirect-safe host scoping for Cookie & Authorization)
        // Profile 1: Lavf player UA (native MAG250 ffmpeg UA) + Referer, without portal Cookie/Auth
        // Profile 2: Clean VLC player UA without custom portal headers
        val resolvedUserAgent = when (retryAttempt) {
            0 -> item.userAgent.ifBlank { "VLC/3.0.18 LibVLC/3.0.18" }
            1 -> "Lavf/58.76.100"
            else -> "VLC/3.0.18 LibVLC/3.0.18"
        }

        val okHttpClient = AppHttpClient.shared.newBuilder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addNetworkInterceptor { chain ->
                val original = chain.request()
                val reqHost = original.url.host
                val builder = original.newBuilder()
                // Prevent leaking portal Cookie/Authorization to third-party CDN hosts on 302 redirects
                if (initialHost.isNotBlank() && !reqHost.equals(initialHost, ignoreCase = true)) {
                    builder.removeHeader("Cookie")
                    builder.removeHeader("Authorization")
                }
                chain.proceed(builder.build())
            }
            .build()

        val requestHeaders = linkedMapOf<String, String>()
        when (retryAttempt) {
            0 -> {
                requestHeaders.putAll(parsedHeaders)
                if (!requestHeaders.containsKey("Accept")) {
                    requestHeaders["Accept"] = "*/*"
                }
            }

            1 -> {
                parsedHeaders["Referer"]?.let { requestHeaders["Referer"] = it }
                requestHeaders["Accept"] = "*/*"
            }

            else -> {
                requestHeaders["Accept"] = "*/*"
            }
        }

        val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient).apply {
            setUserAgent(resolvedUserAgent)
            if (requestHeaders.isNotEmpty()) {
                setDefaultRequestProperties(requestHeaders)
            }
        }

        // IPTV MPEG-TS & VOD Extractor tuning:
        // - FLAG_ALLOW_NON_IDR_KEYFRAMES prevents infinite buffering spinner on live H.264/HEVC TS streams
        // - Keep constant-bitrate seeking as fallback ONLY (never override MP4/MKV seek tables)
        val extractorsFactory = DefaultExtractorsFactory()
            .setTsExtractorFlags(
                DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                    DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS
            )
            .setTsExtractorTimestampSearchBytes(TsExtractor.DEFAULT_TIMESTAMP_SEARCH_BYTES * 2)
            .setConstantBitrateSeekingEnabled(true)

        val errorPolicy = createResilientLoadErrorPolicy()

        val defaultMediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)
            .setLoadErrorHandlingPolicy(errorPolicy)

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
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        // Enable asynchronous MediaCodec queueing + decoder fallback so Fire TV / Android TV boxes
        // never hang inside MediaCodec.flush() when scrubbing or forwarding the progress bar.
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
            .forceEnableMediaCodecAsynchronousQueueing()

        val trackSelector = DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setAllowVideoMixedMimeTypeAdaptiveness(true)
                .setAllowAudioMixedMimeTypeAdaptiveness(true)
                .setExceedRendererCapabilitiesIfNecessary(true)
                .build()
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
                // Use CLOSEST_SYNC for Movies & Series so forward/backward seeks jump directly to the
                // nearest keyframe instead of forcing the decoder to burn through hundreds of inter-frames
                if (item.contentType != ContentType.LIVE_TV) {
                    setSeekParameters(SeekParameters.CLOSEST_SYNC)
                }

                val mediaItem = buildMediaItem(item)
                val mimeType = inferMimeType(item.streamUrl)
                if (mimeType == MimeTypes.APPLICATION_M3U8) {
                    val hlsSource = HlsMediaSource.Factory(dataSourceFactory)
                        .setAllowChunklessPreparation(true)
                        .setLoadErrorHandlingPolicy(errorPolicy)
                        .createMediaSource(mediaItem)
                    setMediaSource(hlsSource)
                } else {
                    setMediaItem(mediaItem)
                }
                if (item.contentType != ContentType.LIVE_TV && startPositionMs > 1000L) {
                    seekTo(startPositionMs)
                }
                playWhenReady = true
                prepare()
            }
    }

    @OptIn(UnstableApi::class)
    private fun createResilientLoadErrorPolicy(): DefaultLoadErrorHandlingPolicy =
        object : DefaultLoadErrorHandlingPolicy(/* minimumLoadableRetryCount = */ 5) {
            override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
                val exception = loadErrorInfo.exception
                if (exception is HttpDataSource.InvalidResponseCodeException) {
                    val code = exception.responseCode
                    // Fail fast on auth/not-found errors so profile switch / Stalker token refresh runs immediately
                    if (code == 401 || code == 403 || code == 404 || code == 410) {
                        return C.TIME_UNSET
                    }
                }
                if (exception is IOException) {
                    return minOf(loadErrorInfo.errorCount * 800L, 3_000L)
                }
                return super.getRetryDelayMsFor(loadErrorInfo)
            }
        }
}
