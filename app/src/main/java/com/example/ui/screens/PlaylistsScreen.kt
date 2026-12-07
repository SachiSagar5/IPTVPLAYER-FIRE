package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TextSnippet
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.MatchGreen
import com.example.ui.theme.MutedText
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText
import com.example.ui.theme.SubtleBorder
import com.example.ui.viewmodel.StreamFlixUiState

@Composable
fun PlaylistsScreen(
    uiState: StreamFlixUiState,
    onImportUrl: (name: String, url: String) -> Unit,
    onImportRawText: (name: String, rawText: String) -> Unit,
    onImportFileUri: (Uri) -> Unit,
    onLoadStarterCatalog: () -> Unit,
    onRefreshPlaylist: (Long) -> Unit,
    onTogglePlaylistActive: (Long, Boolean) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var playlistName by remember { mutableStateOf("") }
    var m3uUrl by remember { mutableStateOf("") }
    var showRawPasteMode by remember { mutableStateOf(false) }
    var rawM3uText by remember { mutableStateOf("") }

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
                    text = "M3U PLAYLISTS",
                    style = MaterialTheme.typography.displaySmall,
                    color = PureWhite
                )
                Text(
                    text = "Load any M3U or M3U8 link. StreamFlix automatically separates Live TV, Movies, and Series (with Seasons & Episodes).",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverText
                )
            }
        }

        // Add M3U Source Card
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CharcoalSurface,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(imageVector = Icons.Filled.AddLink, contentDescription = null, tint = NetflixCrimson)
                            Text(
                                text = if (showRawPasteMode) "Paste Raw M3U Content" else "Load M3U / M3U8 URL",
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite
                            )
                        }

                        OutlinedButton(
                            onClick = { showRawPasteMode = !showRawPasteMode },
                            border = BorderStroke(1.dp, SubtleBorder),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = if (showRawPasteMode) Icons.Filled.AddLink else Icons.Filled.TextSnippet,
                                contentDescription = null,
                                tint = SilverText,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (showRawPasteMode) "Use URL" else "Paste Text",
                                style = MaterialTheme.typography.labelSmall,
                                color = PureWhite
                            )
                        }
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

                    if (!showRawPasteMode) {
                        OutlinedTextField(
                            value = m3uUrl,
                            onValueChange = { m3uUrl = it },
                            label = { Text("M3U / M3U8 Link") },
                            placeholder = { Text("https://provider.example.com/playlist.m3u8", color = MutedText) },
                            singleLine = true,
                            colors = fieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("m3u_url_input")
                        )
                    } else {
                        OutlinedTextField(
                            value = rawM3uText,
                            onValueChange = { rawM3uText = it },
                            label = { Text("Raw #EXTM3U Playlist Text") },
                            placeholder = { Text("#EXTM3U\n#EXTINF:-1 group-title=\"Movies\",Title\nhttps://...", color = MutedText) },
                            minLines = 4,
                            maxLines = 8,
                            colors = fieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("m3u_raw_input")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (!showRawPasteMode) {
                                    onImportUrl(playlistName, m3uUrl)
                                    playlistName = ""
                                    m3uUrl = ""
                                } else {
                                    onImportRawText(playlistName, rawM3uText)
                                    playlistName = ""
                                    rawM3uText = ""
                                }
                            },
                            enabled = !uiState.isImportingPlaylist &&
                                (if (!showRawPasteMode) m3uUrl.isNotBlank() else rawM3uText.isNotBlank()),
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
                                Text("Parsing M3U…")
                            } else {
                                Text("Load Playlist", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                openDocumentLauncher.launch(arrayOf("*/*"))
                            },
                            enabled = !uiState.isImportingPlaylist,
                            border = BorderStroke(1.dp, SubtleBorder),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("import_m3u_file_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FolderOpen,
                                contentDescription = "Open local M3U file",
                                tint = PureWhite,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("File", color = PureWhite)
                        }
                    }
                }
            }
        }

        // Saved Playlists Section Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Saved Playlists (${uiState.playlists.size})",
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
                        imageVector = Icons.Filled.PlaylistPlay,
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
                            text = playlist.sourceUrl,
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
                            if (playlist.isBuiltIn) {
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
                            contentDescription = "Refresh playlist",
                            tint = PureWhite
                        )
                    }

                    IconButton(onClick = { onDeletePlaylist(playlist.id) }) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Delete playlist",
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
