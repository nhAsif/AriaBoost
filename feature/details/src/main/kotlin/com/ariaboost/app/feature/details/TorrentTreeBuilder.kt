package com.ariaboost.app.feature.details

import com.ariaboost.app.component.engine.Aria2File

enum class TorrentFileSortMode(val label: String) {
    DEFAULT("Default"),
    NAME_ASC("Name (A-Z)"),
    NAME_DESC("Name (Z-A)"),
    SIZE_ASC("Size (smallest)"),
    SIZE_DESC("Size (largest)"),
    PROGRESS_ASC("Progress (lowest)"),
    PROGRESS_DESC("Progress (highest)"),
}

sealed interface TorrentTreeEntry {
    val key: String
    val name: String
    val depth: Int

    data class Folder(
        override val key: String,
        override val name: String,
        override val depth: Int,
        val fileIndices: Set<Int>,
        val totalBytes: Long,
        val completedBytes: Long,
        val expanded: Boolean,
    ) : TorrentTreeEntry

    data class FileLeaf(
        override val key: String,
        override val name: String,
        override val depth: Int,
        val file: Aria2File,
    ) : TorrentTreeEntry
}

object TorrentTreeBuilder {
    fun relativePath(file: Aria2File): String =
        file.path.replace('\\', '/').trimStart('/').ifBlank { "File #${file.index}" }

    fun displayName(file: Aria2File): String =
        relativePath(file).substringAfterLast('/').ifBlank { "File #${file.index}" }

    fun filterFiles(files: List<Aria2File>, query: String): List<Aria2File> {
        val needle = query.trim()
        if (needle.isEmpty()) return files
        return files.filter { file ->
            relativePath(file).contains(needle, ignoreCase = true)
        }
    }

    fun sortFiles(files: List<Aria2File>, mode: TorrentFileSortMode): List<Aria2File> = when (mode) {
        TorrentFileSortMode.DEFAULT -> files.sortedBy { it.indexInt }
        TorrentFileSortMode.NAME_ASC -> files.sortedBy { displayName(it).lowercase() }
        TorrentFileSortMode.NAME_DESC -> files.sortedByDescending { displayName(it).lowercase() }
        TorrentFileSortMode.SIZE_ASC -> files.sortedBy { it.lengthBytes }
        TorrentFileSortMode.SIZE_DESC -> files.sortedByDescending { it.lengthBytes }
        TorrentFileSortMode.PROGRESS_ASC -> files.sortedBy { fileProgress(it) }
        TorrentFileSortMode.PROGRESS_DESC -> files.sortedByDescending { fileProgress(it) }
    }

    fun fileProgress(file: Aria2File): Float {
        if (file.lengthBytes <= 0L) return 0f
        return (file.completedBytes.toDouble() / file.lengthBytes.toDouble()).toFloat().coerceIn(0f, 1f)
    }

    /**
     * Flattens [files] into an ordered list of folder and file rows based on [expandedFolders].
     * Folders are grouped by common path prefixes (after stripping any shared root directory prefix).
     */
    fun buildVisibleEntries(
        files: List<Aria2File>,
        expandedFolders: Set<String>,
        sortMode: TorrentFileSortMode = TorrentFileSortMode.DEFAULT,
    ): List<TorrentTreeEntry> {
        if (files.isEmpty()) return emptyList()
        val sorted = sortFiles(files, sortMode)

        val splitPaths = sorted.map { file ->
            file to relativePath(file).split('/').filter { it.isNotEmpty() }
        }
        val commonPrefixLen = computeCommonDirPrefixLength(splitPaths.map { it.second })

        val folderFiles = LinkedHashMap<String, MutableList<Aria2File>>()
        val folderChildren = LinkedHashMap<String, LinkedHashSet<String>>()
        val rootEntries = LinkedHashSet<String>()
        val fileByKey = HashMap<String, Aria2File>()

        for ((file, rawSegments) in splitPaths) {
            val segments = if (commonPrefixLen > 0 && rawSegments.size > commonPrefixLen) {
                rawSegments.drop(commonPrefixLen)
            } else {
                rawSegments
            }
            if (segments.size <= 1) {
                val fKey = "f:${file.index}"
                fileByKey[fKey] = file
                rootEntries.add(fKey)
            } else {
                var parentKey: String? = null
                for (i in 0 until segments.lastIndex) {
                    val folderPath = segments.subList(0, i + 1).joinToString("/")
                    val folderKey = "d:$folderPath"
                    folderFiles.getOrPut(folderKey) { ArrayList() }.add(file)
                    if (parentKey == null) {
                        rootEntries.add(folderKey)
                    } else {
                        folderChildren.getOrPut(parentKey) { LinkedHashSet() }.add(folderKey)
                    }
                    parentKey = folderKey
                }
                val fKey = "f:${file.index}"
                fileByKey[fKey] = file
                if (parentKey != null) {
                    folderChildren.getOrPut(parentKey) { LinkedHashSet() }.add(fKey)
                }
            }
        }

        val out = ArrayList<TorrentTreeEntry>()
        fun visit(key: String, depth: Int) {
            if (key.startsWith("d:")) {
                val folderPath = key.removePrefix("d:")
                val name = folderPath.substringAfterLast('/')
                val members = folderFiles[key].orEmpty()
                val expanded = folderPath in expandedFolders
                out.add(
                    TorrentTreeEntry.Folder(
                        key = key,
                        name = name,
                        depth = depth,
                        fileIndices = members.map { it.indexInt }.toSet(),
                        totalBytes = members.sumOf { it.lengthBytes },
                        completedBytes = members.sumOf { it.completedBytes },
                        expanded = expanded,
                    ),
                )
                if (expanded) {
                    folderChildren[key].orEmpty().forEach { childKey ->
                        visit(childKey, depth + 1)
                    }
                }
            } else {
                val file = fileByKey[key] ?: return
                out.add(
                    TorrentTreeEntry.FileLeaf(
                        key = key,
                        name = displayName(file),
                        depth = depth,
                        file = file,
                    ),
                )
            }
        }

        rootEntries.forEach { visit(it, 0) }
        return out
    }

    /** Collects all folder paths so callers can default to expanded or collapse-all. */
    fun collectAllFolderPaths(files: List<Aria2File>): Set<String> {
        if (files.isEmpty()) return emptySet()
        val rawPaths = files.map { relativePath(it).split('/').filter { s -> s.isNotEmpty() } }
        val commonPrefixLen = computeCommonDirPrefixLength(rawPaths)
        val folders = LinkedHashSet<String>()
        for (rawSegments in rawPaths) {
            val segments = if (commonPrefixLen > 0 && rawSegments.size > commonPrefixLen) {
                rawSegments.drop(commonPrefixLen)
            } else {
                rawSegments
            }
            for (i in 0 until segments.lastIndex) {
                folders.add(segments.subList(0, i + 1).joinToString("/"))
            }
        }
        return folders
    }

    private fun computeCommonDirPrefixLength(paths: List<List<String>>): Int {
        if (paths.isEmpty()) return 0
        val minDirDepth = paths.minOf { (it.size - 1).coerceAtLeast(0) }
        if (minDirDepth == 0) return 0
        var prefix = 0
        while (prefix < minDirDepth) {
            val candidate = paths[0][prefix]
            if (paths.all { it[prefix] == candidate }) {
                prefix++
            } else {
                break
            }
        }
        return prefix
    }
}
