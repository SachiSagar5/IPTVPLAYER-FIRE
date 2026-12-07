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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.ContentType
import com.example.data.model.MediaItemEntity
import com.example.data.model.SeriesGroup
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.NetflixHeroBillboard
import com.example.ui.components.NetflixSwimlaneHeader
import com.example.ui.components.Top10LiveRow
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

@Composable
fun BrowseScreen(
    uiState: StreamFlixUiState,
    isWideScreen: Boolean,
    isItemLocked: (MediaItemEntity) -> Boolean,
    isSeriesLocked: (SeriesGroup) -> Boolean,
    onCardFocused: (MediaItemEntity) -> Unit,
    onSelectCategory: (String?) -> Unit,
    onMediaClick: (MediaItemEntity) -> Unit,
    onSeriesClick: (SeriesGroup) -> Unit,
    onPlayClick: (MediaItemEntity) -> Unit,
    onExternalPlayClick: (MediaItemEntity) -> Unit,
    onToggleWatchlist: (MediaItemEntity) -> Unit,
    onOpenPlaylists: () -> Unit,
    onToggleUnlockSession: () -> Unit,
    modifier: Modifier = Modifier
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
        scopedItems.map { it.groupTitle }.distinct().sorted()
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
        EmptyCatalogView(
            onOpenPlaylists = onOpenPlaylists,
            modifier = modifier
        )
        return
    }

    // Live TV Focus Spotlight: smoothly reflects currently focused card on Fire TV / Android TV!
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

    val groupedLive = remember(filteredItems) {
        filteredItems.filter { it.contentType == ContentType.LIVE_TV }.groupBy { it.groupTitle }
    }
    val groupedMovies = remember(filteredItems) {
        filteredItems.filter { it.contentType == ContentType.MOVIE }.groupBy { it.groupTitle }
    }
    val groupedSeries = remember(filteredSeries) {
        filteredSeries.groupBy { it.groupTitle }
    }

    LazyColumn(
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
                                uiState.isParentalSessionUnlocked -> Icons.Filled.LockOpen
                                uiState.settings.kidsModeEnabled -> Icons.Filled.ChildCare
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

        // Full-Bleed Netflix Hero Billboard with silky crossfade on TV D-pad focus
        item(key = "hero_billboard") {
            NetflixHeroBillboard(
                item = heroItem,
                isLocked = isItemLocked(heroItem),
                isWideScreen = isWideScreen,
                onPlay = { onPlayClick(heroItem) },
                onToggleWatchlist = { onToggleWatchlist(heroItem) },
                onOpenDetails = { onMediaClick(heroItem) },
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

        // Continue Watching Swimlane
        if (destination == AppDestination.HOME && uiState.continueWatching.isNotEmpty()) {
            item(key = "continue_watching_lane") {
                Column {
                    NetflixSwimlaneHeader(
                        title = "Continue Watching for ${uiState.settings.profileName}",
                        badge = "${uiState.continueWatching.size}"
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(uiState.continueWatching, key = { "cw_${it.id}" }) { item ->
                            MediaPosterCard(
                                item = item,
                                isLocked = isItemLocked(item),
                                isWidescreen = true,
                                showProgress = true,
                                onFocused = { onCardFocused(item) },
                                onClick = { onPlayClick(item) }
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
                            MediaPosterCard(
                                item = item,
                                isLocked = isItemLocked(item),
                                isWidescreen = item.contentType == ContentType.LIVE_TV,
                                onFocused = { onCardFocused(item) },
                                onClick = { onMediaClick(item) }
                            )
                        }
                    }
                }
            }
        }

        // Top 10 Live TV Channels Row
        if ((destination == AppDestination.HOME || destination == AppDestination.LIVE_TV) &&
            uiState.liveItems.isNotEmpty() &&
            uiState.selectedCategoryFilter == null
        ) {
            item(key = "top_10_live") {
                Column {
                    NetflixSwimlaneHeader(title = "Top 10 Live Channels Today", badge = "LIVE")
                    Top10LiveRow(
                        items = uiState.liveItems,
                        isItemLocked = isItemLocked,
                        onItemClick = onMediaClick,
                        onItemFocused = onCardFocused
                    )
                }
            }
        }

        // Live TV Category Swimlanes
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
                                MediaPosterCard(
                                    item = channel,
                                    isLocked = isItemLocked(channel),
                                    isWidescreen = true,
                                    onFocused = { onCardFocused(channel) },
                                    onClick = { onMediaClick(channel) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Movies Category Swimlanes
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
                                MediaPosterCard(
                                    item = movie,
                                    isLocked = isItemLocked(movie),
                                    isWidescreen = false,
                                    onFocused = { onCardFocused(movie) },
                                    onClick = { onMediaClick(movie) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Series Category Swimlanes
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
                                val seasonCount = series.seasons.size
                                val epCount = series.episodes.size
                                MediaPosterCard(
                                    item = series.primaryEpisode,
                                    isLocked = isSeriesLocked(series),
                                    isWidescreen = false,
                                    titleOverride = series.seriesName,
                                    subtitleOverride = "${seasonCount}S · $epCount Eps",
                                    onFocused = { onCardFocused(series.primaryEpisode) },
                                    onClick = { onSeriesClick(series) }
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
                imageVector = Icons.Filled.LiveTv,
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
                Icon(imageVector = Icons.Filled.AddLink, contentDescription = null)
                Spacer(modifier = Modifier.size(8.dp))
                Text("Add M3U or Stalker Portal", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
