package com.zenkit.music

import android.app.Application
import android.content.Context
import com.zenkit.music.data.CoverStore
import com.zenkit.music.data.EqualizerPreferences
import com.zenkit.music.data.KeyValueStore
import com.zenkit.music.data.LibraryPreferences
import com.zenkit.music.data.LyricsStore
import com.zenkit.music.data.MediaStoreAudioSource
import com.zenkit.music.data.MusicRepository
import com.zenkit.music.data.PlaybackPreferences
import com.zenkit.music.data.PlaylistPreferences
import com.zenkit.music.data.SharedPreferencesStore
import com.zenkit.music.playback.PlaybackConnection
import com.zenkit.music.playback.PlaybackHub

class AppContainer(context: Context) {
    private val prefs = context.getSharedPreferences("music_prefs", Context.MODE_PRIVATE)
    val keyValueStore: KeyValueStore = SharedPreferencesStore(prefs)
    val playbackPreferences = PlaybackPreferences(keyValueStore)
    val equalizerPreferences = EqualizerPreferences(keyValueStore)
    val libraryPreferences = LibraryPreferences(keyValueStore)
    val playlistPreferences = PlaylistPreferences(keyValueStore)
    val lyricsStore = LyricsStore(keyValueStore)
    val coverStore = CoverStore(context)
    val hub = PlaybackHub()
    val repository = MusicRepository(MediaStoreAudioSource(context))
    val playbackConnection = PlaybackConnection(context)
}

class MusicApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
