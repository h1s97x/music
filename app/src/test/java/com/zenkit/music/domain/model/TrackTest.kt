package com.zenkit.music.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TrackTest {

    @Test
    fun folderOfHandlesUnixAndWindowsPaths() {
        assertEquals("/storage/emulated/0/Music", FolderPaths.folderOf("/storage/emulated/0/Music/a.mp3"))
        assertEquals("C:/Music/Jay", FolderPaths.folderOf("C:\\Music\\Jay\\a.mp3"))
        assertEquals("/", FolderPaths.folderOf("/a.mp3"))
        assertEquals("C:/Music/Jay", FolderPaths.folderOf("C:/Music/Jay/a.mp3"))
    }

    @Test
    fun folderOfRejectsMissingOrUnsupportedPaths() {
        assertNull(FolderPaths.folderOf(null))
        assertNull(FolderPaths.folderOf("   "))
        assertNull(FolderPaths.folderOf("content://media/external/audio/media/1"))
        assertNull(FolderPaths.folderOf("a.mp3"))
    }

    @Test
    fun folderNameFallsBackToUnknownFolder() {
        assertEquals("Jay", FolderPaths.folderName("/storage/Music/Jay/a.mp3"))
        assertEquals("/", FolderPaths.folderName("/a.mp3"))
        assertEquals(TrackDefaults.UNKNOWN_FOLDER, FolderPaths.folderName(null))
        assertEquals(TrackDefaults.UNKNOWN_FOLDER, FolderPaths.folderName("content://x"))
    }

    @Test
    fun fileNameReturnsLastSegment() {
        assertEquals("a.mp3", FolderPaths.fileName("/storage/Music/a.mp3"))
        assertEquals("a.mp3", FolderPaths.fileName("C:\\Music\\a.mp3"))
        assertNull(FolderPaths.fileName("content://x"))
        assertNull(FolderPaths.fileName("   "))
    }

    @Test
    fun trackExposesFolderProperties() {
        val track = Track(
            id = 1L,
            title = "晴天",
            artist = "周杰伦",
            album = "叶惠美",
            albumId = 1L,
            durationMs = 269_000L,
            uri = "content://media/external/audio/media/1",
            path = "/storage/emulated/0/Music/Jay/晴天.flac",
        )
        assertEquals("/storage/emulated/0/Music/Jay", track.folderPath)
        assertEquals("Jay", track.folderName)
    }

    @Test
    fun trackFactoryNormalizesMissingFields() {
        val track = TrackFactory.create(
            id = 1L,
            title = "  ",
            artist = null,
            album = "",
            albumId = null,
            durationMs = -5L,
            uri = "content://media/external/audio/media/1",
            trackNumber = -1,
            year = -2,
            dateAddedSec = -3L,
            displayName = " 我的歌.mp3 ",
        )
        assertEquals("我的歌", track.title)
        assertEquals(TrackDefaults.UNKNOWN_ARTIST, track.artist)
        assertEquals(TrackDefaults.UNKNOWN_ALBUM, track.album)
        assertEquals(0L, track.albumId)
        assertEquals(0L, track.durationMs)
        assertEquals(
            TrackDefaults.UNKNOWN_TITLE,
            TrackFactory.create(
                id = 2L, title = null, artist = null, album = null, albumId = null,
                durationMs = null, uri = "content://media/external/audio/media/2",
            ).title,
        )
        assertEquals(0, track.trackNumber)
        assertEquals(0, track.year)
        assertEquals(0L, track.dateAddedSec)
        assertEquals("我的歌.mp3", track.displayName)
        assertNull(track.path)
    }

    @Test
    fun trackFactoryDerivesTitleFromDisplayNameThenFileName() {
        val fromDisplayName = TrackFactory.create(
            id = 1L, title = null, artist = null, album = null, albumId = 3L,
            durationMs = 1000L, uri = "content://x/1",
            path = "/storage/Music/Jay/晴天.flac", displayName = "晴天.flac",
        )
        assertEquals("晴天", fromDisplayName.title)
        val fromPath = TrackFactory.create(
            id = 2L, title = null, artist = null, album = null, albumId = 3L,
            durationMs = 1000L, uri = "content://x/2",
            path = "/storage/Music/Jay/夜曲.flac",
        )
        assertEquals("夜曲", fromPath.title)
    }

    @Test
    fun trackFactoryKeepsFullNameWhenExtensionLeavesEmptyStem() {
        val dotFile = TrackFactory.create(
            id = 3L, title = null, artist = null, album = null, albumId = null,
            durationMs = 1000L, uri = "content://x/3",
            path = "/storage/Music/.mp3", displayName = ".mp3",
        )
        assertEquals(".mp3", dotFile.title)

        val fromPathOnly = TrackFactory.create(
            id = 4L, title = null, artist = null, album = null, albumId = null,
            durationMs = 1000L, uri = "content://x/4",
            path = "/storage/Music/.mp3",
        )
        assertEquals(".mp3", fromPathOnly.title)

        val noExtension = TrackFactory.create(
            id = 5L, title = null, artist = null, album = null, albumId = null,
            durationMs = 1000L, uri = "content://x/5",
            displayName = "无扩展名",
        )
        assertEquals("无扩展名", noExtension.title)

        val placeholderName = TrackFactory.create(
            id = 6L, title = null, artist = null, album = null, albumId = null,
            durationMs = 1000L, uri = "content://x/6",
            displayName = "<unknown>",
        )
        assertEquals(TrackDefaults.UNKNOWN_TITLE, placeholderName.title)
    }

    @Test
    fun trackFactoryTreatsMediaStoreUnknownPlaceholderAsMissing() {
        val track = TrackFactory.create(
            id = 5L,
            title = "<unknown>",
            artist = "<unknown>",
            album = " <UNKNOWN> ",
            albumId = null,
            durationMs = 6000L,
            uri = "content://media/external/audio/media/5",
            displayName = "zenkit_alpha.wav",
        )
        assertEquals("zenkit_alpha", track.title)
        assertEquals(TrackDefaults.UNKNOWN_ARTIST, track.artist)
        assertEquals(TrackDefaults.UNKNOWN_ALBUM, track.album)
    }

    @Test
    fun trackFactoryKeepsTrimmedMetadata() {
        val track = TrackFactory.create(
            id = 9L,
            title = "  晴天 ",
            artist = " 周杰伦 ",
            album = " 叶惠美 ",
            albumId = 7L,
            durationMs = 269_000L,
            uri = "content://media/external/audio/media/9",
            path = " /storage/Music/a.flac ",
            trackNumber = 3,
            year = 2003,
            dateAddedSec = 1_700_000_000L,
            mimeType = " audio/flac ",
            displayName = " 晴天.flac ",
        )
        assertEquals("晴天", track.title)
        assertEquals("周杰伦", track.artist)
        assertEquals("叶惠美", track.album)
        assertEquals(7L, track.albumId)
        assertEquals(269_000L, track.durationMs)
        assertEquals("/storage/Music/a.flac", track.path)
        assertEquals(3, track.trackNumber)
        assertEquals(2003, track.year)
        assertEquals(1_700_000_000L, track.dateAddedSec)
        assertEquals("audio/flac", track.mimeType)
        assertEquals("晴天.flac", track.displayName)
    }
}
