package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.PlayerMode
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

@Composable
fun SettingsScreen(
    uiState: StreamFlixUiState,
    onSetProfileName: (String) -> Unit,
    onToggleParental: (Boolean) -> Unit,
    onSetOrChangePin: () -> Unit,
    onToggleKidsMode: () -> Unit,
    onToggleSessionUnlock: () -> Unit,
    onToggleGroupLock: (String) -> Unit,
    onSelectPlayerMode: (PlayerMode) -> Unit,
    onSelectExternalPackage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = uiState.settings
    var profileDraft by remember(settings.profileName) { mutableStateOf(settings.profileName) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "SETTINGS & CONTROLS",
                    style = MaterialTheme.typography.displaySmall,
                    color = PureWhite
                )
                Text(
                    text = "Manage parental PIN protection, Kids Safe Mode, and seamless external video player integration.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverText
                )
            }
        }

        // Profile Card
        item {
            SettingsCard(title = "Viewer Profile", icon = Icons.Filled.Person) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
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
                            .weight(1f)
                            .testTag("profile_name_input")
                    )
                    Button(
                        onClick = { onSetProfileName(profileDraft) },
                        colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = ObsidianBlack),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("Save", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Parental Controls Card
        item {
            SettingsCard(title = "Parental Controls", icon = Icons.Filled.Shield) {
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
                            imageVector = Icons.Filled.ChildCare,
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
                            imageVector = Icons.Filled.Key,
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
                                imageVector = if (uiState.isParentalSessionUnlocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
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

        // Category Locks from Loaded M3U
        if (uiState.activeGroups.isNotEmpty()) {
            item {
                Text(
                    text = "Lock Specific M3U Categories",
                    style = MaterialTheme.typography.titleLarge,
                    color = PureWhite
                )
            }
            items(uiState.activeGroups, key = { "lock_grp_$it" }) { group ->
                val isLocked = group in settings.lockedGroups
                Surface(
                    onClick = { onToggleGroupLock(group) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isLocked) NetflixCrimson.copy(alpha = 0.14f) else CharcoalSurface,
                    border = BorderStroke(1.dp, if (isLocked) NetflixCrimson else SubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = group,
                            style = MaterialTheme.typography.titleSmall,
                            color = PureWhite,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                contentDescription = null,
                                tint = if (isLocked) NetflixCrimson else MutedText,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isLocked) "LOCKED" else "OPEN",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isLocked) NetflixCrimson else SilverText
                            )
                        }
                    }
                }
            }
        }

        // External Player Integration Section
        item {
            SettingsCard(title = "Playback & External Player Integration", icon = Icons.Filled.PlayCircleOutline) {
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
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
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
        shape = RoundedCornerShape(14.dp),
        color = CharcoalSurface,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(bottom = 6.dp)
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = NetflixCrimson)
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
