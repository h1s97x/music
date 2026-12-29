package com.zenkit.music.domain.library

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SortPreferenceCodecTest {

    @Test
    fun defaultsToTitleAscending() {
        val default = SortPreference()
        assertEquals(TrackSortKey.TITLE, default.key)
        assertEquals(true, default.ascending)
        assertEquals(default, SortPreference.DEFAULT)
    }

    @Test
    fun roundTripsEveryKeyInBothDirections() {
        TrackSortKey.entries.forEach { key ->
            listOf(true, false).forEach { ascending ->
                val preference = SortPreference(key, ascending)
                assertEquals(preference, SortPreferenceCodec.decode(SortPreferenceCodec.encode(preference)))
            }
        }
    }

    @Test
    fun encodesCompactSingleLineFormat() {
        assertEquals("1;TITLE;asc", SortPreferenceCodec.encode(SortPreference.DEFAULT))
        assertEquals("1;DATE_ADDED;desc", SortPreferenceCodec.encode(SortPreference(TrackSortKey.DATE_ADDED, false)))
    }

    @Test
    fun rejectsMissingOrMalformedInput() {
        assertNull(SortPreferenceCodec.decode(null))
        assertNull(SortPreferenceCodec.decode(""))
        assertNull(SortPreferenceCodec.decode("   "))
        assertNull(SortPreferenceCodec.decode("garbage"))
        assertNull(SortPreferenceCodec.decode("1;TITLE"))
        assertNull(SortPreferenceCodec.decode("1;TITLE;asc;extra"))
        assertNull(SortPreferenceCodec.decode("2;TITLE;asc"))
    }

    @Test
    fun rejectsUnknownKeyOrDirection() {
        assertNull(SortPreferenceCodec.decode("1;BITRATE;asc"))
        assertNull(SortPreferenceCodec.decode("1;TITLE;up"))
        assertNull(SortPreferenceCodec.decode("1;;asc"))
        assertNull(SortPreferenceCodec.decode("1;TITLE;"))
    }

    @Test
    fun toleratesWhitespaceAndCase() {
        assertEquals(
            SortPreference(TrackSortKey.DURATION, false),
            SortPreferenceCodec.decode(" 1 ; duration ; DESC "),
        )
        assertEquals(
            SortPreference(TrackSortKey.FOLDER, true),
            SortPreferenceCodec.decode("1;Folder;Asc"),
        )
    }
}
