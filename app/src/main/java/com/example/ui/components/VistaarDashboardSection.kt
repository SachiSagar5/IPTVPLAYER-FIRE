package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.jiotv.JioTvSession
import com.example.data.model.MediaItemEntity
import com.example.ui.screens.VistaarLiveTab
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.HighCardSurface
import com.example.ui.theme.InactivePillGlass
import com.example.ui.theme.LivePulseRed
import com.example.ui.theme.MatchGreen
import com.example.ui.theme.MutedText
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText
import com.example.ui.viewmodel.AppDestination
import kotlinx.coroutines.launch

private val DashboardJioBlue = Color(0xFF0A66FF)
private val DashboardJioCyan = Color(0xFF28B5F6)

private data class VistaarQuickHubItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val onClick: () -> Unit
)

/**
 * Vistaar-inspired Dashboard Quick-Hub Strip + JioTV Account Banner.
 * Gives one-tap access to Live TV tabs (All, JioTV, HD, Favourites), Movies, Series,
 * and JioTV OTP Sign-In right from the Home Dashboard.
 */
@Composable
fun VistaarDashboardHubSection(
    jioSession: JioTvSession,
    liveChannelCount: Int,
    jioChannelCount: Int,
    hdChannelCount: Int,
    favoriteChannelCount: Int,
    movieCount: Int,
    seriesCount: Int,
    isSyncing: Boolean,
    onOpenJioTvLogin: () -> Unit,
    onSyncJioTv: () -> Unit,
    onNavigateToDestination: (AppDestination) -> Unit,
    onNavigateToLiveTab: (VistaarLiveTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val hubItems = remember(
        liveChannelCount,
        jioChannelCount,
        hdChannelCount,
        favoriteChannelCount,
        movieCount,
        seriesCount,
        jioSession.isLoggedIn
    ) {
        listOf(
            VistaarQuickHubItem(
                id = "live_all",
                title = "Live TV Guide",
                subtitle = "$liveChannelCount channels",
                icon = StreamFlixIcons.LiveTv,
                accent = LivePulseRed,
                onClick = { onNavigateToLiveTab(VistaarLiveTab.ALL) }
            ),
            VistaarQuickHubItem(
                id = "jiotv",
                title = "JioTV Live",
                subtitle = if (jioSession.isLoggedIn) "$jioChannelCount Jio channels" else "Sign in with OTP",
                icon = StreamFlixIcons.LiveTv,
                accent = DashboardJioBlue,
                onClick = {
                    if (jioSession.isLoggedIn) {
                        onNavigateToLiveTab(VistaarLiveTab.JIOTV)
                    } else {
                        onOpenJioTvLogin()
                    }
                }
            ),
            VistaarQuickHubItem(
                id = "hd",
                title = "HD Channels",
                subtitle = "$hdChannelCount HD live",
                icon = StreamFlixIcons.Tv,
                accent = DashboardJioCyan,
                onClick = { onNavigateToLiveTab(VistaarLiveTab.HD) }
            ),
            VistaarQuickHubItem(
                id = "favorites",
                title = "Favourites",
                subtitle = "$favoriteChannelCount starred",
                icon = Icons.Filled.Star,
                accent = GoldAccent,
                onClick = { onNavigateToLiveTab(VistaarLiveTab.FAVORITES) }
            ),
            VistaarQuickHubItem(
                id = "movies",
                title = "Movies",
                subtitle = "$movieCount titles",
                icon = StreamFlixIcons.Movie,
                accent = CrimsonBright,
                onClick = { onNavigateToDestination(AppDestination.MOVIES) }
            ),
            VistaarQuickHubItem(
                id = "series",
                title = "Series",
                subtitle = "$seriesCount shows",
                icon = StreamFlixIcons.Tv,
                accent = MatchGreen,
                onClick = { onNavigateToDestination(AppDestination.SERIES) }
            )
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Horizontal Vistaar Quick-Hub Pills
        LazyRow(
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(hubItems, key = { it.id }) { hub ->
                VistaarHubPillCard(hub = hub)
            }
        }

        // Vistaar JioTV Status / Quick Sign-In Banner
        VistaarJioTvDashboardBanner(
            jioSession = jioSession,
            jioChannelCount = jioChannelCount,
            isSyncing = isSyncing,
            onOpenJioTvLogin = onOpenJioTvLogin,
            onSyncJioTv = onSyncJioTv,
            onOpenJioGuide = { onNavigateToLiveTab(VistaarLiveTab.JIOTV) },
            modifier = Modifier.padding(horizontal = 24.dp)
        )
    }
}

@Composable
private fun VistaarHubPillCard(hub: VistaarQuickHubItem) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.05f else 1f,
        animationSpec = spring(stiffness = 500f, dampingRatio = 0.78f),
        label = "vistaar_hub_scale"
    )

    Surface(
        onClick = hub.onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (focused) HighCardSurface else ElevatedCardSurface,
        border = BorderStroke(
            width = if (focused) 2.dp else 1.dp,
            color = if (focused) PureWhite else GlassBorder
        ),
        shadowElevation = if (focused) 12.dp else 2.dp,
        modifier = Modifier
            .zIndex(if (focused) 2f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .testTag("dashboard_hub_${hub.id}")
    ) {
        Row(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            hub.accent.copy(alpha = if (focused) 0.24f else 0.14f),
                            Color.Transparent
                        )
                    )
                )
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(hub.accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = hub.icon,
                    contentDescription = hub.title,
                    tint = hub.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column {
                Text(
                    text = hub.title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = PureWhite,
                    maxLines = 1
                )
                Text(
                    text = hub.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = SilverText,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun VistaarJioTvDashboardBanner(
    jioSession: JioTvSession,
    jioChannelCount: Int,
    isSyncing: Boolean,
    onOpenJioTvLogin: () -> Unit,
    onSyncJioTv: () -> Unit,
    onOpenJioGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ElevatedCardSurface,
        border = BorderStroke(
            1.dp,
            if (jioSession.isLoggedIn) DashboardJioCyan.copy(alpha = 0.45f) else DashboardJioBlue.copy(alpha = 0.55f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_jiotv_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            DashboardJioBlue.copy(alpha = 0.22f),
                            DashboardJioCyan.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(listOf(DashboardJioBlue, DashboardJioCyan))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Jio",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                    color = PureWhite
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (jioSession.isLoggedIn) "JioTV Connected" else "Watch Live TV with JioTV",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = PureWhite
                    )
                    if (jioSession.isLoggedIn) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MatchGreen.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, MatchGreen.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = MatchGreen,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = "$jioChannelCount LIVE",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MatchGreen
                                )
                            }
                        }
                    }
                }
                Text(
                    text = if (jioSession.isLoggedIn) {
                        "${jioSession.maskedMobileNumber} · Filter by Genre, Language & HD in the Vistaar Live Guide"
                    } else {
                        "Sign in with your 10-digit Jio mobile number & OTP to stream live channels directly."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (jioSession.isLoggedIn) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onSyncJioTv,
                        enabled = !isSyncing,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, GlassBorder),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("dashboard_jiotv_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh JioTV channels",
                            tint = PureWhite,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Button(
                        onClick = onOpenJioGuide,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DashboardJioBlue,
                            contentColor = PureWhite
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("dashboard_jiotv_guide_button")
                    ) {
                        Text("Open Guide", style = MaterialTheme.typography.labelMedium)
                    }
                }
            } else {
                Button(
                    onClick = onOpenJioTvLogin,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DashboardJioBlue,
                        contentColor = PureWhite
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("dashboard_jiotv_signin_button")
                ) {
                    Text("Sign In", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/**
 * Vistaar-style Live Channels Quick-Tune Rail for the Home Dashboard.
 * Displays clean 16:9 broadcast channel cards with crisp logos, LIVE/JIO/HD badges,
 * language tags, and one-tap live playback.
 */
@Composable
fun VistaarDashboardLiveRail(
    channels: List<MediaItemEntity>,
    favoriteChannelKeys: Set<String>,
    isItemLocked: (MediaItemEntity) -> Boolean,
    onChannelClick: (MediaItemEntity) -> Unit,
    onChannelFocused: (MediaItemEntity) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onOpenFullGuide: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 248.dp
) {
    if (channels.isEmpty()) return
    val rowState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(LivePulseRed)
                )
                Text(
                    text = "Live TV · Quick Tune",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = PureWhite
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = LivePulseRed.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, LivePulseRed.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "${channels.size} ON AIR",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = PureWhite,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            Surface(
                onClick = onOpenFullGuide,
                shape = RoundedCornerShape(999.dp),
                color = InactivePillGlass,
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("dashboard_open_live_guide_button")
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "All Channels →",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = PureWhite
                    )
                }
            }
        }

        LazyRow(
            state = rowState,
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            itemsIndexed(channels.take(24), key = { _, it -> "vistaar_home_live_${it.id}" }) { index, channel ->
                VistaarDashboardChannelCard(
                    channel = channel,
                    isFavorite = channel.favoriteChannelKey() in favoriteChannelKeys,
                    isLocked = isItemLocked(channel),
                    cardWidth = cardWidth,
                    onClick = { onChannelClick(channel) },
                    onFocused = {
                        val visible = rowState.layoutInfo.visibleItemsInfo
                        val info = visible.firstOrNull { it.index == index }
                        val isClipped = info == null ||
                            info.offset < rowState.layoutInfo.viewportStartOffset ||
                            (info.offset + info.size) > rowState.layoutInfo.viewportEndOffset
                        if (isClipped) {
                            scope.launch { runCatching { rowState.animateScrollToItem(index) } }
                        }
                        onChannelFocused(channel)
                    },
                    onToggleFavorite = { onToggleFavorite(channel) }
                )
            }
        }
    }
}

@Composable
private fun VistaarDashboardChannelCard(
    channel: MediaItemEntity,
    isFavorite: Boolean,
    isLocked: Boolean,
    cardWidth: Dp,
    onClick: () -> Unit,
    onFocused: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.06f else 1f,
        animationSpec = spring(stiffness = 480f, dampingRatio = 0.78f),
        label = "vistaar_dash_ch_scale"
    )
    val cleanedTitle = remember(channel.title) { CinemaDisplayHelper.sanitizeMediaDisplayTitle(channel.title) }
    val cleanedGroup = remember(channel.groupTitle) { CinemaDisplayHelper.cleanCategoryLabel(channel.groupTitle) }
    val qualityBadge = remember(channel) { CinemaDisplayHelper.extractQualityBadge(channel) }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (focused) HighCardSurface else ElevatedCardSurface,
        border = BorderStroke(
            width = if (focused) 2.dp else 1.dp,
            color = when {
                focused && channel.isJioTvChannel -> DashboardJioCyan
                focused -> PureWhite
                else -> GlassBorder
            }
        ),
        shadowElevation = if (focused) 16.dp else 4.dp,
        modifier = Modifier
            .width(cardWidth)
            .zIndex(if (focused) 3f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .focusable()
            .testTag("dashboard_live_card_${channel.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(ObsidianBlack)
            ) {
                CinemaPosterImage(
                    url = channel.logoUrl,
                    title = cleanedTitle.displayTitle,
                    seedKey = "dash_live_${channel.id}_${cleanedTitle.displayTitle}",
                    isWidescreen = true,
                    isChannelLogoStyle = true,
                    maxDecodeWidthPx = 520,
                    maxDecodeHeightPx = 292,
                    modifier = Modifier.fillMaxSize()
                )

                // Subtle bottom scrim
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Transparent,
                                    0.65f to Color.Transparent,
                                    1.0f to ObsidianBlack.copy(alpha = 0.72f)
                                )
                            )
                        )
                )

                // Top-left source & quality badges
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = if (channel.isJioTvChannel) DashboardJioBlue else LivePulseRed
                    ) {
                        Text(
                            text = if (channel.isJioTvChannel) "JIO" else "LIVE",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (qualityBadge.isNotBlank() && qualityBadge != "SD") {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = ObsidianBlack.copy(alpha = 0.76f),
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Text(
                                text = qualityBadge,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = PureWhite,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // Top-right favorite star or lock badge (48.dp touch target preserved)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                ) {
                    if (isLocked) {
                        Surface(
                            shape = CircleShape,
                            color = ObsidianBlack.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, NetflixCrimson)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Locked channel",
                                tint = NetflixCrimson,
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(14.dp)
                            )
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = ObsidianBlack.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, if (isFavorite) GoldAccent else GlassBorder),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(28.dp)
                                .clickable(onClick = onToggleFavorite)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = if (isFavorite) "Remove favourite" else "Add favourite",
                                    tint = if (isFavorite) GoldAccent else MutedText,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }

                // Subtle play indicator on focus
                if (focused) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (channel.isJioTvChannel) DashboardJioBlue else NetflixCrimson),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Play ${cleanedTitle.displayTitle}",
                            tint = PureWhite,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = cleanedTitle.displayTitle,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val metaText = buildList {
                    if (cleanedGroup.isNotBlank()) add(cleanedGroup)
                    if (channel.channelLanguage.isNotBlank()) add(channel.channelLanguage)
                }.joinToString(" · ")
                if (metaText.isNotBlank()) {
                    Text(
                        text = metaText,
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverText.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
