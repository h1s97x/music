package com.zenkit.music.playback

import com.zenkit.music.domain.model.Track
import com.zenkit.music.domain.playback.EqualizerSettings
import com.zenkit.music.domain.playback.PlaybackSnapshot
import com.zenkit.music.domain.playback.SleepTimerMode

/** In-process commands sent from the UI layer to [MusicPlaybackService]. */
sealed interface PlaybackCommand {
    data class SetSleepTimer(val mode: SleepTimerMode) : PlaybackCommand
    data class SetEqualizer(val settings: EqualizerSettings) : PlaybackCommand
    data class MoveQueueItem(val fromOrderPosition: Int, val toOrderPosition: Int) : PlaybackCommand
    data class RemoveQueueItem(val orderPosition: Int) : PlaybackCommand
    data class PlayTracks(val tracks: List<Track>, val startIndex: Int) : PlaybackCommand
    data class SwitchQueue(val snapshot: PlaybackSnapshot) : PlaybackCommand
}
