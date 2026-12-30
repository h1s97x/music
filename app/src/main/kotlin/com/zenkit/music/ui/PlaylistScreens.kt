package com.zenkit.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.music.R
import com.zenkit.music.domain.format.TimeFormat
import com.zenkit.music.domain.format.TrackText
import com.zenkit.music.domain.library.LibrarySearch
import com.zenkit.music.domain.library.TrackEntries
import com.zenkit.music.domain.library.TrackEntry
import com.zenkit.music.domain.model.Track
import com.zenkit.music.domain.playback.PlaybackUiState
import com.zenkit.music.domain.playlist.Playlist
import com.zenkit.music.domain.playlist.PlaylistNameError
import com.zenkit.music.domain.playlist.PlaylistOps
import com.zenkit.music.ui.components.AlbumArt
import com.zenkit.music.ui.components.EqualizerBars
import com.zenkit.music.ui.components.MusicGlyph
import com.zenkit.music.ui.components.MusicIcon
import com.zenkit.music.ui.components.pressClickable
import com.zenkit.music.ui.components.rememberMusicHaptics
import com.zenkit.music.ui.components.staggeredAppear
import com.zenkit.music.ui.theme.MusicDesign
import com.zenkit.music.ui.theme.MusicLargeShape
import com.zenkit.music.ui.theme.MusicPillShape
import com.zenkit.music.ui.theme.MusicRowShape
import kotlinx.coroutines.launch

private val PlaylistBottomPadding = 132.dp
private val TabularNumbers = "tnum"

@Composable
fun PlaylistsTab(
    playlists: List<Playlist>,
    tracks: List<Track>,
    query: String,
    onOpenPlaylist: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
) {
    var showCreate by remember { mutableStateOf(false) }
    val filtered = remember(playlists, tracks, query) {
        val needle = query.trim()
        if (needle.isEmpty()) {
            playlists
        } else {
            playlists.filter { playlist ->
                playlist.name.contains(needle, ignoreCase = true) ||
                    PlaylistOps.resolveTracks(playlist.trackIds, tracks).any { track ->
                        track.title.contains(needle, ignoreCase = true) || track.artist.contains(needle, ignoreCase = true)
                    }
            }
        }
    }
    if (filtered.isEmpty() && query.isNotBlank()) {
        NoResult()
    } else if (playlists.isEmpty()) {
        PlaylistsEmptyCard(onCreate = { showCreate = true })
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = PlaylistBottomPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "playlists-header") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.playlist_count, filtered.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.weight(1f))
                    ToolPill(
                        text = stringResource(R.string.playlist_new),
                        glyph = MusicGlyph.Plus,
                        onClick = { showCreate = true },
                    )
                }
            }
            itemsIndexed(filtered, key = { _, playlist -> playlist.id }) { index, playlist ->
                PlaylistRow(
                    playlist = playlist,
                    tracks = tracks,
                    onClick = { onOpenPlaylist(playlist.id) },
                    modifier = Modifier.animateItem().staggeredAppear(index = index, key = playlist.id),
                )
            }
        }
    }
    if (showCreate) {
        PlaylistNameSheet(
            title = stringResource(R.string.playlist_create_title),
            initial = "",
            validate = { name -> PlaylistOps.nameError(name, playlists) },
            onConfirm = { name ->
                showCreate = false
                onCreatePlaylist(name)
            },
            onDismiss = { showCreate = false },
        )
    }
}

@Composable
private fun PlaylistsEmptyCard(onCreate: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val colors = MusicDesign.colors
    Box(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MusicLargeShape)
                .background(scheme.surface)
                .border(1.dp, colors.cardBorder, MusicLargeShape)
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(84.dp).clip(CircleShape).background(scheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                MusicIcon(MusicGlyph.Playlist, Modifier.size(34.dp), tint = scheme.primary)
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.playlist_empty_title),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                color = scheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.playlist_empty_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(22.dp))
            PillButton(text = stringResource(R.string.playlist_new), onClick = onCreate, glyph = MusicGlyph.Plus)
        }
    }
}

@Composable
private fun playlistSummary(playlist: Playlist, tracks: List<Track>): String {
    val resolved = PlaylistOps.resolveTracks(playlist.trackIds, tracks)
    if (resolved.isEmpty()) return stringResource(R.string.playlist_track_count, 0)
    val artists = resolved.map { it.artist }.filter { it.isNotBlank() }.distinct().take(2).joinToString("、")
    return if (artists.isEmpty()) {
        stringResource(R.string.playlist_track_count, resolved.size)
    } else {
        stringResource(R.string.playlist_summary, resolved.size, artists)
    }
}

@Composable
private fun PlaylistRow(
    playlist: Playlist,
    tracks: List<Track>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = MusicDesign.colors
    val haptics = rememberMusicHaptics()
    val summary = playlistSummary(playlist, tracks)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MusicRowShape)
            .pressClickable(haptics = haptics, pressedScale = 0.98f, onClick = onClick)
            .background(scheme.surface)
            .border(1.dp, colors.cardBorder, MusicRowShape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(scheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            MusicIcon(MusicGlyph.Playlist, Modifier.size(22.dp), tint = scheme.primary)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun OutlinePillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glyph: MusicGlyph? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = rememberMusicHaptics()
    Row(
        modifier = modifier
            .clip(MusicPillShape)
            .pressClickable(haptics = haptics, pressedScale = 0.95f, onClick = onClick)
            .background(scheme.surface)
            .border(1.dp, MusicDesign.colors.cardBorder, MusicPillShape)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null) {
            MusicIcon(glyph, Modifier.size(16.dp), tint = scheme.primary)
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = scheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun DestructivePillButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val haptics = rememberMusicHaptics()
    Row(
        modifier = modifier
            .clip(MusicPillShape)
            .pressClickable(haptics = haptics, pressedScale = 0.95f, onClick = onClick)
            .background(scheme.error)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = scheme.onError,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun PlaylistDetail(
    playlist: Playlist,
    playlists: List<Playlist>,
    entries: List<TrackEntry>,
    tracks: List<Track>,
    playback: PlaybackUiState,
    onBack: () -> Unit,
    onPlay: (List<Track>, Int) -> Unit,
    onRemoveTrack: (Long) -> Unit,
    onAddTracks: (List<Long>) -> Unit,
    onMoveTrack: (Int, Int) -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = MusicDesign.colors
    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    // Records whose file disappeared stay in the list (greyed out) and are skipped when playing.
    val playable = remember(entries) { TrackEntries.available(entries) }
    val currentId = playback.currentTrack?.id
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            RoundIconButton(
                glyph = MusicGlyph.Back,
                contentDescription = stringResource(R.string.action_back),
                onClick = onBack,
                background = scheme.surface,
                modifier = Modifier.align(Alignment.CenterStart),
            )
            Text(
                text = stringResource(R.string.playlist_title),
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 104.dp),
            )
            Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically) {
                RoundIconButton(
                    glyph = MusicGlyph.Pencil,
                    contentDescription = stringResource(R.string.action_rename),
                    onClick = { showRename = true },
                )
                Spacer(Modifier.width(8.dp))
                RoundIconButton(
                    glyph = MusicGlyph.Trash,
                    contentDescription = stringResource(R.string.action_delete),
                    onClick = { showDelete = true },
                )
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = PlaylistBottomPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "playlist-header") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .size(104.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(scheme.primaryContainer)
                            .border(1.dp, colors.cardBorder, RoundedCornerShape(28.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        MusicIcon(MusicGlyph.Playlist, Modifier.size(44.dp), tint = scheme.primary)
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onBackground,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.playlist_track_count, entries.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PillButton(
                            text = stringResource(R.string.play_all),
                            onClick = { if (playable.isNotEmpty()) onPlay(playable, 0) },
                            glyph = MusicGlyph.Play,
                        )
                        OutlinePillButton(
                            text = stringResource(R.string.playlist_add_songs),
                            glyph = MusicGlyph.Plus,
                            onClick = { showPicker = true },
                        )
                    }
                }
            }
            if (entries.isEmpty()) {
                item(key = "playlist-empty") {
                    PlaylistEmptySongsCard(onAdd = { showPicker = true })
                }
            } else {
                itemsIndexed(entries, key = { _, entry -> entry.track.id }) { index, entry ->
                    val track = entry.track
                    // Positions follow the stored id order, so a dropped record cannot shift a move.
                    val position = playlist.trackIds.indexOf(track.id)
                    PlaylistTrackRow(
                        track = track,
                        available = entry.available,
                        isCurrent = entry.available && track.id == currentId,
                        isPlaying = playback.isPlaying && track.id == currentId,
                        canMoveUp = position > 0,
                        canMoveDown = position >= 0 && position < playlist.trackIds.lastIndex,
                        onClick = {
                            val playableIndex = playable.indexOfFirst { it.id == track.id }
                            if (playableIndex >= 0) onPlay(playable, playableIndex)
                        },
                        onRemove = { onRemoveTrack(track.id) },
                        onMoveUp = { onMoveTrack(position, position - 1) },
                        onMoveDown = { onMoveTrack(position, position + 1) },
                        modifier = Modifier.animateItem().staggeredAppear(index = index, key = track.id),
                    )
                }
            }
        }
    }
    if (showRename) {
        PlaylistNameSheet(
            title = stringResource(R.string.playlist_rename_title),
            initial = playlist.name,
            validate = { name -> PlaylistOps.nameError(name, playlists, ignoreId = playlist.id) },
            onConfirm = { name ->
                showRename = false
                onRename(name)
            },
            onDismiss = { showRename = false },
        )
    }
    if (showDelete) {
        ConfirmDeleteSheet(
            playlistName = playlist.name,
            onConfirm = {
                showDelete = false
                onDelete()
            },
            onDismiss = { showDelete = false },
        )
    }
    if (showPicker) {
        PlaylistPickerSheet(
            tracks = tracks,
            existingIds = playlist.trackIds.toSet(),
            onConfirm = { ids ->
                showPicker = false
                onAddTracks(ids)
            },
            onDismiss = { showPicker = false },
        )
    }
}

@Composable
private fun PlaylistEmptySongsCard(onAdd: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val colors = MusicDesign.colors
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MusicLargeShape)
                .background(scheme.surface)
                .border(1.dp, colors.cardBorder, MusicLargeShape)
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.playlist_songs_empty_title),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                color = scheme.onSurface,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.playlist_songs_empty_desc),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            PillButton(text = stringResource(R.string.playlist_add_songs), onClick = onAdd, glyph = MusicGlyph.Plus)
        }
    }
}

@Composable
private fun PlaylistTrackRow(
    track: Track,
    available: Boolean,
    isCurrent: Boolean,
    isPlaying: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = MusicDesign.colors
    val haptics = rememberMusicHaptics()
    val subtitle = if (available) {
        TrackText.subtitle(track)
    } else {
        stringResource(R.string.track_missing_subtitle, TrackText.subtitle(track))
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MusicRowShape)
            .pressClickable(haptics = haptics, enabled = available, pressedScale = 0.98f, onClick = onClick)
            .background(if (isCurrent) scheme.primaryContainer else scheme.surface)
            .border(1.dp, if (isCurrent) colors.selectedBorder else colors.cardBorder, MusicRowShape)
            .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
            .alpha(if (available) 1f else 0.5f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArt(albumId = track.albumId, size = 46.dp, corner = 12.dp)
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
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        if (isCurrent) {
            EqualizerBars(
                playing = isPlaying,
                modifier = Modifier.size(width = 16.dp, height = 14.dp),
                tint = scheme.primary,
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = TimeFormat.duration(track.durationMs),
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = TabularNumbers),
            color = scheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(2.dp))
        if (canMoveUp) {
            RoundIconButton(
                glyph = MusicGlyph.ArrowUp,
                contentDescription = stringResource(R.string.queue_move_up),
                onClick = onMoveUp,
                size = 34.dp,
                iconSize = 14.dp,
                tint = scheme.onSurfaceVariant,
                background = Color.Transparent,
            )
        }
        if (canMoveDown) {
            RoundIconButton(
                glyph = MusicGlyph.ArrowDown,
                contentDescription = stringResource(R.string.queue_move_down),
                onClick = onMoveDown,
                size = 34.dp,
                iconSize = 14.dp,
                tint = scheme.onSurfaceVariant,
                background = Color.Transparent,
            )
        }
        RoundIconButton(
            glyph = MusicGlyph.Close,
            contentDescription = stringResource(R.string.playlist_remove_track),
            onClick = onRemove,
            size = 34.dp,
            iconSize = 14.dp,
            tint = scheme.onSurfaceVariant,
            background = Color.Transparent,
        )
    }
}

@Composable
private fun nameErrorText(error: PlaylistNameError): String = stringResource(
    when (error) {
        PlaylistNameError.EMPTY -> R.string.playlist_name_empty
        PlaylistNameError.DUPLICATE -> R.string.playlist_name_duplicate
    },
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaylistNameSheet(
    title: String,
    initial: String,
    validate: (String) -> PlaylistNameError?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = MusicDesign.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var text by remember { mutableStateOf(initial) }
    var attempted by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val error = validate(text)
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    val attempt = {
        attempted = true
        if (validate(text) == null) onConfirm(PlaylistOps.sanitizeName(text))
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = scheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { SheetDragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 18.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = scheme.onSurface,
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MusicPillShape)
                    .background(scheme.surface)
                    .border(1.dp, if (showError(error, attempted, text)) scheme.error else colors.cardBorder, MusicPillShape)
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = { text = it.take(PlaylistOps.MAX_NAME_LENGTH) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                    cursorBrush = SolidColor(scheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { attempt() }),
                    modifier = Modifier.weight(1f).focusRequester(focusRequester).padding(vertical = 12.dp),
                    decorationBox = { inner ->
                        Box {
                            if (text.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.playlist_name_hint),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                            inner()
                        }
                    },
                )
                Text(
                    text = "${text.length}/${PlaylistOps.MAX_NAME_LENGTH}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularNumbers),
                    color = scheme.onSurfaceVariant,
                )
            }
            if (showError(error, attempted, text) && error != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = nameErrorText(error),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.error,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                PillButton(text = stringResource(R.string.action_ok), onClick = { attempt() })
            }
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel), color = scheme.onSurfaceVariant)
                }
            }
        }
    }
}

private fun showError(error: PlaylistNameError?, attempted: Boolean, text: String): Boolean =
    error != null && (attempted || error == PlaylistNameError.DUPLICATE || text.isNotEmpty())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConfirmDeleteSheet(playlistName: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = scheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { SheetDragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 18.dp),
        ) {
            Text(
                text = stringResource(R.string.playlist_delete_title),
                style = MaterialTheme.typography.titleLarge,
                color = scheme.onSurface,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.playlist_delete_desc, playlistName),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinePillButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                DestructivePillButton(
                    text = stringResource(R.string.playlist_delete_confirm),
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaylistPickerSheet(
    tracks: List<Track>,
    existingIds: Set<Long>,
    onConfirm: (List<Long>) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = MusicDesign.colors
    val haptics = rememberMusicHaptics()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    val selected = remember { mutableStateListOf<Long>() }
    val candidates = remember(tracks, existingIds) { tracks.filter { it.id !in existingIds } }
    val filtered = remember(candidates, query) { LibrarySearch.filterTracks(candidates, query) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = scheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { SheetDragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 18.dp),
        ) {
            Text(
                text = stringResource(R.string.playlist_picker_title),
                style = MaterialTheme.typography.titleLarge,
                color = scheme.onSurface,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MusicPillShape)
                    .background(scheme.surface)
                    .border(1.dp, colors.cardBorder, MusicPillShape)
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MusicIcon(MusicGlyph.Search, Modifier.size(16.dp), tint = scheme.onSurfaceVariant)
                Spacer(Modifier.width(8.dp))
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                    cursorBrush = SolidColor(scheme.primary),
                    modifier = Modifier.weight(1f).padding(vertical = 10.dp),
                    decorationBox = { inner ->
                        Box {
                            if (query.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.playlist_picker_hint),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                            inner()
                        }
                    },
                )
            }
            Spacer(Modifier.height(8.dp))
            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.playlist_picker_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(filtered, key = { it.id }) { track ->
                        val checked = track.id in selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MusicRowShape)
                                .pressClickable(
                                    haptics = haptics,
                                    pressedScale = 0.98f,
                                    onClick = {
                                        if (checked) selected.remove(track.id) else selected.add(track.id)
                                    },
                                )
                                .background(if (checked) scheme.primaryContainer else Color.Transparent)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AlbumArt(albumId = track.albumId, size = 40.dp, corner = 10.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = if (checked) scheme.primary else scheme.onSurface,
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
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(if (checked) scheme.primary else Color.Transparent)
                                    .border(1.dp, if (checked) scheme.primary else colors.cardBorder, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (checked) MusicIcon(MusicGlyph.Check, Modifier.size(14.dp), tint = scheme.onPrimary)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (selected.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .clip(MusicPillShape)
                            .background(scheme.surfaceVariant)
                            .padding(horizontal = 28.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.playlist_add_confirm, 0),
                            style = MaterialTheme.typography.titleSmall,
                            color = scheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                } else {
                    PillButton(
                        text = stringResource(R.string.playlist_add_confirm, selected.size),
                        onClick = {
                            val ids = selected.toList()
                            scope.launch { sheetState.hide() }.invokeOnCompletion {
                                if (!sheetState.isVisible) onConfirm(ids)
                            }
                        },
                        glyph = MusicGlyph.Plus,
                    )
                }
            }
        }
    }
}
