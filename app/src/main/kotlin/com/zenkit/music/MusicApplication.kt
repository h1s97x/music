package com.zenkit.music

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.zenkit.music.data.CoverStore
import com.zenkit.music.data.EqualizerPreferences
import com.zenkit.music.data.FavoritesRepository
import com.zenkit.music.data.KeyValueStore
import com.zenkit.music.data.LibraryPreferences
import com.zenkit.music.data.LyricsFileStore
import com.zenkit.music.data.LyricsStore
import com.zenkit.music.data.MediaStoreAudioSource
import com.zenkit.music.data.MusicRepository
import com.zenkit.music.data.PlaybackPreferences
import com.zenkit.music.data.PlaylistPreferences
import com.zenkit.music.data.PlaylistRepository
import com.zenkit.music.data.QueueLibraryStore
import com.zenkit.music.data.RecentPlaysRepository
import com.zenkit.music.data.SharedPreferencesStore
import com.zenkit.music.data.TrackRecordStore
import com.zenkit.music.data.db.MusicDatabase
import com.zenkit.music.playback.PlaybackConnection
import com.zenkit.music.playback.PlaybackHub

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("music_prefs", Context.MODE_PRIVATE)
    val keyValueStore: KeyValueStore = SharedPreferencesStore(prefs)
    val playbackPreferences = PlaybackPreferences(keyValueStore)
    val equalizerPreferences = EqualizerPreferences(keyValueStore)
    val libraryPreferences = LibraryPreferences(keyValueStore)
    val playlistPreferences = PlaylistPreferences(keyValueStore)
    val queueLibraryStore = QueueLibraryStore(keyValueStore)
    val lyricsStore = LyricsStore(keyValueStore)
    val lyricsFileStore = LyricsFileStore(appContext)
    val coverStore = CoverStore(appContext)
    val hub = PlaybackHub()
    val repository = MusicRepository(MediaStoreAudioSource(appContext))
    val playbackConnection = PlaybackConnection(appContext)

    val database: MusicDatabase = Room
        .databaseBuilder(appContext, MusicDatabase::class.java, MusicDatabase.NAME)
        .addMigrations(*MusicDatabase.MIGRATIONS)
        .build()
    val trackRecords = TrackRecordStore(database.trackDao())
    val playlistRepository = PlaylistRepository(database.playlistDao(), playlistPreferences, keyValueStore)
    val favoritesRepository = FavoritesRepository(database.favoriteDao(), trackRecords)
    val recentPlaysRepository = RecentPlaysRepository(database.recentPlayDao(), trackRecords)
}

class MusicApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
