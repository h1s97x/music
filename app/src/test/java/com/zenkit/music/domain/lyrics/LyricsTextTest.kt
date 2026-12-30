package com.zenkit.music.domain.lyrics

import java.nio.charset.Charset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LyricsTextTest {

    private val gb18030: Charset = Charset.forName("GB18030")

    @Test
    fun decodesUtf8AndPlainAscii() {
        assertEquals("[00:01.00]你好", LyricsText.decode("[00:01.00]你好".toByteArray(Charsets.UTF_8)))
        assertEquals("plain ascii", LyricsText.decode("plain ascii".toByteArray(Charsets.US_ASCII)))
        assertEquals("", LyricsText.decode(ByteArray(0)))
    }

    @Test
    fun stripsUtf8ByteOrderMark() {
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "第一句".toByteArray(Charsets.UTF_8)
        assertEquals("第一句", LyricsText.decode(bytes))
    }

    @Test
    fun decodesGb18030WhenUtf8IsInvalid() {
        val raw = "[00:01.00]中文歌词"
        val decoded = LyricsText.decode(raw.toByteArray(gb18030))
        assertEquals(raw, decoded)
    }

    @Test
    fun decodesUtf16WithByteOrderMark() {
        val le = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + "歌词".toByteArray(Charsets.UTF_16LE)
        assertEquals("歌词", LyricsText.decode(le))
        val be = byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + "歌词".toByteArray(Charsets.UTF_16BE)
        assertEquals("歌词", LyricsText.decode(be))
    }

    @Test
    fun fallsBackToLenientUtf8WhenNothingDecodes() {
        // Invalid as UTF-8 (stray continuation byte) and as GB18030 (unpaired lead byte).
        val broken = byteArrayOf(0x41, 0x81.toByte(), 0x20, 0x42)
        val decoded = LyricsText.decode(broken)
        assertTrue(decoded.startsWith("A"), "expected the readable prefix to survive, got $decoded")
        assertTrue(decoded.endsWith("B"), "expected the readable suffix to survive, got $decoded")
        assertTrue(decoded.any { it == '\uFFFD' }, "expected replacement characters, got $decoded")
    }

    @Test
    fun gb18030TextStaysParseable() {
        val raw = "[00:02.00]副歌\n[00:01.00]主歌"
        val lyrics = LrcParser.parse(LyricsText.decode(raw.toByteArray(gb18030)))
        assertEquals(listOf("主歌", "副歌"), lyrics?.lines?.map { it.text })
    }
}
