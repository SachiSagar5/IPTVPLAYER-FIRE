package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ContentType
import com.example.data.model.MediaItemEntity
import com.example.data.model.SeriesGroup
import com.example.ui.components.ArtworkImage
import com.example.ui.components.EpisodeRowSkeleton
import com.example.ui.components.StreamFlixIcons
import com.example.ui.components.fallbackDrawableFor
import com.example.ui.components.netflixTvFocusable
import com.example.ui.components.rememberRegisteredFocusRequester
import com.example.ui.components.rememberShimmerBrush
import com.example.ui.theme.OutfitDisplayFamily
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.HighCardSurface
import com.example.ui.theme.LivePulseRed
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText
import com.example.ui.theme.SubtleBorder
import kotlinx.coroutines.delay

private val DetailCanvasBlack = Color(0xFF08080A)
private val ActionSmokyGray = Color(0xFF424248)
private val ActionSmokyFocused = Color(0xFF5B5B64)
private val CastCardDark = Color(0xFF1A1A1E)
private val CastRoleGray = Color(0xFF888892)

internal data class DetailCreditMember(
    val name: String,
    val role: String
)

private val creditLinePrefixRegex = Regex(
    """^(?:cast|actors|starring|director|directors)\s*[:\-]\s*(.+)$""",
    RegexOption.IGNORE_CASE
)
private val roleInParensRegex = Regex("""^(.+?)\s*\(([^)]+)\)\s*$""")
private val roleWithAsRegex = Regex("""^(.+?)\s+as\s+(.+)$""", RegexOption.IGNORE_CASE)

internal fun parseDetailCredits(rawDescription: String): Pair<String, List<DetailCreditMember>> {
    if (rawDescription.isBlank()) return "" to emptyList()
    val synopsisLines = mutableListOf<String>()
    val credits = mutableListOf<DetailCreditMember>()
    val seenNames = LinkedHashSet<String>()

    rawDescription.lines().forEach { line ->
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return@forEach
        val isDirectorLine = trimmed.startsWith("director", ignoreCase = true) &&
            (trimmed.contains(':') || trimmed.contains('-'))
        val match = creditLinePrefixRegex.find(trimmed)
        if (match != null) {
            val payload = match.groupValues[1]
            val entries = payload.split(',', ';', '|')
                .map { it.trim() }
                .filter { it.length >= 2 }
            entries.forEach { rawEntry ->
                val parens = roleInParensRegex.find(rawEntry)
                val asMatch = if (parens == null) roleWithAsRegex.find(rawEntry) else null
                val personName = when {
                    parens != null -> parens.groupValues[1].trim()
                    asMatch != null -> asMatch.groupValues[1].trim()
                    else -> rawEntry
                }
                val personRole = when {
                    parens != null -> parens.groupValues[2].trim()
                    asMatch != null -> asMatch.groupValues[2].trim()
                    isDirectorLine -> "Director"
                    else -> "Cast"
                }
                if (personName.isNotBlank() && seenNames.add(personName.lowercase())) {
                    credits.add(DetailCreditMember(name = personName, role = personRole))
                }
            }
        } else {
            synopsisLines.add(trimmed)
        }
    }

    return synopsisLines.joinToString("\n").trim() to credits.take(16)
}

internal fun splitDetailHeroTitle(title: String, fallbackSub: String): Pair<String, String> {
    val clean = title.trim()
    if (clean.isEmpty()) return "" to fallbackSub
    val colonIdx = clean.indexOf(':')
    if (colonIdx in 1 until clean.lastIndex) {
        val left = clean.substring(0, colonIdx + 1).trim()
        val right = clean.substring(colonIdx + 1).trim()
        if (right.isNotBlank()) return left.uppercase() to right.uppercase()
    }
    for (sep in listOf(" - ", " | ", " – ")) {
        val idx = clean.indexOf(sep)
        if (idx in 1 until clean.lastIndex) {
            val left = clean.substring(0, idx).trim()
            val right = clean.substring(idx + sep.length).trim()
            if (right.isNotBlank()) return left.uppercase() to right.uppercase()
        }
    }
    val words = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
    if (words.size >= 3) {
        val splitAt = (words.size + 1) / 2
        val top = words.take(splitAt).joinToString(" ").uppercase()
        val bottom = words.drop(splitAt).joinToString(" ").uppercase()
        return top to bottom
    }
    return clean.uppercase() to fallbackSub.uppercase()
}

@Composable
fun MediaDetailScreen(
    item: MediaItemEntity,
    relatedItems: List<MediaItemEntity>,
    isPlayerOpen: Boolean,
    isItemLocked: (MediaItemEntity) -> Boolean,
    onPlay: (MediaItemEntity) -> Unit,
    onPlayFromStart: (MediaItemEntity) -> Unit,
    onExternalPlay: (MediaItemEntity) -> Unit,
    onToggleWatchlist: (MediaItemEntity) -> Unit,
    onSelectRelated: (MediaItemEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val playButtonFocusRequester = remember(item.id) { FocusRequester() }
    var wasPlayerOpen by remember { mutableStateOf(false) }

    LaunchedEffect(item.id) {
        delay(60L)
        runCatching { playButtonFocusRequester.requestFocus() }
    }

    LaunchedEffect(isPlayerOpen) {
        if (wasPlayerOpen && !isPlayerOpen) {
            delay(70L)
            runCatching { playButtonFocusRequester.requestFocus() }
        }
        wasPlayerOpen = isPlayerOpen
    }

    val hasResume = item.hasResumePosition
    val resumeMeta = remember(item.lastPositionMs, item.durationMs) {
        if (!hasResume) {
            null
        } else {
            val watched = "${item.formattedResumeTime()} watched"
            val left = item.formattedRemainingTime()
            if (left.isNotBlank()) "$watched · $left" else watched
        }
    }
    val (cleanSynopsis, castCredits) = remember(item.description) {
        parseDetailCredits(item.description)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(DetailCanvasBlack)
            .testTag("media_detail_screen")
    ) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val isWide = screenWidth >= 600.dp
        val horizontalMargin = if (isWide) 36.dp else 20.dp
        val heroHeight = if (isWide) {
            (screenHeight * 0.46f).coerceIn(260.dp, 370.dp)
        } else {
            320.dp
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 56.dp)
        ) {
            item {
                DetailHeroStage(
                    title = item.title,
                    logoUrl = item.logoUrl,
                    contentType = item.contentType,
                    seed = item.id.toInt(),
                    year = item.year,
                    rating = item.ratingLabel,
                    groupTitle = item.groupTitle,
                    synopsis = cleanSynopsis,
                    isInWatchlist = item.isInWatchlist,
                    playButtonText = if (hasResume) "Resume · ${item.formattedResumeTime()}" else "Play",
                    resumeProgressFraction = if (hasResume) item.progressFraction else 0f,
                    resumeSummaryText = resumeMeta,
                    playButtonFocusRequester = playButtonFocusRequester,
                    heroHeight = heroHeight,
                    horizontalMargin = horizontalMargin,
                    isWide = isWide,
                    onPlay = { onPlay(item) },
                    onStartOver = if (hasResume) {
                        { onPlayFromStart(item) }
                    } else {
                        null
                    },
                    onExternalPlay = { onExternalPlay(item) },
                    onToggleWatchlist = { onToggleWatchlist(item) },
                    onBack = onBack
                )
            }

            if (castCredits.isNotEmpty()) {
                item {
                    DetailCastRow(
                        credits = castCredits,
                        horizontalMargin = horizontalMargin,
                        isWide = isWide
                    )
                }
            }

            if (relatedItems.isNotEmpty()) {
                item {
                    DetailYouMayLikeMediaRow(
                        items = relatedItems.take(14),
                        isItemLocked = isItemLocked,
                        horizontalMargin = horizontalMargin,
                        isWide = isWide,
                        onSelect = onSelectRelated
                    )
                }
            }
        }
    }
}

@Composable
fun SeriesDetailScreen(
    series: SeriesGroup,
    relatedSeries: List<SeriesGroup> = emptyList(),
    isLoadingEpisodes: Boolean,
    isPlayerOpen: Boolean,
    isSeriesLocked: (SeriesGroup) -> Boolean = { false },
    onPlayEpisode: (MediaItemEntity) -> Unit,
    onPlayEpisodeFromStart: (MediaItemEntity) -> Unit,
    onExternalPlayEpisode: (MediaItemEntity) -> Unit,
    onToggleWatchlist: (SeriesGroup) -> Unit,
    onSelectRelatedSeries: (SeriesGroup) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val focusRegistry = remember(series.seriesName) { mutableMapOf<String, FocusRequester>() }
    val playButtonFocusRequester = rememberRegisteredFocusRequester("series_header_play", focusRegistry)
    var lastLaunchedKey by remember(series.seriesName) { mutableStateOf("series_header_play") }
    var wasPlayerOpen by remember { mutableStateOf(false) }

    LaunchedEffect(series.seriesName) {
        delay(60L)
        runCatching { playButtonFocusRequester.requestFocus() }
    }

    LaunchedEffect(isPlayerOpen) {
        if (wasPlayerOpen && !isPlayerOpen) {
            delay(70L)
            runCatching {
                focusRegistry[lastLaunchedKey]?.requestFocus() ?: playButtonFocusRequester.requestFocus()
            }
        }
        wasPlayerOpen = isPlayerOpen
    }

    val seasonsMap = remember(series) { series.seasons }
    val seasonNumbers = remember(seasonsMap) { seasonsMap.keys.toList() }
    val primaryEp = series.primaryEpisode
    var selectedSeason by remember(series.seriesName, primaryEp.seasonNumber) {
        mutableIntStateOf(
            if (primaryEp.seasonNumber in seasonNumbers) primaryEp.seasonNumber
            else seasonNumbers.firstOrNull() ?: 1
        )
    }
    val episodesInSeason = seasonsMap[selectedSeason] ?: series.episodes
    val hasResume = primaryEp.hasResumePosition
    val resumeMeta = remember(primaryEp.id, primaryEp.lastPositionMs, primaryEp.durationMs) {
        if (!hasResume) {
            null
        } else {
            val base = "S${primaryEp.seasonNumber}:E${primaryEp.episodeNumber} · ${primaryEp.formattedResumeTime()} watched"
            val rem = primaryEp.formattedRemainingTime()
            if (rem.isNotBlank()) "$base · $rem" else base
        }
    }
    val (cleanSynopsis, castCredits) = remember(series.description) {
        parseDetailCredits(series.description)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(DetailCanvasBlack)
            .testTag("series_detail_screen")
    ) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val isWide = screenWidth >= 600.dp
        val horizontalMargin = if (isWide) 36.dp else 20.dp
        val heroHeight = if (isWide) {
            (screenHeight * 0.46f).coerceIn(260.dp, 370.dp)
        } else {
            320.dp
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 56.dp)
        ) {
            item {
                DetailHeroStage(
                    title = series.seriesName,
                    logoUrl = series.posterUrl,
                    contentType = ContentType.SERIES,
                    seed = primaryEp.id.toInt(),
                    year = series.year,
                    rating = series.ratingLabel,
                    groupTitle = "${series.groupTitle} · ${seasonNumbers.size} Season${if (seasonNumbers.size == 1) "" else "s"}",
                    synopsis = cleanSynopsis,
                    isInWatchlist = series.isInWatchlist,
                    playButtonText = if (hasResume) {
                        "Resume S${primaryEp.seasonNumber} E${primaryEp.episodeNumber}"
                    } else {
                        "Play S${primaryEp.seasonNumber} E${primaryEp.episodeNumber}"
                    },
                    resumeProgressFraction = if (hasResume) primaryEp.progressFraction else 0f,
                    resumeSummaryText = resumeMeta,
                    playButtonFocusRequester = playButtonFocusRequester,
                    heroHeight = heroHeight,
                    horizontalMargin = horizontalMargin,
                    isWide = isWide,
                    onPlay = {
                        lastLaunchedKey = "series_header_play"
                        onPlayEpisode(primaryEp)
                    },
                    onStartOver = if (hasResume) {
                        {
                            lastLaunchedKey = "series_header_play"
                            onPlayEpisodeFromStart(primaryEp)
                        }
                    } else {
                        null
                    },
                    onExternalPlay = { onExternalPlayEpisode(primaryEp) },
                    onToggleWatchlist = { onToggleWatchlist(series) },
                    onBack = onBack
                )
            }

            if (castCredits.isNotEmpty()) {
                item {
                    DetailCastRow(
                        credits = castCredits,
                        horizontalMargin = horizontalMargin,
                        isWide = isWide
                    )
                }
            }

            // Season Selector Pills & Episodes Header
            item {
                Column(modifier = Modifier.padding(horizontal = horizontalMargin, vertical = 14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Episodes",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = if (isWide) 19.sp else 17.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = PureWhite
                        )
                        if (isLoadingEpisodes) {
                            CircularProgressIndicator(
                                color = NetflixCrimson,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Syncing Stalker seasons…",
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(seasonNumbers) { seasonNum ->
                            val active = seasonNum == selectedSeason
                            FilterChip(
                                selected = active,
                                onClick = { selectedSeason = seasonNum },
                                label = { Text("Season $seasonNum") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PureWhite,
                                    selectedLabelColor = ObsidianBlack,
                                    containerColor = ActionSmokyGray.copy(alpha = 0.72f),
                                    labelColor = PureWhite
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = active,
                                    borderColor = Color.Transparent
                                )
                            )
                        }
                    }
                }
            }

            // Episodes Loading Skeletons when fetching Stalker seasons/episodes on demand
            if (isLoadingEpisodes) {
                items(4, key = { "ep_skel_$it" }) { idx ->
                    val shimmerBrush = rememberShimmerBrush()
                    EpisodeRowSkeleton(
                        isWide = isWide,
                        horizontalMargin = horizontalMargin,
                        brush = shimmerBrush,
                        modifier = if (idx == 0) Modifier.testTag("episode_list_skeleton") else Modifier
                    )
                }
            }

            // Episodes List
            if (!isLoadingEpisodes || episodesInSeason.size > 1) {
                items(episodesInSeason, key = { "ep_${it.id}" }) { episode ->
                val epKey = "ep_${episode.id}"
                val epFocusRequester = rememberRegisteredFocusRequester(epKey, focusRegistry)
                var epFocused by remember { mutableStateOf(false) }
                Surface(
                    onClick = {
                        lastLaunchedKey = epKey
                        onPlayEpisode(episode)
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = if (epFocused) HighCardSurface else CastCardDark,
                    border = BorderStroke(
                        width = if (epFocused) 2.dp else 1.dp,
                        color = when {
                            epFocused -> PureWhite
                            episode.hasResumePosition -> NetflixCrimson.copy(alpha = 0.65f)
                            else -> Color.White.copy(alpha = 0.06f)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalMargin, vertical = 5.dp)
                        .focusRequester(epFocusRequester)
                        .onFocusChanged {
                            epFocused = it.isFocused
                            if (it.isFocused) lastLaunchedKey = epKey
                        }
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = if (isWide) 152.dp else 124.dp, height = if (isWide) 86.dp else 70.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ElevatedCardSurface)
                            ) {
                                ArtworkImage(
                                    url = episode.logoUrl.ifBlank { series.posterUrl },
                                    fallbackRes = fallbackDrawableFor(ContentType.SERIES, episode.id.toInt()),
                                    contentDescription = episode.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(ObsidianBlack.copy(alpha = 0.72f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = "Play Episode",
                                        tint = PureWhite,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                if (episode.progressFraction > 0.01f) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .fillMaxWidth()
                                            .height(3.5.dp)
                                            .background(PureWhite.copy(alpha = 0.25f))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(episode.progressFraction)
                                                .height(3.5.dp)
                                                .background(NetflixCrimson)
                                        )
                                    }
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${episode.episodeNumber}. ${episode.title}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PureWhite,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "S${episode.seasonNumber} · E${episode.episodeNumber}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CastRoleGray
                                    )
                                    if (episode.hasResumePosition) {
                                        Surface(
                                            color = NetflixCrimson.copy(alpha = 0.20f),
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = "Resume ${episode.formattedResumeTime()}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = NetflixCrimson,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            IconButton(onClick = { onExternalPlayEpisode(episode) }) {
                                Icon(
                                    imageVector = StreamFlixIcons.OpenInNew,
                                    contentDescription = "Open episode in external player",
                                    tint = SilverText
                                )
                            }
                        }

                        val (epSynopsis, _) = remember(episode.description) {
                            parseDetailCredits(episode.description)
                        }
                        if (epSynopsis.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = epSynopsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            }

            if (relatedSeries.isNotEmpty()) {
                item {
                    DetailYouMayLikeSeriesRow(
                        seriesList = relatedSeries.take(12),
                        isSeriesLocked = isSeriesLocked,
                        horizontalMargin = horizontalMargin,
                        isWide = isWide,
                        onSelect = onSelectRelatedSeries
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailHeroStage(
    title: String,
    logoUrl: String,
    contentType: ContentType,
    seed: Int,
    year: String,
    rating: String,
    groupTitle: String,
    synopsis: String,
    isInWatchlist: Boolean,
    playButtonText: String,
    resumeProgressFraction: Float,
    resumeSummaryText: String?,
    playButtonFocusRequester: FocusRequester,
    heroHeight: Dp,
    horizontalMargin: Dp,
    isWide: Boolean,
    onPlay: () -> Unit,
    onStartOver: (() -> Unit)?,
    onExternalPlay: () -> Unit,
    onToggleWatchlist: () -> Unit,
    onBack: () -> Unit
) {
    val fallbackSub = remember(year, groupTitle) {
        listOf(year, groupTitle).filter { it.isNotBlank() }.joinToString(" · ")
    }
    val (primaryTitle, secondaryTitle) = remember(title, fallbackSub) {
        splitDetailHeroTitle(title, fallbackSub)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Full-bleed atmospheric backdrop with bottom-left title + compact pill actions
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(heroHeight)
        ) {
            ArtworkImage(
                url = logoUrl,
                fallbackRes = fallbackDrawableFor(contentType, seed),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Smooth vertical cinema melt into deep black
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to DetailCanvasBlack.copy(alpha = 0.50f),
                                0.30f to Color.Transparent,
                                0.62f to DetailCanvasBlack.copy(alpha = 0.62f),
                                0.86f to DetailCanvasBlack.copy(alpha = 0.92f),
                                1.0f to DetailCanvasBlack
                            )
                        )
                    )
            )

            // Left-side subtle darkening so stylized title and buttons stay razor sharp
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.0f to DetailCanvasBlack.copy(alpha = 0.72f),
                                0.42f to DetailCanvasBlack.copy(alpha = 0.24f),
                                0.75f to Color.Transparent
                            )
                        )
                    )
            )

            // Floating Back Button
            var backFocused by remember { mutableStateOf(false) }
            Box(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(horizontal = horizontalMargin, vertical = 14.dp)
                    .size(40.dp)
                    .align(Alignment.TopStart)
                    .onFocusChanged { backFocused = it.isFocused }
                    .netflixTvFocusable(
                        shape = CircleShape,
                        focusedScale = 1.08f,
                        focusedBorderWidth = 2.dp,
                        focusedBorderColor = PureWhite,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
                        onClick = onBack
                    )
                    .clip(CircleShape)
                    .background(
                        if (backFocused) ActionSmokyFocused else DetailCanvasBlack.copy(alpha = 0.62f)
                    )
                    .testTag("detail_back_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = PureWhite,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Bottom-Left Two-Tone Title + Compact Horizontal Action Pills
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = horizontalMargin, vertical = 14.dp)
            ) {
                // Stylized two-tone geometric display title (Crimson top + crisp silver-white subtitle)
                Text(
                    text = primaryTitle,
                    fontFamily = OutfitDisplayFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (isWide) 40.sp else 32.sp,
                    lineHeight = if (isWide) 44.sp else 36.sp,
                    letterSpacing = (-0.4).sp,
                    color = NetflixCrimson,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (secondaryTitle.isNotBlank()) {
                    Text(
                        text = secondaryTitle,
                        fontFamily = OutfitDisplayFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isWide) 20.sp else 17.sp,
                        lineHeight = if (isWide) 24.sp else 21.sp,
                        letterSpacing = 0.8.sp,
                        color = Color(0xFFE6E6EA),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Compact Horizontal Pill Buttons Row: [ Play ] [ + Add to List ] [ External Player ]
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        DetailActionPill(
                            label = playButtonText,
                            icon = Icons.Filled.PlayArrow,
                            isPrimary = true,
                            onClick = onPlay,
                            modifier = Modifier
                                .focusRequester(playButtonFocusRequester)
                                .testTag("detail_play_button")
                        )
                    }
                    item {
                        DetailActionPill(
                            label = if (isInWatchlist) "In List" else "Add to List",
                            icon = if (isInWatchlist) Icons.Filled.Check else Icons.Filled.Add,
                            isPrimary = false,
                            iconTint = if (isInWatchlist) NetflixCrimson else PureWhite,
                            onClick = onToggleWatchlist,
                            modifier = Modifier.testTag("detail_watchlist_button")
                        )
                    }
                    item {
                        DetailActionPill(
                            label = "External Player",
                            icon = StreamFlixIcons.OpenInNew,
                            isPrimary = false,
                            onClick = onExternalPlay,
                            modifier = Modifier.testTag("detail_external_player_button")
                        )
                    }
                    if (onStartOver != null) {
                        item {
                            DetailActionPill(
                                label = "Start Over",
                                icon = StreamFlixIcons.Replay,
                                isPrimary = false,
                                onClick = onStartOver,
                                modifier = Modifier.testTag("detail_start_over_button")
                            )
                        }
                    }
                }
            }
        }

        // Subtle metadata bar, resume progress (if any), and concise synopsis
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalMargin)
                .padding(top = 4.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!resumeSummaryText.isNullOrBlank()) {
                Column(
                    modifier = Modifier.widthIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.5.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.16f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(resumeProgressFraction.coerceIn(0.03f, 1f))
                                .height(3.5.dp)
                                .background(NetflixCrimson)
                        )
                    }
                    Text(
                        text = resumeSummaryText,
                        style = MaterialTheme.typography.labelSmall,
                        color = CastRoleGray
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (year.isNotBlank()) {
                    Text(
                        text = year,
                        style = MaterialTheme.typography.labelMedium,
                        color = SilverText
                    )
                }
                if (rating.isNotBlank()) {
                    Surface(
                        color = if (contentType == ContentType.LIVE_TV) LivePulseRed else Color(0xFF232329),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = rating,
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (groupTitle.isNotBlank()) {
                    Text(
                        text = groupTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = CastRoleGray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (synopsis.isNotBlank()) {
                Text(
                    text = synopsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = if (isWide) 13.5.sp else 13.sp,
                        lineHeight = 19.sp
                    ),
                    color = Color(0xFFA2A2AC),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 760.dp)
                )
            }
        }
    }
}

@Composable
private fun DetailActionPill(
    label: String,
    icon: ImageVector,
    isPrimary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = if (isPrimary) ObsidianBlack else PureWhite
) {
    var focused by remember { mutableStateOf(false) }
    val bgColor = when {
        isPrimary -> PureWhite
        focused -> ActionSmokyFocused
        else -> ActionSmokyGray.copy(alpha = 0.86f)
    }
    val textColor = if (isPrimary) ObsidianBlack else PureWhite

    Box(
        modifier = modifier
            .height(42.dp)
            .onFocusChanged { focused = it.isFocused }
            .netflixTvFocusable(
                shape = RoundedCornerShape(6.dp),
                focusedScale = 1.05f,
                focusedBorderWidth = 2.dp,
                focusedBorderColor = if (isPrimary) NetflixCrimson else PureWhite,
                unfocusedBorderColor = Color.Transparent,
                onClick = onClick
            )
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .padding(horizontal = if (isPrimary) 20.dp else 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.5.sp,
                    fontWeight = if (isPrimary) FontWeight.Bold else FontWeight.Medium
                ),
                color = textColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DetailCastRow(
    credits: List<DetailCreditMember>,
    horizontalMargin: Dp,
    isWide: Boolean
) {
    val cardWidth = if (isWide) 114.dp else 94.dp
    val cardHeight = if (isWide) 150.dp else 124.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 6.dp)
    ) {
        Text(
            text = "Cast",
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = if (isWide) 19.sp else 17.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = PureWhite,
            modifier = Modifier.padding(horizontal = horizontalMargin, vertical = 10.dp)
        )

        Box(modifier = Modifier.fillMaxWidth()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = horizontalMargin),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(credits, key = { "cast_${it.name}_${it.role}" }) { member ->
                    CastPortraitCard(
                        member = member,
                        width = cardWidth,
                        height = cardHeight
                    )
                }
            }

            if (isWide) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(48.dp)
                        .height(cardHeight + 46.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, DetailCanvasBlack)
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun CastPortraitCard(
    member: DetailCreditMember,
    width: Dp,
    height: Dp
) {
    var focused by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .width(width)
            .onFocusChanged { focused = it.isFocused }
            .netflixTvFocusable(
                shape = RoundedCornerShape(10.dp),
                focusedScale = 1.04f,
                focusedBorderWidth = 0.dp,
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                onClick = {}
            )
    ) {
        // Vertical portrait placeholder card matching reference aesthetic
        Box(
            modifier = Modifier
                .width(width)
                .height(height)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF202026), CastCardDark)
                    )
                )
                .border(
                    width = if (focused) 2.dp else 1.dp,
                    color = if (focused) PureWhite else Color.White.copy(alpha = 0.06f),
                    shape = RoundedCornerShape(10.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            // Minimalist outlined person silhouette (matches the clean dark avatar card in reference)
            Canvas(modifier = Modifier.size(44.dp)) {
                val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                val tint = if (focused) Color(0xFF8C8C96) else Color(0xFF565660)
                val headRadius = size.width * 0.21f
                drawCircle(
                    color = tint,
                    radius = headRadius,
                    center = Offset(size.width / 2f, size.height * 0.32f),
                    style = stroke
                )
                drawArc(
                    color = tint,
                    startAngle = 195f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(size.width * 0.14f, size.height * 0.56f),
                    size = Size(size.width * 0.72f, size.height * 0.56f),
                    style = stroke
                )
            }
        }

        Spacer(modifier = Modifier.height(7.dp))

        Text(
            text = member.name,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = PureWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = member.role,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal
            ),
            color = CastRoleGray,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DetailYouMayLikeMediaRow(
    items: List<MediaItemEntity>,
    isItemLocked: (MediaItemEntity) -> Boolean,
    horizontalMargin: Dp,
    isWide: Boolean,
    onSelect: (MediaItemEntity) -> Unit
) {
    val cardWidth = if (isWide) 244.dp else 192.dp
    val cardHeight = if (isWide) 138.dp else 110.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp)
    ) {
        Text(
            text = "You may like",
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = if (isWide) 19.sp else 17.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = PureWhite,
            modifier = Modifier.padding(horizontal = horizontalMargin, vertical = 10.dp)
        )

        Box(modifier = Modifier.fillMaxWidth()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = horizontalMargin, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(items, key = { "yml_${it.id}" }) { rel ->
                    YouMayLikeLandscapeCard(
                        title = rel.title,
                        subtitle = listOf(rel.year, rel.ratingLabel)
                            .filter { it.isNotBlank() }
                            .joinToString(" · "),
                        logoUrl = rel.logoUrl,
                        contentType = rel.contentType,
                        seed = rel.id.toInt(),
                        isLocked = isItemLocked(rel),
                        progressFraction = if (rel.hasResumePosition) rel.progressFraction else 0f,
                        width = cardWidth,
                        height = cardHeight,
                        onClick = { onSelect(rel) },
                        modifier = Modifier.testTag("you_may_like_card_${rel.id}")
                    )
                }
            }

            if (isWide) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(56.dp)
                        .height(cardHeight + 12.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, DetailCanvasBlack)
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun DetailYouMayLikeSeriesRow(
    seriesList: List<SeriesGroup>,
    isSeriesLocked: (SeriesGroup) -> Boolean,
    horizontalMargin: Dp,
    isWide: Boolean,
    onSelect: (SeriesGroup) -> Unit
) {
    val cardWidth = if (isWide) 244.dp else 192.dp
    val cardHeight = if (isWide) 138.dp else 110.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp)
    ) {
        Text(
            text = "You may like",
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = if (isWide) 19.sp else 17.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = PureWhite,
            modifier = Modifier.padding(horizontal = horizontalMargin, vertical = 10.dp)
        )

        Box(modifier = Modifier.fillMaxWidth()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = horizontalMargin, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(seriesList, key = { "yml_series_${it.seriesName}" }) { rel ->
                    val seasonCount = rel.seasons.size
                    YouMayLikeLandscapeCard(
                        title = rel.seriesName,
                        subtitle = listOf(
                            rel.year,
                            "$seasonCount Season${if (seasonCount == 1) "" else "s"}"
                        ).filter { it.isNotBlank() }.joinToString(" · "),
                        logoUrl = rel.posterUrl,
                        contentType = ContentType.SERIES,
                        seed = rel.primaryEpisode.id.toInt(),
                        isLocked = isSeriesLocked(rel),
                        progressFraction = if (rel.hasResumeProgress) rel.primaryEpisode.progressFraction else 0f,
                        width = cardWidth,
                        height = cardHeight,
                        onClick = { onSelect(rel) },
                        modifier = Modifier.testTag("you_may_like_series_${rel.seriesName}")
                    )
                }
            }

            if (isWide) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(56.dp)
                        .height(cardHeight + 12.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, DetailCanvasBlack)
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun YouMayLikeLandscapeCard(
    title: String,
    subtitle: String,
    logoUrl: String,
    contentType: ContentType,
    seed: Int,
    isLocked: Boolean,
    progressFraction: Float,
    width: Dp,
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .onFocusChanged { focused = it.isFocused }
            .netflixTvFocusable(
                shape = RoundedCornerShape(10.dp),
                focusedScale = 1.04f,
                focusedBorderWidth = 2.dp,
                focusedBorderColor = PureWhite,
                unfocusedBorderColor = Color.White.copy(alpha = 0.08f),
                onClick = onClick
            )
            .clip(RoundedCornerShape(10.dp))
            .background(CastCardDark)
    ) {
        ArtworkImage(
            url = logoUrl,
            fallbackRes = fallbackDrawableFor(contentType, seed),
            contentDescription = title,
            contentScale = ContentScale.Crop,
            isChannelLogoStyle = contentType == ContentType.LIVE_TV,
            modifier = Modifier.fillMaxSize()
        )

        // Subtle bottom scrim for legibility
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.55f)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, DetailCanvasBlack.copy(alpha = 0.88f))
                    )
                )
        )

        if (isLocked) {
            Surface(
                color = DetailCanvasBlack.copy(alpha = 0.78f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "Locked",
                    tint = NetflixCrimson,
                    modifier = Modifier
                        .padding(5.dp)
                        .size(14.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = PureWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = if (focused) Color(0xFFE0E0E6) else CastRoleGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (progressFraction > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(PureWhite.copy(alpha = 0.22f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction.coerceIn(0.03f, 1f))
                        .height(3.dp)
                        .background(NetflixCrimson)
                )
            }
        }
    }
}
