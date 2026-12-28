package com.zenkit.music.domain.library

import com.zenkit.music.domain.model.Track
import java.util.Locale

/** Multi-keyword, case-insensitive search. Full-width spaces count as separators. */
object LibrarySearch {
    private val separators = Regex("[\\s\\u3000]+")

    fun tokenize(query: String): List<String> =
        query.trim().split(separators).map { it.lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }

    fun filterTracks(tracks: List<Track>, query: String): List<Track> {
        val tokens = tokenize(query)
        if (tokens.isEmpty()) return tracks
        return tracks.filter { track -> matches(trackHaystack(track), tokens) }
    }

    fun filterAlbums(albums: List<Album>, query: String): List<Album> {
        val tokens = tokenize(query)
        if (tokens.isEmpty()) return albums
        return albums.filter { album ->
            val haystack = buildString {
                append(album.name).append(' ').append(album.artist)
                for (track in album.tracks) {
                    append(' ').append(track.title).append(' ').append(track.artist).append(' ').append(track.album)
                }
            }.lowercase(Locale.ROOT)
            matches(haystack, tokens)
        }
    }

    fun filterArtists(artists: List<Artist>, query: String): List<Artist> {
        val tokens = tokenize(query)
        if (tokens.isEmpty()) return artists
        return artists.filter { artist ->
            val haystack = buildString {
                append(artist.name)
                for (track in artist.tracks) append(' ').append(track.title).append(' ').append(track.album)
            }.lowercase(Locale.ROOT)
            matches(haystack, tokens)
        }
    }

    fun filterFolders(folders: List<Folder>, query: String): List<Folder> {
        val tokens = tokenize(query)
        if (tokens.isEmpty()) return folders
        return folders.filter { folder ->
            val haystack = buildString {
                append(folder.name).append(' ').append(folder.path)
                for (track in folder.tracks) append(' ').append(track.title)
            }.lowercase(Locale.ROOT)
            matches(haystack, tokens)
        }
    }

    private fun trackHaystack(track: Track): String = buildString {
        append(track.title).append(' ')
        append(track.artist).append(' ')
        append(track.album).append(' ')
        track.displayName?.let { append(it).append(' ') }
        append(track.folderName)
    }.lowercase(Locale.ROOT)

    private fun matches(haystack: String, tokens: List<String>): Boolean = tokens.all { haystack.contains(it) }
}
