package com.zenkit.music.data

import com.zenkit.music.testutil.FakeContext
import com.zenkit.music.testutil.FakeKeyValueStore
import com.zenkit.music.testutil.FakeSharedPreferences
import java.io.File
import java.nio.charset.Charset
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LyricsFileStoreTest {

    private val filesDir: File = Files.createTempDirectory("music-lyrics-test").toFile()
    private val store = LyricsFileStore(FakeContext(FakeSharedPreferences(), filesDir))
    private val lyricsDir = File(filesDir, LyricsFileStore.LYRICS_DIR)

    @Test
    fun importedLyricsLandInPrivateLyricsDirectory() {
        assertNull(store.fileFor(0L))
        assertNull(store.fileFor(-5L))
        assertEquals(File(lyricsDir, "42.lrc"), store.fileFor(42L))
    }

    @Test
    fun savesLoadsAndRemovesText() {
        assertFalse(store.has(7L))
        assertNull(store.load(7L))
        assertFalse(store.remove(7L))

        assertTrue(store.save(7L, "[00:01.00]第一句"))
        assertTrue(store.has(7L))
        assertEquals("[00:01.00]第一句", store.load(7L))
        assertTrue(File(lyricsDir, "7.lrc").isFile)

        assertTrue(store.save(7L, "覆盖"))
        assertEquals("覆盖", store.load(7L))

        assertTrue(store.remove(7L))
        assertFalse(store.has(7L))
        assertNull(store.load(7L))
    }

    @Test
    fun rejectsBlankTrackIdsAndEmptyFiles() {
        assertFalse(store.save(0L, "text"))
        assertFalse(store.has(0L))

        lyricsDir.mkdirs()
        File(lyricsDir, "9.lrc").writeText("")
        assertFalse(store.has(9L))
        assertNull(store.load(9L))
    }

    @Test
    fun loadDecodesWhateverEncodingTheFileUses() {
        lyricsDir.mkdirs()
        val gb18030 = Charset.forName("GB18030")
        File(lyricsDir, "11.lrc").writeBytes("[00:01.00]中文".toByteArray(gb18030))
        assertEquals("[00:01.00]中文", store.load(11L))
    }

    @Test
    fun migrationMovesLegacyEntriesOnce() {
        val legacy = FakeKeyValueStore().apply {
            values["lyrics_v1_3"] = "三"
            values["lyrics_v1_1"] = "一"
            values["lyrics_v1_2"] = "   "
            values["lyrics_v1_bad"] = "忽略"
            values["unrelated"] = "保持"
        }
        val lyricsStore = LyricsStore(legacy)

        assertEquals(listOf(1L to "一", 3L to "三"), lyricsStore.legacyEntries())
        assertEquals(0, lyricsStore.migrateTo(store))

        assertEquals("一", store.load(1L))
        assertEquals("三", store.load(3L))
        assertFalse(legacy.values.containsKey("lyrics_v1_1"))
        assertFalse(legacy.values.containsKey("lyrics_v1_3"))
        assertEquals("1", legacy.values[LyricsStore.KEY_MIGRATED])
        assertEquals("保持", legacy.values["unrelated"])
        // A second run is a no-op because the marker is stored.
        assertEquals(0, lyricsStore.migrateTo(store))
    }

    @Test
    fun migrationKeepsLegacyEntryWhenTheWriteFails() {
        val legacy = FakeKeyValueStore().apply { values["lyrics_v1_1"] = "一" }
        val lyricsStore = LyricsStore(legacy)
        val root = File(filesDir, "blocked-root").apply { mkdirs() }
        // A regular file where the lyrics directory should be makes every write fail.
        File(root, LyricsFileStore.LYRICS_DIR).writeText("not a directory")
        val blocked = LyricsFileStore(FakeContext(FakeSharedPreferences(), root))

        assertEquals(1, lyricsStore.migrateTo(blocked))
        assertEquals(setOf("lyrics_v1_1"), legacy.values.keys)
        assertFalse(blocked.has(1L))
    }
}
