package com.zenkit.music.domain.playlist

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlaylistMigrationTest {

    @Test
    fun mergeImportsLegacyPlaylistsAfterExistingOnes() {
        val existing = listOf(Playlist("a", "通勤", listOf(1L)))
        val legacy = listOf(Playlist("b", "睡前", listOf(2L, 3L)))
        val merged = PlaylistMigration.merge(legacy, existing)
        assertEquals(listOf("a", "b"), merged.map { it.id })
        assertEquals(listOf(2L, 3L), merged.last().trackIds)
    }

    @Test
    fun mergeSkipsKnownIds() {
        val existing = listOf(Playlist("a", "通勤", listOf(1L)))
        val merged = PlaylistMigration.merge(listOf(Playlist("a", "旧名字", listOf(9L))), existing)
        assertEquals(existing, merged)
    }

    @Test
    fun mergeSkipsBlankIds() {
        val merged = PlaylistMigration.merge(listOf(Playlist(" ", "无 id")), emptyList())
        assertTrue(merged.isEmpty())
    }

    @Test
    fun mergeRenamesCollidingNames() {
        val existing = listOf(Playlist("a", "通勤"))
        val merged = PlaylistMigration.merge(listOf(Playlist("b", " 通勤 "), Playlist("c", "通勤")), existing)
        assertEquals(listOf("通勤", "通勤 (2)", "通勤 (3)"), merged.map { it.name })
    }

    @Test
    fun mergeKeepsRenamedNameWithinLengthLimit() {
        val longName = "x".repeat(PlaylistOps.MAX_NAME_LENGTH)
        val merged = PlaylistMigration.merge(
            listOf(Playlist("b", longName), Playlist("c", longName)),
            listOf(Playlist("a", longName)),
        )
        assertEquals(3, merged.size)
        merged.forEach { assertTrue(it.name.length <= PlaylistOps.MAX_NAME_LENGTH) }
        assertEquals(3, merged.map { it.name }.distinct().size)
    }

    @Test
    fun mergeFallsBackForBlankNames() {
        val merged = PlaylistMigration.merge(listOf(Playlist("b", "   ")), emptyList())
        assertEquals("歌单", merged.single().name)
    }

    @Test
    fun mergeCleansTrackIds() {
        val merged = PlaylistMigration.merge(listOf(Playlist("b", "睡前", listOf(1L, 0L, -2L, 1L))), emptyList())
        assertEquals(listOf(1L), merged.single().trackIds)
    }

    @Test
    fun mergeWithoutLegacyKeepsExisting() {
        val existing = listOf(Playlist("a", "通勤"))
        assertEquals(existing, PlaylistMigration.merge(emptyList(), existing))
    }

    @Test
    fun moveTrackReordersInsideOnePlaylist() {
        val lists = listOf(Playlist("a", "一", listOf(1L, 2L, 3L)), Playlist("b", "二", listOf(9L)))
        val moved = PlaylistOps.moveTrack(lists, "a", 0, 2)
        assertEquals(listOf(2L, 3L, 1L), moved.first { it.id == "a" }.trackIds)
        assertEquals(listOf(9L), moved.first { it.id == "b" }.trackIds)
        assertEquals(listOf(1L, 3L, 2L), PlaylistOps.moveTrack(lists, "a", 2, 1).first().trackIds)
    }

    @Test
    fun moveTrackIgnoresInvalidMoves() {
        val lists = listOf(Playlist("a", "一", listOf(1L, 2L)))
        assertEquals(lists, PlaylistOps.moveTrack(lists, "a", 0, 0))
        assertEquals(lists, PlaylistOps.moveTrack(lists, "a", -1, 1))
        assertEquals(lists, PlaylistOps.moveTrack(lists, "a", 0, 5))
        assertEquals(lists, PlaylistOps.moveTrack(lists, "missing", 0, 1))
        val empty = listOf(Playlist("a", "一"))
        assertEquals(empty, PlaylistOps.moveTrack(empty, "a", 0, 0))
    }
}
