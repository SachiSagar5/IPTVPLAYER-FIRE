package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.data.jiotv.JioTvMetadata
import com.example.data.model.CatalogPriority
import com.example.data.model.MediaItemEntity
import com.example.ui.components.BrowsePageSkeleton
import com.example.ui.components.MacPortalProgressCard
import com.example.ui.components.StreamFlixIcons
import com.example.ui.theme.AmbientIndigo
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.HighCardSurface
import com.example.ui.theme.KidsBlue
import com.example.ui.theme.LivePulseRed
import com.example.ui.theme.MatchGreen
import com.example.ui.theme.MutedText
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText
import com.example.ui.theme.SubtleBorder
import com.example.ui.viewmodel.AppDestination
import com.example.ui.viewmodel.StreamFlixUiState

private val VistaarJioBlue = Color(0xFF0A66FF)
private val VistaarJioCyan = Color(0xFF28B5F6)
private val VistaarSidebarBg = Color(0xFF0C0E18)

enum class VistaarLiveTab(val label: String) {
    ALL("All Channels"),
    JIOTV("JioTV"),
    HD("HD"),
    FAVORITES("Favourites"),
    IPTV("IPTV / MAC")
}

/**
 * Vistaar-inspired Live TV Channel Browser:
 * - Customizable top tabs (All Channels, JioTV, HD, Favourites, IPTV / MAC)
 * - Dual Genre + Language filtering (mirroring Vistaar's JioTV/IPTV guide)
 * - Side-by-side Category Sidebar + Focused Channel Preview Stage + 16:9 Grid on Android TV / Wide screens
 * - Compact stacked Live Preview + Filter Strip + 2-column Grid on Mobile
 * - Seamless inline JioTV OTP sign-in banner & account controls
 */
@Composable
fun LiveTvChannelsScreen(
    uiState: StreamFlixUiState,
    isWideScreen: Boolean,
    isItemLocked: (MediaItemEntity) -> Boolean,
    onPlayClick: (MediaItemEntity) -> Unit,
    onExternalPlayClick: (MediaItemEntity) -> Unit,
    onToggleFavoriteChannel: (MediaItemEntity) -> Unit,
    onOpenJioTvLogin: () -> Unit,
    onSyncJioTv: () -> Unit,
    onOpenCategoryManager: () -> Unit,
    onOpenPlaylists: () -> Unit,
    modifier: Modifier = Modifier,
    initialTab: VistaarLiveTab = VistaarLiveTab.ALL,
    topOverlay: (@Composable () -> Unit)? = null
) {
    val favoriteKeys = uiState.settings.favoriteChannelKeys
    val hiddenCategories = uiState.settings.hiddenCategories
    val pinnedCategories = uiState.settings.pinnedCategories

    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var selectedGenre by remember { mutableStateOf<String?>(null) }
    var selectedLanguage by remember { mutableStateOf<String?>(null) }
    var channelQuery by remember { mutableStateOf("") }
    var focusedChannelId by remember { mutableStateOf<Long?>(null) }

    val visibleLiveItems = remember(uiState.liveItems, hiddenCategories) {
        if (hiddenCategories.isEmpty()) {
            uiState.liveItems
        } else {
            val filtered = uiState.liveItems.filterNot { it.groupTitle in hiddenCategories }
            filtered.ifEmpty { uiState.liveItems }
        }
    }

    val tabScopedChannels = remember(visibleLiveItems, activeTab, favoriteKeys) {
        when (activeTab) {
            VistaarLiveTab.ALL -> visibleLiveItems
            VistaarLiveTab.JIOTV -> visibleLiveItems.filter { it.isJioTvChannel }
            VistaarLiveTab.HD -> visibleLiveItems.filter {
                it.ratingLabel.equals("HD", ignoreCase = true) ||
                    it.title.contains(" HD", ignoreCase = true) ||
                    it.title.endsWith("HD", ignoreCase = false)
            }
            VistaarLiveTab.FAVORITES -> visibleLiveItems.filter { it.favoriteChannelKey() in favoriteKeys }
            VistaarLiveTab.IPTV -> visibleLiveItems.filterNot { it.isJioTvChannel }
        }
    }

    val genreCounts = remember(tabScopedChannels) {
        tabScopedChannels.groupingBy { it.groupTitle.ifBlank { "Live TV" } }.eachCount()
    }

    val availableGenres = remember(genreCounts, pinnedCategories) {
        CatalogPriority.sortCategoriesWithPins(genreCounts.keys.toList(), pinnedCategories)
    }

    val availableLanguages = remember(tabScopedChannels) {
        val detected = tabScopedChannels.mapNotNull { item ->
            JioTvMetadata.inferLanguage(item.channelLanguage, item.groupTitle, item.title)
                .takeIf { it.isNotBlank() }
        }.toSet()
        val ordered = JioTvMetadata.preferredLanguageOrder.filter { it in detected }
        val extras = (detected - ordered.toSet()).sorted()
        ordered + extras
    }

    val filteredChannels = remember(tabScopedChannels, selectedGenre, selectedLanguage, channelQuery) {
        val q = channelQuery.trim()
        tabScopedChannels.filter { ch ->
            val genreOk = selectedGenre == null || ch.groupTitle.equals(selectedGenre, ignoreCase = true)
            val langOk = selectedLanguage == null ||
                JioTvMetadata.inferLanguage(ch.channelLanguage, ch.groupTitle, ch.title)
                    .equals(selectedLanguage, ignoreCase = true)
            val queryOk = q.isBlank() ||
                ch.title.contains(q, ignoreCase = true) ||
                ch.groupTitle.contains(q, ignoreCase = true) ||
                ch.channelNumber.toString() == q
            genreOk && langOk && queryOk
        }
    }

    val previewChannel = remember(focusedChannelId, filteredChannels) {
        filteredChannels.firstOrNull { it.id == focusedChannelId } ?: filteredChannels.firstOrNull()
    }

    if (!uiState.isCatalogLoaded) {
        Column(modifier = modifier.fillMaxSize()) {
            topOverlay?.invoke()
            BrowsePageSkeleton(
                isWideScreen = isWideScreen,
                heroHeight = 250.dp,
                destination = AppDestination.LIVE_TV,
                syncProgress = uiState.sourceSyncProgress,
                modifier = Modifier.weight(1f)
            )
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        topOverlay?.invoke()

        // Vistaar Top Tabs + Inline Search + JioTV Status Bar
        VistaarLiveTopControlBar(
            activeTab = activeTab,
            jioLoggedIn = uiState.jioTvSession.isLoggedIn,
            jioCount = uiState.jioTvLiveChannels.size,
            favCount = uiState.favoriteLiveChannels.size,
            totalCount = visibleLiveItems.size,
            searchQuery = channelQuery,
            onSelectTab = { next ->
                activeTab = next
                selectedGenre = null
                selectedLanguage = null
            },
            onSearchChange = { channelQuery = it },
            onOpenJioTvLogin = onOpenJioTvLogin,
            onOpenCategoryManager = onOpenCategoryManager,
            isWideScreen = isWideScreen
        )

        val activeSyncProgress = uiState.sourceSyncProgress
        if (uiState.isImportingPlaylist && activeSyncProgress != null) {
            MacPortalProgressCard(
                progress = activeSyncProgress,
                compact = true,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )
        }

        // Empty JioTV / No Live Channels State -> Vistaar JioTV Sign-In Prompt
        if (activeTab == VistaarLiveTab.JIOTV && !uiState.jioTvSession.isLoggedIn) {
            VistaarJioTvSignInPrompt(
                onSignInWithJio = onOpenJioTvLogin,
                onBrowseOtherSources = {
                    if (visibleLiveItems.isNotEmpty()) {
                        activeTab = VistaarLiveTab.ALL
                    } else {
                        onOpenPlaylists()
                    }
                },
                hasOtherLiveSources = visibleLiveItems.isNotEmpty(),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
            return
        }

        if (visibleLiveItems.isEmpty()) {
            VistaarJioTvSignInPrompt(
                onSignInWithJio = onOpenJioTvLogin,
                onBrowseOtherSources = onOpenPlaylists,
                hasOtherLiveSources = false,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
            return
        }

        if (isWideScreen) {
            // Vistaar Android TV Master-Detail Layout: Left Category Sidebar + Right Preview & Channel Grid
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                VistaarCategorySidebar(
                    genres = availableGenres,
                    genreCounts = genreCounts,
                    totalCount = tabScopedChannels.size,
                    selectedGenre = selectedGenre,
                    jioSessionConnected = uiState.jioTvSession.isLoggedIn,
                    jioMaskedNumber = uiState.jioTvSession.maskedMobileNumber,
                    onSelectGenre = { selectedGenre = it },
                    onOpenJioTvLogin = onOpenJioTvLogin,
                    onSyncJioTv = onSyncJioTv,
                    modifier = Modifier
                        .width(236.dp)
                        .fillMaxHeight()
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (availableLanguages.isNotEmpty()) {
                        VistaarLanguageStrip(
                            languages = availableLanguages,
                            selectedLanguage = selectedLanguage,
                            onSelectLanguage = { selectedLanguage = if (selectedLanguage == it) null else it }
                        )
                    }

                    previewChannel?.let { channel ->
                        VistaarLivePreviewStage(
                            channel = channel,
                            isLocked = isItemLocked(channel),
                            isFavorite = channel.favoriteChannelKey() in favoriteKeys,
                            isCompact = false,
                            onWatchNow = { onPlayClick(channel) },
                            onToggleFavorite = { onToggleFavoriteChannel(channel) },
                            onExternalPlay = { onExternalPlayClick(channel) }
                        )
                    }

                    if (filteredChannels.isEmpty()) {
                        VistaarNoMatchingChannels(
                            onClearFilters = {
                                selectedGenre = null
                                selectedLanguage = null
                                channelQuery = ""
                            },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 190.dp),
                            contentPadding = PaddingValues(bottom = 84.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("vistaar_live_channel_grid")
                        ) {
                            items(filteredChannels, key = { "vlive_${it.id}" }) { channel ->
                                VistaarChannelTile(
                                    channel = channel,
                                    isSelected = previewChannel?.id == channel.id,
                                    isLocked = isItemLocked(channel),
                                    isFavorite = channel.favoriteChannelKey() in favoriteKeys,
                                    onFocused = { focusedChannelId = channel.id },
                                    onToggleFavorite = { onToggleFavoriteChannel(channel) },
                                    onClick = {
                                        focusedChannelId = channel.id
                                        onPlayClick(channel)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Compact Mobile Vistaar Layout: Live Preview + Genre Strip + Language Strip + 2-Column Channel Grid
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (availableGenres.size > 1) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item {
                            FilterChip(
                                selected = selectedGenre == null,
                                onClick = { selectedGenre = null },
                                label = { Text("All Genres (${tabScopedChannels.size})") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PureWhite,
                                    selectedLabelColor = ObsidianBlack,
                                    containerColor = ElevatedCardSurface,
                                    labelColor = SilverText
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selectedGenre == null,
                                    borderColor = SubtleBorder
                                )
                            )
                        }
                        items(availableGenres, key = { "mgenre_$it" }) { genre ->
                            val selected = selectedGenre == genre
                            FilterChip(
                                selected = selected,
                                onClick = { selectedGenre = if (selected) null else genre },
                                label = { Text("$genre (${genreCounts[genre] ?: 0})") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NetflixCrimson,
                                    selectedLabelColor = PureWhite,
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

                if (availableLanguages.isNotEmpty()) {
                    VistaarLanguageStrip(
                        languages = availableLanguages,
                        selectedLanguage = selectedLanguage,
                        onSelectLanguage = { selectedLanguage = if (selectedLanguage == it) null else it }
                    )
                }

                if (filteredChannels.isEmpty()) {
                    VistaarNoMatchingChannels(
                        onClearFilters = {
                            selectedGenre = null
                            selectedLanguage = null
                            channelQuery = ""
                        },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(bottom = 96.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vistaar_live_channel_grid")
                    ) {
                        if (previewChannel != null) {
                            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                                VistaarLivePreviewStage(
                                    channel = previewChannel,
                                    isLocked = isItemLocked(previewChannel),
                                    isFavorite = previewChannel.favoriteChannelKey() in favoriteKeys,
                                    isCompact = true,
                                    onWatchNow = { onPlayClick(previewChannel) },
                                    onToggleFavorite = { onToggleFavoriteChannel(previewChannel) },
                                    onExternalPlay = { onExternalPlayClick(previewChannel) }
                                )
                            }
                        }
                        items(filteredChannels, key = { "vlive_m_${it.id}" }) { channel ->
                            VistaarChannelTile(
                                channel = channel,
                                isSelected = previewChannel?.id == channel.id,
                                isLocked = isItemLocked(channel),
                                isFavorite = channel.favoriteChannelKey() in favoriteKeys,
                                onFocused = { focusedChannelId = channel.id },
                                onToggleFavorite = { onToggleFavoriteChannel(channel) },
                                onClick = {
                                    focusedChannelId = channel.id
                                    onPlayClick(channel)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VistaarLiveTopControlBar(
    activeTab: VistaarLiveTab,
    jioLoggedIn: Boolean,
    jioCount: Int,
    favCount: Int,
    totalCount: Int,
    searchQuery: String,
    onSelectTab: (VistaarLiveTab) -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenJioTvLogin: () -> Unit,
    onOpenCategoryManager: () -> Unit,
    isWideScreen: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(AmbientIndigo.copy(alpha = 0.35f), ObsidianBlack)
                )
            )
            .padding(horizontal = if (isWideScreen) 20.dp else 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                items(VistaarLiveTab.entries) { tab ->
                    val selected = activeTab == tab
                    val tabText = when (tab) {
                        VistaarLiveTab.ALL -> "${tab.label} ($totalCount)"
                        VistaarLiveTab.JIOTV -> if (jioLoggedIn) "JioTV ($jioCount)" else "JioTV · Sign In"
                        VistaarLiveTab.FAVORITES -> if (favCount > 0) "★ Favourites ($favCount)" else "★ Favourites"
                        else -> tab.label
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectTab(tab) },
                        label = {
                            Text(
                                text = tabText,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (tab == VistaarLiveTab.JIOTV) VistaarJioBlue else NetflixCrimson,
                            selectedLabelColor = PureWhite,
                            containerColor = GlassSurface,
                            labelColor = SilverText
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = if (tab == VistaarLiveTab.JIOTV && !selected) VistaarJioCyan.copy(alpha = 0.45f) else GlassBorder
                        ),
                        modifier = Modifier.testTag("vistaar_live_tab_${tab.name.lowercase()}")
                    )
                }
            }

            if (isWideScreen) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Filter channels…", style = MaterialTheme.typography.bodySmall) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = SilverText,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = if (searchQuery.isNotBlank()) {
                        {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear filter",
                                    tint = SilverText,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    } else {
                        null
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = CharcoalSurface,
                        unfocusedContainerColor = CharcoalSurface,
                        focusedBorderColor = PureWhite,
                        unfocusedBorderColor = SubtleBorder,
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = PureWhite,
                        cursorColor = NetflixCrimson
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .width(230.dp)
                        .testTag("vistaar_live_search_input")
                )
            }

            Surface(
                onClick = onOpenJioTvLogin,
                shape = RoundedCornerShape(10.dp),
                color = if (jioLoggedIn) MatchGreen.copy(alpha = 0.16f) else VistaarJioBlue.copy(alpha = 0.22f),
                border = BorderStroke(1.dp, if (jioLoggedIn) MatchGreen.copy(alpha = 0.6f) else VistaarJioCyan),
                modifier = Modifier.testTag("vistaar_jiotv_account_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (jioLoggedIn) MatchGreen else VistaarJioCyan)
                    )
                    Text(
                        text = if (jioLoggedIn) "JioTV" else "Jio Login",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = PureWhite
                    )
                }
            }

            if (isWideScreen) {
                OutlinedButton(
                    onClick = onOpenCategoryManager,
                    border = BorderStroke(1.dp, SubtleBorder),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("vistaar_manage_groups_button")
                ) {
                    Icon(
                        imageVector = StreamFlixIcons.Tune,
                        contentDescription = "Manage groups",
                        tint = PureWhite,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        if (!isWideScreen) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search live channels or number…", style = MaterialTheme.typography.bodySmall) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = SilverText,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = if (searchQuery.isNotBlank()) {
                    {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear search",
                                tint = SilverText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CharcoalSurface,
                    unfocusedContainerColor = CharcoalSurface,
                    focusedBorderColor = PureWhite,
                    unfocusedBorderColor = SubtleBorder,
                    focusedTextColor = PureWhite,
                    unfocusedTextColor = PureWhite,
                    cursorColor = NetflixCrimson
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vistaar_live_search_input")
            )
        }
    }
}

@Composable
private fun VistaarCategorySidebar(
    genres: List<String>,
    genreCounts: Map<String, Int>,
    totalCount: Int,
    selectedGenre: String?,
    jioSessionConnected: Boolean,
    jioMaskedNumber: String,
    onSelectGenre: (String?) -> Unit,
    onOpenJioTvLogin: () -> Unit,
    onSyncJioTv: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = VistaarSidebarBg,
        border = BorderStroke(1.dp, SubtleBorder.copy(alpha = 0.6f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = "CATEGORIES",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MutedText,
                modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 8.dp)
            )
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                item(key = "sidebar_all") {
                    VistaarSidebarRow(
                        label = "All Channels",
                        count = totalCount,
                        selected = selectedGenre == null,
                        onClick = { onSelectGenre(null) }
                    )
                }
                items(genres, key = { "sidebar_$it" }) { genre ->
                    VistaarSidebarRow(
                        label = genre,
                        count = genreCounts[genre] ?: 0,
                        selected = selectedGenre == genre,
                        onClick = { onSelectGenre(genre) }
                    )
                }
            }

            HorizontalDivider(color = SubtleBorder.copy(alpha = 0.7f))

            // JioTV quick account footer in Vistaar sidebar
            Surface(
                onClick = onOpenJioTvLogin,
                color = if (jioSessionConnected) ElevatedCardSurface else VistaarJioBlue.copy(alpha = 0.18f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (jioSessionConnected) MatchGreen.copy(alpha = 0.45f) else VistaarJioCyan.copy(alpha = 0.6f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (jioSessionConnected) "JioTV Signed In" else "Login with JioTV",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = PureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (jioSessionConnected) jioMaskedNumber else "Watch 800+ live channels",
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (jioSessionConnected) {
                        IconButton(
                            onClick = onSyncJioTv,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Sync JioTV guide",
                                tint = VistaarJioCyan,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VistaarSidebarRow(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val bgColor by animateColorAsState(
        targetValue = when {
            selected -> NetflixCrimson.copy(alpha = 0.24f)
            focused -> HighCardSurface
            else -> Color.Transparent
        },
        label = "sidebar_row_bg"
    )
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = when {
            focused -> BorderStroke(2.dp, PureWhite)
            selected -> BorderStroke(1.dp, NetflixCrimson.copy(alpha = 0.65f))
            else -> null
        },
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Normal
                ),
                color = if (selected || focused) PureWhite else SilverText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) CrimsonBright else MutedText
            )
        }
    }
}

@Composable
private fun VistaarLanguageStrip(
    languages: List<String>,
    selectedLanguage: String?,
    onSelectLanguage: (String) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        item {
            FilterChip(
                selected = selectedLanguage == null,
                onClick = { if (selectedLanguage != null) onSelectLanguage(selectedLanguage) },
                label = { Text("All Languages", style = MaterialTheme.typography.labelSmall) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = VistaarJioCyan.copy(alpha = 0.24f),
                    selectedLabelColor = PureWhite,
                    containerColor = ElevatedCardSurface,
                    labelColor = SilverText
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selectedLanguage == null,
                    borderColor = if (selectedLanguage == null) VistaarJioCyan else SubtleBorder
                )
            )
        }
        items(languages, key = { "lang_$it" }) { lang ->
            val selected = selectedLanguage == lang
            FilterChip(
                selected = selected,
                onClick = { onSelectLanguage(lang) },
                label = { Text(lang, style = MaterialTheme.typography.labelSmall) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = VistaarJioBlue,
                    selectedLabelColor = PureWhite,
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

@Composable
private fun VistaarLivePreviewStage(
    channel: MediaItemEntity,
    isLocked: Boolean,
    isFavorite: Boolean,
    isCompact: Boolean,
    onWatchNow: () -> Unit,
    onToggleFavorite: () -> Unit,
    onExternalPlay: () -> Unit
) {
    val language = JioTvMetadata.inferLanguage(channel.channelLanguage, channel.groupTitle, channel.title)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CharcoalSurface,
        border = BorderStroke(1.dp, GlassBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vistaar_live_preview_stage")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            if (channel.isJioTvChannel) VistaarJioBlue.copy(alpha = 0.24f) else NetflixCrimson.copy(alpha = 0.22f),
                            AmbientIndigo.copy(alpha = 0.35f),
                            CharcoalSurface
                        )
                    )
                )
                .padding(if (isCompact) 14.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Live Channel Logo Stage
            Box(
                modifier = Modifier
                    .size(if (isCompact) 72.dp else 94.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianBlack.copy(alpha = 0.85f))
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                if (channel.logoUrl.isNotBlank()) {
                    SubcomposeAsyncImage(
                        model = channel.logoUrl,
                        contentDescription = channel.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                        error = {
                            Icon(
                                imageVector = StreamFlixIcons.LiveTv,
                                contentDescription = null,
                                tint = SilverText,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    )
                } else {
                    Icon(
                        imageVector = StreamFlixIcons.LiveTv,
                        contentDescription = null,
                        tint = SilverText,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = LivePulseRed
                    ) {
                        Text(
                            text = "LIVE",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    if (channel.isJioTvChannel) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = VistaarJioBlue
                        ) {
                            Text(
                                text = "JIOTV",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = PureWhite,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (channel.ratingLabel.equals("HD", ignoreCase = true)) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ElevatedCardSurface,
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Text(
                                text = "HD",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = PureWhite,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (channel.channelNumber > 0) {
                        Text(
                            text = "CH ${channel.channelNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedText
                        )
                    }
                }

                Text(
                    text = channel.title,
                    style = if (isCompact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                    color = PureWhite,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = listOfNotNull(
                        channel.groupTitle.takeIf { it.isNotBlank() },
                        language.takeIf { it.isNotBlank() }
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onWatchNow,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PureWhite,
                            contentColor = ObsidianBlack
                        ),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("vistaar_watch_live_button")
                    ) {
                        Icon(
                            imageVector = if (isLocked) Icons.Filled.Lock else Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isLocked) "Unlock & Watch" else "Watch Live",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    OutlinedButton(
                        onClick = onToggleFavorite,
                        border = BorderStroke(1.dp, if (isFavorite) GoldAccent else SubtleBorder),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("vistaar_favorite_button")
                    ) {
                        Icon(
                            imageVector = if (isFavorite) StreamFlixIcons.Star else StreamFlixIcons.StarOutline,
                            contentDescription = "Toggle favorite",
                            tint = if (isFavorite) GoldAccent else PureWhite,
                            modifier = Modifier.size(16.dp)
                        )
                        if (!isCompact) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isFavorite) "Starred" else "Favourite", color = PureWhite)
                        }
                    }

                    if (!isCompact) {
                        OutlinedButton(
                            onClick = onExternalPlay,
                            border = BorderStroke(1.dp, SubtleBorder),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = StreamFlixIcons.OpenInNew,
                                contentDescription = "External player",
                                tint = SilverText,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("External", color = SilverText)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VistaarChannelTile(
    channel: MediaItemEntity,
    isSelected: Boolean,
    isLocked: Boolean,
    isFavorite: Boolean,
    onFocused: () -> Unit,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.04f else 1f,
        animationSpec = spring(stiffness = 500f, dampingRatio = 0.8f),
        label = "channel_tile_scale"
    )
    val language = remember(channel.channelLanguage, channel.groupTitle, channel.title) {
        JioTvMetadata.inferLanguage(channel.channelLanguage, channel.groupTitle, channel.title)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isFocused) HighCardSurface else ElevatedCardSurface,
        border = BorderStroke(
            width = if (isFocused) 2.dp else 1.dp,
            color = when {
                isFocused -> PureWhite
                isSelected -> NetflixCrimson.copy(alpha = 0.7f)
                else -> GlassBorder
            }
        ),
        modifier = Modifier
            .scale(scale)
            .fillMaxWidth()
            .onFocusChanged {
                isFocused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .clickable(onClick = onClick)
            .focusable()
            .testTag("vistaar_channel_tile_${channel.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 16:9 Channel Logo Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                if (channel.isJioTvChannel) VistaarJioBlue.copy(alpha = 0.16f) else AmbientIndigo.copy(alpha = 0.25f),
                                ObsidianBlack
                            )
                        )
                    )
                    .padding(12.dp)
            ) {
                if (channel.logoUrl.isNotBlank()) {
                    SubcomposeAsyncImage(
                        model = channel.logoUrl,
                        contentDescription = channel.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxSize(0.76f),
                        error = {
                            Icon(
                                imageVector = StreamFlixIcons.LiveTv,
                                contentDescription = null,
                                tint = MutedText,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    )
                } else {
                    Icon(
                        imageVector = StreamFlixIcons.LiveTv,
                        contentDescription = null,
                        tint = MutedText,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(32.dp)
                    )
                }

                // Top-left live/source badge
                Row(
                    modifier = Modifier.align(Alignment.TopStart),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (channel.channelNumber > 0) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = ObsidianBlack.copy(alpha = 0.78f)
                        ) {
                            Text(
                                text = "#${channel.channelNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SilverText,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (channel.isJioTvChannel) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = VistaarJioBlue.copy(alpha = 0.9f)
                        ) {
                            Text(
                                text = "JIO",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = PureWhite,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }

                // Top-right favorite star / lock
                Row(
                    modifier = Modifier.align(Alignment.TopEnd),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isLocked) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Locked",
                            tint = NetflixCrimson,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(ObsidianBlack.copy(alpha = 0.65f))
                            .clickable(onClick = onToggleFavorite),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isFavorite) StreamFlixIcons.Star else StreamFlixIcons.StarOutline,
                            contentDescription = "Favorite channel",
                            tint = if (isFavorite) GoldAccent else SilverText,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                // Bottom-right HD badge
                if (channel.ratingLabel.equals("HD", ignoreCase = true)) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = ObsidianBlack.copy(alpha = 0.82f),
                        border = BorderStroke(0.5.dp, GlassBorder),
                        modifier = Modifier.align(Alignment.BottomEnd)
                    ) {
                        Text(
                            text = "HD",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            // Channel Title + Genre/Language Footer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = channel.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOfNotNull(
                        channel.groupTitle.takeIf { it.isNotBlank() },
                        language.takeIf { it.isNotBlank() }
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun VistaarJioTvSignInPrompt(
    onSignInWithJio: () -> Unit,
    onBrowseOtherSources: () -> Unit,
    hasOtherLiveSources: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = CharcoalSurface,
            border = BorderStroke(1.dp, GlassBorder),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                VistaarJioBlue.copy(alpha = 0.22f),
                                CharcoalSurface
                            )
                        )
                    )
                    .padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.linearGradient(listOf(VistaarJioBlue, VistaarJioCyan))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = StreamFlixIcons.LiveTv,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Text(
                    text = "Watch Live TV with JioTV",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = PureWhite
                )

                Text(
                    text = "Sign in using your Jio mobile number and OTP to stream live channels included in your plan—organized by genre, language, HD, and favourites.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SilverText
                )

                Button(
                    onClick = onSignInWithJio,
                    colors = ButtonDefaults.buttonColors(containerColor = VistaarJioBlue, contentColor = PureWhite),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("vistaar_prompt_jio_login_button")
                ) {
                    Text("Sign in with Jio Number (OTP)", style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = onBrowseOtherSources,
                    border = BorderStroke(1.dp, SubtleBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = if (hasOtherLiveSources) "Browse IPTV / MAC Channels" else "Add M3U or MAC Portal Instead",
                        color = PureWhite
                    )
                }
            }
        }
    }
}

@Composable
private fun VistaarNoMatchingChannels(
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Text(
                text = "No channels match these filters",
                style = MaterialTheme.typography.titleMedium,
                color = PureWhite
            )
            OutlinedButton(
                onClick = onClearFilters,
                border = BorderStroke(1.dp, SubtleBorder),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Reset Filters", color = PureWhite)
            }
        }
    }
}
