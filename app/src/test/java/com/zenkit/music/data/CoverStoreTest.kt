package com.zenkit.music.data

import kotlin.test.Test
import kotlin.test.assertEquals

class CoverStoreTest {
    @Test
    fun keepsOriginalSizeForSmallImages() {
        assertEquals(1, CoverStore.sampleSizeFor(640, 480, 640))
        assertEquals(1, CoverStore.sampleSizeFor(300, 300, 640))
    }

    @Test
    fun halvesUntilWithinMaxSize() {
        assertEquals(2, CoverStore.sampleSizeFor(1280, 800, 640))
        assertEquals(4, CoverStore.sampleSizeFor(4096, 3072, 640))
        assertEquals(8, CoverStore.sampleSizeFor(8192, 6144, 640))
    }

    @Test
    fun usesLongestSideForPortraitImages() {
        assertEquals(2, CoverStore.sampleSizeFor(800, 1600, 640))
        assertEquals(4, CoverStore.sampleSizeFor(1200, 2560, 640))
    }

    @Test
    fun samplesAtExactHalfBoundaryOnly() {
        assertEquals(1, CoverStore.sampleSizeFor(1279, 1279, 640))
        assertEquals(2, CoverStore.sampleSizeFor(1280, 1280, 640))
    }

    @Test
    fun degenerateDimensionsNeverSubsample() {
        assertEquals(1, CoverStore.sampleSizeFor(0, 0, 640))
        assertEquals(1, CoverStore.sampleSizeFor(0, 500, 640))
        assertEquals(1, CoverStore.sampleSizeFor(-100, -100, 640))
    }
}
