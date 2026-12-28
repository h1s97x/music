package com.zenkit.music.domain.format

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ArtworkTonesTest {

    @Test
    fun indexIsStableForSameSeed() {
        for (seed in listOf(0L, 1L, 42L, -7L, Long.MAX_VALUE, Long.MIN_VALUE)) {
            assertEquals(ArtworkTones.index(seed, 6), ArtworkTones.index(seed, 6))
        }
    }

    @Test
    fun indexStaysInRangeForAnySeedAndCount() {
        val seeds = listOf(0L, -1L, 1L, 17L, 123_456_789L, Long.MIN_VALUE, Long.MAX_VALUE)
        for (count in 1..8) {
            for (seed in seeds) {
                val index = ArtworkTones.index(seed, count)
                assertTrue(index in 0 until count, "seed=$seed count=$count index=$index")
            }
        }
    }

    @Test
    fun singleOrEmptyPaletteAlwaysReturnsZero() {
        assertEquals(0, ArtworkTones.index(123L, 1))
        assertEquals(0, ArtworkTones.index(123L, 0))
        assertEquals(0, ArtworkTones.index(-99L, -3))
    }

    @Test
    fun consecutiveAlbumIdsSpreadAcrossAllPaletteSlots() {
        val count = 6
        val seen = BooleanArray(count)
        for (albumId in 0L until 400L) {
            seen[ArtworkTones.index(albumId, count)] = true
        }
        assertTrue(seen.all { it }, "expected every palette slot to be used, got ${seen.toList()}")
    }
}
