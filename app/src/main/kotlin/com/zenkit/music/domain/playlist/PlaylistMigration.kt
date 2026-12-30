package com.zenkit.music.domain.playlist

/**
 * One-time import of the legacy SharedPreferences playlists into the database. Rows already in the
 * database win, legacy playlists with a known id are skipped, and a colliding name is suffixed so
 * the name-uniqueness rule keeps holding after the import.
 */
object PlaylistMigration {
    private const val FALLBACK_NAME = "歌单"

    fun merge(legacy: List<Playlist>, existing: List<Playlist>): List<Playlist> {
        if (legacy.isEmpty()) return existing
        val ids = existing.mapTo(HashSet()) { it.id }
        val names = existing.mapTo(HashSet()) { it.name.lowercase() }
        val imported = ArrayList<Playlist>()
        legacy.forEach { playlist ->
            if (playlist.id.isBlank() || !ids.add(playlist.id)) return@forEach
            val name = uniqueName(playlist.name, names)
            names += name.lowercase()
            val trackIds = playlist.trackIds.filter { it > 0L }.distinct()
            imported += Playlist(id = playlist.id, name = name, trackIds = trackIds)
        }
        return existing + imported
    }

    private fun uniqueName(raw: String, taken: MutableSet<String>): String {
        val base = PlaylistOps.sanitizeName(raw).ifEmpty { FALLBACK_NAME }
        if (base.lowercase() !in taken) return base
        var index = 2
        while (true) {
            val suffix = " ($index)"
            val room = (PlaylistOps.MAX_NAME_LENGTH - suffix.length).coerceAtLeast(1)
            val candidate = PlaylistOps.sanitizeName(base.take(room) + suffix)
            if (candidate.lowercase() !in taken) return candidate
            index++
        }
    }
}
