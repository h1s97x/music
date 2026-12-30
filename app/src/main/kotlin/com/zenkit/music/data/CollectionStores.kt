package com.zenkit.music.data

import com.zenkit.music.data.db.FavoriteDao
import com.zenkit.music.data.db.FavoriteEntity
import com.zenkit.music.data.db.RecentPlayDao
import com.zenkit.music.data.db.RecentPlayEntity
import com.zenkit.music.data.db.TrackDao
import com.zenkit.music.data.db.TrackEntity
import com.zenkit.music.domain.library.StoredTrack
import com.zenkit.music.domain.library.TrackEntries
import com.zenkit.music.domain.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Metadata snapshots for referenced tracks. Keeping them lets playlists, favorites and recent plays
 * show a greyed-out record instead of silently dropping an entry when a file disappears.
 */
class TrackRecordStore(private val trackDao: TrackDao) {
    val records: Flow<List<StoredTrack>> = trackDao.observeAll().map { rows -> rows.map { it.toStored() } }

    /** Snapshots a few tracks right before they are referenced. */
    suspend fun remember(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        trackDao.upsertAll(tracks.map { track -> TrackEntries.snapshot(track).toEntity(System.currentTimeMillis()) })
    }

    /** Refreshes snapshots from a library scan and drops everything no collection references. */
    suspend fun sync(tracks: List<Track>) {
        if (tracks.isNotEmpty()) {
            val timestamp = System.currentTimeMillis()
            trackDao.upsertAll(tracks.map { track -> TrackEntries.snapshot(track).toEntity(timestamp) })
        }
        trackDao.deleteUnreferenced()
    }

    private fun TrackEntity.toStored() = StoredTrack(
        mediaId = mediaId,
        title = title,
        artist = artist,
        album = album,
        albumId = albumId,
        durationMs = durationMs,
        path = path,
    )

    private fun StoredTrack.toEntity(updatedAt: Long) = TrackEntity(
        mediaId = mediaId,
        title = title,
        artist = artist,
        album = album,
        albumId = albumId,
        durationMs = durationMs,
        path = path,
        updatedAt = updatedAt,
    )
}

class FavoritesRepository(
    private val favoriteDao: FavoriteDao,
    private val records: TrackRecordStore,
) {
    val favoriteIds: Flow<List<Long>> = favoriteDao.observeFavorites().map { rows -> rows.map { it.mediaId } }

    suspend fun isFavorite(mediaId: Long): Boolean = favoriteDao.isFavorite(mediaId)

    suspend fun setFavorite(track: Track, favorite: Boolean) {
        if (favorite) {
            records.remember(listOf(track))
            favoriteDao.insert(FavoriteEntity(mediaId = track.id, addedAt = System.currentTimeMillis()))
        } else {
            favoriteDao.delete(track.id)
            records.sync(emptyList())
        }
    }

    /** Flips the favorite flag and returns the new state. */
    suspend fun toggle(track: Track): Boolean {
        val next = !isFavorite(track.id)
        setFavorite(track, next)
        return next
    }
}

class RecentPlaysRepository(
    private val recentPlayDao: RecentPlayDao,
    private val records: TrackRecordStore,
) {
    val recentIds: Flow<List<Long>> = recentPlayDao.observeRecent(MAX_ENTRIES).map { rows -> rows.map { it.mediaId } }

    suspend fun record(track: Track) {
        records.remember(listOf(track))
        recentPlayDao.upsert(RecentPlayEntity(mediaId = track.id, playedAt = System.currentTimeMillis()))
        recentPlayDao.trim(MAX_ENTRIES)
        records.sync(emptyList())
    }

    companion object {
        const val MAX_ENTRIES = 100
    }
}
