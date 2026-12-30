package com.zenkit.music.ui

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.music.R
import com.zenkit.music.domain.format.TimeFormat
import com.zenkit.music.domain.playback.EqualizerSettings
import com.zenkit.music.domain.playback.PlaybackUiState
import com.zenkit.music.domain.playback.QueueNameError
import com.zenkit.music.domain.playback.RepeatMode
import com.zenkit.music.domain.playback.SavedQueue
import com.zenkit.music.domain.playback.SleepTimerMode
import com.zenkit.music.ui.components.AlbumArt
import com.zenkit.music.ui.components.AnimatedPlayPauseGlyph
import com.zenkit.music.ui.components.EqualizerBars
import com.zenkit.music.ui.components.MusicGlyph
import com.zenkit.music.ui.components.MusicIcon
import com.zenkit.music.ui.components.NowPlayingBackdrop
import com.zenkit.music.ui.components.pressClickable
import com.zenkit.music.ui.components.rememberMusicHaptics
import com.zenkit.music.ui.theme.MusicDesign
import com.zenkit.music.ui.theme.MusicLargeShape
import com.zenkit.music.ui.theme.MusicPillShape
import com.zenkit.music.ui.theme.MusicSmallShape
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun NowPlayingScreen(
    state: PlaybackUiState,
    positionMs: Long,
    lyrics: LyricsUiState,
    customCoverAlbumIds: Set<Long>,
    onClose: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenQueue: () -> Unit,
    onSetSleepTimer: (SleepTimerMode) -> Unit,
    onSetEqualizer: (EqualizerSettings) -> Unit,
    onImportLyrics: () -> Unit,
    onClearLyrics: () -> Unit,
    onRequestCoverPick: (Long) -> Unit,
    onResetCover: (Long) -> Unit,
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
) {
    val track = state.currentTrack ?: return
    val scheme = MaterialTheme.colorScheme
    val haptics = rememberMusicHaptics()
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
    var showCoverSheet by remember { mutableStateOf(false) }
    val duration = state.durationOrTrack
    val targetFraction = (dragFraction ?: TimeFormat.progress(positionMs, duration)).coerceIn(0f, 1f)
    // Glide between 250 ms position ticks while playing; follow the finger 1:1 while dragging.
    val glidingFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 260, easing = LinearEasing),
        label = "progressGlide",
    )
    val sliderFraction = (dragFraction ?: glidingFraction).coerceIn(0f, 1f)
    val displayPosition = if (dragFraction != null) {
        TimeFormat.positionFromProgress(sliderFraction, duration)
    } else {
        if (duration > 0L) positionMs.coerceIn(0L, duration) else positionMs.coerceAtLeast(0L)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            // Swipe up anywhere on the player to pull out the queue. Lyrics mode keeps its own
            // scrolling, so the gesture is only armed while the cover is showing.
            .pointerInput(showLyrics) {
                if (showLyrics) return@pointerInput
                val threshold = 96.dp.toPx()
                var travelled = 0f
                var triggered = false
                detectVerticalDragGestures(
                    onDragStart = {
                        travelled = 0f
                        triggered = false
                    },
                    onVerticalDrag = { _, dragAmount ->
                        if (!triggered) {
                            travelled += dragAmount
                            if (travelled <= -threshold) {
                                triggered = true
                                onOpenQueue()
                            }
                        }
                    },
                    onDragEnd = { travelled = 0f },
                    onDragCancel = { travelled = 0f },
                )
            },
    ) {
        NowPlayingBackdrop(albumId = track.albumId, modifier = Modifier.fillMaxSize())
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundIconButton(
                    glyph = MusicGlyph.ChevronDown,
                    contentDescription = stringResource(R.string.action_close),
                    onClick = onClose,
                    background = Color.Transparent,
                    tint = scheme.onBackground,
                    size = 44.dp,
                    iconSize = 24.dp,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.now_playing),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    AnimatedContent(
                        targetState = track.album,
                        transitionSpec = {
                            (fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 2 }) togetherWith
                                fadeOut(tween(120))
                        },
                        label = "nowPlayingAlbum",
                    ) { album ->
                        Text(
                            text = album,
                            style = MaterialTheme.typography.titleSmall,
                            color = scheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                RoundIconButton(
                    glyph = if (isFavorite) MusicGlyph.HeartFilled else MusicGlyph.Heart,
                    contentDescription = stringResource(
                        if (isFavorite) R.string.cd_unfavorite else R.string.cd_favorite,
                    ),
                    onClick = onToggleFavorite,
                    background = Color.Transparent,
                    tint = if (isFavorite) scheme.primary else scheme.onBackground,
                    size = 44.dp,
                    iconSize = 22.dp,
                )
                RoundIconButton(
                    glyph = MusicGlyph.Queue,
                    contentDescription = stringResource(R.string.cd_queue),
                    onClick = onOpenQueue,
                    background = Color.Transparent,
                    tint = scheme.onBackground,
                    size = 44.dp,
                    iconSize = 22.dp,
                )
            }

            BoxWithConstraints(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                val artSize = minOf(maxWidth, maxHeight).coerceAtMost(340.dp)
                val artShape = RoundedCornerShape(30.dp)
                val shadowColor = scheme.onBackground.copy(alpha = 0.22f)
                AnimatedContent(
                    targetState = showLyrics,
                    transitionSpec = {
                        (fadeIn(tween(260)) + scaleIn(tween(280, easing = FastOutSlowInEasing), initialScale = 0.94f)) togetherWith
                            (fadeOut(tween(180)) + scaleOut(tween(200), targetScale = 1.03f))
                    },
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                    label = "nowPlayingCenter",
                ) { lyricsMode ->
                    if (lyricsMode) {
                        LyricsPanel(
                            trackId = track.id,
                            lyrics = lyrics.lyrics,
                            loading = lyrics.loading,
                            imported = lyrics.imported,
                            positionMs = positionMs,
                            onSeek = onSeek,
                            onImport = onImportLyrics,
                            onClear = onClearLyrics,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            AnimatedContent(
                                targetState = track.albumId,
                                transitionSpec = {
                                    (fadeIn(tween(300)) + scaleIn(tween(320, easing = FastOutSlowInEasing), initialScale = 0.92f)) togetherWith
                                        (fadeOut(tween(200)) + scaleOut(tween(200), targetScale = 1.04f))
                                },
                                label = "nowPlayingCover",
                            ) { albumId ->
                                Box(
                                    modifier = Modifier
                                        .size(artSize)
                                        .shadow(22.dp, artShape, clip = false, ambientColor = shadowColor, spotColor = shadowColor)
                                        .clip(artShape)
                                        .pressClickable(
                                            haptics = haptics,
                                            pressedScale = 0.98f,
                                            onClickLabel = stringResource(R.string.lyrics_title),
                                            onClick = { showLyrics = !showLyrics },
                                        ),
                                ) {
                                    AlbumArt(albumId = albumId, size = artSize, corner = 30.dp, shimmer = true)
                                    if (albumId > 0L) {
                                        RoundIconButton(
                                            glyph = MusicGlyph.Image,
                                            contentDescription = stringResource(R.string.cover_change),
                                            onClick = { showCoverSheet = true },
                                            modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
                                            size = 36.dp,
                                            iconSize = 18.dp,
                                            tint = scheme.onSurface,
                                            background = scheme.surface.copy(alpha = 0.86f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = track,
                transitionSpec = {
                    (fadeIn(tween(220)) + slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 3 }) togetherWith
                        (fadeOut(tween(140)) + slideOutVertically(tween(180)) { -it / 3 })
                },
                label = "nowPlayingMeta",
            ) { current ->
                Column {
                    Text(
                        text = current.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${current.artist} · ${current.album}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))

            Slider(
                value = sliderFraction,
                onValueChange = { dragFraction = it },
                onValueChangeFinished = {
                    val target = dragFraction
                    if (target != null && duration > 0L) {
                        onSeek(TimeFormat.positionFromProgress(target, duration))
                    }
                    dragFraction = null
                },
                valueRange = 0f..1f,
                enabled = duration > 0L,
                colors = SliderDefaults.colors(
                    thumbColor = scheme.primary,
                    activeTrackColor = scheme.primary,
                    inactiveTrackColor = scheme.onSurfaceVariant.copy(alpha = 0.28f),
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                Text(
                    text = TimeFormat.duration(displayPosition),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (dragFraction != null) scheme.primary else scheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = TimeFormat.duration(duration),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val shuffleTint by animateColorAsState(
                    targetValue = if (state.shuffle) scheme.primary else scheme.onSurfaceVariant,
                    animationSpec = tween(220),
                    label = "shuffleTint",
                )
                val shuffleBackground by animateColorAsState(
                    targetValue = if (state.shuffle) scheme.primaryContainer else Color.Transparent,
                    animationSpec = tween(220),
                    label = "shuffleBackground",
                )
                RoundIconButton(
                    glyph = MusicGlyph.Shuffle,
                    contentDescription = stringResource(R.string.cd_shuffle),
                    onClick = onToggleShuffle,
                    tint = shuffleTint,
                    background = shuffleBackground,
                    size = 44.dp,
                    iconSize = 22.dp,
                )
                RoundIconButton(
                    glyph = MusicGlyph.Previous,
                    contentDescription = stringResource(R.string.cd_previous),
                    onClick = onPrevious,
                    size = 56.dp,
                    iconSize = 28.dp,
                    tint = scheme.onBackground,
                    background = Color.Transparent,
                )
                BigPlayButton(isPlaying = state.isPlaying, onClick = onTogglePlay)
                RoundIconButton(
                    glyph = MusicGlyph.Next,
                    contentDescription = stringResource(R.string.cd_next),
                    onClick = onNext,
                    size = 56.dp,
                    iconSize = 28.dp,
                    tint = scheme.onBackground,
                    background = Color.Transparent,
                )
                val repeatActive = state.repeatMode != RepeatMode.OFF
                val repeatTint by animateColorAsState(
                    targetValue = if (repeatActive) scheme.primary else scheme.onSurfaceVariant,
                    animationSpec = tween(220),
                    label = "repeatTint",
                )
                val repeatBackground by animateColorAsState(
                    targetValue = if (repeatActive) scheme.primaryContainer else Color.Transparent,
                    animationSpec = tween(220),
                    label = "repeatBackground",
                )
                RoundIconButton(
                    glyph = if (state.repeatMode == RepeatMode.ONE) MusicGlyph.RepeatOne else MusicGlyph.Repeat,
                    contentDescription = stringResource(R.string.cd_repeat),
                    onClick = onCycleRepeat,
                    tint = repeatTint,
                    background = repeatBackground,
                    size = 44.dp,
                    iconSize = 22.dp,
                )
            }
            Spacer(Modifier.height(10.dp))
            AnimatedContent(
                targetState = modeSummary(state),
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(140)) },
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
                label = "modeSummary",
            ) { summary ->
                Text(
                    text = summary,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(10.dp))
            val sleepTimer = state.sleepTimer
            val timerNow by produceState(initialValue = SystemClock.elapsedRealtime(), key1 = sleepTimer) {
                value = SystemClock.elapsedRealtime()
                while (sleepTimer.isActive) {
                    delay(1_000L)
                    value = SystemClock.elapsedRealtime()
                }
            }
            val sleepRemaining = sleepTimer.remainingMs(timerNow)
            val sleepLabel = when {
                sleepTimer.endOfTrack -> stringResource(R.string.sleep_timer_end_of_track_short)
                sleepRemaining != null -> stringResource(R.string.sleep_timer_remaining, TimeFormat.duration(sleepRemaining))
                else -> stringResource(R.string.sleep_timer_title)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToolPill(
                    text = sleepLabel,
                    glyph = MusicGlyph.Timer,
                    active = sleepTimer.isActive,
                    onClick = { showSleepTimerSheet = true },
                )
                ToolPill(
                    text = stringResource(R.string.equalizer_title),
                    glyph = MusicGlyph.Equalizer,
                    active = state.equalizer.enabled,
                    onClick = { showEqualizerSheet = true },
                )
                ToolPill(
                    text = stringResource(R.string.lyrics_title),
                    glyph = MusicGlyph.Lyrics,
                    active = showLyrics,
                    onClick = { showLyrics = !showLyrics },
                )
            }
            Spacer(Modifier.height(12.dp))
        }

        if (showSleepTimerSheet) {
            SleepTimerSheet(
                timer = state.sleepTimer,
                onSelect = onSetSleepTimer,
                onDismiss = { showSleepTimerSheet = false },
            )
        }
        if (showEqualizerSheet) {
            EqualizerSheet(
                settings = state.equalizer,
                onChange = onSetEqualizer,
                onDismiss = { showEqualizerSheet = false },
            )
        }
        if (showCoverSheet) {
            CoverSheet(
                hasCustom = track.albumId in customCoverAlbumIds,
                onPick = { onRequestCoverPick(track.albumId) },
                onReset = { onResetCover(track.albumId) },
                onDismiss = { showCoverSheet = false },
            )
        }
    }
}

@Composable
private fun BigPlayButton(isPlaying: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptics = rememberMusicHaptics()
    val shadowColor = scheme.primary.copy(alpha = 0.45f)
    Box(
        modifier = Modifier
            .size(76.dp)
            .shadow(14.dp, CircleShape, clip = false, ambientColor = shadowColor, spotColor = shadowColor)
            .clip(CircleShape)
            .pressClickable(
                haptics = haptics,
                pressedScale = 0.9f,
                onClickLabel = stringResource(if (isPlaying) R.string.cd_pause else R.string.cd_play),
                onClick = onClick,
            )
            .background(scheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedPlayPauseGlyph(
            playing = isPlaying,
            modifier = Modifier.size(32.dp),
            tint = scheme.onPrimary,
        )
    }
}

@Composable
private fun modeSummary(state: PlaybackUiState): String {
    val repeatLabel = stringResource(
        when (state.repeatMode) {
            RepeatMode.OFF -> R.string.mode_repeat_off
            RepeatMode.ALL -> R.string.mode_repeat_all
            RepeatMode.ONE -> R.string.mode_repeat_one
        },
    )
    return if (state.shuffle) {
        "${stringResource(R.string.mode_shuffle_on)} · $repeatLabel"
    } else {
        repeatLabel
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(
    state: PlaybackUiState,
    savedQueues: List<SavedQueue>,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
    onSaveQueue: (String) -> Unit,
    onValidateQueueName: (String) -> QueueNameError?,
    onSwitchQueue: (String) -> Unit,
    onDeleteQueue: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var showSaveSheet by remember { mutableStateOf(false) }
    // Play the sheet's exit animation first, then switch the track so the transition never cuts abruptly.
    val hideThenSelect: (Int) -> Unit = { position ->
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            if (!sheetState.isVisible) onSelect(position)
        }
    }
    val hideThenSwitch: (String) -> Unit = { id ->
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            if (!sheetState.isVisible) onSwitchQueue(id)
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = scheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { SheetDragHandle() },
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.queue_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = scheme.onSurface,
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(MusicPillShape)
                        .background(scheme.surfaceVariant)
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = stringResource(R.string.queue_count, state.tracks.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.weight(1f))
                if (state.tracks.isNotEmpty()) {
                    ToolPill(
                        text = stringResource(R.string.queue_save_action),
                        glyph = MusicGlyph.Plus,
                        onClick = { showSaveSheet = true },
                    )
                }
            }
            if (savedQueues.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.queue_saved_title),
                    modifier = Modifier.padding(horizontal = 20.dp).padding(top = 2.dp, bottom = 6.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    savedQueues.forEach { saved ->
                        SavedQueueChip(
                            queue = saved,
                            onClick = { hideThenSwitch(saved.id) },
                            onDelete = { onDeleteQueue(saved.id) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            val queueSize = minOf(state.order.size, state.tracks.size)
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (queueSize == 0) {
                    item(key = "queue-empty") {
                        Text(
                            text = stringResource(R.string.queue_empty),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    items(
                        count = queueSize,
                        key = { position -> "queue-${state.order[position]}" },
                    ) { position ->
                        val track = state.tracks[state.order[position]]
                        val isCurrent = position == state.cursor
                        QueueRow(
                            title = track.title,
                            subtitle = track.artist,
                            albumId = track.albumId,
                            isCurrent = isCurrent,
                            isPlaying = isCurrent && state.isPlaying,
                            canMoveUp = position > 0,
                            canMoveDown = position < queueSize - 1,
                            onClick = { hideThenSelect(position) },
                            onMoveUp = { onMove(position, position - 1) },
                            onMoveDown = { onMove(position, position + 1) },
                            onRemove = { onRemove(position) },
                        )
                    }
                }
            }
        }
    }
    if (showSaveSheet) {
        QueueSaveSheet(
            validate = onValidateQueueName,
            onConfirm = { name ->
                onSaveQueue(name)
                showSaveSheet = false
            },
            onDismiss = { showSaveSheet = false },
        )
    }
}

@Composable
private fun SavedQueueChip(
    queue: SavedQueue,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = MusicDesign.colors
    val haptics = rememberMusicHaptics()
    Row(
        modifier = Modifier
            .clip(MusicPillShape)
            .background(scheme.surface)
            .border(1.dp, colors.cardBorder, MusicPillShape)
            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .clip(MusicPillShape)
                .pressClickable(haptics = haptics, pressedScale = 0.96f, onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MusicIcon(MusicGlyph.Playlist, Modifier.size(15.dp), tint = scheme.primary)
            Spacer(Modifier.width(6.dp))
            Column {
                Text(
                    text = queue.name,
                    modifier = Modifier.widthIn(max = 150.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.queue_saved_count, queue.trackCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(2.dp))
        QueueActionButton(
            glyph = MusicGlyph.Trash,
            contentDescription = stringResource(R.string.queue_saved_delete),
            enabled = true,
            tint = scheme.onSurfaceVariant,
            onClick = onDelete,
        )
    }
}

@Composable
private fun QueueRow(
    title: String,
    subtitle: String,
    albumId: Long,
    isCurrent: Boolean,
    isPlaying: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onClick: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = MusicDesign.colors
    val haptics = rememberMusicHaptics()
    val shape = MusicSmallShape
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isCurrent) scheme.primaryContainer else Color.Transparent)
            .then(if (isCurrent) Modifier.border(1.dp, colors.selectedBorder, shape) else Modifier)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(shape)
                .pressClickable(haptics = haptics, pressedScale = 0.98f, onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AlbumArt(albumId = albumId, size = 44.dp, corner = 12.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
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
            if (isCurrent) {
                Spacer(Modifier.width(6.dp))
                EqualizerBars(
                    playing = isPlaying,
                    modifier = Modifier.size(width = 16.dp, height = 14.dp),
                    tint = scheme.primary,
                )
            }
        }
        Spacer(Modifier.width(4.dp))
        QueueActionButton(
            glyph = MusicGlyph.ArrowUp,
            contentDescription = stringResource(R.string.queue_move_up),
            enabled = canMoveUp,
            onClick = onMoveUp,
        )
        QueueActionButton(
            glyph = MusicGlyph.ArrowDown,
            contentDescription = stringResource(R.string.queue_move_down),
            enabled = canMoveDown,
            onClick = onMoveDown,
        )
        QueueActionButton(
            glyph = MusicGlyph.Trash,
            contentDescription = stringResource(R.string.queue_remove),
            enabled = true,
            tint = scheme.error,
            onClick = onRemove,
        )
    }
}

@Composable
private fun QueueActionButton(
    glyph: MusicGlyph,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = rememberMusicHaptics()
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .pressClickable(
                haptics = haptics,
                enabled = enabled,
                pressedScale = 0.88f,
                onClickLabel = contentDescription,
                onClick = onClick,
            )
            .background(if (enabled) scheme.surfaceVariant else Color.Transparent),
        contentAlignment = Alignment.Center,
    ) {
        MusicIcon(
            glyph = glyph,
            modifier = Modifier.size(14.dp),
            tint = if (enabled) tint else scheme.onSurfaceVariant.copy(alpha = 0.32f),
        )
    }
}

/** Small floating player card shown above the bottom edge of library screens. */
@Composable
fun MiniPlayer(
    state: PlaybackUiState,
    positionMs: Long,
    onOpen: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = state.currentTrack ?: return
    val scheme = MaterialTheme.colorScheme
    val colors = MusicDesign.colors
    val haptics = rememberMusicHaptics()
    val shape = MusicLargeShape
    val rawFraction = TimeFormat.progress(positionMs, state.durationOrTrack).coerceIn(0f, 1f)
    val fraction by animateFloatAsState(
        targetValue = rawFraction,
        animationSpec = tween(durationMillis = 260, easing = LinearEasing),
        label = "miniProgress",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(16.dp, shape, clip = false, ambientColor = colors.miniPlayerShadow, spotColor = colors.miniPlayerShadow)
            .clip(shape)
            .pressClickable(haptics = haptics, pressedScale = 0.985f, onClick = onOpen)
            .background(scheme.surface)
            .border(1.dp, colors.cardBorder, shape),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AlbumArt(albumId = track.albumId, size = 46.dp, corner = 12.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = track,
                        transitionSpec = {
                            (fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 2 }) togetherWith
                                fadeOut(tween(120))
                        },
                        label = "miniTrack",
                    ) { current ->
                        Column {
                            Text(
                                text = current.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(1.dp))
                            Text(
                                text = current.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .pressClickable(
                            haptics = haptics,
                            pressedScale = 0.88f,
                            onClickLabel = stringResource(if (state.isPlaying) R.string.cd_pause else R.string.cd_play),
                            onClick = onTogglePlay,
                        )
                        .background(scheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedPlayPauseGlyph(
                        playing = state.isPlaying,
                        modifier = Modifier.size(18.dp),
                        tint = scheme.primary,
                    )
                }
                Spacer(Modifier.width(2.dp))
                RoundIconButton(
                    glyph = MusicGlyph.Next,
                    contentDescription = stringResource(R.string.cd_next),
                    onClick = onNext,
                    background = Color.Transparent,
                    tint = scheme.onSurface,
                    size = 40.dp,
                    iconSize = 20.dp,
                )
            }
            Box(Modifier.fillMaxWidth().height(3.dp).background(scheme.outlineVariant)) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction)
                        .height(3.dp)
                        .background(scheme.primary),
                )
            }
        }
    }
}
