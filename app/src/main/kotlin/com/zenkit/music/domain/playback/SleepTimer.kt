package com.zenkit.music.domain.playback

/** User-selectable sleep timer mode. Deadlines use `SystemClock.elapsedRealtime()` milliseconds. */
sealed interface SleepTimerMode {
    data object Off : SleepTimerMode
    data class AfterMinutes(val minutes: Int) : SleepTimerMode
    data object EndOfTrack : SleepTimerMode
}

/**
 * Snapshot of the active sleep timer. [minutes] keeps the chosen preset so the UI can mark the
 * selected row without guessing from the remaining time.
 */
data class SleepTimerState(
    val deadlineElapsedMs: Long? = null,
    val endOfTrack: Boolean = false,
    val minutes: Int? = null,
) {
    val isActive: Boolean get() = deadlineElapsedMs != null || endOfTrack

    fun remainingMs(nowElapsedMs: Long): Long? =
        deadlineElapsedMs?.let { (it - nowElapsedMs).coerceAtLeast(0L) }

    fun isExpired(nowElapsedMs: Long): Boolean =
        deadlineElapsedMs?.let { nowElapsedMs >= it } ?: false
}

/** Pure sleep timer rules so deadline math can be verified on the JVM. */
object SleepTimer {
    val presetMinutes: List<Int> = listOf(5, 10, 15, 30, 60)

    fun start(mode: SleepTimerMode, nowElapsedMs: Long): SleepTimerState = when (mode) {
        SleepTimerMode.Off -> SleepTimerState()
        SleepTimerMode.EndOfTrack -> SleepTimerState(endOfTrack = true)
        is SleepTimerMode.AfterMinutes -> {
            val minutes = mode.minutes.coerceAtLeast(1)
            SleepTimerState(
                deadlineElapsedMs = nowElapsedMs + minutes * MINUTE_MS,
                minutes = minutes,
            )
        }
    }

    fun clear(): SleepTimerState = SleepTimerState()

    private const val MINUTE_MS = 60_000L
}
