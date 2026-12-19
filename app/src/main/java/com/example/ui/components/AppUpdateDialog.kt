package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.update.AppUpdateState
import com.example.data.update.GitAppUpdater
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.MatchGreen
import com.example.ui.theme.MutedText
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText
import com.example.ui.theme.SubtleBorder

@Composable
fun AppUpdateDialog(
    currentVersionName: String,
    updateState: AppUpdateState,
    onDownloadAndInstall: () -> Unit,
    onInstallReadyApk: () -> Unit,
    onRequestInstallPermission: () -> Unit,
    onSkipVersion: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val release = when (updateState) {
        is AppUpdateState.UpdateAvailable -> updateState.release
        is AppUpdateState.Downloading -> updateState.release
        is AppUpdateState.PermissionRequired -> updateState.release
        is AppUpdateState.ReadyToInstall -> updateState.release
        is AppUpdateState.Error -> updateState.release
        else -> null
    } ?: return

    val isDownloading = updateState is AppUpdateState.Downloading

    AlertDialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        containerColor = GlassSurface,
        titleContentColor = PureWhite,
        textContentColor = SilverText,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = NetflixCrimson.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, CrimsonBright.copy(alpha = 0.5f)),
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = StreamFlixIcons.Download,
                        contentDescription = null,
                        tint = CrimsonBright,
                        modifier = Modifier.padding(9.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (updateState) {
                            is AppUpdateState.Downloading -> "Downloading Update"
                            is AppUpdateState.PermissionRequired -> "Allow App Installs"
                            is AppUpdateState.ReadyToInstall -> "Ready to Install"
                            is AppUpdateState.Error -> "Update Failed"
                            else -> "New Update Available"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "v$currentVersionName  →  v${release.versionName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MatchGreen
                    )
                }
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianBlack,
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = release.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = PureWhite,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${release.apkFileName} · ${GitAppUpdater.formatBytes(release.apkSizeBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (release.releaseNotes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = release.releaseNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText,
                                modifier = Modifier
                                    .heightIn(max = 180.dp)
                                    .verticalScroll(rememberScrollState())
                            )
                        }
                    }
                }

                when (updateState) {
                    is AppUpdateState.Downloading -> {
                        val isIndeterminate = updateState.progress < 0f
                        val percentText = if (isIndeterminate) {
                            "Downloading…"
                        } else {
                            "${(updateState.progress * 100f).toInt().coerceIn(0, 100)}%"
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (isIndeterminate) {
                                LinearProgressIndicator(
                                    color = NetflixCrimson,
                                    trackColor = ElevatedCardSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .testTag("update_dialog_progress")
                                )
                            } else {
                                LinearProgressIndicator(
                                    progress = { updateState.progress.coerceIn(0f, 1f) },
                                    color = NetflixCrimson,
                                    trackColor = ElevatedCardSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .testTag("update_dialog_progress")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = percentText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = PureWhite
                                )
                                Text(
                                    text = if (updateState.totalBytes > 0L) {
                                        "${GitAppUpdater.formatBytes(updateState.downloadedBytes)} / ${GitAppUpdater.formatBytes(updateState.totalBytes)}"
                                    } else {
                                        GitAppUpdater.formatBytes(updateState.downloadedBytes)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SilverText
                                )
                            }
                        }
                    }

                    is AppUpdateState.PermissionRequired -> {
                        Text(
                            text = "Android requires permission to install updates from this app. Enable \"Allow from this source\" and return here to finish installing without uninstalling.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText
                        )
                    }

                    is AppUpdateState.ReadyToInstall -> {
                        Text(
                            text = "Update downloaded. Tap Install Update to upgrade in place while keeping your profiles, playlists, and settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MatchGreen
                        )
                    }

                    is AppUpdateState.Error -> {
                        Text(
                            text = updateState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonBright
                        )
                    }

                    else -> {
                        Text(
                            text = "Installs over your current app without uninstalling. All profiles, playlists, and settings stay intact.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText
                        )
                    }
                }

                if (updateState is AppUpdateState.UpdateAvailable || updateState is AppUpdateState.Error) {
                    OutlinedButton(
                        onClick = { onSkipVersion(release.tagName) },
                        border = BorderStroke(1.dp, GlassBorder),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("update_dialog_skip_button")
                    ) {
                        Text("Skip v${release.versionName}", color = SilverText)
                    }
                }
            }
        },
        confirmButton = {
            when (updateState) {
                is AppUpdateState.Downloading -> {
                    Button(
                        onClick = {},
                        enabled = false,
                        colors = ButtonDefaults.buttonColors(
                            disabledContainerColor = ElevatedCardSurface,
                            disabledContentColor = SilverText
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("update_dialog_downloading_button")
                    ) {
                        Text("Downloading…")
                    }
                }

                is AppUpdateState.PermissionRequired -> {
                    Button(
                        onClick = onRequestInstallPermission,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NetflixCrimson,
                            contentColor = PureWhite
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("update_dialog_allow_button")
                    ) {
                        Text("Allow & Install")
                    }
                }

                is AppUpdateState.ReadyToInstall -> {
                    Button(
                        onClick = onInstallReadyApk,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MatchGreen,
                            contentColor = ObsidianBlack
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("update_dialog_install_button")
                    ) {
                        Text("Install Update", fontWeight = FontWeight.Bold)
                    }
                }

                else -> {
                    Button(
                        onClick = onDownloadAndInstall,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NetflixCrimson,
                            contentColor = PureWhite
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("update_dialog_update_button")
                    ) {
                        Icon(
                            imageVector = StreamFlixIcons.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (updateState is AppUpdateState.Error) "Retry Update" else "Update Now")
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isDownloading,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("update_dialog_later_button")
            ) {
                Text("Later", color = if (isDownloading) MutedText else SilverText)
            }
        }
    )
}
