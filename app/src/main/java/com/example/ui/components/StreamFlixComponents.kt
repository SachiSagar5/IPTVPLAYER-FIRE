package com.example.ui.components

import android.view.KeyEvent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import coil.request.ImageRequest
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
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 30.dp else 32.dp)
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
                fontSize = if (compact) 23.sp else 25.sp,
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
    contentScale: ContentScale = ContentScale.Crop,
    isChannelLogoStyle: Boolean = false
) {
    val context = LocalContext.current
    if (url.isBlank()) {
        Image(
            painter = painterResource(id = fallbackRes),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else if (isChannelLogoStyle) {
        // Live TV channel logos (M3U tvg-logo / Stalker logo) look crisp centered over a dimmed broadcast backdrop;
        // falls back cleanly to the dummy broadcast image if the logo URL fails to load.
        val imageRequest = remember(url) {
            ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .addHeader("User-Agent", "Mozilla/5.0 (Android TV; StreamFlix)")
                .build()
        }
        Box(modifier = modifier) {
            Image(
                painter = painterResource(id = fallbackRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBlack.copy(alpha = 0.58f))
            )
            SubcomposeAsyncImage(
                model = imageRequest,
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxSize()
                    .padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 46.dp),
                loading = {
                    Box(modifier = Modifier.fillMaxSize())
                },
                error = {
                    // Revert cleanly to full brightness dummy broadcast image on broken logo URL
                    Image(
                        painter = painterResource(id = fallbackRes),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            )
        }
    } else {
        val imageRequest = remember(url) {
            ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .addHeader("User-Agent", "Mozilla/5.0 (Android TV; StreamFlix)")
                .build()
        }
        SubcomposeAsyncImage(
            model = imageRequest,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
            loading = {
                Image(
                    painter = painterResource(id = fallbackRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            },
            error = {
                Image(
                    painter = painterResource(id = fallbackRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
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
    val heroHeight = if (isWideScreen) 420.dp else 460.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heroHeight)
            .background(ObsidianBlack)
    ) {
        // Silky Netflix Crossfade + Subtle Cinema Zoom on Spotlight Change
        AnimatedContent(
            targetState = item,
            transitionSpec = { NetflixSmoothMotion.heroCrossfadeSpec() },
            contentKey = { "${it.id}_${it.streamUrl}" },
            label = "hero_spotlight_crossfade",
            modifier = Modifier.fillMaxSize()
        ) { targetItem ->
            val displayTitle = if (targetItem.contentType == ContentType.SERIES && targetItem.seriesName.isNotBlank()) {
                targetItem.seriesName
            } else {
                targetItem.title
            }
            Box(modifier = Modifier.fillMaxSize()) {
                ArtworkImage(
                    url = targetItem.logoUrl,
                    fallbackRes = if (targetItem.contentType == ContentType.LIVE_TV) {
                        R.drawable.img_live_broadcast_1796656207098
                    } else {
                        R.drawable.img_hero_cinema_1796656206437
                    },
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
                                    0.0f to ObsidianBlack.copy(alpha = 0.60f),
                                    0.25f to Color.Transparent,
                                    0.58f to ObsidianBlack.copy(alpha = 0.65f),
                                    0.86f to ObsidianBlack.copy(alpha = 0.94f),
                                    1.0f to ObsidianBlack
                                )
                            )
                        )
                )

                // Left-to-right scrim on wide TV screens
                if (isWideScreen) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colorStops = arrayOf(
                                        0.0f to ObsidianBlack.copy(alpha = 0.92f),
                                        0.46f to ObsidianBlack.copy(alpha = 0.50f),
                                        0.80f to Color.Transparent
                                    )
                                )
                            )
                    )
                }
            }
        }

        val displayTitle = if (item.contentType == ContentType.SERIES && item.seriesName.isNotBlank()) {
            item.seriesName
        } else {
            item.title
        }

        Column(
            modifier = Modifier
                .align(if (isWideScreen) Alignment.BottomStart else Alignment.BottomCenter)
                .fillMaxWidth(if (isWideScreen) 0.62f else 1f)
                .padding(horizontal = if (isWideScreen) 32.dp else 20.dp, vertical = 20.dp),
            horizontalAlignment = if (isWideScreen) Alignment.Start else Alignment.CenterHorizontally
        ) {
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
                    Surface(color = LivePulseRed, shape = RoundedCornerShape(4.dp)) {
                        Text(
                            text = "LIVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (item.isStalkerDynamicLink) {
                    Surface(
                        color = HighCardSurface.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, NetflixCrimson.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = "STALKER",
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
                    text = "My List",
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
        targetValue = if (focused) 1.09f else 1f,
        animationSpec = NetflixSmoothMotion.bounceSpring(),
        label = "hero_btn_scale"
    )
    val elev by animateDpAsState(
        targetValue = if (focused) 14.dp else 0.dp,
        animationSpec = NetflixSmoothMotion.focusSpring(),
        label = "hero_btn_elev"
    )

    Button(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isPrimary) PureWhite else HighCardSurface.copy(alpha = 0.88f),
            contentColor = if (isPrimary) ObsidianBlack else PureWhite
        ),
        border = if (focused) BorderStroke(2.5.dp, if (isPrimary) NetflixCrimson else PureWhite) else null,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        modifier = modifier
            .zIndex(if (focused) 3f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                shadowElevation = elev.toPx()
                spotShadowColor = NetflixCrimson
            }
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
        targetValue = if (focused) 1.14f else 1f,
        animationSpec = NetflixSmoothMotion.bounceSpring(),
        label = "hero_icon_scale"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = if (focused) NetflixCrimson else HighCardSurface.copy(alpha = 0.85f),
        border = BorderStroke(
            width = if (focused) 2.5.dp else 1.dp,
            color = if (focused) PureWhite else SubtleBorder
        ),
        modifier = modifier
            .zIndex(if (focused) 3f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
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
            .padding(horizontal = 24.dp, vertical = 8.dp),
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
    onFocused: (() -> Unit)? = null,
    titleOverride: String? = null,
    subtitleOverride: String? = null,
    showProgress: Boolean = false,
    cardWidth: Dp = if (isWidescreen) 216.dp else 136.dp
) {
    val aspect = if (isWidescreen) 16f / 9f else 2f / 3f
    val displayTitle = titleOverride ?: if (item.contentType == ContentType.SERIES && item.seriesName.isNotBlank()) {
        item.seriesName
    } else {
        item.title
    }

    Box(
        modifier = modifier
            .width(cardWidth)
            .aspectRatio(aspect)
            .netflixTvFocusable(
                shape = RoundedCornerShape(8.dp),
                focusedScale = 1.09f,
                focusedBorderWidth = 2.5.dp,
                onFocused = onFocused,
                onClick = onClick
            )
            .background(ElevatedCardSurface)
            .testTag("media_card_${item.id}")
    ) {
        ArtworkImage(
            url = item.logoUrl,
            fallbackRes = fallbackDrawableFor(item.contentType, item.id.toInt()),
            contentDescription = displayTitle,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            isChannelLogoStyle = item.contentType == ContentType.LIVE_TV
        )

        // Deep cinematic bottom vignette so movie/series/channel name is ALWAYS clearly legible on every card
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to ObsidianBlack.copy(alpha = 0.28f),
                            0.38f to Color.Transparent,
                            0.72f to ObsidianBlack.copy(alpha = 0.72f),
                            1.0f to ObsidianBlack.copy(alpha = 0.96f)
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

        // Top-right badge (LIVE / LOCKED)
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
                Surface(color = LivePulseRed, shape = RoundedCornerShape(4.dp)) {
                    Text(
                        text = if (item.channelNumber > 0) "CH ${item.channelNumber}" else "LIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
        }

        // Always-visible Movie / Series / Channel Name + Subtitle overlay at card bottom
        val cardSubtitle = subtitleOverride?.takeIf { it.isNotBlank() }
            ?: when (item.contentType) {
                ContentType.LIVE_TV -> item.groupTitle
                ContentType.MOVIE -> listOf(item.year, item.groupTitle).filter { it.isNotBlank() }.joinToString(" · ")
                ContentType.SERIES -> item.groupTitle
            }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 9.dp)
        ) {
            Text(
                text = displayTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = PureWhite,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (cardSubtitle.isNotBlank()) {
                Text(
                    text = cardSubtitle,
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

@Composable
fun Top10LiveRow(
    items: List<MediaItemEntity>,
    isItemLocked: (MediaItemEntity) -> Boolean,
    onItemClick: (MediaItemEntity) -> Unit,
    onItemFocused: ((MediaItemEntity) -> Unit)? = null
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        itemsIndexed(items.take(10), key = { _, item -> "top10_${item.id}" }) { index, item ->
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy((-14).dp)
            ) {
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
                    cardWidth = 122.dp,
                    onFocused = { onItemFocused?.invoke(item) },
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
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

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .netflixTvFocusable(
                            shape = RoundedCornerShape(10.dp),
                            focusedScale = 1.03f,
                            unfocusedBorderColor = NetflixCrimson,
                            onClick = onPlayBuiltIn
                        )
                        .background(NetflixCrimson.copy(alpha = 0.16f))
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
                                text = "Media3 ExoPlayer · Remote Channel Zapping · Resume",
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText
                            )
                        }
                    }
                }

                players.forEach { player ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .netflixTvFocusable(
                                shape = RoundedCornerShape(10.dp),
                                focusedScale = 1.03f,
                                onClick = { onSelectExternal(player) }
                            )
                            .background(ElevatedCardSurface)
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

    val handleDigit: (String) -> Unit = { digit ->
        if (enteredPin.length < 4) {
            val next = enteredPin + digit
            enteredPin = next
            if (next.length == 4) {
                onPinComplete(next)
                enteredPin = ""
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = CharcoalSurface,
            border = BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier
                .fillMaxWidth()
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                        val code = keyEvent.nativeKeyEvent.keyCode
                        when {
                            code in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> {
                                handleDigit((code - KeyEvent.KEYCODE_0).toString())
                                true
                            }

                            code == KeyEvent.KEYCODE_DEL -> {
                                if (enteredPin.isNotEmpty()) enteredPin = enteredPin.dropLast(1)
                                true
                            }

                            else -> false
                        }
                    } else {
                        false
                    }
                }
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
                                Box(
                                    modifier = Modifier
                                        .size(width = 78.dp, height = 50.dp)
                                        .netflixTvFocusable(
                                            shape = RoundedCornerShape(10.dp),
                                            focusedScale = 1.1f,
                                            onClick = {
                                                when (key) {
                                                    "CLR" -> enteredPin = ""
                                                    "DEL" -> if (enteredPin.isNotEmpty()) enteredPin = enteredPin.dropLast(1)
                                                    else -> handleDigit(key)
                                                }
                                            }
                                        )
                                        .background(ElevatedCardSurface)
                                        .testTag("pin_key_$key"),
                                    contentAlignment = Alignment.Center
                                ) {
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
