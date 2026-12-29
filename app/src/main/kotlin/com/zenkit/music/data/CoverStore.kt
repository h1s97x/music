package com.zenkit.music.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

/** Stores user-picked album covers in app-private storage (`filesDir/covers/album_<id>.jpg`). */
class CoverStore(private val context: Context) {
    private val coversDir: File get() = File(context.filesDir, COVERS_DIR)

    fun fileFor(albumId: Long): File? =
        if (albumId <= 0L) null else File(coversDir, "album_$albumId.jpg")

    fun hasCustom(albumId: Long): Boolean = fileFor(albumId)?.let { it.isFile && it.length() > 0L } ?: false

    fun customAlbumIds(): Set<Long> {
        val files = coversDir.listFiles() ?: return emptySet()
        return files.mapNotNull { file ->
            val name = file.name
            if (!file.isFile || file.length() <= 0L) return@mapNotNull null
            if (!name.startsWith("album_") || !name.endsWith(".jpg")) return@mapNotNull null
            name.removePrefix("album_").removeSuffix(".jpg").toLongOrNull()
        }.toSet()
    }

    fun load(albumId: Long): Bitmap? {
        val file = fileFor(albumId) ?: return null
        if (!file.isFile) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    /** Decodes the picked image, scales it down to a reasonable cover size and saves it as JPEG. */
    fun saveFromUri(albumId: Long, uri: Uri): Boolean {
        val file = fileFor(albumId) ?: return false
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, MAX_SIZE)
        }
        val decoded = runCatching {
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        }.getOrNull() ?: return false
        val scaled = if (maxOf(decoded.width, decoded.height) > MAX_SIZE) {
            val scale = MAX_SIZE.toFloat() / maxOf(decoded.width, decoded.height)
            val width = (decoded.width * scale).toInt().coerceAtLeast(1)
            val height = (decoded.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, width, height, true).also { if (it !== decoded) decoded.recycle() }
        } else {
            decoded
        }
        val saved = runCatching {
            val dir = file.parentFile ?: return@runCatching false
            dir.mkdirs()
            val tmp = File(dir, file.name + ".tmp")
            FileOutputStream(tmp).use { out -> scaled.compress(Bitmap.CompressFormat.JPEG, 90, out) }
            // POSIX rename replaces the target atomically, so an interrupted save never leaves the
            // album without a cover. Only fall back to delete + retry when the file system refuses.
            tmp.renameTo(file) || (file.delete() && tmp.renameTo(file))
        }.getOrDefault(false)
        scaled.recycle()
        return saved
    }

    fun remove(albumId: Long): Boolean = fileFor(albumId)?.let { it.isFile && it.delete() } ?: false

    companion object {
        private const val COVERS_DIR = "covers"
        private const val MAX_SIZE = 640

        /** Power-of-two subsampling factor so the decoded bitmap stays at or above [maxSize]. */
        fun sampleSizeFor(width: Int, height: Int, maxSize: Int): Int {
            var sample = 1
            var longest = maxOf(width, height)
            while (longest / 2 >= maxSize) {
                sample *= 2
                longest /= 2
            }
            return sample
        }
    }
}
