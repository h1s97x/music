package com.zenkit.music.domain.playback

import java.util.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaybackQueueTest {

    private fun create(
        size: Int,
        start: Int = 0,
        shuffle: Boolean = false,
        repeat: RepeatMode = RepeatMode.ALL,
        seed: Long = 42L,
    ) = PlaybackQueue.create(size, start, shuffle, repeat, Random(seed))

    @Test
    fun createNaturalKeepsOrderAndStartCursor() {
        val state = create(size = 4, start = 2)
        assertEquals(listOf(0, 1, 2, 3), state.order)
        assertEquals(2, state.cursor)
        assertEquals(2, state.currentIndex)
        assertFalse(state.shuffle)
        assertEquals(RepeatMode.ALL, state.repeatMode)
    }

    @Test
    fun createClampsStartIndex() {
        assertEquals(2, create(size = 3, start = 99).cursor)
        assertEquals(0, create(size = 3, start = -5).cursor)
    }

    @Test
    fun createWithZeroSizeIsEmpty() {
        val state = create(size = 0, start = 3)
        assertTrue(state.isEmpty)
        assertEquals(0, state.size)
        assertNull(state.currentIndex)
    }

    @Test
    fun createShuffleKeepsStartFirstAndContainsEveryTrackOnce() {
        val state = create(size = 5, start = 3, shuffle = true)
        assertTrue(state.shuffle)
        assertEquals(0, state.cursor)
        assertEquals(3, state.order.first())
        assertEquals(3, state.currentIndex)
        assertEquals((0 until 5).toSet(), state.order.toSet())
        assertEquals(5, state.order.size)
    }

    @Test
    fun nextMovesForwardForManualSkip() {
        val transition = PlaybackQueue.next(create(size = 4, start = 1), auto = false)
        assertEquals(2, transition.state.cursor)
        assertEquals(2, transition.targetIndex)
        assertFalse(transition.ended)
        assertFalse(transition.restart)
    }

    @Test
    fun nextWrapsToStartWithRepeatAll() {
        val transition = PlaybackQueue.next(create(size = 3, start = 2, repeat = RepeatMode.ALL), auto = true)
        assertEquals(0, transition.state.cursor)
        assertEquals(0, transition.targetIndex)
        assertFalse(transition.ended)
    }

    @Test
    fun nextStopsAtEndWithRepeatOff() {
        val transition = PlaybackQueue.next(create(size = 3, start = 2, repeat = RepeatMode.OFF), auto = true)
        assertTrue(transition.ended)
        assertNull(transition.targetIndex)
        assertEquals(2, transition.state.cursor)
    }

    @Test
    fun nextAutoRestartsCurrentWithRepeatOne() {
        val transition = PlaybackQueue.next(create(size = 3, start = 1, repeat = RepeatMode.ONE), auto = true)
        assertTrue(transition.restart)
        assertEquals(1, transition.targetIndex)
        assertEquals(1, transition.state.cursor)
    }

    @Test
    fun nextManualAdvancesEvenWithRepeatOne() {
        val transition = PlaybackQueue.next(create(size = 3, start = 1, repeat = RepeatMode.ONE), auto = false)
        assertEquals(2, transition.state.cursor)
        assertEquals(2, transition.targetIndex)
        assertFalse(transition.restart)
    }

    @Test
    fun nextOnEmptyEndsImmediately() {
        assertTrue(PlaybackQueue.next(PlaybackQueue.empty(), auto = true).ended)
    }

    @Test
    fun nextWrapWithShuffleReshufflesButKeepsPermutation() {
        val state = create(size = 4, start = 0, shuffle = true, repeat = RepeatMode.ALL, seed = 1L).copy(cursor = 3)
        val transition = PlaybackQueue.next(state, auto = true, random = Random(7L))
        val next = transition.state
        assertEquals(0, next.cursor)
        assertEquals((0 until 4).toSet(), next.order.toSet())
        assertEquals(4, next.order.size)
        assertEquals(next.order.first(), transition.targetIndex)
        assertTrue(next.shuffle)
    }

    @Test
    fun previousMovesBack() {
        val transition = PlaybackQueue.previous(create(size = 4, start = 2))
        assertEquals(1, transition.state.cursor)
        assertEquals(1, transition.targetIndex)
        assertFalse(transition.restart)
    }

    @Test
    fun previousAtStartWrapsToLastWithRepeatAll() {
        val state = create(size = 3, start = 0, repeat = RepeatMode.ALL)
        val transition = PlaybackQueue.previous(state)
        assertEquals(2, transition.state.cursor)
        assertEquals(state.order.last(), transition.targetIndex)
    }

    @Test
    fun previousAtStartRestartsWithRepeatOff() {
        val transition = PlaybackQueue.previous(create(size = 3, start = 0, repeat = RepeatMode.OFF))
        assertTrue(transition.restart)
        assertEquals(0, transition.targetIndex)
        assertEquals(0, transition.state.cursor)
    }

    @Test
    fun previousOnEmptyEnds() {
        assertTrue(PlaybackQueue.previous(PlaybackQueue.empty()).ended)
    }

    @Test
    fun jumpToMovesCursorAndRestarts() {
        val transition = PlaybackQueue.jumpTo(create(size = 4, start = 0), orderPosition = 3)
        assertEquals(3, transition.state.cursor)
        assertEquals(3, transition.targetIndex)
        assertTrue(transition.restart)
    }

    @Test
    fun jumpToClampsPosition() {
        val state = create(size = 4, start = 0, shuffle = true)
        val high = PlaybackQueue.jumpTo(state, 99)
        assertEquals(3, high.state.cursor)
        assertEquals(state.order[3], high.targetIndex)
        val low = PlaybackQueue.jumpTo(state, -3)
        assertEquals(0, low.state.cursor)
    }

    @Test
    fun toggleShuffleOnKeepsCurrentTrackFirst() {
        val state = create(size = 5, start = 3)
        val shuffled = PlaybackQueue.toggleShuffle(state, Random(5L))
        assertTrue(shuffled.shuffle)
        assertEquals(0, shuffled.cursor)
        assertEquals(3, shuffled.order.first())
        assertEquals(3, shuffled.currentIndex)
        assertEquals((0 until 5).toSet(), shuffled.order.toSet())
    }

    @Test
    fun toggleShuffleOffRestoresNaturalOrderAtCurrentTrack() {
        val shuffled = PlaybackQueue.toggleShuffle(create(size = 5, start = 3), Random(5L))
        val restored = PlaybackQueue.toggleShuffle(shuffled, Random(5L))
        assertFalse(restored.shuffle)
        assertEquals(listOf(0, 1, 2, 3, 4), restored.order)
        assertEquals(3, restored.cursor)
        assertEquals(3, restored.currentIndex)
    }

    @Test
    fun cycleRepeatModeGoesOffAllOneOff() {
        val off = QueueState(order = listOf(0), repeatMode = RepeatMode.OFF)
        val all = PlaybackQueue.cycleRepeatMode(off)
        assertEquals(RepeatMode.ALL, all.repeatMode)
        val one = PlaybackQueue.cycleRepeatMode(all)
        assertEquals(RepeatMode.ONE, one.repeatMode)
        val back = PlaybackQueue.cycleRepeatMode(one)
        assertEquals(RepeatMode.OFF, back.repeatMode)
    }

    @Test
    fun setRepeatModeOnlyChangesRepeat() {
        val state = create(size = 3, start = 1)
        val updated = PlaybackQueue.setRepeatMode(state, RepeatMode.ONE)
        assertEquals(RepeatMode.ONE, updated.repeatMode)
        assertEquals(state.order, updated.order)
        assertEquals(state.cursor, updated.cursor)
    }

    @Test
    fun upcomingPositionsRepeatAllWrapsFromCurrent() {
        val state = create(size = 4, start = 1, repeat = RepeatMode.ALL)
        // Repeat-all cycles through every entry, including the current one again at the end.
        assertEquals(listOf(2, 3, 0, 1), PlaybackQueue.upcomingPositions(state))
    }

    @Test
    fun upcomingPositionsRepeatOffStopsAtEnd() {
        val state = create(size = 4, start = 2, repeat = RepeatMode.OFF)
        assertEquals(listOf(3), PlaybackQueue.upcomingPositions(state))
        assertEquals(emptyList(), PlaybackQueue.upcomingPositions(state.copy(cursor = 3)))
    }

    @Test
    fun upcomingPositionsIncludeCurrentStartsAtCursor() {
        val state = create(size = 3, start = 1, repeat = RepeatMode.ALL)
        assertEquals(listOf(1, 2, 0), PlaybackQueue.upcomingPositions(state, includeCurrent = true))
    }

    @Test
    fun upcomingPositionsOnEmptyIsEmpty() {
        assertEquals(emptyList(), PlaybackQueue.upcomingPositions(PlaybackQueue.empty()))
    }

    @Test
    fun sanitizeRepairsBadOrderAndCursor() {
        val repaired = PlaybackQueue.sanitize(3, listOf(0, 0, 1), 99, RepeatMode.ONE, shuffle = true)
        assertEquals(listOf(0, 1, 2), repaired.order)
        assertEquals(2, repaired.cursor)
        assertEquals(RepeatMode.ONE, repaired.repeatMode)
        assertTrue(repaired.shuffle)
    }

    @Test
    fun sanitizeKeepsValidPermutation() {
        val kept = PlaybackQueue.sanitize(3, listOf(2, 0, 1), 1, RepeatMode.OFF, shuffle = true)
        assertEquals(listOf(2, 0, 1), kept.order)
        assertEquals(1, kept.cursor)
        assertEquals(0, kept.currentIndex)
    }

    @Test
    fun sanitizeWithZeroSizeReturnsEmpty() {
        val empty = PlaybackQueue.sanitize(0, listOf(1, 2), 4, RepeatMode.ALL, shuffle = false)
        assertTrue(empty.isEmpty)
        assertEquals(0, empty.cursor)
    }

    @Test
    fun previousOnSingleItemRepeatAllStaysAtZero() {
        val state = create(size = 1, repeat = RepeatMode.ALL)
        val transition = PlaybackQueue.previous(state)
        assertEquals(0, transition.state.cursor)
        assertEquals(0, transition.targetIndex)
        assertFalse(transition.restart)
        assertFalse(transition.ended)
    }

    @Test
    fun previousAtStartWithRepeatOneWrapsToLast() {
        val state = create(size = 3, repeat = RepeatMode.ONE)
        val transition = PlaybackQueue.previous(state)
        assertEquals(2, transition.state.cursor)
        assertEquals(2, transition.targetIndex)
        assertFalse(transition.restart)
    }

    @Test
    fun nextManualAtEndWithRepeatOneWrapsToStart() {
        val state = create(size = 3, start = 2, repeat = RepeatMode.ONE)
        val transition = PlaybackQueue.next(state, auto = false)
        assertEquals(0, transition.state.cursor)
        assertEquals(0, transition.targetIndex)
        assertFalse(transition.restart)
        assertFalse(transition.ended)
    }

    @Test
    fun toggleShuffleOnEmptyStateOnlyFlipsFlag() {
        val empty = PlaybackQueue.empty(repeatMode = RepeatMode.OFF, shuffle = false)
        val shuffled = PlaybackQueue.toggleShuffle(empty)
        assertTrue(shuffled.shuffle)
        assertTrue(shuffled.isEmpty)
        assertEquals(RepeatMode.OFF, shuffled.repeatMode)
        val restored = PlaybackQueue.toggleShuffle(shuffled)
        assertFalse(restored.shuffle)
        assertTrue(restored.isEmpty)
    }

    @Test
    fun createShuffleWithSingleTrackKeepsOrder() {
        val state = create(size = 1, start = 0, shuffle = true)
        assertEquals(listOf(0), state.order)
        assertEquals(0, state.cursor)
        assertEquals(0, state.currentIndex)
    }

    @Test
    fun jumpToNegativeAndOverflowClampToEnds() {
        val state = create(size = 3, start = 2)
        val first = PlaybackQueue.jumpTo(state, -5)
        assertEquals(0, first.state.cursor)
        assertEquals(0, first.targetIndex)
        assertTrue(first.restart)
        val last = PlaybackQueue.jumpTo(state, 99)
        assertEquals(2, last.state.cursor)
        assertEquals(2, last.targetIndex)
    }

    @Test
    fun sanitizeRejectsOutOfRangeAndDuplicateEntries() {
        val outOfRange = PlaybackQueue.sanitize(3, listOf(0, 1, 5), 0, RepeatMode.ALL, shuffle = false)
        assertEquals(listOf(0, 1, 2), outOfRange.order)
        val duplicate = PlaybackQueue.sanitize(2, listOf(0, 0), 1, RepeatMode.OFF, shuffle = true)
        assertEquals(listOf(0, 1), duplicate.order)
        assertEquals(1, duplicate.cursor)
    }

    @Test
    fun upcomingPositionsSingleEntryRepeatOffExcludesCurrent() {
        val state = create(size = 1, start = 0, repeat = RepeatMode.OFF)
        assertEquals(emptyList(), PlaybackQueue.upcomingPositions(state))
    }

    @Test
    fun moveReordersEntriesAndKeepsCurrentTrackSelected() {
        val state = QueueState(order = listOf(2, 0, 3, 1), cursor = 1, repeatMode = RepeatMode.ALL, shuffle = true)
        val moved = PlaybackQueue.move(state, fromOrderPosition = 3, toOrderPosition = 0)
        assertEquals(listOf(1, 2, 0, 3), moved.order)
        assertEquals(2, moved.cursor)
        assertEquals(state.currentIndex, moved.currentIndex)
        assertEquals(state.repeatMode, moved.repeatMode)
        assertTrue(moved.shuffle)
    }

    @Test
    fun moveCurrentEntryUpdatesCursor() {
        val state = QueueState(order = listOf(0, 1, 2, 3), cursor = 1)
        val moved = PlaybackQueue.move(state, fromOrderPosition = 1, toOrderPosition = 3)
        assertEquals(listOf(0, 2, 3, 1), moved.order)
        assertEquals(3, moved.cursor)
        assertEquals(1, moved.currentIndex)
    }

    @Test
    fun moveIgnoresInvalidPositionsAndNoOps() {
        val state = create(size = 3, start = 1)
        assertEquals(state, PlaybackQueue.move(state, 0, 0))
        assertEquals(state, PlaybackQueue.move(state, -1, 1))
        assertEquals(state, PlaybackQueue.move(state, 0, 99))
        val empty = PlaybackQueue.empty()
        assertEquals(empty, PlaybackQueue.move(empty, 0, 1))
    }

    @Test
    fun removeBeforeCurrentShiftsCursorAndReindexesOrder() {
        val state = QueueState(order = listOf(2, 0, 3, 1), cursor = 2)
        val removed = PlaybackQueue.removeAt(state, 0)
        assertEquals(listOf(0, 2, 1), removed.order)
        assertEquals(1, removed.cursor)
        // Current track was media index 3 (now re-indexed to 2).
        assertEquals(2, removed.currentIndex)
        assertEquals((0 until 3).toSet(), removed.order.toSet())
    }

    @Test
    fun removeAfterCurrentKeepsCursorAndCurrentTrack() {
        val state = QueueState(order = listOf(2, 0, 3, 1), cursor = 1)
        val removed = PlaybackQueue.removeAt(state, 3)
        assertEquals(listOf(1, 0, 2), removed.order)
        assertEquals(1, removed.cursor)
        assertEquals(0, removed.currentIndex)
        assertEquals((0 until 3).toSet(), removed.order.toSet())
    }

    @Test
    fun removeCurrentAdvancesToNextEntry() {
        val state = QueueState(order = listOf(2, 0, 3, 1), cursor = 1)
        val removed = PlaybackQueue.removeAt(state, 1)
        assertEquals(listOf(1, 2, 0), removed.order)
        assertEquals(1, removed.cursor)
        assertEquals(2, removed.currentIndex)
        assertEquals((0 until 3).toSet(), removed.order.toSet())
    }

    @Test
    fun removeCurrentAtTailFallsBackToPreviousEntry() {
        val state = QueueState(order = listOf(2, 0, 3, 1), cursor = 3)
        val removed = PlaybackQueue.removeAt(state, 3)
        assertEquals(listOf(1, 0, 2), removed.order)
        assertEquals(2, removed.cursor)
        assertEquals(2, removed.currentIndex)
    }

    @Test
    fun removeLastEntryEmptiesQueueButKeepsModes() {
        val state = QueueState(order = listOf(0), cursor = 0, repeatMode = RepeatMode.ONE, shuffle = true)
        val removed = PlaybackQueue.removeAt(state, 0)
        assertTrue(removed.isEmpty)
        assertEquals(0, removed.cursor)
        assertEquals(RepeatMode.ONE, removed.repeatMode)
        assertTrue(removed.shuffle)
    }

    @Test
    fun removeIgnoresOutOfRangePositions() {
        val state = create(size = 2, start = 0)
        assertEquals(state, PlaybackQueue.removeAt(state, -1))
        assertEquals(state, PlaybackQueue.removeAt(state, 2))
        assertEquals(PlaybackQueue.empty(), PlaybackQueue.removeAt(PlaybackQueue.empty(), 0))
    }

    @Test
    fun reshuffleUpcomingKeepsHeadAndResetsCursor() {
        val state = QueueState(order = listOf(2, 0, 1, 3), cursor = 0, shuffle = true)
        val reshuffled = PlaybackQueue.reshuffleUpcoming(state, Random(11L))
        assertEquals(2, reshuffled.order.first())
        assertEquals(0, reshuffled.cursor)
        assertEquals((0 until 4).toSet(), reshuffled.order.toSet())
        assertEquals(4, reshuffled.order.size)
        assertTrue(reshuffled.shuffle)
    }

    @Test
    fun reshuffleUpcomingOnlyReordersTheTail() {
        val state = QueueState(order = listOf(1, 0, 2, 3, 4), cursor = 0, shuffle = true)
        val reshuffled = PlaybackQueue.reshuffleUpcoming(state, Random(3L))
        assertEquals(1, reshuffled.order.first())
        assertEquals(state.order.drop(1).toSet(), reshuffled.order.drop(1).toSet())
    }

    @Test
    fun reshuffleUpcomingWithSingleEntryIsNoOp() {
        val state = QueueState(order = listOf(0), cursor = 0, shuffle = true)
        val reshuffled = PlaybackQueue.reshuffleUpcoming(state, Random(1L))
        assertEquals(listOf(0), reshuffled.order)
        assertEquals(0, reshuffled.cursor)
    }

    @Test
    fun reshuffleUpcomingWithEmptyQueueStaysEmpty() {
        val reshuffled = PlaybackQueue.reshuffleUpcoming(PlaybackQueue.empty(shuffle = true), Random(1L))
        assertTrue(reshuffled.isEmpty)
        assertEquals(0, reshuffled.cursor)
    }
}
