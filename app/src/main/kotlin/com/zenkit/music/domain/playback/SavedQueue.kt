package com.zenkit.music.domain.playback

import com.zenkit.music.domain.model.Track

/** A named, persisted playback queue that can be restored later. */
data class SavedQueue(
    val id: String,
    val name: String,
    val snapshot: PlaybackSnapshot,
    val savedAtMs: Long,
) {
    val trackCount: Int get() = snapshot.tracks.size
    val currentTrack: Track?
        get() = snapshot.tracks.getOrNull(snapshot.order.getOrNull(snapshot.cursor) ?: -1)
}

enum class QueueNameError { EMPTY, DUPLICATE, FULL }

/** Pure rules for the saved-queue library: naming, capacity and snapshot capture. */
object QueueLibrary {
    const val MAX_QUEUES = 10
    const val MAX_NAME_LENGTH = 40

    fun sanitizeName(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").take(MAX_NAME_LENGTH)

    fun nameError(raw: String, queues: List<SavedQueue>): QueueNameError? {
        val name = sanitizeName(raw)
        if (name.isEmpty()) return QueueNameError.EMPTY
        if (queues.any { it.name.equals(name, ignoreCase = true) }) return QueueNameError.DUPLICATE
        if (queues.size >= MAX_QUEUES) return QueueNameError.FULL
        return null
    }

    /** Inserts a new queue newest-first, rejecting blank ids, duplicates, bad names and empty snapshots. */
    fun add(
        queues: List<SavedQueue>,
        id: String,
        name: String,
        snapshot: PlaybackSnapshot,
        savedAtMs: Long,
    ): List<SavedQueue> {
        if (id.isBlank() || snapshot.tracks.isEmpty()) return queues
        if (queues.any { it.id == id }) return queues
        if (nameError(name, queues) != null) return queues
        val entry = SavedQueue(id, sanitizeName(name), snapshot, savedAtMs)
        return (listOf(entry) + queues).take(MAX_QUEUES)
    }

    fun remove(queues: List<SavedQueue>, id: String): List<SavedQueue> = queues.filterNot { it.id == id }

    fun find(queues: List<SavedQueue>, id: String): SavedQueue? = queues.firstOrNull { it.id == id }

    /** Captures the live UI state into a restorable snapshot, repairing order / cursor first. */
    fun snapshotOf(state: PlaybackUiState, positionMs: Long): PlaybackSnapshot {
        val queue = PlaybackQueue.sanitize(
            size = state.tracks.size,
            order = state.order,
            cursor = state.cursor,
            repeatMode = state.repeatMode,
            shuffle = state.shuffle,
        )
        return PlaybackSnapshot(
            tracks = state.tracks,
            order = queue.order,
            cursor = queue.cursor,
            positionMs = positionMs.coerceAtLeast(0L),
            repeatMode = state.repeatMode,
            shuffle = state.shuffle,
        )
    }
}

/**
 * Line-based persistence for the saved-queue library. Each entry embeds a full
 * [PlaybackStateCodec] snapshot; corrupt entries are skipped rather than failing the whole load.
 */
object QueueLibraryCodec {
    const val VERSION = "music-queues-v1"
    private const val FIELD_SEP = '\t'

    fun encode(queues: List<SavedQueue>): String {
        val entries = queues.filter { it.snapshot.tracks.isNotEmpty() }
        if (entries.isEmpty()) return ""
        return buildString {
            append(VERSION).append('\n')
            for (queue in entries) {
                val snapshotLines = PlaybackStateCodec.encode(queue.snapshot)
                    .split('\n')
                    .dropLastWhile { it.isBlank() }
                append("entry").append(FIELD_SEP)
                    .append(queue.id).append(FIELD_SEP)
                    .append(PlaybackStateCodec.escape(queue.name)).append(FIELD_SEP)
                    .append(queue.savedAtMs).append(FIELD_SEP)
                    .append(snapshotLines.size).append('\n')
                for (line in snapshotLines) append(line).append('\n')
            }
        }
    }

    fun decode(text: String?): List<SavedQueue> {
        if (text.isNullOrBlank()) return emptyList()
        val lines = text.split('\n').map { it.trimEnd('\r') }.dropLastWhile { it.isBlank() }
        if (lines.isEmpty() || lines.first() != VERSION) return emptyList()
        val result = ArrayList<SavedQueue>()
        val seen = HashSet<String>()
        var index = 1
        while (index < lines.size && result.size < QueueLibrary.MAX_QUEUES) {
            val header = lines[index].split(FIELD_SEP)
            if (header.size < 5 || header[0] != "entry") break
            val id = header[1]
            val name = PlaybackStateCodec.unescape(header[2])
            val savedAtMs = header[3].toLongOrNull() ?: break
            val lineCount = header[4].toIntOrNull() ?: break
            index++
            if (id.isBlank() || lineCount <= 0 || index + lineCount > lines.size) break
            val snapshotText = lines.subList(index, index + lineCount).joinToString("\n")
            index += lineCount
            val snapshot = PlaybackStateCodec.decode(snapshotText) ?: continue
            if (snapshot.tracks.isEmpty() || !seen.add(id)) continue
            result += SavedQueue(id, name, snapshot, savedAtMs)
        }
        return result
    }
}
