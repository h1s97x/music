package com.zenkit.music.domain.library

import com.zenkit.music.domain.model.Track
import java.text.Collator
import java.util.Locale

/**
 * Builds albums / artists / folders from a flat track list.
 * Pure Kotlin so grouping and ordering can be verified on the JVM.
 */
object LibraryOrganizer {
    fun organize(rawTracks: List<Track>): LibrarySnapshot {
        val collator = zhCollator()
        val tracks = rawTracks
            .distinctBy { it.id }
            .sortedWith(trackOrder(collator))
        if (tracks.isEmpty()) return LibrarySnapshot()

        val albums = buildAlbums(tracks, collator)
        val artists = buildArtists(tracks, albums, collator)
        val folders = buildFolders(tracks, collator)
        return LibrarySnapshot(
            tracks = tracks,
            albums = albums,
            artists = artists,
            folders = folders,
        )
    }

    fun zhCollator(): Collator = Collator.getInstance(Locale.CHINA)

    private fun trackOrder(collator: Collator): Comparator<Track> =
        compareBy<Track> { it.trackNumber.takeIf { n -> n > 0 } ?: Int.MAX_VALUE }
            .thenComparator { a, b -> collator.compare(a.title, b.title) }
            .thenBy { it.id }

    private fun albumKey(track: Track): String =
        if (track.albumId > 0L) "id:${track.albumId}"
        else "name:${track.album.lowercase(Locale.ROOT)}|${track.artist.lowercase(Locale.ROOT)}"

    private fun buildAlbums(tracks: List<Track>, collator: Collator): List<Album> {
        val grouped = LinkedHashMap<String, MutableList<Track>>()
        for (track in tracks) {
            grouped.getOrPut(albumKey(track)) { mutableListOf() }.add(track)
        }
        val sortedGroups = grouped.entries.sortedWith { a, b ->
            val albumA = a.value.first()
            val albumB = b.value.first()
            val byName = collator.compare(albumA.album, albumB.album)
            if (byName != 0) byName else albumA.albumId.compareTo(albumB.albumId)
        }
        return sortedGroups.mapIndexed { index, (_, albumTracks) ->
            val sortedTracks = albumTracks.sortedWith(trackOrder(collator))
            val first = sortedTracks.first()
            val albumArtist = dominantArtist(sortedTracks)
            val storedId = first.albumId.takeIf { it > 0L }
            Album(
                id = storedId ?: -(index + 1L),
                albumId = storedId ?: 0L,
                name = first.album,
                artist = albumArtist,
                year = sortedTracks.firstOrNull { it.year > 0 }?.year ?: 0,
                trackCount = sortedTracks.size,
                durationMs = sortedTracks.sumOf { it.durationMs },
                tracks = sortedTracks,
            )
        }
    }

    private fun dominantArtist(tracks: List<Track>): String {
        val counts = LinkedHashMap<String, Int>()
        for (track in tracks) counts[track.artist] = (counts[track.artist] ?: 0) + 1
        return counts.maxByOrNull { it.value }?.key ?: tracks.first().artist
    }

    private fun buildArtists(tracks: List<Track>, albums: List<Album>, collator: Collator): List<Artist> {
        val grouped = LinkedHashMap<String, MutableList<Track>>()
        for (track in tracks) {
            grouped.getOrPut(track.artist.lowercase(Locale.ROOT)) { mutableListOf() }.add(track)
        }
        return grouped.values
            .map { artistTracks ->
                val name = dominantArtist(artistTracks)
                val sortedTracks = artistTracks.sortedWith(
                    Comparator<Track> { a, b -> collator.compare(a.album, b.album) }
                        .thenBy { it.trackNumber.takeIf { n -> n > 0 } ?: Int.MAX_VALUE }
                        .thenComparator { a, b -> collator.compare(a.title, b.title) },
                )
                val ownAlbums = albums
                    .filter { album -> album.tracks.any { it.artist.equals(name, ignoreCase = true) } }
                    .map { album ->
                        val ownTracks = album.tracks.filter { it.artist.equals(name, ignoreCase = true) }
                        if (ownTracks.size == album.tracks.size) album
                        else album.copy(tracks = ownTracks, trackCount = ownTracks.size, durationMs = ownTracks.sumOf { it.durationMs })
                    }
                Artist(
                    name = name,
                    trackCount = artistTracks.size,
                    albumCount = ownAlbums.size,
                    durationMs = artistTracks.sumOf { it.durationMs },
                    albums = ownAlbums,
                    tracks = sortedTracks,
                )
            }
            .sortedWith { a, b -> collator.compare(a.name, b.name) }
    }

    private fun buildFolders(tracks: List<Track>, collator: Collator): List<Folder> {
        val grouped = LinkedHashMap<String, MutableList<Track>>()
        for (track in tracks) {
            val key = track.folderPath ?: ""
            grouped.getOrPut(key) { mutableListOf() }.add(track)
        }
        return grouped.entries
            .map { (path, folderTracks) ->
                val sortedTracks = folderTracks.sortedWith(trackOrder(collator))
                Folder(
                    path = path,
                    name = sortedTracks.first().folderName,
                    trackCount = sortedTracks.size,
                    durationMs = sortedTracks.sumOf { it.durationMs },
                    tracks = sortedTracks,
                )
            }
            .sortedWith { a, b ->
                val byName = collator.compare(a.name, b.name)
                if (byName != 0) byName else a.path.compareTo(b.path)
            }
    }
}
