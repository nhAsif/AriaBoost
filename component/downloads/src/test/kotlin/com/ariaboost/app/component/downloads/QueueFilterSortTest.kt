package com.ariaboost.app.component.downloads

import org.junit.Assert.assertEquals
import org.junit.Test

class QueueFilterSortTest {

    private fun task(
        id: String,
        name: String,
        status: DownloadStatus = DownloadStatus.ACTIVE,
        category: DownloadCategory = DownloadCategory.VIDEO,
        size: Long = 1000L,
        createdAt: Long = 1000L,
        customOrder: Int = 0,
    ) = DownloadTask(
        id = id,
        aria2Gid = null,
        url = "https://example.com/$name",
        mirrors = emptyList(),
        fileName = name,
        saveDir = "/tmp",
        safTreeUri = null,
        stagingDir = null,
        category = category,
        kind = DownloadKind.URI,
        status = status,
        totalBytes = size,
        completedBytes = 0L,
        uploadedBytes = 0L,
        downloadSpeed = 0L,
        uploadSpeed = 0L,
        connections = 4,
        activeConnections = 0,
        seeders = 0,
        maxSpeedBytesPerSec = 0L,
        queueOrder = 0,
        errorCode = null,
        errorMessage = null,
        infoHash = null,
        seedRatio = 1.0,
        seedTimeMinutes = 0,
        createdAt = createdAt,
        updatedAt = createdAt,
        completedAt = null,
        customOrder = customOrder,
    )

    @Test
    fun filtersByTabCategoryTimeAndSearch() {
        val now = 1_700_000_000_000L
        val day = 86_400_000L
        val items = listOf(
            task("1", "alpha.mp4", DownloadStatus.ACTIVE, DownloadCategory.VIDEO, 500, now - 1000L),
            task("2", "beta.zip", DownloadStatus.COMPLETE, DownloadCategory.ARCHIVES, 900, now - day),
            task("3", "gamma.mp4", DownloadStatus.ERROR, DownloadCategory.VIDEO, 200, now - 2000L),
            task("4", "alpha_old.mp4", DownloadStatus.ACTIVE, DownloadCategory.VIDEO, 300, now - 10 * day),
        )

        val result = QueueFilterSort.filterAndSort(
            tasks = items,
            tab = FilterTab.DOWNLOADING,
            category = DownloadCategory.VIDEO,
            timeFilter = TimeFilter.THIS_WEEK,
            sortOrder = SortOrder.SIZE_DESC,
            searchQuery = "alpha",
            nowMillis = now,
        )
        assertEquals(listOf("1"), result.map { it.id })
    }

    @Test
    fun sortsByCustomOrderNameAndSize() {
        val items = listOf(
            task("1", "charlie.bin", size = 100, customOrder = 2),
            task("2", "alpha.bin", size = 300, customOrder = 0),
            task("3", "bravo.bin", size = 200, customOrder = 1),
        )
        assertEquals(
            listOf("2", "3", "1"),
            QueueFilterSort.filterAndSort(items, FilterTab.ALL, DownloadCategory.ALL, TimeFilter.ALL, SortOrder.CUSTOM, "").map { it.id },
        )
        assertEquals(
            listOf("2", "3", "1"),
            QueueFilterSort.filterAndSort(items, FilterTab.ALL, DownloadCategory.ALL, TimeFilter.ALL, SortOrder.NAME_ASC, "").map { it.id },
        )
        assertEquals(
            listOf("1", "3", "2"),
            QueueFilterSort.filterAndSort(items, FilterTab.ALL, DownloadCategory.ALL, TimeFilter.ALL, SortOrder.NAME_DESC, "").map { it.id },
        )
        assertEquals(
            listOf("2", "3", "1"),
            QueueFilterSort.filterAndSort(items, FilterTab.ALL, DownloadCategory.ALL, TimeFilter.ALL, SortOrder.SIZE_DESC, "").map { it.id },
        )
    }

    @Test
    fun parsesAria2BitfieldHexToChunks() {
        // 0xF0 = 1111 0000 -> first 4 of 8 pieces complete
        val chunks = QueueFilterSort.parseBitfieldToChunks("f0", 8)
        assertEquals(1, chunks.size)
        assertEquals(0f, chunks[0].startFraction, 0.001f)
        assertEquals(0.5f, chunks[0].endFraction, 0.001f)
    }
}
