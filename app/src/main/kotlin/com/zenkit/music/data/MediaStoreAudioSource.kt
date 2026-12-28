package com.zenkit.music.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.zenkit.music.domain.model.Track
import com.zenkit.music.domain.model.TrackFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Queries local audio files from MediaStore. Never touches the network. */
class MediaStoreAudioSource(private val context: Context) {

    suspend fun loadTracks(): List<Track> = withContext(Dispatchers.IO) {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val columns = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DISPLAY_NAME,
        )
        // relative_path only exists from Android 10 (API 29); asking for it earlier fails the query.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            columns += MediaStore.MediaColumns.RELATIVE_PATH
        }
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 1000"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        val cursor = try {
            context.contentResolver.query(collection, columns.toTypedArray(), selection, null, sortOrder)
        } catch (e: SecurityException) {
            null
        }
        if (cursor == null) return@withContext emptyList<Track>()

        val tracks = ArrayList<Track>()
        cursor.use { c ->
            val idIdx = c.getColumnIndex(MediaStore.Audio.Media._ID)
            if (idIdx < 0) return@use
            val titleIdx = c.getColumnIndex(MediaStore.Audio.Media.TITLE)
            val artistIdx = c.getColumnIndex(MediaStore.Audio.Media.ARTIST)
            val albumIdx = c.getColumnIndex(MediaStore.Audio.Media.ALBUM)
            val albumIdIdx = c.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
            val durationIdx = c.getColumnIndex(MediaStore.Audio.Media.DURATION)
            val dataIdx = c.getColumnIndex(MediaStore.Audio.Media.DATA)
            val trackIdx = c.getColumnIndex(MediaStore.Audio.Media.TRACK)
            val yearIdx = c.getColumnIndex(MediaStore.Audio.Media.YEAR)
            val dateAddedIdx = c.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
            val mimeIdx = c.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
            val nameIdx = c.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
            val relativeIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                c.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
            } else {
                -1
            }

            while (c.moveToNext()) {
                val id = c.getLong(idIdx)
                val displayName = c.optString(nameIdx)
                val relative = c.optString(relativeIdx)
                val dataPath = c.optString(dataIdx)
                val path = dataPath?.takeIf { it.isNotBlank() }
                    ?: relative?.takeIf { it.isNotBlank() }?.let { rel ->
                        "/" + rel.trim('/') + "/" + displayName.orEmpty()
                    }
                val uri: String = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id).toString()
                tracks += TrackFactory.create(
                    id = id,
                    title = c.optString(titleIdx),
                    artist = c.optString(artistIdx),
                    album = c.optString(albumIdx),
                    albumId = c.optLong(albumIdIdx),
                    durationMs = c.optLong(durationIdx),
                    uri = uri,
                    path = path,
                    trackNumber = c.optInt(trackIdx),
                    year = c.optInt(yearIdx),
                    dateAddedSec = c.optLong(dateAddedIdx),
                    mimeType = c.optString(mimeIdx),
                    displayName = displayName,
                )
            }
        }
        tracks
    }

    private fun android.database.Cursor.optString(index: Int): String? =
        if (index >= 0 && !isNull(index)) getString(index) else null

    private fun android.database.Cursor.optLong(index: Int): Long =
        if (index >= 0 && !isNull(index)) getLong(index) else 0L

    private fun android.database.Cursor.optInt(index: Int): Int =
        if (index >= 0 && !isNull(index)) getInt(index) else 0

    companion object {
        fun albumArtUri(albumId: Long): Uri? =
            if (albumId > 0L) Uri.parse("content://media/external/audio/albumart/$albumId") else null
    }
}
