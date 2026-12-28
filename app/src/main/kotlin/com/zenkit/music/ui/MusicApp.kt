package com.zenkit.music.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkit.music.domain.format.AudioPermissionRules

@Composable
fun MusicApp(viewModel: MusicViewModel) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val library by viewModel.library.collectAsStateWithLifecycle()
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    val positionMs by viewModel.positionMs.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { viewModel.onPermissionResult() }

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

    val album = ui.openAlbumId?.let { id -> library.albums.firstOrNull { it.id == id } }
    val artist = ui.openArtistName?.let { name -> library.artists.firstOrNull { it.name == name } }
    val folder = ui.openFolderPath?.let { path -> library.folders.firstOrNull { it.path == path } }
    val showPlayer = ui.playerOpen && playback.currentTrack != null

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        when {
            album != null -> AlbumDetail(
                album = album,
                playback = playback,
                onBack = viewModel::closeDetail,
                onPlayAll = { viewModel.playTracks(album.tracks, 0) },
                onPlayTrack = { index -> viewModel.playTracks(album.tracks, index) },
            )
            artist != null -> ArtistDetail(
                artist = artist,
                playback = playback,
                onBack = viewModel::closeDetail,
                onPlayAll = { viewModel.playTracks(artist.tracks, 0) },
                onPlayTrack = { index -> viewModel.playTracks(artist.tracks, index) },
            )
            folder != null -> FolderDetail(
                folder = folder,
                playback = playback,
                onBack = viewModel::closeDetail,
                onPlayAll = { viewModel.playTracks(folder.tracks, 0) },
                onPlayTrack = { index -> viewModel.playTracks(folder.tracks, index) },
            )
            else -> LibraryHome(
                ui = ui,
                library = library,
                playback = playback,
                onTab = viewModel::selectTab,
                onQuery = viewModel::setQuery,
                onToggleSearch = viewModel::toggleSearch,
                onClearQuery = viewModel::clearQuery,
                onRefresh = viewModel::refresh,
                onShowSort = viewModel::showSortDialog,
                onGrantPermission = {
                    permissionLauncher.launch(
                        AudioPermissionRules.requestPermissions(android.os.Build.VERSION.SDK_INT).toTypedArray(),
                    )
                },
                onOpenSettings = viewModel::openAppSettings,
                onPlayTracks = viewModel::playTracks,
                onOpenAlbum = viewModel::openAlbum,
                onOpenArtist = viewModel::openArtist,
                onOpenFolder = viewModel::openFolder,
            )
        }

        if (playback.currentTrack != null && !showPlayer) {
            MiniPlayer(
                state = playback,
                positionMs = positionMs,
                onOpen = viewModel::openPlayer,
                onTogglePlay = viewModel::togglePlayPause,
                onNext = viewModel::next,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }

        if (showPlayer) {
            NowPlayingScreen(
                state = playback,
                positionMs = positionMs,
                onClose = viewModel::closePlayer,
                onTogglePlay = viewModel::togglePlayPause,
                onNext = viewModel::next,
                onPrevious = viewModel::previous,
                onSeek = viewModel::seekTo,
                onToggleShuffle = viewModel::toggleShuffle,
                onCycleRepeat = viewModel::cycleRepeat,
                onOpenQueue = viewModel::openQueue,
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
                onDismiss = viewModel::closeQueue,
                onSelect = viewModel::playQueuePosition,
            )
        }
    }
}
