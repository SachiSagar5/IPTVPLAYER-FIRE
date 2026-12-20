package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.heightIn
import com.example.BuildConfig
import com.example.data.backup.AutoRefreshPolicy
import com.example.data.backup.StreamFlixBackupManager
import com.example.data.model.PlayerMode
import com.example.data.model.PlaylistSourceType
import com.example.data.parser.M3uExporter
import com.example.data.update.AppUpdateState
import com.example.data.update.GitAppUpdater
import com.example.ui.components.StreamFlixIcons
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.HighCardSurface
import com.example.ui.theme.KidsBlue
import com.example.ui.theme.MatchGreen
import com.example.ui.theme.MutedText
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText
import com.example.ui.theme.SubtleBorder
import com.example.ui.viewmodel.StreamFlixUiState

@Composable
fun SettingsScreen(
    uiState: StreamFlixUiState,
    onSetProfileName: (String) -> Unit,
    onToggleParental: (Boolean) -> Unit,
    onSetOrChangePin: () -> Unit,
    onToggleKidsMode: () -> Unit,
    onToggleSessionUnlock: () -> Unit,
    onSelectPlayerMode: (PlayerMode) -> Unit,
    onSelectExternalPackage: (String) -> Unit,
    onSetAutoPlayNextEpisode: (Boolean) -> Unit,
    onSetAutoRefreshIntervalHours: (Int) -> Unit,
    onExportBackup: (Uri?) -> Unit,
    onRestoreBackup: (Uri) -> Unit,
    onOpenCategoryManager: () -> Unit,
    onExportMacPortalToM3u: (
        playlistId: Long,
        targetUri: Uri?,
        includeLive: Boolean,
        includeMovies: Boolean,
        includeSeries: Boolean
    ) -> Unit,
    onOpenQrPhoneSync: () -> Unit,
    onOpenPlaylistsScreen: () -> Unit,
    onSaveUpdateRepo: (String) -> Unit = {},
    onToggleAutoCheckUpdates: (Boolean) -> Unit = {},
    onCheckForUpdates: (String?) -> Unit = {},
    onDownloadAndInstallUpdate: () -> Unit = {},
    onInstallReadyUpdate: () -> Unit = {},
    onRequestInstallPermission: () -> Unit = {},
    onOpenUpdateDialog: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val settings = uiState.settings
    var profileDraft by remember(settings.profileName) { mutableStateOf(settings.profileName) }
    var isEditingProfileName by remember { mutableStateOf(false) }
    var updateRepoDraft by remember(settings.updateRepoSlug) { mutableStateOf(settings.updateRepoSlug) }

    val macPortals = remember(uiState.playlists) {
        uiState.playlists.filter { it.sourceType == PlaylistSourceType.STALKER_PORTAL }
    }
    var selectedMacPortalId by remember(macPortals) {
        mutableStateOf(macPortals.firstOrNull()?.id)
    }
    LaunchedEffect(macPortals) {
        if (selectedMacPortalId == null || macPortals.none { it.id == selectedMacPortalId }) {
            selectedMacPortalId = macPortals.firstOrNull()?.id
        }
    }
    var exportIncludeLive by remember { mutableStateOf(true) }
    var exportIncludeMovies by remember { mutableStateOf(true) }
    var exportIncludeSeries by remember { mutableStateOf(true) }

    val createM3uLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/x-mpegurl")
    ) { uri ->
        val portalId = selectedMacPortalId
        if (uri != null && portalId != null) {
            onExportMacPortalToM3u(
                portalId,
                uri,
                exportIncludeLive,
                exportIncludeMovies,
                exportIncludeSeries
            )
        }
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            onExportBackup(uri)
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onRestoreBackup(uri)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            val activeProfile = settings.activeProfile
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = GlassSurface,
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(CrimsonGlow.copy(alpha = 0.22f), Color.Transparent)
                            )
                        )
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ProfileAvatarArtwork(
                        avatarIndex = activeProfile.avatarIndex,
                        isKids = activeProfile.isKids,
                        showKidsBadge = false,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "SETTINGS & CONTROLS",
                            style = MaterialTheme.typography.headlineMedium,
                            color = PureWhite
                        )
                        Text(
                            text = "Active profile: ${settings.profileName} · Parental lock, playback & backup",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (settings.parentalEnabled) NetflixCrimson.copy(alpha = 0.22f) else ElevatedCardSurface,
                                    border = BorderStroke(1.dp, if (settings.parentalEnabled) CrimsonBright.copy(alpha = 0.6f) else GlassBorder)
                                ) {
                                    Text(
                                        text = if (settings.parentalEnabled) "PIN Lock Active" else "PIN Lock Off",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = PureWhite,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            item {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = ElevatedCardSurface,
                                    border = BorderStroke(1.dp, GlassBorder)
                                ) {
                                    Text(
                                        text = "Refresh: ${AutoRefreshPolicy.labelForHours(settings.autoRefreshIntervalHours)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = SilverText,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Profile Card
        item {
            SettingsCard(title = "Viewer Profile", icon = Icons.Filled.Person) {
                if (!isEditingProfileName) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Profile Name",
                                style = MaterialTheme.typography.labelSmall,
                                color = SilverText
                            )
                            Text(
                                text = settings.profileName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = PureWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("profile_name_display")
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                profileDraft = settings.profileName
                                isEditingProfileName = true
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, GlassBorder),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(42.dp)
                                .testTag("edit_profile_name_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Edit profile name",
                                tint = PureWhite,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Edit",
                                style = MaterialTheme.typography.labelLarge,
                                color = PureWhite
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = profileDraft,
                            onValueChange = { profileDraft = it },
                            label = { Text("Profile Name") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = ObsidianBlack,
                                unfocusedContainerColor = ObsidianBlack,
                                focusedBorderColor = PureWhite,
                                unfocusedBorderColor = SubtleBorder,
                                focusedTextColor = PureWhite,
                                unfocusedTextColor = PureWhite,
                                cursorColor = NetflixCrimson
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_name_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    profileDraft = settings.profileName
                                    isEditingProfileName = false
                                },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, SubtleBorder),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("cancel_profile_name_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Cancel",
                                    tint = SilverText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Cancel", style = MaterialTheme.typography.labelLarge, color = SilverText)
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Button(
                                onClick = {
                                    val trimmed = profileDraft.trim()
                                    if (trimmed.isNotEmpty()) {
                                        onSetProfileName(trimmed)
                                        isEditingProfileName = false
                                    }
                                },
                                enabled = profileDraft.trim().isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PureWhite,
                                    contentColor = ObsidianBlack
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("save_profile_name_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Save profile name",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }

        // App Updates (GitHub Releases In-Place Auto-Update) Card
        item {
            SettingsCard(title = "App Updates (GitHub)", icon = StreamFlixIcons.Download) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Installed Version",
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverText
                        )
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = PureWhite,
                            modifier = Modifier.testTag("settings_current_version_text")
                        )
                    }
                    when (val uState = uiState.updateState) {
                        is AppUpdateState.UpToDate -> Surface(
                            color = MatchGreen.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "UP TO DATE",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MatchGreen,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        is AppUpdateState.UpdateAvailable,
                        is AppUpdateState.ReadyToInstall -> Surface(
                            color = NetflixCrimson.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "UPDATE READY",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = CrimsonBright,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        else -> Unit
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = updateRepoDraft,
                    onValueChange = { updateRepoDraft = it },
                    label = { Text("GitHub Repository (owner/repo or URL)") },
                    placeholder = { Text(com.example.data.update.GitAppUpdater.DEFAULT_UPDATE_REPO_URL) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ObsidianBlack,
                        unfocusedContainerColor = ObsidianBlack,
                        focusedBorderColor = PureWhite,
                        unfocusedBorderColor = SubtleBorder,
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = PureWhite,
                        cursorColor = NetflixCrimson
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_update_repo_input")
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onSaveUpdateRepo(updateRepoDraft) },
                        border = BorderStroke(1.dp, GlassBorder),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("settings_save_update_repo_button")
                    ) {
                        Text("Save Repo", color = PureWhite)
                    }
                    Button(
                        onClick = { onCheckForUpdates(updateRepoDraft.ifBlank { null }) },
                        enabled = uiState.updateState !is AppUpdateState.Checking &&
                            uiState.updateState !is AppUpdateState.Downloading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NetflixCrimson,
                            contentColor = PureWhite
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("settings_check_updates_button")
                    ) {
                        if (uiState.updateState is AppUpdateState.Checking) {
                            CircularProgressIndicator(
                                color = PureWhite,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Checking…")
                        } else {
                            Text("Check Updates")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-check on Launch",
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite
                        )
                        Text(
                            text = "Silently check GitHub Releases when the app opens and prompt if a newer APK is published.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText
                        )
                    }
                    Switch(
                        checked = settings.autoCheckUpdates,
                        onCheckedChange = onToggleAutoCheckUpdates,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PureWhite,
                            checkedTrackColor = NetflixCrimson,
                            uncheckedThumbColor = SilverText,
                            uncheckedTrackColor = ElevatedCardSurface
                        ),
                        modifier = Modifier.testTag("settings_auto_update_switch")
                    )
                }

                when (val uState = uiState.updateState) {
                    is AppUpdateState.UpdateAvailable -> {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ObsidianBlack,
                            border = BorderStroke(1.dp, NetflixCrimson.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "v${uState.release.versionName} available (${GitAppUpdater.formatBytes(uState.release.apkSizeBytes)})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MatchGreen
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = onDownloadAndInstallUpdate,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = NetflixCrimson,
                                            contentColor = PureWhite
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("settings_download_update_button")
                                    ) {
                                        Text("Download & Install")
                                    }
                                    OutlinedButton(
                                        onClick = onOpenUpdateDialog,
                                        border = BorderStroke(1.dp, GlassBorder),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Notes", color = PureWhite)
                                    }
                                }
                            }
                        }
                    }

                    is AppUpdateState.Downloading -> {
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (uState.progress < 0f) {
                                LinearProgressIndicator(
                                    color = NetflixCrimson,
                                    trackColor = ElevatedCardSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                            } else {
                                LinearProgressIndicator(
                                    progress = { uState.progress.coerceIn(0f, 1f) },
                                    color = NetflixCrimson,
                                    trackColor = ElevatedCardSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                            }
                            Text(
                                text = "Downloading v${uState.release.versionName}: ${GitAppUpdater.formatBytes(uState.downloadedBytes)}" +
                                    if (uState.totalBytes > 0L) " / ${GitAppUpdater.formatBytes(uState.totalBytes)}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText
                            )
                        }
                    }

                    is AppUpdateState.PermissionRequired -> {
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = onRequestInstallPermission,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NetflixCrimson,
                                contentColor = PureWhite
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_allow_install_button")
                        ) {
                            Text("Allow Unknown Apps & Install v${uState.release.versionName}")
                        }
                    }

                    is AppUpdateState.ReadyToInstall -> {
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = onInstallReadyUpdate,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MatchGreen,
                                contentColor = ObsidianBlack
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_install_ready_button")
                        ) {
                            Text("Install v${uState.release.versionName} Now", fontWeight = FontWeight.Bold)
                        }
                    }

                    is AppUpdateState.UpToDate -> {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "You're running the latest release (v${uState.currentVersion}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MatchGreen,
                            modifier = Modifier.testTag("settings_update_status_text")
                        )
                    }

                    is AppUpdateState.Error -> {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = uState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonBright,
                            modifier = Modifier.testTag("settings_update_error_text")
                        )
                    }

                    AppUpdateState.Idle, AppUpdateState.Checking -> Unit
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Installs in-place without uninstalling so your profiles, playlists, and settings stay intact. Publish GitHub Releases APKs signed with the same key and a higher version.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedText
                )
            }
        }

        // Channel Groups & Smart Playback Card
        item {
            SettingsCard(title = "Channel Groups & Smart Playback", icon = StreamFlixIcons.Tune) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-Play Next Episode",
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite
                        )
                        Text(
                            text = "Show a Netflix-style Up Next countdown during the last 20 seconds of a series episode and auto-play the next episode.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = settings.autoPlayNextEpisode,
                        onCheckedChange = onSetAutoPlayNextEpisode,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PureWhite,
                            checkedTrackColor = NetflixCrimson,
                            uncheckedThumbColor = SilverText,
                            uncheckedTrackColor = ElevatedCardSurface
                        ),
                        modifier = Modifier.testTag("autoplay_next_episode_switch")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = SubtleBorder)
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Categories & Channel Groups",
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite
                        )
                        Text(
                            text = "${settings.pinnedCategories.size} pinned · ${settings.hiddenCategories.size} hidden · ${uiState.favoriteLiveChannels.size} favorite channels",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = onOpenCategoryManager,
                    border = BorderStroke(1.dp, NetflixCrimson),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_manage_categories_button")
                ) {
                    Icon(
                        imageVector = StreamFlixIcons.Tune,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Manage Categories & Hidden Groups",
                        color = PureWhite,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // Auto-Refresh Sources & Settings Backup / Restore Card
        item {
            SettingsCard(title = "Auto-Refresh & Backup / Restore", icon = StreamFlixIcons.History) {
                Text(
                    text = "Automatic Source Refresh Schedule",
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite
                )
                Text(
                    text = "Silently refresh active MAC portals and M3U links in the background when older than the selected interval.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverText
                )

                Spacer(modifier = Modifier.height(6.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AutoRefreshPolicy.supportedIntervalsHours, key = { "refresh_$it" }) { hours ->
                        val selected = settings.autoRefreshIntervalHours == hours
                        FilterChip(
                            selected = selected,
                            onClick = { onSetAutoRefreshIntervalHours(hours) },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else {
                                null
                            },
                            label = { Text(AutoRefreshPolicy.labelForHours(hours)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NetflixCrimson,
                                selectedLabelColor = PureWhite,
                                selectedLeadingIconColor = PureWhite,
                                containerColor = ElevatedCardSurface,
                                labelColor = SilverText
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = SubtleBorder
                            ),
                            modifier = Modifier.testTag("auto_refresh_${hours}h")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = SubtleBorder)
                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Backup & Restore Portals & Settings (.json)",
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite
                )
                Text(
                    text = "Export all MAC portals, M3U links, viewer profiles, favorite channels, pinned/hidden groups, and parental settings to a single JSON file to migrate across Fire TV sticks or phones.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverText
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            val suggestedName = StreamFlixBackupManager.buildSuggestedFileName()
                            try {
                                createBackupLauncher.launch(suggestedName)
                            } catch (_: ActivityNotFoundException) {
                                onExportBackup(null)
                            }
                        },
                        enabled = !uiState.isBackingUpOrRestoring,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NetflixCrimson,
                            contentColor = PureWhite
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_backup_button")
                    ) {
                        if (uiState.isBackingUpOrRestoring) {
                            CircularProgressIndicator(
                                color = PureWhite,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Working…", style = MaterialTheme.typography.labelLarge)
                        } else {
                            Icon(
                                imageVector = StreamFlixIcons.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export Backup", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    OutlinedButton(
                        onClick = { onExportBackup(null) },
                        enabled = !uiState.isBackingUpOrRestoring,
                        border = BorderStroke(1.dp, SubtleBorder),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("quick_save_backup_button")
                    ) {
                        Text("Quick Save", color = PureWhite, style = MaterialTheme.typography.labelMedium)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = {
                        try {
                            openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        } catch (_: ActivityNotFoundException) {
                            // Handled gracefully on devices without a document picker
                        }
                    },
                    enabled = !uiState.isBackingUpOrRestoring,
                    border = BorderStroke(1.dp, NetflixCrimson),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("restore_backup_button")
                ) {
                    Icon(
                        imageVector = StreamFlixIcons.FolderOpen,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Restore from Backup File (.json)",
                        color = PureWhite,
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                uiState.lastBackupSummary?.let { summary ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MatchGreen.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, MatchGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .testTag("backup_summary_banner")
                    ) {
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        // MAC Portal Tools: Export to M3U & Phone QR Credential Sync
        item {
            SettingsCard(title = "MAC Portal Export & Phone Sync", icon = StreamFlixIcons.Dns) {
                Text(
                    text = "Export MAC Portal to .m3u File",
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite
                )
                Text(
                    text = "Resolve exact external-player playable links for Live TV channels, Movies, and Series from a connected Stalker / MAC portal into a standard #EXTM3U text file.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverText
                )

                Spacer(modifier = Modifier.height(6.dp))

                if (macPortals.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianBlack,
                        border = BorderStroke(1.dp, SubtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "No MAC / Stalker Portal connected yet.",
                                style = MaterialTheme.typography.titleSmall,
                                color = PureWhite
                            )
                            Text(
                                text = "Connect a MAC portal first (or scan the QR code with your phone to send credentials directly to this device), then export all channels, movies, and series to M3U.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onOpenQrPhoneSync,
                                    colors = ButtonDefaults.buttonColors(containerColor = NetflixCrimson, contentColor = PureWhite),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("settings_qr_sync_empty_button")
                                ) {
                                    Icon(
                                        imageVector = StreamFlixIcons.QrCode,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Scan QR on Phone", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = onOpenPlaylistsScreen,
                                    border = BorderStroke(1.dp, SubtleBorder),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("settings_go_add_mac_button")
                                ) {
                                    Text("Add MAC Portal", color = PureWhite, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                } else {
                    val selectedPortal = macPortals.firstOrNull { it.id == selectedMacPortalId } ?: macPortals.first()

                    macPortals.forEach { portal ->
                        val selected = portal.id == selectedPortal.id
                        Surface(
                            onClick = { selectedMacPortalId = portal.id },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) HighCardSurface else ObsidianBlack,
                            border = BorderStroke(1.dp, if (selected) NetflixCrimson else SubtleBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .testTag("export_mac_portal_${portal.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = { selectedMacPortalId = portal.id },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = NetflixCrimson,
                                        unselectedColor = SilverText
                                    )
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = portal.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = PureWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "MAC ${portal.macAddress} · ${portal.itemCount} synced items",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SilverText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Include in Exported M3U File",
                        style = MaterialTheme.typography.labelLarge,
                        color = SilverText
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            ExportCategoryChip(
                                label = "Live TV Channels",
                                selected = exportIncludeLive,
                                onClick = { exportIncludeLive = !exportIncludeLive },
                                testTagName = "export_toggle_live"
                            )
                        }
                        item {
                            ExportCategoryChip(
                                label = "Movies",
                                selected = exportIncludeMovies,
                                onClick = { exportIncludeMovies = !exportIncludeMovies },
                                testTagName = "export_toggle_movies"
                            )
                        }
                        item {
                            ExportCategoryChip(
                                label = "Series",
                                selected = exportIncludeSeries,
                                onClick = { exportIncludeSeries = !exportIncludeSeries },
                                testTagName = "export_toggle_series"
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    val anyCategorySelected = exportIncludeLive || exportIncludeMovies || exportIncludeSeries
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val fileName = M3uExporter.buildSuggestedFileName(selectedPortal)
                                try {
                                    createM3uLauncher.launch(fileName)
                                } catch (_: ActivityNotFoundException) {
                                    onExportMacPortalToM3u(
                                        selectedPortal.id,
                                        null,
                                        exportIncludeLive,
                                        exportIncludeMovies,
                                        exportIncludeSeries
                                    )
                                }
                            },
                            enabled = !uiState.isExportingM3u && anyCategorySelected,
                            colors = ButtonDefaults.buttonColors(containerColor = NetflixCrimson, contentColor = PureWhite),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_mac_to_m3u_button")
                        ) {
                            if (uiState.isExportingM3u) {
                                CircularProgressIndicator(
                                    color = PureWhite,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Exporting M3U…", style = MaterialTheme.typography.labelLarge)
                            } else {
                                Icon(
                                    imageVector = StreamFlixIcons.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save as .m3u File", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                onExportMacPortalToM3u(
                                    selectedPortal.id,
                                    null,
                                    exportIncludeLive,
                                    exportIncludeMovies,
                                    exportIncludeSeries
                                )
                            },
                            enabled = !uiState.isExportingM3u && anyCategorySelected,
                            border = BorderStroke(1.dp, SubtleBorder),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("export_mac_quick_save_button")
                        ) {
                            Text("Quick Save", color = PureWhite, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    if (uiState.isExportingM3u) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ObsidianBlack,
                            border = BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                                .testTag("export_m3u_progress_banner")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = uiState.exportProgressText ?: "Resolving playable external stream links…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PureWhite
                                )
                                LinearProgressIndicator(
                                    color = NetflixCrimson,
                                    trackColor = HighCardSurface,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    uiState.lastExportSummary?.let { summary ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MatchGreen.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, MatchGreen),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                        ) {
                            Text(
                                text = summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = PureWhite,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = SubtleBorder)
                Spacer(modifier = Modifier.height(10.dp))

                // Phone QR Credential Sync Shortcut
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = StreamFlixIcons.QrCode,
                        contentDescription = null,
                        tint = NetflixCrimson,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Enter MAC Credentials from Phone",
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite
                        )
                        Text(
                            text = "Scan a QR code with your phone camera to enter Stalker Portal URL, MAC, Serial & Device IDs and sync straight to this app.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                OutlinedButton(
                    onClick = onOpenQrPhoneSync,
                    border = BorderStroke(1.dp, NetflixCrimson),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_open_qr_sync_button")
                ) {
                    Icon(
                        imageVector = StreamFlixIcons.Smartphone,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Show QR Code to Sync from Phone", color = PureWhite, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Parental Controls Card
        item {
            SettingsCard(title = "Parental Controls", icon = StreamFlixIcons.Shield) {
                // Master Switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Enable Parental Lock",
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite
                        )
                        Text(
                            text = "Require 4-digit PIN for 18+, Mature, and locked M3U categories.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText
                        )
                    }
                    Switch(
                        checked = settings.parentalEnabled,
                        onCheckedChange = onToggleParental,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PureWhite,
                            checkedTrackColor = NetflixCrimson,
                            uncheckedThumbColor = SilverText,
                            uncheckedTrackColor = ElevatedCardSurface
                        ),
                        modifier = Modifier.testTag("parental_master_switch")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Kids Safe Mode Switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = StreamFlixIcons.ChildCare,
                            contentDescription = null,
                            tint = KidsBlue
                        )
                        Column {
                            Text(
                                text = "Kids Safe Mode",
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite
                            )
                            Text(
                                text = "Restrict non-kids channels, movies, and series behind PIN.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText
                            )
                        }
                    }
                    Switch(
                        checked = settings.kidsModeEnabled,
                        onCheckedChange = { onToggleKidsMode() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PureWhite,
                            checkedTrackColor = KidsBlue,
                            uncheckedThumbColor = SilverText,
                            uncheckedTrackColor = ElevatedCardSurface
                        ),
                        modifier = Modifier.testTag("kids_mode_switch")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // PIN Actions Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onSetOrChangePin,
                        border = BorderStroke(1.dp, SubtleBorder),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("set_pin_button")
                    ) {
                        Icon(
                            imageVector = StreamFlixIcons.Key,
                            contentDescription = null,
                            tint = PureWhite,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (settings.hasPinConfigured) "Change PIN" else "Set 4-Digit PIN",
                            color = PureWhite
                        )
                    }

                    if (settings.parentalEnabled) {
                        Button(
                            onClick = onToggleSessionUnlock,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (uiState.isParentalSessionUnlocked) MatchGreen else NetflixCrimson,
                                contentColor = if (uiState.isParentalSessionUnlocked) ObsidianBlack else PureWhite
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (uiState.isParentalSessionUnlocked) Icons.Filled.Lock else StreamFlixIcons.LockOpen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (uiState.isParentalSessionUnlocked) "Re-Lock Now" else "Unlock Session",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        // External Player Integration Section
        item {
            SettingsCard(title = "Playback & External Player Integration", icon = StreamFlixIcons.PlayCircleOutline) {
                Text(
                    text = "Default Playback Behavior",
                    style = MaterialTheme.typography.labelLarge,
                    color = SilverText
                )
                Spacer(modifier = Modifier.height(6.dp))
                PlayerMode.entries.forEach { mode ->
                    val selected = settings.playerMode == mode
                    Surface(
                        onClick = { onSelectPlayerMode(mode) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) HighCardSurface else ObsidianBlack,
                        border = BorderStroke(1.dp, if (selected) NetflixCrimson else SubtleBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .testTag("player_mode_${mode.name}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { onSelectPlayerMode(mode) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = NetflixCrimson,
                                    unselectedColor = SilverText
                                )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PureWhite
                                )
                                Text(
                                    text = mode.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverText
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Preferred External Player App",
                    style = MaterialTheme.typography.labelLarge,
                    color = SilverText
                )
                Spacer(modifier = Modifier.height(6.dp))

                uiState.availableExternalPlayers.forEach { player ->
                    val pkgKey = player.packageName ?: ""
                    val selected = settings.preferredExternalPackage == pkgKey
                    Surface(
                        onClick = { onSelectExternalPackage(pkgKey) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) HighCardSurface else ObsidianBlack,
                        border = BorderStroke(1.dp, if (selected) PureWhite else SubtleBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = StreamFlixIcons.OpenInNew,
                                contentDescription = null,
                                tint = if (selected) NetflixCrimson else SilverText,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = player.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PureWhite
                                )
                                Text(
                                    text = player.tagline,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverText
                                )
                            }
                            Surface(
                                color = if (player.isInstalled) MatchGreen.copy(alpha = 0.16f) else ElevatedCardSurface,
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = if (player.packageName == null) "DEFAULT" else if (player.isInstalled) "INSTALLED" else "NOT FOUND",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (player.isInstalled) MatchGreen else MutedText,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
private fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CharcoalSurface,
        border = BorderStroke(1.dp, GlassBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(ElevatedCardSurface.copy(alpha = 0.72f), CharcoalSurface)
                    )
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = NetflixCrimson.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, NetflixCrimson.copy(alpha = 0.36f)),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = CrimsonBright,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = PureWhite
                )
            }
            content()
        }
    }
}

@Composable
private fun ExportCategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTagName: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        } else {
            null
        },
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = NetflixCrimson,
            selectedLabelColor = PureWhite,
            selectedLeadingIconColor = PureWhite,
            containerColor = ElevatedCardSurface,
            labelColor = SilverText
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = SubtleBorder
        ),
        modifier = Modifier.testTag(testTagName)
    )
}
