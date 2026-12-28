package com.zenkit.music.domain.format

import com.zenkit.music.domain.library.Album
import com.zenkit.music.domain.library.Artist
import com.zenkit.music.domain.library.Folder
import com.zenkit.music.domain.model.Track

object TimeFormat {
    /** 0:05 / 3:45 / 1:02:03; negative or unknown becomes 0:00. */
    fun duration(ms: Long): String {
        val totalSeconds = (ms.coerceAtLeast(0L)) / 1000L
        val seconds = totalSeconds % 60
        val minutes = (totalSeconds / 60) % 60
        val hours = totalSeconds / 3600
        return if (hours > 0) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%d:%02d".format(minutes, seconds)
        }
    }

    fun totalDuration(ms: Long): String {
        val totalMinutes = ms.coerceAtLeast(0L) / 60000L
        return when {
            totalMinutes >= 60 -> "${totalMinutes / 60} 小时 ${totalMinutes % 60} 分钟"
            totalMinutes >= 1 -> "${totalMinutes} 分钟"
            else -> "${ms.coerceAtLeast(0L) / 1000L} 秒"
        }
    }

    fun progress(positionMs: Long, durationMs: Long): Float {
        if (durationMs <= 0L) return 0f
        return (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }

    fun positionFromProgress(progress: Float, durationMs: Long): Long {
        if (durationMs <= 0L) return 0L
        return (progress.coerceIn(0f, 1f) * durationMs).toLong()
    }
}

object TrackText {
    fun subtitle(track: Track): String = "${track.artist} · ${track.album}"

    fun albumSummary(album: Album): String = "${album.trackCount} 首歌曲 · ${TimeFormat.totalDuration(album.durationMs)}"

    fun artistSummary(artist: Artist): String = "${artist.trackCount} 首歌曲 · ${artist.albumCount} 张专辑"

    fun folderSummary(folder: Folder): String = "${folder.trackCount} 首歌曲"

    fun librarySummary(count: Int): String = "本地音乐 · $count 首"

    fun queueSummary(count: Int): String = "播放队列 · $count 首"
}

/** Pure permission rules keyed by SDK level so they can be unit tested. */
object AudioPermissionRules {
    const val READ_MEDIA_AUDIO = "android.permission.READ_MEDIA_AUDIO"
    const val READ_EXTERNAL_STORAGE = "android.permission.READ_EXTERNAL_STORAGE"
    const val POST_NOTIFICATIONS = "android.permission.POST_NOTIFICATIONS"

    fun audioPermission(sdkInt: Int): String =
        if (sdkInt >= 33) READ_MEDIA_AUDIO else READ_EXTERNAL_STORAGE

    fun requestPermissions(sdkInt: Int): List<String> =
        if (sdkInt >= 33) listOf(READ_MEDIA_AUDIO, POST_NOTIFICATIONS)
        else listOf(READ_EXTERNAL_STORAGE)
}
