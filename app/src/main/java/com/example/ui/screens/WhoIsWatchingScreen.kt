package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.UserProfile
import com.example.ui.components.StreamFlixIcons
import com.example.ui.components.StreamFlixWordmark
import com.example.ui.components.netflixTvFocusable
import androidx.compose.ui.draw.drawBehind
import com.example.ui.theme.AmbientIndigo
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.MutedText
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText
import com.example.ui.theme.SubtleBorder

private data class AvatarPalette(
    val start: Color,
    val end: Color,
    val label: String
)

private val profilePalettes = listOf(
    AvatarPalette(Color(0xFFE50914), Color(0xFF8C060D), "Crimson"),
    AvatarPalette(Color(0xFF0071EB), Color(0xFF003B8E), "Cobalt"),
    AvatarPalette(Color(0xFF00B884), Color(0xFF006B4E), "Emerald"),
    AvatarPalette(Color(0xFFFFB703), Color(0xFFFB5607), "Sunset"),
    AvatarPalette(Color(0xFF8338EC), Color(0xFF4A148C), "Violet"),
    AvatarPalette(Color(0xFF06B6D4), Color(0xFF155E75), "Cyan")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WhoIsWatchingScreen(
    profiles: List<UserProfile>,
    activeProfileId: String,
    hasParentalPin: Boolean,
    onSelectProfile: (UserProfile) -> Unit,
    onAddProfile: (name: String, avatarIndex: Int, isKids: Boolean) -> Unit,
    onUpdateProfile: (UserProfile) -> Unit,
    onDeleteProfile: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var isManaging by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<UserProfile?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val initialFocusRequester = remember { FocusRequester() }
    LaunchedEffect(profiles.size) {
        runCatching { initialFocusRequester.requestFocus() }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(NetflixCrimson.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(size.width * 0.25f, size.height * 0.14f),
                        radius = size.maxDimension * 0.65f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(AmbientIndigo.copy(alpha = 0.45f), Color.Transparent),
                        center = Offset(size.width * 0.80f, size.height * 0.82f),
                        radius = size.maxDimension * 0.62f
                    )
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("who_is_watching_screen")
    ) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val isWide = screenWidth >= 600.dp
        val avatarSize = if (isWide) {
            minOf(screenHeight * 0.18f, screenWidth * 0.105f).coerceIn(72.dp, 96.dp)
        } else {
            (screenWidth * 0.24f).coerceIn(78.dp, 98.dp)
        }
        val tileSpacing = if (isWide) {
            (screenWidth * 0.024f).coerceIn(18.dp, 28.dp)
        } else {
            18.dp
        }
        val horizontalPadding = if (isWide) (screenWidth * 0.045f).coerceIn(24.dp, 48.dp) else 20.dp
        val verticalPadding = if (isWide) 16.dp else 20.dp
        val titleTopSpacer = if (isWide) (screenHeight * 0.03f).coerceIn(12.dp, 22.dp) else 18.dp
        val gridTopSpacer = if (isWide) (screenHeight * 0.045f).coerceIn(18.dp, 30.dp) else 24.dp
        val buttonTopSpacer = if (isWide) (screenHeight * 0.05f).coerceIn(20.dp, 32.dp) else 26.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = horizontalPadding, vertical = verticalPadding)
                .heightIn(min = (screenHeight - verticalPadding * 2).coerceAtLeast(0.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Centered StreamFlix Wordmark (+ optional EDIT MODE pill)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StreamFlixWordmark(compact = false, mini = isWide)
                if (isManaging) {
                    Surface(
                        color = NetflixCrimson.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, NetflixCrimson)
                    ) {
                        Text(
                            text = "EDIT MODE",
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(titleTopSpacer))

            Text(
                text = if (isManaging) "Manage Profiles" else "Who's watching?",
                style = if (isWide) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall,
                color = PureWhite,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = if (isManaging) {
                    "Select a profile to edit its name, avatar, or Kids mode"
                } else {
                    "Choose a profile to load your watchlist and Continue Watching"
                },
                style = MaterialTheme.typography.bodySmall,
                color = SilverText,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(gridTopSpacer))

            // Netflix Profile Tiles Grid / Row (compact circular avatars centered on screen)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(tileSpacing, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(if (isWide) 18.dp else 16.dp, Alignment.CenterVertically),
                maxItemsInEachRow = if (isWide) 6 else 2,
                modifier = Modifier.fillMaxWidth()
            ) {
                profiles.forEachIndexed { index, profile ->
                    val isDefaultFocusTarget = profile.id == activeProfileId ||
                        (profiles.none { it.id == activeProfileId } && index == 0)

                    ProfileTileCard(
                        profile = profile,
                        avatarSize = avatarSize,
                        isActive = profile.id == activeProfileId,
                        isManaging = isManaging,
                        showLockHint = !profile.isKids && hasParentalPin,
                        onClick = {
                            if (isManaging) {
                                editingProfile = profile
                            } else {
                                onSelectProfile(profile)
                            }
                        },
                        modifier = Modifier
                            .then(
                                if (isDefaultFocusTarget) {
                                    Modifier.focusRequester(initialFocusRequester)
                                } else {
                                    Modifier
                                }
                            )
                            .testTag("profile_tile_${profile.id}")
                    )
                }

                // Add Profile Tile (up to 6 profiles)
                if (profiles.size < 6) {
                    AddProfileTileCard(
                        avatarSize = avatarSize,
                        onClick = { showAddDialog = true },
                        modifier = Modifier.testTag("profile_add_tile")
                    )
                }
            }

            Spacer(modifier = Modifier.height(buttonTopSpacer))

            // Manage Profiles / Done Button (frosted cinema glass pill)
            var manageFocused by remember { mutableStateOf(false) }
            Box(
                modifier = Modifier
                    .onFocusChanged { manageFocused = it.isFocused }
                    .netflixTvFocusable(
                        shape = RoundedCornerShape(999.dp),
                        focusedScale = 1.05f,
                        focusedBorderColor = PureWhite,
                        unfocusedBorderColor = if (isManaging) PureWhite else GlassBorder,
                        onClick = { isManaging = !isManaging }
                    )
                    .background(
                        when {
                            isManaging -> PureWhite
                            manageFocused -> ElevatedCardSurface
                            else -> GlassSurface
                        }
                    )
                    .padding(horizontal = 24.dp, vertical = 11.dp)
                    .testTag("manage_profiles_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isManaging) Icons.Filled.Check else Icons.Filled.Edit,
                        contentDescription = null,
                        tint = if (isManaging) ObsidianBlack else if (manageFocused) PureWhite else SilverText,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isManaging) "Done" else "Manage Profiles",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isManaging) ObsidianBlack else if (manageFocused) PureWhite else SilverText,
                        letterSpacing = 0.8.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        ProfileEditorDialog(
            title = "Add Profile",
            initialName = "",
            initialAvatarIndex = profiles.size % profilePalettes.size,
            initialIsKids = false,
            canDelete = false,
            onDismiss = { showAddDialog = false },
            onSave = { name, avatarIdx, isKids ->
                onAddProfile(name, avatarIdx, isKids)
                showAddDialog = false
            },
            onDelete = {}
        )
    }

    editingProfile?.let { current ->
        ProfileEditorDialog(
            title = "Edit Profile",
            initialName = current.name,
            initialAvatarIndex = current.avatarIndex,
            initialIsKids = current.isKids,
            canDelete = profiles.size > 1,
            onDismiss = { editingProfile = null },
            onSave = { name, avatarIdx, isKids ->
                onUpdateProfile(
                    current.copy(
                        name = name,
                        avatarIndex = avatarIdx,
                        isKids = isKids
                    )
                )
                editingProfile = null
            },
            onDelete = {
                onDeleteProfile(current.id)
                editingProfile = null
            }
        )
    }
}

@Composable
private fun ProfileTileCard(
    profile: UserProfile,
    avatarSize: Dp,
    isActive: Boolean,
    isManaging: Boolean,
    showLockHint: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val palette = profilePalettes[profile.avatarIndex.mod(profilePalettes.size)]
    val glowAlpha by animateFloatAsState(
        targetValue = if (focused) 0.52f else if (isActive) 0.22f else 0f,
        label = "profile_halo_alpha"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.width(avatarSize + 16.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(avatarSize + 12.dp)
                .drawBehind {
                    if (glowAlpha > 0.01f) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(palette.start.copy(alpha = glowAlpha), Color.Transparent)
                            ),
                            radius = size.minDimension * 0.62f
                        )
                    }
                }
        ) {
            Box(
                modifier = Modifier
                    .size(avatarSize)
                    .onFocusChanged { focused = it.isFocused }
                    .netflixTvFocusable(
                        shape = CircleShape,
                        focusedScale = 1.09f,
                        focusedBorderWidth = 2.5.dp,
                        focusedBorderColor = PureWhite,
                        unfocusedBorderColor = if (isActive) palette.start.copy(alpha = 0.8f) else GlassBorder,
                        onClick = onClick
                    )
                    .clip(CircleShape)
            ) {
                ProfileAvatarArtwork(
                    avatarIndex = profile.avatarIndex,
                    isKids = profile.isKids,
                    modifier = Modifier.fillMaxSize()
                )

                // Edit overlay when in Manage Profiles mode
                androidx.compose.animation.AnimatedVisibility(
                    visible = isManaging,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ObsidianBlack.copy(alpha = 0.56f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = ObsidianBlack.copy(alpha = 0.82f),
                            border = BorderStroke(1.5.dp, PureWhite),
                            modifier = Modifier.size((avatarSize * 0.42f).coerceIn(32.dp, 40.dp))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Edit ${profile.name}",
                                    tint = PureWhite,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (showLockHint && !isManaging) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "PIN protected",
                    tint = if (focused) PureWhite else MutedText,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = profile.name,
                style = MaterialTheme.typography.titleSmall,
                color = if (focused || isActive) PureWhite else SilverText,
                fontWeight = if (focused || isActive) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
        if (isActive && !isManaging) {
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .width(18.dp)
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.start)
            )
        }
    }
}

@Composable
private fun AddProfileTileCard(
    avatarSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.width(avatarSize + 10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(avatarSize)
                .onFocusChanged { focused = it.isFocused }
                .netflixTvFocusable(
                    shape = CircleShape,
                    focusedScale = 1.08f,
                    focusedBorderWidth = 2.5.dp,
                    focusedBorderColor = PureWhite,
                    unfocusedBorderColor = SubtleBorder,
                    onClick = onClick
                )
                .clip(CircleShape)
                .background(if (focused) ElevatedCardSurface else CharcoalSurface),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = CircleShape,
                color = if (focused) PureWhite else ElevatedCardSurface,
                modifier = Modifier.size((avatarSize * 0.46f).coerceIn(34.dp, 46.dp))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Add Profile",
                        tint = if (focused) ObsidianBlack else SilverText,
                        modifier = Modifier.size((avatarSize * 0.28f).coerceIn(20.dp, 28.dp))
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Add Profile",
            style = MaterialTheme.typography.titleSmall,
            color = if (focused) PureWhite else SilverText,
            fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

/**
 * Iconic Netflix-inspired square profile avatar rendered crisp at any size (Profile Picker, TV Rail, Top Bar).
 */
@Composable
fun ProfileAvatarArtwork(
    avatarIndex: Int,
    isKids: Boolean,
    modifier: Modifier = Modifier,
    showKidsBadge: Boolean = true
) {
    val palette = profilePalettes[avatarIndex.mod(profilePalettes.size)]
    Box(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    colors = listOf(palette.start, palette.end)
                )
            )
    ) {
        // Minimalist geometric smiling face (classic Netflix avatar vibe)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val eyeRadius = w * 0.075f
            val eyeY = h * 0.36f
            val leftEyeX = w * 0.30f
            val rightEyeX = w * 0.70f

            // Subtle top highlight sheen
            drawCircle(
                color = Color.White.copy(alpha = 0.10f),
                radius = w * 0.55f,
                center = Offset(w * 0.2f, h * 0.1f)
            )

            // Eyes
            drawCircle(
                color = Color.White,
                radius = eyeRadius,
                center = Offset(leftEyeX, eyeY)
            )
            drawCircle(
                color = Color.White,
                radius = eyeRadius,
                center = Offset(rightEyeX, eyeY)
            )

            // Asymmetric playful Netflix-style grin arc
            drawArc(
                color = Color.White,
                startAngle = 18f,
                sweepAngle = 144f,
                useCenter = false,
                topLeft = Offset(w * 0.22f, h * 0.34f),
                size = Size(w * 0.56f, h * 0.36f),
                style = Stroke(width = (w * 0.065f).coerceAtLeast(2.5f), cap = StrokeCap.Round)
            )
        }

        if (isKids && showKidsBadge) {
            Surface(
                color = ObsidianBlack.copy(alpha = 0.78f),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 5.dp)
            ) {
                Text(
                    text = "KIDS",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = Color(0xFFFFD166),
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun ProfileEditorDialog(
    title: String,
    initialName: String,
    initialAvatarIndex: Int,
    initialIsKids: Boolean,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, avatarIndex: Int, isKids: Boolean) -> Unit,
    onDelete: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var avatarIndex by remember { mutableIntStateOf(initialAvatarIndex) }
    var isKids by remember { mutableStateOf(initialIsKids) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalSurface,
        titleContentColor = PureWhite,
        textContentColor = SilverText,
        shape = RoundedCornerShape(14.dp),
        title = {
            Text(text = title, style = MaterialTheme.typography.headlineSmall)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ProfileAvatarArtwork(
                        avatarIndex = avatarIndex,
                        isKids = isKids,
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 20) name = it },
                        label = { Text("Profile Name") },
                        placeholder = { Text("e.g., Alex, Living Room") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PureWhite,
                            unfocusedBorderColor = SubtleBorder,
                            focusedTextColor = PureWhite,
                            unfocusedTextColor = PureWhite,
                            focusedLabelColor = PureWhite,
                            unfocusedLabelColor = SilverText,
                            cursorColor = NetflixCrimson
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Avatar Color",
                        style = MaterialTheme.typography.labelLarge,
                        color = SilverText
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        profilePalettes.forEachIndexed { idx, palette ->
                            val selected = avatarIndex == idx
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(palette.start, palette.end)))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) PureWhite else SubtleBorder,
                                        shape = CircleShape
                                    )
                                    .clickable { avatarIndex = idx },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Selected",
                                        tint = PureWhite,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Kids Profile",
                            style = MaterialTheme.typography.titleSmall,
                            color = PureWhite
                        )
                        Text(
                            text = "Auto-enables Kids Safe Mode & Parental Controls",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText
                        )
                    }
                    Switch(
                        checked = isKids,
                        onCheckedChange = { isKids = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PureWhite,
                            checkedTrackColor = NetflixCrimson
                        )
                    )
                }

                if (canDelete) {
                    OutlinedButton(
                        onClick = onDelete,
                        border = BorderStroke(1.dp, NetflixCrimson.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = StreamFlixIcons.DeleteOutline,
                            contentDescription = null,
                            tint = NetflixCrimson,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete Profile", color = NetflixCrimson)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalName = name.trim().ifEmpty { if (isKids) "Kids" else "Viewer" }
                    onSave(finalName, avatarIndex, isKids)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = NetflixCrimson,
                    contentColor = PureWhite
                )
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = SilverText)
            }
        }
    )
}
