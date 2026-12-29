package com.zenkit.music.domain.playback

import com.zenkit.music.domain.model.Track
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaybackStateCodecTest {

    private fun track(
        id: Long,
        title: String = "歌曲$id",
        artist: String = "歌手$id",
        album: String = "专辑$id",
        albumId: Long = 100L + id,
        durationMs: Long = 200_000L + id,
        uri: String = "content://media/external/audio/media/$id",
        path: String? = "/storage/emulated/0/Music/track$id.mp3",
        trackNumber: Int = id.toInt(),
        year: Int = 2020,
        dateAddedSec: Long = 1_700_000_000L + id,
        mimeType: String? = "audio/mpeg",
        displayName: String? = "track$id.mp3",
    ) = Track(
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumId = albumId,
        durationMs = durationMs,
        uri = uri,
        path = path,
        trackNumber = trackNumber,
        year = year,
        dateAddedSec = dateAddedSec,
        mimeType = mimeType,
        displayName = displayName,
    )

    @Test
    fun encodeEmptySnapshotReturnsEmptyString() {
        assertEquals("", PlaybackStateCodec.encode(PlaybackSnapshot.EMPTY))
    }

    @Test
    fun decodeNullOrBlankReturnsNull() {
        assertNull(PlaybackStateCodec.decode(null))
        assertNull(PlaybackStateCodec.decode(""))
        assertNull(PlaybackStateCodec.decode("   \n  "))
    }

    @Test
    fun roundTripPreservesQueueAndTracks() {
        val snapshot = PlaybackSnapshot(
            tracks = listOf(track(1), track(2, albumId = 0L, path = null, mimeType = null, displayName = null), track(3)),
            order = listOf(2, 0, 1),
            cursor = 1,
            positionMs = 12_345L,
            repeatMode = RepeatMode.ONE,
            shuffle = true,
        )
        val decoded = PlaybackStateCodec.decode(PlaybackStateCodec.encode(snapshot))
        assertEquals(snapshot, decoded)
    }

    @Test
    fun roundTripPreservesChineseTextAndOptionalFields() {
        val snapshot = PlaybackSnapshot(
            tracks = listOf(
                track(
                    id = 7,
                    title = "晴天",
                    artist = "周杰伦",
                    album = "叶惠美",
                    path = "F:\\音乐\\周杰伦\\晴天.flac",
                    mimeType = "audio/flac",
                ),
            ),
            order = listOf(0),
            cursor = 0,
            positionMs = 0L,
            repeatMode = RepeatMode.ALL,
            shuffle = false,
        )
        val decoded = PlaybackStateCodec.decode(PlaybackStateCodec.encode(snapshot))
        assertEquals(snapshot, decoded)
    }

    @Test
    fun escapingSurvivesTabsNewlinesAndBackslashes() {
        val tricky = "A\tB\nC\\D\rE\\tF"
        val snapshot = PlaybackSnapshot(
            tracks = listOf(track(1, title = tricky, artist = "a\\nb", album = "x\ty")),
            order = listOf(0),
            cursor = 0,
        )
        val encoded = PlaybackStateCodec.encode(snapshot)
        val decoded = assertNotNull(PlaybackStateCodec.decode(encoded))
        assertEquals(tricky, decoded.tracks.single().title)
        assertEquals("a\\nb", decoded.tracks.single().artist)
        assertEquals("x\ty", decoded.tracks.single().album)
    }

    @Test
    fun encodeIsDeterministicAndStartsWithVersion() {
        val snapshot = PlaybackSnapshot(tracks = listOf(track(1)), order = listOf(0), cursor = 0, positionMs = 500L)
        val first = PlaybackStateCodec.encode(snapshot)
        val second = PlaybackStateCodec.encode(snapshot)
        assertEquals(first, second)
        assertTrue(first.startsWith(PlaybackStateCodec.VERSION + "\n"))
        assertTrue(first.lines().first() == PlaybackStateCodec.VERSION)
    }

    @Test
    fun decodeRejectsUnknownVersion() {
        val encoded = PlaybackStateCodec.encode(PlaybackSnapshot(tracks = listOf(track(1)), order = listOf(0)))
        val broken = encoded.replaceFirst(PlaybackStateCodec.VERSION, "music-playback-v999")
        assertNull(PlaybackStateCodec.decode(broken))
    }

    @Test
    fun decodeRejectsCountMismatch() {
        val one = PlaybackStateCodec.encode(PlaybackSnapshot(tracks = listOf(track(1)), order = listOf(0)))
        val two = PlaybackStateCodec.encode(
            PlaybackSnapshot(tracks = listOf(track(1), track(2)), order = listOf(0, 1)),
        )
        val twoLines = two.lines()
        val header = twoLines[1]
        val badHeader = header.replace("queue\t2\t", "queue\t3\t")
        assertTrue(badHeader != header)
        val corrupt = (listOf(twoLines[0], badHeader) + twoLines.drop(2)).joinToString("\n")
        assertNull(PlaybackStateCodec.decode(corrupt))
        assertNotNull(PlaybackStateCodec.decode(one))
    }

    @Test
    fun decodeRejectsInvalidRepeatModeAndMissingTrackLine() {
        val encoded = PlaybackStateCodec.encode(
            PlaybackSnapshot(tracks = listOf(track(1), track(2)), order = listOf(0, 1)),
        )
        val lines = encoded.lines()
        val badRepeat = lines.toMutableList().also {
            it[1] = it[1].replace("\tALL\t", "\tSOMETIMES\t")
        }.joinToString("\n")
        assertNull(PlaybackStateCodec.decode(badRepeat))
        assertNull(PlaybackStateCodec.decode(encoded.trimEnd('\n').lines().dropLast(1).joinToString("\n")))
    }

    @Test
    fun decodeRepairsCorruptOrderAndCursor() {
        val snapshot = PlaybackSnapshot(
            tracks = listOf(track(1), track(2)),
            order = listOf(0, 0),
            cursor = 99,
            repeatMode = RepeatMode.ALL,
            shuffle = false,
        )
        val decoded = assertNotNull(PlaybackStateCodec.decode(PlaybackStateCodec.encode(snapshot)))
        assertEquals(listOf(0, 1), decoded.order)
        assertEquals(1, decoded.cursor)
    }

    @Test
    fun decodeClampsNegativePositionToZero() {
        val snapshot = PlaybackSnapshot(
            tracks = listOf(track(1)),
            order = listOf(0),
            cursor = 0,
            positionMs = -500L,
        )
        val decoded = assertNotNull(PlaybackStateCodec.decode(PlaybackStateCodec.encode(snapshot)))
        assertEquals(0L, decoded.positionMs)
    }

    @Test
    fun decodeIgnoresTrailingBlankLines() {
        val encoded = PlaybackStateCodec.encode(
            PlaybackSnapshot(tracks = listOf(track(1)), order = listOf(0), cursor = 0, positionMs = 42L),
        )
        val decoded = assertNotNull(PlaybackStateCodec.decode(encoded + "\n\n"))
        assertEquals(42L, decoded.positionMs)
        // SharedPreferences XML indentation leaves a whitespace-only line after the final newline.
        val fromXml = assertNotNull(PlaybackStateCodec.decode(encoded + "    "))
        assertEquals(1, fromXml.tracks.size)
        val withCrlf = assertNotNull(PlaybackStateCodec.decode(encoded.trimEnd('\n').replace("\n", "\r\n") + "\r\n"))
        assertEquals(42L, withCrlf.positionMs)
    }

    @Test
    fun decodeRejectsGarbageInput() {
        assertNull(PlaybackStateCodec.decode("not a snapshot"))
        assertNull(PlaybackStateCodec.decode("${PlaybackStateCodec.VERSION}\nhello\tworld"))
        assertNull(PlaybackStateCodec.decode("${PlaybackStateCodec.VERSION}\nqueue\t1\t0\t0\tALL\t0\t0\ntrack\t1"))
    }

    @Test
    fun unescapeKeepsTrailingBackslashAndUnknownEscapes() {
        assertEquals("abc\\", PlaybackStateCodec.unescape("abc\\"))
        assertEquals("a\\qb", PlaybackStateCodec.unescape("a\\qb"))
        assertEquals("plain", PlaybackStateCodec.unescape("plain"))
    }

    @Test
    fun escapeAndUnescapeRoundTripAllSpecialCharacters() {
        val raw = "a\\b\tc\nd\re|f 晴天"
        val escaped = PlaybackStateCodec.escape(raw)
        assertEquals("a\\\\b\\tc\\nd\\re|f 晴天", escaped)
        assertEquals(raw, PlaybackStateCodec.unescape(escaped))
    }

    @Test
    fun decodeRepairsEmptyOrderAndClampsNegativeCursor() {
        val snapshot = PlaybackSnapshot(
            tracks = listOf(track(1), track(2)),
            order = emptyList(),
            cursor = 5,
        )
        val repaired = assertNotNull(PlaybackStateCodec.decode(PlaybackStateCodec.encode(snapshot)))
        assertEquals(listOf(0, 1), repaired.order)
        assertEquals(1, repaired.cursor)

        val negative = snapshot.copy(order = listOf(1, 0), cursor = -3)
        val clamped = assertNotNull(PlaybackStateCodec.decode(PlaybackStateCodec.encode(negative)))
        assertEquals(listOf(1, 0), clamped.order)
        assertEquals(0, clamped.cursor)
    }
}
