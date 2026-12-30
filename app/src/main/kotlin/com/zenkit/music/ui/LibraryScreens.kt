package com.zenkit.music.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zenkit.music.R
import com.zenkit.music.domain.format.ArtworkTones
import com.zenkit.music.domain.format.TimeFormat
import com.zenkit.music.domain.format.TrackText
import com.zenkit.music.domain.library.Album
import com.zenkit.music.domain.library.Artist
import com.zenkit.music.domain.library.Folder
import com.zenkit.music.domain.library.LibrarySearch
import com.zenkit.music.domain.library.LibrarySnapshot
import com.zenkit.music.domain.library.TrackEntries
import com.zenkit.music.domain.library.TrackEntry
import com.zenkit.music.domain.library.TrackSortKey
import com.zenkit.music.domain.library.TrackSorter
import com.zenkit.music.domain.model.Track
import com.zenkit.music.domain.playback.PlaybackUiState
import com.zenkit.music.domain.playlist.Playlist
import com.zenkit.music.ui.components.AlbumArt
import com.zenkit.music.ui.components.ArtworkPlaceholder
import com.zenkit.music.ui.components.EqualizerBars
import com.zenkit.music.ui.components.MusicGlyph
import com.zenkit.music.ui.components.MusicIcon
import com.zenkit.music.ui.components.ShimmerOverlay
import com.zenkit.music.ui.components.SkeletonBlock
import com.zenkit.music.ui.components.pressClickable
import com.zenkit.music.ui.components.rememberMusicHaptics
import com.zenkit.music.ui.components.staggeredAppear
import com.zenkit.music.ui.theme.MusicCardShape
import com.zenkit.music.ui.theme.MusicDesign
import com.zenkit.music.ui.theme.MusicLargeShape
import com.zenkit.music.ui.theme.MusicPillShape
import com.zenkit.music.ui.theme.MusicRowShape
import com.zenkit.music.ui.theme.MusicSmallShape
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed

private val ListBottomPadding = 132.dp
private val MinTabWidth = 76.dp
private val TabularNumbers = "tnum"

@Composable
fun RoundIconButton(
    glyph: MusicGlyph,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    iconSize: Dp = 20.dp,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    background: Color = MaterialTheme.colorScheme.surface,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = MusicDesign.colors
    val haptics = rememberMusicHaptics()
    val shape = CircleShape
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .pressClickable(
                haptics = haptics,
                pressedScale = 0.9f,
                onClickLabel = contentDescription,
                onClick = onClick,
            )
            .background(background)
            .then(
                if (background == scheme.surface) Modifier.border(1.dp, colors.cardBorder, shape) else Modifier,
            ),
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
    val haptics = rememberMusicHaptics()
    Row(
        modifier = modifier
            .clip(MusicPillShape)
            .pressClickable(haptics = haptics, pressedScale = 0.95f, onClick = onClick)
            .background(scheme.primary)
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

private enum class HomeContent {
    Permission,
    Loading,
    Empty,
    Songs,
    Albums,
    Artists,
    Folders,
    Playlists,
    Favorites,
    Recent,
}

private fun contentOrder(content: HomeContent): Int = when (content) {
    HomeContent.Songs -> 0
    HomeContent.Albums -> 1
    HomeContent.Artists -> 2
    HomeContent.Folders -> 3
    HomeContent.Playlists -> 4
    HomeContent.Favorites -> 5
    HomeContent.Recent -> 6
    else -> -1
}

@Composable
fun LibraryHome(
    ui: LibraryUiState,
    library: LibrarySnapshot,
    playlists: List<Playlist>,
    favoriteEntries: List<TrackEntry>,
    recentEntries: List<TrackEntry>,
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
    onOpenPlaylist: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
) {
    val colors = MusicDesign.colors
    // Collections keep their own records, so they stay visible even when the scan finds nothing.
    val collectionTab = ui.tab == LibraryTab.PLAYLISTS || ui.tab == LibraryTab.FAVORITES || ui.tab == LibraryTab.RECENT
    val content = when {
        !ui.permissionGranted -> HomeContent.Permission
        collectionTab && !(ui.loading && library.isEmpty) -> when (ui.tab) {
            LibraryTab.FAVORITES -> HomeContent.Favorites
            LibraryTab.RECENT -> HomeContent.Recent
            else -> HomeContent.Playlists
        }
        ui.loading && library.isEmpty -> HomeContent.Loading
        library.isEmpty -> HomeContent.Empty
        else -> when (ui.tab) {
            LibraryTab.SONGS -> HomeContent.Songs
            LibraryTab.ALBUMS -> HomeContent.Albums
            LibraryTab.ARTISTS -> HomeContent.Artists
            LibraryTab.FOLDERS -> HomeContent.Folders
            LibraryTab.PLAYLISTS -> HomeContent.Playlists
            LibraryTab.FAVORITES -> HomeContent.Favorites
            LibraryTab.RECENT -> HomeContent.Recent
        }
    }
    Box(Modifier.fillMaxSize()) {
        // Soft green wash behind the header, fading into the page background.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .background(Brush.verticalGradient(listOf(colors.headerWash, Color.Transparent))),
        )
        // imePadding keeps the search results (and the "no match" card) above the keyboard.
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            HomeHeader(
                count = library.tracks.size,
                searchActive = ui.searchActive,
                onToggleSearch = onToggleSearch,
                onRefresh = onRefresh,
            )
            AnimatedVisibility(
                visible = ui.searchActive,
                enter = expandVertically(tween(240, easing = FastOutSlowInEasing), expandFrom = Alignment.Top) +
                    fadeIn(tween(200)),
                exit = shrinkVertically(tween(200), shrinkTowards = Alignment.Top) +
                    fadeOut(tween(140)),
            ) {
                Column {
                    SearchField(query = ui.query, onQuery = onQuery, onClear = onClearQuery)
                    Spacer(Modifier.height(10.dp))
                }
            }
            TabBar(selected = ui.tab, onSelect = onTab)
            Spacer(Modifier.height(10.dp))
            AnimatedContent(
                targetState = content,
                transitionSpec = {
                    val direction = if (contentOrder(targetState) >= contentOrder(initialState)) 1 else -1
                    val enter = fadeIn(tween(220)) + slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) {
                        direction * it / 10
                    }
                    val exit = fadeOut(tween(140)) + slideOutHorizontally(tween(180)) {
                        -direction * it / 12
                    }
                    enter togetherWith exit
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "homeContent",
            ) { target ->
                Box(Modifier.fillMaxSize()) {
                    when (target) {
                        HomeContent.Permission -> PermissionCard(onGrant = onGrantPermission, onSettings = onOpenSettings)
                        HomeContent.Loading -> LoadingCard()
                        HomeContent.Empty -> EmptyCard(onRescan = onRefresh)
                        HomeContent.Songs -> SongsTab(
                            tracks = library.tracks,
                            query = ui.query,
                            sortKey = ui.sortKey,
                            ascending = ui.sortAscending,
                            playback = playback,
                            onShowSort = onShowSort,
                            onPlayTracks = onPlayTracks,
                        )
                        HomeContent.Albums -> AlbumsTab(
                            albums = library.albums,
                            query = ui.query,
                            onOpenAlbum = onOpenAlbum,
                        )
                        HomeContent.Artists -> ArtistsTab(
                            artists = library.artists,
                            query = ui.query,
                            onOpenArtist = onOpenArtist,
                        )
                        HomeContent.Folders -> FoldersTab(
                            folders = library.folders,
                            query = ui.query,
                            onOpenFolder = onOpenFolder,
                        )
                        HomeContent.Playlists -> PlaylistsTab(
                            playlists = playlists,
                            tracks = library.tracks,
                            query = ui.query,
                            onOpenPlaylist = onOpenPlaylist,
                            onCreatePlaylist = onCreatePlaylist,
                        )
                        HomeContent.Favorites -> CollectionTab(
                            entries = favoriteEntries,
                            query = ui.query,
                            playback = playback,
                            glyph = MusicGlyph.Heart,
                            emptyTitle = stringResource(R.string.favorites_empty_title),
                            emptyDesc = stringResource(R.string.favorites_empty_desc),
                            onPlayTracks = onPlayTracks,
                        )
                        HomeContent.Recent -> CollectionTab(
                            entries = recentEntries,
                            query = ui.query,
                            playback = playback,
                            glyph = MusicGlyph.Timer,
                            emptyTitle = stringResource(R.string.recent_empty_title),
                            emptyDesc = stringResource(R.string.recent_empty_desc),
                            onPlayTracks = onPlayTracks,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(
    count: Int,
    searchActive: Boolean,
    onToggleSearch: () -> Unit,
    onRefresh: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.header_title),
                style = MaterialTheme.typography.headlineLarge,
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
            tint = if (searchActive) scheme.primary else scheme.onSurface,
            background = if (searchActive) scheme.primaryContainer else scheme.surface,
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
    val colors = MusicDesign.colors
    val haptics = rememberMusicHaptics()
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboard?.show()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(MusicPillShape)
            .background(scheme.surface)
            .border(1.dp, colors.cardBorder, MusicPillShape)
            .padding(horizontal = 16.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MusicIcon(MusicGlyph.Search, Modifier.size(18.dp), tint = scheme.onSurfaceVariant)
        Spacer(Modifier.width(8.dp))
        BasicTextField(
            value = query,
            onValueChange = onQuery,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
            cursorBrush = SolidColor(scheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
            modifier = Modifier.weight(1f).focusRequester(focusRequester).padding(vertical = 11.dp),
            decorationBox = { inner ->
                Box {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_hint),
                            style = MaterialTheme.typography.bodyLarge,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    inner()
                }
            },
        )
        AnimatedVisibility(
            visible = query.isNotEmpty(),
            enter = scaleIn(tween(160)) + fadeIn(tween(160)),
            exit = scaleOut(tween(140)) + fadeOut(tween(120)),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .pressClickable(
                        haptics = haptics,
                        pressedScale = 0.88f,
                        onClickLabel = stringResource(R.string.search_clear),
                        onClick = onClear,
                    )
                    .background(scheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                MusicIcon(MusicGlyph.Close, Modifier.size(13.dp), tint = scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun TabBar(selected: LibraryTab, onSelect: (LibraryTab) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val colors = MusicDesign.colors
    val haptics = rememberMusicHaptics()
    val tabs = LibraryTab.entries
    val density = LocalDensity.current
    val scrollState = rememberScrollState()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(MusicPillShape)
            .background(colors.tabTrack)
            .padding(4.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Seven tabs no longer fit a narrow screen, so the strip scrolls instead of squeezing labels.
            val segment = maxOf(MinTabWidth, maxWidth / tabs.size)
            val segmentPx = with(density) { segment.toPx() }
            val viewportPx = with(density) { maxWidth.toPx() }
            val indicatorOffset by animateDpAsState(
                targetValue = segment * tabs.indexOf(selected).coerceAtLeast(0),
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
                label = "tabIndicator",
            )
            LaunchedEffect(selected, segmentPx, viewportPx) {
                val index = tabs.indexOf(selected).coerceAtLeast(0)
                val centered = segmentPx * index - (viewportPx - segmentPx) / 2f
                scrollState.animateScrollTo(centered.toInt().coerceAtLeast(0))
            }
            Box(Modifier.horizontalScroll(scrollState).width(segment * tabs.size)) {
                // Sliding pill sits behind the labels and springs to the selected tab.
                Box(Modifier.matchParentSize()) {
                    Box(
                        modifier = Modifier
                            .offset(x = indicatorOffset)
                            .width(segment)
                            .fillMaxHeight()
                            .clip(MusicPillShape)
                            .background(scheme.surface),
                    )
                }
                Row(Modifier.width(segment * tabs.size)) {
                    tabs.forEach { tab ->
                        val active = tab == selected
                        Box(
                            modifier = Modifier
                                .width(segment)
                                .clip(MusicPillShape)
                                .pressClickable(
                                    haptics = haptics,
                                    pressedScale = 0.94f,
                                    role = Role.Tab,
                                    onClick = { onSelect(tab) },
                                )
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(tabLabelRes(tab)),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (active) scheme.primary else scheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun tabLabelRes(tab: LibraryTab): Int = when (tab) {
    LibraryTab.SONGS -> R.string.tab_songs
    LibraryTab.ALBUMS -> R.string.tab_albums
    LibraryTab.ARTISTS -> R.string.tab_artists
    LibraryTab.FOLDERS -> R.string.tab_folders
    LibraryTab.PLAYLISTS -> R.string.tab_playlists
    LibraryTab.FAVORITES -> R.string.tab_favorites
    LibraryTab.RECENT -> R.string.tab_recent
}

private fun sortLabelRes(key: TrackSortKey): Int = when (key) {
    TrackSortKey.TITLE -> R.string.sort_by_title
    TrackSortKey.ARTIST -> R.string.sort_by_artist
    TrackSortKey.ALBUM -> R.string.sort_by_album
    TrackSortKey.DURATION -> R.string.sort_by_duration
    TrackSortKey.DATE_ADDED -> R.string.sort_by_date
    TrackSortKey.FOLDER -> R.string.sort_by_folder
}

/** Gently breathing badge used on empty and permission cards. */
@Composable
private fun BreathingBadge(
    glyph: MusicGlyph,
    seed: Long?,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val transition = rememberInfiniteTransition(label = "badgeBreath")
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "badgePulse",
    )
    Box(
        modifier = modifier
            .size(84.dp)
            .graphicsLayer {
                scaleX = pulse
                scaleY = pulse
            }
            .clip(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (seed != null) {
            ArtworkPlaceholder(
                seed = seed,
                modifier = Modifier.matchParentSize(),
                iconFraction = 0.4f,
            )
        } else {
            Box(
                modifier = Modifier.matchParentSize().background(scheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                MusicIcon(glyph, Modifier.size(34.dp), tint = scheme.primary)
            }
        }
    }
}

@Composable
private fun PermissionCard(onGrant: () -> Unit, onSettings: () -> Unit) {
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
            BreathingBadge(glyph = MusicGlyph.Folder, seed = null)
            Spacer(Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.perm_title),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                color = scheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.perm_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(22.dp))
            PillButton(text = stringResource(R.string.perm_grant), onClick = onGrant)
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onSettings) {
                Text(stringResource(R.string.perm_settings), color = scheme.primary)
            }
        }
    }
}

@Composable
private fun EmptyCard(onRescan: () -> Unit) {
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
            BreathingBadge(glyph = MusicGlyph.MusicNote, seed = 3L)
            Spacer(Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.empty_title),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                color = scheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.empty_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(22.dp))
            PillButton(text = stringResource(R.string.empty_rescan), onClick = onRescan, glyph = MusicGlyph.Refresh)
        }
    }
}

@Composable
private fun LoadingCard() {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = scheme.primary,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.loading_scanning),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MusicCardShape)
                .background(scheme.surface),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                repeat(6) { index ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SkeletonBlock(modifier = Modifier.size(46.dp), shape = RoundedCornerShape(12.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            SkeletonBlock(
                                modifier = Modifier.width(if (index % 2 == 0) 168.dp else 132.dp).height(12.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                            SkeletonBlock(modifier = Modifier.width(96.dp).height(10.dp))
                        }
                        SkeletonBlock(modifier = Modifier.width(32.dp).height(10.dp))
                    }
                }
            }
            ShimmerOverlay(modifier = Modifier.matchParentSize())
        }
    }
}

@Composable
internal fun NoResult() {
    val scheme = MaterialTheme.colorScheme
    val colors = MusicDesign.colors
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .clip(MusicLargeShape)
                .background(scheme.surface)
                .border(1.dp, colors.cardBorder, MusicLargeShape)
                .padding(horizontal = 32.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(64.dp).clip(CircleShape).background(scheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                MusicIcon(MusicGlyph.Search, Modifier.size(28.dp), tint = scheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.no_search_result),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = ListBottomPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "songs-header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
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
                modifier = Modifier.animateItem().staggeredAppear(index = index, key = track.id),
            )
        }
    }
}

@Composable
private fun SortChip(label: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val colors = MusicDesign.colors
    val haptics = rememberMusicHaptics()
    Row(
        modifier = Modifier
            .clip(MusicPillShape)
            .pressClickable(haptics = haptics, pressedScale = 0.94f, onClick = onClick)
            .background(scheme.surface)
            .border(1.dp, colors.cardBorder, MusicPillShape)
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
    available: Boolean = true,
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
            .padding(horizontal = 10.dp, vertical = 8.dp)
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
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = TimeFormat.duration(track.durationMs),
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = TabularNumbers),
            color = scheme.onSurfaceVariant,
        )
    }
}

/** Favorites and recently played: ordered records that stay listed (greyed) when the file is gone. */
@Composable
private fun CollectionTab(
    entries: List<TrackEntry>,
    query: String,
    playback: PlaybackUiState,
    glyph: MusicGlyph,
    emptyTitle: String,
    emptyDesc: String,
    onPlayTracks: (List<Track>, Int) -> Unit,
) {
    if (entries.isEmpty()) {
        CollectionEmptyCard(glyph = glyph, title = emptyTitle, desc = emptyDesc)
        return
    }
    val filtered = remember(entries, query) {
        val matched = LibrarySearch.filterTracks(entries.map { it.track }, query).mapTo(HashSet()) { it.id }
        entries.filter { it.track.id in matched }
    }
    if (filtered.isEmpty() && query.isNotBlank()) {
        NoResult()
        return
    }
    val playable = remember(filtered) { TrackEntries.available(filtered) }
    val currentId = playback.currentTrack?.id
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = ListBottomPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "collection-header") {
            Text(
                text = stringResource(R.string.songs_count, filtered.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
        itemsIndexed(filtered, key = { _, entry -> entry.track.id }) { index, entry ->
            val track = entry.track
            TrackRow(
                track = track,
                isCurrent = entry.available && track.id == currentId,
                isPlaying = playback.isPlaying && track.id == currentId,
                onClick = {
                    val playableIndex = playable.indexOfFirst { it.id == track.id }
                    if (playableIndex >= 0) onPlayTracks(playable, playableIndex)
                },
                modifier = Modifier.animateItem().staggeredAppear(index = index, key = track.id),
                available = entry.available,
            )
        }
    }
}

@Composable
private fun CollectionEmptyCard(glyph: MusicGlyph, title: String, desc: String) {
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
            BreathingBadge(glyph = glyph, seed = 5L)
            Spacer(Modifier.height(18.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                color = scheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = desc,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = ListBottomPadding),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        gridItemsIndexed(filtered, key = { _, album -> album.id }) { index, album ->
            AlbumCard(
                album = album,
                onClick = { onOpenAlbum(album.id) },
                modifier = Modifier.animateItem().staggeredAppear(index = index, key = album.id, maxAnimated = 8),
            )
        }
    }
}

@Composable
private fun AlbumCard(album: Album, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val colors = MusicDesign.colors
    val haptics = rememberMusicHaptics()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(MusicCardShape)
            .pressClickable(haptics = haptics, pressedScale = 0.97f, onClick = onClick)
            .background(scheme.surface)
            .border(1.dp, colors.cardBorder, MusicCardShape)
            .padding(10.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            AlbumArt(albumId = album.albumId, size = maxWidth, corner = 18.dp)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = album.name,
            style = MaterialTheme.typography.titleSmall,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = stringResource(R.string.album_card_meta, album.artist, album.trackCount),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun ArtistsTab(artists: List<Artist>, query: String, onOpenArtist: (String) -> Unit) {
    val filtered = remember(artists, query) { LibrarySearch.filterArtists(artists, query) }
    if (filtered.isEmpty() && query.isNotBlank()) {
        NoResult()
        return
    }
    val scheme = MaterialTheme.colorScheme
    val colors = MusicDesign.colors
    val haptics = rememberMusicHaptics()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = ListBottomPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(filtered, key = { _, artist -> artist.name }) { index, artist ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .staggeredAppear(index = index, key = artist.name)
                    .clip(MusicRowShape)
                    .pressClickable(haptics = haptics, pressedScale = 0.98f, onClick = { onOpenArtist(artist.name) })
                    .background(scheme.surface)
                    .border(1.dp, colors.cardBorder, MusicRowShape)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArtistAvatar(name = artist.name, size = 48.dp)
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
                        text = stringResource(R.string.artist_summary, artist.trackCount, artist.albumCount),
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
private fun ArtistAvatar(name: String, size: Dp) {
    val tones = MusicDesign.colors.placeholderTones
    val seed = name.hashCode().toLong()
    val tone = tones[ArtworkTones.index(seed, tones.size)]
    Box(
        modifier = Modifier.size(size).clip(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        ArtworkPlaceholder(
            seed = seed,
            modifier = Modifier.matchParentSize(),
            iconFraction = 0f,
        )
        Text(
            text = name.take(1).uppercase(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = tone.accent,
        )
    }
}

@Composable
private fun FoldersTab(folders: List<Folder>, query: String, onOpenFolder: (String) -> Unit) {
    val filtered = remember(folders, query) { LibrarySearch.filterFolders(folders, query) }
    if (filtered.isEmpty() && query.isNotBlank()) {
        NoResult()
        return
    }
    val scheme = MaterialTheme.colorScheme
    val colors = MusicDesign.colors
    val haptics = rememberMusicHaptics()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = ListBottomPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(filtered, key = { _, folder -> folder.path }) { index, folder ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .staggeredAppear(index = index, key = folder.path)
                    .clip(MusicRowShape)
                    .pressClickable(haptics = haptics, pressedScale = 0.98f, onClick = { onOpenFolder(folder.path) })
                    .background(scheme.surface)
                    .border(1.dp, colors.cardBorder, MusicRowShape)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(scheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    MusicIcon(MusicGlyph.Folder, Modifier.size(24.dp), tint = scheme.primary)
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
                        text = stringResource(R.string.folder_card_meta, folder.path.ifBlank { folder.name }, folder.trackCount),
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
internal fun DetailTopBar(title: String, onBack: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        RoundIconButton(
            glyph = MusicGlyph.Back,
            contentDescription = stringResource(R.string.action_back),
            onClick = onBack,
            background = MaterialTheme.colorScheme.surface,
            modifier = Modifier.align(Alignment.CenterStart),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 56.dp),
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = ListBottomPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "album-header") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(6.dp))
                    AlbumArt(albumId = album.albumId, size = 208.dp, corner = 30.dp, shimmer = true)
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = album.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onBackground,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = album.artist,
                        style = MaterialTheme.typography.bodyLarge,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.album_summary, album.trackCount, TimeFormat.totalDuration(album.durationMs)),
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
                    modifier = Modifier.animateItem().staggeredAppear(index = index, key = track.id),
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
    val colors = MusicDesign.colors
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        DetailTopBar(title = stringResource(R.string.detail_artist), onBack = onBack)
        val currentId = playback.currentTrack?.id
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = ListBottomPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "artist-header") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .size(104.dp)
                            .clip(CircleShape)
                            .border(1.dp, colors.cardBorder, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        ArtistAvatar(name = artist.name, size = 104.dp)
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = artist.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onBackground,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.artist_summary, artist.trackCount, artist.albumCount),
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
                    modifier = Modifier.animateItem().staggeredAppear(index = index, key = track.id),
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = ListBottomPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "folder-header") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(scheme.primaryContainer)
                            .border(1.dp, MusicDesign.colors.cardBorder, RoundedCornerShape(28.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        MusicIcon(MusicGlyph.Folder, Modifier.size(42.dp), tint = scheme.primary)
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = folder.name,
                        style = MaterialTheme.typography.headlineSmall,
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
                        text = stringResource(R.string.folder_summary, folder.trackCount),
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
                    modifier = Modifier.animateItem().staggeredAppear(index = index, key = track.id),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SortDialog(
    sortKey: TrackSortKey,
    ascending: Boolean,
    onSelectKey: (TrackSortKey) -> Unit,
    onSelectOrder: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    // Let the sheet slide down first so the list reorders behind a closing sheet instead of popping.
    val hideThenSelect: (TrackSortKey) -> Unit = { key ->
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            if (!sheetState.isVisible) onSelectKey(key)
        }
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 18.dp),
        ) {
            Text(
                text = stringResource(R.string.sort_title),
                style = MaterialTheme.typography.titleLarge,
                color = scheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            TrackSortKey.entries.forEach { key ->
                SortOptionRow(
                    label = stringResource(sortLabelRes(key)),
                    selected = key == sortKey,
                    onClick = { hideThenSelect(key) },
                )
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = scheme.outlineVariant)
            Spacer(Modifier.height(14.dp))
            AscDescToggle(ascending = ascending, onSelect = onSelectOrder)
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                PillButton(text = stringResource(R.string.action_ok), onClick = onDismiss)
            }
        }
    }
}

@Composable
fun SheetDragHandle() {
    Box(
        modifier = Modifier
            .padding(top = 10.dp, bottom = 8.dp)
            .size(width = 36.dp, height = 4.dp)
            .clip(MusicPillShape)
            .background(MaterialTheme.colorScheme.outline),
    )
}

@Composable
private fun SortOptionRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptics = rememberMusicHaptics()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MusicSmallShape)
            .pressClickable(haptics = haptics, pressedScale = 0.98f, onClick = onClick)
            .background(if (selected) scheme.primaryContainer else Color.Transparent)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = if (selected) scheme.primary else scheme.onSurface,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
        AnimatedVisibility(
            visible = selected,
            enter = scaleIn(tween(180, easing = FastOutSlowInEasing)) + fadeIn(tween(160)),
            exit = scaleOut(tween(120)) + fadeOut(tween(120)),
        ) {
            MusicIcon(MusicGlyph.Check, Modifier.size(18.dp), tint = scheme.primary)
        }
    }
}

@Composable
private fun AscDescToggle(ascending: Boolean, onSelect: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val colors = MusicDesign.colors
    val haptics = rememberMusicHaptics()
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MusicPillShape)
            .background(colors.tabTrack)
            .padding(4.dp),
    ) {
        val segment = maxWidth / 2
        val indicatorOffset by animateDpAsState(
            targetValue = if (ascending) 0.dp else segment,
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
            label = "orderIndicator",
        )
        Box(Modifier.matchParentSize()) {
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(segment)
                    .fillMaxHeight()
                    .clip(MusicPillShape)
                    .background(scheme.surface),
            )
        }
        Row(Modifier.fillMaxWidth()) {
            listOf(true to R.string.sort_asc, false to R.string.sort_desc).forEach { (value, labelRes) ->
                val active = ascending == value
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(MusicPillShape)
                        .pressClickable(
                            haptics = haptics,
                            pressedScale = 0.95f,
                            role = Role.Tab,
                            onClick = { onSelect(value) },
                        )
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (active) scheme.primary else scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
