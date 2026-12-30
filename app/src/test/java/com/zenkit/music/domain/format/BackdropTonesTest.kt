package com.zenkit.music.domain.format

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackdropTonesTest {

    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF000000.toInt()
    private val grey = 0xFF808080.toInt()

    @Test
    fun blurNeedsApi31AndEnoughMemory() {
        assertEquals(31, BackdropTones.BLUR_MIN_SDK)
        assertTrue(BackdropTones.canBlur(sdkInt = 31, isLowRamDevice = false))
        assertTrue(BackdropTones.canBlur(sdkInt = 36, isLowRamDevice = false))
        assertFalse(BackdropTones.canBlur(sdkInt = 30, isLowRamDevice = false))
        assertFalse(BackdropTones.canBlur(sdkInt = 36, isLowRamDevice = true))
    }

    @Test
    fun gradientNeedsAtLeastOneCandidate() {
        assertNull(BackdropTones.gradient(emptyList()))
    }

    @Test
    fun gradientRunsFromBrightestToDarkestWhateverTheOrder() {
        assertEquals(white to black, BackdropTones.gradient(listOf(black, white)))
        assertEquals(white to black, BackdropTones.gradient(listOf(white, black)))
        assertEquals(white to black, BackdropTones.gradient(listOf(grey, black, white)))
    }

    @Test
    fun singleColourFallsBackToADarkerStop() {
        assertEquals(grey to BackdropTones.darken(grey), BackdropTones.gradient(listOf(grey)))
        assertEquals(0xFF404040.toInt(), BackdropTones.darken(grey))
    }

    @Test
    fun darkenKeepsAlphaAndHalvesEveryChannel() {
        assertEquals(0xFF402010.toInt(), BackdropTones.darken(0xFF804020.toInt()))
        assertEquals(0x80000000.toInt(), BackdropTones.darken(0x80000000.toInt()))
        assertEquals(black, BackdropTones.darken(black))
    }

    @Test
    fun luminanceFollowsPerceivedBrightness() {
        assertTrue(BackdropTones.luminance(white) > BackdropTones.luminance(grey))
        assertTrue(BackdropTones.luminance(grey) > BackdropTones.luminance(black))
        // Green reads brighter than blue at the same channel value.
        assertTrue(BackdropTones.luminance(0xFF00FF00.toInt()) > BackdropTones.luminance(0xFF0000FF.toInt()))
    }
}
