package com.zenkit.music.playback

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.zenkit.music.data.MediaStoreAudioSource
import com.zenkit.music.domain.model.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** In-process bridge between the playback service and the UI (single process app). */
class PlaybackHub {
    private val _state = MutableStateFlow(com.zenkit.music.domain.playback.PlaybackUiState())
    val state: StateFlow<com.zenkit.music.domain.playback.PlaybackUiState> = _state.asStateFlow()

    @Volatile
    private var commandHandler: ((PlaybackCommand) -> Unit)? = null

    fun set(state: com.zenkit.music.domain.playback.PlaybackUiState) {
        _state.value = state
    }

    fun update(transform: (com.zenkit.music.domain.playback.PlaybackUiState) -> com.zenkit.music.domain.playback.PlaybackUiState) {
        _state.update(transform)
    }

    /** Registered by [MusicPlaybackService] while it is alive so UI commands reach the player. */
    fun setCommandHandler(handler: ((PlaybackCommand) -> Unit)?) {
        commandHandler = handler
    }

    fun dispatch(command: PlaybackCommand) {
        commandHandler?.invoke(command)
    }
}

/** Converts domain [Track] values to Media3 [MediaItem] and back. */
object MediaItemMapper {
    private const val KEY_ALBUM_ID = "zk_album_id"
    private const val KEY_DURATION = "zk_duration_ms"
    private const val KEY_PATH = "zk_path"
    private const val KEY_TRACK_NUMBER = "zk_track_number"
    private const val KEY_YEAR = "zk_year"
    private const val KEY_DATE_ADDED = "zk_date_added"
    private const val KEY_MIME = "zk_mime"
    private const val KEY_DISPLAY_NAME = "zk_display_name"

    fun toMediaItem(track: Track): MediaItem {
        val extras = android.os.Bundle().apply {
            putLong(KEY_ALBUM_ID, track.albumId)
            putLong(KEY_DURATION, track.durationMs)
            track.path?.let { putString(KEY_PATH, it) }
            putInt(KEY_TRACK_NUMBER, track.trackNumber)
            putInt(KEY_YEAR, track.year)
            putLong(KEY_DATE_ADDED, track.dateAddedSec)
            track.mimeType?.let { putString(KEY_MIME, it) }
            track.displayName?.let { putString(KEY_DISPLAY_NAME, it) }
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .setTrackNumber(track.trackNumber)
            .setExtras(extras)
            .apply {
                MediaStoreAudioSource.albumArtUri(track.albumId)?.let { setArtworkUri(it) }
            }
            .build()
        return MediaItem.Builder()
            .setMediaId(track.id.toString())
            .setUri(track.uri)
            .setMediaMetadata(metadata)
            .build()
    }

    fun fromMediaItem(item: MediaItem): Track {
        val metadata = item.mediaMetadata
        val extras = metadata.extras
        val uri = item.localConfiguration?.uri?.toString() ?: item.requestMetadata.mediaUri?.toString().orEmpty()
        val id = item.mediaId.toLongOrNull() ?: uri.hashCode().toLong()
        return Track(
            id = id,
            title = metadata.title?.toString()?.ifBlank { null } ?: com.zenkit.music.domain.model.TrackDefaults.UNKNOWN_TITLE,
            artist = metadata.artist?.toString()?.ifBlank { null } ?: com.zenkit.music.domain.model.TrackDefaults.UNKNOWN_ARTIST,
            album = metadata.albumTitle?.toString()?.ifBlank { null } ?: com.zenkit.music.domain.model.TrackDefaults.UNKNOWN_ALBUM,
            albumId = extras?.getLong(KEY_ALBUM_ID) ?: 0L,
            durationMs = extras?.getLong(KEY_DURATION) ?: 0L,
            uri = uri,
            path = extras?.getString(KEY_PATH),
            trackNumber = extras?.getInt(KEY_TRACK_NUMBER) ?: 0,
            year = extras?.getInt(KEY_YEAR) ?: 0,
            dateAddedSec = extras?.getLong(KEY_DATE_ADDED) ?: 0L,
            mimeType = extras?.getString(KEY_MIME),
            displayName = extras?.getString(KEY_DISPLAY_NAME),
        )
    }
}

/** Owns the MediaController connection to [MusicPlaybackService]. Main thread only. */
class PlaybackConnection(context: Context) {
    private val appContext = context.applicationContext
    private val future = MediaController.Builder(
        appContext,
        SessionToken(appContext, ComponentName(appContext, MusicPlaybackService::class.java)),
    ).buildAsync()

    @Volatile
    private var controller: MediaController? = null

    /** Invoked on the main thread once binding settles; null means the service could not be bound. */
    fun addReadyListener(listener: (MediaController?) -> Unit) {
        future.addListener(
            {
                val ready = try {
                    future.get()
                } catch (_: Exception) {
                    // Binding failed or was released; listeners still run with null so callers never hang.
                    null
                }
                controller = ready
                listener(ready)
            },
            androidx.core.content.ContextCompat.getMainExecutor(appContext),
        )
    }

    fun controllerOrNull(): MediaController? = controller

    fun release() {
        MediaController.releaseFuture(future)
        controller = null
    }
}
