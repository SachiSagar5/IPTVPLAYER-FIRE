package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PlaylistSourceType
import com.example.data.parser.CredentialAutoDetector
import com.example.data.parser.DetectedCredentials
import com.example.data.stalker.StalkerPortalClient
import com.example.ui.components.InlineSourceProgressStrip
import com.example.ui.components.MacPortalProgressCard
import com.example.ui.components.SourceCardSkeleton
import com.example.ui.components.StreamFlixIcons
import com.example.ui.components.TvInputFieldModalRequest
import com.example.ui.components.TvSelectableInputField
import com.example.ui.components.TvTextInputModalDialog
import com.example.ui.components.isConfirmKey
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonDeep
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
    onRefreshPlaylist: (Long) -> Unit,
    onTogglePlaylistActive: (Long, Boolean) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onOpenQrPhoneSync: () -> Unit,
    onConsumeSyncedPhoneDraft: () -> Unit,
    onOpenJioTvLogin: () -> Unit = {},
    onSyncJioTv: () -> Unit = {},
    onLogoutJioTv: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Only opens an input modal when the user explicitly presses OK (or taps) on a focused input field.
    var activeInputModal by remember { mutableStateOf<TvInputFieldModalRequest?>(null) }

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
    var stalkerMacAddress by remember { mutableStateOf("") }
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
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = GlassSurface,
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(CrimsonGlow.copy(alpha = 0.22f), Color.Transparent)
                            )
                        )
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(26.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    Brush.verticalGradient(listOf(CrimsonBright, CrimsonDeep))
                                )
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "PLAYLISTS & STALKER PORTAL",
                                style = MaterialTheme.typography.headlineMedium,
                                color = PureWhite
                            )
                            Text(
                                text = "Auto-detect credentials, add M3U or MAC portals, or manage active IPTV sources.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val stats = listOf(
                            "${uiState.playlists.size} Sources" to NetflixCrimson,
                            "${uiState.liveItems.size} Live TV" to KidsBlue,
                            "${uiState.movieItems.size} Movies" to MatchGreen,
                            "${uiState.seriesGroups.size} Series" to SilverText
                        )
                        items(stats) { (label, accent) ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = ElevatedCardSurface.copy(alpha = 0.88f),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = PureWhite,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        val activeSyncProgress = uiState.sourceSyncProgress
        if (uiState.isImportingPlaylist && activeSyncProgress != null) {
            item(key = "mac_portal_sync_progress") {
                MacPortalProgressCard(progress = activeSyncProgress)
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
        // JIOTV LIVE ACCOUNT CARD (Vistaar-Style OTP Login & Channel Sync)
        // =====================================================================
        item(key = "jiotv_account_source_card") {
            val jioSession = uiState.jioTvSession
            val jioBlue = Color(0xFF0A66FF)
            val jioCyan = Color(0xFF28B5F6)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = GlassSurface,
                border = BorderStroke(
                    1.dp,
                    if (jioSession.isLoggedIn) jioCyan.copy(alpha = 0.5f) else jioBlue.copy(alpha = 0.55f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sources_jiotv_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    jioBlue.copy(alpha = 0.22f),
                                    jioCyan.copy(alpha = 0.08f),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.linearGradient(listOf(jioBlue, jioCyan))),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Jio",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                                color = PureWhite
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (jioSession.isLoggedIn) "JioTV Live · Connected" else "JioTV Live Channels",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = PureWhite
                            )
                            Text(
                                text = if (jioSession.isLoggedIn) {
                                    "${jioSession.maskedMobileNumber} · ${uiState.jioTvLiveChannels.size} channels synced"
                                } else {
                                    "Sign in with your 10-digit Jio mobile number & SMS OTP to stream live channels."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (jioSession.isLoggedIn) {
                            Button(
                                onClick = onSyncJioTv,
                                enabled = !uiState.jioTvBusy && !uiState.isImportingPlaylist,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = jioBlue,
                                    contentColor = PureWhite
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .height(42.dp)
                                    .testTag("sources_jiotv_sync_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Refresh JioTV channels",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Refresh Channels", style = MaterialTheme.typography.labelLarge)
                            }
                            OutlinedButton(
                                onClick = onOpenJioTvLogin,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, GlassBorder),
                                modifier = Modifier
                                    .height(42.dp)
                                    .testTag("sources_jiotv_manage_button")
                            ) {
                                Text("Manage", style = MaterialTheme.typography.labelLarge, color = PureWhite)
                            }
                            OutlinedButton(
                                onClick = onLogoutJioTv,
                                enabled = !uiState.jioTvBusy,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, NetflixCrimson.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .height(42.dp)
                                    .testTag("sources_jiotv_logout_button")
                            ) {
                                Text("Sign Out", style = MaterialTheme.typography.labelLarge, color = CrimsonBright)
                            }
                        } else {
                            Button(
                                onClick = onOpenJioTvLogin,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = jioBlue,
                                    contentColor = PureWhite
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("sources_jiotv_signin_button")
                            ) {
                                Icon(
                                    imageVector = StreamFlixIcons.LiveTv,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Sign in with Jio Number", style = MaterialTheme.typography.labelLarge)
                            }
                        }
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
                    TvSelectableInputField(
                        label = "Paste Credentials (M3U, Xtream, or Stalker MAC)",
                        value = autoDetectInput,
                        placeholder = "Portal: http://tv.example.com:8080/c/ · MAC: 00:1A:79:12:34:56 — or any M3U / Xtream link",
                        singleLine = false,
                        testTagName = "auto_detect_credentials_input",
                        onOpenModal = {
                            activeInputModal = TvInputFieldModalRequest(
                                label = "Paste Credentials (Auto-Detect)",
                                placeholder = "e.g.\nPortal: http://tv.example.com:8080/c/\nMAC: 00:1A:79:12:34:56\n— or paste any M3U / Xtream link",
                                initialValue = autoDetectInput,
                                singleLine = false,
                                helperText = "Paste M3U link, Xtream login, or Stalker MAC text (including SN & Device IDs).",
                                onConfirm = { autoDetectInput = it }
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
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
                    TvSelectableInputField(
                        label = "Playlist Name (Optional)",
                        value = m3uPlaylistName,
                        placeholder = "e.g., Living Room IPTV, Sports 4K",
                        singleLine = true,
                        testTagName = "m3u_name_input",
                        onOpenModal = {
                            activeInputModal = TvInputFieldModalRequest(
                                label = "Playlist Name (Optional)",
                                placeholder = "e.g., Living Room IPTV, Sports 4K",
                                initialValue = m3uPlaylistName,
                                singleLine = true,
                                onConfirm = { m3uPlaylistName = it }
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (m3uInputMode == M3uInputMode.M3U_URL) {
                item(key = "m3u_url_field") {
                    SectionRowCard {
                        TvSelectableInputField(
                            label = "M3U / M3U8 URL",
                            value = m3uUrl,
                            placeholder = "https://provider.example.com/playlist.m3u8",
                            singleLine = true,
                            testTagName = "m3u_url_input",
                            onOpenModal = {
                                activeInputModal = TvInputFieldModalRequest(
                                    label = "M3U / M3U8 URL",
                                    placeholder = "https://provider.example.com/playlist.m3u8",
                                    initialValue = m3uUrl,
                                    singleLine = true,
                                    onConfirm = { m3uUrl = it }
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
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
                        TvSelectableInputField(
                            label = "Raw #EXTM3U Text",
                            value = rawM3uText,
                            placeholder = "#EXTM3U · #EXTINF:-1 group-title=\"Movies\",Title · https://...",
                            singleLine = false,
                            testTagName = "m3u_raw_input",
                            onOpenModal = {
                                activeInputModal = TvInputFieldModalRequest(
                                    label = "Raw #EXTM3U Text",
                                    placeholder = "#EXTM3U\n#EXTINF:-1 group-title=\"Movies\",Title\nhttps://...",
                                    initialValue = rawM3uText,
                                    singleLine = false,
                                    onConfirm = { rawM3uText = it }
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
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
                    TvSelectableInputField(
                        label = "Portal Name (Optional)",
                        value = stalkerPortalName,
                        placeholder = "e.g., My Stalker TV",
                        singleLine = true,
                        testTagName = "stalker_name_input",
                        onOpenModal = {
                            activeInputModal = TvInputFieldModalRequest(
                                label = "Portal Name (Optional)",
                                placeholder = "e.g., My Stalker TV",
                                initialValue = stalkerPortalName,
                                singleLine = true,
                                onConfirm = { stalkerPortalName = it }
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item(key = "stalker_url_field") {
                SectionRowCard {
                    TvSelectableInputField(
                        label = "Stalker Portal URL",
                        value = stalkerPortalUrl,
                        placeholder = "http://portal.example.com/stalker_portal/server/load.php",
                        singleLine = true,
                        testTagName = "stalker_url_input",
                        onOpenModal = {
                            activeInputModal = TvInputFieldModalRequest(
                                label = "Stalker Portal URL",
                                placeholder = "http://portal.example.com/stalker_portal/server/load.php",
                                initialValue = stalkerPortalUrl,
                                singleLine = true,
                                onConfirm = { stalkerPortalUrl = it }
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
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
                        TvSelectableInputField(
                            label = "MAG MAC Address",
                            value = stalkerMacAddress,
                            placeholder = "00:1A:79:XX:XX:XX",
                            singleLine = true,
                            testTagName = "stalker_mac_input",
                            onOpenModal = {
                                activeInputModal = TvInputFieldModalRequest(
                                    label = "MAG MAC Address",
                                    placeholder = "00:1A:79:XX:XX:XX",
                                    initialValue = stalkerMacAddress,
                                    singleLine = true,
                                    uppercase = true,
                                    onConfirm = { stalkerMacAddress = it }
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )

                        OutlinedButton(
                            onClick = { stalkerMacAddress = StalkerPortalClient.generateRandomMagMac() },
                            border = BorderStroke(1.dp, SubtleBorder),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .height(58.dp)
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
                        TvSelectableInputField(
                            label = "Serial Number / SN (Optional)",
                            value = stalkerSerialNumber,
                            placeholder = "e.g., 3CD783AD56872 (auto-derived if empty)",
                            singleLine = true,
                            testTagName = "stalker_serial_input",
                            onOpenModal = {
                                activeInputModal = TvInputFieldModalRequest(
                                    label = "Serial Number / SN (Optional)",
                                    placeholder = "e.g., 3CD783AD56872",
                                    initialValue = stalkerSerialNumber,
                                    singleLine = true,
                                    uppercase = true,
                                    helperText = "Leave blank to auto-derive from your MAC address.",
                                    onConfirm = { stalkerSerialNumber = it }
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                item(key = "stalker_dev1_field") {
                    SectionRowCard {
                        TvSelectableInputField(
                            label = "Device ID 1 (Optional)",
                            value = stalkerDeviceId1,
                            placeholder = "64-char hex Device ID 1",
                            singleLine = true,
                            testTagName = "stalker_device_id1_input",
                            onOpenModal = {
                                activeInputModal = TvInputFieldModalRequest(
                                    label = "Device ID 1 (Optional)",
                                    placeholder = "64-char hex Device ID 1",
                                    initialValue = stalkerDeviceId1,
                                    singleLine = true,
                                    uppercase = true,
                                    onConfirm = { stalkerDeviceId1 = it }
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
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
                            TvSelectableInputField(
                                label = "Device ID 2 (Optional — defaults to ID 1)",
                                value = stalkerDeviceId2,
                                placeholder = "64-char hex Device ID 2",
                                singleLine = true,
                                testTagName = "stalker_device_id2_input",
                                onOpenModal = {
                                    activeInputModal = TvInputFieldModalRequest(
                                        label = "Device ID 2 (Optional)",
                                        placeholder = "64-char hex Device ID 2",
                                        initialValue = stalkerDeviceId2,
                                        singleLine = true,
                                        uppercase = true,
                                        helperText = "Defaults to Device ID 1 when left empty.",
                                        onConfirm = { stalkerDeviceId2 = it }
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )

                            if (stalkerDeviceId1.isNotBlank() && stalkerDeviceId2 != stalkerDeviceId1) {
                                OutlinedButton(
                                    onClick = { stalkerDeviceId2 = stalkerDeviceId1 },
                                    border = BorderStroke(1.dp, SubtleBorder),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.height(58.dp)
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
                            stalkerPortalUrl = ""
                            stalkerMacAddress = ""
                            stalkerSerialNumber = ""
                            stalkerDeviceId1 = ""
                            stalkerDeviceId2 = ""
                            stalkerAdvancedExpanded = false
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
            }
        }

        if (!uiState.isCatalogLoaded) {
            items(2, key = { "source_init_skel_$it" }) {
                SourceCardSkeleton()
            }
        } else {
            if (uiState.isImportingPlaylist && uiState.sourceSyncProgress?.refreshingPlaylistId == null) {
                item(key = "source_connecting_skeleton") {
                    SourceCardSkeleton()
                }
            }

            if (uiState.playlists.isEmpty() && !uiState.isImportingPlaylist) {
                item(key = "saved_sources_empty") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ElevatedCardSurface,
                        border = BorderStroke(1.dp, SubtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "No IPTV sources added yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite
                            )
                            Text(
                                text = "Use Auto-Detect Credentials, Add M3U Playlist, or Add MAC / Stalker Portal above to connect your own source.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText
                            )
                        }
                    }
                }
            }

            items(uiState.playlists, key = { "pl_${it.id}" }) { playlist ->
                val isStalker = playlist.sourceType == PlaylistSourceType.STALKER_PORTAL
                val isJioTv = playlist.sourceType == PlaylistSourceType.JIOTV
                val cardSyncProgress = uiState.sourceSyncProgress?.takeIf {
                    uiState.isImportingPlaylist && it.refreshingPlaylistId == playlist.id
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ElevatedCardSurface,
                    border = BorderStroke(
                        1.dp,
                        when {
                            cardSyncProgress != null -> NetflixCrimson.copy(alpha = 0.78f)
                            playlist.isActive -> GlassBorder
                            else -> SubtleBorder.copy(alpha = 0.5f)
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        ElevatedCardSurface,
                                        CharcoalSurface
                                    )
                                )
                            )
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val badgeAccent = when {
                                !playlist.isActive -> MutedText
                                isJioTv -> Color(0xFF0A66FF)
                                isStalker -> KidsBlue
                                else -> NetflixCrimson
                            }
                            Surface(
                                shape = RoundedCornerShape(11.dp),
                                color = badgeAccent.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, badgeAccent.copy(alpha = 0.38f)),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = when {
                                            isJioTv -> StreamFlixIcons.LiveTv
                                            isStalker -> StreamFlixIcons.Dns
                                            else -> StreamFlixIcons.PlaylistPlay
                                        },
                                        contentDescription = null,
                                        tint = badgeAccent,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = playlist.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PureWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = when {
                                        isJioTv -> "JioTV Live · ${uiState.jioTvSession.maskedMobileNumber.ifBlank { "OTP Account" }}"
                                        isStalker -> buildString {
                                            append("MAC ${playlist.macAddress}")
                                            if (playlist.serialNumber.isNotBlank()) append(" · SN ${playlist.serialNumber}")
                                            append(" · ${playlist.sourceUrl}")
                                        }
                                        else -> playlist.sourceUrl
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
                                    if (isJioTv) {
                                        Surface(
                                            color = Color(0xFF0A66FF).copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = "JIOTV LIVE",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF28B5F6),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    } else if (isStalker) {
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

                            IconButton(
                                onClick = { onRefreshPlaylist(playlist.id) },
                                enabled = !uiState.isImportingPlaylist
                            ) {
                                if (cardSyncProgress != null) {
                                    CircularProgressIndicator(
                                        color = NetflixCrimson,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = "Refresh source",
                                        tint = PureWhite
                                    )
                                }
                            }

                            IconButton(
                                onClick = { onDeletePlaylist(playlist.id) },
                                enabled = cardSyncProgress == null
                            ) {
                                Icon(
                                    imageVector = StreamFlixIcons.DeleteOutline,
                                    contentDescription = "Delete source",
                                    tint = SilverText
                                )
                            }
                        }

                        if (cardSyncProgress != null) {
                            InlineSourceProgressStrip(progress = cardSyncProgress)
                        }
                    }
                }
            }
        }
    }

    // Modal opens ONLY after user moves onto an input and explicitly presses OK (or taps)
    activeInputModal?.let { modalRequest ->
        TvTextInputModalDialog(
            request = modalRequest,
            onDismiss = { activeInputModal = null }
        )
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
        shape = RoundedCornerShape(14.dp),
        color = when {
            focused -> HighCardSurface
            expanded -> ElevatedCardSurface
            else -> GlassSurface
        },
        border = BorderStroke(
            width = if (focused) 2.dp else 1.dp,
            color = when {
                focused -> PureWhite
                expanded -> NetflixCrimson.copy(alpha = 0.85f)
                else -> GlassBorder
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
                .then(
                    if (expanded) {
                        Modifier.background(
                            Brush.horizontalGradient(
                                listOf(CrimsonGlow.copy(alpha = 0.22f), Color.Transparent)
                            )
                        )
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = NetflixCrimson.copy(alpha = if (expanded) 0.24f else 0.14f),
                border = BorderStroke(1.dp, NetflixCrimson.copy(alpha = if (expanded) 0.65f else 0.32f)),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = CrimsonBright,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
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
                shape = RoundedCornerShape(999.dp),
                color = if (expanded) NetflixCrimson.copy(alpha = 0.26f) else ElevatedCardSurface,
                border = BorderStroke(1.dp, if (expanded) CrimsonBright else GlassBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (expanded) "Hide" else "Add",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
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
