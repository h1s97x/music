package com.zenkit.music.data

import android.content.Context
import com.zenkit.music.domain.lyrics.LyricsText
import java.io.File

/**
 * Imported lyrics live in app-private storage as `filesDir/lyrics/<mediaId>.lrc`, so an import keeps
 * working after the source document is revoked and never touches the shared music folder.
 */
class LyricsFileStore(private val context: Context) {
    private val lyricsDir: File get() = File(context.filesDir, LYRICS_DIR)

    fun fileFor(trackId: Long): File? = if (trackId <= 0L) null else File(lyricsDir, "$trackId.lrc")

    fun has(trackId: Long): Boolean = fileFor(trackId)?.let { it.isFile && it.length() > 0L } == true

    /** Decoded text of the imported file, or null when this track has no import. */
    fun load(trackId: Long): String? {
        val file = fileFor(trackId) ?: return null
        if (!file.isFile || file.length() <= 0L) return null
        return runCatching { LyricsText.decode(file.readBytes()) }.getOrNull()
    }

    /** Writes UTF-8 text through a temp file so an interrupted import never leaves a half file. */
    fun save(trackId: Long, text: String): Boolean {
        val file = fileFor(trackId) ?: return false
        return runCatching {
            val dir = file.parentFile ?: return@runCatching false
            dir.mkdirs()
            val tmp = File(dir, file.name + ".tmp")
            tmp.writeText(text, Charsets.UTF_8)
            tmp.renameTo(file) || (file.delete() && tmp.renameTo(file))
        }.getOrDefault(false)
    }

    fun remove(trackId: Long): Boolean = fileFor(trackId)?.let { it.isFile && it.delete() } ?: false

    companion object {
        const val LYRICS_DIR = "lyrics"
    }
}
