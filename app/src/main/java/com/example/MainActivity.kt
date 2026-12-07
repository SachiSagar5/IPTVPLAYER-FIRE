package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.ExternalPlayerChooserDialog
import com.example.ui.components.ParentalPinDialog
import com.example.ui.components.StreamFlixWordmark
import com.example.ui.screens.BrowseScreen
import com.example.ui.screens.MediaDetailScreen
import com.example.ui.screens.MyListScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SeriesDetailScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VideoPlayerScreen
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
    NavItemSpec(AppDestination.LIVE_TV, "Live TV", Icons.Filled.LiveTv, Icons.Outlined.LiveTv),
    NavItemSpec(AppDestination.MOVIES, "Movies", Icons.Filled.Movie, Icons.Outlined.Movie),
    NavItemSpec(AppDestination.SERIES, "Series", Icons.Filled.Tv, Icons.Outlined.Tv),
    NavItemSpec(AppDestination.MY_LIST, "My List", Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder),
    NavItemSpec(AppDestination.PLAYLISTS, "M3U", Icons.Filled.AddLink, Icons.Filled.AddLink),
    NavItemSpec(AppDestination.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
)

private val mobileBottomDestinations = listOf(
    NavItemSpec(AppDestination.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    NavItemSpec(AppDestination.LIVE_TV, "Live TV", Icons.Filled.LiveTv, Icons.Outlined.LiveTv),
    NavItemSpec(AppDestination.MOVIES, "Movies", Icons.Filled.Movie, Icons.Outlined.Movie),
    NavItemSpec(AppDestination.SERIES, "Series", Icons.Filled.Tv, Icons.Outlined.Tv),
    NavItemSpec(AppDestination.MY_LIST, "My List", Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder)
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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        val isWideScreen = maxWidth >= 600.dp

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
                // Fire TV / Android TV / Tablet Left Netflix Navigation Rail
                if (isWideScreen) {
                    NavigationRail(
                        containerColor = Color(0xFF07070A),
                        contentColor = PureWhite,
                        header = {
                            Box(
                                modifier = Modifier
                                    .statusBarsPadding()
                                    .padding(vertical = 14.dp)
                            ) {
                                StreamFlixWordmark(compact = true)
                            }
                        },
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        tvRailDestinations.forEach { nav ->
                            val selected = uiState.currentDestination == nav.destination
                            NavigationRailItem(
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
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = PureWhite,
                                    selectedTextColor = PureWhite,
                                    indicatorColor = NetflixCrimson,
                                    unselectedIconColor = SilverText,
                                    unselectedTextColor = MutedText
                                ),
                                modifier = Modifier.testTag("rail_${nav.destination.name.lowercase()}")
                            )
                        }
                    }
                }

                // Primary Content Column
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    // Compact Top Netflix Bar (Logo + Search + M3U + Settings)
                    if (!isWideScreen) {
                        NetflixTopBar(
                            currentDestination = uiState.currentDestination,
                            onLogoClick = { viewModel.navigateTo(AppDestination.HOME) },
                            onSearchClick = { viewModel.navigateTo(AppDestination.SEARCH) },
                            onPlaylistsClick = { viewModel.navigateTo(AppDestination.PLAYLISTS) },
                            onSettingsClick = { viewModel.navigateTo(AppDestination.SETTINGS) }
                        )
                    } else {
                        Spacer(modifier = Modifier.statusBarsPadding())
                    }

                    // Screen Content Switcher
                    when (uiState.currentDestination) {
                        AppDestination.HOME,
                        AppDestination.LIVE_TV,
                        AppDestination.MOVIES,
                        AppDestination.SERIES -> {
                            BrowseScreen(
                                uiState = uiState,
                                isWideScreen = isWideScreen,
                                isItemLocked = { item -> viewModel.isItemLocked(item, uiState) },
                                isSeriesLocked = { series -> viewModel.isSeriesLocked(series, uiState) },
                                onSelectCategory = viewModel::selectCategoryFilter,
                                onMediaClick = viewModel::onMediaCardClicked,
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
                                onImportRawText = viewModel::importM3uRawText,
                                onImportFileUri = viewModel::importM3uFile,
                                onLoadStarterCatalog = viewModel::loadStarterCatalog,
                                onRefreshPlaylist = viewModel::refreshPlaylist,
                                onTogglePlaylistActive = viewModel::setPlaylistActive,
                                onDeletePlaylist = viewModel::deletePlaylist,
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
                                onToggleGroupLock = viewModel::requestToggleGroupLock,
                                onSelectPlayerMode = viewModel::setPlayerMode,
                                onSelectExternalPackage = viewModel::setPreferredExternalPackage,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }

        // Fullscreen Media Detail Overlay
        uiState.selectedDetailItem?.let { detailItem ->
            val related = remember(detailItem.id, uiState.allItems) {
                uiState.allItems.filter {
                    it.id != detailItem.id && it.groupTitle == detailItem.groupTitle
                }
            }
            MediaDetailScreen(
                item = detailItem,
                relatedItems = related,
                isItemLocked = { viewModel.isItemLocked(it, uiState) },
                onPlay = { viewModel.requestPlay(it, forceExternal = false) },
                onExternalPlay = { viewModel.openExternalPlayerChooser(it) },
                onToggleWatchlist = viewModel::toggleWatchlist,
                onSelectRelated = viewModel::onMediaCardClicked,
                onBack = viewModel::closeDetail
            )
        }

        // Fullscreen Series Detail Overlay (Season & Episode Picker)
        uiState.selectedSeriesDetail?.let { series ->
            SeriesDetailScreen(
                series = series,
                onPlayEpisode = { viewModel.requestPlay(it, forceExternal = false) },
                onExternalPlayEpisode = { viewModel.openExternalPlayerChooser(it) },
                onToggleWatchlist = viewModel::toggleSeriesWatchlist,
                onBack = viewModel::closeDetail
            )
        }

        // Fullscreen Built-In Media3 ExoPlayer Overlay
        uiState.activePlayerItem?.let { playerItem ->
            VideoPlayerScreen(
                item = playerItem,
                onSaveProgress = viewModel::savePlaybackProgress,
                onOpenExternal = { item -> viewModel.openExternalPlayerChooser(item) },
                onClose = viewModel::closePlayer
            )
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

        // Parental Control 4-Digit PIN Dialog
        uiState.pinPrompt?.let { prompt ->
            ParentalPinDialog(
                title = prompt.title,
                subtitle = prompt.subtitle,
                errorMessage = prompt.errorMessage,
                onPinComplete = viewModel::submitPin,
                onDismiss = viewModel::dismissPinPrompt
            )
        }
    }
}

@Composable
private fun NetflixTopBar(
    currentDestination: AppDestination,
    onLogoClick: () -> Unit,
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
                        imageVector = Icons.Filled.AddLink,
                        contentDescription = "M3U Playlists",
                        tint = PureWhite,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "M3U",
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
        }
    }
}
