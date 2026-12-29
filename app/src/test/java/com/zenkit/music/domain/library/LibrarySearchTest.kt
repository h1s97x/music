package com.zenkit.music.domain.library

import com.zenkit.music.domain.model.Track
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LibrarySearchTest {

    private fun track(
        id: Long,
        title: String,
        artist: String,
        album: String,
        path: String? = null,
        displayName: String? = null,
        albumId: Long = 100L + id,
    ) = Track(
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumId = albumId,
        durationMs = 180_000L,
        uri = "content://media/external/audio/media/$id",
        path = path,
        displayName = displayName,
    )

    private val tracks = listOf(
        track(1, "晴天", "周杰伦", "叶惠美", path = "/storage/Music/Jay/晴天.flac", displayName = "晴天.flac"),
        track(2, "Hello World", "Adele", "25", path = "/storage/Music/Pop/hello.mp3", displayName = "hello.mp3"),
        track(3, "Bohemian Rhapsody", "Queen", "A Night at the Opera", path = null, displayName = null),
    )

    private val snapshot = LibraryOrganizer.organize(tracks)

    @Test
    fun tokenizeTrimsAndLowercases() {
        assertEquals(emptyList(), LibrarySearch.tokenize("   "))
        assertEquals(listOf("周杰伦", "晴天"), LibrarySearch.tokenize("  周杰伦　晴天 "))
        assertEquals(listOf("hello", "world"), LibrarySearch.tokenize("HELLO\tWorld"))
    }

    @Test
    fun filterTracksWithBlankQueryReturnsEverything() {
        assertEquals(tracks, LibrarySearch.filterTracks(tracks, "  "))
        assertEquals(tracks, LibrarySearch.filterTracks(tracks, ""))
    }

    @Test
    fun filterTracksIsCaseInsensitive() {
        assertEquals(listOf(2L), LibrarySearch.filterTracks(tracks, "adele").map { it.id })
        assertEquals(listOf(2L), LibrarySearch.filterTracks(tracks, "HELLO").map { it.id })
    }

    @Test
    fun filterTracksRequiresAllTokensAcrossFields() {
        assertEquals(listOf(1L), LibrarySearch.filterTracks(tracks, "周杰伦 晴天").map { it.id })
        assertEquals(listOf(3L), LibrarySearch.filterTracks(tracks, "queen opera").map { it.id })
        assertTrue(LibrarySearch.filterTracks(tracks, "周杰伦 hello").isEmpty())
    }

    @Test
    fun filterTracksMatchesDisplayNameAndFolderName() {
        assertEquals(listOf(1L), LibrarySearch.filterTracks(tracks, "jay").map { it.id })
        assertEquals(listOf(2L), LibrarySearch.filterTracks(tracks, "hello.mp3").map { it.id })
        assertEquals(listOf(1L), LibrarySearch.filterTracks(tracks, "晴天.flac").map { it.id })
    }

    @Test
    fun filterAlbumsMatchesNameArtistAndTrackTitles() {
        assertEquals(listOf("A Night at the Opera"), LibrarySearch.filterAlbums(snapshot.albums, "opera").map { it.name })
        assertEquals(listOf("A Night at the Opera"), LibrarySearch.filterAlbums(snapshot.albums, "bohemian").map { it.name })
        assertEquals(listOf("叶惠美"), LibrarySearch.filterAlbums(snapshot.albums, "周杰伦").map { it.name })
        assertEquals(listOf("25"), LibrarySearch.filterAlbums(snapshot.albums, "adele").map { it.name })
    }

    @Test
    fun filterArtistsMatchesArtistAndTrackFields() {
        assertEquals(listOf("Queen"), LibrarySearch.filterArtists(snapshot.artists, "queen").map { it.name })
        assertEquals(listOf("周杰伦"), LibrarySearch.filterArtists(snapshot.artists, "晴天").map { it.name })
        assertEquals(listOf("Adele"), LibrarySearch.filterArtists(snapshot.artists, "25").map { it.name })
    }

    @Test
    fun filterFoldersMatchesPathAndTrackTitles() {
        assertEquals(listOf("Jay"), LibrarySearch.filterFolders(snapshot.folders, "jay").map { it.name })
        assertEquals(listOf("Pop"), LibrarySearch.filterFolders(snapshot.folders, "hello").map { it.name })
        assertEquals(2, LibrarySearch.filterFolders(snapshot.folders, "music").size)
        assertEquals(listOf("未知文件夹"), LibrarySearch.filterFolders(snapshot.folders, "bohemian").map { it.name })
    }

    @Test
    fun noMatchReturnsEmptyLists() {
        assertTrue(LibrarySearch.filterTracks(tracks, "不存在的歌词").isEmpty())
        assertTrue(LibrarySearch.filterAlbums(snapshot.albums, "zzzz").isEmpty())
        assertTrue(LibrarySearch.filterArtists(snapshot.artists, "zzzz").isEmpty())
        assertTrue(LibrarySearch.filterFolders(snapshot.folders, "zzzz").isEmpty())
    }

    @Test
    fun blankQueryReturnsAllCollectionsUnchanged() {
        assertEquals(tracks, LibrarySearch.filterTracks(tracks, ""))
        assertEquals(tracks, LibrarySearch.filterTracks(tracks, "  \u3000\t "))
        assertEquals(snapshot.albums, LibrarySearch.filterAlbums(snapshot.albums, " "))
        assertEquals(snapshot.artists, LibrarySearch.filterArtists(snapshot.artists, ""))
        assertEquals(snapshot.folders, LibrarySearch.filterFolders(snapshot.folders, ""))
    }

    @Test
    fun fullWidthSpaceSeparatesKeywords() {
        assertEquals(listOf(1L), LibrarySearch.filterTracks(tracks, "周杰伦　晴天").map { it.id })
        assertEquals(emptyList(), LibrarySearch.filterTracks(tracks, "周杰伦　adele").map { it.id })
    }

    @Test
    fun emptyCollectionsStayEmpty() {
        assertTrue(LibrarySearch.filterTracks(emptyList(), "hello").isEmpty())
        assertTrue(LibrarySearch.filterTracks(emptyList(), "").isEmpty())
        assertTrue(LibrarySearch.filterAlbums(emptyList(), "hello").isEmpty())
    }
}
