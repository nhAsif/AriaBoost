package com.ariaboost.app.component.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserDatabaseMigrationTest {

    @Test
    fun migration1To2_createsAllNewTablesWithoutDroppingExisting() {
        val statements = BrowserDatabase.MIGRATION_1_2_STATEMENTS
        val joined = statements.joinToString("\n")
        assertTrue(joined.contains("CREATE TABLE IF NOT EXISTS `bookmarks`"))
        assertTrue(joined.contains("CREATE TABLE IF NOT EXISTS `browser_history`"))
        assertTrue(joined.contains("CREATE TABLE IF NOT EXISTS `shortcut_tiles`"))
        assertTrue(joined.contains("CREATE TABLE IF NOT EXISTS `news_hidden_items`"))
        assertTrue(joined.contains("CREATE TABLE IF NOT EXISTS `saved_pages`"))
        assertFalse(joined.contains("DROP TABLE"))
        assertFalse(joined.contains("browser_tabs"))
        assertFalse(joined.contains("url_to_app_mappings"))
    }

    @Test
    fun migration1To2_createsExpectedIndices() {
        val joined = BrowserDatabase.MIGRATION_1_2_STATEMENTS.joinToString("\n")
        assertTrue(joined.contains("index_bookmarks_parent_id"))
        assertTrue(joined.contains("index_bookmarks_url"))
        assertTrue(joined.contains("index_browser_history_visited_at"))
        assertTrue(joined.contains("index_news_hidden_items_kind_value"))
        assertTrue(joined.contains("index_saved_pages_saved_at"))
        assertTrue(joined.contains("index_saved_pages_source_url"))
    }

    @Test
    fun bookmarkHierarchy_preventsCycleOnMove() {
        val root = BookmarkEntity(id = 1L, title = "Work", isFolder = true, parentId = 0L)
        val child = BookmarkEntity(id = 2L, title = "Docs", isFolder = true, parentId = 1L)
        val grandChild = BookmarkEntity(id = 3L, title = "Specs", isFolder = true, parentId = 2L)
        val link = BookmarkEntity(id = 4L, title = "Site", url = "https://example.com", isFolder = false, parentId = 3L)
        val all = listOf(root, child, grandChild, link)

        assertTrue(BookmarkHierarchy.wouldCreateCycle(all, setOf(1L), 1L))
        assertTrue(BookmarkHierarchy.wouldCreateCycle(all, setOf(1L), 2L))
        assertTrue(BookmarkHierarchy.wouldCreateCycle(all, setOf(1L), 3L))
        assertFalse(BookmarkHierarchy.wouldCreateCycle(all, setOf(4L), 1L))
        assertFalse(BookmarkHierarchy.wouldCreateCycle(all, setOf(3L), 0L))
        assertEquals(listOf(root, child, grandChild), BookmarkHierarchy.folderPath(all, 3L))
    }

    @Test
    fun bookmarkHierarchy_sortsFoldersFirstWhenEnabled() {
        val items = listOf(
            BookmarkEntity(id = 1L, title = "B Link", url = "https://b.com", isFolder = false, sortOrder = 0),
            BookmarkEntity(id = 2L, title = "A Folder", isFolder = true, sortOrder = 2),
            BookmarkEntity(id = 3L, title = "C Link", url = "https://c.com", isFolder = false, sortOrder = 1),
        )
        val withFoldersFirst = BookmarkHierarchy.sortedChildren(items, 0L, foldersFirst = true)
        assertEquals(listOf(2L, 1L, 3L), withFoldersFirst.map { it.id })

        val naturalOrder = BookmarkHierarchy.sortedChildren(items, 0L, foldersFirst = false)
        assertEquals(listOf(1L, 3L, 2L), naturalOrder.map { it.id })
    }
}
