package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.data.jiotv.JioTvAvailabilityHelper
import com.example.data.jiotv.JioTvAvailabilityState
import com.example.data.jiotv.JioTvMetadata
import com.example.data.model.CatalogPriority
import com.example.data.model.MediaItemEntity
import com.example.ui.components.BrowsePageSkeleton
import com.example.ui.components.LIVE_PREVIEW_DWELL_MS
import com.example.ui.components.LiveMiniPreviewState
import com.example.ui.components.MacPortalProgressCard
import com.example.ui.components.StreamFlixIcons
import com.example.ui.components.VistaarCanvasBlack
import com.example.ui.components.VistaarIconTileBg
import com.example.ui.components.VistaarJioBlue
import com.example.ui.components.VistaarJioCyan
import com.example.ui.components.VistaarJioTvSignInPrompt
import com.example.ui.components.VistaarLiveBadgeRed
import com.example.ui.components.VistaarNoMatchingChannels
import com.example.ui.components.VistaarPillBorder
import com.example.ui.components.VistaarPillContainer
import com.example.ui.components.VistaarProgressBlue
import com.example.ui.components.VistaarProgressTrack
import com.example.ui.components.VistaarRightPreviewPane
import com.example.ui.components.VistaarScheduleDialog
import com.example.ui.components.VistaarSelectedSurface
import com.example.ui.components.VistaarSubtleSurface
import com.example.ui.components.VistaarTextMuted
import com.example.ui.components.VistaarTextSecondary
import com.example.ui.components.canAutoPlayLivePreview
import com.example.ui.components.computeLiveProgramSlot
import com.example.ui.components.formatMiniPreviewError
import com.example.ui.theme.MatchGreen
import com.example.ui.theme.PureWhite
import com.example.ui.viewmodel.AppDestination
import com.example.ui.viewmodel.StreamFlixUiState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class VistaarLiveTab(val label: String) {
    ALL("Guide"),
    JIOTV("Jio TV"),
    HD("HD"),
    FAVORITES("Favourites"),
    IPTV("Free TV")
}

private enum class SidebarFilterMode {
    GENRE,
    LANGUAGE
}

/**
 * Vistaar-style 3-Pane Live TV Screen:
 * - Floating center pill navigation bar (Search, Home, Jio TV, Free TV, HD, Guide, Favourites)
 *   plus live status counter, ticking clock, Refresh, and Settings buttons
 * - Left pane: Genre / Language segmented toggle + category list with right-aligned channel counts
 * - Middle pane: Numbered live channel list with rounded logo tiles, active show title,
 *   sky-blue live progress bar, and crisp red LIVE badge
 * - Right pane: 16:9 Live Preview Card, programme metadata, timeline bar, Watch + Schedule buttons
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
    onNavigateHome: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onToggleHideUnavailable: () -> Unit = {},
    onStartAvailabilityCheck: () -> Unit = {},
    onRecheckAvailability: () -> Unit = {},
    onResolvePreviewStream: suspend (MediaItemEntity, Boolean) -> Result<MediaItemEntity> = { item, _ ->
        Result.success(item)
    },
    modifier: Modifier = Modifier,
    initialTab: VistaarLiveTab = VistaarLiveTab.ALL,
    topOverlay: (@Composable () -> Unit)? = null
) {
    val favoriteKeys = uiState.settings.favoriteChannelKeys
    val hiddenCategories = uiState.settings.hiddenCategories
    val pinnedCategories = uiState.settings.pinnedCategories
    val jioAvailability = uiState.jioTvAvailability

    // Auto-start Vistaar-style background JioTV availability scan whenever signed in with JioTV channels
    LaunchedEffect(uiState.jioTvSession.isLoggedIn, uiState.jioTvLiveChannels.size) {
        if (uiState.jioTvSession.isLoggedIn && uiState.jioTvLiveChannels.isNotEmpty()) {
            onStartAvailabilityCheck()
        }
    }

    val defaultTab = remember(initialTab, uiState.jioTvLiveChannels.size) {
        if (initialTab == VistaarLiveTab.ALL && uiState.jioTvLiveChannels.isNotEmpty()) {
            VistaarLiveTab.JIOTV
        } else {
            initialTab
        }
    }
    var activeTab by remember(initialTab) { mutableStateOf(defaultTab) }
    var filterMode by remember { mutableStateOf(SidebarFilterMode.GENRE) }
    var selectedGenre by remember { mutableStateOf<String?>(null) }
    var selectedLanguage by remember { mutableStateOf<String?>(null) }
    var searchExpanded by remember { mutableStateOf(false) }
    var channelQuery by remember { mutableStateOf("") }
    var focusedChannelId by remember { mutableStateOf<Long?>(null) }
    var showScheduleForChannel by remember { mutableStateOf<MediaItemEntity?>(null) }

    // Ticking live clock for header time + broadcast progress bars
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(30_000L)
        }
    }
    val clockText = remember(nowMs / 30_000L) {
        SimpleDateFormat("h:mm a", Locale.US).format(Date(nowMs))
    }

    val visibleLiveItems = remember(uiState.liveItems, hiddenCategories) {
        if (hiddenCategories.isEmpty()) {
            uiState.liveItems
        } else {
            val filtered = uiState.liveItems.filterNot { it.groupTitle in hiddenCategories }
            filtered.ifEmpty { uiState.liveItems }
        }
    }

    val tabScopedChannels = remember(visibleLiveItems, activeTab, favoriteKeys, jioAvailability) {
        val scoped = when (activeTab) {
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
        JioTvAvailabilityHelper.filterAndPrioritizeChannels(scoped, jioAvailability)
    }

    val genreCounts = remember(tabScopedChannels) {
        tabScopedChannels.groupingBy { it.groupTitle.ifBlank { "Live TV" } }.eachCount()
    }
    val availableGenres = remember(genreCounts, pinnedCategories) {
        CatalogPriority.sortCategoriesWithPins(genreCounts.keys.toList(), pinnedCategories)
    }

    val languageCounts = remember(tabScopedChannels) {
        tabScopedChannels
            .mapNotNull { item ->
                JioTvMetadata.inferLanguage(item.channelLanguage, item.groupTitle, item.title)
                    .takeIf { it.isNotBlank() }
            }
            .groupingBy { it }
            .eachCount()
    }
    val availableLanguages = remember(languageCounts) {
        val keys = languageCounts.keys
        val ordered = JioTvMetadata.preferredLanguageOrder.filter { it in keys }
        val extras = (keys - ordered.toSet()).sorted()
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

    val previewIndex = remember(focusedChannelId, filteredChannels) {
        val idx = filteredChannels.indexOfFirst { it.id == focusedChannelId }
        if (idx >= 0) idx else 0
    }
    val previewChannel = filteredChannels.getOrNull(previewIndex)

    // Release mini-player whenever the app backgrounds or a modal/full-screen player opens
    val lifecycleOwner = LocalLifecycleOwner.current
    var isLifecycleResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isLifecycleResumed = true
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP,
                Lifecycle.Event.ON_DESTROY -> isLifecycleResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val hasActiveModalOrPlayer = uiState.activePlayerItem != null ||
        uiState.isResolvingStream ||
        uiState.externalChooserItem != null ||
        uiState.pinPrompt != null ||
        uiState.showJioTvLoginDialog ||
        uiState.jioTvPlaybackError != null ||
        showScheduleForChannel != null ||
        uiState.showProfilePicker
    val isPreviewChannelLocked = previewChannel != null && isItemLocked(previewChannel)
    val canPlayMiniPreview = canAutoPlayLivePreview(
        channel = previewChannel,
        isCatalogLoaded = uiState.isCatalogLoaded,
        isLifecycleResumed = isLifecycleResumed,
        isChannelLocked = isPreviewChannelLocked,
        hasActiveModalOrPlayer = hasActiveModalOrPlayer,
        jioTvLoggedIn = uiState.jioTvSession.isLoggedIn
    )

    var miniPreviewState by remember { mutableStateOf<LiveMiniPreviewState>(LiveMiniPreviewState.Idle) }

    LaunchedEffect(previewChannel?.id, canPlayMiniPreview) {
        val target = previewChannel
        if (target == null || !canPlayMiniPreview) {
            miniPreviewState = LiveMiniPreviewState.Idle
            return@LaunchedEffect
        }
        val current = miniPreviewState
        if (current is LiveMiniPreviewState.Playing && current.channelId == target.id) {
            return@LaunchedEffect
        }

        // Stop any previous channel immediately when the user moves to a new channel,
        // wait 2 seconds for focus/selection to settle, then start mini video playback.
        miniPreviewState = LiveMiniPreviewState.Dwelling(target.id)
        delay(LIVE_PREVIEW_DWELL_MS)

        miniPreviewState = LiveMiniPreviewState.Resolving(target.id)
        onResolvePreviewStream(target, false).fold(
            onSuccess = { playable ->
                if (playable.streamUrl.isNotBlank()) {
                    miniPreviewState = LiveMiniPreviewState.Playing(target.id, playable)
                } else {
                    miniPreviewState = LiveMiniPreviewState.Error(target.id, "Preview unavailable")
                }
            },
            onFailure = { err ->
                miniPreviewState = LiveMiniPreviewState.Error(
                    target.id,
                    formatMiniPreviewError(err.localizedMessage)
                )
            }
        )
    }

    val launchWatchNow: (MediaItemEntity) -> Unit = { ch ->
        miniPreviewState = LiveMiniPreviewState.Idle
        onPlayClick(ch)
    }
    val launchExternalPlay: (MediaItemEntity) -> Unit = { ch ->
        miniPreviewState = LiveMiniPreviewState.Idle
        onExternalPlayClick(ch)
    }

    if (!uiState.isCatalogLoaded) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(VistaarCanvasBlack)
        ) {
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
            .background(VistaarCanvasBlack)
    ) {
        topOverlay?.invoke()

        // Vistaar Floating Top Bar (Brand | Center Floating Pill Tabs | Checking X/N + Clock + Refresh + Settings)
        VistaarHeaderNavigationBar(
            activeTab = activeTab,
            isWideScreen = isWideScreen,
            searchExpanded = searchExpanded,
            clockText = clockText,
            visibleCount = filteredChannels.size,
            totalCount = visibleLiveItems.size,
            jioLoggedIn = uiState.jioTvSession.isLoggedIn,
            jioAvailability = jioAvailability,
            onNavigateHome = onNavigateHome,
            onToggleSearch = {
                searchExpanded = !searchExpanded
                if (!searchExpanded) channelQuery = ""
            },
            onSelectTab = { next ->
                activeTab = next
                selectedGenre = null
                selectedLanguage = null
            },
            onToggleHideUnavailable = onToggleHideUnavailable,
            onRefreshClick = {
                if (uiState.jioTvSession.isLoggedIn) onSyncJioTv() else onOpenJioTvLogin()
            },
            onSettingsClick = if (isWideScreen) onOpenSettings else onOpenCategoryManager
        )

        // Expandable Inline Search Strip
        AnimatedVisibility(
            visible = searchExpanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (isWideScreen) 24.dp else 14.dp, vertical = 6.dp)
            ) {
                OutlinedTextField(
                    value = channelQuery,
                    onValueChange = { channelQuery = it },
                    placeholder = {
                        Text(
                            "Search channels by name, category, or number…",
                            style = MaterialTheme.typography.bodySmall,
                            color = VistaarTextMuted
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = VistaarTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                if (channelQuery.isNotBlank()) channelQuery = "" else searchExpanded = false
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close search",
                                tint = VistaarTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = VistaarPillContainer,
                        unfocusedContainerColor = VistaarPillContainer,
                        focusedBorderColor = PureWhite.copy(alpha = 0.65f),
                        unfocusedBorderColor = VistaarPillBorder,
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = PureWhite,
                        cursorColor = PureWhite
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vistaar_live_search_input")
                )
            }
        }

        val activeSyncProgress = uiState.sourceSyncProgress
        if (uiState.isImportingPlaylist && activeSyncProgress != null) {
            MacPortalProgressCard(
                progress = activeSyncProgress,
                compact = true,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
            )
        }

        // Clear India-network notice when JioTV Akamai CDN returns HTTP 451 (e.g., cloud preview emulator or non-India IP)
        if (uiState.jioTvSession.isLoggedIn &&
            jioAvailability.isGeoBlocked &&
            (activeTab == VistaarLiveTab.JIOTV || activeTab == VistaarLiveTab.ALL)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF2B2010),
                border = BorderStroke(1.dp, Color(0xFFFFB74D).copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (isWideScreen) 24.dp else 14.dp, vertical = 4.dp)
                    .testTag("vistaar_geoblock_notice_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "JioTV requires an Indian network (HTTP 451)",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFFFFCC80)
                        )
                        Text(
                            text = "Your Jio account & guide are working, but this cloud preview or non-India IP is geo-blocked by Jio. Export and install the APK on an Android device in India to stream live.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                            color = VistaarTextSecondary
                        )
                    }
                    Surface(
                        onClick = onRecheckAvailability,
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFFFB74D).copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, Color(0xFFFFB74D).copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("vistaar_geoblock_recheck_button")
                    ) {
                        Text(
                            text = "Re-check",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFFFFCC80),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Empty JioTV tab -> Sign-In Prompt
        if (activeTab == VistaarLiveTab.JIOTV && !uiState.jioTvSession.isLoggedIn) {
            VistaarJioTvSignInPrompt(
                onSignInWithJio = onOpenJioTvLogin,
                onBrowseOtherSources = {
                    if (visibleLiveItems.isNotEmpty()) activeTab = VistaarLiveTab.ALL else onOpenPlaylists()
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
            // Exact 3-Pane Vistaar Layout: Left Genre/Language Sidebar | Middle Channel List | Right Live Preview
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                // LEFT PANE: Genre / Language Toggle + Category Counts List
                VistaarCategorySidebarPane(
                    filterMode = filterMode,
                    genres = availableGenres,
                    genreCounts = genreCounts,
                    languages = availableLanguages,
                    languageCounts = languageCounts,
                    totalCount = tabScopedChannels.size,
                    selectedGenre = selectedGenre,
                    selectedLanguage = selectedLanguage,
                    jioLoggedIn = uiState.jioTvSession.isLoggedIn,
                    jioMaskedNumber = uiState.jioTvSession.maskedMobileNumber,
                    onSelectFilterMode = { filterMode = it },
                    onSelectGenre = { selectedGenre = it },
                    onSelectLanguage = { selectedLanguage = it },
                    onOpenJioTvLogin = onOpenJioTvLogin,
                    modifier = Modifier
                        .width(214.dp)
                        .fillMaxHeight()
                )

                // MIDDLE PANE: Clean Numbered Live Channel List
                Box(
                    modifier = Modifier
                        .weight(1.06f)
                        .fillMaxHeight()
                ) {
                    if (filteredChannels.isEmpty()) {
                        VistaarNoMatchingChannels(
                            onClearFilters = {
                                selectedGenre = null
                                selectedLanguage = null
                                channelQuery = ""
                            }
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 32.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("vistaar_live_channel_grid")
                        ) {
                            itemsIndexed(
                                items = filteredChannels,
                                key = { _, ch -> "vlive_${ch.id}" }
                            ) { index, channel ->
                                val isSelected = previewChannel?.id == channel.id
                                val chId = channel.stalkerMovieId.trim()
                                VistaarNumberedChannelRow(
                                    indexNumber = index + 1,
                                    channel = channel,
                                    nowMs = nowMs,
                                    isSelected = isSelected,
                                    isLocked = isItemLocked(channel),
                                    isFavorite = channel.favoriteChannelKey() in favoriteKeys,
                                    isVerifiedLive = channel.isJioTvChannel && chId in jioAvailability.playableChannelIds,
                                    isMarkedOffline = channel.isJioTvChannel && chId in jioAvailability.unavailableChannelIds,
                                    onFocused = { focusedChannelId = channel.id },
                                    onClick = {
                                        if (isSelected) {
                                            launchWatchNow(channel)
                                        } else {
                                            focusedChannelId = channel.id
                                        }
                                    },
                                    onLongClick = { onToggleFavoriteChannel(channel) }
                                )
                            }
                        }
                    }
                }

                // RIGHT PANE: 16:9 Live Preview Mini Player + Programme Details + Watch / Schedule Buttons
                Box(
                    modifier = Modifier
                        .weight(0.94f)
                        .fillMaxHeight()
                ) {
                    previewChannel?.let { channel ->
                        VistaarRightPreviewPane(
                            channel = channel,
                            displayIndex = previewIndex + 1,
                            nowMs = nowMs,
                            isLocked = isItemLocked(channel),
                            isFavorite = channel.favoriteChannelKey() in favoriteKeys,
                            isCompact = false,
                            miniPreviewState = miniPreviewState,
                            onRefreshPreviewStream = { item -> onResolvePreviewStream(item, true) },
                            onPreviewError = { chId, msg ->
                                if (previewChannel.id == chId) {
                                    miniPreviewState = LiveMiniPreviewState.Error(chId, msg)
                                }
                            },
                            onWatchNow = { launchWatchNow(channel) },
                            onOpenSchedule = { showScheduleForChannel = channel },
                            onToggleFavorite = { onToggleFavoriteChannel(channel) },
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 24.dp)
                        )
                    }
                }
            }
        } else {
            // Compact Mobile Adaptation: Genre/Language Strip + Preview Stage + Numbered Channel List
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                VistaarCompactFilterHeader(
                    filterMode = filterMode,
                    genres = availableGenres,
                    genreCounts = genreCounts,
                    languages = availableLanguages,
                    languageCounts = languageCounts,
                    totalCount = tabScopedChannels.size,
                    selectedGenre = selectedGenre,
                    selectedLanguage = selectedLanguage,
                    onSelectFilterMode = { filterMode = it },
                    onSelectGenre = { selectedGenre = it },
                    onSelectLanguage = { selectedLanguage = it }
                )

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
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vistaar_live_channel_grid")
                    ) {
                        if (previewChannel != null) {
                            item(key = "mobile_preview_stage") {
                                VistaarRightPreviewPane(
                                    channel = previewChannel,
                                    displayIndex = previewIndex + 1,
                                    nowMs = nowMs,
                                    isLocked = isItemLocked(previewChannel),
                                    isFavorite = previewChannel.favoriteChannelKey() in favoriteKeys,
                                    isCompact = true,
                                    miniPreviewState = miniPreviewState,
                                    onRefreshPreviewStream = { item -> onResolvePreviewStream(item, true) },
                                    onPreviewError = { chId, msg ->
                                        if (previewChannel.id == chId) {
                                            miniPreviewState = LiveMiniPreviewState.Error(chId, msg)
                                        }
                                    },
                                    onWatchNow = { launchWatchNow(previewChannel) },
                                    onOpenSchedule = { showScheduleForChannel = previewChannel },
                                    onToggleFavorite = { onToggleFavoriteChannel(previewChannel) },
                                    modifier = Modifier.padding(bottom = 10.dp)
                                )
                            }
                        }
                        itemsIndexed(
                            items = filteredChannels,
                            key = { _, ch -> "vlive_m_${ch.id}" }
                        ) { index, channel ->
                            val isSelected = previewChannel?.id == channel.id
                            val chId = channel.stalkerMovieId.trim()
                            VistaarNumberedChannelRow(
                                indexNumber = index + 1,
                                channel = channel,
                                nowMs = nowMs,
                                isSelected = isSelected,
                                isLocked = isItemLocked(channel),
                                isFavorite = channel.favoriteChannelKey() in favoriteKeys,
                                isVerifiedLive = channel.isJioTvChannel && chId in jioAvailability.playableChannelIds,
                                isMarkedOffline = channel.isJioTvChannel && chId in jioAvailability.unavailableChannelIds,
                                onFocused = { focusedChannelId = channel.id },
                                onClick = {
                                    if (isSelected) {
                                        launchWatchNow(channel)
                                    } else {
                                        focusedChannelId = channel.id
                                    }
                                },
                                onLongClick = { onToggleFavoriteChannel(channel) }
                            )
                        }
                    }
                }
            }
        }
    }

    showScheduleForChannel?.let { schedChannel ->
        VistaarScheduleDialog(
            channel = schedChannel,
            nowMs = nowMs,
            isFavorite = schedChannel.favoriteChannelKey() in favoriteKeys,
            onWatchNow = { launchWatchNow(schedChannel) },
            onExternalPlay = { launchExternalPlay(schedChannel) },
            onToggleFavorite = { onToggleFavoriteChannel(schedChannel) },
            onDismiss = { showScheduleForChannel = null }
        )
    }
}

@Composable
private fun VistaarHeaderNavigationBar(
    activeTab: VistaarLiveTab,
    isWideScreen: Boolean,
    searchExpanded: Boolean,
    clockText: String,
    visibleCount: Int,
    totalCount: Int,
    jioLoggedIn: Boolean,
    jioAvailability: JioTvAvailabilityState,
    onNavigateHome: () -> Unit,
    onToggleSearch: () -> Unit,
    onSelectTab: (VistaarLiveTab) -> Unit,
    onToggleHideUnavailable: () -> Unit,
    onRefreshClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    val pillTabs = remember {
        listOf(
            VistaarLiveTab.JIOTV,
            VistaarLiveTab.IPTV,
            VistaarLiveTab.HD,
            VistaarLiveTab.ALL,
            VistaarLiveTab.FAVORITES
        )
    }

    if (isWideScreen) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Top-Left Brand Mark
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onNavigateHome)
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("vistaar_brand_home_button")
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = PureWhite,
                    modifier = Modifier.size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "S",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp
                            ),
                            color = VistaarCanvasBlack
                        )
                    }
                }
                Text(
                    text = "StreamFlix",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.2.sp
                    ),
                    color = PureWhite
                )
            }

            // Center Floating Pill Bar (Search | Home | Jio TV | Free TV | HD | Guide | Favourites)
            Surface(
                shape = CircleShape,
                color = VistaarPillContainer,
                border = BorderStroke(1.dp, VistaarPillBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    // Search icon inside pill
                    Surface(
                        onClick = onToggleSearch,
                        shape = CircleShape,
                        color = if (searchExpanded) VistaarSelectedSurface else Color.Transparent,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("vistaar_search_toggle_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Search channels",
                                tint = if (searchExpanded) PureWhite else VistaarTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Home pill link
                    VistaarTopPillItem(
                        label = "Home",
                        selected = false,
                        onClick = onNavigateHome,
                        testTag = "vistaar_pill_home"
                    )

                    pillTabs.forEach { tab ->
                        VistaarTopPillItem(
                            label = tab.label,
                            selected = activeTab == tab,
                            onClick = { onSelectTab(tab) },
                            testTag = "vistaar_live_tab_${tab.name.lowercase()}"
                        )
                    }
                }
            }

            // Right Vistaar Checking X/N Status + Ticking Clock + Circular Refresh + Circular Settings
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val statusLabel = when {
                    jioAvailability.isGeoBlocked -> "India IP needed"
                    jioAvailability.isChecking && jioAvailability.totalCount > 0 ->
                        "Checking ${jioAvailability.checkedCount}/${jioAvailability.totalCount}"
                    jioAvailability.unavailableCount > 0 && jioAvailability.hideUnavailable ->
                        "$visibleCount live"
                    jioAvailability.unavailableCount > 0 ->
                        "$visibleCount/$totalCount (all)"
                    else -> "$visibleCount/$totalCount"
                }
                val statusColor = when {
                    jioAvailability.isGeoBlocked -> Color(0xFFFFB74D)
                    jioAvailability.isChecking -> VistaarTextSecondary
                    else -> VistaarTextMuted
                }
                Surface(
                    onClick = onToggleHideUnavailable,
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Transparent,
                    modifier = Modifier.testTag("vistaar_availability_status_button")
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = clockText,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.5.sp
                    ),
                    color = PureWhite
                )
                Surface(
                    onClick = onRefreshClick,
                    shape = CircleShape,
                    color = VistaarPillContainer,
                    border = BorderStroke(1.dp, VistaarPillBorder),
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("vistaar_jiotv_account_pill")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = if (jioLoggedIn) "Sync JioTV channels" else "Login to JioTV",
                            tint = if (jioLoggedIn) VistaarTextSecondary else VistaarJioCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Surface(
                    onClick = onSettingsClick,
                    shape = CircleShape,
                    color = VistaarPillContainer,
                    border = BorderStroke(1.dp, VistaarPillBorder),
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("vistaar_manage_groups_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Settings",
                            tint = VistaarTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    } else {
        // Compact Mobile Header: Scrollable Floating Pill Bar + Compact Clock/Refresh Row
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = VistaarPillContainer,
                    border = BorderStroke(1.dp, VistaarPillBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 5.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            Surface(
                                onClick = onToggleSearch,
                                shape = CircleShape,
                                color = if (searchExpanded) VistaarSelectedSurface else Color.Transparent,
                                modifier = Modifier
                                    .size(34.dp)
                                    .testTag("vistaar_search_toggle_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Search,
                                        contentDescription = "Search channels",
                                        tint = if (searchExpanded) PureWhite else VistaarTextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        items(pillTabs) { tab ->
                            VistaarTopPillItem(
                                label = tab.label,
                                selected = activeTab == tab,
                                onClick = { onSelectTab(tab) },
                                testTag = "vistaar_live_tab_${tab.name.lowercase()}"
                            )
                        }
                    }
                }

                Surface(
                    onClick = onRefreshClick,
                    shape = CircleShape,
                    color = VistaarPillContainer,
                    border = BorderStroke(1.dp, VistaarPillBorder),
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("vistaar_jiotv_account_pill")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Sync JioTV",
                            tint = if (jioLoggedIn) VistaarTextSecondary else VistaarJioCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Compact mobile availability strip matching Vistaar's Checking X/N status
            if (jioLoggedIn && (jioAvailability.isChecking || jioAvailability.unavailableCount > 0 || jioAvailability.isGeoBlocked)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val mobileStatus = when {
                        jioAvailability.isGeoBlocked -> "JioTV requires an Indian network/IP"
                        jioAvailability.isChecking && jioAvailability.totalCount > 0 ->
                            "Checking ${jioAvailability.checkedCount}/${jioAvailability.totalCount} · ${jioAvailability.playableCount} live"
                        else ->
                            "${jioAvailability.playableCount} verified live · ${jioAvailability.unavailableCount} offline"
                    }
                    Text(
                        text = mobileStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (jioAvailability.isGeoBlocked) Color(0xFFFFB74D) else VistaarTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (jioAvailability.unavailableCount > 0) {
                        Surface(
                            onClick = onToggleHideUnavailable,
                            shape = RoundedCornerShape(6.dp),
                            color = VistaarSubtleSurface,
                            modifier = Modifier.testTag("vistaar_availability_status_button")
                        ) {
                            Text(
                                text = if (jioAvailability.hideUnavailable) "Show All" else "Live Only",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = VistaarTextSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VistaarTopPillItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        targetValue = when {
            selected -> VistaarSelectedSurface
            focused -> VistaarSubtleSurface
            else -> Color.Transparent
        },
        label = "pill_item_bg"
    )
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = bg,
        border = if (focused) BorderStroke(1.5.dp, PureWhite) else null,
        modifier = Modifier
            .onFocusChanged { focused = it.isFocused }
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 13.sp
            ),
            color = if (selected || focused) PureWhite else VistaarTextSecondary,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun VistaarCategorySidebarPane(
    filterMode: SidebarFilterMode,
    genres: List<String>,
    genreCounts: Map<String, Int>,
    languages: List<String>,
    languageCounts: Map<String, Int>,
    totalCount: Int,
    selectedGenre: String?,
    selectedLanguage: String?,
    jioLoggedIn: Boolean,
    jioMaskedNumber: String,
    onSelectFilterMode: (SidebarFilterMode) -> Unit,
    onSelectGenre: (String?) -> Unit,
    onSelectLanguage: (String?) -> Unit,
    onOpenJioTvLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Side-by-side Genre / Language toggle matching screenshot
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VistaarSidebarModeButton(
                label = "Genre",
                selected = filterMode == SidebarFilterMode.GENRE,
                onClick = { onSelectFilterMode(SidebarFilterMode.GENRE) },
                testTag = "vistaar_mode_genre",
                modifier = Modifier.weight(1f)
            )
            VistaarSidebarModeButton(
                label = "Language",
                selected = filterMode == SidebarFilterMode.LANGUAGE,
                onClick = { onSelectFilterMode(SidebarFilterMode.LANGUAGE) },
                testTag = "vistaar_mode_language",
                modifier = Modifier.weight(1f)
            )
        }

        // Category or Language vertical list with right-aligned counts
        LazyColumn(
            contentPadding = PaddingValues(vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.weight(1f)
        ) {
            if (filterMode == SidebarFilterMode.GENRE) {
                item(key = "genre_all") {
                    VistaarSidebarCategoryRow(
                        label = "All channels",
                        count = totalCount,
                        selected = selectedGenre == null,
                        onClick = { onSelectGenre(null) }
                    )
                }
                items(genres, key = { "genre_$it" }) { genre ->
                    VistaarSidebarCategoryRow(
                        label = genre,
                        count = genreCounts[genre] ?: 0,
                        selected = selectedGenre == genre,
                        onClick = { onSelectGenre(genre) }
                    )
                }
            } else {
                item(key = "lang_all") {
                    VistaarSidebarCategoryRow(
                        label = "All languages",
                        count = totalCount,
                        selected = selectedLanguage == null,
                        onClick = { onSelectLanguage(null) }
                    )
                }
                items(languages, key = { "lang_$it" }) { lang ->
                    VistaarSidebarCategoryRow(
                        label = lang,
                        count = languageCounts[lang] ?: 0,
                        selected = selectedLanguage == lang,
                        onClick = { onSelectLanguage(lang) }
                    )
                }
            }
        }

        // Subtle JioTV account footer pill
        Surface(
            onClick = onOpenJioTvLogin,
            shape = RoundedCornerShape(10.dp),
            color = VistaarSubtleSurface,
            border = BorderStroke(
                1.dp,
                if (jioLoggedIn) MatchGreen.copy(alpha = 0.35f) else VistaarJioCyan.copy(alpha = 0.45f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("vistaar_sidebar_jio_footer")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (jioLoggedIn) MatchGreen else VistaarJioCyan)
                )
                Text(
                    text = if (jioLoggedIn) jioMaskedNumber.ifBlank { "JioTV Connected" } else "Sign in with Jio",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun VistaarSidebarModeButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        targetValue = if (selected) VistaarSelectedSurface else VistaarSubtleSurface,
        label = "mode_btn_bg"
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = if (focused) BorderStroke(1.5.dp, PureWhite) else null,
        modifier = modifier
            .height(40.dp)
            .onFocusChanged { focused = it.isFocused }
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    fontSize = 13.sp
                ),
                color = if (selected || focused) PureWhite else VistaarTextSecondary
            )
        }
    }
}

@Composable
private fun VistaarSidebarCategoryRow(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        targetValue = when {
            selected -> VistaarSelectedSurface
            focused -> VistaarSubtleSurface
            else -> Color.Transparent
        },
        label = "cat_row_bg"
    )
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = if (focused) BorderStroke(1.5.dp, PureWhite) else null,
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selected || focused) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 14.sp
                ),
                color = if (selected || focused) PureWhite else VistaarTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                color = if (selected) VistaarTextSecondary else VistaarTextMuted
            )
        }
    }
}

@Composable
private fun VistaarCompactFilterHeader(
    filterMode: SidebarFilterMode,
    genres: List<String>,
    genreCounts: Map<String, Int>,
    languages: List<String>,
    languageCounts: Map<String, Int>,
    totalCount: Int,
    selectedGenre: String?,
    selectedLanguage: String?,
    onSelectFilterMode: (SidebarFilterMode) -> Unit,
    onSelectGenre: (String?) -> Unit,
    onSelectLanguage: (String?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            VistaarSidebarModeButton(
                label = "Genre",
                selected = filterMode == SidebarFilterMode.GENRE,
                onClick = { onSelectFilterMode(SidebarFilterMode.GENRE) },
                testTag = "vistaar_mode_genre",
                modifier = Modifier.weight(1f)
            )
            VistaarSidebarModeButton(
                label = "Language",
                selected = filterMode == SidebarFilterMode.LANGUAGE,
                onClick = { onSelectFilterMode(SidebarFilterMode.LANGUAGE) },
                testTag = "vistaar_mode_language",
                modifier = Modifier.weight(1f)
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (filterMode == SidebarFilterMode.GENRE) {
                item(key = "m_genre_all") {
                    VistaarCompactFilterPill(
                        label = "All channels",
                        count = totalCount,
                        selected = selectedGenre == null,
                        onClick = { onSelectGenre(null) }
                    )
                }
                items(genres, key = { "m_genre_$it" }) { genre ->
                    VistaarCompactFilterPill(
                        label = genre,
                        count = genreCounts[genre] ?: 0,
                        selected = selectedGenre == genre,
                        onClick = { onSelectGenre(if (selectedGenre == genre) null else genre) }
                    )
                }
            } else {
                item(key = "m_lang_all") {
                    VistaarCompactFilterPill(
                        label = "All languages",
                        count = totalCount,
                        selected = selectedLanguage == null,
                        onClick = { onSelectLanguage(null) }
                    )
                }
                items(languages, key = { "m_lang_$it" }) { lang ->
                    VistaarCompactFilterPill(
                        label = lang,
                        count = languageCounts[lang] ?: 0,
                        selected = selectedLanguage == lang,
                        onClick = { onSelectLanguage(if (selectedLanguage == lang) null else lang) }
                    )
                }
            }
        }
    }
}

@Composable
private fun VistaarCompactFilterPill(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) VistaarSelectedSurface else VistaarSubtleSurface,
        border = if (selected) BorderStroke(1.dp, PureWhite.copy(alpha = 0.25f)) else null
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (selected) PureWhite else VistaarTextSecondary
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = VistaarTextMuted
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VistaarNumberedChannelRow(
    indexNumber: Int,
    channel: MediaItemEntity,
    nowMs: Long,
    isSelected: Boolean,
    isLocked: Boolean,
    isFavorite: Boolean,
    isVerifiedLive: Boolean = false,
    isMarkedOffline: Boolean = false,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val slot = remember(channel.id, nowMs / 30_000L) {
        computeLiveProgramSlot(channel, nowMs)
    }
    val rowBg by animateColorAsState(
        targetValue = when {
            focused -> VistaarSelectedSurface
            isSelected -> VistaarSubtleSurface
            else -> Color.Transparent
        },
        label = "channel_row_bg"
    )

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = rowBg,
        border = if (focused) BorderStroke(1.5.dp, PureWhite.copy(alpha = 0.85f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged {
                val nowFocused = it.isFocused || it.hasFocus
                focused = nowFocused
                if (nowFocused) onFocused()
            }
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("vistaar_channel_row_${channel.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Left tabular channel index number (1, 2, 3...)
            Text(
                text = indexNumber.toString(),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp
                ),
                color = if (isSelected || focused) PureWhite else VistaarTextMuted,
                textAlign = TextAlign.End,
                modifier = Modifier.width(26.dp)
            )

            // Rounded square dark logo container
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = VistaarIconTileBg,
                modifier = Modifier.size(44.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(6.dp)
                ) {
                    var logoFailed by remember(channel.logoUrl) { mutableStateOf(false) }
                    if (channel.logoUrl.isNotBlank() && !logoFailed) {
                        val ctx = androidx.compose.ui.platform.LocalContext.current
                        val logoReq = remember(channel.logoUrl) {
                            ImageRequest.Builder(ctx)
                                .data(channel.logoUrl)
                                .size(96, 96)
                                .precision(Precision.INEXACT)
                                .allowRgb565(true)
                                .crossfade(120)
                                .build()
                        }
                        AsyncImage(
                            model = logoReq,
                            contentDescription = channel.title,
                            contentScale = ContentScale.Fit,
                            onError = { logoFailed = true },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = StreamFlixIcons.LiveTv,
                            contentDescription = null,
                            tint = VistaarTextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Center Column: Channel Name + Program Subtitle + Thin Blue Live Progress Bar
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = channel.title,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.5.sp
                        ),
                        color = PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isLocked) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Locked",
                            tint = VistaarTextMuted,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    if (isFavorite) {
                        Text(
                            text = "★",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFFD166)
                        )
                    }
                }

                Text(
                    text = slot.programTitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = VistaarTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                // Thin blue broadcast progress bar matching screenshot
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .height(2.5.dp)
                        .clip(CircleShape)
                        .background(VistaarProgressTrack)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(slot.progress)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(VistaarProgressBlue)
                    )
                }
            }

            // Right crisp red LIVE pill badge (with green verified indicator when confirmed working, or subtle OFFLINE when showing hidden channels)
            Surface(
                shape = RoundedCornerShape(5.dp),
                color = if (isMarkedOffline) VistaarSubtleSurface else VistaarLiveBadgeRed
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    if (isVerifiedLive && !isMarkedOffline) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(MatchGreen)
                        )
                    }
                    Text(
                        text = if (isMarkedOffline) "OFF" else "LIVE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 9.5.sp,
                            letterSpacing = 0.5.sp
                        ),
                        color = if (isMarkedOffline) VistaarTextMuted else PureWhite
                    )
                }
            }
        }
    }
}
