package com.ariaboost.app.component.browser

object BookmarkHierarchy {

    /**
     * Returns true if moving [itemIds] into [targetFolderId] would create a cycle
     * (e.g., moving a folder into itself or one of its descendants).
     */
    fun wouldCreateCycle(
        allItems: List<BookmarkEntity>,
        itemIds: Set<Long>,
        targetFolderId: Long,
    ): Boolean {
        if (targetFolderId == BookmarkEntity.ROOT_FOLDER_ID) return false
        if (targetFolderId in itemIds) return true
        val byId = allItems.associateBy { it.id }
        val visited = mutableSetOf<Long>()
        var currentId = targetFolderId
        while (currentId != BookmarkEntity.ROOT_FOLDER_ID && visited.add(currentId)) {
            if (currentId in itemIds) return true
            val parent = byId[currentId] ?: break
            currentId = parent.parentId
        }
        return false
    }

    /**
     * Filters direct children of [parentId] and sorts them optionally placing folders first.
     */
    fun sortedChildren(
        allItems: List<BookmarkEntity>,
        parentId: Long,
        foldersFirst: Boolean,
    ): List<BookmarkEntity> {
        val children = allItems.filter { it.parentId == parentId }
        return if (foldersFirst) {
            children.sortedWith(
                compareByDescending<BookmarkEntity> { it.isFolder }
                    .thenBy { it.sortOrder }
                    .thenBy { it.id },
            )
        } else {
            children.sortedWith(compareBy<BookmarkEntity> { it.sortOrder }.thenBy { it.id })
        }
    }

    /**
     * Returns the breadcrumb path from root (excluded) down to [folderId].
     */
    fun folderPath(allItems: List<BookmarkEntity>, folderId: Long): List<BookmarkEntity> {
        if (folderId == BookmarkEntity.ROOT_FOLDER_ID) return emptyList()
        val byId = allItems.associateBy { it.id }
        val path = mutableListOf<BookmarkEntity>()
        val visited = mutableSetOf<Long>()
        var currentId = folderId
        while (currentId != BookmarkEntity.ROOT_FOLDER_ID && visited.add(currentId)) {
            val item = byId[currentId] ?: break
            path.add(item)
            currentId = item.parentId
        }
        return path.reversed()
    }
}
