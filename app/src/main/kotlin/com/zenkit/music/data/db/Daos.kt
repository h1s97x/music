package com.zenkit.music.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks")
    fun observeAll(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE mediaId IN (:mediaIds)")
    suspend fun load(mediaIds: List<Long>): List<TrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<TrackEntity>)

    /** Drops snapshots nothing references any more so the table only holds records that matter. */
    @Query(
        "DELETE FROM tracks WHERE mediaId NOT IN (SELECT mediaId FROM playlist_tracks) " +
            "AND mediaId NOT IN (SELECT mediaId FROM favorites) " +
            "AND mediaId NOT IN (SELECT mediaId FROM recent_plays)",
    )
    suspend fun deleteUnreferenced()
}

@Dao
abstract class PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAt ASC, id ASC")
    abstract fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_tracks ORDER BY playlistId ASC, position ASC")
    abstract fun observePlaylistTracks(): Flow<List<PlaylistTrackEntity>>

    @Query("SELECT * FROM playlists WHERE id = :id")
    abstract suspend fun find(id: String): PlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertPlaylist(entity: PlaylistEntity)

    @Query("DELETE FROM playlists WHERE id = :id")
    abstract suspend fun deletePlaylist(id: String)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    abstract suspend fun clearTracks(playlistId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertTracks(entities: List<PlaylistTrackEntity>)

    /** Rewrites the whole membership of one playlist so reordering never leaves stale positions. */
    @Transaction
    open suspend fun replaceTracks(playlistId: String, mediaIds: List<Long>) {
        clearTracks(playlistId)
        if (mediaIds.isEmpty()) return
        insertTracks(mediaIds.mapIndexed { index, mediaId -> PlaylistTrackEntity(playlistId, mediaId, index) })
    }
}

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites ORDER BY addedAt DESC, mediaId ASC")
    fun observeFavorites(): Flow<List<FavoriteEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE mediaId = :mediaId)")
    suspend fun isFavorite(mediaId: Long): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE mediaId = :mediaId")
    suspend fun delete(mediaId: Long)
}

@Dao
interface RecentPlayDao {
    @Query("SELECT * FROM recent_plays ORDER BY playedAt DESC, mediaId ASC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<RecentPlayEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RecentPlayEntity)

    @Query(
        "DELETE FROM recent_plays WHERE mediaId NOT IN " +
            "(SELECT mediaId FROM recent_plays ORDER BY playedAt DESC, mediaId ASC LIMIT :limit)",
    )
    suspend fun trim(limit: Int)
}
