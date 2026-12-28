package com.zenkit.music.domain.format

import com.zenkit.music.domain.library.Album
import com.zenkit.music.domain.library.Artist
import com.zenkit.music.domain.library.Folder
import com.zenkit.music.domain.model.Track
import kotlin.test.Test
import kotlin.test.assertEquals

class FormattersTest {

    private fun track(id: Long = 1L) = Track(
        id = id,
        title = "晴天",
        artist = "周杰伦",
        album = "叶惠美",
        albumId = 1L,
        durationMs = 269_000L,
        uri = "content://media/external/audio/media/$id",
    )

    @Test
    fun timeFormatZeroAndNegative() {
        assertEquals("0:00", TimeFormat.duration(0L))
        assertEquals("0:00", TimeFormat.duration(-1_000L))
    }

    @Test
    fun timeFormatMinutesAndHours() {
        assertEquals("0:05", TimeFormat.duration(5_000L))
        assertEquals("0:59", TimeFormat.duration(59_999L))
        assertEquals("1:05", TimeFormat.duration(65_000L))
        assertEquals("3:45", TimeFormat.duration(225_000L))
        assertEquals("1:00:00", TimeFormat.duration(3_600_000L))
        assertEquals("1:02:05", TimeFormat.duration(3_725_000L))
    }

    @Test
    fun totalDurationSwitchesUnits() {
        assertEquals("0 秒", TimeFormat.totalDuration(0L))
        assertEquals("30 秒", TimeFormat.totalDuration(30_000L))
        assertEquals("1 分钟", TimeFormat.totalDuration(60_000L))
        assertEquals("59 分钟", TimeFormat.totalDuration(59 * 60_000L + 59_000L))
        assertEquals("1 小时 0 分钟", TimeFormat.totalDuration(3_600_000L))
        assertEquals("1 小时 30 分钟", TimeFormat.totalDuration(5_400_000L))
        assertEquals("0 秒", TimeFormat.totalDuration(-10_000L))
    }

    @Test
    fun progressAndInverse() {
        assertEquals(0.5f, TimeFormat.progress(500L, 1000L))
        assertEquals(0f, TimeFormat.progress(500L, 0L))
        assertEquals(1f, TimeFormat.progress(2_000L, 1000L))
        assertEquals(0f, TimeFormat.progress(-100L, 1000L))
        assertEquals(500L, TimeFormat.positionFromProgress(0.5f, 1000L))
        assertEquals(1000L, TimeFormat.positionFromProgress(1.5f, 1000L))
        assertEquals(0L, TimeFormat.positionFromProgress(-0.5f, 1000L))
        assertEquals(0L, TimeFormat.positionFromProgress(0.5f, 0L))
    }

    @Test
    fun trackSubtitleCombinesArtistAndAlbum() {
        assertEquals("周杰伦 · 叶惠美", TrackText.subtitle(track()))
    }

    @Test
    fun summariesUseChineseCounters() {
        val album = Album(
            id = 1L,
            albumId = 1L,
            name = "叶惠美",
            artist = "周杰伦",
            year = 2003,
            trackCount = 2,
            durationMs = 185_000L,
            tracks = listOf(track(), track(2L)),
        )
        val artist = Artist(
            name = "周杰伦",
            trackCount = 3,
            albumCount = 2,
            durationMs = 500_000L,
            albums = listOf(album),
            tracks = listOf(track()),
        )
        val folder = Folder(
            path = "/storage/Music/Jay",
            name = "Jay",
            trackCount = 5,
            durationMs = 900_000L,
            tracks = emptyList(),
        )
        assertEquals("2 首歌曲 · 3 分钟", TrackText.albumSummary(album))
        assertEquals("3 首歌曲 · 2 张专辑", TrackText.artistSummary(artist))
        assertEquals("5 首歌曲", TrackText.folderSummary(folder))
        assertEquals("本地音乐 · 12 首", TrackText.librarySummary(12))
        assertEquals("播放队列 · 4 首", TrackText.queueSummary(4))
    }

    @Test
    fun audioPermissionRulesPickBySdkLevel() {
        assertEquals(AudioPermissionRules.READ_EXTERNAL_STORAGE, AudioPermissionRules.audioPermission(26))
        assertEquals(AudioPermissionRules.READ_EXTERNAL_STORAGE, AudioPermissionRules.audioPermission(32))
        assertEquals(AudioPermissionRules.READ_MEDIA_AUDIO, AudioPermissionRules.audioPermission(33))
        assertEquals(AudioPermissionRules.READ_MEDIA_AUDIO, AudioPermissionRules.audioPermission(36))
    }

    @Test
    fun requestPermissionsIncludeNotificationOnlyOnAndroid13Plus() {
        assertEquals(
            listOf(AudioPermissionRules.READ_EXTERNAL_STORAGE),
            AudioPermissionRules.requestPermissions(32),
        )
        assertEquals(
            listOf(AudioPermissionRules.READ_MEDIA_AUDIO, AudioPermissionRules.POST_NOTIFICATIONS),
            AudioPermissionRules.requestPermissions(33),
        )
        assertEquals(
            listOf(AudioPermissionRules.READ_MEDIA_AUDIO, AudioPermissionRules.POST_NOTIFICATIONS),
            AudioPermissionRules.requestPermissions(36),
        )
    }
}
