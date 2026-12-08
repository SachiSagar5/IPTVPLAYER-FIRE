package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.network.QrSyncSessionState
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
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

@Composable
fun QrPhoneSyncDialog(
    sessionState: QrSyncSessionState,
    onRestartSession: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            val isWide = maxWidth >= 600.dp

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = CharcoalSurface,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = if (isWide) 680.dp else 440.dp)
                    .testTag("qr_phone_sync_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = StreamFlixIcons.QrCode,
                                contentDescription = null,
                                tint = NetflixCrimson,
                                modifier = Modifier.size(26.dp)
                            )
                            Column {
                                Text(
                                    text = "Enter MAC Credentials from Phone",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = PureWhite
                                )
                                Text(
                                    text = "Scan QR to open the mobile form & sync instantly over Wi-Fi",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverText
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("qr_sync_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close QR pairing dialog",
                                tint = PureWhite
                            )
                        }
                    }

                    // Body (side-by-side on TV/tablet, vertical on phone)
                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(22.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            QrCodeSection(
                                sessionState = sessionState,
                                qrSize = 210.dp
                            )
                            QrInstructionsSection(
                                sessionState = sessionState,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            QrCodeSection(
                                sessionState = sessionState,
                                qrSize = 200.dp
                            )
                            QrInstructionsSection(
                                sessionState = sessionState,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Footer Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRestartSession,
                            border = BorderStroke(1.dp, SubtleBorder),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("qr_sync_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("New QR Code", color = PureWhite)
                        }

                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (sessionState.syncedCredentials != null) MatchGreen else NetflixCrimson,
                                contentColor = if (sessionState.syncedCredentials != null) ObsidianBlack else PureWhite
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("qr_sync_done_button")
                        ) {
                            Text(
                                text = if (sessionState.syncedCredentials != null) "Done" else "Cancel",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QrCodeSection(
    sessionState: QrSyncSessionState,
    qrSize: Dp
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = PureWhite,
        border = BorderStroke(
            width = 2.dp,
            color = if (sessionState.syncedCredentials != null) MatchGreen else SubtleBorder
        ),
        modifier = Modifier.size(qrSize + 24.dp)
    ) {
        Box(
            modifier = Modifier.padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            when {
                sessionState.syncedCredentials != null -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(MatchGreen.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Synced",
                                tint = Color(0xFF15803D),
                                modifier = Modifier.size(38.dp)
                            )
                        }
                        Text(
                            text = "Synced!",
                            style = MaterialTheme.typography.titleMedium,
                            color = ObsidianBlack,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                sessionState.pairingUrl.isNotBlank() -> {
                    QrCodeCanvas(
                        content = sessionState.pairingUrl,
                        modifier = Modifier
                            .size(qrSize)
                            .testTag("qr_code_canvas")
                    )
                }

                else -> {
                    CircularProgressIndicator(
                        color = NetflixCrimson,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QrInstructionsSection(
    sessionState: QrSyncSessionState,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "qr_listening_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "qr_dot_alpha"
    )

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Status pill
        val synced = sessionState.syncedCredentials
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = when {
                synced != null -> MatchGreen.copy(alpha = 0.16f)
                sessionState.errorMessage != null -> NetflixCrimson.copy(alpha = 0.18f)
                else -> ElevatedCardSurface
            },
            border = BorderStroke(
                1.dp,
                when {
                    synced != null -> MatchGreen
                    sessionState.errorMessage != null -> NetflixCrimson
                    else -> SubtleBorder
                }
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .alpha(if (sessionState.isRunning && synced == null) pulseAlpha else 1f)
                        .clip(CircleShape)
                        .background(
                            when {
                                synced != null -> MatchGreen
                                sessionState.errorMessage != null -> NetflixCrimson
                                else -> MatchGreen
                            }
                        )
                )
                Text(
                    text = when {
                        synced != null -> "Received from phone · Syncing portal"
                        sessionState.errorMessage != null -> sessionState.errorMessage
                        sessionState.isRunning -> "Listening on Wi-Fi · Waiting for phone…"
                        else -> "Starting local sync server…"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = PureWhite
                )
            }
        }

        if (synced != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ObsidianBlack,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = synced.name.ifBlank {
                            if (synced.isM3uLink) "Synced M3U Playlist" else "Synced Stalker Portal"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = PureWhite
                    )
                    if (synced.isM3uLink) {
                        Text(
                            text = synced.m3uUrl,
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Type: M3U Playlist Link",
                            style = MaterialTheme.typography.labelMedium,
                            color = MatchGreen
                        )
                    } else {
                        Text(
                            text = synced.portalUrl,
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "MAC: ${synced.macAddress}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MatchGreen
                        )
                    }
                }
            }
        } else {
            QrStepRow("1", "Connect your phone to the same Wi-Fi network as this device.")
            QrStepRow("2", "Scan the QR code using your phone camera (no extra app required).")
            QrStepRow("3", "Paste your Portal URL, MAC, Serial & Device IDs and tap Sync.")

            if (sessionState.pairingUrl.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianBlack,
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Or open this link on your phone:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedText
                        )
                        Text(
                            text = sessionState.pairingUrl,
                            style = MaterialTheme.typography.bodySmall,
                            color = KidsBlue,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (sessionState.isLoopbackFallback) {
                Text(
                    text = "Tip: Connect this device to Wi-Fi or Ethernet so your phone can reach it on the local network.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverText
                )
            }
        }
    }
}

@Composable
private fun QrStepRow(stepNumber: String, text: String) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(NetflixCrimson.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stepNumber,
                style = MaterialTheme.typography.labelSmall,
                color = NetflixCrimson,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = SilverText,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun QrCodeCanvas(
    content: String,
    modifier: Modifier = Modifier
) {
    val bitMatrix: BitMatrix? = remember(content) {
        if (content.isBlank()) {
            null
        } else {
            runCatching {
                val hints = mapOf(
                    EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                    EncodeHintType.MARGIN to 1
                )
                QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, hints)
            }.getOrNull()
        }
    }

    Canvas(modifier = modifier) {
        drawRect(color = Color.White, size = size)
        val matrix = bitMatrix ?: return@Canvas
        val cols = matrix.width
        val rows = matrix.height
        if (cols <= 0 || rows <= 0) return@Canvas

        val cellW = size.width / cols.toFloat()
        val cellH = size.height / rows.toFloat()
        for (y in 0 until rows) {
            for (x in 0 until cols) {
                if (matrix.get(x, y)) {
                    drawRect(
                        color = Color.Black,
                        topLeft = Offset(x * cellW, y * cellH),
                        size = Size(cellW + 0.5f, cellH + 0.5f)
                    )
                }
            }
        }
    }
}
