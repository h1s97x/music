package com.zenkit.music.domain.format

import kotlin.math.roundToInt

/** Formats the home-screen widget progress row: elapsed/total time label and a 0..[MAX] value. */
object WidgetProgress {
    const val MAX = 1000

    fun timeLabel(positionMs: Long, durationMs: Long): String {
        val duration = durationMs.coerceAtLeast(0L)
        val position = positionMs.coerceIn(0L, duration)
        return "${TimeFormat.duration(position)} / ${TimeFormat.duration(duration)}"
    }

    fun progressValue(positionMs: Long, durationMs: Long): Int =
        (TimeFormat.progress(positionMs, durationMs) * MAX).roundToInt().coerceIn(0, MAX)
}
