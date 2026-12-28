package com.zenkit.music.domain.playback

import com.zenkit.music.domain.model.Track

data class PlaybackSnapshot(
    val tracks: List<Track> = emptyList(),
    val order: List<Int> = emptyList(),
    val cursor: Int = 0,
    val positionMs: Long = 0L,
    val repeatMode: RepeatMode = RepeatMode.ALL,
    val shuffle: Boolean = false,
) {
    companion object {
        val EMPTY = PlaybackSnapshot()
    }
}

/** Line-based persistence format; tolerant to corrupt input (returns null). */
object PlaybackStateCodec {
    const val VERSION = "music-playback-v1"
    private const val FIELD_SEP = '\t'
    private const val TRACK_FIELDS = 13

    fun encode(snapshot: PlaybackSnapshot): String {
        if (snapshot.tracks.isEmpty()) return ""
        return buildString {
            append(VERSION).append('\n')
            append("queue").append(FIELD_SEP)
                .append(snapshot.tracks.size).append(FIELD_SEP)
                .append(snapshot.cursor).append(FIELD_SEP)
                .append(snapshot.positionMs.coerceAtLeast(0L)).append(FIELD_SEP)
                .append(snapshot.repeatMode.name).append(FIELD_SEP)
                .append(if (snapshot.shuffle) "1" else "0").append(FIELD_SEP)
                .append(snapshot.order.joinToString(",")).append('\n')
            for (track in snapshot.tracks) {
                append("track").append(FIELD_SEP)
                append(track.id).append(FIELD_SEP)
                append(escape(track.title)).append(FIELD_SEP)
                append(escape(track.artist)).append(FIELD_SEP)
                append(escape(track.album)).append(FIELD_SEP)
                append(track.albumId).append(FIELD_SEP)
                append(track.durationMs).append(FIELD_SEP)
                append(escape(track.uri)).append(FIELD_SEP)
                append(escape(track.path.orEmpty())).append(FIELD_SEP)
                append(track.trackNumber).append(FIELD_SEP)
                append(track.year).append(FIELD_SEP)
                append(track.dateAddedSec).append(FIELD_SEP)
                append(escape(track.mimeType.orEmpty())).append(FIELD_SEP)
                append(escape(track.displayName.orEmpty()))
                append('\n')
            }
        }
    }

    fun decode(text: String?): PlaybackSnapshot? {
        if (text.isNullOrBlank()) return null
        // Android's XML serializer may leave trailing whitespace or CR after the final newline.
        val lines = text.split('\n').map { it.trimEnd('\r') }.dropLastWhile { it.isBlank() }
        if (lines.size < 2 || lines.first() != VERSION) return null
        val header = lines[1].split(FIELD_SEP)
        if (header.size < 7 || header[0] != "queue") return null
        val count = header[1].toIntOrNull() ?: return null
        val cursor = header[2].toIntOrNull() ?: return null
        val positionMs = header[3].toLongOrNull() ?: return null
        val repeatMode = runCatching { RepeatMode.valueOf(header[4]) }.getOrNull() ?: return null
        val shuffle = when (header[5]) {
            "1" -> true
            "0" -> false
            else -> return null
        }
        val order = header[6].split(',').mapNotNull { it.trim().toIntOrNull() }
        if (count <= 0 || lines.size - 2 != count) return null

        val tracks = ArrayList<Track>(count)
        for (i in 0 until count) {
            val fields = lines[2 + i].split(FIELD_SEP)
            if (fields.size != TRACK_FIELDS + 1 || fields[0] != "track") return null
            val id = fields[1].toLongOrNull() ?: return null
            val albumId = fields[5].toLongOrNull() ?: return null
            val durationMs = fields[6].toLongOrNull() ?: return null
            val trackNumber = fields[9].toIntOrNull() ?: return null
            val year = fields[10].toIntOrNull() ?: return null
            val dateAddedSec = fields[11].toLongOrNull() ?: return null
            tracks += Track(
                id = id,
                title = unescape(fields[2]),
                artist = unescape(fields[3]),
                album = unescape(fields[4]),
                albumId = albumId,
                durationMs = durationMs.coerceAtLeast(0L),
                uri = unescape(fields[7]),
                path = unescape(fields[8]).ifEmpty { null },
                trackNumber = trackNumber.coerceAtLeast(0),
                year = year.coerceAtLeast(0),
                dateAddedSec = dateAddedSec.coerceAtLeast(0L),
                mimeType = unescape(fields[12]).ifEmpty { null },
                displayName = unescape(fields[13]).ifEmpty { null },
            )
        }
        val queue = PlaybackQueue.sanitize(count, order, cursor, repeatMode, shuffle)
        return PlaybackSnapshot(
            tracks = tracks,
            order = queue.order,
            cursor = queue.cursor,
            positionMs = positionMs.coerceAtLeast(0L),
            repeatMode = repeatMode,
            shuffle = shuffle,
        )
    }

    fun escape(value: String): String = buildString(value.length) {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '\t' -> append("\\t")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                else -> append(ch)
            }
        }
    }

    fun unescape(value: String): String {
        if ('\\' !in value) return value
        val out = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '\\' && i + 1 < value.length) {
                when (val next = value[i + 1]) {
                    '\\' -> out.append('\\')
                    't' -> out.append('\t')
                    'n' -> out.append('\n')
                    'r' -> out.append('\r')
                    else -> {
                        out.append('\\')
                        out.append(next)
                    }
                }
                i += 2
            } else {
                out.append(ch)
                i++
            }
        }
        return out.toString()
    }
}
