package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.CatalogPriority
import com.example.data.model.ContentType
import com.example.data.model.MediaItemEntity
import com.example.data.model.SeriesGroup
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.NetflixHeroBillboard
import com.example.ui.components.NetflixSwimlaneHeader
import com.example.ui.components.StreamFlixIcons
import com.example.ui.components.Top10LiveRow
import com.example.ui.components.rememberRegisteredFocusRequester
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.KidsBlue
import com.example.ui.theme.MatchGreen
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText
import com.example.ui.theme.SubtleBorder
import com.example.ui.viewmodel.AppDestination
import com.example.ui.viewmodel.StreamFlixUiState
import kotlinx.coroutines.delay

@Composable
fun BrowseScreen(
    uiState: StreamFlixUiState,
    isWideScreen: Boolean,
    isItemLocked: (MediaItemEntity) -> Boolean,
    isSeriesLocked: (SeriesGroup) -> Boolean,
    onCardFocused: (MediaItemEntity) -> Unit,
    onSelectCategory: (String?) -> Unit,
    onMediaClick: (MediaItemEntity) -> Unit,
    onInfoClick: (MediaItemEntity) -> Unit,
    onSeriesClick: (SeriesGroup) -> Unit,
    onPlayClick: (MediaItemEntity) -> Unit,
    onExternalPlayClick: (MediaItemEntity) -> Unit,
    onToggleWatchlist: (MediaItemEntity) -> Unit,
    onOpenPlaylists: () -> Unit,
    onToggleUnlockSession: () -> Unit,
    modifier: Modifier = Modifier,
    screenHeight: Dp = 540.dp,
    topOverlay: (@Composable () -> Unit)? = null
) {
    val destination = uiState.currentDestination

    val scopedItems = remember(uiState.allItems, uiState.liveItems, uiState.movieItems, destination) {
        when (destination) {
            AppDestination.LIVE_TV -> uiState.liveItems
            AppDestination.MOVIES -> uiState.movieItems
            AppDestination.SERIES -> uiState.allItems.filter { it.contentType == ContentType.SERIES }
            else -> uiState.allItems
        }
    }

    val availableCategories = remember(scopedItems) {
        CatalogPriority.sortCategoriesKannadaFirst(scopedItems.map { it.groupTitle }.distinct())
    }

    val filteredItems = remember(scopedItems, uiState.selectedCategoryFilter) {
        val cat = uiState.selectedCategoryFilter
        if (cat.isNullOrBlank()) scopedItems else scopedItems.filter { it.groupTitle == cat }
    }

    val filteredSeries = remember(uiState.seriesGroups, uiState.selectedCategoryFilter) {
        val cat = uiState.selectedCategoryFilter
        if (cat.isNullOrBlank()) uiState.seriesGroups else uiState.seriesGroups.filter { it.groupTitle == cat }
    }

    if (uiState.allItems.isEmpty()) {
        Column(modifier = modifier.fillMaxSize()) {
            topOverlay?.invoke()
            EmptyCatalogView(
                onOpenPlaylists = onOpenPlaylists,
                modifier = Modifier.weight(1f)
            )
        }
        return
    }

    val defaultHeroItem = remember(filteredItems, filteredSeries, destination, uiState.settings.kidsModeEnabled) {
        val pool = if (destination == AppDestination.SERIES) {
            filteredSeries.map { it.primaryEpisode }
        } else {
            filteredItems
        }
        pool.firstOrNull { !isItemLocked(it) } ?: pool.firstOrNull() ?: uiState.allItems.first()
    }

    val heroItem = if (isWideScreen && uiState.focusedSpotlightItem != null) {
        uiState.focusedSpotlightItem
    } else {
        defaultHeroItem
    }

    val continueWatchingForTab = remember(uiState.continueWatching, destination) {
        when (destination) {
            AppDestination.HOME -> uiState.continueWatching
            AppDestination.MOVIES -> uiState.continueWatchingMovies
            AppDestination.SERIES -> uiState.continueWatchingSeries
            else -> emptyList()
        }
    }

    val spotlightPreviews = remember(
        continueWatchingForTab,
        filteredItems,
        filteredSeries,
        destination
    ) {
        when {
            continueWatchingForTab.size >= 2 -> continueWatchingForTab.take(3)
            destination == AppDestination.SERIES -> filteredSeries.map { it.primaryEpisode }.take(3)
            else -> filteredItems.distinctBy { it.id }.take(3)
        }
    }

    val spotlightLabel = remember(continueWatchingForTab.size, destination) {
        when {
            continueWatchingForTab.size >= 2 -> "Continue Watching"
            destination == AppDestination.LIVE_TV -> "Live Spotlight"
            destination == AppDestination.MOVIES -> "Featured Movies"
            destination == AppDestination.SERIES -> "Featured Series"
            else -> "Featured"
        }
    }

    val heroHeight = remember(isWideScreen, screenHeight) {
        if (isWideScreen) {
            (screenHeight - 40.dp).coerceIn(390.dp, 540.dp)
        } else {
            470.dp
        }
    }

    val groupedLive = remember(filteredItems) {
        filteredItems.filter { it.contentType == ContentType.LIVE_TV }.groupBy { it.groupTitle }
    }
    val groupedMovies = remember(filteredItems) {
        filteredItems.filter { it.contentType == ContentType.MOVIE }.groupBy { it.groupTitle }
    }
    val groupedSeries = remember(filteredSeries) {
        filteredSeries.groupBy { it.groupTitle }
    }

    val listState = rememberLazyListState()
    val cardFocusRegistry = remember(destination) { mutableMapOf<String, FocusRequester>() }
    var lastNavigatedCardKey by remember(destination) { mutableStateOf<String?>(null) }

    val isOverlayActive = uiState.activePlayerItem != null ||
        uiState.selectedDetailItem != null ||
        uiState.selectedSeriesDetail != null ||
        uiState.isResolvingStream ||
        uiState.showProfilePicker
    var wasOverlayActive by remember { mutableStateOf(false) }

    LaunchedEffect(isOverlayActive) {
        if (wasOverlayActive && !isOverlayActive) {
            val targetKey = lastNavigatedCardKey
            if (targetKey != null) {
                delay(70L)
                val restored = runCatching {
                    cardFocusRegistry[targetKey]?.requestFocus()
                    true
                }.getOrDefault(false)
                if (!restored) {
                    delay(120L)
                    runCatching { cardFocusRegistry[targetKey]?.requestFocus() }
                }
            }
        }
        wasOverlayActive = isOverlayActive
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (uiState.settings.parentalEnabled) {
            item(key = "parental_banner") {
                Surface(
                    onClick = onToggleUnlockSession,
                    color = if (uiState.settings.kidsModeEnabled) KidsBlue.copy(alpha = 0.16f) else ElevatedCardSurface,
                    border = BorderStroke(
                        1.dp,
                        if (uiState.isParentalSessionUnlocked) MatchGreen else if (uiState.settings.kidsModeEnabled) KidsBlue else NetflixCrimson
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 4.dp)
                        .testTag("parental_status_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                uiState.isParentalSessionUnlocked -> StreamFlixIcons.LockOpen
                                uiState.settings.kidsModeEnabled -> StreamFlixIcons.ChildCare
                                else -> Icons.Filled.Lock
                            },
                            contentDescription = null,
                            tint = when {
                                uiState.isParentalSessionUnlocked -> MatchGreen
                                uiState.settings.kidsModeEnabled -> KidsBlue
                                else -> NetflixCrimson
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = when {
                                uiState.isParentalSessionUnlocked -> "Parental Controls temporarily unlocked · Select to re-lock"
                                uiState.settings.kidsModeEnabled -> "Kids Safe Mode active · Non-kids titles require PIN"
                                else -> "Parental Controls active · Restricted categories require PIN"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = PureWhite,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Full-Bleed Crimson-Framed Cinematic Hero Stage
        item(key = "hero_billboard") {
            NetflixHeroBillboard(
                item = heroItem,
                isLocked = isItemLocked(heroItem),
                isWideScreen = isWideScreen,
                heroHeight = heroHeight,
                spotlightPreviews = spotlightPreviews,
                spotlightLabel = spotlightLabel,
                onPreviewFocused = { preview -> onCardFocused(preview) },
                onPreviewClick = { preview ->
                    if (preview.contentType == ContentType.LIVE_TV) {
                        onPlayClick(preview)
                    } else {
                        onMediaClick(preview)
                    }
                },
                topOverlay = topOverlay,
                onPlay = { onPlayClick(heroItem) },
                onToggleWatchlist = { onToggleWatchlist(heroItem) },
                onOpenDetails = { onInfoClick(heroItem) },
                onLaunchExternal = { onExternalPlayClick(heroItem) }
            )
        }

        // Category Filter Chips Strip
        if (availableCategories.size > 1) {
            item(key = "category_chips") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = uiState.selectedCategoryFilter == null,
                            onClick = { onSelectCategory(null) },
                            label = { Text("All Categories") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PureWhite,
                                selectedLabelColor = ObsidianBlack,
                                containerColor = ElevatedCardSurface,
                                labelColor = SilverText
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = uiState.selectedCategoryFilter == null,
                                borderColor = SubtleBorder
                            ),
                            modifier = Modifier.testTag("filter_cat_all")
                        )
                    }
                    items(availableCategories, key = { "cat_$it" }) { category ->
                        val selected = uiState.selectedCategoryFilter == category
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectCategory(if (selected) null else category) },
                            label = { Text(category) },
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
                            )
                        )
                    }
                }
            }
        }

        // Continue Watching Swimlane on Home, Movies, AND Series (direct resume where left off!)
        if (continueWatchingForTab.isNotEmpty()) {
            item(key = "continue_watching_lane_${destination.name}") {
                val laneTitle = when (destination) {
                    AppDestination.MOVIES -> "Continue Watching Movies"
                    AppDestination.SERIES -> "Continue Watching Series"
                    else -> "Continue Watching for ${uiState.settings.profileName}"
                }
                Column {
                    NetflixSwimlaneHeader(
                        title = laneTitle,
                        badge = "RESUME"
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(continueWatchingForTab, key = { "cw_${it.id}" }) { item ->
                            val cardKey = "cw_${item.id}"
                            val cardRequester = rememberRegisteredFocusRequester(cardKey, cardFocusRegistry)
                            val resumeLabel = buildString {
                                if (item.contentType == ContentType.SERIES) {
                                    append("S${item.seasonNumber}:E${item.episodeNumber} · ")
                                }
                                val rem = item.formattedRemainingTime()
                                if (rem.isNotBlank()) {
                                    append(rem)
                                } else {
                                    append("Resume ${item.formattedResumeTime()}")
                                }
                            }
                            MediaPosterCard(
                                item = item,
                                isLocked = isItemLocked(item),
                                isWidescreen = true,
                                showProgress = true,
                                subtitleOverride = resumeLabel,
                                onFocused = {
                                    lastNavigatedCardKey = cardKey
                                    onCardFocused(item)
                                },
                                onClick = {
                                    lastNavigatedCardKey = cardKey
                                    onPlayClick(item)
                                },
                                modifier = Modifier.focusRequester(cardRequester)
                            )
                        }
                    }
                }
            }
        }

        // My List Swimlane on Home
        if (destination == AppDestination.HOME && uiState.watchlistItems.isNotEmpty()) {
            val distinctWatchlist = uiState.watchlistItems.distinctBy {
                if (it.contentType == ContentType.SERIES && it.seriesName.isNotBlank()) "s_${it.seriesName}" else "i_${it.id}"
            }
            item(key = "home_watchlist_lane") {
                Column {
                    NetflixSwimlaneHeader(title = "My List", badge = "${distinctWatchlist.size}")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(distinctWatchlist, key = { "wl_${it.id}" }) { item ->
                            val cardKey = "wl_${item.id}"
                            val cardRequester = rememberRegisteredFocusRequester(cardKey, cardFocusRegistry)
                            MediaPosterCard(
                                item = item,
                                isLocked = isItemLocked(item),
                                isWidescreen = item.contentType == ContentType.LIVE_TV,
                                showProgress = item.hasResumePosition,
                                onFocused = {
                                    lastNavigatedCardKey = cardKey
                                    onCardFocused(item)
                                },
                                onClick = {
                                    lastNavigatedCardKey = cardKey
                                    onMediaClick(item)
                                },
                                modifier = Modifier.focusRequester(cardRequester)
                            )
                        }
                    }
                }
            }
        }

        // Top 10 Live TV Channels Row — direct play on channel click!
        if ((destination == AppDestination.HOME || destination == AppDestination.LIVE_TV) &&
            uiState.liveItems.isNotEmpty() &&
            uiState.selectedCategoryFilter == null
        ) {
            item(key = "top_10_live") {
                Column {
                    NetflixSwimlaneHeader(title = "Top 10 Live Channels Today", badge = "DIRECT PLAY")
                    Top10LiveRow(
                        items = uiState.liveItems,
                        isItemLocked = isItemLocked,
                        onItemClick = { channel ->
                            lastNavigatedCardKey = "top10_${channel.id}"
                            onPlayClick(channel)
                        },
                        onItemFocused = { channel ->
                            lastNavigatedCardKey = "top10_${channel.id}"
                            onCardFocused(channel)
                        },
                        cardModifier = { channel ->
                            val cardRequester = rememberRegisteredFocusRequester("top10_${channel.id}", cardFocusRegistry)
                            Modifier.focusRequester(cardRequester)
                        }
                    )
                }
            }
        }

        // Live TV Category Swimlanes — clicking any Live channel card plays it directly!
        if (destination == AppDestination.HOME || destination == AppDestination.LIVE_TV) {
            groupedLive.forEach { (groupName, channels) ->
                item(key = "live_group_$groupName") {
                    Column {
                        NetflixSwimlaneHeader(
                            title = if (destination == AppDestination.HOME) "Live · $groupName" else groupName,
                            badge = "${channels.size} CH"
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(channels, key = { "live_${it.id}" }) { channel ->
                                val cardKey = "live_${channel.id}"
                                val cardRequester = rememberRegisteredFocusRequester(cardKey, cardFocusRegistry)
                                MediaPosterCard(
                                    item = channel,
                                    isLocked = isItemLocked(channel),
                                    isWidescreen = true,
                                    onFocused = {
                                        lastNavigatedCardKey = cardKey
                                        onCardFocused(channel)
                                    },
                                    onClick = {
                                        lastNavigatedCardKey = cardKey
                                        onPlayClick(channel)
                                    },
                                    modifier = Modifier.focusRequester(cardRequester)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Movies Category Swimlanes (shows progress bar & resume label if partially watched)
        if (destination == AppDestination.HOME || destination == AppDestination.MOVIES) {
            groupedMovies.forEach { (groupName, movies) ->
                item(key = "movie_group_$groupName") {
                    Column {
                        NetflixSwimlaneHeader(
                            title = groupName,
                            badge = "${movies.size} FILMS"
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(movies, key = { "movie_${it.id}" }) { movie ->
                                val cardKey = "movie_${movie.id}"
                                val cardRequester = rememberRegisteredFocusRequester(cardKey, cardFocusRegistry)
                                MediaPosterCard(
                                    item = movie,
                                    isLocked = isItemLocked(movie),
                                    isWidescreen = false,
                                    showProgress = movie.hasResumePosition,
                                    subtitleOverride = if (movie.hasResumePosition) {
                                        "Resume ${movie.formattedResumeTime()}"
                                    } else {
                                        null
                                    },
                                    onFocused = {
                                        lastNavigatedCardKey = cardKey
                                        onCardFocused(movie)
                                    },
                                    onClick = {
                                        lastNavigatedCardKey = cardKey
                                        onMediaClick(movie)
                                    },
                                    modifier = Modifier.focusRequester(cardRequester)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Series Category Swimlanes (shows resume progress & episode badge if partially watched)
        if (destination == AppDestination.HOME || destination == AppDestination.SERIES) {
            groupedSeries.forEach { (groupName, shows) ->
                item(key = "series_group_$groupName") {
                    Column {
                        NetflixSwimlaneHeader(
                            title = groupName,
                            badge = "${shows.size} SERIES"
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(shows, key = { "series_${it.seriesName}" }) { series ->
                                val cardKey = "series_${series.seriesName}"
                                val cardRequester = rememberRegisteredFocusRequester(cardKey, cardFocusRegistry)
                                val seasonCount = series.seasons.size
                                val epCount = series.episodes.size
                                val primaryEp = series.primaryEpisode
                                val subtitle = if (primaryEp.hasResumePosition) {
                                    "Resume S${primaryEp.seasonNumber}:E${primaryEp.episodeNumber}"
                                } else {
                                    "${seasonCount}S · $epCount Eps"
                                }
                                MediaPosterCard(
                                    item = primaryEp,
                                    isLocked = isSeriesLocked(series),
                                    isWidescreen = false,
                                    showProgress = primaryEp.hasResumePosition,
                                    titleOverride = series.seriesName,
                                    subtitleOverride = subtitle,
                                    onFocused = {
                                        lastNavigatedCardKey = cardKey
                                        onCardFocused(primaryEp)
                                    },
                                    onClick = {
                                        lastNavigatedCardKey = cardKey
                                        onSeriesClick(series)
                                    },
                                    modifier = Modifier.focusRequester(cardRequester)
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
private fun EmptyCatalogView(
    onOpenPlaylists: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = StreamFlixIcons.LiveTv,
                contentDescription = null,
                tint = NetflixCrimson,
                modifier = Modifier.size(64.dp)
            )
            Text(
                text = "Your StreamFlix Catalog Is Empty",
                style = MaterialTheme.typography.headlineMedium,
                color = PureWhite
            )
            Text(
                text = "Connect an M3U/M3U8 link or Stalker MAG Portal to browse Live TV, Movies, and Series.",
                style = MaterialTheme.typography.bodyMedium,
                color = SilverText
            )
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = onOpenPlaylists,
                colors = ButtonDefaults.buttonColors(containerColor = NetflixCrimson, contentColor = PureWhite),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag("empty_add_m3u_button")
            ) {
                Icon(imageVector = StreamFlixIcons.AddLink, contentDescription = null)
                Spacer(modifier = Modifier.size(8.dp))
                Text("Add M3U or Stalker Portal", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
