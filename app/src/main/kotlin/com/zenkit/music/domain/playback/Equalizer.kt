package com.zenkit.music.domain.playback

import kotlin.math.roundToInt

/** User-selectable equalizer presets. [CUSTOM] is entered automatically once a band is dragged. */
enum class EqualizerPreset { FLAT, POP, ROCK, JAZZ, CLASSICAL, CUSTOM }

/**
 * Persisted equalizer configuration. [bandLevelsDb] holds one whole-decibel gain per curve point
 * in [EqualizerCurves.frequenciesHz]; device bands are interpolated from that curve.
 */
data class EqualizerSettings(
    val enabled: Boolean = false,
    val preset: EqualizerPreset = EqualizerPreset.FLAT,
    val bandLevelsDb: List<Int> = EqualizerCurves.FLAT_LEVELS,
)

/** Pure equalizer curve math so preset and interpolation rules can be verified on the JVM. */
object EqualizerCurves {
    const val MIN_DB = -12
    const val MAX_DB = 12

    val frequenciesHz: List<Float> = listOf(60f, 230f, 910f, 3_600f, 14_000f)
    val FLAT_LEVELS: List<Int> = listOf(0, 0, 0, 0, 0)

    val presets: List<EqualizerPreset> = listOf(
        EqualizerPreset.FLAT,
        EqualizerPreset.POP,
        EqualizerPreset.ROCK,
        EqualizerPreset.JAZZ,
        EqualizerPreset.CLASSICAL,
    )

    fun levelsFor(preset: EqualizerPreset): List<Int> = when (preset) {
        EqualizerPreset.FLAT, EqualizerPreset.CUSTOM -> FLAT_LEVELS
        EqualizerPreset.POP -> listOf(-1, 2, 5, 1, -2)
        EqualizerPreset.ROCK -> listOf(5, 3, -2, 3, 4)
        EqualizerPreset.JAZZ -> listOf(4, 2, -2, 2, 5)
        EqualizerPreset.CLASSICAL -> listOf(5, 3, 0, 3, 5)
    }

    fun clampDb(level: Int): Int = level.coerceIn(MIN_DB, MAX_DB)

    /**
     * Linearly interpolates [levelsDb] (sampled at [frequenciesHz]) in log-frequency space at
     * [frequencyHz], clamping to the end values outside the curve range.
     */
    fun dbAt(frequenciesHz: List<Float>, levelsDb: List<Int>, frequencyHz: Float): Float {
        require(frequenciesHz.size == levelsDb.size && frequenciesHz.isNotEmpty()) { "curve size mismatch" }
        val first = frequenciesHz.first()
        val last = frequenciesHz.last()
        val target = frequencyHz.coerceAtLeast(1f)
        if (target <= first) return levelsDb.first().toFloat()
        if (target >= last) return levelsDb.last().toFloat()
        for (i in 0 until frequenciesHz.lastIndex) {
            val low = frequenciesHz[i]
            val high = frequenciesHz[i + 1]
            if (target <= high) {
                val ratio =
                    (kotlin.math.ln(target) - kotlin.math.ln(low)) /
                        (kotlin.math.ln(high) - kotlin.math.ln(low))
                val t = ratio.coerceIn(0f, 1f)
                return levelsDb[i] + (levelsDb[i + 1] - levelsDb[i]) * t
            }
        }
        return levelsDb.last().toFloat()
    }

    /** Gain in dB for [settings] at an arbitrary [frequencyHz]. */
    fun dbForFrequency(settings: EqualizerSettings, frequencyHz: Float): Float =
        dbAt(frequenciesHz, settings.bandLevelsDb, frequencyHz).coerceIn(MIN_DB.toFloat(), MAX_DB.toFloat())

    /** Formats a whole-decibel gain like "+5 dB" or "0 dB" for the UI. */
    fun formatDb(level: Int): String = if (level > 0) "+$level dB" else "$level dB"

    /** Compact frequency label such as "60 Hz", "910 Hz", "3.6 kHz" or "14 kHz". */
    fun formatFrequency(hz: Float): String {
        if (hz < 1_000f) return "${hz.roundToInt()} Hz"
        // Round to tenths first so 2.95 kHz becomes "3 kHz" instead of the invalid "2.10 kHz".
        val tenths = (hz / 100f).roundToInt()
        val whole = tenths / 10
        val decimal = tenths % 10
        return if (decimal == 0) "$whole kHz" else "$whole.$decimal kHz"
    }
}

/** Immutable state transitions for [EqualizerSettings]. */
object Equalizer {
    fun setEnabled(settings: EqualizerSettings, enabled: Boolean): EqualizerSettings =
        settings.copy(enabled = enabled)

    fun selectPreset(settings: EqualizerSettings, preset: EqualizerPreset): EqualizerSettings {
        if (preset == EqualizerPreset.CUSTOM) return settings
        return settings.copy(preset = preset, bandLevelsDb = EqualizerCurves.levelsFor(preset))
    }

    /** Sets one curve band in whole dB; any manual change promotes the curve to [EqualizerPreset.CUSTOM]. */
    fun setBand(settings: EqualizerSettings, index: Int, db: Int): EqualizerSettings {
        if (index !in settings.bandLevelsDb.indices) return settings
        val levels = settings.bandLevelsDb.toMutableList()
        levels[index] = EqualizerCurves.clampDb(db)
        return settings.copy(preset = EqualizerPreset.CUSTOM, bandLevelsDb = levels)
    }
}

/** Tolerant persistence codec for [EqualizerSettings]. */
object EqualizerCodec {
    private const val VERSION = "1"

    fun encode(settings: EqualizerSettings): String = buildString {
        append(VERSION)
        append(";enabled=").append(if (settings.enabled) 1 else 0)
        append(";preset=").append(settings.preset.name)
        append(";bands=").append(settings.bandLevelsDb.joinToString(","))
    }

    fun decode(raw: String?): EqualizerSettings? {
        if (raw.isNullOrBlank()) return null
        val fields = raw.split(';').mapNotNull { part ->
            val idx = part.indexOf('=')
            if (idx <= 0) null else part.substring(0, idx) to part.substring(idx + 1)
        }.toMap()
        if (fields["v"] == null && !raw.startsWith("$VERSION;")) return null
        val enabled = fields["enabled"] == "1"
        val preset = fields["preset"]?.let { name ->
            EqualizerPreset.entries.firstOrNull { it.name == name }
        } ?: EqualizerPreset.FLAT
        val storedBands = fields["bands"]?.split(',')?.mapNotNull { it.trim().toIntOrNull() }
            ?.takeIf { it.size == EqualizerCurves.frequenciesHz.size }
            ?.map { EqualizerCurves.clampDb(it) }
        // CUSTOM has no curve of its own, so a damaged band list falls back to FLAT instead of
        // showing an editable "custom" preset whose bands are silently flat.
        val effectivePreset = if (storedBands == null && preset == EqualizerPreset.CUSTOM) {
            EqualizerPreset.FLAT
        } else {
            preset
        }
        val bands = storedBands ?: EqualizerCurves.levelsFor(effectivePreset)
        return EqualizerSettings(enabled = enabled, preset = effectivePreset, bandLevelsDb = bands)
    }
}
