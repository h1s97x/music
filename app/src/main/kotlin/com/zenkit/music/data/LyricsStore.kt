package com.zenkit.music.data

/** Stores imported lyrics text per track id in [KeyValueStore]. */
class LyricsStore(private val store: KeyValueStore) {
    fun load(trackId: Long): String? = store.getString(KEY_PREFIX + trackId)?.takeIf { it.isNotBlank() }

    fun save(trackId: Long, raw: String) {
        store.putString(KEY_PREFIX + trackId, raw)
    }

    fun remove(trackId: Long) {
        store.remove(KEY_PREFIX + trackId)
    }

    companion object {
        const val KEY_PREFIX = "lyrics_v1_"
    }
}
