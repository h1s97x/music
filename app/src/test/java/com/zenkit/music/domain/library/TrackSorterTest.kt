package com.zenkit.music.domain.library

import com.zenkit.music.domain.model.Track
import kotlin.test.Test
import kotlin.test.assertEquals

class TrackSorterTest {

    private fun track(
        id: Long,
        title: String,
        artist: String = "歌手",
        album: String = "专辑",
        albumId: Long = 1L,
        durationMs: Long = 1000L,
        dateAddedSec: Long = 0L,
        path: String? = null,
        trackNumber: Int = 0,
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
        dateAddedSec = dateAddedSec,
    )

    private val a = track(1, "Apple", artist = "Zed", album = "Beta", durationMs = 3000L, dateAddedSec = 100L, path = "/m/b/1.mp3", trackNumber = 2)
    private val b = track(2, "banana", artist = "alpha", album = "Alpha", durationMs = 1000L, dateAddedSec = 300L, path = "/m/a/2.mp3", trackNumber = 1)
    private val c = track(3, "Cherry", artist = "Mike", album = "Gamma", durationMs = 2000L, dateAddedSec = 200L, path = "/m/c/3.mp3", trackNumber = 1)
    private val all = listOf(a, b, c)

    @Test
    fun sortByTitleAscendingAndDescending() {
        assertEquals(listOf("Apple", "banana", "Cherry"), TrackSorter.sort(all, TrackSortKey.TITLE, true).map { it.title })
        assertEquals(listOf("Cherry", "banana", "Apple"), TrackSorter.sort(all, TrackSortKey.TITLE, false).map { it.title })
    }

    @Test
    fun sortByDurationNumeric() {
        assertEquals(listOf(2L, 3L, 1L), TrackSorter.sort(all, TrackSortKey.DURATION, true).map { it.id })
        assertEquals(listOf(1L, 3L, 2L), TrackSorter.sort(all, TrackSortKey.DURATION, false).map { it.id })
    }

    @Test
    fun sortByDateAdded() {
        assertEquals(listOf(1L, 3L, 2L), TrackSorter.sort(all, TrackSortKey.DATE_ADDED, true).map { it.id })
        assertEquals(listOf(2L, 3L, 1L), TrackSorter.sort(all, TrackSortKey.DATE_ADDED, false).map { it.id })
    }

    @Test
    fun sortByArtistUsesAlbumAndTitleAsTieBreakers() {
        assertEquals(listOf(2L, 3L, 1L), TrackSorter.sort(all, TrackSortKey.ARTIST, true).map { it.id })
        assertEquals(listOf(1L, 3L, 2L), TrackSorter.sort(all, TrackSortKey.ARTIST, false).map { it.id })
    }

    @Test
    fun sortByAlbumOrdersByAlbumThenTrackNumber() {
        assertEquals(listOf(2L, 1L, 3L), TrackSorter.sort(all, TrackSortKey.ALBUM, true).map { it.id })
        val sameAlbum = listOf(
            track(10, "后一首", album = "Same", albumId = 5L, trackNumber = 2),
            track(11, "先一首", album = "Same", albumId = 5L, trackNumber = 1),
        )
        assertEquals(listOf(11L, 10L), TrackSorter.sort(sameAlbum, TrackSortKey.ALBUM, true).map { it.id })
    }

    @Test
    fun sortByFolderComparesDirectoryPath() {
        assertEquals(listOf(2L, 1L, 3L), TrackSorter.sort(all, TrackSortKey.FOLDER, true).map { it.id })
        assertEquals(listOf(3L, 1L, 2L), TrackSorter.sort(all, TrackSortKey.FOLDER, false).map { it.id })
    }

    @Test
    fun tiesFallBackToLowercaseTitleThenId() {
        val first = track(9, "Same", durationMs = 5000L)
        val second = track(5, "same", durationMs = 5000L)
        assertEquals(listOf(5L, 9L), TrackSorter.sort(listOf(first, second), TrackSortKey.DURATION, true).map { it.id })
    }

    @Test
    fun sortDoesNotMutateInputList() {
        val input = listOf(c, a, b)
        val sorted = TrackSorter.sort(input, TrackSortKey.TITLE, true)
        assertEquals(listOf(3L, 1L, 2L), input.map { it.id })
        assertEquals(listOf(1L, 2L, 3L), sorted.map { it.id })
    }

    @Test
    fun sortChineseTitlesByCollatorOrder() {
        val beijing = track(1, "北京")
        val shanghai = track(2, "上海")
        assertEquals(listOf("北京", "上海"), TrackSorter.sort(listOf(shanghai, beijing), TrackSortKey.TITLE, true).map { it.title })
    }

    @Test
    fun sortHandlesEmptyAndSingleElementLists() {
        TrackSortKey.entries.forEach { key ->
            assertEquals(emptyList(), TrackSorter.sort(emptyList(), key, true))
            assertEquals(emptyList(), TrackSorter.sort(emptyList(), key, false))
            assertEquals(listOf(7L), TrackSorter.sort(listOf(track(7, "独一首")), key, false).map { it.id })
        }
    }

    @Test
    fun sortByDurationUsesLongerValueForTies() {
        assertEquals(listOf(1L, 3L, 2L), TrackSorter.sort(all, TrackSortKey.DURATION, false).map { it.id })
        assertEquals(listOf(2L, 3L, 1L), TrackSorter.sort(all, TrackSortKey.DURATION, true).map { it.id })
    }
}
