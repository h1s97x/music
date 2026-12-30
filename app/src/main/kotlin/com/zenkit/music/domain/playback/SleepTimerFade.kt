package com.zenkit.music.domain.playback

/**
 * Pure volume curve for the final seconds before a sleep timer pauses playback, so the music drifts
 * to silence instead of cutting off mid-word.
 */
object SleepTimerFade {

    /** How long before the deadline the fade starts. */
    const val FADE_WINDOW_MS = 10_000L

    /**
     * Volume multiplier in `0f..1f` for [remainingMs] left on the timer: full volume outside the
     * window and a linear ramp down to silence at the deadline. `null` means no deadline is
     * running (timer off, or "end of track"), so the caller leaves the player volume untouched.
     */
    fun volume(remainingMs: Long?): Float? {
        if (remainingMs == null) return null
        if (remainingMs >= FADE_WINDOW_MS) return 1f
        if (remainingMs <= 0L) return 0f
        return remainingMs.toFloat() / FADE_WINDOW_MS.toFloat()
    }
}
