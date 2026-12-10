package com.example.data.model

data class SourceSyncProgress(
    val sourceName: String = "",
    val fraction: Float = 0f,
    val stageText: String = "Connecting…",
    val stepIndex: Int = 0,
    val isMacPortal: Boolean = true,
    val refreshingPlaylistId: Long? = null
) {
    val percent: Int
        get() = (fraction.coerceIn(0f, 1f) * 100f).toInt()

    val stepLabels: List<String>
        get() = if (isMacPortal) MAC_PORTAL_STEPS else M3U_STEPS

    fun advanceTo(
        nextFraction: Float,
        nextStage: String,
        nextStepIndex: Int = stepIndex
    ): SourceSyncProgress {
        val maxStep = stepLabels.lastIndex.coerceAtLeast(0)
        val clampedFraction = nextFraction.coerceIn(0f, 1f)
        val monotonicFraction = maxOf(fraction, clampedFraction)
        val monotonicStep = maxOf(stepIndex, nextStepIndex.coerceIn(0, maxStep))
        return copy(
            fraction = monotonicFraction,
            stageText = nextStage.ifBlank { stageText },
            stepIndex = monotonicStep
        )
    }

    companion object {
        val MAC_PORTAL_STEPS: List<String> = listOf("Auth", "Live TV", "Movies", "Series", "Save")
        val M3U_STEPS: List<String> = listOf("Fetch", "Parse", "Save")

        fun starting(
            sourceName: String,
            isMacPortal: Boolean = true,
            refreshingPlaylistId: Long? = null
        ): SourceSyncProgress = SourceSyncProgress(
            sourceName = sourceName.trim().ifBlank { if (isMacPortal) "MAC Portal" else "M3U Playlist" },
            fraction = 0.04f,
            stageText = if (isMacPortal) "Connecting to MAC portal…" else "Downloading M3U playlist…",
            stepIndex = 0,
            isMacPortal = isMacPortal,
            refreshingPlaylistId = refreshingPlaylistId
        )
    }
}
