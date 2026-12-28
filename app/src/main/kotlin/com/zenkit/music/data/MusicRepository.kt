package com.zenkit.music.data

import com.zenkit.music.domain.library.LibraryOrganizer
import com.zenkit.music.domain.library.LibrarySnapshot
import com.zenkit.music.domain.playback.PlaybackSnapshot
import com.zenkit.music.domain.playback.PlaybackStateCodec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MusicRepository(private val source: MediaStoreAudioSource) {
    private val _library = MutableStateFlow(LibrarySnapshot())
    val library: StateFlow<LibrarySnapshot> = _library.asStateFlow()

    suspend fun refresh(): LibrarySnapshot {
        val snapshot = LibraryOrganizer.organize(source.loadTracks())
        _library.value = snapshot
        return snapshot
    }

    fun clear() {
        _library.value = LibrarySnapshot()
    }
}

class PlaybackPreferences(private val store: KeyValueStore) {
    fun load(): PlaybackSnapshot =
        PlaybackStateCodec.decode(store.getString(KEY_PLAYBACK)) ?: PlaybackSnapshot.EMPTY

    fun save(snapshot: PlaybackSnapshot) {
        val encoded = PlaybackStateCodec.encode(snapshot)
        if (encoded.isEmpty()) store.remove(KEY_PLAYBACK) else store.putString(KEY_PLAYBACK, encoded)
    }

    companion object {
        const val KEY_PLAYBACK = "playback_snapshot_v1"
    }
}
