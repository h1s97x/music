package com.zenkit.music.domain.playback

import com.zenkit.music.domain.model.Track
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaybackUiStateTest {

    private fun track(id: Long, durationMs: Long = 100_000L) = Track(
        id = id,
        title = "歌曲$id",
        artist = "歌手",
        album = "专辑",
        albumId = 1L,
        durationMs = durationMs,
        uri = "content://media/external/audio/media/$id",
    )

    @Test
    fun emptyStateHasNoCurrentTrack() {
        val state = PlaybackUiState()
        assertTrue(state.isEmpty)
        assertNull(state.currentTrack)
        assertNull(state.currentTrackIndex)
        assertEquals(emptyList(), state.orderedPositions())
        assertEquals(emptyList(), state.upcomingPositions())
        assertEquals(emptyList(), state.upcomingTracks())
        assertEquals(0L, state.durationOrTrack)
    }

    @Test
    fun currentTrackFollowsOrderAndCursor() {
        val tracks = listOf(track(10), track(11), track(12))
        val state = PlaybackUiState(tracks = tracks, order = listOf(2, 0, 1), cursor = 1)
        assertFalse(state.isEmpty)
        assertEquals(0, state.currentTrackIndex)
        assertEquals(10L, state.currentTrack?.id)
    }

    @Test
    fun emptyWhenOrderMissingOrTracksMissing() {
        assertTrue(PlaybackUiState(tracks = listOf(track(1)), order = emptyList()).isEmpty)
        assertTrue(PlaybackUiState(tracks = emptyList(), order = listOf(0)).isEmpty)
    }

    @Test
    fun outOfRangeCursorHasNoCurrentTrack() {
        val state = PlaybackUiState(tracks = listOf(track(1)), order = listOf(0), cursor = 5)
        assertNull(state.currentTrack)
        assertNull(state.currentTrackIndex)
    }

    @Test
    fun durationOrTrackPrefersPlayerDurationThenFallsBackToTrack() {
        val tracks = listOf(track(1, durationMs = 180_000L))
        val fallback = PlaybackUiState(tracks = tracks, order = listOf(0), cursor = 0, durationMs = 0L)
        assertEquals(180_000L, fallback.durationOrTrack)
        val prepared = fallback.copy(durationMs = 179_000L)
        assertEquals(179_000L, prepared.durationOrTrack)
    }

    private val fourTracks = listOf(track(10), track(11), track(12), track(13))

    @Test
    fun orderedPositionsCycleFromCursor() {
        val state = PlaybackUiState(tracks = fourTracks, order = listOf(0, 1, 2, 3), cursor = 2)
        assertEquals(listOf(2, 3, 0, 1), state.orderedPositions())
    }

    @Test
    fun orderedPositionsClampInvalidCursor() {
        val state = PlaybackUiState(tracks = fourTracks.take(3), order = listOf(0, 1, 2), cursor = 99)
        assertEquals(listOf(2, 0, 1), state.orderedPositions())
    }

    @Test
    fun upcomingPositionsExcludeCurrentAndWrapForRepeatAll() {
        val state = PlaybackUiState(
            tracks = fourTracks,
            order = listOf(0, 1, 2, 3),
            cursor = 2,
            repeatMode = RepeatMode.ALL,
        )
        assertEquals(listOf(3, 0, 1, 2), state.upcomingPositions())
    }

    @Test
    fun upcomingPositionsStopAtEndForRepeatOff() {
        val state = PlaybackUiState(
            tracks = fourTracks,
            order = listOf(0, 1, 2, 3),
            cursor = 2,
            repeatMode = RepeatMode.OFF,
        )
        assertEquals(listOf(3), state.upcomingPositions())
    }

    @Test
    fun upcomingTracksMapsOrderPositionsToTracks() {
        val tracks = listOf(track(10), track(11), track(12))
        val state = PlaybackUiState(tracks = tracks, order = listOf(2, 0, 1), cursor = 0, repeatMode = RepeatMode.OFF)
        // order after cursor 0: positions 1 -> track 0, position 2 -> track 1
        assertEquals(listOf(10L, 11L), state.upcomingTracks().map { it.id })
    }

    @Test
    fun upcomingTracksSkipsOutOfRangeTrackIndex() {
        val tracks = listOf(track(10))
        val state = PlaybackUiState(tracks = tracks, order = listOf(0, 5), cursor = 0, repeatMode = RepeatMode.OFF)
        assertEquals(emptyList(), state.upcomingTracks())
    }

    @Test
    fun durationOrTrackIgnoresNegativePlayerDuration() {
        val tracks = listOf(track(1, durationMs = 180_000L))
        val state = PlaybackUiState(tracks = tracks, order = listOf(0), cursor = 0, durationMs = -5L)
        assertEquals(180_000L, state.durationOrTrack)
        assertEquals(0L, PlaybackUiState(durationMs = -5L).durationOrTrack)
    }
}
