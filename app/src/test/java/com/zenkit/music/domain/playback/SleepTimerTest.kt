package com.zenkit.music.domain.playback

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SleepTimerTest {

    @Test
    fun offStateIsInactive() {
        val state = SleepTimer.start(SleepTimerMode.Off, nowElapsedMs = 1_000L)
        assertFalse(state.isActive)
        assertNull(state.deadlineElapsedMs)
        assertNull(state.minutes)
        assertFalse(state.endOfTrack)
        assertNull(state.remainingMs(1_000L))
        assertFalse(state.isExpired(999_999L))
    }

    @Test
    fun afterMinutesSetsDeadlineAndPreset() {
        val state = SleepTimer.start(SleepTimerMode.AfterMinutes(15), nowElapsedMs = 5_000L)
        assertTrue(state.isActive)
        assertEquals(5_000L + 15 * 60_000L, state.deadlineElapsedMs)
        assertEquals(15, state.minutes)
        assertEquals(900_000L, state.remainingMs(5_000L))
        assertEquals(1_000L, state.remainingMs(state.deadlineElapsedMs!! - 1_000L))
        assertFalse(state.isExpired(state.deadlineElapsedMs!! - 1L))
    }

    @Test
    fun remainingNeverGoesNegativeAndDeadlineExpires() {
        val state = SleepTimer.start(SleepTimerMode.AfterMinutes(5), nowElapsedMs = 0L)
        assertEquals(0L, state.remainingMs(400_000L))
        assertTrue(state.isExpired(300_000L))
        assertTrue(state.isExpired(300_001L))
    }

    @Test
    fun minutesBelowOneAreClampedToOne() {
        val state = SleepTimer.start(SleepTimerMode.AfterMinutes(0), nowElapsedMs = 1_000L)
        assertEquals(1, state.minutes)
        assertEquals(1_000L + 60_000L, state.deadlineElapsedMs)
        val negative = SleepTimer.start(SleepTimerMode.AfterMinutes(-10), nowElapsedMs = 0L)
        assertEquals(60_000L, negative.deadlineElapsedMs)
    }

    @Test
    fun endOfTrackIsActiveWithoutDeadline() {
        val state = SleepTimer.start(SleepTimerMode.EndOfTrack, nowElapsedMs = 42L)
        assertTrue(state.isActive)
        assertTrue(state.endOfTrack)
        assertNull(state.deadlineElapsedMs)
        assertNull(state.remainingMs(42L))
        assertFalse(state.isExpired(Long.MAX_VALUE))
    }

    @Test
    fun clearResetsEverything() {
        val cleared = SleepTimer.clear()
        assertEquals(SleepTimerState(), cleared)
        assertFalse(cleared.isActive)
    }

    @Test
    fun presetsAreAscendingPositiveMinutes() {
        assertEquals(listOf(5, 10, 15, 30, 60), SleepTimer.presetMinutes)
        assertTrue(SleepTimer.presetMinutes.all { it > 0 })
        assertEquals(SleepTimer.presetMinutes.sorted(), SleepTimer.presetMinutes)
    }
}
