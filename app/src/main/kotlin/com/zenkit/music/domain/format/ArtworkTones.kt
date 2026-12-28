package com.zenkit.music.domain.format

/**
 * Picks a stable palette index for placeholder artwork so that albums without
 * embedded cover art still get a deterministic, varied look across launches.
 */
object ArtworkTones {
    fun index(seed: Long, count: Int): Int {
        if (count <= 1) return 0
        // SplitMix64 finalizer: cheap, well-distributed, pure Kotlin.
        var x = seed + 0x9E3779B97F4A7C15uL.toLong()
        x = (x xor (x ushr 30)) * -0x40A7B892E31B1A47L // 0xBF58476D1CE4E5B9
        x = (x xor (x ushr 27)) * -0x6B2FB644ECCEEE15L // 0x94D049BB133111EB
        x = x xor (x ushr 31)
        return ((x and Long.MAX_VALUE) % count).toInt()
    }
}
