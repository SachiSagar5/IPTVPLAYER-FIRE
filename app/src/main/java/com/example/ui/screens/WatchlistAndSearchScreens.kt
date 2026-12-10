package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ContentType
import com.example.data.model.MediaItemEntity
import com.example.ui.components.ArtworkImage
import com.example.ui.components.MacPortalProgressCard
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.SearchResultsSkeleton
import com.example.ui.components.StreamFlixIcons
import com.example.ui.components.WatchlistGridSkeleton
import com.example.ui.components.fallbackDrawableFor
import com.example.ui.components.rememberRegisteredFocusRequester
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.HighCardSurface
import com.example.ui.theme.LivePulseRed
import com.example.ui.theme.MutedText
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText
import com.example.ui.theme.SubtleBorder
import com.example.ui.viewmodel.StreamFlixUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun MyListScreen(
    uiState: StreamFlixUiState,
    isItemLocked: (MediaItemEntity) -> Boolean,
    onMediaClick: (MediaItemEntity) -> Unit,
    onToggleWatchlist: (MediaItemEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedType by remember { mutableStateOf<ContentType?>(null) }
    val cardFocusRegistry = remember { mutableMapOf<String, FocusRequester>() }
    var lastNavigatedKey by remember { mutableStateOf<String?>(null) }

    val isOverlayActive = uiState.activePlayerItem != null ||
        uiState.selectedDetailItem != null ||
        uiState.selectedSeriesDetail != null ||
        uiState.isResolvingStream
    var wasOverlayActive by remember { mutableStateOf(false) }

    LaunchedEffect(isOverlayActive) {
        if (wasOverlayActive && !isOverlayActive) {
            val targetKey = lastNavigatedKey
            if (targetKey != null) {
                delay(70L)
                runCatching { cardFocusRegistry[targetKey]?.requestFocus() }
            }
        }
        wasOverlayActive = isOverlayActive
    }

    val distinctWatchlist = remember(uiState.watchlistItems, selectedType) {
        uiState.watchlistItems
            .distinctBy {
                if (it.contentType == ContentType.SERIES && it.seriesName.isNotBlank()) "s_${it.seriesName}" else "i_${it.id}"
            }
            .filter { selectedType == null || it.contentType == selectedType }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(34.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.verticalGradient(listOf(CrimsonBright, CrimsonDeep))
                        )
                )
                Column {
                    Text(
                        text = "MY LIST",
                        style = MaterialTheme.typography.displaySmall,
                        color = PureWhite
                    )
                    Text(
                        text = "Personalized watchlist for ${uiState.settings.profileName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverText
                    )
                }
            }
            Surface(
                color = GlassSurface,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, GlassBorder)
            ) {
                Text(
                    text = "${distinctWatchlist.size} Saved",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = PureWhite,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val filters = listOf(
                null to "All",
                ContentType.LIVE_TV to "Live TV",
                ContentType.MOVIE to "Movies",
                ContentType.SERIES to "Series"
            )
            items(filters) { (type, label) ->
                FilterChip(
                    selected = selectedType == type,
                    onClick = { selectedType = type },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PureWhite,
                        selectedLabelColor = ObsidianBlack,
                        containerColor = ElevatedCardSurface,
                        labelColor = SilverText
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selectedType == type,
                        borderColor = SubtleBorder
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (!uiState.isCatalogLoaded) {
            WatchlistGridSkeleton(modifier = Modifier.weight(1f))
        } else if (distinctWatchlist.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = GlassSurface,
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 26.dp, vertical = 30.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = NetflixCrimson.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, NetflixCrimson.copy(alpha = 0.35f)),
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = StreamFlixIcons.BookmarkBorder,
                                    contentDescription = null,
                                    tint = CrimsonBright,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                        Text(
                            text = "Your Watchlist Is Empty",
                            style = MaterialTheme.typography.titleLarge,
                            color = PureWhite,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Tap + My List on any live channel, movie, or series to build your personal cinema queue.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverText,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 152.dp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 110.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(
                    items = distinctWatchlist,
                    key = { "mylist_${it.id}" },
                    contentType = { "watchlist_card" }
                ) { item ->
                    val cardKey = "mylist_${item.id}"
                    val cardRequester = rememberRegisteredFocusRequester(cardKey, cardFocusRegistry)
                    Box {
                        MediaPosterCard(
                            item = item,
                            isLocked = isItemLocked(item),
                            isWidescreen = false,
                            showProgress = item.hasResumePosition,
                            cardWidth = 170.dp,
                            onFocused = { lastNavigatedKey = cardKey },
                            onClick = {
                                lastNavigatedKey = cardKey
                                onMediaClick(item)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(cardRequester)
                        )
                        Surface(
                            onClick = { onToggleWatchlist(item) },
                            shape = RoundedCornerShape(6.dp),
                            color = ObsidianBlack.copy(alpha = 0.78f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = StreamFlixIcons.DeleteOutline,
                                    contentDescription = "Remove from My List",
                                    tint = PureWhite,
                                    modifier = Modifier.size(18.dp)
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
fun SearchScreen(
    uiState: StreamFlixUiState,
    isItemLocked: (MediaItemEntity) -> Boolean,
    onQueryChange: (String) -> Unit,
    onTypeFilterChange: (ContentType?) -> Unit,
    onMediaClick: (MediaItemEntity) -> Unit,
    onPlayClick: (MediaItemEntity) -> Unit,
    onExternalPlayClick: (MediaItemEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val rowFocusRegistry = remember { mutableMapOf<String, FocusRequester>() }
    var lastNavigatedKey by remember { mutableStateOf<String?>(null) }

    val isOverlayActive = uiState.activePlayerItem != null ||
        uiState.selectedDetailItem != null ||
        uiState.selectedSeriesDetail != null ||
        uiState.isResolvingStream
    var wasOverlayActive by remember { mutableStateOf(false) }

    LaunchedEffect(isOverlayActive) {
        if (wasOverlayActive && !isOverlayActive) {
            val targetKey = lastNavigatedKey
            if (targetKey != null) {
                delay(70L)
                runCatching { rowFocusRegistry[targetKey]?.requestFocus() }
            }
        }
        wasOverlayActive = isOverlayActive
    }

    var isSearching by remember { mutableStateOf(true) }
    val results by produceState<List<MediaItemEntity>>(
        initialValue = emptyList(),
        uiState.allItems,
        uiState.searchQuery,
        uiState.searchTypeFilter
    ) {
        isSearching = true
        val rawQuery = uiState.searchQuery.trim()
        if (rawQuery.isNotEmpty()) {
            delay(110L)
        }
        val itemsSnapshot = uiState.allItems
        val typeFilter = uiState.searchTypeFilter
        value = withContext(Dispatchers.Default) {
            val out = ArrayList<MediaItemEntity>(60)
            val seenKeys = HashSet<String>(96)
            for (item in itemsSnapshot) {
                if (typeFilter != null && item.contentType != typeFilter) continue
                if (rawQuery.isNotEmpty()) {
                    val matched = item.title.contains(rawQuery, ignoreCase = true) ||
                        item.seriesName.contains(rawQuery, ignoreCase = true) ||
                        item.groupTitle.contains(rawQuery, ignoreCase = true)
                    if (!matched) continue
                }
                val dedupKey = if (item.contentType == ContentType.SERIES && item.seriesName.isNotBlank()) {
                    "s_${item.seriesName}"
                } else {
                    "i_${item.id}"
                }
                if (seenKeys.add(dedupKey)) {
                    out.add(item)
                    if (out.size >= 60) break
                }
            }
            out
        }
        isSearching = false
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 12.dp)
    ) {
        // Frosted Glass Search Input Bar
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onQueryChange,
            placeholder = {
                Text(
                    text = "Search live channels, movies, series, categories…",
                    color = MutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(imageVector = Icons.Filled.Search, contentDescription = null, tint = CrimsonBright)
            },
            trailingIcon = {
                if (uiState.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(imageVector = Icons.Filled.Close, contentDescription = "Clear search", tint = SilverText)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = ElevatedCardSurface,
                unfocusedContainerColor = GlassSurface,
                focusedBorderColor = CrimsonBright,
                unfocusedBorderColor = GlassBorder,
                focusedTextColor = PureWhite,
                unfocusedTextColor = PureWhite,
                cursorColor = NetflixCrimson
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("search_input")
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Type Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val filters = listOf(
                null to "All (${uiState.allItems.size})",
                ContentType.LIVE_TV to "Live TV",
                ContentType.MOVIE to "Movies",
                ContentType.SERIES to "Series"
            )
            items(filters) { (type, label) ->
                FilterChip(
                    selected = uiState.searchTypeFilter == type,
                    onClick = { onTypeFilterChange(type) },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NetflixCrimson,
                        selectedLabelColor = PureWhite,
                        containerColor = ElevatedCardSurface,
                        labelColor = SilverText
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = uiState.searchTypeFilter == type,
                        borderColor = SubtleBorder
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        val activeSyncProgress = uiState.sourceSyncProgress
        if (uiState.isImportingPlaylist && activeSyncProgress != null) {
            MacPortalProgressCard(
                progress = activeSyncProgress,
                compact = true,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
        }

        Text(
            text = when {
                !uiState.isCatalogLoaded || isSearching -> "Searching catalog…"
                uiState.searchQuery.isBlank() -> "Top Picks & Trending Streams"
                else -> "${results.size} Results"
            },
            style = MaterialTheme.typography.titleMedium,
            color = SilverText,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
        )

        if (!uiState.isCatalogLoaded || isSearching) {
            SearchResultsSkeleton(modifier = Modifier.weight(1f))
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
            items(
                items = results,
                key = { "search_${it.id}" },
                contentType = { "search_result" }
            ) { item ->
                val rowKey = "search_${item.id}"
                val rowRequester = rememberRegisteredFocusRequester(rowKey, rowFocusRegistry)
                var rowFocused by remember { mutableStateOf(false) }
                val locked = isItemLocked(item)
                val displayTitle = if (item.contentType == ContentType.SERIES && item.seriesName.isNotBlank()) {
                    item.seriesName
                } else {
                    item.title
                }

                Surface(
                    onClick = {
                        lastNavigatedKey = rowKey
                        onMediaClick(item)
                    },
                    shape = RoundedCornerShape(13.dp),
                    color = if (rowFocused) HighCardSurface else GlassSurface,
                    border = BorderStroke(
                        if (rowFocused) 2.dp else 1.dp,
                        if (rowFocused) PureWhite else GlassBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(rowRequester)
                        .onFocusChanged {
                            rowFocused = it.isFocused
                            if (it.isFocused) lastNavigatedKey = rowKey
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 112.dp, height = 64.dp)
                                .clip(RoundedCornerShape(6.dp))
                        ) {
                            ArtworkImage(
                                url = item.logoUrl,
                                fallbackRes = fallbackDrawableFor(item.contentType, item.id.toInt()),
                                contentDescription = displayTitle,
                                contentScale = ContentScale.Crop,
                                maxDecodeWidthPx = 240,
                                maxDecodeHeightPx = 140,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (item.contentType == ContentType.LIVE_TV) {
                                Surface(
                                    color = LivePulseRed,
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(4.dp)
                                ) {
                                    Text(
                                        text = "LIVE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PureWhite,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${item.groupTitle} · ${item.ratingLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = {
                                lastNavigatedKey = rowKey
                                onExternalPlayClick(item)
                            }
                        ) {
                            Icon(
                                imageVector = StreamFlixIcons.OpenInNew,
                                contentDescription = "Open in external player",
                                tint = SilverText
                            )
                        }

                        Surface(
                            onClick = {
                                lastNavigatedKey = rowKey
                                onPlayClick(item)
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (locked) NetflixCrimson.copy(alpha = 0.22f) else NetflixCrimson.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, if (locked) NetflixCrimson else CrimsonBright.copy(alpha = 0.55f)),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (locked) Icons.Filled.Lock else Icons.Filled.PlayArrow,
                                    contentDescription = if (locked) "Unlock and play" else "Play",
                                    tint = PureWhite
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
