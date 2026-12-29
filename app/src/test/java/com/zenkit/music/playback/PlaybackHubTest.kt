package com.zenkit.music.playback

import com.zenkit.music.domain.playback.PlaybackUiState
import com.zenkit.music.domain.playback.SleepTimerMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlaybackHubTest {

    @Test
    fun stateStartsEmptyAndCanBeSetOrUpdated() {
        val hub = PlaybackHub()
        assertEquals(PlaybackUiState(), hub.state.value)

        val state = PlaybackUiState(positionMs = 1_500L, durationMs = 5_000L)
        hub.set(state)
        assertEquals(state, hub.state.value)

        hub.update { it.copy(positionMs = it.positionMs + 500L) }
        assertEquals(2_000L, hub.state.value.positionMs)
        assertEquals(5_000L, hub.state.value.durationMs)
    }

    @Test
    fun dispatchForwardsToRegisteredHandlerAndClearsWithNull() {
        val hub = PlaybackHub()
        val received = mutableListOf<PlaybackCommand>()

        hub.dispatch(PlaybackCommand.SetSleepTimer(SleepTimerMode.AfterMinutes(15)))
        assertTrue(received.isEmpty())

        hub.setCommandHandler { received += it }
        val timer = PlaybackCommand.SetSleepTimer(SleepTimerMode.AfterMinutes(30))
        val endOfTrack = PlaybackCommand.SetSleepTimer(SleepTimerMode.EndOfTrack)
        hub.dispatch(timer)
        hub.dispatch(endOfTrack)
        assertEquals(listOf<PlaybackCommand>(timer, endOfTrack), received)

        hub.setCommandHandler(null)
        hub.dispatch(timer)
        assertEquals(2, received.size)
    }
}
