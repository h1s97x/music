package com.zenkit.music.ui

import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkit.music.R
import com.zenkit.music.domain.format.AudioPermissionRules
import com.zenkit.music.domain.library.TrackEntries

@Composable
fun MusicApp(viewModel: MusicViewModel) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val library by viewModel.library.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val storedTracks by viewModel.storedTracks.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val recentIds by viewModel.recentIds.collectAsStateWithLifecycle()
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    val positionMs by viewModel.positionMs.collectAsStateWithLifecycle()
    val lyrics by viewModel.lyrics.collectAsStateWithLifecycle()
    val customCoverAlbumIds by viewModel.customCoverAlbumIds.collectAsStateWithLifecycle()
    val coverNotice by viewModel.coverNotice.collectAsStateWithLifecycle()
    val savedQueues by viewModel.savedQueues.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { viewModel.onPermissionResult() }
    val lyricsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) viewModel.importLyrics(uri) }
    var pendingCoverAlbumId by rememberSaveable { mutableStateOf<Long?>(null) }
    val coverLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val albumId = pendingCoverAlbumId
        pendingCoverAlbumId = null
        if (uri != null && albumId != null) viewModel.setCustomCover(albumId, uri)
    }

    val context = LocalContext.current
    val lyricsNoticeText = when (lyrics.notice) {
        LyricsNotice.IMPORTED -> stringResource(R.string.lyrics_notice_imported)
        LyricsNotice.IMPORT_EMPTY -> stringResource(R.string.lyrics_notice_empty)
        LyricsNotice.IMPORT_FAILED -> stringResource(R.string.lyrics_notice_failed)
        LyricsNotice.REMOVED -> stringResource(R.string.lyrics_notice_removed)
        null -> null
    }
    LaunchedEffect(lyrics.notice) {
        if (lyricsNoticeText != null) {
            Toast.makeText(context, lyricsNoticeText, Toast.LENGTH_SHORT).show()
            viewModel.consumeLyricsNotice()
        }
    }
    val coverNoticeText = when (coverNotice) {
        CoverNotice.SAVED -> stringResource(R.string.cover_notice_saved)
        CoverNotice.FAILED -> stringResource(R.string.cover_notice_failed)
        CoverNotice.RESET -> stringResource(R.string.cover_notice_reset)
        null -> null
    }
    LaunchedEffect(coverNotice) {
        if (coverNoticeText != null) {
            Toast.makeText(context, coverNoticeText, Toast.LENGTH_SHORT).show()
            viewModel.consumeCoverNotice()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.syncPermission()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = ui.queueOpen || ui.playerOpen || ui.hasDetail || ui.searchActive) {
        when {
            ui.queueOpen -> viewModel.closeQueue()
            ui.playerOpen -> viewModel.closePlayer()
            ui.hasDetail -> viewModel.closeDetail()
            ui.searchActive -> viewModel.toggleSearch()
        }
    }

    // Keyed pages resolve their data from the key itself so exit transitions keep rendering their own content.
    val pageKey = when {
        ui.openAlbumId != null -> "album:${ui.openAlbumId}"
        ui.openArtistName != null -> "artist:${ui.openArtistName}"
        ui.openFolderPath != null -> "folder:${ui.openFolderPath}"
        ui.openPlaylistId != null -> "playlist:${ui.openPlaylistId}"
        else -> HOME_PAGE
    }
    val showPlayer = ui.playerOpen && playback.currentTrack != null
    val showMiniPlayer = playback.currentTrack != null && !showPlayer

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AnimatedContent(
            targetState = pageKey,
            transitionSpec = {
                val pushing = targetState != HOME_PAGE
                val enter = slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { if (pushing) it / 4 else -it / 8 } +
                    fadeIn(tween(240))
                val exit = slideOutHorizontally(tween(320, easing = FastOutSlowInEasing)) { if (pushing) -it / 8 else it / 4 } +
                    fadeOut(tween(200))
                enter togetherWith exit
            },
            modifier = Modifier.fillMaxSize(),
            label = "pages",
        ) { key ->
            when {
                key.startsWith("album:") -> {
                    val album = library.albums.firstOrNull { it.id == key.removePrefix("album:").toLongOrNull() }
                    if (album != null) {
                        AlbumDetail(
                            album = album,
                            playback = playback,
                            onBack = viewModel::closeDetail,
                            onPlayAll = { viewModel.playTracks(album.tracks, 0) },
                            onPlayTrack = { index -> viewModel.playTracks(album.tracks, index) },
                        )
                    }
                }
                key.startsWith("artist:") -> {
                    val artist = library.artists.firstOrNull { it.name == key.removePrefix("artist:") }
                    if (artist != null) {
                        ArtistDetail(
                            artist = artist,
                            playback = playback,
                            onBack = viewModel::closeDetail,
                            onPlayAll = { viewModel.playTracks(artist.tracks, 0) },
                            onPlayTrack = { index -> viewModel.playTracks(artist.tracks, index) },
                        )
                    }
                }
                key.startsWith("folder:") -> {
                    val folder = library.folders.firstOrNull { it.path == key.removePrefix("folder:") }
                    if (folder != null) {
                        FolderDetail(
                            folder = folder,
                            playback = playback,
                            onBack = viewModel::closeDetail,
                            onPlayAll = { viewModel.playTracks(folder.tracks, 0) },
                            onPlayTrack = { index -> viewModel.playTracks(folder.tracks, index) },
                        )
                    }
                }
                key.startsWith("playlist:") -> {
                    val playlist = playlists.firstOrNull { it.id == key.removePrefix("playlist:") }
                    if (playlist != null) {
                        PlaylistDetail(
                            playlist = playlist,
                            playlists = playlists,
                            entries = TrackEntries.resolve(playlist.trackIds, library.tracks, storedTracks),
                            tracks = library.tracks,
                            playback = playback,
                            onBack = viewModel::closeDetail,
                            onPlay = viewModel::playTracks,
                            onRemoveTrack = { trackId -> viewModel.removeTrackFromPlaylist(playlist.id, trackId) },
                            onAddTracks = { ids -> viewModel.addTracksToPlaylist(playlist.id, ids) },
                            onMoveTrack = { from, to -> viewModel.movePlaylistTrack(playlist.id, from, to) },
                            onRename = { name -> viewModel.renamePlaylist(playlist.id, name) },
                            onDelete = { viewModel.deletePlaylist(playlist.id) },
                        )
                    }
                }
                else -> LibraryHome(
                    ui = ui,
                    library = library,
                    playlists = playlists,
                    favoriteEntries = TrackEntries.resolve(favoriteIds, library.tracks, storedTracks),
                    recentEntries = TrackEntries.resolve(recentIds, library.tracks, storedTracks),
                    playback = playback,
                    onTab = viewModel::selectTab,
                    onQuery = viewModel::setQuery,
                    onToggleSearch = viewModel::toggleSearch,
                    onClearQuery = viewModel::clearQuery,
                    onRefresh = viewModel::refresh,
                    onShowSort = viewModel::showSortDialog,
                    onGrantPermission = {
                        permissionLauncher.launch(
                            AudioPermissionRules.requestPermissions(Build.VERSION.SDK_INT).toTypedArray(),
                        )
                    },
                    onOpenSettings = viewModel::openAppSettings,
                    onPlayTracks = viewModel::playTracks,
                    onOpenAlbum = viewModel::openAlbum,
                    onOpenArtist = viewModel::openArtist,
                    onOpenFolder = viewModel::openFolder,
                    onOpenPlaylist = viewModel::openPlaylist,
                    onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                )
            }
        }

        AnimatedVisibility(
            visible = showMiniPlayer,
            enter = slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it + 24 } + fadeIn(tween(220)),
            exit = slideOutVertically(tween(240)) { it + 24 } + fadeOut(tween(180)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            MiniPlayer(
                state = playback,
                positionMs = positionMs,
                onOpen = viewModel::openPlayer,
                onTogglePlay = viewModel::togglePlayPause,
                onNext = viewModel::next,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }

        AnimatedVisibility(
            visible = showPlayer,
            enter = slideInVertically(tween(380, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(220)),
            exit = slideOutVertically(tween(320, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(240)),
        ) {
            NowPlayingScreen(
                state = playback,
                positionMs = positionMs,
                lyrics = lyrics,
                customCoverAlbumIds = customCoverAlbumIds,
                onClose = viewModel::closePlayer,
                onTogglePlay = viewModel::togglePlayPause,
                onNext = viewModel::next,
                onPrevious = viewModel::previous,
                onSeek = viewModel::seekTo,
                onToggleShuffle = viewModel::toggleShuffle,
                onCycleRepeat = viewModel::cycleRepeat,
                onOpenQueue = viewModel::openQueue,
                onSetSleepTimer = viewModel::setSleepTimer,
                onSetEqualizer = viewModel::setEqualizer,
                onImportLyrics = { lyricsLauncher.launch(arrayOf("*/*")) },
                onClearLyrics = viewModel::clearLyrics,
                onRequestCoverPick = { albumId ->
                    pendingCoverAlbumId = albumId
                    coverLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onResetCover = viewModel::clearCustomCover,
                isFavorite = playback.currentTrack?.id in favoriteIds,
                onToggleFavorite = viewModel::toggleFavorite,
            )
        }

        if (ui.showSortDialog) {
            SortDialog(
                sortKey = ui.sortKey,
                ascending = ui.sortAscending,
                onSelectKey = { key ->
                    viewModel.setSortKey(key)
                    viewModel.hideSortDialog()
                },
                onSelectOrder = { ascending ->
                    if (ascending != ui.sortAscending) viewModel.toggleSortOrder()
                },
                onDismiss = viewModel::hideSortDialog,
            )
        }

        if (ui.queueOpen) {
            QueueSheet(
                state = playback,
                savedQueues = savedQueues,
                onDismiss = viewModel::closeQueue,
                onSelect = viewModel::playQueuePosition,
                onMove = viewModel::moveQueueItem,
                onRemove = viewModel::removeQueueItem,
                onSaveQueue = viewModel::saveCurrentQueue,
                onValidateQueueName = viewModel::queueNameError,
                onSwitchQueue = viewModel::switchToSavedQueue,
                onDeleteQueue = viewModel::deleteSavedQueue,
            )
        }
    }
}

private const val HOME_PAGE = "home"
