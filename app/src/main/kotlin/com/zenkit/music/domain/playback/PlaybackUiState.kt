package com.zenkit.music.domain.playback

import com.zenkit.music.domain.model.Track

/** UI-facing playback state published by the playback service. */
data class PlaybackUiState(
    val tracks: List<Track> = emptyList(),
    val order: List<Int> = emptyList(),
    val cursor: Int = 0,
    val repeatMode: RepeatMode = RepeatMode.ALL,
    val shuffle: Boolean = false,
    val isPlaying: Boolean = false,
    val isPrepared: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val sleepTimer: SleepTimerState = SleepTimerState(),
    val equalizer: EqualizerSettings = EqualizerSettings(),
) {
    val isEmpty: Boolean get() = tracks.isEmpty() || order.isEmpty()
    val currentTrack: Track? get() = if (isEmpty) null else tracks.getOrNull(order.getOrNull(cursor) ?: -1)
    val currentTrackIndex: Int? get() = if (isEmpty) null else order.getOrNull(cursor)
    val durationOrTrack: Long get() = if (durationMs > 0L) durationMs else currentTrack?.durationMs ?: 0L

    /** Order positions in play order starting at the current entry. */
    fun orderedPositions(): List<Int> {
        if (isEmpty) return emptyList()
        val start = cursor.coerceIn(0, order.size - 1)
        return (0 until order.size).map { (start + it) % order.size }
    }

    fun upcomingPositions(): List<Int> {
        if (isEmpty) return emptyList()
        val state = QueueState(order = order, cursor = cursor, repeatMode = repeatMode, shuffle = shuffle)
        return PlaybackQueue.upcomingPositions(state, includeCurrent = false)
    }

    fun upcomingTracks(): List<Track> = upcomingPositions().mapNotNull { tracks.getOrNull(order[it]) }
}
