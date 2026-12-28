package com.zenkit.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.music.R
import com.zenkit.music.domain.format.TimeFormat
import com.zenkit.music.domain.format.TrackText
import com.zenkit.music.domain.library.Album
import com.zenkit.music.domain.library.Artist
import com.zenkit.music.domain.library.Folder
import com.zenkit.music.domain.library.LibrarySearch
import com.zenkit.music.domain.library.LibrarySnapshot
import com.zenkit.music.domain.library.TrackSortKey
import com.zenkit.music.domain.library.TrackSorter
import com.zenkit.music.domain.model.Track
import com.zenkit.music.domain.playback.PlaybackUiState
import com.zenkit.music.ui.components.AlbumArt
import com.zenkit.music.ui.components.MusicGlyph
import com.zenkit.music.ui.components.MusicIcon
import com.zenkit.music.ui.theme.MusicCardShape
import com.zenkit.music.ui.theme.MusicLargeShape
import com.zenkit.music.ui.theme.MusicPillShape
import com.zenkit.music.ui.theme.MusicSmallShape

private val ListBottomPadding = 124.dp

@Composable
fun RoundIconButton(
    glyph: MusicGlyph,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    background: Color = MaterialTheme.colorScheme.surface,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .clickable(onClickLabel = contentDescription, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        MusicIcon(glyph, Modifier.size(iconSize), tint)
    }
}

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glyph: MusicGlyph? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .clip(MusicPillShape)
            .background(scheme.primary)
            .clickable(onClick = onClick)
            .padding(horizontal = 28.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null) {
            MusicIcon(glyph, Modifier.size(16.dp), tint = scheme.onPrimary)
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = scheme.onPrimary,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun LibraryHome(
    ui: LibraryUiState,
    library: LibrarySnapshot,
    playback: PlaybackUiState,
    onTab: (LibraryTab) -> Unit,
    onQuery: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onClearQuery: () -> Unit,
    onRefresh: () -> Unit,
    onShowSort: () -> Unit,
    onGrantPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenFolder: (String) -> Unit,
) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        HomeHeader(
            count = library.tracks.size,
            onToggleSearch = onToggleSearch,
            onRefresh = onRefresh,
        )
        if (ui.searchActive) {
            SearchField(query = ui.query, onQuery = onQuery, onClear = onClearQuery)
            Spacer(Modifier.height(10.dp))
        }
        TabBar(selected = ui.tab, onSelect = onTab)
        Spacer(Modifier.height(8.dp))
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                !ui.permissionGranted -> PermissionCard(onGrant = onGrantPermission, onSettings = onOpenSettings)
                ui.loading && library.isEmpty -> LoadingCard()
                library.isEmpty -> EmptyCard(onRescan = onRefresh)
                ui.tab == LibraryTab.SONGS -> SongsTab(
                    tracks = library.tracks,
                    query = ui.query,
                    sortKey = ui.sortKey,
                    ascending = ui.sortAscending,
                    playback = playback,
                    onShowSort = onShowSort,
                    onPlayTracks = onPlayTracks,
                )
                ui.tab == LibraryTab.ALBUMS -> AlbumsTab(
                    albums = library.albums,
                    query = ui.query,
                    onOpenAlbum = onOpenAlbum,
                )
                ui.tab == LibraryTab.ARTISTS -> ArtistsTab(
                    artists = library.artists,
                    query = ui.query,
                    onOpenArtist = onOpenArtist,
                )
                else -> FoldersTab(
                    folders = library.folders,
                    query = ui.query,
                    onOpenFolder = onOpenFolder,
                )
            }
        }
    }
}

@Composable
private fun HomeHeader(count: Int, onToggleSearch: () -> Unit, onRefresh: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.header_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = scheme.onBackground,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.header_summary, count),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
        RoundIconButton(
            glyph = MusicGlyph.Search,
            contentDescription = stringResource(R.string.action_search),
            onClick = onToggleSearch,
            background = scheme.surface,
        )
        Spacer(Modifier.width(8.dp))
        RoundIconButton(
            glyph = MusicGlyph.Refresh,
            contentDescription = stringResource(R.string.action_refresh),
            onClick = onRefresh,
            background = scheme.surface,
        )
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, onClear: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(MusicPillShape)
            .background(scheme.surface)
            .padding(horizontal = 16.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MusicIcon(MusicGlyph.Search, Modifier.size(18.dp), tint = scheme.onSurfaceVariant)
        Spacer(Modifier.width(8.dp))
        BasicTextField(
            value = query,
            onValueChange = onQuery,
            singleLine = true,
            textStyle = TextStyle(color = scheme.onSurface, fontSize = 15.sp),
            cursorBrush = SolidColor(scheme.primary),
            modifier = Modifier.weight(1f).padding(vertical = 11.dp),
            decorationBox = { inner ->
                Box {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    inner()
                }
            },
        )
        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable(onClickLabel = stringResource(R.string.search_clear), onClick = onClear),
                contentAlignment = Alignment.Center,
            ) {
                MusicIcon(MusicGlyph.Close, Modifier.size(14.dp), tint = scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun TabBar(selected: LibraryTab, onSelect: (LibraryTab) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(MusicPillShape)
            .background(scheme.surfaceVariant)
            .padding(4.dp),
    ) {
        LibraryTab.entries.forEach { tab ->
            val active = tab == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(MusicPillShape)
                    .background(if (active) scheme.primary else Color.Transparent)
                    .clickable { onSelect(tab) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(tabLabelRes(tab)),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (active) scheme.onPrimary else scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun tabLabelRes(tab: LibraryTab): Int = when (tab) {
    LibraryTab.SONGS -> R.string.tab_songs
    LibraryTab.ALBUMS -> R.string.tab_albums
    LibraryTab.ARTISTS -> R.string.tab_artists
    LibraryTab.FOLDERS -> R.string.tab_folders
}

private fun sortLabelRes(key: TrackSortKey): Int = when (key) {
    TrackSortKey.TITLE -> R.string.sort_by_title
    TrackSortKey.ARTIST -> R.string.sort_by_artist
    TrackSortKey.ALBUM -> R.string.sort_by_album
    TrackSortKey.DURATION -> R.string.sort_by_duration
    TrackSortKey.DATE_ADDED -> R.string.sort_by_date
    TrackSortKey.FOLDER -> R.string.sort_by_folder
}

@Composable
private fun PermissionCard(onGrant: () -> Unit, onSettings: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MusicCardShape)
                .background(scheme.surface)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(64.dp).clip(CircleShape).background(scheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                MusicIcon(MusicGlyph.Folder, Modifier.size(30.dp), tint = scheme.primary)
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.perm_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                color = scheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.perm_desc),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            PillButton(text = stringResource(R.string.perm_grant), onClick = onGrant)
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onSettings) {
                Text(stringResource(R.string.perm_settings), color = scheme.primary)
            }
        }
    }
}

@Composable
private fun EmptyCard(onRescan: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MusicCardShape)
                .background(scheme.surface)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(64.dp).clip(CircleShape).background(scheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                MusicIcon(MusicGlyph.MusicNote, Modifier.size(30.dp), tint = scheme.primary)
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.empty_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                color = scheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.empty_desc),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            PillButton(text = stringResource(R.string.empty_rescan), onClick = onRescan, glyph = MusicGlyph.Refresh)
        }
    }
}

@Composable
private fun LoadingCard() {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(28.dp),
            color = MaterialTheme.colorScheme.primary,
            strokeWidth = 3.dp,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.loading_scanning),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NoResult() {
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            MusicIcon(MusicGlyph.Search, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.no_search_result),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SongsTab(
    tracks: List<Track>,
    query: String,
    sortKey: TrackSortKey,
    ascending: Boolean,
    playback: PlaybackUiState,
    onShowSort: () -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
) {
    val filtered = remember(tracks, query, sortKey, ascending) {
        TrackSorter.sort(LibrarySearch.filterTracks(tracks, query), sortKey, ascending)
    }
    if (filtered.isEmpty() && query.isNotBlank()) {
        NoResult()
        return
    }
    val currentId = playback.currentTrack?.id
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = ListBottomPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "songs-header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.songs_count, filtered.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                SortChip(label = stringResource(sortLabelRes(sortKey)), onClick = onShowSort)
            }
        }
        itemsIndexed(filtered, key = { _, track -> track.id }) { index, track ->
            TrackRow(
                track = track,
                isCurrent = track.id == currentId,
                isPlaying = playback.isPlaying && track.id == currentId,
                onClick = { onPlayTracks(filtered, index) },
            )
        }
    }
}

@Composable
private fun SortChip(label: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .clip(MusicPillShape)
            .background(scheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MusicIcon(MusicGlyph.Sort, Modifier.size(14.dp), tint = scheme.primary)
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = scheme.onSurface)
    }
}

@Composable
fun TrackRow(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (isCurrent) scheme.primaryContainer else scheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArt(albumId = track.albumId, size = 44.dp, corner = 10.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isCurrent) scheme.primary else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = TrackText.subtitle(track),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        if (isCurrent) {
            MusicIcon(
                glyph = if (isPlaying) MusicGlyph.Pause else MusicGlyph.Play,
                modifier = Modifier.size(18.dp),
                tint = scheme.primary,
            )
        } else {
            Text(
                text = TimeFormat.duration(track.durationMs),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AlbumsTab(albums: List<Album>, query: String, onOpenAlbum: (Long) -> Unit) {
    val filtered = remember(albums, query) { LibrarySearch.filterAlbums(albums, query) }
    if (filtered.isEmpty() && query.isNotBlank()) {
        NoResult()
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = ListBottomPadding),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(filtered, key = { it.id }) { album ->
            AlbumCard(album = album, onClick = { onOpenAlbum(album.id) })
        }
    }
}

@Composable
private fun AlbumCard(album: Album, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(scheme.surface)
            .clickable(onClick = onClick)
            .padding(10.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            AlbumArt(albumId = album.albumId, size = maxWidth, corner = 16.dp)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = album.name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "${album.artist} · ${album.trackCount} 首",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ArtistsTab(artists: List<Artist>, query: String, onOpenArtist: (String) -> Unit) {
    val filtered = remember(artists, query) { LibrarySearch.filterArtists(artists, query) }
    if (filtered.isEmpty() && query.isNotBlank()) {
        NoResult()
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = ListBottomPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(filtered, key = { it.name }) { artist ->
            val scheme = MaterialTheme.colorScheme
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(scheme.surface)
                    .clickable { onOpenArtist(artist.name) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(48.dp).clip(CircleShape).background(scheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = artist.name.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onPrimaryContainer,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = artist.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = TrackText.artistSummary(artist),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun FoldersTab(folders: List<Folder>, query: String, onOpenFolder: (String) -> Unit) {
    val filtered = remember(folders, query) { LibrarySearch.filterFolders(folders, query) }
    if (filtered.isEmpty() && query.isNotBlank()) {
        NoResult()
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = ListBottomPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(filtered, key = { it.path }) { folder ->
            val scheme = MaterialTheme.colorScheme
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(scheme.surface)
                    .clickable { onOpenFolder(folder.path) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(scheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    MusicIcon(MusicGlyph.Folder, Modifier.size(22.dp), tint = scheme.primary)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = folder.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${folder.path.ifBlank { folder.name }} · ${folder.trackCount} 首",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundIconButton(
            glyph = MusicGlyph.Back,
            contentDescription = stringResource(R.string.action_back),
            onClick = onBack,
            background = MaterialTheme.colorScheme.surface,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
fun AlbumDetail(
    album: Album,
    playback: PlaybackUiState,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onPlayTrack: (Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        DetailTopBar(title = stringResource(R.string.detail_album), onBack = onBack)
        val currentId = playback.currentTrack?.id
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = ListBottomPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "album-header") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AlbumArt(albumId = album.albumId, size = 200.dp, corner = 24.dp)
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = album.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onBackground,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = album.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = TrackText.albumSummary(album),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    PillButton(text = stringResource(R.string.play_all), onClick = onPlayAll, glyph = MusicGlyph.Play)
                }
            }
            itemsIndexed(album.tracks, key = { _, track -> track.id }) { index, track ->
                TrackRow(
                    track = track,
                    isCurrent = track.id == currentId,
                    isPlaying = playback.isPlaying && track.id == currentId,
                    onClick = { onPlayTrack(index) },
                )
            }
        }
    }
}

@Composable
fun ArtistDetail(
    artist: Artist,
    playback: PlaybackUiState,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onPlayTrack: (Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        DetailTopBar(title = stringResource(R.string.detail_artist), onBack = onBack)
        val currentId = playback.currentTrack?.id
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = ListBottomPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "artist-header") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier.size(96.dp).clip(CircleShape).background(scheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = artist.name.take(1).uppercase(),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onPrimaryContainer,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = artist.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onBackground,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = TrackText.artistSummary(artist),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    PillButton(text = stringResource(R.string.play_all), onClick = onPlayAll, glyph = MusicGlyph.Play)
                }
            }
            itemsIndexed(artist.tracks, key = { _, track -> track.id }) { index, track ->
                TrackRow(
                    track = track,
                    isCurrent = track.id == currentId,
                    isPlaying = playback.isPlaying && track.id == currentId,
                    onClick = { onPlayTrack(index) },
                )
            }
        }
    }
}

@Composable
fun FolderDetail(
    folder: Folder,
    playback: PlaybackUiState,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onPlayTrack: (Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        DetailTopBar(title = stringResource(R.string.detail_folder), onBack = onBack)
        val currentId = playback.currentTrack?.id
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = ListBottomPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "folder-header") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier.size(88.dp).clip(RoundedCornerShape(24.dp)).background(scheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        MusicIcon(MusicGlyph.Folder, Modifier.size(40.dp), tint = scheme.primary)
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = folder.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onBackground,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (folder.path.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = folder.path,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = TrackText.folderSummary(folder),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    PillButton(text = stringResource(R.string.play_all), onClick = onPlayAll, glyph = MusicGlyph.Play)
                }
            }
            itemsIndexed(folder.tracks, key = { _, track -> track.id }) { index, track ->
                TrackRow(
                    track = track,
                    isCurrent = track.id == currentId,
                    isPlaying = playback.isPlaying && track.id == currentId,
                    onClick = { onPlayTrack(index) },
                )
            }
        }
    }
}

@Composable
fun SortDialog(
    sortKey: TrackSortKey,
    ascending: Boolean,
    onSelectKey: (TrackSortKey) -> Unit,
    onSelectOrder: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = scheme.surface,
        shape = MusicLargeShape,
        title = {
            Text(
                text = stringResource(R.string.sort_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
            )
        },
        text = {
            Column {
                TrackSortKey.entries.forEach { key ->
                    SortOptionRow(
                        label = stringResource(sortLabelRes(key)),
                        selected = key == sortKey,
                        onClick = { onSelectKey(key) },
                    )
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = scheme.outlineVariant)
                SortOptionRow(
                    label = stringResource(R.string.sort_asc),
                    selected = ascending,
                    onClick = { onSelectOrder(true) },
                )
                SortOptionRow(
                    label = stringResource(R.string.sort_desc),
                    selected = !ascending,
                    onClick = { onSelectOrder(false) },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_ok), color = scheme.primary)
            }
        },
    )
}

@Composable
private fun SortOptionRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MusicSmallShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) scheme.primary else scheme.onSurface,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
        if (selected) {
            MusicIcon(MusicGlyph.Check, Modifier.size(18.dp), tint = scheme.primary)
        }
    }
}
