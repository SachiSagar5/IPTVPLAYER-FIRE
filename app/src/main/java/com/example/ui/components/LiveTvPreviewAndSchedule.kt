package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.data.jiotv.JioTvMetadata
import com.example.data.model.MediaItemEntity
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal val VistaarCanvasBlack = Color(0xFF08080A)
internal val VistaarPillContainer = Color(0xFF14151A)
internal val VistaarPillBorder = Color(0xFF23252F)
internal val VistaarSelectedSurface = Color(0xFF2B2D35)
internal val VistaarSubtleSurface = Color(0xFF181920)
internal val VistaarIconTileBg = Color(0xFF1A1C24)
internal val VistaarProgressTrack = Color(0xFF2B2E38)
internal val VistaarProgressBlue = Color(0xFF4EA8F7)
internal val VistaarLiveBadgeRed = Color(0xFFE5192B)
internal val VistaarTextSecondary = Color(0xFFB4B7C2)
internal val VistaarTextMuted = Color(0xFF727684)
internal val VistaarJioBlue = Color(0xFF0A66FF)
internal val VistaarJioCyan = Color(0xFF28B5F6)

internal data class LiveProgramSlot(
    val programTitle: String,
    val startLabel: String,
    val endLabel: String,
    val progress: Float,
    val description: String,
    val language: String
)

internal fun computeLiveProgramSlot(
    channel: MediaItemEntity,
    nowMs: Long
): LiveProgramSlot {
    val language = JioTvMetadata.inferLanguage(channel.channelLanguage, channel.groupTitle, channel.title)
    val category = channel.groupTitle.ifBlank { "Live TV" }

    // Align broadcast window to a deterministic 30-minute block per channel
    val slotDurationMs = 30L * 60L * 1000L
    val channelOffsetSlots = ((channel.id.coerceAtLeast(0L) % 3L) * 5L) * 60L * 1000L
    val adjustedNow = nowMs + channelOffsetSlots
    val slotStart = (adjustedNow / slotDurationMs) * slotDurationMs - channelOffsetSlots
    val slotEnd = slotStart + slotDurationMs
    val elapsed = (nowMs - slotStart).coerceIn(0L, slotDurationMs)
    val progress = (elapsed.toFloat() / slotDurationMs.toFloat()).coerceIn(0.05f, 0.96f)

    val fmt = SimpleDateFormat("h:mm a", Locale.US)
    val startLabel = fmt.format(Date(slotStart))
    val endLabel = fmt.format(Date(slotEnd))

    val programTitle = inferCurrentBroadcastTitle(channel, category, language)
    val description = buildChannelSummary(channel, category, language)

    return LiveProgramSlot(
        programTitle = programTitle,
        startLabel = startLabel,
        endLabel = endLabel,
        progress = progress,
        description = description,
        language = language
    )
}

private fun inferCurrentBroadcastTitle(
    channel: MediaItemEntity,
    category: String,
    language: String
): String {
    val cleanDesc = channel.description.trim()
    val looksLikeMetadataOnly = cleanDesc.isBlank() ||
        cleanDesc.contains("·") && cleanDesc.length < 48
    if (!looksLikeMetadataOnly) {
        return cleanDesc.substringBefore('\n').take(46)
    }
    return when {
        category.contains("News", ignoreCase = true) ->
            if (language.isNotBlank() && language != "Other") "Live News Bulletin ($language)" else "Breaking News Live"
        category.contains("Sports", ignoreCase = true) -> "Live Sports Coverage"
        category.contains("Movies", ignoreCase = true) ->
            if (language.isNotBlank() && language != "Other") "$language Feature Cinema" else "Prime Time Movie"
        category.contains("Music", ignoreCase = true) -> "Non-Stop Music Hits"
        category.contains("Kids", ignoreCase = true) -> "Kids Animation Hour"
        category.contains("Devotional", ignoreCase = true) -> "Spiritual & Devotional Live"
        category.contains("Business", ignoreCase = true) -> "Markets & Business Live"
        category.contains("Infotainment", ignoreCase = true) || category.contains("Knowledge", ignoreCase = true) ->
            "Documentary Showcase"
        else -> "Live Broadcast · $category"
    }
}

private fun buildChannelSummary(
    channel: MediaItemEntity,
    category: String,
    language: String
): String {
    val langPhrase = if (language.isNotBlank() && language != "Other") "$language " else ""
    val sourcePhrase = if (channel.isJioTvChannel) "JioTV" else "Live TV"
    return when {
        category.contains("News", ignoreCase = true) ->
            "Watch live ${langPhrase.lowercase()}news, breaking headlines, political analysis, and top stories from ${channel.title} on $sourcePhrase."
        category.contains("Sports", ignoreCase = true) ->
            "Live match action, studio commentary, scores, and highlights streaming now on ${channel.title}."
        category.contains("Movies", ignoreCase = true) ->
            "Streaming ${langPhrase.lowercase()}feature films, blockbusters, and cinema specials around the clock on ${channel.title}."
        category.contains("Music", ignoreCase = true) ->
            "Continuous ${langPhrase.lowercase()}music videos, chartbusters, and curated live hits on ${channel.title}."
        category.contains("Devotional", ignoreCase = true) ->
            "Live spiritual discourses, prayers, and devotional programming broadcasting on ${channel.title}."
        else ->
            "Live ${langPhrase.lowercase()}${category.lowercase()} programming streaming now on ${channel.title} via $sourcePhrase."
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun VistaarRightPreviewPane(
    channel: MediaItemEntity,
    displayIndex: Int,
    nowMs: Long,
    isLocked: Boolean,
    isFavorite: Boolean,
    isCompact: Boolean,
    miniPreviewState: LiveMiniPreviewState = LiveMiniPreviewState.Idle,
    onRefreshPreviewStream: suspend (MediaItemEntity) -> Result<MediaItemEntity> = { Result.success(it) },
    onPreviewError: (Long, String) -> Unit = { _, _ -> },
    onWatchNow: () -> Unit,
    onOpenSchedule: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val slot = remember(channel.id, nowMs / 30_000L) {
        computeLiveProgramSlot(channel, nowMs)
    }
    val channelBadgeNumber = channel.channelNumber.takeIf { it > 0 } ?: displayIndex
    val activePlayingItem = (miniPreviewState as? LiveMiniPreviewState.Playing)
        ?.takeIf { it.channelId == channel.id }
        ?.playableItem
    var isPreviewBuffering by remember(channel.id, activePlayingItem?.streamUrl) {
        mutableStateOf(activePlayingItem != null)
    }
    var hasRenderedPreviewFrame by remember(channel.id, activePlayingItem?.streamUrl) {
        mutableStateOf(false)
    }
    val isShowingVideoFrame = activePlayingItem != null && hasRenderedPreviewFrame

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(if (isCompact) 10.dp else 14.dp)
    ) {
        // 16:9 Live Preview Card matching Vistaar screenshot (plays live video after 2s dwell)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF1D2233),
                            Color(0xFF12141D),
                            Color(0xFF231720)
                        )
                    )
                )
                .combinedClickable(
                    onClick = onWatchNow,
                    onLongClick = onToggleFavorite
                )
                .testTag("vistaar_live_preview_stage")
        ) {
            // Subtle atmospheric broadcast backdrop (visible until first live video frame renders)
            if (!isShowingVideoFrame) {
                var stageLogoFailed by remember(channel.logoUrl) { mutableStateOf(false) }
                if (channel.logoUrl.isNotBlank() && !stageLogoFailed) {
                    val ctx = androidx.compose.ui.platform.LocalContext.current
                    val stageReq = remember(channel.logoUrl) {
                        ImageRequest.Builder(ctx)
                            .data(channel.logoUrl)
                            .size(256, 256)
                            .precision(Precision.INEXACT)
                            .allowRgb565(true)
                            .crossfade(120)
                            .build()
                    }
                    AsyncImage(
                        model = stageReq,
                        contentDescription = channel.title,
                        contentScale = ContentScale.Fit,
                        onError = { stageLogoFailed = true },
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxSize(0.48f)
                    )
                } else {
                    Icon(
                        imageVector = StreamFlixIcons.LiveTv,
                        contentDescription = null,
                        tint = VistaarTextMuted.copy(alpha = 0.55f),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(56.dp)
                    )
                }
            }

            if (activePlayingItem != null && !isLocked) {
                VistaarMiniVideoPlayerSurface(
                    item = activePlayingItem,
                    onRefreshStream = onRefreshPreviewStream,
                    onBufferingChanged = { isPreviewBuffering = it },
                    onFirstFrameRendered = { hasRenderedPreviewFrame = true },
                    onError = { msg -> onPreviewError(channel.id, msg) },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Bottom cinematic scrim for crisp overlays
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = if (isShowingVideoFrame) 0.16f else 0.25f),
                            0.55f to Color.Transparent,
                            1f to Color.Black.copy(alpha = if (isShowingVideoFrame) 0.65f else 0.82f)
                        )
                    )
            )

            // Top-left LIVE badge
            Surface(
                shape = RoundedCornerShape(5.dp),
                color = VistaarLiveBadgeRed,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            ) {
                Text(
                    text = "LIVE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp,
                        letterSpacing = 0.6.sp
                    ),
                    color = PureWhite,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }

            // Top-right preview status, HD, and Favourite indicators
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val isResolvingHere =
                    miniPreviewState is LiveMiniPreviewState.Resolving && miniPreviewState.channelId == channel.id
                val errorHere = (miniPreviewState as? LiveMiniPreviewState.Error)
                    ?.takeIf { it.channelId == channel.id }
                    ?.message

                when {
                    isLocked -> {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = Color.Black.copy(alpha = 0.66f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                        ) {
                            Text(
                                text = "Locked",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = VistaarTextSecondary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }

                    isResolvingHere || (activePlayingItem != null && !hasRenderedPreviewFrame && isPreviewBuffering) -> {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = Color.Black.copy(alpha = 0.66f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                            modifier = Modifier.testTag("vistaar_mini_preview_loading")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = PureWhite,
                                    strokeWidth = 1.5.dp,
                                    modifier = Modifier.size(10.dp)
                                )
                                Text(
                                    text = "Connecting…",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = PureWhite
                                )
                            }
                        }
                    }

                    errorHere != null -> {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = Color.Black.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, Color(0xFFFFB74D).copy(alpha = 0.45f)),
                            modifier = Modifier.testTag("vistaar_mini_preview_error")
                        ) {
                            Text(
                                text = errorHere,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = Color(0xFFFFCC80),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                if (channel.ratingLabel.equals("HD", ignoreCase = true)) {
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = Color.Black.copy(alpha = 0.62f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
                    ) {
                        Text(
                            text = "HD",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                if (isFavorite) {
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = Color.Black.copy(alpha = 0.62f)
                    ) {
                        Text(
                            text = "★",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFFD166),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Bottom-left rounded channel logo badge
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xE6161820),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
                    .size(44.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(6.dp)
                ) {
                    var badgeLogoFailed by remember(channel.logoUrl) { mutableStateOf(false) }
                    if (channel.logoUrl.isNotBlank() && !badgeLogoFailed) {
                        val ctx = androidx.compose.ui.platform.LocalContext.current
                        val badgeReq = remember(channel.logoUrl) {
                            ImageRequest.Builder(ctx)
                                .data(channel.logoUrl)
                                .size(96, 96)
                                .precision(Precision.INEXACT)
                                .allowRgb565(true)
                                .crossfade(120)
                                .build()
                        }
                        AsyncImage(
                            model = badgeReq,
                            contentDescription = channel.title,
                            contentScale = ContentScale.Fit,
                            onError = { badgeLogoFailed = true },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = StreamFlixIcons.LiveTv,
                            contentDescription = null,
                            tint = VistaarTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Bottom-right language tag (matching screenshot's "Hindi" label)
            if (slot.language.isNotBlank() && slot.language != "Other") {
                Text(
                    text = slot.language,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = PureWhite.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
        }

        // Channel Name · Number + Program Title + Live Until
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "${channel.title} · $channelBadgeNumber",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = VistaarTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = slot.programTitle,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isCompact) 20.sp else 23.sp
                ),
                color = PureWhite,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Live · until ${slot.endLabel}",
                style = MaterialTheme.typography.bodySmall,
                color = VistaarTextMuted
            )
        }

        // Program Progress Bar Row (8:25 PM ━━━────────── 8:55 PM)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = slot.startLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = VistaarTextSecondary
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(3.5.dp)
                    .clip(CircleShape)
                    .background(VistaarProgressTrack)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(slot.progress)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(VistaarProgressBlue)
                )
            }
            Text(
                text = slot.endLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = VistaarTextMuted
            )
        }

        // Programme / Channel Description
        Text(
            text = slot.description,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.5.sp,
                lineHeight = 20.sp
            ),
            color = VistaarTextSecondary,
            maxLines = if (isCompact) 2 else 3,
            overflow = TextOverflow.Ellipsis
        )

        // Watch + Schedule Action Row (exact Vistaar button pair)
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            var watchFocused by remember { mutableStateOf(false) }
            val watchBg by animateColorAsState(
                targetValue = if (watchFocused) PureWhite else VistaarSelectedSurface,
                label = "watch_btn_bg"
            )
            val watchFg = if (watchFocused) ObsidianBlack else PureWhite

            Button(
                onClick = onWatchNow,
                colors = ButtonDefaults.buttonColors(
                    containerColor = watchBg,
                    contentColor = watchFg
                ),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .onFocusChanged { watchFocused = it.isFocused }
                    .testTag("vistaar_watch_live_button")
            ) {
                Icon(
                    imageVector = if (isLocked) Icons.Filled.Lock else Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isLocked) "Unlock" else "Watch",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
            }

            var schedFocused by remember { mutableStateOf(false) }
            val schedBg by animateColorAsState(
                targetValue = if (schedFocused) VistaarSelectedSurface else VistaarSubtleSurface,
                label = "sched_btn_bg"
            )
            Surface(
                onClick = onOpenSchedule,
                shape = RoundedCornerShape(10.dp),
                color = schedBg,
                border = if (schedFocused) BorderStroke(1.5.dp, PureWhite) else BorderStroke(1.dp, VistaarPillBorder),
                modifier = Modifier
                    .height(48.dp)
                    .onFocusChanged { schedFocused = it.isFocused }
                    .testTag("vistaar_schedule_button")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 20.dp)
                ) {
                    Text(
                        text = "Schedule",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = PureWhite
                    )
                }
            }
        }

        if (!isCompact) {
            Text(
                text = "OK to watch  ·  Hold OK to favourite  ·  ◀ categories",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                color = VistaarTextMuted
            )
        }
    }
}

@Composable
internal fun VistaarScheduleDialog(
    channel: MediaItemEntity,
    nowMs: Long,
    isFavorite: Boolean,
    onWatchNow: () -> Unit,
    onExternalPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDismiss: () -> Unit
) {
    val slot = remember(channel.id, nowMs / 30_000L) { computeLiveProgramSlot(channel, nowMs) }
    val upcomingSlots = remember(channel.id, nowMs / 30_000L) {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val fmt = SimpleDateFormat("h:mm a", Locale.US)
        val minute = cal.get(Calendar.MINUTE)
        cal.set(Calendar.MINUTE, if (minute < 30) 0 else 30)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)

        (0..4).map { idx ->
            val start = fmt.format(cal.time)
            cal.add(Calendar.MINUTE, 30)
            val end = fmt.format(cal.time)
            val label = when (idx) {
                0 -> "${slot.programTitle} (On Now)"
                1 -> "${channel.title} · Up Next"
                2 -> "${channel.groupTitle.ifBlank { "Live" }} Prime Hour"
                3 -> "${channel.title} · Special Broadcast"
                else -> "Late Live Coverage"
            }
            Triple("$start – $end", label, idx == 0)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VistaarPillContainer,
        titleContentColor = PureWhite,
        textContentColor = VistaarTextSecondary,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = channel.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = PureWhite
                )
                Text(
                    text = listOfNotNull(
                        channel.groupTitle.takeIf { it.isNotBlank() },
                        slot.language.takeIf { it.isNotBlank() && it != "Other" }
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = VistaarTextMuted
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                upcomingSlots.forEach { (timeRange, title, isLiveNow) ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isLiveNow) VistaarSelectedSurface else VistaarSubtleSurface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = if (isLiveNow) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = PureWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = timeRange,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isLiveNow) VistaarProgressBlue else VistaarTextMuted
                                )
                            }
                            if (isLiveNow) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = VistaarLiveBadgeRed
                                ) {
                                    Text(
                                        text = "LIVE",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.sp
                                        ),
                                        color = PureWhite,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = VistaarPillBorder)

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onToggleFavorite,
                        border = BorderStroke(1.dp, VistaarPillBorder),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vistaar_schedule_fav_button")
                    ) {
                        Text(
                            text = if (isFavorite) "★ Favourited" else "☆ Favourite",
                            color = PureWhite,
                            maxLines = 1
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onExternalPlay()
                        },
                        border = BorderStroke(1.dp, VistaarPillBorder),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vistaar_schedule_external_button")
                    ) {
                        Text("External", color = PureWhite, maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onWatchNow()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = PureWhite,
                    contentColor = ObsidianBlack
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("vistaar_schedule_watch_button")
            ) {
                Text("Watch Live", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = VistaarTextSecondary)
            }
        }
    )
}

@Composable
internal fun VistaarJioTvSignInPrompt(
    onSignInWithJio: () -> Unit,
    onBrowseOtherSources: () -> Unit,
    hasOtherLiveSources: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(VistaarCanvasBlack)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = VistaarPillContainer,
            border = BorderStroke(1.dp, VistaarPillBorder),
            modifier = Modifier.fillMaxWidth(0.92f)
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = VistaarJioBlue.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, VistaarJioCyan.copy(alpha = 0.6f)),
                    modifier = Modifier.size(62.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = StreamFlixIcons.LiveTv,
                            contentDescription = "JioTV Live",
                            tint = VistaarJioCyan,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Text(
                    text = "Sign in with Jio Number",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = PureWhite,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Verify your 10-digit Jio mobile number with OTP to unlock hundreds of live HD Indian channels across Entertainment, News, Sports, Movies, and regional languages.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VistaarTextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onSignInWithJio,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PureWhite,
                            contentColor = ObsidianBlack
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("vistaar_empty_jiotv_signin_button")
                    ) {
                        Text("Login with Jio OTP", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onBrowseOtherSources,
                        border = BorderStroke(1.dp, VistaarPillBorder),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(
                            text = if (hasOtherLiveSources) "Browse Free / IPTV" else "Add M3U / MAC Source",
                            color = PureWhite
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun VistaarNoMatchingChannels(
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "No channels match your filter",
                style = MaterialTheme.typography.titleMedium,
                color = PureWhite
            )
            Text(
                text = "Try switching Genre/Language or clearing your search.",
                style = MaterialTheme.typography.bodySmall,
                color = VistaarTextMuted
            )
            OutlinedButton(
                onClick = onClearFilters,
                border = BorderStroke(1.dp, VistaarPillBorder),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Text("Reset Filters", color = PureWhite)
            }
        }
    }
}
