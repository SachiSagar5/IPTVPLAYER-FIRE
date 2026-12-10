package com.example.player

import kotlin.math.abs

/**
 * Pure, deterministic state machine governing VOD progress-bar scrubbing and D-pad/button
 * forward/backward seeking so rapid inputs NEVER flood ExoPlayer with overlapping seeks,
 * NEVER get stuck in a "dragging" lock, and NEVER snap the scrubber backwards mid-seek.
 */
data class VodSeekState(
    val isDragging: Boolean = false,
    val dragPreviewMs: Long = 0L,
    val pendingTargetMs: Long? = null,
    val pendingVersion: Int = 0,
    val inFlightSeekTargetMs: Long? = null,
    val inFlightSeekStartedAtMs: Long = 0L,
    val lastDragEventAtMs: Long = 0L
) {
    val isActiveScrub: Boolean
        get() = isDragging || pendingTargetMs != null

    /**
     * Resolves the position the progress bar should display right now.
     * Priority: active finger drag > queued D-pad/button target > in-flight ExoPlayer seek > live ExoPlayer position.
     */
    fun displayedPositionMs(exoPositionMs: Long): Long = when {
        isDragging -> dragPreviewMs
        pendingTargetMs != null -> pendingTargetMs
        inFlightSeekTargetMs != null -> inFlightSeekTargetMs
        else -> exoPositionMs.coerceAtLeast(0L)
    }
}

object VodSeekController {

    /** Maximum time we lock the UI progress bar to an in-flight seek target before trusting ExoPlayer again. */
    const val IN_FLIGHT_SEEK_LOCK_TIMEOUT_MS = 2_500L

    /** If a touch drag stops emitting events without calling onValueChangeFinished, auto-recover after this window. */
    const val STALE_DRAG_RECOVERY_MS = 2_000L

    /** Tolerance within which ExoPlayer is considered to have arrived at the seek target. */
    const val SEEK_ARRIVAL_TOLERANCE_MS = 2_000L

    /** Coalesce window for slider release / taps so rapid consecutive taps merge into one seek. */
    const val SLIDER_COMMIT_DEBOUNCE_MS = 150L

    /** Coalesce window for D-pad / +10s / +30s taps inside vs outside the in-memory buffer. */
    const val IN_BUFFER_DEBOUNCE_MS = 160L
    const val OUT_OF_BUFFER_DEBOUNCE_MS = 380L

    fun onSliderDrag(
        state: VodSeekState,
        fraction: Float,
        durationMs: Long,
        nowMs: Long
    ): VodSeekState {
        val clampedFrac = fraction.coerceIn(0f, 1f)
        val rawMs = if (durationMs > 0L) (clampedFrac * durationMs.toDouble()).toLong() else 0L
        val targetMs = StreamPlayerEngine.clampVodSeekTarget(rawMs, durationMs)
        val cancelQueued = state.pendingTargetMs != null
        return state.copy(
            isDragging = true,
            dragPreviewMs = targetMs,
            pendingTargetMs = null,
            pendingVersion = if (cancelQueued) state.pendingVersion + 1 else state.pendingVersion,
            inFlightSeekTargetMs = null,
            lastDragEventAtMs = nowMs
        )
    }

    fun onSliderDragFinished(
        state: VodSeekState,
        durationMs: Long
    ): VodSeekState {
        if (!state.isDragging) return state
        val targetMs = StreamPlayerEngine.clampVodSeekTarget(state.dragPreviewMs, durationMs)
        return state.copy(
            isDragging = false,
            pendingTargetMs = targetMs,
            pendingVersion = state.pendingVersion + 1
        )
    }

    fun onRelativeSeekStep(
        state: VodSeekState,
        deltaMs: Long,
        currentExoPositionMs: Long,
        durationMs: Long
    ): VodSeekState {
        val basePos = state.pendingTargetMs
            ?: if (state.isDragging) state.dragPreviewMs else state.inFlightSeekTargetMs
            ?: currentExoPositionMs.coerceAtLeast(0L)
        val targetMs = StreamPlayerEngine.clampVodSeekTarget(basePos + deltaMs, durationMs)
        return state.copy(
            isDragging = false,
            dragPreviewMs = targetMs,
            pendingTargetMs = targetMs,
            pendingVersion = state.pendingVersion + 1
        )
    }

    fun computeCommitDebounceMs(
        targetMs: Long,
        exoPositionMs: Long,
        exoBufferedPositionMs: Long,
        fromSliderRelease: Boolean
    ): Long {
        if (fromSliderRelease) return SLIDER_COMMIT_DEBOUNCE_MS
        val safePos = exoPositionMs.coerceAtLeast(0L)
        val safeBuf = exoBufferedPositionMs.coerceAtLeast(safePos)
        val inMemory = targetMs in (safePos - 14_000L).coerceAtLeast(0L)..safeBuf
        return if (inMemory) IN_BUFFER_DEBOUNCE_MS else OUT_OF_BUFFER_DEBOUNCE_MS
    }

    fun onSeekDispatched(
        state: VodSeekState,
        dispatchedTargetMs: Long,
        nowMs: Long
    ): VodSeekState {
        // Only clear pendingTargetMs if no newer seek was queued while waiting
        val stillMatching = state.pendingTargetMs == dispatchedTargetMs
        return state.copy(
            pendingTargetMs = if (stillMatching) null else state.pendingTargetMs,
            inFlightSeekTargetMs = dispatchedTargetMs,
            inFlightSeekStartedAtMs = nowMs
        )
    }

    /**
     * Reconciles ExoPlayer's live position poll with any in-flight seek or stale drag state.
     */
    fun onPlayerPositionPolled(
        state: VodSeekState,
        exoPositionMs: Long,
        isExoReady: Boolean,
        durationMs: Long,
        nowMs: Long
    ): VodSeekState {
        var next = state

        // Safety recovery: if touch drag lost its release callback (e.g. gesture canceled), commit cleanly
        if (next.isDragging &&
            next.lastDragEventAtMs > 0L &&
            nowMs - next.lastDragEventAtMs >= STALE_DRAG_RECOVERY_MS
        ) {
            next = onSliderDragFinished(next, durationMs)
        }

        // Release in-flight seek lock once ExoPlayer arrives near target OR once timeout expires
        val inFlight = next.inFlightSeekTargetMs
        if (inFlight != null) {
            val arrived = abs(exoPositionMs - inFlight) <= SEEK_ARRIVAL_TOLERANCE_MS && isExoReady
            val timedOut = nowMs - next.inFlightSeekStartedAtMs >= IN_FLIGHT_SEEK_LOCK_TIMEOUT_MS
            if (arrived || timedOut) {
                next = next.copy(inFlightSeekTargetMs = null, inFlightSeekStartedAtMs = 0L)
            }
        }
        return next
    }

    /**
     * Called when HUD hides unexpectedly so an active drag never freezes the player UI.
     */
    fun onHudHidden(state: VodSeekState, durationMs: Long): VodSeekState =
        if (state.isDragging) onSliderDragFinished(state, durationMs) else state
}
