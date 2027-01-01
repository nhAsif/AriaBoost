package com.ariaboost.app.component.browser

data class ImportedBookmarkRecord(
    val title: String,
    val url: String,
    val folderPath: List<String> = emptyList(),
)

data class BookmarkImportResult(
    val items: List<ImportedBookmarkRecord>,
    val skippedInvalid: Int = 0,
)

/**
 * Import/Export codec for Bookmarks supporting:
 * 1. Netscape/Chrome/Firefox HTML format (preserves nested folders)
 * 2. TSV format (`url<TAB>title<TAB>folder`)
 */
object BookmarkCodec {

    private val anchorRegex = Regex(
        """<A\b[^>]*HREF\s*=\s*["']([^"']+)["'][^>]*>(.*?)</A>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val folderHeaderRegex = Regex(
        """<H3\b[^>]*>(.*?)</H3>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val tagRegex = Regex("""<[^>]+>""")

    fun exportToHtml(allItems: List<BookmarkEntity>): String {
        val childrenByParent = allItems.groupBy { it.parentId }
        val sb = StringBuilder()
        sb.appendLine("<!DOCTYPE NETSCAPE-Bookmark-file-1>")
        sb.appendLine("<!-- This is an automatically generated file.")
        sb.appendLine("     It will be read and overwritten.")
        sb.appendLine("     DO NOT EDIT! -->")
        sb.appendLine("<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">")
        sb.appendLine("<TITLE>Bookmarks</TITLE>")
        sb.appendLine("<H1>Bookmarks</H1>")
        sb.appendLine("<DL><p>")
        writeHtmlFolder(sb, childrenByParent, BookmarkEntity.ROOT_FOLDER_ID, indent = "    ")
        sb.appendLine("</DL><p>")
        return sb.toString()
    }

    private fun writeHtmlFolder(
        sb: StringBuilder,
        childrenByParent: Map<Long, List<BookmarkEntity>>,
        parentId: Long,
        indent: String,
    ) {
        val children = childrenByParent[parentId]
            ?.sortedWith(compareBy<BookmarkEntity> { it.sortOrder }.thenBy { it.id })
            ?: return
        for (item in children) {
            if (item.isFolder) {
                val addDate = (item.createdAt / 1000L).coerceAtLeast(0L)
                sb.appendLine("$indent<DT><H3 ADD_DATE=\"$addDate\">${escapeHtml(item.title)}</H3>")
                sb.appendLine("$indent<DL><p>")
                writeHtmlFolder(sb, childrenByParent, item.id, "$indent    ")
                sb.appendLine("$indent</DL><p>")
            } else {
                val addDate = (item.createdAt / 1000L).coerceAtLeast(0L)
                val title = item.title.ifBlank { item.url }
                sb.appendLine("$indent<DT><A HREF=\"${escapeHtml(item.url)}\" ADD_DATE=\"$addDate\">${escapeHtml(title)}</A>")
            }
        }
    }

    fun importFromHtml(html: String): BookmarkImportResult {
        if (html.isBlank()) return BookmarkImportResult(emptyList(), 0)
        val records = mutableListOf<ImportedBookmarkRecord>()
        val folderStack = ArrayDeque<String>()
        var pendingFolderName: String? = null
        var skipped = 0

        val lines = html.replace("\r\n", "\n").replace("\r", "\n").split('\n')
        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            val upper = line.uppercase()
            val h3Match = folderHeaderRegex.find(line)
            if (h3Match != null) {
                pendingFolderName = unescapeHtml(stripTags(h3Match.groupValues[1])).trim()
            }

            if (upper.contains("<DL")) {
                if (pendingFolderName != null) {
                    folderStack.addLast(pendingFolderName)
                    pendingFolderName = null
                }
            }

            val aMatch = anchorRegex.find(line)
            if (aMatch != null) {
                val url = unescapeHtml(aMatch.groupValues[1]).trim()
                val title = unescapeHtml(stripTags(aMatch.groupValues[2])).trim().ifBlank { url }
                if (isValidBookmarkUrl(url)) {
                    records.add(
                        ImportedBookmarkRecord(
                            title = title,
                            url = url,
                            folderPath = folderStack.toList(),
                        ),
                    )
                } else {
                    skipped++
                }
            }

            if (upper.contains("</DL>") && folderStack.isNotEmpty()) {
                folderStack.removeLast()
            }
        }

        return BookmarkImportResult(items = records, skippedInvalid = skipped)
    }

    fun exportToTsv(allItems: List<BookmarkEntity>): String {
        val byId = allItems.associateBy { it.id }
        val sb = StringBuilder()
        allItems.filter { !it.isFolder }
            .sortedWith(compareBy<BookmarkEntity> { it.parentId }.thenBy { it.sortOrder }.thenBy { it.id })
            .forEach { item ->
                val folderName = resolveFolderPath(byId, item.parentId).joinToString("/")
                val cleanUrl = item.url.replace("\t", " ").replace("\n", " ")
                val cleanTitle = item.title.replace("\t", " ").replace("\n", " ")
                val cleanFolder = folderName.replace("\t", " ").replace("\n", " ")
                sb.appendLine("$cleanUrl\t$cleanTitle\t$cleanFolder")
            }
        return sb.toString()
    }

    fun importFromTsv(tsv: String): BookmarkImportResult {
        if (tsv.isBlank()) return BookmarkImportResult(emptyList(), 0)
        val records = mutableListOf<ImportedBookmarkRecord>()
        var skipped = 0

        tsv.lineSequence()
            .map { it.trimEnd('\r') }
            .filter { it.isNotBlank() }
            .forEach { line ->
                val parts = line.split('\t')
                val url = parts.getOrNull(0)?.trim().orEmpty()
                if (!isValidBookmarkUrl(url)) {
                    skipped++
                    return@forEach
                }
                val title = parts.getOrNull(1)?.trim().orEmpty().ifBlank { url }
                val folderRaw = parts.getOrNull(2)?.trim().orEmpty()
                val folderPath = if (folderRaw.isEmpty()) {
                    emptyList()
                } else {
                    folderRaw.split('/').map { it.trim() }.filter { it.isNotEmpty() }
                }
                records.add(
                    ImportedBookmarkRecord(
                        title = title,
                        url = url,
                        folderPath = folderPath,
                    ),
                )
            }

        return BookmarkImportResult(items = records, skippedInvalid = skipped)
    }

    /**
     * Inserts imported records into [bookmarkDao], creating missing folder hierarchies
     * and avoiding duplicate folder nodes.
     */
    suspend fun persistImportedRecords(
        records: List<ImportedBookmarkRecord>,
        existingItems: List<BookmarkEntity>,
        insertFn: suspend (BookmarkEntity) -> Long,
    ): Int {
        val folderCache = mutableMapOf<Pair<Long, String>, Long>()
        existingItems.filter { it.isFolder }.forEach { folder ->
            folderCache[folder.parentId to folder.title.lowercase()] = folder.id
        }
        var nextOrder = (existingItems.maxOfOrNull { it.sortOrder } ?: -1) + 1
        var insertedCount = 0

        for (record in records) {
            var parentId = BookmarkEntity.ROOT_FOLDER_ID
            for (folderName in record.folderPath) {
                val key = parentId to folderName.lowercase()
                parentId = folderCache[key] ?: run {
                    val createdId = insertFn(
                        BookmarkEntity(
                            title = folderName,
                            isFolder = true,
                            parentId = parentId,
                            sortOrder = nextOrder++,
                        ),
                    )
                    folderCache[key] = createdId
                    createdId
                }
            }
            insertFn(
                BookmarkEntity(
                    title = record.title,
                    url = record.url,
                    isFolder = false,
                    parentId = parentId,
                    sortOrder = nextOrder++,
                ),
            )
            insertedCount++
        }
        return insertedCount
    }

    private fun resolveFolderPath(byId: Map<Long, BookmarkEntity>, parentId: Long): List<String> {
        val path = mutableListOf<String>()
        val visited = mutableSetOf<Long>()
        var current = parentId
        while (current != BookmarkEntity.ROOT_FOLDER_ID && visited.add(current)) {
            val folder = byId[current] ?: break
            path.add(folder.title)
            current = folder.parentId
        }
        return path.reversed()
    }

    fun isValidBookmarkUrl(url: String): Boolean {
        val trimmed = url.trim().lowercase()
        return trimmed.startsWith("http://") ||
            trimmed.startsWith("https://") ||
            trimmed.startsWith("javascript:") ||
            trimmed.startsWith("file://") ||
            trimmed.startsWith("ariaboost://")
    }

    private fun stripTags(input: String): String = tagRegex.replace(input, "")

    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun unescapeHtml(text: String): String = text
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
}
