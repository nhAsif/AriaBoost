package com.ariaboost.app.component.browser

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TabManagerTest {

    @Test
    fun restoreTabs_normalTabsRestoreLazily_activeTabMarkedLoaded() = runTest {
        val store = InMemoryTabPersistenceStore()
        store.saveTabs(
            listOf(
                TabEntity(id = "t1", url = "https://example.com", title = "Example", orderIndex = 0, lastActiveAt = 100L),
                TabEntity(id = "t2", url = "https://kotlinlang.org", title = "Kotlin", orderIndex = 1, lastActiveAt = 200L),
                TabEntity(id = "t3", url = "https://android.com", title = "Android", orderIndex = 2, lastActiveAt = 150L),
            ),
        )
        val manager = TabManager(store, isIncognitoSession = false)

        val active = manager.restoreTabs(restoreEnabled = true)

        assertEquals("t2", active.id)
        val tabs = manager.tabs.value
        assertEquals(3, tabs.size)
        assertTrue(tabs.first { it.id == "t1" }.isLazy)
        assertFalse(tabs.first { it.id == "t2" }.isLazy)
        assertTrue(tabs.first { it.id == "t3" }.isLazy)
    }

    @Test
    fun incognitoTabs_neverWrittenToDisk() = runTest {
        val store = InMemoryTabPersistenceStore()
        val manager = TabManager(store, isIncognitoSession = true)

        manager.createTab(url = "https://secret.example", title = "Secret")
        manager.persistAllTabsNow()

        assertTrue(store.loadTabs().isEmpty())
    }

    @Test
    fun cloneTab_preservesUrlAndHistoryStateSnapshot() = runTest {
        val store = InMemoryTabPersistenceStore()
        val manager = TabManager(store)
        val original = manager.createTab(url = "https://example.org/docs", title = "Docs")
        val snapshot = byteArrayOf(1, 2, 3, 4, 5)
        manager.updateHistorySnapshot(original.id, snapshot)

        val cloned = manager.cloneTab(original.id)

        assertNotNull(cloned)
        assertEquals(original.url, cloned!!.url)
        assertEquals(original.title, cloned.title)
        assertTrue(snapshot.contentEquals(manager.getHistorySnapshot(cloned.id)))
        assertEquals(2, manager.tabs.value.size)
    }

    @Test
    fun closeTab_producesUndoTokenAndUndoRestoresOrder() = runTest {
        val store = InMemoryTabPersistenceStore()
        val manager = TabManager(store)
        val t1 = manager.createTab(url = "https://one.test", title = "One")
        val t2 = manager.createTab(url = "https://two.test", title = "Two")
        val t3 = manager.createTab(url = "https://three.test", title = "Three")

        val token = manager.closeTab(t2.id, snackbarDurationMs = 4500)

        assertNotNull(token)
        assertEquals(4500, token!!.durationMs)
        assertEquals(1, token.originalIndex)
        assertEquals(listOf(t1.id, t3.id), manager.tabs.value.map { it.id })

        manager.undoClose(token)

        assertEquals(listOf(t1.id, t2.id, t3.id), manager.tabs.value.map { it.id })
        assertEquals(t2.id, manager.activeTabId.value)
        assertNull(manager.lastUndoToken.value)
    }

    @Test
    fun moveTab_reordersAndPersistsImmediately() = runTest {
        val store = InMemoryTabPersistenceStore()
        val manager = TabManager(store)
        val t1 = manager.createTab(url = "https://a.test")
        val t2 = manager.createTab(url = "https://b.test")
        val t3 = manager.createTab(url = "https://c.test")

        manager.moveTab(fromIndex = 2, toIndex = 0)

        assertEquals(listOf(t3.id, t1.id, t2.id), manager.tabs.value.map { it.id })
        assertEquals(listOf(t3.id, t1.id, t2.id), store.loadTabs().sortedBy { it.orderIndex }.map { it.id })
    }

    @Test
    fun loadAllLazyTabs_clearsLazyFlag() = runTest {
        val store = InMemoryTabPersistenceStore()
        store.saveTabs(
            listOf(
                TabEntity(id = "a", url = "https://a.test", orderIndex = 0),
                TabEntity(id = "b", url = "https://b.test", orderIndex = 1),
            ),
        )
        val manager = TabManager(store)
        manager.restoreTabs(restoreEnabled = true)

        val loaded = manager.loadAllLazyTabs()

        assertEquals(1, loaded.size)
        assertTrue(manager.tabs.value.none { it.isLazy })
    }
}
