package com.ariaboost.app.component.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkCodecTest {

    @Test
    fun htmlExportAndImport_roundTripsFoldersAndLinks() {
        val items = listOf(
            BookmarkEntity(id = 1, title = "Dev", isFolder = true, parentId = 0, sortOrder = 0),
            BookmarkEntity(id = 2, title = "Kotlin", isFolder = true, parentId = 1, sortOrder = 1),
            BookmarkEntity(id = 3, title = "Kotlin Docs", url = "https://kotlinlang.org/docs", isFolder = false, parentId = 2, sortOrder = 2),
            BookmarkEntity(id = 4, title = "News & Updates", url = "https://example.com/?a=1&b=2", isFolder = false, parentId = 0, sortOrder = 3),
        )
        val html = BookmarkCodec.exportToHtml(items)
        assertTrue(html.contains("NETSCAPE-Bookmark-file-1"))

        val imported = BookmarkCodec.importFromHtml(html)
        assertEquals(0, imported.skippedInvalid)
        assertEquals(2, imported.items.size)
        assertEquals("Kotlin Docs", imported.items[0].title)
        assertEquals(listOf("Dev", "Kotlin"), imported.items[0].folderPath)
        assertEquals("News & Updates", imported.items[1].title)
        assertEquals("https://example.com/?a=1&b=2", imported.items[1].url)
        assertTrue(imported.items[1].folderPath.isEmpty())
    }

    @Test
    fun tsvExportAndImport_handlesMissingFolderAndInvalidUrls() {
        val items = listOf(
            BookmarkEntity(id = 1, title = "Work", isFolder = true, parentId = 0),
            BookmarkEntity(id = 2, title = "GitHub", url = "https://github.com", isFolder = false, parentId = 1),
            BookmarkEntity(id = 3, title = "Home", url = "https://example.com", isFolder = false, parentId = 0),
        )
        val tsv = BookmarkCodec.exportToTsv(items)
        val reimported = BookmarkCodec.importFromTsv(tsv)
        assertEquals(2, reimported.items.size)
        assertTrue(reimported.items[0].folderPath.isEmpty())
        assertEquals(listOf("Work"), reimported.items[1].folderPath)

        val mixed = """
            https://valid.example	Valid Site
            not-a-url	Bad Entry
            javascript:void(0)	Bookmarklet	Tools
        """.trimIndent()
        val result = BookmarkCodec.importFromTsv(mixed)
        assertEquals(2, result.items.size)
        assertEquals(1, result.skippedInvalid)
        assertEquals(listOf("Tools"), result.items[1].folderPath)
    }
}
