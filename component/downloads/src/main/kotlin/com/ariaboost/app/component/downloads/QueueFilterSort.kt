package com.ariaboost.app.component.downloads

import java.util.Calendar
import java.util.Locale

object QueueFilterSort {
    fun filterAndSort(
        tasks: List<DownloadTask>,
        tab: FilterTab,
        category: DownloadCategory,
        timeFilter: TimeFilter,
        sortOrder: SortOrder,
        searchQuery: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<DownloadTask> {
        val query = searchQuery.trim().lowercase(Locale.US)
        val filtered = tasks.filter { task ->
            val tabMatch = when (tab) {
                FilterTab.ALL -> true
                FilterTab.DOWNLOADING -> task.isInProgress || task.status == DownloadStatus.PAUSED
                FilterTab.FINISHED -> task.status == DownloadStatus.COMPLETE
                FilterTab.ERROR -> task.status == DownloadStatus.ERROR
                FilterTab.SCHEDULED -> false // Populated when Phase 3 scheduler attaches schedule IDs.
            }
            val catMatch = category == DownloadCategory.ALL || task.category == category
            val timeMatch = matchesTimeFilter(task.createdAt, timeFilter, nowMillis)
            val queryMatch = query.isEmpty() ||
                task.fileName.lowercase(Locale.US).contains(query) ||
                task.url.lowercase(Locale.US).contains(query)
            tabMatch && catMatch && timeMatch && queryMatch
        }
        return when (sortOrder) {
            SortOrder.DATE_DESC -> filtered.sortedByDescending { it.createdAt }
            SortOrder.DATE_ASC -> filtered.sortedBy { it.createdAt }
            SortOrder.NAME_ASC -> filtered.sortedBy { it.fileName.lowercase(Locale.US) }
            SortOrder.NAME_DESC -> filtered.sortedByDescending { it.fileName.lowercase(Locale.US) }
            SortOrder.SIZE_DESC -> filtered.sortedByDescending { it.totalBytes }
            SortOrder.SIZE_ASC -> filtered.sortedBy { it.totalBytes }
            SortOrder.PROGRESS -> filtered.sortedByDescending { it.progress }
            SortOrder.CUSTOM -> filtered.sortedWith(compareBy({ it.customOrder }, { it.queueOrder }, { -it.createdAt }))
        }
    }

    fun matchesTimeFilter(createdAtMillis: Long, filter: TimeFilter, nowMillis: Long): Boolean {
        if (filter == TimeFilter.ALL) return true
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfToday = cal.timeInMillis
        val dayMs = 24L * 60L * 60L * 1000L
        return when (filter) {
            TimeFilter.ALL -> true
            TimeFilter.TODAY -> createdAtMillis >= startOfToday
            TimeFilter.YESTERDAY -> createdAtMillis in (startOfToday - dayMs) until startOfToday
            TimeFilter.THIS_WEEK -> createdAtMillis >= startOfToday - (6L * dayMs)
            TimeFilter.THIS_MONTH -> {
                val monthStart = Calendar.getInstance().apply {
                    timeInMillis = startOfToday
                    set(Calendar.DAY_OF_MONTH, 1)
                }.timeInMillis
                createdAtMillis >= monthStart
            }
        }
    }

    fun parseBitfieldToChunks(bitfieldHex: String?, totalPieces: Int): List<ChunkProgress> {
        if (bitfieldHex.isNullOrBlank() || totalPieces <= 0) return emptyList()
        val clean = bitfieldHex.trim()
        val completedFlags = BooleanArray(totalPieces)
        var pieceIdx = 0
        for (ch in clean) {
            val nibble = ch.digitToIntOrNull(16) ?: continue
            for (bit in 3 downTo 0) {
                if (pieceIdx >= totalPieces) break
                completedFlags[pieceIdx] = ((nibble shr bit) and 1) == 1
                pieceIdx++
            }
        }
        val result = mutableListOf<ChunkProgress>()
        var start = -1
        for (i in 0 until totalPieces) {
            if (completedFlags[i] && start < 0) {
                start = i
            } else if (!completedFlags[i] && start >= 0) {
                result.add(ChunkProgress(start.toFloat() / totalPieces, i.toFloat() / totalPieces))
                start = -1
            }
        }
        if (start >= 0) {
            result.add(ChunkProgress(start.toFloat() / totalPieces, 1f))
        }
        return result
    }
}
