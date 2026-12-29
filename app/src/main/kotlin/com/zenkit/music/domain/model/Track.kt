package com.zenkit.music.domain.model

object TrackDefaults {
    const val UNKNOWN_TITLE = "未知歌曲"
    const val UNKNOWN_ARTIST = "未知歌手"
    const val UNKNOWN_ALBUM = "未知专辑"
    const val UNKNOWN_FOLDER = "未知文件夹"
}

data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val uri: String,
    val path: String? = null,
    val trackNumber: Int = 0,
    val year: Int = 0,
    val dateAddedSec: Long = 0,
    val mimeType: String? = null,
    val displayName: String? = null,
) {
    val folderPath: String? get() = FolderPaths.folderOf(path)
    val folderName: String get() = FolderPaths.folderName(path)
}

/** Pure path helpers so folder grouping can be unit tested on the JVM. */
object FolderPaths {
    fun folderOf(path: String?): String? {
        val normalized = normalize(path) ?: return null
        val slash = normalized.lastIndexOf('/')
        if (slash < 0) return null
        return if (slash == 0) "/" else normalized.substring(0, slash)
    }

    fun folderName(path: String?): String {
        val folder = folderOf(path) ?: return TrackDefaults.UNKNOWN_FOLDER
        if (folder == "/") return "/"
        val name = folder.substringAfterLast('/')
        return name.ifBlank { TrackDefaults.UNKNOWN_FOLDER }
    }

    fun fileName(path: String?): String? {
        val normalized = normalize(path) ?: return null
        return normalized.substringAfterLast('/').ifBlank { null }
    }

    private fun normalize(path: String?): String? {
        val raw = path?.trim().orEmpty()
        if (raw.isEmpty()) return null
        if (raw.startsWith("content://", ignoreCase = true)) return null
        val unified = raw.replace('\\', '/').trimEnd('/')
        return unified.ifEmpty { null }
    }
}

/** Normalizes raw MediaStore values into a display-ready [Track]. */
object TrackFactory {
    fun create(
        id: Long,
        title: String?,
        artist: String?,
        album: String?,
        albumId: Long?,
        durationMs: Long?,
        uri: String,
        path: String? = null,
        trackNumber: Int? = null,
        year: Int? = null,
        dateAddedSec: Long? = null,
        mimeType: String? = null,
        displayName: String? = null,
    ): Track {
        val cleanDisplayName = clean(displayName)
        val cleanTitle = clean(title)
            ?: titleFromFileName(cleanDisplayName)
            ?: titleFromFileName(FolderPaths.fileName(path))
            ?: TrackDefaults.UNKNOWN_TITLE
        return Track(
            id = id,
            title = cleanTitle,
            artist = clean(artist) ?: TrackDefaults.UNKNOWN_ARTIST,
            album = clean(album) ?: TrackDefaults.UNKNOWN_ALBUM,
            albumId = albumId ?: 0L,
            durationMs = (durationMs ?: 0L).coerceAtLeast(0L),
            uri = uri,
            path = path?.trim()?.ifEmpty { null },
            trackNumber = (trackNumber ?: 0).coerceAtLeast(0),
            year = (year ?: 0).coerceAtLeast(0),
            dateAddedSec = (dateAddedSec ?: 0L).coerceAtLeast(0L),
            mimeType = mimeType?.trim()?.ifEmpty { null },
            displayName = cleanDisplayName,
        )
    }

    /** Trims values and treats MediaStore's literal "<unknown>" placeholder as missing. */
    private fun clean(value: String?): String? {
        val trimmed = value?.trim()?.ifEmpty { null } ?: return null
        return trimmed.takeUnless { it.equals("<unknown>", ignoreCase = true) }
    }

    /**
     * Derives a title from a file name by dropping its extension. Names that would leave an empty
     * stem (like ".mp3") keep the full name instead of falling through to the unknown placeholder.
     */
    private fun titleFromFileName(name: String?): String? {
        val cleaned = clean(name) ?: return null
        val stem = cleaned.substringBeforeLast('.').ifBlank { cleaned }
        return clean(stem)
    }
}
