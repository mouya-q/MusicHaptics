package com.mouya.musichaptics.phira

import android.os.SystemClock

/**
 * Monotonic chart clock driven by the host player's active/inactive transitions.
 * It pauses without counting menu time and can be reset when a new chart starts.
 */
internal class PhiraPlaybackClock(
    private val nowMs: () -> Long = { SystemClock.elapsedRealtime() }
) {
    private var playing = false
    private var startedAtMs = 0L
    private var accumulatedMs = 0L
    private var playbackSession = 0L

    @Synchronized
    fun setPlaying(active: Boolean) {
        if (playing == active) return
        val now = nowMs()
        if (active) {
            startedAtMs = now
            playbackSession++
        } else {
            accumulatedMs += (now - startedAtMs).coerceAtLeast(0L)
            startedAtMs = 0L
        }
        playing = active
    }

    @Synchronized
    fun positionMs(): Long? =
        if (playing) accumulatedMs + (nowMs() - startedAtMs).coerceAtLeast(0L) else null

    @Synchronized
    fun sessionId(): Long = playbackSession

    /** Reset chart position while retaining the current playback state. */
    @Synchronized
    fun reset() {
        accumulatedMs = 0L
        startedAtMs = if (playing) nowMs() else 0L
    }
}