package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.model.ContentType
import com.example.data.model.MediaItemEntity
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.InactivePillGlass
import com.example.ui.theme.LivePulseRed
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.OutfitDisplayFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText
import kotlinx.coroutines.delay

/**
 * Deterministic, unique procedural cinema poster card used whenever artwork is missing
 * or fails to load — eliminates repetitive identical placeholder images across rows.
 */
@Composable
fun GeneratedPosterFallback(
    title: String,
    seedKey: String,
    badge: String? = null,
    isWidescreen: Boolean = false,
    modifier: Modifier = Modifier
) {
    val style = remember(seedKey) { CinemaDisplayHelper.deterministicCardStyle(seedKey) }
    val cleaned = remember(title) { CinemaDisplayHelper.sanitizeMediaDisplayTitle(title) }
    val displayBadge = badge ?: cleaned.prefixBadge

    Box(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    colorStops = arrayOf(
                        0.0f to style.startColor,
                        0.55f to style.endColor,
                        1.0f to ObsidianBlack
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            when (style.patternVariant) {
                0 -> {
                    drawCircle(
                        color = style.accentColor.copy(alpha = 0.22f),
                        radius = w * 0.65f,
                        center = Offset(w * 0.85f, h * 0.18f)
                    )
                    drawCircle(
                        color = PureWhite.copy(alpha = 0.06f),
                        radius = w * 0.48f,
                        center = Offset(w * 0.15f, h * 0.78f),
                        style = Stroke(width = 1.5f)
                    )
                }
                1 -> {
                    for (i in -2..5) {
                        val x = w * (i * 0.26f)
                        drawLine(
                            color = style.accentColor.copy(alpha = 0.12f),
                            start = Offset(x, 0f),
                            end = Offset(x - h * 0.45f, h),
                            strokeWidth = 2f
                        )
                    }
                    drawCircle(
                        color = style.accentColor.copy(alpha = 0.18f),
                        radius = w * 0.52f,
                        center = Offset(w * 0.22f, h * 0.20f)
                    )
                }
                2 -> {
                    val cols = 5
                    val rows = if (isWidescreen) 3 else 6
                    for (r in 1..rows) {
                        for (c in 1..cols) {
                            drawCircle(
                                color = style.accentColor.copy(alpha = 0.14f),
                                radius = 2.2f,
                                center = Offset(w * c / (cols + 1), h * r / (rows + 1))
                            )
                        }
                    }
                    drawCircle(
                        color = style.accentColor.copy(alpha = 0.20f),
                        radius = w * 0.45f,
                        center = Offset(w * 0.5f, h * 0.35f)
                    )
                }
                else -> {
                    drawCircle(
                        color = style.accentColor.copy(alpha = 0.22f),
                        radius = w * 0.58f,
                        center = Offset(w * 0.1f, h * 0.25f)
                    )
                    drawCircle(
                        color = style.accentColor.copy(alpha = 0.14f),
                        radius = w * 0.36f,
                        center = Offset(w * 0.9f, h * 0.72f),
                        style = Stroke(width = 2.2f)
                    )
                }
            }
        }

        // Centered typography card artwork
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (!displayBadge.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = style.accentColor.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, style.accentColor.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = displayBadge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            fontSize = 9.sp
                        ),
                        color = PureWhite.copy(alpha = 0.92f),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
            Text(
                text = cleaned.displayTitle,
                fontFamily = OutfitDisplayFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (isWidescreen) 15.sp else 14.sp,
                lineHeight = 18.sp,
                color = PureWhite.copy(alpha = 0.90f),
                textAlign = TextAlign.Center,
                maxLines = if (isWidescreen) 2 else 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Full-bleed left-aligned cinematic Hero stage designed for Movies & Series on 10-foot Smart TVs.
 * Features a soft dominant-color atmospheric glow, left-to-right contrast scrim, compact metadata
 * dot row, Play / My List / Details actions, and an auto-rotating bottom-right switcher.
 */
@Composable
fun CinemaHeroStage(
    candidates: List<MediaItemEntity>,
    activeItem: MediaItemEntity,
    isLocked: Boolean,
    isWideScreen: Boolean,
    heroHeight: Dp,
    onSelectHeroItem: (MediaItemEntity) -> Unit,
    onPlay: (MediaItemEntity) -> Unit,
    onToggleWatchlist: (MediaItemEntity) -> Unit,
    onOpenDetails: (MediaItemEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var isHeroPaused by remember { mutableStateOf(false) }

    // Auto-rotate featured titles every 8 seconds unless paused by focus/hover
    LaunchedEffect(candidates, activeItem.id, isHeroPaused) {
        if (candidates.size > 1 && !isHeroPaused) {
            delay(8_000L)
            val idx = candidates.indexOfFirst { it.id == activeItem.id }
            val nextIdx = if (idx < 0) 0 else (idx + 1) % candidates.size
            onSelectHeroItem(candidates[nextIdx])
        }
    }

    val cleanedTitle = remember(activeItem.title, activeItem.seriesName, activeItem.contentType) {
        val raw = if (activeItem.contentType == ContentType.SERIES && activeItem.seriesName.isNotBlank()) {
            activeItem.seriesName
        } else {
            activeItem.title
        }
        CinemaDisplayHelper.sanitizeMediaDisplayTitle(raw)
    }
    val qualityBadge = remember(activeItem) { CinemaDisplayHelper.extractQualityBadge(activeItem) }
    val runtimeBadge = remember(activeItem.durationMs) { CinemaDisplayHelper.formatDurationBadge(activeItem.durationMs) }
    val genreBadge = remember(activeItem.groupTitle) { CinemaDisplayHelper.cleanCategoryLabel(activeItem.groupTitle) }
    val glowColorState = animateColorAsState(
        targetValue = CinemaDisplayHelper.heroDominantGlowColor("${activeItem.id}_${cleanedTitle.displayTitle}"),
        animationSpec = tween(520, easing = NetflixSmoothMotion.CinemaEasing),
        label = "hero_dominant_glow"
    )

    val isCompactHero = isWideScreen && heroHeight <= 390.dp
    val primaryActionLabel = when {
        isLocked -> "Unlock & Play"
        activeItem.hasResumePosition -> "Resume"
        activeItem.contentType == ContentType.SERIES -> "Watch Series"
        else -> "Watch Movie"
    }
    val descriptionText = remember(activeItem.description, cleanedTitle.displayTitle, qualityBadge) {
        activeItem.description.ifBlank {
            val qualityPhrase = when (qualityBadge) {
                "4K HDR" -> "4K HDR"
                "4K" -> "4K Ultra HD"
                "1080P" -> "Full HD"
                "HD" -> "HD"
                else -> "instant playback"
            }
            if (qualityPhrase == "instant playback") {
                "Watch ${cleanedTitle.displayTitle} with instant playback and multi-audio support."
            } else {
                "Watch ${cleanedTitle.displayTitle} in $qualityPhrase with instant playback and multi-audio support."
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heroHeight)
            .background(ObsidianBlack)
            .testTag("cinema_hero_stage")
    ) {
        // 1. Dominant-color wide atmospheric radial glow fading into #0A0A0F (read at draw time to avoid recomposition)
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val glow = glowColorState.value
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(
                                glow.copy(alpha = 0.42f),
                                glow.copy(alpha = 0.16f),
                                ObsidianBlack
                            ),
                            center = Offset(size.width * 0.74f, size.height * 0.28f),
                            radius = size.maxDimension * 0.85f
                        )
                    )
                }
        )

        // 2. Featured backdrop crossfade
        AnimatedContent(
            targetState = activeItem,
            transitionSpec = { NetflixSmoothMotion.heroCrossfadeSpec() },
            contentKey = { "${it.id}_${it.logoUrl}" },
            label = "cinema_hero_backdrop",
            modifier = Modifier.fillMaxSize()
        ) { target ->
            val targetTitle = remember(target.title, target.seriesName) {
                CinemaDisplayHelper.sanitizeMediaDisplayTitle(
                    if (target.contentType == ContentType.SERIES && target.seriesName.isNotBlank()) target.seriesName else target.title
                ).displayTitle
            }
            Box(modifier = Modifier.fillMaxSize()) {
                if (target.logoUrl.isBlank()) {
                    GeneratedPosterFallback(
                        title = targetTitle,
                        seedKey = "${target.id}_$targetTitle",
                        isWidescreen = true,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    CinemaPosterImage(
                        url = target.logoUrl,
                        title = targetTitle,
                        seedKey = "${target.id}_$targetTitle",
                        isWidescreen = true,
                        maxDecodeWidthPx = 1280,
                        maxDecodeHeightPx = 720,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // 3. Combined glow veil + horizontal contrast scrim + top/bottom seamless melt into #0A0A0F
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val horizontalScrim = Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to ObsidianBlack.copy(alpha = 0.96f),
                            0.36f to ObsidianBlack.copy(alpha = 0.86f),
                            0.58f to ObsidianBlack.copy(alpha = 0.44f),
                            1.0f to Color.Transparent
                        )
                    )
                    val verticalScrim = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to ObsidianBlack.copy(alpha = 0.65f),
                            0.22f to Color.Transparent,
                            0.68f to Color.Transparent,
                            0.90f to ObsidianBlack.copy(alpha = 0.82f),
                            1.0f to ObsidianBlack
                        )
                    )
                    onDrawBehind {
                        val glow = glowColorState.value
                        drawRect(
                            Brush.radialGradient(
                                colorStops = arrayOf(
                                    0.0f to glow.copy(alpha = 0.28f),
                                    0.55f to Color.Transparent,
                                    1.0f to ObsidianBlack.copy(alpha = 0.35f)
                                ),
                                center = Offset(size.width * 0.72f, size.height * 0.26f),
                                radius = size.maxDimension * 0.72f
                            )
                        )
                        drawRect(horizontalScrim)
                        drawRect(verticalScrim)
                    }
                }
        )

        // 6. Left-aligned editorial content block
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(if (isWideScreen) 0.56f else 1f)
                .padding(
                    start = if (isWideScreen) 32.dp else 20.dp,
                    end = if (isWideScreen) 24.dp else 20.dp,
                    top = if (isWideScreen) 76.dp else 64.dp,
                    bottom = if (isWideScreen) 28.dp else 20.dp
                ),
            verticalArrangement = Arrangement.spacedBy(if (isCompactHero) 8.dp else 10.dp)
        ) {
            // Subtle eyebrow tag
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 18.dp, height = 2.5.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(NetflixCrimson)
                )
                Text(
                    text = if (activeItem.contentType == ContentType.SERIES) "FEATURED SERIES" else "FEATURED MOVIE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp
                    ),
                    color = PureWhite.copy(alpha = 0.84f)
                )
            }

            // Crisp display title
            Text(
                text = cleanedTitle.displayTitle,
                fontFamily = OutfitDisplayFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = when {
                    !isWideScreen -> 28.sp
                    isCompactHero -> 32.sp
                    else -> 40.sp
                },
                lineHeight = when {
                    !isWideScreen -> 32.sp
                    isCompactHero -> 36.sp
                    else -> 44.sp
                },
                color = PureWhite,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("cinema_hero_title")
            )

            // Clean metadata row with compact quality/year/runtime/genre badges separated by dots
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = if (qualityBadge.startsWith("4K")) PureWhite.copy(alpha = 0.16f) else InactivePillGlass,
                    border = BorderStroke(
                        1.dp,
                        if (qualityBadge.startsWith("4K")) PureWhite.copy(alpha = 0.45f) else GlassBorder
                    )
                ) {
                    Text(
                        text = qualityBadge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        ),
                        color = PureWhite,
                        modifier = Modifier
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                            .testTag("cinema_hero_quality_badge")
                    )
                }

                val dotParts = buildList {
                    if (activeItem.year.isNotBlank()) add(activeItem.year)
                    if (runtimeBadge.isNotBlank()) add(runtimeBadge)
                    if (genreBadge.isNotBlank()) add(genreBadge)
                }
                if (dotParts.isNotEmpty()) {
                    Text(
                        text = dotParts.joinToString("  •  "),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = SilverText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Synopsis
            Text(
                text = descriptionText,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = if (isWideScreen) 13.5.sp else 12.5.sp,
                    lineHeight = if (isWideScreen) 19.sp else 18.sp
                ),
                color = PureWhite.copy(alpha = 0.80f),
                maxLines = if (isCompactHero) 2 else 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 560.dp)
            )

            Spacer(modifier = Modifier.height(2.dp))

            // Action row: Primary Play / Watch Movie + Secondary My List + Details (i)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CinemaHeroActionButton(
                    label = primaryActionLabel,
                    icon = if (isLocked) Icons.Filled.Lock else Icons.Filled.PlayArrow,
                    isPrimary = true,
                    onFocusChanged = { isHeroPaused = it },
                    onClick = { onPlay(activeItem) },
                    modifier = Modifier.testTag("hero_play_button")
                )

                CinemaHeroActionButton(
                    label = if (activeItem.isInWatchlist) "In My List" else "My List",
                    icon = if (activeItem.isInWatchlist) Icons.Filled.Check else Icons.Filled.Add,
                    isPrimary = false,
                    onFocusChanged = { isHeroPaused = it },
                    onClick = { onToggleWatchlist(activeItem) },
                    modifier = Modifier.testTag("hero_watchlist_button")
                )

                CinemaHeroActionButton(
                    label = "Details",
                    icon = Icons.Filled.Info,
                    isPrimary = false,
                    onFocusChanged = { isHeroPaused = it },
                    onClick = { onOpenDetails(activeItem) },
                    modifier = Modifier.testTag("hero_info_button")
                )
            }
        }

        // 7. Bottom-right compact switcher (dots + sleek miniature thumbnails)
        if (candidates.size > 1 && isWideScreen) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 32.dp, bottom = 26.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    candidates.take(5).forEach { candidate ->
                        val isActive = candidate.id == activeItem.id
                        var focused by remember { mutableStateOf(false) }
                        val thumbScale by animateFloatAsState(
                            targetValue = if (focused) 1.07f else 1f,
                            animationSpec = NetflixSmoothMotion.bounceSpring(),
                            label = "hero_switcher_scale"
                        )
                        val cleanCandidate = remember(candidate.title, candidate.seriesName) {
                            CinemaDisplayHelper.sanitizeMediaDisplayTitle(
                                if (candidate.contentType == ContentType.SERIES && candidate.seriesName.isNotBlank()) {
                                    candidate.seriesName
                                } else {
                                    candidate.title
                                }
                            ).displayTitle
                        }
                        Box(
                            modifier = Modifier
                                .size(width = if (isActive) 84.dp else 68.dp, height = if (isActive) 48.dp else 40.dp)
                                .zIndex(if (focused) 3f else 0f)
                                .graphicsLayer {
                                    scaleX = thumbScale
                                    scaleY = thumbScale
                                }
                                .clip(RoundedCornerShape(8.dp))
                                .border(
                                    width = if (focused) 2.dp else if (isActive) 1.5.dp else 1.dp,
                                    color = when {
                                        focused -> PureWhite
                                        isActive -> NetflixCrimson
                                        else -> GlassBorder
                                    },
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .onFocusChanged {
                                    focused = it.isFocused
                                    isHeroPaused = it.isFocused
                                    if (it.isFocused) onSelectHeroItem(candidate)
                                }
                                .onPreviewKeyEvent { keyEvent ->
                                    if (keyEvent.nativeKeyEvent.action == android.view.KeyEvent.ACTION_UP &&
                                        keyEvent.nativeKeyEvent.isConfirmKey()
                                    ) {
                                        onSelectHeroItem(candidate)
                                        true
                                    } else {
                                        false
                                    }
                                }
                                .clickable { onSelectHeroItem(candidate) }
                                .focusable()
                                .testTag("hero_switcher_thumb_${candidate.id}")
                        ) {
                            CinemaPosterImage(
                                url = candidate.logoUrl,
                                title = cleanCandidate,
                                seedKey = "${candidate.id}_$cleanCandidate",
                                isWidescreen = true,
                                maxDecodeWidthPx = 220,
                                maxDecodeHeightPx = 124,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (!isActive && !focused) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(ObsidianBlack.copy(alpha = 0.42f))
                                )
                            }
                        }
                    }
                }

                // Minimal dot indicator strip
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    candidates.take(5).forEach { candidate ->
                        val isActive = candidate.id == activeItem.id
                        val dotWidth by animateDpAsState(
                            targetValue = if (isActive) 22.dp else 6.dp,
                            animationSpec = NetflixSmoothMotion.focusSpring(),
                            label = "hero_dot_width"
                        )
                        Box(
                            modifier = Modifier
                                .height(4.dp)
                                .width(dotWidth)
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (isActive) NetflixCrimson else PureWhite.copy(alpha = 0.30f))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CinemaHeroActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isPrimary: Boolean,
    onFocusChanged: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val scaleState = animateFloatAsState(
        targetValue = if (focused) 1.06f else 1f,
        animationSpec = NetflixSmoothMotion.bounceSpring(),
        label = "cinema_hero_btn_scale"
    )
    val ringColor = if (isPrimary) PureWhite else NetflixCrimson

    Box(
        modifier = modifier
            .zIndex(if (focused) 3f else 0f)
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .drawWithContent {
                drawContent()
                if (focused) {
                    val strokePx = 2.dp.toPx()
                    drawRoundRect(
                        color = ringColor,
                        topLeft = Offset(-2.dp.toPx(), -2.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(
                            size.width + 4.dp.toPx(),
                            size.height + 4.dp.toPx()
                        ),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                        style = Stroke(width = strokePx)
                    )
                }
            }
    ) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(8.dp),
            color = when {
                isPrimary -> if (focused) CrimsonBright else NetflixCrimson
                focused -> PureWhite.copy(alpha = 0.22f)
                else -> ElevatedCardSurface.copy(alpha = 0.86f)
            },
            border = if (isPrimary) null else BorderStroke(1.dp, if (focused) PureWhite else GlassBorder),
            modifier = Modifier
                .height(48.dp)
                .onFocusChanged {
                    focused = it.isFocused
                    onFocusChanged(it.isFocused)
                }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = if (isPrimary) 20.dp else 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = PureWhite,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = PureWhite,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Horizontally scrollable Category Filter Bar with smooth edge fade padding and a
 * visually separated ghost/outlined Manage Groups button docked on the far right.
 */
@Composable
fun CinemaCategoryFilterBar(
    categories: List<String>,
    selectedCategory: String?,
    pinnedCategories: List<String>,
    hiddenCount: Int,
    onSelectCategory: (String?) -> Unit,
    onOpenCategoryManager: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Scrollable category pills with subtle edge fade
        Box(modifier = Modifier.weight(1f)) {
            LazyRow(
                contentPadding = PaddingValues(end = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item(key = "all_categories_pill", contentType = "category_pill") {
                    CinemaCategoryPill(
                        label = "All",
                        selected = selectedCategory == null,
                        isPinned = false,
                        onClick = { onSelectCategory(null) },
                        modifier = Modifier.testTag("filter_cat_all")
                    )
                }
                items(categories, key = { "cat_$it" }, contentType = { "category_pill" }) { category ->
                    val isSelected = selectedCategory == category
                    val cleanLabel = remember(category) { CinemaDisplayHelper.cleanCategoryLabel(category) }
                    CinemaCategoryPill(
                        label = cleanLabel,
                        selected = isSelected,
                        isPinned = category in pinnedCategories,
                        onClick = { onSelectCategory(if (isSelected) null else category) }
                    )
                }
            }

            // Smooth right-edge fade so chips never look clipped abruptly
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(34.dp)
                    .height(48.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, ObsidianBlack)
                        )
                    )
            )
        }

        // Far-right visually separated ghost/outlined Manage Groups button
        var manageFocused by remember { mutableStateOf(false) }
        val manageScaleState = animateFloatAsState(
            targetValue = if (manageFocused) 1.05f else 1f,
            animationSpec = NetflixSmoothMotion.bounceSpring(),
            label = "manage_groups_scale"
        )
        Surface(
            onClick = onOpenCategoryManager,
            shape = RoundedCornerShape(10.dp),
            color = if (manageFocused) PureWhite.copy(alpha = 0.14f) else Color.Transparent,
            border = BorderStroke(
                width = if (manageFocused) 2.dp else 1.dp,
                color = when {
                    manageFocused -> PureWhite
                    hiddenCount > 0 -> NetflixCrimson.copy(alpha = 0.72f)
                    else -> PureWhite.copy(alpha = 0.22f)
                }
            ),
            modifier = Modifier
                .height(48.dp)
                .graphicsLayer {
                    val s = manageScaleState.value
                    scaleX = s
                    scaleY = s
                }
                .onFocusChanged { manageFocused = it.isFocused }
                .testTag("manage_groups_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(
                    imageVector = StreamFlixIcons.Tune,
                    contentDescription = "Manage Groups",
                    tint = if (hiddenCount > 0) CrimsonBright else PureWhite,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = if (hiddenCount > 0) "Manage Groups ($hiddenCount)" else "Manage Groups",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    color = PureWhite,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun CinemaCategoryPill(
    label: String,
    selected: Boolean,
    isPinned: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val scaleState = animateFloatAsState(
        targetValue = if (focused) 1.05f else 1f,
        animationSpec = NetflixSmoothMotion.bounceSpring(),
        label = "cat_pill_scale"
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = when {
            selected -> PureWhite
            focused -> PureWhite.copy(alpha = 0.16f)
            else -> InactivePillGlass
        },
        border = BorderStroke(
            width = if (focused) 2.dp else 1.dp,
            color = when {
                focused -> if (selected) NetflixCrimson else PureWhite
                selected -> PureWhite
                isPinned -> Color(0x66FFD54F)
                else -> GlassBorder
            }
        ),
        modifier = modifier
            .height(48.dp)
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .onFocusChanged { focused = it.isFocused }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isPinned) {
                Icon(
                    imageVector = StreamFlixIcons.PushPin,
                    contentDescription = "Pinned group",
                    tint = if (selected) ObsidianBlack else Color(0xFFFFD54F),
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) ObsidianBlack else SilverText,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * Loads remote poster artwork with a smooth shimmer while loading, and falls back to
 * a unique deterministic gradient + typography poster when the URL is blank or fails to load.
 */
@Composable
fun CinemaPosterImage(
    url: String,
    title: String,
    seedKey: String,
    isWidescreen: Boolean,
    modifier: Modifier = Modifier,
    badge: String? = null,
    isChannelLogoStyle: Boolean = false,
    maxDecodeWidthPx: Int = 420,
    maxDecodeHeightPx: Int = 560
) {
    if (url.isBlank()) {
        GeneratedPosterFallback(
            title = title,
            seedKey = seedKey,
            badge = badge,
            isWidescreen = isWidescreen,
            modifier = modifier
        )
        return
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    var loadFailed by remember(url) { mutableStateOf(false) }
    var isLoading by remember(url) { mutableStateOf(true) }

    if (loadFailed) {
        GeneratedPosterFallback(
            title = title,
            seedKey = seedKey,
            badge = badge,
            isWidescreen = isWidescreen,
            modifier = modifier
        )
        return
    }

    val imageRequest = remember(url, maxDecodeWidthPx, maxDecodeHeightPx) {
        coil.request.ImageRequest.Builder(context)
            .data(url)
            .size(maxDecodeWidthPx, maxDecodeHeightPx)
            .precision(coil.size.Precision.INEXACT)
            .allowRgb565(true)
            .crossfade(140)
            .addHeader("User-Agent", "Mozilla/5.0 (Android TV; StreamFlix)")
            .build()
    }

    Box(modifier = modifier) {
        if (isChannelLogoStyle) {
            GeneratedPosterFallback(
                title = title,
                seedKey = seedKey,
                badge = badge,
                isWidescreen = isWidescreen,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBlack.copy(alpha = 0.45f))
            )
            coil.compose.AsyncImage(
                model = imageRequest,
                contentDescription = title,
                contentScale = ContentScale.Fit,
                onLoading = { isLoading = true },
                onSuccess = {
                    isLoading = false
                    loadFailed = false
                },
                onError = {
                    isLoading = false
                    loadFailed = true
                },
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxSize()
                    .padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 44.dp)
            )
        } else {
            coil.compose.AsyncImage(
                model = imageRequest,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                onLoading = { isLoading = true },
                onSuccess = {
                    isLoading = false
                    loadFailed = false
                },
                onError = {
                    isLoading = false
                    loadFailed = true
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        if (isLoading && !isChannelLogoStyle) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val placeholder = Brush.linearGradient(
                            colors = listOf(
                                ElevatedCardSurface,
                                Color(0xFF1E1E2A),
                                ElevatedCardSurface
                            )
                        )
                        onDrawBehind { drawRect(placeholder) }
                    }
            )
        }
    }
}
