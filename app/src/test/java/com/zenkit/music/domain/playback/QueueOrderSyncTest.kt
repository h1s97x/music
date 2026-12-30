package com.zenkit.music.domain.playback

import java.util.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QueueOrderSyncTest {

    /** Mirrors Player.moveMediaItem: the moved item lands at its final index [MediaMove.to]. */
    private fun apply(order: List<Int>, moves: List<MediaMove>): List<Int> {
        val list = order.toMutableList()
        for (move in moves) {
            val item = list.removeAt(move.from)
            list.add(move.to, item)
        }
        return list
    }

    @Test
    fun identicalOrderNeedsNoMoves() {
        assertEquals(emptyList(), QueueOrderSync.moves(listOf(0, 1, 2), listOf(0, 1, 2)))
    }

    @Test
    fun differentSizesReturnNull() {
        assertNull(QueueOrderSync.moves(listOf(0, 1), listOf(0, 1, 2)))
    }

    @Test
    fun nonPermutationsReturnNull() {
        assertNull(QueueOrderSync.moves(listOf(0, 0, 1), listOf(0, 1, 2)))
        assertNull(QueueOrderSync.moves(listOf(0, 1, 2), listOf(0, 1, 3)))
    }

    @Test
    fun emptyOrdersReturnNoMoves() {
        assertEquals(emptyList(), QueueOrderSync.moves(emptyList(), emptyList()))
    }

    @Test
    fun singleSwapReordersInPlace() {
        val moves = QueueOrderSync.moves(listOf(0, 1, 2), listOf(1, 0, 2))!!
        assertEquals(listOf(1, 0, 2), apply(listOf(0, 1, 2), moves))
    }

    @Test
    fun reversalReordersInPlace() {
        val current = listOf(0, 1, 2, 3)
        val target = listOf(3, 2, 1, 0)
        val moves = QueueOrderSync.moves(current, target)!!
        assertEquals(target, apply(current, moves))
    }

    @Test
    fun moveUsesFinalIndexNotInsertBefore() {
        // Moving the last item to the front: from=3, to=0 (final index semantics).
        val moves = QueueOrderSync.moves(listOf(0, 1, 2, 3), listOf(3, 0, 1, 2))!!
        assertEquals(listOf(MediaMove(3, 0)), moves)
        assertEquals(listOf(3, 0, 1, 2), apply(listOf(0, 1, 2, 3), moves))
    }

    @Test
    fun randomPermutationsAlwaysReproduceTarget() {
        val random = Random(7L)
        repeat(200) {
            val size = 1 + random.nextInt(12)
            val current = (0 until size).shuffled(random)
            val target = (0 until size).shuffled(random)
            val moves = QueueOrderSync.moves(current, target)
            assertTrue(moves != null)
            assertEquals(target, apply(current, moves))
        }
    }

    @Test
    fun keepingHeadFixedOnlyMovesTheTail() {
        val current = listOf(2, 0, 1, 3)
        val target = listOf(2, 3, 1, 0)
        val moves = QueueOrderSync.moves(current, target)!!
        assertTrue(moves.all { it.from >= 1 && it.to >= 1 })
        assertEquals(target, apply(current, moves))
    }
}
