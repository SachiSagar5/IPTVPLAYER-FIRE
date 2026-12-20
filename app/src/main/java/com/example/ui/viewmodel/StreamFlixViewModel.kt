package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.jiotv.JioChannelAvailabilityStatus
import com.example.data.jiotv.JioDeviceLimitException
import com.example.data.jiotv.JioTvAvailabilityHelper
import com.example.data.jiotv.JioTvAvailabilityState
import com.example.data.jiotv.JioTvLoginStep
import com.example.data.jiotv.JioTvMetadata
import com.example.data.jiotv.JioTvSession
import com.example.data.local.SettingsDataStore
import com.example.data.local.StreamFlixDatabase
import com.example.data.model.AppSettings
import com.example.data.model.CatalogPriority
import com.example.data.model.ContentType
import com.example.data.model.ExternalPlayerInfo
import com.example.data.model.MediaItemEntity
import com.example.data.model.PlayerMode
import com.example.data.model.PlaylistEntity
import com.example.data.model.PlaylistSourceType
import com.example.data.model.SeriesGroup
import com.example.data.model.SourceSyncProgress
import com.example.data.model.UserProfile
import com.example.data.backup.AutoRefreshPolicy
import com.example.data.network.PhoneCredentialSyncServer
import com.example.data.network.PhoneSyncedMacCredentials
import com.example.data.network.QrSyncSessionState
import com.example.data.repository.IptvRepository
import android.content.Context
import com.example.BuildConfig
import com.example.data.stalker.StalkerPortalClient
import com.example.data.update.AppUpdateState
import com.example.data.update.GitAppUpdater
import com.example.player.ExternalPlayerLauncher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

enum class AppDestination(val label: String) {
    HOME("Home"),
    LIVE_TV("Live TV"),
    MOVIES("Movies"),
    SERIES("Series"),
    MY_LIST("My List"),
    SEARCH("Search"),
    PLAYLISTS("Sources"),
    SETTINGS("Settings")
}

sealed interface PinAction {
    data class PlayMedia(
        val item: MediaItemEntity,
        val forceExternal: Boolean = false,
        val startFromBeginning: Boolean = false
    ) : PinAction

    data class OpenDetail(val item: MediaItemEntity) : PinAction
    data class OpenSeries(val series: SeriesGroup) : PinAction
    data object UnlockSession : PinAction
    data object DisableParental : PinAction
    data object ToggleKidsMode : PinAction
    data class ToggleLockGroup(val group: String) : PinAction
    data class SelectProfile(val profile: UserProfile) : PinAction
}

data class PinPromptState(
    val title: String,
    val subtitle: String,
    val isSettingNewPin: Boolean = false,
    val pendingAction: PinAction? = null,
    val errorMessage: String? = null
)

data class StreamFlixUiState(
    val currentDestination: AppDestination = AppDestination.HOME,
    val playlists: List<PlaylistEntity> = emptyList(),
    val allItems: List<MediaItemEntity> = emptyList(),
    val liveItems: List<MediaItemEntity> = emptyList(),
    val movieItems: List<MediaItemEntity> = emptyList(),
    val seriesGroups: List<SeriesGroup> = emptyList(),
    val watchlistItems: List<MediaItemEntity> = emptyList(),
    val continueWatching: List<MediaItemEntity> = emptyList(),
    val favoriteLiveChannels: List<MediaItemEntity> = emptyList(),
    val previousLiveChannel: MediaItemEntity? = null,
    val nextSeriesEpisode: MediaItemEntity? = null,
    val showCategoryManager: Boolean = false,
    val activeGroups: List<String> = emptyList(),
    val categoryCounts: Map<String, Int> = emptyMap(),
    val selectedCategoryFilter: String? = null,
    val searchQuery: String = "",
    val searchTypeFilter: ContentType? = null,
    val settings: AppSettings = AppSettings(),
    val isParentalSessionUnlocked: Boolean = false,
    val focusedSpotlightItem: MediaItemEntity? = null,
    val selectedDetailItem: MediaItemEntity? = null,
    val selectedSeriesDetail: SeriesGroup? = null,
    val isLoadingSeriesEpisodes: Boolean = false,
    val activePlayerItem: MediaItemEntity? = null,
    val externalChooserItem: MediaItemEntity? = null,
    val pinPrompt: PinPromptState? = null,
    val isCatalogLoaded: Boolean = false,
    val isImportingPlaylist: Boolean = false,
    val sourceSyncProgress: SourceSyncProgress? = null,
    val isExportingM3u: Boolean = false,
    val exportProgressText: String? = null,
    val lastExportSummary: String? = null,
    val isBackingUpOrRestoring: Boolean = false,
    val lastBackupSummary: String? = null,
    val isResolvingStream: Boolean = false,
    val showProfilePicker: Boolean = true,
    val hasCompletedInitialProfilePick: Boolean = false,
    val qrSyncSession: QrSyncSessionState = QrSyncSessionState(),
    val syncedPhoneCredentialsDraft: PhoneSyncedMacCredentials? = null,
    val jioTvSession: JioTvSession = JioTvSession(),
    val showJioTvLoginDialog: Boolean = false,
    val jioTvLoginStep: JioTvLoginStep = JioTvLoginStep.PHONE_ENTRY,
    val jioTvPendingMobile: String = "",
    val jioTvBusy: Boolean = false,
    val jioTvError: String? = null,
    val jioTvPlaybackError: JioTvPlaybackErrorState? = null,
    val jioTvAvailability: JioTvAvailabilityState = JioTvAvailabilityState(),
    val statusMessage: String? = null,
    val availableExternalPlayers: List<ExternalPlayerInfo> = emptyList(),
    val updateState: AppUpdateState = AppUpdateState.Idle,
    val showUpdateDialog: Boolean = false
) {
    val continueWatchingMovies: List<MediaItemEntity>
        get() = continueWatching.filter { it.contentType == ContentType.MOVIE }

    val continueWatchingSeries: List<MediaItemEntity>
        get() = continueWatching.filter { it.contentType == ContentType.SERIES }

    val jioTvLiveChannels: List<MediaItemEntity>
        get() = liveItems.filter { it.isJioTvChannel }
}

data class JioTvPlaybackErrorState(
    val item: MediaItemEntity,
    val message: String
)

private data class LocalInteractionState(
    val currentDestination: AppDestination = AppDestination.HOME,
    val selectedCategoryFilter: String? = null,
    val searchQuery: String = "",
    val searchTypeFilter: ContentType? = null,
    val isParentalSessionUnlocked: Boolean = false,
    val focusedSpotlightItemId: Long? = null,
    val selectedDetailItemId: Long? = null,
    val selectedSeriesName: String? = null,
    val isLoadingSeriesEpisodes: Boolean = false,
    val activePlayerItem: MediaItemEntity? = null,
    val previousLiveChannelId: Long? = null,
    val showCategoryManager: Boolean = false,
    val externalChooserItem: MediaItemEntity? = null,
    val pinPrompt: PinPromptState? = null,
    val isImportingPlaylist: Boolean = false,
    val sourceSyncProgress: SourceSyncProgress? = null,
    val isExportingM3u: Boolean = false,
    val exportProgressText: String? = null,
    val lastExportSummary: String? = null,
    val isBackingUpOrRestoring: Boolean = false,
    val lastBackupSummary: String? = null,
    val isResolvingStream: Boolean = false,
    val showProfilePicker: Boolean = true,
    val hasCompletedInitialProfilePick: Boolean = false,
    val syncedPhoneCredentialsDraft: PhoneSyncedMacCredentials? = null,
    val showJioTvLoginDialog: Boolean = false,
    val jioTvLoginStep: JioTvLoginStep = JioTvLoginStep.PHONE_ENTRY,
    val jioTvPendingMobile: String = "",
    val jioTvBusy: Boolean = false,
    val jioTvError: String? = null,
    val jioTvPlaybackError: JioTvPlaybackErrorState? = null,
    val jioTvAvailability: JioTvAvailabilityState = JioTvAvailabilityState(),
    val statusMessage: String? = null,
    val updateState: AppUpdateState = AppUpdateState.Idle,
    val showUpdateDialog: Boolean = false
)

class StreamFlixViewModel(application: Application) : AndroidViewModel(application) {

    private val database = StreamFlixDatabase.getInstance(application)
    private val settingsStore = SettingsDataStore(application)
    private val repository = IptvRepository(application, database.streamFlixDao(), settingsStore)
    private val phoneSyncServer = PhoneCredentialSyncServer()

    private val localState = MutableStateFlow(LocalInteractionState())
    private val externalPlayers = MutableStateFlow(ExternalPlayerLauncher.getAvailablePlayers(application))

    private val catalogFlow = combine(
        repository.playlists,
        repository.activeMediaItems,
        repository.watchlistItems,
        repository.continueWatching,
        repository.activeGroups
    ) { playlists, items, watchlist, continueWatching, groups ->
        val prioritizedAll = CatalogPriority.sortItemsKannadaFirst(items)
        val live = ArrayList<MediaItemEntity>()
        val movies = ArrayList<MediaItemEntity>()
        val seriesEpisodes = ArrayList<MediaItemEntity>()
        val itemsById = HashMap<Long, MediaItemEntity>(prioritizedAll.size)
        val categoryCounts = HashMap<String, Int>(64)

        for (item in prioritizedAll) {
            itemsById[item.id] = item
            categoryCounts[item.groupTitle] = (categoryCounts[item.groupTitle] ?: 0) + 1
            when (item.contentType) {
                ContentType.LIVE_TV -> live.add(item)
                ContentType.MOVIE -> movies.add(item)
                ContentType.SERIES -> seriesEpisodes.add(item)
            }
        }
        val seriesGroups = buildSeriesGroups(seriesEpisodes)
        val seriesByName = seriesGroups.associateBy { it.seriesName }
        val prioritizedGroups = CatalogPriority.sortCategoriesKannadaFirst(groups)

        CatalogSnapshot(
            playlists = playlists,
            allItems = prioritizedAll,
            liveItems = live,
            movieItems = movies,
            seriesGroups = seriesGroups,
            itemsById = itemsById,
            seriesByName = seriesByName,
            watchlist = watchlist,
            continueWatching = continueWatching,
            groups = prioritizedGroups,
            categoryCounts = categoryCounts
        )
    }.flowOn(Dispatchers.Default)

    // Pre-compute favorite channels off the main thread, decoupled from local UI/focus events
    private val catalogWithSettingsFlow = combine(
        catalogFlow,
        repository.settings,
        repository.jioTvSession
    ) { catalog, settings, jioSession ->
        val favoriteLiveChannels = if (settings.favoriteChannelKeys.isEmpty()) {
            emptyList()
        } else {
            catalog.liveItems.filter { it.favoriteChannelKey() in settings.favoriteChannelKeys }
        }
        CatalogWithSettings(
            catalog = catalog,
            settings = settings,
            jioTvSession = jioSession,
            favoriteLiveChannels = favoriteLiveChannels
        )
    }.flowOn(Dispatchers.Default)

    val uiState: StateFlow<StreamFlixUiState> = combine(
        catalogWithSettingsFlow,
        localState,
        externalPlayers,
        phoneSyncServer.state
    ) { combined, local, players, qrSession ->
        val catalog = combined.catalog
        val settings = combined.settings
        val resolvedSpotlight = local.focusedSpotlightItemId?.let { catalog.itemsById[it] }
        val resolvedDetailItem = local.selectedDetailItemId?.let { catalog.itemsById[it] }
        val resolvedSeriesDetail = local.selectedSeriesName?.let { catalog.seriesByName[it] }
        val previousLiveChannel = local.previousLiveChannelId
            ?.let { catalog.itemsById[it] }
            ?.takeIf { it.contentType == ContentType.LIVE_TV && it.id != local.activePlayerItem?.id }
        val nextSeriesEpisode = local.activePlayerItem
            ?.takeIf { it.contentType == ContentType.SERIES && it.seriesName.isNotBlank() }
            ?.let { active ->
                val episodes = catalog.seriesByName[active.seriesName]?.episodes ?: return@let null
                val idx = episodes.indexOfFirst { it.id == active.id }
                if (idx != -1) episodes.getOrNull(idx + 1) else null
            }

        StreamFlixUiState(
            currentDestination = local.currentDestination,
            playlists = catalog.playlists,
            allItems = catalog.allItems,
            liveItems = catalog.liveItems,
            movieItems = catalog.movieItems,
            seriesGroups = catalog.seriesGroups,
            watchlistItems = catalog.watchlist,
            continueWatching = catalog.continueWatching,
            favoriteLiveChannels = combined.favoriteLiveChannels,
            previousLiveChannel = previousLiveChannel,
            nextSeriesEpisode = nextSeriesEpisode,
            showCategoryManager = local.showCategoryManager,
            activeGroups = catalog.groups,
            categoryCounts = catalog.categoryCounts,
            selectedCategoryFilter = local.selectedCategoryFilter,
            searchQuery = local.searchQuery,
            searchTypeFilter = local.searchTypeFilter,
            settings = settings,
            isParentalSessionUnlocked = local.isParentalSessionUnlocked,
            focusedSpotlightItem = resolvedSpotlight,
            selectedDetailItem = resolvedDetailItem,
            selectedSeriesDetail = resolvedSeriesDetail,
            isLoadingSeriesEpisodes = local.isLoadingSeriesEpisodes,
            activePlayerItem = local.activePlayerItem,
            externalChooserItem = local.externalChooserItem,
            pinPrompt = local.pinPrompt,
            isCatalogLoaded = true,
            isImportingPlaylist = local.isImportingPlaylist,
            sourceSyncProgress = local.sourceSyncProgress,
            isExportingM3u = local.isExportingM3u,
            exportProgressText = local.exportProgressText,
            lastExportSummary = local.lastExportSummary,
            isBackingUpOrRestoring = local.isBackingUpOrRestoring,
            lastBackupSummary = local.lastBackupSummary,
            isResolvingStream = local.isResolvingStream,
            showProfilePicker = local.showProfilePicker,
            hasCompletedInitialProfilePick = local.hasCompletedInitialProfilePick,
            qrSyncSession = qrSession,
            syncedPhoneCredentialsDraft = local.syncedPhoneCredentialsDraft,
            jioTvSession = combined.jioTvSession,
            showJioTvLoginDialog = local.showJioTvLoginDialog,
            jioTvLoginStep = local.jioTvLoginStep,
            jioTvPendingMobile = local.jioTvPendingMobile,
            jioTvBusy = local.jioTvBusy,
            jioTvError = local.jioTvError,
            jioTvPlaybackError = local.jioTvPlaybackError,
            jioTvAvailability = local.jioTvAvailability,
            statusMessage = local.statusMessage,
            availableExternalPlayers = players,
            updateState = local.updateState,
            showUpdateDialog = local.showUpdateDialog
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StreamFlixUiState()
    )

    private var activePlayResolveJob: Job? = null
    private var jioTvCheckJob: Job? = null
    private var lastCheckedJioSignature: String = ""
    private val warmedStalkerPlaylistIds = mutableSetOf<Long>()

    init {
        viewModelScope.launch {
            repository.removeBuiltInStarterPlaylists()
        }
        // Background pre-warm of active Stalker MAC portal sessions so first live channel click is instant
        viewModelScope.launch {
            repository.playlists.collect { playlists ->
                playlists
                    .filter { it.isActive && it.sourceType == PlaylistSourceType.STALKER_PORTAL }
                    .forEach { portal ->
                        if (warmedStalkerPlaylistIds.add(portal.id)) {
                            launch { repository.warmUpStalkerSession(portal) }
                        }
                    }
            }
        }
        // Silent scheduled auto-refresh of stale sources after app startup settles
        viewModelScope.launch {
            delay(4_000L)
            val refreshed = runCatching { repository.autoRefreshDuePlaylists() }.getOrDefault(0)
            if (refreshed > 0) {
                localState.update {
                    it.copy(
                        statusMessage = "Auto-refreshed $refreshed source${if (refreshed > 1) "s" else ""} in the background."
                    )
                }
            }
        }
        // Silent GitHub Releases auto-update check on startup when configured
        viewModelScope.launch {
            delay(5_500L)
            val currentSettings = runCatching { repository.settings.first() }.getOrNull() ?: return@launch
            if (currentSettings.autoCheckUpdates && currentSettings.updateRepoSlug.isNotBlank()) {
                checkForAppUpdateInternal(
                    repoInput = currentSettings.updateRepoSlug,
                    silentIfUpToDate = true,
                    respectSkippedTag = currentSettings.skippedUpdateTag
                )
            }
        }
    }

    fun navigateTo(destination: AppDestination) {
        localState.update {
            it.copy(
                currentDestination = destination,
                selectedCategoryFilter = null,
                focusedSpotlightItemId = null,
                selectedDetailItemId = null,
                selectedSeriesName = null
            )
        }
        if (destination == AppDestination.SETTINGS) {
            refreshExternalPlayers()
        }
    }

    fun onCardFocusedForSpotlight(item: MediaItemEntity) {
        localState.update {
            if (it.focusedSpotlightItemId == item.id) it else it.copy(focusedSpotlightItemId = item.id)
        }
    }

    fun handleGlobalBack(): Boolean {
        val current = localState.value
        return when {
            phoneSyncServer.state.value.isVisible -> {
                stopQrPhoneSync()
                true
            }

            current.pinPrompt != null -> {
                dismissPinPrompt()
                true
            }

            current.showCategoryManager -> {
                closeCategoryManager()
                true
            }

            current.showProfilePicker && current.hasCompletedInitialProfilePick -> {
                localState.update { it.copy(showProfilePicker = false) }
                true
            }

            current.externalChooserItem != null -> {
                dismissExternalChooser()
                true
            }

            current.activePlayerItem != null -> {
                closePlayer()
                true
            }

            current.selectedDetailItemId != null || current.selectedSeriesName != null -> {
                closeDetail()
                true
            }

            current.currentDestination != AppDestination.HOME -> {
                navigateTo(AppDestination.HOME)
                true
            }

            else -> false
        }
    }

    // --- Netflix "Who's Watching?" Profile Selection & Management ---

    fun openProfilePicker() {
        localState.update {
            it.copy(
                showProfilePicker = true,
                selectedDetailItemId = null,
                selectedSeriesName = null,
                activePlayerItem = null
            )
        }
    }

    fun selectProfile(profile: UserProfile) {
        val current = uiState.value
        val settings = current.settings
        // Require PIN when exiting Kids Mode to an adult profile if a PIN is configured
        if (!profile.isKids && settings.kidsModeEnabled && settings.hasPinConfigured && !current.isParentalSessionUnlocked) {
            promptPinFor(
                title = "Switch to ${profile.name}",
                subtitle = "Enter your 4-digit PIN to exit Kids mode and switch profiles.",
                action = PinAction.SelectProfile(profile)
            )
            return
        }
        applyProfileSelection(profile)
    }

    private fun applyProfileSelection(profile: UserProfile) {
        viewModelScope.launch {
            repository.selectProfile(profile)
            localState.update {
                it.copy(
                    showProfilePicker = false,
                    hasCompletedInitialProfilePick = true,
                    currentDestination = AppDestination.HOME,
                    selectedCategoryFilter = null,
                    isParentalSessionUnlocked = if (profile.isKids) false else it.isParentalSessionUnlocked,
                    statusMessage = if (profile.isKids) {
                        "Watching as ${profile.name} (Kids Safe Mode active)"
                    } else {
                        "Watching as ${profile.name}"
                    }
                )
            }
        }
    }

    fun addProfile(name: String, avatarIndex: Int, isKids: Boolean) {
        viewModelScope.launch {
            val created = repository.addProfile(name, avatarIndex, isKids)
            localState.update { it.copy(statusMessage = "Profile \"${created.name}\" created.") }
        }
    }

    fun updateProfile(profile: UserProfile) {
        viewModelScope.launch {
            repository.updateProfile(profile)
            localState.update { it.copy(statusMessage = "Profile \"${profile.name}\" updated.") }
        }
    }

    fun deleteProfile(profileId: String) {
        viewModelScope.launch {
            repository.deleteProfile(profileId)
            localState.update { it.copy(statusMessage = "Profile removed.") }
        }
    }

    fun selectCategoryFilter(group: String?) {
        localState.update { it.copy(selectedCategoryFilter = group, focusedSpotlightItemId = null) }
    }

    fun updateSearchQuery(query: String) {
        localState.update { it.copy(searchQuery = query) }
    }

    fun selectSearchTypeFilter(type: ContentType?) {
        localState.update { it.copy(searchTypeFilter = type) }
    }

    fun clearStatusMessage() {
        localState.update { it.copy(statusMessage = null) }
    }

    fun refreshExternalPlayers() {
        externalPlayers.value = ExternalPlayerLauncher.getAvailablePlayers(getApplication())
    }

    // --- Parental Control helpers ---

    fun isItemLocked(item: MediaItemEntity, state: StreamFlixUiState = uiState.value): Boolean {
        val settings = state.settings
        if (!settings.parentalEnabled || state.isParentalSessionUnlocked) return false
        if (item.isAdult) return true
        if (item.groupTitle in settings.lockedGroups) return true
        if (settings.kidsModeEnabled && !isKidsSafeItem(item)) return true
        return false
    }

    fun isSeriesLocked(series: SeriesGroup, state: StreamFlixUiState = uiState.value): Boolean {
        val settings = state.settings
        if (!settings.parentalEnabled || state.isParentalSessionUnlocked) return false
        if (series.isAdult) return true
        if (series.groupTitle in settings.lockedGroups) return true
        if (settings.kidsModeEnabled && !isKidsSafeGroup(series.groupTitle, series.ratingLabel)) return true
        return false
    }

    private fun isKidsSafeItem(item: MediaItemEntity): Boolean {
        if (item.isAdult) return false
        return isKidsSafeGroup(item.groupTitle, item.ratingLabel)
    }

    private fun isKidsSafeGroup(group: String, rating: String): Boolean {
        val g = group.lowercase()
        val r = rating.lowercase()
        return g.contains("kid") ||
            g.contains("family") ||
            g.contains("cartoon") ||
            g.contains("animation") ||
            r == "g" || r.startsWith("g ") || r == "tv-y" || r == "tv-g"
    }

    // --- Item & Series interaction ---

    /**
     * Clicking a Live TV channel card plays the channel directly (zero extra tap!).
     * Movies open the Movie Detail sheet (with Resume / Start Over), and Series open the Episode picker.
     */
    fun onMediaCardClicked(item: MediaItemEntity) {
        if (item.contentType == ContentType.LIVE_TV) {
            requestPlay(item, forceExternal = false)
            return
        }
        openMediaInfo(item)
    }

    fun openMediaInfo(item: MediaItemEntity) {
        val current = uiState.value
        if (item.contentType == ContentType.SERIES && item.seriesName.isNotBlank()) {
            val series = current.seriesGroups.firstOrNull { it.seriesName == item.seriesName }
            if (series != null) {
                onSeriesClicked(series)
                return
            }
        }
        if (isItemLocked(item, current)) {
            promptPinFor(
                title = "Parental Lock",
                subtitle = "Enter your 4-digit PIN to access \"${item.title}\".",
                action = PinAction.OpenDetail(item)
            )
        } else {
            localState.update { it.copy(selectedDetailItemId = item.id, selectedSeriesName = null) }
        }
    }

    fun onSeriesClicked(series: SeriesGroup) {
        val current = uiState.value
        if (isSeriesLocked(series, current)) {
            promptPinFor(
                title = "Parental Lock",
                subtitle = "Enter your 4-digit PIN to access \"${series.seriesName}\".",
                action = PinAction.OpenSeries(series)
            )
        } else {
            openSeriesAndFetchEpisodesIfNeeded(series)
        }
    }

    private fun openSeriesAndFetchEpisodesIfNeeded(series: SeriesGroup) {
        localState.update { it.copy(selectedSeriesName = series.seriesName, selectedDetailItemId = null) }
        if (series.stalkerSeriesId.isNotBlank() && series.episodes.size <= 1) {
            viewModelScope.launch {
                localState.update { it.copy(isLoadingSeriesEpisodes = true) }
                repository.loadStalkerSeriesEpisodes(series)
                localState.update { it.copy(isLoadingSeriesEpisodes = false) }
            }
        }
    }

    fun closeDetail() {
        localState.update {
            it.copy(
                selectedDetailItemId = null,
                selectedSeriesName = null,
                isLoadingSeriesEpisodes = false
            )
        }
    }

    fun requestPlay(
        item: MediaItemEntity,
        forceExternal: Boolean = false,
        startFromBeginning: Boolean = false
    ) {
        val current = uiState.value
        if (isItemLocked(item, current)) {
            promptPinFor(
                title = "PIN Required to Play",
                subtitle = "Unlock parental controls to play \"${item.title}\".",
                action = PinAction.PlayMedia(item, forceExternal, startFromBeginning)
            )
            return
        }
        executePlay(item, forceExternal, startFromBeginning)
    }

    private fun executePlay(
        item: MediaItemEntity,
        forceExternal: Boolean,
        startFromBeginning: Boolean = false
    ) {
        val effectiveItem = if (startFromBeginning) {
            viewModelScope.launch {
                repository.updatePlaybackProgress(item.id, 0L, item.durationMs)
            }
            item.copy(lastPositionMs = 0L)
        } else {
            item
        }

        val settings = uiState.value.settings
        if (forceExternal) {
            refreshExternalPlayers()
            if (settings.preferredExternalPackage.isNotBlank()) {
                resolveAndLaunchExternal(effectiveItem, settings.preferredExternalPackage)
            } else {
                localState.update { it.copy(externalChooserItem = effectiveItem) }
            }
            return
        }

        when (settings.playerMode) {
            PlayerMode.BUILT_IN -> resolveAndPlayBuiltIn(effectiveItem)
            PlayerMode.ALWAYS_ASK -> {
                refreshExternalPlayers()
                localState.update { it.copy(externalChooserItem = effectiveItem) }
            }

            PlayerMode.EXTERNAL_PREFERRED -> {
                resolveAndLaunchExternal(effectiveItem, settings.preferredExternalPackage.ifBlank { null })
            }
        }
    }

    private fun updatedPreviousLiveId(state: LocalInteractionState, nextItem: MediaItemEntity): Long? {
        val current = state.activePlayerItem
        return if (
            nextItem.contentType == ContentType.LIVE_TV &&
            current != null &&
            current.contentType == ContentType.LIVE_TV &&
            current.id != nextItem.id
        ) {
            current.id
        } else {
            state.previousLiveChannelId
        }
    }

    private fun resolveAndPlayBuiltIn(item: MediaItemEntity, forceRefresh: Boolean = false) {
        activePlayResolveJob?.cancel()
        if (item.isJioTvChannel) {
            if (!uiState.value.jioTvSession.isLoggedIn) {
                openJioTvLoginDialog()
                localState.update {
                    it.copy(statusMessage = "Sign in with your Jio number to watch ${item.title}.")
                }
                return
            }
            activePlayResolveJob = viewModelScope.launch {
                localState.update {
                    it.copy(
                        isResolvingStream = true,
                        externalChooserItem = null,
                        jioTvPlaybackError = null
                    )
                }
                val resolved = repository.resolveStreamItemForPlayback(item, forceRefresh = forceRefresh)
                resolved.fold(
                    onSuccess = { playable ->
                        val chId = item.stalkerMovieId.trim()
                        localState.update { state ->
                            val updatedAvail = if (chId.isNotBlank()) {
                                state.jioTvAvailability.copy(
                                    playableChannelIds = state.jioTvAvailability.playableChannelIds + chId,
                                    unavailableChannelIds = state.jioTvAvailability.unavailableChannelIds - chId
                                )
                            } else {
                                state.jioTvAvailability
                            }
                            state.copy(
                                isResolvingStream = false,
                                jioTvPlaybackError = null,
                                jioTvAvailability = updatedAvail,
                                previousLiveChannelId = updatedPreviousLiveId(state, playable),
                                activePlayerItem = playable
                            )
                        }
                    },
                    onFailure = { err ->
                        val msg = err.localizedMessage ?: "Unable to start JioTV channel stream."
                        val chId = item.stalkerMovieId.trim()
                        val isOffline = JioTvAvailabilityHelper.isPermanentOfflineError(msg)
                        val isGeoBlocked = JioTvAvailabilityHelper.isGeoBlockedError(msg)
                        localState.update { state ->
                            val updatedAvail = when {
                                isGeoBlocked -> state.jioTvAvailability.copy(
                                    isGeoBlocked = true,
                                    isChecking = false
                                )
                                isOffline && chId.isNotBlank() -> state.jioTvAvailability.copy(
                                    playableChannelIds = state.jioTvAvailability.playableChannelIds - chId,
                                    unavailableChannelIds = state.jioTvAvailability.unavailableChannelIds + chId
                                )
                                else -> state.jioTvAvailability
                            }
                            state.copy(
                                isResolvingStream = false,
                                jioTvAvailability = updatedAvail,
                                jioTvPlaybackError = JioTvPlaybackErrorState(item = item, message = msg)
                            )
                        }
                    }
                )
            }
            return
        }

        if (!item.isStalkerDynamicLink) {
            localState.update {
                it.copy(
                    isResolvingStream = false,
                    previousLiveChannelId = updatedPreviousLiveId(it, item),
                    activePlayerItem = item,
                    externalChooserItem = null
                )
            }
            return
        }
        // IPTVnator fast path: static non-localhost live URLs open immediately in 0ms without blocking overlay
        if (StalkerPortalClient.canUseDirectStaticLiveUrl(item, forceRefresh)) {
            val directUrl = StalkerPortalClient.cleanCmdUrl(item.streamUrl.ifBlank { item.stalkerCmd })
            val directItem = item.copy(
                streamUrl = directUrl,
                userAgent = StalkerPortalClient.MAG_PLAYER_USER_AGENT
            )
            localState.update {
                it.copy(
                    isResolvingStream = false,
                    previousLiveChannelId = updatedPreviousLiveId(it, directItem),
                    activePlayerItem = directItem,
                    externalChooserItem = null
                )
            }
            return
        }
        activePlayResolveJob = viewModelScope.launch {
            localState.update { it.copy(isResolvingStream = true, externalChooserItem = null) }
            val resolved = repository.resolveStreamItemForPlayback(item, forceRefresh = forceRefresh)
            val playable = resolved.getOrDefault(item)
            localState.update {
                it.copy(
                    isResolvingStream = false,
                    previousLiveChannelId = updatedPreviousLiveId(it, playable),
                    activePlayerItem = playable,
                    statusMessage = resolved.exceptionOrNull()?.let { err ->
                        "Stalker link fallback used: ${err.localizedMessage ?: "token refresh failed"}"
                    }
                )
            }
        }
    }

    fun refreshActiveStreamForRetry(
        item: MediaItemEntity,
        onFailure: (String) -> Unit = {}
    ) {
        if (!item.isStalkerDynamicLink && !item.isJioTvChannel) return
        activePlayResolveJob?.cancel()
        activePlayResolveJob = viewModelScope.launch {
            val resolved = repository.resolveStreamItemForPlayback(item, forceRefresh = true)
            resolved.fold(
                onSuccess = { refreshed ->
                    localState.update { state ->
                        if (state.activePlayerItem?.id == item.id) {
                            state.copy(activePlayerItem = refreshed)
                        } else {
                            state
                        }
                    }
                },
                onFailure = { err ->
                    val message = err.localizedMessage ?: "Failed to refresh stream link."
                    localState.update { state ->
                        state.copy(statusMessage = message)
                    }
                    onFailure(message)
                }
            )
        }
    }

    suspend fun resolveChannelForPreview(
        item: MediaItemEntity,
        forceRefresh: Boolean = false
    ): Result<MediaItemEntity> {
        if (item.isJioTvChannel && !uiState.value.jioTvSession.isLoggedIn) {
            return Result.failure(IllegalStateException("Sign in with your Jio number to preview."))
        }
        return repository.resolveStreamItemForPlayback(item, forceRefresh = forceRefresh)
    }

    private fun resolveAndLaunchExternal(item: MediaItemEntity, packageName: String?) {
        viewModelScope.launch {
            if (item.isJioTvChannel) {
                if (!uiState.value.jioTvSession.isLoggedIn) {
                    openJioTvLoginDialog()
                    return@launch
                }
                localState.update { it.copy(isResolvingStream = true) }
                val res = repository.resolveStreamItemForPlayback(item)
                localState.update { it.copy(isResolvingStream = false) }
                res.fold(
                    onSuccess = { playable -> launchExternalPlayerDirect(playable, packageName) },
                    onFailure = { err ->
                        localState.update {
                            it.copy(statusMessage = err.localizedMessage ?: "Could not resolve JioTV stream.")
                        }
                    }
                )
                return@launch
            }
            val playable = if (item.isStalkerDynamicLink) {
                localState.update { it.copy(isResolvingStream = true) }
                val res = repository.resolveStreamItemForPlayback(item).getOrDefault(item)
                localState.update { it.copy(isResolvingStream = false) }
                res
            } else {
                item
            }
            launchExternalPlayerDirect(playable, packageName)
        }
    }

    fun playInBuiltInPlayer(item: MediaItemEntity) {
        resolveAndPlayBuiltIn(item)
    }

    fun openExternalPlayerChooser(item: MediaItemEntity) {
        refreshExternalPlayers()
        localState.update { it.copy(externalChooserItem = item) }
    }

    fun dismissExternalChooser() {
        localState.update { it.copy(externalChooserItem = null) }
    }

    fun launchExternalPlayer(item: MediaItemEntity, packageName: String?) {
        resolveAndLaunchExternal(item, packageName)
    }

    private fun launchExternalPlayerDirect(item: MediaItemEntity, packageName: String?) {
        val result = ExternalPlayerLauncher.launchExternalPlayer(
            context = getApplication(),
            item = item,
            preferredPackage = packageName
        )
        localState.update {
            it.copy(
                externalChooserItem = null,
                activePlayerItem = null,
                statusMessage = result.fold(
                    onSuccess = { msg -> msg },
                    onFailure = { err -> "Could not launch external player: ${err.localizedMessage ?: "No video app found"}" }
                )
            )
        }
        viewModelScope.launch {
            repository.updatePlaybackProgress(
                itemId = item.id,
                positionMs = item.lastPositionMs,
                durationMs = item.durationMs
            )
        }
    }

    // --- TV Remote Channel Zapping & Episode Switching ---

    fun zapLiveChannel(delta: Int): MediaItemEntity? {
        val state = uiState.value
        val current = state.activePlayerItem ?: return null
        val unlockedLive = state.liveItems.filterNot { isItemLocked(it, state) }
        val hiddenGroups = state.settings.hiddenCategories
        val visiblePool = if (hiddenGroups.isNotEmpty()) {
            unlockedLive.filterNot { it.groupTitle in hiddenGroups }.takeIf { it.size > 1 } ?: unlockedLive
        } else {
            unlockedLive
        }
        if (visiblePool.size <= 1) return null

        val idx = visiblePool.indexOfFirst { it.id == current.id }
        val nextIdx = if (idx == -1) 0 else (idx + delta).mod(visiblePool.size)
        val nextChannel = visiblePool[nextIdx]
        resolveAndPlayBuiltIn(nextChannel)
        return nextChannel
    }

    fun selectLiveChannelFromGuide(channel: MediaItemEntity) {
        val state = uiState.value
        if (isItemLocked(channel, state)) {
            promptPinFor(
                title = "PIN Required to Play",
                subtitle = "Unlock parental controls to play \"${channel.title}\".",
                action = PinAction.PlayMedia(channel, forceExternal = false, startFromBeginning = false)
            )
            return
        }
        resolveAndPlayBuiltIn(channel)
    }

    fun toggleLastLiveChannel(): MediaItemEntity? {
        val state = uiState.value
        val prev = state.previousLiveChannel ?: return null
        if (isItemLocked(prev, state)) return null
        resolveAndPlayBuiltIn(prev)
        return prev
    }

    fun zapToChannelNumber(channelNumber: Int): MediaItemEntity? {
        val state = uiState.value
        val target = state.liveItems.firstOrNull {
            it.channelNumber == channelNumber && !isItemLocked(it, state)
        } ?: return null
        resolveAndPlayBuiltIn(target)
        return target
    }

    fun switchSeriesEpisode(delta: Int): MediaItemEntity? {
        val state = uiState.value
        val current = state.activePlayerItem ?: return null
        if (current.contentType != ContentType.SERIES || current.seriesName.isBlank()) return null

        val series = state.seriesGroups.firstOrNull { it.seriesName == current.seriesName } ?: return null
        val episodes = series.episodes
        val idx = episodes.indexOfFirst { it.id == current.id }
        val nextIdx = idx + delta
        if (idx == -1 || nextIdx !in episodes.indices) return null

        val nextEp = episodes[nextIdx]
        resolveAndPlayBuiltIn(nextEp)
        return nextEp
    }

    fun closePlayer() {
        activePlayResolveJob?.cancel()
        localState.update { it.copy(activePlayerItem = null, isResolvingStream = false) }
    }

    private var lastSavedProgressItemId: Long = -1L
    private var lastSavedProgressPosMs: Long = -1L
    private var lastSavedProgressAtMs: Long = 0L

    fun savePlaybackProgress(itemId: Long, positionMs: Long, durationMs: Long) {
        val nowMs = System.currentTimeMillis()
        val isDuplicate = itemId == lastSavedProgressItemId &&
            kotlin.math.abs(positionMs - lastSavedProgressPosMs) < 3_000L &&
            nowMs - lastSavedProgressAtMs < 4_000L
        if (isDuplicate) return

        lastSavedProgressItemId = itemId
        lastSavedProgressPosMs = positionMs
        lastSavedProgressAtMs = nowMs
        viewModelScope.launch {
            repository.updatePlaybackProgress(itemId, positionMs, durationMs)
        }
    }

    fun toggleWatchlist(item: MediaItemEntity) {
        viewModelScope.launch {
            repository.toggleWatchlist(item)
            val added = !item.isInWatchlist
            val label = if (item.contentType == ContentType.SERIES && item.seriesName.isNotBlank()) {
                item.seriesName
            } else {
                item.title
            }
            localState.update {
                it.copy(
                    statusMessage = if (added) "Added \"$label\" to My List" else "Removed \"$label\" from My List"
                )
            }
        }
    }

    fun toggleSeriesWatchlist(series: SeriesGroup) {
        viewModelScope.launch {
            repository.toggleSeriesWatchlist(series.seriesName, series.isInWatchlist)
            localState.update {
                it.copy(
                    statusMessage = if (!series.isInWatchlist) {
                        "Added \"${series.seriesName}\" to My List"
                    } else {
                        "Removed \"${series.seriesName}\" from My List"
                    }
                )
            }
        }
    }

    // --- Playlist & Stalker Portal Operations ---

    private fun updateSyncProgress(fraction: Float, stage: String, stepIndex: Int) {
        localState.update { state ->
            val current = state.sourceSyncProgress ?: return@update state
            state.copy(sourceSyncProgress = current.advanceTo(fraction, stage, stepIndex))
        }
    }

    fun importM3uUrl(name: String, url: String) {
        viewModelScope.launch {
            val label = name.trim().ifBlank { runCatching { Uri.parse(url.trim()).host }.getOrNull().orEmpty().ifBlank { "M3U Playlist" } }
            localState.update {
                it.copy(
                    isImportingPlaylist = true,
                    sourceSyncProgress = SourceSyncProgress.starting(label, isMacPortal = false),
                    statusMessage = null
                )
            }
            val result = repository.importPlaylistFromUrl(name, url) { fraction, stage, step ->
                updateSyncProgress(fraction, stage, step)
            }
            localState.update {
                it.copy(
                    isImportingPlaylist = false,
                    sourceSyncProgress = null,
                    statusMessage = result.fold(
                        onSuccess = { count -> "Loaded $count streams from M3U playlist!" },
                        onFailure = { err -> err.localizedMessage ?: "Failed to load M3U URL." }
                    )
                )
            }
        }
    }

    fun importStalkerPortal(
        name: String,
        portalUrl: String,
        macAddress: String,
        serialNumber: String = "",
        deviceId1: String = "",
        deviceId2: String = ""
    ) {
        viewModelScope.launch {
            val label = name.trim().ifBlank { runCatching { Uri.parse(portalUrl.trim()).host }.getOrNull().orEmpty().ifBlank { "MAC Portal" } }
            localState.update {
                it.copy(
                    isImportingPlaylist = true,
                    sourceSyncProgress = SourceSyncProgress.starting(label, isMacPortal = true),
                    statusMessage = null
                )
            }
            val result = repository.importStalkerPortal(
                name = name,
                portalUrl = portalUrl,
                rawMacAddress = macAddress,
                serialNumber = serialNumber,
                deviceId1 = deviceId1,
                deviceId2 = deviceId2
            ) { fraction, stage, step ->
                updateSyncProgress(fraction, stage, step)
            }
            localState.update {
                it.copy(
                    isImportingPlaylist = false,
                    sourceSyncProgress = null,
                    statusMessage = result.fold(
                        onSuccess = { summary -> "Connected MAC Portal · ${summary.formatBreakdown()}" },
                        onFailure = { err -> err.localizedMessage ?: "Failed to connect Stalker Portal." }
                    )
                )
            }
        }
    }

    fun importM3uRawText(name: String, rawText: String) {
        viewModelScope.launch {
            localState.update {
                it.copy(
                    isImportingPlaylist = true,
                    sourceSyncProgress = SourceSyncProgress.starting(name.ifBlank { "Pasted M3U" }, isMacPortal = false),
                    statusMessage = null
                )
            }
            val result = repository.importPlaylistFromRawText(name, rawText) { fraction, stage, step ->
                updateSyncProgress(fraction, stage, step)
            }
            localState.update {
                it.copy(
                    isImportingPlaylist = false,
                    sourceSyncProgress = null,
                    statusMessage = result.fold(
                        onSuccess = { count -> "Imported $count streams from pasted M3U!" },
                        onFailure = { err -> err.localizedMessage ?: "Failed to parse M3U text." }
                    )
                )
            }
        }
    }

    fun importM3uFile(uri: Uri) {
        viewModelScope.launch {
            localState.update {
                it.copy(
                    isImportingPlaylist = true,
                    sourceSyncProgress = SourceSyncProgress.starting("Local M3U File", isMacPortal = false),
                    statusMessage = null
                )
            }
            val result = repository.importPlaylistFromUri(uri) { fraction, stage, step ->
                updateSyncProgress(fraction, stage, step)
            }
            localState.update {
                it.copy(
                    isImportingPlaylist = false,
                    sourceSyncProgress = null,
                    statusMessage = result.fold(
                        onSuccess = { count -> "Imported $count streams from local M3U file!" },
                        onFailure = { err -> err.localizedMessage ?: "Failed to read M3U file." }
                    )
                )
            }
        }
    }

    fun refreshPlaylist(playlistId: Long) {
        viewModelScope.launch {
            val target = uiState.value.playlists.firstOrNull { it.id == playlistId }
            val isMac = target?.sourceType == PlaylistSourceType.STALKER_PORTAL
            localState.update {
                it.copy(
                    isImportingPlaylist = true,
                    sourceSyncProgress = SourceSyncProgress.starting(
                        sourceName = target?.name ?: "Source",
                        isMacPortal = isMac,
                        refreshingPlaylistId = playlistId
                    )
                )
            }
            val result = repository.refreshPlaylist(playlistId) { fraction, stage, step ->
                updateSyncProgress(fraction, stage, step)
            }
            localState.update {
                it.copy(
                    isImportingPlaylist = false,
                    sourceSyncProgress = null,
                    statusMessage = result.fold(
                        onSuccess = { summary -> "Source refreshed · ${summary.formatBreakdown()}" },
                        onFailure = { err -> err.localizedMessage ?: "Could not refresh source." }
                    )
                )
            }
        }
    }

    fun setPlaylistActive(playlistId: Long, active: Boolean) {
        viewModelScope.launch {
            repository.setPlaylistActive(playlistId, active)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            localState.update { it.copy(statusMessage = "Source removed.") }
        }
    }

    // --- MAC Portal Export to M3U & Phone QR Credential Sync ---

    fun exportMacPortalToM3u(
        playlistId: Long,
        targetUri: Uri?,
        includeLive: Boolean = true,
        includeMovies: Boolean = true,
        includeSeries: Boolean = true
    ) {
        viewModelScope.launch {
            localState.update {
                it.copy(
                    isExportingM3u = true,
                    exportProgressText = "Authenticating with MAC portal…",
                    statusMessage = null
                )
            }
            val result = repository.exportPlaylistToM3u(
                playlistId = playlistId,
                targetUri = targetUri,
                includeLive = includeLive,
                includeMovies = includeMovies,
                includeSeries = includeSeries,
                onProgress = { progress ->
                    localState.update { it.copy(exportProgressText = progress) }
                }
            )
            localState.update { state ->
                result.fold(
                    onSuccess = { summary ->
                        val msg = "Exported ${summary.totalCount} playable entries " +
                            "(Live: ${summary.liveCount}, Movies: ${summary.movieCount}, Series: ${summary.seriesCount}) " +
                            "to ${summary.savedLocation}"
                        state.copy(
                            isExportingM3u = false,
                            exportProgressText = null,
                            lastExportSummary = msg,
                            statusMessage = msg
                        )
                    },
                    onFailure = { err ->
                        state.copy(
                            isExportingM3u = false,
                            exportProgressText = null,
                            statusMessage = err.localizedMessage ?: "Failed to export MAC portal to M3U."
                        )
                    }
                )
            }
        }
    }

    fun startQrPhoneSync() {
        phoneSyncServer.start { synced ->
            viewModelScope.launch {
                localState.update {
                    it.copy(
                        syncedPhoneCredentialsDraft = synced,
                        statusMessage = when {
                            synced.isM3uLink && synced.autoConnect ->
                                "M3U link received from phone — loading playlist…"
                            synced.isM3uLink ->
                                "M3U link received from phone and filled into M3U form."
                            synced.autoConnect ->
                                "MAC credentials received from phone — connecting Stalker Portal…"
                            else ->
                                "MAC credentials received from phone and filled into Stalker form."
                        }
                    )
                }
                if (synced.autoConnect) {
                    if (synced.isM3uLink) {
                        importM3uUrl(name = synced.name, url = synced.m3uUrl)
                    } else {
                        importStalkerPortal(
                            name = synced.name,
                            portalUrl = synced.portalUrl,
                            macAddress = synced.macAddress,
                            serialNumber = synced.serialNumber,
                            deviceId1 = synced.deviceId1,
                            deviceId2 = synced.deviceId2
                        )
                    }
                } else {
                    navigateTo(AppDestination.PLAYLISTS)
                }
            }
        }
    }

    fun stopQrPhoneSync() {
        phoneSyncServer.stop()
    }

    fun consumeSyncedPhoneCredentialsDraft() {
        localState.update { it.copy(syncedPhoneCredentialsDraft = null) }
    }

    override fun onCleared() {
        super.onCleared()
        phoneSyncServer.stop()
    }

    // --- Settings & Parental Controls ---

    fun startSetPinFlow() {
        localState.update {
            it.copy(
                pinPrompt = PinPromptState(
                    title = "Set 4-Digit Parental PIN",
                    subtitle = "Choose a 4-digit PIN to protect restricted categories and Kids Mode.",
                    isSettingNewPin = true
                )
            )
        }
    }

    fun requestToggleParental(targetEnabled: Boolean) {
        val settings = uiState.value.settings
        if (targetEnabled) {
            if (!settings.hasPinConfigured) {
                startSetPinFlow()
            } else {
                viewModelScope.launch {
                    repository.setParentalEnabled(true)
                    localState.update {
                        it.copy(
                            isParentalSessionUnlocked = false,
                            statusMessage = "Parental Controls enabled."
                        )
                    }
                }
            }
        } else {
            if (settings.hasPinConfigured && !uiState.value.isParentalSessionUnlocked) {
                promptPinFor(
                    title = "Verify PIN",
                    subtitle = "Enter your 4-digit PIN to disable Parental Controls.",
                    action = PinAction.DisableParental
                )
            } else {
                viewModelScope.launch {
                    repository.setParentalEnabled(false)
                    localState.update { it.copy(statusMessage = "Parental Controls disabled.") }
                }
            }
        }
    }

    fun requestToggleKidsMode() {
        val current = uiState.value
        val settings = current.settings
        if (!settings.kidsModeEnabled) {
            if (!settings.hasPinConfigured) {
                startSetPinFlow()
            } else {
                viewModelScope.launch {
                    repository.setKidsMode(true)
                    localState.update {
                        it.copy(
                            isParentalSessionUnlocked = false,
                            statusMessage = "Kids Safe Mode activated."
                        )
                    }
                }
            }
        } else {
            if (settings.hasPinConfigured && !current.isParentalSessionUnlocked) {
                promptPinFor(
                    title = "Exit Kids Safe Mode",
                    subtitle = "Enter your 4-digit PIN to leave Kids Safe Mode.",
                    action = PinAction.ToggleKidsMode
                )
            } else {
                viewModelScope.launch {
                    repository.setKidsMode(false)
                    localState.update { it.copy(statusMessage = "Kids Safe Mode turned off.") }
                }
            }
        }
    }

    fun requestToggleGroupLock(group: String) {
        val current = uiState.value
        val settings = current.settings
        if (!settings.hasPinConfigured) {
            startSetPinFlow()
            return
        }
        val currentlyLocked = group in settings.lockedGroups
        if (currentlyLocked && settings.parentalEnabled && !current.isParentalSessionUnlocked) {
            promptPinFor(
                title = "Unlock Category",
                subtitle = "Enter PIN to remove parental lock from \"$group\".",
                action = PinAction.ToggleLockGroup(group)
            )
        } else {
            viewModelScope.launch {
                repository.toggleGroupLocked(group)
                if (!settings.parentalEnabled) {
                    repository.setParentalEnabled(true)
                }
            }
        }
    }

    fun requestUnlockOrRelockSession() {
        val current = uiState.value
        if (current.isParentalSessionUnlocked) {
            localState.update {
                it.copy(
                    isParentalSessionUnlocked = false,
                    statusMessage = "Parental Lock re-engaged."
                )
            }
        } else {
            promptPinFor(
                title = "Unlock Session",
                subtitle = "Enter your 4-digit PIN to temporarily unlock restricted titles.",
                action = PinAction.UnlockSession
            )
        }
    }

    private fun promptPinFor(title: String, subtitle: String, action: PinAction) {
        localState.update {
            it.copy(
                pinPrompt = PinPromptState(
                    title = title,
                    subtitle = subtitle,
                    isSettingNewPin = false,
                    pendingAction = action,
                    errorMessage = null
                )
            )
        }
    }

    fun submitPin(pin: String) {
        val prompt = localState.value.pinPrompt ?: return
        if (prompt.isSettingNewPin) {
            viewModelScope.launch {
                repository.setParentalPin(pin, enabled = true)
                localState.update {
                    it.copy(
                        pinPrompt = null,
                        isParentalSessionUnlocked = false,
                        statusMessage = "Parental PIN saved and protection enabled."
                    )
                }
            }
            return
        }

        val valid = repository.verifyPin(pin, uiState.value.settings.parentalPinHash)
        if (!valid) {
            localState.update {
                it.copy(pinPrompt = prompt.copy(errorMessage = "Incorrect PIN. Please try again."))
            }
            return
        }

        localState.update { it.copy(pinPrompt = null, isParentalSessionUnlocked = true) }
        when (val action = prompt.pendingAction) {
            is PinAction.PlayMedia -> executePlay(action.item, action.forceExternal, action.startFromBeginning)
            is PinAction.OpenDetail -> localState.update { it.copy(selectedDetailItemId = action.item.id) }
            is PinAction.OpenSeries -> openSeriesAndFetchEpisodesIfNeeded(action.series)
            PinAction.UnlockSession -> localState.update { it.copy(statusMessage = "Session unlocked.") }
            PinAction.DisableParental -> viewModelScope.launch {
                repository.setParentalEnabled(false)
                localState.update { it.copy(statusMessage = "Parental Controls disabled.") }
            }

            PinAction.ToggleKidsMode -> viewModelScope.launch {
                repository.setKidsMode(false)
                localState.update { it.copy(statusMessage = "Kids Safe Mode turned off.") }
            }

            is PinAction.ToggleLockGroup -> viewModelScope.launch {
                repository.toggleGroupLocked(action.group)
            }

            is PinAction.SelectProfile -> applyProfileSelection(action.profile)

            null -> Unit
        }
    }

    fun dismissPinPrompt() {
        localState.update { it.copy(pinPrompt = null) }
    }

    fun setPlayerMode(mode: PlayerMode) {
        viewModelScope.launch { repository.setPlayerMode(mode) }
    }

    fun setPreferredExternalPackage(pkg: String) {
        viewModelScope.launch { repository.setPreferredExternalPackage(pkg) }
    }

    fun setProfileName(name: String) {
        viewModelScope.launch { repository.setProfileName(name) }
    }

    // --- Favorite Channels, Category Groups Manager & Auto-Play Next Episode ---

    fun toggleFavoriteChannel(item: MediaItemEntity) {
        viewModelScope.launch {
            val added = settingsStore.toggleFavoriteChannel(item.favoriteChannelKey())
            localState.update {
                it.copy(
                    statusMessage = if (added) {
                        "★ Added \"${item.title}\" to Favorite Channels"
                    } else {
                        "Removed \"${item.title}\" from Favorite Channels"
                    }
                )
            }
        }
    }

    fun openCategoryManager() {
        localState.update { it.copy(showCategoryManager = true) }
    }

    fun closeCategoryManager() {
        localState.update { it.copy(showCategoryManager = false) }
    }

    fun toggleCategoryHidden(category: String) {
        viewModelScope.launch {
            settingsStore.toggleHiddenCategory(category)
            localState.update { state ->
                if (state.selectedCategoryFilter == category) {
                    state.copy(selectedCategoryFilter = null)
                } else {
                    state
                }
            }
        }
    }

    fun showAllCategories(categories: List<String>) {
        viewModelScope.launch {
            if (categories.isEmpty()) {
                settingsStore.updateHiddenCategories { emptySet() }
            } else {
                val removeSet = categories.toSet()
                settingsStore.updateHiddenCategories { current -> current - removeSet }
            }
            localState.update { it.copy(statusMessage = "All category groups are now visible.") }
        }
    }

    fun hideAllExceptPinnedCategories(allCategories: List<String>) {
        val pinned = uiState.value.settings.pinnedCategories.toSet()
        if (pinned.isEmpty()) {
            localState.update { it.copy(statusMessage = "Pin at least one category first to keep it visible.") }
            return
        }
        viewModelScope.launch {
            val toHide = allCategories.filterNot { it in pinned }.toSet()
            settingsStore.updateHiddenCategories { current -> current + toHide }
            localState.update { state ->
                val clearFilter = state.selectedCategoryFilter != null && state.selectedCategoryFilter in toHide
                state.copy(
                    selectedCategoryFilter = if (clearFilter) null else state.selectedCategoryFilter,
                    statusMessage = "Showing only ${pinned.size} pinned category groups."
                )
            }
        }
    }

    fun toggleCategoryPinned(category: String) {
        viewModelScope.launch {
            settingsStore.togglePinnedCategory(category)
        }
    }

    fun movePinnedCategory(category: String, delta: Int) {
        viewModelScope.launch {
            settingsStore.movePinnedCategory(category, delta)
        }
    }

    fun resetCategoryPreferences() {
        viewModelScope.launch {
            settingsStore.resetCategoryPreferences()
            localState.update {
                it.copy(
                    selectedCategoryFilter = null,
                    statusMessage = "Category visibility and pin order reset to default."
                )
            }
        }
    }

    fun setAutoPlayNextEpisode(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setAutoPlayNextEpisode(enabled)
            localState.update {
                it.copy(
                    statusMessage = if (enabled) {
                        "Auto-Play Next Episode enabled."
                    } else {
                        "Auto-Play Next Episode turned off."
                    }
                )
            }
        }
    }

    // --- Auto-Refresh Sources & Settings Backup / Restore ---

    fun setAutoRefreshIntervalHours(hours: Int) {
        viewModelScope.launch {
            repository.setAutoRefreshIntervalHours(hours)
            val label = AutoRefreshPolicy.labelForHours(hours)
            localState.update {
                it.copy(
                    statusMessage = if (hours <= 0) {
                        "Automatic source refresh turned off."
                    } else {
                        "Auto-refresh sources set to $label."
                    }
                )
            }
        }
    }

    fun exportBackup(targetUri: Uri?) {
        viewModelScope.launch {
            localState.update { it.copy(isBackingUpOrRestoring = true, statusMessage = null) }
            val result = repository.exportBackupToJson(targetUri)
            localState.update { state ->
                result.fold(
                    onSuccess = { summary ->
                        val msg = "Backup saved (${summary.playlistCount} sources, ${summary.favoriteCount} favorites, " +
                            "${summary.pinnedGroupsCount} pinned groups) to ${summary.savedLocation}"
                        state.copy(
                            isBackingUpOrRestoring = false,
                            lastBackupSummary = msg,
                            statusMessage = msg
                        )
                    },
                    onFailure = { err ->
                        state.copy(
                            isBackingUpOrRestoring = false,
                            statusMessage = err.localizedMessage ?: "Failed to export backup."
                        )
                    }
                )
            }
        }
    }

    fun restoreBackup(uri: Uri) {
        viewModelScope.launch {
            localState.update { it.copy(isBackingUpOrRestoring = true, statusMessage = null) }
            val result = repository.restoreBackupFromUri(uri)
            result.fold(
                onSuccess = { summary ->
                    val syncNote = if (summary.newlyAddedPlaylistIds.isNotEmpty()) {
                        " Syncing ${summary.newlyAddedPlaylistIds.size} restored source(s) in background…"
                    } else {
                        ""
                    }
                    val msg = "Restored ${summary.addedPlaylists} new source(s) " +
                        "(${summary.existingPlaylists} existing), ${summary.restoredFavorites} favorites, " +
                        "${summary.restoredPinnedGroups} pinned & ${summary.restoredHiddenGroups} hidden groups.$syncNote"
                    localState.update {
                        it.copy(
                            isBackingUpOrRestoring = false,
                            lastBackupSummary = msg,
                            statusMessage = msg
                        )
                    }
                    // Automatically sync newly restored portals/M3U sources in background
                    summary.newlyAddedPlaylistIds.forEach { playlistId ->
                        launch {
                            runCatching { repository.refreshPlaylist(playlistId) }
                        }
                    }
                },
                onFailure = { err ->
                    localState.update {
                        it.copy(
                            isBackingUpOrRestoring = false,
                            statusMessage = err.localizedMessage ?: "Failed to restore backup file."
                        )
                    }
                }
            )
        }
    }

    private fun buildSeriesGroups(episodes: List<MediaItemEntity>): List<SeriesGroup> {
        return CatalogPriority.sortSeriesKannadaFirst(
            episodes
                .groupBy { it.seriesName.ifBlank { it.title } }
                .map { (name, eps) ->
                    val sorted = eps.sortedWith(compareBy<MediaItemEntity> { it.seasonNumber }.thenBy { it.episodeNumber })
                    val first = sorted.first()
                    SeriesGroup(
                        seriesName = name,
                        groupTitle = first.groupTitle,
                        posterUrl = sorted.firstOrNull { it.logoUrl.isNotBlank() }?.logoUrl ?: "",
                        year = first.year,
                        ratingLabel = first.ratingLabel,
                        description = first.description,
                        isAdult = sorted.any { it.isAdult },
                        isInWatchlist = sorted.any { it.isInWatchlist },
                        playlistId = first.playlistId,
                        stalkerSeriesId = first.stalkerMovieId,
                        episodes = sorted
                    )
                }
        )
    }

    // --- JioTV Account OTP Login, Channel Guide Sync & Logout ---

    fun openJioTvLoginDialog() {
        val currentSession = uiState.value.jioTvSession
        localState.update {
            it.copy(
                showJioTvLoginDialog = true,
                jioTvError = null,
                jioTvBusy = false,
                jioTvLoginStep = if (currentSession.isLoggedIn) {
                    JioTvLoginStep.SIGNED_IN
                } else {
                    JioTvLoginStep.PHONE_ENTRY
                },
                jioTvPendingMobile = currentSession.mobileNumber.ifBlank { it.jioTvPendingMobile }
            )
        }
    }

    fun dismissJioTvLoginDialog() {
        localState.update {
            it.copy(
                showJioTvLoginDialog = false,
                jioTvBusy = false,
                jioTvError = null
            )
        }
    }

    fun dismissJioTvPlaybackError() {
        localState.update { it.copy(jioTvPlaybackError = null) }
    }

    fun retryJioTvPlaybackError() {
        val item = localState.value.jioTvPlaybackError?.item ?: return
        localState.update { it.copy(jioTvPlaybackError = null) }
        resolveAndPlayBuiltIn(item, forceRefresh = true)
    }

    fun playNextWorkingJioChannel() {
        val failedId = localState.value.jioTvPlaybackError?.item?.stalkerMovieId.orEmpty()
        val next = JioTvAvailabilityHelper.findNextWorkingJioChannel(
            channels = uiState.value.jioTvLiveChannels,
            excludeChannelId = failedId,
            availability = localState.value.jioTvAvailability
        )
        localState.update { it.copy(jioTvPlaybackError = null) }
        if (next != null) {
            resolveAndPlayBuiltIn(next, forceRefresh = false)
        } else {
            localState.update {
                it.copy(statusMessage = "No verified live JioTV channel available yet. Scanning guide…")
            }
            startJioTvAvailabilityCheck(forceRestart = true)
        }
    }

    fun toggleHideUnavailableJioChannels() {
        localState.update { state ->
            val nextHide = !state.jioTvAvailability.hideUnavailable
            state.copy(
                jioTvAvailability = state.jioTvAvailability.copy(hideUnavailable = nextHide),
                statusMessage = if (nextHide) {
                    "Hiding offline JioTV channels."
                } else {
                    "Showing all JioTV channels (including offline)."
                }
            )
        }
    }

    /**
     * Vistaar-style background JioTV channel availability scanner (`Checking X/N`).
     * Concurrently probes JioTV channel streams via lightweight geturl + manifest checks so
     * dead HTTP 404/451 streams are filtered out and verified playable channels float to the top.
     */
    fun startJioTvAvailabilityCheck(forceRestart: Boolean = false) {
        val session = uiState.value.jioTvSession
        val jioChannels = uiState.value.jioTvLiveChannels
        if (!session.isLoggedIn || jioChannels.isEmpty()) return

        val signature = "${session.mobileNumber}:${jioChannels.size}:${jioChannels.firstOrNull()?.stalkerMovieId}"
        val currentAvail = localState.value.jioTvAvailability
        if (!forceRestart) {
            if (jioTvCheckJob?.isActive == true && lastCheckedJioSignature == signature) return
            if (lastCheckedJioSignature == signature && currentAvail.checkedCount >= jioChannels.size && currentAvail.totalCount == jioChannels.size) {
                return
            }
        }

        jioTvCheckJob?.cancel()
        lastCheckedJioSignature = signature

        val initialPlayable = if (forceRestart) emptySet() else currentAvail.playableChannelIds
        val initialUnavailable = if (forceRestart) emptySet() else currentAvail.unavailableChannelIds
        val alreadyChecked = if (forceRestart) emptySet() else (initialPlayable + initialUnavailable)

        val queue = JioTvAvailabilityHelper.buildCheckQueue(jioChannels, alreadyChecked)
        val total = jioChannels.mapNotNull { it.stalkerMovieId.trim().takeIf { id -> id.isNotBlank() } }.distinct().size
        if (queue.isEmpty() || total == 0) {
            localState.update { state ->
                state.copy(
                    jioTvAvailability = state.jioTvAvailability.copy(
                        isChecking = false,
                        checkedCount = total,
                        totalCount = total
                    )
                )
            }
            return
        }

        localState.update { state ->
            state.copy(
                jioTvAvailability = state.jioTvAvailability.copy(
                    isChecking = true,
                    checkedCount = alreadyChecked.size.coerceAtMost(total),
                    totalCount = total,
                    playableChannelIds = initialPlayable,
                    unavailableChannelIds = initialUnavailable,
                    isGeoBlocked = false
                )
            )
        }

        jioTvCheckJob = viewModelScope.launch(Dispatchers.IO) {
            val channelQueue = Channel<String>(Channel.UNLIMITED)
            queue.forEach { channelQueue.trySend(it) }
            channelQueue.close()

            val playableSync = Collections.synchronizedSet(LinkedHashSet(initialPlayable))
            val unavailableSync = Collections.synchronizedSet(LinkedHashSet(initialUnavailable))
            val completedCount = AtomicInteger(alreadyChecked.size)
            val consecutiveGeoBlocked = AtomicInteger(0)
            val geoBlockedAbort = AtomicBoolean(false)
            val authRefreshedOnce = AtomicBoolean(false)

            val workers = List(6) {
                launch {
                    for (channelId in channelQueue) {
                        if (geoBlockedAbort.get()) break
                        var status = repository.quickCheckJioChannel(channelId)
                        if (status is JioChannelAvailabilityStatus.AuthExpired &&
                            authRefreshedOnce.compareAndSet(false, true)
                        ) {
                            if (repository.refreshJioTvSessionIfNeeded()) {
                                status = repository.quickCheckJioChannel(channelId)
                            }
                        }

                        when (status) {
                            is JioChannelAvailabilityStatus.Playable -> {
                                playableSync.add(channelId)
                                unavailableSync.remove(channelId)
                                consecutiveGeoBlocked.set(0)
                            }
                            is JioChannelAvailabilityStatus.Unavailable -> {
                                unavailableSync.add(channelId)
                                playableSync.remove(channelId)
                                consecutiveGeoBlocked.set(0)
                            }
                            is JioChannelAvailabilityStatus.GeoBlocked -> {
                                // Do NOT blacklist geo-blocked channels as offline — they are live
                                // channels blocked only because this device/emulator IP is outside India.
                                if (consecutiveGeoBlocked.incrementAndGet() >= 6 && playableSync.isEmpty()) {
                                    geoBlockedAbort.set(true)
                                }
                            }
                            is JioChannelAvailabilityStatus.AuthExpired,
                            is JioChannelAvailabilityStatus.TransientError -> {
                                // Leave unchecked so transient hiccups don't hide a live channel
                            }
                        }

                        val doneNow = completedCount.incrementAndGet().coerceAtMost(total)
                        if (doneNow <= 12 || doneNow % 5 == 0 || geoBlockedAbort.get()) {
                            val playableSnapshot = synchronized(playableSync) { LinkedHashSet(playableSync) }
                            val unavailableSnapshot = synchronized(unavailableSync) { LinkedHashSet(unavailableSync) }
                            val abortedGeo = geoBlockedAbort.get()
                            localState.update { state ->
                                state.copy(
                                    jioTvAvailability = state.jioTvAvailability.copy(
                                        isChecking = !abortedGeo,
                                        checkedCount = doneNow,
                                        totalCount = total,
                                        playableChannelIds = playableSnapshot,
                                        unavailableChannelIds = unavailableSnapshot,
                                        isGeoBlocked = abortedGeo
                                    )
                                )
                            }
                        }
                    }
                }
            }

            workers.joinAll()

            val finalPlayable = synchronized(playableSync) { LinkedHashSet(playableSync) }
            val finalUnavailable = synchronized(unavailableSync) { LinkedHashSet(unavailableSync) }
            val finalGeo = geoBlockedAbort.get()
            localState.update { state ->
                state.copy(
                    jioTvAvailability = state.jioTvAvailability.copy(
                        isChecking = false,
                        checkedCount = if (finalGeo) completedCount.get().coerceAtMost(total) else total,
                        totalCount = total,
                        playableChannelIds = finalPlayable,
                        unavailableChannelIds = finalUnavailable,
                        isGeoBlocked = finalGeo
                    )
                )
            }
        }
    }

    fun resetJioTvLoginToPhoneEntry() {
        localState.update {
            it.copy(
                jioTvLoginStep = JioTvLoginStep.PHONE_ENTRY,
                jioTvError = null
            )
        }
    }

    fun sendJioTvOtp(rawMobileNumber: String) {
        val normalized = JioTvMetadata.normalizeIndianMobile(rawMobileNumber)
        if (!JioTvMetadata.isValidIndianMobile(normalized)) {
            localState.update {
                it.copy(jioTvError = "Enter a valid 10-digit Jio mobile number (starts with 6–9).")
            }
            return
        }
        viewModelScope.launch {
            localState.update {
                it.copy(
                    jioTvBusy = true,
                    jioTvError = null,
                    jioTvPendingMobile = normalized
                )
            }
            val result = repository.sendJioTvOtp(normalized)
            result.fold(
                onSuccess = {
                    localState.update {
                        it.copy(
                            jioTvBusy = false,
                            jioTvError = null,
                            jioTvLoginStep = JioTvLoginStep.OTP_VERIFICATION
                        )
                    }
                },
                onFailure = { err ->
                    localState.update {
                        it.copy(
                            jioTvBusy = false,
                            jioTvError = err.localizedMessage ?: "Failed to send OTP to +91 $normalized."
                        )
                    }
                }
            )
        }
    }

    fun verifyJioTvOtp(rawOtp: String) {
        val mobile = localState.value.jioTvPendingMobile
        val cleanOtp = rawOtp.filter { it.isDigit() }
        if (!JioTvMetadata.isValidOtp(cleanOtp)) {
            localState.update { it.copy(jioTvError = "Enter the 6-digit OTP received via SMS.") }
            return
        }
        viewModelScope.launch {
            localState.update {
                it.copy(
                    jioTvBusy = true,
                    jioTvError = null,
                    isImportingPlaylist = true,
                    sourceSyncProgress = SourceSyncProgress.starting("JioTV Live", isMacPortal = false)
                )
            }
            val result = repository.verifyJioTvOtpAndSync(mobile, cleanOtp) { fraction, stage, step ->
                updateSyncProgress(fraction, stage, step)
            }
            result.fold(
                onSuccess = { count ->
                    lastCheckedJioSignature = ""
                    localState.update {
                        it.copy(
                            jioTvBusy = false,
                            jioTvError = null,
                            jioTvLoginStep = JioTvLoginStep.SIGNED_IN,
                            showJioTvLoginDialog = false,
                            isImportingPlaylist = false,
                            sourceSyncProgress = null,
                            statusMessage = "JioTV connected · Loaded $count live channels!"
                        )
                    }
                    viewModelScope.launch {
                        delay(700L)
                        startJioTvAvailabilityCheck(forceRestart = true)
                    }
                },
                onFailure = { err ->
                    val step = if (err is JioDeviceLimitException) {
                        JioTvLoginStep.DEVICE_LIMIT_REACHED
                    } else {
                        JioTvLoginStep.OTP_VERIFICATION
                    }
                    localState.update {
                        it.copy(
                            jioTvBusy = false,
                            jioTvLoginStep = step,
                            jioTvError = err.localizedMessage ?: "OTP verification failed.",
                            isImportingPlaylist = false,
                            sourceSyncProgress = null
                        )
                    }
                }
            )
        }
    }

    fun syncJioTvChannels() {
        viewModelScope.launch {
            localState.update {
                it.copy(
                    jioTvBusy = true,
                    jioTvError = null,
                    isImportingPlaylist = true,
                    sourceSyncProgress = SourceSyncProgress.starting("JioTV Live", isMacPortal = false)
                )
            }
            val result = repository.syncJioTvChannels { fraction, stage, step ->
                updateSyncProgress(fraction, stage, step)
            }
            result.fold(
                onSuccess = { count ->
                    lastCheckedJioSignature = ""
                    localState.update {
                        it.copy(
                            jioTvBusy = false,
                            isImportingPlaylist = false,
                            sourceSyncProgress = null,
                            statusMessage = "Synced $count JioTV live channels."
                        )
                    }
                    viewModelScope.launch {
                        delay(700L)
                        startJioTvAvailabilityCheck(forceRestart = true)
                    }
                },
                onFailure = { err ->
                    localState.update {
                        it.copy(
                            jioTvBusy = false,
                            jioTvError = err.localizedMessage ?: "Could not sync JioTV channels.",
                            isImportingPlaylist = false,
                            sourceSyncProgress = null,
                            statusMessage = err.localizedMessage ?: "Could not sync JioTV channels."
                        )
                    }
                }
            )
        }
    }

    fun logoutJioTv() {
        jioTvCheckJob?.cancel()
        jioTvCheckJob = null
        lastCheckedJioSignature = ""
        viewModelScope.launch {
            localState.update { it.copy(jioTvBusy = true, jioTvError = null) }
            repository.logoutJioTv()
            localState.update {
                it.copy(
                    jioTvBusy = false,
                    jioTvLoginStep = JioTvLoginStep.PHONE_ENTRY,
                    jioTvPendingMobile = "",
                    showJioTvLoginDialog = false,
                    jioTvAvailability = JioTvAvailabilityState(),
                    statusMessage = "Signed out of JioTV."
                )
            }
        }
    }

    // ---- GitHub Releases In-Place Auto-Update ----

    private var appUpdateJob: Job? = null

    fun saveUpdateRepo(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            viewModelScope.launch {
                val defaultSlug = GitAppUpdater.DEFAULT_UPDATE_REPO_SLUG
                repository.setUpdateRepoSlug(defaultSlug)
                repository.setSkippedUpdateTag("")
                localState.update {
                    it.copy(
                        updateState = AppUpdateState.Idle,
                        statusMessage = "Reset update repo to default: $defaultSlug"
                    )
                }
            }
            return
        }
        val slug = GitAppUpdater.parseGitHubRepoSlug(trimmed)
        if (slug == null) {
            localState.update {
                it.copy(
                    updateState = AppUpdateState.Error("Enter a valid GitHub repo (example: owner/repo or https://github.com/owner/repo)."),
                    statusMessage = "Invalid GitHub repository format."
                )
            }
            return
        }
        viewModelScope.launch {
            repository.setUpdateRepoSlug(slug)
            repository.setSkippedUpdateTag("")
            localState.update {
                it.copy(
                    updateState = AppUpdateState.Idle,
                    statusMessage = "Saved update repo: $slug"
                )
            }
        }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoCheckUpdates(enabled)
        }
    }

    fun checkForAppUpdate(
        silentIfUpToDate: Boolean = false,
        overrideRepoInput: String? = null
    ) {
        val repoRaw = (overrideRepoInput ?: uiState.value.settings.updateRepoSlug).trim()
        if (repoRaw.isEmpty()) {
            if (!silentIfUpToDate) {
                localState.update {
                    it.copy(
                        updateState = AppUpdateState.Error("Enter your GitHub repository (owner/repo) first.")
                    )
                }
            }
            return
        }
        val slug = GitAppUpdater.parseGitHubRepoSlug(repoRaw)
        if (slug == null) {
            if (!silentIfUpToDate) {
                localState.update {
                    it.copy(
                        updateState = AppUpdateState.Error("Enter a valid GitHub repo (example: owner/repo).")
                    )
                }
            }
            return
        }
        if (appUpdateJob?.isActive == true) return
        appUpdateJob = viewModelScope.launch {
            if (overrideRepoInput != null && slug != uiState.value.settings.updateRepoSlug) {
                repository.setUpdateRepoSlug(slug)
            }
            checkForAppUpdateInternal(
                repoInput = slug,
                silentIfUpToDate = silentIfUpToDate,
                respectSkippedTag = if (silentIfUpToDate) uiState.value.settings.skippedUpdateTag else ""
            )
        }
    }

    private suspend fun checkForAppUpdateInternal(
        repoInput: String,
        silentIfUpToDate: Boolean,
        respectSkippedTag: String
    ) {
        if (!silentIfUpToDate) {
            localState.update { it.copy(updateState = AppUpdateState.Checking) }
        }
        val result = GitAppUpdater.checkForUpdate(
            repoInput = repoInput,
            currentVersionName = BuildConfig.VERSION_NAME
        )
        result.fold(
            onSuccess = { release ->
                if (release == null) {
                    if (!silentIfUpToDate) {
                        localState.update {
                            it.copy(
                                updateState = AppUpdateState.UpToDate(BuildConfig.VERSION_NAME),
                                statusMessage = "You're on the latest version (v${BuildConfig.VERSION_NAME})."
                            )
                        }
                    }
                } else if (silentIfUpToDate && release.tagName == respectSkippedTag) {
                    localState.update { it.copy(updateState = AppUpdateState.Idle) }
                } else {
                    localState.update {
                        it.copy(
                            updateState = AppUpdateState.UpdateAvailable(release),
                            showUpdateDialog = true
                        )
                    }
                }
            },
            onFailure = { err ->
                if (!silentIfUpToDate) {
                    localState.update {
                        it.copy(
                            updateState = AppUpdateState.Error(
                                err.localizedMessage ?: "Unable to check for updates."
                            )
                        )
                    }
                }
            }
        )
    }

    fun downloadAndInstallUpdate(context: Context) {
        val currentState = localState.value.updateState
        val release = when (currentState) {
            is AppUpdateState.UpdateAvailable -> currentState.release
            is AppUpdateState.Error -> currentState.release
            is AppUpdateState.ReadyToInstall -> {
                installDownloadedUpdate(context)
                return
            }
            is AppUpdateState.PermissionRequired -> {
                installDownloadedUpdate(context)
                return
            }
            else -> return
        } ?: return

        if (appUpdateJob?.isActive == true) return
        val appContext = context.applicationContext
        appUpdateJob = viewModelScope.launch {
            localState.update {
                it.copy(
                    updateState = AppUpdateState.Downloading(
                        release = release,
                        progress = if (release.apkSizeBytes > 0L) 0f else -1f,
                        downloadedBytes = 0L,
                        totalBytes = release.apkSizeBytes
                    ),
                    showUpdateDialog = true
                )
            }
            val downloadResult = GitAppUpdater.downloadApk(
                release = release,
                cacheDir = appContext.cacheDir
            ) { progress, downloaded, total ->
                localState.update { state ->
                    state.copy(
                        updateState = AppUpdateState.Downloading(
                            release = release,
                            progress = progress,
                            downloadedBytes = downloaded,
                            totalBytes = total
                        )
                    )
                }
            }
            downloadResult.fold(
                onSuccess = { apkFile ->
                    if (!GitAppUpdater.canRequestPackageInstalls(appContext)) {
                        localState.update {
                            it.copy(
                                updateState = AppUpdateState.PermissionRequired(release, apkFile),
                                showUpdateDialog = true
                            )
                        }
                    } else {
                        localState.update {
                            it.copy(
                                updateState = AppUpdateState.ReadyToInstall(release, apkFile),
                                showUpdateDialog = true
                            )
                        }
                        GitAppUpdater.launchApkInstaller(appContext, apkFile).onFailure { err ->
                            localState.update {
                                it.copy(
                                    updateState = AppUpdateState.Error(
                                        message = err.localizedMessage ?: "Could not open Android installer.",
                                        release = release
                                    )
                                )
                            }
                        }
                    }
                },
                onFailure = { err ->
                    localState.update {
                        it.copy(
                            updateState = AppUpdateState.Error(
                                message = err.localizedMessage ?: "Failed to download update APK.",
                                release = release
                            )
                        )
                    }
                }
            )
        }
    }

    fun installDownloadedUpdate(context: Context) {
        val appContext = context.applicationContext
        val pair = when (val state = localState.value.updateState) {
            is AppUpdateState.ReadyToInstall -> state.release to state.apkFile
            is AppUpdateState.PermissionRequired -> state.release to state.apkFile
            else -> return
        }
        val (release, apkFile) = pair
        if (!GitAppUpdater.canRequestPackageInstalls(appContext)) {
            localState.update {
                it.copy(
                    updateState = AppUpdateState.PermissionRequired(release, apkFile),
                    showUpdateDialog = true
                )
            }
            return
        }
        localState.update {
            it.copy(
                updateState = AppUpdateState.ReadyToInstall(release, apkFile),
                showUpdateDialog = true
            )
        }
        GitAppUpdater.launchApkInstaller(appContext, apkFile).onFailure { err ->
            localState.update {
                it.copy(
                    updateState = AppUpdateState.Error(
                        message = err.localizedMessage ?: "Could not launch package installer.",
                        release = release
                    )
                )
            }
        }
    }

    fun onUnknownAppsPermissionResult(context: Context) {
        val state = localState.value.updateState
        if (state is AppUpdateState.PermissionRequired || state is AppUpdateState.ReadyToInstall) {
            if (GitAppUpdater.canRequestPackageInstalls(context)) {
                installDownloadedUpdate(context)
            }
        }
    }

    fun skipUpdateVersion(tag: String) {
        viewModelScope.launch {
            repository.setSkippedUpdateTag(tag)
            localState.update {
                it.copy(
                    updateState = AppUpdateState.Idle,
                    showUpdateDialog = false,
                    statusMessage = "Skipped update $tag."
                )
            }
        }
    }

    fun openUpdateDialog() {
        localState.update { it.copy(showUpdateDialog = true) }
    }

    fun dismissUpdateDialog() {
        if (localState.value.updateState is AppUpdateState.Downloading) return
        localState.update { it.copy(showUpdateDialog = false) }
    }

    private data class CatalogSnapshot(
        val playlists: List<PlaylistEntity>,
        val allItems: List<MediaItemEntity>,
        val liveItems: List<MediaItemEntity>,
        val movieItems: List<MediaItemEntity>,
        val seriesGroups: List<SeriesGroup>,
        val itemsById: Map<Long, MediaItemEntity>,
        val seriesByName: Map<String, SeriesGroup>,
        val watchlist: List<MediaItemEntity>,
        val continueWatching: List<MediaItemEntity>,
        val groups: List<String>,
        val categoryCounts: Map<String, Int>
    )

    private data class CatalogWithSettings(
        val catalog: CatalogSnapshot,
        val settings: AppSettings,
        val jioTvSession: JioTvSession,
        val favoriteLiveChannels: List<MediaItemEntity>
    )
}
