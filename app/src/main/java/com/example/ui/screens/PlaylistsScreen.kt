package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PlaylistSourceType
import com.example.data.parser.CredentialAutoDetector
import com.example.data.parser.DetectedCredentials
import com.example.data.stalker.StalkerPortalClient
import com.example.ui.components.StreamFlixIcons
import com.example.ui.components.isConfirmKey
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElevatedCardSurface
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

private enum class M3uInputMode(val label: String) {
    M3U_URL("M3U Link"),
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
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current

    // All input sections are collapsed by default so TV remote D-pad can scroll effortlessly
    // straight down to Saved IPTV Sources without getting stuck inside form inputs.
    var autoDetectSectionExpanded by remember { mutableStateOf(false) }
    var m3uSectionExpanded by remember { mutableStateOf(false) }
    var stalkerSectionExpanded by remember { mutableStateOf(false) }
    var stalkerAdvancedExpanded by remember { mutableStateOf(false) }

    var autoDetectInput by remember { mutableStateOf("") }
    var autoDetectStatusBanner by remember { mutableStateOf<String?>(null) }

    var m3uInputMode by remember { mutableStateOf(M3uInputMode.M3U_URL) }
    var m3uPlaylistName by remember { mutableStateOf("") }
    var m3uUrl by remember { mutableStateOf("") }
    var rawM3uText by remember { mutableStateOf("") }

    var stalkerPortalName by remember { mutableStateOf("") }
    var stalkerPortalUrl by remember { mutableStateOf("") }
    var stalkerMacAddress by remember { mutableStateOf("00:1A:79:") }
    var stalkerSerialNumber by remember { mutableStateOf("") }
    var stalkerDeviceId1 by remember { mutableStateOf("") }
    var stalkerDeviceId2 by remember { mutableStateOf("") }

    val detectedCredentials = remember(autoDetectInput) {
        CredentialAutoDetector.detect(autoDetectInput)
    }

    fun applyDetectedToForm(detected: DetectedCredentials, connectImmediately: Boolean) {
        when (detected) {
            is DetectedCredentials.StalkerPortal -> {
                stalkerPortalName = detected.name
                stalkerPortalUrl = detected.portalUrl
                stalkerMacAddress = detected.macAddress
                stalkerSerialNumber = detected.serialNumber
                stalkerDeviceId1 = detected.deviceId1
                stalkerDeviceId2 = detected.deviceId2
                if (detected.serialNumber.isNotBlank() ||
                    detected.deviceId1.isNotBlank() ||
                    detected.deviceId2.isNotBlank()
                ) {
                    stalkerAdvancedExpanded = true
                }
                autoDetectSectionExpanded = false
                m3uSectionExpanded = false
                if (connectImmediately) {
                    stalkerSectionExpanded = false
                    autoDetectInput = ""
                    autoDetectStatusBanner = null
                    onImportStalkerPortal(
                        detected.name,
                        detected.portalUrl,
                        detected.macAddress,
                        detected.serialNumber,
                        detected.deviceId1,
                        detected.deviceId2
                    )
                } else {
                    stalkerSectionExpanded = true
                    autoDetectStatusBanner = "Auto-filled MAC / Stalker Portal form."
                }
            }

            is DetectedCredentials.M3uLink -> {
                m3uInputMode = M3uInputMode.M3U_URL
                m3uPlaylistName = detected.name
                m3uUrl = detected.m3uUrl
                autoDetectSectionExpanded = false
                stalkerSectionExpanded = false
                if (connectImmediately) {
                    m3uSectionExpanded = false
                    autoDetectInput = ""
                    autoDetectStatusBanner = null
                    onImportUrl(detected.name, detected.m3uUrl)
                } else {
                    m3uSectionExpanded = true
                    autoDetectStatusBanner = "Auto-filled M3U Link form."
                }
            }

            is DetectedCredentials.RawM3u -> {
                m3uInputMode = M3uInputMode.RAW_M3U
                m3uPlaylistName = detected.name
                rawM3uText = detected.rawText
                autoDetectSectionExpanded = false
                stalkerSectionExpanded = false
                if (connectImmediately) {
                    m3uSectionExpanded = false
                    autoDetectInput = ""
                    autoDetectStatusBanner = null
                    onImportRawText(detected.name, detected.rawText)
                } else {
                    m3uSectionExpanded = true
                    autoDetectStatusBanner = "Auto-filled Paste M3U form."
                }
            }

            is DetectedCredentials.Incomplete -> {
                if (!detected.detectedUrl.isNullOrBlank()) {
                    stalkerPortalUrl = detected.detectedUrl
                }
                if (!detected.detectedMac.isNullOrBlank()) {
                    stalkerMacAddress = detected.detectedMac
                }
                if (detected.detectedSerial.isNotBlank()) {
                    stalkerSerialNumber = detected.detectedSerial
                }
                if (detected.detectedDeviceId1.isNotBlank()) {
                    stalkerDeviceId1 = detected.detectedDeviceId1
                }
                if (detected.detectedDeviceId2.isNotBlank()) {
                    stalkerDeviceId2 = detected.detectedDeviceId2
                }
                val hasAdvanced = detected.detectedSerial.isNotBlank() ||
                    detected.detectedDeviceId1.isNotBlank() ||
                    detected.detectedDeviceId2.isNotBlank()
                if (hasAdvanced) {
                    stalkerAdvancedExpanded = true
                }
                if (!detected.detectedUrl.isNullOrBlank() ||
                    !detected.detectedMac.isNullOrBlank() ||
                    hasAdvanced
                ) {
                    autoDetectSectionExpanded = false
                    m3uSectionExpanded = false
                    stalkerSectionExpanded = true
                    autoDetectStatusBanner = if (hasAdvanced) {
                        "Filled detected MAC & Advanced (SN / Device ID) fields into Stalker Portal form."
                    } else {
                        "Filled detected field into Stalker Portal form."
                    }
                }
            }
        }
    }

    LaunchedEffect(uiState.syncedPhoneCredentialsDraft) {
        val synced = uiState.syncedPhoneCredentialsDraft ?: return@LaunchedEffect
        autoDetectSectionExpanded = false
        if (synced.isM3uLink) {
            m3uSectionExpanded = !synced.autoConnect
            stalkerSectionExpanded = false
            m3uInputMode = M3uInputMode.M3U_URL
            m3uPlaylistName = synced.name
            m3uUrl = synced.m3uUrl
        } else {
            stalkerSectionExpanded = !synced.autoConnect
            m3uSectionExpanded = false
            stalkerPortalName = synced.name
            stalkerPortalUrl = synced.portalUrl
            stalkerMacAddress = synced.macAddress
            stalkerSerialNumber = synced.serialNumber
            stalkerDeviceId1 = synced.deviceId1
            stalkerDeviceId2 = synced.deviceId2
            if (synced.serialNumber.isNotBlank() || synced.deviceId1.isNotBlank() || synced.deviceId2.isNotBlank()) {
                stalkerAdvancedExpanded = true
            }
        }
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
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "sources_header") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "PLAYLISTS & STALKER PORTAL",
                    style = MaterialTheme.typography.displaySmall,
                    color = PureWhite
                )
                Text(
                    text = "Use Auto-Detect to paste raw credentials, expand M3U or MAC Portal manually, or scroll directly to your saved sources.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverText
                )
            }
        }

        if (!autoDetectStatusBanner.isNullOrBlank()) {
            item(key = "auto_detect_status_banner") {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MatchGreen.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MatchGreen),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = StreamFlixIcons.AutoAwesome,
                                contentDescription = null,
                                tint = MatchGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = autoDetectStatusBanner.orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                color = PureWhite
                            )
                        }
                        Text(
                            text = "Dismiss",
                            style = MaterialTheme.typography.labelSmall,
                            color = MatchGreen,
                            modifier = Modifier
                                .clickable { autoDetectStatusBanner = null }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // =====================================================================
        // COLLAPSIBLE SECTION 1: AUTO-DETECT CREDENTIALS (Collapsed by default)
        // =====================================================================
        item(key = "collapse_header_auto_detect") {
            CollapsibleSourceHeader(
                title = "Auto-Detect Credentials",
                subtitle = "Paste M3U link, Xtream login, or Stalker MAC text — auto-fills M3U or MAC Portal",
                icon = StreamFlixIcons.AutoAwesome,
                expanded = autoDetectSectionExpanded,
                onToggle = {
                    val next = !autoDetectSectionExpanded
                    autoDetectSectionExpanded = next
                    if (next) {
                        m3uSectionExpanded = false
                        stalkerSectionExpanded = false
                    }
                },
                testTagName = "collapsible_auto_detect_header"
            )
        }

        if (autoDetectSectionExpanded) {
            item(key = "auto_detect_quick_actions") {
                SectionRowCard {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            OutlinedButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    val clipText = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                    if (clipText.isNotBlank()) {
                                        autoDetectInput = clipText
                                    }
                                },
                                border = BorderStroke(1.dp, NetflixCrimson),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("auto_detect_paste_clipboard_button")
                            ) {
                                Icon(
                                    imageVector = StreamFlixIcons.ContentPaste,
                                    contentDescription = "Paste credentials from clipboard",
                                    tint = NetflixCrimson,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Paste Clipboard", color = PureWhite, style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        item {
                            OutlinedButton(
                                onClick = onOpenQrPhoneSync,
                                border = BorderStroke(1.dp, SubtleBorder),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("auto_detect_qr_phone_button")
                            ) {
                                Icon(
                                    imageVector = StreamFlixIcons.QrCode,
                                    contentDescription = "Scan QR to paste from phone",
                                    tint = PureWhite,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Paste via Phone QR", color = PureWhite, style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        if (autoDetectInput.isNotBlank()) {
                            item {
                                OutlinedButton(
                                    onClick = { autoDetectInput = "" },
                                    border = BorderStroke(1.dp, SubtleBorder),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .height(40.dp)
                                        .testTag("auto_detect_clear_button")
                                ) {
                                    Text("Clear", color = SilverText, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            item(key = "auto_detect_paste_field") {
                SectionRowCard {
                    OutlinedTextField(
                        value = autoDetectInput,
                        onValueChange = { autoDetectInput = it },
                        label = { Text("Paste Credentials (M3U, Xtream, or Stalker MAC)") },
                        placeholder = {
                            Text(
                                "e.g.\nPortal: http://tv.example.com:8080/c/\nMAC: 00:1A:79:12:34:56\n— or paste any M3U / Xtream link",
                                color = MutedText
                            )
                        },
                        minLines = 3,
                        maxLines = 6,
                        colors = fieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auto_detect_credentials_input")
                    )
                }
            }

            if (autoDetectInput.isNotBlank()) {
                item(key = "auto_detect_preview_card") {
                    SectionRowCard {
                        AutoDetectPreviewContent(
                            detected = detectedCredentials,
                            isBusy = uiState.isImportingPlaylist,
                            onFillIntoForm = { applyDetectedToForm(detectedCredentials, connectImmediately = false) },
                            onConnectNow = { applyDetectedToForm(detectedCredentials, connectImmediately = true) }
                        )
                    }
                }
            }
        }

        // ============================================================
        // COLLAPSIBLE SECTION 2: ADD M3U PLAYLIST (Collapsed by default)
        // ============================================================
        item(key = "collapse_header_m3u") {
            CollapsibleSourceHeader(
                title = "Add M3U Playlist",
                subtitle = "M3U / M3U8 link, local file, or paste raw #EXTM3U text",
                icon = StreamFlixIcons.AddLink,
                expanded = m3uSectionExpanded,
                onToggle = {
                    val next = !m3uSectionExpanded
                    m3uSectionExpanded = next
                    if (next) {
                        autoDetectSectionExpanded = false
                        stalkerSectionExpanded = false
                    }
                },
                testTagName = "collapsible_m3u_header"
            )
        }

        if (m3uSectionExpanded) {
            item(key = "m3u_mode_row") {
                SectionRowCard {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(M3uInputMode.entries) { mode ->
                            val selected = m3uInputMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { m3uInputMode = mode },
                                leadingIcon = {
                                    Icon(
                                        imageVector = when (mode) {
                                            M3uInputMode.M3U_URL -> StreamFlixIcons.AddLink
                                            M3uInputMode.RAW_M3U -> StreamFlixIcons.TextSnippet
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(mode.label) },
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
                                modifier = Modifier.testTag("source_tab_${mode.name.lowercase()}")
                            )
                        }

                        item {
                            OutlinedButton(
                                onClick = { openDocumentLauncher.launch(arrayOf("*/*")) },
                                enabled = !uiState.isImportingPlaylist,
                                border = BorderStroke(1.dp, SubtleBorder),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .height(36.dp)
                                    .testTag("import_m3u_file_button")
                            ) {
                                Icon(
                                    imageVector = StreamFlixIcons.FolderOpen,
                                    contentDescription = "Open local M3U file",
                                    tint = PureWhite,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open File", color = PureWhite, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            item(key = "m3u_name_field") {
                SectionRowCard {
                    OutlinedTextField(
                        value = m3uPlaylistName,
                        onValueChange = { m3uPlaylistName = it },
                        label = { Text("Playlist Name (Optional)") },
                        placeholder = { Text("e.g., Living Room IPTV, Sports 4K", color = MutedText) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        colors = fieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvFieldDpadNavigation(focusManager)
                            .testTag("m3u_name_input")
                    )
                }
            }

            if (m3uInputMode == M3uInputMode.M3U_URL) {
                item(key = "m3u_url_field") {
                    SectionRowCard {
                        OutlinedTextField(
                            value = m3uUrl,
                            onValueChange = { m3uUrl = it },
                            label = { Text("M3U / M3U8 URL") },
                            placeholder = { Text("https://provider.example.com/playlist.m3u8", color = MutedText) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = { focusManager.moveFocus(FocusDirection.Down) }
                            ),
                            colors = fieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvFieldDpadNavigation(focusManager)
                                .testTag("m3u_url_input")
                        )
                    }
                }

                item(key = "m3u_url_submit") {
                    SectionRowCard {
                        Button(
                            onClick = {
                                onImportUrl(m3uPlaylistName, m3uUrl)
                                m3uPlaylistName = ""
                                m3uUrl = ""
                                m3uSectionExpanded = false
                            },
                            enabled = !uiState.isImportingPlaylist && m3uUrl.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = NetflixCrimson, contentColor = PureWhite),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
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
                    }
                }
            } else {
                item(key = "m3u_raw_field") {
                    SectionRowCard {
                        OutlinedTextField(
                            value = rawM3uText,
                            onValueChange = { rawM3uText = it },
                            label = { Text("Raw #EXTM3U Text") },
                            placeholder = { Text("#EXTM3U\n#EXTINF:-1 group-title=\"Movies\",Title\nhttps://...", color = MutedText) },
                            minLines = 3,
                            maxLines = 6,
                            colors = fieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("m3u_raw_input")
                        )
                    }
                }

                item(key = "m3u_raw_submit") {
                    SectionRowCard {
                        Button(
                            onClick = {
                                onImportRawText(m3uPlaylistName, rawM3uText)
                                m3uPlaylistName = ""
                                rawM3uText = ""
                                m3uSectionExpanded = false
                            },
                            enabled = !uiState.isImportingPlaylist && rawM3uText.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = NetflixCrimson, contentColor = PureWhite),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("import_raw_m3u_button")
                        ) {
                            Text("Import Pasted M3U", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // =====================================================================
        // COLLAPSIBLE SECTION 3: ADD MAC / STALKER PORTAL (Collapsed by default)
        // =====================================================================
        item(key = "collapse_header_stalker") {
            CollapsibleSourceHeader(
                title = "Add MAC / Stalker Portal",
                subtitle = "Connect MAG portal URL & MAC address, or scan QR from phone",
                icon = StreamFlixIcons.Dns,
                expanded = stalkerSectionExpanded,
                onToggle = {
                    val next = !stalkerSectionExpanded
                    stalkerSectionExpanded = next
                    if (next) {
                        autoDetectSectionExpanded = false
                        m3uSectionExpanded = false
                    }
                },
                testTagName = "collapsible_stalker_header"
            )
        }

        if (stalkerSectionExpanded) {
            item(key = "stalker_qr_sync_banner") {
                SectionRowCard {
                    var qrFocused by remember { mutableStateOf(false) }
                    Surface(
                        onClick = onOpenQrPhoneSync,
                        shape = RoundedCornerShape(10.dp),
                        color = if (qrFocused) NetflixCrimson.copy(alpha = 0.28f) else NetflixCrimson.copy(alpha = 0.14f),
                        border = BorderStroke(if (qrFocused) 2.dp else 1.dp, if (qrFocused) PureWhite else NetflixCrimson),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { qrFocused = it.isFocused }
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
                                modifier = Modifier.size(26.dp)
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
                }
            }

            item(key = "stalker_name_field") {
                SectionRowCard {
                    OutlinedTextField(
                        value = stalkerPortalName,
                        onValueChange = { stalkerPortalName = it },
                        label = { Text("Portal Name (Optional)") },
                        placeholder = { Text("e.g., My Stalker TV", color = MutedText) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        colors = fieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvFieldDpadNavigation(focusManager)
                            .testTag("stalker_name_input")
                    )
                }
            }

            item(key = "stalker_url_field") {
                SectionRowCard {
                    OutlinedTextField(
                        value = stalkerPortalUrl,
                        onValueChange = { stalkerPortalUrl = it },
                        label = { Text("Stalker Portal URL") },
                        placeholder = { Text("http://portal.example.com/stalker_portal/server/load.php", color = MutedText) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        colors = fieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvFieldDpadNavigation(focusManager)
                            .testTag("stalker_url_input")
                    )
                }
            }

            item(key = "stalker_mac_field") {
                SectionRowCard {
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
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = { focusManager.moveFocus(FocusDirection.Down) }
                            ),
                            colors = fieldColors(),
                            modifier = Modifier
                                .weight(1f)
                                .tvFieldDpadNavigation(focusManager)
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
                }
            }

            // Inner collapsible Advanced Device Credentials (collapsed by default)
            item(key = "stalker_advanced_toggle") {
                SectionRowCard {
                    var advFocused by remember { mutableStateOf(false) }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (advFocused) HighCardSurface else ObsidianBlack,
                        border = BorderStroke(if (advFocused) 2.dp else 1.dp, if (advFocused) PureWhite else SubtleBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { advFocused = it.isFocused }
                            .onPreviewKeyEvent { keyEvent ->
                                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_UP &&
                                    keyEvent.nativeKeyEvent.isConfirmKey()
                                ) {
                                    stalkerAdvancedExpanded = !stalkerAdvancedExpanded
                                    true
                                } else {
                                    false
                                }
                            }
                            .clickable { stalkerAdvancedExpanded = !stalkerAdvancedExpanded }
                            .focusable()
                            .testTag("stalker_advanced_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Advanced: Serial Number & Device IDs (Optional)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = PureWhite
                                )
                                Text(
                                    text = "Auto-derived from MAC if left empty",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedText
                                )
                            }
                            Icon(
                                imageVector = if (stalkerAdvancedExpanded) StreamFlixIcons.ExpandLess else StreamFlixIcons.ExpandMore,
                                contentDescription = if (stalkerAdvancedExpanded) "Collapse advanced fields" else "Expand advanced fields",
                                tint = SilverText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            if (stalkerAdvancedExpanded) {
                item(key = "stalker_serial_field") {
                    SectionRowCard {
                        OutlinedTextField(
                            value = stalkerSerialNumber,
                            onValueChange = { stalkerSerialNumber = it.uppercase() },
                            label = { Text("Serial Number / SN (Optional)") },
                            placeholder = { Text("e.g., 3CD783AD56872 (auto-derived if empty)", color = MutedText) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                            ),
                            colors = fieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvFieldDpadNavigation(focusManager)
                                .testTag("stalker_serial_input")
                        )
                    }
                }

                item(key = "stalker_dev1_field") {
                    SectionRowCard {
                        OutlinedTextField(
                            value = stalkerDeviceId1,
                            onValueChange = { stalkerDeviceId1 = it.uppercase() },
                            label = { Text("Device ID 1 (Optional)") },
                            placeholder = { Text("64-char hex Device ID 1", color = MutedText) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                            ),
                            colors = fieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvFieldDpadNavigation(focusManager)
                                .testTag("stalker_device_id1_input")
                        )
                    }
                }

                item(key = "stalker_dev2_field") {
                    SectionRowCard {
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
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = { focusManager.moveFocus(FocusDirection.Down) }
                                ),
                                colors = fieldColors(),
                                modifier = Modifier
                                    .weight(1f)
                                    .tvFieldDpadNavigation(focusManager)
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
                    }
                }
            }

            item(key = "stalker_connect_button") {
                SectionRowCard {
                    Button(
                        onClick = {
                            onImportStalkerPortal(
                                stalkerPortalName,
                                stalkerPortalUrl,
                                stalkerMacAddress,
                                stalkerSerialNumber,
                                stalkerDeviceId1,
                                stalkerDeviceId2
                            )
                            stalkerPortalName = ""
                            stalkerSectionExpanded = false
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
            }
        }

        // ============================================================
        // SAVED SOURCES LIST (Always easily reachable via TV D-pad)
        // ============================================================
        item(key = "saved_sources_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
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
private fun CollapsibleSourceHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTagName: String
) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = when {
            focused -> HighCardSurface
            expanded -> ElevatedCardSurface
            else -> CharcoalSurface
        },
        border = BorderStroke(
            width = if (focused) 2.dp else 1.dp,
            color = when {
                focused -> PureWhite
                expanded -> NetflixCrimson
                else -> SubtleBorder
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_UP &&
                    keyEvent.nativeKeyEvent.isConfirmKey()
                ) {
                    onToggle()
                    true
                } else {
                    false
                }
            }
            .clickable { onToggle() }
            .focusable()
            .testTag(testTagName)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = NetflixCrimson,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (expanded) NetflixCrimson.copy(alpha = 0.22f) else ObsidianBlack,
                border = BorderStroke(1.dp, if (expanded) NetflixCrimson else SubtleBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (expanded) "Hide" else "Add",
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite
                    )
                    Icon(
                        imageVector = if (expanded) StreamFlixIcons.ExpandLess else StreamFlixIcons.ExpandMore,
                        contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                        tint = PureWhite,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionRowCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = CharcoalSurface,
        border = BorderStroke(1.dp, SubtleBorder.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            content()
        }
    }
}

private fun Modifier.tvFieldDpadNavigation(focusManager: FocusManager): Modifier =
    onPreviewKeyEvent { keyEvent ->
        if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
            when (keyEvent.nativeKeyEvent.keyCode) {
                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    focusManager.moveFocus(FocusDirection.Down)
                    true
                }

                KeyEvent.KEYCODE_DPAD_UP -> {
                    focusManager.moveFocus(FocusDirection.Up)
                    true
                }

                else -> false
            }
        } else {
            false
        }
    }

@Composable
private fun AutoDetectPreviewContent(
    detected: DetectedCredentials,
    isBusy: Boolean,
    onFillIntoForm: () -> Unit,
    onConnectNow: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (detected) {
            is DetectedCredentials.StalkerPortal -> {
                val hasAdvanced = detected.serialNumber.isNotBlank() ||
                    detected.deviceId1.isNotBlank() ||
                    detected.deviceId2.isNotBlank()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = KidsBlue.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = "DETECTED · MAC / STALKER PORTAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = KidsBlue,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (hasAdvanced) {
                        Surface(
                            color = MatchGreen.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "+ ADVANCED",
                                style = MaterialTheme.typography.labelSmall,
                                color = MatchGreen,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                DetectedFieldLine("Portal Name", detected.name)
                DetectedFieldLine("Portal URL", detected.portalUrl)
                DetectedFieldLine("MAC Address", detected.macAddress)
                if (detected.serialNumber.isNotBlank()) {
                    DetectedFieldLine("Serial (SN)", detected.serialNumber)
                }
                if (detected.deviceId1.isNotBlank()) {
                    DetectedFieldLine("Device ID 1", detected.deviceId1)
                }
                if (detected.deviceId2.isNotBlank()) {
                    DetectedFieldLine("Device ID 2", detected.deviceId2)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onFillIntoForm,
                        enabled = !isBusy,
                        border = BorderStroke(1.dp, SubtleBorder),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("auto_detect_fill_stalker_button")
                    ) {
                        Text("Fill MAC Form", color = PureWhite, style = MaterialTheme.typography.labelMedium)
                    }

                    Button(
                        onClick = onConnectNow,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = NetflixCrimson, contentColor = PureWhite),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("auto_detect_connect_stalker_button")
                    ) {
                        Text("Connect Portal", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            is DetectedCredentials.M3uLink -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MatchGreen.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = if (detected.derivedFromXtream) {
                                "DETECTED · XTREAM → M3U LINK"
                            } else {
                                "DETECTED · M3U PLAYLIST LINK"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MatchGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                DetectedFieldLine("Playlist Name", detected.name)
                DetectedFieldLine("M3U URL", detected.m3uUrl)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onFillIntoForm,
                        enabled = !isBusy,
                        border = BorderStroke(1.dp, SubtleBorder),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("auto_detect_fill_m3u_button")
                    ) {
                        Text("Fill M3U Form", color = PureWhite, style = MaterialTheme.typography.labelMedium)
                    }

                    Button(
                        onClick = onConnectNow,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = NetflixCrimson, contentColor = PureWhite),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("auto_detect_connect_m3u_button")
                    ) {
                        Text("Load M3U", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            is DetectedCredentials.RawM3u -> {
                Surface(
                    color = MatchGreen.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = "DETECTED · RAW #EXTM3U (~${detected.estimatedEntries} entries)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MatchGreen,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                DetectedFieldLine("Playlist Name", detected.name)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onFillIntoForm,
                        enabled = !isBusy,
                        border = BorderStroke(1.dp, SubtleBorder),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("auto_detect_fill_raw_m3u_button")
                    ) {
                        Text("Fill Paste M3U", color = PureWhite, style = MaterialTheme.typography.labelMedium)
                    }

                    Button(
                        onClick = onConnectNow,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = NetflixCrimson, contentColor = PureWhite),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("auto_detect_import_raw_m3u_button")
                    ) {
                        Text("Import M3U", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            is DetectedCredentials.Incomplete -> {
                Text(
                    text = detected.hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverText
                )
                if (detected.detectedSerial.isNotBlank()) {
                    DetectedFieldLine("Serial (SN)", detected.detectedSerial)
                }
                if (detected.detectedDeviceId1.isNotBlank()) {
                    DetectedFieldLine("Device ID 1", detected.detectedDeviceId1)
                }
                if (detected.detectedDeviceId2.isNotBlank()) {
                    DetectedFieldLine("Device ID 2", detected.detectedDeviceId2)
                }
                val hasAnyDetected = !detected.detectedUrl.isNullOrBlank() ||
                    !detected.detectedMac.isNullOrBlank() ||
                    detected.detectedSerial.isNotBlank() ||
                    detected.detectedDeviceId1.isNotBlank()
                if (hasAnyDetected) {
                    OutlinedButton(
                        onClick = onFillIntoForm,
                        border = BorderStroke(1.dp, SubtleBorder),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Text("Fill Detected into MAC Portal Form", color = PureWhite, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetectedFieldLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelSmall,
            color = MutedText
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = PureWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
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
