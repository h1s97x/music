package com.zenkit.music.domain.lyrics

/** One lyric line. Untimed lyrics store all lines at time 0 with [Lyrics.synced] = false. */
data class LyricLine(val timeMs: Long, val text: String)

data class Lyrics(
    val lines: List<LyricLine> = emptyList(),
    val synced: Boolean = true,
) {
    val isEmpty: Boolean get() = lines.isEmpty()

    /** Index of the line active at [positionMs], or -1 when playback is before the first line. */
    fun activeLineIndex(positionMs: Long): Int {
        var low = 0
        var high = lines.lastIndex
        var result = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timeMs <= positionMs) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }
}

/** Helpers for locating and sizing `.lrc` text, kept pure for JVM testing. */
object LyricsFiles {
    const val MAX_CHARS = 200_000

    /** Sidecar `.lrc` path next to the audio file, or null for blank/content URIs without a file path. */
    fun sidecarPath(trackPath: String?): String? {
        val path = trackPath?.trim().orEmpty()
        if (path.isEmpty() || path.startsWith("content://", ignoreCase = true)) return null
        val slash = path.lastIndexOf('/')
        val dot = path.lastIndexOf('.')
        return if (dot > slash) path.substring(0, dot) + ".lrc" else "$path.lrc"
    }

    /** Truncates oversized text at a safe maximum so a huge file cannot stall parsing. */
    fun limit(raw: String): String {
        if (raw.length <= MAX_CHARS) return raw
        // Never cut between a high and low surrogate: dropping half of a pair yields invalid text.
        val end = if (raw[MAX_CHARS - 1].isHighSurrogate()) MAX_CHARS - 1 else MAX_CHARS
        return raw.substring(0, end)
    }
}

/** Pure LRC parser: timed lines, metadata tags, offsets, enhanced word tags and plain-text fallback. */
object LrcParser {
    private val timeTag = Regex("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?\\]")
    private val offsetTag = Regex("\\[offset:\\s*([+-]?\\d+)\\s*]", RegexOption.IGNORE_CASE)
    private val leadingTimeTags = Regex("^(?:\\s*\\[\\d{1,3}:\\d{1,2}(?:[.:]\\d{1,3})?\\])+")
    private val enhancedWordTag = Regex("<\\d{1,3}:\\d{1,2}(?:[.:]\\d{1,3})?>")
    private val metadataTag = Regex("^\\[[a-zA-Z]+:.*]$")

    fun parse(raw: String?): Lyrics? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        val offsetMs = offsetTag.find(cleaned)?.groupValues?.get(1)?.toLongOrNull() ?: 0L

        val timed = ArrayList<Pair<Long, String>>()
        val plain = ArrayList<String>()
        cleaned.split('\n').forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach
            val match = leadingTimeTags.find(line)
            if (match == null) {
                if (!metadataTag.matches(line)) plain += line
                return@forEach
            }
            val text = line.substring(match.range.last + 1)
                .replace(enhancedWordTag, "")
                .trim()
            if (text.isEmpty()) return@forEach
            timeTag.findAll(match.value).forEach { tag ->
                val minutes = tag.groupValues[1].toLongOrNull() ?: return@forEach
                val seconds = tag.groupValues[2].toLongOrNull() ?: return@forEach
                val fraction = fractionMs(tag.groupValues[3])
                val at = minutes * 60_000L + seconds * 1_000L + fraction
                timed += ((at - offsetMs).coerceAtLeast(0L)) to text
            }
        }

        if (timed.isEmpty()) {
            return if (plain.isEmpty()) null else Lyrics(plain.map { LyricLine(0L, it) }, synced = false)
        }

        val sorted = timed.sortedBy { it.first }
        val merged = ArrayList<LyricLine>()
        sorted.forEach { (time, text) ->
            val last = merged.lastOrNull()
            if (last != null && last.timeMs == time) {
                merged[merged.lastIndex] = last.copy(text = last.text + "\n" + text)
            } else {
                merged += LyricLine(time, text)
            }
        }
        return Lyrics(merged, synced = true)
    }

    private fun fractionMs(raw: String): Long {
        if (raw.isEmpty()) return 0L
        val digits = raw.take(3)
        val value = digits.toLongOrNull() ?: return 0L
        return when (digits.length) {
            1 -> value * 100L
            2 -> value * 10L
            else -> value
        }
    }
}
