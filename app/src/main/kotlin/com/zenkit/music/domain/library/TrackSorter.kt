package com.zenkit.music.domain.library

import com.zenkit.music.domain.model.Track
import java.util.Locale

enum class TrackSortKey { TITLE, ARTIST, ALBUM, DURATION, DATE_ADDED, FOLDER }

object TrackSorter {
    fun sort(tracks: List<Track>, key: TrackSortKey, ascending: Boolean): List<Track> {
        val collator = LibraryOrganizer.zhCollator()
        val primary: Comparator<Track> = when (key) {
            TrackSortKey.TITLE -> Comparator { a, b -> collator.compare(a.title, b.title) }
            TrackSortKey.ARTIST -> Comparator { a, b ->
                firstNonZero(
                    collator.compare(a.artist, b.artist),
                    collator.compare(a.album, b.album),
                    collator.compare(a.title, b.title),
                )
            }
            TrackSortKey.ALBUM -> Comparator { a, b ->
                firstNonZero(
                    collator.compare(a.album, b.album),
                    compareValues(a.trackNumber.takeIf { it > 0 } ?: Int.MAX_VALUE, b.trackNumber.takeIf { it > 0 } ?: Int.MAX_VALUE),
                    collator.compare(a.title, b.title),
                )
            }
            TrackSortKey.DURATION -> compareBy { it.durationMs }
            TrackSortKey.DATE_ADDED -> compareBy { it.dateAddedSec }
            TrackSortKey.FOLDER -> Comparator { a, b ->
                firstNonZero(
                    collator.compare(a.folderPath.orEmpty(), b.folderPath.orEmpty()),
                    collator.compare(a.title, b.title),
                )
            }
        }
        val directed = if (ascending) primary else primary.reversed()
        return tracks.sortedWith { a, b ->
            val c = directed.compare(a, b)
            if (c != 0) c else compareValuesBy(a, b, { it.title.lowercase(Locale.ROOT) }, { it.id })
        }
    }

    private fun firstNonZero(vararg values: Int): Int = values.firstOrNull { it != 0 } ?: 0
}
