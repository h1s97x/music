package com.zenkit.music.domain.library

import com.zenkit.music.domain.model.Track
import com.zenkit.music.domain.model.TrackDefaults
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LibraryOrganizerTest {

    private fun track(
        id: Long,
        title: String = "歌曲$id",
        artist: String = "歌手$id",
        album: String = "专辑$id",
        albumId: Long = 100L,
        durationMs: Long = 60_000L,
        path: String? = "/storage/emulated/0/Music/a/$id.mp3",
        trackNumber: Int = 0,
        year: Int = 0,
    ) = Track(
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumId = albumId,
        durationMs = durationMs,
        uri = "content://media/external/audio/media/$id",
        path = path,
        trackNumber = trackNumber,
        year = year,
    )

    @Test
    fun organizeEmptyReturnsEmptySnapshot() {
        val snapshot = LibraryOrganizer.organize(emptyList())
        assertTrue(snapshot.isEmpty)
        assertTrue(snapshot.tracks.isEmpty())
        assertTrue(snapshot.albums.isEmpty())
        assertTrue(snapshot.artists.isEmpty())
        assertTrue(snapshot.folders.isEmpty())
    }

    @Test
    fun organizeDedupesTracksByIdKeepingFirst() {
        val snapshot = LibraryOrganizer.organize(
            listOf(track(1, title = "第一版"), track(1, title = "重复版"), track(2)),
        )
        assertEquals(2, snapshot.tracks.size)
        assertEquals("第一版", snapshot.tracks.first { it.id == 1L }.title)
    }

    @Test
    fun tracksWithTrackNumberSortBeforeUnnumbered() {
        val snapshot = LibraryOrganizer.organize(
            listOf(
                track(1, title = "未编号", trackNumber = 0),
                track(2, title = "第二首", trackNumber = 2),
                track(3, title = "第一首", trackNumber = 1),
            ),
        )
        assertEquals(listOf(3L, 2L, 1L), snapshot.tracks.map { it.id })
    }

    @Test
    fun albumsGroupByAlbumIdWithTotalsAndDominantArtist() {
        val snapshot = LibraryOrganizer.organize(
            listOf(
                track(1, artist = "周杰伦", album = "叶惠美", albumId = 77L, durationMs = 100_000L, trackNumber = 2, year = 2003),
                track(2, artist = "周杰伦", album = "叶惠美", albumId = 77L, durationMs = 200_000L, trackNumber = 1),
                track(3, artist = "客串", album = "叶惠美", albumId = 77L, durationMs = 50_000L, trackNumber = 3),
            ),
        )
        val album = snapshot.albums.single()
        assertEquals(77L, album.id)
        assertEquals(77L, album.albumId)
        assertEquals("叶惠美", album.name)
        assertEquals("周杰伦", album.artist)
        assertEquals(2003, album.year)
        assertEquals(3, album.trackCount)
        assertEquals(350_000L, album.durationMs)
        assertEquals(listOf(2L, 1L, 3L), album.tracks.map { it.id })
    }

    @Test
    fun albumsWithoutAlbumIdGroupByNameAndArtistWithSyntheticIds() {
        val snapshot = LibraryOrganizer.organize(
            listOf(
                track(1, artist = "P", album = "X", albumId = 0L),
                track(2, artist = "P", album = "X", albumId = 0L),
                track(3, artist = "Q", album = "X", albumId = 0L),
            ),
        )
        assertEquals(2, snapshot.albums.size)
        val byArtist = snapshot.albums.associateBy { it.artist }
        assertEquals(setOf("P", "Q"), byArtist.keys)
        assertEquals(2, byArtist.getValue("P").trackCount)
        assertEquals(1, byArtist.getValue("Q").trackCount)
        val syntheticIds = snapshot.albums.map { it.id }
        assertTrue(syntheticIds.all { it < 0L })
        assertEquals(syntheticIds.size, syntheticIds.toSet().size)
        assertTrue(snapshot.albums.all { it.albumId == 0L })
    }

    @Test
    fun artistsGroupCaseInsensitively() {
        val snapshot = LibraryOrganizer.organize(
            listOf(
                track(1, artist = "Linkin Park", album = "Meteora", albumId = 5L),
                track(2, artist = "linkin park", album = "Hybrid Theory", albumId = 6L),
                track(3, artist = "Queen", album = "Opera", albumId = 7L),
            ),
        )
        assertEquals(2, snapshot.artists.size)
        val lp = snapshot.artists.first { it.name.equals("linkin park", ignoreCase = true) }
        assertEquals(2, lp.trackCount)
        assertEquals(2, lp.albumCount)
        assertEquals(120_000L, lp.durationMs)
    }

    @Test
    fun artistAlbumsOnlyIncludeOwnTracks() {
        val snapshot = LibraryOrganizer.organize(
            listOf(
                track(1, artist = "A", album = "Split", albumId = 9L, durationMs = 10_000L, trackNumber = 1),
                track(2, artist = "B", album = "Split", albumId = 9L, durationMs = 20_000L, trackNumber = 2),
            ),
        )
        val a = snapshot.artists.first { it.name == "A" }
        val b = snapshot.artists.first { it.name == "B" }
        assertEquals(1, a.albumCount)
        assertEquals(1, b.albumCount)
        assertEquals(1, a.albums.single().trackCount)
        assertEquals(10_000L, a.albums.single().durationMs)
        assertEquals(listOf(1L), a.albums.single().tracks.map { it.id })
        assertEquals(listOf(2L), b.albums.single().tracks.map { it.id })
    }

    @Test
    fun foldersGroupByParentDirectoryAndHandleMissingPaths() {
        val snapshot = LibraryOrganizer.organize(
            listOf(
                track(1, path = "/storage/emulated/0/Music/Jay/a.mp3", trackNumber = 2),
                track(2, path = "/storage/emulated/0/Music/Jay/b.mp3", trackNumber = 1),
                track(3, path = "/storage/emulated/0/Music/Pop/c.mp3"),
                track(4, path = null),
            ),
        )
        assertEquals(3, snapshot.folders.size)
        val jay = snapshot.folders.first { it.name == "Jay" }
        assertEquals("/storage/emulated/0/Music/Jay", jay.path)
        assertEquals(2, jay.trackCount)
        assertEquals(listOf(2L, 1L), jay.tracks.map { it.id })
        val unknown = snapshot.folders.first { it.path.isEmpty() }
        assertEquals(TrackDefaults.UNKNOWN_FOLDER, unknown.name)
        assertEquals(listOf(4L), unknown.tracks.map { it.id })
    }

    @Test
    fun organizedSnapshotMatchesRawTrackCount() {
        val snapshot = LibraryOrganizer.organize(
            listOf(
                track(1, artist = "周杰伦", album = "叶惠美", albumId = 77L, path = "/m/Jay/1.mp3", trackNumber = 1),
                track(2, artist = "周杰伦", album = "七里香", albumId = 78L, path = "/m/Jay/2.mp3", trackNumber = 1),
                track(3, artist = "Adele", album = "25", albumId = 79L, path = "/m/Pop/3.mp3", trackNumber = 1),
            ),
        )
        assertEquals(3, snapshot.tracks.size)
        assertEquals(3, snapshot.albums.size)
        assertEquals(2, snapshot.artists.size)
        assertEquals(2, snapshot.folders.size)
        assertEquals(3, snapshot.albums.sumOf { it.trackCount })
        assertEquals(3, snapshot.artists.sumOf { it.trackCount })
        assertEquals(3, snapshot.folders.sumOf { it.trackCount })
    }

    @Test
    fun albumWithNoYearReportsZero() {
        val snapshot = LibraryOrganizer.organize(listOf(track(1, albumId = 5L, year = 0)))
        assertEquals(0, snapshot.albums.single().year)
        assertNull(snapshot.folders.singleOrNull { it.name.isBlank() })
    }
}
