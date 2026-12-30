package com.zenkit.music.domain.playback

/** A single physical playlist move: take the item at [from] and place it at final index [to]. */
data class MediaMove(val from: Int, val to: Int)

/**
 * Turns a change of play order into the minimal sequence of [MediaMove]s that reorders the
 * ExoPlayer playlist in place. Both lists are permutations of `0 until size` (natural track
 * indices); the physical playlist is kept equal to the play order so ExoPlayer can advance
 * gaplessly while [PlaybackQueue] stays the single source of truth for ordering.
 */
object QueueOrderSync {
    /**
     * Returns the moves that transform [current] into [target], or null when the two lists are
     * not permutations of the same index range (in which case the caller must rebuild instead).
     * Each move uses the item's final index, matching `Player.moveMediaItem`.
     */
    fun moves(current: List<Int>, target: List<Int>): List<MediaMove>? {
        if (current.size != target.size) return null
        val size = current.size
        val range = (0 until size).toSet()
        if (current.toSet() != range || target.toSet() != range) return null
        if (current == target) return emptyList()
        val working = current.toMutableList()
        val moves = ArrayList<MediaMove>()
        for (position in target.indices) {
            val want = target[position]
            val at = working.indexOf(want)
            if (at != position) {
                moves += MediaMove(at, position)
                working.removeAt(at)
                working.add(position, want)
            }
        }
        return moves
    }
}
