package com.zenkit.music.domain.playback

import java.util.Random

enum class RepeatMode { OFF, ALL, ONE }

/**
 * Pure playback-order state.
 * [order] is a permutation of `0 until size` (indices into the queue's track list),
 * [cursor] points into [order].
 */
data class QueueState(
    val order: List<Int> = emptyList(),
    val cursor: Int = 0,
    val repeatMode: RepeatMode = RepeatMode.ALL,
    val shuffle: Boolean = false,
) {
    val size: Int get() = order.size
    val isEmpty: Boolean get() = order.isEmpty()
    val currentIndex: Int? get() = if (isEmpty) null else order.getOrNull(cursor)
    val currentPosition: Int get() = cursor
}

data class QueueTransition(
    val state: QueueState,
    /** Index into the track list that should start playing, or null when nothing changes. */
    val targetIndex: Int? = null,
    /** True when the current track should restart from 0. */
    val restart: Boolean = false,
    /** True when playback reached the end with repeat OFF and should stop. */
    val ended: Boolean = false,
)

object PlaybackQueue {
    fun empty(repeatMode: RepeatMode = RepeatMode.ALL, shuffle: Boolean = false): QueueState =
        QueueState(order = emptyList(), cursor = 0, repeatMode = repeatMode, shuffle = shuffle)

    fun create(
        size: Int,
        startIndex: Int,
        shuffle: Boolean,
        repeatMode: RepeatMode,
        random: Random = Random(),
    ): QueueState {
        if (size <= 0) return empty(repeatMode, shuffle)
        val start = startIndex.coerceIn(0, size - 1)
        val order = if (shuffle) {
            val rest = (0 until size).filter { it != start }.toMutableList()
            java.util.Collections.shuffle(rest, random)
            listOf(start) + rest
        } else {
            (0 until size).toList()
        }
        return QueueState(
            order = order,
            cursor = if (shuffle) 0 else start,
            repeatMode = repeatMode,
            shuffle = shuffle,
        )
    }

    fun setRepeatMode(state: QueueState, mode: RepeatMode): QueueState = state.copy(repeatMode = mode)

    fun cycleRepeatMode(state: QueueState): QueueState = when (state.repeatMode) {
        RepeatMode.OFF -> state.copy(repeatMode = RepeatMode.ALL)
        RepeatMode.ALL -> state.copy(repeatMode = RepeatMode.ONE)
        RepeatMode.ONE -> state.copy(repeatMode = RepeatMode.OFF)
    }

    fun toggleShuffle(state: QueueState, random: Random = Random()): QueueState {
        if (state.isEmpty) return state.copy(shuffle = !state.shuffle)
        val current = state.currentIndex ?: return state.copy(shuffle = !state.shuffle)
        return if (!state.shuffle) {
            val rest = state.order.filter { it != current }.toMutableList()
            java.util.Collections.shuffle(rest, random)
            state.copy(order = listOf(current) + rest, cursor = 0, shuffle = true)
        } else {
            val natural = (0 until state.size).toList()
            state.copy(order = natural, cursor = natural.indexOf(current).coerceAtLeast(0), shuffle = false)
        }
    }

    /**
     * Reshuffles everything after the current entry while keeping it first, used when a shuffled
     * REPEAT_ALL cycle wraps around: the track that just started stays at the head and the rest
     * get a fresh order for the new cycle. The cursor is reset to 0.
     */
    fun reshuffleUpcoming(state: QueueState, random: Random = Random()): QueueState {
        if (state.size <= 1) return state.copy(cursor = 0)
        val rest = state.order.drop(1).toMutableList()
        java.util.Collections.shuffle(rest, random)
        return state.copy(order = listOf(state.order.first()) + rest, cursor = 0)
    }

    /**
     * Moves to the next track. [auto] is true when the current track finished on its own
     * (so REPEAT_ONE replays it), false for an explicit skip.
     */
    fun next(state: QueueState, auto: Boolean, random: Random = Random()): QueueTransition {
        if (state.isEmpty) return QueueTransition(state, ended = true)
        if (auto && state.repeatMode == RepeatMode.ONE) {
            return QueueTransition(state, targetIndex = state.currentIndex, restart = true)
        }
        if (state.cursor < state.size - 1) {
            val nextState = state.copy(cursor = state.cursor + 1)
            return QueueTransition(nextState, targetIndex = nextState.currentIndex)
        }
        return when (state.repeatMode) {
            RepeatMode.OFF -> QueueTransition(state, ended = true)
            RepeatMode.ALL, RepeatMode.ONE -> {
                // With shuffle on, a new cycle reshuffles the rest for variety.
                val nextOrder = if (state.shuffle) {
                    val rest = state.order.toMutableList()
                    java.util.Collections.shuffle(rest, random)
                    rest
                } else {
                    state.order
                }
                val nextState = state.copy(order = nextOrder, cursor = 0)
                QueueTransition(nextState, targetIndex = nextState.currentIndex)
            }
        }
    }

    fun previous(state: QueueState): QueueTransition {
        if (state.isEmpty) return QueueTransition(state, ended = true)
        if (state.cursor > 0) {
            val prevState = state.copy(cursor = state.cursor - 1)
            return QueueTransition(prevState, targetIndex = prevState.currentIndex)
        }
        return if (state.repeatMode == RepeatMode.OFF) {
            QueueTransition(state, targetIndex = state.currentIndex, restart = true)
        } else {
            val prevState = state.copy(cursor = state.size - 1)
            QueueTransition(prevState, targetIndex = prevState.currentIndex)
        }
    }

    fun jumpTo(state: QueueState, orderPosition: Int): QueueTransition {
        if (state.isEmpty) return QueueTransition(state)
        val position = orderPosition.coerceIn(0, state.size - 1)
        val nextState = state.copy(cursor = position)
        return QueueTransition(nextState, targetIndex = nextState.currentIndex, restart = true)
    }

    /** Moves the entry at [fromOrderPosition] to [toOrderPosition], keeping the current track selected. */
    fun move(state: QueueState, fromOrderPosition: Int, toOrderPosition: Int): QueueState {
        if (state.isEmpty) return state
        if (fromOrderPosition !in 0 until state.size || toOrderPosition !in 0 until state.size) return state
        if (fromOrderPosition == toOrderPosition) return state
        val current = state.currentIndex
        val order = state.order.toMutableList()
        val moved = order.removeAt(fromOrderPosition)
        order.add(toOrderPosition, moved)
        val cursor = current?.let { order.indexOf(it) }?.takeIf { it >= 0 } ?: state.cursor.coerceIn(0, order.lastIndex)
        return state.copy(order = order, cursor = cursor)
    }

    /**
     * Removes the entry at [orderPosition] and re-indexes the remaining track indices so [QueueState.order]
     * stays a permutation of `0 until size`. Removing the current entry advances to the next one
     * (or falls back to the new last entry when the tail was removed).
     */
    fun removeAt(state: QueueState, orderPosition: Int): QueueState {
        if (orderPosition !in 0 until state.size) return state
        val removedTrack = state.order[orderPosition]
        val order = state.order.toMutableList().apply { removeAt(orderPosition) }
        if (order.isEmpty()) return empty(state.repeatMode, state.shuffle)
        val reindexed = order.map { if (it > removedTrack) it - 1 else it }
        val cursor = when {
            orderPosition < state.cursor -> state.cursor - 1
            orderPosition == state.cursor -> state.cursor.coerceAtMost(reindexed.lastIndex)
            else -> state.cursor
        }.coerceIn(0, reindexed.lastIndex)
        return state.copy(order = reindexed, cursor = cursor)
    }

    /** Order positions that will play after the current entry (wraps for REPEAT_ALL). */
    fun upcomingPositions(state: QueueState, includeCurrent: Boolean = false): List<Int> {
        if (state.isEmpty) return emptyList()
        val start = if (includeCurrent) state.cursor else state.cursor + 1
        if (state.repeatMode == RepeatMode.ALL || state.repeatMode == RepeatMode.ONE) {
            return (0 until state.size).map { (start + it) % state.size }
        }
        return (start until state.size).toList()
    }

    /** Validates persisted data and repairs anything inconsistent. */
    fun sanitize(
        size: Int,
        order: List<Int>,
        cursor: Int,
        repeatMode: RepeatMode,
        shuffle: Boolean,
    ): QueueState {
        if (size <= 0) return empty(repeatMode, shuffle)
        val validPermutation = order.size == size &&
            order.toSet() == (0 until size).toSet() &&
            order.all { it in 0 until size }
        val safeOrder = if (validPermutation) order else (0 until size).toList()
        val safeCursor = cursor.coerceIn(0, size - 1)
        return QueueState(
            order = safeOrder,
            cursor = safeCursor,
            repeatMode = repeatMode,
            shuffle = shuffle,
        )
    }
}
