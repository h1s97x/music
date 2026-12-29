package com.zenkit.music.domain.lyrics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LyricsTest {

    @Test
    fun parsesTimedLinesSortedByTime() {
        val lyrics = assertNotNull(
            LrcParser.parse("[00:12.50]第二句\n[00:05.00]第一句\n[01:00.00]第三句"),
        )
        assertTrue(lyrics.synced)
        assertEquals(listOf(5_000L, 12_500L, 60_000L), lyrics.lines.map { it.timeMs })
        assertEquals(listOf("第一句", "第二句", "第三句"), lyrics.lines.map { it.text })
    }

    @Test
    fun supportsCentisecondMillisecondAndNoFraction() {
        val lyrics = assertNotNull(LrcParser.parse("[00:01]a\n[00:02.5]b\n[00:03.25]c\n[00:04.125]d"))
        assertEquals(listOf(1_000L, 2_500L, 3_250L, 4_125L), lyrics.lines.map { it.timeMs })
    }

    @Test
    fun multipleTimestampsOnOneLineRepeatText() {
        val lyrics = assertNotNull(LrcParser.parse("[00:10.00][00:30.00]副歌\n[00:20.00]主歌"))
        assertEquals(listOf(10_000L to "副歌", 20_000L to "主歌", 30_000L to "副歌"), lyrics.lines.map { it.timeMs to it.text })
    }

    @Test
    fun offsetTagShiftsTimesAndClampsAtZero() {
        val positive = assertNotNull(LrcParser.parse("[offset:500]\n[00:01.00]a\n[00:02.00]b"))
        assertEquals(listOf(500L, 1_500L), positive.lines.map { it.timeMs })
        val negative = assertNotNull(LrcParser.parse("[offset:-500]\n[00:01.00]a"))
        assertEquals(listOf(1_500L), negative.lines.map { it.timeMs })
        val clamp = assertNotNull(LrcParser.parse("[offset:2000]\n[00:01.00]a"))
        assertEquals(0L, clamp.lines.first().timeMs)
    }

    @Test
    fun ignoresMetadataAndStripsEnhancedWordTags() {
        val raw = "[ti:歌名]\n[ar:歌手]\n[al:专辑]\n[by:someone]\n[00:01.00]<00:01.00>你<00:01.50>好"
        val lyrics = assertNotNull(LrcParser.parse(raw))
        assertEquals(1, lyrics.lines.size)
        assertEquals("你好", lyrics.lines.single().text)
        assertEquals(1_000L, lyrics.lines.single().timeMs)
    }

    @Test
    fun mergesSameTimestampLinesWithNewline() {
        val lyrics = assertNotNull(LrcParser.parse("[00:05.00]甲\n[00:05.00]乙\n[00:06.00]丙"))
        assertEquals(2, lyrics.lines.size)
        assertEquals("甲\n乙", lyrics.lines.first().text)
        assertEquals("丙", lyrics.lines.last().text)
    }

    @Test
    fun plainTextFallsBackToUnsynced() {
        val lyrics = assertNotNull(LrcParser.parse("第一段\n\n第二段"))
        assertFalse(lyrics.synced)
        assertEquals(listOf("第一段", "第二段"), lyrics.lines.map { it.text })
    }

    @Test
    fun blankOrMetadataOnlyReturnsNull() {
        assertNull(LrcParser.parse(null))
        assertNull(LrcParser.parse("   \n  "))
        assertNull(LrcParser.parse("[ti:只有标题]\n[ar:没有歌词]"))
        assertNull(LrcParser.parse("[00:01.00]\n[00:02.00]   "))
    }

    @Test
    fun handlesBomCrlfAndMalformedTags() {
        val lyrics = assertNotNull(LrcParser.parse("\uFEFF[00:01.00]甲\r\n[bad]乙\r\n[00:02.00]丙\r\n"))
        assertEquals(listOf("甲", "丙"), lyrics.lines.map { it.text })
    }

    @Test
    fun activeLineIndexTracksPosition() {
        val lyrics = assertNotNull(LrcParser.parse("[00:01.00]a\n[00:02.00]b\n[00:03.00]c"))
        assertEquals(-1, lyrics.activeLineIndex(0L))
        assertEquals(-1, lyrics.activeLineIndex(999L))
        assertEquals(0, lyrics.activeLineIndex(1_000L))
        assertEquals(0, lyrics.activeLineIndex(1_999L))
        assertEquals(1, lyrics.activeLineIndex(2_000L))
        assertEquals(2, lyrics.activeLineIndex(99_000L))
    }

    @Test
    fun sidecarPathReplacesAudioExtension() {
        assertEquals("/music/song.lrc", LyricsFiles.sidecarPath("/music/song.flac"))
        assertEquals("/music/name.with.dots.lrc", LyricsFiles.sidecarPath("/music/name.with.dots.mp3"))
        assertEquals("/music/noext.lrc", LyricsFiles.sidecarPath("/music/noext"))
        assertNull(LyricsFiles.sidecarPath(null))
        assertNull(LyricsFiles.sidecarPath("  "))
        assertNull(LyricsFiles.sidecarPath("content://media/external/audio/1"))
    }

    @Test
    fun limitTruncatesOnlyOversizedText() {
        assertEquals("abc", LyricsFiles.limit("abc"))
        val huge = LyricsFiles.limit("x".repeat(LyricsFiles.MAX_CHARS + 50))
        assertEquals(LyricsFiles.MAX_CHARS, huge.length)
    }

    @Test
    fun limitNeverSplitsSurrogatePairs() {
        val emoji = "\uD83D\uDE00"
        val straddling = "a".repeat(LyricsFiles.MAX_CHARS - 1) + emoji + "tail"
        val limited = LyricsFiles.limit(straddling)
        assertEquals(LyricsFiles.MAX_CHARS - 1, limited.length)
        assertFalse(limited.last().isHighSurrogate())
        assertTrue(limited.endsWith("a"))

        val exactFit = "a".repeat(LyricsFiles.MAX_CHARS) + emoji
        assertEquals("a".repeat(LyricsFiles.MAX_CHARS), LyricsFiles.limit(exactFit))

        val pairInside = "a".repeat(LyricsFiles.MAX_CHARS - 2) + emoji + "zzzz"
        val kept = LyricsFiles.limit(pairInside)
        assertEquals(LyricsFiles.MAX_CHARS, kept.length)
        assertTrue(kept.endsWith(emoji))
    }

    @Test
    fun parsesLargeTimestampHoursAndWhitespacePaddedLines() {
        val lyrics = assertNotNull(LrcParser.parse("   [100:00.00]  尾声  \n[00:00.00] 开头"))
        assertEquals(listOf(0L, 6_000_000L), lyrics.lines.map { it.timeMs })
        assertEquals(listOf("开头", "尾声"), lyrics.lines.map { it.text })
    }

    @Test
    fun emptyLyricsHasNoActiveLine() {
        assertEquals(-1, Lyrics().activeLineIndex(5_000L))
        assertTrue(Lyrics().isEmpty)
        assertEquals(-1, Lyrics(lines = emptyList(), synced = false).activeLineIndex(0L))
    }

    @Test
    fun sidecarPathHandlesWindowsPathsAndUppercaseSchemes() {
        assertEquals("C:\\Music\\song.lrc", LyricsFiles.sidecarPath("C:\\Music\\song.mp3"))
        assertNull(LyricsFiles.sidecarPath("CONTENT://media/external/audio/1"))
    }
}
