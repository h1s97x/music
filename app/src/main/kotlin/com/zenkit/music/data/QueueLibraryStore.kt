package com.zenkit.music.data

import com.zenkit.music.domain.playback.QueueLibraryCodec
import com.zenkit.music.domain.playback.SavedQueue

/** Persists the saved-queue library in the app's private key-value store. */
class QueueLibraryStore(private val store: KeyValueStore) {
    fun load(): List<SavedQueue> = QueueLibraryCodec.decode(store.getString(KEY_QUEUES))

    fun save(queues: List<SavedQueue>) {
        val encoded = QueueLibraryCodec.encode(queues)
        if (encoded.isEmpty()) store.remove(KEY_QUEUES) else store.putString(KEY_QUEUES, encoded)
    }

    companion object {
        const val KEY_QUEUES = "saved_queues_v1"
    }
}
