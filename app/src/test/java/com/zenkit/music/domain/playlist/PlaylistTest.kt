package com.zenkit.music.domain.playlist

import com.zenkit.music.domain.model.Track
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaylistTest {

    private fun track(id: Long, title: String = "T$id") = Track(
        id = id,
        title = title,
        artist = "A",
        album = "B",
        albumId = 1L,
        durationMs = 1_000L,
        uri = "content://media/$id",
        path = "/music/$id.mp3",
        dateAddedSec = 0L,
    )

    @Test
    fun sanitizeTrimsCollapsesWhitespaceAndCapsLength() {
        assertEquals("我的 歌单", PlaylistOps.sanitizeName("  我的   歌单  "))
        assertEquals(PlaylistOps.MAX_NAME_LENGTH, PlaylistOps.sanitizeName("a".repeat(100)).length)
    }

    @Test
    fun nameValidationReportsEmptyAndDuplicate() {
        val lists = listOf(Playlist("a", "通勤"))
        assertEquals(PlaylistNameError.EMPTY, PlaylistOps.nameError("   ", lists))
        assertEquals(PlaylistNameError.DUPLICATE, PlaylistOps.nameError(" 通勤 ", lists))
        assertEquals(PlaylistNameError.DUPLICATE, PlaylistOps.nameError("通勤", lists, ignoreId = "other"))
        assertNull(PlaylistOps.nameError("通勤", lists, ignoreId = "a"))
        assertNull(PlaylistOps.nameError("睡前", lists))
    }

    @Test
    fun createRejectsInvalidNamesAndDedupesTracks() {
        val base = emptyList<Playlist>()
        val created = PlaylistOps.create(base, "id1", " 通勤 ", listOf(2L, 1L, 2L, -3L))
        assertEquals(1, created.size)
        assertEquals(Playlist("id1", "通勤", listOf(2L, 1L)), created.single())
        assertEquals(created, PlaylistOps.create(created, "id2", "通勤"))
        assertEquals(created, PlaylistOps.create(created, "id3", "  "))
    }

    @Test
    fun createRejectsDuplicateId() {
        val created = PlaylistOps.create(emptyList(), "id1", "通勤")
        assertEquals(created, PlaylistOps.create(created, "id1", "睡前"))
        assertEquals(created, PlaylistOps.create(created, " ", "睡前"))
    }

    @Test
    fun renameUpdatesOnlyTargetAndValidates() {
        val lists = listOf(Playlist("a", "一"), Playlist("b", "二"))
        val renamed = PlaylistOps.rename(lists, "a", "  三  ")
        assertEquals("三", renamed.first { it.id == "a" }.name)
        assertEquals("二", renamed.first { it.id == "b" }.name)
        assertEquals(lists, PlaylistOps.rename(lists, "a", "二"))
        assertEquals(lists, PlaylistOps.rename(lists, "a", ""))
        assertEquals(lists, PlaylistOps.rename(lists, "missing", "四"))
    }

    @Test
    fun deleteRemovesPlaylist() {
        val lists = listOf(Playlist("a", "一"), Playlist("b", "二"))
        assertEquals(listOf("b"), PlaylistOps.delete(lists, "a").map { it.id })
        assertEquals(lists, PlaylistOps.delete(lists, "missing"))
    }

    @Test
    fun addTracksAppendsNewOnlyAndPreservesOrder() {
        val lists = listOf(Playlist("a", "一", listOf(3L, 1L)), Playlist("b", "二"))
        val updated = PlaylistOps.addTracks(lists, "a", listOf(1L, 4L, 3L, 5L, 0L, -1L))
        assertEquals(listOf(3L, 1L, 4L, 5L), updated.first { it.id == "a" }.trackIds)
        assertEquals(emptyList(), updated.first { it.id == "b" }.trackIds)
    }

    @Test
    fun removeTrackKeepsOtherEntries() {
        val lists = listOf(Playlist("a", "一", listOf(3L, 1L, 4L)))
        val updated = PlaylistOps.removeTrack(lists, "a", 1L)
        assertEquals(listOf(3L, 4L), updated.single().trackIds)
        assertEquals(lists, PlaylistOps.removeTrack(lists, "a", 99L))
        assertEquals(lists, PlaylistOps.removeTrack(lists, "missing", 1L))
    }

    @Test
    fun resolveTracksKeepsPlaylistOrderAndSkipsMissing() {
        val tracks = listOf(track(1L), track(2L), track(3L))
        assertEquals(listOf(3L, 1L), PlaylistOps.resolveTracks(listOf(3L, 9L, 1L), tracks).map { it.id })
        assertEquals(emptyList(), PlaylistOps.resolveTracks(emptyList(), tracks))
        assertEquals(emptyList(), PlaylistOps.resolveTracks(listOf(1L), emptyList()))
    }

    @Test
    fun codecRoundTripPreservesSpecialCharacters() {
        val lists = listOf(
            Playlist("id-1", "通勤 | 30%"),
            Playlist("id-2", "line\\break", listOf(5L, 7L, 5L)),
        )
        val encoded = PlaylistCodec.encode(lists)
        val decoded = PlaylistCodec.decode(encoded)
        assertEquals("通勤 | 30%", decoded.first().name)
        assertEquals(listOf(5L, 7L), decoded.last().trackIds)
        assertEquals(2, decoded.size)
    }

    @Test
    fun codecHandlesEmptyAndGarbage() {
        assertEquals("", PlaylistCodec.encode(emptyList()))
        assertEquals(emptyList(), PlaylistCodec.decode(null))
        assertEquals(emptyList(), PlaylistCodec.decode(""))
        assertEquals(emptyList(), PlaylistCodec.decode("not a playlist"))
        assertEquals(emptyList(), PlaylistCodec.decode("v1\nbadline\n|missing-id"))
    }

    @Test
    fun codecSkipsDuplicateIdsAndMalformedTrackIds() {
        val raw = "v1\nid1|first|1,2,x,0,-4\nid1|dup|3\nid2|second|oops"
        val decoded = PlaylistCodec.decode(raw)
        assertEquals(2, decoded.size)
        assertEquals(listOf(1L, 2L), decoded[0].trackIds)
        assertTrue(decoded[1].trackIds.isEmpty())
        assertNotNull(decoded.firstOrNull { it.name == "second" })
    }
}
