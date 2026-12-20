package com.example

import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.example.data.model.UserProfile
import com.example.data.update.GitAppUpdater
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.CategoryManagerDialog
import com.example.ui.components.ExternalPlayerChooserDialog
import com.example.ui.components.JioTvLoginDialog
import com.example.ui.components.NetflixSmoothMotion
import com.example.ui.components.ParentalPinDialog
import com.example.ui.components.QrPhoneSyncDialog
import com.example.ui.components.StreamFlixIcons
import com.example.ui.components.StreamFlixWordmark
import com.example.ui.components.isConfirmKey
import com.example.ui.screens.BrowseScreen
import com.example.ui.screens.LiveTvChannelsScreen
import com.example.ui.screens.MediaDetailScreen
import com.example.ui.screens.MyListScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.ProfileAvatarArtwork
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SeriesDetailScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StreamFlixSplashScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.screens.VistaarLiveTab
import com.example.ui.screens.WhoIsWatchingScreen
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import com.example.ui.theme.AmbientIndigo
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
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
    private var isInPipModeState by mutableStateOf(false)
    private var hasActivePlayer: Boolean = false

    private val isPipSupported: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            StreamFlixTheme {
                StreamFlixApp(
                    isInPipMode = isInPipModeState,
                    isPipSupported = isPipSupported,
                    onActivePlayerChanged = { active -> hasActivePlayer = active },
                    onEnterPipMode = { enterPlayerPipMode() }
                )
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState = isInPictureInPictureMode
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (hasActivePlayer && isPipSupported && !isInPipModeState) {
            enterPlayerPipMode()
        }
    }

    private fun enterPlayerPipMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isPipSupported) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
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
fun StreamFlixApp(
    isInPipMode: Boolean = false,
    isPipSupported: Boolean = false,
    onActivePlayerChanged: (Boolean) -> Unit = {},
    onEnterPipMode: () -> Unit = {},
    viewModel: StreamFlixViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showSplash by rememberSaveable { mutableStateOf(true) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val unknownAppsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.onUnknownAppsPermissionResult(context)
    }
    val launchUnknownAppsSettings = remember(context, unknownAppsLauncher) {
        {
            runCatching {
                unknownAppsLauncher.launch(GitAppUpdater.createInstallUnknownAppsIntent(context))
            }
            Unit
        }
    }

    LaunchedEffect(uiState.activePlayerItem != null) {
        onActivePlayerChanged(uiState.activePlayerItem != null)
    }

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
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(CrimsonGlow.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.18f, 0f),
                        radius = size.maxDimension * 0.65f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(AmbientIndigo.copy(alpha = 0.28f), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.14f),
                        radius = size.maxDimension * 0.55f
                    )
                )
            }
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
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = ElevatedCardSurface,
                        contentColor = PureWhite,
                        actionColor = NetflixCrimson,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            bottomBar = {
                if (!isWideScreen &&
                    uiState.activePlayerItem == null &&
                    uiState.selectedDetailItem == null &&
                    uiState.selectedSeriesDetail == null
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color.Transparent,
                                            GlassBorder,
                                            NetflixCrimson.copy(alpha = 0.55f),
                                            GlassBorder,
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        NavigationBar(
                            containerColor = CharcoalSurface.copy(alpha = 0.94f),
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
                                        indicatorColor = NetflixCrimson.copy(alpha = 0.26f),
                                        unselectedIconColor = MutedText,
                                        unselectedTextColor = MutedText
                                    ),
                                    modifier = Modifier.testTag("nav_${nav.destination.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            var requestedLiveTab by remember { mutableStateOf(VistaarLiveTab.ALL) }
            val isDashboardDestination = uiState.currentDestination == AppDestination.HOME ||
                uiState.currentDestination == AppDestination.LIVE_TV ||
                uiState.currentDestination == AppDestination.MOVIES ||
                uiState.currentDestination == AppDestination.SERIES

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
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
                } else if (!isDashboardDestination) {
                    // Docked sleek top nav bar for non-dashboard screens (My List, Search, Sources, Settings)
                    NetflixDashboardTopBar(
                        currentDestination = uiState.currentDestination,
                        activeProfile = uiState.settings.activeProfile,
                        isFloatingOverHero = false,
                        onSelectDestination = viewModel::navigateTo,
                        onOpenProfiles = viewModel::openProfilePicker
                    )
                } else {
                    Spacer(modifier = Modifier.statusBarsPadding())
                }

                AnimatedContent(
                    targetState = uiState.currentDestination,
                    transitionSpec = { NetflixSmoothMotion.screenTransitionSpec() },
                    label = "destination_transition",
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) { destination ->
                    when (destination) {
                        AppDestination.LIVE_TV -> {
                            LiveTvChannelsScreen(
                                uiState = uiState.copy(currentDestination = AppDestination.LIVE_TV),
                                isWideScreen = isWideScreen,
                                isItemLocked = { item -> viewModel.isItemLocked(item, uiState) },
                                onPlayClick = { viewModel.requestPlay(it, forceExternal = false) },
                                onExternalPlayClick = { viewModel.requestPlay(it, forceExternal = true) },
                                onToggleFavoriteChannel = viewModel::toggleFavoriteChannel,
                                onOpenJioTvLogin = viewModel::openJioTvLoginDialog,
                                onSyncJioTv = viewModel::syncJioTvChannels,
                                onOpenCategoryManager = viewModel::openCategoryManager,
                                onOpenPlaylists = { viewModel.navigateTo(AppDestination.PLAYLISTS) },
                                onNavigateHome = { viewModel.navigateTo(AppDestination.HOME) },
                                onOpenSettings = { viewModel.navigateTo(AppDestination.SETTINGS) },
                                onToggleHideUnavailable = viewModel::toggleHideUnavailableJioChannels,
                                onStartAvailabilityCheck = { viewModel.startJioTvAvailabilityCheck(forceRestart = false) },
                                onRecheckAvailability = { viewModel.startJioTvAvailabilityCheck(forceRestart = true) },
                                onResolvePreviewStream = viewModel::resolveChannelForPreview,
                                initialTab = requestedLiveTab,
                                topOverlay = null,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        AppDestination.HOME,
                        AppDestination.MOVIES,
                        AppDestination.SERIES -> {
                            BrowseScreen(
                                uiState = uiState.copy(currentDestination = destination),
                                isWideScreen = isWideScreen,
                                screenHeight = screenHeight,
                                topOverlay = if (isWideScreen) {
                                    { isScrolled ->
                                        NetflixDashboardTopBar(
                                            currentDestination = destination,
                                            activeProfile = uiState.settings.activeProfile,
                                            isFloatingOverHero = true,
                                            isScrolled = isScrolled,
                                            onSelectDestination = viewModel::navigateTo,
                                            onOpenProfiles = viewModel::openProfilePicker
                                        )
                                    }
                                } else {
                                    null
                                },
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
                                onToggleFavoriteChannel = viewModel::toggleFavoriteChannel,
                                onOpenCategoryManager = viewModel::openCategoryManager,
                                onOpenPlaylists = { viewModel.navigateTo(AppDestination.PLAYLISTS) },
                                onToggleUnlockSession = viewModel::requestUnlockOrRelockSession,
                                onOpenJioTvLogin = viewModel::openJioTvLoginDialog,
                                onSyncJioTv = viewModel::syncJioTvChannels,
                                onNavigateToDestination = viewModel::navigateTo,
                                onNavigateToLiveTab = { tab ->
                                    requestedLiveTab = tab
                                    viewModel.navigateTo(AppDestination.LIVE_TV)
                                },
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
                                    onRefreshPlaylist = viewModel::refreshPlaylist,
                                    onTogglePlaylistActive = viewModel::setPlaylistActive,
                                    onDeletePlaylist = viewModel::deletePlaylist,
                                    onOpenQrPhoneSync = viewModel::startQrPhoneSync,
                                    onConsumeSyncedPhoneDraft = viewModel::consumeSyncedPhoneCredentialsDraft,
                                    onOpenJioTvLogin = viewModel::openJioTvLoginDialog,
                                    onSyncJioTv = viewModel::syncJioTvChannels,
                                    onLogoutJioTv = viewModel::logoutJioTv,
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
                                    onSetAutoPlayNextEpisode = viewModel::setAutoPlayNextEpisode,
                                    onSetAutoRefreshIntervalHours = viewModel::setAutoRefreshIntervalHours,
                                    onExportBackup = viewModel::exportBackup,
                                    onRestoreBackup = viewModel::restoreBackup,
                                    onOpenCategoryManager = viewModel::openCategoryManager,
                                    onExportMacPortalToM3u = viewModel::exportMacPortalToM3u,
                                    onOpenQrPhoneSync = viewModel::startQrPhoneSync,
                                    onOpenPlaylistsScreen = { viewModel.navigateTo(AppDestination.PLAYLISTS) },
                                    onSaveUpdateRepo = viewModel::saveUpdateRepo,
                                    onToggleAutoCheckUpdates = viewModel::setAutoCheckUpdates,
                                    onCheckForUpdates = { overrideRepo ->
                                        viewModel.checkForAppUpdate(
                                            silentIfUpToDate = false,
                                            overrideRepoInput = overrideRepo
                                        )
                                    },
                                    onDownloadAndInstallUpdate = { viewModel.downloadAndInstallUpdate(context) },
                                    onInstallReadyUpdate = { viewModel.installDownloadedUpdate(context) },
                                    onRequestInstallPermission = launchUnknownAppsSettings,
                                    onOpenUpdateDialog = viewModel::openUpdateDialog,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                    }
                }
            }
        }

        // Inline Audio/Subtitle preferences selected in Detail modal (applied when ExoPlayer loads tracks)
        var preferredAudioMode by remember { mutableStateOf("auto") }
        var preferredSubtitlesEnabled by remember { mutableStateOf(false) }

        // Fullscreen Media Detail Overlay
        AnimatedVisibility(
            visible = uiState.selectedDetailItem != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            uiState.selectedDetailItem?.let { detailItem ->
                val related = remember(detailItem.id, uiState.allItems) {
                    val sameGroup = uiState.allItems.filter {
                        it.id != detailItem.id && it.groupTitle == detailItem.groupTitle
                    }
                    if (sameGroup.size >= 10) {
                        sameGroup
                    } else {
                        val sameGroupIds = sameGroup.mapTo(HashSet()) { it.id }
                        val sameTypeFallback = uiState.allItems.filter {
                            it.id != detailItem.id &&
                                it.id !in sameGroupIds &&
                                it.contentType == detailItem.contentType
                        }
                        (sameGroup + sameTypeFallback).take(14)
                    }
                }
                MediaDetailScreen(
                    item = detailItem,
                    relatedItems = related,
                    isPlayerOpen = uiState.activePlayerItem != null || uiState.isResolvingStream,
                    isItemLocked = { viewModel.isItemLocked(it, uiState) },
                    preferredAudioMode = preferredAudioMode,
                    preferredSubtitlesEnabled = preferredSubtitlesEnabled,
                    onSelectAudioMode = { preferredAudioMode = it },
                    onToggleSubtitles = { preferredSubtitlesEnabled = it },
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
                val relatedSeries = remember(series.seriesName, uiState.seriesGroups) {
                    val others = uiState.seriesGroups.filter { it.seriesName != series.seriesName }
                    val sameGroup = others.filter { it.groupTitle == series.groupTitle }
                    val rest = others.filter { it.groupTitle != series.groupTitle }
                    (sameGroup + rest).take(12)
                }
                SeriesDetailScreen(
                    series = series,
                    relatedSeries = relatedSeries,
                    isLoadingEpisodes = uiState.isLoadingSeriesEpisodes,
                    isPlayerOpen = uiState.activePlayerItem != null || uiState.isResolvingStream,
                    isSeriesLocked = { viewModel.isSeriesLocked(it, uiState) },
                    preferredAudioMode = preferredAudioMode,
                    preferredSubtitlesEnabled = preferredSubtitlesEnabled,
                    onSelectAudioMode = { preferredAudioMode = it },
                    onToggleSubtitles = { preferredSubtitlesEnabled = it },
                    onPlayEpisode = { viewModel.requestPlay(it, forceExternal = false, startFromBeginning = false) },
                    onPlayEpisodeFromStart = { viewModel.requestPlay(it, forceExternal = false, startFromBeginning = true) },
                    onExternalPlayEpisode = { viewModel.openExternalPlayerChooser(it) },
                    onToggleWatchlist = viewModel::toggleSeriesWatchlist,
                    onSelectRelatedSeries = viewModel::onSeriesClicked,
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
                onRefreshStreamLink = { item, onFailure ->
                    viewModel.refreshActiveStreamForRetry(item, onFailure)
                },
                onZapLiveChannel = viewModel::zapLiveChannel,
                onZapToChannelNumber = viewModel::zapToChannelNumber,
                onSwitchEpisode = viewModel::switchSeriesEpisode,
                onClose = viewModel::closePlayer,
                liveChannels = uiState.liveItems,
                favoriteChannelKeys = uiState.settings.favoriteChannelKeys,
                pinnedCategories = uiState.settings.pinnedCategories,
                hiddenCategories = uiState.settings.hiddenCategories,
                previousLiveChannel = uiState.previousLiveChannel,
                nextEpisode = uiState.nextSeriesEpisode,
                autoPlayNextEpisode = uiState.settings.autoPlayNextEpisode,
                preferredAudioMode = preferredAudioMode,
                preferredSubtitlesEnabled = preferredSubtitlesEnabled,
                isInPipMode = isInPipMode,
                isPipSupported = isPipSupported,
                onSelectLiveChannel = viewModel::selectLiveChannelFromGuide,
                onToggleLastChannel = viewModel::toggleLastLiveChannel,
                onToggleFavoriteChannel = viewModel::toggleFavoriteChannel,
                onEnterPipMode = onEnterPipMode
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
                    shape = RoundedCornerShape(18.dp),
                    color = GlassSurface,
                    border = BorderStroke(1.2.dp, NetflixCrimson.copy(alpha = 0.8f)),
                    shadowElevation = 18.dp
                ) {
                    Row(
                        modifier = Modifier
                            .background(
                                Brush.horizontalGradient(
                                    listOf(NetflixCrimson.copy(alpha = 0.16f), Color.Transparent)
                                )
                            )
                            .padding(horizontal = 24.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(
                            color = NetflixCrimson,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Authorizing Live Stream",
                                style = MaterialTheme.typography.titleSmall,
                                color = PureWhite
                            )
                            Text(
                                text = "Securing fresh playback link…",
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText
                            )
                        }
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

        // Category Groups Manager Dialog (Pin, Reorder, Hide/Show)
        if (uiState.showCategoryManager) {
            CategoryManagerDialog(
                categoryCounts = uiState.categoryCounts,
                hiddenCategories = uiState.settings.hiddenCategories,
                pinnedCategories = uiState.settings.pinnedCategories,
                onToggleHidden = viewModel::toggleCategoryHidden,
                onTogglePinned = viewModel::toggleCategoryPinned,
                onMovePinned = viewModel::movePinnedCategory,
                onShowAll = viewModel::showAllCategories,
                onHideAllExceptPinned = viewModel::hideAllExceptPinnedCategories,
                onResetAll = viewModel::resetCategoryPreferences,
                onDismiss = viewModel::closeCategoryManager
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

        // JioTV OTP Login & Account Management Dialog
        if (uiState.showJioTvLoginDialog) {
            JioTvLoginDialog(
                session = uiState.jioTvSession,
                step = uiState.jioTvLoginStep,
                pendingMobile = uiState.jioTvPendingMobile,
                jioChannelCount = uiState.jioTvLiveChannels.size,
                isBusy = uiState.jioTvBusy,
                errorMessage = uiState.jioTvError,
                onSendOtp = viewModel::sendJioTvOtp,
                onVerifyOtp = viewModel::verifyJioTvOtp,
                onChangeNumber = viewModel::resetJioTvLoginToPhoneEntry,
                onSyncChannels = viewModel::syncJioTvChannels,
                onLogout = viewModel::logoutJioTv,
                onDismiss = viewModel::dismissJioTvLoginDialog
            )
        }

        // Actionable JioTV Stream Resolution Error Dialog
        uiState.jioTvPlaybackError?.let { playbackErr ->
            val isGeoBlockedErr = com.example.data.jiotv.JioTvAvailabilityHelper.isGeoBlockedError(playbackErr.message)
            val hasOtherJioChannels = uiState.jioTvLiveChannels.size > 1
            AlertDialog(
                onDismissRequest = viewModel::dismissJioTvPlaybackError,
                containerColor = GlassSurface,
                titleContentColor = PureWhite,
                textContentColor = SilverText,
                title = {
                    Text(
                        text = if (isGeoBlockedErr) {
                            "India Network Required"
                        } else {
                            "Unable to Play ${playbackErr.item.title}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = if (isGeoBlockedErr) {
                                "JioTV's CDN blocked ${playbackErr.item.title} with HTTP 451 because this device or cloud preview emulator is outside India.\n\nYour Jio OTP login and channel guide are working properly—export and install the APK on an Android phone or TV connected to an Indian network to watch live."
                            } else {
                                playbackErr.message
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverText
                        )
                        if (hasOtherJioChannels && !isGeoBlockedErr) {
                            Button(
                                onClick = viewModel::playNextWorkingJioChannel,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElevatedCardSurface,
                                    contentColor = PureWhite
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("jiotv_error_next_working_button")
                            ) {
                                Text(
                                    text = if (uiState.jioTvAvailability.playableCount > 0) {
                                        "Play Next Verified Live Channel"
                                    } else {
                                        "Try Another Live Channel"
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.dismissJioTvPlaybackError()
                                    viewModel.openJioTvLoginDialog()
                                },
                                border = BorderStroke(1.dp, MutedText.copy(alpha = 0.5f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("jiotv_error_relogin_button")
                            ) {
                                Text("Re-Login", color = PureWhite, maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.dismissJioTvPlaybackError()
                                    viewModel.syncJioTvChannels()
                                },
                                border = BorderStroke(1.dp, MutedText.copy(alpha = 0.5f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("jiotv_error_refresh_button")
                            ) {
                                Text("Refresh", color = PureWhite, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = viewModel::retryJioTvPlaybackError,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NetflixCrimson,
                            contentColor = PureWhite
                        ),
                        modifier = Modifier.testTag("jiotv_error_retry_button")
                    ) {
                        Text("Retry")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = viewModel::dismissJioTvPlaybackError,
                        modifier = Modifier.testTag("jiotv_error_dismiss_button")
                    ) {
                        Text("Close", color = SilverText)
                    }
                }
            )
        }

        // GitHub Releases In-Place App Update Dialog
        if (uiState.showUpdateDialog) {
            AppUpdateDialog(
                currentVersionName = BuildConfig.VERSION_NAME,
                updateState = uiState.updateState,
                onDownloadAndInstall = { viewModel.downloadAndInstallUpdate(context) },
                onInstallReadyApk = { viewModel.installDownloadedUpdate(context) },
                onRequestInstallPermission = launchUnknownAppsSettings,
                onSkipVersion = viewModel::skipUpdateVersion,
                onDismiss = viewModel::dismissUpdateDialog
            )
        }

        // First-load Cinematic Splash Screen (runs once per launch while app warms up underneath)
        AnimatedVisibility(
            visible = showSplash && uiState.activePlayerItem == null,
            enter = fadeIn(animationSpec = tween(durationMillis = 150)),
            exit = fadeOut(animationSpec = tween(durationMillis = 420)) +
                scaleOut(targetScale = 1.05f, animationSpec = tween(durationMillis = 420)),
            modifier = Modifier.fillMaxSize()
        ) {
            StreamFlixSplashScreen(
                onReadyToDismiss = { showSplash = false },
                autoDismissDelayMs = 1800L
            )
        }
    }
}

/**
 * Minimalist Cinematic Top Navigation Bar inspired by the full-bleed showcase layout:
 * Pure red STREAMFLIX wordmark on the left, clean horizontal text links (Home, Live TV,
 * Movies, Series, My List, Sources) + Search, Settings, and circular Profile Avatar on the right.
 */
@Composable
private fun NetflixDashboardTopBar(
    currentDestination: AppDestination,
    activeProfile: UserProfile,
    isFloatingOverHero: Boolean,
    isScrolled: Boolean = false,
    onSelectDestination: (AppDestination) -> Unit,
    onOpenProfiles: () -> Unit
) {
    val topLinks = remember {
        listOf(
            AppDestination.HOME to "Home",
            AppDestination.LIVE_TV to "Live TV",
            AppDestination.MOVIES to "Movies",
            AppDestination.SERIES to "Series",
            AppDestination.MY_LIST to "My List",
            AppDestination.PLAYLISTS to "Sources"
        )
    }

    val headerBgColor by animateColorAsState(
        targetValue = when {
            !isFloatingOverHero -> ObsidianBlack
            isScrolled -> GlassSurface
            else -> Color.Transparent
        },
        label = "top_bar_bg_transition"
    )
    val showBottomHairline = !isFloatingOverHero || isScrolled

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(headerBgColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isFloatingOverHero) {
                        Modifier.padding(horizontal = 28.dp, vertical = if (isScrolled) 10.dp else 16.dp)
                    } else {
                        Modifier
                            .statusBarsPadding()
                            .padding(horizontal = 28.dp, vertical = 12.dp)
                    }
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
        // Pure bold crimson STREAMFLIX wordmark (left)
        var logoFocused by remember { mutableStateOf(false) }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(if (logoFocused) PureWhite.copy(alpha = 0.12f) else Color.Transparent)
                .onFocusChanged { logoFocused = it.isFocused }
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_UP &&
                        keyEvent.nativeKeyEvent.isConfirmKey()
                    ) {
                        onSelectDestination(AppDestination.HOME)
                        true
                    } else {
                        false
                    }
                }
                .clickable { onSelectDestination(AppDestination.HOME) }
                .focusable()
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            StreamFlixWordmark(compact = false, textOnly = true)
        }

        // Frosted glass navigation capsule + Search + Settings + Circular Profile Avatar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (isFloatingOverHero && !isScrolled) ObsidianBlack.copy(alpha = 0.56f) else GlassSurface,
                border = BorderStroke(1.dp, GlassBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    topLinks.forEach { (destination, label) ->
                        val selected = currentDestination == destination
                        var focused by remember { mutableStateOf(false) }
                        val scaleState = animateFloatAsState(
                            targetValue = if (focused) 1.06f else 1f,
                            animationSpec = NetflixSmoothMotion.bounceSpring(),
                            label = "top_nav_scale"
                        )
                        val indicatorProgress = animateFloatAsState(
                            targetValue = if (selected) 1f else 0f,
                            animationSpec = NetflixSmoothMotion.focusSpring(),
                            label = "top_nav_indicator"
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .graphicsLayer {
                                    val s = scaleState.value
                                    scaleX = s
                                    scaleY = s
                                }
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    when {
                                        focused -> PureWhite.copy(alpha = 0.22f)
                                        selected -> NetflixCrimson.copy(alpha = 0.24f)
                                        else -> Color.Transparent
                                    }
                                )
                                .onFocusChanged { focused = it.isFocused }
                                .onPreviewKeyEvent { keyEvent ->
                                    if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_UP &&
                                        keyEvent.nativeKeyEvent.isConfirmKey()
                                    ) {
                                        onSelectDestination(destination)
                                        true
                                    } else {
                                        false
                                    }
                                }
                                .clickable { onSelectDestination(destination) }
                                .focusable()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("rail_${destination.name.lowercase()}")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = if (selected || focused) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Normal
                                ),
                                color = if (selected || focused) PureWhite else PureWhite.copy(alpha = 0.78f),
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .height(2.dp)
                                    .graphicsLayer {
                                        val p = indicatorProgress.value.coerceIn(0f, 1f)
                                        scaleX = p
                                        alpha = p
                                    }
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(NetflixCrimson)
                            )
                        }
                    }
                }
            }

            // Search Icon
            DashboardTopIconButton(
                icon = Icons.Filled.Search,
                contentDescription = "Search",
                selected = currentDestination == AppDestination.SEARCH,
                onClick = { onSelectDestination(AppDestination.SEARCH) },
                modifier = Modifier.testTag("rail_search")
            )

            // Settings Icon
            DashboardTopIconButton(
                icon = Icons.Filled.Settings,
                contentDescription = "Settings",
                selected = currentDestination == AppDestination.SETTINGS,
                onClick = { onSelectDestination(AppDestination.SETTINGS) },
                modifier = Modifier.testTag("rail_settings")
            )

            // Circular Profile Avatar Switcher
            var profileFocused by remember { mutableStateOf(false) }
            val profileScaleState = animateFloatAsState(
                targetValue = if (profileFocused) 1.12f else 1f,
                animationSpec = NetflixSmoothMotion.bounceSpring(),
                label = "top_profile_scale"
            )
            Surface(
                shape = CircleShape,
                border = BorderStroke(
                    width = if (profileFocused) 2.dp else 1.5.dp,
                    color = if (profileFocused) PureWhite else NetflixCrimson.copy(alpha = 0.75f)
                ),
                modifier = Modifier
                    .size(34.dp)
                    .graphicsLayer {
                        val s = profileScaleState.value
                        scaleX = s
                        scaleY = s
                    }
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
                    .testTag("rail_switch_profile")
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
        if (showBottomHairline) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(GlassBorder)
            )
        }
    }
}

@Composable
private fun DashboardTopIconButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val scaleState = animateFloatAsState(
        targetValue = if (focused) 1.14f else 1f,
        animationSpec = NetflixSmoothMotion.bounceSpring(),
        label = "top_icon_scale"
    )

    Surface(
        shape = CircleShape,
        color = when {
            focused -> PureWhite.copy(alpha = 0.24f)
            selected -> NetflixCrimson.copy(alpha = 0.28f)
            else -> ObsidianBlack.copy(alpha = 0.52f)
        },
        border = BorderStroke(
            width = if (focused) 1.5.dp else 1.dp,
            color = when {
                focused -> PureWhite
                selected -> NetflixCrimson
                else -> GlassBorder
            }
        ),
        modifier = modifier
            .size(36.dp)
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_UP &&
                    keyEvent.nativeKeyEvent.isConfirmKey()
                ) {
                    onClick()
                    true
                } else {
                    false
                }
            }
            .clickable { onClick() }
            .focusable()
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (selected) NetflixCrimson else PureWhite,
                modifier = Modifier.size(19.dp)
            )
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(ObsidianBlack.copy(alpha = 0.96f), CharcoalSurface.copy(alpha = 0.88f))
                )
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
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
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val sourcesSelected = currentDestination == AppDestination.PLAYLISTS
                Surface(
                    onClick = onPlaylistsClick,
                    shape = RoundedCornerShape(999.dp),
                    color = if (sourcesSelected) NetflixCrimson else GlassSurface,
                    border = BorderStroke(
                        1.dp,
                        if (sourcesSelected) NetflixCrimson else GlassBorder
                    ),
                    modifier = Modifier
                        .height(38.dp)
                        .testTag("topbar_m3u_button")
                ) {
                    Row(
                        modifier = Modifier
                            .then(
                                if (sourcesSelected) {
                                    Modifier.background(
                                        Brush.horizontalGradient(listOf(NetflixCrimson, CrimsonDeep))
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                    Surface(
                        shape = CircleShape,
                        color = if (currentDestination == AppDestination.SEARCH) NetflixCrimson.copy(alpha = 0.22f) else GlassSurface,
                        border = BorderStroke(
                            1.dp,
                            if (currentDestination == AppDestination.SEARCH) NetflixCrimson else GlassBorder
                        ),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Search",
                                tint = if (currentDestination == AppDestination.SEARCH) NetflixCrimson else PureWhite,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onSettingsClick,
                    modifier = Modifier.testTag("topbar_settings_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (currentDestination == AppDestination.SETTINGS) NetflixCrimson.copy(alpha = 0.22f) else GlassSurface,
                        border = BorderStroke(
                            1.dp,
                            if (currentDestination == AppDestination.SETTINGS) NetflixCrimson else GlassBorder
                        ),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = "Settings and Parental Controls",
                                tint = if (currentDestination == AppDestination.SETTINGS) NetflixCrimson else PureWhite,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onProfileClick,
                    modifier = Modifier.testTag("topbar_profile_switcher")
                ) {
                    Surface(
                        shape = CircleShape,
                        border = BorderStroke(1.5.dp, NetflixCrimson.copy(alpha = 0.75f)),
                        modifier = Modifier.size(32.dp)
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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, GlassBorder, Color.Transparent)
                    )
                )
        )
    }
}
