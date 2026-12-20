package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.CatalogPriority
import com.example.data.model.ContentType
import com.example.data.model.MediaItemEntity
import com.example.data.model.SeriesGroup
import com.example.ui.components.BrowsePageSkeleton
import com.example.ui.components.CinemaCategoryFilterBar
import com.example.ui.components.CinemaDisplayHelper
import com.example.ui.components.CinemaHeroStage
import com.example.ui.components.MacPortalProgressCard
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.NetflixHeroBillboard
import com.example.ui.components.NetflixSwimlaneHeader
import com.example.ui.components.StreamFlixIcons
import com.example.ui.components.Top10LiveRow
import com.example.ui.components.VistaarDashboardHubSection
import com.example.ui.components.VistaarDashboardLiveRail
import com.example.ui.components.rememberRegisteredFocusRequester
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.KidsBlue
import com.example.ui.theme.MatchGreen
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText
import com.example.ui.theme.SubtleBorder
import com.example.ui.viewmodel.AppDestination
import com.example.ui.viewmodel.StreamFlixUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
    onToggleFavoriteChannel: (MediaItemEntity) -> Unit,
    onOpenCategoryManager: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onToggleUnlockSession: () -> Unit,
    onOpenJioTvLogin: () -> Unit = {},
    onSyncJioTv: () -> Unit = {},
    onNavigateToDestination: (AppDestination) -> Unit = {},
    onNavigateToLiveTab: (VistaarLiveTab) -> Unit = {},
    modifier: Modifier = Modifier,
    screenHeight: Dp = 540.dp,
    topOverlay: (@Composable (isScrolled: Boolean) -> Unit)? = null
) {
    val destination = uiState.currentDestination
    val hiddenCategories = uiState.settings.hiddenCategories
    val pinnedCategories = uiState.settings.pinnedCategories
    val favoriteChannelKeys = uiState.settings.favoriteChannelKeys

    val scopedItems = remember(uiState.allItems, uiState.liveItems, uiState.movieItems, destination) {
        when (destination) {
            AppDestination.LIVE_TV -> uiState.liveItems
            AppDestination.MOVIES -> uiState.movieItems
            AppDestination.SERIES -> uiState.allItems.filter { it.contentType == ContentType.SERIES }
            else -> uiState.allItems
        }
    }

    val rawCategories = remember(scopedItems) {
        scopedItems.map { it.groupTitle }.distinct()
    }

    val hiddenInScopeCount = remember(rawCategories, hiddenCategories) {
        rawCategories.count { it in hiddenCategories }
    }

    val availableCategories = remember(rawCategories, hiddenCategories, pinnedCategories) {
        CatalogPriority.sortAndFilterCategories(rawCategories, hiddenCategories, pinnedCategories)
    }

    val visibleScopedItems = remember(scopedItems, hiddenCategories) {
        if (hiddenCategories.isEmpty()) {
            scopedItems
        } else {
            val visible = scopedItems.filterNot { it.groupTitle in hiddenCategories }
            visible.ifEmpty { scopedItems }
        }
    }

    val visibleSeriesGroups = remember(uiState.seriesGroups, hiddenCategories) {
        if (hiddenCategories.isEmpty()) {
            uiState.seriesGroups
        } else {
            val visible = uiState.seriesGroups.filterNot { it.groupTitle in hiddenCategories }
            visible.ifEmpty { uiState.seriesGroups }
        }
    }

    val filteredItems = remember(visibleScopedItems, uiState.selectedCategoryFilter) {
        val cat = uiState.selectedCategoryFilter
        if (cat.isNullOrBlank()) visibleScopedItems else visibleScopedItems.filter { it.groupTitle == cat }
    }

    val filteredSeries = remember(visibleSeriesGroups, uiState.selectedCategoryFilter) {
        val cat = uiState.selectedCategoryFilter
        if (cat.isNullOrBlank()) visibleSeriesGroups else visibleSeriesGroups.filter { it.groupTitle == cat }
    }

    val isCinemaTab = destination == AppDestination.HOME ||
        destination == AppDestination.MOVIES ||
        destination == AppDestination.SERIES

    // On cinema tabs the hero stage is driven by its own switcher/rotation, so avoid
    // triggering full-screen ViewModel uiState emissions on every D-pad shelf card focus.
    val notifyCardFocus: (MediaItemEntity) -> Unit = remember(isCinemaTab, onCardFocused) {
        if (isCinemaTab) ({}) else onCardFocused
    }

    val heroHeight = remember(isWideScreen, screenHeight, destination) {
        if (isWideScreen) {
            when (destination) {
                AppDestination.HOME, AppDestination.MOVIES, AppDestination.SERIES -> (screenHeight * 0.56f).coerceIn(330.dp, 420.dp)
                else -> (screenHeight * 0.46f).coerceIn(244.dp, 290.dp)
            }
        } else {
            if (isCinemaTab) 420.dp else 450.dp
        }
    }

    val isCurrentTabEmpty = when (destination) {
        AppDestination.MOVIES -> uiState.movieItems.isEmpty()
        AppDestination.SERIES -> uiState.seriesGroups.isEmpty()
        AppDestination.LIVE_TV -> uiState.liveItems.isEmpty()
        else -> uiState.allItems.isEmpty()
    }

    if (!uiState.isCatalogLoaded || (uiState.isImportingPlaylist && isCurrentTabEmpty)) {
        Column(modifier = modifier.fillMaxSize().background(ObsidianBlack)) {
            topOverlay?.invoke(false)
            BrowsePageSkeleton(
                isWideScreen = isWideScreen,
                heroHeight = heroHeight,
                destination = destination,
                syncProgress = uiState.sourceSyncProgress,
                modifier = Modifier.weight(1f)
            )
        }
        return
    }

    if (isCurrentTabEmpty) {
        Column(modifier = modifier.fillMaxSize().background(ObsidianBlack)) {
            topOverlay?.invoke(false)
            EmptyCatalogView(
                destination = destination,
                hasAnyCatalogItems = uiState.allItems.isNotEmpty(),
                isJioLoggedIn = uiState.jioTvSession.isLoggedIn,
                onOpenPlaylists = onOpenPlaylists,
                onOpenJioTvLogin = onOpenJioTvLogin,
                modifier = Modifier.weight(1f)
            )
        }
        return
    }

    // For Movies & Series, strictly filter Hero candidates to verified VOD titles (no Live TV / 24-7 / 504P)
    val cinemaHeroCandidates = remember(
        visibleScopedItems,
        filteredItems,
        uiState.selectedCategoryFilter,
        destination,
        uiState.settings.kidsModeEnabled
    ) {
        if (!isCinemaTab) {
            emptyList()
        } else {
            val candidatePool = if (!uiState.selectedCategoryFilter.isNullOrBlank() &&
                filteredItems.any { !CinemaDisplayHelper.is24x7Channel(it) && !CinemaDisplayHelper.isLowResStream(it) }
            ) {
                filteredItems
            } else {
                visibleScopedItems
            }
            CinemaDisplayHelper.selectFeaturedHeroCandidates(
                items = candidatePool,
                destination = destination,
                isItemLocked = isItemLocked,
                maxCount = 5
            )
        }
    }
    var activeCinemaHeroId by remember(destination, uiState.selectedCategoryFilter) {
        mutableStateOf<Long?>(null)
    }

    val defaultHeroItem = remember(filteredItems, filteredSeries, cinemaHeroCandidates, destination, uiState.settings.kidsModeEnabled) {
        if (isCinemaTab && cinemaHeroCandidates.isNotEmpty()) {
            cinemaHeroCandidates.first()
        } else {
            val pool = if (destination == AppDestination.SERIES) {
                filteredSeries.map { it.primaryEpisode }
            } else {
                filteredItems
            }
            pool.firstOrNull { !isItemLocked(it) } ?: pool.firstOrNull() ?: uiState.allItems.first()
        }
    }

    val focusedSpotlightMatchesTab = uiState.focusedSpotlightItem?.let { focused ->
        when (destination) {
            AppDestination.LIVE_TV -> focused.contentType == ContentType.LIVE_TV
            AppDestination.MOVIES -> focused.contentType == ContentType.MOVIE
            AppDestination.SERIES -> focused.contentType == ContentType.SERIES
            else -> true
        }
    } ?: false

    val heroItem = if (isCinemaTab) {
        cinemaHeroCandidates.firstOrNull { it.id == activeCinemaHeroId }
            ?: cinemaHeroCandidates.firstOrNull()
            ?: defaultHeroItem
    } else if (isWideScreen && focusedSpotlightMatchesTab && uiState.focusedSpotlightItem != null) {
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

    val groupedLive = remember(filteredItems, pinnedCategories) {
        val byGroup = filteredItems.filter { it.contentType == ContentType.LIVE_TV }.groupBy { it.groupTitle }
        val orderedKeys = CatalogPriority.sortCategoriesWithPins(byGroup.keys.toList(), pinnedCategories)
        orderedKeys.mapNotNull { key -> byGroup[key]?.let { key to it } }
    }
    val groupedMovies = remember(filteredItems, pinnedCategories) {
        val byGroup = filteredItems.filter { it.contentType == ContentType.MOVIE }.groupBy { it.groupTitle }
        val orderedKeys = CatalogPriority.sortCategoriesWithPins(byGroup.keys.toList(), pinnedCategories)
        orderedKeys.mapNotNull { key -> byGroup[key]?.let { key to it } }
    }
    val groupedSeries = remember(filteredSeries, pinnedCategories) {
        val byGroup = filteredSeries.groupBy { it.groupTitle }
        val orderedKeys = CatalogPriority.sortCategoriesWithPins(byGroup.keys.toList(), pinnedCategories)
        orderedKeys.mapNotNull { key -> byGroup[key]?.let { key to it } }
    }

    val isCategoryFiltered = !uiState.selectedCategoryFilter.isNullOrBlank()
    val homeLiveGroups = remember(groupedLive, isCategoryFiltered) {
        if (isCategoryFiltered) groupedLive else groupedLive.take(6)
    }
    val homeMovieGroups = remember(groupedMovies, isCategoryFiltered) {
        if (isCategoryFiltered) groupedMovies else groupedMovies.take(6)
    }
    val homeSeriesGroups = remember(groupedSeries, isCategoryFiltered) {
        if (isCategoryFiltered) groupedSeries else groupedSeries.take(6)
    }
    val distinctWatchlist = remember(uiState.watchlistItems) {
        uiState.watchlistItems.distinctBy {
            if (it.contentType == ContentType.SERIES && it.seriesName.isNotBlank()) "s_${it.seriesName}" else "i_${it.id}"
        }
    }
    val featuredMovies = remember(uiState.movieItems) { uiState.movieItems.take(24) }
    val featuredSeries = remember(uiState.seriesGroups) { uiState.seriesGroups.take(24) }

    val listState = rememberLazyListState()
    val isHeaderScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 36
        }
    }
    val rowScrollScope = rememberCoroutineScope()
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

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        // 5–6 portrait cards per 16:9 viewport for comfortable 10-foot couch scannability
        val posterCardWidth = remember(maxWidth, isWideScreen) {
            if (isWideScreen) {
                ((maxWidth - 48.dp - 64.dp) / 5.3f).coerceIn(148.dp, 214.dp)
            } else {
                138.dp
            }
        }
        val landscapeCardWidth = remember(maxWidth, isWideScreen) {
            if (isWideScreen) {
                ((maxWidth - 48.dp - 42.dp) / 3.7f).coerceIn(220.dp, 286.dp)
            } else {
                232.dp
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Full-Bleed Cinematic Hero Stage (top bar floats cleanly over this & turns frosted on scroll)
            item(key = "hero_billboard", contentType = "hero") {
                if (isCinemaTab) {
                    CinemaHeroStage(
                        candidates = cinemaHeroCandidates,
                        activeItem = heroItem,
                        isLocked = isItemLocked(heroItem),
                        isWideScreen = isWideScreen,
                        heroHeight = heroHeight,
                        onSelectHeroItem = { selected ->
                            activeCinemaHeroId = selected.id
                            onCardFocused(selected)
                        },
                        onPlay = { onPlayClick(it) },
                        onToggleWatchlist = { onToggleWatchlist(it) },
                        onOpenDetails = { onInfoClick(it) }
                    )
                } else {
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
                        topOverlay = null,
                        onPlay = { onPlayClick(heroItem) },
                        onToggleWatchlist = { onToggleWatchlist(heroItem) },
                        onOpenDetails = { onInfoClick(heroItem) },
                        onLaunchExternal = { onExternalPlayClick(heroItem) }
                    )
                }
            }

            if (uiState.settings.parentalEnabled) {
                item(key = "parental_banner", contentType = "banner") {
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
                            .padding(horizontal = 24.dp, vertical = 2.dp)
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

        val activeSyncProgress = uiState.sourceSyncProgress
        if (uiState.isImportingPlaylist && activeSyncProgress != null) {
            item(key = "browse_sync_progress_banner", contentType = "banner") {
                MacPortalProgressCard(
                    progress = activeSyncProgress,
                    compact = true,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp)
                )
            }
        }

        // Vistaar-Inspired Dashboard Quick-Hub + JioTV Account Banner + Live Quick-Tune Rail
        if (destination == AppDestination.HOME) {
            item(key = "vistaar_dashboard_hub", contentType = "vistaar_hub") {
                val hdLiveCount = remember(uiState.liveItems) {
                    uiState.liveItems.count {
                        it.ratingLabel.equals("HD", ignoreCase = true) ||
                            it.title.contains(" HD", ignoreCase = true) ||
                            it.title.endsWith("HD")
                    }
                }
                VistaarDashboardHubSection(
                    jioSession = uiState.jioTvSession,
                    liveChannelCount = uiState.liveItems.size,
                    jioChannelCount = uiState.jioTvLiveChannels.size,
                    hdChannelCount = hdLiveCount,
                    favoriteChannelCount = uiState.favoriteLiveChannels.size,
                    movieCount = uiState.movieItems.size,
                    seriesCount = uiState.seriesGroups.size,
                    isSyncing = uiState.isImportingPlaylist || uiState.jioTvBusy,
                    onOpenJioTvLogin = onOpenJioTvLogin,
                    onSyncJioTv = onSyncJioTv,
                    onNavigateToDestination = onNavigateToDestination,
                    onNavigateToLiveTab = onNavigateToLiveTab
                )
            }

            if (uiState.liveItems.isNotEmpty() && uiState.selectedCategoryFilter == null) {
                item(key = "vistaar_dashboard_live_rail", contentType = "swimlane") {
                    val quickLiveChannels = remember(uiState.liveItems, uiState.jioTvLiveChannels) {
                        if (uiState.jioTvLiveChannels.isNotEmpty()) {
                            (uiState.jioTvLiveChannels.take(16) + uiState.liveItems.filterNot { it.isJioTvChannel }.take(8))
                        } else {
                            uiState.liveItems.take(20)
                        }
                    }
                    VistaarDashboardLiveRail(
                        channels = quickLiveChannels,
                        favoriteChannelKeys = favoriteChannelKeys,
                        isItemLocked = isItemLocked,
                        cardWidth = landscapeCardWidth,
                        onChannelClick = { onPlayClick(it) },
                        onChannelFocused = { notifyCardFocus(it) },
                        onToggleFavorite = onToggleFavoriteChannel,
                        onOpenFullGuide = { onNavigateToLiveTab(VistaarLiveTab.ALL) }
                    )
                }
            }
        }

        // Scrollable Category Filter Bar with smooth edge fade & far-right ghost Manage Groups button
        if (availableCategories.size > 1 || hiddenInScopeCount > 0) {
            item(key = "category_chips", contentType = "chips") {
                CinemaCategoryFilterBar(
                    categories = availableCategories,
                    selectedCategory = uiState.selectedCategoryFilter,
                    pinnedCategories = pinnedCategories,
                    hiddenCount = hiddenInScopeCount,
                    onSelectCategory = onSelectCategory,
                    onOpenCategoryManager = onOpenCategoryManager
                )
            }
        }

        // Dedicated Favorite Live TV Channels Swimlane (pinned at top of Live TV & Home!)
        if ((destination == AppDestination.LIVE_TV || destination == AppDestination.HOME) &&
            uiState.favoriteLiveChannels.isNotEmpty() &&
            uiState.selectedCategoryFilter == null
        ) {
            item(key = "favorite_live_channels_lane", contentType = "swimlane") {
                val favRowState = rememberLazyListState()
                Column {
                    NetflixSwimlaneHeader(
                        title = "Favorite Channels",
                        badge = "${uiState.favoriteLiveChannels.size} STARRED"
                    )
                    LazyRow(
                        state = favRowState,
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        itemsIndexed(
                            items = uiState.favoriteLiveChannels,
                            key = { _, it -> "fav_ch_${it.id}" },
                            contentType = { _, _ -> "widescreen_card" }
                        ) { index, channel ->
                            val cardKey = "fav_ch_${channel.id}"
                            val cardRequester = rememberRegisteredFocusRequester(cardKey, cardFocusRegistry)
                            MediaPosterCard(
                                item = channel,
                                isLocked = isItemLocked(channel),
                                isWidescreen = true,
                                cardWidth = landscapeCardWidth,
                                isFavorite = true,
                                onToggleFavorite = { onToggleFavoriteChannel(channel) },
                                onFocused = {
                                    lastNavigatedCardKey = cardKey
                                    scrollCardIntoView(rowScrollScope, favRowState, index)
                                    notifyCardFocus(channel)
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

        // Continue Watching Swimlane on Home, Movies, AND Series (direct resume where left off!)
        if (continueWatchingForTab.isNotEmpty()) {
            item(key = "continue_watching_lane_${destination.name}", contentType = "swimlane") {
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
                    val cwRowState = rememberLazyListState()
                    LazyRow(
                        state = cwRowState,
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        itemsIndexed(continueWatchingForTab, key = { _, it -> "cw_${it.id}" }, contentType = { _, _ -> "widescreen_card" }) { index, item ->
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
                                cardWidth = landscapeCardWidth,
                                showProgress = true,
                                subtitleOverride = resumeLabel,
                                onFocused = {
                                    lastNavigatedCardKey = cardKey
                                    scrollCardIntoView(rowScrollScope, cwRowState, index)
                                    notifyCardFocus(item)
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
        if (destination == AppDestination.HOME && distinctWatchlist.isNotEmpty()) {
            item(key = "home_watchlist_lane", contentType = "swimlane") {
                Column {
                    NetflixSwimlaneHeader(title = "My List", badge = "${distinctWatchlist.size}")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(distinctWatchlist, key = { "wl_${it.id}" }, contentType = { "poster_card" }) { item ->
                            val cardKey = "wl_${item.id}"
                            val cardRequester = rememberRegisteredFocusRequester(cardKey, cardFocusRegistry)
                            MediaPosterCard(
                                item = item,
                                isLocked = isItemLocked(item),
                                isWidescreen = item.contentType == ContentType.LIVE_TV || CinemaDisplayHelper.is24x7Channel(item),
                                cardWidth = if (item.contentType == ContentType.LIVE_TV || CinemaDisplayHelper.is24x7Channel(item)) landscapeCardWidth else posterCardWidth,
                                showProgress = item.hasResumePosition,
                                onFocused = {
                                    lastNavigatedCardKey = cardKey
                                    notifyCardFocus(item)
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
            item(key = "top_10_live", contentType = "top10_swimlane") {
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
                            notifyCardFocus(channel)
                        },
                        cardModifier = { channel ->
                            val cardRequester = rememberRegisteredFocusRequester("top10_${channel.id}", cardFocusRegistry)
                            Modifier.focusRequester(cardRequester)
                        }
                    )
                }
            }
        }

        // Featured Movies Swimlane near the top of Home so Movies are never buried under Live TV rows
        if (destination == AppDestination.HOME &&
            featuredMovies.isNotEmpty() &&
            uiState.selectedCategoryFilter == null
        ) {
            item(key = "home_featured_movies", contentType = "swimlane") {
                val featMoviesRowState = rememberLazyListState()
                Column {
                    NetflixSwimlaneHeader(
                        title = "Movies For You",
                        badge = "${uiState.movieItems.size} FILMS"
                    )
                    LazyRow(
                        state = featMoviesRowState,
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        itemsIndexed(
                            items = featuredMovies,
                            key = { _, it -> "home_feat_movie_${it.id}" },
                            contentType = { _, it -> if (CinemaDisplayHelper.is24x7Channel(it)) "widescreen_card" else "poster_card" }
                        ) { index, movie ->
                            val cardKey = "home_feat_movie_${movie.id}"
                            val cardRequester = rememberRegisteredFocusRequester(cardKey, cardFocusRegistry)
                            val useLandscape = CinemaDisplayHelper.is24x7Channel(movie)
                            MediaPosterCard(
                                item = movie,
                                isLocked = isItemLocked(movie),
                                isWidescreen = useLandscape,
                                cardWidth = if (useLandscape) landscapeCardWidth else posterCardWidth,
                                showProgress = movie.hasResumePosition,
                                subtitleOverride = if (movie.hasResumePosition) {
                                    "Resume ${movie.formattedResumeTime()}"
                                } else {
                                    null
                                },
                                onFocused = {
                                    lastNavigatedCardKey = cardKey
                                    scrollCardIntoView(rowScrollScope, featMoviesRowState, index)
                                    notifyCardFocus(movie)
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

        // Featured Series Swimlane near the top of Home so Series are immediately discoverable on TV
        if (destination == AppDestination.HOME &&
            featuredSeries.isNotEmpty() &&
            uiState.selectedCategoryFilter == null
        ) {
            item(key = "home_featured_series", contentType = "swimlane") {
                val featSeriesRowState = rememberLazyListState()
                Column {
                    NetflixSwimlaneHeader(
                        title = "Series & Shows",
                        badge = "${uiState.seriesGroups.size} SERIES"
                    )
                    LazyRow(
                        state = featSeriesRowState,
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        itemsIndexed(
                            items = featuredSeries,
                            key = { _, it -> "home_feat_series_${it.seriesName}" },
                            contentType = { _, _ -> "poster_card" }
                        ) { index, series ->
                            val cardKey = "home_feat_series_${series.seriesName}"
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
                                cardWidth = posterCardWidth,
                                showProgress = primaryEp.hasResumePosition,
                                titleOverride = series.seriesName,
                                subtitleOverride = subtitle,
                                onFocused = {
                                    lastNavigatedCardKey = cardKey
                                    scrollCardIntoView(rowScrollScope, featSeriesRowState, index)
                                    notifyCardFocus(primaryEp)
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

        // Live TV Category Swimlanes — clicking any Live channel card plays it directly!
        if (destination == AppDestination.HOME || destination == AppDestination.LIVE_TV) {
            val liveEntries = if (destination == AppDestination.HOME) homeLiveGroups else groupedLive
            liveEntries.forEach { (groupName, channels) ->
                item(key = "live_group_$groupName", contentType = "swimlane") {
                    val cleanedGroupTitle = remember(groupName) { CinemaDisplayHelper.cleanCategoryLabel(groupName) }
                    val rowState = rememberLazyListState()
                    Column {
                        NetflixSwimlaneHeader(
                            title = if (destination == AppDestination.HOME) "Live · $cleanedGroupTitle" else cleanedGroupTitle,
                            badge = "${channels.size} CH"
                        )
                        LazyRow(
                            state = rowState,
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            itemsIndexed(
                                items = channels,
                                key = { _, it -> "live_${groupName}_${it.id}" },
                                contentType = { _, _ -> "widescreen_card" }
                            ) { index, channel ->
                                val cardKey = "live_${groupName}_${channel.id}"
                                val cardRequester = rememberRegisteredFocusRequester(cardKey, cardFocusRegistry)
                                MediaPosterCard(
                                    item = channel,
                                    isLocked = isItemLocked(channel),
                                    isWidescreen = true,
                                    cardWidth = landscapeCardWidth,
                                    rowGroupTitle = groupName,
                                    isFavorite = channel.favoriteChannelKey() in favoriteChannelKeys,
                                    onToggleFavorite = { onToggleFavoriteChannel(channel) },
                                    onFocused = {
                                        lastNavigatedCardKey = cardKey
                                        scrollCardIntoView(rowScrollScope, rowState, index)
                                        notifyCardFocus(channel)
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

        // Movies Category Swimlanes (24/7 channels use 16:9 landscape + LIVE badge; VOD movies use 2:3 portrait)
        if (destination == AppDestination.HOME || destination == AppDestination.MOVIES) {
            val movieEntries = if (destination == AppDestination.HOME) homeMovieGroups else groupedMovies
            movieEntries.forEach { (groupName, movies) ->
                item(key = "movie_group_$groupName", contentType = "swimlane") {
                    val is24x7Row = remember(groupName, movies) {
                        groupName.contains("24/7", ignoreCase = true) ||
                            groupName.contains("24x7", ignoreCase = true) ||
                            movies.all { CinemaDisplayHelper.is24x7Channel(it) }
                    }
                    val cleanedGroupTitle = remember(groupName) { CinemaDisplayHelper.cleanCategoryLabel(groupName) }
                    val rowState = rememberLazyListState()
                    Column {
                        NetflixSwimlaneHeader(
                            title = cleanedGroupTitle,
                            badge = if (is24x7Row) "24/7 · ${movies.size} CH" else "${movies.size} FILMS"
                        )
                        LazyRow(
                            state = rowState,
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            itemsIndexed(
                                items = movies,
                                key = { _, it -> "movie_${groupName}_${it.id}" },
                                contentType = { _, _ -> if (is24x7Row) "widescreen_card" else "poster_card" }
                            ) { index, movie ->
                                val cardKey = "movie_${groupName}_${movie.id}"
                                val cardRequester = rememberRegisteredFocusRequester(cardKey, cardFocusRegistry)
                                val useLandscape = is24x7Row || CinemaDisplayHelper.is24x7Channel(movie)
                                MediaPosterCard(
                                    item = movie,
                                    isLocked = isItemLocked(movie),
                                    isWidescreen = useLandscape,
                                    cardWidth = if (useLandscape) landscapeCardWidth else posterCardWidth,
                                    rowGroupTitle = groupName,
                                    showProgress = movie.hasResumePosition,
                                    subtitleOverride = if (movie.hasResumePosition) {
                                        "Resume ${movie.formattedResumeTime()}"
                                    } else {
                                        null
                                    },
                                    onFocused = {
                                        lastNavigatedCardKey = cardKey
                                        scrollCardIntoView(rowScrollScope, rowState, index)
                                        notifyCardFocus(movie)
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
            val seriesEntries = if (destination == AppDestination.HOME) homeSeriesGroups else groupedSeries
            seriesEntries.forEach { (groupName, shows) ->
                item(key = "series_group_$groupName", contentType = "swimlane") {
                    val cleanedGroupTitle = remember(groupName) { CinemaDisplayHelper.cleanCategoryLabel(groupName) }
                    val rowState = rememberLazyListState()
                    Column {
                        NetflixSwimlaneHeader(
                            title = cleanedGroupTitle,
                            badge = "${shows.size} SERIES"
                        )
                        LazyRow(
                            state = rowState,
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            itemsIndexed(
                                items = shows,
                                key = { _, it -> "series_${groupName}_${it.seriesName}" },
                                contentType = { _, _ -> "poster_card" }
                            ) { index, series ->
                                val cardKey = "series_${groupName}_${series.seriesName}"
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
                                    cardWidth = posterCardWidth,
                                    rowGroupTitle = groupName,
                                    showProgress = primaryEp.hasResumePosition,
                                    titleOverride = series.seriesName,
                                    subtitleOverride = subtitle,
                                    onFocused = {
                                        lastNavigatedCardKey = cardKey
                                        scrollCardIntoView(rowScrollScope, rowState, index)
                                        notifyCardFocus(primaryEp)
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

        // Sticky Top Navigation Overlay transitioning from transparent over hero to dark glass on scroll
        if (topOverlay != null) {
            Box(modifier = Modifier.align(Alignment.TopCenter)) {
                topOverlay(isHeaderScrolled)
            }
        }
    }
}

private val activeRowScrollJobs = java.util.WeakHashMap<LazyListState, kotlinx.coroutines.Job>()

private fun scrollCardIntoView(
    scope: CoroutineScope,
    listState: LazyListState,
    index: Int
) {
    val layoutInfo = listState.layoutInfo
    val info = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
    val isPartiallyClipped = info == null ||
        info.offset < layoutInfo.viewportStartOffset ||
        (info.offset + info.size) > layoutInfo.viewportEndOffset
    if (isPartiallyClipped) {
        activeRowScrollJobs[listState]?.cancel()
        activeRowScrollJobs[listState] = scope.launch {
            runCatching { listState.animateScrollToItem(index) }
        }
    }
}

@Composable
private fun EmptyCatalogView(
    destination: AppDestination,
    hasAnyCatalogItems: Boolean,
    isJioLoggedIn: Boolean,
    onOpenPlaylists: () -> Unit,
    onOpenJioTvLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (headline, subtitle, buttonLabel) = when {
        hasAnyCatalogItems && destination == AppDestination.MOVIES -> Triple(
            "No Movies Synced Yet",
            "Your active MAC portal or M3U source did not return VOD movies yet. Open Sources and tap Refresh on your portal to re-sync Movies & Series.",
            "Open Sources & Refresh"
        )
        hasAnyCatalogItems && destination == AppDestination.SERIES -> Triple(
            "No Series Synced Yet",
            "Your active MAC portal or M3U source did not return TV series yet. Open Sources and tap Refresh on your portal to re-sync Series.",
            "Open Sources & Refresh"
        )
        hasAnyCatalogItems && destination == AppDestination.LIVE_TV -> Triple(
            "No Live TV Channels Found",
            "Sign in with your Jio number or connect a Live TV M3U / MAC portal to start watching.",
            "Manage Sources"
        )
        else -> Triple(
            "Welcome to StreamFlix",
            "Sign in with your Jio mobile number for instant JioTV Live channels, or connect an M3U / Stalker MAG Portal.",
            "Add M3U or Stalker Portal"
        )
    }

    val emptyIcon = when (destination) {
        AppDestination.MOVIES -> StreamFlixIcons.Movie
        AppDestination.SERIES -> StreamFlixIcons.Tv
        else -> StreamFlixIcons.LiveTv
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = GlassSurface,
            border = BorderStroke(1.dp, GlassBorder),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                CrimsonGlow.copy(alpha = 0.24f),
                                Color.Transparent,
                                Color.Transparent
                            )
                        )
                    )
                    .padding(horizontal = 28.dp, vertical = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        CrimsonBright.copy(alpha = 0.24f),
                                        CrimsonDeep.copy(alpha = 0.36f)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = emptyIcon,
                            contentDescription = null,
                            tint = CrimsonBright,
                            modifier = Modifier.size(38.dp)
                        )
                    }

                    Text(
                        text = headline,
                        style = MaterialTheme.typography.headlineMedium,
                        color = PureWhite,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverText,
                        textAlign = TextAlign.Center
                    )

                    if (!hasAnyCatalogItems) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(
                                StreamFlixIcons.LiveTv to "Live TV",
                                StreamFlixIcons.Movie to "Movies",
                                StreamFlixIcons.Tv to "Series"
                            ).forEach { (pillIcon, pillLabel) ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = ElevatedCardSurface.copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, GlassBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = pillIcon,
                                            contentDescription = null,
                                            tint = CrimsonBright,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = pillLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = SilverText
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    if (!isJioLoggedIn && (destination == AppDestination.HOME || destination == AppDestination.LIVE_TV)) {
                        Button(
                            onClick = onOpenJioTvLogin,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF0A66FF),
                                contentColor = PureWhite
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("empty_jiotv_signin_button")
                        ) {
                            Icon(
                                imageVector = StreamFlixIcons.LiveTv,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sign in with JioTV (OTP)", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    Button(
                        onClick = onOpenPlaylists,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NetflixCrimson,
                            contentColor = PureWhite
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("empty_add_m3u_button")
                    ) {
                        Icon(
                            imageVector = StreamFlixIcons.AddLink,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(buttonLabel, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
