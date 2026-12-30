package com.zenkit.music.domain.lyrics

/**
 * Minimal ID3v2 reader for unsynchronised lyrics (`USLT`, `ULT` in v2.2).
 *
 * Media3 exposes the tag's text frames through `MediaMetadata` but not lyrics, so the app reads the
 * frame itself. Only the frame walk is implemented: no unsynchronisation repair, no compressed or
 * encrypted frames, and the search stops at the first padding byte or malformed size.
 */
object Id3Lyrics {
    const val HEADER_SIZE = 10

    /** Upper bound on how much of an audio file is read while looking for lyrics. */
    const val MAX_TAG_BYTES = 2 * 1024 * 1024

    private const val FLAG_UNSYNCHRONISED = 0x80
    private const val FLAG_EXTENDED_HEADER = 0x40

    /** Returns the lyrics text of the first usable lyrics frame, or null when the tag has none. */
    fun readUslt(bytes: ByteArray): String? {
        if (bytes.size < HEADER_SIZE) return null
        if (bytes[0] != 'I'.code.toByte() || bytes[1] != 'D'.code.toByte() || bytes[2] != '3'.code.toByte()) return null
        val version = bytes[3].toInt() and 0xFF
        if (version !in 2..4) return null
        val flags = bytes[5].toInt() and 0xFF
        val declared = synchsafe(bytes, 6)
        var start = HEADER_SIZE
        val end = minOf(bytes.size, HEADER_SIZE + declared)
        if (end <= start) return null
        if (flags and FLAG_EXTENDED_HEADER != 0) {
            // v2.4 counts the extended header's own size field, v2.3 does not.
            val extra = if (version == 4) synchsafe(bytes, start) else 4 + bigEndian(bytes, start, 4)
            start += extra
            if (start >= end) return null
        }
        val body = if (version == 3 && flags and FLAG_UNSYNCHRONISED != 0) {
            removeUnsynchronisation(bytes, start, end)
        } else {
            bytes.copyOfRange(start, end)
        }
        return findLyricsFrame(body, version)
    }

    private fun findLyricsFrame(body: ByteArray, version: Int): String? {
        val idLength = if (version == 2) 3 else 4
        val sizeLength = if (version == 2) 3 else 4
        val flagLength = if (version == 2) 0 else 2
        val headerLength = idLength + sizeLength + flagLength
        var position = 0
        while (position + headerLength <= body.size) {
            if (body[position].toInt() == 0) return null // padding: the frame list is over
            val id = String(body, position, idLength, Charsets.ISO_8859_1)
            val declaredSize = if (version == 4) {
                synchsafe(body, position + idLength)
            } else {
                bigEndian(body, position + idLength, sizeLength)
            }
            val frameEnd = position + headerLength + declaredSize
            if (declaredSize <= 0 || frameEnd > body.size) return null
            var dataStart = position + headerLength
            var size = declaredSize
            var readable = true
            if (flagLength == 2) {
                val frameFlags = ((body[dataStart - 2].toInt() and 0xFF) shl 8) or (body[dataStart - 1].toInt() and 0xFF)
                // Compressed or encrypted frames cannot be read without the tag's algorithms.
                if (version == 3 && frameFlags and 0x00C0 != 0) readable = false
                if (version == 4 && frameFlags and 0x0001 != 0) {
                    dataStart += 4
                    size -= 4
                }
            }
            if (readable && size > 0 && (id == "USLT" || id == "ULT")) {
                val text = readFrameText(body, dataStart, size)
                if (!text.isNullOrBlank()) return text
            }
            position = frameEnd
        }
        return null
    }

    /** Skips encoding + language + the null-terminated descriptor and decodes the remaining text. */
    private fun readFrameText(body: ByteArray, start: Int, size: Int): String? {
        if (size < 5) return null
        val encoding = body[start].toInt() and 0xFF
        val charset = when (encoding) {
            0 -> Charsets.ISO_8859_1
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            3 -> Charsets.UTF_8
            else -> return null
        }
        val unit = if (encoding == 1 || encoding == 2) 2 else 1
        val end = start + size
        var position = start + 4
        var terminated = false
        while (position + unit <= end) {
            val isTerminator = if (unit == 1) {
                body[position].toInt() == 0
            } else {
                body[position].toInt() == 0 && body[position + 1].toInt() == 0
            }
            position += unit
            if (isTerminator) {
                terminated = true
                break
            }
        }
        if (!terminated || position >= end) return null
        return String(body, position, end - position, charset)
            .trimEnd('\u0000')
            .trim()
            .takeIf { it.isNotEmpty() }
    }

    private fun removeUnsynchronisation(bytes: ByteArray, start: Int, end: Int): ByteArray {
        val out = ArrayList<Byte>(end - start)
        var index = start
        while (index < end) {
            val value = bytes[index]
            out += value
            if (value == 0xFF.toByte() && index + 1 < end && bytes[index + 1].toInt() == 0) index += 2 else index++
        }
        return out.toByteArray()
    }

    private fun synchsafe(bytes: ByteArray, offset: Int): Int {
        var value = 0
        for (index in 0 until 4) {
            value = (value shl 7) or (bytes[offset + index].toInt() and 0x7F)
        }
        return value
    }

    private fun bigEndian(bytes: ByteArray, offset: Int, length: Int): Int {
        var value = 0
        for (index in 0 until length) {
            value = (value shl 8) or (bytes[offset + index].toInt() and 0xFF)
        }
        return value
    }
}
