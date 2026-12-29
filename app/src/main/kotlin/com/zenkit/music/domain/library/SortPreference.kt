package com.zenkit.music.domain.library

/** Persisted songs-tab sort choice. */
data class SortPreference(
    val key: TrackSortKey = TrackSortKey.TITLE,
    val ascending: Boolean = true,
) {
    companion object {
        val DEFAULT = SortPreference()
    }
}

/** Tolerant single-line codec: `1;<TrackSortKey>;<asc|desc>`. */
object SortPreferenceCodec {
    private const val VERSION = "1"
    private const val ASC = "asc"
    private const val DESC = "desc"

    fun encode(preference: SortPreference): String =
        "$VERSION;${preference.key.name};${if (preference.ascending) ASC else DESC}"

    fun decode(raw: String?): SortPreference? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.trim().split(';').map { it.trim() }
        if (parts.size != 3 || parts[0] != VERSION) return null
        val key = TrackSortKey.entries.firstOrNull { it.name == parts[1].uppercase() } ?: return null
        val ascending = when (parts[2].lowercase()) {
            ASC -> true
            DESC -> false
            else -> return null
        }
        return SortPreference(key = key, ascending = ascending)
    }
}
