package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.data.model.ContentType
import com.example.data.model.ExternalPlayerInfo
import com.example.data.model.MediaItemEntity
import com.example.ui.theme.BebasDisplayFamily
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.HighCardSurface
import com.example.ui.theme.LivePulseRed
import com.example.ui.theme.MatchGreen
import com.example.ui.theme.MutedText
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText
import com.example.ui.theme.SubtleBorder

fun fallbackDrawableFor(type: ContentType, seed: Int = 0): Int = when (type) {
    ContentType.LIVE_TV -> if (seed % 2 == 0) R.drawable.img_live_broadcast_1796656207098 else R.drawable.img_hero_cinema_1796656206437
    ContentType.MOVIE -> if (seed % 2 == 0) R.drawable.img_poster_movie_1796656211397 else R.drawable.img_hero_cinema_1796656206437
    ContentType.SERIES -> if (seed % 2 == 0) R.drawable.img_poster_series_1796656258693 else R.drawable.img_hero_cinema_1796656206437
}

@Composable
fun StreamFlixWordmark(
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 28.dp else 32.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(
                    Brush.linearGradient(
                        listOf(NetflixCrimson, Color(0xFF8B0008))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "S",
                fontFamily = BebasDisplayFamily,
                fontSize = if (compact) 22.sp else 25.sp,
                color = PureWhite
            )
        }
        if (!compact) {
            Text(
                text = "STREAMFLIX",
                fontFamily = BebasDisplayFamily,
                fontSize = 26.sp,
                letterSpacing = 2.sp,
                color = NetflixCrimson
            )
        }
    }
}

@Composable
fun ArtworkImage(
    url: String,
    fallbackRes: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    if (url.isBlank()) {
        Image(
            painter = painterResource(id = fallbackRes),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        SubcomposeAsyncImage(
            model = url,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
            loading = {
                Image(
                    painter = painterResource(id = fallbackRes),
                    contentDescription = null,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize()
                )
            },
            error = {
                Image(
                    painter = painterResource(id = fallbackRes),
                    contentDescription = null,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize()
                )
            }
        )
    }
}

@Composable
fun NetflixHeroBillboard(
    item: MediaItemEntity,
    isLocked: Boolean,
    isWideScreen: Boolean,
    onPlay: () -> Unit,
    onToggleWatchlist: () -> Unit,
    onOpenDetails: () -> Unit,
    onLaunchExternal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val heroHeight = if (isWideScreen) 430.dp else 460.dp
    val displayTitle = if (item.contentType == ContentType.SERIES && item.seriesName.isNotBlank()) {
        item.seriesName
    } else {
        item.title
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heroHeight)
            .background(ObsidianBlack)
    ) {
        ArtworkImage(
            url = item.logoUrl,
            fallbackRes = R.drawable.img_hero_cinema_1796656206437,
            contentDescription = displayTitle,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        // Cinematic bottom-to-top Netflix scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to ObsidianBlack.copy(alpha = 0.65f),
                            0.25f to Color.Transparent,
                            0.60f to ObsidianBlack.copy(alpha = 0.65f),
                            0.88f to ObsidianBlack.copy(alpha = 0.94f),
                            1.0f to ObsidianBlack
                        )
                    )
                )
        )

        // Left-to-right scrim on wide TV screens for crisp editorial text readability
        if (isWideScreen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.0f to ObsidianBlack.copy(alpha = 0.90f),
                                0.45f to ObsidianBlack.copy(alpha = 0.45f),
                                0.78f to Color.Transparent
                            )
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .align(if (isWideScreen) Alignment.BottomStart else Alignment.BottomCenter)
                .fillMaxWidth(if (isWideScreen) 0.58f else 1f)
                .padding(horizontal = if (isWideScreen) 32.dp else 20.dp, vertical = 20.dp),
            horizontalAlignment = if (isWideScreen) Alignment.Start else Alignment.CenterHorizontally
        ) {
            // Netflix-style "S SERIES / LIVE / FILM" overline
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "S",
                    fontFamily = BebasDisplayFamily,
                    fontSize = 20.sp,
                    color = NetflixCrimson
                )
                Text(
                    text = when (item.contentType) {
                        ContentType.LIVE_TV -> "LIVE BROADCAST"
                        ContentType.MOVIE -> "FEATURE FILM"
                        ContentType.SERIES -> "ORIGINAL SERIES"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = SilverText,
                    letterSpacing = 2.5.sp
                )
                if (item.contentType == ContentType.LIVE_TV) {
                    Surface(
                        color = LivePulseRed,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = "LIVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = displayTitle.uppercase(),
                style = if (isWideScreen) MaterialTheme.typography.displayLarge else MaterialTheme.typography.displayMedium,
                color = PureWhite,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Metadata row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "98% Match",
                    style = MaterialTheme.typography.labelMedium,
                    color = MatchGreen
                )
                if (item.year.isNotBlank()) {
                    Text(text = item.year, style = MaterialTheme.typography.labelMedium, color = SilverText)
                }
                Surface(
                    color = HighCardSurface.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, SubtleBorder)
                ) {
                    Text(
                        text = item.ratingLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = item.groupTitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = SilverText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = item.description,
                style = MaterialTheme.typography.bodyMedium,
                color = SilverText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Action Buttons row (Netflix signature crisp White Play button + Charcoal My List + External)
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HeroFocusButton(
                    text = if (isLocked) "Unlock & Play" else if (item.lastPositionMs > 0L) "Resume" else "Play",
                    icon = if (isLocked) Icons.Filled.Lock else Icons.Filled.PlayArrow,
                    isPrimary = true,
                    onClick = onPlay,
                    modifier = Modifier.testTag("hero_play_button")
                )

                HeroFocusButton(
                    text = if (item.isInWatchlist) "My List" else "My List",
                    icon = if (item.isInWatchlist) Icons.Filled.Check else Icons.Filled.Add,
                    isPrimary = false,
                    onClick = onToggleWatchlist,
                    modifier = Modifier.testTag("hero_watchlist_button")
                )

                HeroIconActionButton(
                    icon = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = "Open in external player",
                    onClick = onLaunchExternal,
                    modifier = Modifier.testTag("hero_external_button")
                )

                HeroIconActionButton(
                    icon = Icons.Filled.Info,
                    contentDescription = "More information",
                    onClick = onOpenDetails,
                    modifier = Modifier.testTag("hero_info_button")
                )
            }
        }
    }
}

@Composable
private fun HeroFocusButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isPrimary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.06f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "hero_btn_scale"
    )

    Button(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isPrimary) PureWhite else HighCardSurface.copy(alpha = 0.88f),
            contentColor = if (isPrimary) ObsidianBlack else PureWhite
        ),
        border = if (focused) BorderStroke(2.5.dp, NetflixCrimson) else null,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        modifier = modifier
            .scale(scale)
            .minimumInteractiveComponentSize()
            .onFocusChanged { focused = it.isFocused }
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
private fun HeroIconActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.1f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "hero_icon_scale"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = HighCardSurface.copy(alpha = 0.85f),
        border = BorderStroke(
            width = if (focused) 2.5.dp else 1.dp,
            color = if (focused) PureWhite else SubtleBorder
        ),
        modifier = modifier
            .scale(scale)
            .size(44.dp)
            .onFocusChanged { focused = it.isFocused }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = PureWhite,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun NetflixSwimlaneHeader(
    title: String,
    badge: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = PureWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (!badge.isNullOrBlank()) {
            Surface(
                color = ElevatedCardSurface,
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(1.dp, SubtleBorder)
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = SilverText,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
fun MediaPosterCard(
    item: MediaItemEntity,
    isLocked: Boolean,
    isWidescreen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    titleOverride: String? = null,
    subtitleOverride: String? = null,
    showProgress: Boolean = false,
    cardWidth: Dp = if (isWidescreen) 212.dp else 132.dp
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.07f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "card_focus_scale"
    )
    val aspect = if (isWidescreen) 16f / 9f else 2f / 3f
    val displayTitle = titleOverride ?: if (item.contentType == ContentType.SERIES && item.seriesName.isNotBlank()) {
        item.seriesName
    } else {
        item.title
    }

    Column(
        modifier = modifier
            .width(cardWidth)
            .zIndex(if (focused) 2f else 0f)
            .scale(scale)
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .focusable()
            .testTag("media_card_${item.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspect)
                .clip(RoundedCornerShape(8.dp))
                .background(ElevatedCardSurface)
                .border(
                    width = if (focused) 2.5.dp else 0.75.dp,
                    color = if (focused) PureWhite else SubtleBorder.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(8.dp)
                )
        ) {
            ArtworkImage(
                url = item.logoUrl,
                fallbackRes = fallbackDrawableFor(item.contentType, item.id.toInt()),
                contentDescription = displayTitle,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )

            // Bottom vignette for legibility
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to ObsidianBlack.copy(alpha = 0.25f),
                                0.45f to Color.Transparent,
                                1.0f to ObsidianBlack.copy(alpha = 0.88f)
                            )
                        )
                    )
            )

            // Top-left Crimson "S" monogram badge
            Text(
                text = "S",
                fontFamily = BebasDisplayFamily,
                fontSize = 16.sp,
                color = NetflixCrimson,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(horizontal = 7.dp, vertical = 4.dp)
            )

            // Top-right badge (LIVE / LOCKED / WATCHLIST)
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isLocked) {
                    Surface(
                        color = ObsidianBlack.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, NetflixCrimson)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Parental Locked",
                                tint = NetflixCrimson,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "PIN",
                                style = MaterialTheme.typography.labelSmall,
                                color = PureWhite
                            )
                        }
                    }
                } else if (item.contentType == ContentType.LIVE_TV) {
                    Surface(
                        color = LivePulseRed,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = "LIVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            // Title overlay inside card bottom
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = PureWhite,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitleOverride.isNullOrBlank()) {
                    Text(
                        text = subtitleOverride,
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (isWidescreen) {
                    Text(
                        text = item.groupTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Continue Watching Netflix Red Progress Bar
            if (showProgress && item.progressFraction > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.5.dp)
                        .background(PureWhite.copy(alpha = 0.25f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(item.progressFraction)
                            .background(NetflixCrimson)
                    )
                }
            }
        }
    }
}

@Composable
fun Top10LiveRow(
    items: List<MediaItemEntity>,
    isItemLocked: (MediaItemEntity) -> Boolean,
    onItemClick: (MediaItemEntity) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        itemsIndexed(items.take(10), key = { _, item -> "top10_${item.id}" }) { index, item ->
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy((-14).dp)
            ) {
                // Iconic Netflix Giant Stylized Rank Numeral
                Box(
                    modifier = Modifier
                        .padding(bottom = 2.dp)
                        .zIndex(0f)
                ) {
                    Text(
                        text = "${index + 1}",
                        style = TextStyle(
                            fontFamily = BebasDisplayFamily,
                            fontSize = 86.sp,
                            color = HighCardSurface,
                            drawStyle = Stroke(width = 6f)
                        )
                    )
                    Text(
                        text = "${index + 1}",
                        style = TextStyle(
                            fontFamily = BebasDisplayFamily,
                            fontSize = 86.sp,
                            color = ObsidianBlack.copy(alpha = 0.85f)
                        )
                    )
                }

                MediaPosterCard(
                    item = item,
                    isLocked = isItemLocked(item),
                    isWidescreen = false,
                    cardWidth = 118.dp,
                    onClick = { onItemClick(item) },
                    modifier = Modifier.zIndex(1f)
                )
            }
        }
    }
}

@Composable
fun ExternalPlayerChooserDialog(
    itemTitle: String,
    players: List<ExternalPlayerInfo>,
    onPlayBuiltIn: () -> Unit,
    onSelectExternal: (ExternalPlayerInfo) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CharcoalSurface,
            border = BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tv,
                        contentDescription = null,
                        tint = NetflixCrimson
                    )
                    Column {
                        Text(
                            text = "Choose Video Player",
                            style = MaterialTheme.typography.titleLarge,
                            color = PureWhite
                        )
                        Text(
                            text = itemTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Built-In ExoPlayer option
                Surface(
                    onClick = onPlayBuiltIn,
                    shape = RoundedCornerShape(10.dp),
                    color = NetflixCrimson.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, NetflixCrimson),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("choose_builtin_player")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = NetflixCrimson
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "StreamFlix Built-in Player",
                                style = MaterialTheme.typography.titleSmall,
                                color = PureWhite
                            )
                            Text(
                                text = "Media3 ExoPlayer · Resume progress · Remote HUD",
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText
                            )
                        }
                    }
                }

                // External Players list
                players.forEach { player ->
                    Surface(
                        onClick = { onSelectExternal(player) },
                        shape = RoundedCornerShape(10.dp),
                        color = ElevatedCardSurface,
                        border = BorderStroke(1.dp, SubtleBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("choose_external_${player.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                tint = if (player.isInstalled) PureWhite else MutedText,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = player.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PureWhite
                                )
                                Text(
                                    text = player.tagline,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                color = if (player.isInstalled) MatchGreen.copy(alpha = 0.16f) else HighCardSurface,
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = if (player.packageName == null) "AUTO" else if (player.isInstalled) "READY" else "FALLBACK",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (player.isInstalled) MatchGreen else MutedText,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = SilverText)
                    }
                }
            }
        }
    }
}

@Composable
fun ParentalPinDialog(
    title: String,
    subtitle: String,
    errorMessage: String?,
    onPinComplete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var enteredPin by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = CharcoalSurface,
            border = BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(NetflixCrimson.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = NetflixCrimson,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = PureWhite
                )

                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SilverText
                )

                // 4 PIN Dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(vertical = 6.dp)
                ) {
                    repeat(4) { index ->
                        val filled = index < enteredPin.length
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(ElevatedCardSurface)
                                .border(
                                    width = if (filled) 2.dp else 1.dp,
                                    color = if (errorMessage != null) NetflixCrimson else if (filled) PureWhite else SubtleBorder,
                                    shape = RoundedCornerShape(8.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (filled) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(PureWhite)
                                )
                            }
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = NetflixCrimson
                    )
                }

                // Numeric keypad (D-pad & touch friendly)
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("CLR", "0", "DEL")
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { key ->
                                Surface(
                                    onClick = {
                                        when (key) {
                                            "CLR" -> enteredPin = ""
                                            "DEL" -> if (enteredPin.isNotEmpty()) enteredPin = enteredPin.dropLast(1)
                                            else -> {
                                                if (enteredPin.length < 4) {
                                                    val next = enteredPin + key
                                                    enteredPin = next
                                                    if (next.length == 4) {
                                                        onPinComplete(next)
                                                        enteredPin = ""
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = ElevatedCardSurface,
                                    border = BorderStroke(1.dp, SubtleBorder),
                                    modifier = Modifier
                                        .size(width = 76.dp, height = 50.dp)
                                        .testTag("pin_key_$key")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (key == "DEL") {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                                contentDescription = "Delete digit",
                                                tint = SilverText,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        } else {
                                            Text(
                                                text = key,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (key == "CLR") SilverText else PureWhite
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onDismiss,
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Cancel", color = SilverText)
                }
            }
        }
    }
}
