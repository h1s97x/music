package com.zenkit.music.domain.playback

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EqualizerTest {

    @Test
    fun defaultsAreFlatAndDisabled() {
        val settings = EqualizerSettings()
        assertFalse(settings.enabled)
        assertEquals(EqualizerPreset.FLAT, settings.preset)
        assertEquals(listOf(0, 0, 0, 0, 0), settings.bandLevelsDb)
    }

    @Test
    fun presetsCoverEveryBandAndStayInRange() {
        EqualizerCurves.presets.forEach { preset ->
            val levels = EqualizerCurves.levelsFor(preset)
            assertEquals(EqualizerCurves.frequenciesHz.size, levels.size)
            assertTrue(levels.all { it in EqualizerCurves.MIN_DB..EqualizerCurves.MAX_DB }, "preset $preset out of range")
        }
        assertEquals(EqualizerCurves.FLAT_LEVELS, EqualizerCurves.levelsFor(EqualizerPreset.FLAT))
        assertTrue(EqualizerCurves.levelsFor(EqualizerPreset.ROCK).max() > 0)
    }

    @Test
    fun interpolationHitsCurvePointsAndClampsEnds() {
        val freqs = EqualizerCurves.frequenciesHz
        val levels = EqualizerCurves.levelsFor(EqualizerPreset.ROCK)
        freqs.forEachIndexed { index, hz ->
            assertEquals(levels[index].toFloat(), EqualizerCurves.dbAt(freqs, levels, hz), 0.001f)
        }
        assertEquals(levels.first().toFloat(), EqualizerCurves.dbAt(freqs, levels, 10f))
        assertEquals(levels.last().toFloat(), EqualizerCurves.dbAt(freqs, levels, 20_000f))
    }

    @Test
    fun interpolationIsMonotonicBetweenAdjacentPoints() {
        val freqs = listOf(100f, 1000f)
        val levels = listOf(0, 12)
        val mid = EqualizerCurves.dbAt(freqs, levels, 316.2278f)
        assertEquals(6f, mid, 0.01f)
        val low = EqualizerCurves.dbAt(freqs, levels, 200f)
        val high = EqualizerCurves.dbAt(freqs, levels, 500f)
        assertTrue(low < mid && mid < high)
    }

    @Test
    fun selectingPresetReplacesBandLevels() {
        val rock = Equalizer.selectPreset(EqualizerSettings(enabled = true), EqualizerPreset.ROCK)
        assertEquals(EqualizerPreset.ROCK, rock.preset)
        assertEquals(EqualizerCurves.levelsFor(EqualizerPreset.ROCK), rock.bandLevelsDb)
        assertTrue(rock.enabled)
        // Custom is not a selectable preset and leaves settings untouched.
        assertEquals(rock, Equalizer.selectPreset(rock, EqualizerPreset.CUSTOM))
    }

    @Test
    fun editingBandPromotesToCustomAndClamps() {
        val edited = Equalizer.setBand(Equalizer.selectPreset(EqualizerSettings(), EqualizerPreset.POP), 0, 99)
        assertEquals(EqualizerPreset.CUSTOM, edited.preset)
        assertEquals(EqualizerCurves.MAX_DB, edited.bandLevelsDb[0])
        // Other bands keep the POP curve until they are edited too.
        assertEquals(EqualizerCurves.levelsFor(EqualizerPreset.POP)[1], edited.bandLevelsDb[1])

        val low = Equalizer.setBand(EqualizerSettings(), 4, -50)
        assertEquals(EqualizerCurves.MIN_DB, low.bandLevelsDb[4])
        assertEquals(edited, Equalizer.setBand(edited, 9, 3))
    }

    @Test
    fun toggleEnabledKeepsCurve() {
        val base = Equalizer.selectPreset(EqualizerSettings(), EqualizerPreset.JAZZ)
        val on = Equalizer.setEnabled(base, true)
        assertTrue(on.enabled)
        assertEquals(base.bandLevelsDb, on.bandLevelsDb)
        assertEquals(base.preset, on.preset)
    }

    @Test
    fun dbForFrequencyClampsToSafeRange() {
        val extreme = EqualizerSettings(bandLevelsDb = listOf(50, -50, 0, 0, 0))
        val db = EqualizerCurves.dbForFrequency(extreme, 60f)
        assertEquals(EqualizerCurves.MAX_DB.toFloat(), db)
        val low = EqualizerCurves.dbForFrequency(extreme, 10f)
        assertEquals(EqualizerCurves.MAX_DB.toFloat(), low)
    }

    @Test
    fun formatDbUsesExplicitPlusSign() {
        assertEquals("+5 dB", EqualizerCurves.formatDb(5))
        assertEquals("0 dB", EqualizerCurves.formatDb(0))
        assertEquals("-3 dB", EqualizerCurves.formatDb(-3))
    }

    @Test
    fun formatFrequencySwitchesToKilohertz() {
        assertEquals("60 Hz", EqualizerCurves.formatFrequency(60f))
        assertEquals("910 Hz", EqualizerCurves.formatFrequency(910f))
        assertEquals("3.6 kHz", EqualizerCurves.formatFrequency(3_600f))
        assertEquals("14 kHz", EqualizerCurves.formatFrequency(14_000f))
    }

    @Test
    fun formatFrequencyRoundsTenthsInsteadOfEmittingDotTen() {
        assertEquals("3 kHz", EqualizerCurves.formatFrequency(2_950f))
        assertEquals("4 kHz", EqualizerCurves.formatFrequency(3_950f))
        assertEquals("1 kHz", EqualizerCurves.formatFrequency(1_000f))
        assertEquals("2.5 kHz", EqualizerCurves.formatFrequency(2_500f))
        assertEquals("10.1 kHz", EqualizerCurves.formatFrequency(10_050f))
        assertEquals("999 Hz", EqualizerCurves.formatFrequency(999f))
        assertFalse(EqualizerCurves.formatFrequency(2_950f).contains(".10"))
    }

    @Test
    fun codecRoundTripsCustomCurveAndClampsStoredBands() {
        val custom = Equalizer.setBand(EqualizerSettings(enabled = true), 0, 7)
        assertEquals(custom, EqualizerCodec.decode(EqualizerCodec.encode(custom)))

        val clamped = assertNotNull(EqualizerCodec.decode("1;enabled=1;preset=CUSTOM;bands=99,0,0,0,-99"))
        assertEquals(EqualizerPreset.CUSTOM, clamped.preset)
        assertEquals(listOf(12, 0, 0, 0, -12), clamped.bandLevelsDb)
    }

    @Test
    fun codecFallsBackToFlatWhenCustomBandsAreDamaged() {
        val decoded = assertNotNull(EqualizerCodec.decode("1;enabled=1;preset=CUSTOM;bands=oops"))
        assertEquals(EqualizerPreset.FLAT, decoded.preset)
        assertEquals(EqualizerCurves.FLAT_LEVELS, decoded.bandLevelsDb)
        assertTrue(decoded.enabled)

        val shortBands = assertNotNull(EqualizerCodec.decode("1;enabled=0;preset=CUSTOM;bands=1,2"))
        assertEquals(EqualizerPreset.FLAT, shortBands.preset)
        assertEquals(EqualizerCurves.FLAT_LEVELS, shortBands.bandLevelsDb)

        val unknownPreset = assertNotNull(EqualizerCodec.decode("1;enabled=1;preset=METAL"))
        assertEquals(EqualizerPreset.FLAT, unknownPreset.preset)
        assertEquals(EqualizerCurves.FLAT_LEVELS, unknownPreset.bandLevelsDb)
    }

    @Test
    fun dbAtRejectsMismatchedOrEmptyCurves() {
        kotlin.test.assertFailsWith<IllegalArgumentException> {
            EqualizerCurves.dbAt(emptyList(), emptyList(), 100f)
        }
        kotlin.test.assertFailsWith<IllegalArgumentException> {
            EqualizerCurves.dbAt(listOf(100f, 200f), listOf(0), 150f)
        }
    }

    @Test
    fun codecRoundTrip() {
        val settings = Equalizer.setEnabled(
            Equalizer.setBand(Equalizer.selectPreset(EqualizerSettings(), EqualizerPreset.ROCK), 2, -7),
            true,
        )
        val encoded = EqualizerCodec.encode(settings)
        assertEquals(settings, EqualizerCodec.decode(encoded))
    }

    @Test
    fun codecRejectsGarbageAndFallsBackToPresetCurve() {
        assertNull(EqualizerCodec.decode(null))
        assertNull(EqualizerCodec.decode(""))
        assertNull(EqualizerCodec.decode("garbage"))
        val decoded = assertNotNull(EqualizerCodec.decode("1;enabled=1;preset=JAZZ;bands=oops"))
        assertEquals(EqualizerPreset.JAZZ, decoded.preset)
        assertEquals(EqualizerCurves.levelsFor(EqualizerPreset.JAZZ), decoded.bandLevelsDb)
        assertTrue(decoded.enabled)
    }

    @Test
    fun singlePointCurveReturnsLevelAtEveryFrequency() {
        val freqs = listOf(1000f)
        val levels = listOf(6)
        assertEquals(6f, EqualizerCurves.dbAt(freqs, levels, 20f))
        assertEquals(6f, EqualizerCurves.dbAt(freqs, levels, 1000f))
        assertEquals(6f, EqualizerCurves.dbAt(freqs, levels, 20_000f))
        assertEquals(6f, EqualizerCurves.dbAt(freqs, levels, 0f))
    }

    @Test
    fun setBandIgnoresOutOfRangeIndexAndClampsGain() {
        val settings = EqualizerSettings()
        assertEquals(settings, Equalizer.setBand(settings, -1, 5))
        assertEquals(settings, Equalizer.setBand(settings, 5, 5))
        val loud = Equalizer.setBand(settings, 0, 99)
        assertEquals(EqualizerCurves.MAX_DB, loud.bandLevelsDb[0])
        assertEquals(EqualizerPreset.CUSTOM, loud.preset)
        val quiet = Equalizer.setBand(settings, 4, -99)
        assertEquals(EqualizerCurves.MIN_DB, quiet.bandLevelsDb[4])
        assertEquals(listOf(0, 0, 0, 0, 0), settings.bandLevelsDb)
    }

    @Test
    fun selectingCustomPresetKeepsExistingCurve() {
        val rock = Equalizer.selectPreset(EqualizerSettings(), EqualizerPreset.ROCK)
        assertEquals(rock, Equalizer.selectPreset(rock, EqualizerPreset.CUSTOM))
    }
}
