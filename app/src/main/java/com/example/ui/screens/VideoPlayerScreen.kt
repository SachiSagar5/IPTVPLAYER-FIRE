package com.example.ui.screens

import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.model.ContentType
import com.example.data.model.MediaItemEntity
import com.example.player.StreamPlayerEngine
import com.example.player.VodSeekController
import com.example.player.VodSeekState
import com.example.ui.components.LiveMiniGuideDrawer
import com.example.ui.components.NetflixSmoothMotion
import com.example.ui.components.StreamFlixIcons
import com.example.ui.components.PlayerAudioSubtitlesOverlay
import com.example.ui.components.PlayerTrackOption
import com.example.ui.components.UpNextAutoPlayLogic
import com.example.ui.components.UpNextEpisodeOverlay
import com.example.ui.components.extractAudioTracks
import com.example.ui.components.extractSubtitleTracks
import com.example.ui.components.isConfirmKey
import com.example.ui.components.netflixTvFocusable
import com.example.ui.components.selectAudioTrack
import com.example.ui.components.selectSubtitleTrack
import com.example.ui.theme.OutfitDisplayFamily
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.LivePulseRed
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText
import com.example.ui.theme.SubtleBorder
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    item: MediaItemEntity,
    onSaveProgress: (Long, Long, Long) -> Unit,
    onOpenExternal: (MediaItemEntity) -> Unit,
    onRefreshStreamLink: (MediaItemEntity, (String) -> Unit) -> Unit,
    onZapLiveChannel: (Int) -> MediaItemEntity?,
    onZapToChannelNumber: (Int) -> MediaItemEntity?,
    onSwitchEpisode: (Int) -> MediaItemEntity?,
    onClose: () -> Unit,
    liveChannels: List<MediaItemEntity> = emptyList(),
    favoriteChannelKeys: Set<String> = emptySet(),
    pinnedCategories: List<String> = emptyList(),
    hiddenCategories: Set<String> = emptySet(),
    previousLiveChannel: MediaItemEntity? = null,
    nextEpisode: MediaItemEntity? = null,
    autoPlayNextEpisode: Boolean = true,
    preferredAudioMode: String = "auto",
    preferredSubtitlesEnabled: Boolean = false,
    isInPipMode: Boolean = false,
    isPipSupported: Boolean = false,
    onSelectLiveChannel: (MediaItemEntity) -> Unit = {},
    onToggleLastChannel: () -> MediaItemEntity? = { null },
    onToggleFavoriteChannel: (MediaItemEntity) -> Unit = {},
    onEnterPipMode: () -> Unit = {}
) {
    val context = LocalContext.current
    val rootFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }

    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var retryAttempt by remember(item.id, item.streamUrl, item.extraHeaders) { mutableIntStateOf(0) }
    var useFallbackHls by remember(item.id, item.streamUrl) { mutableStateOf(false) }
    var hasRefreshedToken by remember(item.id) { mutableStateOf(false) }
    var consecutiveLiveErrorSkips by remember { mutableIntStateOf(0) }
    var showHud by remember { mutableStateOf(true) }
    var hudInteractionTick by remember { mutableIntStateOf(0) }

    // Animated Remote & Netflix-Style Seek Feedback OSDs
    var remoteToastText by remember { mutableStateOf<String?>(null) }
    var remoteToastTick by remember { mutableIntStateOf(0) }
    var seekFeedbackSide by remember { mutableStateOf<Int?>(null) } // -1 left, +1 right
    var accumulatedSeekSec by remember { mutableIntStateOf(0) }
    var seekFeedbackTick by remember { mutableIntStateOf(0) }
    var showQuickSeekScrubBar by remember { mutableStateOf(false) }
    var isScrubberFocused by remember { mutableStateOf(false) }
    var channelDigitBuffer by remember { mutableStateOf("") }
    var showChannelZapBanner by remember { mutableStateOf(item.contentType == ContentType.LIVE_TV) }

    var currentPositionMs by remember(item.id) { mutableLongStateOf(item.lastPositionMs) }
    // Non-Compose mutable refs so background tracking and key throttling never trigger full-screen recompositions
    val lastKnownPositionRef = remember(item.id) { longArrayOf(item.lastPositionMs) }
    var durationMs by remember(item.id) { mutableLongStateOf(item.durationMs) }
    var bufferedPositionMs by remember(item.id) { mutableLongStateOf(0L) }
    var bufferedPercent by remember(item.id) { mutableIntStateOf(0) }
    var bufferingElapsedSec by remember(item.id, item.streamUrl, retryAttempt) { mutableIntStateOf(0) }
    var liveEdgeReconnectDone by remember(item.id, item.streamUrl) { mutableStateOf(false) }
    var isCurrentItemSeekable by remember(item.id, item.streamUrl) { mutableStateOf(true) }
    var seekState by remember(item.id) { mutableStateOf(VodSeekState()) }
    val lastSeekFromSliderRef = remember(item.id) { booleanArrayOf(false) }
    val lastSeekKeyEventRef = remember(item.id) { longArrayOf(0L) }
    var seekEpoch by remember(item.id) { mutableIntStateOf(0) }

    val resizeModes = remember {
        listOf(
            AspectRatioFrameLayout.RESIZE_MODE_FIT to "Fit",
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "Zoom",
            AspectRatioFrameLayout.RESIZE_MODE_FILL to "Stretch"
        )
    }
    var resizeModeIndex by remember { mutableIntStateOf(0) }

    val speeds = remember { listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f) }
    var speedIndex by remember { mutableIntStateOf(1) }

    // Multi-Audio & Subtitle Tracks state
    var audioTracks by remember(item.id, item.streamUrl) { mutableStateOf<List<PlayerTrackOption>>(emptyList()) }
    var subtitleTracks by remember(item.id, item.streamUrl) { mutableStateOf<List<PlayerTrackOption>>(emptyList()) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var appliedInitialTrackPrefs by remember(item.id, item.streamUrl) { mutableStateOf(false) }

    // Live TV Mini-Guide Drawer & Series Auto-Play Up-Next state
    var showMiniGuide by remember { mutableStateOf(false) }
    var playbackEnded by remember(item.id) { mutableStateOf(false) }
    var upNextDismissed by remember(item.id) { mutableStateOf(false) }
    var upNextCountdownSec by remember(item.id) { mutableIntStateOf(UpNextAutoPlayLogic.DEFAULT_COUNTDOWN_SECONDS) }
    var upNextInitialSec by remember(item.id) { mutableIntStateOf(UpNextAutoPlayLogic.DEFAULT_COUNTDOWN_SECONDS) }

    val showToast: (String) -> Unit = { msg ->
        remoteToastText = msg
        remoteToastTick++
    }

    val isEmulatorDevice = remember { StreamPlayerEngine.isLikelyEmulator() }
    val hasWidevineL1 = remember { StreamPlayerEngine.isWidevineL1Supported() }
    var preferSoftwareVideo by remember(item.id) { mutableStateOf(isEmulatorDevice) }
    var forceTextureSurface by remember(item.id) { mutableStateOf(false) }

    val fallbackHlsUrl = remember(item.extraHeaders) {
        StreamPlayerEngine.extractFallbackHlsUrl(item)
    }
    val effectivePlayerItem = remember(item, useFallbackHls, fallbackHlsUrl) {
        if (useFallbackHls && fallbackHlsUrl.isNotBlank()) {
            item.copy(streamUrl = fallbackHlsUrl)
        } else {
            item
        }
    }
    val useTextureView = remember(effectivePlayerItem.streamUrl, effectivePlayerItem.extraHeaders, forceTextureSurface, isEmulatorDevice, hasWidevineL1) {
        forceTextureSurface || StreamPlayerEngine.shouldUseTextureView(
            item = effectivePlayerItem,
            isEmulator = isEmulatorDevice,
            hasWidevineL1 = hasWidevineL1
        )
    }
    var hasRenderedFirstFrame by remember(
        effectivePlayerItem.id,
        effectivePlayerItem.streamUrl,
        effectivePlayerItem.extraHeaders,
        retryAttempt,
        preferSoftwareVideo,
        useTextureView
    ) { mutableStateOf(false) }

    val exoPlayer = remember(
        effectivePlayerItem.id,
        effectivePlayerItem.streamUrl,
        effectivePlayerItem.extraHeaders,
        retryAttempt,
        preferSoftwareVideo
    ) {
        StreamPlayerEngine.buildExoPlayer(
            context = context,
            item = effectivePlayerItem,
            retryAttempt = retryAttempt,
            startPositionMs = lastKnownPositionRef[0],
            preferSoftwareVideoDecoder = preferSoftwareVideo
        )
    }

    val exitAndSave: () -> Unit = {
        val pos = seekState.displayedPositionMs(exoPlayer.currentPosition).coerceAtLeast(0L)
        val dur = exoPlayer.duration.takeIf { it > 0L } ?: durationMs.coerceAtLeast(0L)
        onSaveProgress(item.id, pos, dur)
        onClose()
    }

    BackHandler {
        when {
            showMiniGuide -> {
                showMiniGuide = false
                hudInteractionTick++
            }
            showAudioSheet -> {
                showAudioSheet = false
                hudInteractionTick++
            }
            else -> exitAndSave()
        }
    }

    // Automatically hide all HUD & drawer overlays whenever entering Picture-in-Picture mode
    LaunchedEffect(isInPipMode) {
        if (isInPipMode) {
            showHud = false
            showMiniGuide = false
            showAudioSheet = false
        }
    }

    LaunchedEffect(item.id) {
        if (item.contentType == ContentType.LIVE_TV) {
            showChannelZapBanner = true
            delay(3200L)
            showChannelZapBanner = false
        } else if (item.lastPositionMs > 1000L) {
            showToast("Resuming from ${item.formattedResumeTime()}")
        }
    }

    // Request focus for TV remote capture immediately & snap timeline when HUD opens
    LaunchedEffect(showHud) {
        if (showHud) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            currentPositionMs = seekState.displayedPositionMs(pos)
            bufferedPositionMs = exoPlayer.bufferedPosition.coerceAtLeast(0L)
            bufferedPercent = exoPlayer.bufferedPercentage.coerceIn(0, 100)
            runCatching { playPauseFocusRequester.requestFocus() }
        } else {
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    // Auto-clear remote toast
    LaunchedEffect(remoteToastTick) {
        if (remoteToastText != null) {
            delay(1800L)
            remoteToastText = null
        }
    }

    // Auto-clear seek feedback burst & mini scrub preview bar
    LaunchedEffect(seekFeedbackTick) {
        if (seekFeedbackSide != null) {
            showQuickSeekScrubBar = true
            delay(1100L)
            seekFeedbackSide = null
            accumulatedSeekSec = 0
            delay(650L)
            showQuickSeekScrubBar = false
        }
    }

    // Auto-submit numeric TV channel dial buffer after 1.3s
    LaunchedEffect(channelDigitBuffer) {
        if (channelDigitBuffer.isNotEmpty()) {
            delay(1300L)
            val targetCh = channelDigitBuffer.toIntOrNull()
            channelDigitBuffer = ""
            if (targetCh != null) {
                consecutiveLiveErrorSkips = 0
                val zapped = onZapToChannelNumber(targetCh)
                if (zapped == null) {
                    showToast("Channel #$targetCh not found")
                }
            }
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                // Only update play/pause icon state here — NEVER write to Room DB during seek/buffering
                // transitions, which would invalidate and re-sort the entire catalog mid-seek!
                isPlaying = playing
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (!playWhenReady &&
                    reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST &&
                    item.contentType != ContentType.LIVE_TV &&
                    !seekState.isActiveScrub
                ) {
                    val pos = seekState.displayedPositionMs(exoPlayer.currentPosition).coerceAtLeast(0L)
                    val dur = exoPlayer.duration.takeIf { it > 0L } ?: durationMs.coerceAtLeast(0L)
                    if (pos > 1000L) onSaveProgress(item.id, pos, dur)
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                playbackEnded = playbackState == Player.STATE_ENDED
                if (playbackState == Player.STATE_READY) {
                    errorMessage = null
                    bufferingElapsedSec = 0
                    liveEdgeReconnectDone = false
                    consecutiveLiveErrorSkips = 0
                    val d = exoPlayer.duration
                    if (d > 0L) durationMs = d
                    isCurrentItemSeekable = exoPlayer.isCurrentMediaItemSeekable
                    audioTracks = extractAudioTracks(exoPlayer.currentTracks)
                    subtitleTracks = extractSubtitleTracks(exoPlayer.currentTracks)
                }
            }

            override fun onRenderedFirstFrame() {
                hasRenderedFirstFrame = true
                errorMessage = null
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0 && exoPlayer.isPlaying) {
                    // Track valid decoded video dimensions
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                val parsedAudio = extractAudioTracks(tracks)
                val parsedSubs = extractSubtitleTracks(tracks)
                audioTracks = parsedAudio
                subtitleTracks = parsedSubs
                if (!appliedInitialTrackPrefs && (parsedAudio.isNotEmpty() || parsedSubs.isNotEmpty())) {
                    appliedInitialTrackPrefs = true
                    if (preferredAudioMode != "auto" && parsedAudio.isNotEmpty()) {
                        val match = when (preferredAudioMode) {
                            "original" -> parsedAudio.firstOrNull { it.isSupported }
                            "en" -> parsedAudio.firstOrNull { it.isSupported && it.label.contains("English", ignoreCase = true) }
                            "hi" -> parsedAudio.firstOrNull { it.isSupported && it.label.contains("Hindi", ignoreCase = true) }
                            else -> null
                        }
                        if (match != null && !match.isSelected) {
                            selectAudioTrack(exoPlayer, match)
                        }
                    }
                    if (preferredSubtitlesEnabled && parsedSubs.isNotEmpty()) {
                        val subMatch = parsedSubs.firstOrNull { it.isSupported && it.label.contains("English", ignoreCase = true) }
                            ?: parsedSubs.firstOrNull { it.isSupported }
                        if (subMatch != null && !subMatch.isSelected) {
                            selectSubtitleTrack(exoPlayer, subMatch)
                        }
                    } else if (!preferredSubtitlesEnabled && parsedSubs.any { it.isSelected }) {
                        selectSubtitleTrack(exoPlayer, null)
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                // Seamless recovery when a Live TV HLS playlist falls behind the live window
                if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                    isBuffering = true
                    errorMessage = null
                    bufferingElapsedSec = 0
                    showToast("Re-syncing live broadcast…")
                    exoPlayer.seekToDefaultPosition()
                    exoPlayer.prepare()
                    return
                }

                val httpCode = findHttpStatusCode(error)
                val isDrmError = error.errorCode in 6000..6999
                val isDynamicStream = item.isStalkerDynamicLink || item.isJioTvChannel

                // If a JioTV Widevine DASH stream fails DRM (e.g. license denied or emulator lacks Widevine)
                // and JioTV also returned an HLS fallback URL, switch to HLS automatically!
                if (item.isJioTvChannel && !useFallbackHls && fallbackHlsUrl.isNotBlank() &&
                    (isDrmError || httpCode == 403 || httpCode == 404)
                ) {
                    useFallbackHls = true
                    isBuffering = true
                    errorMessage = null
                    retryAttempt = 0
                    showToast("Switching to JioTV HLS fallback stream…")
                    return
                }

                // Refresh stale dynamic stream URL/token once (Stalker or JioTV) on 401/403/404/410
                if (isDynamicStream &&
                    !hasRefreshedToken &&
                    (httpCode == 401 || httpCode == 403 || httpCode == 404 || httpCode == 410)
                ) {
                    hasRefreshedToken = true
                    isBuffering = true
                    errorMessage = null
                    retryAttempt = 0
                    showToast(
                        if (item.isJioTvChannel) "Refreshing JioTV stream link…"
                        else "Refreshing Stalker portal token…"
                    )
                    onRefreshStreamLink(item) { failMsg ->
                        isBuffering = false
                        errorMessage = failMsg
                    }
                    return
                }

                if (StreamPlayerEngine.shouldAutoRetryError(error, httpCode)) {
                    val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    if (item.contentType != ContentType.LIVE_TV && pos > 1000L) {
                        lastKnownPositionRef[0] = pos
                    }
                    if (!item.isJioTvChannel && retryAttempt < 2) {
                        isBuffering = true
                        errorMessage = null
                        retryAttempt += 1
                        showToast(
                            if (retryAttempt == 1) {
                                if (item.isStalkerDynamicLink) "Trying full MAG portal headers…"
                                else "Switching to MAG player profile…"
                            } else {
                                "Trying clean VLC player profile…"
                            }
                        )
                        return
                    }
                    if (isDynamicStream && !hasRefreshedToken) {
                        hasRefreshedToken = true
                        isBuffering = true
                        errorMessage = null
                        retryAttempt = 0
                        showToast(
                            if (item.isJioTvChannel) "Refreshing JioTV stream link…"
                            else "Refreshing Stalker portal token…"
                        )
                        onRefreshStreamLink(item) { failMsg ->
                            isBuffering = false
                            errorMessage = failMsg
                        }
                        return
                    }
                }

                // Never cascade auto-skip across channels on hard geo-block (451), not-found (404),
                // or auth errors (401/403) — let the user see the reason and pick another channel or Retry.
                val isHardHttpRejection = httpCode == 451 || httpCode == 404 || httpCode == 403 || httpCode == 401
                if (item.contentType == ContentType.LIVE_TV && !isHardHttpRejection && consecutiveLiveErrorSkips < 1) {
                    val nextChannel = onZapLiveChannel(+1)
                    if (nextChannel != null && nextChannel.id != item.id) {
                        consecutiveLiveErrorSkips += 1
                        errorMessage = null
                        isBuffering = true
                        showChannelZapBanner = true
                        showToast("Channel unavailable · Switching to ${nextChannel.title}")
                        return
                    }
                }

                isBuffering = false
                errorMessage = when (httpCode) {
                    451 -> if (item.isJioTvChannel) {
                        "This JioTV channel is geo-restricted or unavailable in your current network region (HTTP 451). JioTV requires an Indian network connection."
                    } else {
                        "This stream is unavailable in your current region due to broadcaster or legal restrictions (HTTP 451). Try another channel or External Player."
                    }
                    403 -> "Stream server denied access (HTTP 403). Your session may be active on another device or blocked—tap Retry or try External Player."
                    401 -> "Stream authorization expired (HTTP 401). Tap Retry to refresh your session."
                    404 -> "Stream link not found (HTTP 404). This channel or VOD item may be offline or temporarily unavailable."
                    else -> error.localizedMessage ?: "Unable to play this stream in built-in player."
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            val pos = seekState.displayedPositionMs(exoPlayer.currentPosition).coerceAtLeast(0L)
            val dur = exoPlayer.duration.takeIf { it > 0L } ?: durationMs.coerceAtLeast(0L)
            if (item.contentType != ContentType.LIVE_TV && pos > 1000L) {
                lastKnownPositionRef[0] = pos
            }
            onSaveProgress(item.id, pos, dur)
            exoPlayer.removeListener(listener)
            runCatching { exoPlayer.stop() }
            runCatching { exoPlayer.clearVideoSurface() }
            exoPlayer.release()
        }
    }

    // First-Frame Black-Screen Watchdog: if ExoPlayer reaches STATE_READY without rendering
    // a single video frame (e.g. emulator hardware codec or Widevine surface glitch), automatically
    // step through HLS fallback -> TextureView -> software decoder -> fresh JioTV stream link.
    LaunchedEffect(
        exoPlayer,
        isBuffering,
        hasRenderedFirstFrame,
        errorMessage,
        useFallbackHls,
        useTextureView,
        preferSoftwareVideo
    ) {
        if (isBuffering || hasRenderedFirstFrame || errorMessage != null) return@LaunchedEffect
        delay(4_500L)
        if (hasRenderedFirstFrame || errorMessage != null) return@LaunchedEffect
        if (exoPlayer.playbackState != Player.STATE_READY || !exoPlayer.playWhenReady) return@LaunchedEffect

        when {
            item.isJioTvChannel && !useFallbackHls && fallbackHlsUrl.isNotBlank() -> {
                useFallbackHls = true
                isBuffering = true
                retryAttempt = 0
                showToast("No video frames · Switching to JioTV HLS stream…")
            }

            !useTextureView -> {
                forceTextureSurface = true
                showToast("Switching to compatible video surface…")
            }

            !preferSoftwareVideo -> {
                preferSoftwareVideo = true
                isBuffering = true
                showToast("Switching to software video decoder…")
            }

            item.isJioTvChannel && !hasRefreshedToken -> {
                hasRefreshedToken = true
                isBuffering = true
                retryAttempt = 0
                showToast("No video signal · Refreshing JioTV link…")
                onRefreshStreamLink(item) { failMsg ->
                    isBuffering = false
                    errorMessage = failMsg
                }
            }

            else -> {
                errorMessage = "Video decoder produced no frames for this stream. Tap Retry or try External Player."
            }
        }
    }

    // Anti-Stall Buffering Watchdog: prevents streams from sitting on an infinite loading spinner
    // Paused during active scrubbing and exits cleanly on STATE_READY (even if paused while seeking).
    LaunchedEffect(exoPlayer, isBuffering, errorMessage, seekState.isActiveScrub, seekEpoch) {
        if (!isBuffering || errorMessage != null || seekState.isActiveScrub) {
            bufferingElapsedSec = 0
            return@LaunchedEffect
        }
        val bufferConfig = StreamPlayerEngine.bufferConfigFor(item.contentType)
        val timeoutSec = (bufferConfig.stallWatchdogTimeoutMs / 1000L).toInt().coerceAtLeast(8)
        var lastObservedPos = exoPlayer.currentPosition.coerceAtLeast(0L)
        var stalledSec = 0
        while (isBuffering && errorMessage == null && !seekState.isActiveScrub) {
            delay(1000L)
            val nowPos = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (exoPlayer.playbackState == Player.STATE_READY) {
                isBuffering = false
                bufferingElapsedSec = 0
                return@LaunchedEffect
            }
            if (kotlin.math.abs(nowPos - lastObservedPos) > 500L) {
                lastObservedPos = nowPos
                stalledSec = 0
                bufferingElapsedSec = 0
            } else {
                stalledSec += 1
                bufferingElapsedSec = stalledSec
            }

            if (stalledSec >= timeoutSec) {
                if (item.contentType != ContentType.LIVE_TV && nowPos > 1000L) {
                    lastKnownPositionRef[0] = nowPos
                }
                when {
                    !item.isJioTvChannel && retryAttempt < 2 -> {
                        retryAttempt += 1
                        showToast(
                            if (retryAttempt == 1) {
                                if (item.isStalkerDynamicLink) "Buffering stalled · Trying full MAG portal headers…"
                                else "Buffering stalled · Switching to MAG profile…"
                            } else {
                                "Buffering stalled · Trying clean VLC player profile…"
                            }
                        )
                        return@LaunchedEffect
                    }

                    (item.isStalkerDynamicLink || item.isJioTvChannel) && !hasRefreshedToken -> {
                        hasRefreshedToken = true
                        retryAttempt = 0
                        showToast(
                            if (item.isJioTvChannel) "Buffering stalled · Refreshing JioTV link…"
                            else "Buffering stalled · Refreshing portal link…"
                        )
                        onRefreshStreamLink(item) { failMsg ->
                            isBuffering = false
                            errorMessage = failMsg
                        }
                        return@LaunchedEffect
                    }

                    item.contentType == ContentType.LIVE_TV && !liveEdgeReconnectDone -> {
                        liveEdgeReconnectDone = true
                        stalledSec = 0
                        bufferingElapsedSec = 0
                        showToast("Re-syncing live stream…")
                        exoPlayer.seekToDefaultPosition()
                        exoPlayer.prepare()
                    }

                    else -> {
                        isBuffering = false
                        errorMessage = "Stream timed out while buffering. Server may be slow or offline—tap Retry or try External Player."
                        return@LaunchedEffect
                    }
                }
            }
        }
    }

    // Periodic progress, buffer health polling & gentle 30-second autosave.
    // Skips Compose UI state writes completely when HUD/scrubber/buffering are hidden so
    // full-screen movie playback has ZERO background recompositions per second.
    LaunchedEffect(exoPlayer) {
        var elapsedMs = 0L
        while (true) {
            val nowMs = android.os.SystemClock.uptimeMillis()
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val d = exoPlayer.duration
            if (d > 0L && d != durationMs) durationMs = d

            val reconciled = VodSeekController.onPlayerPositionPolled(
                state = seekState,
                exoPositionMs = pos,
                isExoReady = exoPlayer.playbackState == Player.STATE_READY,
                durationMs = durationMs,
                nowMs = nowMs
            )
            if (reconciled != seekState) {
                seekState = reconciled
            }

            if (!reconciled.isActiveScrub && reconciled.inFlightSeekTargetMs == null && item.contentType != ContentType.LIVE_TV && pos > 1000L) {
                lastKnownPositionRef[0] = pos
            }

            val nearSeriesEpisodeEnd = item.contentType == ContentType.SERIES &&
                nextEpisode != null &&
                autoPlayNextEpisode &&
                !upNextDismissed &&
                durationMs >= UpNextAutoPlayLogic.MIN_EPISODE_DURATION_MS &&
                (durationMs - pos) in 1L..(UpNextAutoPlayLogic.TRIGGER_WINDOW_MS + 2_000L)

            val needsTimelineUi = showHud ||
                showQuickSeekScrubBar ||
                isBuffering ||
                reconciled.isActiveScrub ||
                reconciled.inFlightSeekTargetMs != null ||
                nearSeriesEpisodeEnd

            if (needsTimelineUi) {
                val displayPos = reconciled.displayedPositionMs(pos)
                if (currentPositionMs != displayPos) currentPositionMs = displayPos
                val bufPos = exoPlayer.bufferedPosition.coerceAtLeast(0L)
                if (bufferedPositionMs != bufPos) bufferedPositionMs = bufPos
                val bufPct = exoPlayer.bufferedPercentage.coerceIn(0, 100)
                if (bufferedPercent != bufPct) bufferedPercent = bufPct
            }

            val pollIntervalMs = if (needsTimelineUi) 500L else 1_000L
            elapsedMs += pollIntervalMs
            if (elapsedMs >= 30_000L) {
                elapsedMs = 0L
                if (exoPlayer.isPlaying &&
                    !isBuffering &&
                    !reconciled.isActiveScrub &&
                    reconciled.inFlightSeekTargetMs == null &&
                    item.contentType != ContentType.LIVE_TV &&
                    pos > 1000L
                ) {
                    onSaveProgress(item.id, pos, durationMs)
                }
            }
            delay(pollIntervalMs)
        }
    }

    // Debounced single-commit VOD seek executor: collapses rapid slider taps, drags, & held remote presses into ONE clean ExoPlayer seek
    LaunchedEffect(exoPlayer, seekState.pendingVersion) {
        val target = seekState.pendingTargetMs ?: return@LaunchedEffect
        val exoPos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val exoBuf = exoPlayer.bufferedPosition.coerceAtLeast(exoPos)
        val debounceMs = VodSeekController.computeCommitDebounceMs(
            targetMs = target,
            exoPositionMs = exoPos,
            exoBufferedPositionMs = exoBuf,
            fromSliderRelease = lastSeekFromSliderRef[0]
        )
        delay(debounceMs)

        // Re-check latest state after debounce in case user resumed dragging mid-delay
        val latestTarget = seekState.pendingTargetMs
        if (seekState.isDragging || latestTarget == null) {
            return@LaunchedEffect
        }

        val dur = exoPlayer.duration.takeIf { it > 0L } ?: durationMs
        val clamped = StreamPlayerEngine.clampVodSeekTarget(latestTarget, dur)
        val nowMs = android.os.SystemClock.uptimeMillis()

        if (!isCurrentItemSeekable && dur <= 0L) {
            seekState = seekState.copy(pendingTargetMs = null, isDragging = false)
            showToast("Seeking not supported by this stream")
            return@LaunchedEffect
        }

        seekState = VodSeekController.onSeekDispatched(
            state = seekState,
            dispatchedTargetMs = clamped,
            nowMs = nowMs
        )
        currentPositionMs = clamped
        if (clamped > 1000L) {
            lastKnownPositionRef[0] = clamped
        }
        exoPlayer.seekTo(clamped)
        seekEpoch++
    }

    // Auto-hide HUD after 4.5s (paused while Audio sheet / Mini-Guide is open or user is scrubbing/focused on progress bar)
    LaunchedEffect(showHud, hudInteractionTick, isPlaying, showAudioSheet, showMiniGuide, seekState.isActiveScrub, isScrubberFocused) {
        if (!showHud && seekState.isDragging) {
            seekState = VodSeekController.onHudHidden(seekState, durationMs)
        } else if (showHud && isPlaying && errorMessage == null && !showAudioSheet && !showMiniGuide && !seekState.isActiveScrub && !isScrubberFocused) {
            delay(4500L)
            showHud = false
        }
    }

    val isLive = item.contentType == ContentType.LIVE_TV || exoPlayer.isCurrentMediaItemLive
    val isCurrentFavorite = isLive && item.favoriteChannelKey() in favoriteChannelKeys

    val showUpNext = nextEpisode != null &&
        errorMessage == null &&
        !isInPipMode &&
        !showAudioSheet &&
        UpNextAutoPlayLogic.shouldShowUpNext(
            isLive = isLive,
            isSeries = item.contentType == ContentType.SERIES,
            hasNextEpisode = true,
            autoPlayEnabled = autoPlayNextEpisode,
            isDismissed = upNextDismissed,
            positionMs = currentPositionMs,
            durationMs = durationMs,
            playbackEnded = playbackEnded
        )

    LaunchedEffect(showUpNext, item.id, nextEpisode?.id) {
        if (!showUpNext || nextEpisode == null) return@LaunchedEffect
        val initial = UpNextAutoPlayLogic.computeInitialCountdownSec(
            positionMs = currentPositionMs,
            durationMs = durationMs,
            playbackEnded = playbackEnded
        )
        upNextInitialSec = initial
        upNextCountdownSec = initial
        while (upNextCountdownSec > 0) {
            delay(1000L)
            upNextCountdownSec -= 1
        }
        onSaveProgress(item.id, durationMs.coerceAtLeast(currentPositionMs), durationMs)
        onSwitchEpisode(+1)
    }

    // Netflix-style debounced progressive seek: updates preview instantly at 60fps and commits ONE seek after user pauses
    val performVodSeek: (Long) -> Unit = { deltaMs ->
        if (!isLive) {
            val side = if (deltaMs < 0L) -1 else +1
            val stepSec = (kotlin.math.abs(deltaMs) / 1000L).toInt()
            accumulatedSeekSec = if (seekFeedbackSide == side) accumulatedSeekSec + stepSec else stepSec
            seekFeedbackSide = side
            seekFeedbackTick++

            val maxDur = exoPlayer.duration.takeIf { it > 0L } ?: durationMs
            lastSeekFromSliderRef[0] = false
            val next = VodSeekController.onRelativeSeekStep(
                state = seekState,
                deltaMs = deltaMs,
                currentExoPositionMs = exoPlayer.currentPosition,
                durationMs = maxDur
            )
            seekState = next
            currentPositionMs = next.displayedPositionMs(exoPlayer.currentPosition)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                    val code = keyEvent.nativeKeyEvent.keyCode
                    // Let the Live Mini-Guide Drawer handle D-pad navigation cleanly when open
                    if (showMiniGuide) {
                        if (code == KeyEvent.KEYCODE_GUIDE || code == KeyEvent.KEYCODE_MENU) {
                            showMiniGuide = false
                            true
                        } else {
                            false
                        }
                    } else if (showAudioSheet) {
                        if (code == KeyEvent.KEYCODE_MEDIA_AUDIO_TRACK || code == KeyEvent.KEYCODE_CAPTIONS) {
                            showAudioSheet = false
                            true
                        } else {
                            false
                        }
                    } else when {
                        // Hardware TV Remote Last Channel toggle
                        isLive && code == KeyEvent.KEYCODE_LAST_CHANNEL -> {
                            val swapped = onToggleLastChannel()
                            if (swapped != null) {
                                consecutiveLiveErrorSkips = 0
                                showChannelZapBanner = true
                                showToast("Last Channel: ${swapped.title}")
                            } else {
                                showToast("No previous channel yet")
                            }
                            true
                        }
                        // Hardware TV Remote Audio Track / Captions button
                        code == KeyEvent.KEYCODE_MEDIA_AUDIO_TRACK || code == KeyEvent.KEYCODE_CAPTIONS -> {
                            showHud = true
                            showAudioSheet = true
                            hudInteractionTick++
                            true
                        }

                        // Direct TV Numeric Channel Dial (0-9)
                        isLive && code in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> {
                            val digit = (code - KeyEvent.KEYCODE_0).toString()
                            channelDigitBuffer = (channelDigitBuffer + digit).take(4)
                            true
                        }

                        // Channel Up / Next Channel (Live TV) or HUD reveal
                        code == KeyEvent.KEYCODE_CHANNEL_UP ||
                            (code == KeyEvent.KEYCODE_DPAD_UP && !showHud && isLive) -> {
                            consecutiveLiveErrorSkips = 0
                            val next = onZapLiveChannel(+1)
                            if (next != null) showChannelZapBanner = true
                            true
                        }

                        // Channel Down / Previous Channel (Live TV)
                        code == KeyEvent.KEYCODE_CHANNEL_DOWN ||
                            (code == KeyEvent.KEYCODE_DPAD_DOWN && !showHud && isLive) -> {
                            consecutiveLiveErrorSkips = 0
                            val prev = onZapLiveChannel(-1)
                            if (prev != null) showChannelZapBanner = true
                            true
                        }

                        // Play / Pause / Dedicated Media keys
                        code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || code == KeyEvent.KEYCODE_SPACE -> {
                            if (exoPlayer.isPlaying) {
                                exoPlayer.pause()
                                showToast("Paused")
                            } else {
                                exoPlayer.play()
                                showToast("Playing")
                            }
                            showHud = true
                            hudInteractionTick++
                            true
                        }

                        code == KeyEvent.KEYCODE_MEDIA_PLAY -> {
                            exoPlayer.play()
                            showToast("Playing")
                            showHud = true
                            hudInteractionTick++
                            true
                        }

                        code == KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                            exoPlayer.pause()
                            showToast("Paused")
                            showHud = true
                            hudInteractionTick++
                            true
                        }

                        code == KeyEvent.KEYCODE_MEDIA_STOP -> {
                            exitAndSave()
                            true
                        }

                        // Rewind 10s (VOD) or open Live TV Mini-Guide Drawer (DPAD_LEFT when HUD hidden on Live TV)
                        code == KeyEvent.KEYCODE_MEDIA_REWIND ||
                            (code == KeyEvent.KEYCODE_DPAD_LEFT && (!showHud || isScrubberFocused)) -> {
                            if (!isLive) {
                                val repeat = keyEvent.nativeKeyEvent.repeatCount
                                val nowMs = android.os.SystemClock.uptimeMillis()
                                if (repeat == 0 || nowMs - lastSeekKeyEventRef[0] >= 120L) {
                                    lastSeekKeyEventRef[0] = nowMs
                                    val stepMs = when {
                                        repeat >= 12 -> 30_000L
                                        repeat >= 5 -> 15_000L
                                        else -> 10_000L
                                    }
                                    performVodSeek(-stepMs)
                                }
                            } else if (code == KeyEvent.KEYCODE_DPAD_LEFT && !showHud && liveChannels.isNotEmpty()) {
                                showMiniGuide = true
                            } else {
                                showHud = true
                                hudInteractionTick++
                            }
                            true
                        }

                        // Fast Forward 10s (debounced & hold-throttled Netflix-style seek on VOD)
                        code == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD ||
                            (code == KeyEvent.KEYCODE_DPAD_RIGHT && (!showHud || isScrubberFocused)) -> {
                            if (!isLive) {
                                val repeat = keyEvent.nativeKeyEvent.repeatCount
                                val nowMs = android.os.SystemClock.uptimeMillis()
                                if (repeat == 0 || nowMs - lastSeekKeyEventRef[0] >= 120L) {
                                    lastSeekKeyEventRef[0] = nowMs
                                    val stepMs = when {
                                        repeat >= 12 -> 30_000L
                                        repeat >= 5 -> 15_000L
                                        else -> 10_000L
                                    }
                                    performVodSeek(+stepMs)
                                }
                            } else {
                                showHud = true
                                hudInteractionTick++
                            }
                            true
                        }

                        // Next / Previous Episode or Channel
                        code == KeyEvent.KEYCODE_MEDIA_NEXT -> {
                            if (isLive) {
                                consecutiveLiveErrorSkips = 0
                                onZapLiveChannel(+1)
                            } else {
                                val nextEp = onSwitchEpisode(+1)
                                showToast(if (nextEp != null) "Next: ${nextEp.title}" else "Last episode")
                            }
                            true
                        }

                        code == KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                            if (isLive) {
                                consecutiveLiveErrorSkips = 0
                                onZapLiveChannel(-1)
                            } else {
                                val prevEp = onSwitchEpisode(-1)
                                showToast(if (prevEp != null) "Previous: ${prevEp.title}" else "First episode")
                            }
                            true
                        }

                        // Guide / Menu on Live TV opens Mini-Guide Drawer; Info toggles HUD
                        code == KeyEvent.KEYCODE_GUIDE || code == KeyEvent.KEYCODE_MENU -> {
                            if (isLive && liveChannels.isNotEmpty()) {
                                showHud = false
                                showMiniGuide = !showMiniGuide
                            } else {
                                showHud = !showHud
                                hudInteractionTick++
                            }
                            true
                        }

                        code == KeyEvent.KEYCODE_INFO -> {
                            showHud = !showHud
                            hudInteractionTick++
                            true
                        }

                        // Captions / Bookmark -> Cycle Aspect Ratio
                        code == KeyEvent.KEYCODE_CAPTIONS ||
                            code == KeyEvent.KEYCODE_BOOKMARK -> {
                            resizeModeIndex = (resizeModeIndex + 1) % resizeModes.size
                            showToast("Aspect Ratio: ${resizeModes[resizeModeIndex].second}")
                            true
                        }

                        // D-Pad Center / Enter when HUD is hidden -> reveal HUD smoothly (or submit channel digits)
                        keyEvent.nativeKeyEvent.isConfirmKey() -> {
                            if (channelDigitBuffer.isNotEmpty()) {
                                val ch = channelDigitBuffer.toIntOrNull()
                                channelDigitBuffer = ""
                                consecutiveLiveErrorSkips = 0
                                if (ch != null && onZapToChannelNumber(ch) == null) {
                                    showToast("Channel #$ch not found")
                                }
                                true
                            } else if (!showHud) {
                                showHud = true
                                hudInteractionTick++
                                true
                            } else {
                                hudInteractionTick++
                                false
                            }
                        }

                        // Keep HUD alive while navigating controls
                        code == KeyEvent.KEYCODE_DPAD_UP ||
                            code == KeyEvent.KEYCODE_DPAD_DOWN ||
                            code == KeyEvent.KEYCODE_DPAD_LEFT ||
                            code == KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            hudInteractionTick++
                            false
                        }

                        else -> false
                    }
                } else {
                    false
                }
            }
            .pointerInput(isLive, item.id) {
                detectTapGestures(
                    onTap = {
                        showHud = !showHud
                        hudInteractionTick++
                    },
                    onDoubleTap = { offset ->
                        if (!isLive) {
                            if (offset.x < size.width / 2f) {
                                performVodSeek(-10_000L)
                            } else {
                                performVodSeek(+10_000L)
                            }
                        } else {
                            showHud = !showHud
                            hudInteractionTick++
                        }
                    }
                )
            }
            .testTag("video_player_root")
    ) {
        // Isolated ExoPlayer Video Surface (TextureView for Compose/HLS/emulator reliability;
        // SurfaceView with media-overlay z-order only for hardware Widevine L1 streams)
        VideoPlayerSurface(
            player = exoPlayer,
            resizeMode = resizeModes[resizeModeIndex].first,
            useTextureView = useTextureView
        )

        // Buffering & First-Frame Initialization Indicator (never leaves an unexplained silent black screen)
        if ((isBuffering || !hasRenderedFirstFrame) && errorMessage == null && !isInPipMode) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    color = NetflixCrimson,
                    strokeWidth = 3.5.dp,
                    modifier = Modifier.size(52.dp)
                )
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ObsidianBlack.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, SubtleBorder)
                ) {
                    val bufferAheadSec = ((bufferedPositionMs - currentPositionMs) / 1000L).coerceAtLeast(0L)
                    val label = when {
                        !isBuffering && !hasRenderedFirstFrame -> "Initializing video…"
                        bufferingElapsedSec >= 5 -> "Slow server · Auto-recovering…"
                        !isLive && bufferedPercent in 1..99 -> "Buffering… $bufferedPercent%"
                        bufferAheadSec > 0L -> "Buffering stream (${bufferAheadSec}s cached)…"
                        retryAttempt > 0 -> "Reconnecting stream…"
                        else -> "Connecting to stream…"
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = PureWhite,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Animated Netflix-Style Left / Right Double-Tap & Remote Seek Burst (-10s/-20s/+10s/+20s)
        AnimatedVisibility(
            visible = seekFeedbackSide == -1,
            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.78f),
            exit = fadeOut(tween(240)) + scaleOut(targetScale = 1.12f),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 52.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = ObsidianBlack.copy(alpha = 0.80f),
                border = BorderStroke(1.5.dp, PureWhite.copy(alpha = 0.65f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = StreamFlixIcons.Replay10,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "-${accumulatedSeekSec.coerceAtLeast(10)}s",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = seekFeedbackSide == +1,
            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.78f),
            exit = fadeOut(tween(240)) + scaleOut(targetScale = 1.12f),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 52.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = ObsidianBlack.copy(alpha = 0.80f),
                border = BorderStroke(1.5.dp, PureWhite.copy(alpha = 0.65f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = StreamFlixIcons.Forward10,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "+${accumulatedSeekSec.coerceAtLeast(10)}s",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite
                    )
                }
            }
        }

        // Netflix Mini Seek Scrub Bar (appears briefly at bottom when seeking while full HUD is hidden)
        AnimatedVisibility(
            visible = showQuickSeekScrubBar && !showHud && !isLive && durationMs > 0L && errorMessage == null,
            enter = fadeIn(tween(140)) + slideInVertically(initialOffsetY = { it / 2 }),
            exit = fadeOut(tween(220)) + slideOutVertically(targetOffsetY = { it / 2 }),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 22.dp)
        ) {
            val progressFrac = (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            val bufferedFrac = (bufferedPositionMs.toFloat() / durationMs.toFloat()).coerceIn(progressFrac, 1f)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ObsidianBlack.copy(alpha = 0.86f),
                border = BorderStroke(1.dp, SubtleBorder)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatDuration(currentPositionMs),
                            style = MaterialTheme.typography.labelLarge,
                            color = PureWhite
                        )
                        Text(
                            text = "-${formatDuration((durationMs - currentPositionMs).coerceAtLeast(0L))}",
                            style = MaterialTheme.typography.labelMedium,
                            color = SilverText
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(PureWhite.copy(alpha = 0.20f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(bufferedFrac)
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(PureWhite.copy(alpha = 0.45f))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFrac)
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(NetflixCrimson)
                        )
                    }
                }
            }
        }

        // Floating Channel Zap OSD Banner (appears smoothly when zapping channels via CH+/- or DPAD Up/Down)
        AnimatedVisibility(
            visible = showChannelZapBanner && !showHud && !showMiniGuide && !isInPipMode && isLive,
            enter = slideInHorizontally(initialOffsetX = { it / 2 }) + fadeIn(tween(260, easing = NetflixSmoothMotion.CinemaEasing)),
            exit = slideOutHorizontally(targetOffsetX = { it / 2 }) + fadeOut(tween(220)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(24.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ObsidianBlack.copy(alpha = 0.88f),
                border = BorderStroke(1.5.dp, NetflixCrimson)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (item.channelNumber > 0) {
                        Text(
                            text = "${item.channelNumber}",
                            fontFamily = OutfitDisplayFamily,
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.displaySmall,
                            color = NetflixCrimson
                        )
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(color = LivePulseRed, shape = RoundedCornerShape(4.dp)) {
                                Text(
                                    text = "LIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PureWhite,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Text(
                            text = "${item.groupTitle} · ◀ Channels · ▲/▼ Zap",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText
                        )
                    }
                }
            }
        }

        // Direct TV Numeric Channel Dial OSD
        AnimatedVisibility(
            visible = channelDigitBuffer.isNotEmpty(),
            enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.88f),
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(28.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ObsidianBlack.copy(alpha = 0.9f),
                border = BorderStroke(2.dp, NetflixCrimson)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(text = "CH", style = MaterialTheme.typography.labelLarge, color = SilverText)
                    Text(
                        text = channelDigitBuffer,
                        fontFamily = OutfitDisplayFamily,
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.displayMedium,
                        color = PureWhite
                    )
                }
            }
        }

        // Floating Remote Feedback Toast Pill
        AnimatedVisibility(
            visible = remoteToastText != null && !isInPipMode,
            enter = fadeIn(tween(160)) + slideInVertically(initialOffsetY = { -it / 2 }),
            exit = fadeOut(tween(220)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 74.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ElevatedCardSurface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, SubtleBorder)
            ) {
                Text(
                    text = remoteToastText.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    color = PureWhite,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
        }

        // Error State with External Player Fallback
        if (errorMessage != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CharcoalSurface.copy(alpha = 0.95f),
                border = BorderStroke(1.dp, NetflixCrimson),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = StreamFlixIcons.ErrorOutline,
                        contentDescription = null,
                        tint = NetflixCrimson,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "Stream Playback Error",
                        style = MaterialTheme.typography.titleLarge,
                        color = PureWhite
                    )
                    Text(
                        text = errorMessage ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverText
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                errorMessage = null
                                isBuffering = true
                                consecutiveLiveErrorSkips = 0
                                if (item.isStalkerDynamicLink || item.isJioTvChannel) {
                                    hasRefreshedToken = false
                                    retryAttempt = 0
                                    onRefreshStreamLink(item) { failMsg ->
                                        isBuffering = false
                                        errorMessage = failMsg
                                    }
                                } else {
                                    retryAttempt = (retryAttempt + 1) % 3
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = ObsidianBlack)
                        ) {
                            Icon(imageVector = Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry")
                        }
                        if (isLive) {
                            Button(
                                onClick = {
                                    errorMessage = null
                                    isBuffering = true
                                    consecutiveLiveErrorSkips = 0
                                    onZapLiveChannel(+1)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NetflixCrimson, contentColor = PureWhite)
                            ) {
                                Icon(imageVector = StreamFlixIcons.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Next Channel")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                onSaveProgress(item.id, exoPlayer.currentPosition.coerceAtLeast(0L), durationMs)
                                onOpenExternal(item)
                            },
                            border = BorderStroke(1.dp, SubtleBorder)
                        ) {
                            Icon(
                                imageVector = StreamFlixIcons.OpenInNew,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("External Player", color = PureWhite)
                        }
                    }
                }
            }
        }

        // Netflix-Exact Custom Player HUD Overlay with silky slide + fade transitions
        AnimatedVisibility(
            visible = showHud && !isInPipMode && !showMiniGuide,
            enter = fadeIn(tween(240, easing = NetflixSmoothMotion.CinemaEasing)),
            exit = fadeOut(tween(220, easing = NetflixSmoothMotion.CinemaEasing)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to ObsidianBlack.copy(alpha = 0.88f),
                                0.28f to Color.Transparent,
                                0.68f to Color.Transparent,
                                1.0f to ObsidianBlack.copy(alpha = 0.92f)
                            )
                        )
                    )
            ) {
                // Top Bar (slides smoothly from top)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .netflixTvFocusable(
                                shape = CircleShape,
                                focusedScale = 1.12f,
                                onClick = exitAndSave
                            )
                            .background(ObsidianBlack.copy(alpha = 0.55f))
                            .testTag("player_back_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Exit player",
                            tint = PureWhite
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (item.contentType == ContentType.SERIES && item.seriesName.isNotBlank()) {
                                    "${item.seriesName} · S${item.seasonNumber}:E${item.episodeNumber}"
                                } else {
                                    item.title
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isLive) {
                                Surface(color = LivePulseRed, shape = RoundedCornerShape(4.dp)) {
                                    Text(
                                        text = if (item.channelNumber > 0) "LIVE · CH ${item.channelNumber}" else "LIVE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PureWhite,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = item.groupTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Live TV Quick Actions: Channels Mini-Guide, Last Channel Toggle, Favorite Star
                    if (isLive) {
                        if (liveChannels.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .netflixTvFocusable(
                                        shape = RoundedCornerShape(6.dp),
                                        focusedScale = 1.08f,
                                        unfocusedBorderColor = NetflixCrimson,
                                        onClick = {
                                            showHud = false
                                            showMiniGuide = true
                                        }
                                    )
                                    .background(NetflixCrimson.copy(alpha = 0.28f))
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                                    .testTag("player_channels_guide_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = StreamFlixIcons.ListAlt,
                                        contentDescription = "Open live channels guide",
                                        tint = PureWhite,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Channels",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PureWhite
                                    )
                                }
                            }
                        }

                        if (previousLiveChannel != null) {
                            Box(
                                modifier = Modifier
                                    .netflixTvFocusable(
                                        shape = RoundedCornerShape(6.dp),
                                        focusedScale = 1.08f,
                                        onClick = {
                                            val swapped = onToggleLastChannel()
                                            if (swapped != null) {
                                                consecutiveLiveErrorSkips = 0
                                                showToast("Last Ch: ${swapped.title}")
                                            }
                                            hudInteractionTick++
                                        }
                                    )
                                    .background(ObsidianBlack.copy(alpha = 0.65f))
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                                    .testTag("player_last_channel_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = StreamFlixIcons.History,
                                        contentDescription = "Switch to last channel",
                                        tint = PureWhite,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Last Ch",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PureWhite
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .netflixTvFocusable(
                                    shape = RoundedCornerShape(6.dp),
                                    focusedScale = 1.08f,
                                    unfocusedBorderColor = if (isCurrentFavorite) Color(0xFFFFD54F) else SubtleBorder,
                                    onClick = {
                                        onToggleFavoriteChannel(item)
                                        showToast(if (isCurrentFavorite) "Removed from Favorites" else "★ Added to Favorite Channels")
                                        hudInteractionTick++
                                    }
                                )
                                .background(
                                    if (isCurrentFavorite) Color(0xFFFFD54F).copy(alpha = 0.22f)
                                    else ObsidianBlack.copy(alpha = 0.65f)
                                )
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                                .testTag("player_favorite_channel_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isCurrentFavorite) StreamFlixIcons.Star else StreamFlixIcons.StarOutline,
                                    contentDescription = if (isCurrentFavorite) "Remove favorite channel" else "Favorite channel",
                                    tint = if (isCurrentFavorite) Color(0xFFFFD54F) else PureWhite,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isCurrentFavorite) "Fav" else "Star",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isCurrentFavorite) Color(0xFFFFD54F) else PureWhite
                                )
                            }
                        }
                    }

                    // Multi-Audio & Subtitles Track Picker Button
                    Box(
                        modifier = Modifier
                            .netflixTvFocusable(
                                shape = RoundedCornerShape(6.dp),
                                focusedScale = 1.08f,
                                unfocusedBorderColor = if (audioTracks.size > 1) NetflixCrimson else SubtleBorder,
                                onClick = {
                                    showAudioSheet = true
                                    hudInteractionTick++
                                }
                            )
                            .background(
                                if (audioTracks.size > 1) {
                                    NetflixCrimson.copy(alpha = 0.25f)
                                } else {
                                    ObsidianBlack.copy(alpha = 0.65f)
                                }
                            )
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                            .testTag("player_audio_tracks_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = StreamFlixIcons.Audiotrack,
                                contentDescription = "Audio and subtitles",
                                tint = PureWhite,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (audioTracks.size > 1) "Audio (${audioTracks.size})" else "Audio",
                                style = MaterialTheme.typography.labelSmall,
                                color = PureWhite
                            )
                        }
                    }

                    // Aspect Ratio Toggle
                    Box(
                        modifier = Modifier
                            .netflixTvFocusable(
                                shape = RoundedCornerShape(6.dp),
                                focusedScale = 1.08f,
                                onClick = {
                                    resizeModeIndex = (resizeModeIndex + 1) % resizeModes.size
                                    showToast("Aspect: ${resizeModes[resizeModeIndex].second}")
                                    hudInteractionTick++
                                }
                            )
                            .background(ObsidianBlack.copy(alpha = 0.65f))
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = StreamFlixIcons.AspectRatio,
                                contentDescription = "Aspect ratio",
                                tint = PureWhite,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = resizeModes[resizeModeIndex].second,
                                style = MaterialTheme.typography.labelSmall,
                                color = PureWhite
                            )
                        }
                    }

                    // Speed Control (VOD only)
                    if (!isLive) {
                        Box(
                            modifier = Modifier
                                .netflixTvFocusable(
                                    shape = RoundedCornerShape(6.dp),
                                    focusedScale = 1.08f,
                                    onClick = {
                                        speedIndex = (speedIndex + 1) % speeds.size
                                        exoPlayer.setPlaybackSpeed(speeds[speedIndex])
                                        showToast("Speed: ${speeds[speedIndex]}x")
                                        hudInteractionTick++
                                    }
                                )
                                .background(ObsidianBlack.copy(alpha = 0.65f))
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = StreamFlixIcons.Speed,
                                    contentDescription = "Playback speed",
                                    tint = PureWhite,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${speeds[speedIndex]}x",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PureWhite
                                )
                            }
                        }
                    }

                    // Picture-in-Picture Button (Android 8.0+ when supported)
                    if (isPipSupported) {
                        Box(
                            modifier = Modifier
                                .netflixTvFocusable(
                                    shape = RoundedCornerShape(6.dp),
                                    focusedScale = 1.08f,
                                    onClick = {
                                        showHud = false
                                        onEnterPipMode()
                                    }
                                )
                                .background(ObsidianBlack.copy(alpha = 0.65f))
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                                .testTag("player_pip_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = StreamFlixIcons.PictureInPicture,
                                    contentDescription = "Enter Picture in Picture",
                                    tint = PureWhite,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "PiP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PureWhite
                                )
                            }
                        }
                    }

                    // External Player Switch Button
                    Box(
                        modifier = Modifier
                            .netflixTvFocusable(
                                shape = RoundedCornerShape(6.dp),
                                focusedScale = 1.08f,
                                unfocusedBorderColor = NetflixCrimson,
                                onClick = {
                                    onSaveProgress(item.id, exoPlayer.currentPosition.coerceAtLeast(0L), durationMs)
                                    onOpenExternal(item)
                                }
                            )
                            .background(NetflixCrimson.copy(alpha = 0.88f))
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                            .testTag("player_external_switch_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = StreamFlixIcons.OpenInNew,
                                contentDescription = "Switch to external player",
                                tint = PureWhite,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "External",
                                style = MaterialTheme.typography.labelSmall,
                                color = PureWhite
                            )
                        }
                    }
                }

                // Center Playback Controls (fully D-pad focusable, Netflix-style seek buttons for VOD!)
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    if (isLive) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .netflixTvFocusable(
                                    shape = CircleShape,
                                    focusedScale = 1.14f,
                                    onClick = {
                                        consecutiveLiveErrorSkips = 0
                                        onZapLiveChannel(-1)
                                        hudInteractionTick++
                                    }
                                )
                                .background(ObsidianBlack.copy(alpha = 0.6f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Previous channel",
                                tint = PureWhite,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    } else {
                        // -30s Quick Rewind
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .netflixTvFocusable(
                                    shape = CircleShape,
                                    focusedScale = 1.14f,
                                    onClick = {
                                        performVodSeek(-30_000L)
                                        hudInteractionTick++
                                    }
                                )
                                .background(ObsidianBlack.copy(alpha = 0.55f))
                                .testTag("player_rewind_30_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = StreamFlixIcons.FastRewind,
                                    contentDescription = "Rewind 30 seconds",
                                    tint = PureWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "30s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SilverText
                                )
                            }
                        }

                        // -10s Netflix Rewind
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .netflixTvFocusable(
                                    shape = CircleShape,
                                    focusedScale = 1.14f,
                                    onClick = {
                                        performVodSeek(-10_000L)
                                        hudInteractionTick++
                                    }
                                )
                                .background(ObsidianBlack.copy(alpha = 0.65f))
                                .testTag("player_rewind_10_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = StreamFlixIcons.Replay10,
                                contentDescription = "Rewind 10 seconds",
                                tint = PureWhite,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .focusRequester(playPauseFocusRequester)
                            .netflixTvFocusable(
                                shape = CircleShape,
                                focusedScale = 1.14f,
                                focusedBorderColor = NetflixCrimson,
                                onClick = {
                                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                    hudInteractionTick++
                                }
                            )
                            .background(PureWhite.copy(alpha = 0.94f))
                            .testTag("player_play_pause_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) StreamFlixIcons.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = ObsidianBlack,
                            modifier = Modifier.size(40.dp)
                        )
                    }

                    if (isLive) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .netflixTvFocusable(
                                    shape = CircleShape,
                                    focusedScale = 1.14f,
                                    onClick = {
                                        consecutiveLiveErrorSkips = 0
                                        onZapLiveChannel(+1)
                                        hudInteractionTick++
                                    }
                                )
                                .background(ObsidianBlack.copy(alpha = 0.6f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowUp,
                                contentDescription = "Next channel",
                                tint = PureWhite,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    } else {
                        // +10s Netflix Fast Forward
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .netflixTvFocusable(
                                    shape = CircleShape,
                                    focusedScale = 1.14f,
                                    onClick = {
                                        performVodSeek(+10_000L)
                                        hudInteractionTick++
                                    }
                                )
                                .background(ObsidianBlack.copy(alpha = 0.65f))
                                .testTag("player_forward_10_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = StreamFlixIcons.Forward10,
                                contentDescription = "Forward 10 seconds",
                                tint = PureWhite,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        // +30s Quick Fast Forward
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .netflixTvFocusable(
                                    shape = CircleShape,
                                    focusedScale = 1.14f,
                                    onClick = {
                                        performVodSeek(+30_000L)
                                        hudInteractionTick++
                                    }
                                )
                                .background(ObsidianBlack.copy(alpha = 0.55f))
                                .testTag("player_forward_30_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = StreamFlixIcons.FastForward,
                                    contentDescription = "Forward 30 seconds",
                                    tint = PureWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "30s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SilverText
                                )
                            }
                        }
                    }
                }

                // Bottom Timeline / Live Bar + Series Next Episode CTA
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                ) {
                    if (isLive) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(LivePulseRed)
                                )
                                Text(
                                    text = "LIVE BROADCAST · ◀ CHANNELS · CH▲/▼ OR 0-9 TO ZAP",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PureWhite
                                )
                            }
                        }
                    } else {
                        if (item.contentType == ContentType.SERIES) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Box(
                                    modifier = Modifier
                                        .netflixTvFocusable(
                                            shape = RoundedCornerShape(6.dp),
                                            focusedScale = 1.06f,
                                            onClick = {
                                                val nextEp = onSwitchEpisode(+1)
                                                if (nextEp == null) showToast("Last episode in series")
                                            }
                                        )
                                        .background(PureWhite.copy(alpha = 0.92f))
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = StreamFlixIcons.SkipNext,
                                            contentDescription = "Next Episode",
                                            tint = ObsidianBlack,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Next Episode",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = ObsidianBlack
                                        )
                                    }
                                }
                            }
                        }

                        if (durationMs > 0L) {
                            val previewPosMs = seekState.displayedPositionMs(currentPositionMs)
                            val sliderValue = (previewPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)

                            // Fixed-height slot prevents layout shift above Slider when dragging starts on touch/TV
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(34.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (seekState.isActiveScrub || isScrubberFocused || seekFeedbackSide != null) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = ObsidianBlack.copy(alpha = 0.88f),
                                        border = BorderStroke(1.dp, NetflixCrimson)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = formatDuration(previewPosMs),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = PureWhite
                                            )
                                            Text(
                                                text = if (isScrubberFocused) {
                                                    "◀/▶ Seek ±10s"
                                                } else {
                                                    "Remaining -${formatDuration((durationMs - previewPosMs).coerceAtLeast(0L))}"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SilverText
                                            )
                                        }
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(
                                        width = if (isScrubberFocused) 2.dp else 0.dp,
                                        color = if (isScrubberFocused) PureWhite else Color.Transparent,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .background(
                                        if (isScrubberFocused) ObsidianBlack.copy(alpha = 0.45f) else Color.Transparent
                                    )
                                    .onFocusChanged { isScrubberFocused = it.hasFocus }
                                    .padding(horizontal = if (isScrubberFocused) 8.dp else 0.dp)
                            ) {
                                Slider(
                                    value = sliderValue,
                                    onValueChange = { fraction ->
                                        lastSeekFromSliderRef[0] = true
                                        val next = VodSeekController.onSliderDrag(
                                            state = seekState,
                                            fraction = fraction,
                                            durationMs = durationMs,
                                            nowMs = android.os.SystemClock.uptimeMillis()
                                        )
                                        seekState = next
                                        currentPositionMs = next.dragPreviewMs
                                    },
                                    onValueChangeFinished = {
                                        lastSeekFromSliderRef[0] = true
                                        val next = VodSeekController.onSliderDragFinished(
                                            state = seekState,
                                            durationMs = durationMs
                                        )
                                        seekState = next
                                        currentPositionMs = next.pendingTargetMs ?: currentPositionMs
                                        hudInteractionTick++
                                    },
                                    colors = SliderDefaults.colors(
                                        thumbColor = NetflixCrimson,
                                        activeTrackColor = NetflixCrimson,
                                        inactiveTrackColor = PureWhite.copy(alpha = 0.30f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("player_seek_slider")
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = formatDuration(previewPosMs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PureWhite
                                )
                                Text(
                                    text = "Double-tap or ◀/▶ to seek ±10s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SilverText.copy(alpha = 0.8f)
                                )
                                Text(
                                    text = "-${formatDuration((durationMs - previewPosMs).coerceAtLeast(0L))}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SilverText
                                )
                            }
                        }
                    }
                }
            }
        }

        // Netflix-Style Multi-Audio & Subtitles Picker Overlay
        AnimatedVisibility(
            visible = showAudioSheet && !isInPipMode,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150)),
            modifier = Modifier.fillMaxSize()
        ) {
            PlayerAudioSubtitlesOverlay(
                audioTracks = audioTracks,
                subtitleTracks = subtitleTracks,
                onSelectAudio = { selected ->
                    selectAudioTrack(exoPlayer, selected)
                    audioTracks = audioTracks.map { it.copy(isSelected = it.id == selected.id) }
                    showAudioSheet = false
                    showToast("Audio: ${selected.label}")
                    hudInteractionTick++
                },
                onSelectSubtitle = { selected ->
                    selectSubtitleTrack(exoPlayer, selected)
                    subtitleTracks = subtitleTracks.map { it.copy(isSelected = selected != null && it.id == selected.id) }
                    showAudioSheet = false
                    showToast(if (selected == null) "Subtitles: Off" else "Subtitles: ${selected.label}")
                    hudInteractionTick++
                },
                onDismiss = {
                    showAudioSheet = false
                    hudInteractionTick++
                }
            )
        }

        // Translucent Glass Live TV Mini-Guide Drawer (overlaid on left while video continues playing)
        AnimatedVisibility(
            visible = showMiniGuide && isLive && !isInPipMode,
            enter = slideInHorizontally(initialOffsetX = { -it }) + fadeIn(tween(200)),
            exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut(tween(180)),
            modifier = Modifier.fillMaxSize()
        ) {
            LiveMiniGuideDrawer(
                channels = liveChannels,
                currentChannelId = item.id,
                favoriteChannelKeys = favoriteChannelKeys,
                pinnedCategories = pinnedCategories,
                hiddenCategories = hiddenCategories,
                onSelectChannel = { selectedChannel ->
                    consecutiveLiveErrorSkips = 0
                    onSelectLiveChannel(selectedChannel)
                },
                onToggleFavorite = onToggleFavoriteChannel,
                onDismiss = {
                    showMiniGuide = false
                    hudInteractionTick++
                }
            )
        }

        // Netflix-Style Auto-Play "Up Next" Episode Countdown Overlay
        AnimatedVisibility(
            visible = showUpNext && nextEpisode != null,
            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(tween(240)),
            exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(tween(200)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 24.dp, bottom = if (showHud) 120.dp else 28.dp)
        ) {
            nextEpisode?.let { upcoming ->
                UpNextEpisodeOverlay(
                    nextEpisode = upcoming,
                    countdownSec = upNextCountdownSec,
                    initialCountdownSec = upNextInitialSec,
                    onPlayNow = {
                        onSaveProgress(item.id, durationMs.coerceAtLeast(currentPositionMs), durationMs)
                        onSwitchEpisode(+1)
                    },
                    onCancel = {
                        upNextDismissed = true
                        showToast("Auto-play canceled")
                    }
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoPlayerSurface(
    player: Player,
    resizeMode: Int,
    useTextureView: Boolean
) {
    key(useTextureView) {
        AndroidView(
            factory = { ctx ->
                val layoutRes = if (useTextureView) {
                    R.layout.streamflix_player_view_texture
                } else {
                    R.layout.streamflix_player_view_surface
                }
                (LayoutInflater.from(ctx).inflate(layoutRes, null, false) as PlayerView).apply {
                    this.player = player
                    useController = false
                    keepScreenOn = true
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    this.resizeMode = resizeMode
                    if (!useTextureView) {
                        (videoSurfaceView as? SurfaceView)?.setZOrderMediaOverlay(true)
                    }
                }
            },
            update = { view ->
                if (view.player !== player) {
                    view.player = player
                }
                if (view.resizeMode != resizeMode) {
                    view.resizeMode = resizeMode
                }
            },
            onRelease = { view ->
                view.player = null
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0) {
        "%d:%02d:%02d".format(hrs, mins, secs)
    } else {
        "%02d:%02d".format(mins, secs)
    }
}

@OptIn(UnstableApi::class)
private fun findHttpStatusCode(error: Throwable?): Int? {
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
