package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PlaylistSourceType
import com.example.data.stalker.StalkerPortalClient
import com.example.ui.components.NetflixSmoothMotion
import com.example.ui.components.StreamFlixIcons
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.KidsBlue
import com.example.ui.theme.MatchGreen
import com.example.ui.theme.MutedText
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText
import com.example.ui.theme.SubtleBorder
import com.example.ui.viewmodel.StreamFlixUiState

private enum class SourceImportTab(val label: String) {
    M3U_URL("M3U Link"),
    STALKER_PORTAL("Stalker Portal (MAG)"),
    RAW_M3U("Paste M3U")
}

@Composable
fun PlaylistsScreen(
    uiState: StreamFlixUiState,
    onImportUrl: (name: String, url: String) -> Unit,
    onImportStalkerPortal: (
        name: String,
        portalUrl: String,
        macAddress: String,
        serialNumber: String,
        deviceId1: String,
        deviceId2: String
    ) -> Unit,
    onImportRawText: (name: String, rawText: String) -> Unit,
    onImportFileUri: (Uri) -> Unit,
    onLoadStarterCatalog: () -> Unit,
    onRefreshPlaylist: (Long) -> Unit,
    onTogglePlaylistActive: (Long, Boolean) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onOpenQrPhoneSync: () -> Unit,
    onConsumeSyncedPhoneDraft: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableStateOf(SourceImportTab.M3U_URL) }
    var playlistName by remember { mutableStateOf("") }
    var m3uUrl by remember { mutableStateOf("") }
    var stalkerPortalUrl by remember { mutableStateOf("") }
    var stalkerMacAddress by remember { mutableStateOf("00:1A:79:") }
    var stalkerSerialNumber by remember { mutableStateOf("") }
    var stalkerDeviceId1 by remember { mutableStateOf("") }
    var stalkerDeviceId2 by remember { mutableStateOf("") }
    var rawM3uText by remember { mutableStateOf("") }

    LaunchedEffect(uiState.syncedPhoneCredentialsDraft) {
        val synced = uiState.syncedPhoneCredentialsDraft ?: return@LaunchedEffect
        activeTab = SourceImportTab.STALKER_PORTAL
        playlistName = synced.name
        stalkerPortalUrl = synced.portalUrl
        stalkerMacAddress = synced.macAddress
        stalkerSerialNumber = synced.serialNumber
        stalkerDeviceId1 = synced.deviceId1
        stalkerDeviceId2 = synced.deviceId2
        onConsumeSyncedPhoneDraft()
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportFileUri(uri)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "PLAYLISTS & STALKER PORTAL",
                    style = MaterialTheme.typography.displaySmall,
                    color = PureWhite
                )
                Text(
                    text = "Connect M3U/M3U8 links or Stalker / Ministra MAG portals (URL, MAC, Serial Number & Device IDs). Live TV, Movies, and Series organize automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverText
                )
            }
        }

        // Source Mode Selector Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SourceImportTab.entries) { tab ->
                    val selected = activeTab == tab
                    FilterChip(
                        selected = selected,
                        onClick = { activeTab = tab },
                        leadingIcon = {
                            Icon(
                                imageVector = when (tab) {
                                    SourceImportTab.M3U_URL -> StreamFlixIcons.AddLink
                                    SourceImportTab.STALKER_PORTAL -> StreamFlixIcons.Dns
                                    SourceImportTab.RAW_M3U -> StreamFlixIcons.TextSnippet
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(tab.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NetflixCrimson,
                            selectedLabelColor = PureWhite,
                            selectedLeadingIconColor = PureWhite,
                            containerColor = ElevatedCardSurface,
                            labelColor = SilverText,
                            iconColor = SilverText
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = SubtleBorder
                        ),
                        modifier = Modifier.testTag("source_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        // Import Form Card
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CharcoalSurface,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = { NetflixSmoothMotion.screenTransitionSpec() },
                    label = "source_tab_content"
                ) { tab ->
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when (tab) {
                            SourceImportTab.M3U_URL -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(imageVector = StreamFlixIcons.AddLink, contentDescription = null, tint = NetflixCrimson)
                                    Text(
                                        text = "Add M3U / M3U8 Link",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PureWhite
                                    )
                                }

                                OutlinedTextField(
                                    value = playlistName,
                                    onValueChange = { playlistName = it },
                                    label = { Text("Playlist Name (Optional)") },
                                    placeholder = { Text("e.g., Living Room IPTV, Sports 4K", color = MutedText) },
                                    singleLine = true,
                                    colors = fieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("m3u_name_input")
                                )

                                OutlinedTextField(
                                    value = m3uUrl,
                                    onValueChange = { m3uUrl = it },
                                    label = { Text("M3U / M3U8 URL") },
                                    placeholder = { Text("https://provider.example.com/playlist.m3u8", color = MutedText) },
                                    singleLine = true,
                                    colors = fieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("m3u_url_input")
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            onImportUrl(playlistName, m3uUrl)
                                            playlistName = ""
                                            m3uUrl = ""
                                        },
                                        enabled = !uiState.isImportingPlaylist && m3uUrl.isNotBlank(),
                                        colors = ButtonDefaults.buttonColors(containerColor = NetflixCrimson, contentColor = PureWhite),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("import_m3u_button")
                                    ) {
                                        if (uiState.isImportingPlaylist) {
                                            CircularProgressIndicator(
                                                color = PureWhite,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Loading M3U…")
                                        } else {
                                            Text("Load M3U Playlist", style = MaterialTheme.typography.labelLarge)
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = { openDocumentLauncher.launch(arrayOf("*/*")) },
                                        enabled = !uiState.isImportingPlaylist,
                                        border = BorderStroke(1.dp, SubtleBorder),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("import_m3u_file_button")
                                    ) {
                                        Icon(
                                            imageVector = StreamFlixIcons.FolderOpen,
                                            contentDescription = "Open local M3U file",
                                            tint = PureWhite,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("File", color = PureWhite)
                                    }
                                }
                            }

                            SourceImportTab.STALKER_PORTAL -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(imageVector = StreamFlixIcons.Dns, contentDescription = null, tint = NetflixCrimson)
                                    Column {
                                        Text(
                                            text = "Connect Stalker / Ministra Portal",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = PureWhite
                                        )
                                        Text(
                                            text = "Full MAG250 handshake with optional Serial Number & Device IDs 1/2 (leave blank to auto-derive from MAC).",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SilverText
                                        )
                                    }
                                }

                                // Phone QR Scan Companion Action Banner
                                Surface(
                                    onClick = onOpenQrPhoneSync,
                                    shape = RoundedCornerShape(10.dp),
                                    color = NetflixCrimson.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, NetflixCrimson),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("stalker_qr_phone_sync_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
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
                                                text = "Enter Credentials from Phone (Scan QR)",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = PureWhite
                                            )
                                            Text(
                                                text = "Scan QR on your phone to paste URL, MAC, Serial & Device IDs and sync directly here.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SilverText
                                            )
                                        }
                                        Icon(
                                            imageVector = StreamFlixIcons.Smartphone,
                                            contentDescription = null,
                                            tint = PureWhite,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = playlistName,
                                    onValueChange = { playlistName = it },
                                    label = { Text("Portal Name (Optional)") },
                                    placeholder = { Text("e.g., My Stalker TV", color = MutedText) },
                                    singleLine = true,
                                    colors = fieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("stalker_name_input")
                                )

                                OutlinedTextField(
                                    value = stalkerPortalUrl,
                                    onValueChange = { stalkerPortalUrl = it },
                                    label = { Text("Stalker Portal URL") },
                                    placeholder = { Text("http://portal.example.com/stalker_portal/server/load.php", color = MutedText) },
                                    singleLine = true,
                                    colors = fieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("stalker_url_input")
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = stalkerMacAddress,
                                        onValueChange = { stalkerMacAddress = it.uppercase() },
                                        label = { Text("MAG MAC Address") },
                                        placeholder = { Text("00:1A:79:XX:XX:XX", color = MutedText) },
                                        singleLine = true,
                                        colors = fieldColors(),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("stalker_mac_input")
                                    )

                                    OutlinedButton(
                                        onClick = { stalkerMacAddress = StalkerPortalClient.generateRandomMagMac() },
                                        border = BorderStroke(1.dp, SubtleBorder),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .height(54.dp)
                                            .testTag("stalker_random_mac_button")
                                    ) {
                                        Icon(
                                            imageVector = StreamFlixIcons.Casino,
                                            contentDescription = "Generate random MAG MAC",
                                            tint = PureWhite,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Gen MAC", color = PureWhite)
                                    }
                                }

                                OutlinedTextField(
                                    value = stalkerSerialNumber,
                                    onValueChange = { stalkerSerialNumber = it.uppercase() },
                                    label = { Text("Serial Number / SN (Optional)") },
                                    placeholder = { Text("e.g., 3CD783AD56872 (auto-derived if empty)", color = MutedText) },
                                    singleLine = true,
                                    colors = fieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("stalker_serial_input")
                                )

                                OutlinedTextField(
                                    value = stalkerDeviceId1,
                                    onValueChange = { stalkerDeviceId1 = it.uppercase() },
                                    label = { Text("Device ID 1 (Optional)") },
                                    placeholder = { Text("64-char hex Device ID 1", color = MutedText) },
                                    singleLine = true,
                                    colors = fieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("stalker_device_id1_input")
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = stalkerDeviceId2,
                                        onValueChange = { stalkerDeviceId2 = it.uppercase() },
                                        label = { Text("Device ID 2 (Optional — defaults to ID 1)") },
                                        placeholder = { Text("64-char hex Device ID 2", color = MutedText) },
                                        singleLine = true,
                                        colors = fieldColors(),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("stalker_device_id2_input")
                                    )

                                    if (stalkerDeviceId1.isNotBlank() && stalkerDeviceId2 != stalkerDeviceId1) {
                                        OutlinedButton(
                                            onClick = { stalkerDeviceId2 = stalkerDeviceId1 },
                                            border = BorderStroke(1.dp, SubtleBorder),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.height(54.dp)
                                        ) {
                                            Icon(
                                                imageVector = StreamFlixIcons.ContentCopy,
                                                contentDescription = "Copy Device ID 1 to Device ID 2",
                                                tint = PureWhite,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Same", color = PureWhite)
                                        }
                                    }
                                }

                                Button(
                                    onClick = {
                                        onImportStalkerPortal(
                                            playlistName,
                                            stalkerPortalUrl,
                                            stalkerMacAddress,
                                            stalkerSerialNumber,
                                            stalkerDeviceId1,
                                            stalkerDeviceId2
                                        )
                                        playlistName = ""
                                    },
                                    enabled = !uiState.isImportingPlaylist &&
                                        stalkerPortalUrl.isNotBlank() &&
                                        stalkerMacAddress.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = NetflixCrimson, contentColor = PureWhite),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("connect_stalker_button")
                                ) {
                                    if (uiState.isImportingPlaylist) {
                                        CircularProgressIndicator(
                                            color = PureWhite,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Authenticating & Syncing Portal…")
                                    } else {
                                        Text("Connect Stalker Portal", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }

                            SourceImportTab.RAW_M3U -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(imageVector = StreamFlixIcons.TextSnippet, contentDescription = null, tint = NetflixCrimson)
                                    Text(
                                        text = "Paste Raw #EXTM3U Playlist",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PureWhite
                                    )
                                }

                                OutlinedTextField(
                                    value = playlistName,
                                    onValueChange = { playlistName = it },
                                    label = { Text("Playlist Name (Optional)") },
                                    singleLine = true,
                                    colors = fieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedTextField(
                                    value = rawM3uText,
                                    onValueChange = { rawM3uText = it },
                                    label = { Text("Raw #EXTM3U Text") },
                                    placeholder = { Text("#EXTM3U\n#EXTINF:-1 group-title=\"Movies\",Title\nhttps://...", color = MutedText) },
                                    minLines = 4,
                                    maxLines = 8,
                                    colors = fieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("m3u_raw_input")
                                )

                                Button(
                                    onClick = {
                                        onImportRawText(playlistName, rawM3uText)
                                        playlistName = ""
                                        rawM3uText = ""
                                    },
                                    enabled = !uiState.isImportingPlaylist && rawM3uText.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = NetflixCrimson, contentColor = PureWhite),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Text("Import Pasted M3U", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Saved Sources List Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Saved IPTV Sources (${uiState.playlists.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = PureWhite
                )
                if (uiState.playlists.none { it.isBuiltIn }) {
                    OutlinedButton(
                        onClick = onLoadStarterCatalog,
                        border = BorderStroke(1.dp, SubtleBorder)
                    ) {
                        Text("Restore Starter Streams", color = PureWhite, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        items(uiState.playlists, key = { "pl_${it.id}" }) { playlist ->
            val isStalker = playlist.sourceType == PlaylistSourceType.STALKER_PORTAL
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ElevatedCardSurface,
                border = BorderStroke(1.dp, if (playlist.isActive) SubtleBorder else CharcoalSurface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (isStalker) StreamFlixIcons.Dns else StreamFlixIcons.PlaylistPlay,
                        contentDescription = null,
                        tint = if (playlist.isActive) NetflixCrimson else MutedText,
                        modifier = Modifier.size(28.dp)
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playlist.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isStalker) {
                                buildString {
                                    append("MAC ${playlist.macAddress}")
                                    if (playlist.serialNumber.isNotBlank()) append(" · SN ${playlist.serialNumber}")
                                    append(" · ${playlist.sourceUrl}")
                                }
                            } else {
                                playlist.sourceUrl
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                color = if (playlist.isActive) MatchGreen.copy(alpha = 0.16f) else CharcoalSurface,
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = "${playlist.itemCount} Streams",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (playlist.isActive) MatchGreen else SilverText,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            if (isStalker) {
                                Surface(
                                    color = KidsBlue.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = "STALKER MAG",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = KidsBlue,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            } else if (playlist.isBuiltIn) {
                                Surface(
                                    color = CharcoalSurface,
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = "OPEN HLS DEMO",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SilverText,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    Switch(
                        checked = playlist.isActive,
                        onCheckedChange = { onTogglePlaylistActive(playlist.id, it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PureWhite,
                            checkedTrackColor = NetflixCrimson,
                            uncheckedThumbColor = SilverText,
                            uncheckedTrackColor = CharcoalSurface
                        )
                    )

                    IconButton(onClick = { onRefreshPlaylist(playlist.id) }) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh source",
                            tint = PureWhite
                        )
                    }

                    IconButton(onClick = { onDeletePlaylist(playlist.id) }) {
                        Icon(
                            imageVector = StreamFlixIcons.DeleteOutline,
                            contentDescription = "Delete source",
                            tint = SilverText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = ObsidianBlack,
    unfocusedContainerColor = ObsidianBlack,
    focusedBorderColor = PureWhite,
    unfocusedBorderColor = SubtleBorder,
    focusedTextColor = PureWhite,
    unfocusedTextColor = PureWhite,
    focusedLabelColor = SilverText,
    unfocusedLabelColor = MutedText,
    cursorColor = NetflixCrimson
)
