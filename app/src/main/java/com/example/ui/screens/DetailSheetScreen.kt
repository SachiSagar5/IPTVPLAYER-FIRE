package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ContentType
import com.example.data.model.MediaItemEntity
import com.example.data.model.SeriesGroup
import com.example.ui.components.ArtworkImage
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.StreamFlixIcons
import com.example.ui.components.fallbackDrawableFor
import com.example.ui.components.rememberRegisteredFocusRequester
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.HighCardSurface
import com.example.ui.theme.LivePulseRed
import com.example.ui.theme.MatchGreen
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText
import com.example.ui.theme.SubtleBorder
import kotlinx.coroutines.delay

@Composable
fun MediaDetailScreen(
    item: MediaItemEntity,
    relatedItems: List<MediaItemEntity>,
    isPlayerOpen: Boolean,
    isItemLocked: (MediaItemEntity) -> Boolean,
    onPlay: (MediaItemEntity) -> Unit,
    onPlayFromStart: (MediaItemEntity) -> Unit,
    onExternalPlay: (MediaItemEntity) -> Unit,
    onToggleWatchlist: (MediaItemEntity) -> Unit,
    onSelectRelated: (MediaItemEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val playButtonFocusRequester = remember(item.id) { FocusRequester() }
    var wasPlayerOpen by remember { mutableStateOf(false) }

    LaunchedEffect(item.id) {
        delay(60L)
        runCatching { playButtonFocusRequester.requestFocus() }
    }

    LaunchedEffect(isPlayerOpen) {
        if (wasPlayerOpen && !isPlayerOpen) {
            delay(70L)
            runCatching { playButtonFocusRequester.requestFocus() }
        }
        wasPlayerOpen = isPlayerOpen
    }

    val hasResume = item.hasResumePosition
    val resumeMeta = remember(item.lastPositionMs, item.durationMs) {
        if (!hasResume) {
            null
        } else {
            val watched = "${item.formattedResumeTime()} watched"
            val left = item.formattedRemainingTime()
            if (left.isNotBlank()) "$watched · $left" else watched
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 80.dp)
        ) {
            item {
                DetailHeaderBanner(
                    title = item.title,
                    logoUrl = item.logoUrl,
                    contentType = item.contentType,
                    seed = item.id.toInt(),
                    year = item.year,
                    rating = item.ratingLabel,
                    groupTitle = item.groupTitle,
                    description = item.description,
                    isInWatchlist = item.isInWatchlist,
                    playButtonText = if (hasResume) "Resume · ${item.formattedResumeTime()}" else "Play Now",
                    resumeProgressFraction = if (hasResume) item.progressFraction else 0f,
                    resumeSummaryText = resumeMeta,
                    playButtonFocusRequester = playButtonFocusRequester,
                    onPlay = { onPlay(item) },
                    onStartOver = if (hasResume) {
                        { onPlayFromStart(item) }
                    } else {
                        null
                    },
                    onExternalPlay = { onExternalPlay(item) },
                    onToggleWatchlist = { onToggleWatchlist(item) },
                    onBack = onBack
                )
            }

            if (relatedItems.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(top = 18.dp)) {
                        Text(
                            text = "More Like This",
                            style = MaterialTheme.typography.titleLarge,
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(relatedItems.take(12), key = { "rel_${it.id}" }) { rel ->
                                MediaPosterCard(
                                    item = rel,
                                    isLocked = isItemLocked(rel),
                                    isWidescreen = rel.contentType == ContentType.LIVE_TV,
                                    showProgress = rel.hasResumePosition,
                                    onClick = { onSelectRelated(rel) }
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
fun SeriesDetailScreen(
    series: SeriesGroup,
    isLoadingEpisodes: Boolean,
    isPlayerOpen: Boolean,
    onPlayEpisode: (MediaItemEntity) -> Unit,
    onPlayEpisodeFromStart: (MediaItemEntity) -> Unit,
    onExternalPlayEpisode: (MediaItemEntity) -> Unit,
    onToggleWatchlist: (SeriesGroup) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val focusRegistry = remember(series.seriesName) { mutableMapOf<String, FocusRequester>() }
    val playButtonFocusRequester = rememberRegisteredFocusRequester("series_header_play", focusRegistry)
    var lastLaunchedKey by remember(series.seriesName) { mutableStateOf("series_header_play") }
    var wasPlayerOpen by remember { mutableStateOf(false) }

    LaunchedEffect(series.seriesName) {
        delay(60L)
        runCatching { playButtonFocusRequester.requestFocus() }
    }

    LaunchedEffect(isPlayerOpen) {
        if (wasPlayerOpen && !isPlayerOpen) {
            delay(70L)
            runCatching {
                focusRegistry[lastLaunchedKey]?.requestFocus() ?: playButtonFocusRequester.requestFocus()
            }
        }
        wasPlayerOpen = isPlayerOpen
    }

    val seasonsMap = remember(series) { series.seasons }
    val seasonNumbers = remember(seasonsMap) { seasonsMap.keys.toList() }
    val primaryEp = series.primaryEpisode
    var selectedSeason by remember(series.seriesName, primaryEp.seasonNumber) {
        mutableIntStateOf(
            if (primaryEp.seasonNumber in seasonNumbers) primaryEp.seasonNumber
            else seasonNumbers.firstOrNull() ?: 1
        )
    }
    val episodesInSeason = seasonsMap[selectedSeason] ?: series.episodes
    val hasResume = primaryEp.hasResumePosition
    val resumeMeta = remember(primaryEp.id, primaryEp.lastPositionMs, primaryEp.durationMs) {
        if (!hasResume) {
            null
        } else {
            val base = "S${primaryEp.seasonNumber}:E${primaryEp.episodeNumber} · ${primaryEp.formattedResumeTime()} watched"
            val rem = primaryEp.formattedRemainingTime()
            if (rem.isNotBlank()) "$base · $rem" else base
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 80.dp)
        ) {
            item {
                DetailHeaderBanner(
                    title = series.seriesName,
                    logoUrl = series.posterUrl,
                    contentType = ContentType.SERIES,
                    seed = primaryEp.id.toInt(),
                    year = series.year,
                    rating = series.ratingLabel,
                    groupTitle = "${series.groupTitle} · ${seasonNumbers.size} Season${if (seasonNumbers.size == 1) "" else "s"}",
                    description = series.description,
                    isInWatchlist = series.isInWatchlist,
                    playButtonText = if (hasResume) {
                        "Resume S${primaryEp.seasonNumber} E${primaryEp.episodeNumber} · ${primaryEp.formattedResumeTime()}"
                    } else {
                        "Play S${primaryEp.seasonNumber} E${primaryEp.episodeNumber}"
                    },
                    resumeProgressFraction = if (hasResume) primaryEp.progressFraction else 0f,
                    resumeSummaryText = resumeMeta,
                    playButtonFocusRequester = playButtonFocusRequester,
                    onPlay = {
                        lastLaunchedKey = "series_header_play"
                        onPlayEpisode(primaryEp)
                    },
                    onStartOver = if (hasResume) {
                        {
                            lastLaunchedKey = "series_header_play"
                            onPlayEpisodeFromStart(primaryEp)
                        }
                    } else {
                        null
                    },
                    onExternalPlay = { onExternalPlayEpisode(primaryEp) },
                    onToggleWatchlist = { onToggleWatchlist(series) },
                    onBack = onBack
                )
            }

            // Season Selector Pills
            item {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Episodes",
                            style = MaterialTheme.typography.titleLarge,
                            color = PureWhite
                        )
                        if (isLoadingEpisodes) {
                            CircularProgressIndicator(
                                color = NetflixCrimson,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Syncing Stalker seasons…",
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(seasonNumbers) { seasonNum ->
                            val active = seasonNum == selectedSeason
                            FilterChip(
                                selected = active,
                                onClick = { selectedSeason = seasonNum },
                                label = { Text("Season $seasonNum") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NetflixCrimson,
                                    selectedLabelColor = PureWhite,
                                    containerColor = ElevatedCardSurface,
                                    labelColor = SilverText
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = active,
                                    borderColor = SubtleBorder
                                )
                            )
                        }
                    }
                }
            }

            // Episodes List
            items(episodesInSeason, key = { "ep_${it.id}" }) { episode ->
                val epKey = "ep_${episode.id}"
                val epFocusRequester = rememberRegisteredFocusRequester(epKey, focusRegistry)
                var epFocused by remember { mutableStateOf(false) }
                Surface(
                    onClick = {
                        lastLaunchedKey = epKey
                        onPlayEpisode(episode)
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = if (epFocused) HighCardSurface else CharcoalSurface,
                    border = BorderStroke(
                        width = if (epFocused) 2.dp else 1.dp,
                        color = when {
                            epFocused -> PureWhite
                            episode.hasResumePosition -> NetflixCrimson.copy(alpha = 0.65f)
                            else -> SubtleBorder
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .focusRequester(epFocusRequester)
                        .onFocusChanged {
                            epFocused = it.isFocused
                            if (it.isFocused) lastLaunchedKey = epKey
                        }
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 128.dp, height = 72.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ElevatedCardSurface)
                            ) {
                                ArtworkImage(
                                    url = episode.logoUrl.ifBlank { series.posterUrl },
                                    fallbackRes = fallbackDrawableFor(ContentType.SERIES, episode.id.toInt()),
                                    contentDescription = episode.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(ObsidianBlack.copy(alpha = 0.72f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = "Play Episode",
                                        tint = PureWhite,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                if (episode.progressFraction > 0.01f) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .fillMaxWidth()
                                            .height(3.5.dp)
                                            .background(PureWhite.copy(alpha = 0.25f))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(episode.progressFraction)
                                                .height(3.5.dp)
                                                .background(NetflixCrimson)
                                        )
                                    }
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${episode.episodeNumber}. ${episode.title}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PureWhite,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "S${episode.seasonNumber} · E${episode.episodeNumber}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SilverText
                                    )
                                    if (episode.hasResumePosition) {
                                        Surface(
                                            color = NetflixCrimson.copy(alpha = 0.20f),
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = "Resume ${episode.formattedResumeTime()}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = NetflixCrimson,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            IconButton(onClick = { onExternalPlayEpisode(episode) }) {
                                Icon(
                                    imageVector = StreamFlixIcons.OpenInNew,
                                    contentDescription = "Open episode in external player",
                                    tint = SilverText
                                )
                            }
                        }

                        if (episode.description.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = episode.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailHeaderBanner(
    title: String,
    logoUrl: String,
    contentType: ContentType,
    seed: Int,
    year: String,
    rating: String,
    groupTitle: String,
    description: String,
    isInWatchlist: Boolean,
    playButtonText: String,
    resumeProgressFraction: Float,
    resumeSummaryText: String?,
    playButtonFocusRequester: FocusRequester,
    onPlay: () -> Unit,
    onStartOver: (() -> Unit)?,
    onExternalPlay: () -> Unit,
    onToggleWatchlist: () -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
        ) {
            ArtworkImage(
                url = logoUrl,
                fallbackRes = fallbackDrawableFor(contentType, seed),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to ObsidianBlack.copy(alpha = 0.65f),
                                0.5f to Color.Transparent,
                                1.0f to ObsidianBlack
                            )
                        )
                    )
            )
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = ObsidianBlack.copy(alpha = 0.7f),
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(16.dp)
                    .size(44.dp)
                    .align(Alignment.TopStart)
                    .testTag("detail_back_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = PureWhite
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.displayMedium,
                color = PureWhite
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(text = "98% Match", style = MaterialTheme.typography.labelMedium, color = MatchGreen)
                if (year.isNotBlank()) {
                    Text(text = year, style = MaterialTheme.typography.labelMedium, color = SilverText)
                }
                Surface(
                    color = if (contentType == ContentType.LIVE_TV) LivePulseRed else HighCardSurface,
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = rating,
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = groupTitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = SilverText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Netflix Resume Progress Indicator when partially watched
            if (!resumeSummaryText.isNullOrBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(HighCardSurface)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(resumeProgressFraction.coerceIn(0.03f, 1f))
                                .height(4.dp)
                                .background(NetflixCrimson)
                        )
                    }
                    Text(
                        text = resumeSummaryText,
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverText
                    )
                }
            }

            // Full-width crisp White Netflix Play / Resume Button
            Button(
                onClick = onPlay,
                colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = ObsidianBlack),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .focusRequester(playButtonFocusRequester)
                    .testTag("detail_play_button")
            ) {
                Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = playButtonText, style = MaterialTheme.typography.labelLarge)
            }

            // Start Over Button when a resume position exists
            if (onStartOver != null) {
                OutlinedButton(
                    onClick = onStartOver,
                    border = BorderStroke(1.dp, SubtleBorder),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("detail_start_over_button")
                ) {
                    Icon(
                        imageVector = StreamFlixIcons.Replay,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Start From Beginning", color = PureWhite, style = MaterialTheme.typography.labelLarge)
                }
            }

            // Secondary Row: External Player & My List
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onExternalPlay,
                    border = BorderStroke(1.dp, SubtleBorder),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .testTag("detail_external_player_button")
                ) {
                    Icon(
                        imageVector = StreamFlixIcons.OpenInNew,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("External Player", color = PureWhite, maxLines = 1)
                }

                OutlinedButton(
                    onClick = onToggleWatchlist,
                    border = BorderStroke(1.dp, if (isInWatchlist) NetflixCrimson else SubtleBorder),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .testTag("detail_watchlist_button")
                ) {
                    Icon(
                        imageVector = if (isInWatchlist) Icons.Filled.Check else Icons.Filled.Add,
                        contentDescription = null,
                        tint = if (isInWatchlist) NetflixCrimson else PureWhite,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isInWatchlist) "In My List" else "My List",
                        color = PureWhite,
                        maxLines = 1
                    )
                }
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = SilverText
            )
        }
    }
}
