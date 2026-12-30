package com.zenkit.music.ui

import android.os.SystemClock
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zenkit.music.R
import com.zenkit.music.domain.lyrics.Lyrics
import com.zenkit.music.ui.components.MusicGlyph
import com.zenkit.music.ui.components.MusicIcon
import com.zenkit.music.ui.components.pressClickable
import com.zenkit.music.ui.components.rememberMusicHaptics
import com.zenkit.music.ui.theme.MusicDesign
import com.zenkit.music.ui.theme.MusicPillShape
import com.zenkit.music.ui.theme.MusicSmallShape
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull

/** Auto-follow stays off this long after the reader scrolls the lyrics by hand. */
private const val FOLLOW_PAUSE_MS = 3_000L

/**
 * Lyrics view that occupies the now-playing cover area: empty/loading state, synced scrolling list
 * (tap a line to seek) or plain unsynced text.
 */
@Composable
fun LyricsPanel(
    trackId: Long,
    lyrics: Lyrics?,
    loading: Boolean,
    imported: Boolean,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    onImport: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = rememberMusicHaptics()
    val density = LocalDensity.current
    val activeIndex = if (lyrics != null && lyrics.synced) lyrics.activeLineIndex(positionMs) else -1
    val listState = rememberLazyListState()
    // A manual scroll wins for a moment: auto-follow waits so the reader can look ahead undisturbed.
    val followPausedUntilMs = remember { mutableStateOf(0L) }
    val autoScrolling = remember { mutableStateOf(false) }
    LaunchedEffect(trackId) { followPausedUntilMs.value = 0L }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .collect { scrolling ->
                if (scrolling && !autoScrolling.value) {
                    followPausedUntilMs.value = SystemClock.elapsedRealtime() + FOLLOW_PAUSE_MS
                }
            }
    }
    LaunchedEffect(trackId, lyrics, activeIndex) {
        if (lyrics == null || !lyrics.synced || activeIndex < 0) return@LaunchedEffect
        while (true) {
            val remaining = followPausedUntilMs.value - SystemClock.elapsedRealtime()
            if (remaining <= 0L) break
            delay(remaining.coerceAtMost(FOLLOW_PAUSE_MS))
        }
        val viewport = snapshotFlow { listState.layoutInfo.viewportSize.height }.firstOrNull { it > 0 } ?: return@LaunchedEffect
        val lineBias = with(density) { 24.dp.roundToPx() }
        val offset = -(viewport / 2 - lineBias).coerceAtLeast(0)
        autoScrolling.value = true
        try {
            listState.animateScrollToItem(activeIndex, offset)
        } finally {
            autoScrolling.value = false
        }
    }
    when {
        lyrics != null && !lyrics.isEmpty -> Box(modifier) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 24.dp, bottom = 64.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                itemsIndexed(lyrics.lines) { index, line ->
                    val active = lyrics.synced && index == activeIndex
                    val color = when {
                        !lyrics.synced -> scheme.onBackground.copy(alpha = 0.88f)
                        active -> scheme.primary
                        index < activeIndex -> scheme.onBackground.copy(alpha = 0.52f)
                        else -> scheme.onBackground.copy(alpha = 0.32f)
                    }
                    val base = Modifier.fillMaxWidth()
                    val lineModifier = if (lyrics.synced) {
                        base
                            .clip(MusicSmallShape)
                            .pressClickable(haptics = haptics, pressedScale = 0.98f, onClick = { onSeek(line.timeMs) })
                    } else {
                        base
                    }
                    Text(
                        text = line.text,
                        style = if (active) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = color,
                        textAlign = TextAlign.Center,
                        modifier = lineModifier.padding(horizontal = 8.dp, vertical = 8.dp),
                    )
                }
            }
            Row(
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LyricsActionPill(
                    text = stringResource(R.string.lyrics_import),
                    glyph = MusicGlyph.Folder,
                    onClick = onImport,
                )
                if (imported) {
                    LyricsActionPill(
                        text = stringResource(R.string.lyrics_remove),
                        glyph = MusicGlyph.Trash,
                        onClick = onClear,
                    )
                }
            }
        }
        loading -> Box(modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                color = scheme.primary,
                strokeWidth = 2.5.dp,
            )
        }
        else -> Box(modifier, contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 12.dp),
            ) {
                Box(
                    modifier = Modifier.size(64.dp).clip(CircleShape).background(scheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    MusicIcon(MusicGlyph.Lyrics, Modifier.size(28.dp), tint = scheme.primary)
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.lyrics_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onBackground,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.lyrics_empty_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                PillButton(text = stringResource(R.string.lyrics_import), onClick = onImport, glyph = MusicGlyph.Folder)
            }
        }
    }
}

@Composable
private fun LyricsActionPill(text: String, glyph: MusicGlyph, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val colors = MusicDesign.colors
    val haptics = rememberMusicHaptics()
    Row(
        modifier = Modifier
            .clip(MusicPillShape)
            .pressClickable(haptics = haptics, pressedScale = 0.94f, onClick = onClick)
            .background(scheme.surface.copy(alpha = 0.92f))
            .border(1.dp, colors.cardBorder, MusicPillShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MusicIcon(glyph, Modifier.size(13.dp), tint = scheme.onSurfaceVariant)
        Spacer(Modifier.width(5.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = scheme.onSurface,
            fontWeight = FontWeight.Medium,
        )
    }
}
