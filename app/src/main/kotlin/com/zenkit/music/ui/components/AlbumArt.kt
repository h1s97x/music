package com.zenkit.music.ui.components

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import com.zenkit.music.data.CoverStore
import com.zenkit.music.domain.format.ArtworkTones
import com.zenkit.music.domain.format.BackdropTones
import com.zenkit.music.ui.theme.MusicDesign
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** Small in-memory cache for album covers: user-picked covers first, then MediaStore thumbnails. */
object AlbumArtCache {
    private val cache = LruCache<Long, Bitmap>(48)
    private val missing = HashSet<Long>()
    private val _revision = MutableStateFlow(0)

    /** Bumped whenever a custom cover is set or removed so Compose readers reload the album. */
    val revision: StateFlow<Int> = _revision.asStateFlow()

    fun cached(albumId: Long): Bitmap? = cache.get(albumId)

    fun isMissing(albumId: Long): Boolean = albumId <= 0L || synchronized(missing) { albumId in missing }

    fun invalidate(albumId: Long) {
        cache.remove(albumId)
        synchronized(missing) { missing.remove(albumId) }
        _revision.value += 1
    }

    fun load(context: Context, albumId: Long): Bitmap? {
        if (albumId <= 0L) return null
        cache.get(albumId)?.let { return it }
        val app = context.applicationContext
        val custom = CoverStore(app).load(albumId)
        if (custom != null) {
            cache.put(albumId, custom)
            return custom
        }
        if (isMissing(albumId)) return null
        val bitmap = decode(app, albumId)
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

/** Three distinct states so the UI can show a shimmer only while a cover is actually in flight. */
private sealed interface ArtLoadState {
    data object Loading : ArtLoadState
    data class Ready(val image: ImageBitmap) : ArtLoadState
    data object Missing : ArtLoadState
}

private fun initialArtState(albumId: Long): ArtLoadState {
    val cached = AlbumArtCache.cached(albumId)
    return when {
        cached != null -> ArtLoadState.Ready(cached.asImageBitmap())
        AlbumArtCache.isMissing(albumId) -> ArtLoadState.Missing
        else -> ArtLoadState.Loading
    }
}

@Composable
private fun rememberAlbumArt(albumId: Long): ArtLoadState {
    val context = LocalContext.current
    val revision by AlbumArtCache.revision.collectAsState()
    val state by produceState(initialValue = initialArtState(albumId), key1 = albumId, key2 = revision) {
        if (revision == 0 && value is ArtLoadState.Ready) return@produceState
        AlbumArtCache.cached(albumId)?.let {
            value = ArtLoadState.Ready(it.asImageBitmap())
            return@produceState
        }
        val bitmap = if (AlbumArtCache.isMissing(albumId)) {
            null
        } else {
            withContext(Dispatchers.IO) { AlbumArtCache.load(context.applicationContext, albumId) }
        }
        value = if (bitmap != null) ArtLoadState.Ready(bitmap.asImageBitmap()) else ArtLoadState.Missing
    }
    return state
}

/**
 * Deterministic gradient cover used both while artwork loads and permanently for albums
 * that ship without embedded art, so every card has a distinct, stable look.
 */
@Composable
fun ArtworkPlaceholder(
    seed: Long,
    modifier: Modifier = Modifier,
    iconFraction: Float = 0.42f,
    shimmer: Boolean = false,
) {
    val tones = MusicDesign.colors.placeholderTones
    val tone = tones[ArtworkTones.index(seed, tones.size)]
    Box(
        modifier = modifier.background(Brush.linearGradient(listOf(tone.start, tone.end))),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val highlightCenter = Offset(size.width * 0.22f, size.height * 0.18f)
            val highlightRadius = size.minDimension * 0.85f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.4f), Color.Transparent),
                    center = highlightCenter,
                    radius = highlightRadius,
                ),
                radius = highlightRadius,
                center = highlightCenter,
            )
            val shadeCenter = Offset(size.width * 0.92f, size.height * 0.96f)
            val shadeRadius = size.minDimension * 0.72f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(tone.accent.copy(alpha = 0.22f), Color.Transparent),
                    center = shadeCenter,
                    radius = shadeRadius,
                ),
                radius = shadeRadius,
                center = shadeCenter,
            )
        }
        if (iconFraction > 0f) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                MusicIcon(
                    glyph = MusicGlyph.MusicNote,
                    modifier = Modifier.size(maxWidth * iconFraction),
                    tint = tone.accent.copy(alpha = 0.9f),
                )
            }
        }
        if (shimmer) {
            ShimmerOverlay(modifier = Modifier.matchParentSize())
        }
    }
}

/**
 * Album cover with a three-stage lifecycle: cached bitmap (instant), tone gradient + shimmer
 * while loading, and a stable tone gradient when the album has no embedded artwork.
 */
@Composable
fun AlbumArt(
    albumId: Long,
    size: Dp,
    modifier: Modifier = Modifier,
    corner: Dp = 12.dp,
    shimmer: Boolean = false,
) {
    val state = rememberAlbumArt(albumId)
    val seed = albumId.coerceAtLeast(0L)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        // Kept underneath the real cover so the fade-in never flashes an empty surface.
        ArtworkPlaceholder(
            seed = seed,
            modifier = Modifier.fillMaxSize(),
            shimmer = shimmer && state is ArtLoadState.Loading,
        )
        AnimatedVisibility(
            visible = state is ArtLoadState.Ready,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(120)),
            modifier = Modifier.fillMaxSize(),
        ) {
            val ready = state as? ArtLoadState.Ready ?: return@AnimatedVisibility
            Image(
                bitmap = ready.image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * Extracts the two gradient stops for [albumId] from its cover. Palette needs software pixels, so a
 * hardware bitmap is copied first; every failure just leaves the placeholder gradient in place.
 */
@Composable
private fun rememberBackdropGradient(albumId: Long): Pair<Int, Int>? {
    val context = LocalContext.current
    val revision by AlbumArtCache.revision.collectAsState()
    val gradient by produceState<Pair<Int, Int>?>(initialValue = null, key1 = albumId, key2 = revision) {
        val bitmap = AlbumArtCache.cached(albumId)
            ?: withContext(Dispatchers.IO) { AlbumArtCache.load(context.applicationContext, albumId) }
            ?: return@produceState
        value = withContext(Dispatchers.Default) {
            val palette = runCatching {
                val readable = if (bitmap.config == Bitmap.Config.HARDWARE) {
                    bitmap.copy(Bitmap.Config.ARGB_8888, false)
                } else {
                    bitmap
                }
                Palette.from(readable).generate()
            }.getOrNull() ?: return@withContext null
            BackdropTones.gradient(
                listOfNotNull(
                    palette.vibrantSwatch?.rgb,
                    palette.darkVibrantSwatch?.rgb,
                    palette.mutedSwatch?.rgb,
                    palette.darkMutedSwatch?.rgb,
                    palette.dominantSwatch?.rgb,
                ),
            )
        }
    }
    return gradient
}

/**
 * Full-bleed now-playing background: a gradient built from the cover's own colours, plus a lightly
 * blurred cover on API 31+ devices with enough memory. Low-memory and older devices degrade to the
 * pure gradient. A scrim fades everything into the page background so text stays readable.
 */
@Composable
fun NowPlayingBackdrop(
    albumId: Long,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val state = rememberAlbumArt(albumId)
    val seed = albumId.coerceAtLeast(0L)
    val backdrop = MaterialTheme.colorScheme.background
    val canBlur = remember(context) {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        BackdropTones.canBlur(
            sdkInt = Build.VERSION.SDK_INT,
            isLowRamDevice = activityManager?.isLowRamDevice == true,
        )
    }
    val gradient = rememberBackdropGradient(albumId)
    // Transparent means "no palette yet", which leaves the placeholder gradient visible underneath.
    val topColor by animateColorAsState(
        targetValue = Color(gradient?.first ?: 0),
        animationSpec = tween(durationMillis = 420),
        label = "backdropTop",
    )
    val bottomColor by animateColorAsState(
        targetValue = Color(gradient?.second ?: 0),
        animationSpec = tween(durationMillis = 420),
        label = "backdropBottom",
    )
    Box(modifier = modifier) {
        ArtworkPlaceholder(
            seed = seed,
            modifier = Modifier.matchParentSize(),
            iconFraction = 0f,
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(listOf(topColor, bottomColor))),
        )
        if (canBlur) {
            AnimatedVisibility(
                visible = state is ArtLoadState.Ready,
                enter = fadeIn(tween(420)),
                exit = fadeOut(tween(200)),
                modifier = Modifier.matchParentSize(),
            ) {
                val ready = state as? ArtLoadState.Ready ?: return@AnimatedVisibility
                Image(
                    bitmap = ready.image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.35f
                            scaleY = 1.35f
                            alpha = 0.55f
                        }
                        .blur(48.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to backdrop.copy(alpha = 0.28f),
                        0.42f to backdrop.copy(alpha = 0.62f),
                        0.8f to backdrop.copy(alpha = 0.94f),
                        1.0f to backdrop,
                    ),
                ),
        )
    }
}
