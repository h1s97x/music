package com.zenkit.music.domain.playback

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SleepTimerFadeTest {

    @Test
    fun windowIsTenSeconds() {
        assertEquals(10_000L, SleepTimerFade.FADE_WINDOW_MS)
    }

    @Test
    fun noDeadlineLeavesTheVolumeUntouched() {
        assertNull(SleepTimerFade.volume(null))
    }

    @Test
    fun fullVolumeOutsideTheWindow() {
        assertEquals(1f, SleepTimerFade.volume(10_000L))
        assertEquals(1f, SleepTimerFade.volume(60_000L))
    }

    @Test
    fun rampsLinearlyInsideTheWindow() {
        assertEquals(0.5f, SleepTimerFade.volume(5_000L)!!, 0.001f)
        assertEquals(0.25f, SleepTimerFade.volume(2_500L)!!, 0.001f)
        assertEquals(0.1f, SleepTimerFade.volume(1_000L)!!, 0.001f)
    }

    @Test
    fun silenceAtAndAfterTheDeadline() {
        assertEquals(0f, SleepTimerFade.volume(0L))
        assertEquals(0f, SleepTimerFade.volume(-500L))
    }

    @Test
    fun onlyDeadlineTimersFade() {
        val endOfTrack = SleepTimer.start(SleepTimerMode.EndOfTrack, nowElapsedMs = 0L)
        assertNull(SleepTimerFade.volume(endOfTrack.remainingMs(1_000L)))

        val timed = SleepTimer.start(SleepTimerMode.AfterMinutes(1), nowElapsedMs = 0L)
        assertEquals(1f, SleepTimerFade.volume(timed.remainingMs(0L)))
        assertEquals(0.5f, SleepTimerFade.volume(timed.remainingMs(55_000L))!!, 0.001f)
    }
}
