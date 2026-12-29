package com.zenkit.music.data

import com.zenkit.music.domain.playback.EqualizerCodec
import com.zenkit.music.domain.playback.EqualizerSettings

class EqualizerPreferences(private val store: KeyValueStore) {
    fun load(): EqualizerSettings =
        EqualizerCodec.decode(store.getString(KEY_EQUALIZER)) ?: EqualizerSettings()

    fun save(settings: EqualizerSettings) {
        store.putString(KEY_EQUALIZER, EqualizerCodec.encode(settings))
    }

    companion object {
        const val KEY_EQUALIZER = "equalizer_v1"
    }
}
