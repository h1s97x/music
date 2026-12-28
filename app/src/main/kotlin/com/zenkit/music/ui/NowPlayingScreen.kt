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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.music.R
import com.zenkit.music.domain.format.TimeFormat
import com.zenkit.music.domain.playback.PlaybackUiState
import com.zenkit.music.domain.playback.RepeatMode
import com.zenkit.music.ui.components.AlbumArt
import com.zenkit.music.ui.components.MusicGlyph
import com.zenkit.music.ui.components.MusicIcon
import com.zenkit.music.ui.theme.MusicLargeShape
import com.zenkit.music.ui.theme.MusicPillShape

@Composable
fun NowPlayingScreen(
    state: PlaybackUiState,
    positionMs: Long,
    onClose: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenQueue: () -> Unit,
) {
    val track = state.currentTrack ?: return
    val scheme = MaterialTheme.colorScheme
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val duration = state.durationOrTrack
    val sliderFraction = (dragFraction ?: TimeFormat.progress(positionMs, duration)).coerceIn(0f, 1f)
    val displayPosition = if (dragFraction != null) {
        TimeFormat.positionFromProgress(sliderFraction, duration)
    } else {
        if (duration > 0L) positionMs.coerceIn(0L, duration) else positionMs.coerceAtLeast(0L)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        scheme.primaryContainer,
                        scheme.background,
                        scheme.background,
                    ),
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundIconButton(
                    glyph = MusicGlyph.ChevronDown,
                    contentDescription = stringResource(R.string.action_close),
                    onClick = onClose,
                    background = Color.Transparent,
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
                    Text(
                        text = track.album,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                RoundIconButton(
                    glyph = MusicGlyph.Queue,
                    contentDescription = stringResource(R.string.cd_queue),
                    onClick = onOpenQueue,
                    background = Color.Transparent,
                )
            }

            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val artSize = minOf(maxWidth, maxHeight)
                    AlbumArt(albumId = track.albumId, size = artSize, corner = 28.dp)
                }
            }

            Text(
                text = track.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = scheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${track.artist} · ${track.album}",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(12.dp))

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
                    inactiveTrackColor = scheme.outlineVariant,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth()) {
                Text(
                    text = TimeFormat.duration(displayPosition),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = TimeFormat.duration(duration),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                RoundIconButton(
                    glyph = MusicGlyph.Shuffle,
                    contentDescription = stringResource(R.string.cd_shuffle),
                    onClick = onToggleShuffle,
                    tint = if (state.shuffle) scheme.primary else scheme.onSurfaceVariant,
                    background = if (state.shuffle) scheme.primaryContainer else Color.Transparent,
                )
                RoundIconButton(
                    glyph = MusicGlyph.Previous,
                    contentDescription = stringResource(R.string.cd_previous),
                    onClick = onPrevious,
                    size = 52.dp,
                    iconSize = 26.dp,
                    tint = scheme.onBackground,
                    background = Color.Transparent,
                )
                BigPlayButton(isPlaying = state.isPlaying, onClick = onTogglePlay)
                RoundIconButton(
                    glyph = MusicGlyph.Next,
                    contentDescription = stringResource(R.string.cd_next),
                    onClick = onNext,
                    size = 52.dp,
                    iconSize = 26.dp,
                    tint = scheme.onBackground,
                    background = Color.Transparent,
                )
                RoundIconButton(
                    glyph = if (state.repeatMode == RepeatMode.ONE) MusicGlyph.RepeatOne else MusicGlyph.Repeat,
                    contentDescription = stringResource(R.string.cd_repeat),
                    onClick = onCycleRepeat,
                    tint = if (state.repeatMode != RepeatMode.OFF) scheme.primary else scheme.onSurfaceVariant,
                    background = if (state.repeatMode != RepeatMode.OFF) scheme.primaryContainer else Color.Transparent,
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = modeSummary(state),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun BigPlayButton(isPlaying: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(scheme.primary)
            .clickable(
                onClickLabel = stringResource(if (isPlaying) R.string.cd_pause else R.string.cd_play),
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        MusicIcon(
            glyph = if (isPlaying) MusicGlyph.Pause else MusicGlyph.Play,
            modifier = Modifier.size(30.dp),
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
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = scheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.queue_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.queue_count, state.tracks.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            val upcoming = state.upcomingPositions()
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val current = state.currentTrack
                if (current != null) {
                    item(key = "queue-now-label") {
                        QueueSectionLabel(text = stringResource(R.string.queue_now))
                    }
                    item(key = "queue-current") {
                        QueueRow(
                            title = current.title,
                            subtitle = current.artist,
                            albumId = current.albumId,
                            isCurrent = true,
                            onClick = { onSelect(state.cursor) },
                        )
                    }
                }
                if (upcoming.isNotEmpty()) {
                    item(key = "queue-next-label") {
                        QueueSectionLabel(text = stringResource(R.string.queue_up_next))
                    }
                    itemsIndexed(upcoming, key = { _, position -> "queue-$position" }) { _, position ->
                        val track = state.tracks.getOrNull(state.order.getOrNull(position) ?: -1)
                        if (track != null) {
                            QueueRow(
                                title = track.title,
                                subtitle = track.artist,
                                albumId = track.albumId,
                                isCurrent = false,
                                onClick = { onSelect(position) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueSectionLabel(text: String) {
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun QueueRow(
    title: String,
    subtitle: String,
    albumId: Long,
    isCurrent: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isCurrent) scheme.primaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArt(albumId = albumId, size = 40.dp, corner = 8.dp)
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
            Spacer(Modifier.height(1.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isCurrent) {
            MusicIcon(MusicGlyph.MusicNote, Modifier.size(16.dp), tint = scheme.primary)
        }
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
    val fraction = TimeFormat.progress(positionMs, state.durationOrTrack)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(MusicLargeShape)
            .background(scheme.surface)
            .clickable(onClick = onOpen),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AlbumArt(albumId = track.albumId, size = 44.dp, corner = 10.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                RoundIconButton(
                    glyph = if (state.isPlaying) MusicGlyph.Pause else MusicGlyph.Play,
                    contentDescription = stringResource(if (state.isPlaying) R.string.cd_pause else R.string.cd_play),
                    onClick = onTogglePlay,
                    background = scheme.primaryContainer,
                    tint = scheme.primary,
                )
                Spacer(Modifier.width(4.dp))
                RoundIconButton(
                    glyph = MusicGlyph.Next,
                    contentDescription = stringResource(R.string.cd_next),
                    onClick = onNext,
                    background = Color.Transparent,
                    tint = scheme.onSurface,
                )
            }
            Box(Modifier.fillMaxWidth().height(3.dp).background(scheme.outlineVariant)) {
                if (fraction > 0f) {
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
}
