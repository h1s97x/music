package com.zenkit.music.data

import com.zenkit.music.testutil.FakeContext
import com.zenkit.music.testutil.FakeSharedPreferences
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CoverStoreFileTest {

    private val filesDir: File = Files.createTempDirectory("music-cover-test").toFile()
    private val store = CoverStore(FakeContext(FakeSharedPreferences(), filesDir))
    private val coversDir = File(filesDir, "covers")

    @Test
    fun fileForRejectsNonPositiveAlbumsAndTargetsCoversDirectory() {
        assertNull(store.fileFor(0L))
        assertNull(store.fileFor(-3L))

        val file = store.fileFor(12L)
        assertEquals(File(coversDir, "album_12.jpg"), file)
    }

    @Test
    fun hasCustomRequiresNonEmptyFile() {
        assertFalse(store.hasCustom(0L))
        assertFalse(store.hasCustom(5L))

        coversDir.mkdirs()
        val empty = File(coversDir, "album_5.jpg").apply { writeText("") }
        assertFalse(store.hasCustom(5L))

        empty.writeText("jpeg")
        assertTrue(store.hasCustom(5L))
    }

    @Test
    fun customAlbumIdsFiltersInvalidNamesEmptyFilesAndDirectories() {
        coversDir.mkdirs()
        File(coversDir, "album_1.jpg").writeText("a")
        File(coversDir, "album_42.jpg").writeText("b")
        File(coversDir, "album_7.jpg").writeText("")
        File(coversDir, "album_bad.jpg").writeText("c")
        File(coversDir, "album_9.png").writeText("d")
        File(coversDir, "other.jpg").writeText("e")
        File(coversDir, "album_3.jpg").mkdirs()

        assertEquals(setOf(1L, 42L), store.customAlbumIds())
    }

    @Test
    fun customAlbumIdsReturnsEmptyWhenDirectoryMissing() {
        assertTrue(store.customAlbumIds().isEmpty())
    }

    @Test
    fun removeDeletesExistingCoverAndReportsResult() {
        assertFalse(store.remove(0L))
        assertFalse(store.remove(8L))

        coversDir.mkdirs()
        val file = File(coversDir, "album_8.jpg").apply { writeText("img") }
        assertTrue(store.remove(8L))
        assertFalse(file.exists())
        assertFalse(store.remove(8L))
    }
}
