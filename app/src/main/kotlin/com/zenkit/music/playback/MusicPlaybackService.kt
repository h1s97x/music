package com.zenkit.music.playback

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.zenkit.music.MusicApplication
import com.zenkit.music.R
import com.zenkit.music.data.EqualizerPreferences
import com.zenkit.music.data.PlaybackPreferences
import com.zenkit.music.domain.model.Track
import com.zenkit.music.domain.playback.EqualizerCurves
import com.zenkit.music.domain.playback.EqualizerSettings
import com.zenkit.music.domain.playback.PlaybackQueue
import com.zenkit.music.domain.playback.PlaybackSnapshot
import com.zenkit.music.domain.playback.PlaybackUiState
import com.zenkit.music.domain.playback.QueueOrderSync
import com.zenkit.music.domain.playback.QueueState
import com.zenkit.music.domain.playback.QueueTransition
import com.zenkit.music.domain.playback.RepeatMode
import com.zenkit.music.domain.playback.SleepTimer
import com.zenkit.music.domain.playback.SleepTimerFade
import com.zenkit.music.domain.playback.SleepTimerState
import com.zenkit.music.widget.MusicWidget
import java.util.Random
import kotlin.math.roundToInt
import android.media.audiofx.Equalizer as SystemEqualizer

/**
 * Media3 MediaSessionService: owns ExoPlayer, keeps playback alive in the background
 * and lets the notification / MediaController drive the domain queue engine.
 *
 * Gapless playback: the ExoPlayer playlist is kept in *play order* (physical index == queue
 * cursor), so ExoPlayer advances between tracks on its own without a pause. [PlaybackQueue]
 * remains the single source of truth for ordering; every reorder is mirrored into the player
 * with [QueueOrderSync] moves. The only time playback is held at a track boundary is the
 * "finish current track" sleep timer, which temporarily enables pause-at-end and REPEAT_OFF.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class MusicPlaybackService : MediaSessionService() {

    private lateinit var hub: PlaybackHub
    private lateinit var prefs: PlaybackPreferences
    private lateinit var eqPrefs: EqualizerPreferences
    private var player: ExoPlayer? = null
    private var session: MediaSession? = null
    private var queue: QueueState = QueueState()
    private var sleepTimer: SleepTimerState = SleepTimerState()
    private var equalizerSettings: EqualizerSettings = EqualizerSettings()
    private var systemEqualizer: SystemEqualizer? = null
    private var equalizerSessionId: Int = 0
    private var mutatingQueue = false
    private var pauseAtEndApplied = false
    private val random = Random()
    private val handler = Handler(Looper.getMainLooper())
    private val saveTicker = object : Runnable {
        override fun run() {
            saveSnapshot()
            handler.postDelayed(this, SAVE_INTERVAL_MS)
        }
    }
    private val sleepTimerTicker = object : Runnable {
        override fun run() {
            if (!sleepTimer.isActive) return
            val now = SystemClock.elapsedRealtime()
            if (sleepTimer.isExpired(now)) {
                pauseForSleepTimer()
            } else {
                applySleepVolume(sleepTimer.remainingMs(now))
                handler.postDelayed(this, SLEEP_TIMER_TICK_MS)
            }
        }
    }

    /** Refreshes the home-screen widget progress while audio is actually playing. */
    private val widgetProgressTicker = object : Runnable {
        override fun run() {
            val exo = player ?: return
            if (!exo.isPlaying) return
            publishWidgetProgress(exo)
            handler.postDelayed(this, WIDGET_PROGRESS_INTERVAL_MS)
        }
    }

    /** Reshuffles the upcoming tracks after a shuffled REPEAT_ALL wrap, off the listener callback. */
    private val wrapReshuffleRunnable = Runnable { reshuffleAfterWrap() }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            publish()
            handler.removeCallbacks(saveTicker)
            handler.removeCallbacks(widgetProgressTicker)
            if (isPlaying) {
                handler.postDelayed(saveTicker, SAVE_INTERVAL_MS)
                handler.postDelayed(widgetProgressTicker, WIDGET_PROGRESS_INTERVAL_MS)
            } else {
                saveSnapshot()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            // STATE_ENDED only happens with REPEAT_OFF (or the sleep timer forcing it) on the last
            // track. The "finish current track" timer consumes the end here; otherwise stay paused.
            if (playbackState == Player.STATE_ENDED && sleepTimer.endOfTrack) {
                consumeEndOfTrackSleepTimer()
            }
            publish()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            // pause-at-end is only enabled while the "finish current track" timer is armed, so this
            // reason marks the timer's track boundary rather than a normal gapless advance.
            if (!playWhenReady &&
                reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM &&
                sleepTimer.endOfTrack
            ) {
                consumeEndOfTrackSleepTimer()
            }
            publish()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (!mutatingQueue) syncCursorFromPlayer()
            publish()
            saveSnapshot()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            if (!mutatingQueue) {
                syncCursorFromPlayer()
                if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION &&
                    queue.shuffle &&
                    queue.repeatMode == RepeatMode.ALL &&
                    queue.size > 1 &&
                    oldPosition.mediaItemIndex == queue.size - 1 &&
                    newPosition.mediaItemIndex == 0
                ) {
                    handler.removeCallbacks(wrapReshuffleRunnable)
                    handler.post(wrapReshuffleRunnable)
                }
            }
            publish()
            saveSnapshot()
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            if (!mutatingQueue && reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) {
                rebuildQueueFromPlayer()
            }
            publish()
            saveSnapshot()
        }
    }

    override fun onCreate() {
        super.onCreate()
        val container = (application as MusicApplication).container
        hub = container.hub
        prefs = container.playbackPreferences
        eqPrefs = container.equalizerPreferences
        equalizerSettings = eqPrefs.load()
        createPlaybackChannel()
        val exo = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        exo.addListener(playerListener)
        player = exo

        val forwarding = object : ForwardingPlayer(exo) {
            override fun seekToNext() = skipNext(forcePlay = true)
            override fun seekToNextMediaItem() = skipNext(forcePlay = true)
            override fun seekToPrevious() = skipPrevious()
            override fun seekToPreviousMediaItem() = skipPrevious()
            override fun setRepeatMode(repeatMode: Int) = updateRepeatMode(repeatMode)
            override fun setShuffleModeEnabled(enabled: Boolean) = updateShuffle(enabled)
        }
        session = MediaSession.Builder(this, forwarding).build()

        val provider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(CHANNEL_ID)
            .build()
        provider.setSmallIcon(R.drawable.ic_notification)
        setMediaNotificationProvider(provider)

        restoreSnapshot()
        hub.setCommandHandler(::handleCommand)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val exo = player
        if (exo == null || !exo.playWhenReady) {
            saveSnapshot()
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        hub.setCommandHandler(null)
        releaseSystemEqualizer()
        saveSnapshot()
        session?.run {
            player.release()
            release()
        }
        session = null
        player = null
        MusicWidget.updateAll(this, PlaybackUiState())
        super.onDestroy()
    }

    private fun createPlaybackChannel() {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.playback_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.playback_channel_description)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun handleCommand(command: PlaybackCommand) {
        when (command) {
            is PlaybackCommand.SetSleepTimer -> applySleepTimer(command.mode)
            is PlaybackCommand.SetEqualizer -> applyEqualizer(command.settings)
            is PlaybackCommand.MoveQueueItem -> moveQueueItem(command.fromOrderPosition, command.toOrderPosition)
            is PlaybackCommand.RemoveQueueItem -> removeQueueItem(command.orderPosition)
            is PlaybackCommand.PlayTracks -> playTracks(command.tracks, command.startIndex)
            is PlaybackCommand.SwitchQueue -> switchQueue(command.snapshot)
        }
    }

    /** Restores a saved queue, keeping the current play / pause state and leaving timer / equalizer untouched. */
    private fun switchQueue(snapshot: PlaybackSnapshot) {
        val exo = player ?: return
        if (snapshot.tracks.isEmpty()) return
        installQueue(snapshot, play = exo.isPlaying)
    }

    /** Starts a fresh library selection, honouring the current shuffle / repeat preferences. */
    private fun playTracks(tracks: List<Track>, startIndex: Int) {
        if (tracks.isEmpty()) return
        val state = PlaybackQueue.create(tracks.size, startIndex, queue.shuffle, queue.repeatMode, random)
        installQueue(
            PlaybackSnapshot(
                tracks = tracks,
                order = state.order,
                cursor = state.cursor,
                positionMs = 0L,
                repeatMode = state.repeatMode,
                shuffle = state.shuffle,
            ),
            play = true,
        )
    }

    /** Reorders the play order and mirrors it into the player so the current track keeps playing. */
    private fun moveQueueItem(fromOrderPosition: Int, toOrderPosition: Int) {
        val next = PlaybackQueue.move(queue, fromOrderPosition, toOrderPosition)
        if (next == queue) return
        val oldOrder = queue.order
        mutatingQueue = true
        try {
            applyOrder(oldOrder, next.order)
        } finally {
            mutatingQueue = false
        }
        queue = next
        publish()
        saveSnapshot()
    }

    /** Removes an entry from both the play order and the ExoPlayer playlist (physical index == position). */
    private fun removeQueueItem(orderPosition: Int) {
        val exo = player ?: return
        if (orderPosition !in 0 until queue.size) return
        if (exo.mediaItemCount != queue.size) return
        val removedCurrent = orderPosition == queue.cursor
        val wasPlaying = exo.isPlaying
        mutatingQueue = true
        try {
            exo.removeMediaItem(orderPosition)
            queue = PlaybackQueue.removeAt(queue, orderPosition)
            if (queue.isEmpty) {
                exo.stop()
            } else if (removedCurrent) {
                val target = queue.cursor.coerceIn(0, exo.mediaItemCount - 1)
                exo.seekTo(target, 0L)
                if (wasPlaying) {
                    exo.prepare()
                    exo.play()
                } else {
                    exo.pause()
                }
            }
        } finally {
            mutatingQueue = false
        }
        publish()
        saveSnapshot()
    }

    private fun applyEqualizer(settings: EqualizerSettings) {
        equalizerSettings = settings
        eqPrefs.save(settings)
        player?.let { syncSystemEqualizer(it) }
        publish()
    }

    /** Attaches the platform equalizer to the player audio session and pushes the current curve into it. */
    private fun syncSystemEqualizer(exo: ExoPlayer) {
        val sessionId = exo.audioSessionId
        if (sessionId <= 0) return
        if (sessionId != equalizerSessionId || systemEqualizer == null) {
            releaseSystemEqualizer()
            val created = runCatching { SystemEqualizer(0, sessionId) }.getOrNull() ?: return
            systemEqualizer = created
            equalizerSessionId = sessionId
        }
        val eq = systemEqualizer ?: return
        runCatching {
            eq.enabled = equalizerSettings.enabled
            val range = eq.bandLevelRange
            val low = maxOf(range[0].toInt(), Short.MIN_VALUE.toInt())
            val high = minOf(range[1].toInt(), Short.MAX_VALUE.toInt())
            val bands = eq.numberOfBands.toInt()
            for (band in 0 until bands) {
                val centerHz = eq.getCenterFreq(band.toShort()) / 1000f
                val db = EqualizerCurves.dbForFrequency(equalizerSettings, centerHz)
                val millibels = (db * 100f).roundToInt().coerceIn(low, high)
                eq.setBandLevel(band.toShort(), millibels.toShort())
            }
        }
    }

    private fun releaseSystemEqualizer() {
        val eq = systemEqualizer
        systemEqualizer = null
        equalizerSessionId = 0
        if (eq != null) runCatching { eq.release() }
    }

    private fun applySleepTimer(mode: com.zenkit.music.domain.playback.SleepTimerMode) {
        sleepTimer = SleepTimer.start(mode, SystemClock.elapsedRealtime())
        handler.removeCallbacks(sleepTimerTicker)
        if (sleepTimer.isActive) handler.postDelayed(sleepTimerTicker, SLEEP_TIMER_TICK_MS)
        applySleepVolume(sleepTimer.remainingMs(SystemClock.elapsedRealtime()))
        applySleepPlayerFlags()
        if (sleepTimer.isExpired(SystemClock.elapsedRealtime())) pauseForSleepTimer()
        publish()
    }

    /**
     * Applies the sleep fade: inside the last [SleepTimerFade.FADE_WINDOW_MS] the player volume
     * ramps down, and once no deadline is running it is restored to full so a later resume is
     * never silent.
     */
    private fun applySleepVolume(remainingMs: Long?) {
        val exo = player ?: return
        val target = SleepTimerFade.volume(remainingMs) ?: 1f
        if (exo.volume != target) exo.volume = target
    }

    /**
     * Keeps the player's boundary behaviour in sync with the sleep timer. Normally ExoPlayer
     * advances gaplessly; only the "finish current track" timer holds playback at the end of the
     * current item (pause-at-end + REPEAT_OFF so it neither loops nor wraps).
     */
    private fun applySleepPlayerFlags() {
        val exo = player ?: return
        val holdAtEnd = sleepTimer.endOfTrack
        if (pauseAtEndApplied != holdAtEnd) {
            exo.setPauseAtEndOfMediaItems(holdAtEnd)
            pauseAtEndApplied = holdAtEnd
        }
        applyExoRepeatMode()
    }

    /** Mirrors the domain repeat mode into ExoPlayer, forcing REPEAT_OFF while the end-of-track timer is armed. */
    private fun applyExoRepeatMode() {
        val exo = player ?: return
        val mode = when {
            sleepTimer.endOfTrack -> Player.REPEAT_MODE_OFF
            queue.repeatMode == RepeatMode.ONE -> Player.REPEAT_MODE_ONE
            queue.repeatMode == RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            else -> Player.REPEAT_MODE_OFF
        }
        if (exo.repeatMode != mode) exo.repeatMode = mode
    }

    /** Stops playback once the sleep timer fires and returns the timer row to the idle state. */
    private fun pauseForSleepTimer() {
        sleepTimer = SleepTimer.clear()
        handler.removeCallbacks(sleepTimerTicker)
        applySleepVolume(null)
        val exo = player
        if (exo != null && exo.isPlaying) exo.pause()
        applySleepPlayerFlags()
        publish()
        saveSnapshot()
    }

    /**
     * Handles the "finish current track" timer at the track boundary.
     * Returns true when the timer consumed the track end and playback was paused.
     */
    private fun consumeEndOfTrackSleepTimer(): Boolean {
        if (!sleepTimer.endOfTrack) return false
        sleepTimer = SleepTimer.clear()
        handler.removeCallbacks(sleepTimerTicker)
        applySleepVolume(null)
        val exo = player
        if (exo != null && exo.isPlaying) exo.pause()
        applySleepPlayerFlags()
        publish()
        saveSnapshot()
        return true
    }

    private fun updateRepeatMode(playerMode: Int) {
        val mode = when (playerMode) {
            Player.REPEAT_MODE_OFF -> RepeatMode.OFF
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            else -> RepeatMode.ALL
        }
        queue = PlaybackQueue.setRepeatMode(queue, mode)
        applyExoRepeatMode()
        publish()
        saveSnapshot()
    }

    private fun updateShuffle(enabled: Boolean) {
        if (enabled != queue.shuffle) {
            val oldOrder = queue.order
            val next = PlaybackQueue.toggleShuffle(queue, random)
            mutatingQueue = true
            try {
                applyOrder(oldOrder, next.order)
            } finally {
                mutatingQueue = false
            }
            queue = next
        }
        publish()
        saveSnapshot()
    }

    private fun skipNext(forcePlay: Boolean) {
        val exo = player ?: return
        if (exo.mediaItemCount == 0) return
        applyTransition(PlaybackQueue.next(queue, auto = false, random = random), forcePlay = forcePlay)
    }

    private fun skipPrevious() {
        val exo = player ?: return
        if (exo.mediaItemCount == 0) return
        if (exo.currentPosition > RESTART_THRESHOLD_MS) {
            exo.seekTo(exo.currentMediaItemIndex, 0L)
            exo.play()
            publish()
            return
        }
        applyTransition(PlaybackQueue.previous(queue), forcePlay = true)
    }

    private fun applyTransition(transition: QueueTransition, forcePlay: Boolean) {
        val exo = player ?: return
        val oldOrder = queue.order
        val next = transition.state
        if (next.order != oldOrder) {
            mutatingQueue = true
            try {
                applyOrder(oldOrder, next.order)
            } finally {
                mutatingQueue = false
            }
        }
        queue = next
        if (transition.ended) {
            if (exo.isPlaying) exo.pause()
            publish()
            saveSnapshot()
            return
        }
        // The physical playlist is in play order, so the target is the queue cursor itself.
        val target = next.cursor.coerceIn(0, (exo.mediaItemCount - 1).coerceAtLeast(0))
        exo.seekTo(target, 0L)
        if (forcePlay) {
            exo.prepare()
            exo.play()
        }
        publish()
        saveSnapshot()
    }

    /**
     * Reshuffles the tracks after the head once a shuffled REPEAT_ALL cycle wraps to index 0.
     * Runs off the listener callback so the player is not mutated while it dispatches events.
     */
    private fun reshuffleAfterWrap() {
        val exo = player ?: return
        if (!queue.shuffle || queue.repeatMode != RepeatMode.ALL || queue.size <= 1) return
        if (exo.mediaItemCount != queue.size || exo.currentMediaItemIndex != 0 || queue.cursor != 0) return
        val oldOrder = queue.order
        val reshuffled = PlaybackQueue.reshuffleUpcoming(queue, random)
        if (reshuffled.order == oldOrder) return
        mutatingQueue = true
        try {
            applyOrder(oldOrder, reshuffled.order)
        } finally {
            mutatingQueue = false
        }
        queue = reshuffled
        publish()
        saveSnapshot()
    }

    /**
     * Safety net for an external playlist replacement (the app itself always goes through
     * [installQueue]). Such a playlist arrives in natural order, so adopt it as the play order.
     */
    private fun rebuildQueueFromPlayer() {
        val exo = player ?: return
        val size = exo.mediaItemCount
        if (size <= 0) {
            queue = queue.copy(order = emptyList(), cursor = 0)
            return
        }
        val playerIndex = exo.currentMediaItemIndex.coerceIn(0, size - 1)
        queue = QueueState(
            order = (0 until size).toList(),
            cursor = playerIndex,
            repeatMode = queue.repeatMode,
            shuffle = false,
        )
        applyExoRepeatMode()
    }

    private fun syncCursorFromPlayer() {
        val exo = player ?: return
        if (queue.isEmpty || exo.mediaItemCount != queue.size) return
        val index = exo.currentMediaItemIndex.coerceIn(0, queue.size - 1)
        if (index != queue.cursor) queue = queue.copy(cursor = index)
    }

    /** Applies play-order moves to the physical playlist; the caller must hold [mutatingQueue]. */
    private fun applyOrder(currentOrder: List<Int>, targetOrder: List<Int>) {
        val exo = player ?: return
        val moves = QueueOrderSync.moves(currentOrder, targetOrder) ?: return
        for (move in moves) exo.moveMediaItem(move.from, move.to)
    }

    /** Reconstructs the natural-order track list from the play-order physical playlist. */
    private fun tracksInNaturalOrder(exo: ExoPlayer): List<Track> {
        val size = exo.mediaItemCount
        val physical = List(size) { MediaItemMapper.fromMediaItem(exo.getMediaItemAt(it)) }
        if (queue.size != size) return physical
        val natural = MutableList<Track?>(size) { null }
        for (position in 0 until size) {
            val naturalIndex = queue.order.getOrNull(position) ?: continue
            if (naturalIndex in 0 until size) natural[naturalIndex] = physical[position]
        }
        return List(size) { natural[it] ?: physical[it] }
    }

    private fun publish() {
        if (mutatingQueue) return
        val exo = player
        if (exo == null) {
            val idle = PlaybackUiState()
            hub.set(idle)
            MusicWidget.updateAll(this, idle)
            return
        }
        val size = exo.mediaItemCount
        val tracks = tracksInNaturalOrder(exo)
        val currentIndex = queue.currentIndex ?: exo.currentMediaItemIndex.takeIf { it in 0 until size }
        val duration = exo.duration.takeIf { it > 0L && it != C.TIME_UNSET }
            ?: tracks.getOrNull(currentIndex ?: -1)?.durationMs
            ?: 0L
        val position = if (exo.playbackState == Player.STATE_ENDED) 0L else exo.currentPosition.coerceAtLeast(0L)
        syncSystemEqualizer(exo)
        val state = PlaybackUiState(
            tracks = tracks,
            order = queue.order,
            cursor = queue.cursor.coerceIn(0, (queue.size - 1).coerceAtLeast(0)),
            repeatMode = queue.repeatMode,
            shuffle = queue.shuffle,
            isPlaying = exo.isPlaying,
            isPrepared = exo.playbackState != Player.STATE_IDLE && exo.playbackState != Player.STATE_ENDED,
            positionMs = position,
            durationMs = duration,
            sleepTimer = sleepTimer,
            equalizer = equalizerSettings,
        )
        hub.set(state)
        MusicWidget.updateAll(this, state)
    }

    /** Sends only the live position to the widget so the hub state is not republished every second. */
    private fun publishWidgetProgress(exo: ExoPlayer) {
        val state = hub.state.value
        if (state.isEmpty) return
        val duration = exo.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: state.durationMs
        val position = if (exo.playbackState == Player.STATE_ENDED) 0L else exo.currentPosition.coerceAtLeast(0L)
        MusicWidget.updateAll(this, state.copy(positionMs = position, durationMs = duration))
    }

    private fun saveSnapshot() {
        if (mutatingQueue) return
        val exo = player ?: return
        val size = exo.mediaItemCount
        if (size <= 0) {
            prefs.save(PlaybackSnapshot.EMPTY)
            return
        }
        if (queue.size != size) return
        val tracks = tracksInNaturalOrder(exo)
        val position = if (exo.playbackState == Player.STATE_ENDED) 0L else clampPosition(exo, exo.currentPosition.coerceAtLeast(0L))
        prefs.save(
            PlaybackSnapshot(
                tracks = tracks,
                order = queue.order,
                cursor = queue.cursor,
                positionMs = position,
                repeatMode = queue.repeatMode,
                shuffle = queue.shuffle,
            ),
        )
    }

    private fun restoreSnapshot() {
        val snapshot = prefs.load()
        if (snapshot.tracks.isEmpty()) return
        installQueue(snapshot, play = false)
    }

    /**
     * Loads a full queue snapshot into the player in play order and seeks to the saved track /
     * position. Shared by cold-start restore (paused) and queue switching (keeps play state).
     */
    private fun installQueue(snapshot: PlaybackSnapshot, play: Boolean) {
        val exo = player ?: return
        if (snapshot.tracks.isEmpty()) return
        val sanitized = PlaybackQueue.sanitize(
            size = snapshot.tracks.size,
            order = snapshot.order,
            cursor = snapshot.cursor,
            repeatMode = snapshot.repeatMode,
            shuffle = snapshot.shuffle,
        )
        val currentNatural = sanitized.currentIndex ?: 0
        // Seeking to (or past) the exact item duration spills into the next item, so keep a small margin.
        val trackDuration = snapshot.tracks.getOrNull(currentNatural)?.durationMs ?: 0L
        val restorePosition = if (trackDuration > 0L) {
            snapshot.positionMs.coerceIn(0L, (trackDuration - END_TOLERANCE_MS).coerceAtLeast(0L))
        } else {
            snapshot.positionMs.coerceAtLeast(0L)
        }
        mutatingQueue = true
        try {
            queue = sanitized
            exo.setMediaItems(snapshot.tracks.map(MediaItemMapper::toMediaItem))
            applyOrder((0 until sanitized.size).toList(), sanitized.order)
            exo.seekTo(sanitized.cursor, restorePosition)
            exo.prepare()
            if (play) exo.play() else exo.pause()
        } finally {
            mutatingQueue = false
        }
        applySleepPlayerFlags()
        publish()
        saveSnapshot()
    }

    /** Clamps a position inside the current item so saving/restoring never lands exactly on the item boundary. */
    private fun clampPosition(exo: ExoPlayer, positionMs: Long): Long {
        val duration = exo.duration
        if (duration <= 0L || duration == C.TIME_UNSET) return positionMs
        return positionMs.coerceIn(0L, (duration - END_TOLERANCE_MS).coerceAtLeast(0L))
    }

    companion object {
        const val CHANNEL_ID = "music_playback"
        private const val SAVE_INTERVAL_MS = 5_000L
        private const val WIDGET_PROGRESS_INTERVAL_MS = 1_000L
        private const val SLEEP_TIMER_TICK_MS = 250L
        private const val RESTART_THRESHOLD_MS = 3_000L
        private const val END_TOLERANCE_MS = 100L
    }
}
