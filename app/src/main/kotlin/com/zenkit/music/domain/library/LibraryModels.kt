package com.zenkit.music.domain.library

import com.zenkit.music.domain.model.Track

data class Album(
    val id: Long,
    val albumId: Long,
    val name: String,
    val artist: String,
    val year: Int,
    val trackCount: Int,
    val durationMs: Long,
    val tracks: List<Track>,
)

data class Artist(
    val name: String,
    val trackCount: Int,
    val albumCount: Int,
    val durationMs: Long,
    val albums: List<Album>,
    val tracks: List<Track>,
)

data class Folder(
    val path: String,
    val name: String,
    val trackCount: Int,
    val durationMs: Long,
    val tracks: List<Track>,
)

data class LibrarySnapshot(
    val tracks: List<Track> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val folders: List<Folder> = emptyList(),
) {
    val isEmpty: Boolean get() = tracks.isEmpty()
}
