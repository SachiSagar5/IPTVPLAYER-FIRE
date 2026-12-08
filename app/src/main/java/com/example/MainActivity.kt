package com.example

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.UserProfile
import com.example.ui.components.ExternalPlayerChooserDialog
import com.example.ui.components.NetflixSmoothMotion
import com.example.ui.components.ParentalPinDialog
import com.example.ui.components.QrPhoneSyncDialog
import com.example.ui.components.StreamFlixIcons
import com.example.ui.components.StreamFlixWordmark
import com.example.ui.components.isConfirmKey
import com.example.ui.screens.BrowseScreen
import com.example.ui.screens.MediaDetailScreen
import com.example.ui.screens.MyListScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.ProfileAvatarArtwork
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SeriesDetailScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.screens.WhoIsWatchingScreen
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.HighCardSurface
import com.example.ui.theme.MutedText
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText
import com.example.ui.theme.StreamFlixTheme
import com.example.ui.theme.SubtleBorder
import com.example.ui.viewmodel.AppDestination
import com.example.ui.viewmodel.StreamFlixViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            StreamFlixTheme {
                StreamFlixApp()
            }
        }
    }
}

private data class NavItemSpec(
    val destination: AppDestination,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val tvRailDestinations = listOf(
    NavItemSpec(AppDestination.SEARCH, "Search", Icons.Filled.Search, Icons.Outlined.Search),
    NavItemSpec(AppDestination.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    NavItemSpec(AppDestination.LIVE_TV, "Live TV", StreamFlixIcons.LiveTv, StreamFlixIcons.LiveTv),
    NavItemSpec(AppDestination.MOVIES, "Movies", StreamFlixIcons.Movie, StreamFlixIcons.Movie),
    NavItemSpec(AppDestination.SERIES, "Series", StreamFlixIcons.Tv, StreamFlixIcons.Tv),
    NavItemSpec(AppDestination.MY_LIST, "My List", StreamFlixIcons.Bookmark, StreamFlixIcons.BookmarkBorder),
    NavItemSpec(AppDestination.PLAYLISTS, "M3U & Stalker", StreamFlixIcons.Dns, StreamFlixIcons.Dns),
    NavItemSpec(AppDestination.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
)

private val mobileBottomDestinations = listOf(
    NavItemSpec(AppDestination.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    NavItemSpec(AppDestination.LIVE_TV, "Live TV", StreamFlixIcons.LiveTv, StreamFlixIcons.LiveTv),
    NavItemSpec(AppDestination.MOVIES, "Movies", StreamFlixIcons.Movie, StreamFlixIcons.Movie),
    NavItemSpec(AppDestination.SERIES, "Series", StreamFlixIcons.Tv, StreamFlixIcons.Tv),
    NavItemSpec(AppDestination.MY_LIST, "My List", StreamFlixIcons.Bookmark, StreamFlixIcons.BookmarkBorder)
)

@Composable
fun StreamFlixApp(viewModel: StreamFlixViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    // Hierarchical Back Button Support on non-Home screens or when returning from Profile Switcher
    BackHandler(
        enabled = (uiState.showProfilePicker && uiState.hasCompletedInitialProfilePick) ||
            (uiState.currentDestination != AppDestination.HOME &&
                !uiState.showProfilePicker &&
                uiState.activePlayerItem == null &&
                uiState.selectedDetailItem == null &&
                uiState.selectedSeriesDetail == null)
    ) {
        viewModel.handleGlobalBack()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .onPreviewKeyEvent { keyEvent ->
                // Global Fire TV / Android TV Hardware Remote Shortcuts (when not inside fullscreen player or profile picker)
                if (uiState.activePlayerItem == null &&
                    !uiState.showProfilePicker &&
                    keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN
                ) {
                    when (keyEvent.nativeKeyEvent.keyCode) {
                        KeyEvent.KEYCODE_SEARCH -> {
                            viewModel.navigateTo(AppDestination.SEARCH)
                            true
                        }

                        KeyEvent.KEYCODE_GUIDE,
                        KeyEvent.KEYCODE_TV -> {
                            viewModel.navigateTo(AppDestination.LIVE_TV)
                            true
                        }

                        KeyEvent.KEYCODE_BOOKMARK -> {
                            viewModel.navigateTo(AppDestination.MY_LIST)
                            true
                        }

                        KeyEvent.KEYCODE_MENU,
                        KeyEvent.KEYCODE_SETTINGS -> {
                            viewModel.navigateTo(AppDestination.SETTINGS)
                            true
                        }

                        else -> false
                    }
                } else {
                    false
                }
            }
    ) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val isWideScreen = screenWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianBlack,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = ElevatedCardSurface,
                        contentColor = PureWhite,
                        actionColor = NetflixCrimson,
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            },
            bottomBar = {
                if (!isWideScreen &&
                    uiState.activePlayerItem == null &&
                    uiState.selectedDetailItem == null &&
                    uiState.selectedSeriesDetail == null
                ) {
                    NavigationBar(
                        containerColor = ObsidianBlack.copy(alpha = 0.96f),
                        contentColor = PureWhite,
                        windowInsets = WindowInsets.navigationBars,
                        tonalElevation = 0.dp
                    ) {
                        mobileBottomDestinations.forEach { nav ->
                            val selected = uiState.currentDestination == nav.destination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.navigateTo(nav.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) nav.selectedIcon else nav.unselectedIcon,
                                        contentDescription = nav.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = nav.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = PureWhite,
                                    selectedTextColor = PureWhite,
                                    indicatorColor = NetflixCrimson.copy(alpha = 0.22f),
                                    unselectedIconColor = MutedText,
                                    unselectedTextColor = MutedText
                                ),
                                modifier = Modifier.testTag("nav_${nav.destination.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
                // Smoothly Expanding, Screen-Adaptive Netflix Fire TV Left Navigation Rail
                if (isWideScreen) {
                    NetflixExpandingTvRail(
                        currentDestination = uiState.currentDestination,
                        activeProfile = uiState.settings.activeProfile,
                        availableWidth = screenWidth,
                        availableHeight = screenHeight,
                        onOpenProfiles = viewModel::openProfilePicker,
                        onSelectDestination = viewModel::navigateTo
                    )
                }

                // Primary Content Column with silky Netflix screen transitions
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (!isWideScreen) {
                        NetflixTopBar(
                            currentDestination = uiState.currentDestination,
                            activeProfile = uiState.settings.activeProfile,
                            onLogoClick = { viewModel.navigateTo(AppDestination.HOME) },
                            onProfileClick = viewModel::openProfilePicker,
                            onSearchClick = { viewModel.navigateTo(AppDestination.SEARCH) },
                            onPlaylistsClick = { viewModel.navigateTo(AppDestination.PLAYLISTS) },
                            onSettingsClick = { viewModel.navigateTo(AppDestination.SETTINGS) }
                        )
                    } else {
                        Spacer(modifier = Modifier.statusBarsPadding())
                    }

                    AnimatedContent(
                        targetState = uiState.currentDestination,
                        transitionSpec = { NetflixSmoothMotion.screenTransitionSpec() },
                        label = "destination_transition",
                        modifier = Modifier.fillMaxSize()
                    ) { destination ->
                        when (destination) {
                            AppDestination.HOME,
                            AppDestination.LIVE_TV,
                            AppDestination.MOVIES,
                            AppDestination.SERIES -> {
                                BrowseScreen(
                                    uiState = uiState.copy(currentDestination = destination),
                                    isWideScreen = isWideScreen,
                                    isItemLocked = { item -> viewModel.isItemLocked(item, uiState) },
                                    isSeriesLocked = { series -> viewModel.isSeriesLocked(series, uiState) },
                                    onCardFocused = viewModel::onCardFocusedForSpotlight,
                                    onSelectCategory = viewModel::selectCategoryFilter,
                                    onMediaClick = viewModel::onMediaCardClicked,
                                    onInfoClick = viewModel::openMediaInfo,
                                    onSeriesClick = viewModel::onSeriesClicked,
                                    onPlayClick = { viewModel.requestPlay(it, forceExternal = false) },
                                    onExternalPlayClick = { viewModel.requestPlay(it, forceExternal = true) },
                                    onToggleWatchlist = viewModel::toggleWatchlist,
                                    onOpenPlaylists = { viewModel.navigateTo(AppDestination.PLAYLISTS) },
                                    onToggleUnlockSession = viewModel::requestUnlockOrRelockSession,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            AppDestination.MY_LIST -> {
                                MyListScreen(
                                    uiState = uiState,
                                    isItemLocked = { item -> viewModel.isItemLocked(item, uiState) },
                                    onMediaClick = viewModel::onMediaCardClicked,
                                    onToggleWatchlist = viewModel::toggleWatchlist,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            AppDestination.SEARCH -> {
                                SearchScreen(
                                    uiState = uiState,
                                    isItemLocked = { item -> viewModel.isItemLocked(item, uiState) },
                                    onQueryChange = viewModel::updateSearchQuery,
                                    onTypeFilterChange = viewModel::selectSearchTypeFilter,
                                    onMediaClick = viewModel::onMediaCardClicked,
                                    onPlayClick = { viewModel.requestPlay(it, forceExternal = false) },
                                    onExternalPlayClick = { viewModel.requestPlay(it, forceExternal = true) },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            AppDestination.PLAYLISTS -> {
                                PlaylistsScreen(
                                    uiState = uiState,
                                    onImportUrl = viewModel::importM3uUrl,
                                    onImportStalkerPortal = viewModel::importStalkerPortal,
                                    onImportRawText = viewModel::importM3uRawText,
                                    onImportFileUri = viewModel::importM3uFile,
                                    onLoadStarterCatalog = viewModel::loadStarterCatalog,
                                    onRefreshPlaylist = viewModel::refreshPlaylist,
                                    onTogglePlaylistActive = viewModel::setPlaylistActive,
                                    onDeletePlaylist = viewModel::deletePlaylist,
                                    onOpenQrPhoneSync = viewModel::startQrPhoneSync,
                                    onConsumeSyncedPhoneDraft = viewModel::consumeSyncedPhoneCredentialsDraft,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            AppDestination.SETTINGS -> {
                                SettingsScreen(
                                    uiState = uiState,
                                    onSetProfileName = viewModel::setProfileName,
                                    onToggleParental = viewModel::requestToggleParental,
                                    onSetOrChangePin = viewModel::startSetPinFlow,
                                    onToggleKidsMode = viewModel::requestToggleKidsMode,
                                    onToggleSessionUnlock = viewModel::requestUnlockOrRelockSession,
                                    onSelectPlayerMode = viewModel::setPlayerMode,
                                    onSelectExternalPackage = viewModel::setPreferredExternalPackage,
                                    onExportMacPortalToM3u = viewModel::exportMacPortalToM3u,
                                    onOpenQrPhoneSync = viewModel::startQrPhoneSync,
                                    onOpenPlaylistsScreen = { viewModel.navigateTo(AppDestination.PLAYLISTS) },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }
        }

        // Fullscreen Media Detail Overlay
        AnimatedVisibility(
            visible = uiState.selectedDetailItem != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            uiState.selectedDetailItem?.let { detailItem ->
                val related = remember(detailItem.id, uiState.allItems) {
                    uiState.allItems.filter {
                        it.id != detailItem.id && it.groupTitle == detailItem.groupTitle
                    }
                }
                MediaDetailScreen(
                    item = detailItem,
                    relatedItems = related,
                    isPlayerOpen = uiState.activePlayerItem != null || uiState.isResolvingStream,
                    isItemLocked = { viewModel.isItemLocked(it, uiState) },
                    onPlay = { viewModel.requestPlay(it, forceExternal = false, startFromBeginning = false) },
                    onPlayFromStart = { viewModel.requestPlay(it, forceExternal = false, startFromBeginning = true) },
                    onExternalPlay = { viewModel.openExternalPlayerChooser(it) },
                    onToggleWatchlist = viewModel::toggleWatchlist,
                    onSelectRelated = viewModel::onMediaCardClicked,
                    onBack = viewModel::closeDetail
                )
            }
        }

        // Fullscreen Series Detail Overlay
        AnimatedVisibility(
            visible = uiState.selectedSeriesDetail != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            uiState.selectedSeriesDetail?.let { series ->
                SeriesDetailScreen(
                    series = series,
                    isLoadingEpisodes = uiState.isLoadingSeriesEpisodes,
                    isPlayerOpen = uiState.activePlayerItem != null || uiState.isResolvingStream,
                    onPlayEpisode = { viewModel.requestPlay(it, forceExternal = false, startFromBeginning = false) },
                    onPlayEpisodeFromStart = { viewModel.requestPlay(it, forceExternal = false, startFromBeginning = true) },
                    onExternalPlayEpisode = { viewModel.openExternalPlayerChooser(it) },
                    onToggleWatchlist = viewModel::toggleSeriesWatchlist,
                    onBack = viewModel::closeDetail
                )
            }
        }

        // Fullscreen Built-In Media3 ExoPlayer Overlay
        uiState.activePlayerItem?.let { playerItem ->
            VideoPlayerScreen(
                item = playerItem,
                onSaveProgress = viewModel::savePlaybackProgress,
                onOpenExternal = { item -> viewModel.openExternalPlayerChooser(item) },
                onRefreshStreamLink = viewModel::refreshActiveStreamForRetry,
                onZapLiveChannel = viewModel::zapLiveChannel,
                onZapToChannelNumber = viewModel::zapToChannelNumber,
                onSwitchEpisode = viewModel::switchSeriesEpisode,
                onClose = viewModel::closePlayer
            )
        }

        // Stalker Portal Stream Token Resolution Overlay
        AnimatedVisibility(
            visible = uiState.isResolvingStream,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBlack.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CharcoalSurface,
                    border = BorderStroke(1.dp, NetflixCrimson)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(
                            color = NetflixCrimson,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(26.dp)
                        )
                        Text(
                            text = "Authorizing Stalker Portal Stream…",
                            style = MaterialTheme.typography.titleSmall,
                            color = PureWhite
                        )
                    }
                }
            }
        }

        // External Player Chooser Dialog
        uiState.externalChooserItem?.let { chooserItem ->
            ExternalPlayerChooserDialog(
                itemTitle = chooserItem.title,
                players = uiState.availableExternalPlayers,
                onPlayBuiltIn = { viewModel.playInBuiltInPlayer(chooserItem) },
                onSelectExternal = { playerInfo ->
                    viewModel.launchExternalPlayer(chooserItem, playerInfo.packageName)
                },
                onDismiss = viewModel::dismissExternalChooser
            )
        }

        // Netflix "Who's Watching?" Initial Launch & Profile Switcher Screen
        AnimatedVisibility(
            visible = uiState.showProfilePicker,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            WhoIsWatchingScreen(
                profiles = uiState.settings.profiles,
                activeProfileId = uiState.settings.activeProfileId,
                hasParentalPin = uiState.settings.hasPinConfigured,
                onSelectProfile = viewModel::selectProfile,
                onAddProfile = viewModel::addProfile,
                onUpdateProfile = viewModel::updateProfile,
                onDeleteProfile = viewModel::deleteProfile
            )
        }

        // Parental Control 4-Digit PIN Dialog (always above Who's Watching & overlays)
        uiState.pinPrompt?.let { prompt ->
            ParentalPinDialog(
                title = prompt.title,
                subtitle = prompt.subtitle,
                errorMessage = prompt.errorMessage,
                onPinComplete = viewModel::submitPin,
                onDismiss = viewModel::dismissPinPrompt
            )
        }

        // QR Code Phone Companion Sync Dialog for entering MAC credentials from a phone
        if (uiState.qrSyncSession.isVisible) {
            QrPhoneSyncDialog(
                sessionState = uiState.qrSyncSession,
                onRestartSession = viewModel::startQrPhoneSync,
                onDismiss = viewModel::stopQrPhoneSync
            )
        }
    }
}

/**
 * Screen-adaptive Netflix Fire TV Left Navigation Rail:
 * Automatically adjusts rail widths, menu item row height, icon size, and spacing based on
 * the current screen width & height so items are slightly larger, crisp, and fit cleanly on
 * 720p/1080p/4K TVs and tablets alike.
 */
@Composable
private fun NetflixExpandingTvRail(
    currentDestination: AppDestination,
    activeProfile: UserProfile,
    availableWidth: androidx.compose.ui.unit.Dp,
    availableHeight: androidx.compose.ui.unit.Dp,
    onOpenProfiles: () -> Unit,
    onSelectDestination: (AppDestination) -> Unit
) {
    var railHasFocus by remember { mutableStateOf(false) }

    // Dynamically scale dimensions to the current viewport
    val totalNavRows = tvRailDestinations.size + 1 // +1 for Profile Switcher row
    val collapsedWidth = (availableWidth * 0.068f).coerceIn(60.dp, 72.dp)
    val expandedWidth = (availableWidth * 0.21f).coerceIn(188.dp, 226.dp)
    val verticalChromeAllowance = 72.dp
    val usableHeight = (availableHeight - verticalChromeAllowance).coerceAtLeast(320.dp)
    val itemSpacing = (usableHeight * 0.008f).coerceIn(3.dp, 6.dp)
    val rowHeight = ((usableHeight / totalNavRows.toFloat()) - itemSpacing).coerceIn(38.dp, 46.dp)
    val iconSize = (rowHeight * 0.48f).coerceIn(19.dp, 22.dp)
    val avatarSize = (rowHeight * 0.58f).coerceIn(22.dp, 27.dp)
    val indicatorHeight = (rowHeight * 0.48f).coerceIn(18.dp, 22.dp)
    val labelStyle = if (rowHeight >= 42.dp) {
        MaterialTheme.typography.titleSmall
    } else {
        MaterialTheme.typography.labelLarge
    }

    val railWidth by animateDpAsState(
        targetValue = if (railHasFocus) expandedWidth else collapsedWidth,
        animationSpec = NetflixSmoothMotion.railExpandSpring(),
        label = "tv_rail_width"
    )

    Column(
        modifier = Modifier
            .width(railWidth)
            .fillMaxHeight()
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF060609), Color(0xFF0A0A0F))
                )
            )
            .onFocusChanged { railHasFocus = it.hasFocus }
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 10.dp, horizontal = 7.dp),
        verticalArrangement = Arrangement.spacedBy(itemSpacing)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            contentAlignment = if (railHasFocus) Alignment.CenterStart else Alignment.Center
        ) {
            StreamFlixWordmark(compact = !railHasFocus, mini = rowHeight < 42.dp)
        }

        // Active Profile Switcher Row (opens "Who's watching?")
        var profileFocused by remember { mutableStateOf(false) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(rowHeight)
                .clip(RoundedCornerShape(8.dp))
                .background(if (profileFocused) HighCardSurface else Color.Transparent)
                .onFocusChanged { profileFocused = it.isFocused }
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_UP &&
                        keyEvent.nativeKeyEvent.isConfirmKey()
                    ) {
                        onOpenProfiles()
                        true
                    } else {
                        false
                    }
                }
                .clickable { onOpenProfiles() }
                .focusable()
                .padding(horizontal = 8.dp)
                .testTag("rail_switch_profile"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (railHasFocus) Arrangement.Start else Arrangement.Center
        ) {
            ProfileAvatarArtwork(
                avatarIndex = activeProfile.avatarIndex,
                isKids = activeProfile.isKids,
                showKidsBadge = false,
                modifier = Modifier
                    .size(avatarSize)
                    .clip(CircleShape)
            )
            if (railHasFocus) {
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = activeProfile.name,
                    style = labelStyle,
                    color = PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        tvRailDestinations.forEach { nav ->
            val selected = currentDestination == nav.destination
            var itemFocused by remember { mutableStateOf(false) }
            val itemScale by animateFloatAsState(
                targetValue = if (itemFocused) 1.03f else 1f,
                animationSpec = NetflixSmoothMotion.bounceSpring(),
                label = "rail_item_scale"
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(rowHeight)
                    .graphicsLayer {
                        scaleX = itemScale
                        scaleY = itemScale
                    }
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        when {
                            itemFocused -> HighCardSurface
                            selected -> NetflixCrimson.copy(alpha = 0.18f)
                            else -> Color.Transparent
                        }
                    )
                    .onFocusChanged { itemFocused = it.isFocused }
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_UP &&
                            keyEvent.nativeKeyEvent.isConfirmKey()
                        ) {
                            onSelectDestination(nav.destination)
                            true
                        } else {
                            false
                        }
                    }
                    .clickable { onSelectDestination(nav.destination) }
                    .focusable()
                    .padding(horizontal = 8.dp)
                    .testTag("rail_${nav.destination.name.lowercase()}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (railHasFocus) Arrangement.Start else Arrangement.Center
            ) {
                // Animated Crimson Left Active Indicator Pill
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(if (selected || itemFocused) indicatorHeight else 0.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (itemFocused) PureWhite else NetflixCrimson)
                )
                if (railHasFocus) {
                    Spacer(modifier = Modifier.width(9.dp))
                } else {
                    Spacer(modifier = Modifier.width(5.dp))
                }

                Icon(
                    imageVector = if (selected || itemFocused) nav.selectedIcon else nav.unselectedIcon,
                    contentDescription = nav.label,
                    tint = if (selected || itemFocused) PureWhite else SilverText,
                    modifier = Modifier.size(iconSize)
                )

                if (railHasFocus) {
                    Spacer(modifier = Modifier.width(11.dp))
                    Text(
                        text = nav.label,
                        style = labelStyle,
                        color = if (selected || itemFocused) PureWhite else SilverText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun NetflixTopBar(
    currentDestination: AppDestination,
    activeProfile: UserProfile,
    onLogoClick: () -> Unit,
    onProfileClick: () -> Unit,
    onSearchClick: () -> Unit,
    onPlaylistsClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(ObsidianBlack, ObsidianBlack.copy(alpha = 0.85f))
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Surface(
            onClick = onLogoClick,
            color = Color.Transparent
        ) {
            StreamFlixWordmark(compact = false)
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                onClick = onPlaylistsClick,
                shape = RoundedCornerShape(8.dp),
                color = if (currentDestination == AppDestination.PLAYLISTS) NetflixCrimson else HighCardSurface,
                border = BorderStroke(
                    1.dp,
                    if (currentDestination == AppDestination.PLAYLISTS) NetflixCrimson else SubtleBorder
                ),
                modifier = Modifier
                    .height(38.dp)
                    .testTag("topbar_m3u_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = StreamFlixIcons.AddLink,
                        contentDescription = "M3U and Stalker Portals",
                        tint = PureWhite,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Sources",
                        style = MaterialTheme.typography.labelMedium,
                        color = PureWhite
                    )
                }
            }

            IconButton(
                onClick = onSearchClick,
                modifier = Modifier.testTag("topbar_search_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "Search",
                    tint = if (currentDestination == AppDestination.SEARCH) NetflixCrimson else PureWhite
                )
            }

            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier.testTag("topbar_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = "Settings and Parental Controls",
                    tint = if (currentDestination == AppDestination.SETTINGS) NetflixCrimson else PureWhite
                )
            }

            IconButton(
                onClick = onProfileClick,
                modifier = Modifier.testTag("topbar_profile_switcher")
            ) {
                Surface(
                    shape = CircleShape,
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.size(30.dp)
                ) {
                    ProfileAvatarArtwork(
                        avatarIndex = activeProfile.avatarIndex,
                        isKids = activeProfile.isKids,
                        showKidsBadge = false,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}
