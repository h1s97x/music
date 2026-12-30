package com.zenkit.music.domain.format

/**
 * Pure rules for the now-playing backdrop: whether the cover may also be blurred, and which two
 * cover colours become the gradient. No Android types, so both decisions stay unit-testable.
 */
object BackdropTones {

    /** Blur needs the API 31 render pipeline; older or low-memory devices keep a pure gradient. */
    const val BLUR_MIN_SDK = 31

    fun canBlur(sdkInt: Int, isLowRamDevice: Boolean): Boolean = sdkInt >= BLUR_MIN_SDK && !isLowRamDevice

    /**
     * Picks the gradient stops from the colours a palette returned: the brightest candidate on top
     * and the darkest at the bottom, so the transport controls keep their contrast. Returns `null`
     * when nothing usable came back, which leaves the caller's placeholder gradient in place.
     */
    fun gradient(candidates: List<Int>): Pair<Int, Int>? {
        if (candidates.isEmpty()) return null
        val brightest = candidates.maxBy { luminance(it) }
        val darkest = candidates.minBy { luminance(it) }
        return if (brightest == darkest) brightest to darken(brightest) else brightest to darkest
    }

    /** Perceived brightness of an `0xAARRGGBB` colour. */
    fun luminance(color: Int): Double =
        0.2126 * ((color shr 16) and 0xFF) + 0.7152 * ((color shr 8) and 0xFF) + 0.0722 * (color and 0xFF)

    /** Halves the brightness of [color] so a single-colour palette still gets a visible gradient. */
    fun darken(color: Int): Int {
        val alpha = (color ushr 24) and 0xFF
        val red = ((color shr 16) and 0xFF) / 2
        val green = ((color shr 8) and 0xFF) / 2
        val blue = (color and 0xFF) / 2
        return (alpha shl 24) or (red shl 16) or (green shl 8) or blue
    }
}
