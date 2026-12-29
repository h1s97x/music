package com.zenkit.music.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zenkit.music.R
import com.zenkit.music.domain.playback.SleepTimer
import com.zenkit.music.domain.playback.SleepTimerMode
import com.zenkit.music.domain.playback.SleepTimerState
import com.zenkit.music.ui.components.MusicGlyph
import com.zenkit.music.ui.components.MusicIcon
import com.zenkit.music.ui.components.pressClickable
import com.zenkit.music.ui.components.rememberMusicHaptics
import com.zenkit.music.ui.theme.MusicDesign
import com.zenkit.music.ui.theme.MusicPillShape
import com.zenkit.music.ui.theme.MusicSmallShape
import kotlinx.coroutines.launch

/** Compact pill action used in the now-playing tools row. */
@Composable
internal fun ToolPill(
    text: String,
    glyph: MusicGlyph,
    active: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = MusicDesign.colors
    val haptics = rememberMusicHaptics()
    Row(
        modifier = modifier
            .clip(MusicPillShape)
            .pressClickable(haptics = haptics, pressedScale = 0.94f, onClick = onClick)
            .background(if (active) scheme.primaryContainer else scheme.surface)
            .border(1.dp, if (active) colors.selectedBorder else colors.cardBorder, MusicPillShape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MusicIcon(glyph, Modifier.size(15.dp), tint = if (active) scheme.primary else scheme.onSurfaceVariant)
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (active) scheme.primary else scheme.onSurface,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** Selectable row shared by bottom sheets in the player. */
@Composable
internal fun SheetOptionRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptics = rememberMusicHaptics()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MusicSmallShape)
            .pressClickable(haptics = haptics, pressedScale = 0.98f, onClick = onClick)
            .background(if (selected) scheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(
    timer: SleepTimerState,
    onSelect: (SleepTimerMode) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val hideThenSelect: (SleepTimerMode) -> Unit = { mode ->
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            if (!sheetState.isVisible) {
                onSelect(mode)
                onDismiss()
            }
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
                text = stringResource(R.string.sleep_timer_title),
                style = MaterialTheme.typography.titleLarge,
                color = scheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            SheetOptionRow(
                label = stringResource(R.string.sleep_timer_off),
                selected = !timer.isActive,
                onClick = { hideThenSelect(SleepTimerMode.Off) },
            )
            SleepTimer.presetMinutes.forEach { minutes ->
                SheetOptionRow(
                    label = stringResource(R.string.sleep_timer_minutes, minutes),
                    selected = timer.minutes == minutes && timer.deadlineElapsedMs != null,
                    onClick = { hideThenSelect(SleepTimerMode.AfterMinutes(minutes)) },
                )
            }
            SheetOptionRow(
                label = stringResource(R.string.sleep_timer_end_of_track),
                selected = timer.endOfTrack,
                onClick = { hideThenSelect(SleepTimerMode.EndOfTrack) },
            )
        }
    }
}
