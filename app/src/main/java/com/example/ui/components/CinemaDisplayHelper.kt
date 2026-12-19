package com.example.ui.components

import androidx.compose.ui.graphics.Color
import com.example.data.model.ContentType
import com.example.data.model.MediaItemEntity
import com.example.ui.viewmodel.AppDestination
import java.util.Locale
import kotlin.math.absoluteValue

data class CleanedMediaTitle(
    val displayTitle: String,
    val prefixBadge: String? = null
)

data class DeterministicCardStyle(
    val startColor: Color,
    val endColor: Color,
    val accentColor: Color,
    val patternVariant: Int
)

/**
 * Pure UI formatting, sanitization, hero filtering, and deterministic fallback helpers
 * for the redesigned Movies & Series TV experience.
 */
object CinemaDisplayHelper {

    private val leadingBracketTagRegex = Regex("""^\[([^\]]{1,12})]\s*[-:|]?\s*""")
    private val leading24x7Regex = Regex(
        """^(?:([A-Z]{2,3})\s*[-:|/]\s*)?24\s*[/x\-]\s*7\s*[-:|/]?\s*""",
        RegexOption.IGNORE_CASE
    )
    private val leadingLangPrefixRegex = Regex(
        """^(ENG|EN|HIN|HI|KAN|KN|TAM|TA|TEL|TE|MAL|ML|FRE|FR|SPA|ES|GER|DE|ITA|IT|KOR|KO|JPN|JA|4K|UHD|FHD|HD|VIP|US|UK|IN)\s*[-:|/]\s*""",
        RegexOption.IGNORE_CASE
    )
    private val rawSlugSeparatorRegex = Regex("""\|+""")

    private val lowResRegex = Regex(
        """\b(504p|480p|360p|240p|sd|cam|camrip|hdcam|ts|hdts|telesync)\b""",
        RegexOption.IGNORE_CASE
    )
    private val uhdHdrRegex = Regex("""\b(4k\s*hdr|hdr10\+|hdr10|dolby\s*vision|dv)\b""", RegexOption.IGNORE_CASE)
    private val uhdRegex = Regex("""\b(4k|uhd|2160p)\b""", RegexOption.IGNORE_CASE)
    private val fhdRegex = Regex("""\b(1080p|fhd|full\s*hd|bluray|blu-ray)\b""", RegexOption.IGNORE_CASE)
    private val hd720Regex = Regex("""\b(720p|hd)\b""", RegexOption.IGNORE_CASE)
    private val explicitResRegex = Regex("""\b(\d{3,4}p)\b""", RegexOption.IGNORE_CASE)

    private val cardPalettes: List<Triple<Color, Color, Color>> = listOf(
        Triple(Color(0xFF1A1128), Color(0xFF0E1320), Color(0xFF7C4DFF)),
        Triple(Color(0xFF231018), Color(0xFF110C14), Color(0xFFE50914)),
        Triple(Color(0xFF0D1D2C), Color(0xFF091119), Color(0xFF22B8CF)),
        Triple(Color(0xFF24170D), Color(0xFF120E0B), Color(0xFFF59E0B)),
        Triple(Color(0xFF0E211C), Color(0xFF0A1312), Color(0xFF10B981)),
        Triple(Color(0xFF1B192B), Color(0xFF0E0E16), Color(0xFF6366F1)),
        Triple(Color(0xFF261221), Color(0xFF120B13), Color(0xFFEC4899)),
        Triple(Color(0xFF141E26), Color(0xFF0C1015), Color(0xFF38BDF8))
    )

    private val heroGlowTints: List<Color> = listOf(
        Color(0xFF6D1B22), // cinema crimson
        Color(0xFF1C2E52), // deep sapphire
        Color(0xFF4F281A), // warm amber-bronze
        Color(0xFF1A3A3A), // midnight teal
        Color(0xFF32214A), // dusk violet
        Color(0xFF1E3A2A)  // deep forest emerald
    )

    /**
     * Strips messy IPTV prefixes like `ENG - 24/7 `, `EN - `, `4K - `, or `[HD]` into
     * a crisp display title and an optional short prefix badge.
     */
    fun sanitizeMediaDisplayTitle(rawTitle: String): CleanedMediaTitle {
        var working = rawTitle.trim()
        if (working.isEmpty()) return CleanedMediaTitle("")
        val badgeParts = mutableListOf<String>()

        // Strip leading bracket tags like [4K], [EN]
        var bracketMatch = leadingBracketTagRegex.find(working)
        while (bracketMatch != null && working.length > bracketMatch.value.length + 2) {
            val tag = bracketMatch.groupValues[1].trim().uppercase(Locale.ROOT)
            if (tag.isNotBlank() && tag.length <= 6 && tag !in badgeParts) {
                badgeParts.add(tag)
            }
            working = working.removePrefix(bracketMatch.value).trim()
            bracketMatch = leadingBracketTagRegex.find(working)
        }

        // Strip `ENG - 24/7 ` or `24/7 - ` prefixes
        val m247 = leading24x7Regex.find(working)
        if (m247 != null && working.length > m247.value.length + 2) {
            val lang = m247.groupValues[1].trim().uppercase(Locale.ROOT)
            if (lang.isNotBlank() && lang !in badgeParts) {
                badgeParts.add(if (lang == "ENG") "EN" else lang)
            }
            if ("24/7" !in badgeParts) badgeParts.add("24/7")
            working = working.removePrefix(m247.value).trim()
        }

        // Strip repeated language/quality prefixes like `EN - `, `HIN | `, `4K - `
        var langMatch = leadingLangPrefixRegex.find(working)
        var guard = 0
        while (langMatch != null && guard < 2 && working.length > langMatch.value.length + 2) {
            val rawPrefix = langMatch.groupValues[1].trim().uppercase(Locale.ROOT)
            val normalized = when (rawPrefix) {
                "ENG" -> "EN"
                "HIN" -> "HI"
                "KAN" -> "KN"
                "TAM" -> "TA"
                "TEL" -> "TE"
                "MAL" -> "ML"
                "FRE" -> "FR"
                "SPA" -> "ES"
                "GER" -> "DE"
                "ITA" -> "IT"
                "KOR" -> "KO"
                "JPN" -> "JA"
                else -> rawPrefix
            }
            if (normalized !in badgeParts) badgeParts.add(normalized)
            working = working.removePrefix(langMatch.value).trim()
            langMatch = leadingLangPrefixRegex.find(working)
            guard++
        }

        val cleaned = working.replace(rawSlugSeparatorRegex, " ").replace(Regex("\\s{2,}"), " ").trim()
        val finalTitle = cleaned.ifEmpty { rawTitle.trim() }
        val badge = badgeParts.take(1).firstOrNull()
        return CleanedMediaTitle(displayTitle = finalTitle, prefixBadge = badge)
    }

    /**
     * Cleans raw IPTV group slugs such as `EN|4K|MOVIES` or `VOD - HINDI MOVIES` into crisp labels.
     */
    fun cleanCategoryLabel(rawGroup: String): String {
        val cleaned = rawGroup.trim()
            .replace(rawSlugSeparatorRegex, " · ")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
            .trim('-', '|', ':', '·')
            .trim()
        return cleaned.ifEmpty { rawGroup.trim() }
    }

    fun is24x7Channel(item: MediaItemEntity): Boolean {
        if (item.contentType == ContentType.LIVE_TV) return true
        val combined = "${item.title} ${item.groupTitle}"
        return combined.contains("24/7", ignoreCase = true) ||
            combined.contains("24x7", ignoreCase = true) ||
            combined.contains("24-7", ignoreCase = true)
    }

    fun isLowResStream(item: MediaItemEntity): Boolean {
        val combined = "${item.ratingLabel} ${item.title} ${item.groupTitle}"
        return lowResRegex.containsMatchIn(combined)
    }

    /**
     * Extracts an accurate resolution/quality badge from the item metadata.
     * Never claims HD when an explicit low-res label (e.g. 504P / 480P / SD) is present.
     */
    fun extractQualityBadge(item: MediaItemEntity): String {
        val combined = "${item.ratingLabel} ${item.title} ${item.groupTitle}"
        if (lowResRegex.containsMatchIn(combined)) {
            val exact = explicitResRegex.find(combined)?.groupValues?.get(1)?.uppercase(Locale.ROOT)
            return exact ?: "SD"
        }
        return when {
            uhdHdrRegex.containsMatchIn(combined) -> "4K HDR"
            uhdRegex.containsMatchIn(combined) -> "4K"
            fhdRegex.containsMatchIn(combined) -> "1080P"
            item.ratingLabel.equals("4K", ignoreCase = true) -> "4K"
            item.ratingLabel.equals("UHD", ignoreCase = true) -> "4K"
            hd720Regex.containsMatchIn(combined) -> {
                val exact = explicitResRegex.find(combined)?.groupValues?.get(1)?.uppercase(Locale.ROOT)
                exact ?: "HD"
            }
            item.ratingLabel.isNotBlank() &&
                !item.ratingLabel.equals("LIVE", ignoreCase = true) &&
                !item.ratingLabel.equals("HD", ignoreCase = true) -> item.ratingLabel.uppercase(Locale.ROOT)
            else -> if (item.contentType == ContentType.LIVE_TV) "SD" else "HD"
        }
    }

    fun formatDurationBadge(durationMs: Long): String {
        if (durationMs <= 0L) return ""
        val mins = (durationMs / 60_000L).toInt()
        return when {
            mins >= 60 -> {
                val hrs = mins / 60
                val rem = mins % 60
                if (rem > 0) "${hrs}h ${rem}m" else "${hrs}h"
            }
            mins > 0 -> "${mins}m"
            else -> ""
        }
    }

    /**
     * Builds a concise, non-redundant single-line card subtitle.
     * Omits the category/group name whenever it matches the parent shelf row title.
     */
    fun buildCinemaCardSubtitle(
        item: MediaItemEntity,
        rowGroupTitle: String? = null,
        subtitleOverride: String? = null
    ): String {
        if (!subtitleOverride.isNullOrBlank()) return subtitleOverride
        val quality = extractQualityBadge(item)
        val sameGroup = !rowGroupTitle.isNullOrBlank() &&
            item.groupTitle.equals(rowGroupTitle, ignoreCase = true)

        return when (item.contentType) {
            ContentType.LIVE_TV -> buildList {
                if (!sameGroup && item.groupTitle.isNotBlank()) add(cleanCategoryLabel(item.groupTitle))
                if (quality.isNotBlank()) add(quality)
            }.joinToString(" · ")

            ContentType.MOVIE -> buildList {
                if (item.year.isNotBlank()) add(item.year)
                if (quality.isNotBlank()) add(quality)
                if (isEmpty() && !sameGroup && item.groupTitle.isNotBlank()) {
                    add(cleanCategoryLabel(item.groupTitle))
                }
            }.joinToString(" · ")

            ContentType.SERIES -> buildList {
                if (item.year.isNotBlank()) add(item.year)
                if (quality.isNotBlank()) add(quality)
                if (isEmpty() && !sameGroup && item.groupTitle.isNotBlank()) {
                    add(cleanCategoryLabel(item.groupTitle))
                }
            }.joinToString(" · ")
        }
    }

    /**
     * Selects featured Hero candidates strictly appropriate for the destination tab.
     * In Movies, filters OUT Live TV channels, 24/7 channels, and low-res (504P/SD/CAM) streams,
     * prioritizing VOD titles with valid poster/backdrop URLs and higher resolution.
     */
    fun selectFeaturedHeroCandidates(
        items: List<MediaItemEntity>,
        destination: AppDestination,
        isItemLocked: (MediaItemEntity) -> Boolean,
        maxCount: Int = 5
    ): List<MediaItemEntity> {
        if (items.isEmpty()) return emptyList()

        val typeFiltered = when (destination) {
            AppDestination.MOVIES -> items.filter { it.contentType == ContentType.MOVIE }
            AppDestination.SERIES -> items.filter { it.contentType == ContentType.SERIES }
            AppDestination.LIVE_TV -> items.filter { it.contentType == ContentType.LIVE_TV }
            else -> items.filter { it.contentType == ContentType.MOVIE || it.contentType == ContentType.SERIES }
                .ifEmpty { items }
        }
        val pool = typeFiltered.ifEmpty { items }

        val unlockedPool = pool.filterNot(isItemLocked).ifEmpty { pool }

        val vodSafePool = when (destination) {
            AppDestination.MOVIES -> unlockedPool.filter {
                it.contentType == ContentType.MOVIE && !is24x7Channel(it) && !isLowResStream(it)
            }.ifEmpty {
                unlockedPool.filter { it.contentType == ContentType.MOVIE && !isLowResStream(it) }
            }.ifEmpty {
                unlockedPool
            }

            AppDestination.SERIES -> unlockedPool.filter {
                it.contentType == ContentType.SERIES && !isLowResStream(it)
            }.ifEmpty { unlockedPool }

            AppDestination.HOME -> unlockedPool.filter {
                it.contentType != ContentType.LIVE_TV && !is24x7Channel(it) && !isLowResStream(it)
            }.ifEmpty {
                unlockedPool.filterNot(::isLowResStream).ifEmpty { unlockedPool }
            }

            else -> unlockedPool
        }

        return vodSafePool
            .distinctBy {
                if (it.contentType == ContentType.SERIES && it.seriesName.isNotBlank()) {
                    "s_${it.seriesName.lowercase(Locale.ROOT)}"
                } else {
                    "i_${it.id}_${sanitizeMediaDisplayTitle(it.title).displayTitle.lowercase(Locale.ROOT)}"
                }
            }
            .sortedByDescending { scoreHeroCandidate(it) }
            .take(maxCount)
    }

    private fun scoreHeroCandidate(item: MediaItemEntity): Int {
        var score = 0
        if (item.logoUrl.isNotBlank()) score += 100
        if (item.description.length > 20) score += 25
        if (item.year.isNotBlank()) score += 15
        val q = extractQualityBadge(item)
        score += when (q) {
            "4K HDR" -> 45
            "4K" -> 40
            "1080P" -> 30
            "HD" -> 18
            else -> -30
        }
        if (is24x7Channel(item)) score -= 80
        if (isLowResStream(item)) score -= 120
        return score
    }

    /**
     * Deterministic, unique gradient palette & pattern variant for cards missing posters
     * or whose poster URL fails to load.
     */
    fun deterministicCardStyle(seedKey: String): DeterministicCardStyle {
        val hash = seedKey.hashCode().absoluteValue
        val (start, end, accent) = cardPalettes[hash % cardPalettes.size]
        val pattern = (hash / cardPalettes.size) % 4
        return DeterministicCardStyle(
            startColor = start,
            endColor = end,
            accentColor = accent,
            patternVariant = pattern
        )
    }

    fun heroDominantGlowColor(seedKey: String): Color {
        val hash = seedKey.hashCode().absoluteValue
        return heroGlowTints[hash % heroGlowTints.size]
    }
}
