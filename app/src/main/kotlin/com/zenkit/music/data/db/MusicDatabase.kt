package com.zenkit.music.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration

/**
 * Room database for playlists, favorites, recent plays and the track metadata snapshots that keep
 * those records readable when a file disappears.
 *
 * Schema changes must ship an explicit [Migration] and bump [VERSION]; the builder never falls back
 * to destructive migration, so a missing migration fails loudly instead of dropping user data.
 */
@Database(
    entities = [
        TrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        FavoriteEntity::class,
        RecentPlayEntity::class,
    ],
    version = MusicDatabase.VERSION,
    exportSchema = true,
)
abstract class MusicDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao

    abstract fun playlistDao(): PlaylistDao

    abstract fun favoriteDao(): FavoriteDao

    abstract fun recentPlayDao(): RecentPlayDao

    companion object {
        const val VERSION = 1
        const val NAME = "music.db"

        /** Empty at version 1; every later schema change appends its migration here. */
        val MIGRATIONS: Array<Migration> = emptyArray()
    }
}
