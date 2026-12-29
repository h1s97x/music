package com.zenkit.music.data

import com.zenkit.music.domain.library.SortPreference
import com.zenkit.music.domain.library.SortPreferenceCodec

/** Persists the songs-tab sort key and direction across launches. */
class LibraryPreferences(private val store: KeyValueStore) {
    fun load(): SortPreference =
        SortPreferenceCodec.decode(store.getString(KEY_SORT)) ?: SortPreference.DEFAULT

    fun save(preference: SortPreference) {
        store.putString(KEY_SORT, SortPreferenceCodec.encode(preference))
    }

    companion object {
        const val KEY_SORT = "library_sort_v1"
    }
}
