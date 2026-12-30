package com.zenkit.music.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.view.View
import android.widget.RemoteViews
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import com.zenkit.music.MainActivity
import com.zenkit.music.MusicApplication
import com.zenkit.music.R
import com.zenkit.music.data.CoverStore
import com.zenkit.music.domain.format.WidgetProgress
import com.zenkit.music.domain.playback.PlaybackUiState
import com.zenkit.music.playback.PlaybackConnection
import com.zenkit.music.ui.components.AlbumArtCache

/** Home-screen widget that mirrors the current track and exposes previous / play-pause / next controls. */
class MusicWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val container = (context.applicationContext as? MusicApplication)?.container ?: return
        val state = container.hub.state.value
        appWidgetIds.forEach { id -> MusicWidget.render(context, appWidgetManager, id, state, force = true) }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        appWidgetIds.forEach { id -> MusicWidget.forget(id) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val container = (context.applicationContext as? MusicApplication)?.container ?: return
        when (intent.action) {
            ACTION_TOGGLE -> container.playbackConnection.withController { controller ->
                if (controller.isPlaying) {
                    controller.pause()
                } else {
                    if (controller.playbackState == Player.STATE_IDLE) controller.prepare()
                    controller.play()
                }
            }
            ACTION_NEXT -> container.playbackConnection.withController { controller -> controller.seekToNext() }
            ACTION_PREVIOUS -> container.playbackConnection.withController { controller -> controller.seekToPrevious() }
        }
    }

    companion object {
        const val ACTION_TOGGLE = "com.zenkit.music.widget.ACTION_TOGGLE"
        const val ACTION_NEXT = "com.zenkit.music.widget.ACTION_NEXT"
        const val ACTION_PREVIOUS = "com.zenkit.music.widget.ACTION_PREVIOUS"
    }
}

private fun PlaybackConnection.withController(block: (MediaController) -> Unit) {
    controllerOrNull()?.let(block) ?: addReadyListener { controller -> controller?.let(block) }
}

/** Builds the widget RemoteViews and resolves track art / theme colors. */
object MusicWidget {
    /** Everything the widget draws; rendered once per change so state publishing stays cheap. */
    private data class RenderKey(
        val trackId: Long,
        val title: String?,
        val artist: String?,
        val albumId: Long,
        val isPlaying: Boolean,
        val artRevision: Int,
        val nightMode: Int,
        val positionSec: Long,
        val durationSec: Long,
    )

    private val lastRendered = HashMap<Int, RenderKey>()

    fun updateAll(context: Context, state: PlaybackUiState) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val ids = manager.getAppWidgetIds(ComponentName(context, MusicWidgetProvider::class.java))
        if (ids.isEmpty()) return
        ids.forEach { id -> render(context, manager, id, state, force = false) }
    }

    fun render(
        context: Context,
        manager: AppWidgetManager,
        widgetId: Int,
        state: PlaybackUiState,
        force: Boolean = false,
    ) {
        val key = renderKey(context, state)
        if (!force && lastRendered[widgetId] == key) return
        val track = state.currentTrack
        val views = RemoteViews(context.packageName, R.layout.music_widget)
        views.setTextViewText(
            R.id.widget_title,
            track?.title ?: context.getString(R.string.widget_no_track),
        )
        views.setTextViewText(
            R.id.widget_subtitle,
            track?.artist ?: context.getString(R.string.widget_no_track_subtitle),
        )
        val art = track?.let { loadArt(context, it.albumId) }
        if (art != null) {
            views.setImageViewBitmap(R.id.widget_art, art)
        } else {
            views.setImageViewResource(R.id.widget_art, R.drawable.widget_art_placeholder)
        }
        views.setImageViewResource(
            R.id.widget_toggle,
            if (state.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
        )
        views.setContentDescription(
            R.id.widget_toggle,
            context.getString(if (state.isPlaying) R.string.widget_action_pause else R.string.widget_action_play),
        )
        if (track == null) {
            views.setViewVisibility(R.id.widget_progress_row, View.GONE)
        } else {
            views.setViewVisibility(R.id.widget_progress_row, View.VISIBLE)
            val duration = state.durationOrTrack
            views.setProgressBar(
                R.id.widget_progress,
                WidgetProgress.MAX,
                WidgetProgress.progressValue(state.positionMs, duration),
                false,
            )
            views.setTextViewText(R.id.widget_time, WidgetProgress.timeLabel(state.positionMs, duration))
        }
        views.setOnClickPendingIntent(R.id.widget_root, launchIntent(context))
        views.setOnClickPendingIntent(R.id.widget_previous, broadcastIntent(context, MusicWidgetProvider.ACTION_PREVIOUS, REQUEST_PREVIOUS))
        views.setOnClickPendingIntent(R.id.widget_toggle, broadcastIntent(context, MusicWidgetProvider.ACTION_TOGGLE, REQUEST_TOGGLE))
        views.setOnClickPendingIntent(R.id.widget_next, broadcastIntent(context, MusicWidgetProvider.ACTION_NEXT, REQUEST_NEXT))
        manager.updateAppWidget(widgetId, views)
        lastRendered[widgetId] = key
    }

    /** Drops the cached render key of a removed widget so a later re-add paints from scratch. */
    fun forget(widgetId: Int) {
        lastRendered.remove(widgetId)
    }

    private fun renderKey(context: Context, state: PlaybackUiState): RenderKey {
        val track = state.currentTrack
        return RenderKey(
            trackId = track?.id ?: -1L,
            title = track?.title,
            artist = track?.artist,
            albumId = track?.albumId ?: 0L,
            isPlaying = state.isPlaying,
            artRevision = AlbumArtCache.revision.value,
            nightMode = context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK,
            positionSec = if (track == null) 0L else state.positionMs.coerceAtLeast(0L) / 1000L,
            durationSec = if (track == null) 0L else state.durationOrTrack.coerceAtLeast(0L) / 1000L,
        )
    }

    private fun loadArt(context: Context, albumId: Long): Bitmap? {
        if (albumId <= 0L) return null
        val app = context.applicationContext
        val source = runCatching {
            CoverStore(app).load(albumId) ?: AlbumArtCache.load(app, albumId)
        }.getOrNull() ?: return null
        // Keep the RemoteViews bitmap small enough to stay well below the Binder transaction limit.
        val longest = maxOf(source.width, source.height)
        if (longest <= WIDGET_ART_PX) return source
        val scale = WIDGET_ART_PX.toFloat() / longest
        val width = (source.width * scale).toInt().coerceAtLeast(1)
        val height = (source.height * scale).toInt().coerceAtLeast(1)
        return runCatching { Bitmap.createScaledBitmap(source, width, height, true) }.getOrNull()
    }

    private fun launchIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            REQUEST_OPEN,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun broadcastIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MusicWidgetProvider::class.java).setAction(action)
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private const val REQUEST_OPEN = 100
    private const val REQUEST_TOGGLE = 101
    private const val REQUEST_NEXT = 102
    private const val REQUEST_PREVIOUS = 103
    private const val WIDGET_ART_PX = 160
}
