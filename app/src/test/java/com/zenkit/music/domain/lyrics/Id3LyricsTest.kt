package com.zenkit.music.domain.lyrics

import java.io.ByteArrayOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class Id3LyricsTest {

    @Test
    fun readsUsltAfterOtherFramesInVersion23() {
        val title = textFrame("TIT2", byteArrayOf(3) + "歌名".toByteArray(Charsets.UTF_8), version = 3)
        val lyrics = textFrame("USLT", uslt(encoding = 3, text = "[00:01.00]第一句"), version = 3)
        val bytes = tag(version = 3, body = title + lyrics)
        assertEquals("[00:01.00]第一句", Id3Lyrics.readUslt(bytes))
    }

    @Test
    fun readsUtf16AndUtf16BeAndLatin1Frames() {
        assertEquals("歌词", Id3Lyrics.readUslt(tag(3, textFrame("USLT", uslt(1, "歌词"), 3))))
        assertEquals("歌词", Id3Lyrics.readUslt(tag(3, textFrame("USLT", uslt(2, "歌词"), 3))))
        assertEquals("plain", Id3Lyrics.readUslt(tag(3, textFrame("USLT", uslt(0, "plain"), 3))))
    }

    @Test
    fun readsVersion24SynchsafeSizes() {
        val lyrics = textFrame("USLT", uslt(encoding = 3, text = "v24 歌词"), version = 4)
        assertEquals("v24 歌词", Id3Lyrics.readUslt(tag(version = 4, body = lyrics)))
    }

    @Test
    fun readsVersion22UnsyncLyricsFrame() {
        val frame = textFrame("ULT", uslt(encoding = 0, text = "old tag"), version = 2)
        assertEquals("old tag", Id3Lyrics.readUslt(tag(version = 2, body = frame)))
    }

    @Test
    fun skipsFramesItCannotDecodeAndKeepsLooking() {
        val compressed = textFrame("TIT2", byteArrayOf(3) + "x".toByteArray(), version = 3, flags = 0x0080)
        val lyrics = textFrame("USLT", uslt(encoding = 3, text = "还在"), version = 3)
        assertEquals("还在", Id3Lyrics.readUslt(tag(version = 3, body = compressed + lyrics)))
    }

    @Test
    fun skipsExtendedHeader() {
        val extended = bigEndian(2) + byteArrayOf(0, 0)
        val lyrics = textFrame("USLT", uslt(encoding = 3, text = "扩展头"), version = 3)
        val bytes = tag(version = 3, body = extended + lyrics, flags = 0x40)
        assertEquals("扩展头", Id3Lyrics.readUslt(bytes))
    }

    @Test
    fun repairsWholeTagUnsynchronisation() {
        val frame = textFrame("USLT", uslt(encoding = 0, text = "\u00FF"), version = 3)
        val bytes = tag(version = 3, body = unsynchronise(frame), flags = 0x80)
        assertEquals("\u00FF", Id3Lyrics.readUslt(bytes))
    }

    @Test
    fun returnsNullWithoutLyricsFrameOrTag() {
        val title = textFrame("TIT2", byteArrayOf(3) + "歌名".toByteArray(Charsets.UTF_8), version = 3)
        assertNull(Id3Lyrics.readUslt(tag(version = 3, body = title)))
        assertNull(Id3Lyrics.readUslt("not an id3 tag at all".toByteArray()))
        assertNull(Id3Lyrics.readUslt(ByteArray(4)))
        assertNull(Id3Lyrics.readUslt(tag(version = 5, body = title)))
    }

    @Test
    fun stopsAtPaddingAndAtTruncatedFrames() {
        val lyrics = textFrame("USLT", uslt(encoding = 3, text = "有歌词"), version = 3)
        val padded = tag(version = 3, body = lyrics + ByteArray(32))
        assertEquals("有歌词", Id3Lyrics.readUslt(padded))

        val onlyPadding = tag(version = 3, body = ByteArray(16))
        assertNull(Id3Lyrics.readUslt(onlyPadding))

        val truncated = tag(version = 3, body = lyrics).copyOf(Id3Lyrics.HEADER_SIZE + 12)
        assertNull(Id3Lyrics.readUslt(truncated))
    }

    @Test
    fun ignoresEmptyAndUnterminatedFrames() {
        val blank = textFrame("USLT", uslt(encoding = 3, text = "   "), version = 3)
        assertNull(Id3Lyrics.readUslt(tag(version = 3, body = blank)))
        val unterminated = textFrame("USLT", byteArrayOf(3) + "chi".toByteArray(), version = 3)
        assertNull(Id3Lyrics.readUslt(tag(version = 3, body = unterminated)))
    }

    private fun tag(version: Int, body: ByteArray, flags: Int = 0): ByteArray {
        val out = ByteArrayOutputStream()
        out.write("ID3".toByteArray(Charsets.ISO_8859_1))
        out.write(version)
        out.write(0)
        out.write(flags)
        out.write(synchsafe(body.size))
        out.write(body)
        return out.toByteArray()
    }

    private fun textFrame(id: String, data: ByteArray, version: Int, flags: Int = 0): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(id.toByteArray(Charsets.ISO_8859_1))
        when (version) {
            2 -> {
                out.write((data.size shr 16) and 0xFF)
                out.write((data.size shr 8) and 0xFF)
                out.write(data.size and 0xFF)
            }
            4 -> out.write(synchsafe(data.size))
            else -> out.write(bigEndian(data.size))
        }
        if (version != 2) {
            out.write((flags shr 8) and 0xFF)
            out.write(flags and 0xFF)
        }
        out.write(data)
        return out.toByteArray()
    }

    private fun uslt(encoding: Int, text: String, descriptor: String = "desc"): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(encoding)
        out.write("chi".toByteArray(Charsets.ISO_8859_1))
        when (encoding) {
            0 -> {
                out.write(descriptor.toByteArray(Charsets.ISO_8859_1))
                out.write(0)
                out.write(text.toByteArray(Charsets.ISO_8859_1))
            }
            1 -> {
                out.write(descriptor.toByteArray(Charsets.UTF_16))
                out.write(0)
                out.write(0)
                out.write(text.toByteArray(Charsets.UTF_16))
            }
            2 -> {
                out.write(descriptor.toByteArray(Charsets.UTF_16BE))
                out.write(0)
                out.write(0)
                out.write(text.toByteArray(Charsets.UTF_16BE))
            }
            else -> {
                out.write(descriptor.toByteArray(Charsets.UTF_8))
                out.write(0)
                out.write(text.toByteArray(Charsets.UTF_8))
            }
        }
        return out.toByteArray()
    }

    private fun unsynchronise(body: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        body.forEach { value ->
            out.write(value.toInt() and 0xFF)
            if (value == 0xFF.toByte()) out.write(0)
        }
        return out.toByteArray()
    }

    private fun synchsafe(value: Int): ByteArray = byteArrayOf(
        ((value shr 21) and 0x7F).toByte(),
        ((value shr 14) and 0x7F).toByte(),
        ((value shr 7) and 0x7F).toByte(),
        (value and 0x7F).toByte(),
    )

    private fun bigEndian(value: Int): ByteArray = byteArrayOf(
        ((value shr 24) and 0xFF).toByte(),
        ((value shr 16) and 0xFF).toByte(),
        ((value shr 8) and 0xFF).toByte(),
        (value and 0xFF).toByte(),
    )
}
