package com.zenkit.music

import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Guards the localized `strings.xml` files against key drift: every locale must define
 * exactly the same keys as the default (Simplified Chinese) resources and keep the
 * same printf-style placeholders per key.
 */
class StringResourcesTest {

    private val resDir: File = listOf(File("src/main/res"), File("app/src/main/res"))
        .firstOrNull { it.isDirectory }
        ?: error("Cannot locate src/main/res from ${File(".").absolutePath}")

    private val baseDir = File(resDir, "values")

    private fun parseStrings(file: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val result = LinkedHashMap<String, String>()
        for (i in 0 until nodes.length) {
            val element = nodes.item(i) as Element
            val name = element.getAttribute("name")
            assertTrue(result.put(name, element.textContent) == null, "Duplicate key $name in ${file.name}")
        }
        return result
    }

    private fun localeFiles(): List<Pair<File, Map<String, String>>> {
        val base = File(baseDir, "strings.xml")
        assertTrue(base.isFile, "Missing default strings.xml at $base")
        return baseDir.parentFile!!
            .listFiles { file -> file.isDirectory && file.name.startsWith("values") && File(file, "strings.xml").isFile }!!
            .map { dir -> File(dir, "strings.xml") }
            .filter { it != base }
            .sortedBy { it.parentFile.name }
            .map { it to parseStrings(it) }
    }

    private fun placeholders(value: String): List<String> =
        Regex("""%(\d+\$)?[a-zA-Z]""").findAll(value).map { it.value }.sorted().toList()

    @Test
    fun everyLocaleDefinesTheSameKeysAsBase() {
        val baseKeys = parseStrings(File(baseDir, "strings.xml")).keys
        val locales = localeFiles()
        assertTrue(locales.isNotEmpty(), "Expected at least one locale variant next to values/")
        for ((file, strings) in locales) {
            val dir = file.parentFile.name
            assertEquals(baseKeys, strings.keys, "Key mismatch in $dir/strings.xml")
        }
    }

    @Test
    fun everyLocaleKeepsFormatPlaceholders() {
        val base = parseStrings(File(baseDir, "strings.xml"))
        for ((file, strings) in localeFiles()) {
            val dir = file.parentFile.name
            for ((key, baseValue) in base) {
                assertEquals(
                    placeholders(baseValue),
                    placeholders(strings.getValue(key)),
                    "Placeholder mismatch for $key in $dir/strings.xml",
                )
            }
        }
    }

    @Test
    fun everyLocaleValueIsNonBlank() {
        for ((file, strings) in localeFiles()) {
            val dir = file.parentFile.name
            for ((key, value) in strings) {
                assertTrue(value.isNotBlank(), "Blank value for $key in $dir/strings.xml")
            }
        }
    }
}
