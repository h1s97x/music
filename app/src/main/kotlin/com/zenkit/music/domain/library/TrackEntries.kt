package com.zenkit.music.domain.library

import com.zenkit.music.domain.model.Track

/**
 * Metadata snapshot kept for a media id so playlists, favorites and recent plays keep a readable
 * record even after the audio file disappears from the device.
 */
data class StoredTrack(
    val mediaId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val path: String,
)

/** A track plus whether its file is still present; unavailable entries stay visible but greyed out. */
data class TrackEntry(val track: Track, val available: Boolean)

/** Pure rules for turning stored ids into displayable entries, including files that went missing. */
object TrackEntries {
    fun snapshot(track: Track): StoredTrack = StoredTrack(
        mediaId = track.id,
        title = track.title,
        artist = track.artist,
        album = track.album,
        albumId = track.albumId,
        durationMs = track.durationMs,
        path = track.path.orEmpty(),
    )

    /** Rebuilds a display-only track for a stored record; [Track.uri] stays empty because the file is gone. */
    fun placeholder(record: StoredTrack): Track = Track(
        id = record.mediaId,
        title = record.title,
        artist = record.artist,
        album = record.album,
        albumId = record.albumId,
        durationMs = record.durationMs,
        uri = "",
        path = record.path.ifEmpty { null },
    )

    /**
     * Resolves [ids] in order: live library tracks win, stored records fill in for files that are no
     * longer scanned, and ids with neither record are dropped.
     */
    fun resolve(ids: List<Long>, live: List<Track>, stored: List<StoredTrack>): List<TrackEntry> {
        if (ids.isEmpty()) return emptyList()
        val liveById = live.associateBy { it.id }
        val storedById = stored.associateBy { it.mediaId }
        val seen = HashSet<Long>()
        val result = ArrayList<TrackEntry>(ids.size)
        ids.forEach { id ->
            if (!seen.add(id)) return@forEach
            val track = liveById[id]
            if (track != null) {
                result += TrackEntry(track, available = true)
            } else {
                val record = storedById[id] ?: return@forEach
                result += TrackEntry(placeholder(record), available = false)
            }
        }
        return result
    }

    fun available(entries: List<TrackEntry>): List<Track> = entries.filter { it.available }.map { it.track }
}
