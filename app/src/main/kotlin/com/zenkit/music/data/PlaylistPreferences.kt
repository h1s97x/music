package com.zenkit.music.data

import com.zenkit.music.domain.playlist.Playlist
import com.zenkit.music.domain.playlist.PlaylistCodec

class PlaylistPreferences(private val store: KeyValueStore) {
    fun load(): List<Playlist> = PlaylistCodec.decode(store.getString(KEY_PLAYLISTS))

    fun save(playlists: List<Playlist>) {
        val encoded = PlaylistCodec.encode(playlists)
        if (encoded.isEmpty()) store.remove(KEY_PLAYLISTS) else store.putString(KEY_PLAYLISTS, encoded)
    }

    companion object {
        const val KEY_PLAYLISTS = "playlists_v1"
    }
}
