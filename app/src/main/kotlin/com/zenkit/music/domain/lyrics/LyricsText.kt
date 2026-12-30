package com.zenkit.music.domain.lyrics

import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * Decodes lyrics bytes without guessing wrong: an explicit byte-order mark wins, then strict UTF-8,
 * then GB18030 (what most Chinese `.lrc` files in the wild use), and finally a lenient UTF-8 pass so
 * a damaged file still shows text instead of failing the import.
 */
object LyricsText {
    private val utf8Bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
    private val utf16LeBom = byteArrayOf(0xFF.toByte(), 0xFE.toByte())
    private val utf16BeBom = byteArrayOf(0xFE.toByte(), 0xFF.toByte())
    private val gb18030: Charset? = runCatching { Charset.forName("GB18030") }.getOrNull()

    fun decode(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        when {
            startsWith(bytes, utf8Bom) -> return String(bytes, utf8Bom.size, bytes.size - utf8Bom.size, Charsets.UTF_8)
            startsWith(bytes, utf16LeBom) ->
                return String(bytes, utf16LeBom.size, bytes.size - utf16LeBom.size, Charsets.UTF_16LE)
            startsWith(bytes, utf16BeBom) ->
                return String(bytes, utf16BeBom.size, bytes.size - utf16BeBom.size, Charsets.UTF_16BE)
        }
        strict(Charsets.UTF_8, bytes)?.let { return it }
        val chinese = gb18030 ?: return String(bytes, Charsets.UTF_8)
        strict(chinese, bytes)?.let { return it }
        return String(bytes, Charsets.UTF_8)
    }

    /** Returns null as soon as the bytes are not valid for [charset], which is what drives the fallback. */
    private fun strict(charset: Charset, bytes: ByteArray): String? = runCatching {
        charset.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes))
            .toString()
    }.getOrNull()

    private fun startsWith(bytes: ByteArray, prefix: ByteArray): Boolean {
        if (bytes.size < prefix.size) return false
        return prefix.indices.all { bytes[it] == prefix[it] }
    }
}
