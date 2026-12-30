package com.zenkit.music.data

import com.zenkit.music.data.db.PlaylistDao
import com.zenkit.music.data.db.PlaylistEntity
import com.zenkit.music.domain.playlist.Playlist
import com.zenkit.music.domain.playlist.PlaylistMigration
import com.zenkit.music.domain.playlist.PlaylistOps
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import java.util.UUID

/**
 * Database-backed playlists. Reads come from Room, while every write goes through the pure
 * [PlaylistOps] rules so name validation, de-duplication and ordering behave exactly like the
 * legacy SharedPreferences store did.
 */
class PlaylistRepository(
    private val playlistDao: PlaylistDao,
    private val legacy: PlaylistPreferences,
    private val store: KeyValueStore,
    private val now: () -> Long = { System.currentTimeMillis() },
) {
    val playlists: Flow<List<Playlist>> = combine(
        playlistDao.observePlaylists(),
        playlistDao.observePlaylistTracks(),
    ) { rows, links ->
        val byPlaylist = links.groupBy { it.playlistId }
        rows.map { row ->
            Playlist(
                id = row.id,
                name = row.name,
                trackIds = byPlaylist[row.id].orEmpty().sortedBy { it.position }.map { it.mediaId },
            )
        }
    }

    suspend fun load(): List<Playlist> = playlists.first()

    /**
     * Imports the legacy SharedPreferences playlists exactly once. The import only marks itself done
     * after every row is written, so an interrupted migration is retried on the next launch.
     */
    suspend fun migrateLegacy() {
        if (store.getString(KEY_MIGRATED) == VALUE_MIGRATED) return
        val legacyPlaylists = legacy.load()
        if (legacyPlaylists.isNotEmpty()) {
            val existing = load()
            val existingIds = existing.mapTo(HashSet()) { it.id }
            val merged = PlaylistMigration.merge(legacyPlaylists, existing)
            merged.filterNot { it.id in existingIds }.forEach { playlist -> write(playlist, createdAt = now()) }
        }
        store.remove(PlaylistPreferences.KEY_PLAYLISTS)
        store.putString(KEY_MIGRATED, VALUE_MIGRATED)
    }

    suspend fun create(name: String, trackIds: List<Long> = emptyList()): Boolean {
        val id = UUID.randomUUID().toString()
        val created = PlaylistOps.create(load(), id, name, trackIds).firstOrNull { it.id == id } ?: return false
        write(created, createdAt = now())
        return true
    }

    suspend fun rename(id: String, name: String) = update(id) { PlaylistOps.rename(it, id, name) }

    suspend fun delete(id: String) {
        playlistDao.deletePlaylist(id)
    }

    suspend fun addTracks(id: String, trackIds: List<Long>) = update(id) { PlaylistOps.addTracks(it, id, trackIds) }

    suspend fun removeTrack(id: String, trackId: Long) = update(id) { PlaylistOps.removeTrack(it, id, trackId) }

    suspend fun moveTrack(id: String, fromIndex: Int, toIndex: Int) =
        update(id) { PlaylistOps.moveTrack(it, id, fromIndex, toIndex) }

    private suspend fun update(id: String, transform: (List<Playlist>) -> List<Playlist>) {
        val current = load()
        val before = current.firstOrNull { it.id == id } ?: return
        val after = transform(current).firstOrNull { it.id == id } ?: return
        if (after == before) return
        write(after, createdAt = playlistDao.find(id)?.createdAt ?: now())
    }

    private suspend fun write(playlist: Playlist, createdAt: Long) {
        playlistDao.upsertPlaylist(
            PlaylistEntity(
                id = playlist.id,
                name = playlist.name,
                createdAt = createdAt,
                updatedAt = now(),
            ),
        )
        playlistDao.replaceTracks(playlist.id, playlist.trackIds)
    }

    companion object {
        const val KEY_MIGRATED = "playlists_room_migrated_v1"
        const val VALUE_MIGRATED = "1"
    }
}
