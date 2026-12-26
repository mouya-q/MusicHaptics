package com.mouya.musichaptics.phira

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhiraPlaybackClockTest {
    @Test
    fun pauseFreezesPositionAndResumeContinues() {
        var now = 1_000L
        val clock = PhiraPlaybackClock { now }

        assertNull(clock.positionMs())
        clock.setPlaying(true)
        now += 300L
        assertEquals(300L, clock.positionMs())

        clock.setPlaying(false)
        now += 5_000L
        assertNull(clock.positionMs())

        clock.setPlaying(true)
        now += 125L
        assertEquals(425L, clock.positionMs())
        assertEquals(2L, clock.sessionId())
    }

    @Test
    fun resetKeepsPlaybackStateAndStartsFromZero() {
        var now = 2_000L
        val clock = PhiraPlaybackClock { now }
        clock.setPlaying(true)
        now += 240L
        clock.reset()
        assertEquals(0L, clock.positionMs())
        now += 60L
        assertEquals(60L, clock.positionMs())
    }
}