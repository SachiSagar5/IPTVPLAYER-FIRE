package com.example.data.jiotv

import com.example.data.model.MediaItemEntity

/**
 * Tracks Vistaar-style background JioTV live channel availability probing
 * (`Checking X/N`) so dead HTTP 404/451 channels can be hidden and verified
 * playable channels float to the top of the Live TV guide.
 */
data class JioTvAvailabilityState(
    val isChecking: Boolean = false,
    val checkedCount: Int = 0,
    val totalCount: Int = 0,
    val playableChannelIds: Set<String> = emptySet(),
    val unavailableChannelIds: Set<String> = emptySet(),
    val isGeoBlocked: Boolean = false,
    val hideUnavailable: Boolean = true
) {
    val playableCount: Int get() = playableChannelIds.size
    val unavailableCount: Int get() = unavailableChannelIds.size
    val hasAnyResults: Boolean get() = checkedCount > 0 || playableChannelIds.isNotEmpty() || unavailableChannelIds.isNotEmpty()
}

object JioTvAvailabilityHelper {

    private val HIGH_RELIABILITY_HINTS = listOf(
        "aaj tak", "abp", "dd ", "doordarshan", "news18", "news 18", "tv9",
        "public tv", "suvarna news", "india tv", "zee news", "zee kannada",
        "zee tv", "colors", "cnbc", "ndtv", "republic", "b4u", "aastha",
        "sanskar", "wion", "times now", "mirror now", "et now", "sony", "sab"
    )

    private fun isLikelyFastWorkingChannel(channel: MediaItemEntity): Boolean {
        val title = channel.title.lowercase()
        val group = channel.groupTitle.lowercase()
        if (HIGH_RELIABILITY_HINTS.any { title.contains(it) }) return true
        return group.contains("news") || group.contains("devotional")
    }

    /**
     * Builds an ordered list of JioTV channel IDs to probe:
     * 1. Top 12 channels currently visible at the top of the user's list (so dead top channels are cleared fast)
     * 2. High-reliability live news/broadcast channels (so playable channels appear within 1-2 seconds)
     * 3. Remaining channels in catalog order
     */
    fun buildCheckQueue(
        channels: List<MediaItemEntity>,
        alreadyCheckedIds: Set<String>
    ): List<String> {
        val uniqueChannels = LinkedHashMap<String, MediaItemEntity>(channels.size)
        for (ch in channels) {
            if (!ch.isJioTvChannel) continue
            val id = ch.stalkerMovieId.trim()
            if (id.isNotBlank() && id !in alreadyCheckedIds && !uniqueChannels.containsKey(id)) {
                uniqueChannels[id] = ch
            }
        }
        if (uniqueChannels.isEmpty()) return emptyList()

        val ordered = LinkedHashSet<String>(uniqueChannels.size)
        val entries = uniqueChannels.values.toList()

        // 1. First 12 visible channels in current sort order
        entries.take(12).forEach { ordered.add(it.stalkerMovieId.trim()) }

        // 2. High-reliability channels across Kannada/Hindi/English news & broadcasters
        entries.filter { isLikelyFastWorkingChannel(it) }
            .forEach { ordered.add(it.stalkerMovieId.trim()) }

        // 3. Remaining channels
        entries.forEach { ordered.add(it.stalkerMovieId.trim()) }

        return ordered.toList()
    }

    /**
     * Applies Vistaar-style availability filtering and prioritization:
     * - When [JioTvAvailabilityState.hideUnavailable] is enabled, filters out JioTV channels
     *   confirmed dead (HTTP 404/451). Non-JioTV channels are never filtered out.
     * - Floats verified playable JioTV channels above unchecked JioTV channels while preserving
     *   the user's existing Kannada-first / genre ordering within each group.
     */
    fun filterAndPrioritizeChannels(
        channels: List<MediaItemEntity>,
        availability: JioTvAvailabilityState
    ): List<MediaItemEntity> {
        if (channels.isEmpty()) return channels
        if (availability.playableChannelIds.isEmpty() && availability.unavailableChannelIds.isEmpty()) {
            return channels
        }

        val filtered = if (availability.hideUnavailable && availability.unavailableChannelIds.isNotEmpty()) {
            channels.filterNot { ch ->
                ch.isJioTvChannel && ch.stalkerMovieId.trim() in availability.unavailableChannelIds
            }
        } else {
            channels
        }

        if (availability.playableChannelIds.isEmpty()) return filtered

        val verified = ArrayList<MediaItemEntity>(filtered.size)
        val others = ArrayList<MediaItemEntity>(filtered.size)
        for (ch in filtered) {
            if (ch.isJioTvChannel && ch.stalkerMovieId.trim() in availability.playableChannelIds) {
                verified.add(ch)
            } else {
                others.add(ch)
            }
        }
        return if (verified.isEmpty()) filtered else verified + others
    }

    fun isPermanentOfflineError(message: String): Boolean {
        val lower = message.lowercase()
        return lower.contains("http 404") ||
            lower.contains("cdn 404") ||
            lower.contains("offline or unavailable")
    }

    fun isGeoBlockedError(message: String): Boolean {
        val lower = message.lowercase()
        return lower.contains("http 451") ||
            lower.contains("cdn 451") ||
            lower.contains("geo-restricted")
    }

    /**
     * Picks the best next working JioTV channel to jump to from an error dialog.
     */
    fun findNextWorkingJioChannel(
        channels: List<MediaItemEntity>,
        excludeChannelId: String,
        availability: JioTvAvailabilityState
    ): MediaItemEntity? {
        val candidates = channels.filter { ch ->
            ch.isJioTvChannel && ch.stalkerMovieId.trim() != excludeChannelId.trim()
        }
        if (candidates.isEmpty()) return null

        // 1. Prefer a verified playable channel
        candidates.firstOrNull { it.stalkerMovieId.trim() in availability.playableChannelIds }?.let {
            return it
        }

        // 2. Otherwise pick an unchecked high-reliability channel
        val unchecked = candidates.filterNot { it.stalkerMovieId.trim() in availability.unavailableChannelIds }
        return unchecked.firstOrNull { isLikelyFastWorkingChannel(it) }
            ?: unchecked.firstOrNull()
    }
}
