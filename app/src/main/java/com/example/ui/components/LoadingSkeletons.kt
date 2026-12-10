package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.SourceSyncProgress
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.HighCardSurface
import com.example.ui.theme.MatchGreen
import com.example.ui.theme.MutedText
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText
import com.example.ui.theme.SubtleBorder
import com.example.ui.viewmodel.AppDestination

@Composable
fun rememberShimmerBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "streamflix_shimmer")
    val offset by transition.animateFloat(
        initialValue = -320f,
        targetValue = 1120f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "streamflix_shimmer_offset"
    )
    return Brush.linearGradient(
        colors = listOf(
            CharcoalSurface,
            ElevatedCardSurface,
            HighCardSurface,
            ElevatedCardSurface,
            CharcoalSurface
        ),
        start = Offset(offset, offset * 0.35f),
        end = Offset(offset + 340f, offset * 0.35f + 220f)
    )
}

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
    brush: Brush = rememberShimmerBrush()
) {
    Box(
        modifier = modifier
            .focusProperties { canFocus = false }
            .clip(shape)
            .background(brush)
    )
}

@Composable
fun MacPortalProgressCard(
    progress: SourceSyncProgress,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val animatedFraction by animateFloatAsState(
        targetValue = progress.fraction.coerceIn(0.02f, 1f),
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "mac_portal_progress_fraction"
    )
    val shimmerTransition = rememberInfiniteTransition(label = "progress_bar_sheen")
    val sheenOffset by shimmerTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "progress_bar_sheen_offset"
    )

    Surface(
        color = ElevatedCardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.2.dp, NetflixCrimson.copy(alpha = 0.65f)),
        modifier = modifier
            .fillMaxWidth()
            .focusProperties { canFocus = false }
            .testTag("mac_portal_progress_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            NetflixCrimson.copy(alpha = 0.14f),
                            ElevatedCardSurface,
                            CharcoalSurface
                        )
                    )
                )
                .padding(
                    horizontal = if (compact) 14.dp else 18.dp,
                    vertical = if (compact) 12.dp else 16.dp
                ),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 11.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 30.dp else 36.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(NetflixCrimson.copy(alpha = 0.22f))
                        .border(1.dp, NetflixCrimson.copy(alpha = 0.55f), RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (progress.isMacPortal) StreamFlixIcons.Dns else StreamFlixIcons.PlaylistPlay,
                        contentDescription = null,
                        tint = NetflixCrimson,
                        modifier = Modifier.size(if (compact) 16.dp else 20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (progress.isMacPortal) {
                            "Loading MAC Portal · ${progress.sourceName}"
                        } else {
                            "Loading Playlist · ${progress.sourceName}"
                        },
                        style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = progress.stageText,
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("mac_portal_progress_stage")
                    )
                }

                Surface(
                    color = NetflixCrimson.copy(alpha = 0.20f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, NetflixCrimson.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = "${progress.percent}%",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compact) 12.sp else 13.5.sp
                        ),
                        color = PureWhite,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("mac_portal_progress_percent")
                    )
                }
            }

            // Determinate Crimson Progress Bar with smooth animated sheen
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 7.dp else 9.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(ObsidianBlack.copy(alpha = 0.78f))
                    .border(0.75.dp, SubtleBorder, RoundedCornerShape(999.dp))
                    .testTag("mac_portal_progress_bar")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedFraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color(0xFFB20710),
                                    (sheenOffset * 0.75f).coerceIn(0.05f, 0.85f) to NetflixCrimson,
                                    (sheenOffset * 0.75f + 0.14f).coerceIn(0.15f, 0.98f) to Color(0xFFFF525C),
                                    1.0f to NetflixCrimson
                                )
                            )
                        )
                )
            }

            if (!compact) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    progress.stepLabels.forEachIndexed { idx, stepName ->
                        val completed = idx < progress.stepIndex || progress.fraction >= 0.99f
                        val active = idx == progress.stepIndex && !completed
                        val pillBg = when {
                            completed -> MatchGreen.copy(alpha = 0.16f)
                            active -> NetflixCrimson.copy(alpha = 0.22f)
                            else -> ObsidianBlack.copy(alpha = 0.55f)
                        }
                        val pillBorder = when {
                            completed -> MatchGreen.copy(alpha = 0.55f)
                            active -> NetflixCrimson
                            else -> SubtleBorder
                        }
                        val textColor = when {
                            completed -> MatchGreen
                            active -> PureWhite
                            else -> MutedText
                        }

                        Surface(
                            color = pillBg,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, pillBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                if (completed) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = MatchGreen,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                } else if (active) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(NetflixCrimson)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Text(
                                    text = stepName,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (active || completed) FontWeight.SemiBold else FontWeight.Normal,
                                        fontSize = 10.5.sp
                                    ),
                                    color = textColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InlineSourceProgressStrip(
    progress: SourceSyncProgress,
    modifier: Modifier = Modifier
) {
    val animatedFraction by animateFloatAsState(
        targetValue = progress.fraction.coerceIn(0.04f, 1f),
        animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
        label = "inline_source_progress"
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .focusProperties { canFocus = false }
            .padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = progress.stageText,
                style = MaterialTheme.typography.labelSmall,
                color = SilverText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "${progress.percent}%",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = NetflixCrimson
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(ObsidianBlack)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedFraction)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(NetflixCrimson)
            )
        }
    }
}

@Composable
fun BrowsePageSkeleton(
    isWideScreen: Boolean,
    heroHeight: Dp,
    destination: AppDestination,
    syncProgress: SourceSyncProgress? = null,
    modifier: Modifier = Modifier
) {
    val brush = rememberShimmerBrush()
    val widescreenFirst = destination == AppDestination.LIVE_TV || destination == AppDestination.HOME
    val frameShape = RoundedCornerShape(if (isWideScreen) 14.dp else 0.dp)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .focusProperties { canFocus = false }
            .testTag("browse_loading_skeleton"),
        contentPadding = PaddingValues(bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (syncProgress != null) {
            item(key = "skeleton_sync_progress") {
                MacPortalProgressCard(
                    progress = syncProgress,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                )
            }
        }

        // Hero Billboard Skeleton
        item(key = "skeleton_hero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (isWideScreen) 14.dp else 0.dp)
                    .height(heroHeight)
                    .clip(frameShape)
                    .background(CharcoalSurface)
                    .border(
                        width = if (isWideScreen) 1.dp else 0.dp,
                        color = if (isWideScreen) SubtleBorder else Color.Transparent,
                        shape = frameShape
                    )
            ) {
                ShimmerBox(
                    brush = brush,
                    shape = frameShape,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    ObsidianBlack.copy(alpha = 0.55f),
                                    ObsidianBlack.copy(alpha = 0.92f)
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .align(if (isWideScreen) Alignment.CenterEnd else Alignment.BottomStart)
                        .fillMaxWidth(if (isWideScreen) 0.46f else 1f)
                        .padding(horizontal = 24.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ShimmerBox(
                        brush = brush,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .height(if (isWideScreen) 30.dp else 26.dp)
                    )
                    ShimmerBox(
                        brush = brush,
                        shape = RoundedCornerShape(5.dp),
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .height(13.dp)
                    )
                    ShimmerBox(
                        brush = brush,
                        shape = RoundedCornerShape(5.dp),
                        modifier = Modifier
                            .fillMaxWidth(0.62f)
                            .height(13.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ShimmerBox(
                            brush = brush,
                            shape = CircleShape,
                            modifier = Modifier.size(44.dp)
                        )
                        ShimmerBox(
                            brush = brush,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.size(width = 86.dp, height = 28.dp)
                        )
                        ShimmerBox(
                            brush = brush,
                            shape = CircleShape,
                            modifier = Modifier.size(38.dp)
                        )
                        ShimmerBox(
                            brush = brush,
                            shape = CircleShape,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
            }
        }

        // Category Filter Chips Skeleton Strip
        item(key = "skeleton_chips") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val widths = listOf(116.dp, 98.dp, 110.dp, 88.dp, 124.dp, 96.dp)
                items(widths.size) { index ->
                    ShimmerBox(
                        brush = brush,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.size(width = widths[index], height = 34.dp)
                    )
                }
            }
        }

        // 3 Swimlane Poster Rows
        items(3, key = { "skeleton_lane_$it" }) { laneIdx ->
            val useWidescreen = if (destination == AppDestination.LIVE_TV) {
                true
            } else if (destination == AppDestination.MOVIES || destination == AppDestination.SERIES) {
                false
            } else {
                widescreenFirst && laneIdx == 0
            }
            val cardWidth = if (useWidescreen) 216.dp else 136.dp
            val aspect = if (useWidescreen) 16f / 9f else 2f / 3f

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ShimmerBox(
                        brush = brush,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.size(width = if (laneIdx == 0) 186.dp else 154.dp, height = 22.dp)
                    )
                    ShimmerBox(
                        brush = brush,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.size(width = 58.dp, height = 18.dp)
                    )
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(if (useWidescreen) 5 else 7) {
                        Box(
                            modifier = Modifier
                                .width(cardWidth)
                                .aspectRatio(aspect)
                                .clip(RoundedCornerShape(8.dp))
                                .background(ElevatedCardSurface)
                                .border(1.dp, SubtleBorder.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        ) {
                            ShimmerBox(
                                brush = brush,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxSize()
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                ShimmerBox(
                                    brush = brush,
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier
                                        .fillMaxWidth(0.72f)
                                        .height(12.dp)
                                )
                                ShimmerBox(
                                    brush = brush,
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier
                                        .fillMaxWidth(0.45f)
                                        .height(9.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SourceCardSkeleton(
    modifier: Modifier = Modifier
) {
    val brush = rememberShimmerBrush()
    Surface(
        color = ElevatedCardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = modifier
            .fillMaxWidth()
            .focusProperties { canFocus = false }
            .testTag("source_card_skeleton")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ShimmerBox(
                    brush = brush,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(42.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ShimmerBox(
                        brush = brush,
                        shape = RoundedCornerShape(5.dp),
                        modifier = Modifier
                            .fillMaxWidth(0.58f)
                            .height(16.dp)
                    )
                    ShimmerBox(
                        brush = brush,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .fillMaxWidth(0.84f)
                            .height(11.dp)
                    )
                }
                ShimmerBox(
                    brush = brush,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.size(width = 48.dp, height = 26.dp)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShimmerBox(
                    brush = brush,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.size(width = 112.dp, height = 24.dp)
                )
                ShimmerBox(
                    brush = brush,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.size(width = 92.dp, height = 24.dp)
                )
            }
        }
    }
}

@Composable
fun EpisodeRowSkeleton(
    isWide: Boolean,
    horizontalMargin: Dp,
    brush: Brush = rememberShimmerBrush(),
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF1A1A1E),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalMargin, vertical = 5.dp)
            .focusProperties { canFocus = false }
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ShimmerBox(
                    brush = brush,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.size(
                        width = if (isWide) 152.dp else 124.dp,
                        height = if (isWide) 86.dp else 70.dp
                    )
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShimmerBox(
                        brush = brush,
                        shape = RoundedCornerShape(5.dp),
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .height(15.dp)
                    )
                    ShimmerBox(
                        brush = brush,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .fillMaxWidth(0.38f)
                            .height(11.dp)
                    )
                    ShimmerBox(
                        brush = brush,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .fillMaxWidth(0.88f)
                            .height(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SearchResultsSkeleton(
    count: Int = 6,
    modifier: Modifier = Modifier
) {
    val brush = rememberShimmerBrush()
    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxSize()
            .focusProperties { canFocus = false }
            .testTag("search_results_skeleton")
    ) {
        items(count, key = { "search_skel_$it" }) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = CharcoalSurface,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ShimmerBox(
                        brush = brush,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.size(width = 112.dp, height = 64.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        ShimmerBox(
                            brush = brush,
                            shape = RoundedCornerShape(5.dp),
                            modifier = Modifier
                                .fillMaxWidth(0.68f)
                                .height(15.dp)
                        )
                        ShimmerBox(
                            brush = brush,
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier
                                .fillMaxWidth(0.46f)
                                .height(11.dp)
                        )
                    }
                    ShimmerBox(
                        brush = brush,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.size(44.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun WatchlistGridSkeleton(
    count: Int = 8,
    modifier: Modifier = Modifier
) {
    val brush = rememberShimmerBrush()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 152.dp),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 110.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxSize()
            .focusProperties { canFocus = false }
            .testTag("watchlist_grid_skeleton")
    ) {
        items(count, key = { "wl_skel_$it" }) {
            ShimmerBox(
                brush = brush,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
            )
        }
    }
}
