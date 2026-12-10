package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CatalogPriority
import com.example.data.model.ContentType
import com.example.data.model.MediaItemEntity
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.HighCardSurface
import com.example.ui.theme.LivePulseRed
import com.example.ui.theme.MutedText
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText
import com.example.ui.theme.SubtleBorder

private val FavoriteGold = Color(0xFFFFD54F)

/**
 * Pure, unit-testable state helper governing the Netflix-style Up-Next auto-play overlay.
 */
object UpNextAutoPlayLogic {
    const val TRIGGER_WINDOW_MS: Long = 20_000L
    const val MIN_EPISODE_DURATION_MS: Long = 30_000L
    const val DEFAULT_COUNTDOWN_SECONDS: Int = 10

    fun shouldShowUpNext(
        isLive: Boolean,
        isSeries: Boolean,
        hasNextEpisode: Boolean,
        autoPlayEnabled: Boolean,
        isDismissed: Boolean,
        positionMs: Long,
        durationMs: Long,
        playbackEnded: Boolean
    ): Boolean {
        if (isLive || !isSeries || !hasNextEpisode || !autoPlayEnabled || isDismissed) {
            return false
        }
        if (playbackEnded) return true
        if (durationMs < MIN_EPISODE_DURATION_MS) return false
        val remainingMs = durationMs - positionMs
        return remainingMs in 1L..TRIGGER_WINDOW_MS
    }

    fun computeInitialCountdownSec(
        positionMs: Long,
        durationMs: Long,
        playbackEnded: Boolean
    ): Int {
        if (playbackEnded || durationMs <= 0L) return DEFAULT_COUNTDOWN_SECONDS
        val remainingSec = ((durationMs - positionMs) / 1000L).toInt()
        return remainingSec.coerceIn(5, 20)
    }
}

private const val GUIDE_TAB_ALL = "__ALL__"
private const val GUIDE_TAB_FAVORITES = "__FAVORITES__"

/**
 * Translucent dark glass Live TV Mini-Guide Drawer overlaid on the left side of the active video player.
 * Allows instant category switching, favorite starring, and 1-click channel tuning without leaving playback.
 */
@Composable
fun LiveMiniGuideDrawer(
    channels: List<MediaItemEntity>,
    currentChannelId: Long,
    favoriteChannelKeys: Set<String>,
    pinnedCategories: List<String>,
    hiddenCategories: Set<String>,
    onSelectChannel: (MediaItemEntity) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visibleChannels = remember(channels, hiddenCategories) {
        if (hiddenCategories.isEmpty()) {
            channels
        } else {
            channels.filterNot { it.groupTitle in hiddenCategories }.ifEmpty { channels }
        }
    }

    val favoriteChannels = remember(channels, favoriteChannelKeys) {
        if (favoriteChannelKeys.isEmpty()) {
            emptyList()
        } else {
            channels.filter { it.favoriteChannelKey() in favoriteChannelKeys }
        }
    }

    val visibleCategories = remember(visibleChannels, hiddenCategories, pinnedCategories) {
        CatalogPriority.sortAndFilterCategories(
            categories = visibleChannels.map { it.groupTitle }.distinct(),
            hiddenCategories = hiddenCategories,
            pinnedCategories = pinnedCategories
        )
    }

    var selectedTab by remember { mutableStateOf(GUIDE_TAB_ALL) }

    val displayedChannels = remember(selectedTab, visibleChannels, favoriteChannels) {
        when (selectedTab) {
            GUIDE_TAB_ALL -> visibleChannels
            GUIDE_TAB_FAVORITES -> favoriteChannels
            else -> visibleChannels.filter { it.groupTitle == selectedTab }
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(selectedTab, currentChannelId) {
        val activeIndex = displayedChannels.indexOfFirst { it.id == currentChannelId }
        if (activeIndex >= 0) {
            listState.scrollToItem((activeIndex - 2).coerceAtLeast(0))
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.0f to ObsidianBlack.copy(alpha = 0.72f),
                        0.55f to ObsidianBlack.copy(alpha = 0.36f),
                        1.0f to Color.Transparent
                    )
                )
            )
            .testTag("live_mini_guide_drawer")
    ) {
        // Scrim tap-outside dismiss zone
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )

        // Left Glass Drawer Panel
        Surface(
            color = CharcoalSurface.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, NetflixCrimson.copy(alpha = 0.45f)),
            shape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .fillMaxWidth(0.84f)
                .widthIn(max = 420.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {} // absorb clicks inside drawer
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = StreamFlixIcons.ListAlt,
                            contentDescription = null,
                            tint = NetflixCrimson,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "LIVE MINI-GUIDE",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = PureWhite
                            )
                            Text(
                                text = "${displayedChannels.size} channels · Select to tune",
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("mini_guide_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close live mini-guide",
                            tint = PureWhite
                        )
                    }
                }

                // Category Filter Tabs
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item(key = "guide_tab_all") {
                        val selected = selectedTab == GUIDE_TAB_ALL
                        FilterChip(
                            selected = selected,
                            onClick = { selectedTab = GUIDE_TAB_ALL },
                            label = { Text("All (${visibleChannels.size})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PureWhite,
                                selectedLabelColor = ObsidianBlack,
                                containerColor = ElevatedCardSurface,
                                labelColor = SilverText
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = SubtleBorder
                            ),
                            modifier = Modifier.testTag("mini_guide_tab_all")
                        )
                    }

                    item(key = "guide_tab_favs") {
                        val selected = selectedTab == GUIDE_TAB_FAVORITES
                        FilterChip(
                            selected = selected,
                            onClick = { selectedTab = GUIDE_TAB_FAVORITES },
                            leadingIcon = {
                                Icon(
                                    imageVector = StreamFlixIcons.Star,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = { Text("Favorites (${favoriteChannels.size})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = FavoriteGold,
                                selectedLabelColor = ObsidianBlack,
                                selectedLeadingIconColor = ObsidianBlack,
                                containerColor = ElevatedCardSurface,
                                labelColor = FavoriteGold,
                                iconColor = FavoriteGold
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = FavoriteGold.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.testTag("mini_guide_tab_favorites")
                        )
                    }

                    items(visibleCategories, key = { "guide_cat_$it" }) { category ->
                        val selected = selectedTab == category
                        FilterChip(
                            selected = selected,
                            onClick = { selectedTab = category },
                            label = { Text(category) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NetflixCrimson,
                                selectedLabelColor = PureWhite,
                                containerColor = ElevatedCardSurface,
                                labelColor = SilverText
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = SubtleBorder
                            )
                        )
                    }
                }

                HorizontalDivider(color = SubtleBorder)

                // Channel List
                if (displayedChannels.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (selectedTab == GUIDE_TAB_FAVORITES) {
                                "No favorite channels yet.\nTap the ★ star on any channel to pin it here."
                            } else {
                                "No channels in this group."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverText
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(displayedChannels, key = { "guide_ch_${it.id}" }) { channel ->
                            val isCurrent = channel.id == currentChannelId
                            val isFav = channel.favoriteChannelKey() in favoriteChannelKeys

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isCurrent) NetflixCrimson.copy(alpha = 0.22f)
                                        else ElevatedCardSurface.copy(alpha = 0.85f)
                                    )
                                    .padding(end = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .netflixTvFocusable(
                                            shape = RoundedCornerShape(10.dp),
                                            focusedScale = 1.02f,
                                            unfocusedBorderColor = if (isCurrent) NetflixCrimson else Color.Transparent,
                                            onClick = {
                                                onSelectChannel(channel)
                                                onDismiss()
                                            }
                                        )
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                        .testTag("mini_guide_channel_${channel.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // Channel Logo / Number Thumbnail
                                    Box(
                                        modifier = Modifier
                                            .size(width = 50.dp, height = 34.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(ObsidianBlack),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        ArtworkImage(
                                            url = channel.logoUrl,
                                            fallbackRes = fallbackDrawableFor(ContentType.LIVE_TV, channel.id.toInt()),
                                            contentDescription = channel.title,
                                            contentScale = ContentScale.Fit,
                                            isChannelLogoStyle = false,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (channel.channelNumber > 0) {
                                                Text(
                                                    text = "${channel.channelNumber}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isCurrent) NetflixCrimson else SilverText
                                                )
                                            }
                                            Text(
                                                text = channel.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                color = PureWhite,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (isCurrent) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(LivePulseRed)
                                                )
                                                Text(
                                                    text = "NOW PLAYING",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = LivePulseRed
                                                )
                                            }
                                            Text(
                                                text = channel.groupTitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MutedText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                IconButton(
                                    onClick = { onToggleFavorite(channel) },
                                    modifier = Modifier.testTag("mini_guide_fav_${channel.id}")
                                ) {
                                    Icon(
                                        imageVector = if (isFav) StreamFlixIcons.Star else StreamFlixIcons.StarOutline,
                                        contentDescription = if (isFav) "Remove ${channel.title} from favorites" else "Add ${channel.title} to favorites",
                                        tint = if (isFav) FavoriteGold else SilverText,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Netflix-style floating "Up Next" countdown card shown near the end of a Series episode.
 */
@Composable
fun UpNextEpisodeOverlay(
    nextEpisode: MediaItemEntity,
    countdownSec: Int,
    initialCountdownSec: Int,
    onPlayNow: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = if (initialCountdownSec > 0) {
        (1f - (countdownSec.toFloat() / initialCountdownSec.toFloat())).coerceIn(0f, 1f)
    } else {
        1f
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CharcoalSurface.copy(alpha = 0.94f),
        border = BorderStroke(1.5.dp, NetflixCrimson),
        modifier = modifier
            .widthIn(max = 390.dp)
            .testTag("up_next_episode_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = NetflixCrimson,
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = if (countdownSec > 0) "UP NEXT IN ${countdownSec}s" else "STARTING NEXT…",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = nextEpisode.seriesName.ifBlank { nextEpisode.groupTitle },
                    style = MaterialTheme.typography.labelSmall,
                    color = SilverText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 112.dp, height = 64.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ObsidianBlack)
                ) {
                    ArtworkImage(
                        url = nextEpisode.logoUrl,
                        fallbackRes = fallbackDrawableFor(ContentType.SERIES, nextEpisode.id.toInt()),
                        contentDescription = nextEpisode.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "S${nextEpisode.seasonNumber}:E${nextEpisode.episodeNumber}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = NetflixCrimson
                    )
                    Text(
                        text = nextEpisode.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                color = NetflixCrimson,
                trackColor = HighCardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onPlayNow,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PureWhite,
                        contentColor = ObsidianBlack
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("up_next_play_now_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Play Next Now", style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = onCancel,
                    border = BorderStroke(1.dp, SubtleBorder),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("up_next_cancel_button")
                ) {
                    Text("Cancel", color = PureWhite, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
