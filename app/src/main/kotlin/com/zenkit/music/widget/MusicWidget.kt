package com.zenkit.music.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.RemoteViews
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import com.zenkit.music.MainActivity
import com.zenkit.music.MusicApplication
import com.zenkit.music.R
import com.zenkit.music.data.CoverStore
import com.zenkit.music.domain.playback.PlaybackUiState
import com.zenkit.music.playback.PlaybackConnection
import com.zenkit.music.ui.components.AlbumArtCache

/** Home-screen widget that mirrors the current track and exposes play/pause + next controls. */
class MusicWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val container = (context.applicationContext as? MusicApplication)?.container ?: return
        val state = container.hub.state.value
        appWidgetIds.forEach { id -> MusicWidget.render(context, appWidgetManager, id, state) }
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
        }
    }

    companion object {
        const val ACTION_TOGGLE = "com.zenkit.music.widget.ACTION_TOGGLE"
        const val ACTION_NEXT = "com.zenkit.music.widget.ACTION_NEXT"
    }
}

private fun PlaybackConnection.withController(block: (MediaController) -> Unit) {
    controllerOrNull()?.let(block) ?: addReadyListener { controller -> controller?.let(block) }
}

/** Builds the widget RemoteViews and resolves track art / theme colors. */
object MusicWidget {
    fun updateAll(context: Context, state: PlaybackUiState) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val ids = manager.getAppWidgetIds(ComponentName(context, MusicWidgetProvider::class.java))
        if (ids.isEmpty()) return
        ids.forEach { id -> render(context, manager, id, state) }
    }

    fun render(context: Context, manager: AppWidgetManager, widgetId: Int, state: PlaybackUiState) {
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
        views.setOnClickPendingIntent(R.id.widget_root, launchIntent(context))
        views.setOnClickPendingIntent(R.id.widget_toggle, broadcastIntent(context, MusicWidgetProvider.ACTION_TOGGLE, REQUEST_TOGGLE))
        views.setOnClickPendingIntent(R.id.widget_next, broadcastIntent(context, MusicWidgetProvider.ACTION_NEXT, REQUEST_NEXT))
        manager.updateAppWidget(widgetId, views)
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
    private const val WIDGET_ART_PX = 160
}
