package com.zenkit.music.data

import com.zenkit.music.domain.library.SortPreference
import com.zenkit.music.domain.library.TrackSortKey
import com.zenkit.music.domain.model.Track
import com.zenkit.music.domain.playback.EqualizerPreset
import com.zenkit.music.domain.playback.EqualizerSettings
import com.zenkit.music.domain.playback.PlaybackSnapshot
import com.zenkit.music.domain.playback.RepeatMode
import com.zenkit.music.domain.playlist.Playlist
import com.zenkit.music.testutil.FakeKeyValueStore
import com.zenkit.music.testutil.FakeSharedPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PreferencesStoresTest {

    private fun track(id: Long = 1L) = Track(
        id = id,
        title = "Title $id",
        artist = "Artist",
        album = "Album",
        albumId = 7L,
        durationMs = 180_000L,
        uri = "content://media/$id",
        path = "/music/song$id.mp3",
        trackNumber = 2,
        year = 2020,
        dateAddedSec = 123L,
        mimeType = "audio/mpeg",
        displayName = "song$id.mp3",
    )

    @Test
    fun libraryPreferencesUsesDefaultAndRoundTrips() {
        val store = FakeKeyValueStore()
        val prefs = LibraryPreferences(store)

        assertEquals(SortPreference.DEFAULT, prefs.load())
        assertTrue(store.values.isEmpty())

        prefs.save(SortPreference(TrackSortKey.DATE_ADDED, ascending = false))
        assertEquals(SortPreference(TrackSortKey.DATE_ADDED, false), prefs.load())
        assertEquals("1;DATE_ADDED;desc", store.values[LibraryPreferences.KEY_SORT])
    }

    @Test
    fun libraryPreferencesFallsBackForCorruptValue() {
        val store = FakeKeyValueStore().apply { values[LibraryPreferences.KEY_SORT] = "garbage" }
        assertEquals(SortPreference.DEFAULT, LibraryPreferences(store).load())
    }

    @Test
    fun playlistPreferencesRemovesKeyWhenEmpty() {
        val store = FakeKeyValueStore()
        val prefs = PlaylistPreferences(store)

        assertTrue(prefs.load().isEmpty())
        prefs.save(emptyList())
        assertEquals(1, store.removeCount)
        assertNull(store.values[PlaylistPreferences.KEY_PLAYLISTS])

        val lists = listOf(
            Playlist(id = "p1", name = "通勤", trackIds = listOf(1L, 3L)),
            Playlist(id = "p2", name = "Sleep | Night", trackIds = emptyList()),
        )
        prefs.save(lists)
        assertEquals(lists, prefs.load())
        assertEquals(1, store.putCount)

        prefs.save(emptyList())
        assertEquals(2, store.removeCount)
        assertTrue(prefs.load().isEmpty())
    }

    @Test
    fun playlistPreferencesIgnoresCorruptStoredText() {
        val store = FakeKeyValueStore().apply { values[PlaylistPreferences.KEY_PLAYLISTS] = "not a playlist" }
        assertTrue(PlaylistPreferences(store).load().isEmpty())
    }

    @Test
    fun equalizerPreferencesDefaultsAndRoundTrips() {
        val store = FakeKeyValueStore()
        val prefs = EqualizerPreferences(store)

        assertEquals(EqualizerSettings(), prefs.load())

        val settings = EqualizerSettings(
            enabled = true,
            preset = EqualizerPreset.CUSTOM,
            bandLevelsDb = listOf(-1, 2, 5, 1, -2),
        )
        prefs.save(settings)
        assertEquals(settings, prefs.load())

        store.values[EqualizerPreferences.KEY_EQUALIZER] = "broken"
        assertEquals(EqualizerSettings(), prefs.load())
    }

    @Test
    fun lyricsStoreTrimsBlankValuesAndUsesPerTrackKeys() {
        val store = FakeKeyValueStore()
        val lyrics = LyricsStore(store)

        assertNull(lyrics.load(1L))
        assertNull(lyrics.load(2L))

        lyrics.save(1L, "[00:01.00]第一句")
        lyrics.save(2L, "   ")
        assertEquals("[00:01.00]第一句", lyrics.load(1L))
        assertNull(lyrics.load(2L))
        assertEquals("[00:01.00]第一句", store.values["lyrics_v1_1"])

        lyrics.remove(1L)
        assertNull(lyrics.load(1L))
        assertEquals(1, store.removeCount)
    }

    @Test
    fun playbackPreferencesRoundTripsAndClearsEmptySnapshot() {
        val store = FakeKeyValueStore()
        val prefs = PlaybackPreferences(store)

        assertEquals(PlaybackSnapshot.EMPTY, prefs.load())

        val snapshot = PlaybackSnapshot(
            tracks = listOf(track(1L), track(2L)),
            order = listOf(0, 1),
            cursor = 1,
            positionMs = 42_000L,
            repeatMode = RepeatMode.ONE,
            shuffle = true,
        )
        prefs.save(snapshot)
        assertEquals(snapshot, prefs.load())
        assertEquals(1, store.putCount)

        prefs.save(PlaybackSnapshot.EMPTY)
        assertEquals(1, store.removeCount)
        assertNull(store.values[PlaybackPreferences.KEY_PLAYBACK])
        assertEquals(PlaybackSnapshot.EMPTY, prefs.load())
    }

    @Test
    fun playbackPreferencesFallsBackForCorruptText() {
        val store = FakeKeyValueStore().apply { values[PlaybackPreferences.KEY_PLAYBACK] = "bad\nv1\tbogus" }
        assertEquals(PlaybackSnapshot.EMPTY, PlaybackPreferences(store).load())
    }

    @Test
    fun sharedPreferencesStoreReadsWritesAndRemoves() {
        val prefs = FakeSharedPreferences()
        prefs.values["existing"] = "value"
        val store = SharedPreferencesStore(prefs)

        assertEquals("value", store.getString("existing"))
        assertNull(store.getString("missing"))

        store.putString("playlists_v1", "payload")
        assertEquals("payload", prefs.values["playlists_v1"])
        assertEquals(1, prefs.editCount)

        store.putString("other", "x")
        store.remove("other")
        assertFalse(prefs.values.containsKey("other"))
        assertEquals(3, prefs.editCount)
        assertEquals("payload", store.getString("playlists_v1"))
    }
}
