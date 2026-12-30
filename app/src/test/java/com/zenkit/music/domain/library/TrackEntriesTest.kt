package com.zenkit.music.domain.library

import com.zenkit.music.domain.model.Track
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TrackEntriesTest {

    private fun track(id: Long, title: String = "T$id") = Track(
        id = id,
        title = title,
        artist = "A",
        album = "B",
        albumId = 10L + id,
        durationMs = 1_000L,
        uri = "content://media/external/audio/media/$id",
        path = "/music/$id.mp3",
    )

    @Test
    fun snapshotKeepsDisplayMetadata() {
        val stored = TrackEntries.snapshot(track(7L, "晴天"))
        assertEquals(
            StoredTrack(
                mediaId = 7L,
                title = "晴天",
                artist = "A",
                album = "B",
                albumId = 17L,
                durationMs = 1_000L,
                path = "/music/7.mp3",
            ),
            stored,
        )
    }

    @Test
    fun snapshotToleratesMissingPath() {
        val stored = TrackEntries.snapshot(track(1L).copy(path = null))
        assertEquals("", stored.path)
    }

    @Test
    fun resolvePrefersLiveTracks() {
        val entries = TrackEntries.resolve(listOf(1L, 2L), listOf(track(1L), track(2L)), emptyList())
        assertEquals(listOf(1L, 2L), entries.map { it.track.id })
        assertTrue(entries.all { it.available })
    }

    @Test
    fun resolveKeepsRecordForMissingFile() {
        val stored = TrackEntries.snapshot(track(2L, "消失的歌"))
        val entries = TrackEntries.resolve(listOf(1L, 2L), listOf(track(1L)), listOf(stored))
        assertEquals(listOf(1L, 2L), entries.map { it.track.id })
        assertTrue(entries[0].available)
        assertFalse(entries[1].available)
        assertEquals("消失的歌", entries[1].track.title)
        assertEquals("/music/2.mp3", entries[1].track.path)
        assertEquals("", entries[1].track.uri)
    }

    @Test
    fun resolveDropsIdsWithoutAnyRecord() {
        val entries = TrackEntries.resolve(listOf(1L, 9L), listOf(track(1L)), emptyList())
        assertEquals(listOf(1L), entries.map { it.track.id })
    }

    @Test
    fun resolveKeepsOrderAndSkipsDuplicates() {
        val stored = TrackEntries.snapshot(track(3L))
        val entries = TrackEntries.resolve(listOf(3L, 1L, 3L), listOf(track(1L)), listOf(stored))
        assertEquals(listOf(3L, 1L), entries.map { it.track.id })
        assertEquals(listOf(false, true), entries.map { it.available })
    }

    @Test
    fun resolveWithoutIdsReturnsEmpty() {
        assertTrue(TrackEntries.resolve(emptyList(), listOf(track(1L)), listOf(TrackEntries.snapshot(track(2L)))).isEmpty())
    }

    @Test
    fun availableDropsMissingEntries() {
        val stored = TrackEntries.snapshot(track(2L))
        val entries = TrackEntries.resolve(listOf(1L, 2L), listOf(track(1L)), listOf(stored))
        assertEquals(listOf(1L), TrackEntries.available(entries).map { it.id })
    }

    @Test
    fun placeholderWithoutPathStaysNull() {
        val placeholder = TrackEntries.placeholder(
            StoredTrack(mediaId = 5L, title = "t", artist = "a", album = "b", albumId = 0L, durationMs = 0L, path = ""),
        )
        assertEquals(null, placeholder.path)
        assertEquals(5L, placeholder.id)
    }
}
