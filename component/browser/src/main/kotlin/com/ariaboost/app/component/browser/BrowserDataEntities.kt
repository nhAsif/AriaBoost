package com.ariaboost.app.component.browser

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bookmarks",
    indices = [
        Index(value = ["parent_id"]),
        Index(value = ["url"]),
    ],
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val url: String = "",
    @ColumnInfo(name = "is_folder")
    val isFolder: Boolean = false,
    @ColumnInfo(name = "parent_id")
    val parentId: Long = ROOT_FOLDER_ID,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int = 0,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
) {
    companion object {
        const val ROOT_FOLDER_ID: Long = 0L
    }
}

@Entity(
    tableName = "browser_history",
    indices = [
        Index(value = ["visited_at"]),
    ],
)
data class HistoryEntity(
    @PrimaryKey
    val url: String,
    val title: String = "",
    @ColumnInfo(name = "visited_at")
    val visitedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "visit_count")
    val visitCount: Int = 1,
)

@Entity(tableName = "shortcut_tiles")
data class ShortcutTileEntity(
    @PrimaryKey
    val id: String,
    val title: String,
    @ColumnInfo(name = "target_url")
    val targetUrl: String,
    @ColumnInfo(name = "icon_path")
    val iconPath: String? = null,
    @ColumnInfo(name = "circle_crop")
    val circleCrop: Boolean = false,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int = 0,
    @ColumnInfo(name = "is_internal_route")
    val isInternalRoute: Boolean = false,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
) {
    companion object {
        const val MAX_TILES: Int = 100
    }
}

@Entity(
    tableName = "news_hidden_items",
    indices = [
        Index(value = ["kind", "value"], unique = true),
    ],
)
data class NewsHiddenEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val kind: String,
    val value: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
) {
    companion object {
        const val KIND_ARTICLE = "ARTICLE"
        const val KIND_SOURCE = "SOURCE"
        const val KIND_TOPIC = "TOPIC"
    }
}

@Entity(
    tableName = "saved_pages",
    indices = [
        Index(value = ["saved_at"]),
        Index(value = ["source_url"]),
    ],
)
data class SavedPageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    @ColumnInfo(name = "source_url")
    val sourceUrl: String,
    @ColumnInfo(name = "local_path")
    val localPath: String,
    @ColumnInfo(name = "size_bytes")
    val sizeBytes: Long = 0L,
    @ColumnInfo(name = "mime_type")
    val mimeType: String = "multipart/related",
    @ColumnInfo(name = "saved_at")
    val savedAt: Long = System.currentTimeMillis(),
)
