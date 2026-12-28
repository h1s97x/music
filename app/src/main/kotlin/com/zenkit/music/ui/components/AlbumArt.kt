package com.zenkit.music.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Small in-memory cache for MediaStore album thumbnails (no disk writes, no network). */
object AlbumArtCache {
    private val cache = LruCache<Long, Bitmap>(48)
    private val missing = HashSet<Long>()

    fun cached(albumId: Long): Bitmap? = cache.get(albumId)

    fun isMissing(albumId: Long): Boolean = albumId <= 0L || synchronized(missing) { albumId in missing }

    fun load(context: Context, albumId: Long): Bitmap? {
        if (albumId <= 0L) return null
        cache.get(albumId)?.let { return it }
        if (isMissing(albumId)) return null
        val bitmap = decode(context, albumId)
        if (bitmap != null) cache.put(albumId, bitmap) else synchronized(missing) { missing.add(albumId) }
        return bitmap
    }

    private fun decode(context: Context, albumId: Long): Bitmap? {
        val uri = Uri.parse("content://media/external/audio/albumart/$albumId")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val thumb = runCatching {
                context.contentResolver.loadThumbnail(uri, Size(384, 384), null)
            }.getOrNull()
            if (thumb != null) return thumb
        }
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }.getOrNull()
    }
}

@Composable
fun AlbumArt(
    albumId: Long,
    size: Dp,
    modifier: Modifier = Modifier,
    corner: Dp = 12.dp,
) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(initialValue = AlbumArtCache.cached(albumId), key1 = albumId) {
        if (value == null && !AlbumArtCache.isMissing(albumId)) {
            value = withContext(Dispatchers.IO) { AlbumArtCache.load(context.applicationContext, albumId) }
        }
    }
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(
                Brush.linearGradient(
                    listOf(scheme.primaryContainer, scheme.surfaceVariant),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            MusicIcon(
                glyph = MusicGlyph.MusicNote,
                modifier = Modifier.size(size * 0.42f),
                tint = scheme.primary.copy(alpha = 0.7f),
            )
        }
    }
}
