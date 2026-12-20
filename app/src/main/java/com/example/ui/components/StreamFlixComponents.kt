package com.example.ui.components

import android.view.KeyEvent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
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
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.data.model.ContentType
import com.example.data.model.ExternalPlayerInfo
import com.example.data.model.MediaItemEntity
import com.example.ui.theme.OutfitDisplayFamily
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GoldAccent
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
    compact: Boolean = false,
    mini: Boolean = false,
    textOnly: Boolean = false
) {
    val badgeSize = when {
        mini -> 24.dp
        compact -> 30.dp
        else -> 32.dp
    }
    val badgeFontSize = when {
        mini -> 17.sp
        compact -> 23.sp
        else -> 25.sp
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (mini) 6.dp else 8.dp)
    ) {
        if (!textOnly) {
            Box(
                modifier = Modifier
                    .size(badgeSize)
                    .clip(RoundedCornerShape(if (mini) 5.dp else 6.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(NetflixCrimson, Color(0xFF8B0008))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "S",
                    fontFamily = OutfitDisplayFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = badgeFontSize,
                    color = PureWhite
                )
            }
        }
        if (!compact) {
            Text(
                text = "STREAMFLIX",
                fontFamily = OutfitDisplayFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = when {
                    textOnly -> 21.sp
                    mini -> 17.sp
                    else -> 22.sp
                },
                letterSpacing = when {
                    textOnly -> 2.4.sp
                    mini -> 1.5.sp
                    else -> 2.0.sp
                },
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
    isChannelLogoStyle: Boolean = false,
    maxDecodeWidthPx: Int = 480,
    maxDecodeHeightPx: Int = 360
) {
    val context = LocalContext.current
    val fallbackPainter = painterResource(id = fallbackRes)
    if (url.isBlank()) {
        Image(
            painter = fallbackPainter,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else if (isChannelLogoStyle) {
        var isImageLoading by remember(url) { mutableStateOf(true) }
        val imageRequest = remember(url, maxDecodeWidthPx, maxDecodeHeightPx) {
            ImageRequest.Builder(context)
                .data(url)
                .size(maxDecodeWidthPx, maxDecodeHeightPx)
                .precision(Precision.INEXACT)
                .allowRgb565(true)
                .crossfade(120)
                .addHeader("User-Agent", "Mozilla/5.0 (Android TV; StreamFlix)")
                .build()
        }
        Box(modifier = modifier) {
            Image(
                painter = fallbackPainter,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBlack.copy(alpha = 0.58f))
            )
            if (isImageLoading) {
                ShimmerBox(
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxSize()
                        .padding(start = 26.dp, end = 26.dp, top = 26.dp, bottom = 50.dp)
                )
            }
            AsyncImage(
                model = imageRequest,
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                onLoading = { isImageLoading = true },
                onSuccess = { isImageLoading = false },
                onError = { isImageLoading = false },
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxSize()
                    .padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 46.dp)
            )
        }
    } else {
        var isImageLoading by remember(url) { mutableStateOf(true) }
        val imageRequest = remember(url, maxDecodeWidthPx, maxDecodeHeightPx) {
            ImageRequest.Builder(context)
                .data(url)
                .size(maxDecodeWidthPx, maxDecodeHeightPx)
                .precision(Precision.INEXACT)
                .allowRgb565(true)
                .crossfade(120)
                .addHeader("User-Agent", "Mozilla/5.0 (Android TV; StreamFlix)")
                .build()
        }
        Box(modifier = modifier) {
            AsyncImage(
                model = imageRequest,
                contentDescription = contentDescription,
                placeholder = fallbackPainter,
                error = fallbackPainter,
                fallback = fallbackPainter,
                contentScale = contentScale,
                onLoading = { isImageLoading = true },
                onSuccess = { isImageLoading = false },
                onError = { isImageLoading = false },
                modifier = Modifier.fillMaxSize()
            )
            if (isImageLoading) {
                ShimmerBox(
                    shape = RoundedCornerShape(0.dp),
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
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
    modifier: Modifier = Modifier,
    heroHeight: Dp = if (isWideScreen) 480.dp else 460.dp,
    spotlightPreviews: List<MediaItemEntity> = emptyList(),
    spotlightLabel: String = "Featured",
    onPreviewFocused: (MediaItemEntity) -> Unit = {},
    onPreviewClick: (MediaItemEntity) -> Unit = {},
    topOverlay: (@Composable () -> Unit)? = null
) {
    val frameShape = RoundedCornerShape(if (isWideScreen) 14.dp else 0.dp)
    val crimsonFrameBrush = remember {
        Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to Color(0xFF2B1216),
                0.28f to Color(0xFF1A0E12),
                0.55f to NetflixCrimson.copy(alpha = 0.85f),
                0.76f to Color(0xFF280B10),
                1.0f to NetflixCrimson
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A0B12), ObsidianBlack)
                )
            )
            .padding(
                horizontal = if (isWideScreen) 14.dp else 0.dp,
                vertical = if (isWideScreen) 10.dp else 0.dp
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(heroHeight)
                .clip(frameShape)
                .then(
                    if (isWideScreen) {
                        Modifier.border(
                            width = 1.8.dp,
                            brush = crimsonFrameBrush,
                            shape = frameShape
                        )
                    } else {
                        Modifier
                    }
                )
                .background(ObsidianBlack)
        ) {
            // 1. Full-Bleed Artwork Backdrop with Smooth Crossfade
            AnimatedContent(
                targetState = item,
                transitionSpec = { NetflixSmoothMotion.heroCrossfadeSpec() },
                contentKey = { "${it.id}_${it.streamUrl}" },
                label = "hero_spotlight_crossfade",
                modifier = Modifier.fillMaxSize()
            ) { targetItem ->
                val targetTitle = if (targetItem.contentType == ContentType.SERIES && targetItem.seriesName.isNotBlank()) {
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
                        contentDescription = targetTitle,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        maxDecodeWidthPx = 1280,
                        maxDecodeHeightPx = 720
                    )

                    // Top subtle scrim for floating navigation legibility
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color(0xFF05060A).copy(alpha = 0.62f),
                                        0.20f to Color.Transparent,
                                        0.68f to Color.Transparent,
                                        0.90f to ObsidianBlack.copy(alpha = 0.78f),
                                        1.0f to ObsidianBlack.copy(alpha = 0.94f)
                                    )
                                )
                            )
                    )

                    // Right-side dark editorial vignette on wide/TV (keeps left artwork vivid & open)
                    if (isWideScreen) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colorStops = arrayOf(
                                            0.0f to Color.Transparent,
                                            0.34f to ObsidianBlack.copy(alpha = 0.14f),
                                            0.54f to ObsidianBlack.copy(alpha = 0.76f),
                                            0.76f to Color(0xFF050508).copy(alpha = 0.93f),
                                            1.0f to Color(0xFF040407)
                                        )
                                    )
                                )
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0.0f to Color.Transparent,
                                            0.35f to ObsidianBlack.copy(alpha = 0.35f),
                                            0.68f to ObsidianBlack.copy(alpha = 0.86f),
                                            1.0f to ObsidianBlack
                                        )
                                    )
                                )
                        )
                    }
                }
            }

            // 2. Floating Top Navigation Bar Slot (inside hero frame)
            if (topOverlay != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .zIndex(4f)
                ) {
                    topOverlay()
                }
            }

            val displayTitle = if (item.contentType == ContentType.SERIES && item.seriesName.isNotBlank()) {
                item.seriesName
            } else {
                item.title
            }

            val isCompactHero = isWideScreen && heroHeight <= 330.dp

            val titleLetterSpacing = when {
                isCompactHero && displayTitle.length <= 10 -> 5.sp
                isCompactHero && displayTitle.length <= 18 -> 2.4.sp
                isCompactHero -> 0.8.sp
                displayTitle.length <= 10 -> 8.sp
                displayTitle.length <= 18 -> 3.5.sp
                else -> 1.2.sp
            }
            val titleFontSize = when {
                !isWideScreen -> if (displayTitle.length <= 14) 30.sp else 23.sp
                isCompactHero && displayTitle.length <= 10 -> 28.sp
                isCompactHero && displayTitle.length <= 20 -> 23.sp
                isCompactHero -> 19.sp
                displayTitle.length <= 10 -> 44.sp
                displayTitle.length <= 20 -> 34.sp
                else -> 26.sp
            }

            val metadataLine = remember(item) {
                buildList {
                    if (item.contentType == ContentType.LIVE_TV) {
                        add("LIVE")
                    } else if (item.year.isNotBlank()) {
                        add(item.year)
                    }
                    if (item.groupTitle.isNotBlank()) {
                        add(item.groupTitle)
                    }
                    if (item.ratingLabel.isNotBlank()) {
                        add(item.ratingLabel)
                    }
                    if (item.durationMs > 0L) {
                        val mins = (item.durationMs / 60_000L).toInt()
                        if (mins >= 60) {
                            val hrs = mins / 60
                            val rem = mins % 60
                            add(if (rem > 0) "${hrs}h ${rem}m" else "${hrs} hours")
                        } else if (mins > 0) {
                            add("${mins} min")
                        }
                    }
                }.joinToString("  ·  ")
            }

            val ctaTopLine = when {
                isLocked -> "Unlock"
                item.lastPositionMs > 0L -> "Resume"
                else -> "Watch"
            }
            val ctaBottomLine = when {
                isLocked -> "& Play"
                item.contentType == ContentType.LIVE_TV -> "Live TV"
                item.contentType == ContentType.SERIES -> "the Series"
                else -> "the Movie"
            }

            if (isWideScreen) {
                // 3A. Wide / TV Right-Side Editorial Stack (mirrors reference Mulan layout)
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxWidth(0.47f)
                        .padding(
                            top = if (topOverlay != null) {
                                if (isCompactHero) 40.dp else 46.dp
                            } else {
                                14.dp
                            },
                            end = 32.dp,
                            bottom = if (isCompactHero) 12.dp else 22.dp
                        ),
                    horizontalAlignment = Alignment.Start
                ) {
                    val heroEyebrowLabel = when (item.contentType) {
                        ContentType.LIVE_TV -> "FEATURED LIVE"
                        ContentType.SERIES -> "FEATURED SERIES"
                        ContentType.MOVIE -> "FEATURED MOVIE"
                    }

                    // Frosted glass eyebrow badge
                    Surface(
                        color = GlassSurface,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (item.contentType == ContentType.LIVE_TV) {
                                LivePulseRed.copy(alpha = 0.55f)
                            } else {
                                GlassBorder
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (item.contentType == ContentType.LIVE_TV) LivePulseRed else CrimsonBright
                                    )
                            )
                            Text(
                                text = heroEyebrowLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp
                                ),
                                color = PureWhite.copy(alpha = 0.92f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(if (isCompactHero) 6.dp else 10.dp))

                    // Wide-tracked uppercase display title
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = displayTitle.uppercase(),
                            fontSize = titleFontSize,
                            lineHeight = titleFontSize * 1.08f,
                            letterSpacing = titleLetterSpacing,
                            fontWeight = FontWeight.ExtraBold,
                            color = PureWhite,
                            maxLines = if (isCompactHero) 1 else 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(if (isCompactHero) 5.dp else 10.dp))

                    Text(
                        text = item.description.ifBlank {
                            "Stream ${displayTitle} in crisp HD with instant playback and multi-audio support on StreamFlix."
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = if (isCompactHero) 12.sp else 13.sp,
                            lineHeight = if (isCompactHero) 16.sp else 19.sp
                        ),
                        color = PureWhite.copy(alpha = 0.82f),
                        maxLines = if (isCompactHero) 2 else 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(if (isCompactHero) 6.dp else 12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (item.contentType == ContentType.LIVE_TV) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(LivePulseRed)
                            )
                        }
                        Text(
                            text = metadataLine,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Medium
                            ),
                            color = PureWhite.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(if (isCompactHero) 10.dp else 18.dp))

                    // Iconic Glowing Circular Crimson Play CTA + Minimal Glass Utility Icons
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        HeroCirclePlayCta(
                            topLine = ctaTopLine,
                            bottomLine = ctaBottomLine,
                            isLocked = isLocked,
                            onClick = onPlay,
                            modifier = Modifier.testTag("hero_play_button")
                        )

                        Spacer(modifier = Modifier.width(4.dp))

                        HeroCircleIconAction(
                            icon = if (item.isInWatchlist) Icons.Filled.Check else Icons.Filled.Add,
                            contentDescription = if (item.isInWatchlist) "In My List" else "Add to My List",
                            isActive = item.isInWatchlist,
                            onClick = onToggleWatchlist,
                            modifier = Modifier.testTag("hero_watchlist_button")
                        )

                        HeroCircleIconAction(
                            icon = StreamFlixIcons.OpenInNew,
                            contentDescription = "Open in external player",
                            onClick = onLaunchExternal,
                            modifier = Modifier.testTag("hero_external_button")
                        )

                        HeroCircleIconAction(
                            icon = Icons.Filled.Info,
                            contentDescription = "More information",
                            onClick = onOpenDetails,
                            modifier = Modifier.testTag("hero_info_button")
                        )
                    }
                }

                // 3B. Bottom-Left Spotlight Preview Thumbnails Strip (like "Trailers" in reference)
                if (spotlightPreviews.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth(0.50f)
                            .padding(
                                start = 24.dp,
                                bottom = if (isCompactHero) 12.dp else 20.dp
                            ),
                        verticalArrangement = Arrangement.spacedBy(if (isCompactHero) 5.dp else 7.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            spotlightPreviews.take(3).forEach { preview ->
                                HeroPreviewThumbCard(
                                    item = preview,
                                    isActive = preview.id == item.id,
                                    width = if (isCompactHero) 94.dp else 108.dp,
                                    height = if (isCompactHero) 52.dp else 60.dp,
                                    onFocused = { onPreviewFocused(preview) },
                                    onClick = { onPreviewClick(preview) }
                                )
                            }
                        }
                        Text(
                            text = spotlightLabel,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.4.sp
                            ),
                            color = PureWhite.copy(alpha = 0.92f)
                        )
                    }
                }
            } else {
                // 3C. Phone / Compact Adaptive Layout in the same Editorial Style
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val mobileEyebrow = when (item.contentType) {
                        ContentType.LIVE_TV -> "FEATURED LIVE"
                        ContentType.SERIES -> "FEATURED SERIES"
                        ContentType.MOVIE -> "FEATURED MOVIE"
                    }

                    Surface(
                        color = GlassSurface,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(
                            1.dp,
                            if (item.contentType == ContentType.LIVE_TV) LivePulseRed.copy(alpha = 0.55f) else GlassBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (item.contentType == ContentType.LIVE_TV) LivePulseRed else CrimsonBright
                                    )
                            )
                            Text(
                                text = mobileEyebrow,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.1.sp
                                ),
                                color = PureWhite.copy(alpha = 0.92f)
                            )
                        }
                    }

                    Text(
                        text = displayTitle.uppercase(),
                        fontSize = titleFontSize,
                        lineHeight = titleFontSize * 1.08f,
                        letterSpacing = titleLetterSpacing,
                        fontWeight = FontWeight.ExtraBold,
                        color = PureWhite,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = item.description.ifBlank {
                            "Stream ${displayTitle} in crisp HD with multi-audio support."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite.copy(alpha = 0.82f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (item.contentType == ContentType.LIVE_TV) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(LivePulseRed)
                            )
                        }
                        Text(
                            text = metadataLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HeroCirclePlayCta(
                            topLine = ctaTopLine,
                            bottomLine = ctaBottomLine,
                            isLocked = isLocked,
                            onClick = onPlay,
                            modifier = Modifier.testTag("hero_play_button")
                        )

                        Spacer(modifier = Modifier.weight(1f))

                        HeroCircleIconAction(
                            icon = if (item.isInWatchlist) Icons.Filled.Check else Icons.Filled.Add,
                            contentDescription = if (item.isInWatchlist) "In My List" else "Add to My List",
                            isActive = item.isInWatchlist,
                            onClick = onToggleWatchlist,
                            modifier = Modifier.testTag("hero_watchlist_button")
                        )

                        HeroCircleIconAction(
                            icon = StreamFlixIcons.OpenInNew,
                            contentDescription = "Open in external player",
                            onClick = onLaunchExternal,
                            modifier = Modifier.testTag("hero_external_button")
                        )

                        HeroCircleIconAction(
                            icon = Icons.Filled.Info,
                            contentDescription = "More information",
                            onClick = onOpenDetails,
                            modifier = Modifier.testTag("hero_info_button")
                        )
                    }

                    if (spotlightPreviews.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            spotlightPreviews.take(3).forEach { preview ->
                                HeroPreviewThumbCard(
                                    item = preview,
                                    isActive = preview.id == item.id,
                                    width = 96.dp,
                                    height = 54.dp,
                                    onFocused = { onPreviewFocused(preview) },
                                    onClick = { onPreviewClick(preview) }
                                )
                            }
                        }
                        Text(
                            text = spotlightLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = PureWhite.copy(alpha = 0.88f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroCirclePlayCta(
    topLine: String,
    bottomLine: String,
    isLocked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.08f else 1f,
        animationSpec = NetflixSmoothMotion.bounceSpring(),
        label = "hero_play_cta_scale"
    )
    val elev by animateDpAsState(
        targetValue = if (focused) 16.dp else 6.dp,
        animationSpec = NetflixSmoothMotion.focusSpring(),
        label = "hero_play_cta_elev"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (focused) PureWhite.copy(alpha = 0.16f) else GlassSurface.copy(alpha = 0.72f),
        border = BorderStroke(
            width = if (focused) 1.6.dp else 1.dp,
            color = if (focused) PureWhite.copy(alpha = 0.90f) else GlassBorder
        ),
        modifier = modifier
            .zIndex(if (focused) 3f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { focused = it.isFocused }
    ) {
        Row(
            modifier = Modifier.padding(end = 16.dp, top = 4.dp, bottom = 4.dp, start = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .graphicsLayer {
                        shadowElevation = elev.toPx()
                        shape = CircleShape
                        clip = false
                        spotShadowColor = NetflixCrimson
                        ambientShadowColor = NetflixCrimson
                    }
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(CrimsonBright, NetflixCrimson, CrimsonDeep)
                        )
                    )
                    .border(
                        width = if (focused) 2.dp else 1.dp,
                        color = if (focused) PureWhite else PureWhite.copy(alpha = 0.25f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isLocked) Icons.Filled.Lock else Icons.Filled.PlayArrow,
                    contentDescription = "$topLine $bottomLine",
                    tint = PureWhite,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = topLine,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    ),
                    color = PureWhite
                )
                Text(
                    text = bottomLine,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.5.sp
                    ),
                    color = SilverText
                )
            }
        }
    }
}

@Composable
private fun HeroCircleIconAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = false
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.14f else 1f,
        animationSpec = NetflixSmoothMotion.bounceSpring(),
        label = "hero_circle_icon_scale"
    )

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = when {
            focused -> NetflixCrimson
            isActive -> NetflixCrimson.copy(alpha = 0.28f)
            else -> GlassSurface
        },
        border = BorderStroke(
            width = if (focused) 2.dp else 1.dp,
            color = when {
                focused -> PureWhite
                isActive -> CrimsonBright.copy(alpha = 0.72f)
                else -> GlassBorder
            }
        ),
        modifier = modifier
            .zIndex(if (focused) 3f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .size(40.dp)
            .onFocusChanged { focused = it.isFocused }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = PureWhite,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun HeroPreviewThumbCard(
    item: MediaItemEntity,
    isActive: Boolean,
    width: Dp,
    height: Dp,
    onFocused: () -> Unit,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.08f else 1f,
        animationSpec = NetflixSmoothMotion.bounceSpring(),
        label = "hero_thumb_scale"
    )
    val thumbShape = RoundedCornerShape(10.dp)

    Surface(
        onClick = onClick,
        shape = thumbShape,
        color = ElevatedCardSurface,
        border = BorderStroke(
            width = if (focused) 2.dp else if (isActive) 1.5.dp else 1.dp,
            color = when {
                focused -> PureWhite
                isActive -> NetflixCrimson
                else -> PureWhite.copy(alpha = 0.18f)
            }
        ),
        modifier = Modifier
            .size(width = width, height = height)
            .zIndex(if (focused) 3f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            ArtworkImage(
                url = item.logoUrl,
                fallbackRes = fallbackDrawableFor(item.contentType, item.id.toInt()),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                maxDecodeWidthPx = 240,
                maxDecodeHeightPx = 140,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, ObsidianBlack.copy(alpha = 0.65f))
                        )
                    )
            )
            Text(
                text = if (item.contentType == ContentType.SERIES && item.seriesName.isNotBlank()) {
                    item.seriesName
                } else {
                    item.title
                },
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                color = PureWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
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
        Box(
            modifier = Modifier
                .width(3.5.dp)
                .height(20.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(CrimsonBright, NetflixCrimson, CrimsonDeep)
                    )
                )
        )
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
                color = GlassSurface,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, GlassBorder)
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp
                    ),
                    color = SilverText,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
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
    rowGroupTitle: String? = null,
    showProgress: Boolean = false,
    isFavorite: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    cardWidth: Dp = if (isWidescreen) 248.dp else 168.dp
) {
    val aspect = if (isWidescreen) 16f / 9f else 2f / 3f
    val rawTitle = titleOverride ?: if (item.contentType == ContentType.SERIES && item.seriesName.isNotBlank()) {
        item.seriesName
    } else {
        item.title
    }
    val cleaned = remember(rawTitle) { CinemaDisplayHelper.sanitizeMediaDisplayTitle(rawTitle) }
    val isLiveLike = remember(item.contentType, item.title, item.groupTitle) {
        CinemaDisplayHelper.is24x7Channel(item)
    }
    val qualityBadge = remember(item) { CinemaDisplayHelper.extractQualityBadge(item) }
    val cardSubtitle = remember(item, rowGroupTitle, subtitleOverride) {
        CinemaDisplayHelper.buildCinemaCardSubtitle(
            item = item,
            rowGroupTitle = rowGroupTitle,
            subtitleOverride = subtitleOverride
        )
    }
    val cardShape = RoundedCornerShape(12.dp)

    Box(
        modifier = modifier
            .width(cardWidth)
            .aspectRatio(aspect)
            .netflixTvFocusable(
                shape = cardShape,
                focusedScale = 1.06f,
                focusedBorderWidth = 2.dp,
                focusedBorderColor = PureWhite,
                unfocusedBorderColor = GlassBorder,
                onFocused = onFocused,
                onClick = onClick
            )
            .background(ElevatedCardSurface)
            .testTag("media_card_${item.id}")
    ) {
        CinemaPosterImage(
            url = item.logoUrl,
            title = cleaned.displayTitle,
            seedKey = "${item.id}_${cleaned.displayTitle}",
            isWidescreen = isWidescreen,
            badge = cleaned.prefixBadge ?: qualityBadge.takeIf { it.startsWith("4K") },
            isChannelLogoStyle = item.contentType == ContentType.LIVE_TV,
            maxDecodeWidthPx = if (isWidescreen) 520 else 360,
            maxDecodeHeightPx = if (isWidescreen) 292 else 540,
            modifier = Modifier.fillMaxSize()
        )

        // Subtle bottom cinematic scrim cached per card size for zero-allocation scrolling
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val scrim = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.48f to Color.Transparent,
                            0.74f to ObsidianBlack.copy(alpha = 0.68f),
                            1.0f to ObsidianBlack.copy(alpha = 0.94f)
                        )
                    )
                    onDrawBehind { drawRect(scrim) }
                }
        )

        // Subtle top-left prefix badge (only when a messy IPTV prefix was stripped, e.g. EN / 24/7)
        val topLeftBadge = cleaned.prefixBadge?.takeUnless { it.equals("24/7", ignoreCase = true) && isLiveLike }
        if (!topLeftBadge.isNullOrBlank() && item.logoUrl.isNotBlank()) {
            Surface(
                color = ObsidianBlack.copy(alpha = 0.72f),
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(7.dp)
            ) {
                Text(
                    text = topLeftBadge,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.4.sp
                    ),
                    color = PureWhite.copy(alpha = 0.88f),
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }

        // Top-right badge (LOCKED / Favorite star / LIVE for Live TV & 24/7 movie channels)
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(7.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isLocked) {
                Surface(
                    color = ObsidianBlack.copy(alpha = 0.86f),
                    shape = RoundedCornerShape(5.dp),
                    border = BorderStroke(1.dp, NetflixCrimson)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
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
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = PureWhite
                        )
                    }
                }
            } else if (isLiveLike) {
                if (item.contentType == ContentType.LIVE_TV && (onToggleFavorite != null || isFavorite)) {
                    Surface(
                        color = ObsidianBlack.copy(alpha = 0.72f),
                        shape = CircleShape,
                        border = BorderStroke(
                            1.dp,
                            if (isFavorite) GoldAccent else PureWhite.copy(alpha = 0.24f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(28.dp)
                            .focusProperties { canFocus = false }
                            .then(
                                if (onToggleFavorite != null) {
                                    Modifier.clickable(onClick = onToggleFavorite)
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isFavorite) StreamFlixIcons.Star else StreamFlixIcons.StarOutline,
                                contentDescription = if (isFavorite) "Remove favorite channel" else "Add favorite channel",
                                tint = if (isFavorite) GoldAccent else PureWhite.copy(alpha = 0.85f),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
                Surface(
                    color = LivePulseRed,
                    shape = RoundedCornerShape(5.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(PureWhite)
                        )
                        Text(
                            text = "LIVE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                letterSpacing = 0.5.sp
                            ),
                            color = PureWhite
                        )
                    }
                }
            }
        }

        // Clean bottom title + max 1-line non-redundant subtitle (Year · Quality or Resume)
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 10.dp, end = 10.dp, bottom = if (showProgress && item.progressFraction > 0.01f) 12.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = cleaned.displayTitle,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = PureWhite,
                maxLines = if (isWidescreen) 1 else 2,
                overflow = TextOverflow.Ellipsis
            )
            if (cardSubtitle.isNotBlank()) {
                Text(
                    text = cardSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = SilverText.copy(alpha = 0.86f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Continue Watching thin cinema-red progress bar at bottom edge
        if (showProgress && item.progressFraction > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .background(PureWhite.copy(alpha = 0.22f))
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

/**
 * Registers a stable [FocusRequester] for a card key while composed so TV D-pad focus can be
 * restored directly back to the previously navigated card after returning from the video player
 * or detail overlay.
 */
@Composable
fun rememberRegisteredFocusRequester(
    key: String,
    registry: MutableMap<String, FocusRequester>
): FocusRequester {
    val requester = remember(key) { FocusRequester() }
    DisposableEffect(key, requester) {
        registry[key] = requester
        onDispose {
            if (registry[key] === requester) {
                registry.remove(key)
            }
        }
    }
    return requester
}

@Composable
fun Top10LiveRow(
    items: List<MediaItemEntity>,
    isItemLocked: (MediaItemEntity) -> Boolean,
    onItemClick: (MediaItemEntity) -> Unit,
    onItemFocused: ((MediaItemEntity) -> Unit)? = null,
    cardModifier: @Composable (MediaItemEntity) -> Modifier = { Modifier }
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
                val rankStrokeBrush = remember {
                    Brush.verticalGradient(
                        listOf(
                            PureWhite.copy(alpha = 0.78f),
                            SilverText.copy(alpha = 0.48f),
                            NetflixCrimson.copy(alpha = 0.68f)
                        )
                    )
                }
                Box(
                    modifier = Modifier
                        .padding(bottom = 2.dp)
                        .zIndex(0f)
                ) {
                    Text(
                        text = "${index + 1}",
                        style = TextStyle(
                            fontFamily = OutfitDisplayFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 84.sp,
                            brush = rankStrokeBrush,
                            drawStyle = Stroke(width = 7f)
                        )
                    )
                    Text(
                        text = "${index + 1}",
                        style = TextStyle(
                            fontFamily = OutfitDisplayFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 84.sp,
                            color = ObsidianBlack.copy(alpha = 0.90f)
                        )
                    )
                }

                MediaPosterCard(
                    item = item,
                    isLocked = isItemLocked(item),
                    isWidescreen = false,
                    cardWidth = 148.dp,
                    onFocused = { onItemFocused?.invoke(item) },
                    onClick = { onItemClick(item) },
                    modifier = Modifier
                        .zIndex(1f)
                        .then(cardModifier(item))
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
                        imageVector = StreamFlixIcons.Tv,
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
                                imageVector = StreamFlixIcons.OpenInNew,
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
                                            imageVector = StreamFlixIcons.Backspace,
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
