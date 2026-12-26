package com.mouya.musichaptics.hook

import android.media.AudioTrack
import java.util.concurrent.ConcurrentHashMap

class TrackRegistry {
    data class TrackState(
        @Volatile var sampleRate: Int,
        @Volatile var channels: Int,
        @Volatile var sessionId: Int,
        /** PCM encoding reported by [AudioTrack.getAudioFormat]. */
        @Volatile var encoding: Int = android.media.AudioFormat.ENCODING_PCM_16BIT,
        @Volatile var playing: Boolean = false,
        @Volatile var lastPcmAtMs: Long = 0L,
        @Volatile var lastWriteBytes: Int = 0,
        /** ByteBuffer data copied before write() advances its position. */
        @Volatile var pendingByteSnapshot: ByteArray? = null,
        @Volatile var initialByteBufferPosition: Int = -1,
        /**
         * Frames this hook has seen the track accept since it was created or last
         * flushed. Lines up with [AudioTrack.getTimestamp]'s frame position, which
         * counts frames presented since the same events.
         */
        @Volatile var writtenFrames: Long = 0L,
        /** Audible time of frame [writtenFrames], sampled when write() was entered. */
        @Volatile var pendingAudibleNs: Long = 0L
    ) {
        /** Reused for every [AudioTrack.getTimestamp] call; one writer thread per track. */
        internal val timestamp = android.media.AudioTimestamp()
    }

    // Weak keys allow released AudioTrack instances to be collected.
    private val states: MutableMap<AudioTrack, TrackState> =
        java.util.Collections.synchronizedMap(java.util.WeakHashMap<AudioTrack, TrackState>())

    fun register(track: AudioTrack): TrackState {
        val state = TrackState(
            sampleRate = runCatching { track.sampleRate }.getOrDefault(48000),
            channels = normalizeChannels(runCatching { track.channelCount }.getOrDefault(2)),
            sessionId = runCatching { track.audioSessionId }.getOrDefault(0),
            encoding = readEncoding(track)
        )
        states[track] = state
        return state
    }

    /** Returns the track PCM encoding, or PCM16 when unavailable. */
    private fun readEncoding(track: AudioTrack): Int = runCatching {
        track.audioFormat
    }.getOrDefault(android.media.AudioFormat.ENCODING_PCM_16BIT)

    fun state(track: AudioTrack): TrackState? = states[track]

    /**
     * Captures the audible time of the first frame before `write()` enters.
     * Blocking writes may return after part of the audio has played, so sampling
     * on return would place the anchor too late.
     *
     * Frame time: `ts.nanoTime + (F - ts.framePosition) / rate`.
     * Missing or implausible timestamps are reported as unknown (0).
     */
    fun anchorBeforeWrite(track: AudioTrack, state: TrackState) {
        state.pendingAudibleNs = 0L
        val rate = state.sampleRate
        if (rate <= 0) return
        val firstFrame = state.writtenFrames
        val nowNs = System.nanoTime()

        val ts = state.timestamp
        val haveTimestamp = try { track.getTimestamp(ts) } catch (_: Throwable) { false }
        val audible: Long
        val presentedNow: Long
        if (haveTimestamp && ts.nanoTime > 0L && ts.framePosition >= 0L) {
            audible = ts.nanoTime + (firstFrame - ts.framePosition) * 1_000_000_000L / rate
            presentedNow = ts.framePosition + (nowNs - ts.nanoTime) * rate / 1_000_000_000L
        } else {
            // No timestamp yet (start-up, some offload paths): playback head plus
            // an assumed fast-mixer + HAL latency. Coarser, still far better than "now".
            val head = try { track.playbackHeadPosition.toLong() and 0xFFFFFFFFL } catch (_: Throwable) { return }
            presentedNow = head
            audible = nowNs + (firstFrame - head) * 1_000_000_000L / rate + ASSUMED_OUTPUT_LATENCY_NS
        }

        val leadNs = audible - nowNs
        if (leadNs < -MAX_PAST_LEAD_NS || leadNs > MAX_FUTURE_LEAD_NS) {
            // Rebase after a flush, stop or track restart.
            state.writtenFrames = presentedNow.coerceAtLeast(0L)
            return
        }
        state.pendingAudibleNs = audible
    }

    /** Account for [frames] accepted by the write and return its audible-time anchor (0 = unknown). */
    fun commitWrite(state: TrackState, frames: Int): Long {
        val anchor = state.pendingAudibleNs
        state.pendingAudibleNs = 0L
        if (frames > 0) state.writtenFrames += frames
        return if (frames > 0) anchor else 0L
    }

    fun remove(track: AudioTrack) {
        states.remove(track)
    }

    fun activeSession(): Int {
        val now = android.os.SystemClock.elapsedRealtime()
        return states.values.firstOrNull { it.playing && now - it.lastPcmAtMs <= 1200L }?.sessionId ?: 0
    }

    fun isOnlyTrackStopped(track: AudioTrack): Boolean {
        val now = android.os.SystemClock.elapsedRealtime()
        return states.entries.none { (other, state) ->
            other !== track && state.playing && now - state.lastPcmAtMs <= 1400L
        }
    }

    private fun normalizeChannels(value: Int): Int = value.coerceIn(1, 8)

    private companion object {
        /** Typical fast-mixer buffer + HAL + DAC latency when no timestamp exists. */
        const val ASSUMED_OUTPUT_LATENCY_NS = 40_000_000L
        /** A blocking write of a very large block may start long before it returns. */
        const val MAX_PAST_LEAD_NS = 8_000_000_000L
        const val MAX_FUTURE_LEAD_NS = 4_000_000_000L
    }
}