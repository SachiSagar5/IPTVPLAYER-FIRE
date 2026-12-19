package com.example.ui.components

import android.view.LayoutInflater
import android.view.SurfaceView
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.jiotv.JioTvPlaybackResult
import com.example.data.model.MediaItemEntity
import com.example.player.StreamPlayerEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal const val LIVE_PREVIEW_DWELL_MS = 2_000L

internal sealed interface LiveMiniPreviewState {
    data object Idle : LiveMiniPreviewState
    data class Dwelling(val channelId: Long) : LiveMiniPreviewState
    data class Resolving(val channelId: Long) : LiveMiniPreviewState
    data class Playing(val channelId: Long, val playableItem: MediaItemEntity) : LiveMiniPreviewState
    data class Error(val channelId: Long, val message: String) : LiveMiniPreviewState
}

internal fun canAutoPlayLivePreview(
    channel: MediaItemEntity?,
    isCatalogLoaded: Boolean,
    isLifecycleResumed: Boolean,
    isChannelLocked: Boolean,
    hasActiveModalOrPlayer: Boolean,
    jioTvLoggedIn: Boolean
): Boolean {
    if (channel == null) return false
    if (!isCatalogLoaded || !isLifecycleResumed) return false
    if (isChannelLocked || hasActiveModalOrPlayer) return false
    if (channel.isJioTvChannel && !jioTvLoggedIn) return false
    return true
}

internal fun formatMiniPreviewError(rawMessage: String?): String {
    val lower = rawMessage.orEmpty().lowercase()
    return when {
        lower.contains("451") || lower.contains("geo") || lower.contains("india") ->
            "Preview blocked (India IP needed)"
        lower.contains("401") || lower.contains("403") ->
            "Preview auth denied"
        lower.contains("404") || lower.contains("offline") ->
            "Channel offline"
        else -> "Preview unavailable"
    }
}

@OptIn(UnstableApi::class)
@Composable
internal fun VistaarMiniVideoPlayerSurface(
    item: MediaItemEntity,
    onRefreshStream: suspend (MediaItemEntity) -> Result<MediaItemEntity>,
    onBufferingChanged: (Boolean) -> Unit,
    onFirstFrameRendered: () -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()

    var activeItem by remember(item.id, item.streamUrl, item.extraHeaders) { mutableStateOf(item) }
    var useFallbackHls by remember(item.id, item.streamUrl) { mutableStateOf(false) }
    var retryAttempt by remember(item.id, item.streamUrl) { mutableIntStateOf(0) }
    var hasRefreshedToken by remember(item.id) { mutableStateOf(false) }
    var preferSoftwareVideo by remember(item.id) {
        mutableStateOf(StreamPlayerEngine.isLikelyEmulator())
    }
    var forceTextureSurface by remember(item.id) { mutableStateOf(false) }
    var isBuffering by remember(item.id, item.streamUrl) { mutableStateOf(true) }
    var hasRenderedFirstFrame by remember(item.id, item.streamUrl, retryAttempt, preferSoftwareVideo, useFallbackHls) {
        mutableStateOf(false)
    }

    val fallbackHlsUrl = remember(activeItem.extraHeaders) {
        StreamPlayerEngine.extractFallbackHlsUrl(activeItem)
    }
    val effectiveItem = remember(activeItem, useFallbackHls, fallbackHlsUrl) {
        if (useFallbackHls && fallbackHlsUrl.isNotBlank()) {
            val cleanedHeaders = activeItem.extraHeaders
                .lines()
                .filterNot { line ->
                    line.startsWith("${JioTvPlaybackResult.DRM_LICENSE_HEADER_KEY}:", ignoreCase = true) ||
                        line.startsWith("${JioTvPlaybackResult.FALLBACK_HLS_HEADER_KEY}:", ignoreCase = true)
                }
                .joinToString("\n")
            activeItem.copy(streamUrl = fallbackHlsUrl, extraHeaders = cleanedHeaders)
        } else {
            activeItem
        }
    }

    val hasWidevineL1 = remember { StreamPlayerEngine.isWidevineL1Supported() }
    val useTextureView = remember(effectiveItem.streamUrl, effectiveItem.extraHeaders, forceTextureSurface, hasWidevineL1) {
        forceTextureSurface || StreamPlayerEngine.shouldUseTextureView(
            item = effectiveItem,
            hasWidevineL1 = hasWidevineL1
        )
    }

    val exoPlayer = remember(
        effectiveItem.id,
        effectiveItem.streamUrl,
        effectiveItem.extraHeaders,
        retryAttempt,
        preferSoftwareVideo
    ) {
        StreamPlayerEngine.buildExoPlayer(
            context = context,
            item = effectiveItem,
            retryAttempt = retryAttempt,
            startPositionMs = 0L,
            preferSoftwareVideoDecoder = preferSoftwareVideo
        )
    }

    DisposableEffect(exoPlayer) {
        onBufferingChanged(true)
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                val bufferingNow = playbackState == Player.STATE_BUFFERING
                isBuffering = bufferingNow
                onBufferingChanged(bufferingNow)
            }

            override fun onRenderedFirstFrame() {
                hasRenderedFirstFrame = true
                isBuffering = false
                onBufferingChanged(false)
                onFirstFrameRendered()
            }

            override fun onPlayerError(error: PlaybackException) {
                if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                    isBuffering = true
                    onBufferingChanged(true)
                    exoPlayer.seekToDefaultPosition()
                    exoPlayer.prepare()
                    return
                }

                val httpCode = findMiniPlayerHttpStatusCode(error)
                val isDrmError = error.errorCode in 6000..6999
                val isDynamicStream = effectiveItem.isStalkerDynamicLink || effectiveItem.isJioTvChannel

                if (effectiveItem.isJioTvChannel && !useFallbackHls && fallbackHlsUrl.isNotBlank() &&
                    (isDrmError || httpCode == 403 || httpCode == 404)
                ) {
                    useFallbackHls = true
                    retryAttempt = 0
                    isBuffering = true
                    onBufferingChanged(true)
                    return
                }

                if (isDynamicStream &&
                    !hasRefreshedToken &&
                    (httpCode == 401 || httpCode == 403 || httpCode == 404 || httpCode == 410)
                ) {
                    hasRefreshedToken = true
                    isBuffering = true
                    onBufferingChanged(true)
                    scope.launch {
                        val refreshed = onRefreshStream(item)
                        refreshed.fold(
                            onSuccess = { nextItem ->
                                if (nextItem.streamUrl.isNotBlank()) {
                                    activeItem = nextItem
                                    retryAttempt = 0
                                } else {
                                    onBufferingChanged(false)
                                    onError("Preview unavailable")
                                }
                            },
                            onFailure = { err ->
                                onBufferingChanged(false)
                                onError(formatMiniPreviewError(err.localizedMessage))
                            }
                        )
                    }
                    return
                }

                if (!effectiveItem.isJioTvChannel &&
                    StreamPlayerEngine.shouldAutoRetryError(error, httpCode) &&
                    retryAttempt < 2
                ) {
                    retryAttempt += 1
                    isBuffering = true
                    onBufferingChanged(true)
                    return
                }

                isBuffering = false
                onBufferingChanged(false)
                val label = when (httpCode) {
                    451 -> "Preview blocked (India IP needed)"
                    401, 403 -> "Preview auth denied (HTTP $httpCode)"
                    404 -> "Channel offline (HTTP 404)"
                    else -> "Preview unavailable"
                }
                onError(label)
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            runCatching { exoPlayer.stop() }
            runCatching { exoPlayer.clearVideoSurface() }
            exoPlayer.release()
        }
    }

    // Automatic first-frame recovery if hardware decoder or surface stalls on black frames
    LaunchedEffect(
        exoPlayer,
        isBuffering,
        hasRenderedFirstFrame,
        useFallbackHls,
        useTextureView,
        preferSoftwareVideo
    ) {
        if (isBuffering || hasRenderedFirstFrame) return@LaunchedEffect
        delay(4_500L)
        if (hasRenderedFirstFrame) return@LaunchedEffect
        if (exoPlayer.playbackState != Player.STATE_READY || !exoPlayer.playWhenReady) return@LaunchedEffect

        when {
            effectiveItem.isJioTvChannel && !useFallbackHls && fallbackHlsUrl.isNotBlank() -> {
                useFallbackHls = true
                retryAttempt = 0
            }
            !useTextureView -> forceTextureSurface = true
            !preferSoftwareVideo -> preferSoftwareVideo = true
        }
    }

    key(useTextureView) {
        AndroidView(
            factory = { ctx ->
                val layoutRes = if (useTextureView) {
                    R.layout.streamflix_player_view_texture
                } else {
                    R.layout.streamflix_player_view_surface
                }
                (LayoutInflater.from(ctx).inflate(layoutRes, null, false) as PlayerView).apply {
                    player = exoPlayer
                    useController = false
                    keepScreenOn = true
                    setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    if (!useTextureView) {
                        (videoSurfaceView as? SurfaceView)?.setZOrderMediaOverlay(true)
                    }
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
            },
            onRelease = { view ->
                view.player = null
            },
            modifier = modifier.fillMaxSize()
        )
    }
}

@OptIn(UnstableApi::class)
private fun findMiniPlayerHttpStatusCode(error: Throwable?): Int? {
    var cursor = error
    var depth = 0
    while (cursor != null && depth < 10) {
        if (cursor is HttpDataSource.InvalidResponseCodeException) {
            return cursor.responseCode
        }
        cursor = cursor.cause
        depth++
    }
    return null
}
