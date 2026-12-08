package com.example.ui.screens

import android.view.KeyEvent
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Speed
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
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.model.ContentType
import com.example.data.model.MediaItemEntity
import com.example.ui.components.NetflixSmoothMotion
import com.example.ui.components.isConfirmKey
import com.example.ui.components.netflixTvFocusable
import com.example.ui.theme.BebasDisplayFamily
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.LivePulseRed
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText
import com.example.ui.theme.SubtleBorder
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    item: MediaItemEntity,
    onSaveProgress: (Long, Long, Long) -> Unit,
    onOpenExternal: (MediaItemEntity) -> Unit,
    onZapLiveChannel: (Int) -> MediaItemEntity?,
    onZapToChannelNumber: (Int) -> MediaItemEntity?,
    onSwitchEpisode: (Int) -> MediaItemEntity?,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val rootFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }

    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showHud by remember { mutableStateOf(true) }
    var hudInteractionTick by remember { mutableIntStateOf(0) }

    // Animated Remote Feedback OSDs
    var remoteToastText by remember { mutableStateOf<String?>(null) }
    var remoteToastTick by remember { mutableIntStateOf(0) }
    var seekFeedbackSide by remember { mutableStateOf<Int?>(null) } // -1 left, +1 right
    var seekFeedbackTick by remember { mutableIntStateOf(0) }
    var channelDigitBuffer by remember { mutableStateOf("") }
    var showChannelZapBanner by remember { mutableStateOf(item.contentType == ContentType.LIVE_TV) }

    var currentPositionMs by remember { mutableLongStateOf(item.lastPositionMs) }
    var durationMs by remember { mutableLongStateOf(item.durationMs) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var sliderDragPos by remember { mutableFloatStateOf(0f) }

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

    val showToast: (String) -> Unit = { msg ->
        remoteToastText = msg
        remoteToastTick++
    }

    val exoPlayer = remember(item.id, item.streamUrl) {
        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient).apply {
            setUserAgent(item.userAgent.ifBlank { "StreamFlixIPTV/1.0 (Android TV; ExoPlayer)" })
            if (item.extraHeaders.isNotBlank()) {
                setDefaultRequestProperties(mapOf("Cookie" to item.extraHeaders))
            }
        }

        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .apply {
                val mediaItem = MediaItem.fromUri(item.streamUrl)
                setMediaItem(mediaItem)
                if (item.contentType != ContentType.LIVE_TV && item.lastPositionMs > 1000L) {
                    seekTo(item.lastPositionMs)
                }
                playWhenReady = true
                prepare()
            }
    }

    val exitAndSave: () -> Unit = {
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val dur = exoPlayer.duration.coerceAtLeast(0L)
        onSaveProgress(item.id, pos, dur)
        onClose()
    }

    BackHandler(onBack = exitAndSave)

    LaunchedEffect(item.id) {
        if (item.contentType == ContentType.LIVE_TV) {
            showChannelZapBanner = true
            delay(3200L)
            showChannelZapBanner = false
        } else if (item.lastPositionMs > 1000L) {
            showToast("Resuming from ${item.formattedResumeTime()}")
        }
    }

    // Request focus for TV remote capture immediately
    LaunchedEffect(showHud) {
        if (showHud) {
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

    // Auto-clear seek feedback burst
    LaunchedEffect(seekFeedbackTick) {
        if (seekFeedbackSide != null) {
            delay(750L)
            seekFeedbackSide = null
        }
    }

    // Auto-submit numeric TV channel dial buffer after 1.3s
    LaunchedEffect(channelDigitBuffer) {
        if (channelDigitBuffer.isNotEmpty()) {
            delay(1300L)
            val targetCh = channelDigitBuffer.toIntOrNull()
            channelDigitBuffer = ""
            if (targetCh != null) {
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
                isPlaying = playing
                if (!playing && item.contentType != ContentType.LIVE_TV) {
                    val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    val dur = exoPlayer.duration.coerceAtLeast(0L)
                    if (pos > 0L) onSaveProgress(item.id, pos, dur)
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    errorMessage = null
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                errorMessage = error.localizedMessage ?: "Unable to play this stream in built-in player."
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val dur = exoPlayer.duration.coerceAtLeast(0L)
            onSaveProgress(item.id, pos, dur)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Periodic progress polling & autosave every 3 seconds
    LaunchedEffect(exoPlayer) {
        var ticks = 0
        while (true) {
            if (!isDraggingSlider) {
                currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                val d = exoPlayer.duration
                if (d > 0L) durationMs = d
            }
            ticks++
            if (ticks % 6 == 0 && exoPlayer.isPlaying && currentPositionMs > 1000L) {
                onSaveProgress(item.id, currentPositionMs, durationMs)
            }
            delay(500L)
        }
    }

    // Auto-hide HUD after 4.5s
    LaunchedEffect(showHud, hudInteractionTick, isPlaying) {
        if (showHud && isPlaying && errorMessage == null) {
            delay(4500L)
            showHud = false
        }
    }

    val isLive = item.contentType == ContentType.LIVE_TV || exoPlayer.isCurrentMediaItemLive

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                    val code = keyEvent.nativeKeyEvent.keyCode
                    when {
                        // Direct TV Numeric Channel Dial (0-9)
                        isLive && code in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> {
                            val digit = (code - KeyEvent.KEYCODE_0).toString()
                            channelDigitBuffer = (channelDigitBuffer + digit).take(4)
                            true
                        }

                        // Channel Up / Next Channel (Live TV) or HUD reveal
                        code == KeyEvent.KEYCODE_CHANNEL_UP ||
                            (code == KeyEvent.KEYCODE_DPAD_UP && !showHud && isLive) -> {
                            val next = onZapLiveChannel(+1)
                            if (next != null) showChannelZapBanner = true
                            true
                        }

                        // Channel Down / Previous Channel (Live TV)
                        code == KeyEvent.KEYCODE_CHANNEL_DOWN ||
                            (code == KeyEvent.KEYCODE_DPAD_DOWN && !showHud && isLive) -> {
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

                        // Rewind 10s
                        code == KeyEvent.KEYCODE_MEDIA_REWIND ||
                            (code == KeyEvent.KEYCODE_DPAD_LEFT && !showHud) -> {
                            if (!isLive) {
                                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                seekFeedbackSide = -1
                                seekFeedbackTick++
                            } else {
                                showHud = true
                                hudInteractionTick++
                            }
                            true
                        }

                        // Fast Forward 10s
                        code == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD ||
                            (code == KeyEvent.KEYCODE_DPAD_RIGHT && !showHud) -> {
                            if (!isLive) {
                                exoPlayer.seekTo(exoPlayer.currentPosition + 10_000L)
                                seekFeedbackSide = +1
                                seekFeedbackTick++
                            } else {
                                showHud = true
                                hudInteractionTick++
                            }
                            true
                        }

                        // Next / Previous Episode or Channel
                        code == KeyEvent.KEYCODE_MEDIA_NEXT -> {
                            if (isLive) {
                                onZapLiveChannel(+1)
                            } else {
                                val nextEp = onSwitchEpisode(+1)
                                showToast(if (nextEp != null) "Next: ${nextEp.title}" else "Last episode")
                            }
                            true
                        }

                        code == KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                            if (isLive) {
                                onZapLiveChannel(-1)
                            } else {
                                val prevEp = onSwitchEpisode(-1)
                                showToast(if (prevEp != null) "Previous: ${prevEp.title}" else "First episode")
                            }
                            true
                        }

                        // Info / Menu / Guide -> Toggle HUD
                        code == KeyEvent.KEYCODE_INFO ||
                            code == KeyEvent.KEYCODE_MENU ||
                            code == KeyEvent.KEYCODE_GUIDE -> {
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
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                showHud = !showHud
                hudInteractionTick++
            }
            .testTag("video_player_root")
    ) {
        // ExoPlayer Video Surface
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    keepScreenOn = true
                    resizeMode = resizeModes[resizeModeIndex].first
                }
            },
            update = { view ->
                view.player = exoPlayer
                view.resizeMode = resizeModes[resizeModeIndex].first
            },
            modifier = Modifier.fillMaxSize()
        )

        // Buffering Indicator
        if (isBuffering && errorMessage == null) {
            CircularProgressIndicator(
                color = NetflixCrimson,
                strokeWidth = 3.5.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(54.dp)
            )
        }

        // Animated Left / Right Seek Burst Indicator (-10s / +10s)
        AnimatedVisibility(
            visible = seekFeedbackSide == -1,
            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.75f),
            exit = fadeOut(tween(240)) + scaleOut(targetScale = 1.15f),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 52.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = ObsidianBlack.copy(alpha = 0.75f),
                border = BorderStroke(1.5.dp, PureWhite.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Filled.Replay10,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(34.dp)
                    )
                    Text("-10s", style = MaterialTheme.typography.labelMedium, color = PureWhite)
                }
            }
        }

        AnimatedVisibility(
            visible = seekFeedbackSide == +1,
            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.75f),
            exit = fadeOut(tween(240)) + scaleOut(targetScale = 1.15f),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 52.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = ObsidianBlack.copy(alpha = 0.75f),
                border = BorderStroke(1.5.dp, PureWhite.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Filled.Forward10,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(34.dp)
                    )
                    Text("+10s", style = MaterialTheme.typography.labelMedium, color = PureWhite)
                }
            }
        }

        // Floating Channel Zap OSD Banner (appears smoothly when zapping channels via CH+/- or DPAD Up/Down)
        AnimatedVisibility(
            visible = showChannelZapBanner && !showHud && isLive,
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
                            fontFamily = BebasDisplayFamily,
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
                            text = "${item.groupTitle} · ▲/▼ Zap Channels",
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
                        fontFamily = BebasDisplayFamily,
                        style = MaterialTheme.typography.displayMedium,
                        color = PureWhite
                    )
                }
            }
        }

        // Floating Remote Feedback Toast Pill
        AnimatedVisibility(
            visible = remoteToastText != null,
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
                        imageVector = Icons.Filled.ErrorOutline,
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
                                exoPlayer.prepare()
                                exoPlayer.play()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = ObsidianBlack)
                        ) {
                            Icon(imageVector = Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry")
                        }
                        OutlinedButton(
                            onClick = {
                                onSaveProgress(item.id, exoPlayer.currentPosition.coerceAtLeast(0L), durationMs)
                                onOpenExternal(item)
                            },
                            border = BorderStroke(1.dp, SubtleBorder)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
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
            visible = showHud,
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
                                imageVector = Icons.Filled.AspectRatio,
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
                                    imageVector = Icons.Filled.Speed,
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
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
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

                // Center Playback Controls (fully D-pad focusable!)
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(28.dp)
                ) {
                    if (isLive) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .netflixTvFocusable(
                                    shape = CircleShape,
                                    focusedScale = 1.14f,
                                    onClick = {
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
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .netflixTvFocusable(
                                    shape = CircleShape,
                                    focusedScale = 1.14f,
                                    onClick = {
                                        exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                        seekFeedbackSide = -1
                                        seekFeedbackTick++
                                        hudInteractionTick++
                                    }
                                )
                                .background(ObsidianBlack.copy(alpha = 0.6f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Replay10,
                                contentDescription = "Rewind 10 seconds",
                                tint = PureWhite,
                                modifier = Modifier.size(30.dp)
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
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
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
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .netflixTvFocusable(
                                    shape = CircleShape,
                                    focusedScale = 1.14f,
                                    onClick = {
                                        exoPlayer.seekTo(exoPlayer.currentPosition + 10_000L)
                                        seekFeedbackSide = +1
                                        seekFeedbackTick++
                                        hudInteractionTick++
                                    }
                                )
                                .background(ObsidianBlack.copy(alpha = 0.6f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Forward10,
                                contentDescription = "Forward 10 seconds",
                                tint = PureWhite,
                                modifier = Modifier.size(30.dp)
                            )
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
                                    text = "LIVE BROADCAST · CH▲/▼ OR 0-9 TO ZAP",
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
                                            imageVector = Icons.Filled.SkipNext,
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
                            val sliderValue = if (isDraggingSlider) {
                                sliderDragPos
                            } else {
                                (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                            }
                            Slider(
                                value = sliderValue,
                                onValueChange = { fraction ->
                                    isDraggingSlider = true
                                    sliderDragPos = fraction
                                    hudInteractionTick++
                                },
                                onValueChangeFinished = {
                                    val targetMs = (sliderDragPos * durationMs).toLong()
                                    exoPlayer.seekTo(targetMs)
                                    currentPositionMs = targetMs
                                    isDraggingSlider = false
                                    onSaveProgress(item.id, targetMs, durationMs)
                                    hudInteractionTick++
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = NetflixCrimson,
                                    activeTrackColor = NetflixCrimson,
                                    inactiveTrackColor = PureWhite.copy(alpha = 0.30f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = formatDuration(
                                        if (isDraggingSlider) (sliderDragPos * durationMs).toLong() else currentPositionMs
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PureWhite
                                )
                                Text(
                                    text = formatDuration(durationMs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SilverText
                                )
                            }
                        }
                    }
                }
            }
        }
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
