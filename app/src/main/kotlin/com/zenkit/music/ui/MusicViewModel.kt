package com.zenkit.music.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import com.zenkit.music.MusicApplication
import com.zenkit.music.data.MusicRepository
import com.zenkit.music.data.PlaylistPreferences
import com.zenkit.music.domain.format.AudioPermissionRules
import com.zenkit.music.domain.library.LibrarySnapshot
import com.zenkit.music.domain.library.TrackSortKey
import com.zenkit.music.domain.model.Track
import com.zenkit.music.domain.playback.EqualizerSettings
import com.zenkit.music.domain.playback.PlaybackUiState
import com.zenkit.music.domain.playback.RepeatMode
import com.zenkit.music.domain.playback.SleepTimerMode
import com.zenkit.music.domain.playlist.Playlist
import com.zenkit.music.domain.playlist.PlaylistOps
import com.zenkit.music.playback.MediaItemMapper
import com.zenkit.music.playback.PlaybackCommand
import com.zenkit.music.playback.PlaybackConnection
import com.zenkit.music.playback.PlaybackHub
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.UUID
import kotlin.coroutines.resume

enum class LibraryTab { SONGS, ALBUMS, ARTISTS, FOLDERS, PLAYLISTS }

data class LibraryUiState(
    val permissionGranted: Boolean = false,
    val loading: Boolean = false,
    val scannedOnce: Boolean = false,
    val tab: LibraryTab = LibraryTab.SONGS,
    val query: String = "",
    val searchActive: Boolean = false,
    val sortKey: TrackSortKey = TrackSortKey.TITLE,
    val sortAscending: Boolean = true,
    val showSortDialog: Boolean = false,
    val openAlbumId: Long? = null,
    val openArtistName: String? = null,
    val openFolderPath: String? = null,
    val openPlaylistId: String? = null,
    val playerOpen: Boolean = false,
    val queueOpen: Boolean = false,
) {
    val hasDetail: Boolean
        get() = openAlbumId != null || openArtistName != null || openFolderPath != null || openPlaylistId != null
}

class MusicViewModel(
    private val appContext: Context,
    private val repository: MusicRepository,
    private val hub: PlaybackHub,
    private val connection: PlaybackConnection,
    private val playlistPreferences: PlaylistPreferences,
) : ViewModel() {

    private val _ui = MutableStateFlow(LibraryUiState())
    val ui: StateFlow<LibraryUiState> = _ui.asStateFlow()
    val library: StateFlow<LibrarySnapshot> = repository.library
    val playback: StateFlow<PlaybackUiState> = hub.state

    private val _playlists = MutableStateFlow(playlistPreferences.load())
    val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    /** While set, the 250ms tick loop keeps the optimistic seek target instead of reading the controller. */
    private var seekGuardUntilMs = 0L

    init {
        val granted = hasAudioPermission()
        _ui.update { it.copy(permissionGranted = granted) }
        if (granted) refresh()
        viewModelScope.launch {
            while (isActive) {
                delay(POSITION_TICK_MS)
                if (SystemClock.elapsedRealtime() < seekGuardUntilMs) continue
                val controller = connection.controllerOrNull()
                val state = hub.state.value
                _positionMs.value = if (controller != null && state.isPlaying) {
                    controller.currentPosition.coerceAtLeast(0L)
                } else {
                    state.positionMs
                }
            }
        }
    }

    fun hasAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            appContext,
            AudioPermissionRules.audioPermission(Build.VERSION.SDK_INT),
        ) == PackageManager.PERMISSION_GRANTED

    /** Called on resume: only reacts when the audio permission was granted or revoked in system settings. */
    fun syncPermission() {
        if (hasAudioPermission() != _ui.value.permissionGranted) onPermissionResult()
    }

    fun onPermissionResult() {
        val granted = hasAudioPermission()
        _ui.update { it.copy(permissionGranted = granted) }
        if (granted) refresh() else repository.clear()
    }

    fun refresh() {
        if (!hasAudioPermission()) {
            _ui.update { it.copy(permissionGranted = false, loading = false) }
            repository.clear()
            return
        }
        viewModelScope.launch {
            _ui.update { it.copy(loading = true, permissionGranted = true) }
            runCatching { repository.refresh() }
            _ui.update { it.copy(loading = false, scannedOnce = true) }
        }
    }

    fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", appContext.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { appContext.startActivity(intent) }
    }

    // ---- Library UI state ----

    fun selectTab(tab: LibraryTab) = _ui.update { it.copy(tab = tab) }

    fun setQuery(query: String) = _ui.update { it.copy(query = query) }

    fun toggleSearch() = _ui.update {
        if (it.searchActive) it.copy(searchActive = false, query = "") else it.copy(searchActive = true)
    }

    fun clearQuery() = _ui.update { it.copy(query = "") }

    fun showSortDialog() = _ui.update { it.copy(showSortDialog = true) }
    fun hideSortDialog() = _ui.update { it.copy(showSortDialog = false) }
    fun setSortKey(key: TrackSortKey) = _ui.update { it.copy(sortKey = key) }
    fun toggleSortOrder() = _ui.update { it.copy(sortAscending = !it.sortAscending) }

    fun openAlbum(id: Long) = _ui.update {
        it.copy(openAlbumId = id, openArtistName = null, openFolderPath = null, openPlaylistId = null)
    }
    fun openArtist(name: String) = _ui.update {
        it.copy(openAlbumId = null, openArtistName = name, openFolderPath = null, openPlaylistId = null)
    }
    fun openFolder(path: String) = _ui.update {
        it.copy(openAlbumId = null, openArtistName = null, openFolderPath = path, openPlaylistId = null)
    }
    fun openPlaylist(id: String) = _ui.update {
        it.copy(openAlbumId = null, openArtistName = null, openFolderPath = null, openPlaylistId = id)
    }
    fun closeDetail() = _ui.update {
        it.copy(openAlbumId = null, openArtistName = null, openFolderPath = null, openPlaylistId = null)
    }

    // ---- Playlists ----

    fun createPlaylist(name: String, trackIds: List<Long> = emptyList()) {
        updatePlaylists { PlaylistOps.create(it, UUID.randomUUID().toString(), name, trackIds) }
    }

    fun renamePlaylist(id: String, name: String) {
        updatePlaylists { PlaylistOps.rename(it, id, name) }
    }

    fun deletePlaylist(id: String) {
        updatePlaylists { PlaylistOps.delete(it, id) }
        _ui.update { if (it.openPlaylistId == id) it.copy(openPlaylistId = null) else it }
    }

    fun addTracksToPlaylist(id: String, trackIds: List<Long>) {
        updatePlaylists { PlaylistOps.addTracks(it, id, trackIds) }
    }

    fun removeTrackFromPlaylist(id: String, trackId: Long) {
        updatePlaylists { PlaylistOps.removeTrack(it, id, trackId) }
    }

    private fun updatePlaylists(transform: (List<Playlist>) -> List<Playlist>) {
        val current = _playlists.value
        val next = transform(current)
        if (next != current) {
            _playlists.value = next
            playlistPreferences.save(next)
        }
    }

    fun openPlayer() = _ui.update { it.copy(playerOpen = true) }
    fun closePlayer() = _ui.update { it.copy(playerOpen = false) }
    fun openQueue() = _ui.update { it.copy(queueOpen = true) }
    fun closeQueue() = _ui.update { it.copy(queueOpen = false) }

    // ---- Playback commands ----

    fun playTracks(tracks: List<Track>, startIndex: Int) {
        if (tracks.isEmpty()) return
        val items = tracks.map(MediaItemMapper::toMediaItem)
        val index = startIndex.coerceIn(0, tracks.lastIndex)
        viewModelScope.launch {
            val controller = awaitController() ?: return@launch
            controller.setMediaItems(items, index, 0L)
            controller.prepare()
            controller.play()
        }
    }

    fun togglePlayPause() = withController { controller ->
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.playbackState == Player.STATE_IDLE) controller.prepare()
            controller.play()
        }
    }

    fun next() = withController { it.seekToNext() }

    fun previous() = withController { it.seekToPrevious() }

    fun seekTo(positionMs: Long) {
        val target = positionMs.coerceAtLeast(0L)
        // Optimistic update so the thumb and clock never snap back while the seek is in flight;
        // the tick loop skips a few beats so a stale controller position cannot overwrite it either.
        _positionMs.value = target
        seekGuardUntilMs = SystemClock.elapsedRealtime() + SEEK_SETTLE_MS
        withController { it.seekTo(target) }
    }

    fun toggleShuffle() = withController { controller ->
        controller.shuffleModeEnabled = !hub.state.value.shuffle
    }

    fun cycleRepeat() = withController { controller ->
        val nextMode = when (hub.state.value.repeatMode) {
            RepeatMode.OFF -> Player.REPEAT_MODE_ALL
            RepeatMode.ALL -> Player.REPEAT_MODE_ONE
            RepeatMode.ONE -> Player.REPEAT_MODE_OFF
        }
        controller.repeatMode = nextMode
    }

    fun playQueuePosition(orderPosition: Int) {
        val state = hub.state.value
        val target = state.order.getOrNull(orderPosition) ?: return
        withController { controller ->
            controller.seekTo(target, 0L)
            controller.play()
        }
        closeQueue()
    }

    fun setSleepTimer(mode: SleepTimerMode) {
        hub.dispatch(PlaybackCommand.SetSleepTimer(mode))
    }

    fun setEqualizer(settings: EqualizerSettings) {
        hub.dispatch(PlaybackCommand.SetEqualizer(settings))
    }

    private fun withController(block: (MediaController) -> Unit) {
        viewModelScope.launch {
            val controller = connection.controllerOrNull() ?: awaitController()
            if (controller != null) block(controller)
        }
    }

    private suspend fun awaitController(): MediaController? {
        connection.controllerOrNull()?.let { return it }
        return suspendCancellableCoroutine { continuation ->
            connection.addReadyListener {
                if (continuation.isActive) continuation.resume(connection.controllerOrNull())
            }
        }
    }

    companion object {
        private const val POSITION_TICK_MS = 250L
        private const val SEEK_SETTLE_MS = 600L

        fun factory(app: MusicApplication): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                MusicViewModel(
                    appContext = app.applicationContext,
                    repository = app.container.repository,
                    hub = app.container.hub,
                    connection = app.container.playbackConnection,
                    playlistPreferences = app.container.playlistPreferences,
                )
            }
        }
    }
}
