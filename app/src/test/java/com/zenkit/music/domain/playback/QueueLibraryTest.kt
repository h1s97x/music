package com.zenkit.music.domain.playback

import com.zenkit.music.domain.model.Track
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QueueLibraryTest {

    private fun track(id: Long, title: String = "歌曲$id") = Track(
        id = id,
        title = title,
        artist = "歌手$id",
        album = "专辑$id",
        albumId = 100L + id,
        durationMs = 200_000L + id,
        uri = "content://media/external/audio/media/$id",
        path = "/storage/emulated/0/Music/track$id.mp3",
        trackNumber = id.toInt(),
        year = 2020,
        dateAddedSec = 1_700_000_000L + id,
        mimeType = "audio/mpeg",
        displayName = "track$id.mp3",
    )

    private fun snapshot(vararg ids: Long) = PlaybackSnapshot(
        tracks = ids.map { track(it) },
        order = ids.indices.toList(),
        cursor = 0,
        positionMs = 1000L,
        repeatMode = RepeatMode.ALL,
        shuffle = false,
    )

    private fun saved(id: String, name: String, vararg trackIds: Long, savedAtMs: Long = 0L) =
        SavedQueue(id, name, snapshot(*trackIds), savedAtMs)

    @Test
    fun sanitizeNameTrimsCollapsesAndCaps() {
        assertEquals("a b", QueueLibrary.sanitizeName("  a   b  "))
        assertEquals("x".repeat(QueueLibrary.MAX_NAME_LENGTH), QueueLibrary.sanitizeName("x".repeat(60)))
        assertEquals("", QueueLibrary.sanitizeName("   "))
    }

    @Test
    fun nameErrorEmptyForBlank() {
        assertEquals(QueueNameError.EMPTY, QueueLibrary.nameError("  ", emptyList()))
    }

    @Test
    fun nameErrorDuplicateIsCaseInsensitive() {
        val queues = listOf(saved("1", "Road Trip", 1L))
        assertEquals(QueueNameError.DUPLICATE, QueueLibrary.nameError("road trip", queues))
    }

    @Test
    fun nameErrorFullAtCapacity() {
        val queues = (1..QueueLibrary.MAX_QUEUES).map { saved("id$it", "队列$it", it.toLong()) }
        assertEquals(QueueNameError.FULL, QueueLibrary.nameError("新队列", queues))
    }

    @Test
    fun nameErrorNullWhenValid() {
        assertNull(QueueLibrary.nameError("通勤", listOf(saved("1", "Road Trip", 1L))))
    }

    @Test
    fun addInsertsNewestFirst() {
        val first = QueueLibrary.add(emptyList(), "a", "甲", snapshot(1L), 10L)
        val second = QueueLibrary.add(first, "b", "乙", snapshot(2L), 20L)
        assertEquals(listOf("b", "a"), second.map { it.id })
        assertEquals("乙", second.first().name)
    }

    @Test
    fun addRejectsBlankIdDuplicateIdEmptySnapshotAndBadName() {
        val base = listOf(saved("a", "甲", 1L))
        assertEquals(base, QueueLibrary.add(base, " ", "乙", snapshot(2L), 0L))
        assertEquals(base, QueueLibrary.add(base, "a", "乙", snapshot(2L), 0L))
        assertEquals(base, QueueLibrary.add(base, "b", "乙", PlaybackSnapshot.EMPTY, 0L))
        assertEquals(base, QueueLibrary.add(base, "b", "甲", snapshot(2L), 0L))
        assertEquals(base, QueueLibrary.add(base, "b", "  ", snapshot(2L), 0L))
    }

    @Test
    fun addStaysAtCapacityOnceFull() {
        var queues = emptyList<SavedQueue>()
        for (i in 1..(QueueLibrary.MAX_QUEUES + 3)) {
            queues = QueueLibrary.add(queues, "id$i", "队列$i", snapshot(i.toLong()), i.toLong())
        }
        assertEquals(QueueLibrary.MAX_QUEUES, queues.size)
        assertEquals("id${QueueLibrary.MAX_QUEUES}", queues.first().id)
        assertEquals("id1", queues.last().id)
    }

    @Test
    fun removeAndFind() {
        val queues = listOf(saved("a", "甲", 1L), saved("b", "乙", 2L))
        assertEquals(listOf("b"), QueueLibrary.remove(queues, "a").map { it.id })
        assertEquals("b", QueueLibrary.find(queues, "b")?.id)
        assertNull(QueueLibrary.find(queues, "zzz"))
        assertEquals(queues, QueueLibrary.remove(queues, "zzz"))
    }

    @Test
    fun snapshotOfRepairsOrderAndClampsPosition() {
        val state = PlaybackUiState(
            tracks = listOf(track(1), track(2)),
            order = listOf(0, 0),
            cursor = 99,
            repeatMode = RepeatMode.ONE,
            shuffle = true,
        )
        val snap = QueueLibrary.snapshotOf(state, -50L)
        assertEquals(listOf(0, 1), snap.order)
        assertEquals(1, snap.cursor)
        assertEquals(0L, snap.positionMs)
        assertEquals(RepeatMode.ONE, snap.repeatMode)
        assertTrue(snap.shuffle)
    }

    @Test
    fun encodeEmptyReturnsEmptyString() {
        assertEquals("", QueueLibraryCodec.encode(emptyList()))
        assertEquals("", QueueLibraryCodec.encode(listOf(saved("a", "甲"))))
    }

    @Test
    fun roundTripPreservesEntries() {
        val queues = listOf(
            saved("a", "通勤", 1L, 2L, savedAtMs = 111L),
            saved("b", "Road Trip", 3L, savedAtMs = 222L),
        )
        assertEquals(queues, QueueLibraryCodec.decode(QueueLibraryCodec.encode(queues)))
    }

    @Test
    fun escapedNamesSurviveRoundTrip() {
        val tricky = "A\tB\nC\\D"
        val queues = listOf(saved("a", tricky, 1L, savedAtMs = 5L))
        val decoded = QueueLibraryCodec.decode(QueueLibraryCodec.encode(queues))
        assertEquals(tricky, decoded.single().name)
    }

    @Test
    fun decodeNullOrBlankOrUnknownVersionReturnsEmpty() {
        assertTrue(QueueLibraryCodec.decode(null).isEmpty())
        assertTrue(QueueLibraryCodec.decode("").isEmpty())
        assertTrue(QueueLibraryCodec.decode("music-queues-v999\n").isEmpty())
        assertTrue(QueueLibraryCodec.decode("garbage").isEmpty())
    }

    @Test
    fun decodeSkipsCorruptEntryKeepsValid() {
        val good = QueueLibraryCodec.encode(listOf(saved("a", "甲", 1L, savedAtMs = 1L)))
        val corrupt = good + "entry\tb\t乙\t2\tnotanumber\n"
        assertEquals(listOf("a"), QueueLibraryCodec.decode(corrupt).map { it.id })
    }

    @Test
    fun decodeDedupesById() {
        val queues = listOf(saved("a", "甲", 1L), saved("a", "乙", 2L))
        val decoded = QueueLibraryCodec.decode(QueueLibraryCodec.encode(queues))
        assertEquals(1, decoded.size)
        assertEquals("甲", decoded.single().name)
    }

    @Test
    fun decodeCapsAtMaxQueues() {
        val queues = (1..(QueueLibrary.MAX_QUEUES + 2)).map { saved("id$it", "队列$it", it.toLong()) }
        assertEquals(QueueLibrary.MAX_QUEUES, QueueLibraryCodec.decode(QueueLibraryCodec.encode(queues)).size)
    }

    @Test
    fun decodeToleratesCrlfAndTrailingBlankLines() {
        val encoded = QueueLibraryCodec.encode(listOf(saved("a", "甲", 1L, savedAtMs = 7L)))
        val decoded = QueueLibraryCodec.decode(encoded.replace("\n", "\r\n") + "\r\n\r\n")
        assertEquals(1, decoded.size)
        assertEquals(7L, decoded.single().savedAtMs)
    }
}
