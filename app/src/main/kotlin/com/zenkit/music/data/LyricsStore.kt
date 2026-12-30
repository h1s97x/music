package com.zenkit.music.data

/**
 * Legacy home of imported lyrics: one preference entry per track id.
 *
 * Imports now live in [LyricsFileStore]; this class only reads what an older install left behind and
 * moves it over once.
 */
class LyricsStore(private val store: KeyValueStore) {
    fun load(trackId: Long): String? = store.getString(KEY_PREFIX + trackId)?.takeIf { it.isNotBlank() }

    fun save(trackId: Long, raw: String) {
        store.putString(KEY_PREFIX + trackId, raw)
    }

    fun remove(trackId: Long) {
        store.remove(KEY_PREFIX + trackId)
    }

    /**
     * Moves every legacy entry into [files] and drops the preference keys it moved.
     * Returns the number of entries that could not be written; the marker is only stored when that
     * is zero, so a failed write is retried on the next start instead of being silently lost.
     */
    fun migrateTo(files: LyricsFileStore): Int {
        if (store.getString(KEY_MIGRATED) == MIGRATED) return 0
        var failed = 0
        legacyEntries().forEach { (trackId, raw) ->
            if (files.save(trackId, raw)) {
                store.remove(KEY_PREFIX + trackId)
            } else {
                failed++
            }
        }
        if (failed == 0) store.putString(KEY_MIGRATED, MIGRATED)
        return failed
    }

    /** Track ids that still have a legacy entry, in ascending id order so a migration is repeatable. */
    fun legacyEntries(): List<Pair<Long, String>> = store.keys()
        .filter { it.startsWith(KEY_PREFIX) }
        .mapNotNull { key ->
            val id = key.removePrefix(KEY_PREFIX).toLongOrNull() ?: return@mapNotNull null
            val raw = store.getString(key)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            id to raw
        }
        .sortedBy { it.first }

    companion object {
        const val KEY_PREFIX = "lyrics_v1_"
        const val KEY_MIGRATED = "lyrics_files_migrated_v1"
        private const val MIGRATED = "1"
    }
}
