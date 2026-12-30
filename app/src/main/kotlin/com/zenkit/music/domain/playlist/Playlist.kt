package com.zenkit.music.domain.playlist

import com.zenkit.music.domain.model.Track

/** A user-curated, ordered list of track ids. */
data class Playlist(
    val id: String,
    val name: String,
    val trackIds: List<Long> = emptyList(),
)

enum class PlaylistNameError { EMPTY, DUPLICATE }

/** Pure playlist rules shared by the UI and the persistence codec. */
object PlaylistOps {
    const val MAX_NAME_LENGTH = 40

    fun sanitizeName(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").take(MAX_NAME_LENGTH)

    fun nameError(raw: String, playlists: List<Playlist>, ignoreId: String? = null): PlaylistNameError? {
        val name = sanitizeName(raw)
        if (name.isEmpty()) return PlaylistNameError.EMPTY
        val duplicate = playlists.any { it.id != ignoreId && it.name.equals(name, ignoreCase = true) }
        return if (duplicate) PlaylistNameError.DUPLICATE else null
    }

    fun create(playlists: List<Playlist>, id: String, name: String, trackIds: List<Long> = emptyList()): List<Playlist> {
        if (id.isBlank() || playlists.any { it.id == id } || nameError(name, playlists) != null) return playlists
        return playlists + Playlist(id = id, name = sanitizeName(name), trackIds = trackIds.filter { it > 0L }.distinct())
    }

    fun rename(playlists: List<Playlist>, id: String, name: String): List<Playlist> {
        if (nameError(name, playlists, ignoreId = id) != null) return playlists
        val clean = sanitizeName(name)
        return playlists.map { if (it.id == id) it.copy(name = clean) else it }
    }

    fun delete(playlists: List<Playlist>, id: String): List<Playlist> = playlists.filterNot { it.id == id }

    /** Appends [trackIds] that are not already in the playlist, preserving order. */
    fun addTracks(playlists: List<Playlist>, id: String, trackIds: List<Long>): List<Playlist> =
        playlists.map { playlist ->
            if (playlist.id != id) return@map playlist
            val merged = LinkedHashSet(playlist.trackIds)
            trackIds.forEach { if (it > 0L) merged.add(it) }
            playlist.copy(trackIds = merged.toList())
        }

    fun removeTrack(playlists: List<Playlist>, id: String, trackId: Long): List<Playlist> =
        playlists.map { playlist ->
            if (playlist.id == id) playlist.copy(trackIds = playlist.trackIds.filterNot { it == trackId }) else playlist
        }

    /** Moves the track at [fromIndex] to [toIndex] inside one playlist; out-of-range moves are ignored. */
    fun moveTrack(playlists: List<Playlist>, id: String, fromIndex: Int, toIndex: Int): List<Playlist> =
        playlists.map { playlist ->
            if (playlist.id != id) return@map playlist
            val ids = playlist.trackIds
            if (fromIndex !in ids.indices || toIndex !in ids.indices || fromIndex == toIndex) return@map playlist
            val moved = ids.toMutableList()
            moved.add(toIndex, moved.removeAt(fromIndex))
            playlist.copy(trackIds = moved)
        }

    /** Resolves stored ids against the scanned library in playlist order, skipping tracks that disappeared. */
    fun resolveTracks(trackIds: List<Long>, tracks: List<Track>): List<Track> {
        if (trackIds.isEmpty() || tracks.isEmpty()) return emptyList()
        val byId = tracks.associateBy { it.id }
        return trackIds.mapNotNull { byId[it] }
    }
}

/** Tolerant line-based persistence codec for playlists. */
object PlaylistCodec {
    private const val VERSION = "v1"

    fun encode(playlists: List<Playlist>): String {
        if (playlists.isEmpty()) return ""
        return buildString {
            append(VERSION).append('\n')
            playlists.forEach { playlist ->
                append(escape(playlist.id))
                append('|').append(escape(playlist.name))
                append('|').append(playlist.trackIds.joinToString(","))
                append('\n')
            }
        }.trimEnd('\n')
    }

    fun decode(raw: String?): List<Playlist> {
        if (raw.isNullOrBlank()) return emptyList()
        val lines = raw.lines().filter { it.isNotBlank() }
        if (lines.firstOrNull()?.trim() != VERSION) return emptyList()
        val seenIds = HashSet<String>()
        val result = ArrayList<Playlist>()
        for (line in lines.drop(1)) {
            val parts = splitEscaped(line)
            if (parts.size < 3) continue
            val id = unescape(parts[0])
            val name = PlaylistOps.sanitizeName(unescape(parts[1]))
            if (id.isBlank() || name.isEmpty() || !seenIds.add(id)) continue
            val trackIds = parts[2].split(',').mapNotNull { it.trim().toLongOrNull() }.filter { it > 0L }.distinct()
            result += Playlist(id = id, name = name, trackIds = trackIds)
        }
        return result
    }

    private fun escape(value: String): String = buildString {
        value.forEach { ch ->
            when (ch) {
                '\\' -> append("\\\\")
                '|' -> append("\\p")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                else -> append(ch)
            }
        }
    }

    private fun splitEscaped(line: String): List<String> {
        val parts = ArrayList<String>()
        val current = StringBuilder()
        var escaped = false
        for (ch in line) {
            if (escaped) {
                current.append('\\').append(ch)
                escaped = false
            } else when (ch) {
                '\\' -> escaped = true
                '|' -> {
                    parts += current.toString()
                    current.clear()
                }
                else -> current.append(ch)
            }
        }
        if (escaped) current.append('\\')
        parts += current.toString()
        return parts
    }

    private fun unescape(value: String): String = buildString {
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '\\' && i + 1 < value.length) {
                when (val next = value[i + 1]) {
                    '\\' -> append('\\')
                    'p' -> append('|')
                    'n' -> append('\n')
                    'r' -> append('\r')
                    else -> append(next)
                }
                i += 2
            } else {
                append(ch)
                i++
            }
        }
    }
}
