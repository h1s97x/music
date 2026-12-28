package com.zenkit.music.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Small wrapper around view haptics so taps feel consistent across the app. */
class MusicHaptics(private val view: View) {
    fun tap() {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(constant)
    }

    fun tick() {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }
}

@Composable
fun rememberMusicHaptics(): MusicHaptics {
    val view = LocalView.current
    return remember(view) { MusicHaptics(view) }
}

/**
 * Clickable with a soft spring press-scale, ripple and optional haptic tap.
 * Place it right after `clip(shape)` and before `background` / `border` / `padding`, so the
 * press scale covers the card surface and its content together and the ripple stays clipped.
 */
@Composable
fun Modifier.pressClickable(
    haptics: MusicHaptics? = null,
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
    role: Role? = Role.Button,
    onClickLabel: String? = null,
    onClick: () -> Unit,
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 700f),
        label = "pressScale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }.clickable(
        interactionSource = interactionSource,
        indication = ripple(),
        enabled = enabled,
        role = role,
        onClickLabel = onClickLabel,
    ) {
        haptics?.tap()
        onClick()
    }
}

/**
 * Staggered list entrance: fades and slides up once per [key], with a delay based on [index].
 * Items past [maxAnimated] show immediately so fast scrolling never feels laggy.
 */
@Composable
fun Modifier.staggeredAppear(
    index: Int,
    key: Any? = index,
    maxAnimated: Int = 10,
): Modifier {
    val progress = remember(key) { Animatable(if (index >= maxAnimated) 1f else 0f) }
    LaunchedEffect(key) {
        if (index < maxAnimated && progress.value < 1f) {
            delay(index.coerceAtLeast(0) * 28L)
            progress.animateTo(1f, tween(durationMillis = 320, easing = FastOutSlowInEasing))
        }
    }
    return graphicsLayer {
        val value = progress.value
        alpha = value
        translationY = (1f - value) * 28.dp.toPx()
    }
}

/** Diagonal light sweep for loading placeholders and skeletons. */
@Composable
fun ShimmerOverlay(
    modifier: Modifier = Modifier,
    color: Color = Color.White,
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmerProgress",
    )
    val tint = color.copy(alpha = 0.24f)
    Box(
        modifier = modifier.drawBehind {
            val width = size.width
            val height = size.height
            val sweep = width * 0.6f
            val x = -sweep + (width + sweep * 2f) * progress
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, tint, Color.Transparent),
                    start = Offset(x - sweep / 2f, 0f),
                    end = Offset(x + sweep / 2f, height),
                ),
            )
        },
    )
}

/** Three-bar equalizer used as the "now playing" indicator in lists and the mini player. */
@Composable
fun EqualizerBars(
    playing: Boolean,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    val amplitude by animateFloatAsState(
        targetValue = if (playing) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "equalizerAmplitude",
    )
    // The endless phase transition only exists while the bars are audible. A paused row keeps
    // the bars in their idle pose, so the window stops requesting frames and stays cheap.
    if (amplitude > 0f) {
        val transition = rememberInfiniteTransition(label = "equalizer")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(820, easing = LinearEasing), RepeatMode.Restart),
            label = "equalizerPhase",
        )
        Canvas(modifier = modifier) { drawEqualizerBars(phase, amplitude, tint) }
    } else {
        Canvas(modifier = modifier) { drawEqualizerBars(0f, 0f, tint) }
    }
}

private fun DrawScope.drawEqualizerBars(phase: Float, amplitude: Float, tint: Color) {
    val idle = floatArrayOf(0.46f, 0.78f, 0.58f)
    val gap = size.width * 0.14f
    val barWidth = (size.width - gap * 2f) / 3f
    val radius = CornerRadius(barWidth / 2f)
    for (index in 0 until 3) {
        val wave = 0.24f + 0.76f * abs(sin((phase + index * 0.29f) * PI.toFloat() * 2f))
        val level = idle[index] + (wave - idle[index]) * amplitude
        val barHeight = size.height * level
        drawRoundRect(
            color = tint,
            topLeft = Offset(index * (barWidth + gap), size.height - barHeight),
            size = Size(barWidth, barHeight),
            cornerRadius = radius,
        )
    }
}

/** Play/pause icon that cross-fades and scales between states instead of snapping. */
@Composable
fun AnimatedPlayPauseGlyph(
    playing: Boolean,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    AnimatedContent(
        targetState = playing,
        transitionSpec = {
            (fadeIn(tween(160)) + scaleIn(tween(180, easing = FastOutSlowInEasing), initialScale = 0.55f)) togetherWith
                (fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.55f))
        },
        modifier = modifier,
        contentAlignment = Alignment.Center,
        label = "playPauseGlyph",
    ) { isPlaying ->
        MusicIcon(
            glyph = if (isPlaying) MusicGlyph.Pause else MusicGlyph.Play,
            modifier = Modifier.fillMaxSize(),
            tint = tint,
        )
    }
}

/** Soft rounded background used by skeleton rows. */
@Composable
fun SkeletonBlock(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
    color: Color = MaterialTheme.colorScheme.surfaceVariant,
) {
    Box(modifier = modifier.background(color, shape))
}
