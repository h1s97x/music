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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.zenkit.music.R
import com.zenkit.music.domain.playback.Equalizer
import com.zenkit.music.domain.playback.EqualizerCurves
import com.zenkit.music.domain.playback.EqualizerPreset
import com.zenkit.music.domain.playback.EqualizerSettings
import com.zenkit.music.domain.playback.QueueLibrary
import com.zenkit.music.domain.playback.QueueNameError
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
import kotlin.math.roundToInt

private val TabularNumbers = "tnum"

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

private fun equalizerPresetLabelRes(preset: EqualizerPreset): Int = when (preset) {
    EqualizerPreset.FLAT -> R.string.equalizer_preset_flat
    EqualizerPreset.POP -> R.string.equalizer_preset_pop
    EqualizerPreset.ROCK -> R.string.equalizer_preset_rock
    EqualizerPreset.JAZZ -> R.string.equalizer_preset_jazz
    EqualizerPreset.CLASSICAL -> R.string.equalizer_preset_classical
    EqualizerPreset.CUSTOM -> R.string.equalizer_preset_custom
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerSheet(
    settings: EqualizerSettings,
    onChange: (EqualizerSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = MusicDesign.colors
    val haptics = rememberMusicHaptics()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var local by remember(settings) { mutableStateOf(settings) }
    val update: (EqualizerSettings) -> Unit = { next ->
        local = next
        onChange(next)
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.equalizer_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = scheme.onSurface,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(
                            if (local.enabled) R.string.equalizer_enabled_short else R.string.equalizer_disabled_short,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (local.enabled) scheme.primary else scheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = local.enabled,
                    onCheckedChange = { update(Equalizer.setEnabled(local, it)) },
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EqualizerCurves.presets.forEach { preset ->
                    val selected = local.preset == preset
                    Row(
                        modifier = Modifier
                            .clip(MusicPillShape)
                            .pressClickable(
                                haptics = haptics,
                                pressedScale = 0.94f,
                                onClick = { update(Equalizer.selectPreset(local, preset)) },
                            )
                            .background(if (selected) scheme.primary else scheme.surface)
                            .border(1.dp, if (selected) scheme.primary else colors.cardBorder, MusicPillShape)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(equalizerPresetLabelRes(preset)),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) scheme.onPrimary else scheme.onSurface,
                        )
                    }
                }
            }
            if (local.preset == EqualizerPreset.CUSTOM) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.equalizer_preset_custom),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.primary,
                )
            }
            Spacer(Modifier.height(10.dp))
            EqualizerCurves.frequenciesHz.forEachIndexed { index, hz ->
                val level = local.bandLevelsDb.getOrElse(index) { 0 }
                Column(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = EqualizerCurves.formatFrequency(hz),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                        Text(
                            text = EqualizerCurves.formatDb(level),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (local.enabled) scheme.primary else scheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Slider(
                        value = level.toFloat(),
                        onValueChange = { raw -> update(Equalizer.setBand(local, index, raw.roundToInt())) },
                        valueRange = EqualizerCurves.MIN_DB.toFloat()..EqualizerCurves.MAX_DB.toFloat(),
                        steps = EqualizerCurves.MAX_DB - EqualizerCurves.MIN_DB - 1,
                        colors = SliderDefaults.colors(
                            thumbColor = scheme.primary,
                            activeTrackColor = scheme.primary,
                            inactiveTrackColor = scheme.surfaceVariant,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun queueNameErrorText(error: QueueNameError): String = when (error) {
    QueueNameError.EMPTY -> stringResource(R.string.queue_name_empty)
    QueueNameError.DUPLICATE -> stringResource(R.string.queue_name_duplicate)
    QueueNameError.FULL -> stringResource(R.string.queue_name_full, QueueLibrary.MAX_QUEUES)
}

private fun showQueueError(error: QueueNameError?, attempted: Boolean, text: String): Boolean =
    error != null && (attempted || error == QueueNameError.DUPLICATE || error == QueueNameError.FULL || text.isNotEmpty())

/** Names and saves the current playback queue into the saved-queue library. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSaveSheet(
    validate: (String) -> QueueNameError?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = MusicDesign.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var text by remember { mutableStateOf("") }
    var attempted by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val error = validate(text)
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    val attempt = {
        attempted = true
        if (validate(text) == null) onConfirm(QueueLibrary.sanitizeName(text))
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
                text = stringResource(R.string.queue_save_title),
                style = MaterialTheme.typography.titleLarge,
                color = scheme.onSurface,
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MusicPillShape)
                    .background(scheme.surface)
                    .border(
                        1.dp,
                        if (showQueueError(error, attempted, text)) scheme.error else colors.cardBorder,
                        MusicPillShape,
                    )
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = { text = it.take(QueueLibrary.MAX_NAME_LENGTH) },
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
                                    text = stringResource(R.string.queue_save_hint),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                            inner()
                        }
                    },
                )
                Text(
                    text = "${text.length}/${QueueLibrary.MAX_NAME_LENGTH}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularNumbers),
                    color = scheme.onSurfaceVariant,
                )
            }
            if (showQueueError(error, attempted, text) && error != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = queueNameErrorText(error),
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
