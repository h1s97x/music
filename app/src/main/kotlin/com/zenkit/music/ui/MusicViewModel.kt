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
import com.zenkit.music.data.CoverStore
import com.zenkit.music.data.FavoritesRepository
import com.zenkit.music.data.LibraryPreferences
import com.zenkit.music.data.LyricsFileStore
import com.zenkit.music.data.LyricsStore
import com.zenkit.music.data.MusicRepository
import com.zenkit.music.data.PlaylistRepository
import com.zenkit.music.data.QueueLibraryStore
import com.zenkit.music.data.RecentPlaysRepository
import com.zenkit.music.data.TrackRecordStore
import com.zenkit.music.domain.format.AudioPermissionRules
import com.zenkit.music.domain.library.LibrarySnapshot
import com.zenkit.music.domain.library.SortPreference
import com.zenkit.music.domain.library.StoredTrack
import com.zenkit.music.domain.library.TrackSortKey
import com.zenkit.music.domain.lyrics.Id3Lyrics
import com.zenkit.music.domain.lyrics.LrcParser
import com.zenkit.music.domain.lyrics.Lyrics
import com.zenkit.music.domain.lyrics.LyricsFiles
import com.zenkit.music.domain.lyrics.LyricsText
import com.zenkit.music.domain.model.Track
import com.zenkit.music.domain.playback.EqualizerSettings
import com.zenkit.music.domain.playback.PlaybackUiState
import com.zenkit.music.domain.playback.QueueLibrary
import com.zenkit.music.domain.playback.QueueNameError
import com.zenkit.music.domain.playback.RepeatMode
import com.zenkit.music.domain.playback.SavedQueue
import com.zenkit.music.domain.playback.SleepTimerMode
import com.zenkit.music.domain.playlist.Playlist
import com.zenkit.music.playback.PlaybackCommand
import com.zenkit.music.playback.PlaybackConnection
import com.zenkit.music.playback.PlaybackHub
import com.zenkit.music.ui.components.AlbumArtCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.UUID
import kotlin.coroutines.resume

enum class LibraryTab { SONGS, ALBUMS, ARTISTS, FOLDERS, PLAYLISTS, FAVORITES, RECENT }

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

enum class LyricsNotice { IMPORTED, IMPORT_EMPTY, IMPORT_FAILED, REMOVED }

enum class CoverNotice { SAVED, FAILED, RESET }

data class LyricsUiState(
    val trackId: Long? = null,
    val lyrics: Lyrics? = null,
    val loading: Boolean = false,
    val imported: Boolean = false,
    val notice: LyricsNotice? = null,
)

/** Result of resolving lyrics for one track: imported file first, then sidecar, then embedded tag. */
private data class LoadedLyrics(val lyrics: Lyrics?, val imported: Boolean)

class MusicViewModel(
    private val appContext: Context,
    private val repository: MusicRepository,
    private val hub: PlaybackHub,
    private val connection: PlaybackConnection,
    private val playlistRepository: PlaylistRepository,
    private val trackRecords: TrackRecordStore,
    private val favoritesRepository: FavoritesRepository,
    private val recentPlaysRepository: RecentPlaysRepository,
    private val lyricsStore: LyricsStore,
    private val lyricsFileStore: LyricsFileStore,
    private val coverStore: CoverStore,
    private val libraryPreferences: LibraryPreferences,
    private val queueLibraryStore: QueueLibraryStore,
) : ViewModel() {

    private val _ui = MutableStateFlow(
        libraryPreferences.load().let { LibraryUiState(sortKey = it.key, sortAscending = it.ascending) },
    )
    val ui: StateFlow<LibraryUiState> = _ui.asStateFlow()
    val library: StateFlow<LibrarySnapshot> = repository.library
    val playback: StateFlow<PlaybackUiState> = hub.state

    private val _savedQueues = MutableStateFlow(queueLibraryStore.load())
    val savedQueues: StateFlow<List<SavedQueue>> = _savedQueues.asStateFlow()

    val playlists: StateFlow<List<Playlist>> = playlistRepository.playlists
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Metadata snapshots so collections can still show a record for a file that disappeared. */
    val storedTracks: StateFlow<List<StoredTrack>> = trackRecords.records
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val favoriteIds: StateFlow<List<Long>> = favoritesRepository.favoriteIds
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Most recently played first; the ids stay valid even after the file is gone. */
    val recentIds: StateFlow<List<Long>> = recentPlaysRepository.recentIds
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _lyrics = MutableStateFlow(LyricsUiState())
    val lyrics: StateFlow<LyricsUiState> = _lyrics.asStateFlow()
    private var lyricsTrackId: Long? = null
    private var lyricsLoadJob: Job? = null

    private val _customCoverAlbumIds = MutableStateFlow(coverStore.customAlbumIds())
    val customCoverAlbumIds: StateFlow<Set<Long>> = _customCoverAlbumIds.asStateFlow()
    private val _coverNotice = MutableStateFlow<CoverNotice?>(null)
    val coverNotice: StateFlow<CoverNotice?> = _coverNotice.asStateFlow()

    /** While set, the 250ms tick loop keeps the optimistic seek target instead of reading the controller. */
    private var seekGuardUntilMs = 0L

    init {
        val granted = hasAudioPermission()
        _ui.update { it.copy(permissionGranted = granted) }
        if (granted) refresh()
        viewModelScope.launch { playlistRepository.migrateLegacy() }
        viewModelScope.launch {
            withContext(Dispatchers.IO) { lyricsStore.migrateTo(lyricsFileStore) }
        }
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
        viewModelScope.launch {
            hub.state
                .map { it.currentTrack?.let { track -> track.id to track.path } }
                .distinctUntilChanged()
                .collect { current ->
                    val trackId = current?.first
                    if (trackId != lyricsTrackId) {
                        lyricsTrackId = trackId
                        loadLyrics(trackId, current?.second)
                    }
                }
        }
        viewModelScope.launch {
            // Records a play when a track actually starts sounding, not when it is merely queued.
            hub.state
                .map { state -> if (state.isPlaying) state.currentTrack?.id else null }
                .distinctUntilChanged()
                .collect { playedId ->
                    if (playedId == null) return@collect
                    val track = hub.state.value.currentTrack ?: return@collect
                    recentPlaysRepository.record(track)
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
            // Keeps the snapshots behind playlists, favorites and recent plays in step with the scan.
            runCatching { trackRecords.sync(repository.library.value.tracks) }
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
    fun setSortKey(key: TrackSortKey) = updateSort { it.copy(sortKey = key) }
    fun toggleSortOrder() = updateSort { it.copy(sortAscending = !it.sortAscending) }

    /** Applies and persists the sort choice only when it actually changed. */
    private fun updateSort(transform: (LibraryUiState) -> LibraryUiState) {
        val current = _ui.value
        val next = transform(current)
        if (next == current) return
        _ui.value = next
        libraryPreferences.save(SortPreference(key = next.sortKey, ascending = next.sortAscending))
    }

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
        viewModelScope.launch { playlistRepository.create(name, trackIds) }
    }

    fun renamePlaylist(id: String, name: String) {
        viewModelScope.launch { playlistRepository.rename(id, name) }
    }

    fun deletePlaylist(id: String) {
        viewModelScope.launch { playlistRepository.delete(id) }
        _ui.update { if (it.openPlaylistId == id) it.copy(openPlaylistId = null) else it }
    }

    fun addTracksToPlaylist(id: String, trackIds: List<Long>) {
        viewModelScope.launch {
            // Snapshot first so the entry keeps its metadata even if the file disappears later.
            trackRecords.remember(library.value.tracks.filter { it.id in trackIds })
            playlistRepository.addTracks(id, trackIds)
        }
    }

    fun removeTrackFromPlaylist(id: String, trackId: Long) {
        viewModelScope.launch { playlistRepository.removeTrack(id, trackId) }
    }

    fun movePlaylistTrack(id: String, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch { playlistRepository.moveTrack(id, fromIndex, toIndex) }
    }

    // ---- Favorites ----

    fun toggleFavorite() {
        val track = playback.value.currentTrack ?: return
        viewModelScope.launch { favoritesRepository.toggle(track) }
    }

    // ---- Lyrics ----

    fun importLyrics(uri: Uri) {
        val trackId = _lyrics.value.trackId ?: return
        viewModelScope.launch {
            val raw = withContext(Dispatchers.IO) { readUriText(uri) }
            if (raw == null) {
                _lyrics.update { if (it.trackId == trackId) it.copy(notice = LyricsNotice.IMPORT_FAILED) else it }
                return@launch
            }
            val limited = LyricsFiles.limit(raw)
            val parsed = LrcParser.parse(limited)
            if (parsed == null) {
                _lyrics.update { if (it.trackId == trackId) it.copy(notice = LyricsNotice.IMPORT_EMPTY) else it }
                return@launch
            }
            if (_lyrics.value.trackId != trackId) return@launch
            val saved = withContext(Dispatchers.IO) { lyricsFileStore.save(trackId, limited) }
            if (!saved) {
                _lyrics.update { if (it.trackId == trackId) it.copy(notice = LyricsNotice.IMPORT_FAILED) else it }
                return@launch
            }
            _lyrics.value = LyricsUiState(
                trackId = trackId,
                lyrics = parsed,
                loading = false,
                imported = true,
                notice = LyricsNotice.IMPORTED,
            )
        }
    }

    fun clearLyrics() {
        val trackId = _lyrics.value.trackId ?: return
        val path = hub.state.value.currentTrack?.takeIf { it.id == trackId }?.path
        viewModelScope.launch {
            withContext(Dispatchers.IO) { lyricsFileStore.remove(trackId) }
            // Reload so a sidecar or embedded lyric for the same track shows again instead of an empty panel.
            loadLyrics(trackId, path)
            _lyrics.update { if (it.trackId == trackId) it.copy(notice = LyricsNotice.REMOVED) else it }
        }
    }

    fun consumeLyricsNotice() {
        _lyrics.update { if (it.notice != null) it.copy(notice = null) else it }
    }

    // ---- Custom covers ----

    fun setCustomCover(albumId: Long, uri: Uri) {
        viewModelScope.launch {
            val ids = withContext(Dispatchers.IO) {
                if (coverStore.saveFromUri(albumId, uri)) coverStore.customAlbumIds() else null
            }
            if (ids != null) {
                AlbumArtCache.invalidate(albumId)
                _customCoverAlbumIds.value = ids
            }
            _coverNotice.value = if (ids != null) CoverNotice.SAVED else CoverNotice.FAILED
        }
    }

    fun clearCustomCover(albumId: Long) {
        viewModelScope.launch {
            val (removed, ids) = withContext(Dispatchers.IO) {
                val deleted = coverStore.remove(albumId)
                deleted to coverStore.customAlbumIds()
            }
            AlbumArtCache.invalidate(albumId)
            _customCoverAlbumIds.value = ids
            if (removed) _coverNotice.value = CoverNotice.RESET
        }
    }

    fun consumeCoverNotice() {
        _coverNotice.value = null
    }

    private fun loadLyrics(trackId: Long?, path: String?) {
        lyricsLoadJob?.cancel()
        lyricsLoadJob = null
        if (trackId == null) {
            _lyrics.value = LyricsUiState()
            return
        }
        _lyrics.value = LyricsUiState(trackId = trackId, loading = true)
        lyricsLoadJob = viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { readLyrics(trackId, path) }
            // An import that landed while this read was in flight already replaced the state.
            _lyrics.update { state ->
                if (state.trackId != trackId || !state.loading) {
                    state
                } else {
                    state.copy(lyrics = loaded.lyrics, loading = false, imported = loaded.imported)
                }
            }
        }
    }

    /** Imported file wins, then a sidecar `.lrc` next to the audio, then the embedded ID3v2 frame. */
    private fun readLyrics(trackId: Long, path: String?): LoadedLyrics {
        lyricsFileStore.load(trackId)?.let { raw ->
            LrcParser.parse(LyricsFiles.limit(raw))?.let { return LoadedLyrics(it, imported = true) }
        }
        readSidecar(path)?.let { return LoadedLyrics(it, imported = false) }
        return LoadedLyrics(readEmbedded(path), imported = false)
    }

    private fun readSidecar(path: String?): Lyrics? {
        val sidecar = LyricsFiles.sidecarPath(path) ?: return null
        val file = File(sidecar)
        if (!file.isFile || file.length() > LyricsFiles.MAX_CHARS * 4L) return null
        return runCatching {
            LrcParser.parse(LyricsFiles.limit(LyricsText.decode(file.readBytes())))
        }.getOrNull()
    }

    private fun readEmbedded(path: String?): Lyrics? {
        val text = Id3Lyrics.readUslt(readAudioHead(path) ?: return null) ?: return null
        return LrcParser.parse(LyricsFiles.limit(text))
    }

    /** Reads only the leading bytes of the audio file, which is where the ID3v2 tag lives. */
    private fun readAudioHead(path: String?): ByteArray? {
        val source = path?.trim().orEmpty()
        if (source.isEmpty()) return null
        return runCatching {
            val stream = if (source.startsWith("content://", ignoreCase = true)) {
                appContext.contentResolver.openInputStream(Uri.parse(source))
            } else {
                File(source).takeIf { it.isFile }?.inputStream()
            } ?: return@runCatching null
            stream.use { readAtMost(it, Id3Lyrics.MAX_TAG_BYTES + Id3Lyrics.HEADER_SIZE) }
        }.getOrNull()
    }

    private fun readUriText(uri: Uri): String? = runCatching {
        appContext.contentResolver.openInputStream(uri)?.use { stream ->
            LyricsText.decode(readAtMost(stream, LyricsFiles.MAX_CHARS * 4))
        }
    }.getOrNull()

    private fun readAtMost(input: InputStream, limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (total < limit) {
            val count = input.read(buffer, 0, minOf(buffer.size, limit - total))
            if (count < 0) break
            out.write(buffer, 0, count)
            total += count
        }
        return out.toByteArray()
    }

    fun openPlayer() = _ui.update { it.copy(playerOpen = true) }
    fun closePlayer() = _ui.update { it.copy(playerOpen = false) }
    fun openQueue() = _ui.update { it.copy(queueOpen = true) }
    fun closeQueue() = _ui.update { it.copy(queueOpen = false) }

    // ---- Playback commands ----

    fun playTracks(tracks: List<Track>, startIndex: Int) {
        if (tracks.isEmpty()) return
        val index = startIndex.coerceIn(0, tracks.lastIndex)
        viewModelScope.launch {
            // Ensure the service is bound (and its command handler registered) before dispatching.
            awaitController() ?: return@launch
            hub.dispatch(PlaybackCommand.PlayTracks(tracks, index))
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
        if (orderPosition !in state.order.indices) return
        // The physical playlist is in play order, so the order position is the player index.
        withController { controller ->
            controller.seekTo(orderPosition, 0L)
            controller.play()
        }
        closeQueue()
    }

    fun setSleepTimer(mode: SleepTimerMode) {
        hub.dispatch(PlaybackCommand.SetSleepTimer(mode))
    }

    fun moveQueueItem(fromOrderPosition: Int, toOrderPosition: Int) {
        hub.dispatch(PlaybackCommand.MoveQueueItem(fromOrderPosition, toOrderPosition))
    }

    fun removeQueueItem(orderPosition: Int) {
        hub.dispatch(PlaybackCommand.RemoveQueueItem(orderPosition))
    }

    fun setEqualizer(settings: EqualizerSettings) {
        hub.dispatch(PlaybackCommand.SetEqualizer(settings))
    }

    // ---- Saved queues ----

    fun queueNameError(raw: String): QueueNameError? = QueueLibrary.nameError(raw, _savedQueues.value)

    fun saveCurrentQueue(name: String) {
        val state = hub.state.value
        if (state.isEmpty) return
        if (QueueLibrary.nameError(name, _savedQueues.value) != null) return
        val position = connection.controllerOrNull()?.currentPosition?.coerceAtLeast(0L) ?: state.positionMs
        val snapshot = QueueLibrary.snapshotOf(state, position)
        val updated = QueueLibrary.add(
            queues = _savedQueues.value,
            id = UUID.randomUUID().toString(),
            name = name,
            snapshot = snapshot,
            savedAtMs = System.currentTimeMillis(),
        )
        _savedQueues.value = updated
        queueLibraryStore.save(updated)
    }

    fun switchToSavedQueue(id: String) {
        val saved = QueueLibrary.find(_savedQueues.value, id) ?: return
        hub.dispatch(PlaybackCommand.SwitchQueue(saved.snapshot))
    }

    fun deleteSavedQueue(id: String) {
        val updated = QueueLibrary.remove(_savedQueues.value, id)
        _savedQueues.value = updated
        queueLibraryStore.save(updated)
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
            connection.addReadyListener { controller ->
                // Resumes with null when binding failed so the coroutine finishes instead of leaking.
                if (continuation.isActive) continuation.resume(controller)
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
                    playlistRepository = app.container.playlistRepository,
                    trackRecords = app.container.trackRecords,
                    favoritesRepository = app.container.favoritesRepository,
                    recentPlaysRepository = app.container.recentPlaysRepository,
                    lyricsStore = app.container.lyricsStore,
                    lyricsFileStore = app.container.lyricsFileStore,
                    coverStore = app.container.coverStore,
                    libraryPreferences = app.container.libraryPreferences,
                    queueLibraryStore = app.container.queueLibraryStore,
                )
            }
        }
    }
}
