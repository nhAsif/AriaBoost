package com.ariaboost.app.feature.details

import com.ariaboost.app.component.engine.Aria2File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TorrentTreeBuilderTest {

    private val sampleFiles = listOf(
        Aria2File(index = "1", path = "/storage/emulated/0/Download/Album/cd1/track02.flac", length = "3000", completedLength = "1500", selected = "true"),
        Aria2File(index = "2", path = "/storage/emulated/0/Download/Album/cd1/track01.flac", length = "2000", completedLength = "2000", selected = "true"),
        Aria2File(index = "3", path = "/storage/emulated/0/Download/Album/cover.jpg", length = "500", completedLength = "0", selected = "false"),
    )

    @Test
    fun sortFilesHandlesNameSizeAndProgress() {
        val byName = TorrentTreeBuilder.sortFiles(sampleFiles, TorrentFileSortMode.NAME_ASC)
        assertEquals(listOf("cover.jpg", "track01.flac", "track02.flac"), byName.map { TorrentTreeBuilder.displayName(it) })

        val bySizeDesc = TorrentTreeBuilder.sortFiles(sampleFiles, TorrentFileSortMode.SIZE_DESC)
        assertEquals(listOf("1", "2", "3"), bySizeDesc.map { it.index })

        val byProgressDesc = TorrentTreeBuilder.sortFiles(sampleFiles, TorrentFileSortMode.PROGRESS_DESC)
        assertEquals(listOf("2", "1", "3"), byProgressDesc.map { it.index })
    }

    @Test
    fun filterFilesMatchesRelativePathCaseInsensitive() {
        val matched = TorrentTreeBuilder.filterFiles(sampleFiles, "CD1/TRACK01")
        assertEquals(1, matched.size)
        assertEquals("2", matched[0].index)
    }

    @Test
    fun buildVisibleEntriesGroupsAndRespectsExpandedState() {
        val allFolders = TorrentTreeBuilder.collectAllFolderPaths(sampleFiles)
        assertEquals(setOf("cd1"), allFolders)

        val collapsed = TorrentTreeBuilder.buildVisibleEntries(sampleFiles, emptySet())
        assertEquals(2, collapsed.size)
        val cd1Folder = collapsed[0] as TorrentTreeEntry.Folder
        assertEquals("cd1", cd1Folder.name)
        assertEquals(setOf(1, 2), cd1Folder.fileIndices)
        assertEquals(5000L, cd1Folder.totalBytes)
        assertEquals(3500L, cd1Folder.completedBytes)
        assertTrue(collapsed[1] is TorrentTreeEntry.FileLeaf)

        val expanded = TorrentTreeBuilder.buildVisibleEntries(sampleFiles, setOf("cd1"))
        assertEquals(4, expanded.size)
        assertEquals(1, expanded[1].depth)
        assertEquals(1, expanded[2].depth)
    }
}
