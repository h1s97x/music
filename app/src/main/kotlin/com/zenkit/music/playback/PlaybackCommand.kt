package com.zenkit.music.playback

import com.zenkit.music.domain.playback.EqualizerSettings
import com.zenkit.music.domain.playback.SleepTimerMode

/** In-process commands sent from the UI layer to [MusicPlaybackService]. */
sealed interface PlaybackCommand {
    data class SetSleepTimer(val mode: SleepTimerMode) : PlaybackCommand
    data class SetEqualizer(val settings: EqualizerSettings) : PlaybackCommand
    data class MoveQueueItem(val fromOrderPosition: Int, val toOrderPosition: Int) : PlaybackCommand
    data class RemoveQueueItem(val orderPosition: Int) : PlaybackCommand
}
