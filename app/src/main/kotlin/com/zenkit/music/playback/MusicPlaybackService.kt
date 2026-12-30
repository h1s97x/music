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
    private var restoring = false
    private var mutatingQueue = false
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
            if (playbackState == Player.STATE_ENDED && !restoring) {
                if (!consumeEndOfTrackSleepTimer()) skipNext(auto = true, forcePlay = true)
            }
            publish()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            // pauseAtEndOfMediaItems pauses at the end of a non-final item with this reason instead of STATE_ENDED.
            // Ignore the same reason when it fires at position 0 while leaving STATE_ENDED after our own transition.
            val exo = player
            val atRealEnd = exo != null &&
                exo.playbackState == Player.STATE_READY &&
                exo.duration > 0L && exo.duration != C.TIME_UNSET &&
                exo.currentPosition >= exo.duration - END_TOLERANCE_MS
            if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM && atRealEnd && !restoring) {
                if (!consumeEndOfTrackSleepTimer()) skipNext(auto = true, forcePlay = true)
            }
            publish()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (!restoring && !mutatingQueue) syncCursorFromPlayer()
            publish()
            saveSnapshot()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            if (!restoring && !mutatingQueue) syncCursorFromPlayer()
            publish()
            saveSnapshot()
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            if (!restoring && !mutatingQueue && reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) {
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
        exo.setPauseAtEndOfMediaItems(true)
        exo.addListener(playerListener)
        player = exo

        val forwarding = object : ForwardingPlayer(exo) {
            override fun seekToNext() = skipNext(auto = false, forcePlay = true)
            override fun seekToNextMediaItem() = skipNext(auto = false, forcePlay = true)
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
        }
    }

    /** Reorders the play order only; media items stay in place and later skips follow [queue]. */
    private fun moveQueueItem(fromOrderPosition: Int, toOrderPosition: Int) {
        val next = PlaybackQueue.move(queue, fromOrderPosition, toOrderPosition)
        if (next == queue) return
        queue = next
        publish()
        saveSnapshot()
    }

    /** Removes an entry from both the play order and the ExoPlayer playlist. */
    private fun removeQueueItem(orderPosition: Int) {
        val exo = player ?: return
        if (orderPosition !in 0 until queue.size) return
        if (exo.mediaItemCount != queue.size) return
        val removedMediaIndex = queue.order[orderPosition]
        val removedCurrent = orderPosition == queue.cursor
        val wasPlaying = exo.isPlaying
        mutatingQueue = true
        try {
            exo.removeMediaItem(removedMediaIndex)
            queue = PlaybackQueue.removeAt(queue, orderPosition)
            if (queue.isEmpty) {
                exo.stop()
            } else if (removedCurrent) {
                val target = (queue.currentIndex ?: 0).coerceIn(0, exo.mediaItemCount - 1)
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

    /** Stops playback once the sleep timer fires and returns the timer row to the idle state. */
    private fun pauseForSleepTimer() {
        sleepTimer = SleepTimer.clear()
        handler.removeCallbacks(sleepTimerTicker)
        applySleepVolume(null)
        val exo = player
        if (exo != null && exo.isPlaying) exo.pause()
        publish()
        saveSnapshot()
    }

    /**
     * Handles the "finish current track" timer before normal auto-advance.
     * Returns true when the timer consumed the track end and playback was paused.
     */
    private fun consumeEndOfTrackSleepTimer(): Boolean {
        if (!sleepTimer.endOfTrack) return false
        sleepTimer = SleepTimer.clear()
        handler.removeCallbacks(sleepTimerTicker)
        applySleepVolume(null)
        val exo = player
        if (exo != null && exo.isPlaying) exo.pause()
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
        publish()
        saveSnapshot()
    }

    private fun updateShuffle(enabled: Boolean) {
        if (enabled != queue.shuffle) {
            queue = PlaybackQueue.toggleShuffle(queue, random)
        }
        publish()
        saveSnapshot()
    }

    private fun skipNext(auto: Boolean, forcePlay: Boolean) {
        val exo = player ?: return
        if (exo.mediaItemCount == 0) return
        applyTransition(PlaybackQueue.next(queue, auto, random), forcePlay = forcePlay)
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
        queue = transition.state
        if (transition.ended) {
            if (exo.isPlaying) exo.pause()
            publish()
            saveSnapshot()
            return
        }
        val target = transition.targetIndex ?: return
        val safeTarget = target.coerceIn(0, (exo.mediaItemCount - 1).coerceAtLeast(0))
        exo.seekTo(safeTarget, 0L)
        if (forcePlay) {
            exo.prepare()
            exo.play()
        }
        publish()
        saveSnapshot()
    }

    private fun rebuildQueueFromPlayer() {
        val exo = player ?: return
        val size = exo.mediaItemCount
        if (size <= 0) {
            queue = queue.copy(order = emptyList(), cursor = 0)
            return
        }
        val playerIndex = exo.currentMediaItemIndex.coerceIn(0, size - 1)
        queue = PlaybackQueue.create(
            size = size,
            startIndex = playerIndex,
            shuffle = queue.shuffle,
            repeatMode = queue.repeatMode,
            random = random,
        )
    }

    private fun syncCursorFromPlayer() {
        val exo = player ?: return
        if (queue.isEmpty || exo.mediaItemCount != queue.size) return
        val position = queue.order.indexOf(exo.currentMediaItemIndex)
        if (position >= 0 && position != queue.cursor) {
            queue = queue.copy(cursor = position)
        }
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
        val tracks = ArrayList<Track>(size)
        for (i in 0 until size) tracks += MediaItemMapper.fromMediaItem(exo.getMediaItemAt(i))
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
        val tracks = (0 until size).map { MediaItemMapper.fromMediaItem(exo.getMediaItemAt(it)) }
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
        val exo = player ?: return
        val snapshot = prefs.load()
        if (snapshot.tracks.isEmpty()) return
        restoring = true
        try {
            exo.setMediaItems(snapshot.tracks.map(MediaItemMapper::toMediaItem))
            val sanitized = PlaybackQueue.sanitize(
                size = snapshot.tracks.size,
                order = snapshot.order,
                cursor = snapshot.cursor,
                repeatMode = snapshot.repeatMode,
                shuffle = snapshot.shuffle,
            )
            val playerIndex = sanitized.currentIndex ?: 0
            // Seeking to (or past) the exact item duration spills into the next item, so keep a small margin.
            val trackDuration = snapshot.tracks.getOrNull(playerIndex)?.durationMs ?: 0L
            val restorePosition = if (trackDuration > 0L) {
                snapshot.positionMs.coerceIn(0L, (trackDuration - END_TOLERANCE_MS).coerceAtLeast(0L))
            } else {
                snapshot.positionMs.coerceAtLeast(0L)
            }
            queue = sanitized
            exo.seekTo(playerIndex, restorePosition)
            exo.prepare()
            syncCursorFromPlayer()
        } finally {
            restoring = false
        }
        publish()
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
