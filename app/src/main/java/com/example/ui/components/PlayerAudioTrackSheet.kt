package com.example.ui.components

import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.HighCardSurface
import com.example.ui.theme.MutedText
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText
import com.example.ui.theme.SubtleBorder
import java.util.Locale

data class PlayerTrackOption(
    val id: String,
    val label: String,
    val detail: String,
    val trackGroup: TrackGroup,
    val trackIndex: Int,
    val isSelected: Boolean,
    val isSupported: Boolean
)

@OptIn(UnstableApi::class)
fun extractAudioTracks(tracks: Tracks): List<PlayerTrackOption> {
    val options = mutableListOf<PlayerTrackOption>()
    var counter = 0
    for (groupIdx in 0 until tracks.groups.size) {
        val group = tracks.groups[groupIdx]
        if (group.type != C.TRACK_TYPE_AUDIO) continue
        for (trackIdx in 0 until group.length) {
            counter++
            val format = group.getTrackFormat(trackIdx)
            val supported = group.isTrackSupported(trackIdx)
            val label = buildAudioTrackLabel(format, counter)
            val detail = buildAudioTrackDetail(format, supported)
            options.add(
                PlayerTrackOption(
                    id = "audio_${groupIdx}_$trackIdx",
                    label = label,
                    detail = detail,
                    trackGroup = group.mediaTrackGroup,
                    trackIndex = trackIdx,
                    isSelected = group.isTrackSelected(trackIdx),
                    isSupported = supported
                )
            )
        }
    }
    return options
}

@OptIn(UnstableApi::class)
fun extractSubtitleTracks(tracks: Tracks): List<PlayerTrackOption> {
    val options = mutableListOf<PlayerTrackOption>()
    var counter = 0
    for (groupIdx in 0 until tracks.groups.size) {
        val group = tracks.groups[groupIdx]
        if (group.type != C.TRACK_TYPE_TEXT) continue
        for (trackIdx in 0 until group.length) {
            counter++
            val format = group.getTrackFormat(trackIdx)
            val supported = group.isTrackSupported(trackIdx)
            val langName = resolveLanguageDisplayName(format.language)
            val rawLabel = format.label?.trim().orEmpty()
            val title = when {
                langName.isNotBlank() && rawLabel.isNotBlank() && !rawLabel.equals(langName, ignoreCase = true) ->
                    "$langName ($rawLabel)"
                langName.isNotBlank() -> langName
                rawLabel.isNotBlank() -> rawLabel
                else -> "Subtitle Track $counter"
            }
            val detail = when {
                !supported -> "Unsupported format"
                format.roleFlags and C.ROLE_FLAG_CAPTION != 0 -> "Closed Captions"
                format.selectionFlags and C.SELECTION_FLAG_FORCED != 0 -> "Forced"
                else -> "Subtitles"
            }
            options.add(
                PlayerTrackOption(
                    id = "sub_${groupIdx}_$trackIdx",
                    label = title,
                    detail = detail,
                    trackGroup = group.mediaTrackGroup,
                    trackIndex = trackIdx,
                    isSelected = group.isTrackSelected(trackIdx),
                    isSupported = supported
                )
            )
        }
    }
    return options
}

@OptIn(UnstableApi::class)
fun selectAudioTrack(exoPlayer: ExoPlayer, option: PlayerTrackOption) {
    val updated = exoPlayer.trackSelectionParameters
        .buildUpon()
        .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
        .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
        .addOverride(TrackSelectionOverride(option.trackGroup, listOf(option.trackIndex)))
        .build()
    exoPlayer.trackSelectionParameters = updated
}

@OptIn(UnstableApi::class)
fun selectSubtitleTrack(exoPlayer: ExoPlayer, option: PlayerTrackOption?) {
    val builder = exoPlayer.trackSelectionParameters
        .buildUpon()
        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
    if (option == null) {
        builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
    } else {
        builder
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .addOverride(TrackSelectionOverride(option.trackGroup, listOf(option.trackIndex)))
    }
    exoPlayer.trackSelectionParameters = builder.build()
}

internal fun resolveLanguageDisplayName(code: String?): String {
    val clean = code?.trim().orEmpty()
    if (clean.isBlank() || clean.equals("und", ignoreCase = true) || clean.equals("unknown", ignoreCase = true)) {
        return ""
    }
    val locale = Locale.forLanguageTag(clean.replace('_', '-'))
    val display = locale.getDisplayLanguage(Locale.ENGLISH).trim()
    return if (display.isNotBlank() && !display.equals(clean, ignoreCase = true)) {
        display.replaceFirstChar { it.uppercaseChar() }
    } else {
        clean.uppercase(Locale.ENGLISH)
    }
}

@OptIn(UnstableApi::class)
private fun buildAudioTrackLabel(format: Format, index: Int): String {
    val langName = resolveLanguageDisplayName(format.language)
    val rawLabel = format.label?.trim().orEmpty()
    val base = when {
        langName.isNotBlank() && rawLabel.isNotBlank() && !rawLabel.equals(langName, ignoreCase = true) ->
            "$langName · $rawLabel"
        langName.isNotBlank() -> langName
        rawLabel.isNotBlank() -> rawLabel
        else -> "Audio Track $index"
    }
    return if (format.roleFlags and C.ROLE_FLAG_DESCRIBES_VIDEO != 0) {
        "$base (Audio Description)"
    } else {
        base
    }
}

@OptIn(UnstableApi::class)
private fun buildAudioTrackDetail(format: Format, supported: Boolean): String {
    val parts = mutableListOf<String>()
    when (format.channelCount) {
        1 -> parts.add("Mono")
        2 -> parts.add("Stereo")
        6 -> parts.add("5.1 Surround")
        8 -> parts.add("7.1 Surround")
        else -> if (format.channelCount > 0) parts.add("${format.channelCount}ch")
    }
    val mime = format.sampleMimeType.orEmpty().lowercase(Locale.ENGLISH)
    val codecLabel = when {
        mime.contains("eac3") || mime.contains("ec-3") -> "Dolby Digital+"
        mime.contains("ac3") || mime.contains("ac-3") -> "Dolby Digital"
        mime.contains("dts") -> "DTS"
        mime.contains("mp4a") || mime.contains("aac") -> "AAC"
        mime.contains("opus") -> "Opus"
        mime.contains("flac") -> "FLAC"
        mime.contains("mpeg") -> "MP3"
        else -> ""
    }
    if (codecLabel.isNotBlank()) parts.add(codecLabel)
    if (format.bitrate > 0) {
        parts.add("${format.bitrate / 1000} kbps")
    }
    if (!supported) {
        parts.add("Hardware unsupported")
    }
    return parts.joinToString(" · ").ifBlank { "Default Audio" }
}

/**
 * Netflix-style "Audio & Subtitles" Overlay for Media3 ExoPlayer with full TV D-pad focus support.
 */
@Composable
fun PlayerAudioSubtitlesOverlay(
    audioTracks: List<PlayerTrackOption>,
    subtitleTracks: List<PlayerTrackOption>,
    onSelectAudio: (PlayerTrackOption) -> Unit,
    onSelectSubtitle: (PlayerTrackOption?) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val firstOptionFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { firstOptionFocus.requestFocus() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack.copy(alpha = 0.78f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .testTag("player_audio_sheet_overlay"),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 760.dp)
                .heightIn(max = 520.dp)
                .fillMaxWidth()
        ) {
            val isSideBySide = maxWidth >= 520.dp

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CharcoalSurface.copy(alpha = 0.97f),
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = StreamFlixIcons.Audiotrack,
                                contentDescription = null,
                                tint = NetflixCrimson,
                                modifier = Modifier.size(24.dp)
                            )
                            Column {
                                Text(
                                    text = "Audio & Subtitles",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = PureWhite,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${audioTracks.size} audio track${if (audioTracks.size == 1) "" else "s"} · ${subtitleTracks.size} subtitle${if (subtitleTracks.size == 1) "" else "s"} available",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverText
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .netflixTvFocusable(
                                    shape = RoundedCornerShape(10.dp),
                                    focusedScale = 1.08f,
                                    onClick = onDismiss
                                )
                                .background(ElevatedCardSurface)
                                .testTag("audio_sheet_close_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close Audio & Subtitles",
                                tint = PureWhite,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = SubtleBorder)
                    Spacer(modifier = Modifier.height(14.dp))

                    if (isSideBySide) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false),
                            horizontalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            AudioColumnSection(
                                audioTracks = audioTracks,
                                firstFocusRequester = firstOptionFocus,
                                onSelectAudio = onSelectAudio,
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState())
                            )
                            SubtitleColumnSection(
                                subtitleTracks = subtitleTracks,
                                onSelectSubtitle = onSelectSubtitle,
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState())
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            AudioColumnSection(
                                audioTracks = audioTracks,
                                firstFocusRequester = firstOptionFocus,
                                onSelectAudio = onSelectAudio,
                                modifier = Modifier.fillMaxWidth()
                            )
                            HorizontalDivider(color = SubtleBorder)
                            SubtitleColumnSection(
                                subtitleTracks = subtitleTracks,
                                onSelectSubtitle = onSelectSubtitle,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioColumnSection(
    audioTracks: List<PlayerTrackOption>,
    firstFocusRequester: FocusRequester,
    onSelectAudio: (PlayerTrackOption) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = StreamFlixIcons.Audiotrack,
                contentDescription = null,
                tint = SilverText,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "AUDIO TRACKS",
                style = MaterialTheme.typography.labelLarge,
                color = SilverText
            )
        }

        if (audioTracks.isEmpty()) {
            Text(
                text = "Default stream audio active (no alternate audio tracks detected in this stream).",
                style = MaterialTheme.typography.bodySmall,
                color = MutedText,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            audioTracks.forEachIndexed { idx, track ->
                TrackOptionRow(
                    title = track.label,
                    subtitle = track.detail,
                    isSelected = track.isSelected,
                    enabled = track.isSupported,
                    onClick = { onSelectAudio(track) },
                    modifier = Modifier
                        .then(if (idx == 0) Modifier.focusRequester(firstFocusRequester) else Modifier)
                        .testTag("audio_track_option_$idx")
                )
            }
        }
    }
}

@Composable
private fun SubtitleColumnSection(
    subtitleTracks: List<PlayerTrackOption>,
    onSelectSubtitle: (PlayerTrackOption?) -> Unit,
    modifier: Modifier = Modifier
) {
    val noneSelected = subtitleTracks.none { it.isSelected }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = StreamFlixIcons.Subtitles,
                contentDescription = null,
                tint = SilverText,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "SUBTITLES",
                style = MaterialTheme.typography.labelLarge,
                color = SilverText
            )
        }

        TrackOptionRow(
            title = "Off",
            subtitle = "No subtitles",
            isSelected = noneSelected,
            enabled = true,
            onClick = { onSelectSubtitle(null) },
            modifier = Modifier.testTag("subtitle_track_off")
        )

        subtitleTracks.forEachIndexed { idx, track ->
            TrackOptionRow(
                title = track.label,
                subtitle = track.detail,
                isSelected = track.isSelected,
                enabled = track.isSupported,
                onClick = { onSelectSubtitle(track) },
                modifier = Modifier.testTag("subtitle_track_option_$idx")
            )
        }
    }
}

@Composable
private fun TrackOptionRow(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .netflixTvFocusable(
                shape = RoundedCornerShape(10.dp),
                focusedScale = 1.03f,
                unfocusedBorderColor = if (isSelected) NetflixCrimson else SubtleBorder,
                onClick = { if (enabled) onClick() }
            )
            .background(
                when {
                    isSelected -> NetflixCrimson.copy(alpha = 0.18f)
                    enabled -> ElevatedCardSurface
                    else -> HighCardSurface.copy(alpha = 0.5f)
                }
            )
            .padding(horizontal = 14.dp, vertical = 11.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (enabled) PureWhite else MutedText,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isSelected) PureWhite.copy(alpha = 0.85f) else SilverText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (isSelected) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Selected",
                    tint = NetflixCrimson,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
